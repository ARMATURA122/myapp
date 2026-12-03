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
    static void refresh(Context c, boolean force, java.util.function.Consumer<String> done) {
        Context app = c.getApplicationContext(); SharedPreferences s = Draw.prefs(app);
        if (busy || !force && !s.getBoolean("wxon", false)) return;
        if (!force && System.currentTimeMillis() - last < 30 * 60 * 1000) return;
        busy = true;
        new Thread(() -> {
            try {
                String city = s.getString("wxcity", "Київ"), key = "wx:" + city, geo = s.getString(key, null);
                if (geo == null) {
                    JSONObject g = new JSONObject(new String(Main.get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=ru&name="
                        + java.net.URLEncoder.encode(city, "UTF-8")), "UTF-8")).getJSONArray("results").getJSONObject(0);
                    geo = g.getDouble("latitude") + "," + g.getDouble("longitude") + "," + g.getString("name");
                    s.edit().putString(key, geo).apply();
                }
                String[] p = geo.split(",", 3);
                JSONObject cur = new JSONObject(new String(Main.get("https://api.open-meteo.com/v1/forecast?latitude=" + p[0] + "&longitude=" + p[1]
                    + "&current=weather_code,is_day,temperature_2m"), "UTF-8")).getJSONObject("current");
                code = cur.getInt("weather_code"); day = cur.getInt("is_day"); last = System.currentTimeMillis();
                info = p[2] + ": " + Math.round(cur.getDouble("temperature_2m")) + "° · " + name(code) + (day == 1 ? " · день" : " · ночь");
            } catch (Exception e) { info = "Не вышло найти город или погоду: " + e.getMessage(); }
            busy = false;
            if (done != null) done.accept(info);
            if (Layers.live != null) Layers.live.eval();
        }).start();
    }
}
