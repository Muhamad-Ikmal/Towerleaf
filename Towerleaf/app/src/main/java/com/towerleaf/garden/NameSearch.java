package com.towerleaf.garden;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** All scripts share one table. Keep ambiguous names as a set, not a last-write-wins map. */
final class NameSearch {
    private static final Pattern OMIT =
            Pattern.compile("[\\s\\p{Z}\\p{Pd}.'’×\\u200B-\\u200D\\uFEFF]+");
    private static final Pattern PREFIX =
            Pattern.compile(
                    "^(?:anak"
                        + " pokok|pokok|tanaman|benih|daun|sayur|buah|bunga|pucuk|pohon|herba|tree"
                        + " of|plant of) +");
    private static final Pattern SUFFIX =
            Pattern.compile(
                    "(?: +(?:tree|plant|plants|leaves|leaf|seedling|seeds|flowers?|செடி|மரம்|இலை|இலைகள்|பூ)|植物|盆栽|树苗|幼苗|種子|种子|树|苗)$");

    static String fold(String input) {
        // Decompose accents on Latin letters only. Tamil vowel signs carry meaning.
        String s = Normalizer.normalize(input.toLowerCase(Locale.ROOT), Normalizer.Form.NFKC);
        if (s.chars()
                .anyMatch(
                        c ->
                                c >= 128
                                        && Character.UnicodeScript.of(c)
                                                == Character.UnicodeScript.LATIN))
            s =
                    Normalizer.normalize(
                            Normalizer.normalize(s, Normalizer.Form.NFD)
                                    .replaceAll("(?<=[\\p{IsLatin}])\\p{M}+", ""),
                            Normalizer.Form.NFC);
        return OMIT.matcher(s).replaceAll("");
    }

    static String base(String q) {
        String previous = q;
        String stripped = PREFIX.matcher(previous).replaceFirst("").trim();
        if (stripped.equals(previous)) stripped = SUFFIX.matcher(previous).replaceFirst("").trim();
        return stripped.isEmpty() ? previous : stripped;
    }

    // Peel one qualifier at a time. "Pokok daun bawang" must match "daun bawang" first.
    private String bestBase(String query) {
        String candidate = query;
        for (int n = 0; n < 3; n++) {
            String shorter = base(candidate);
            if (shorter.equals(candidate)) break;
            candidate = shorter;
            if (names.containsKey(fold(candidate))) break;
        }
        return candidate;
    }

    static class Hit {
        final Plant plant;
        final String alias;
        final int rank;

        Hit(Plant p, String label, int score) {
            plant = p;
            alias = label;
            rank = score;
        }
    }

    private final Map<String, List<Hit>> names = new LinkedHashMap<>();
    private final Map<Long, Set<String>> byId = new HashMap<>();

    void add(Plant plant, String aliases, int primaryCount) {
        for (String s : aliases.split("\\|")) {
            boolean primary = primaryCount-- > 0;
            String key = fold(s);
            if (key.isEmpty() || !byId.computeIfAbsent(plant.id, i -> new HashSet<>()).add(key))
                continue;
            names.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(new Hit(plant, s, primary ? 0 : 1));
        }
    }

    List<Plant> exact(String q) {
        String query = PlantIndex.key(q);
        if (!PlantIndex.plausible(query)) return Collections.emptyList();
        List<Hit> hits = names.get(fold(query));
        if (hits == null) hits = names.get(fold(bestBase(query)));
        List<Plant> unique = new ArrayList<>();
        if (hits != null) for (Hit hit : hits) unique.add(hit.plant);
        return unique;
    }

    boolean contains(Plant p, String query) {
        String q = fold(query);
        if (q.isEmpty()) return query.isEmpty();
        if (fold(p.name).contains(q) || fold(p.scientific).contains(q)) return true;
        String stripped = names.containsKey(q) ? q : fold(bestBase(query));
        for (String k : byId.getOrDefault(p.id, Collections.emptySet()))
            if (k.contains(q) || (!stripped.isEmpty() && k.contains(stripped))) return true;
        return false;
    }

    List<Hit> suggest(String query, int limit) {
        String raw = PlantIndex.key(query);
        if (!PlantIndex.plausible(raw)) return Collections.emptyList();
        String q = fold(raw), shortKey = fold(bestBase(raw));
        if (q.isEmpty()) return Collections.emptyList();
        Map<Long, Hit> best = new LinkedHashMap<>();
        for (Map.Entry<String, List<Hit>> entry : names.entrySet()) {
            String name = entry.getKey();
            int rank = score(q, name);
            if (!q.equals(shortKey) && !shortKey.isEmpty())
                rank = Math.min(rank, score(shortKey, name) + 2);
            if (rank >= 1000) continue;
            for (Hit h : entry.getValue()) {
                Hit old = best.get(h.plant.id);
                // Prefer each language's display name over secondary nicknames.
                int weight = rank == 0 ? 0 : rank * 2 + h.rank;
                if (rank >= 10 && rank < 60 && h.rank == 0) weight = 10;
                if (old == null || weight < old.rank)
                    best.put(h.plant.id, new Hit(h.plant, h.alias, weight));
            }
        }
        List<Hit> matches = new ArrayList<>(best.values());
        matches.sort(Comparator.comparingInt(h -> h.rank));
        return matches.subList(0, Math.min(matches.size(), limit));
    }

    private static int score(String q, String name) {
        if (q.equals(name)) return 0;
        int delta = name.length() - q.length();
        if (name.startsWith(q)) return 10 + delta;
        if ((q.length() >= 3
                        || Character.UnicodeScript.of(q.charAt(0)) == Character.UnicodeScript.HAN)
                && name.contains(q)) return 65 + delta;
        int max = q.length() >= 8 ? 2 : 1;
        if ((q.length() >= 4
                        || (q.length() >= 3
                                && Character.UnicodeScript.of(q.charAt(0))
                                        == Character.UnicodeScript.HAN))
                && Math.abs(delta) <= max
                && name.length() >= 3) {
            int edits = distance(q, name, max);
            if (edits <= max) return 150 + edits * 10 + Math.abs(delta);
        }
        return 1000;
    }

    // Bounded edit distance including adjacent swaps. Keep only the last two rows.
    private static int distance(String a, String b, int max) {
        int n = b.length();
        int[] before = new int[n + 1], prev = new int[n + 1], row = new int[n + 1];
        for (int j = 0; j <= n; j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            row[0] = i;
            int min = i;
            for (int j = 1; j <= n; j++) {
                int x =
                        Math.min(
                                prev[j] + 1,
                                Math.min(
                                        row[j - 1] + 1,
                                        prev[j - 1]
                                                + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1)));
                if (i > 1
                        && j > 1
                        && a.charAt(i - 1) == b.charAt(j - 2)
                        && a.charAt(i - 2) == b.charAt(j - 1)) x = Math.min(x, before[j - 2] + 1);
                row[j] = x;
                min = Math.min(min, x);
            }
            if (min > max) return max + 1;
            int[] reuse = before;
            before = prev;
            prev = row;
            row = reuse;
        }
        return prev[n];
    }
}
