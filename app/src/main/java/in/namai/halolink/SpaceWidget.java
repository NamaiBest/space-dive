// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.util.LinkedHashMap;
import java.util.Map;

/** One tap on the home screen starts Space Dive, through the same page and the same checks as the button in the app. */
public final class SpaceWidget extends AppWidgetProvider {
    private static ComponentName name(Context c) { return new ComponentName(c, SpaceWidget.class); }

    static boolean placed(Context c) {
        AppWidgetManager m = c.getSystemService(AppWidgetManager.class);
        return m != null && m.getAppWidgetIds(name(c)).length > 0;
    }
    /** The home screen asks the person before it adds anything. */
    static void offer(Context c) {
        AppWidgetManager m = c.getSystemService(AppWidgetManager.class);
        boolean asked = false;
        try { asked = m != null && m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(name(c), null, null); }
        catch (RuntimeException refused) { /* Say how to do it by hand. */ }
        if (!asked) PhoneExecutor.toast(c, "Hold an empty spot on your home screen, then choose Widgets and Space Dive.");
    }

    private static RemoteViews face(Context c, int layout) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        Intent start = SkydiveActivity.compose(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(c, 2, start, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Map<SizeF, RemoteViews> sizes = new LinkedHashMap<>();
        sizes.put(new SizeF(40, 40), face(c, R.layout.widget_small));
        RemoteViews narrow = face(c, R.layout.widget_wide), middle = face(c, R.layout.widget_wide);
        narrow.setViewVisibility(android.R.id.icon, View.GONE);
        narrow.setTextViewText(android.R.id.text1, "Speak");
        middle.setViewVisibility(android.R.id.icon, View.GONE);
        sizes.put(new SizeF(148, 40), narrow);
        sizes.put(new SizeF(196, 40), middle);
        sizes.put(new SizeF(232, 40), face(c, R.layout.widget_wide));
        m.updateAppWidget(ids, new RemoteViews(sizes));
    }
}
