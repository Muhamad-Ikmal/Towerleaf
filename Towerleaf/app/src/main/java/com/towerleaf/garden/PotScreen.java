package com.towerleaf.garden;

import static android.view.ViewGroup.LayoutParams.*;

import static com.towerleaf.garden.Views.*;

import android.app.*;
import android.text.*;
import android.view.*;
import android.widget.*;

import com.towerleaf.garden.Views.Form;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Soil plants have their own care calendar and never consume tower slots. */
final class PotScreen {
    private final MainActivity a;

    PotScreen(MainActivity activity) {
        a = activity;
    }

    private String next(Pot p) {
        if (p.later > System.currentTimeMillis())
            return Lang.t("Snoozed until ")
                    + Instant.ofEpochMilli(p.later)
                            .atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("d MMM, HH:mm", Lang.locale));
        return p.due(LocalDate.now(), System.currentTimeMillis())
                ? Lang.t("Check soil today")
                : Lang.t("Check soil ") + p.check.format(DATE);
    }

    private void changed() {
        Reminder.scheduleLater(a);
        a.render(false);
    }

    private void save(Pot p) {
        a.store.savePot(p);
        changed();
    }

    void overview() {
        List<Pot> pots = a.store.pots();
        a.pair(
                a.page,
                a.button(a.weatherLabel(), false, a::weatherForm),
                a.button(Lang.t("+  Add pot"), true, () -> form(null, null)));
        a.gap(a.page, 14);
        int water = 0, feed = 0, harvest = 0;
        LocalDate now = LocalDate.now();
        for (Pot p : pots) {
            if (p.due(now, System.currentTimeMillis())) water++;
            if (p.feedDue(now)) feed++;
            if (p.harvestDue(now)) harvest++;
        }
        LinearLayout totals = a.row();
        a.card(a.page).addView(totals);
        a.metric(totals, pots.size(), Lang.t("Pots"));
        a.metric(totals, water, Lang.t("Soil checks"));
        a.metric(totals, feed, Lang.t("Feed"));
        a.metric(totals, harvest, Lang.t("Harvest"));
        if (pots.isEmpty()) {
            LinearLayout c = a.card(a.page);
            c.addView(a.title(Lang.t("Your first pot")));
            a.paragraph(
                    c,
                    Lang.t(
                            "Add a pot above or open a plant’s details and choose Add to pot. Set"
                                    + " your first soil check and use Daily care to log it."));
            a.action(c, Lang.t("Browse plants"), false, () -> a.go(3));
        }
        for (Pot p : pots) card(p);
    }

    private void header(LinearLayout c, Pot p) {
        LinearLayout row = a.row(), info = a.stack();
        c.addView(row);
        a.plants.potPhoto(row, p);
        a.gap(row, 13);
        a.flex(row, info);
        info.addView(a.text(Lang.crop(p.plant), 20, INK, a.bold));
        a.paragraph(info, Lang.sample(a.demo, p.name) + " · " + Lang.t(p.location));
        a.gap(info, 6);
        info.addView(
                a.text(
                        next(p),
                        14,
                        p.due(LocalDate.now(), System.currentTimeMillis()) ? GOLD : GREEN,
                        a.bold));
    }

    private void card(Pot p) {
        LocalDate now = LocalDate.now();
        LinearLayout c = a.card(a.page);
        header(c, p);
        a.paragraph(
                c,
                p.lastWater == null
                        ? Lang.t("No watering logged")
                        : Lang.t("Last watered ") + p.lastWater.format(DATE));
        if (p.due(now, System.currentTimeMillis())) {
            a.paragraph(
                    c,
                    Lang.t("Feel the soil before watering.")
                            + (p.water.isEmpty() ? "" : Lang.t(" Your amount · ") + p.water));
            a.gap(c, 10);
            a.pair(
                    c,
                    a.button(
                            Lang.t("Watered"),
                            true,
                            () -> {
                                p.watered(LocalDate.now());
                                save(p);
                            }),
                    a.button(
                            Lang.t("Still moist"),
                            false,
                            () -> {
                                p.moist(LocalDate.now());
                                save(p);
                                a.toast(Lang.t("Check again tomorrow"));
                            }));
            a.action(
                    c,
                    Lang.t("Remind later · 2 hours"),
                    false,
                    () -> {
                        p.snooze(System.currentTimeMillis());
                        save(p);
                        if (Reminder.time(a).isEmpty()) {
                            a.toast(
                                    Lang.t(
                                            "Postponed in the app. Enable alerts for a"
                                                    + " notification."));
                            a.alarmForm();
                        } else a.toast(Lang.t("Soil check postponed for two hours"));
                    });
        } else if (p.later > System.currentTimeMillis()) {
            a.action(
                    c,
                    Lang.t("Resume check"),
                    false,
                    () -> {
                        p.later = 0;
                        save(p);
                    });
        }
        if (p.feedDue(now)) {
            a.paragraph(c, Lang.t("Fertiliser due · ") + Lang.sample(a.demo, p.food));
            a.action(
                    c,
                    Lang.t("Mark as fed"),
                    false,
                    () -> {
                        p.fed(LocalDate.now());
                        save(p);
                    });
        }
        if (p.harvest != null)
            a.paragraph(
                    c,
                    (p.harvestDue(now)
                                    ? Lang.t("Harvest check due · ")
                                    : Lang.t("Harvest check · "))
                            + p.harvest.format(DATE));
        a.action(c, Lang.t("View pot"), false, () -> details(p));
    }

    void daily() {
        LocalDate today = LocalDate.now();
        int count = 0;
        a.section(a.page, Lang.t("Pot care"));
        for (Pot p : a.store.pots()) {
            if (!p.check.isAfter(today) || p.feedDue(today) || p.harvestDue(today)) {
                card(p);
                count++;
            }
        }
        if (count == 0) a.paragraph(a.page, Lang.t("No pot checks due today."));
    }

    void details(Pot p) {
        Form f = a.new Form();
        header(f.body, p);
        f.hint(Lang.t("Planted ") + p.planted.format(DATE));
        if (!p.size.isEmpty()) f.hint(Lang.t("Pot size · ") + p.size);
        if (!Lang.sample(a.demo, p.soil).isEmpty())
            f.hint(Lang.t("Soil · ") + Lang.sample(a.demo, p.soil));
        f.hint(
                Lang.t("Check every ")
                        + p.checkDays
                        + Lang.t(" day(s) after watering. If still moist, check again tomorrow."));
        if (!p.water.isEmpty()) f.hint(Lang.t("Water · ") + p.water);
        f.hint(
                Lang.t("Last watered · ")
                        + (p.lastWater == null ? Lang.t("No record") : p.lastWater.format(DATE)));
        if (!Lang.sample(a.demo, p.food).isEmpty()) {
            f.hint(
                    Lang.t("Fertiliser · ")
                            + Lang.sample(a.demo, p.food)
                            + Lang.t("\nNext check ")
                            + p.feed.format(DATE)
                            + Lang.t(" · Every ")
                            + p.feedDays
                            + Lang.t(" days"));
            if (p.lastFeed != null) f.hint(Lang.t("Last fed · ") + p.lastFeed.format(DATE));
        }
        if (p.profile != null) f.hint(Lang.t("Harvest · ") + p.profile.plan.dates(p.planted));
        else if (p.harvest != null) f.hint(Lang.t("Harvest check · ") + p.harvest.format(DATE));
        if (!Lang.sample(a.demo, p.notes).isEmpty()) f.hint(Lang.sample(a.demo, p.notes));
        if (!LocalDate.now().equals(p.lastWater))
            a.action(
                    f.body,
                    Lang.t("Log watering now"),
                    false,
                    () -> {
                        p.watered(LocalDate.now());
                        save(p);
                        f.dialog.dismiss();
                    });
        a.action(f.body, Lang.t("Harvest plant"), true, () -> finish(f, p, true));
        a.action(f.body, Lang.t("Delete pot"), false, () -> finish(f, p, false));
        f.show(Lang.t("Pot details"), Lang.t("Edit"), () -> form(p, null));
    }

    private void finish(Form f, Pot p, boolean record) {
        a.confirm(
                (record ? Lang.t("Harvest ") : Lang.t("Delete "))
                        + Lang.sample(a.demo, p.name)
                        + "?",
                record
                        ? Lang.t("Save one plant to Harvests and remove this pot from active care.")
                        : Lang.t("Remove this pot and its care schedule without a harvest record."),
                record ? Lang.t("Harvest") : Lang.t("Delete"),
                () -> {
                    a.store.finishPot(p, record);
                    f.dialog.dismiss();
                    changed();
                });
    }

    void form(Pot previous, Plant profile) {
        new PlantingForm(a, null, null, previous, profile).show();
    }
}
