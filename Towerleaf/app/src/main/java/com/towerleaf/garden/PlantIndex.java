package com.towerleaf.garden;

import android.content.Context;

import org.json.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/** Local garden names plus exact, active iNaturalist plant matches. */
final class PlantIndex {
    static final String NO_PLAN =
            "No verified tower plan. Confirm hydroponic suitability before setting a water amount.";
    static final String NO_DOSE =
            "No verified dose. Enter your product instructions if suitable for this plant.";
    final NameSearch names = new NameSearch();
    private final Map<Long, Plant> profiles = new LinkedHashMap<>();
    private final Map<Long, Plant> directory = new LinkedHashMap<>();

    PlantIndex(Context context) {
        try (BufferedReader r =
                new BufferedReader(
                        new InputStreamReader(
                                context.getAssets().open("plants.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                String[] f = line.split("\t", -1);
                Plant p = new Plant(Long.parseLong(f[6]), f[0], f[1]);
                p.harvest = f[3];
                p.ec = f[4].equals("-") ? "" : f[4];
                p.source = f[5];
                p.url = f[7];
                p.credit = f[8];
                p.licence = f[9];
                p.plan.min = Integer.parseInt(f[10]);
                p.plan.max = Integer.parseInt(f[11]);
                p.plan.stage = Integer.parseInt(f[12]);
                profiles.put(p.id, p);
                names.add(p, p.name + "|" + p.scientific + "|" + f[2], 2);
                directory.put(p.id, p);
            }
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
        try (BufferedReader r =
                new BufferedReader(
                        new InputStreamReader(
                                context.getAssets().open("names.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", -1);
                Plant p = new Plant(Long.parseLong(f[0]), f[2], f[1]);
                p.water = NO_PLAN;
                p.food = NO_DOSE;
                p.url = f[7];
                p.credit = f[8];
                p.licence = f[9];
                directory.put(p.id, p);
                names.add(p, String.join("|", Arrays.copyOfRange(f, 1, 7)), 5);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    List<Plant> directory() {
        return new ArrayList<>(directory.values());
    }

    static String key(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .replaceAll("[\\u200B-\\u200D\\uFEFF]", "")
                .replaceAll("\\p{Pd}", "-")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replace('’', '\'')
                .replaceAll("[\\s\\p{Z}]+", " ");
    }

    static boolean plausible(String q) {
        return !q.isEmpty()
                && q.length() <= 72
                && q.matches("[\\p{L}][\\p{L}\\p{M} .’'×-]*")
                && (q.replaceAll("[^\\p{L}]", "").length() >= 2
                        || Character.UnicodeScript.of(q.charAt(0)) == Character.UnicodeScript.HAN
                        || Character.UnicodeScript.of(q.charAt(0)) == Character.UnicodeScript.TAMIL)
                && q.split(" ").length <= 8;
    }

    static final class Match {
        Plant plant;
        boolean exact;
    }

    Match match(String q) {
        Match m = new Match();
        List<Plant> found = names.exact(q);
        if (!found.isEmpty()) {
            m.exact = true;
            m.plant = found.get(0);
        } else {
            List<NameSearch.Hit> near = names.suggest(q, 1);
            if (!near.isEmpty()) m.plant = near.get(0).plant;
        }
        return m;
    }

    List<Plant> all() {
        return new ArrayList<>(profiles.values());
    }

    List<Plant> remote(String query) throws Exception {
        String q = key(query);
        if (!plausible(q)) return Collections.emptyList();
        List<Plant> found = new ArrayList<>();
        String shortName = NameSearch.base(q);
        for (String term : new LinkedHashSet<>(Arrays.asList(q, shortName))) {
            if (Thread.currentThread().isInterrupted() || !plausible(term)) break;
            String url =
                    "https://api.inaturalist.org/v1/taxa/autocomplete?taxon_id=47126&per_page=20&all_names=true&locale="
                            + Lang.locale.getLanguage()
                            + "&q="
                            + URLEncoder.encode(term, "UTF-8");
            found =
                    parse(
                            term,
                            new JSONObject(new String(read(url, 3000000), StandardCharsets.UTF_8)));
            if (!found.isEmpty()) break;
        }
        // A taxon's default photo may not have a reusable licence. Look for an open alternative.
        int tries = 0;
        for (Plant plant : found) {
            if (plant.url.isEmpty() && tries++ < 2 && !Thread.currentThread().isInterrupted()) {
                try {
                    String photos =
                            "https://api.inaturalist.org/v1/observations?taxon_id="
                                    + plant.id
                                    + "&photo_license=cc0,cc-by&per_page=5&order_by=votes";
                    JSONObject observations =
                            new JSONObject(
                                    new String(read(photos, 3000000), StandardCharsets.UTF_8));
                    alternativePhoto(plant, observations.getJSONArray("results"));
                } catch (Exception ignored) {
                    /* Photo failure must not invalidate the name. */
                }
            }
        }
        return found;
    }

    static void alternativePhoto(Plant plant, JSONArray observations) throws JSONException {
        for (int i = 0; i < observations.length(); i++) {
            JSONObject observation = observations.getJSONObject(i);
            if (observation.getJSONObject("taxon").optLong("id") != plant.id) continue;
            JSONArray images = observation.getJSONArray("photos");
            for (int j = 0; j < images.length(); j++) {
                JSONObject image = images.getJSONObject(j);
                String licence = image.optString("license_code", "");
                if (!("cc0".equals(licence) || "cc-by".equals(licence))) continue;
                String link = image.optString("url", "");
                if (!link.contains("/square.")) continue;
                plant.url = link.replace("/square.", "/medium.");
                plant.credit = image.optString("attribution", "iNaturalist");
                plant.licence = licence;
                return;
            }
        }
    }

    private static boolean matchesAlias(JSONObject item, String q) {
        JSONArray list = item.optJSONArray("names");
        if (list == null) return false;
        for (int i = 0; i < list.length(); i++) {
            JSONObject alias = list.optJSONObject(i);
            if (alias != null
                    && alias.optBoolean("is_valid", true)
                    && NameSearch.fold(alias.optString("name", "")).equals(q)) return true;
        }
        return false;
    }

    List<Plant> parse(String query, JSONObject json) throws JSONException {
        String q = NameSearch.fold(query);
        if (q.isEmpty() || !plausible(key(query))) return Collections.emptyList();
        Map<Long, Plant> result = new LinkedHashMap<>();
        JSONArray rows = json.getJSONArray("results");
        for (int i = 0; i < rows.length(); i++) {
            JSONObject item = rows.getJSONObject(i);
            if (!item.optBoolean("is_active") || item.optInt("iconic_taxon_id") != 47126) continue;
            String rank = item.optString("rank", "");
            if (!Arrays.asList("species", "subspecies", "variety", "genus", "hybrid", "form")
                    .contains(rank)) continue;
            String latin = item.optString("name", ""),
                    name =
                            item.isNull("preferred_common_name")
                                    ? latin
                                    : item.optString("preferred_common_name", latin);
            long id = item.optLong("id", 0);
            if (id <= 0
                    || latin.isEmpty()
                    || !(q.equals(NameSearch.fold(latin))
                            || q.equals(NameSearch.fold(name))
                            || matchesAlias(item, q)
                            || q.equals(NameSearch.fold(item.optString("matched_term", "")))))
                continue;
            if (directory.containsKey(id)) {
                result.put(id, Plant.decode(directory.get(id).encode()));
                continue;
            }
            Plant p = new Plant(id, name, latin);
            p.water = NO_PLAN;
            p.food = NO_DOSE;
            JSONObject photo = item.optJSONObject("default_photo");
            if (photo != null && !photo.isNull("license_code")) {
                p.url = photo.optString("medium_url", "");
                p.credit = photo.optString("attribution", "iNaturalist");
                p.licence = photo.optString("license_code", "");
            }
            result.put(id, p);
        }
        return new ArrayList<>(result.values());
    }

    static byte[] read(String url, int limit) throws IOException {
        URL target = new URL(url);
        if (!target.getProtocol().equals("https")
                || !Arrays.asList(
                                "api.inaturalist.org",
                                "static.inaturalist.org",
                                "inaturalist-open-data.s3.amazonaws.com",
                                "inaturalist-open-data.s3.us-west-2.amazonaws.com")
                        .contains(target.getHost()))
            throw new IOException("Unsupported image host");
        HttpURLConnection c = (HttpURLConnection) target.openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent", "Towerleaf/1.5 (Android garden reference)");
        try {
            if (c.getResponseCode() != 200) throw new IOException("Lookup unavailable");
            try (InputStream in = c.getInputStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (n + out.size() > limit) throw new IOException("Response too large");
                    out.write(buf, 0, n);
                }
                return out.toByteArray();
            }
        } finally {
            c.disconnect();
        }
    }
}
