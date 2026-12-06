package com.armatura.widgetlab;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
// погода с open-meteo (ключ не нужен): город ищется по названию, данные обновляются раз в 30 минут
class Weather {
    static volatile int code = -1, day = 1; static volatile long last; static volatile boolean busy;
    static volatile String info = "Погода ещё не загружена";
    // 0 снег, 1 дождь, 2 ночь (луна и звёзды), 3 гроза, -1 ничего
    static int effect(Context c) {
        SharedPreferences s = Draw.prefs(c);
        if (code < 0 && s.contains("wxcode")) { code = s.getInt("wxcode", -1); day = s.getInt("wxday", 1); last = s.getLong("wxat", 0); }
        if (s.getBoolean("wxon", false)) {
            int f = s.getInt("wxforce", 0);
            if (f > 0) return f - 1;
            if (code < 0) return -1;
            if (code >= 71 && code <= 77 || code == 85 || code == 86) return 0;
            if (code >= 95) return 3;
            if (code >= 51 && code <= 67 || code >= 80 && code <= 82) return 1;
            return day == 0 ? 2 : -1;
        }
        return s.getBoolean("snon", false) ? 0 : -1;
    }
    static String name(int c) {
        if (c == 0) return "ясно"; if (c <= 3) return "облачно"; if (c == 45 || c == 48) return "туман";
        if (c >= 71 && c <= 77 || c == 85 || c == 86) return "снег"; if (c >= 95) return "гроза";
        if (c >= 51 && c <= 67 || c >= 80 && c <= 82) return "дождь"; return "погода " + c;
    }
    static void locate(Context c, java.util.function.Consumer<String> done) {
        try {
            android.location.LocationManager lm = c.getSystemService(android.location.LocationManager.class); android.location.Location l = null;
            for (String p : new String[] {android.location.LocationManager.NETWORK_PROVIDER, android.location.LocationManager.PASSIVE_PROVIDER, android.location.LocationManager.GPS_PROVIDER}) {
                try { android.location.Location x = lm.getLastKnownLocation(p); if (x != null && (l == null || x.getTime() > l.getTime())) l = x; } catch (Exception ignored) { }
            }
            if (l == null && android.os.Build.VERSION.SDK_INT >= 30) { lm.getCurrentLocation(android.location.LocationManager.NETWORK_PROVIDER, null, c.getMainExecutor(), loc -> store(c, loc, done)); return; }
            store(c, l, done);
        } catch (Exception e) { done.accept("Не вышло: " + e.getMessage()); }
    }
    static void store(Context c, android.location.Location l, java.util.function.Consumer<String> done) {
        if (l == null) { done.accept("Геолокация недоступна: включи её в настройках телефона"); return; }
        Draw.prefs(c).edit().putString("wxlat", String.valueOf(l.getLatitude())).putString("wxlon", String.valueOf(l.getLongitude())).putBoolean("wxgeo", true).putBoolean("wxon", true).apply();
        refresh(c, true, done);
    }
    static void refresh(Context c, boolean force, java.util.function.Consumer<String> done) {
        Context app = c.getApplicationContext(); SharedPreferences s = Draw.prefs(app);
        if (busy || !force && !s.getBoolean("wxon", false)) return;
        if (!force && System.currentTimeMillis() - last < 30 * 60 * 1000) return;
        busy = true;
        new Thread(() -> {
            try {
                String geo;
                if (s.getBoolean("wxgeo", false) && s.contains("wxlat")) geo = s.getString("wxlat", "0") + "," + s.getString("wxlon", "0") + ",Моё местоположение";
                else {
                    String city = s.getString("wxcity", "Київ"), key = "wx:" + city; geo = s.getString(key, null);
                    if (geo == null) {
                        org.json.JSONArray res = null;
                        for (String lang : new String[] {"uk", "ru", "en", ""}) {
                            JSONObject g = new JSONObject(new String(Main.get("https://geocoding-api.open-meteo.com/v1/search?count=1"
                                + (lang.isEmpty() ? "" : "&language=" + lang) + "&name=" + java.net.URLEncoder.encode(city, "UTF-8")), "UTF-8"));
                            res = g.optJSONArray("results"); if (res != null && res.length() > 0) break;
                        }
                        if (res == null || res.length() == 0) throw new Exception("город «" + city + "» не найден, попробуй написать по-английски");
                        JSONObject g = res.getJSONObject(0);
                        geo = g.getDouble("latitude") + "," + g.getDouble("longitude") + "," + g.getString("name");
                        s.edit().putString(key, geo).apply();
                    }
                }
                String[] p = geo.split(",", 3);
                JSONObject cur = new JSONObject(new String(Main.get("https://api.open-meteo.com/v1/forecast?latitude=" + p[0] + "&longitude=" + p[1]
                    + "&current=weather_code,is_day,temperature_2m"), "UTF-8")).getJSONObject("current");
                code = cur.getInt("weather_code"); day = cur.getInt("is_day"); last = System.currentTimeMillis();
                s.edit().putInt("wxcode", code).putInt("wxday", day).putLong("wxat", last).apply();
                info = p[2] + ": " + Math.round(cur.getDouble("temperature_2m")) + "° · " + name(code) + (day == 1 ? " · день" : " · ночь");
            } catch (Exception e) { info = "Не вышло найти город или погоду: " + e.getMessage(); last = System.currentTimeMillis() - 25 * 60 * 1000; }
            busy = false;
            if (done != null) done.accept(info);
            if (Layers.live != null) Layers.live.eval();
        }).start();
    }
}
