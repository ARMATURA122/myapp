package com.armatura.widgetlab;
import android.appwidget.*;
import android.content.Context;
public class Widget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try { Anim.start(c); } catch (Exception ignored) { }
    }
}
