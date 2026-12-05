package com.armatura.widgetlab;
import android.content.Context;
import com.chaquo.python.Python;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import org.json.JSONArray;
import org.json.JSONObject;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.JsePlatform;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.Scriptable;
// запускает анимации на Python, JavaScript и Lua: у всех одинаковый интерфейс draw(c, t, o)
public class Scripts {
    public static class Canv {
        final JSONArray items = new JSONArray();
        void add(Object... a) { JSONArray r = new JSONArray(); for (Object o : a) r.put(o); items.put(r); }
        public void text(double x, double y, String s, String col, double size) { add("t", col, x, y, size, s); }
        public void circle(double x, double y, double r, String col) { add("c", col, x, y, r); }
        public void rect(double x, double y, double w, double h, String col) { add("r", col, x, y, w, h); }
        public void line(double x1, double y1, double x2, double y2, String col, double w) { add("l", col, x1, y1, x2, y2, w); }
        public void photo() { items.put(new JSONArray().put("p")); }
    }
    static final HashMap<String, Object[]> cache = new HashMap<>();
    static final String JS_PRE = "var LOOP = [0, 4]; function __wrap(c) { return { text: function (x, y, s, col, sz) { c.text(x, y, String(s), col || '#ffffff', sz || 24); },"
        + " circle: function (x, y, r, col) { c.circle(x, y, r, col || '#ffffff'); }, rect: function (x, y, w, h, col) { c.rect(x, y, w, h, col || '#ffffff'); },"
        + " line: function (a, b, d, e, col, w) { c.line(a, b, d, e, col || '#ffffff', w || 3); }, photo: function () { c.photo(); }, sin: Math.sin, cos: Math.cos }; }\n";
    static final String LUA_PRE = "LOOP = {0, 4}\nfunction __wrap(j) return { text = function(self, x, y, s, col, sz) j:text(x, y, tostring(s), col or '#ffffff', sz or 24) end,"
        + " circle = function(self, x, y, r, col) j:circle(x, y, r, col or '#ffffff') end, rect = function(self, x, y, w, h, col) j:rect(x, y, w, h, col or '#ffffff') end,"
        + " line = function(self, a, b, d, e, col, w) j:line(a, b, d, e, col or '#ffffff', w or 3) end, photo = function(self) j:photo() end, sin = math.sin, cos = math.cos } end\n";
    static synchronized Object[] load(String path) throws Exception {
        File f = new File(path); Object[] e = cache.get(path);
        if (e != null && (Long) e[0] == f.lastModified()) return e;
        String code = new String(Files.readAllBytes(f.toPath()), "UTF-8");
        if (path.endsWith(".js")) {
            org.mozilla.javascript.Context cx = org.mozilla.javascript.Context.enter(); cx.setOptimizationLevel(-1);
            try { Scriptable sc = cx.initStandardObjects(); cx.evaluateString(sc, JS_PRE, "pre", 1, null); cx.evaluateString(sc, code, f.getName(), 1, null); e = new Object[] {f.lastModified(), sc}; }
            finally { org.mozilla.javascript.Context.exit(); }
        } else {
            Globals g = JsePlatform.standardGlobals(); g.load(LUA_PRE + code, f.getName()).call(); e = new Object[] {f.lastModified(), g};
        }
        cache.put(path, e); return e;
    }
    static double[] loop(Context c, String name) throws Exception {
        String path = new File(Draw.dir(c), name).getPath();
        if (path.endsWith(".js")) {
            Scriptable sc = (Scriptable) load(path)[1]; Object lp = sc.get("LOOP", sc);
            if (lp instanceof NativeArray) { NativeArray a = (NativeArray) lp; return new double[] {((Number) a.get(0, a)).doubleValue(), ((Number) a.get(1, a)).doubleValue()}; }
            return new double[] {0, 4};
        }
        if (path.endsWith(".lua")) {
            LuaValue lp = ((Globals) load(path)[1]).get("LOOP");
            return lp.istable() ? new double[] {lp.get(1).todouble(), lp.get(2).todouble()} : new double[] {0, 4};
        }
        String[] l = Python.getInstance().getModule("engine").callAttr("loop", path).toString().split(",");
        return new double[] {Double.parseDouble(l[0]), Double.parseDouble(l[1])};
    }
    // проверка файла при добавлении: возвращает текст ошибки или пустую строку
    static String check(String path) {
        try {
            if (path.endsWith(".js")) {
                Scriptable sc = (Scriptable) load(path)[1];
                if (!(sc.get("draw", sc) instanceof Function)) return "В файле нет функции draw(c, t, o)";
            } else if (path.endsWith(".lua")) {
                if (!((Globals) load(path)[1]).get("draw").isfunction()) return "В файле нет функции draw(c, t, o)";
            } else return Python.getInstance().getModule("engine").callAttr("check", path).toString();
            return "";
        } catch (Throwable e) { cache.remove(path); return String.valueOf(e.getMessage()); }
    }
    static String render(Context c, String path, double t, String text, String color) throws Exception {
        String extras = Draw.extras(c);
        if (!path.endsWith(".js") && !path.endsWith(".lua"))
            return Python.getInstance().getModule("engine").callAttr("render", path, t, text, color, extras).toString();
        Object[] e = load(path); Canv cv = new Canv();
        JSONObject o = new JSONObject(extras); o.put("text", text); o.put("color", color);
        if (path.endsWith(".js")) {
            org.mozilla.javascript.Context cx = org.mozilla.javascript.Context.enter(); cx.setOptimizationLevel(-1);
            try {
                Scriptable sc = (Scriptable) e[1];
                Function wrap = (Function) sc.get("__wrap", sc), draw = (Function) sc.get("draw", sc);
                Object jc = wrap.call(cx, sc, sc, new Object[] {org.mozilla.javascript.Context.javaToJS(cv, sc)});
                Object jo = cx.evaluateString(sc, "(" + o + ")", "o", 1, null);
                draw.call(cx, sc, sc, new Object[] {jc, t, jo});
            } finally { org.mozilla.javascript.Context.exit(); }
        } else {
            Globals g = (Globals) e[1]; LuaTable ot = new LuaTable();
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next(); Object v = o.get(k);
                ot.set(k, v instanceof Boolean ? LuaValue.valueOf((Boolean) v) : v instanceof Number ? LuaValue.valueOf(((Number) v).doubleValue()) : LuaValue.valueOf(String.valueOf(v)));
            }
            g.get("draw").call(g.get("__wrap").call(CoerceJavaToLua.coerce(cv)), LuaValue.valueOf(t), ot);
        }
        return cv.items.toString();
    }
}
