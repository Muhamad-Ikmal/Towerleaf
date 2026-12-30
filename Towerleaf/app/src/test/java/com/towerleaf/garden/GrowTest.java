package com.towerleaf.garden;

import static com.towerleaf.garden.PlantTest.get;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import java.time.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class GrowTest {
    final Context app = RuntimeEnvironment.getApplication();
    final LocalDate today = LocalDate.now();

    @Test
    public void presetTotalsAndBoundaries() {
        PumpPlan p = new PumpPlan();
        p.watts = 25;
        int[] expected = {420, 540, 360};
        for (int i = 0; i < 3; i++) {
            p.preset(i);
            p.validate();
            assertEquals(expected[i], p.minutes());
            assertTrue(p.isOn(420));
            assertTrue(p.isOn(1140));
            assertFalse(p.isOn(419));
            assertFalse(p.isOn(1139));
        }
        p.preset(1);
        assertEquals(.225, p.kwh(), .00001);
        assertEquals(15, p.untilChange(420));
        assertFalse(p.isOn(435));
        assertEquals(1, p.untilChange(1439));
        assertTrue(p.isOn(0));
        p.preset(0);
        assertTrue(p.isOn(465));
        assertFalse(p.isOn(464));
    }

    @Test
    public void customSplitsAndMidnight() {
        PumpPlan p = new PumpPlan();
        p.mode = 3;
        p.day = 403;
        p.night = 1151;
        p.on = 17;
        p.off = 26;
        p.nightOn = 6;
        p.nightOff = 31;
        p.validate();
        int total = 0;
        for (int i = 0; i < 1440; i++) {
            if (p.isOn(i)) total++;
            int next = p.untilChange(i);
            assertTrue(next > 0);
            assertEquals(p.isOn(i), p.isOn(i + next - 1));
            assertNotEquals(p.isOn(i), p.isOn(i + next));
        }
        assertEquals(total, p.minutes());
        assertEquals(20, PumpPlan.runtime(50, 15, 30));
        p.night = p.day;
        assertThrows(IllegalArgumentException.class, p::validate);
    }

    @Test
    public void maintenanceAndCascade() {
        try (GardenStore db = new GardenStore(app, false)) {
            Garden.Tower t = new Garden.Tower(0, "Mini", 8, 0);
            db.save(t);
            PumpPlan p = db.pump(t.id);
            p.enabled = true;
            p.preset(1);
            p.completed[1] = today;
            db.savePlan(t.id, p);
            PumpPlan copy = db.pump(t.id);
            assertTrue(copy.enabled);
            assertEquals(540, copy.minutes());
            assertFalse(copy.due(1, today.plusDays(6)));
            assertTrue(copy.due(1, today.plusDays(7)));
            assertFalse(copy.due(2, today));
            db.deleteEmpty(t);
            assertFalse(db.pump(t.id).enabled);
        }
    }

    @Test
    public void soilCheckAndFeedAreIndependent() {
        Pot p = new Pot();
        p.checkDays = 4;
        p.watered(today.minusDays(4));
        p.moist(today);
        assertEquals(today.minusDays(4), p.lastWater);
        assertEquals(today.plusDays(1), p.check);
        assertFalse(p.due(today, 0));
        p.snooze(2000);
        assertFalse(p.due(today.plusDays(1), 7201999));
        assertTrue(p.due(today.plusDays(1), 7202000));
        p.watered(today);
        assertEquals(0, p.later);
        assertEquals(today.plusDays(4), p.check);
        p.food = "Label";
        p.feed = today;
        assertTrue(p.feedDue(today));
        p.fed(today);
        assertFalse(p.feedDue(today));
        assertEquals(today.plusDays(14), p.feed);
    }

    @Test
    public void potPersistenceAndHarvest() {
        Pot p = new Pot();
        p.name = "Blue pot";
        p.plant = "Cucumber";
        p.profile = new PlantIndex(app).match("Timun").plant;
        try (GardenStore db = new GardenStore(app, false)) {
            db.savePot(p);
        }
        try (GardenStore db = new GardenStore(app, false);
                GardenStore demo = new GardenStore(app, true)) {
            demo.resetDemo();
            assertEquals(2, demo.pots().size());
            Pot stored = db.pots().get(0);
            assertEquals(p.profile.id, stored.profile.id);
            assertTrue(db.towers().isEmpty());
            Pot dup = Pot.read(0, p.encode());
            assertThrows(IllegalArgumentException.class, () -> db.savePot(dup));
            db.finishPot(stored, true);
            db.finishPot(stored, true);
            assertEquals(1, db.history().size());
            assertEquals("Pot · Blue pot", db.history().get(0)[2]);
            assertTrue(db.pots().isEmpty());
        }
    }

    @Test
    public void postponedAlarmAndCancellation() {
        AlarmManager alarm = app.getSystemService(AlarmManager.class);
        try (GardenStore demo = new GardenStore(app, true)) {
            Pot p = demo.pots().get(0);
            p.snooze(System.currentTimeMillis());
            demo.savePot(p);
            Reminder.set(app, "08:30");
            assertEquals(2, Shadows.shadowOf(alarm).getScheduledAlarms().size());
            p.moist(today);
            demo.savePot(p);
            Reminder.scheduleLater(app);
            assertEquals(1, Shadows.shadowOf(alarm).getScheduledAlarms().size());
            Reminder.set(app, "");
            assertTrue(Shadows.shadowOf(alarm).getScheduledAlarms().isEmpty());
        }
    }

    private AlertDialog dialog() {
        return ShadowAlertDialog.getLatestAlertDialog();
    }

    private void option(int i) {
        ListView list = dialog().getListView();
        list.performItemClick(null, i, i);
    }

    private void click(View root, String label) {
        View button = get(root, label);
        assertNotNull(label, button);
        button.performClick();
    }

    private EditText firstField(View v) {
        if (v instanceof EditText e) return e;
        if (v instanceof ViewGroup g)
            for (int i = 0; i < g.getChildCount(); i++) {
                EditText e = firstField(g.getChildAt(i));
                if (e != null) return e;
            }
        return null;
    }

    @Test
    public void changeTimerAndCheckSoil() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            View root = a.getWindow().getDecorView();
            click(root, "View  ›");
            click(root, "Edit pump schedule");
            option(1);
            dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertEquals(1, a.store.pump(1).mode);
            click(root, "Garden");
            click(root, "My Pots");
            click(root, "Still moist");
            assertEquals(today.plusDays(1), a.store.pots().get(0).check);
            click(root, "Daily care");
            assertNotNull(get(root, "Pot care"));
            assertNotNull(get(root, "Check pump & water flow"));
        }
    }

    @Test
    public void addFromLibraryToPot() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            View root = a.getWindow().getDecorView();
            click(root, "Plant");
            click(root, "Kangkung");
            click(root, "Show details");
            click(dialog().getWindow().getDecorView(), "Add to pot");
            firstField(dialog().getWindow().getDecorView()).setText("Window 2");
            dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertEquals("Water spinach", a.store.pots().get(0).plant);
            assertNotNull(get(root, "Window 2 · Outdoors"));
            click(root, "Watered");
            assertEquals(today, a.store.pots().get(0).lastWater);
        }
    }

    @Test
    public void addFromLibraryToTower() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            View root = a.getWindow().getDecorView();
            click(root, "Plant");
            click(root, "Kangkung");
            click(root, "Show details");
            click(dialog().getWindow().getDecorView(), "Add to tower");
            option(0);
            dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertEquals(19, a.store.towers().get(0).used());
            assertNotNull(get(root, "Water spinach × 1"));
        }
    }

    @Test
    public void migrationRetainsTowerCrops() {
        try (GardenStore original = new GardenStore(app, false)) {
            Garden.Tower t = new Garden.Tower(0, "My old tower", 18, 0);
            original.save(t);
            original.saveCrop(t, new Garden.Crop(0, "Parsley", 3, today, today.plusDays(12)));
            var db = original.getWritableDatabase();
            db.execSQL("DROP TABLE pots");
            db.execSQL("DROP TABLE pumps");
            db.setVersion(1);
        }
        try (GardenStore current = new GardenStore(app, false)) {
            assertEquals(15, current.towers().get(0).free());
            assertTrue(current.pots().isEmpty());
            assertFalse(current.pump(1).enabled);
        }
    }

    @Test
    public void editAndDeletePotFromDashboard() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            View root = a.getWindow().getDecorView();
            click(root, "My Pots");
            click(root, "View pot");
            dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            firstField(dialog().getWindow().getDecorView()).setText("Back patio");
            dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertEquals("Back patio", a.store.pots().get(0).name);
            click(root, "View pot");
            click(dialog().getWindow().getDecorView(), "Delete pot");
            dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(1, a.store.pots().size());
            assertTrue(a.store.history().isEmpty());
        }
    }
}
