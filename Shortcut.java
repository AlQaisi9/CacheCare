package com.alqaisi9.cachecare;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;

public class Shortcut extends AppWidgetProvider {
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setOnClickPendingIntent(R.id.open, PendingIntent.getActivity(c, 0,
                new Intent(c,Main.class), PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids,v);
    }
}
