package com.towerleaf.garden;

import static android.view.ViewGroup.LayoutParams.*;

import static com.towerleaf.garden.Garden.*;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;

import org.json.*;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.*;

public final class MainActivity extends Views {
    GardenStore store;
    PlantScreen plants;
    final PotScreen pots = new PotScreen(this);
    private final PumpScreen pumps = new PumpScreen(this);
    private boolean potMode;
    private SharedPreferences settings, weather;
    boolean demo;
    private int tab, filter;
    private long selected;
    private ScrollView scroll;
    LinearLayout page, nav;
    private String pendingTime;
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable refresh =
            new Runnable() {
                @Override
                public void run() {
                    if (tab != 3 || page.getChildCount() == 0) render(false);
                    timer.postDelayed(this, 60000 - System.currentTimeMillis() % 60000);
                }
            };
    static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    static final int NUM = InputType.TYPE_CLASS_NUMBER,
            DEC = NUM | InputType.TYPE_NUMBER_FLAG_DECIMAL;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        plants = new PlantScreen(this);
        settings = getSharedPreferences("settings", MODE_PRIVATE);
        openStore(settings.getBoolean("demo", true));
        if (state != null) {
            tab = state.getInt("tab");
            potMode = state.getBoolean("pots");
            selected = state.getLong("tower");
            filter = state.getInt("filter");
            pendingTime = state.getString("pending");
        } else if (getIntent().getBooleanExtra("care", false)) tab = 1;
        LinearLayout root = stack();
        root.setBackgroundColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener(
                    (v, insets) -> {
                        android.graphics.Insets i =
                                insets.getInsets(
                                        WindowInsets.Type.systemBars()
                                                | WindowInsets.Type.displayCutout()
                                                | WindowInsets.Type.ime());
                        v.setPadding(i.left, i.top, i.right, i.bottom);
                        return insets;
                    });
        }
        LinearLayout bar = row();
        pad(bar, 16, 10);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.leaf);
        bar.addView(icon, dp(31), dp(31));
        gap(bar, 8);
        TextView brand = title("Towerleaf");
        brand.setMaxLines(1);
        brand.setAutoSizeTextTypeUniformWithConfiguration(
                15, 25, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        flex(bar, brand);
        Button language = button(Lang.SHORT[Lang.current] + " ▾", false, () -> Lang.choose(this));
        language.setContentDescription(Lang.t("App language"));
        pad(language, 7, 8);
        bar.addView(language);
        gap(bar, 6);
        bar.addView(button(Lang.t("Menu"), false, this::menu));
        root.addView(bar);
        scroll = new ScrollView(this);
        page = stack();
        pad(page, 16, 6);
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        nav = row();
        nav.setBackgroundColor(WHITE);
        pad(nav, 10, 9);
        root.addView(nav);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::back);
    }

    private void openStore(boolean sample) {
        if (store != null) store.close();
        demo = sample;
        store = new GardenStore(this, demo);
        weather = getSharedPreferences(demo ? "sample_weather" : "my_weather", MODE_PRIVATE);
        if (demo && !weather.contains("temp")) setTemp(29, "Sample", 3);
        settings.edit().putBoolean("demo", demo).apply();
        Reminder.scheduleLater(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh.run();
    }

    @Override
    protected void onPause() {
        timer.removeCallbacks(refresh);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        store.close();
        plants.close();
        network.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("tab", tab);
        b.putBoolean("pots", potMode);
        b.putLong("tower", selected);
        b.putInt("filter", filter);
        b.putString("pending", pendingTime);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra("care", false)) go(1);
    }

    @Override
    public void onBackPressed() {
        back();
    }

    private void back() {
        if (selected != 0) {
            selected = 0;
            render(true);
        } else if (tab != 0 || filter != 0) go(0);
        else finish();
    }

    void go(int index) {
        selected = 0;
        tab = index;
        filter = 0;
        render(true);
    }

    void showPots() {
        potMode = true;
        go(0);
    }

    void open(Tower t) {
        potMode = false;
        selected = t.id;
        render(true);
    }

    void render(boolean top) {
        int y = top ? 0 : scroll.getScrollY();
        page.removeAllViews();
        nav.removeAllViews();
        String[] names = {
            Lang.t("Garden"), Lang.t("Daily care"), Lang.t("Harvests"), Lang.t("Plant")
        };
        for (int i = 0; i < names.length; i++) {
            int index = i;
            if (i != 0) gap(nav, 6);
            Button item = button(names[i], i == tab, () -> go(index));
            pad(item, 2, 9);
            item.setTextSize(13);
            item.setAutoSizeTextTypeUniformWithConfiguration(
                    10, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            item.setMaxLines(2);
            item.setMinHeight(dp(50));
            item.setGravity(Gravity.CENTER);
            flex(nav, item);
        }
        if (tab == 3) {
            plants.display(page);
            scroll.post(() -> scroll.scrollTo(0, y));
            return;
        }
        List<Tower> list = store.towers();
        Tower focus = null;
        for (Tower t : list) if (t.id == selected) focus = t;
        if (focus != null) detail(focus);
        else {
            selected = 0;
            page.addView(text(tab == 0 ? Lang.t("Garden overview") : names[tab], 30, INK, serif));
            paragraph(
                    page,
                    LocalDate.now().format(Lang.heading())
                            + (demo ? Lang.t("  ·  Demo garden") : Lang.t("  ·  My garden")));
            gap(page, 14);
            if (tab == 0) {
                pair(
                        page,
                        button(
                                Lang.t("My Towers"),
                                !potMode,
                                () -> {
                                    potMode = false;
                                    go(0);
                                }),
                        button(Lang.t("My Pots"), potMode, this::showPots));
                gap(page, 12);
                if (potMode) pots.overview();
                else overview(list);
            } else if (tab == 1) daily(list);
            else harvests(list);
            if (demo) {
                paragraph(page, Lang.t("Sample plants and quantities for practice only."));
                action(
                        page,
                        Lang.t("Open my garden"),
                        false,
                        () -> {
                            openStore(false);
                            go(0);
                        });
            }
        }
        gap(page, 18);
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    void metric(LinearLayout row, int amount, String label) {
        LinearLayout block = stack();
        block.setGravity(Gravity.CENTER);
        block.addView(text("" + amount, 25, INK, bold));
        block.addView(text(label, 13, MUTE, normal));
        flex(row, block);
    }

    private void overview(List<Tower> towers) {
        int plants = 0, slots = 0, full = 0, due = 0;
        for (Tower t : towers) {
            plants += t.used();
            slots += t.free();
            if (t.free() == 0) full++;
            if (t.daysToHarvest(LocalDate.now()) <= 0) due++;
        }
        pair(
                page,
                button(weatherLabel(), false, this::weatherForm),
                button(Lang.t("+  Add tower"), true, () -> towerForm(null)));
        gap(page, 15);
        LinearLayout stats = row();
        card(page).addView(stats);
        metric(stats, towers.size(), Lang.t("Towers"));
        metric(stats, plants, Lang.t("Plants"));
        metric(stats, slots, Lang.t("Open"));
        metric(stats, due, Lang.t("Due"));
        gap(page, 2);
        String[] labels = {
            Lang.t("All  ") + towers.size(),
            Lang.t("Open  ") + (towers.size() - full),
            Lang.t("Full  ") + full
        };
        LinearLayout tabs = row();
        page.addView(tabs);
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            if (i > 0) gap(tabs, 6);
            flex(
                    tabs,
                    button(
                            labels[i],
                            filter == i,
                            () -> {
                                filter = index;
                                render(false);
                            }));
        }
        gap(page, 12);
        int visible = 0;
        for (Tower t : towers) {
            if ((filter == 1 && t.free() == 0) || (filter == 2 && t.free() > 0)) continue;
            visible++;
            LinearLayout c = card(page), r = row(), info = stack();
            c.addView(r);
            image(r, t.used() == 0 ? -1 : t.art, 144);
            gap(r, 18);
            flex(r, info);
            TextView tag =
                    text(
                            t.free() == 0 ? Lang.t("Full") : t.free() + Lang.t(" open"),
                            13,
                            t.free() == 0 ? GOLD : GREEN,
                            bold);
            tag.setBackground(shape(t.free() == 0 ? SAND : SOFT, 12, 0));
            pad(tag, 10, 4);
            info.addView(tag, WRAP_CONTENT, WRAP_CONTENT);
            gap(info, 6);
            info.addView(text(Lang.sample(demo, t.name), 21, INK, bold));
            StringBuilder crops = new StringBuilder();
            for (Crop crop : t.crops) {
                if (crops.length() > 0) crops.append(", ");
                crops.append(Lang.crop(crop.name));
            }
            TextView cropLine =
                    small(crops.length() > 0 ? crops.toString() : Lang.t("No plants yet"));
            cropLine.setMaxLines(2);
            cropLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
            info.addView(cropLine);
            gap(info, 9);
            LinearLayout track = row();
            track.setBackground(shape(SOFT, 6, 0));
            if (t.used() > 0) {
                View fill = new View(this);
                fill.setBackground(shape(0xff529660, 6, 0));
                track.addView(fill, new LinearLayout.LayoutParams(0, dp(7), t.used()));
                if (t.free() > 0)
                    track.addView(
                            new Space(this), new LinearLayout.LayoutParams(0, dp(7), t.free()));
            }
            info.addView(track, MATCH_PARENT, dp(7));
            paragraph(info, t.used() + " / " + t.capacity + Lang.t(" slots filled"));
            pumps.brief(c, t);
            long days = t.daysToHarvest(LocalDate.now());
            gap(c, 8);
            LinearLayout base = row();
            c.addView(base);
            flex(
                    base,
                    text(
                            t.used() > 0 && days == Long.MAX_VALUE
                                    ? Lang.t("No harvest check")
                                    : Lang.countdown(days),
                            14,
                            days <= 0 ? GOLD : GREEN,
                            bold));
            base.addView(button(Lang.t("View  ›"), false, () -> open(t)));
            c.setOnClickListener(v -> open(t));
        }
        if (visible == 0)
            paragraph(
                    page,
                    towers.isEmpty()
                            ? Lang.t(
                                    "Add your first tower. Count one slot for each planting"
                                            + " pocket.")
                            : Lang.t("No towers match this filter."));
        if (!towers.isEmpty()) {
            section(page, Lang.t("Today’s care"));
            tasks(towers);
        }
    }

    private void daily(List<Tower> towers) {
        pair(
                page,
                button(weatherLabel(), false, this::weatherForm),
                button(Lang.t("Reminders"), true, this::alarmForm));
        section(page, Lang.t("Today’s checklist"));
        tasks(towers);
        pots.daily();
        paragraph(
                page,
                Reminder.time(this).isEmpty()
                        ? Lang.t(
                                "Reminders off · Enable notifications for daily and postponed"
                                        + " checks.")
                        : Lang.t("Daily reminder · ")
                                + Reminder.time(this)
                                + Lang.t(" · For the active garden"));
    }

    private String waterNote(Tower t) {
        Double temp = temperature();
        String amount = t.litres(temp);
        if (temp == null) return Lang.t("Check the fill line before topping up.");
        return amount.isEmpty()
                ? Lang.t("No volume set. Check the reservoir.")
                : amount + Lang.t(" L planned · Check level first");
    }

    private void tasks(List<Tower> list) {
        LocalDate today = LocalDate.now();
        int count = 0;
        for (Tower t : list)
            if (t.used() > 0) {
                count++;
                LinearLayout c = card(page);
                c.addView(strong(Lang.sample(demo, t.name)));
                check(
                        c,
                        t.waterTime + Lang.t("   Check reservoir level"),
                        today.equals(t.waterDone),
                        () -> {
                            t.waterDone = today.equals(t.waterDone) ? null : today;
                            store.save(t);
                            render(false);
                        });
                c.addView(small(waterNote(t)));
                pumps.checks(c, t, today);
                if (t.showFeed(today)) {
                    check(
                            c,
                            t.feedTime + Lang.t("   Check nutrients"),
                            today.equals(t.feedDone),
                            () -> {
                                t.markFeed(today);
                                store.save(t);
                                render(false);
                            });
                    c.addView(
                            small(
                                    Lang.sample(demo, t.product)
                                            + " · "
                                            + Lang.sample(demo, t.dose)));
                }
            }
        if (count == 0) paragraph(page, Lang.t("No active tower crops."));
    }

    void check(LinearLayout p, String label, boolean done, Runnable toggle) {
        CheckBox check = new CheckBox(this);
        check.setText(label);
        check.setTextColor(GREEN);
        check.setTypeface(bold);
        check.setTextSize(15);
        check.setMinHeight(dp(46));
        check.setChecked(done);
        check.setOnClickListener(v -> toggle.run());
        p.addView(check, MATCH_PARENT, WRAP_CONTENT);
    }

    private void harvests(List<Tower> list) {
        section(page, Lang.t("Harvest checks"));
        int count = 0;
        for (Tower t : list)
            for (Crop crop : t.crops) {
                if (crop.target == null) continue;
                count++;
                LinearLayout c = card(page);
                c.addView(
                        strong(
                                Lang.crop(crop.name)
                                        + " × "
                                        + crop.count
                                        + " · "
                                        + Lang.sample(demo, t.name)));
                paragraph(
                        c,
                        Profile.display(crop)
                                + " · "
                                + Lang.countdown(
                                        ChronoUnit.DAYS.between(LocalDate.now(), crop.target)));
                action(c, Lang.t("Review tower"), false, () -> open(t));
            }
        for (Pot p : store.pots())
            if (p.harvest != null) {
                count++;
                LinearLayout c = card(page);
                c.addView(
                        strong(
                                Lang.crop(p.plant)
                                        + Lang.t(" · Pot · ")
                                        + Lang.sample(demo, p.name)));
                paragraph(
                        c,
                        (p.profile != null && p.profile.plan.min > 0
                                        ? p.profile.plan.dates(p.planted)
                                        : p.harvest.format(DATE))
                                + " · "
                                + Lang.countdown(
                                        ChronoUnit.DAYS.between(LocalDate.now(), p.harvest)));
                action(c, Lang.t("Review pot"), false, () -> pots.details(p));
            }
        if (count == 0) paragraph(page, Lang.t("No harvest checks scheduled."));
        section(page, Lang.t("Harvest history"));
        List<String[]> history = store.history();
        if (history.isEmpty()) paragraph(page, Lang.t("Your completed harvests will appear here."));
        for (String[] entry : history) {
            LinearLayout c = card(page);
            c.addView(strong(Lang.crop(entry[0]) + " × " + entry[1]));
            paragraph(
                    c,
                    (entry[2].startsWith("Pot · ")
                                    ? Lang.t("Pot · ") + entry[2].substring(6)
                                    : Lang.sample(demo, entry[2]))
                            + " · "
                            + LocalDate.parse(entry[3]).format(DATE));
        }
    }

    private void detail(Tower t) {
        LinearLayout r = row();
        page.addView(r);
        r.addView(button(Lang.t("‹ Back"), false, this::back));
        gap(r, 10);
        flex(r, title(Lang.sample(demo, t.name)));
        r.addView(button(Lang.t("Edit"), false, () -> towerForm(t)));
        paragraph(
                page,
                t.free()
                        + Lang.t(" of ")
                        + t.capacity
                        + Lang.t(" slots available")
                        + (demo ? Lang.t(" · Demo") : ""));
        pumps.panel(t);
        section(page, Lang.t("Growing here"));
        for (Crop c : t.crops) {
            LinearLayout block = card(page);
            block.addView(strong(Lang.crop(c.name) + " × " + c.count));
            Plant linked = c.snapshot == null ? null : Plant.decode(c.snapshot);
            paragraph(
                    block,
                    (linked == null ? Lang.t("Planted") : Lang.t(Profile.STAGES[linked.plan.stage]))
                            + " · "
                            + c.planted.format(DATE)
                            + "\n"
                            + Profile.display(c));
            if (linked != null) {
                paragraph(block, c.custom ? Lang.t("Batch override") : Lang.t("Saved plant care"));
                paragraph(
                        block,
                        Lang.t("Water · ")
                                + Lang.note(linked.water)
                                + Lang.t("\nFertiliser · ")
                                + Lang.note(linked.food));
                String warning = Profile.warning(linked, t, c.id, store.pump(t.id), demo);
                if (!warning.isEmpty()) block.addView(text(warning, 14, GOLD, bold));
            }
            gap(block, 10);
            pair(
                    block,
                    button(Lang.t("Edit"), false, () -> cropForm(t, c)),
                    button(Lang.t("Harvest"), true, () -> finishCrop(t, c, true)));
            action(block, Lang.t("Remove without harvest"), false, () -> finishCrop(t, c, false));
        }
        if (t.free() > 0) action(page, Lang.t("+  Add plants"), true, () -> cropForm(t, null));
        else {
            Button full = button(Lang.t("Tower full"), false, () -> {});
            full.setEnabled(false);
            page.addView(full, MATCH_PARENT, WRAP_CONTENT);
        }
        section(page, Lang.t("Shared reservoir"));
        LinearLayout plan = card(page);
        plan.addView(strong(Lang.t("Reservoir check · ") + t.waterTime));
        paragraph(plan, waterNote(t));
        gap(plan, 14);
        plan.addView(
                strong(
                        t.product.isEmpty()
                                ? Lang.t("No fertiliser plan")
                                : Lang.sample(demo, t.product)
                                        + " · "
                                        + Lang.sample(demo, t.dose)));
        if (!t.product.isEmpty())
            paragraph(
                    plan,
                    Lang.t("Next check ")
                            + t.nextFeed().format(DATE)
                            + Lang.t(" at ")
                            + t.feedTime);
        action(plan, Lang.t("Edit care plan"), false, () -> planForm(t));
        if (t.used() > 0)
            action(
                    page,
                    Lang.t("Harvest all & reset tower"),
                    false,
                    () -> finishCrop(t, null, true));
        else
            action(
                    page,
                    Lang.t("Delete empty tower"),
                    false,
                    () ->
                            confirm(
                                    Lang.t("Delete ") + Lang.sample(demo, t.name) + "?",
                                    Lang.t("Harvest history is kept."),
                                    Lang.t("Delete"),
                                    () -> {
                                        store.deleteEmpty(t);
                                        go(0);
                                    }));
    }

    private void finishCrop(Tower t, Crop crop, boolean record) {
        int n = crop == null ? t.used() : crop.count;
        confirm(
                record ? Lang.t("Record harvest?") : Lang.t("Remove plants?"),
                Lang.sample(demo, t.name)
                        + " · "
                        + (crop == null ? Lang.t("All crops") : Lang.crop(crop.name))
                        + Lang.t("\nThis frees ")
                        + n
                        + Lang.t(" slots ")
                        + (record
                                ? Lang.t("and saves the harvest.")
                                : Lang.t("without a harvest record.")),
                record ? Lang.t("Harvest") : Lang.t("Remove"),
                () -> {
                    store.finish(t, crop, record);
                    filter = 0;
                    if (t.used() == n) go(0);
                    else render(true);
                    toast(n + Lang.t(" slots freed"));
                });
    }

    void chooseTower(Plant plant) {
        List<Tower> choices = new java.util.ArrayList<>();
        java.util.ArrayList<String> labels = new java.util.ArrayList<>();
        for (Tower t : store.towers())
            if (t.free() > 0) {
                choices.add(t);
                labels.add(Lang.sample(demo, t.name) + " · " + t.free() + Lang.t(" open"));
            }
        labels.add(Lang.t("+  Create tower"));
        new AlertDialog.Builder(this)
                .setTitle(demo ? Lang.t("Choose a demo tower") : Lang.t("Choose a tower"))
                .setItems(
                        labels.toArray(new String[0]),
                        (dialog, index) -> {
                            if (index == choices.size()) towerForm(null, plant);
                            else cropForm(choices.get(index), null, plant);
                        })
                .setNegativeButton(Lang.t("Cancel"), null)
                .show();
    }

    private void towerForm(Tower t) {
        towerForm(t, null);
    }

    private void towerForm(Tower t, Plant plant) {
        Form f = new Form();
        EditText name = f.input(Lang.t("Tower name"), t == null ? "" : t.name, TEXT);
        EditText capacity =
                f.input(Lang.t("Total planting slots"), t == null ? "24" : "" + t.capacity, NUM);
        f.hint(Lang.t("Choose an illustration"));
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_dropdown_item,
                        new String[] {
                            Lang.t("Leafy greens"), Lang.t("Herbs"), Lang.t("Red lettuce")
                        }));
        spinner.setSelection(t == null ? 0 : t.art);
        f.body.addView(spinner, MATCH_PARENT, dp(54));
        f.hint(Lang.t("Use one slot per plant. Add your plants after saving."));
        f.show(
                t == null ? Lang.t("Add tower") : Lang.t("Edit tower"),
                Lang.t("Save"),
                () -> {
                    String label = val(name);
                    if (label.isEmpty())
                        throw new IllegalArgumentException(Lang.t("Enter a tower name."));
                    for (Tower other : store.towers())
                        if ((t == null || other.id != t.id) && other.name.equalsIgnoreCase(label))
                            throw new IllegalArgumentException(
                                    Lang.t("Choose a different tower name."));
                    int n = number(capacity, 999);
                    if (t != null && n < t.used())
                        throw new IllegalArgumentException(
                                Lang.t("Capacity must cover all ") + t.used() + Lang.t(" plants."));
                    Tower updated = t == null ? new Tower(0, label, n, 0) : t;
                    updated.name = label;
                    updated.capacity = n;
                    updated.art = spinner.getSelectedItemPosition();
                    store.save(updated);
                    filter = 0;
                    tab = 0;
                    open(updated);
                    if (plant != null) cropForm(updated, null, plant);
                });
    }

    private void cropForm(Tower t, Crop c) {
        cropForm(t, c, null);
    }

    private void cropForm(Tower t, Crop c, Plant profile) {
        new PlantingForm(this, t, c, null, profile).show();
    }

    private void planForm(Tower t) {
        Form f = new Form();
        f.hint(
                Lang.t(
                        "Set one plan for this reservoir. Check the actual water level before"
                                + " adding water."));
        Button water = f.time(Lang.t("Daily reservoir check"), t.waterTime);
        f.hint(
                Lang.t(
                        "Enter your measured top-up volume in litres for each temperature range."
                                + " Leave a range blank if unknown."));
        EditText cool = f.input(Lang.t("Below 25°C (L)"), t.cool, DEC);
        EditText warm = f.input(Lang.t("25°C to under 32°C (L)"), t.warm, DEC);
        EditText hot = f.input(Lang.t("32°C and above (L)"), t.hot, DEC);
        f.hint(
                Lang.t(
                        "Optional fertiliser plan. Follow the product label. Clear both fields to"
                                + " turn off nutrient checks."));
        EditText product = f.input(Lang.t("Fertiliser type or product"), t.product, TEXT);
        EditText dose =
                f.input(Lang.t("Amount including units"), t.dose, InputType.TYPE_CLASS_TEXT);
        Button date = f.date(Lang.t("Next nutrient check"), t.nextFeed());
        Button time = f.time(Lang.t("Nutrient check time"), t.feedTime);
        EditText interval = f.input(Lang.t("Repeat every (days)"), "" + t.interval, NUM);
        f.show(
                Lang.sample(demo, t.name) + Lang.t(" care plan"),
                Lang.t("Save"),
                () -> {
                    if (val(product).isEmpty() != val(dose).isEmpty())
                        throw new IllegalArgumentException(
                                Lang.t("Include both product and amount."));
                    int days = number(interval, 365);
                    String a = volume(cool), b = volume(warm), c = volume(hot);
                    LocalDate next = (LocalDate) date.getTag();
                    if (!next.equals(t.nextFeed())
                            || days != t.interval
                            || !t.product.equals(val(product))) {
                        t.firstFeed = next;
                        t.feedDone = null;
                    }
                    t.waterTime = water.getText().toString();
                    t.cool = a;
                    t.warm = b;
                    t.hot = c;
                    t.product = val(product);
                    t.dose = val(dose);
                    t.feedTime = time.getText().toString();
                    t.interval = days;
                    store.save(t);
                    render(false);
                });
    }

    private void setTemp(double value, String label, int hours) {
        weather.edit()
                .putString("temp", Double.toString(value))
                .putString("label", label)
                .putLong("expires", System.currentTimeMillis() + hours * 3600000L)
                .apply();
    }

    Double temperature() {
        return weather.getLong("expires", 0) > System.currentTimeMillis()
                ? Double.valueOf(weather.getString("temp", "0"))
                : null;
    }

    String weatherLabel() {
        Double d = temperature();
        if (d == null) return Lang.t("Set weather");
        String label = weather.getString("label", "");
        String value = d == Math.rint(d) ? Integer.toString(d.intValue()) : d.toString();
        return value + "°C · " + (label.length() > 10 ? Lang.t("Weather") : Lang.t(label));
    }

    void weatherForm() {
        Form f = new Form();
        Double current = temperature();
        if (current != null)
            f.hint(Lang.t(weather.getString("label", "")) + " · " + current + "°C");
        f.hint(
                Lang.t(
                        "A local reading selects the volume you saved for this temperature. Manual"
                                + " readings expire after 24 hours."));
        EditText input =
                f.input(
                        Lang.t("Temperature (°C)"),
                        current == null ? "" : "" + current,
                        DEC | InputType.TYPE_NUMBER_FLAG_SIGNED);
        f.hint(
                Lang.t(
                        "Or look up outdoor conditions for a city. Your search and the selected"
                            + " city’s coordinates go to Open-Meteo. Live readings expire after 3"
                            + " hours."));
        EditText city = f.input(Lang.t("City or town"), "", TEXT);
        action(
                f.body,
                Lang.t("Search locations"),
                false,
                () -> {
                    String q = val(city);
                    if (q.length() < 2) {
                        toast(Lang.t("Enter a town or city."));
                        return;
                    }
                    f.dialog.dismiss();
                    lookup(q, null);
                });
        f.show(
                Lang.t("Garden weather"),
                Lang.t("Use manual reading"),
                () -> {
                    double temp;
                    try {
                        temp = Double.parseDouble(val(input).replace(',', '.'));
                    } catch (Exception ignored) {
                        temp = Double.NaN;
                    }
                    if (!Double.isFinite(temp) || temp < -60 || temp > 65)
                        throw new IllegalArgumentException(
                                Lang.t("Enter a temperature from −60 to 65°C."));
                    setTemp(temp, "Manual", 24);
                    render(false);
                });
    }

    private void lookup(String q, JSONObject city) {
        AlertDialog wait =
                new AlertDialog.Builder(this)
                        .setMessage(Lang.t("Checking Open-Meteo…"))
                        .setNegativeButton(Lang.t("Cancel"), null)
                        .show();
        network.execute(
                () -> {
                    try {
                        if (city == null) {
                            JSONArray result = Weather.search(q);
                            String[] choices = new String[result == null ? 0 : result.length()];
                            JSONObject[] cities = new JSONObject[choices.length];
                            for (int i = 0; i < choices.length; i++) {
                                JSONObject item = result.getJSONObject(i);
                                cities[i] = item;
                                choices[i] =
                                        item.getString("name")
                                                + ", "
                                                + item.optString("admin1", "")
                                                + " "
                                                + item.optString("country", "");
                            }
                            afterLookup(
                                    wait,
                                    () -> {
                                        if (choices.length == 0) {
                                            toast(Lang.t("No results. Try a nearby city."));
                                            weatherForm();
                                            return;
                                        }
                                        new AlertDialog.Builder(this)
                                                .setTitle(Lang.t("Choose location"))
                                                .setItems(choices, (d, i) -> lookup(q, cities[i]))
                                                .setNegativeButton(Lang.t("Cancel"), null)
                                                .show();
                                    });
                        } else {
                            double temp = Weather.temperature(city);
                            afterLookup(
                                    wait,
                                    () -> {
                                        setTemp(temp, city.optString("name", "Live"), 3);
                                        render(false);
                                        toast(Lang.t("Weather updated"));
                                    });
                        }
                    } catch (Exception ex) {
                        afterLookup(
                                wait,
                                () -> {
                                    toast(Lang.t("Weather unavailable. Enter a manual reading."));
                                    weatherForm();
                                });
                    }
                });
    }

    private void afterLookup(AlertDialog wait, Runnable update) {
        runOnUiThread(
                () -> {
                    if (isDestroyed() || isFinishing() || !wait.isShowing()) return;
                    wait.dismiss();
                    update.run();
                });
    }

    private void menu() {
        String[] options = {
            demo ? Lang.t("Open my garden") : Lang.t("Open demo garden"),
            Lang.t("Daily reminder"),
            Lang.t("Beginner guide"),
            Lang.t("About Towerleaf"),
            Lang.t("Language") + " · " + Lang.NAMES[Lang.current],
            Lang.t("Restore demo data")
        };
        new AlertDialog.Builder(this)
                .setTitle(demo ? Lang.t("Demo garden") : Lang.t("My garden"))
                .setItems(
                        java.util.Arrays.copyOf(options, demo ? 6 : 5),
                        (d, index) -> {
                            switch (index) {
                                case 0:
                                    openStore(!demo);
                                    go(0);
                                    break;
                                case 1:
                                    alarmForm();
                                    break;
                                case 2:
                                    info(
                                            Lang.t("Towers and pots"),
                                            Lang.t(
                                                    "1. Open My garden. Count one slot per planting"
                                                        + " pocket and add a tower.\n\n"
                                                        + "2. Add one batch per crop and planting"
                                                        + " date. Choose a date to inspect"
                                                        + " growth.\n\n"
                                                        + "3. Edit the care plan. Set your daily"
                                                        + " check, measured water volumes and"
                                                        + " product instructions for the shared"
                                                        + " reservoir.\n\n"
                                                        + "4. Set your local temperature. Tick off"
                                                        + " the checklist after checking levels. No"
                                                        + " pump is controlled by this app.\n\n"
                                                        + "5. Harvest individual batches or the"
                                                        + " whole tower. Check Harvests for the"
                                                        + " dates and counts.\n\n"
                                                        + "6. Under My Pots, add soil plants and"
                                                        + " log a moisture check. Plant details can"
                                                        + " also create pots or tower batches.\n\n"
                                                        + "7. Set your pump schedule in a tower. ON"
                                                        + " and OFF show expected times only."));
                                    break;
                                case 3:
                                    info(
                                            "Towerleaf 1.5",
                                            Lang.t(
                                                    "Your data stays on this device. The sample"
                                                        + " garden and your own records are"
                                                        + " separate. Clearing app data or"
                                                        + " uninstalling removes both.\n\n"
                                                        + "Daily care shows tower and pot tasks. An"
                                                        + " optional general notification reminds"
                                                        + " you to open the checklist.\n\n"
                                                        + "Weather by Open-Meteo and location data"
                                                        + " by GeoNames. The Plant list is shared"
                                                        + " across gardens. Unrecognised names go"
                                                        + " to iNaturalist for lookup. Photos may"
                                                        + " load from its image hosts. Optional AI"
                                                        + " care sends verified plant IDs and names"
                                                        + " to your Worker. Sample quantities are"
                                                        + " for demonstration only."));
                                    break;
                                case 4:
                                    Lang.choose(this);
                                    break;
                                case 5:
                                    confirm(
                                            Lang.t("Restore samples?"),
                                            Lang.t(
                                                    "Replace only the demo garden. Your own plants"
                                                            + " stay unchanged."),
                                            Lang.t("Restore"),
                                            () -> {
                                                store.resetDemo();
                                                Reminder.scheduleLater(this);
                                                setTemp(29, "Sample", 3);
                                                go(0);
                                            });
                                    break;
                            }
                        })
                .show();
    }

    private void info(String title, String msg) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton(Lang.t("OK"), null)
                .show();
    }

    void alarmForm() {
        Form f = new Form();
        String alarm = Reminder.time(this);
        f.hint(
                Lang.t(
                        "One daily alert for the active garden opens your checklist. Postponed pot"
                                + " checks add a follow-up after two hours. Android may delay it to"
                                + " save battery. The plan times are shown in Daily care."));
        Button time = f.time(Lang.t("Daily notification"), alarm.isEmpty() ? "08:00" : alarm);
        if (!alarm.isEmpty())
            action(
                    f.body,
                    Lang.t("Turn off reminder"),
                    false,
                    () -> {
                        Reminder.set(this, "");
                        f.dialog.dismiss();
                        toast(Lang.t("Reminder off"));
                        render(false);
                    });
        f.show(
                alarm.isEmpty() ? Lang.t("Reminder off") : Lang.t("Daily reminder · ") + alarm,
                Lang.t("Enable"),
                () -> {
                    pendingTime = time.getText().toString();
                    if (Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                    != PackageManager.PERMISSION_GRANTED)
                        requestPermissions(
                                new String[] {Manifest.permission.POST_NOTIFICATIONS}, 81);
                    else enableAlarm();
                });
    }

    private void enableAlarm() {
        if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
            toast(Lang.t("Enable notifications for Towerleaf in Android settings."));
            return;
        }
        if (pendingTime != null) {
            Reminder.set(this, pendingTime);
            toast(Lang.t("Daily reminder set for ") + pendingTime);
            render(false);
            pendingTime = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 81) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED)
                enableAlarm();
            else toast(Lang.t("Notifications are off. You can still use Daily care."));
        }
    }
}
