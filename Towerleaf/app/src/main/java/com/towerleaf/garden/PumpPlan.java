package com.towerleaf.garden;

import org.json.*;

import java.time.*;
import java.util.Locale;

/** A wall-clock prediction only. Each window starts with its own ON period. */
final class PumpPlan {
    static final String[] MODES = {"Standard", "Hot sun", "Seedling", "Custom"};
    static final String[] TASKS = {
        "Check pump & water flow", "Inspect roots", "Check pH & EC", "Clean reservoir"
    };
    int mode, day = 420, night = 1140, on = 15, off = 30, nightOn = 15, nightOff = 45, watts;
    int[] intervals = {1, 7, 0, 0};
    LocalDate[] completed = new LocalDate[4];
    LocalDate started = LocalDate.now();
    boolean enabled;

    void preset(int m) {
        mode = m;
        if (m == 3) return;
        day = 420;
        night = 1140;
        on = m == 2 ? 5 : 15;
        off = m == 0 ? 30 : 15;
        nightOn = m == 2 ? 5 : 15;
        nightOff = m == 2 ? 15 : 45;
    }

    void validate() {
        if (day < 0 || night < 0 || day >= night || night >= 1440)
            throw new IllegalArgumentException(
                    Lang.t("Choose a day start earlier than the night start."));
        for (int v : new int[] {on, off, nightOn, nightOff})
            if (v < 1 || v > 720)
                throw new IllegalArgumentException(Lang.t("Each interval needs 1 to 720 minutes."));
        if (on >= night - day || nightOn >= 1440 - night + day)
            throw new IllegalArgumentException(
                    Lang.t("Each time window needs room for an ON and an OFF period."));
        if (watts < 0 || watts > 9999)
            throw new IllegalArgumentException(Lang.t("Check the pump power."));
    }

    boolean isOn(int minute) {
        minute = Math.floorMod(minute, 1440);
        if (minute >= day && minute < night) return (minute - day) % (on + off) < on;
        return Math.floorMod(minute - night, 1440) % (nightOn + nightOff) < nightOn;
    }

    int untilChange(int minute) {
        boolean state = isOn(minute);
        for (int i = 1; i <= 1440; i++) if (isOn(minute + i) != state) return i;
        return 0;
    }

    static int runtime(int duration, int on, int off) {
        return duration / (on + off) * on + Math.min(on, duration % (on + off));
    }

    int minutes() {
        return runtime(night - day, on, off) + runtime(1440 - night + day, nightOn, nightOff);
    }

    String daily() {
        int m = minutes();
        return (m >= 60 ? m / 60 + Lang.t(" h") : "")
                + (m % 60 == 0 ? "" : (m < 60 ? "" : " ") + m % 60 + Lang.t(" min"));
    }

    double kwh() {
        return minutes() * watts / 60000.0;
    }

    static String clock(int minute) {
        return String.format(
                Locale.ROOT,
                "%02d:%02d",
                Math.floorMod(minute, 1440) / 60,
                Math.floorMod(minute, 60));
    }

    boolean due(int i, LocalDate date) {
        return intervals[i] > 0
                && (completed[i] == null || !date.isBefore(completed[i].plusDays(intervals[i])));
    }

    String encode() {
        JSONArray a =
                new JSONArray()
                        .put(mode)
                        .put(day)
                        .put(night)
                        .put(on)
                        .put(off)
                        .put(nightOn)
                        .put(nightOff)
                        .put(watts)
                        .put(enabled)
                        .put(started.toString());
        for (int i = 0; i < 4; i++)
            a.put(intervals[i]).put(completed[i] == null ? "" : completed[i].toString());
        return a.toString();
    }

    static PumpPlan read(String text) {
        PumpPlan p = new PumpPlan();
        if (text == null) return p;
        try {
            JSONArray a = new JSONArray(text);
            p.mode = a.getInt(0);
            p.day = a.getInt(1);
            p.night = a.getInt(2);
            p.on = a.getInt(3);
            p.off = a.getInt(4);
            p.nightOn = a.getInt(5);
            p.nightOff = a.getInt(6);
            p.watts = a.getInt(7);
            p.enabled = a.getBoolean(8);
            p.started = LocalDate.parse(a.getString(9));
            for (int i = 0; i < 4; i++) {
                p.intervals[i] = a.getInt(10 + 2 * i);
                String date = a.getString(11 + 2 * i);
                if (!date.isEmpty()) p.completed[i] = LocalDate.parse(date);
            }
            p.validate();
            return p;
        } catch (JSONException bad) {
            throw new IllegalStateException(bad);
        }
    }
}
