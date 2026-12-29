package com.aura.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.widget.RemoteViews;

/** Home screen widget: today's water, progress and a one tap add button. */
public class HydrateWidget extends AppWidgetProvider {
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        new HydrateWidget().onUpdate(c, m, m.getAppWidgetIds(new ComponentName(c, HydrateWidget.class)));
    }

    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        SharedPreferences p = c.getSharedPreferences("hydrate", 0);
        DB db = new DB(c);
        int total = db.total(DB.day(0)), goal = DB.goalFor(p, 0);
        db.close();
        String unit = p.getString("unit", "ml");
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_hydrate);
            v.setTextViewText(R.id.widget_amount, MainActivity.amount(total, unit));
            v.setTextViewText(R.id.widget_goal, "of " + MainActivity.amount(goal, unit));
            v.setProgressBar(R.id.widget_progress, goal, Math.min(total, goal), false);
            v.setTextViewText(R.id.widget_add, "+ " + MainActivity.amount(ReminderReceiver.glass(unit), unit));
            v.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            v.setOnClickPendingIntent(R.id.widget_add, ReminderReceiver.addAction(c));
            manager.updateAppWidget(id, v);
        }
    }
}
