package com.towerleaf.garden;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import javax.net.ssl.HttpsURLConnection;

final class Weather {
    static JSONObject get(String path) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection) new URL(path).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "Towerleaf-Android/1.0");
        try (BufferedReader in =
                new BufferedReader(
                        new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = in.readLine()) != null) body.append(line);
            return new JSONObject(body.toString());
        } finally {
            c.disconnect();
        }
    }

    static JSONArray search(String query) throws Exception {
        return get("https://geocoding-api.open-meteo.com/v1/search?count=5&name="
                        + URLEncoder.encode(query, "UTF-8"))
                .optJSONArray("results");
    }

    static double temperature(JSONObject location) throws Exception {
        double lat = location.getDouble("latitude"), lon = location.getDouble("longitude");
        double temp =
                get("https://api.open-meteo.com/v1/forecast?current=temperature_2m&latitude="
                                + lat
                                + "&longitude="
                                + lon)
                        .getJSONObject("current")
                        .getDouble("temperature_2m");
        if (!Double.isFinite(temp)) throw new IllegalArgumentException();
        return temp;
    }
}
