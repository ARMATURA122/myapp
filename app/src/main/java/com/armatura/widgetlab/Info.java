package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.widget.RemoteViews;
import java.io.*;
import java.util.*;
public class Info extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { update(c); }
    static int update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, Info.class));
        for (int id : ids) {
            int[] z = Draw.size(c, id, 600);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.frame);
            v.setImageViewBitmap(R.id.img, render(c, z[0], z[1]));
            v.setOnClickPendingIntent(R.id.img, PendingIntent.getActivity(c, 200000 + id,
                new Intent(c, Main.class).putExtra("phone", true), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            m.updateAppWidget(id, v);
        }
        return ids.length;
    }
    static String read(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) { return r.readLine(); } catch (Exception e) { return null; }
    }
    static String gb(long b) { return String.format(Locale.US, "%.1f", b / 1073741824.0); }
    static List<Object[]> data(Context c) {
        SharedPreferences s = Draw.prefs(c);
        List<Object[]> l = new ArrayList<>();
        if (s.getBoolean("ifcpu", true)) {
            int n = Runtime.getRuntime().availableProcessors();
            String name = Build.VERSION.SDK_INT >= 31 && !Build.SOC_MODEL.isEmpty() ? Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL : Build.HARDWARE;
            double cur = 0, max = 0; int k = 0;
            for (int i = 0; i < n; i++) {
                String a = read("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq"), b = read("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
                try { cur += Double.parseDouble(a.trim()); max += Double.parseDouble(b.trim()); k++; } catch (Exception ignored) { }
            }
            String f = k > 0 ? String.format(Locale.US, " · %.2f ГГц", cur / k / 1e6) : "";
            l.add(new Object[] {"ПРОЦЕССОР", name + " · " + n + " ядер" + f, k > 0 ? cur / max : -1.0});
        }
        if (s.getBoolean("ifram", true)) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            c.getSystemService(ActivityManager.class).getMemoryInfo(mi);
            l.add(new Object[] {"ОПЕРАТИВНАЯ ПАМЯТЬ", gb(mi.totalMem - mi.availMem) + " / " + gb(mi.totalMem) + " ГБ", (mi.totalMem - mi.availMem) / (double) mi.totalMem});
        }
        if (s.getBoolean("ifmem", true)) {
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            long t = fs.getTotalBytes(), u = t - fs.getAvailableBytes();
            l.add(new Object[] {"ХРАНИЛИЩЕ", gb(u) + " / " + gb(t) + " ГБ", u / (double) t});
        }
        if (s.getBoolean("ifbat", true)) {
            Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int lv = b.getIntExtra("level", 0) * 100 / Math.max(1, b.getIntExtra("scale", 100));
            boolean ch = b.getIntExtra("status", 0) == 2;
            l.add(new Object[] {"БАТАРЕЯ", lv + "%" + (ch ? " · заряжается" : "") + " · " + b.getIntExtra("temperature", 0) / 10 + "°C", lv / 100.0});
        }
        if (s.getBoolean("ifsys", true)) {
            long up = SystemClock.elapsedRealtime() / 60000;
            l.add(new Object[] {"СИСТЕМА", Build.MODEL + " · Android " + Build.VERSION.RELEASE + " · " + up / 60 + " ч " + up % 60 + " м", -1.0});
        }
        return l;
    }
    static Bitmap render(Context c, int W, int H) {
        SharedPreferences s = Draw.prefs(c);
        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        try {
            p.setColor(Color.parseColor(s.getString("ifbg", "#000000"))); cv.drawRoundRect(0, 0, W, H, H * .08f, H * .08f, p);
            int tx = Color.parseColor(s.getString("iftx", "#ffffff")), ac = Color.parseColor(s.getString("ifc1", "#2f7bff"));
            List<Object[]> l = data(c);
            if (l.isEmpty()) return out;
            float row = H / (float) l.size(), size = Math.min(row * .3f, W * .05f), pad = W * .05f;
            boolean bars = s.getInt("ifbars", 0) == 0;
            for (int i = 0; i < l.size(); i++) {
                Object[] o = l.get(i); float y = i * row;
                p.setColor(tx & 0x99FFFFFF | 0x99000000); p.setTextSize(size * .65f); p.setTypeface(Typeface.DEFAULT);
                cv.drawText((String) o[0], pad, y + row * .3f, p);
                p.setColor(tx); p.setTextSize(size); p.setTypeface(Typeface.DEFAULT_BOLD);
                cv.drawText((String) o[1], pad, y + row * .62f, p);
                double fr = (Double) o[2];
                if (bars && fr >= 0) {
                    p.setColor(tx & 0x33FFFFFF | 0x33000000); cv.drawRoundRect(pad, y + row * .72f, W - pad, y + row * .8f, 99, 99, p);
                    p.setColor(ac); cv.drawRoundRect(pad, y + row * .72f, pad + (W - 2 * pad) * (float) Math.min(1, fr), y + row * .8f, 99, 99, p);
                }
            }
        } catch (Exception e) { p.setColor(Color.RED); cv.drawText(String.valueOf(e), 10, 40, p); }
        return out;
    }
}
