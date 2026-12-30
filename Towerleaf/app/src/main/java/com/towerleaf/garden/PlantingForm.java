package com.towerleaf.garden;

import static android.view.ViewGroup.LayoutParams.*;

import static com.towerleaf.garden.Garden.*;
import static com.towerleaf.garden.MainActivity.*;
import static com.towerleaf.garden.Views.*;

import android.app.*;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;

import com.towerleaf.garden.Views.Form;

import java.time.*;
import java.util.List;

/** One picker and one date calculation for both kinds of planting. */
final class PlantingForm {
    final MainActivity a;
    final Form f;
    final Tower tower;
    final Crop old;
    final Pot pot;
    final boolean soil;
    final int capacity;
    Plant selected;
    LinearLayout identity, preview;
    EditText count, name, size, mix, notes, water, feed, minimum, maximum;
    Spinner location;
    Button date;
    TextView countStatus, dateCaption;
    CheckBox auto;
    LinearLayout overrides;
    boolean binding;
    boolean picked;

    PlantingForm(MainActivity activity, Tower tower, Crop crop, Pot pot, Plant plant) {
        a = activity;
        f = a.new Form();
        this.tower = tower;
        old = crop;
        this.pot = pot;
        soil = tower == null;
        capacity = soil ? 1 : tower.free() + (crop == null ? 0 : crop.count);
        selected = plant;
        if (crop != null && crop.snapshot != null) selected = Plant.decode(crop.snapshot);
        if (pot != null) selected = pot.profile;
    }

