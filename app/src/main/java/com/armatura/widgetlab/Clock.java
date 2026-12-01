package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.widget.RemoteViews;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
public class Clock extends AppWidgetProvider {
    @Override public void onReceive(Context c, Intent i) { super.onReceive(c, i); update(c); }
    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, Clock.class));
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent next = PendingIntent.getBroadcast(c, 0, new Intent(c, Clock.class).setAction("tick"),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        int infos = Info.update(c);
        if (ids.length == 0 && infos == 0) { am.cancel(next); return; }
        for (int id : ids) {
            int[] z = Draw.size(c, id, 700);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.frame);
            v.setImageViewBitmap(R.id.img, render(c, z[0], z[1]));
            v.setOnClickPendingIntent(R.id.img, PendingIntent.getActivity(c, 100000 + id,
                new Intent(c, Main.class).putExtra("clock", true), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            m.updateAppWidget(id, v);
        }
        long at = (System.currentTimeMillis() / 60000 + 1) * 60000;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, at, next);
        else am.set(AlarmManager.RTC, at, next);
    }
    static final String[] PIXEL = {"01110100011001110101110011000101110", "00100011000010000100001000010001110",
        "01110100010000100010001000100011111", "11110000010000101110000010000111110", "00010001100101010010111110001000010",
        "11111100001111000001000011000101110", "00110010001000011110100011000101110", "11111000010001000100010000100001000",
        "01110100011000101110100011000101110", "01110100011000101111000010001001100"};
    static Bitmap glyph(Context c, int style, char ch) throws Exception {
        if (style == 0) {
            Bitmap g = BitmapFactory.decodeStream(c.getAssets().open("gothic/" + ch + ".png"));
            return Bitmap.createScaledBitmap(g, g.getWidth() * 200 / g.getHeight(), 200, true);
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(Color.WHITE);
        if (style == 1) {
            Bitmap b = Bitmap.createBitmap(140, 196, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(b);
            for (int i = 0; i < 35; i++)
                if (PIXEL[ch - '0'].charAt(i) == '1') cv.drawRect(i % 5 * 28, i / 5 * 28, i % 5 * 28 + 27, i / 5 * 28 + 27, p);
            return b;
        }
        File font = new File(c.getFilesDir(), "font.ttf");
        Typeface face = Typeface.create(style == 4 ? "serif" : "sans-serif-condensed", Typeface.BOLD);
        if (style == 5 && font.exists()) face = Typeface.createFromFile(font);
        p.setTypeface(face); p.setTextSize(260);
        if (style == 2) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); }
        Rect r = new Rect(); p.getTextBounds(String.valueOf(ch), 0, 1, r);
        Bitmap b = Bitmap.createBitmap(r.width() + 12, r.height() + 12, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawText(String.valueOf(ch), 6 - r.left, 6 - r.top, p);
        return Bitmap.createScaledBitmap(b, Math.max(1, b.getWidth() * 200 / b.getHeight()), 200, true);
    }
    static Bitmap render(Context c, int W, int H) {
        SharedPreferences s = Draw.prefs(c);
        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        try {
            p.setColor(Color.parseColor(s.getString("ckbg", "#00000000")));
            cv.drawRoundRect(0, 0, W, H, H * .12f, H * .12f, p); p.setColor(Color.WHITE);
            int mode = s.getInt("ckphoto", 0);
            Bitmap photo = mode == 0 ? null : Draw.load(new File(c.getFilesDir(), "clockphoto"), 500);
            String time = new SimpleDateFormat("HHmm", Locale.US).format(new Date());
            Bitmap[] g = new Bitmap[4];
            float total = mode == 1 && photo != null ? 150 : 70;
            for (int i = 0; i < 4; i++) { g[i] = glyph(c, s.getInt("ckstyle", 0), time.charAt(i)); total += g[i].getWidth() + 8; }
            float k = Math.min(W * .94f / total, H * .8f / 200);
            Bitmap layer = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); Canvas lc = new Canvas(layer);
            float x = (W - total * k) / 2, y = (H - 200 * k) / 2;
            for (int i = 0; i < 4; i++) {
                if (i == 2) {
                    if (mode != 1 || photo == null) {
                        lc.drawCircle(x + 35 * k, y + 65 * k, 13 * k, p); lc.drawCircle(x + 35 * k, y + 135 * k, 13 * k, p);
                    }
                    x += (mode == 1 && photo != null ? 150 : 70) * k;
                }
                lc.drawBitmap(g[i], null, new RectF(x, y, x + g[i].getWidth() * k, y + 200 * k), p);
                x += (g[i].getWidth() + 8) * k;
            }
            int dir = s.getInt("ckdir", 0);
            Paint grad = new Paint();
            grad.setShader(new LinearGradient(dir == 0 ? 0 : W * .15f, dir == 1 ? 0 : y, dir == 0 ? 0 : W * .85f, dir == 1 ? 0 : y + 200 * k,
                Color.parseColor(s.getString("ckc1", "#ffffff")), Color.parseColor(s.getString("ckc2", "#ff2030")), Shader.TileMode.CLAMP));
            grad.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            lc.drawRect(0, 0, W, H, grad);
            if (mode == 2) photo(cv, photo, s, W, H, p);
            cv.drawBitmap(layer, 0, 0, p);
            if (mode == 1) photo(cv, photo, s, W, H, p);
        } catch (Exception e) { p.setColor(Color.RED); p.setTextSize(24); cv.drawText(String.valueOf(e.getMessage()), 10, 40, p); }
        return out;
    }
    static void photo(Canvas cv, Bitmap b, SharedPreferences s, int W, int H, Paint p) {
        if (b == null) return;
        float h = H * .9f * s.getInt("cksize", 100) / 100, w = h * b.getWidth() / b.getHeight();
        cv.save(); cv.rotate(s.getInt("cktilt", -15), W / 2f, H / 2f);
        cv.drawBitmap(b, null, new RectF((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2), p);
        cv.restore();
    }
}
