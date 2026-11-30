package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.os.*;
import android.widget.RemoteViews;
public class Anim extends Service {
    static Anim live; Fp fp;
    final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!Draw.prefs(c).getBoolean("fpen", false)) return;
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) fp.hide();
            else if (Intent.ACTION_USER_PRESENT.equals(i.getAction()) || Draw.prefs(c).getBoolean("fpon", false)) fp.show();
        }
    };
    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (Draw.prefs(this).getBoolean("fpen", false)) fp.prepare();
        return START_STICKY;
    }
    static void start(Context c) {
        Intent i = new Intent(c, Anim.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        Notification.Builder n;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("a", "Анимация", NotificationManager.IMPORTANCE_MIN));
            n = new Notification.Builder(this, "a");
        } else n = new Notification.Builder(this);
        startForeground(1, n.setContentTitle("Виджеты работают").setSmallIcon(android.R.drawable.ic_media_play).build());
        live = this; fp = new Fp(this);
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(rx, f);
    }
    @Override public void onDestroy() { fp.hide(); unregisterReceiver(rx); live = null; }
}
