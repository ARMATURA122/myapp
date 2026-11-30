package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.os.*;
import android.widget.RemoteViews;
public class Anim extends Service {
    Handler h; HandlerThread th; static Anim live; Fp fp;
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
        th = new HandlerThread("anim"); th.start();
        h = new Handler(th.getLooper());
        h.post(new Runnable() { public void run() {
            long wait = 1000;
            if (getSystemService(PowerManager.class).isInteractive() && Draw.prefs(Anim.this).getBoolean("bg", false)) {
                AppWidgetManager m = AppWidgetManager.getInstance(Anim.this);
                int[] ids = m.getAppWidgetIds(new ComponentName(Anim.this, Widget.class));
                long begin = SystemClock.elapsedRealtime();
                for (int id : ids) {
                    RemoteViews v = new RemoteViews(getPackageName(), R.layout.widget);
                    v.setImageViewBitmap(R.id.img, Draw.frame(Anim.this, Draw.widget(Anim.this, id), begin / 1000.0,
                        Draw.size(Anim.this, id, 400)[0], Draw.size(Anim.this, id, 400)[1]));
                    v.setOnClickPendingIntent(R.id.img, Draw.tap(Anim.this, id));
                    m.updateAppWidget(id, v);
                }
                wait = Math.max(20, 1000 / Draw.prefs(Anim.this).getInt("fps", 8) - (SystemClock.elapsedRealtime() - begin));
                if (ids.length == 0) wait = 2000;
            }
            h.postDelayed(this, wait);
        }});
    }
    @Override public void onDestroy() { th.quit(); fp.hide(); unregisterReceiver(rx); live = null; }
}
