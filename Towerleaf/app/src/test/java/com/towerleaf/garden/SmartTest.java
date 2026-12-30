package com.towerleaf.garden;

import static com.towerleaf.garden.Garden.*;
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
public class SmartTest {
    final Context app = RuntimeEnvironment.getApplication();
    PlantIndex index = new PlantIndex(app);
    Plant lettuce = index.match("Selada").plant;
    LocalDate today = LocalDate.now();

    private AlertDialog latest() {
        return ShadowAlertDialog.getLatestAlertDialog();
    }

    private Button save(PlantingForm form) {
        return form.f.dialog.getButton(AlertDialog.BUTTON_POSITIVE);
    }

    private View content() {
        return latest().getWindow().getDecorView();
    }

    private void click(View root, String text) {
        View v = get(root, text);
        assertNotNull(text, v);
        while (!v.isClickable()) v = (View) v.getParent();
        v.performClick();
    }

    private Tower tower(MainActivity a) {
        Tower t = new Tower(0, "Lada Hitam 2", 24, 0);
        a.store.save(t);
        return t;
    }

    @Test
    public void trustedRanges() {
        LocalDate dec = LocalDate.of(2026, 12, 30);
        assertEquals("24 Jan 2027 – 3 Feb 2027", lettuce.plan.dates(dec));
        assertEquals(2, lettuce.plan.stage);
        assertEquals("20 Jan 2027 – 29 Jan 2027", index.match("Kangkung").plant.plan.dates(dec));
        assertEquals("28 Feb 2027 – 15 Mar 2027", index.match("Tomato").plant.plan.dates(dec));
        assertNull(index.match("Spearmint").plant.plan.first(dec));
        for (Plant p : index.all()) p.plan.validate();
        lettuce.plan.min = 50;
        assertThrows(IllegalArgumentException.class, lettuce.plan::validate);
    }

