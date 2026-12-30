package com.towerleaf.garden;

import org.json.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Optional personal Worker. The credential is held in memory for this activity only. */
final class CareAI {
    private final URL url;
    private final String secret;

    CareAI(String endpoint, String token) {
        try {
            url = new URL(endpoint);
            if (!url.getProtocol().equals("https")
                    || url.getHost().isEmpty()
                    || url.getUserInfo() != null
                    || url.getQuery() != null
                    || url.getRef() != null
                    || !token.matches("[a-zA-Z0-9_-]{24,64}")) throw new IllegalArgumentException();
            secret = token;
        } catch (Exception bad) {
            throw new IllegalArgumentException(
                    Lang.t("Use your HTTPS Worker URL and a 24–64 character access code."));
        }
    }

    Plant suggest(Plant p) throws Exception {
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(7000);
        c.setReadTimeout(20000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Authorization", "Bearer " + secret);
        c.setRequestProperty("Content-Type", "application/json");
        try {
            byte[] body =
                    new JSONObject()
                            .put("id", p.id)
                            .put("scientific", p.scientific)
                            .toString()
                            .getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = c.getOutputStream()) {
                out.write(body);
            }
            if (c.getResponseCode() != 200) throw new IOException("Care unavailable");
            try (InputStream in = c.getInputStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] b = new byte[1024];
                int n;
                while ((n = in.read(b)) != -1) {
                    if (out.size() + n > 8192) throw new IOException("Unexpected care response");
                    out.write(b, 0, n);
                }
                return parse(p, new JSONObject(out.toString("UTF-8")));
            }
        } finally {
            c.disconnect();
        }
    }

    static Plant parse(Plant plant, JSONObject response) throws JSONException {
        if (response.getLong("id") != plant.id
                || !plant.scientific.equals(response.getString("scientific")))
            throw new JSONException("Plant mismatch");
        Plant copy = Plant.decode(plant.encode());
        copy.water = note(response, "water");
        copy.food = note(response, "food");
        copy.harvest = note(response, "harvest");
        if (copy.water.matches("(?s).*\\p{N}.*") || copy.food.matches("(?s).*\\p{N}.*"))
            throw new JSONException("Unexpected dose");
        copy.ai = true;
        return copy;
    }

    private static String note(JSONObject obj, String key) throws JSONException {
        Object v = obj.get(key);
        if (!(v instanceof String s) || s.trim().isEmpty() || s.length() > 320)
            throw new JSONException("Invalid note");
        return s.trim();
    }
}
