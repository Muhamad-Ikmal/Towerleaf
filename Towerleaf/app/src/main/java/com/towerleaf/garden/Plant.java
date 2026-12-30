package com.towerleaf.garden;

import org.json.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The botanical identity stays stable when a grower edits a display name. */
final class Plant {
    final long id;
    final String scientific;
    String name, water, food, harvest, source = "", ec = "", url = "", credit = "", licence = "";
    boolean revised, ai;
    Profile plan = new Profile();

    Plant(long id, String name, String scientific) {
        this.id = id;
        this.name = name;
        this.scientific = scientific;
        water = "Measure the shortfall to the reservoir fill line.";
        food = "Use the product label for a fresh mix.";
        harvest =
                "No verified harvest time for this plant. Check your variety or add your own"
                        + " notes.";
    }

    String encode() {
        return new JSONArray()
                .put(id)
                .put(name)
                .put(scientific)
                .put(water)
                .put(food)
                .put(harvest)
                .put(source)
                .put(ec)
                .put(url)
                .put(credit)
                .put(licence)
                .put(revised)
                .put(ai)
                .put(plan.encode())
                .toString();
    }

    static Plant decode(String json) {
        try {
            JSONArray a = new JSONArray(json);
            Plant p = new Plant(a.getLong(0), a.getString(1), a.getString(2));
            p.water = a.getString(3);
            p.food = a.getString(4);
            p.harvest = a.getString(5);
            p.source = a.getString(6);
            p.ec = a.getString(7);
            p.url = a.getString(8);
            p.credit = a.getString(9);
            p.licence = a.getString(10);
            p.revised = a.getBoolean(11);
            p.ai = a.optBoolean(12);
            if (a.length() > 13) p.plan = Profile.read(a.getJSONArray(13));
            return p;
        } catch (JSONException e) {
            throw new IllegalStateException(Lang.t("Unreadable plant record"), e);
        }
    }

    static String decimal(double value) {
        return BigDecimal.valueOf(value)
                .setScale(3, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
    }

    static String waterPlan(double full, double current) {
        if (!(full > 0 && current >= 0 && current <= full && full <= 100000))
            throw new IllegalArgumentException(
                    Lang.t("Check the fill line and current reservoir volume."));
        return decimal(full - current)
                + Lang.t(" L top-up for a ")
                + decimal(full)
                + Lang.t(" L fill line at ")
                + decimal(current)
                + Lang.t(" L. Recheck before use.");
    }

    static String foodPlan(double freshLitres, double mlPerLitre) {
        if (!(freshLitres > 0 && freshLitres <= 100000 && mlPerLitre > 0 && mlPerLitre <= 1000))
            throw new IllegalArgumentException(
                    Lang.t("Enter the fresh batch volume and label rate."));
        return decimal(freshLitres * mlPerLitre)
                + Lang.t(" mL for ")
                + decimal(freshLitres)
                + Lang.t(" L of fresh solution at ")
                + decimal(mlPerLitre)
                + Lang.t(" mL/L. Not a top-up dose.");
    }
}
