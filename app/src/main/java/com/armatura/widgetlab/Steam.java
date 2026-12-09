package com.armatura.widgetlab;
import android.content.Context;
import android.graphics.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
// данные Steam берутся со страниц профиля (html и xml); разбор терпимый к ошибкам, потому что Steam часто меняет страницы
class Steam {
    static class Game { String id = "", name = "", pkg; double hours; }
    static class Profile {
        String id64, name = "", avatar = "", state = "", status = "", frame, bg, mainBadge, mainBadgeName = ""; int level = -1;
        final LinkedHashMap<String, Integer> counts = new LinkedHashMap<>(); final List<String> badges = new ArrayList<>(), showcase = new ArrayList<>();
        final StringBuilder diag = new StringBuilder();
    }
    static volatile Profile me; static volatile String error, cookie, apiKey; static volatile boolean loading;
    static final List<Game> games = Collections.synchronizedList(new ArrayList<>());
    static final Map<String, String> RU = new HashMap<>();
    static {
        RU.put("Badges", "Значки"); RU.put("Games", "Игры"); RU.put("Inventory", "Инвентарь"); RU.put("Screenshots", "Скриншоты"); RU.put("Workshop Items", "Предметы мастерской");
        RU.put("Reviews", "Обзоры"); RU.put("Guides", "Руководства"); RU.put("Artwork", "Арты"); RU.put("Groups", "Группы"); RU.put("Videos", "Видео"); RU.put("Friends", "Друзья");
    }
    static String unwrap(String v) {
        v = v.trim();
        if (v.startsWith("<![CDATA[")) v = v.replaceAll("(?s)^<!\\[CDATA\\[(.*?)\\]\\]>$", "$1");
        return v.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }
    static List<Map<String, String>> parse(byte[] xml, String tag) throws Exception {
        String src = new String(xml, "UTF-8"); List<Map<String, String>> out = new ArrayList<>();
        Matcher m = Pattern.compile("<" + tag + "(\\s[^>]*)?>(.*?)</" + tag + ">", Pattern.DOTALL).matcher(src);
        Pattern child = Pattern.compile("<([A-Za-z0-9_]+)(?:\\s[^>]*)?>(.*?)</\\1>", Pattern.DOTALL), attr = Pattern.compile("(\\w+)=\"([^\"]*)\"");
        while (m.find()) {
            Map<String, String> r = new HashMap<>();
            if (m.group(1) != null) { Matcher a = attr.matcher(m.group(1)); while (a.find()) r.put("@" + a.group(1), a.group(2)); }
            Matcher c = child.matcher(m.group(2));
            while (c.find()) if (!r.containsKey(c.group(1))) r.put(c.group(1), unwrap(c.group(2)));
            out.add(r);
        }
        return out;
    }
    static String unesc(String s) {
        s = s.replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">");
        Matcher m = Pattern.compile("&#(\\d+);").matcher(s); StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1)))));
        m.appendTail(sb); return sb.toString().replace("&amp;", "&");
    }
    static volatile String cookie2;
    // запросы идут от имени вошедшего аккаунта, если вход был через сайт Steam
    static byte[] fetch(String u) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/124.0 Mobile Safari/537.36"); c.setRequestProperty("Accept-Language", "en,ru;q=0.8");
        if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
        c.setConnectTimeout(10000); c.setReadTimeout(20000);
        try (java.io.InputStream in = c.getInputStream(); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) out.write(b, 0, n); return out.toByteArray();
        }
    }
    static String base(String id) { return id.matches("\\d{17}") ? "https://steamcommunity.com/profiles/" + id : "https://steamcommunity.com/id/" + id; }
    static double hoursOf(String s) { try { return Double.parseDouble(s.replace(",", "").trim()); } catch (Exception e) { return 0; } }
    static String first(String h, String re) { Matcher m = Pattern.compile(re, Pattern.DOTALL).matcher(h); return m.find() ? m.group(1) : null; }
    // всё, что есть на странице профиля: уровень, счётчики, статус, рамка, фон, значки, витрина
    static void html(Profile p, String h) {
        String lv = first(h, "friendPlayerLevelNum\">(\\d+)<"); if (lv != null) p.level = Integer.parseInt(lv);
        Matcher m = Pattern.compile("count_link_label\">([^<]+)</span>\\s*(?:&nbsp;|\\s)*<span class=\"profile_count_link_total\">\\s*([\\d,\\.]+)\\s*</span>").matcher(h);
        while (m.find()) { String lab = m.group(1).trim(); if (!RU.containsKey(lab)) continue; try { p.counts.put(RU.containsKey(lab) ? RU.get(lab) : lab, Integer.parseInt(m.group(2).replaceAll("[,\\.]", ""))); } catch (Exception ignored) { } }
        String hd = first(h, "profile_in_game_header\">([^<]+)<"), gn = first(h, "profile_in_game_name\">([^<]+)<");
        if (hd != null) {
            hd = unesc(hd).trim();
            p.status = hd.contains("In-Game") || hd.contains("In Game") ? "В игре" + (gn != null ? ": " + unesc(gn).trim() : "") : hd.contains("Online") ? "В сети" : hd.contains("Offline") ? "Не в сети" : hd;
        }
        p.frame = first(h, "profile_avatar_frame\">\\s*<img[^>]*src=\"([^\"]+)\"");
        String bg = first(h, "profile_background_image_content[^>]*url\\(\\s*(?:'|&quot;)?([^'\"\\)\\s&]+)");
        if (bg == null) bg = first(h, "<video[^>]*poster=\"([^\"]+)\"");
        p.bg = bg;
        p.mainBadge = first(h, "favorite_badge_icon\"[^>]*>.*?<img[^>]*src=\"([^\"]+)\"");
        String mbn = first(h, "favorite_badge_description\">.*?class=\"name\"[^>]*>(?:<a[^>]*>)?([^<]+)<"); if (mbn != null) p.mainBadgeName = unesc(mbn).trim();
        int bi = h.indexOf("profile_badges");
        if (bi >= 0) { Matcher b = Pattern.compile("<img[^>]*src=\"(https://[^\"]+)\"").matcher(h.substring(bi, Math.min(h.length(), bi + 8000))); while (b.find() && p.badges.size() < 6) if (!p.badges.contains(b.group(1))) p.badges.add(b.group(1)); }
        int ci = h.indexOf("profile_customization");
        if (ci >= 0) {
            int cj = h.indexOf("profile_rightcol", ci); String seg = h.substring(ci, cj > ci ? cj : Math.min(h.length(), ci + 40000));
            Matcher s = Pattern.compile("<img[^>]*src=\"(https://[^\"]*(?:steamuserimages|steamusercontent|/steam/apps/|community_assets)[^\"]*)\"").matcher(seg);
            while (s.find() && p.showcase.size() < 3) if (!p.showcase.contains(s.group(1))) p.showcase.add(s.group(1));
        }
    }
    // список игр: API-ключ, xml, данные html-страницы; в конце часы самых играемых игр из профиля
    static List<Game> loadGames(String id64, StringBuilder log) {
        List<Game> out = new ArrayList<>();
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            try {
                JSONObject j = new JSONObject(new String(fetch("https://api.steampowered.com/IPlayerService/GetOwnedGames/v1/?key=" + apiKey.trim() + "&steamid=" + id64
                    + "&include_appinfo=1&include_played_free_games=1&format=json"), "UTF-8")).getJSONObject("response");
                JSONArray a = j.optJSONArray("games");
                if (a != null) for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Game x = new Game(); x.id = String.valueOf(o.getLong("appid")); x.name = o.optString("name"); x.hours = o.optLong("playtime_forever") / 60.0; out.add(x); }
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
            String cfg = first(html, "data-profile-gameslist=\"([^\"]*)\"");
            if (cfg != null) {
                JSONArray a = new JSONObject(unesc(cfg)).optJSONArray("rgGames");
                if (a != null) for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i); Game x = new Game(); x.id = String.valueOf(o.getLong("appid")); x.name = o.optString("name");
                    x.hours = o.has("hours_forever") ? hoursOf(o.optString("hours_forever")) : o.optLong("playtime_forever") / 60.0; out.add(x);
                }
                if (out.isEmpty()) log.append("html: список пуст; ");
            } else log.append("html: нет списка игр (данные об играх закрыты?); ");
        } catch (Exception e) { log.append("html: ").append(e.getMessage()).append("; "); }
        return out;
    }
    static void load(String id) throws Exception {
        byte[] xml = fetch(base(id) + "/?xml=1");
        List<Map<String, String>> l = parse(xml, "profile");
        if (l.isEmpty() || !l.get(0).containsKey("steamID64")) throw new Exception("профиль не найден");
        Map<String, String> m = l.get(0); Profile p = new Profile();
        p.id64 = m.get("steamID64").trim(); p.name = m.getOrDefault("steamID", "").trim(); p.avatar = m.getOrDefault("avatarFull", "").trim();
        p.state = m.getOrDefault("stateMessage", m.getOrDefault("onlineState", "")).replaceAll("<[^>]*>", " ").trim();
        try { html(p, new String(fetch(base(p.id64) + "/?l=english"), "UTF-8")); } catch (Exception e) { p.diag.append("страница профиля: ").append(e.getMessage()).append("; "); }
        if (p.level < 0) {
            try { String mh = new String(fetch("https://steamcommunity.com/miniprofile/" + (Long.parseLong(p.id64) - 76561197960265728L) + "?l=english"), "UTF-8"); String lv = first(mh, "friendPlayerLevelNum\">(\\d+)<"); if (lv != null) p.level = Integer.parseInt(lv); }
            catch (Exception e) { p.diag.append("уровень: ").append(e.getMessage()).append("; "); }
        }
        List<Game> g = loadGames(p.id64, p.diag);
        if (g.isEmpty()) {
            Map<String, Game> byId = new LinkedHashMap<>();
            for (Map<String, String> r : parse(xml, "mostPlayedGame")) {
                Game x = new Game(); x.name = r.getOrDefault("gameName", ""); x.hours = hoursOf(r.getOrDefault("hoursOnRecord", "0")); String lk = first(r.getOrDefault("gameLink", ""), "app/(\\d+)");
                x.id = lk == null ? "" : lk; if (!x.id.isEmpty()) byId.put(x.id, x);
            }
            g.addAll(byId.values()); if (!g.isEmpty()) p.diag.append("часы только самых играемых игр; ");
        }
        Collections.sort(g, (a, b) -> Double.compare(b.hours, a.hours));
        games.clear(); games.addAll(g); me = p;
        error = null;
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
    // картинка скачивается один раз в steamimg, имя файла зависит от адреса
    static String img(File dir, String url, String prefix) {
        if (url == null || url.isEmpty()) return null;
        String name = prefix + Integer.toHexString(url.hashCode()) + ".img"; File f = new File(dir, name);
        if (f.exists()) return name;
        try { byte[] d = Main.get(url); try (OutputStream o = new FileOutputStream(f)) { o.write(d); } return name; } catch (Exception e) { return null; }
    }
    static boolean hasWidgets(Context c) {
        File[] fs = Draw.dir(c).listFiles(); if (fs == null) return false;
        for (File f : fs) if (f.getName().startsWith("steam_") && f.getName().endsWith(".steam")) return true;
        return false;
    }
    // type: full (профиль), game (карточка игры), mini (мини-виджет с одним числом)
    static File widget(Context c, Profile p, String type, Game g, int[] ach, String stat, String fixedName) throws Exception {
        File imgs = new File(c.getFilesDir(), "steamimg"); imgs.mkdirs();
        String fname = fixedName != null ? fixedName : type.equals("full") ? "steam_profile.steam" : type.equals("game") ? "steam_game_" + g.id + ".steam" : "steam_mini_" + stat + (g != null ? "_" + g.id : "") + ".steam";
        File f = new File(Draw.dir(c), fname); JSONObject old = null;
        if (f.exists()) try { old = new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8")); } catch (Exception ignored) { }
        JSONObject o = new JSONObject(); o.put("type", type).put("stat", stat == null ? "" : stat).put("name", p.name).put("state", p.status.isEmpty() ? p.state : p.status).put("level", p.level);
        o.put("mainBadge", img(imgs, p.mainBadge, "mb_")).put("mainBadgeName", p.mainBadgeName).put("avatar", img(imgs, p.avatar, "av_")).put("frame", img(imgs, p.frame, "fr_")).put("bg", img(imgs, p.bg, "bg_"));
        JSONObject cn = new JSONObject(); for (Map.Entry<String, Integer> e : p.counts.entrySet()) cn.put(e.getKey(), e.getValue()); o.put("counts", cn);
        double total = 0; synchronized (games) { for (Game x : games) total += x.hours; }
        o.put("games", p.counts.containsKey("Игры") ? p.counts.get("Игры") : games.size()).put("hours", total);
        JSONArray bd = new JSONArray(); for (String u : p.badges) { String n = img(imgs, u, "bd_"); if (n != null) bd.put(n); } o.put("badges", bd);
        JSONArray sc = new JSONArray(); for (int i = 0; i < p.showcase.size() && i < 2; i++) { String n = img(imgs, p.showcase.get(i), "sc_"); if (n != null) sc.put(n); } o.put("showcase", sc);
        JSONArray top = new JSONArray();
        synchronized (games) { for (int i = 0; i < 3 && i < games.size(); i++) { Game x = games.get(i); top.put(new JSONObject().put("id", x.id).put("name", x.name).put("h", x.hours).put("img", img(imgs, "https://cdn.cloudflare.steamstatic.com/steam/apps/" + x.id + "/header.jpg", "hd_"))); } }
        o.put("top", top);
        if (g != null) o.put("game", new JSONObject().put("id", g.id).put("name", g.name).put("h", g.hours).put("done", ach == null ? -1 : ach[0]).put("total", ach == null ? 0 : ach[1])
            .put("img", img(imgs, "https://cdn.cloudflare.steamstatic.com/steam/apps/" + g.id + "/header.jpg", "hd_")));
        // точка отсчёта для стрелки «+N»: обновляется раз в сутки
        long now = System.currentTimeMillis(); JSONObject base = old == null ? null : old.optJSONObject("base");
        if (base == null || now - base.optLong("t") > 24L * 3600 * 1000) {
            base = new JSONObject().put("t", now);
            if (old != null) { base.put("games", old.optInt("games")).put("hours", old.optDouble("hours")).put("level", old.optInt("level")); JSONObject og = old.optJSONObject("game"); base.put("gh", og == null ? 0 : og.optDouble("h")); JSONObject oc = old.optJSONObject("counts"); base.put("badges", oc == null ? 0 : oc.optInt("Значки")); }
            else { base.put("games", o.optInt("games")).put("hours", total).put("level", p.level).put("gh", g == null ? 0 : g.hours).put("badges", p.counts.containsKey("Значки") ? p.counts.get("Значки") : 0); }
        }
        o.put("base", base);
        java.nio.file.Files.write(f.toPath(), o.toString().getBytes("UTF-8"));
        Draw.thumbs.remove(f.getName());
        return f;
    }
    static void refreshAll(Context c) throws Exception {
        File[] fs = Draw.dir(c).listFiles(); if (fs == null || me == null) return;
        for (File f : fs) {
            String n = f.getName(); if (!n.startsWith("steam_") || !n.endsWith(".steam")) continue;
            JSONObject o = new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"));
            String type = o.optString("type", o.has("game") ? "game" : "full"), stat = o.optString("stat"); Game g = null; JSONObject jg = o.optJSONObject("game");
            if (jg != null) {
                synchronized (games) { for (Game x : games) if (x.id.equals(jg.optString("id"))) g = x; }
                if (g == null) { g = new Game(); g.id = jg.optString("id"); g.name = jg.optString("name"); g.hours = jg.optDouble("h"); }
            }
            widget(c, me, type, g, g == null || !type.equals("game") ? null : achievements(me.id64, g.id), stat, n);
        }
    }
}
