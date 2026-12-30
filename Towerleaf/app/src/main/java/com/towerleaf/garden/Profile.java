package com.towerleaf.garden;

import static com.towerleaf.garden.Garden.*;
import static com.towerleaf.garden.Views.DATE;

import org.json.*;

import java.time.LocalDate;

/** User-confirmed schedule fields. A blank duration must never become a made-up date. */
final class Profile {
    static final String[] STAGES = {"Planting", "Sowing", "Transplanting"};
    static final String[] SUITABILITY = {"Unconfirmed", "Suitable", "Unsuitable"};
    static final String[] PUMPS = {"Use tower timer", "Standard", "Hot sun", "Seedling", "Custom"};
    int min, max, stage, checkDays = 1, feedDays = 14, tower, pot, pump;
    String soilWater = "", soilFood = "";

    JSONArray encode() {
        return new JSONArray()
                .put(min)
                .put(max)
                .put(stage)
                .put(checkDays)
                .put(feedDays)
                .put(soilWater)
                .put(soilFood)
                .put(tower)
                .put(pot)
                .put(pump);
    }

    static Profile read(JSONArray a) throws JSONException {
        Profile p = new Profile();
        p.min = a.getInt(0);
        p.max = a.getInt(1);
        p.stage = a.getInt(2);
        p.checkDays = a.getInt(3);
        p.feedDays = a.getInt(4);
        p.soilWater = a.getString(5);
        p.soilFood = a.getString(6);
        p.tower = a.getInt(7);
        p.pot = a.getInt(8);
        p.pump = a.getInt(9);
        return p;
    }

    void validate() {
        if (min < 0 || max < min || min == 0 && max > 0 || max > 36500)
            throw new IllegalArgumentException(
                    Lang.t("Enter a valid harvest range or leave both fields empty."));
        if (checkDays < 1 || feedDays < 1 || checkDays > 365 || feedDays > 365)
            throw new IllegalArgumentException(Lang.t("Care intervals must be 1–365 days."));
    }

    LocalDate first(LocalDate start) {
        return min == 0 ? null : start.plusDays(min);
    }

    String timing() {
        return min == 0
                ? Lang.t("No harvest reminder")
                : (min == max ? "" + min : min + "–" + max)
                        + Lang.t(" days from ")
                        + Lang.t(STAGES[stage]).toLowerCase(Lang.locale);
    }

    String dates(LocalDate start) {
        if (min == 0) return Lang.t("No harvest date saved");
        return first(start).format(DATE)
                + (min == max ? "" : " – " + start.plusDays(max).format(DATE));
    }

    String soil() {
        return Lang.t("Check moisture every ")
                + checkDays
                + (checkDays == 1 ? Lang.t(" day") : Lang.t(" days"))
                + Lang.t(" after watering.\nWater · ")
                + (soilWater.isEmpty() ? Lang.t("Check soil first. No amount saved.") : soilWater)
                + Lang.t("\nFertiliser · ")
                + (soilFood.isEmpty()
                        ? Lang.t("No feeding reminder")
                        : soilFood + Lang.t(" every ") + feedDays + Lang.t(" days"));
    }

    static String display(Crop c) {
        if (c.target == null) return Lang.t("No harvest check scheduled");
        if (c.snapshot == null || c.custom)
            return Lang.t("Harvest check · ") + c.target.format(DATE);
        return Lang.t("Harvest · ") + Plant.decode(c.snapshot).plan.dates(c.planted);
    }

    static boolean conflicts(String a, String b) {
        try {
            String[] x = a.split("[–-]"), y = b.split("[–-]");
            return Double.parseDouble(x[1]) < Double.parseDouble(y[0])
                    || Double.parseDouble(y[1]) < Double.parseDouble(x[0]);
        } catch (RuntimeException e) {
            return false;
        }
    }

    static String warning(Plant p, Tower t, long editing, PumpPlan pump) {
        return warning(p, t, editing, pump, false);
    }

    static String warning(Plant p, Tower t, long editing, PumpPlan pump, boolean demo) {
        StringBuilder msg = new StringBuilder();
        if (p.plan.tower == 2) msg.append(Lang.t("Marked unsuitable for towers. "));
        if (p.plan.pump > 0 && (!pump.enabled || p.plan.pump != pump.mode + 1))
            msg.append(Lang.t("Preferred pump plan differs from this tower. "));
        boolean mixed = false;
        for (Crop c : t.crops) {
            if (c.id == editing) continue;
            Plant other = c.snapshot == null ? null : Plant.decode(c.snapshot);
            if (other != null && p.id == other.id
                    || other == null && p.name.equalsIgnoreCase(c.name)) continue;
            mixed = true;
            if (other != null && conflicts(p.ec, other.ec))
                msg.append(Lang.t("EC ranges do not overlap with ") + Lang.crop(c.name) + ". ");
        }
        if (mixed)
            msg.append(
                    Lang.t("Mixed tower. Check that all crops can share the pump and nutrients. "));
        if (!t.product.isEmpty())
            msg.append(
                    Lang.t("Shared feed · ")
                            + Lang.sample(demo, t.product)
                            + " "
                            + Lang.sample(demo, t.dose)
                            + ". ");
        if (msg.length() > 0) msg.append(Lang.t("Shared settings stay unchanged."));
        return msg.toString();
    }
}
