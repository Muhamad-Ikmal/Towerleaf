package com.towerleaf.garden;

import static com.towerleaf.garden.Garden.*;

import static org.junit.Assert.*;

import org.junit.Test;

import java.time.*;

public class GardenTest {
    private final LocalDate today = LocalDate.of(2026, 12, 29);
    private final Tower tower = new Tower(1, "Test", 12, 1);

    @Test
    public void capacityCountsAllBatchesAndAllowsEdits() {
        tower.crops.add(new Crop(1, "Basil", 5, today, today));
        tower.crops.add(new Crop(2, "Mint", 7, today, today.plusDays(1)));
        assertEquals(0, tower.free());
        assertThrows(IllegalArgumentException.class, () -> tower.checkSpace(1, 0));
        tower.checkSpace(5, 5);
        assertThrows(IllegalArgumentException.class, () -> tower.checkSpace(6, 5));
    }

    @Test
    public void rejectsInvalidCrops() {
        assertThrows(IllegalArgumentException.class, () -> new Crop(1, "", 1, today, today));
        assertThrows(IllegalArgumentException.class, () -> new Crop(1, "Basil", 0, today, today));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Crop(1, "Mint", 5, today, today.minusDays(1)));
    }

    @Test
    public void volumesFollowTemperature() {
        tower.cool = "0.5";
        tower.warm = "1";
        tower.hot = "1.5";
        assertEquals("", tower.litres(null));
        assertEquals("0.5", tower.litres(24.9));
        assertEquals("1", tower.litres(25.0));
        assertEquals("1", tower.litres(31.9));
        assertEquals("1.5", tower.litres(32.0));
    }

    @Test
    public void earliestHarvestWins() {
        assertEquals("Ready to plant", countdown(tower.daysToHarvest(today)));
        tower.crops.add(new Crop(1, "Basil", 3, today, today.plusDays(9)));
        tower.crops.add(new Crop(2, "Mint", 3, today, today.plusDays(5)));
        assertEquals(5, tower.daysToHarvest(today));
        assertEquals("Harvest check due", countdown(tower.daysToHarvest(today.plusDays(5))));
    }

    @Test
    public void feedingCanBeUndoneAndRecursFromCompletion() {
        tower.firstFeed = today.minusDays(2);
        tower.interval = 7;
        tower.product = "Demo";
        assertFalse(tower.showFeed(today));
        tower.crops.add(new Crop(1, "Basil", 3, today, today.plusDays(9)));
        assertTrue(tower.showFeed(today));
        tower.markFeed(today);
        assertEquals(today.plusDays(7), tower.nextFeed());
        assertFalse(tower.showFeed(today.plusDays(1)));
        tower.markFeed(today);
        assertEquals(today.minusDays(2), tower.nextFeed());
        tower.markFeed(today);
        tower.markFeed(today.plusDays(8));
        assertEquals(today.plusDays(15), tower.nextFeed());
    }

    @Test
    public void notificationRollsOverToTomorrow() {
        ZonedDateTime noon = today.atTime(12, 0).atZone(ZoneId.of("Asia/Kuala_Lumpur"));
        assertEquals(noon.plusHours(20), nextAlarm(noon, LocalTime.of(8, 0)));
        assertEquals(noon.plusHours(1), nextAlarm(noon, LocalTime.of(13, 0)));
    }
}
