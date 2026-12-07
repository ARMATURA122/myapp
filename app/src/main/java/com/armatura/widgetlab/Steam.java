package com.armatura.widgetlab;
import android.content.Context;
import android.graphics.*;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.*;
import org.xmlpull.v1.XmlPullParser;
// данные Steam берутся из публичных страниц профиля (xml), поэтому профиль и данные об играх должны быть открыты
class Steam {
    static class Game { String id, name; double hours; }
    static class Profile { String id64, name, avatar, state; }
    static volatile Profile me; static volatile String error; static volatile boolean loading;
    static final List<Game> games = Collections.synchronizedList(new ArrayList<>());
    static String unwrap(String v) {
        v = v.trim();
        if (v.startsWith("<![CDATA[")) v = v.replaceAll("(?s)^<!\\[CDATA\\[(.*?)\\]\\]>$", "$1");
        return v.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }
    // XML у Steam бывает с ошибками (например, & в названиях игр), поэтому разбор сделан по шаблонам, а не строгим парсером
    static List<Map<String, String>> parse(byte[] xml, String tag) throws Exception {
        String src = new String(xml, "UTF-8");
        List<Map<String, String>> out = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<" + tag + "(\\s[^>]*)?>(.*?)</" + tag + ">", java.util.regex.Pattern.DOTALL).matcher(src);
        java.util.regex.Pattern child = java.util.regex.Pattern.compile("<([A-Za-z0-9_]+)(?:\\s[^>]*)?>(.*?)</\\1>", java.util.regex.Pattern.DOTALL);
        java.util.regex.Pattern attr = java.util.regex.Pattern.compile("(\\w+)=\"([^\"]*)\"");
        while (m.find()) {
            Map<String, String> r = new HashMap<>();
            if (m.group(1) != null) { java.util.regex.Matcher a = attr.matcher(m.group(1)); while (a.find()) r.put("@" + a.group(1), a.group(2)); }
            java.util.regex.Matcher c = child.matcher(m.group(2));
            while (c.find()) if (!r.containsKey(c.group(1))) r.put(c.group(1), unwrap(c.group(2)));
            out.add(r);
        }
        return out;
    }
    static volatile String cookie, apiKey;
    // запросы идут от имени вошедшего аккаунта, если вход был через сайт Steam
    static byte[] fetch(String u) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/124.0 Mobile Safari/537.36"); c.setRequestProperty("Accept-Language", "ru,en;q=0.8");
        if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
        c.setConnectTimeout(10000); c.setReadTimeout(20000);
        try (java.io.InputStream in = c.getInputStream(); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) out.write(b, 0, n); return out.toByteArray();
        }
    }
    static void header(File dir, String id) {
        File f = new File(dir, "header_" + id + ".jpg");
        if (f.exists()) return;
        try { byte[] d = Main.get("https://cdn.cloudflare.steamstatic.com/steam/apps/" + id + "/header.jpg"); try (OutputStream o = new FileOutputStream(f)) { o.write(d); } } catch (Exception ignored) { }
    }
    // файл виджета хранит данные профиля или игры; вид (рамка, фон, цвет) берётся из настроек и меняется сразу
    static File widget(Context c, Profile p, Game g, int[] ach) throws Exception {
        File imgs = new File(c.getFilesDir(), "steamimg"); imgs.mkdirs();
        org.json.JSONObject o = new org.json.JSONObject(); o.put("name", p.name).put("state", p.state);
        Bitmap a = p.avatar.isEmpty() ? null : bmp(p.avatar);
        if (a != null) { try (OutputStream out = new FileOutputStream(new File(imgs, "avatar_" + p.id64 + ".png"))) { a.compress(Bitmap.CompressFormat.PNG, 100, out); } o.put("avatar", "avatar_" + p.id64 + ".png"); }
        double total = 0; synchronized (games) { for (Game x : games) total += x.hours; }
        o.put("games", games.size()).put("hours", total);
        org.json.JSONArray top = new org.json.JSONArray();
        for (int i = 0; i < 3 && i < games.size(); i++) { Game x = games.get(i); top.put(new org.json.JSONObject().put("id", x.id).put("name", x.name).put("h", x.hours)); header(imgs, x.id); }
        o.put("top", top);
        if (g != null) { o.put("game", new org.json.JSONObject().put("id", g.id).put("name", g.name).put("h", g.hours).put("done", ach == null ? -1 : ach[0]).put("total", ach == null ? 0 : ach[1])); header(imgs, g.id); }
        File f = new File(Draw.dir(c), g == null ? "steam_profile.steam" : "steam_game_" + g.id + ".steam");
        java.nio.file.Files.write(f.toPath(), o.toString().getBytes("UTF-8"));
        Draw.thumbs.remove(f.getName());
        return f;
    }
    static String base(String id) { return id.matches("\\d{17}") ? "https://steamcommunity.com/profiles/" + id : "https://steamcommunity.com/id/" + id; }
    static String unesc(String s) {
        s = s.replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("&#(\\d+);").matcher(s); StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1)))));
        m.appendTail(sb); return sb.toString().replace("&amp;", "&");
    }
    static double hoursOf(String s) { try { return Double.parseDouble(s.replace(",", "").trim()); } catch (Exception e) { return 0; } }
    // список игр берётся тремя способами по очереди: API-ключ, xml-страница, данные из html-страницы игр
    static List<Game> loadGames(String id64, StringBuilder log) {
        List<Game> out = new ArrayList<>();
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            try {
                org.json.JSONObject j = new org.json.JSONObject(new String(fetch("https://api.steampowered.com/IPlayerService/GetOwnedGames/v1/?key=" + apiKey.trim() + "&steamid=" + id64
                    + "&include_appinfo=1&include_played_free_games=1&format=json"), "UTF-8")).getJSONObject("response");
                org.json.JSONArray a = j.optJSONArray("games");
                if (a != null) for (int i = 0; i < a.length(); i++) { org.json.JSONObject o = a.getJSONObject(i); Game x = new Game(); x.id = String.valueOf(o.getLong("appid")); x.name = o.optString("name"); x.hours = o.optLong("playtime_forever") / 60.0; out.add(x); }
                if (!out.isEmpty()) return out; log.append("API: пусто; ");
            } catch (Exception e) { log.append("API: ").append(e.getMessage()).append("; "); }
        }
        try {
            for (Map<String, String> r : parse(fetch(base(id64) + "/games/?tab=all&xml=1"), "game")) {
                Game x = new Game(); x.id = r.getOrDefault("appID", "").trim(); x.name = r.getOrDefault("name", "").trim(); x.hours = hoursOf(r.getOrDefault("hoursOnRecord", "0"));
                if (!x.id.isEmpty()) out.add(x);
            }
            if (!out.isEmpty()) return out; log.append("xml: пусто; ");
        } catch (Exception e) { log.append("xml: ").append(e.getMessage()).append("; "); }
        try {
            String html = new String(fetch(base(id64) + "/games/?tab=all&l=english"), "UTF-8");
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("data-profile-gameslist=\"([^\"]*)\"").matcher(html);
            if (m.find()) {
                org.json.JSONArray a = new org.json.JSONObject(unesc(m.group(1))).optJSONArray("rgGames");
                if (a != null) for (int i = 0; i < a.length(); i++) {
                    org.json.JSONObject o = a.getJSONObject(i); Game x = new Game(); x.id = String.valueOf(o.getLong("appid")); x.name = o.optString("name");
                    x.hours = o.has("hours_forever") ? hoursOf(o.optString("hours_forever")) : o.optLong("playtime_forever") / 60.0; out.add(x);
                }
                if (out.isEmpty()) log.append("html: список пуст; ");
            } else log.append("html: нет списка игр (профиль закрыт?); ");
        } catch (Exception e) { log.append("html: ").append(e.getMessage()).append("; "); }
        return out;
    }
    static void load(String id) throws Exception {
        List<Map<String, String>> l = parse(fetch(base(id) + "/?xml=1"), "profile");
        if (l.isEmpty() || !l.get(0).containsKey("steamID64")) throw new Exception("профиль не найден");
        Map<String, String> m = l.get(0); Profile p = new Profile();
        p.id64 = m.get("steamID64").trim(); p.name = m.getOrDefault("steamID", "").trim(); p.avatar = m.getOrDefault("avatarFull", "").trim();
        p.state = m.getOrDefault("stateMessage", m.getOrDefault("onlineState", "")).replaceAll("<[^>]*>", " ").trim();
        StringBuilder log = new StringBuilder(); List<Game> g = loadGames(p.id64, log);
        Collections.sort(g, (a, b) -> Double.compare(b.hours, a.hours));
        games.clear(); games.addAll(g); me = p;
        error = g.isEmpty() ? "Список игр пуст (" + log + "). Открой в Steam «Данные об играх» для всех или вставь свой API-ключ ниже." : null;
    }
    static int count(String s, String what) { int n = 0, i = 0; while ((i = s.indexOf(what, i)) >= 0) { n++; i += what.length(); } return n; }
    static int[] achievements(String id64, String appid) {
        try {
            List<Map<String, String>> l = parse(fetch("https://steamcommunity.com/profiles/" + id64 + "/stats/" + appid + "/?xml=1"), "achievement");
            int done = 0; for (Map<String, String> a : l) if ("1".equals(a.get("@closed"))) done++;
            if (!l.isEmpty()) return new int[] {done, l.size()};
        } catch (Exception ignored) { }
        try {
            String html = new String(fetch("https://steamcommunity.com/profiles/" + id64 + "/stats/" + appid + "/achievements/?l=english"), "UTF-8");
            int rows = count(html, "achieveRow"), open = count(html, "achieveUnlockTime");
            if (rows > 0) return new int[] {open, rows};
        } catch (Exception ignored) { }
        return null;
    }
    static Bitmap bmp(String url) {
        try { byte[] d = Main.get(url); return BitmapFactory.decodeByteArray(d, 0, d.length); } catch (Exception e) { return null; }
    }
    static String fmt(double h) { return String.format(Locale.US, h >= 100 ? "%.0f" : "%.1f", h); }
    // карточка сохраняется картинкой в «Виджеты», её можно поставить на экран, в слои или на обои
    static File card(Context c, Profile p, Game g, int[] ach) throws Exception {
        int W = 920, H = 460; Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(out); Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        android.graphics.Path clip = new android.graphics.Path(); clip.addRoundRect(new RectF(0, 0, W, H), 48, 48, android.graphics.Path.Direction.CW); cv.clipPath(clip);
        cv.drawColor(0xFF1A1126);
        Bitmap hd = g == null ? null : bmp("https://cdn.cloudflare.steamstatic.com/steam/apps/" + g.id + "/header.jpg");
        if (hd != null) { float k = Math.max(W / (float) hd.getWidth(), H / (float) hd.getHeight()); cv.drawBitmap(hd, null, new RectF((W - hd.getWidth() * k) / 2, (H - hd.getHeight() * k) / 2, (W + hd.getWidth() * k) / 2, (H + hd.getHeight() * k) / 2), pt); }
        pt.setShader(new LinearGradient(0, 0, 0, H, 0x330D0714, 0xEE0D0714, Shader.TileMode.CLAMP)); cv.drawRect(0, 0, W, H, pt); pt.setShader(null);
        Bitmap av = p == null || p.avatar == null || p.avatar.isEmpty() ? null : bmp(p.avatar);
        pt.setTypeface(Typeface.DEFAULT_BOLD); pt.setColor(Color.WHITE);
        if (g != null) {
            pt.setTextSize(54); String n = g.name.length() > 26 ? g.name.substring(0, 25) + "…" : g.name; cv.drawText(n, 44, H - 175, pt);
            pt.setTextSize(40); pt.setColor(0xFFC4B5FD); cv.drawText(fmt(g.hours) + " ч в игре", 44, H - 120, pt);
            if (ach != null && ach[1] > 0) {
                pt.setTextSize(30); pt.setColor(Color.WHITE); cv.drawText("Достижения " + ach[0] + " / " + ach[1], 44, H - 78, pt);
                pt.setColor(0x55FFFFFF); cv.drawRoundRect(44, H - 62, W - 44, H - 46, 8, 8, pt);
                pt.setColor(0xFF8B5CF6); cv.drawRoundRect(44, H - 62, 44 + (W - 88) * ach[0] / (float) ach[1], H - 46, 8, 8, pt);
            }
        } else if (p != null) {
            pt.setTextSize(64); cv.drawText(p.name, 260, 130, pt);
            pt.setTextSize(34); pt.setColor(0xFFC4B5FD); cv.drawText(p.state.isEmpty() ? "Steam" : p.state, 260, 185, pt);
            double total = 0; for (Game x : games) total += x.hours;
            pt.setTextSize(44); pt.setColor(Color.WHITE); cv.drawText("Игр: " + games.size(), 44, H - 150, pt); cv.drawText("Часов: " + fmt(total), 44, H - 90, pt);
        }
        if (av != null) {
            int r = g == null ? 90 : 36, cx = g == null ? 44 + r + 6 : W - 44 - r, cy = g == null ? 44 + r + 6 : H - 44 - r;
            BitmapShader sh = new BitmapShader(Bitmap.createScaledBitmap(av, r * 2, r * 2, true), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix mt = new Matrix(); mt.setTranslate(cx - r, cy - r); sh.setLocalMatrix(mt); pt.setShader(sh); cv.drawCircle(cx, cy, r, pt); pt.setShader(null);
        }
        File f = new File(Draw.dir(c), g == null ? "steam_profile.png" : "game_" + g.id + ".png");
        try (OutputStream o = new FileOutputStream(f)) { out.compress(Bitmap.CompressFormat.PNG, 100, o); }
        Draw.stills.remove(f.getName()); Draw.thumbs.remove(f.getName());
        return f;
    }
}
