package com.armatura.widgetlab;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
// сам обновляет данные Steam для виджетов раз в заданное время
public class SteamSync extends BroadcastReceiver {
    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 77, new Intent(c, SteamSync.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (!Steam.hasWidgets(c) || Draw.prefs(c).getString("stid", "").isEmpty()) { am.cancel(pi); return; }
        long iv = Draw.prefs(c).getInt("stsync", 30) * 60000L;
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + iv, iv, pi);
    }
    @Override public void onReceive(Context c, Intent i) {
        Context app = c.getApplicationContext();
        Draw.jobs.execute(() -> {
            try {
                SharedPreferences s = Draw.prefs(app);
                Steam.cookie = s.getString("stcookie", null); Steam.apiKey = s.getString("stkey", "");
                Steam.load(s.getString("stid", "")); Steam.refreshAll(app); Draw.refresh(app);
            } catch (Throwable e) { android.util.Log.e("WidgetLab", "steam sync", e); }
        });
    }
}
