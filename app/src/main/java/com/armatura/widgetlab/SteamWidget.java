package com.armatura.widgetlab;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import java.io.File;
import java.util.HashMap;
import org.json.JSONArray;
import org.json.JSONObject;
// виджет Steam: профиль или игра с рамкой и анимированным фоном; рисуется на всю площадь виджета
class SteamWidget {
    static final HashMap<String, Object[]> jsons = new HashMap<>(); static final HashMap<String, Bitmap> imgs = new HashMap<>();
    static synchronized JSONObject json(Context c, String name) throws Exception {
        File f = new File(Draw.dir(c), name); Object[] e = jsons.get(name);
        if (e == null || (Long) e[0] != f.lastModified()) { e = new Object[] {f.lastModified(), new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"))}; jsons.put(name, e); }
        return (JSONObject) e[1];
    }
    static synchronized Bitmap img(Context c, String file) {
        if (file == null || file.isEmpty()) return null;
        File f = new File(new File(c.getFilesDir(), "steamimg"), file); if (!f.exists()) return null;
        String k = file + f.lastModified(); Bitmap b = imgs.get(k);
        if (b == null) { b = Draw.load(f, 700); if (imgs.size() > 12) imgs.clear(); if (b != null) imgs.put(k, b); }
        return b;
    }
    static void text(Canvas cv, Paint p, String s, float x, float y, float size, float maxW, int color) {
        p.setColor(color); p.setTextSize(size); float w = p.measureText(s); if (w > maxW) p.setTextSize(size * maxW / w); cv.drawText(s, x, y, p);
    }
    static String hrs(double h) { return String.format(java.util.Locale.US, h >= 100 ? "%.0f" : "%.1f", h); }
    static void avatar(Canvas cv, Paint p, Bitmap av, float x, float y, float d, int accent, boolean glow) {
        float cx = x + d / 2, cy = y + d / 2;
        if (av != null) {
            BitmapShader sh = new BitmapShader(Bitmap.createScaledBitmap(av, Math.max(1, (int) d), Math.max(1, (int) d), true), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix mt = new Matrix(); mt.setTranslate(x, y); sh.setLocalMatrix(mt); p.setStyle(Paint.Style.FILL); p.setShader(sh); cv.drawCircle(cx, cy, d / 2, p); p.setShader(null);
        } else { p.setStyle(Paint.Style.FILL); p.setColor(accent | 0xFF000000); cv.drawCircle(cx, cy, d / 2, p); }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d * .045f); p.setColor(accent | 0xFF000000);
        if (glow) p.setShadowLayer(d * .08f, 0, 0, accent | 0xFF000000);
        cv.drawCircle(cx, cy, d / 2, p); p.clearShadowLayer(); p.setStyle(Paint.Style.FILL);
    }
    static void draw(Context c, String name, double t, Canvas cv, int W, int H) throws Exception { draw(c, json(c, name), t, cv, W, H); }
    // пример для вкладки Steam: рисуется теми же настройками, что и настоящий виджет
    static Bitmap sample(Context c, double t, boolean game, int W, int H) throws Exception {
        JSONObject o = new JSONObject().put("name", "Player").put("state", "В сети").put("games", 128).put("hours", 2431.5)
            .put("top", new JSONArray().put(new JSONObject().put("id", "0").put("name", "Dungeon Quest").put("h", 612.4)));
        if (game) o.put("game", new JSONObject().put("id", "0").put("name", "Cyber Racers").put("h", 412.3).put("done", 34).put("total", 50));
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); draw(c, o, t, new Canvas(b), W, H); return b;
    }
    static void draw(Context c, JSONObject o, double t, Canvas cv, int W, int H) throws Exception {
        SharedPreferences s = Draw.prefs(c);
        int accent = Color.parseColor(s.getString("stcol", "#8b5cf6")) & 0xFFFFFF, frame = s.getInt("stframe", 0), bg = s.getInt("stbg", 0);
        float tau = 6.2831855f, ph = (float) ((t % 6) / 6.0), m = Math.min(W, H), rad = m * .09f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); RectF full = new RectF(0, 0, W, H);
        android.graphics.Path clip = new android.graphics.Path(); clip.addRoundRect(full, rad, rad, android.graphics.Path.Direction.CW);
        cv.save(); cv.clipPath(clip); cv.drawColor(0xFF140C20);
        JSONObject game = o.optJSONObject("game"); JSONArray top = o.optJSONArray("top");
        String hid = game != null ? game.optString("id") : top != null && top.length() > 0 ? top.getJSONObject(0).optString("id") : "";
        Bitmap hb = bg == 1 && !hid.isEmpty() ? img(c, "header_" + hid + ".jpg") : null;
        if (hb != null) {
            float k = Math.max(W / (float) hb.getWidth(), H / (float) hb.getHeight()) * (1.05f + .03f * (float) Math.sin(ph * tau)), bw = hb.getWidth() * k, bh = hb.getHeight() * k;
            cv.drawBitmap(hb, null, new RectF((W - bw) / 2, (H - bh) / 2, (W + bw) / 2, (H + bh) / 2), p); cv.drawColor(0xC00D0714);
        } else if (bg == 0 || bg == 1) {
            for (int i = 0; i < 3; i++) {
                float a = ph * tau * (1 + i % 2) + i * 2.1f, b2 = ph * tau + i * 1.7f, cx = W * (.5f + .35f * (float) Math.sin(a)), cy = H * (.5f + .35f * (float) Math.cos(b2));
                int col = i == 1 ? 0x2F7BFF : accent;
                p.setShader(new RadialGradient(cx, cy, Math.max(W, H) * .6f, col | 0x77000000, col, Shader.TileMode.CLAMP)); cv.drawRect(full, p);
            }
            p.setShader(null);
        }
        boolean wide = W >= H * 1.15f; float pad = m * .07f; p.setTypeface(Typeface.DEFAULT_BOLD); p.setStyle(Paint.Style.FILL);
        Bitmap av = img(c, o.optString("avatar"));
        if (game == null) {
            float d = wide ? Math.min(H - 2 * pad, W * .34f) : Math.min(W - 2 * pad, H * .34f);
            float ax = wide ? pad : (W - d) / 2, ay = wide ? (H - d) / 2 : pad;
            avatar(cv, p, av, ax, ay, d, accent, frame == 0);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(wide ? Paint.Align.LEFT : Paint.Align.CENTER);
            float tx = wide ? ax + d + pad : W / 2f, tw = wide ? W - tx - pad : W - 2 * pad, ty = wide ? H * .32f : ay + d + pad + m * .1f;
            text(cv, p, o.optString("name"), tx, ty, m * .12f, tw, Color.WHITE);
            text(cv, p, o.optString("state"), tx, ty + m * .09f, m * .06f, tw, 0xFFC4B5FD);
            if (o.optInt("games") > 0) text(cv, p, "Игр: " + o.optInt("games") + " · Часов: " + hrs(o.optDouble("hours")), tx, ty + m * .19f, m * .07f, tw, Color.WHITE);
            if (top != null && top.length() > 0) { JSONObject g0 = top.getJSONObject(0); text(cv, p, g0.optString("name") + " · " + hrs(g0.optDouble("h")) + " ч", tx, ty + m * .27f, m * .055f, tw, 0xFFDDD0F5); }
        } else {
            float d = m * .17f; avatar(cv, p, av, pad, pad, d, accent, frame == 0);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.LEFT);
            text(cv, p, o.optString("name"), pad * 1.5f + d, pad + d * .62f, m * .07f, W - pad * 2.5f - d, Color.WHITE);
            float base = H - pad; int done = game.optInt("done", -1), total = game.optInt("total", 0); float line = base;
            if (done >= 0 && total > 0) {
                p.setColor(0x44FFFFFF); cv.drawRoundRect(pad, base - m * .035f, W - pad, base, m * .02f, m * .02f, p);
                p.setColor(accent | 0xFF000000); cv.drawRoundRect(pad, base - m * .035f, pad + (W - 2 * pad) * done / (float) total, base, m * .02f, m * .02f, p);
                text(cv, p, "Достижения " + done + " / " + total, pad, base - m * .06f, m * .055f, W - 2 * pad, Color.WHITE); line = base - m * .14f;
            } else line = base - m * .04f;
            text(cv, p, hrs(game.optDouble("h")) + " ч в игре", pad, line, m * .07f, W - 2 * pad, 0xFFC4B5FD);
            text(cv, p, game.optString("name"), pad, line - m * .09f, m * .115f, W - 2 * pad, Color.WHITE);
        }
        cv.restore();
        float fw = m * .028f; RectF fr = new RectF(fw / 2, fw / 2, W - fw / 2, H - fw / 2); float rr = rad - fw / 2;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(fw);
        if (frame == 0) {
            SweepGradient sg = new SweepGradient(W / 2f, H / 2f, new int[] {0xFF000000 | accent, 0xFFFFFFFF, 0xFF000000 | accent, accent, 0xFF000000 | accent}, new float[] {0, .12f, .25f, .6f, 1f});
            Matrix mx = new Matrix(); mx.setRotate(ph * 360, W / 2f, H / 2f); sg.setLocalMatrix(mx);
            p.setShader(sg); p.setShadowLayer(fw * 1.5f, 0, 0, 0xFF000000 | accent); cv.drawRoundRect(fr, rr, rr, p); p.setShader(null); p.clearShadowLayer();
        } else if (frame == 1) {
            float x0 = W * (.5f + .7f * (float) Math.sin(ph * tau)) - W * .3f;
            p.setShader(new LinearGradient(x0, 0, x0 + W * .6f, H, new int[] {0xFFB8860B, 0xFFFFF3B0, 0xFFB8860B}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
            cv.drawRoundRect(fr, rr, rr, p); p.setShader(null);
        } else if (frame == 2) { p.setColor(0x66FFFFFF); cv.drawRoundRect(fr, rr, rr, p); }
    }
}
