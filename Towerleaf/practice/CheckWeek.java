package com.towerleaf.garden;

import java.time.LocalDate;

/** Run after completing the TODO. These checks include both ends of the week. */
public class CheckWeek {
    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 12, 29);
        Garden.Tower tower = new Garden.Tower(1, "Window", 24, 0);
        check(tower, today, 0, "empty tower");
        int[] offsets = {-1, 0, 6, 7};
        int[] amounts = {1, 2, 4, 8};
        int[] totals = {0, 2, 6, 6};
        for (int i = 0; i < offsets.length; i++) {
            TowerLab.add(tower, new Garden.Crop(i + 1, "Batch " + i, amounts[i],
                    today.minusDays(30), today.plusDays(offsets[i])));
            check(tower, today, totals[i], "adding a batch for day " + offsets[i]);
        }
        System.out.println("Passed all 5 checks, including the new year boundary.");
    }

    private static void check(Garden.Tower tower, LocalDate day, int expected, String scenario) {
        int actual = TowerLab.dueThisWeek(tower, day);
        if (actual != expected) {
            throw new AssertionError(scenario + " expected " + expected + " but got " + actual);
        }
    }
}
