package com.towerleaf.garden;

import static org.junit.Assert.*;

import android.app.*;
import android.content.Context;
import android.view.*;
import android.widget.*;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

import java.time.LocalDate;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AndroidTest {
    private View get(View root, String label) {
        if (root instanceof TextView && ((TextView) root).getText().toString().equals(label))
            return root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View child = get(g.getChildAt(i), label);
                if (child != null) return child;
            }
        }
        return null;
    }

    @Test
    public void opensAllTabsAndTowerDetails() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            View root = ctrl.get().getWindow().getDecorView();
            assertNotNull(get(root, "Garden overview"));
            get(root, "View  ›").performClick();
            assertNotNull(get(root, "Shared reservoir"));
            get(root, "Daily care").performClick();
            assertNotNull(get(root, "Today’s checklist"));
            get(root, "Harvests").performClick();
            assertNotNull(get(root, "Harvest history"));
            get(root, "Open my garden").performClick();
            assertNull(get(root, "Tower 01"));
        }
    }

    @Test
    public void harvestPersistsAndDoesNotChangePersonalGarden() {
        Context context = RuntimeEnvironment.getApplication();
        try (GardenStore sample = new GardenStore(context, true)) {
            sample.resetDemo();
            Garden.Tower t = sample.towers().get(2);
            assertEquals(12, t.free());
            sample.finish(t, null, true);
        }
        try (GardenStore sample = new GardenStore(context, true);
                GardenStore personal = new GardenStore(context, false)) {
            assertEquals(24, sample.towers().get(2).free());
            assertEquals(1, sample.history().size());
            assertEquals("12", sample.history().get(0)[1]);
            assertEquals(0, personal.history().size());
            assertTrue(personal.towers().isEmpty());
        }
    }

    @Test
    public void partialHarvestAndCapacityCheck() {
        LocalDate now = LocalDate.now();
        try (GardenStore store = new GardenStore(RuntimeEnvironment.getApplication(), false)) {
            Garden.Tower t = new Garden.Tower(0, "Balcony", 7, 0);
            store.save(t);
            store.saveCrop(t, new Garden.Crop(0, "Basil", 4, now, now));
            store.saveCrop(t, new Garden.Crop(0, "Mint", 3, now, now.plusDays(1)));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> store.saveCrop(t, new Garden.Crop(0, "Extra", 1, now, now)));
            Garden.Tower full = store.towers().get(0);
            store.finish(full, full.crops.get(0), true);
            Garden.Tower result = store.towers().get(0);
            assertEquals("Mint", result.crops.get(0).name);
            assertEquals(4, result.free());
            assertEquals(1, store.history().size());
        }
    }

    @Test
    public void alarmCanBeSetAndCancelled() {
        Context c = RuntimeEnvironment.getApplication();
        AlarmManager manager = c.getSystemService(AlarmManager.class);
        Reminder.set(c, "08:00");
        assertEquals(1, Shadows.shadowOf(manager).getScheduledAlarms().size());
        Reminder.set(c, "");
        assertTrue(Shadows.shadowOf(manager).getScheduledAlarms().isEmpty());
    }
}
