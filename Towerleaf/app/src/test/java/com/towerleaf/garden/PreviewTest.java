package com.towerleaf.garden;

import android.graphics.*;
import android.view.*;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

import java.io.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PreviewTest {
    @Test
    public void renderHome() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            View page = controller.get().findViewById(android.R.id.content);
            render(page, "Garden.png");
            PlantTest.get(page, "View  ›").performClick();
            render(page, "Pump.png");
            PlantTest.get(page, "Garden").performClick();
            PlantTest.get(page, "My Pots").performClick();
            render(page, "Pots.png");
            PlantTest.get(page, "Daily care").performClick();
            render(page, "Care.png");
            PlantTest.get(page, "Plant").performClick();
            PlantTest.get(page, "Kangkung").performClick();
            PlantTest.get(page, "Add").performClick();
            PlantTest.get(page, "Selada").performClick();
            render(page, "Plant.png");
            MainActivity a = controller.get();
            Plant lettuce = new PlantIndex(a).match("Lettuce").plant;
            try (PlantLibrary l = new PlantLibrary(a)) {
                l.save(lettuce);
                l.save(new PlantIndex(a).match("Sweet basil").plant);
            }
            Garden.Tower tower = new Garden.Tower(0, "Balcony 02", 24, 0);
            a.store.save(tower);
            PlantingForm form = new PlantingForm(a, tower, null, null, lettuce);
            form.show();
            form.count.setText("12");
            render(form.f.dialog.getWindow().getDecorView(), "Smart.png");
            form.count.setText("25");
            render(form.f.dialog.getWindow().getDecorView(), "Limit.png");
            form.identity.performClick();
            android.app.AlertDialog chooser =
                    org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            render(chooser.getWindow().getDecorView(), "Picker.png");
            chooser.dismiss();
            form.f.dialog.dismiss();
        }
    }

    void render(View page, String filename) throws Exception {
        int width = 780, height = 1688;
        page.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, width, height);
        Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        page.draw(new Canvas(image));
        try (var out = new FileOutputStream(new File("build", filename))) {
            Assert.assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, out));
        }
    }
}
