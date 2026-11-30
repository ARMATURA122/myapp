package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.os.*;
import android.widget.RemoteViews;
public class Anim extends Service {
    Handler h; HandlerThread th;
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
        th = new HandlerThread("anim"); th.start();
        h = new Handler(th.getLooper());
        h.post(new Runnable() { public void run() {
            long wait = 1000;
            if (getSystemService(PowerManager.class).isInteractive()) {
                AppWidgetManager m = AppWidgetManager.getInstance(Anim.this);
                int[] ids = m.getAppWidgetIds(new ComponentName(Anim.this, Widget.class));
                long begin = SystemClock.elapsedRealtime();
                for (int id : ids) {
                    RemoteViews v = new RemoteViews(getPackageName(), R.layout.widget);
                    v.setImageViewBitmap(R.id.img, Draw.frame(Anim.this, Draw.prefs(Anim.this).getString("w" + id, "yinyang.py"), begin / 1000.0));
                    v.setOnClickPendingIntent(R.id.img, PendingIntent.getActivity(Anim.this, id,
                        new Intent(Anim.this, Main.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                    m.updateAppWidget(id, v);
                }
                wait = Math.max(20, 1000 / Draw.prefs(Anim.this).getInt("fps", 8) - (SystemClock.elapsedRealtime() - begin));
                if (ids.length == 0) wait = 2000;
            }
            h.postDelayed(this, wait);
        }});
    }
    @Override public void onDestroy() { th.quit(); }
}
