package com.towerleaf.garden;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * A tiny console experiment using the Android project's real Garden.java.
 * From the root of the extracted project, run practice/run.cmd or sh practice/run.sh.
 * You only need Java 21. No phone, GPS, internet or database is used.
 */
public final class TowerLab {
    public static void main(String[] args) {
        // Fix "today" so the example gives the same results every time.
        LocalDate today = LocalDate.of(2026, 12, 29);
        // Constructor arguments: database ID, display name, total pockets, artwork index.
        Garden.Tower tower = new Garden.Tower(1, "Balcony", 24, 0);

        // A Crop is a batch. Ten basil plants occupy ten slots, but only one list entry.
        Garden.Crop basil = new Garden.Crop(1, "Basil", 10, today.minusDays(23), today.plusDays(2));
        Garden.Crop mint = new Garden.Crop(2, "Mint", 8, today.minusDays(18), today.plusDays(8));
        add(tower, basil);
        add(tower, mint);
        System.out.println("Batches = " + tower.crops.size());
        System.out.println("Plants = " + tower.used());
        System.out.println("Free slots = " + tower.free());
        System.out.println(Garden.countdown(tower.daysToHarvest(today)));

        // Predict the answer before changing 7 to 6. This only checks capacity.
        // No plants have been added by checkSpace().
        try {
            tower.checkSpace(7, 0);
            System.out.println("The new batch would fit.");
        } catch (IllegalArgumentException ex) {
            System.out.println("Blocked. " + ex.getMessage());
        }

        // The demo volumes are fictional. These are strings used for display.
        tower.cool = "0.7";
        tower.warm = "1.0";
        tower.hot = "1.5";
        System.out.println("At 29 C the example plan shows " + tower.litres(29.0) + " L");
        System.out.println("At 34 C the example plan shows " + tower.litres(34.0) + " L");

        // This is the extension exercise. The starter prints 0 until you implement it.
        System.out.println("Plants due in the next 7 days = " + dueThisWeek(tower, today));

        // The console has no database. Removing one batch demonstrates the arithmetic.
        // On the phone, GardenStore.finish() also saves history inside a transaction.
        tower.crops.remove(basil);
        System.out.println("Free after harvesting basil = " + tower.free());
        tower.crops.clear();
        System.out.println("Free after a full reset = " + tower.free());
    }

    static void add(Garden.Tower tower, Garden.Crop crop) {
        tower.checkSpace(crop.count, 0);
        tower.crops.add(crop);
    }

    static int dueThisWeek(Garden.Tower tower, LocalDate today) {
        int total = 0;
        // TODO: loop over tower.crops. For each batch use
        // ChronoUnit.DAYS.between(today, crop.target).
        // Add crop.count only if the difference is 0 through 6 inclusive.
        return total;
    }
}
