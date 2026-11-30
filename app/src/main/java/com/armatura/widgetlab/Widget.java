package com.armatura.widgetlab;
import android.appwidget.*;
import android.content.Context;
public class Widget extends AppWidgetProvider {
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
        onUpdate(c, m, new int[] { id });
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        PendingResult r = goAsync();
        Draw.jobs.execute(() -> { try { for (int id : ids) Draw.push(c, id); } finally { r.finish(); } });
    }
}
