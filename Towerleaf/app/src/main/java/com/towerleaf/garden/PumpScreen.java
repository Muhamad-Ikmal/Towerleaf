package com.towerleaf.garden;

import static android.view.ViewGroup.LayoutParams.*;

import static com.towerleaf.garden.PumpPlan.*;
import static com.towerleaf.garden.Views.*;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;

import com.towerleaf.garden.Garden.Tower;
import com.towerleaf.garden.Views.Form;

import java.time.*;

/** Display planned activity separately from the checks made by a person. */
final class PumpScreen {
    private final MainActivity a;

    PumpScreen(MainActivity a) {
        this.a = a;
    }

    private void save(Tower t, PumpPlan p) {
        a.store.savePlan(t.id, p);
        a.render(false);
    }

    private String summary(PumpPlan p) {
        return Lang.t(MODES[p.mode]) + "  ·  " + p.daily() + Lang.t(" / day");
    }

    void brief(LinearLayout card, Tower t) {
        PumpPlan p = a.store.pump(t.id);
        a.paragraph(
                card, p.enabled ? Lang.t("Pump  ·  ") + summary(p) : Lang.t("Pump schedule off"));
    }

    private void timeline(LinearLayout c, PumpPlan p, int minute) {
        View strip =
                new View(a) {
                    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

                    @Override
                    protected void onDraw(Canvas canvas) {
                        float w = getWidth() / 1440f, h = getHeight();
                        paint.setColor(SOFT);
                        canvas.drawRect(0, 5, getWidth(), h - 5, paint);
                        paint.setColor(0xff42a174);
                        for (int i = 0; i < 1440; ) {
                            int j = i + 1;
                            while (j < 1440 && p.isOn(j) == p.isOn(i)) j++;
                            if (p.isOn(i)) canvas.drawRect(i * w, 5, j * w, h - 5, paint);
                            i = j;
                        }
                        paint.setColor(INK);
                        canvas.drawRect(minute * w - a.dp(1), 0, minute * w + a.dp(1), h, paint);
                    }
                };
        strip.setContentDescription(
                Lang.t("24-hour plan, green for ON, dark marker for current time"));
        a.gap(c, 12);
        c.addView(strip, MATCH_PARENT, a.dp(31));
        LinearLayout ticks = a.row();
        c.addView(ticks);
        for (int i = 0; i <= 4; i++) {
            TextView label = a.text(i == 4 ? "24:00" : clock(i * 360), 11, MUTE, a.normal);
            label.setGravity(i == 0 ? Gravity.START : i == 4 ? Gravity.END : Gravity.CENTER);
            ticks.addView(
                    label,
                    new LinearLayout.LayoutParams(0, WRAP_CONTENT, (i == 0 || i == 4) ? 0.5f : 1f));
        }
    }

    void panel(Tower t) {
        PumpPlan p = a.store.pump(t.id);
        a.section(a.page, Lang.t("Pump schedule"));
        LinearLayout c = a.card(a.page);
        if (!p.enabled) {
            c.addView(a.strong(Lang.t("Schedule off")));
            a.paragraph(
                    c, Lang.t("Use your pump timer’s settings to preview the daily cycle here."));
        } else {
            LocalTime now = LocalTime.now();
            int minute = now.toSecondOfDay() / 60;
            boolean on = p.isOn(minute);
            int change = p.untilChange(minute);
            LinearLayout head = a.row();
            c.addView(head);
            a.flex(head, a.strong(summary(p)));
            TextView badge =
                    a.text(on ? Lang.t("ON") : Lang.t("OFF"), 14, on ? GREEN : GOLD, a.bold);
            badge.setBackground(a.shape(on ? SOFT : SAND, 11, 0));
            a.pad(badge, 10, 5);
            head.addView(badge);
            String crop = Lang.t("No planting");
            if (!t.crops.isEmpty()) {
                Garden.Crop newest = t.crops.get(0);
                for (Garden.Crop item : t.crops)
                    if (item.planted.isAfter(newest.planted)) newest = item;
                long days =
                        java.time.temporal.ChronoUnit.DAYS.between(newest.planted, LocalDate.now());
                crop =
                        (t.crops.size() > 1 ? Lang.t("Newest · ") : "")
                                + Lang.crop(newest.name)
                                + Lang.t(" · Day ")
                                + (days + 1);
            }
            a.paragraph(c, crop);
            TextView weather = a.text(a.weatherLabel() + "  ›", 14, GREEN, a.bold);
            weather.setOnClickListener(v -> a.weatherForm());
            a.pad(weather, 0, 6);
            c.addView(weather);
            a.paragraph(
                    c,
                    Lang.t("Scheduled ")
                            + (on ? Lang.t("OFF") : Lang.t("ON"))
                            + Lang.t(" at ")
                            + clock(minute + change)
                            + Lang.t(" · in ")
                            + change
                            + Lang.t(" min"));
            timeline(c, p, minute);
            a.paragraph(c, Lang.t("Green = ON  ·  Marker = now"));
            a.gap(c, 12);
            period(c, Lang.t("Day"), p.day, p.on, p.off);
            period(c, Lang.t("Night"), p.night, p.nightOn, p.nightOff);
            if (p.watts > 0)
                a.paragraph(
                        c, p.watts + " W  ·  ≈ " + Plant.decimal(p.kwh()) + Lang.t(" kWh / day"));
            if (p.mode == 2) {
                long age = java.time.temporal.ChronoUnit.DAYS.between(p.started, LocalDate.now());
                a.paragraph(
                        c,
                        Lang.t("Seedling plan · Day ")
                                + (age + 1)
                                + (age >= 6
                                        ? Lang.t(" · Check root reach and review the timer.")
                                        : Lang.t(" · Review after the first week.")));
            }
        }
        a.paragraph(
                c,
                Lang.t(
                        "Schedule only. Set your physical timer separately and verify flow at the"
                                + " tower."));
        a.action(
                c,
                p.enabled ? Lang.t("Edit pump schedule") : Lang.t("Set pump schedule"),
                true,
                () -> choose(t, p));
        if (p.enabled)
            a.action(
                    c,
                    Lang.t("Turn off preview"),
                    false,
                    () -> {
                        p.enabled = false;
                        save(t, p);
                    });
        Double temperature = a.temperature();
        if (p.enabled && temperature != null && temperature >= 32)
            a.paragraph(c, Lang.t("Check exposed roots and the reservoir in the heat."));
        a.action(c, Lang.t("Maintenance intervals"), false, () -> maintenance(t, p));
    }

