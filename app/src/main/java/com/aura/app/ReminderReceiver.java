package com.aura.app;

import android.app.*;
import android.content.*;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Water reminders, plus the "add a glass" button used by the reminder and the widget. Not exported. */
public class ReminderReceiver extends BroadcastReceiver {
    private static final String ADD = "com.aura.app.ADD_GLASS";

    static int glass(String unit) { return unit.equals("oz") ? (int) Math.round(8 * MainActivity.OZ) : 250; }
    static PendingIntent addAction(Context c) {
        return PendingIntent.getBroadcast(c, 10, new Intent(c, ReminderReceiver.class).setAction(ADD),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static PendingIntent pending(Context c) {
        return PendingIntent.getBroadcast(c, 9, new Intent(c, ReminderReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c) {
        long ms = c.getSharedPreferences("hydrate", 0).getInt("interval", 60) * 60000L;
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE))
                .setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + ms, ms, pending(c));
    }
    static void cancel(Context c) { ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(pending(c)); }

    @Override public void onReceive(Context c, Intent i) {
        SharedPreferences p = c.getSharedPreferences("hydrate", 0);
        NotificationManager notifications = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) {
            if (p.getBoolean("setup", false)) schedule(c);
            return;
        }
        String unit = p.getString("unit", "ml");
        if (ADD.equals(i.getAction())) {
            DB db = new DB(c);
            db.add(glass(unit));
            db.close();
            notifications.cancel(31);
            HydrateWidget.refresh(c);
            return;
        }
        HydrateWidget.refresh(c); // also rolls the widget over to a new day
        String now = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        if (inQuiet(now, p.getString("quietStart", "22:00"), p.getString("quietEnd", "07:00"))) return;
        DB db = new DB(c);
        int left = DB.goalFor(p, 0) - db.total(DB.day(0));
        db.close();
        if (left <= 0) return; // no more reminders once the goal is reached
        if (Build.VERSION.SDK_INT >= 26)
            notifications.createNotificationChannel(new NotificationChannel("hydrate_reminders", "Hydration reminders",
                    NotificationManager.IMPORTANCE_DEFAULT));
        Notification n = new NotificationCompat.Builder(c, "hydrate_reminders")
                .setSmallIcon(R.drawable.ic_drop)
                .setContentTitle("Time for a water break")
                .setContentText(MainActivity.amount(left, unit) + " to go today")
                .setAutoCancel(true)
                .addAction(R.drawable.ic_add, "+ " + MainActivity.amount(glass(unit), unit), addAction(c))
                .setContentIntent(PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build();
        notifications.notify(31, n);
    }

    static boolean inQuiet(String now, String start, String end) {
        try {
            int x = Integer.parseInt(now.replace(":", "")), a = Integer.parseInt(start.replace(":", "")), b = Integer.parseInt(end.replace(":", ""));
            return a > b ? (x >= a || x < b) : (x >= a && x < b);
        } catch (NumberFormatException e) { return false; }
    }
}
