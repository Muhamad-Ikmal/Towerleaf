package com.towerleaf.garden;

import org.json.*;

import java.time.*;

/** One soil container. A moisture check is separate from an actual watering. */
final class Pot {
    long id;
    String name = "",
            plant = "",
            size = "",
            soil = "",
            location = "Outdoors",
            water = "",
            food = "",
            notes = "";
    int checkDays = 1, feedDays = 14;
    LocalDate planted = LocalDate.now(),
            check = planted,
            lastWater,
            harvest,
            feed = planted.plusDays(14),
            lastFeed;
    long later;
    Plant profile;

    void apply(Plant chosen, LocalDate start) {
        boolean changed = profile == null || profile.id != chosen.id;
        if (changed) {
            lastWater = null;
            lastFeed = null;
            later = 0;
        }
        profile = Plant.decode(chosen.encode());
        plant = chosen.name;
        planted = start;
        Profile plan = chosen.plan;
        water = plan.soilWater;
        food = plan.soilFood;
        feedDays = plan.feedDays;
        if (changed || checkDays != plan.checkDays || check.isBefore(start)) {
            check = lastWater == null ? LocalDate.now() : lastWater.plusDays(plan.checkDays);
            if (check.isBefore(start)) check = start;
            later = 0;
        }
        checkDays = plan.checkDays;
        feed = (lastFeed == null ? start : lastFeed).plusDays(feedDays);
        harvest = plan.first(start);
    }

    boolean due(LocalDate today, long now) {
        return !today.isBefore(check) && now >= later;
    }

    void watered(LocalDate date) {
        lastWater = date;
        check = date.plusDays(checkDays);
        later = 0;
    }

    void moist(LocalDate date) {
        check = date.plusDays(1);
        later = 0;
    }

    void snooze(long now) {
        later = now + 7200000L;
    }

    boolean feedDue(LocalDate date) {
        return !food.isEmpty() && !date.isBefore(feed);
    }

    void fed(LocalDate date) {
        lastFeed = date;
        feed = date.plusDays(feedDays);
    }

    boolean harvestDue(LocalDate date) {
        return harvest != null && !date.isBefore(harvest);
    }

    static String date(LocalDate date) {
        return date == null ? "" : date.toString();
    }

    static LocalDate parse(String s) {
        return s.isEmpty() ? null : LocalDate.parse(s);
    }

    String encode() {
        return new JSONArray()
                .put(name)
                .put(plant)
                .put(size)
                .put(soil)
                .put(location)
                .put(water)
                .put(food)
                .put(notes)
                .put(checkDays)
                .put(feedDays)
                .put(date(planted))
                .put(date(check))
                .put(date(lastWater))
                .put(date(harvest))
                .put(date(feed))
                .put(date(lastFeed))
                .put(later)
                .put(profile == null ? "" : profile.encode())
                .toString();
    }

    static Pot read(long id, String text) {
        try {
            JSONArray a = new JSONArray(text);
            Pot p = new Pot();
            p.id = id;
            p.name = a.getString(0);
            p.plant = a.getString(1);
            p.size = a.getString(2);
            p.soil = a.getString(3);
            p.location = a.getString(4);
            p.water = a.getString(5);
            p.food = a.getString(6);
            p.notes = a.getString(7);
            p.checkDays = a.getInt(8);
            p.feedDays = a.getInt(9);
            p.planted = parse(a.getString(10));
            p.check = parse(a.getString(11));
            p.lastWater = parse(a.getString(12));
            p.harvest = parse(a.getString(13));
            p.feed = parse(a.getString(14));
            p.lastFeed = parse(a.getString(15));
            p.later = a.getLong(16);
            if (!a.getString(17).isEmpty()) p.profile = Plant.decode(a.getString(17));
            return p;
        } catch (JSONException bad) {
            throw new IllegalStateException(bad);
        }
    }
}