    @Test
    public void capacityErrorsDateAndManualOverride() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            Tower t = tower(a);
            PlantingForm form = new PlantingForm(a, t, null, null, lettuce);
            form.show();
            assertNotNull(get(content(), "Max 24"));
            for (String text : new String[] {"", "0", "25", "9999999999999999"}) {
                form.count.setText(text);
                assertFalse(save(form).isEnabled());
            }
            form.count.setText("24");
            assertTrue(save(form).isEnabled());
            assertNotNull(get(content(), "Tower will be full"));
            LocalDate start = today.minusDays(7);
            form.date.setTag(start);
            form.date.setText(start.format(Views.DATE));
            assertNotNull(get(content(), lettuce.plan.dates(start)));
            form.auto.performClick();
            form.minimum.setText("40");
            assertFalse(save(form).isEnabled());
            form.maximum.setText("50");
            save(form).performClick();
            Tower stored = a.store.towers().get(3);
            assertEquals(0, stored.free());
            Crop batch = stored.crops.get(0);
            assertEquals(start.plusDays(40), batch.target);
            assertTrue(batch.custom);
            assertEquals(25, lettuce.plan.min);
            PlantingForm edit = new PlantingForm(a, stored, batch, null, null);
            edit.show();
            assertEquals(24, edit.capacity);
            assertTrue(save(edit).isEnabled());
            try (PlantLibrary library = new PlantLibrary(app)) {
                library.save(lettuce);
            }
            edit.auto.performClick();
            save(edit).performClick();
            Crop restored = a.store.towers().get(3).crops.get(0);
            assertFalse(restored.custom);
            assertEquals(start.plusDays(25), restored.target);
        }
    }

    @Test
    public void blackPepperHasNoMadeUpDate() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            Tower t = tower(a);
            Plant pepper = new Plant(888, "Black Pepper", "Piper nigrum");
            PlantingForm form = new PlantingForm(a, t, null, null, pepper);
            form.show();
            assertNotNull(get(content(), "No harvest reminder"));
            save(form).performClick();
            Tower stored = a.store.towers().get(3);
            assertNull(stored.crops.get(0).target);
            assertEquals(Long.MAX_VALUE, stored.daysToHarvest(today));
            a.go(2);
            assertNull(get(a.page, "Black Pepper × 1 · Lada Hitam 2"));
            Pot pot = new Pot();
            pot.apply(pepper, today);
            assertNull(pot.harvest);
        }
    }

    @Test
    public void pickByAliasAndApplySoilOnly() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup();
                PlantLibrary library = new PlantLibrary(app)) {
            MainActivity a = ctrl.get();
            lettuce.plan.soilWater = "Soil only";
            lettuce.plan.checkDays = 3;
            lettuce.plan.soilFood = "Product A";
            lettuce.plan.feedDays = 11;
            library.save(lettuce);
            assertTrue(a.plants.matches(lettuce, "Selada"));
            assertTrue(a.plants.matches(lettuce, "Lactuca"));
            PlantingForm form = new PlantingForm(a, null, null, null, null);
            form.show();
            form.name.setText("Patio");
            assertFalse(save(form).isEnabled());
            form.identity.performClick();
            click(content(), "Lettuce");
            assertEquals(lettuce.id, form.selected.id);
            assertNull(form.water);
            assertTrue(save(form).isEnabled());
            save(form).performClick();
            Pot pot = a.store.pots().get(0);
            assertEquals("Soil only", pot.water);
            assertEquals(3, pot.checkDays);
            assertEquals(today.plusDays(11), pot.feed);
            assertEquals(today.plusDays(25), pot.harvest);
            assertEquals("Product A", pot.food);
        }
    }

    @Test
    public void emptyPickerReturnsToDraft() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            Tower t = tower(a);
            PlantingForm form = new PlantingForm(a, t, null, null, null);
            form.show();
            form.count.setText("7");
            form.identity.performClick();
            latest().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            click(content(), "Kangkung");
            click(content(), "Add");
            assertEquals("Water spinach", form.selected.name);
            assertEquals("7", form.count.getText().toString());
            assertEquals(1, a.plants.choices().size());
            save(form).performClick();
            assertEquals(7, a.store.towers().get(3).used());
        }
    }

    @Test
    public void updatesAreOptionalAndSafe() {
        try (GardenStore db = new GardenStore(app, false);
                PlantLibrary library = new PlantLibrary(app)) {
            Tower t = new Tower(0, "Box", 8, 0);
            t.product = "Original";
            db.save(t);
            library.save(lettuce);
            for (int i = 0; i < 2; i++) {
                Crop c = new Crop(0, lettuce.name, 1, today, lettuce.plan.first(today));
                c.snapshot = lettuce.encode();
                c.custom = i == 1;
                db.saveCrop(t, c);
            }
            Pot p = new Pot();
            p.name = "Kitchen";
            p.apply(lettuce, today);
            db.savePot(p);
            lettuce.plan.min = 22;
            lettuce.plan.soilWater = "Updated";
            library.save(lettuce);
            LinkedPlants linked = new LinkedPlants();
            linked.visit(db, lettuce, false);
            assertEquals(1, linked.towers);
            assertEquals(1, linked.pots);
            assertEquals(1, linked.protectedCount);
            assertEquals(today.plusDays(25), db.pots().get(0).harvest);
            new LinkedPlants().visit(db, lettuce, true);
            library.remove(lettuce.id);
            assertEquals(today.plusDays(22), db.pots().get(0).harvest);
            assertEquals("Updated", db.pots().get(0).water);
            assertEquals("Original", db.towers().get(0).product);
            for (Crop batch : db.towers().get(0).crops)
                assertEquals(today.plusDays(batch.custom ? 25 : 22), batch.target);
        }
    }

    @Test
    public void warnForMixedReservoir() {
        Tower t = new Tower(1, "Box", 5, 0);
        Crop c = new Crop(1, "Lettuce", 1, today, null);
        c.snapshot = lettuce.encode();
        t.crops.add(c);
        Plant tomato = index.match("Tomato").plant;
        tomato.plan.pump = 2;
        String msg = Profile.warning(tomato, t, 0, new PumpPlan());
        assertTrue(msg.contains("EC ranges do not overlap"));
        assertTrue(msg.contains("Mixed tower"));
        assertTrue(msg.contains("pump plan differs"));
    }

    @Test
    public void editProfileThroughPlantingForm() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup();
                PlantLibrary library = new PlantLibrary(app)) {
            MainActivity a = ctrl.get();
            Plant pepper = new Plant(888, "Black Pepper", "Piper nigrum");
            library.save(pepper);
            PlantingForm form = new PlantingForm(a, tower(a), null, null, pepper);
            form.show();
            click(content(), "Edit plant information");
            for (String text : new String[] {"Earliest harvest (days)", "Latest harvest (days)"}) {
                TextView label = (TextView) get(content(), text);
                ((EditText) content().findViewById(label.getLabelFor()))
                        .setText(text.startsWith("Earliest") ? "90" : "95");
            }
            latest().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertEquals(90, form.selected.plan.min);
            assertEquals(95, library.list().get(0).plan.max);
            save(form).performClick();
            assertEquals(today.plusDays(90), a.store.towers().get(3).crops.get(0).target);
        }
    }

    @Test
    public void updateChoicePreservesOrRecalculates() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup();
                PlantLibrary library = new PlantLibrary(app)) {
            MainActivity a = ctrl.get();
            library.save(lettuce);
            Pot p = new Pot();
            p.name = "Test";
            p.apply(lettuce, today);
            a.store.savePot(p);
            for (int choice :
                    new int[] {AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_POSITIVE}) {
                a.plants.editSelected(library.list().get(0), plant -> {});
                TextView caption = (TextView) get(content(), "Earliest harvest (days)");
                ((EditText) content().findViewById(caption.getLabelFor()))
                        .setText(choice == -2 ? "21" : "23");
                latest().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                latest().getButton(choice).performClick();
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
                assertEquals(today.plusDays(choice == -2 ? 25 : 23), a.store.pots().get(0).harvest);
            }
        }
    }
}