    static void watch(TextView field, Runnable action) {
        field.addTextChangedListener(
                new TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int i, int c, int n) {}

                    public void onTextChanged(CharSequence s, int i, int b, int n) {}

                    public void afterTextChanged(Editable s) {
                        action.run();
                    }
                });
    }

    void show() {
        f.body.addView(
                a.small(
                        soil
                                ? (a.demo
                                        ? Lang.t("Demo garden · One plant per pot")
                                        : Lang.t("My garden · One plant per pot"))
                                : Lang.sample(a.demo, tower.name)
                                        + " · "
                                        + (a.demo ? Lang.t("Demo tower") : Lang.t("My tower"))));
        if (soil) name = f.input(Lang.t("Pot name"), pot == null ? "" : pot.name, TEXT);
        a.gap(f.body, 12);
        f.body.addView(a.small(Lang.t("Saved plant")));
        a.gap(f.body, 5);
        identity = a.row();
        identity.setBackground(a.shape(SOFT, 14, 0));
        a.pad(identity, 10, 10);
        identity.setOnClickListener(v -> picker());
        identity.setFocusable(true);
        f.body.addView(identity);
        if (!soil) quantity();
        date =
                f.date(
                        Lang.t("Planted on"),
                        soil
                                ? (pot == null ? LocalDate.now() : pot.planted)
                                : (old == null ? LocalDate.now() : old.planted));
        dateCaption = (TextView) f.body.getChildAt(f.body.getChildCount() - 2);
        watch(date, this::update);
        a.gap(f.body, 10);
        preview = a.stack();
        f.body.addView(preview);
        if (soil) soilInputs();
        else towerInputs();
        f.show(
                soil
                        ? (pot == null ? Lang.t("Add pot") : Lang.t("Edit pot"))
                        : (old == null ? Lang.t("Add plants") : Lang.t("Edit plants")),
                Lang.t("Save"),
                this::save);
        bind();
    }

    private void quantity() {
        a.gap(f.body, 12);
        LinearLayout row = a.row();
        f.body.addView(a.small(Lang.t("Plant count")));
        f.body.addView(row);
        count = new EditText(a);
        count.setInputType(NUM);
        count.setSingleLine(true);
        count.setContentDescription(Lang.t("Plant count"));
        count.setTextColor(INK);
        count.setMinHeight(a.dp(48));
        count.setText(old == null ? "1" : "" + old.count);
        a.flex(row, count);
        a.gap(row, 10);
        TextView max = a.text(Lang.t("Max ") + capacity, 14, GREEN, a.bold);
        a.pad(max, 12, 7);
        max.setBackground(a.shape(SOFT, 9, 0));
        row.addView(max);
        countStatus = a.small("");
        countStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        f.body.addView(countStatus);
        watch(count, this::update);
    }

    private void soilInputs() {
        size = f.input(Lang.t("Pot size with units"), pot == null ? "" : pot.size, TEXT);
        mix = f.input(Lang.t("Soil or potting mix"), pot == null ? "" : pot.soil, TEXT);
        f.hint(Lang.t("Location"));
        location = new Spinner(a);
        location.setAdapter(
                new ArrayAdapter<>(
                        a,
                        android.R.layout.simple_spinner_dropdown_item,
                        Lang.list(new String[] {"Outdoors", "Indoors"})));
        location.setSelection(pot != null && "Indoors".equals(pot.location) ? 1 : 0);
        f.body.addView(location, MATCH_PARENT, a.dp(48));
        notes = longInput(Lang.t("Notes"));
        if (pot != null) notes.setText(pot.notes);
        watch(name, this::update);
    }

    private EditText longInput(String label) {
        EditText edit = f.input(label, "", TEXT);
        edit.setSingleLine(false);
        edit.setMaxLines(5);
        edit.setFilters(new InputFilter[] {new InputFilter.LengthFilter(500)});
        return edit;
    }

    private void towerInputs() {
        auto = new CheckBox(a);
        auto.setText(Lang.t("Use saved care settings"));
        auto.setTextColor(GREEN);
        auto.setChecked(old == null || !old.custom);
        f.body.addView(auto);
        overrides = a.stack();
        f.body.addView(overrides);
        LinearLayout parent = f.body;
        f.body = overrides;
        f.hint(
                Lang.t(
                        "Overrides apply to this batch only. Change the pump and shared feeding"
                                + " schedule on the tower."));
        water = longInput(Lang.t("Water notes"));
        feed = longInput(Lang.t("Fertiliser notes"));
        minimum = f.input(Lang.t("Earliest harvest (days)"), "", NUM);
        maximum = f.input(Lang.t("Latest harvest (days)"), "", NUM);
        f.hint(Lang.t("Leave both blank for no harvest reminder."));
        f.body = parent;
        watch(minimum, this::update);
        watch(maximum, this::update);
        auto.setOnCheckedChangeListener(
                (b, check) -> {
                    if (check && old != null && old.custom && !picked) {
                        for (Plant profile : a.plants.choices())
                            if (profile.id == selected.id) {
                                selected = profile;
                                picked = true;
                                bind();
                                return;
                            }
                        auto.setChecked(false);
                        a.toast(Lang.t("Choose a saved plant to replace the custom care."));
                        return;
                    }
                    update();
                });
    }

    private void choose(Plant p) {
        selected = p;
        picked = true;
        if (!soil) auto.setChecked(true);
        bind();
    }

    private void bind() {
        binding = true;
        identity.removeAllViews();
        if (selected != null) {
            a.plants.photo(identity, selected);
            a.gap(identity, 10);
            LinearLayout labels = a.stack();
            a.flex(identity, labels);
            labels.addView(a.strong(Lang.crop(selected.name)));
            labels.addView(a.small(selected.scientific));
            if (!soil) {
                water.setText(Lang.note(selected.water));
                feed.setText(Lang.note(selected.food));
                minimum.setText(selected.plan.min == 0 ? "" : "" + selected.plan.min);
                maximum.setText(selected.plan.max == 0 ? "" : "" + selected.plan.max);
            }
        } else {
            String label =
                    old != null
                            ? Lang.crop(old.name)
                            : pot != null ? Lang.crop(pot.plant) : Lang.t("Choose plant");
            TextView title = a.strong(label);
            title.setOnClickListener(v -> picker());
            a.flex(identity, title);
        }
        identity.addView(a.text("  ▾", 20, GREEN, a.bold));
        dateCaption.setText(
                selected == null
                        ? Lang.t("Planted on")
                        : Lang.t(Profile.STAGES[selected.plan.stage] + " date"));
        binding = false;
        update();
        if (auto != null) auto.jumpDrawablesToCurrentState();
    }

    private void picker() {
        Form picker = a.new Form();
        final List<Plant> saved = a.plants.choices();
        EditText query = picker.input(Lang.t("Search My plants"), "", InputType.TYPE_CLASS_TEXT);
        query.setHint(Lang.t("Common or scientific name"));
        LinearLayout list = a.stack();
        picker.body.addView(list);
        Runnable showList =
                () -> {
                    list.removeAllViews();
                    for (Plant item : saved)
                        if (a.plants.matches(item, val(query))) {
                            LinearLayout row = a.row();
                            a.gap(list, 8);
                            list.addView(row);
                            row.setBackground(a.shape(BG, 12, LINE));
                            a.pad(row, 10, 9);
                            a.plants.photo(row, item);
                            a.gap(row, 10);
                            LinearLayout text = a.stack();
                            a.flex(row, text);
                            text.addView(a.strong(Lang.crop(item.name)));
                            text.addView(a.small(item.scientific));
                            row.setFocusable(true);
                            row.setOnClickListener(
                                    v -> {
                                        picker.dialog.dismiss();
                                        choose(item);
                                    });
                        }
                    if (list.getChildCount() == 0)
                        a.paragraph(
                                list,
                                saved.isEmpty()
                                        ? Lang.t(
                                                "No saved plants yet. Add a plant to your library"
                                                        + " to continue.")
                                        : Lang.t("No matching saved plants."));
                };
        watch(query, showList);
        showList.run();
        picker.show(
                Lang.t("Choose plant"),
                Lang.t("+ Add new plant"),
                () -> a.plants.browse(this::choose));
    }

    private int amount() {
        try {
            return Integer.parseInt(val(count));
        } catch (Exception invalid) {
            return -1;
        }
    }

    private Plant effective() {
        if (selected == null) return null;
        if (soil || auto.isChecked()) return selected;
        Plant p = Plant.decode(selected.encode());
        p.water = Lang.keepNote(val(water), selected.water);
        p.food = Lang.keepNote(val(feed), selected.food);
        p.plan.min = val(minimum).isEmpty() ? 0 : a.number(minimum, 36500);
        p.plan.max = val(maximum).isEmpty() ? p.plan.min : a.number(maximum, 36500);
        p.plan.validate();
        return p;
    }

    private void update() {
        if (binding || f.dialog == null) return;
        LocalDate start = (LocalDate) date.getTag();
        boolean valid =
                !start.isAfter(LocalDate.now()) && (selected != null || old != null || pot != null);
        if (!soil) {
            overrides.setVisibility(auto.isChecked() ? View.GONE : View.VISIBLE);
            auto.setVisibility(selected == null ? View.GONE : View.VISIBLE);
            int n = amount();
            boolean ok = n >= 1 && n <= capacity;
            valid &= ok;
            countStatus.setTextColor(!ok ? 0xffa43729 : n == capacity ? GOLD : GREEN);
            countStatus.setText(
                    !ok
                            ? (val(count).isEmpty()
                                    ? Lang.t("Enter a plant count.")
                                    : Lang.t("Enter 1–")
                                            + capacity
                                            + Lang.t(" plants. Only ")
                                            + capacity
                                            + Lang.t(" slots available."))
                            : n == capacity
                                    ? Lang.t("Tower will be full")
                                    : (capacity - n) + Lang.t(" slots remaining"));
        } else valid &= !val(name).isEmpty();
        preview.removeAllViews();
        if (start.isAfter(LocalDate.now()))
            preview.addView(
                    a.text(Lang.t("Choose today or an earlier date."), 14, 0xffa43729, a.bold));
        try {
            Plant p = effective();
            if (p == null) {
                if (old == null && pot == null) {

                    a.paragraph(
                            preview,
                            Lang.t("Select a saved plant to load care and harvest information."));
                } else
                    a.paragraph(
                            preview,
                            Lang.t(
                                    "Existing planting · Choose a saved plant to link its care."
                                            + " Otherwise the current plan is kept."));
            } else {
                LinearLayout card = a.stack();
                card.setBackground(a.shape(BG, 12, LINE));
                a.pad(card, 12, 12);
                preview.addView(card);
                Profile plan = p.plan;
                card.addView(
                        a.text(
                                plan.min == 0
                                        ? Lang.t("No harvest reminder")
                                        : Lang.t("Estimated harvest"),
                                14,
                                plan.min == 0 ? GOLD : GREEN,
                                a.bold));
                if (plan.min == 0)
                    a.paragraph(
                            card,
                            Lang.t("No duration saved. You can plant without a harvest reminder."));
                else {
                    a.gap(card, 4);
                    card.addView(a.strong(plan.dates(start)));
                    a.paragraph(card, Lang.t("First check · ") + plan.first(start).format(DATE));
                    a.paragraph(card, plan.timing());
                }
                if (soil) {
                    if (plan.pot == 2)
                        card.addView(
                                a.text(
                                        Lang.t("Marked unsuitable for soil pots."),
                                        14,
                                        GOLD,
                                        a.bold));
                    a.paragraph(card, plan.soil());
                    if (pot != null && pot.profile != null && pot.profile.id != p.id)
                        a.paragraph(
                                card,
                                Lang.t(
                                        "Changing species resets watering and feeding history for"
                                                + " this pot."));
                } else {
                    PumpPlan pump = a.store.pump(tower.id);
                    a.paragraph(
                            card,
                            Lang.t("Tower pump · ")
                                    + (pump.enabled
                                            ? Lang.t(PumpPlan.MODES[pump.mode])
                                            : Lang.t("No timer set")));
                    String warning =
                            Profile.warning(p, tower, old == null ? 0 : old.id, pump, a.demo);
                    if (!warning.isEmpty()) {
                        a.gap(card, 6);
                        card.addView(a.text(warning, 14, GOLD, a.bold));
                    }
                    if (auto.isChecked())
                        a.paragraph(
                                card,
                                Lang.t("Water · ")
                                        + Lang.note(p.water)
                                        + Lang.t("\nFertiliser · ")
                                        + Lang.note(p.food));
                    if (!p.ec.isEmpty()) a.paragraph(card, "EC · " + p.ec + " mS/cm");
                }
                a.action(
                        preview,
                        Lang.t("Edit plant information"),
                        false,
                        () -> a.plants.editSelected(selected, this::choose));
            }
        } catch (IllegalArgumentException invalid) {
            valid = false;
            preview.addView(a.text(invalid.getMessage(), 14, 0xffa43729, a.bold));
        }
        f.dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(valid);
    }

    private void save() {
        LocalDate start = (LocalDate) date.getTag();
        if (start.isAfter(LocalDate.now()))
            throw new IllegalArgumentException(Lang.t("Check the planting date."));
        Plant p = effective();
        if (p == null && old == null && pot == null)
            throw new IllegalArgumentException(Lang.t("Choose a saved plant."));
        if (soil) {
            Pot result = pot == null ? new Pot() : Pot.read(pot.id, pot.encode());
            result.name = val(name);
            result.size = val(size);
            result.soil = val(mix);
            result.location = location.getSelectedItemPosition() == 0 ? "Outdoors" : "Indoors";
            result.notes = val(notes);
            if (p != null && (pot == null || picked || !start.equals(result.planted)))
                result.apply(p, start);
            else result.planted = start;
            a.store.savePot(result);
            Reminder.scheduleLater(a);
            a.showPots();
        } else {
            int n = a.number(count, capacity);
            tower.checkSpace(n, old == null ? 0 : old.count);
            Crop c =
                    new Crop(
                            old == null ? 0 : old.id,
                            p == null ? old.name : p.name,
                            n,
                            start,
                            p == null ? old.target : p.plan.first(start));
            c.snapshot = p == null ? null : p.encode();
            c.custom = p != null && !auto.isChecked();
            a.store.saveCrop(tower, c);
            a.go(0);
            a.open(tower);
        }
    }
}
