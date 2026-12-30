package com.towerleaf.garden;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

import java.time.LocalTime;
import java.time.ZonedDateTime;

/** One approximate daily alert. A one-shot alarm is recalculated after clock changes. */
public final class Reminder extends BroadcastReceiver {
    private static final String ACTION = "com.towerleaf.garden.DAILY";
    private static final String LATER = ACTION + ".LATER";
    private static final String CHANNEL = "garden_checks";

    static String time(Context c) {
        return c.getSharedPreferences("settings", 0).getString("alarm", "");
    }

    static void set(Context c, String value) {
        c.getSharedPreferences("settings", 0).edit().putString("alarm", value).apply();
        schedule(c);
    }

    private static boolean demo(Context c) {
        return c.getSharedPreferences("settings", 0).getBoolean("demo", true);
    }

    static void scheduleLater(Context c) {
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        PendingIntent op =
                PendingIntent.getBroadcast(
                        c,
                        13,
                        new Intent(c, Reminder.class).setAction(LATER),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarms.cancel(op);
        if (time(c).isEmpty()) return;
        long next = Long.MAX_VALUE;
        try (GardenStore store = new GardenStore(c, demo(c))) {
            for (Pot p : store.pots()) if (p.later > 0) next = Math.min(next, p.later);
        }
        if (next != Long.MAX_VALUE)
            alarms.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, Math.max(System.currentTimeMillis() + 1000, next), op);
    }

    static void schedule(Context c) {
        scheduleLater(c);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        PendingIntent op =
                PendingIntent.getBroadcast(
                        c,
                        10,
                        new Intent(c, Reminder.class).setAction(ACTION),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarms.cancel(op);
        if (time(c).isEmpty()) return;
        long when =
                Garden.nextAlarm(ZonedDateTime.now(), LocalTime.parse(time(c)))
                        .toInstant()
                        .toEpochMilli();
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, op);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        Lang.wrap(c);
        if (time(c).isEmpty()) return;
        boolean later = LATER.equals(intent.getAction());
        String message = Lang.t("Review pump flow, reservoir levels and harvest checks.");
        int due = 0;
        String first = "";
        if (later || ACTION.equals(intent.getAction())) {
            long now = System.currentTimeMillis();
            try (GardenStore store = new GardenStore(c, demo(c))) {
                for (Pot p : store.pots()) {
                    if (later && (p.later == 0 || p.later > now)) continue;
                    if (p.later > 0 && p.later <= now) {
                        p.later = 0;
                        store.savePot(p);
                    }
                    if (p.due(java.time.LocalDate.now(), now)) {
                        if (due == 0) first = Lang.sample(demo(c), p.name);
                        due++;
                    }
                }
            }
        }
        if (later) scheduleLater(c);
        else schedule(c);
        if (!later && !ACTION.equals(intent.getAction()) || later && due == 0) return;
        if (due > 0)
            message =
                    Lang.t("Check the soil in ")
                            + first
                            + (due == 1
                                    ? "."
                                    : Lang.t(" and ") + (due - 1) + Lang.t(" more pot(s)."))
                            + (later ? "" : Lang.t(" Review tower care too."));
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(
                new NotificationChannel(
                        CHANNEL, Lang.t("Daily care"), NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open =
                PendingIntent.getActivity(
                        c,
                        11,
                        new Intent(c, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                .putExtra("care", true),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(
                later ? 14 : 12,
                new Notification.Builder(c, CHANNEL)
                        .setSmallIcon(R.drawable.sprout)
                        .setContentTitle(
                                later
                                        ? Lang.t("Time to check the soil")
                                        : demo(c)
                                                ? Lang.t("Demo garden check")
                                                : Lang.t("Time for a garden check"))
                        .setContentText(message)
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build());
    }
}
