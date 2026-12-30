package com.towerleaf.garden;

import static com.towerleaf.garden.PlantTest.get;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlertDialog;

import java.io.*;
import java.time.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LanguageTest {
    final Context app = RuntimeEnvironment.getApplication();

    private void set(int i) {
        app.getSharedPreferences("settings", 0).edit().putString("language", Lang.TAGS[i]).commit();
    }

    private void render(View page, String filename) throws Exception {
        int width = 780, height = 1688;
        page.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, width, height);
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        page.draw(new Canvas(b));
        try (var out = new FileOutputStream(new File("build", filename + ".png"))) {
            assertTrue(b.compress(Bitmap.CompressFormat.PNG, 100, out));
        }
        b.recycle();
    }

    @Test
    public void fourLanguagesAndData() throws Exception {
        String[] gardens = {"Garden overview", "Ringkasan kebun", "花园概览", "தோட்டக் கண்ணோட்டம்"};
        String[] plants = {"Water spinach", "Kangkung", "空心菜", "நீர்க்கீரை"};
        String[] select = {"Choose plant", "Pilih tanaman", "选择植物", "செடி தேர்வு"};
        String[] reminders = {
            "Time for a garden check", "Masa menyemak kebun", "该检查花园了", "தோட்டச் சோதனை நேரம்"
        };
        try (PlantLibrary lib = new PlantLibrary(app)) {
            Plant p = new PlantIndex(app).match("Kangkung").plant;
            p.plan.soilWater = "My 200 mL";
            lib.save(p);
            for (int i = 0; i < 4; i++) {
                set(i);
                try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
                    MainActivity a = ctrl.get();
                    View page = a.findViewById(android.R.id.content);
                    assertEquals(Lang.TAGS[i], Lang.locale.toLanguageTag());
                    assertNotNull(gardens[i], get(page, gardens[i]));
                    assertEquals(plants[i], Lang.crop(p.name));
                    assertEquals("Garden", Lang.crop("Garden"));
                    assertEquals("Save", Lang.note("Save"));
                    assertEquals("Save", Lang.keepNote("Save", "Save"));
                    assertEquals(select[i], Lang.t("Choose plant"));
                    assertEquals(reminders[i], Lang.t("Time for a garden check"));
                    assertEquals("My 200 mL", lib.list().get(0).plan.soilWater);
                    assertEquals("Water spinach", lib.list().get(0).name);
                    assertEquals("Water spinach", Lang.keep(plants[i], p.name));
                    assertEquals(21, lib.list().get(0).plan.min);
                    assertEquals(p.id, new PlantIndex(app).match(plants[i]).plant.id);
                    render(page, "Home-" + i);
                    a.go(1);
                    assertNotNull(get(page, Lang.t("Today’s checklist")));
                    a.go(2);
                    assertNotNull(get(page, Lang.t("Harvest history")));
                    a.go(3);
                    assertNotNull(get(page, Lang.t("Search")));
                    render(page, "Plants-" + i);
                    a.showPots();
                    render(page, "Pots-" + i);
                    var form = new PlantingForm(a, a.store.towers().get(0), null, null, p);
                    form.show();
                    form.count.setText("7");
                    assertFalse(form.f.dialog.getButton(-1).isEnabled());
                    form.count.setText("6");
                    assertTrue(form.f.dialog.getButton(-1).isEnabled());
                    render(form.f.dialog.getWindow().getDecorView(), "Add-" + i);
                    form.f.dialog.dismiss();
                }
            }
        }
    }

    @Test
    public void reminderReadsPreferenceWithoutOpeningActivity() {
        String[] expected = {
            "Demo garden check", "Semakan kebun demo", "示例花园检查", "மாதிரித் தோட்டச் சோதனை"
        };
        Shadows.shadowOf((Application) app)
                .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        Reminder.set(app, "08:00");
        NotificationManager nm = app.getSystemService(NotificationManager.class);
        for (int i = 0; i < 4; i++) {
            set(i);
            new Reminder().onReceive(app, new Intent("com.towerleaf.garden.DAILY"));
            Notification n = Shadows.shadowOf(nm).getNotification(12);
            assertNotNull(n);
            assertEquals(expected[i], n.extras.getString(Notification.EXTRA_TITLE));
            nm.cancel(12);
        }
    }

    @Test
    public void pickAndReopen() {
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity a = ctrl.get();
            get(a.getWindow().getDecorView(), "EN ▾").performClick();
            AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
            ListView items = d.getListView();
            assertEquals(4, items.getCount());
            items.performItemClick(null, 1, 1);
            assertEquals("ms-MY", a.getSharedPreferences("settings", 0).getString("language", ""));
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        }
        try (var ctrl = Robolectric.buildActivity(MainActivity.class).setup()) {
            View root = ctrl.get().getWindow().getDecorView();
            assertNotNull(get(root, "Ringkasan kebun"));
            assertNotNull(get(root, "MS ▾"));
        }
    }

    @Test
    public void allOfflineCropsHaveLocalSearchNames() {
        PlantIndex db = new PlantIndex(app);
        for (int i = 0; i < 4; i++) {
            set(i);
            Lang.wrap(app);
            for (Plant plant : db.all()) {
                String label = Lang.crop(plant.name);
                var match = db.match(label);
                assertTrue(label, match.exact);
                assertEquals(label, plant.id, match.plant.id);
            }
        }
    }
}
