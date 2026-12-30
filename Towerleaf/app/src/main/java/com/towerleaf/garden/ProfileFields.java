package com.towerleaf.garden;

import static com.towerleaf.garden.MainActivity.*;
import static com.towerleaf.garden.Views.*;

import android.widget.*;

import com.towerleaf.garden.Views.Form;

/** Structured fields on the saved plant card, independent of descriptive notes. */
final class ProfileFields {
    final MainActivity a;
    final Form f;
    final EditText min, max, check, water, food, feed;
    final Spinner stage, tower, pot, pump;

    ProfileFields(MainActivity a, Form f, Profile p) {
        this.a = a;
        this.f = f;
        a.section(f.body, Lang.t("Harvest reminder"));
        f.hint(
                Lang.t(
                        "Only these day counts set dates. Leave both blank for no reminder. Use the"
                                + " same number twice for one date."));
        stage = choice(Lang.t("Count from"), Profile.STAGES, p.stage);
        min = f.input(Lang.t("Earliest harvest (days)"), p.min == 0 ? "" : "" + p.min, NUM);
        max = f.input(Lang.t("Latest harvest (days)"), p.max == 0 ? "" : "" + p.max, NUM);
        a.section(f.body, Lang.t("Soil pot care"));
        pot = choice(Lang.t("Pot suitability"), Profile.SUITABILITY, p.pot);
        check = f.input(Lang.t("Days between soil checks after watering"), "" + p.checkDays, NUM);
        water = f.input(Lang.t("Soil water amount with units (optional)"), p.soilWater, TEXT);
        food = f.input(Lang.t("Soil fertiliser and label amount (optional)"), p.soilFood, TEXT);
        feed = f.input(Lang.t("Days between feeds"), "" + p.feedDays, NUM);
        a.section(f.body, Lang.t("Tower preferences"));
        tower = choice(Lang.t("Tower suitability"), Profile.SUITABILITY, p.tower);
        pump = choice(Lang.t("Preferred pump plan"), Profile.PUMPS, p.pump);
    }

    Spinner choice(String label, String[] values, int index) {
        f.hint(label);
        Spinner s = new Spinner(a);
        s.setAdapter(
                new ArrayAdapter<>(
                        a, android.R.layout.simple_spinner_dropdown_item, Lang.list(values)));
        s.setSelection(index);
        f.body.addView(s, -1, a.dp(50));
        return s;
    }

    void apply(Profile p) {
        p.min = val(min).isEmpty() ? 0 : a.number(min, 36500);
        p.max = val(max).isEmpty() ? p.min : a.number(max, 36500);
        p.stage = stage.getSelectedItemPosition();
        p.pot = pot.getSelectedItemPosition();
        p.tower = tower.getSelectedItemPosition();
        p.pump = pump.getSelectedItemPosition();
        p.checkDays = a.number(check, 365);
        p.feedDays = a.number(feed, 365);
        p.soilFood = val(food);
        p.soilWater = val(water);
        p.validate();
    }
}