    private void period(LinearLayout c, String label, int start, int on, int off) {
        LinearLayout r = a.row();
        c.addView(r);
        a.flex(r, a.text(label + " · " + clock(start), 14, INK, a.bold));
        r.addView(a.small(on + Lang.t("m on / ") + off + Lang.t("m off")));
        a.gap(c, 5);
    }

    void choose(Tower t, PumpPlan p) {
        new AlertDialog.Builder(a)
                .setTitle(Lang.t("Choose a timer plan"))
                .setItems(
                        new String[] {
                            Lang.t("Standard · 7 h/day"),
                            Lang.t("Hot sun · 9 h/day"),
                            Lang.t("Seedling · 6 h/day"),
                            Lang.t("Custom · Set times and cycles")
                        },
                        (dialog, i) -> edit(t, p, i))
                .setNegativeButton(Lang.t("Cancel"), null)
                .show();
    }

    private void edit(Tower t, PumpPlan old, int mode) {
        PumpPlan p = PumpPlan.read(old.encode());
        p.preset(mode);
        if (!old.enabled || old.mode != mode) p.started = LocalDate.now();
        Form f = a.new Form();
        f.hint(
                Lang.t(
                        "Each period starts ON. The next period restarts the cycle. Match your"
                                + " equipment’s instructions."));
        Button day = null, night = null;
        EditText on = null, off = null, nOn = null, nOff = null;
        if (mode == 3) {
            day = f.time(Lang.t("Day starts"), clock(p.day));
            on = f.input(Lang.t("Day ON (min)"), "" + p.on, MainActivity.NUM);
            off = f.input(Lang.t("Day OFF (min)"), "" + p.off, MainActivity.NUM);
            night = f.time(Lang.t("Night starts"), clock(p.night));
            nOn = f.input(Lang.t("Night ON (min)"), "" + p.nightOn, MainActivity.NUM);
            nOff = f.input(Lang.t("Night OFF (min)"), "" + p.nightOff, MainActivity.NUM);
        } else {
            a.gap(f.body, 15);
            period(f.body, Lang.t("Day"), p.day, p.on, p.off);
            period(f.body, Lang.t("Night"), p.night, p.nightOn, p.nightOff);
            f.hint(p.daily() + Lang.t(" scheduled daily. Choose Custom to change the times."));
        }
        Button d = day, n = night;
        EditText x = on, y = off, u = nOn, v = nOff;
        EditText watts =
                f.input(
                        Lang.t("Pump power in W (optional)"),
                        p.watts == 0 ? "" : "" + p.watts,
                        MainActivity.NUM);
        f.show(
                Lang.t(MODES[mode]) + Lang.t(" plan"),
                Lang.t("Save"),
                () -> {
                    if (mode == 3) {
                        p.day = LocalTime.parse(d.getText()).toSecondOfDay() / 60;
                        p.night = LocalTime.parse(n.getText()).toSecondOfDay() / 60;
                        p.on = a.number(x, 720);
                        p.off = a.number(y, 720);
                        p.nightOn = a.number(u, 720);
                        p.nightOff = a.number(v, 720);
                    }
                    p.watts = val(watts).isEmpty() ? 0 : a.number(watts, 9999);
                    p.enabled = true;
                    save(t, p);
                });
    }

    private void maintenance(Tower t, PumpPlan p) {
        Form f = a.new Form();
        f.hint(
                Lang.t(
                        "Pump flow and reservoir level are daily checks. Set other intervals in"
                                + " days. Leave a field blank to disable that task."));
        EditText[] values = new EditText[4];
        for (int i = 1; i < 4; i++)
            values[i] =
                    f.input(
                            Lang.t(TASKS[i]) + Lang.t(" (days)"),
                            p.intervals[i] == 0 ? "" : "" + p.intervals[i],
                            MainActivity.NUM);
        f.show(
                Lang.t("Maintenance"),
                Lang.t("Save"),
                () -> {
                    PumpPlan copy = PumpPlan.read(p.encode());
                    for (int i = 1; i < 4; i++)
                        copy.intervals[i] = val(values[i]).isEmpty() ? 0 : a.number(values[i], 365);
                    save(t, copy);
                });
    }

    void checks(LinearLayout c, Tower t, LocalDate today) {
        PumpPlan p = a.store.pump(t.id);
        for (int i = 0; i < 4; i++) {
            int k = i;
            boolean done = today.equals(p.completed[i]);
            if (p.intervals[i] == 0 || (!p.due(i, today) && !done)) continue;
            a.check(
                    c,
                    Lang.t(TASKS[i]),
                    done,
                    () -> {
                        p.completed[k] = done ? null : today;
                        save(t, p);
                    });
        }
        if (p.enabled && p.mode == 2 && !today.isBefore(p.started.plusDays(6)))
            a.action(c, Lang.t("Review seedling plan"), false, () -> choose(t, p));
        if (t.daysToHarvest(today) <= 0)
            a.action(c, Lang.t("Review harvest"), false, () -> a.open(t));
    }
}
