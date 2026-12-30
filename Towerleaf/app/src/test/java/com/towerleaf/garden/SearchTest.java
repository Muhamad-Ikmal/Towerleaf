package com.towerleaf.garden;

import static com.towerleaf.garden.PlantTest.get;

import static org.junit.Assert.*;

import android.content.Context;
import android.view.*;
import android.widget.*;

import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SearchTest {
    final Context app = RuntimeEnvironment.getApplication();
    final PlantIndex index = new PlantIndex(app);

    void check(String query, long id) {
        assertTrue(
                "Missing " + query + " for " + id,
                index.names.exact(query).stream().anyMatch(p -> p.id == id));
    }

    @Test
    public void allBundledAliasesAndLabels() throws Exception {
        assertEquals(199, index.directory().size());
        for (String file : new String[] {"names.tsv", "plants.tsv"})
            try (BufferedReader in =
                    new BufferedReader(
                            new InputStreamReader(
                                    app.getAssets().open(file), StandardCharsets.UTF_8))) {
                String row;
                while ((row = in.readLine()) != null) {
                    String[] f = row.split("\t", -1);
                    boolean main = file.startsWith("plants");
                    long id = Long.parseLong(f[main ? 6 : 0]);
                    for (int j = main ? 0 : 1; j <= (main ? 2 : 6); j++)
                        for (String term : f[j].split("\\|")) if (!term.isEmpty()) check(term, id);
                }
            }
        for (String tag : Lang.TAGS) {
            app.getSharedPreferences("settings", 0).edit().putString("language", tag).commit();
            Lang.wrap(app);
            for (Plant p : index.directory()) check(Lang.crop(p.name), p.id);
        }
    }

    @Test
    public void localSpellingAndLanguageIndependentIdentity() {
        for (String s :
                new String[] {
                    "  POKOK  LADA-HITAM ",
                    "lada hitam",
                    "black pepper plant",
                    "Piper nigrum",
                    "黑胡椒",
                    "黑胡椒苗",
                    "மிளகு",
                    "கரு மிளகு",
                    "மிளகு செடி",
                    "milagu"
                }) check(s, 83583);
        for (String s :
                new String[] {
                    "daun kari",
                    "pokok daun kari",
                    "curry leaves",
                    "咖哩葉",
                    "கறிவேப்பிலை",
                    "Murraya koenigii",
                    "Bergera koenigii"
                }) check(s, 1579705);
        for (String s :
                new String[] {
                    "kangkung darat",
                    "kang-kung",
                    "SAYUR KANGKUNG",
                    "நீர்க் கீரை",
                    "空心菜",
                    "water spinach"
                }) check(s, 164077);
        assertEquals("Allium fistulosum", index.names.exact("pokok daun bawang").get(0).scientific);
        assertEquals("Pandanus amaryllifolius", index.names.exact("daun pandan").get(0).scientific);
        assertEquals("Zingiber officinale", index.names.exact("姜").get(0).scientific);
        assertNotEquals(NameSearch.fold("புலி"), NameSearch.fold("புளி"));
        assertEquals("Spinach", index.match("epinard").plant.name);
        assertTrue(index.names.exact("sawi").size() >= 3);
        assertTrue(index.names.exact("cili padi").size() >= 2);
        assertTrue(index.names.exact("薄荷").size() >= 2);
        assertEquals(0, index.match("lada hitam").plant.plan.min);
    }

    @Test
    public void typoAndPrefixNeedConfirmation() {
        for (String[] pair :
                new String[][] {
                    {"kangknug", "Water spinach"},
                    {"pandan wngi", "Fragrant pandan"},
                    {"seria", "Lemongrass"},
                    {"letttuce", "Lettuce"},
                    {"黑胡淑", "Black pepper"},
                    {"தக்காள", "Tomato"},
                    {"limau", "Key lime"},
                    {"空心", "Water spinach"}
                }) {
            assertFalse(pair[0], index.match(pair[0]).exact);
            assertTrue(
                    pair[0],
                    index.names.suggest(pair[0], 4).stream()
                            .anyMatch(h -> h.plant.name.equals(pair[1])));
        }
        assertTrue(index.names.suggest("limau", 12).size() >= 7);
        for (String q :
                new String[] {
                    "laptop",
                    "kereta",
                    "chair",
                    "手机",
                    "கணினி",
                    "1234",
                    "pokok",
                    "pokok kereta",
                    "http://x",
                    "🐈",
                    "dog",
                    "!!!",
                    ""
                }) {
            assertTrue(q, index.names.exact(q).isEmpty());
        }
    }

    @Test
    public void allNamesOnlineStillRequiresExactActivePlants() throws Exception {
        JSONObject alias = new JSONObject().put("name", "Bunga tempatan").put("is_valid", true);
        JSONObject taxon =
                new JSONObject()
                        .put("id", 9234)
                        .put("rank", "species")
                        .put("is_active", true)
                        .put("iconic_taxon_id", 47126)
                        .put("name", "Example plant")
                        .put("names", new JSONArray().put(alias));
        JSONObject response = new JSONObject().put("results", new JSONArray().put(taxon));
        assertEquals(1, index.parse("bunga-tempatan", response).size());
        assertTrue(index.parse("Bunga", response).isEmpty());
        alias.put("is_valid", false);
        assertTrue(index.parse("Bunga tempatan", response).isEmpty());
        alias.put("is_valid", true);
        taxon.put("iconic_taxon_id", 1);
        assertTrue(index.parse("Bunga tempatan", response).isEmpty());
    }

    private EditText input(View v) {
        if (v instanceof EditText e) return e;
        if (v instanceof ViewGroup g)
            for (int i = 0; i < g.getChildCount(); i++) {
                EditText e = input(g.getChildAt(i));
                if (e != null) return e;
            }
        return null;
    }

    @Test
    public void typeSelectSaveFindAcrossLanguages() throws Exception {
        String[] q = {"limau", "cili", "空心", "தக்காள"};
        for (int i = 0; i < 4; i++) {
            app.getSharedPreferences("settings", 0)
                    .edit()
                    .putString("language", Lang.TAGS[i])
                    .commit();
            try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
                MainActivity a = ctrl.get();
                a.go(3);
                View root = a.findViewById(android.R.id.content);
                EditText search = input(root);
                search.setText(q[i]);
                assertNotNull(get(root, Lang.t("Suggested plants")));
                new PreviewTest().render(root, "Find-" + i + ".png");
                if (i == 1) {
                    search.setText("kangknug");
                    View item = get(root, "Ipomoea aquatica");
                    assertNotNull(item);
                    assertTrue(((View) item.getParent()).performClick());
                    assertNotNull(get(root, Lang.t("Search result")));
                    get(root, Lang.t("Add")).performClick();
                    assertEquals(1, a.plants.choices().size());
                    Plant p = a.plants.choices().get(0);
                    assertEquals(164077, p.id);
                    assertTrue(a.plants.matches(p, "空心"));
                    assertTrue(a.plants.matches(p, "kang kung"));
                    assertTrue(a.plants.matches(p, "நீர்க்"));
                    search.setText("பாக் சோய்");
                    get(root, Lang.t("Search")).performClick();
                    assertNotNull(get(root, "Brassica rapa chinensis"));
                }
                if (i == 2) {
                    search.setText("kangkung darat");
                    get(root, Lang.t("Search")).performClick();
                    assertNotNull(get(root, Lang.t("Saved ✓")));
                }
            }
        }
    }
}
