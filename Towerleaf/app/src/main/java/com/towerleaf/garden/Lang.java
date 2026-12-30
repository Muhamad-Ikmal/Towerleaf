package com.towerleaf.garden;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Stored app preference. Localise UI strings, never database keys or user input. */
final class Lang {
    static final String[] TAGS = {"en-GB", "ms-MY", "zh-CN", "ta-MY"};
    static final String[] NAMES = {"English", "Bahasa Melayu", "简体中文 (Mandarin)", "தமிழ்"};
    static final String[] SHORT = {"EN", "MS", "中文", "தமிழ்"};
    static volatile int current = 0;
    static volatile Locale locale = Locale.UK;
    private static volatile Map<String, String> text = Collections.emptyMap();

    // A user entry such as "Garden" must never be interpreted as a navigation label.
    private static final Set<String> crops =
            new HashSet<>(Arrays.asList("Butterhead", "Red oak lettuce"));
    private static final Set<String> care = new HashSet<>();
    private static final Map<String, String[]> common = new HashMap<>();
    private static boolean loaded;

    private static void loadDefaults(Context context) {
        if (loaded) return;
        Plant defaults = new Plant(0, "", "");
        Collections.addAll(
                care,
                defaults.water,
                defaults.food,
                defaults.harvest,
                PlantIndex.NO_PLAN,
                PlantIndex.NO_DOSE);
        try (BufferedReader in =
                new BufferedReader(
                        new InputStreamReader(
                                context.getAssets().open("plants.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isEmpty()) continue;
                String[] fields = line.split("\t", -1);
                crops.add(fields[0]);
                care.add(fields[3]);
            }
            try (BufferedReader extra =
                    new BufferedReader(
                            new InputStreamReader(
                                    context.getAssets().open("names.tsv"),
                                    StandardCharsets.UTF_8))) {
                String row;
                while ((row = extra.readLine()) != null) {
                    String[] f = row.split("\\t", -1);
                    common.put(f[2], Arrays.copyOfRange(f, 2, 6));
                }
            }
            loaded = true;
        } catch (IOException problem) {
            throw new IllegalStateException(problem);
        }
    }

    static String crop(String key) {
        String[] names = common.get(key);
        return names != null ? names[current] : crops.contains(key) ? t(key) : key;
    }

    static String note(String key) {
        return care.contains(key) ? t(key) : key;
    }

    static String keepNote(String value, String original) {
        return value.equals(note(original)) ? original : value;
    }

    private static Context localized(Context base, Locale language) {
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(language);
        return base.createConfigurationContext(cfg);
    }

    static synchronized Context wrap(Context base) {
        loadDefaults(base);
        int index =
                Arrays.asList(TAGS)
                        .indexOf(
                                base.getSharedPreferences("settings", 0)
                                        .getString("language", TAGS[0]));
        current = Math.max(0, index);
        locale = Locale.forLanguageTag(TAGS[current]);
        Context local = localized(base, locale);
        String[] source =
                localized(base, Locale.UK).getResources().getStringArray(R.array.messages);
        String[] target = local.getResources().getStringArray(R.array.messages);
        Map<String, String> fresh = new HashMap<>();
        for (int i = 0; i < Math.min(source.length, target.length); i++)
            fresh.put(source[i], target[i]);
        text = Collections.unmodifiableMap(fresh);
        return local;
    }

    static String t(String key) {
        return key == null ? "" : text.getOrDefault(key, key);
    }

    static String[] list(String[] values) {
        String[] labels = values.clone();
        for (int i = 0; i < labels.length; i++) labels[i] = t(labels[i]);
        return labels;
    }

    static String keep(String value, String original) {
        return value.equals(crop(original)) ? original : value;
    }

    static String sample(boolean demo, String value) {
        return demo ? t(value) : value;
    }

    static String countdown(long days) {
        if (days == Long.MAX_VALUE || days <= 0) return t(Garden.countdown(days));
        return t("Harvest in ") + days + t(days == 1 ? " day" : " days");
    }

    static DateTimeFormatter date() {
        return DateTimeFormatter.ofPattern(current == 2 ? "uuuu年M月d日" : "d MMM uuuu", locale);
    }

    static DateTimeFormatter heading() {
        return DateTimeFormatter.ofPattern(current == 2 ? "M月d日 EEEE" : "EEEE, d MMMM", locale);
    }

    static void choose(MainActivity activity) {
        new AlertDialog.Builder(activity)
                .setTitle(t("App language"))
                .setSingleChoiceItems(
                        NAMES,
                        current,
                        (dialog, i) -> {
                            dialog.dismiss();
                            if (i == current) return;
                            activity.getSharedPreferences("settings", 0)
                                    .edit()
                                    .putString("language", TAGS[i])
                                    .apply();
                            activity.recreate();
                        })
                .setNegativeButton(t("Cancel"), null)
                .show();
    }
}
