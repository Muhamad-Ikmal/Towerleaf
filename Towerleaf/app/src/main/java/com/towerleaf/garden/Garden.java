package com.towerleaf.garden;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Garden rules kept independent of the Android UI and database. */
final class Garden {
    static final class Crop {
        long id;
        String name;
        int count;
        LocalDate planted, target;
        String snapshot;
        boolean custom;

        Crop(long id, String name, int count, LocalDate planted, LocalDate target) {
            if (name.trim().isEmpty() || count < 1 || (target != null && target.isBefore(planted)))
                throw new IllegalArgumentException("Check your crop name, plant count and dates.");
            this.id = id;
            this.name = name;
            this.count = count;
            this.planted = planted;
            this.target = target;
        }
    }

    static final class Tower {
        long id;
        int capacity, art;
        String name;
        String waterTime = "08:00", cool = "", warm = "", hot = "";
        String product = "", dose = "", feedTime = "17:00";
        int interval = 7;
        LocalDate firstFeed = LocalDate.now(), waterDone, feedDone;
        List<Crop> crops = new ArrayList<>();

        Tower(long id, String name, int capacity, int art) {
            this.id = id;
            this.name = name;
            this.capacity = capacity;
            this.art = art;
        }

        int used() {
            int count = 0;
            for (Crop c : crops) count += c.count;
            return count;
        }

        int free() {
            return capacity - used();
        }

        void checkSpace(int quantity, int replacing) {
            if (quantity < 1 || quantity > free() + replacing)
                throw new IllegalArgumentException(
                        "You can use up to " + (free() + replacing) + " slots.");
        }

        long daysToHarvest(LocalDate now) {
            long days = Long.MAX_VALUE;
            for (Crop c : crops)
                if (c.target != null) days = Math.min(days, ChronoUnit.DAYS.between(now, c.target));
            return days;
        }

        String litres(Double temp) {
            if (temp == null || !Double.isFinite(temp)) return "";
            return temp < 25 ? cool : temp < 32 ? warm : hot;
        }

        LocalDate nextFeed() {
            return feedDone == null ? firstFeed : feedDone.plusDays(interval);
        }

        boolean showFeed(LocalDate now) {
            return used() > 0
                    && !product.isEmpty()
                    && (now.equals(feedDone) || !now.isBefore(nextFeed()));
        }

        void markFeed(LocalDate now) {
            if (now.equals(feedDone)) {
                feedDone = null;
            } else {
                firstFeed = nextFeed();
                feedDone = now;
            }
        }
    }

    static ZonedDateTime nextAlarm(ZonedDateTime now, LocalTime time) {
        ZonedDateTime candidate = now.toLocalDate().atTime(time).atZone(now.getZone());
        if (candidate.isAfter(now)) return candidate;
        return now.toLocalDate().plusDays(1).atTime(time).atZone(now.getZone());
    }

    static String countdown(long days) {
        if (days == Long.MAX_VALUE) return "Ready to plant";
        if (days <= 0) return "Harvest check due";
        return "Harvest in " + days + (days == 1 ? " day" : " days");
    }
}
