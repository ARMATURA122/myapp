package com.armatura.widgetlab;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.widget.RemoteViews;
import android.graphics.*;
import android.view.WindowManager;
import com.chaquo.python.Python;
import org.json.JSONArray;
import java.io.File;
class Draw {
    // размеры и положение для обычного и перевёрнутого экрана хранятся отдельно (ключ с буквой L)
    static int[] screen(Context c) { Point p = new Point(); c.getSystemService(WindowManager.class).getDefaultDisplay().getRealSize(p); return new int[] {p.x, p.y}; }
    static boolean land(Context c) { int[] s = screen(c); return s[0] > s[1]; }
    static int gk(Context c, String base, int def) { SharedPreferences s = prefs(c); return s.getInt(k(c, base), s.getInt(base, def)); }
    static String k(Context c, String base) { return land(c) ? base + "L" : base; }
    // экономия батареи: включена системная или заряд ниже порога без зарядки
    static boolean lastLow; static boolean fastVal; static long fastAt;
    // сохранённый результат на 2 секунды, чтобы не опрашивать систему каждый кадр
    static boolean saverFast(Context c) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - fastAt > 2000) { fastAt = now; fastVal = saver(c); }
        return fastVal;
    }
    static String pauseReason(Context c) {
        SharedPreferences sp = prefs(c);
        android.media.AudioManager am = c.getSystemService(android.media.AudioManager.class);
        if (sp.getBoolean("pausecall", false) && am.getMode() != android.media.AudioManager.MODE_NORMAL) return "звонок или голосовой чат";
        if (sp.getBoolean("pausemusic", false) && am.isMusicActive()) return "играет звук";
        if (android.os.Build.VERSION.SDK_INT >= 29 && sp.getBoolean("pausehot", false)
                && c.getSystemService(android.os.PowerManager.class).getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_SEVERE) return "сильный перегрев";
        if (!sp.getBoolean("saver", true)) return null;
        if (c.getSystemService(android.os.PowerManager.class).isPowerSaveMode()) return "режим экономии батареи";
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return null;
        int lv = b.getIntExtra("level", 100) * 100 / Math.max(1, b.getIntExtra("scale", 100));
        boolean low = lv <= sp.getInt("savlvl", 20) + (lastLow ? 2 : 0) && b.getIntExtra("plugged", 0) == 0;
        lastLow = low; return low ? "низкий заряд" : null;
    }
    static boolean saver(Context c) { return pauseReason(c) != null; }
    static String extrasCache = "{}"; static long extrasAt;
    // данные для скриптов: заряд, время, погода, играющий трек
    static synchronized String extras(Context c) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - extrasAt < 1000) return extrasCache;
        extrasAt = now;
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b != null) {
                o.put("battery", b.getIntExtra("level", 0) * 100 / Math.max(1, b.getIntExtra("scale", 100)));
                o.put("charging", b.getIntExtra("plugged", 0) != 0); o.put("temp", b.getIntExtra("temperature", 0) / 10.0);
            }
            java.util.Calendar cal = java.util.Calendar.getInstance();
            o.put("hour", cal.get(java.util.Calendar.HOUR_OF_DAY)); o.put("minute", cal.get(java.util.Calendar.MINUTE)); o.put("second", cal.get(java.util.Calendar.SECOND));
            o.put("weather", Weather.code); o.put("is_day", Weather.day == 1);
            String track = ""; boolean playing = false; Island is = Island.live;
            if (is != null && is.player != null) {
                android.media.MediaMetadata md = is.player.getMetadata();
                if (md != null && md.getString(android.media.MediaMetadata.METADATA_KEY_TITLE) != null) track = md.getString(android.media.MediaMetadata.METADATA_KEY_TITLE);
                playing = is.playing(is.player);
            }
            o.put("track", track); o.put("playing", playing);
            extrasCache = o.toString();
        } catch (Exception ignored) { }
        return extrasCache;
    }
    // скорость зарядки в ваттах и время до полной
    static String chargeInfo(Context c) {
        try {
            android.os.BatteryManager bm = c.getSystemService(android.os.BatteryManager.class);
            long ua = Math.abs(bm.getLongProperty(android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)); if (ua > 0 && ua < 20000) ua *= 1000;
            Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            double v = b == null ? 4000 : b.getIntExtra("voltage", 4000); if (v > 100000) v /= 1000;
            double w = ua / 1e6 * v / 1000.0;
            long ms = android.os.Build.VERSION.SDK_INT >= 28 ? bm.computeChargeTimeRemaining() : -1;
            String s = w >= 0.5 ? Math.round(w * 10) / 10.0 + " Вт" : "";
            if (ms > 0) { long m = ms / 60000; s += (s.isEmpty() ? "" : " · ") + (m >= 60 ? m / 60 + " ч " + m % 60 + " мин" : m + " мин") + " до полной"; }
            return s;
        } catch (Exception e) { return ""; }
    }
    static File dir(Context c) { File d = new File(c.getFilesDir(), "widgets"); d.mkdirs(); return d; }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("p", 0); }
    static Bitmap frame(Context c, String name, double t) { return frame(c, name, t, 400, 400); }
    static int[] size(Context c, int id, int max) {
        android.os.Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(id);
        int w = Math.max(1, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150));
        int h = Math.max(1, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150));
        java.util.ArrayList<android.util.SizeF> sizes = o.getParcelableArrayList("appWidgetSizes");
        if (sizes != null && !sizes.isEmpty()) { android.util.SizeF z = land(c) ? sizes.get(sizes.size() - 1) : sizes.get(0); w = Math.max(1, (int) z.getWidth()); h = Math.max(1, (int) z.getHeight()); }
        float k = (float) max / Math.max(w, h);
        return new int[] { Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)) };
    }
    static int tint(int color, String tint) {
        if (tint.isEmpty()) return color;
        int t = Color.parseColor(tint);
        float v = Math.max(Color.red(color), Math.max(Color.green(color), Color.blue(color))) / 255f;
        return Color.argb(Color.alpha(color), (int) (Color.red(t) * v), (int) (Color.green(t) * v), (int) (Color.blue(t) * v));
    }
    static final java.util.HashMap<String, Movie> gifs = new java.util.HashMap<>();
    static synchronized Movie gif(Context c, String n) {
        String path = new File(dir(c), n).getPath();
        if (!gifs.containsKey(path)) gifs.put(path, Movie.decodeFile(path));
        return gifs.get(path);
    }
    static final java.util.concurrent.ConcurrentHashMap<String, Bitmap> stills = new java.util.concurrent.ConcurrentHashMap<>();
    static boolean media(String n) { return n.endsWith(".gif") || n.endsWith(".png") || n.endsWith(".steam"); }
    static double[] loop(Context c, String n) {
        if (n.endsWith(".png")) return new double[] { 0, 1 };
        if (n.endsWith(".steam")) return new double[] { 0, 6 };
        if (n.endsWith(".gif")) {
            Movie m = gif(c, n);
            return new double[] { 0, m == null || m.duration() == 0 ? 1 : m.duration() / 1000.0 };
        }
        try { return Scripts.loop(c, n); } catch (Exception e) { return new double[] {0, 4}; }
    }
    static Bitmap frame(Context c, String name, double t, int W, int H) { return frame(c, name, t, W, H, false); }
    static Bitmap frame(Context c, String name, double t, int W, int H, boolean clear) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.parseColor(clear || media(name) && !prefs(c).contains("bk" + name) ? "#00000000" : prefs(c).getString("bk" + name, "#05070b")));
        float round = Math.min(W, H) * .09f;
        cv.drawRoundRect(0, 0, W, H, round, round, p);
        String tn = prefs(c).getString("tint" + name, "");
        int fit = prefs(c).getInt("fit" + name, 0);
        float sx = W / 400f, sy = H / 400f;
        if (fit == 0) sx = sy = Math.min(sx, sy);
        if (fit == 1) sx = sy = Math.max(sx, sy);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        float z = prefs(c).getFloat("z" + name, 1f);
        cv.save();
        cv.translate(W / 2f, H / 2f);
        cv.scale(sx * z, sy * z);
        cv.translate(prefs(c).getInt("ox" + name, 0) - 200, prefs(c).getInt("oy" + name, 0) - 200);
        try {
            if (name.endsWith(".steam")) { cv.setMatrix(null); SteamWidget.draw(c, name, t, cv, W, H, !clear); return b; }
            if (name.endsWith(".png")) {
                Bitmap st = stills.computeIfAbsent(name, k -> load(new File(dir(c), k), 1800));
                float k = 400f / Math.max(st.getWidth(), st.getHeight());
                cv.translate(200, 200); cv.scale(k, k);
                cv.drawBitmap(st, -st.getWidth() / 2f, -st.getHeight() / 2f, p);
                cv.restore(); border(c, cv, name, W, H);
                return b;
            }
            if (name.endsWith(".gif")) {
                Movie m = gif(c, name);
                m.setTime((int) ((long) (t * 1000) % Math.max(1, m.duration())));
                float k = 400f / Math.max(m.width(), m.height());
                cv.translate(200, 200); cv.scale(k, k);
                synchronized (m) { m.draw(cv, -m.width() / 2f, -m.height() / 2f); }
                cv.restore(); border(c, cv, name, W, H);
                return b;
            }
            SharedPreferences s = prefs(c);
            String json = Scripts.render(c, new File(dir(c), name).getPath(), t, s.getString("text", "balance"), s.getString("color", "#2f7bff"));
            JSONArray all = new JSONArray(json);
            for (int i = 0; i < all.length(); i++) {
                JSONArray a = all.getJSONArray(i);
                String k = a.getString(0);
                if (k.equals("p")) { photo(c, cv, p); continue; }
                p.setStyle(Paint.Style.FILL);
                p.setColor(tint(Color.parseColor(a.getString(1)), tn));
                float x = f(a, 2), y = f(a, 3);
                if (k.equals("t")) {
                    p.setTextSize(f(a, 4)); p.setTextAlign(Paint.Align.CENTER);
                    cv.drawText(a.getString(5), x, y, p);
                } else if (k.equals("c")) cv.drawCircle(x, y, f(a, 4), p);
                else if (k.equals("r")) cv.drawRect(x, y, x + f(a, 4), y + f(a, 5), p);
                else if (k.equals("l")) { p.setStrokeWidth(f(a, 6)); cv.drawLine(x, y, f(a, 4), f(a, 5), p); }
            }
        } catch (Throwable e) {
            cv.restore(); cv.save();
            p.setColor(Color.RED); p.setTextSize(15); p.setTextAlign(Paint.Align.LEFT);
            String m = String.valueOf(e.getMessage());
            for (int i = 0; i * 40 < m.length() && i < 18; i++)
                cv.drawText(m.substring(i * 40, Math.min(m.length(), i * 40 + 40)), 12, 40 + i * 20, p);
        }
        cv.restore();
        if (!clear) border(c, cv, name, W, H);
        return b;
    }
    static void border(Context c, Canvas cv, String name, int W, int H) {
        String col = prefs(c).getString("br" + name, "");
        if (col.isEmpty()) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setColor(Color.parseColor(col));
        float s = Math.min(W, H), w = s * .015f, r = s * .09f;
        p.setStrokeWidth(w); p.setShadowLayer(w * 2, 0, 0, p.getColor());
        cv.drawRoundRect(w * 2, w * 2, W - w * 2, H - w * 2, r, r, p);
    }
    static String widget(Context c, int id) {
        String n = prefs(c).getString("w" + id, null);
        if (n == null) {
            n = prefs(c).getString("pending", "yinyang.py");
            prefs(c).edit().putString("w" + id, n).apply();
        }
        return n;
    }
    static PendingIntent tap(Context c, int id) {
        return PendingIntent.getActivity(c, id, new Intent(c, Main.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    // анимация без фонового режима: кадры крутит сам лаунчер
    // фон и содержимое виджета Steam рисуются отдельно: фон заполняет весь виджет, а карточка не обрезается
    static Bitmap steamLayer(Context c, String n, double t, int W, int H, int layer, boolean round) throws Exception {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        SteamWidget.draw(c, SteamWidget.json(c, n), t, new Canvas(b), W, H, round, layer); return b;
    }
    static void push(Context c, int id) {
        try {
            String n = widget(c, id);
            double[] l = loop(c, n);
            double start = l[0], len = l[1];
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.flip);
            v.removeAllViews(R.id.flip);
            boolean steam = n.endsWith(".steam"), still = steam && !prefs(c).getBoolean("stanim", false);
            int count = still ? 1 : steam ? 10 : (int) Math.max(12, Math.min(60, len * 15));
            // больше кадров = меньше размер, чтобы уложиться в лимит памяти виджета; один кадр можно сделать очень чётким
            int[] z = size(c, id, still ? 1100 : steam ? 400 : (int) Math.min(300, Math.sqrt(8000000.0 / 4 / count))), zb = size(c, id, still ? 500 : 300);
            for (int i = 0; i < count; i++) {
                RemoteViews fr = new RemoteViews(c.getPackageName(), steam ? R.layout.frame_fill : R.layout.frame);
                double tt = still ? 1.5 : start + len * i / count;
                if (steam) { fr.setImageViewBitmap(R.id.bg, steamLayer(c, n, tt, zb[0], zb[1], 1, false)); fr.setImageViewBitmap(R.id.img, steamLayer(c, n, tt, z[0], z[1], 2, true)); }
                else fr.setImageViewBitmap(R.id.img, frame(c, n, tt, z[0], z[1]));
                v.addView(R.id.flip, fr);
            }
            v.setInt(R.id.flip, "setFlipInterval", (int) Math.max(33, len * 1000 / count));
            v.setOnClickPendingIntent(R.id.flip, tap(c, id));
            AppWidgetManager.getInstance(c).updateAppWidget(id, v);
        } catch (Exception e) { android.util.Log.e("WidgetLab", "push", e); }
    }
    static final java.util.concurrent.ConcurrentHashMap<String, Bitmap> thumbs = new java.util.concurrent.ConcurrentHashMap<>();
    static Bitmap photoCache; static long photoTime;
    static final java.util.concurrent.ScheduledExecutorService jobs = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
    static java.util.concurrent.Future<?> pending;
    // всё тяжёлое идёт в одном фоновом потоке; частые изменения объединяются
    static synchronized void refresh(Context context) {
        Context c = context.getApplicationContext();
        thumbs.clear(); SteamSync.schedule(c);
        if (Layers.live != null) Layers.live.reload();
        if (prefs(c).getBoolean("fpen", false)) Anim.start(c); else c.stopService(new Intent(c, Anim.class));
        if (Island.live != null) Island.live.update();
        if (pending != null) pending.cancel(false);
        pending = jobs.schedule(() -> {
            Clock.update(c);
            for (int id : AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, Widget.class))) push(c, id);
        }, 300, java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    static float f(JSONArray a, int i) throws Exception { return (float) a.getDouble(i); }
    static void photo(Context c, Canvas cv, Paint p) {
        File file = new File(c.getFilesDir(), "photo");
        if (photoCache == null || photoTime != file.lastModified()) { photoCache = load(file, 400); photoTime = file.lastModified(); }
        Bitmap b = photoCache;
        if (b == null) return;
        int n = Math.min(b.getWidth(), b.getHeight()), x = (b.getWidth() - n) / 2, y = (b.getHeight() - n) / 2;
        cv.drawBitmap(b, new Rect(x, y, x + n, y + n), new Rect(0, 0, 400, 400), p);
    }
    static Bitmap load(File file, int max) {
        String path = file.getPath();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true; BitmapFactory.decodeFile(path, o);
        o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / max);
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(path, o);
    }
}
