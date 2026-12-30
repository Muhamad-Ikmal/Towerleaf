package com.towerleaf.garden;

import static org.junit.Assert.*;

import android.app.*;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.view.*;
import android.widget.*;

import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import java.util.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class PlantTest {
    final Context context = RuntimeEnvironment.getApplication();
    final PlantIndex index = new PlantIndex(context);

    static View get(View root, String label) {
        if (root instanceof TextView text && text.getText().toString().equals(label)) return root;
        if (root instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) {
                View v = get(group.getChildAt(i), label);
                if (v != null) return v;
            }
        return null;
    }

    @Test
    public void multilingualAndBotanicalNames() throws Exception {
        for (String q :
                new String[] {
                    "Kangkung", "ipomoea   aquatica", "空心菜", "ผักบุ้ง", "Water spinach", "Rau muống"
                }) {
            PlantIndex.Match m = index.match(q);
            assertTrue(q, m.exact);
            assertEquals(164077, m.plant.id);
        }
        assertEquals(index.match("Selada").plant.id, index.match("Lactuca sativa").plant.id);
        assertEquals("Tomato", index.match("தக்காளி").plant.name);
        assertEquals("Spinach", index.match("ÉPINARD").plant.name);
        assertEquals("Pak choi", index.match("Brassica rapa subsp. chinensis").plant.name);
        assertEquals(18, index.all().size());
        for (Plant p : index.all()) {
            assertFalse(p.harvest.isEmpty());
            assertFalse(p.credit.isEmpty());
            try (var in = context.getAssets().open("plants/" + p.id + ".jpg")) {
                assertNotNull(BitmapFactory.decodeStream(in));
            }
        }
    }

    @Test
    public void predictionsNeedConfirmation() {
        var m = index.match("letttuce");
        assertFalse(m.exact);
        assertNotNull(m.plant);
        assertEquals("Lettuce", m.plant.name);
        for (String s : new String[] {"dog", "car", "laptop", "🌱", "1234", "", "http://bad.url"})
            assertFalse(index.match(s).exact);
    }

    @Test
    public void requiresActivePlantAndExactTerm() throws Exception {
        JSONArray a = new JSONArray();
        JSONObject doc = new JSONObject().put("results", a);
        JSONObject row =
                new JSONObject()
                        .put("id", 987)
                        .put("name", "Rosa")
                        .put("rank", "genus")
                        .put("iconic_taxon_id", 47126)
                        .put("is_active", true)
                        .put("matched_term", "Rose")
                        .put(
                                "default_photo",
                                new JSONObject()
                                        .put("license_code", "cc-by")
                                        .put(
                                                "medium_url",
                                                "https://static.inaturalist.org/photos/1/medium.jpg"));
        a.put(row);
        assertEquals(1, index.parse("rose", doc).size());
        assertFalse(index.parse("rosa", doc).get(0).url.isEmpty());
        assertTrue(index.parse("ros", doc).isEmpty());
        row.put("is_active", false);
        assertTrue(index.parse("rose", doc).isEmpty());
        row.put("is_active", true).put("iconic_taxon_id", 1).put("matched_term", "dog");
        assertTrue(index.parse("dog", doc).isEmpty());
        row.put("iconic_taxon_id", 47126).put("matched_term", "Dogwood");
        assertTrue(index.parse("dog", doc).isEmpty());
    }

    @Test
    public void calculationsStaySeparate() {
        assertTrue(Plant.waterPlan(20, 17.5).startsWith("2.5 L"));
        assertTrue(Plant.waterPlan(6, 6).startsWith("0 L"));
        assertTrue(Plant.foodPlan(12.5, 1.2).startsWith("15 mL"));
        assertThrows(IllegalArgumentException.class, () -> Plant.waterPlan(2, 3));
        assertThrows(IllegalArgumentException.class, () -> Plant.foodPlan(20, 0));
    }

    @Test
    public void libraryPersistsAndDeduplicates() {
        Plant p = index.match("Selada").plant;
        try (PlantLibrary db = new PlantLibrary(context)) {
            db.save(p);
            p.name = "Butterhead A";
            p.harvest = "Check Friday";
            db.save(p);
        }
        try (PlantLibrary db = new PlantLibrary(context)) {
            assertEquals(1, db.list().size());
            assertEquals("Check Friday", db.list().get(0).harvest);
            db.remove(p.id);
            assertTrue(db.list().isEmpty());
        }
    }

    @Test
    public void tabSearchDetailsEditAndDelete() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            View root = ctrl.get().getWindow().getDecorView();
            get(root, "Plant").performClick();
            get(root, "Kangkung").performClick();
            get(root, "Add").performClick();
            assertNotNull(get(root, "My plants  ·  1"));
            get(root, "Show details").performClick();
            AlertDialog detail = ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(get(detail.getWindow().getDecorView(), "21–30 days from sowing"));
            detail.dismiss();
            get(root, "Edit").performClick();
            AlertDialog edit = ShadowAlertDialog.getLatestAlertDialog();
            ((EditText) get(edit.getWindow().getDecorView(), "Water spinach"))
                    .setText("My kangkung");
            edit.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertNotNull(get(root, "My kangkung"));
            get(root, "Delete").performClick();
            ShadowAlertDialog.getLatestAlertDialog()
                    .getButton(AlertDialog.BUTTON_POSITIVE)
                    .performClick();
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertNotNull(get(root, "My plants  ·  0"));
        }
    }

    @Test
    public void aiIsBoundToOnePlantAndCannotOverrideItsName() throws Exception {
        Plant original = new Plant(777, "Sample", "Example name");
        JSONObject reply =
                new JSONObject()
                        .put("id", 777)
                        .put("scientific", original.scientific)
                        .put("name", "Laptop")
                        .put("water", "Measure the reservoir")
                        .put("food", "Check label")
                        .put("harvest", "Check after 35 days");
        Plant p = CareAI.parse(original, reply);
        assertEquals("Sample", p.name);
        assertTrue(Plant.decode(p.encode()).ai);
        assertFalse(original.ai);
        reply.put("food", "Add 20 mL");
        assertThrows(JSONException.class, () -> CareAI.parse(original, reply));
        reply.put("food", "Check label").put("id", 778);
        assertThrows(JSONException.class, () -> CareAI.parse(original, reply));
        assertThrows(
                IllegalArgumentException.class,
                () -> new CareAI("http://example.org", "a".repeat(32)));
    }

    @Test
    public void usesOnlyMatchingOpenFallbackPhoto() throws Exception {
        Plant p = new Plant(101, "Test", "Example name");
        JSONObject photo =
                new JSONObject()
                        .put("license_code", "cc-by")
                        .put("url", "https://static.inaturalist.org/photos/2/square.jpg");
        JSONObject taxon = new JSONObject().put("id", 102);
        JSONArray results =
                new JSONArray()
                        .put(
                                new JSONObject()
                                        .put("taxon", taxon)
                                        .put("photos", new JSONArray().put(photo)));
        PlantIndex.alternativePhoto(p, results);
        assertTrue(p.url.isEmpty());
        taxon.put("id", 101);
        PlantIndex.alternativePhoto(p, results);
        assertTrue(p.url.endsWith("/medium.jpg"));
    }
}
