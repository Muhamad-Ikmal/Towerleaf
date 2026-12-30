package com.towerleaf.garden;

import static android.view.ViewGroup.LayoutParams.*;

import static com.towerleaf.garden.Views.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

import com.towerleaf.garden.Views.Form;

import java.util.*;
import java.util.concurrent.*;

/** The Plant tab keeps reference cards separate from crops occupying tower slots. */
final class PlantScreen {
    private final MainActivity a;
    private final PlantLibrary library;
    private final PlantIndex index;
    private final PlantPhotos photos;
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final Map<Long, Plant> saved = new LinkedHashMap<>();
    private LinearLayout content;
    private EditText search;
    private List<Plant> results = Collections.emptyList();
    private String status = "";
    private LinearLayout hints, examples;
    private int generation;
    private Future<?> pending;
    private boolean closed;
    private CareAI ai;
    private Button aiButton;

    private void configureAI() {
        if (ai != null) {
            a.confirm(
                    Lang.t("Disconnect AI care?"),
                    Lang.t("Your saved estimates will remain on this device."),
                    Lang.t("Disconnect"),
                    () -> {
                        ai = null;
                        aiButton.setText(Lang.t("AI care"));
                        clear();
                        refresh();
                    });
            return;
        }
        Form f = a.new Form();
        f.hint(
                Lang.t(
                        "Optional for individual species outside the 18 care profiles. Deploy the"
                            + " included care-worker first. Only the verified scientific name and"
                            + " plant ID go to your Worker. Usage may incur charges."));
        EditText url =
                f.input(
                        Lang.t("Your HTTPS Worker URL"),
                        "",
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        url.setFilters(new InputFilter[] {new InputFilter.LengthFilter(256)});
        EditText code =
                f.input(
                        Lang.t("Worker access code"),
                        "",
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        code.setSaveEnabled(false);
        f.hint(
                Lang.t(
                        "This connection lasts until the screen is recreated. Never enter an"
                                + " account password or provider API key."));
        f.show(
                Lang.t("AI care"),
                Lang.t("Enable"),
                () -> {
                    ai = new CareAI(val(url), val(code));
                    aiButton.setText(Lang.t("AI on"));
                    if (!val(search).isEmpty()) lookup(val(search));
                    else a.toast(Lang.t("AI care enabled for new plant searches"));
                });
    }

    PlantScreen(MainActivity activity) {
        a = activity;
        library = new PlantLibrary(a);
        index = new PlantIndex(a);
        photos = new PlantPhotos(a);
    }

    void close() {
        closed = true;
        generation++;
        net.shutdownNow();
        photos.close();
        library.close();
    }

    void display(LinearLayout page) {
        String previous = search == null ? "" : val(search);
        LinearLayout heading = a.row();
        a.flex(heading, a.text(Lang.t("Plant"), 30, INK, a.serif));
        aiButton =
                a.button(
                        ai == null ? Lang.t("AI care") : Lang.t("AI on"), false, this::configureAI);
        heading.addView(aiButton);
        page.addView(heading);
        a.paragraph(page, Lang.t("Look up a common or scientific name."));
        a.gap(page, 14);
        LinearLayout bar = a.row();
        page.addView(bar);
        search = new EditText(a);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setHint(Lang.t("Enter plant name"));
        search.setText(previous);
        search.setTextColor(INK);
        search.setHintTextColor(MUTE);
        search.setTypeface(a.normal);
        search.setTextSize(16);
        search.setBackground(a.shape(WHITE, 13, LINE));
        a.pad(search, 12, 8);
        search.setMinHeight(a.dp(48));
        a.flex(bar, search);
        a.gap(bar, 8);
        bar.addView(a.button(Lang.t("Search"), true, () -> lookup(val(search))));
        search.setOnEditorActionListener(
                (v, id, event) -> {
                    if (id == EditorInfo.IME_ACTION_SEARCH
                            || (event != null
                                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                                    && event.getAction() == KeyEvent.ACTION_UP)) {
                        lookup(val(search));
                        return true;
                    }
                    return false;
                });
        search.addTextChangedListener(
                new TextWatcher() {
                    public void beforeTextChanged(
                            CharSequence s, int start, int count, int after) {}

                    public void onTextChanged(CharSequence s, int start, int before, int count) {}

                    public void afterTextChanged(Editable s) {
                        boolean hadContent = !status.isEmpty() || !results.isEmpty();
                        clear();
                        if (hadContent) refresh();
                        suggest(s.toString(), 4);
                    }
                });
        a.gap(page, 10);
        hints = a.stack();
        page.addView(hints);
        examples = a.row();
        page.addView(examples);
        for (String s : new String[] {Lang.t("Kangkung"), Lang.t("Selada"), Lang.t("Basil")}) {
            if (examples.getChildCount() > 0) a.gap(examples, 6);
            a.flex(
                    examples,
                    compact(
                            s,
                            () -> {
                                search.setText(s);
                                lookup(s);
                            }));
        }
        a.paragraph(
                page,
                Lang.t("199 plants offline • Other names are checked online with iNaturalist."));
        content = a.stack();
        page.addView(content);
        reload();
    }

    private Button compact(String label, Runnable run) {
        Button b = a.button(label, false, run);
        b.setTextSize(13);
        a.pad(b, 3, 7);
        return b;
    }

    private void clear() {
        generation++;
        if (pending != null) pending.cancel(true);
        status = "";
        if (hints != null) hints.removeAllViews();
        if (examples != null) examples.setVisibility(View.VISIBLE);
        results = Collections.emptyList();
    }

    private void suggest(String text, int limit) {
        hints.removeAllViews();
        String q = PlantIndex.key(text);
        if (q.isEmpty() || q.length() > 72) return;
        List<NameSearch.Hit> choices = index.names.suggest(q, limit);
        Set<Long> shown = new HashSet<>();
        for (Plant p : saved.values()) {
            if (shown.size() >= 2) break;
            if ((PlantIndex.key(p.name).startsWith(q) || PlantIndex.key(p.scientific).startsWith(q))
                    && shown.add(p.id)) option(p, Lang.crop(p.name));
        }
        for (NameSearch.Hit h : choices) {
            if (shown.size() >= limit) break;
            if (shown.add(h.plant.id)) option(h.plant, h.alias);
        }
    }

    private void option(Plant p, String alias) {
        examples.setVisibility(View.GONE);
        if (hints.getChildCount() == 0) hints.addView(a.small(Lang.t("Suggested plants")));
        String local = Lang.crop(p.name);
        String title =
                alias.equalsIgnoreCase(local) || alias.equalsIgnoreCase(p.scientific)
                        ? local
                        : alias + "  ·  " + local;
        LinearLayout item = a.stack();
        a.pad(item, 12, 8);
        item.setBackground(a.shape(WHITE, 12, LINE));
        a.gap(hints, 5);
        item.addView(a.strong(title));
        item.addView(a.small(p.scientific));
        item.setFocusable(true);
        item.setOnClickListener(
                v -> {
                    search.setText(local);
                    search.setSelection(local.length());
                    lookup(p.scientific);
                });
        hints.addView(item);
        a.gap(hints, 3);
    }

    private void lookup(String query) {
        clear();
        a.getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
        String q = PlantIndex.key(query);
        Map<Long, Plant> hits = new LinkedHashMap<>();
        for (Plant p : index.names.exact(q)) hits.put(p.id, p);
        for (Plant p : saved.values())
            if (q.equals(PlantIndex.key(p.name)) || q.equals(PlantIndex.key(p.scientific)))
                hits.put(p.id, p);
        List<Plant> local = new ArrayList<>(hits.values());
        if (!local.isEmpty()) {
            results = local;
            Plant first = local.get(0);
            if (local.size() != 1
                    || ai == null
                    || saved.containsKey(first.id)
                    || !first.source.isEmpty()
                    || !first.scientific.contains(" ")) {
                refresh();
                return;
            }
        } else {
            if (!PlantIndex.plausible(q)) {
                status = Lang.t("Invalid plant name. Try kangkung or Lactuca sativa.");
                refresh();
                return;
            }
            suggest(q, 12);
        }
        status =
                local.isEmpty()
                        ? Lang.t("Checking plant names…")
                        : Lang.t("Plant found. Preparing AI care notes…");
        refresh();
        int request = generation;
        CareAI service = ai;
        pending =
                net.submit(
                        () -> {
                            try {
                                List<Plant> found =
                                        local.isEmpty() ? index.remote(q) : new ArrayList<>(local);
                                if (Thread.currentThread().isInterrupted()) return;
                                boolean failed = false;
                                if (service != null
                                        && found.size() == 1
                                        && found.get(0).source.isEmpty()
                                        && found.get(0).scientific.contains(" ")) {
                                    a.runOnUiThread(
                                            () -> {
                                                if (!closed && generation == request) {
                                                    status =
                                                            Lang.t(
                                                                    "Plant found. Preparing AI care"
                                                                            + " notes…");
                                                    refresh();
                                                }
                                            });
                                    try {
                                        found.set(0, service.suggest(found.get(0)));
                                    } catch (Exception error) {
                                        failed = true;
                                    }
                                }
                                final String note =
                                        failed
                                                ? Lang.t(
                                                        "AI care unavailable. You can still save"
                                                                + " and edit this plant.")
                                                : "";
                                a.runOnUiThread(
                                        () -> {
                                            if (closed || generation != request) return;
                                            results = found;
                                            status =
                                                    found.isEmpty()
                                                            ? Lang.t(
                                                                    "Invalid or unrecognised plant"
                                                                            + " name. Try the"
                                                                            + " scientific name.")
                                                            : note;
                                            if (!found.isEmpty()) {
                                                hints.removeAllViews();
                                                examples.setVisibility(View.VISIBLE);
                                            } else if (hints.getChildCount() > 0) status = "";
                                            refresh();
                                        });
                            } catch (Exception unavailable) {
                                a.runOnUiThread(
                                        () -> {
                                            if (closed || generation != request) return;
                                            status =
                                                    Lang.t(
                                                            "Couldn’t verify this name online."
                                                                + " Check your connection or try an"
                                                                + " offline crop.");
                                            refresh();
                                        });
                            }
                        });
    }

    private void reload() {
        saved.clear();
        for (Plant p : library.list()) saved.put(p.id, p);
        refresh();
    }

    private void refresh() {
        content.removeAllViews();
        if (!status.isEmpty()) {
            a.gap(content, 12);
            content.addView(a.text(status, 15, GOLD, a.bold));
        }
        if (!results.isEmpty()) {
            a.section(
                    content,
                    results.size() == 1 ? Lang.t("Search result") : Lang.t("Choose a match"));
            for (Plant p : results) card(saved.getOrDefault(p.id, p), false);
        }
        a.section(content, Lang.t("My plants  ·  ") + saved.size());
        if (saved.isEmpty()) {
            content.addView(
                    a.small(
                            Lang.t(
                                    "Add a plant to keep its photo and care notes here. Your list"
                                            + " is shared across both gardens.")));
            if (results.isEmpty() && status.isEmpty()) {
                a.section(content, Lang.t("Explore crops"));
                for (Plant p : index.all()) card(p, false);
            }
        } else for (Plant p : saved.values()) card(p, true);
        a.gap(content, 18);
    }

    private void card(Plant p, boolean personal) {
        LinearLayout card = a.card(content);
        LinearLayout row = a.row();
        card.addView(row);
        photos.add(row, p, 82, 82);
        a.gap(row, 14);
        LinearLayout labels = a.stack();
        a.flex(row, labels);
        labels.addView(a.text(Lang.crop(p.name), 18, INK, a.bold));
        a.gap(labels, 3);
        labels.addView(a.small(p.scientific));
        a.gap(labels, 6);
        labels.addView(
                a.text(
                        p.revised
                                ? Lang.t("Your notes")
                                : p.ai
                                        ? Lang.t("AI estimate • Check before use")
                                        : p.source.isEmpty()
                                                ? Lang.t("Name verified • Add care notes")
                                                : Lang.t("Care guide"),
                        13,
                        GREEN,
                        a.bold));
        a.gap(card, 12);
        LinearLayout buttons = a.row();
        card.addView(buttons);
        Button show = compact(Lang.t("Show details"), () -> details(p));
        buttons.addView(show, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.55f));
        a.gap(buttons, 6);
        if (personal) {
            a.flex(buttons, compact(Lang.t("Edit"), () -> edit(p)));
            a.gap(buttons, 6);
            Button remove =
                    compact(
                            Lang.t("Delete"),
                            () ->
                                    a.confirm(
                                            Lang.t("Delete ") + Lang.crop(p.name) + "?",
                                            Lang.t(
                                                    "Remove this saved card and your notes?"
                                                        + " Existing plantings stay unchanged."),
                                            Lang.t("Delete"),
                                            () -> {
                                                library.remove(p.id);
                                                clear();
                                                search.setText("");
                                                reload();
                                            }));
            remove.setTextColor(0xff963b30);
            remove.setBackground(a.shape(0xfffcece7, 13, 0));
            a.flex(buttons, remove);
        } else if (saved.containsKey(p.id))
            a.flex(buttons, compact(Lang.t("Saved ✓"), () -> edit(p)));
        else a.flex(buttons, a.button(Lang.t("Add"), true, () -> save(p)));
    }

    private java.util.function.Consumer<Plant> onPicked;

    List<Plant> choices() {
        return library.list();
    }

    void photo(LinearLayout row, Plant p) {
        photos.add(row, p, 48, 48);
    }

    boolean matches(Plant p, String query) {
        String q = PlantIndex.key(query);
        return q.isEmpty() || index.names.contains(p, q);
    }

    void browse(java.util.function.Consumer<Plant> done) {
        PlantScreen screen = new PlantScreen(a);
        screen.ai = ai;
        LinearLayout panel = a.stack();
        a.pad(panel, 16, 8);
        ScrollView sv = new ScrollView(a);
        sv.addView(panel);
        AlertDialog dialog =
                new AlertDialog.Builder(a)
                        .setView(sv)
                        .setNegativeButton(Lang.t("Back to planting"), null)
                        .create();
        screen.onPicked =
                p -> {
                    dialog.dismiss();
                    done.accept(p);
                };
        screen.display(panel);
        dialog.setOnDismissListener(
                d -> {
                    screen.close();
                    if (content != null) reload();
                });
        dialog.show();
    }

    void editSelected(Plant p, java.util.function.Consumer<Plant> done) {
        for (Plant saved : choices())
            if (saved.id == p.id) {
                edit(saved, done);
                return;
            }
        a.toast(Lang.t("Choose a saved plant first."));
    }

    private void save(Plant p) {
        save(p, null);
    }

    private void save(Plant p, java.util.function.Consumer<Plant> done) {
        LinkedPlants links = new LinkedPlants();
        boolean exists = false;
        for (Plant old : choices())
            if (old.id == p.id) {
                exists = true;
                break;
            }
        if (exists) links.visit(a.store, p, false);
        if (links.towers + links.pots == 0) {
            commit(p, done);
            return;
        }
        String msg =
                (a.demo ? Lang.t("Demo garden") : Lang.t("My garden"))
                        + " · "
                        + links.towers
                        + Lang.t(" tower(s) and ")
                        + links.pots
                        + Lang.t(
                                " pot(s). Applying updates recalculates checks from recorded start"
                                        + " dates. Shared pump and reservoir plans stay unchanged."
                                        + " Other gardens keep their existing copies.");
        if (links.protectedCount > 0)
            msg +=
                    " "
                            + links.protectedCount
                            + Lang.t(
                                    " planting(s) have custom care or a different start stage and"
                                            + " will keep their settings.");
        new AlertDialog.Builder(a)
                .setTitle(Lang.t("Update existing plantings?"))
                .setMessage(msg)
                .setNegativeButton(Lang.t("Future only"), (d, w) -> commit(p, done))
                .setPositiveButton(
                        Lang.t("Update existing"),
                        (d, w) -> {
                            new LinkedPlants().visit(a.store, p, true);
                            Reminder.scheduleLater(a);
                            commit(p, done);
                        })
                .show();
    }

    private void commit(Plant p, java.util.function.Consumer<Plant> done) {
        boolean exists = saved.containsKey(p.id);
        library.save(p);
        clear();
        if (search != null) {
            search.setText("");
            reload();
        }
        if (done != null) done.accept(p);
        if (onPicked != null) {
            onPicked.accept(p);
            return;
        }
        if (content == null) {
            a.toast(Lang.t("Changes saved"));
            return;
        }
        a.toast(
                exists
                        ? Lang.t("Changes saved")
                        : Lang.crop(p.name) + Lang.t(" added to My plants"));
        if (content.getParent() != null)
            content.post(
                    () -> {
                        if (content.getParent() instanceof View child
                                && child.getParent() instanceof ScrollView sc)
                            sc.smoothScrollTo(0, 0);
                    });
    }

    private void field(LinearLayout parent, String label, String value) {
        a.gap(parent, 14);
        parent.addView(a.strong(label));
        a.paragraph(parent, value);
    }

    void potPhoto(LinearLayout row, Pot pot) {
        Plant p = pot.profile;
        if (p == null) {
            PlantIndex.Match match = index.match(pot.plant);
            if (match.exact) p = match.plant;
            else
                for (Plant candidate : library.list())
                    if (candidate.name.equalsIgnoreCase(pot.plant)
                            || Lang.crop(candidate.name).equalsIgnoreCase(pot.plant)
                            || candidate.scientific.equalsIgnoreCase(pot.plant)) {
                        p = candidate;
                        break;
                    }
        }
        if (p != null) photos.add(row, p, 76, 76);
        else {
            ImageView v = new ImageView(a);
            v.setImageResource(R.drawable.leaf);
            row.addView(v, a.dp(64), a.dp(64));
        }
    }

    private void details(Plant p) {
        LinearLayout body = a.stack();
        a.pad(body, 20, 8);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(body);
        boolean exists = saved.containsKey(p.id);
        AlertDialog d =
                new AlertDialog.Builder(a)
                        .setTitle(Lang.crop(p.name))
                        .setView(scroll)
                        .setNegativeButton(Lang.t("Close"), null)
                        .setPositiveButton(
                                exists ? Lang.t("Edit") : Lang.t("Add"),
                                (dialog, code) -> {
                                    if (exists) edit(p);
                                    else save(p);
                                })
                        .create();
        body.addView(a.small(p.scientific));
        a.gap(body, 10);
        photos.add(body, p, -1, 158);
        a.paragraph(
                body,
                p.credit.isEmpty()
                        ? Lang.t("Photo unavailable")
                        : p.credit + " · " + p.licence.toUpperCase(Locale.ROOT));
        if (p.ai)
            a.paragraph(
                    body,
                    Lang.t("AI estimate. Check with a local grower or a crop guide before use."));
        if (p.revised)
            a.paragraph(body, Lang.t("Includes your edits. Check amounts again before use."));
        a.gap(body, 12);
        if (onPicked != null) {
            a.action(
                    body,
                    exists ? Lang.t("Choose saved plant") : Lang.t("Save & choose"),
                    true,
                    () -> {
                        d.dismiss();
                        if (exists) onPicked.accept(p);
                        else save(p);
                    });
        } else {
            if (!exists)
                a.paragraph(
                        body, Lang.t("Choosing a destination saves this card in My plants first."));
            body.addView(
                    a.strong(
                            a.demo
                                    ? Lang.t("Plant in demo garden")
                                    : Lang.t("Plant in my garden")));
            a.gap(body, 8);
            a.pair(
                    body,
                    compact(
                            Lang.t("Add to tower"),
                            () -> {
                                d.dismiss();
                                if (!exists) save(p);
                                a.chooseTower(p);
                            }),
                    compact(
                            Lang.t("Add to pot"),
                            () -> {
                                d.dismiss();
                                if (!exists) save(p);
                                a.pots.form(null, p);
                            }));
        }
        a.section(body, Lang.t("Soil pot"));
        a.paragraph(body, p.plan.soil());
        a.paragraph(body, Lang.t("Suitability · ") + Lang.t(Profile.SUITABILITY[p.plan.pot]));
        a.section(body, Lang.t("Hydroponic tower"));
        a.paragraph(
                body,
                Lang.t("Suitability · ")
                        + Lang.t(Profile.SUITABILITY[p.plan.tower])
                        + " · "
                        + Lang.t(Profile.PUMPS[p.plan.pump]));
        field(body, Lang.t("Water amount"), Lang.note(p.water));
        field(body, Lang.t("Fertiliser amount"), Lang.note(p.food));
        if (!p.ec.isEmpty())
            a.paragraph(
                    body,
                    Lang.t("Reference EC ")
                            + p.ec
                            + Lang.t(
                                    " mS/cm (Oklahoma State). This measures nutrient solution"
                                            + " strength."));
        a.action(body, Lang.t("Calculate amounts"), true, () -> calculate(p, d));
        a.section(body, Lang.t("Harvest"));
        field(body, Lang.t("Timing reference"), Lang.note(p.harvest));
        field(body, Lang.t("Reminder"), p.plan.timing());
        if (!p.source.isEmpty())
            a.paragraph(
                    body,
                    Lang.t("Original estimate · ")
                            + p.source
                            + Lang.t(". Timing varies with variety and conditions."));
        a.action(
                body,
                Lang.t("View plant on iNaturalist ↗"),
                false,
                () -> {
                    try {
                        a.startActivity(
                                new Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://www.inaturalist.org/taxa/" + p.id)));
                    } catch (ActivityNotFoundException e) {
                        a.toast(Lang.t("No browser available."));
                    }
                });
        d.show();
    }

    private EditText notes(Form form, String name, String text) {
        EditText e = form.input(name, "", MainActivity.TEXT);
        e.setSingleLine(false);
        e.setMaxLines(6);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(500)});
        e.setText(text);
        return e;
    }

