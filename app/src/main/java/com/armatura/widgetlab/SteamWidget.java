package com.armatura.widgetlab;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;
// виджеты Steam: полный профиль, карточка игры и мини-виджет с одним числом; рисуются на всю площадь виджета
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
        if (b == null) { b = Draw.load(f, 800); if (imgs.size() > 24) imgs.clear(); if (b != null) imgs.put(k, b); }
        return b;
    }
    static void text(Canvas cv, Paint p, String s, float x, float y, float size, float maxW, int color) {
        p.setColor(color); p.setTextSize(size); float w = p.measureText(s); if (w > maxW && maxW > 0) p.setTextSize(size * maxW / w); cv.drawText(s, x, y, p);
    }
    static String num(double v) { return v >= 100 || v == Math.rint(v) ? String.valueOf(Math.round(v)) : String.format(Locale.US, "%.1f", v); }
    static void cover(Canvas cv, Paint p, Bitmap b, RectF d, float rad) {
        android.graphics.Path clip = new android.graphics.Path(); clip.addRoundRect(d, rad, rad, android.graphics.Path.Direction.CW);
        float k = Math.max(d.width() / b.getWidth(), d.height() / b.getHeight()), w = d.width() / k, h = d.height() / k, x = (b.getWidth() - w) / 2, y = (b.getHeight() - h) / 2;
        cv.save(); cv.clipPath(clip); cv.drawBitmap(b, new Rect((int) x, (int) y, (int) (x + w), (int) (y + h)), d, p); cv.restore();
    }
    static void draw(Context c, String name, double t, Canvas cv, int W, int H, boolean round) throws Exception { draw(c, json(c, name), t, cv, W, H, round); }
    static void draw(Context c, JSONObject o, double t, Canvas cv, int W, int H) throws Exception { draw(c, o, t, cv, W, H, true); }
    // витрина: целиком (с размытой подложкой по краям) или с обрезкой по размеру панели
    static void fit(Canvas cv, Paint p, Bitmap b, RectF d, float rad, boolean contain) {
        cover(cv, p, b, d, rad);
        if (!contain) return;
        p.setColor(0xB0000000); cv.drawRoundRect(d, rad, rad, p);
        float k = Math.min(d.width() / b.getWidth(), d.height() / b.getHeight()), w = b.getWidth() * k, h = b.getHeight() * k;
        cover(cv, p, b, new RectF(d.centerX() - w / 2, d.centerY() - h / 2, d.centerX() + w / 2, d.centerY() + h / 2), rad * .6f);
    }
    static void draw(Context c, JSONObject o, double t, Canvas cv, int W, int H, boolean round) throws Exception { draw(c, o, t, cv, W, H, round, 0); }
    // layer: 0 всё, 1 только фон, 2 только содержимое и рамка
    static void draw(Context c, JSONObject o, double t, Canvas cv, int W, int H, boolean round, int layer) throws Exception {
        SharedPreferences s = Draw.prefs(c);
        int accent = Color.parseColor(s.getString("stcol", "#8b5cf6")) & 0xFFFFFF, frame = s.getInt("stframe", 0), bgm = s.getInt("stbg", 0);
        String type = o.optString("type", o.has("game") ? "game" : "full");
        float tau = 6.2831855f, ph = (float) ((t % 6) / 6.0), m = Math.min(W, H), rad = round ? m * .09f : 0;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); RectF full = new RectF(0, 0, W, H);
        android.graphics.Path clip = new android.graphics.Path(); clip.addRoundRect(full, rad, rad, android.graphics.Path.Direction.CW);
        cv.save(); cv.clipPath(clip);
        if (layer != 2) background(c, o, type, cv, p, W, H, accent, bgm, ph, tau);
        p.setTypeface(Typeface.DEFAULT_BOLD); p.setStyle(Paint.Style.FILL);
        if (layer == 1) { } else if (type.equals("mini")) mini(o, cv, p, W, H, accent); else if (type.equals("game")) game(c, o, cv, p, W, H, accent, s); else full(c, o, cv, p, W, H, accent, s);
        cv.restore();
        if (layer == 1) return;
        float fw = m * .028f; RectF fr = new RectF(fw / 2, fw / 2, W - fw / 2, H - fw / 2); float rr = Math.max(0, rad - fw / 2);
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
    static void background(Context c, JSONObject o, String type, Canvas cv, Paint p, int W, int H, int accent, int bgm, float ph, float tau) {
        boolean mini = type.equals("mini"); cv.drawColor(mini ? 0xFF1C1C20 : 0xFF140C20);
        Bitmap b = null;
        if (!mini) {
            if (bgm == 0) b = img(c, o.optString("bg", ""));
            if (b == null && bgm <= 1) {
                JSONObject g = o.optJSONObject("game"); JSONArray top = o.optJSONArray("top");
                String f = g != null ? g.optString("img", "") : top != null && top.length() > 0 ? top.optJSONObject(0).optString("img", "") : "";
                b = img(c, f);
            }
        }
        if (b != null) {
            float k = Math.max(W / (float) b.getWidth(), H / (float) b.getHeight()) * (1.05f + .03f * (float) Math.sin(ph * tau)), bw = b.getWidth() * k, bh = b.getHeight() * k;
            cv.drawBitmap(b, null, new RectF((W - bw) / 2, (H - bh) / 2, (W + bw) / 2, (H + bh) / 2), p);
            p.setShader(new LinearGradient(0, 0, 0, H, 0x99000000, 0xE6000000, Shader.TileMode.CLAMP)); cv.drawRect(0, 0, W, H, p); p.setShader(null);
        } else if (bgm == 2 || !mini && bgm < 3) {
            RectF full = new RectF(0, 0, W, H);
            for (int i = 0; i < 3; i++) {
                float a = ph * tau * (1 + i % 2) + i * 2.1f, b2 = ph * tau + i * 1.7f, cx = W * (.5f + .35f * (float) Math.sin(a)), cy = H * (.5f + .35f * (float) Math.cos(b2));
                int col = i == 1 ? 0x2F7BFF : accent;
                p.setShader(new RadialGradient(cx, cy, Math.max(W, H) * .6f, col | 0x77000000, col, Shader.TileMode.CLAMP)); cv.drawRect(full, p);
            }
            p.setShader(null);
        }
    }
    // сетка «название — число», как в правой колонке профиля на сайте
    static void stats(Canvas cv, Paint p, List<String[]> rows, RectF area, int cols, float m) {
        if (rows.isEmpty()) return;
        int per = (int) Math.ceil(rows.size() / (float) cols); float rh = Math.min(area.height() / per, m * .12f), cw = area.width() / cols;
        for (int i = 0; i < rows.size(); i++) {
            int col = i / per, row = i % per; float x = area.left + col * cw, y = area.top + row * rh;
            p.setTextAlign(Paint.Align.LEFT); p.setTypeface(Typeface.DEFAULT); text(cv, p, rows.get(i)[0], x + m * .02f, y + rh * .7f, rh * .44f, cw * .6f, 0xFFB8B8C0);
            p.setTextAlign(Paint.Align.RIGHT); p.setTypeface(Typeface.DEFAULT_BOLD); text(cv, p, rows.get(i)[1], x + cw - m * .02f, y + rh * .72f, rh * .62f, cw * .4f, Color.WHITE);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }
    static void full(Context c, JSONObject o, Canvas cv, Paint p, int W, int H, int accent, SharedPreferences s) {
        float m = Math.min(W, H), pad = m * .05f; boolean wide = W >= H * 1.1f; float hh = wide ? H * .27f : H * .2f, av = hh * .9f;
        Bitmap avb = img(c, o.optString("avatar", "")); RectF ar = new RectF(pad, pad, pad + av, pad + av);
        if (avb != null) cover(cv, p, avb, ar, av * .1f); else { p.setColor(0xFF000000 | accent); cv.drawRoundRect(ar, av * .1f, av * .1f, p); }
        Bitmap fb = s.getBoolean("stavframe", true) ? img(c, o.optString("frame", "")) : null;
        if (fb != null) { float fs = av * 1.22f, cx = ar.centerX(), cy = ar.centerY(); cv.drawBitmap(fb, null, new RectF(cx - fs / 2, cy - fs / 2, cx + fs / 2, cy + fs / 2), p); }
        int lv = o.optInt("level", -1); float lr = hh * .3f, lcx = W - pad - lr, lcy = pad + lr;
        Bitmap mb = img(c, o.optString("mainBadge", "")); float bsz = hh * .62f, bx2 = (lv >= 0 ? lcx - lr - pad : W - pad) - bsz;
        if (mb != null) cv.drawBitmap(mb, null, new RectF(bx2, pad + (hh - bsz) / 2, bx2 + bsz, pad + (hh - bsz) / 2 + bsz), p);
        float nx = pad + av + pad * 1.4f, nw = (mb != null ? bx2 - pad * .5f : lv >= 0 ? lcx - lr - pad : W - pad) - nx;
        p.setTextAlign(Paint.Align.LEFT); text(cv, p, o.optString("name"), nx, pad + hh * .45f, m * .075f, nw, Color.WHITE);
        String st = o.optString("state"); int sc = st.startsWith("В игре") ? 0xFF90BA3C : st.startsWith("В сети") ? 0xFF57CBDE : 0xFF9AA0A6;
        text(cv, p, st, nx, pad + hh * .78f, m * .042f, nw, sc);
        if (lv >= 0) {
            int[] tiers = {0xFF9B9B9B, 0xFFC02942, 0xFFD95B43, 0xFFFECC23, 0xFF467A3C, 0xFF4E8DDB, 0xFF7652C9};
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(lr * .14f); p.setColor(tiers[Math.min(6, lv / 10)]); cv.drawCircle(lcx, lcy, lr, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0x66000000); cv.drawCircle(lcx, lcy, lr * .9f, p);
            p.setTextAlign(Paint.Align.CENTER); text(cv, p, String.valueOf(lv), lcx, lcy + lr * .3f, lr * .9f, lr * 1.4f, Color.WHITE); p.setTextAlign(Paint.Align.LEFT);
        }
        float top = pad * 2 + hh, bh = H - top - pad;
        List<String[]> rows = new ArrayList<>(); JSONObject cn = o.optJSONObject("counts");
        // самое важное идёт первым: игры, часы, значки, затем остальное; нули и лишнее не показываются
        if (o.optInt("games") > 0) rows.add(new String[] {"Игры", String.valueOf(o.optInt("games"))});
        if (o.optDouble("hours") > 0) rows.add(new String[] {"Часов", num(o.optDouble("hours"))});
        if (cn != null) for (String k : new String[] {"Значки", "Скриншоты", "Предметы мастерской", "Обзоры", "Руководства", "Арты", "Группы"}) if (cn.optInt(k) > 0) rows.add(new String[] {k, String.valueOf(cn.optInt(k))});
        while (rows.size() > 6) rows.remove(rows.size() - 1);
        float top = pad * 2 + hh, bh = H - top - pad;
        JSONArray sh = o.optJSONArray("showcase"), bd = o.optJSONArray("badges"), tp = o.optJSONArray("top");
        List<Bitmap> sb = new ArrayList<>();
        if (sh != null) for (int i = 0; i < sh.length(); i++) { Bitmap x = img(c, sh.optString(i)); if (x != null) sb.add(x); }
        if (sb.isEmpty() && tp != null && tp.length() > 0) { Bitmap x = img(c, tp.optJSONObject(0).optString("img", "")); if (x != null) sb.add(x); }
        boolean contain = s.getInt("stshow", 0) == 0;
        float sw = wide ? W * .34f : W - 2 * pad, leftW = wide ? W - sw - pad * 3 : W - 2 * pad;
        float ph2 = wide ? bh * .62f : bh * .3f; RectF show = new RectF(pad, top, pad + leftW, top + ph2);
        if (sb.isEmpty()) { p.setColor(0x33FFFFFF); cv.drawRoundRect(show, m * .03f, m * .03f, p); }
        else if (sb.size() >= 2 && show.width() > show.height() * 1.5f) {
            float half = (show.width() - pad * .5f) / 2;
            fit(cv, p, sb.get(0), new RectF(show.left, show.top, show.left + half, show.bottom), m * .03f, contain);
            fit(cv, p, sb.get(1), new RectF(show.right - half, show.top, show.right, show.bottom), m * .03f, contain);
        } else fit(cv, p, sb.get(0), show, m * .03f, contain);
        float by = show.bottom + pad * .6f, bs = Math.min(wide ? bh * .26f : bh * .12f, leftW / 6.5f);
        if (bd != null) for (int i = 0; i < bd.length() && i < 5; i++) { Bitmap b = img(c, bd.optString(i)); if (b != null) cv.drawBitmap(b, null, new RectF(pad + i * (bs + pad * .5f), by, pad + i * (bs + pad * .5f) + bs, by + bs), p); }
        if (wide) stats(cv, p, rows, new RectF(W - pad - sw, top + pad * .3f, W - pad, H - pad), 1, m);
        else stats(cv, p, rows, new RectF(pad, by + bs + pad * .6f, W - pad, H - pad), 2, m);
    }
    static void game(Context c, JSONObject o, Canvas cv, Paint p, int W, int H, int accent, SharedPreferences s) {
        float m = Math.min(W, H), pad = m * .07f; JSONObject g = o.optJSONObject("game"); if (g == null) return;
        float d = m * .17f; RectF ar = new RectF(pad, pad, pad + d, pad + d); Bitmap avb = img(c, o.optString("avatar", ""));
        if (avb != null) cover(cv, p, avb, ar, d * .12f); else { p.setColor(0xFF000000 | accent); cv.drawRoundRect(ar, d * .12f, d * .12f, p); }
        p.setTextAlign(Paint.Align.LEFT); text(cv, p, o.optString("name"), pad * 1.5f + d, pad + d * .62f, m * .07f, W - pad * 2.5f - d, Color.WHITE);
        float base = H - pad, line; int done = g.optInt("done", -1), total = g.optInt("total", 0);
        if (done >= 0 && total > 0) {
            p.setColor(0x44FFFFFF); cv.drawRoundRect(pad, base - m * .035f, W - pad, base, m * .02f, m * .02f, p);
            p.setColor(accent | 0xFF000000); cv.drawRoundRect(pad, base - m * .035f, pad + (W - 2 * pad) * done / (float) total, base, m * .02f, m * .02f, p);
            text(cv, p, "Достижения " + done + " / " + total, pad, base - m * .06f, m * .055f, W - 2 * pad, Color.WHITE); line = base - m * .14f;
        } else line = base - m * .04f;
        text(cv, p, num(g.optDouble("h")) + " ч в игре", pad, line, m * .07f, W - 2 * pad, 0xFFC4B5FD);
        text(cv, p, g.optString("name"), pad, line - m * .09f, m * .115f, W - 2 * pad, Color.WHITE);
    }
    // мини-виджет: одно большое число, стрелка изменения за сутки и подпись
    static void mini(JSONObject o, Canvas cv, Paint p, int W, int H, int accent) {
        float m = Math.min(W, H), pad = m * .09f; String stat = o.optString("stat", "games");
        JSONObject base = o.optJSONObject("base"), g = o.optJSONObject("game"), cn = o.optJSONObject("counts"); double cur, b; String label, sub = "";
        switch (stat) {
            case "hours": cur = o.optDouble("hours"); b = base == null ? cur : base.optDouble("hours", cur); label = "Часы"; sub = "во всех играх"; break;
            case "gamehours": cur = g == null ? 0 : g.optDouble("h"); b = base == null ? cur : base.optDouble("gh", cur); label = g == null ? "Игра" : g.optString("name"); sub = "часов в игре"; break;
            case "level": cur = o.optInt("level"); b = base == null ? cur : base.optInt("level", (int) cur); label = "Уровень"; break;
            case "badges": cur = cn == null ? 0 : cn.optInt("Значки"); b = base == null ? cur : base.optInt("badges", (int) cur); label = "Значки"; sub = "собрано"; break;
            default: cur = o.optInt("games"); b = base == null ? cur : base.optInt("games", (int) cur); label = "Игры"; sub = "в библиотеке";
        }
        p.setTextAlign(Paint.Align.LEFT); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)); text(cv, p, "STEAM", pad, pad + m * .05f, m * .055f, W - 2 * pad, 0xFFAAAAAA);
        p.setTypeface(Typeface.DEFAULT_BOLD); text(cv, p, num(cur), pad, pad + m * .33f, m * .27f, W * .62f - pad, Color.WHITE);
        float sx = W - pad - m * .22f, sy = pad + m * .2f; p.setStrokeWidth(m * .025f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(Color.WHITE);
        float[][] pts = {{0, .02f}, {.1f, -.06f}, {.2f, .0f}, {.3f, -.1f}}; p.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < pts.length - 1; i++) cv.drawLine(sx + pts[i][0] * m, sy + pts[i][1] * m, sx + pts[i + 1][0] * m, sy + pts[i + 1][1] * m, p);
        p.setStyle(Paint.Style.FILL); for (float[] q : pts) cv.drawCircle(sx + q[0] * m, sy + q[1] * m, m * .02f, p);
        double d = cur - b; float py = pad + m * .42f;
        if (Math.abs(d) >= .05) {
            String ds = (d > 0 ? "↑ " : "↓ ") + num(Math.abs(d)); p.setTextSize(m * .085f); float pw = p.measureText(ds) + m * .1f;
            p.setColor(d > 0 ? 0x334ADE80 : 0x33F87171); cv.drawRoundRect(pad, py, pad + pw, py + m * .13f, m * .065f, m * .065f, p);
            text(cv, p, ds, pad + m * .05f, py + m * .095f, m * .085f, pw, d > 0 ? 0xFF4ADE80 : 0xFFF87171);
        }
        if (stat.equals("level")) {
            int lv = (int) cur; float rr = m * .11f, cx = pad + rr, cy = H - pad - m * .09f - rr, frac = Math.max(.2f, ((lv % 10) + 1) / 10f);
            p.setColor(0xFF101012); cv.drawCircle(cx, cy, rr, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(rr * .22f); p.setColor(0xFFE8542B);
            cv.drawArc(cx - rr * .85f, cy - rr * .85f, cx + rr * .85f, cy + rr * .85f, -90, 300, false, p); p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER); text(cv, p, String.valueOf(lv), cx, cy + rr * .3f, rr * .85f, rr * 1.3f, 0xFFE8542B);
            float bx = cx + rr + pad * .3f, bw = (W - pad - bx) * frac; p.setShader(new LinearGradient(bx, 0, W - pad, 0, 0xFFE8542B, 0xFFF7C948, Shader.TileMode.CLAMP));
            cv.drawRoundRect(bx, cy - m * .045f, bx + bw, cy + m * .045f, m * .02f, m * .02f, p); p.setShader(null);
            text(cv, p, "Level " + lv, W / 2f, H - pad, m * .085f, W - 2 * pad, 0xFFB0B0B8); p.setTextAlign(Paint.Align.LEFT);
        } else {
            text(cv, p, label, pad, H - pad - m * .09f, m * .085f, W - 2 * pad, Color.WHITE);
            p.setTypeface(Typeface.DEFAULT); text(cv, p, sub, pad, H - pad, m * .06f, W - 2 * pad, 0xFF9AA0A6); p.setTypeface(Typeface.DEFAULT_BOLD);
        }
    }
    // примеры для вкладки Steam: рисуются теми же настройками, что и настоящие виджеты
    static Bitmap sample(Context c, double t, int mode, int W, int H) throws Exception {
        JSONObject cn = new JSONObject().put("Значки", 34).put("Игры", 38).put("Скриншоты", 11).put("Предметы мастерской", 46).put("Обзоры", 2).put("Руководства", 33).put("Арты", 16).put("Группы", 2);
        JSONObject o = new JSONObject().put("type", mode == 0 ? "full" : mode == 3 ? "game" : "mini").put("stat", mode == 2 ? "level" : mode == 4 ? "hours" : "games")
            .put("name", "xvi").put("state", "В сети").put("level", 41).put("counts", cn).put("games", 38).put("hours", 2431.5)
            .put("base", new JSONObject().put("games", 15).put("hours", 2400).put("level", 40)).put("top", new JSONArray().put(new JSONObject().put("id", "0").put("name", "Dungeon Quest").put("h", 612.4)));
        if (mode == 3) o.put("game", new JSONObject().put("id", "0").put("name", "Cyber Racers").put("h", 412.3).put("done", 34).put("total", 50));
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); draw(c, o, t, new Canvas(b), W, H); return b;
    }
}
