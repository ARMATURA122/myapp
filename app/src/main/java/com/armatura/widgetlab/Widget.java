package com.armatura.widgetlab;
import android.appwidget.*;
import android.content.Context;
public class Widget extends AppWidgetProvider {
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
        onUpdate(c, m, new int[] { id });
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        if (Draw.prefs(c).getBoolean("bg", false)) {
            try { Anim.start(c); } catch (Exception ignored) { }
            return;
        }
        PendingResult r = goAsync();
        new Thread(() -> { try { for (int id : ids) Draw.push(c, id); } finally { r.finish(); } }).start();
    }
}