    private void edit(Plant p) {
        edit(p, null);
    }

    private void edit(Plant p, java.util.function.Consumer<Plant> done) {
        Form f = a.new Form();
        f.hint(p.scientific + Lang.t(" • Set care and harvest timing here."));
        EditText name = f.input(Lang.t("Display name"), "", MainActivity.TEXT);
        name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(160)});
        name.setText(Lang.crop(p.name));
        EditText water = notes(f, Lang.t("Tower water notes"), Lang.note(p.water));
        EditText food = notes(f, Lang.t("Tower fertiliser notes"), Lang.note(p.food));
        EditText harvest = notes(f, Lang.t("Harvest reference notes"), Lang.note(p.harvest));
        ProfileFields fields = new ProfileFields(a, f, p.plan);
        f.show(
                Lang.t("Edit plant"),
                Lang.t("Save"),
                () -> {
                    if (val(name).isEmpty()
                            || val(water).isEmpty()
                            || val(food).isEmpty()
                            || val(harvest).isEmpty())
                        throw new IllegalArgumentException(
                                Lang.t("Fill each field or enter Unknown."));
                    Plant copy = Plant.decode(p.encode());
                    copy.name = Lang.keep(val(name), p.name);
                    copy.water = Lang.keepNote(val(water), p.water);
                    copy.food = Lang.keepNote(val(food), p.food);
                    copy.harvest = Lang.keepNote(val(harvest), p.harvest);
                    fields.apply(copy.plan);
                    copy.revised = true;
                    save(copy, done);
                });
    }

    private double amount(EditText e) {
        try {
            return Double.parseDouble(val(e).replace(',', '.'));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                    Lang.t("Complete both fields in each calculation you use."));
        }
    }

    private void calculate(Plant p, AlertDialog details) {
        Form f = a.new Form();
        f.hint(Lang.t("Complete either pair or both. Water is measured once for the whole tower."));
        EditText target = f.input(Lang.t("Fill line (L)"), "", MainActivity.DEC);
        EditText now = f.input(Lang.t("Water in reservoir (L)"), "", MainActivity.DEC);
        f.hint(
                Lang.t(
                        "For a fresh nutrient mix only. Use the label rate for one product. Check"
                                + " plant suitability first."));
        EditText volume = f.input(Lang.t("Fresh batch (L)"), "", MainActivity.DEC);
        EditText rate = f.input(Lang.t("Label rate (mL/L)"), "", MainActivity.DEC);
        f.show(
                Lang.t("Calculate amounts"),
                Lang.t("Review"),
                () -> {
                    Plant copy = Plant.decode(p.encode());
                    boolean w = !val(target).isEmpty() || !val(now).isEmpty(),
                            n = !val(volume).isEmpty() || !val(rate).isEmpty();
                    if (!w && !n)
                        throw new IllegalArgumentException(Lang.t("Complete at least one pair."));
                    String message = "";
                    if (w) {
                        copy.water = Plant.waterPlan(amount(target), amount(now));
                        message += Lang.t("Water · ") + copy.water;
                    }
                    if (n) {
                        copy.food = Plant.foodPlan(amount(volume), amount(rate));
                        message += (w ? "\n\n" : "") + Lang.t("Fertiliser · ") + copy.food;
                    }
                    copy.revised = true;
                    a.confirm(
                            Lang.t("Amounts for ") + Lang.crop(p.name),
                            message,
                            saved.containsKey(p.id) ? Lang.t("Save") : Lang.t("Add to My plants"),
                            () -> {
                                details.dismiss();
                                save(copy);
                            });
                });
    }
}
