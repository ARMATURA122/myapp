package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import com.chaquo.python.Python;
import java.nio.file.*;
import java.util.Arrays;
public class Main extends Activity {
    final java.util.concurrent.ExecutorService work = java.util.concurrent.Executors.newSingleThreadExecutor();
    int id, page; LinearLayout box; Handler h = new Handler(Looper.getMainLooper()); Runnable tick;
    @Override public void onCreate(Bundle s) {
        super.onCreate(s);
        File crash = new File(getFilesDir(), "crash.txt");
        if (crash.exists()) {
            try { new AlertDialog.Builder(this).setTitle("Прошлый сбой").setMessage(new String(Files.readAllBytes(crash.toPath()), "UTF-8")).show(); } catch (Exception ignored) { }
            crash.delete();
        }
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try (PrintWriter pw = new PrintWriter(crash)) { e.printStackTrace(pw); } catch (Exception ignored) { }
            // ошибка в фоновом потоке не должна закрывать приложение, закрываем только при сбое в основном
            if (t == Looper.getMainLooper().getThread() && prev != null) prev.uncaughtException(t, e);
        });
        id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        getWindow().setStatusBarColor(0xFF0D0714); getWindow().setNavigationBarColor(0xFF0D0714);
        try {
            for (String n : getAssets().list("widgets")) {
                File f = new File(Draw.dir(this), n);
                if ((n.endsWith(".py") || n.endsWith(".js") || n.endsWith(".lua")) && !f.exists()) try (InputStream in = getAssets().open("widgets/" + n)) { Files.copy(in, f.toPath()); }
            }
        } catch (Exception e) { toast(e.toString()); }
        WindowManager.LayoutParams wl = getWindow().getAttributes(); wl.preferredRefreshRate = 120f;
        try {
            Display disp = getWindowManager().getDefaultDisplay(); Display.Mode cur = disp.getMode(), best = cur;
            for (Display.Mode md : disp.getSupportedModes())
                if (md.getPhysicalWidth() == cur.getPhysicalWidth() && md.getPhysicalHeight() == cur.getPhysicalHeight() && md.getRefreshRate() > best.getRefreshRate()) best = md;
            wl.preferredDisplayModeId = best.getModeId();
        } catch (Exception ignored) { } getWindow().setAttributes(wl);
        Draw.refresh(this); rebind();
        if (getIntent().getBooleanExtra("clock", false)) clock(); else if (getIntent().getBooleanExtra("phone", false)) phone(); else home();
    }
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }
    GradientDrawable shape(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(22)); g.setStroke(dp(1), stroke); return g;
    }
    ScrollView sv; HorizontalScrollView hs; int navX; final int[] scrollSave = new int[16];
    // разделы: нижняя панель с пятью группами, а внутри группы вкладки-чипы сверху
    static final int[][] GROUPS = {{0, 10, 4, 7}, {9, 11, 12, 6, 8, 3}, {5}, {15}, {16, 2}};
    static final String[] GNAMES = {"Виджеты", "Экран", "Островок", "Steam", "Ещё"};
    int groupOf(int pg) { if (pg == 1) return 0; for (int g = 0; g < GROUPS.length; g++) for (int x : GROUPS[g]) if (x == pg) return g; return 0; }
    String pageName(int pg) {
        switch (pg) {
            case 0: return "Библиотека"; case 10: return "Символы"; case 4: return "Часы"; case 7: return "Телефон"; case 9: return "Слои"; case 11: return "Погода";
            case 12: return "Зарядка"; case 6: return "Обои"; case 8: return "Блокировка"; case 3: return "Отпечаток"; case 5: return "Островок"; case 15: return "Steam"; case 16: return "Разрешения";
            default: return "Настройки";
        }
    }
    void goPage(int pg) {
        switch (pg) {
            case 0: home(); break; case 10: symbols(); break; case 4: clock(); break; case 7: phone(); break; case 9: layers(); break; case 11: snow(); break;
            case 12: charging(); break; case 6: wallpapers(); break; case 8: lock(); break; case 3: finger(); break; case 5: island(); break; case 15: steamTab(); break;
            case 16: permissions(); break; default: settings();
        }
    }
    void screen(int p, String title) {
        if (p == 1 && false) return;
        if (sv != null) scrollSave[page] = sv.getScrollY();
        if (hs != null) navX = hs.getScrollX();
        page = p; h.removeCallbacksAndMessages(null);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setBackgroundColor(0xFF0D0714); rootView = root;
        LinearLayout top = row(root); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(18), dp(16), dp(18), dp(8));
        ImageView logo = new ImageView(this); logo.setImageResource(R.drawable.icon); top.addView(logo, dp(44), dp(44));
        label(top, title, 24).setPadding(dp(12), 0, 0, 0);
        int g = groupOf(p);
        if (GROUPS[g].length > 1) {
            HorizontalScrollView ch = new HorizontalScrollView(this); ch.setHorizontalScrollBarEnabled(false); LinearLayout cr = new LinearLayout(this); cr.setPadding(dp(10), 0, dp(10), dp(4)); ch.addView(cr); root.addView(ch, -1, -2);
            for (int pg : GROUPS[g]) { TextView t = button(cr, pageName(pg), p == pg || p == 1 && pg == 0, () -> goPage(pg)); t.setTextSize(13); t.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(40))); t.setPadding(dp(16), 0, dp(16), 0); }
        }
        box = new LinearLayout(this); box.setOrientation(1); box.setPadding(dp(12), 0, dp(12), dp(16));
        sv = new ScrollView(this); sv.setVerticalScrollBarEnabled(false); sv.addView(box);
        int target = p == 1 ? 0 : scrollSave[p]; sv.post(() -> sv.scrollTo(0, target)); root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        hs = null;
        LinearLayout nav = new LinearLayout(this); nav.setPadding(dp(8), dp(4), dp(8), dp(6)); root.addView(nav, -1, -2);
        for (int gi = 0; gi < GNAMES.length; gi++) { int gg = gi; TextView t = button(nav, GNAMES[gi], gi == g, () -> goPage(GROUPS[gg][0])); t.setTextSize(13); }
        setContentView(root);
    }
    LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(1); c.setPadding(dp(12), dp(4), dp(12), dp(10));
        c.setBackground(shape(0xFF1A1126, 0xFF3A2757));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, dp(8), 0, 0);
        box.addView(c, lp); label(c, title, 17); return c;
    }
    void slider(LinearLayout to, String title, String key, int min, int max, int def) {
        int cur = Draw.prefs(this).getInt(key, def);
        TextView t = label(to, title + ": " + cur, 14);
        SeekBar s = new SeekBar(this); s.setMax(max - min); s.setProgress(cur - min); to.addView(s, -1, dp(36));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean user) {
                Draw.prefs(Main.this).edit().putInt(key, v + min).apply(); t.setText(title + ": " + (v + min));
            }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { Draw.refresh(Main.this); }
        });
    }
    LinearLayout row(LinearLayout to) { LinearLayout r = new LinearLayout(this); to.addView(r, -1, -2); return r; }
    TextView label(LinearLayout to, String s, int size) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE); t.setPadding(0, dp(10), 0, dp(6)); to.addView(t); return t;
    }
    TextView button(LinearLayout to, String s, boolean main, Runnable r) {
        TextView b = new TextView(this); b.setText(s); b.setTextSize(16); b.setGravity(Gravity.CENTER);
        b.setTextColor(Color.WHITE);
        b.setBackground(shape(main ? 0xFF8B5CF6 : 0xFF1F1530, 0xFF3A2757));
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = to.getOrientation() == 0 ? new LinearLayout.LayoutParams(0, dp(52), 1) : new LinearLayout.LayoutParams(-1, dp(52));
        lp.setMargins(dp(4), dp(5), dp(4), dp(5)); to.addView(b, lp); return b;
    }
    EditText field(String text) {
        EditText e = new EditText(this); e.setText(text); e.setTextColor(Color.WHITE); e.setBackground(shape(0xFF150E20, 0xFF3A2757));
        e.setPadding(dp(14), dp(12), dp(14), dp(12)); box.addView(e, -1, -2); return e;
    }
    void home() {
        screen(0, id != 0 ? "Выбери виджет" : "Мои виджеты");
        String[] names = names();
        int w = (getResources().getDisplayMetrics().widthPixels - dp(32)) / 2;
        LinearLayout r = null;
        ImageView[] cards = new ImageView[names.length];
        for (int i = 0; i < names.length; i++) {
            if (i % 2 == 0) r = row(box);
            String n = names[i];
            ImageView c = cards[i] = new ImageView(this);
            c.setBackground(shape(0xFF150E20, 0xFF5B3F8F)); c.setPadding(dp(6), dp(6), dp(6), dp(6));
            c.setContentDescription(n); c.setOnClickListener(v -> open(n));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w - dp(10), w - dp(10));
            lp.setMargins(dp(5), dp(5), dp(5), dp(5)); r.addView(c, lp);
        }
        for (int k = 0; k < names.length; k++) {
            String n = names[k]; ImageView c = cards[k];
            work.execute(() -> {
                if (page != 0) return;
                Bitmap bm = Draw.thumbs.computeIfAbsent(n, key -> Draw.frame(this, key, 4.0));
                h.post(() -> c.setImageBitmap(bm));
            });
        }
        label(box, "Добавить своё", 16);
        LinearLayout a = row(box), b = row(box);
        button(a, "+ Новый код", false, () -> new AlertDialog.Builder(this).setTitle("Язык").setItems(new String[] {"Python", "JavaScript", "Lua"}, (dd, which) -> {
            String ext = which == 0 ? ".py" : which == 1 ? ".js" : ".lua";
            String[] tpl = {"def draw(c, t, o):\n    c.circle(200, 200, 60 + 40 * c.sin(t * 2), o['color'])\n    c.text(200, 350, o['text'])\n",
                "var LOOP = [0, 4];\nfunction draw(c, t, o) {\n  c.circle(200, 200, 60 + 40 * Math.sin(t * 2), o.color);\n  c.text(200, 350, o.text, \"#ffffff\", 28);\n}\n",
                "LOOP = {0, 4}\nfunction draw(c, t, o)\n  c:circle(200, 200, 60 + 40 * math.sin(t * 2), o.color)\n  c:text(200, 350, o.text, \"#ffffff\", 28)\nend\n"};
            File f = new File(Draw.dir(this), "my" + System.currentTimeMillis() + ext);
            write(f, tpl[which]); open(f.getName());
        }).show());
        button(a, "Импорт .py .js .lua / GIF", false, () -> pick(1));
        button(b, "Моё фото", false, () -> pick(2));
    }
    void pickGrid(String key, String def, Runnable rebuild) {
        String cur = Draw.prefs(this).getString(key, def);
        LinearLayout r = null; String[] all = names();
        for (int i = 0; i < all.length; i++) {
            if (i % 3 == 0) r = row(box);
            String n = all[i];
            ImageView c = new ImageView(this); c.setPadding(dp(4), dp(4), dp(4), dp(4));
            c.setBackground(shape(0xFF150E20, n.equals(cur) ? 0xFFC4B5FD : 0xFF3A2757));
            work.execute(() -> { Bitmap bm = Draw.thumbs.computeIfAbsent(n, k -> Draw.frame(this, k, 4.0)); h.post(() -> c.setImageBitmap(bm)); });
            c.setOnClickListener(v -> { Draw.prefs(this).edit().putString(key, n).apply(); Draw.refresh(this); rebuild.run(); });
            r.addView(c, dp(104), dp(104));
        }
    }
    void wallpapers() {
        screen(6, "Живые обои");
        LinearLayout main = box; box = card("Выбери анимацию");
        pickGrid("wp", "yinyang.py", this::wallpapers);
        button(box, "Поставить как живые обои", true, () -> {
            try { startActivity(new Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, Wall.class))); }
            catch (Exception e) { startActivity(new Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); }
        });
        box = main; box = card("Видео-обои (mp4)");
        label(box, "Видео из папки Wallpaper Engine на ПК: steamapps/workshop/content/431960/ID/", 14);
        button(box, "Выбрать видео mp4", false, () -> pick(5));
        Switch vs = new Switch(this); vs.setText("Играть видео вместо анимации"); vs.setTextColor(Color.WHITE);
        vs.setChecked(Draw.prefs(this).getBoolean("wpv", false)); box.addView(vs, -1, dp(52));
        vs.setOnCheckedChangeListener((v, on) -> Draw.prefs(this).edit().putBoolean("wpv", on).apply());
        box = main; box = card("Из Steam Workshop");
        label(box, "Вставь ID обоев (число после id= в ссылке).", 14);
        EditText e = field("");
        e.setHint("1403625644"); e.setInputType(InputType.TYPE_CLASS_NUMBER);
        button(box, "Найти и добавить", true, () -> steam(e.getText().toString()));
        button(box, "Импорт GIF или .py", false, () -> pick(1));
        box = main;
    }
    void symbols() {
        screen(10, "Фото в символы");
        LinearLayout main = box; box = card("Фото");
        label(box, "Выше 100 символов и 1000 частиц анимация может подтормаживать. Фото превращается в анимированный код из символов, как в примере с инь-янем. Лучше всего подходят фото на тёмном фоне.", 14);
        ImageView img = new ImageView(this); box.addView(img, -1, dp(180));
        Bitmap b = Draw.load(new File(getFilesDir(), "symphoto"), 400);
        if (b != null) img.setImageBitmap(b);
        button(box, "Выбрать фото", true, () -> pick(6));
        box = main; box = card("Вид");
        slider(box, "Плотность символов", "sycols", 20, 160, 70);
        slider(box, "Частицы вокруг", "syp", 0, 1500, 500);
        label(box, "Режим", 14); options("symode", "Анимация (до 160 колонок)", "Чёткий PNG (до 400 колонок)");
        slider(box, "Колонки для чёткого PNG", "syhd", 100, 400, 220);
        label(box, "Цвета", 14); options("sycol", "Цвета фото", "Один цвет (во вкладке виджета)");
        label(box, "Символы", 14); options("sychars", "Буквы из «Настроек»", "Знаки . : # @");
        label(box, "Анимация", 14); options("syanim", "Сборка из частиц", "Статично");
        button(box, "Создать виджет", true, this::makeSymbols);
        box = main;
    }
    // чёткий режим: символы рисуются один раз в большую картинку с прозрачным фоном
    void makeHd() {
        toast("Рисую, это может занять несколько секунд");
        work.execute(() -> {
            try {
                SharedPreferences p = Draw.prefs(this);
                Bitmap b = Draw.load(new File(getFilesDir(), "symphoto"), 1600);
                if (b == null) { h.post(() -> toast("Сначала выбери фото")); return; }
                int cols = p.getInt("syhd", 220); float cw = 1600f / cols, size = cw / 0.6f, chh = size * 1.05f;
                int rows = Math.max(1, Math.round(1600f * b.getHeight() / b.getWidth() / chh));
                Bitmap s = Bitmap.createScaledBitmap(b, cols, rows, true);
                Bitmap out = Bitmap.createBitmap(1600, Math.round(rows * chh), Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(out); Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
                pt.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); pt.setTextSize(size); pt.setTextAlign(Paint.Align.CENTER);
                boolean color = p.getInt("sycol", 0) == 0, word = p.getInt("sychars", 0) == 0;
                String text = p.getString("text", "balance") + " ", ramp = " .:-=+*#%@"; int k = 0;
                for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
                    int px = s.getPixel(x, y);
                    float lum = (.3f * Color.red(px) + .59f * Color.green(px) + .11f * Color.blue(px)) / 255f;
                    if (Color.alpha(px) < 40 || lum < .06f) continue;
                    int v = Math.min(9, (int) (lum * 10));
                    pt.setColor(color ? Color.rgb(Math.min(255, Color.red(px) * 8 / 5 + 45), Math.min(255, Color.green(px) * 8 / 5 + 45), Math.min(255, Color.blue(px) * 8 / 5 + 45))
                        : Color.rgb(v * 14 + 110, v * 14 + 110, v * 14 + 110));
                    char ch = word ? text.charAt(k++ % text.length()) : ramp.charAt(v);
                    if (ch != ' ') cv.drawText(String.valueOf(ch), x * cw + cw / 2, y * chh + size * 0.85f, pt);
                }
                File f = new File(Draw.dir(this), "photohd" + System.currentTimeMillis() + ".png");
                try (OutputStream o = new FileOutputStream(f)) { out.compress(Bitmap.CompressFormat.PNG, 100, o); }
                h.post(() -> { Draw.refresh(this); open(f.getName()); });
            } catch (Throwable e) { h.post(() -> toast("Не вышло: " + e)); }
        });
    }
    void makeSymbols() {
        try {
            SharedPreferences p = Draw.prefs(this);
            if (p.getInt("symode", 0) == 1) { makeHd(); return; }
            Bitmap b = Draw.load(new File(getFilesDir(), "symphoto"), 600);
            if (b == null) { toast("Сначала выбери фото"); return; }
            int cols = p.getInt("sycols", 36), rows = Math.max(1, (int) (cols * b.getHeight() / (float) b.getWidth() * 0.55f));
            Bitmap s = Bitmap.createScaledBitmap(b, cols, rows, true);
            boolean color = p.getInt("sycol", 0) == 0, word = p.getInt("sychars", 0) == 0, still = p.getInt("syanim", 0) == 1;
            StringBuilder sb = new StringBuilder("import math, random\n\nLOOP = (0, 6)\nCOLS, ROWS = " + cols + ", " + rows + "\nS = 340 / max(COLS, ROWS * 1.8)\nCELLS = [\n");
            int n = 0;
            for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
                int px = s.getPixel(x, y);
                float lum = (.3f * Color.red(px) + .59f * Color.green(px) + .11f * Color.blue(px)) / 255f;
                if (Color.alpha(px) < 40 || lum < .08f) continue;
                int v = Math.min(9, (int) (lum * 10));
                String col = color ? String.format("%02x%02x%02x", Math.min(255, Color.red(px) * 8 / 5 + 45), Math.min(255, Color.green(px) * 8 / 5 + 45), Math.min(255, Color.blue(px) * 8 / 5 + 45))
                    : String.format("%02x%02x%02x", v * 14 + 110, v * 14 + 110, v * 14 + 110);
                sb.append("(").append(x).append(",").append(y).append(",'").append(col).append("',").append(v).append("),");
                if (++n % 8 == 0) sb.append("\n");
            }
            if (n == 0) { toast("Фото слишком тёмное"); return; }
            sb.append("]\nR = random.Random(3)\nSC = [(R.uniform(-1, 1), R.uniform(-1, 1)) for _ in CELLS]\nRAMP = ' .:-=+*#%@'\nMARKS = '·•*+✦.:°'\n\n");
            sb.append("def draw(c, t, o):\n    p = t % 6\n    k = ").append(still ? "1" : "min(1, p / 1.8, (6 - p) / 1.2)").append("\n    word = o['text'] + ' '\n");
            sb.append("    e = k * k * (3 - 2 * k)\n    for i, (x, y, col, v) in enumerate(CELLS):\n");
            sb.append("        px = 200 + (x - COLS / 2) * S + SC[i][0] * 200 * (1 - e)\n        py = 200 + (y - ROWS / 2) * S * 1.8 + SC[i][1] * 200 * (1 - e)\n");
            sb.append("        ch = ").append(word ? "word[i % len(word)]" : "RAMP[v]").append("\n        if v >= 7:\n            c.circle(px, py, S * 1.1, '#33' + col)\n        c.text(px, py, ch, '#' + col, S * 2.0)\n");
            sb.append("    for j in range(" + p.getInt("syp", 500) + "):\n        a = j * 2.399 + t * .25 * (1 + j % 3)\n        r = 30 + (j * 37 % 200) + 14 * math.sin(t + j)\n        col = CELLS[j * 7 % len(CELLS)][2]\n        k2 = 1 + .5 * math.sin(t * 3 + j)\n        x, y = 200 + r * math.cos(a), 200 + r * math.sin(a)\n        if j % 3 == 0:\n            c.circle(x, y, (1 + j % 3) * k2, '#' + col)\n        else:\n            c.text(x, y, MARKS[j % len(MARKS)], '#' + col, (6 + j % 9) * k2)\n");
            File f = new File(Draw.dir(this), "photo" + System.currentTimeMillis() + ".py");
            write(f, sb.toString());
            Draw.refresh(this); open(f.getName());
        } catch (Exception e) { toast("Не вышло: " + e); }
    }
    void snow() {
        screen(11, "Снег");
        SharedPreferences p = Draw.prefs(this);
        Snow view = new Snow(this); view.demo = true; view.setBackground(shape(0xFF0A0612, 0xFF3A2757)); box.addView(view, -1, dp(220));
        LinearLayout main = box; box = card("Снег на экране");
        Switch on = new Switch(this); on.setText("Снег вручную"); on.setTextColor(Color.WHITE); on.setChecked(p.getBoolean("snon", false)); box.addView(on, -1, dp(52));
        on.setOnCheckedChangeListener((v, c) -> { p.edit().putBoolean("snon", c).apply(); if (Layers.live != null) Layers.live.eval(); else toast("Включи службу во вкладке «Слои»"); });
        label(box, "Где показывать", 14); options("snwhere", "Блокировка", "Главный", "Оба");
        label(box, "Форма", 14); options("snshape", "Круги", "Снежинки", "Звёзды");
        box = main; box = card("Погода сама");
        label(box, "Ночью появится луна и звёзды, в дождь пойдёт дождь, в снег снег, в грозу молнии. Нужна служба из «Виджеты экрана».", 13);
        sw("Показывать погоду по городу", "wxon", false, null);
        EditText city = field(p.getString("wxcity", "Київ"));
        TextView st = label(box, Weather.info, 13);
        button(box, "Найти город и проверить погоду", true, () -> {
            p.edit().putString("wxcity", city.getText().toString().trim()).putBoolean("wxgeo", false).apply(); st.setText("Ищу...");
            Weather.refresh(this, true, r -> h.post(() -> st.setText(r)));
        });
        button(box, "Определить по геолокации", false, () -> {
            if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[] {android.Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
            else { st.setText("Определяю..."); Weather.locate(this, r -> h.post(() -> st.setText(r))); }
        });
        label(box, "Показать эффект вручную (для проверки)", 14); options("wxforce", "Авто", "Снег", "Дождь", "Ночь", "Гроза");
        box = main; box = card("Настройка");
        slider(box, "Количество", "snamount", 10, 400, 120);
        slider(box, "Скорость, %", "snspeed", 20, 300, 100);
        slider(box, "Размер", "snsize", 1, 12, 4);
        slider(box, "Ветер", "snwind", -100, 100, 20);
        slider(box, "Непрозрачность, %", "snopacity", 20, 100, 85);
        label(box, "Цвет", 14);
        choices("sncolor", new String[] {"Белый", "Голубой", "Розовый", "Золотой", "Своё"}, new String[] {"#ffffff", "#9fd8ff", "#ff9ad5", "#ffd966", null});
        box = main;
    }
    void charging() {
        screen(12, "Зарядка и звонки");
        LinearLayout main = box; box = card("Анимация зарядки");
        label(box, "Появляется поверх экрана при подключении зарядки, в том числе на блокировке. Нужна служба из «Виджеты экрана».", 13);
        sw("Показывать анимацию", "chon", true, null);
        sw("Скорость зарядки и время до полной", "chinfo", true, null);
        label(box, "Стиль", 14); options("chstyle", "Кольцо", "Волна", "Разряды", "Батарея", "Частицы", "Рамка", "Моя анимация");
        label(box, "Для стиля «Моя анимация» выбери скрипт:", 13); pickGrid("chscript", "ring.py", this::charging);
        label(box, "Цвет", 14);
        choices("chcol", new String[] {"Зелёный", "Синий", "Красный", "Жёлтый", "Свой"}, new String[] {"#33ff88", "#2f7bff", "#ff2030", "#ffd60a", null});
        slider(box, "Длительность, с", "chsec", 2, 8, 3);
        button(box, "Режим макета: двигать анимацию зарядки", false, () -> { if (Layers.live != null) Layers.live.startChargeEdit(); else toast("Сначала включи службу в «Виджеты экрана»"); });
        button(box, "Показать пример", true, () -> { if (Layers.live != null) Layers.live.showCharge(true); else toast("Сначала включи службу в «Виджеты экрана»"); });
        box = main; box = card("В островке");
        sw("Зарядка в островке", "ischarge", true, null);
        sw("Звонки в островке (ответить и сбросить)", "iscall", true, null);
        slider(box, "Свернуть звонок в кружок через, сек (0 — не сворачивать)", "callauto", 0, 30, 6);
        label(box, "Нужны доступ к уведомлениям и «Поверх приложений».", 13);
        box = main;
    }
    final boolean[] slotOpen = new boolean[Layers.N];
    void layers() {
        screen(9, "Виджеты экрана");
        SharedPreferences p = Draw.prefs(this);
        LinearLayout main = box; box = card("Управление");
        label(box, "Служба специальных возможностей рисует выбранное поверх экрана блокировки и главного экрана. Значки и сетку лаунчера она менять не может.", 13);
        button(box, "1. Включить службу", true, () -> startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        String why = Draw.pauseReason(this);
        label(box, why == null ? "Сейчас: слои и эффекты работают" : "Сейчас пауза: " + why + ". Паузы настраиваются в «Настройки» → «Звук и микрофон».", 13);
        button(box, "Режим макета: двигать слои пальцем", false, () -> {
            if (Layers.live == null) { toast("Сначала включи службу"); return; }
            Layers.live.startEdit();
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        button(box, "Показать на 5 секунд", false, () -> { if (Layers.live != null) Layers.live.demo(); else toast("Сначала включи службу"); });
        label(box, "Горизонтальный экран: нажми «Режим макета», поверни телефон и расставь слои заново, положение запоминается отдельно.", 13);
        String[] tn = {"Выкл", "Часы", "Телефон", "Анимация"}, wn = {"Блокировка", "Главный", "Оба"};
        for (int i = 0; i < Layers.N; i++) {
            String q = "ly" + i; int ty = p.getInt(q + "t", 0), idx = i;
            box = main; LinearLayout slot = card("");
            TextView head = (TextView) slot.getChildAt(0);
            head.setText("Слот " + (i + 1) + " · " + tn[ty] + (ty > 0 ? " · " + wn[p.getInt(q + "w", 0)] : "") + (slotOpen[i] ? "   ▲" : "   ▼"));
            head.setOnClickListener(v -> { slotOpen[idx] = !slotOpen[idx]; layers(); });
            if (!slotOpen[i]) continue;
            box = slot;
            section("Что показывать"); iconOptions(q + "t", new int[] {0, 1, 2, 3}, tn, this::layers);
            if (ty > 0) {
                section("Где показывать"); iconOptions(q + "w", new int[] {4, 5, 6}, wn, () -> { });
                section("Положение и размер");
                slider(box, "По горизонтали, %", q + "x", 0, 100, 50); slider(box, "По вертикали, %", q + "y", 0, 100, 20); slider(box, "Размер, % ширины", q + "s", 10, 100, 60);
                if (ty == 3) { section("Анимация"); pickGrid(q + "n", "ring.py", this::layers); }
            }
        }
        box = main;
    }
    void lock() {
        screen(8, "Экран блокировки");
        LinearLayout main = box; box = card("Картинка");
        label(box, "Android не даёт приложениям менять сам экран блокировки (как Good Lock на Samsung). Здесь можно поставить на него обои с часами.", 14);
        pickGrid("lkn", "yinyang.py", this::lock);
        box = main; box = card("Часы на экране");
        options("lkclock", "Без часов", "Часы сверху", "Часы по центру");
        label(box, "Стиль часов меняется во вкладке «Часы».", 14);
        button(box, "Поставить на экран блокировки", true, () -> work.execute(() -> {
            try {
                android.util.DisplayMetrics m = getResources().getDisplayMetrics();
                String n = Draw.prefs(this).getString("lkn", "yinyang.py");
                Bitmap bm = Draw.frame(this, n, Draw.loop(this, n)[0] + 1.5, m.widthPixels / 2, m.heightPixels / 2);
                bm = Bitmap.createScaledBitmap(bm, m.widthPixels, m.heightPixels, true);
                int mode = Draw.prefs(this).getInt("lkclock", 1);
                if (mode > 0) {
                    Bitmap ck = Clock.render(this, m.widthPixels, m.widthPixels / 2);
                    new Canvas(bm).drawBitmap(ck, 0, mode == 1 ? m.heightPixels * .1f : (m.heightPixels - ck.getHeight()) / 2f, null);
                }
                android.app.WallpaperManager.getInstance(this).setBitmap(bm, null, true, android.app.WallpaperManager.FLAG_LOCK);
                h.post(() -> toast("Готово: выключи и включи экран"));
            } catch (Exception e) { h.post(() -> toast("Не вышло: " + e)); }
        }));
        button(box, "Настройки обоев системы", false, () -> startActivity(new Intent(Intent.ACTION_SET_WALLPAPER)));
        box = main;
    }
    void phone() {
        screen(7, "Телефон");
        ImageView img = new ImageView(this); img.setBackground(shape(0xFF150E20, 0xFF3A2757)); box.addView(img, -1, dp(250));
        button(box, "Добавить виджет «о телефоне»", true, () -> {
            if (!AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this, Info.class), null, null))
                toast("Добавь «WidgetLab телефон» вручную");
        });
        LinearLayout main = box; box = card("Что показывать");
        SharedPreferences p = Draw.prefs(this);
        String[][] sw = {{"ifcpu", "Процессор"}, {"ifram", "Оперативная память"}, {"ifmem", "Хранилище"}, {"ifbat", "Батарея"}, {"ifsys", "Система"}};
        for (String[] s : sw) {
            Switch w = new Switch(this); w.setText(s[1]); w.setTextColor(Color.WHITE); w.setChecked(p.getBoolean(s[0], true)); box.addView(w, -1, dp(48));
            w.setOnCheckedChangeListener((v, on) -> { p.edit().putBoolean(s[0], on).apply(); Draw.refresh(this); });
        }
        box = main; box = card("Вид");
        label(box, "Цвет полос", 14); choices("ifc1", new String[] {"Синий", "Красный", "Зелёный", "Белый", "Свой"}, new String[] {"#2f7bff", "#ff2030", "#33ff88", "#ffffff", null});
        label(box, "Цвет текста", 14); choices("iftx", new String[] {"Белый", "Чёрный", "Красный", "Зелёный", "Свой"}, new String[] {"#ffffff", "#000000", "#ff2030", "#33ff88", null});
        label(box, "Фон", 14); choices("ifbg", new String[] {"Чёрный", "Стекло", "Прозрачный", "Белый", "Свой"}, new String[] {"#000000", "#99000000", "#00000000", "#ffffff", null});
        options("ifbars", "Полосы вкл.", "Без полос");
        box = main;
        tick = () -> work.execute(() -> {
            Bitmap bm = Info.render(this, 700, 520);
            h.post(() -> { if (page == 7 && img.isAttachedToWindow()) { img.setImageBitmap(bm); h.postDelayed(tick, 1500); } });
        });
        h.post(tick);
    }
    String[] names() {
        String[] n = Draw.dir(this).list((d, s) -> s.endsWith(".py") || s.endsWith(".gif") || s.endsWith(".png") || s.endsWith(".js") || s.endsWith(".lua") || s.endsWith(".steam"));
        Arrays.sort(n); return n;
    }
    boolean granted(String perm) { return checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    void perm(String title, String why, boolean ok, Runnable act) {
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, dp(6), 0, dp(6)); box.addView(r, -1, -2);
        View dot = new View(this); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(ok ? 0xFF33CC66 : 0xFFE53935); dot.setBackground(g);
        r.addView(dot, new LinearLayout.LayoutParams(dp(12), dp(12)));
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setPadding(dp(12), 0, dp(8), 0); r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        TextView t = new TextView(this); t.setText(title); t.setTextColor(Color.WHITE); t.setTextSize(15); col.addView(t);
        TextView w = new TextView(this); w.setText(why); w.setTextColor(0xFFB8A9D9); w.setTextSize(12); col.addView(w);
        TextView b = new TextView(this); b.setText(ok ? "Настроить" : "Включить"); b.setTextColor(Color.WHITE); b.setTextSize(13); b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setBackground(shape(ok ? 0xFF1F1530 : 0xFF8B5CF6, ok ? 0xFF3A2757 : 0xFFC4B5FD)); b.setOnClickListener(v -> act.run()); r.addView(b);
    }
    // все нужные доступы в одном месте: цвет точки показывает, включено ли
    void permissions() {
        screen(16, "Разрешения");
        LinearLayout main = box; box = card("Доступы приложения");
        label(box, "Зелёная точка: всё включено. После возврата из настроек статус обновится сам.", 13);
        String nl = android.provider.Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners"), as = android.provider.Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services");
        perm("Поверх других приложений", "Островок, сообщения, зарядка и волны отпечатка", android.provider.Settings.canDrawOverlays(this),
            () -> startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        perm("Доступ к уведомлениям", "Музыка, сообщения, звонки и Steam в островке", nl != null && nl.contains(getPackageName()),
            () -> startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        perm("Специальные возможности", "Слои, снег и погода на экране блокировки и главном экране", Layers.live != null || as != null && as.contains(getPackageName()),
            () -> startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        perm("Работа в фоне без ограничений", "Чтобы система не выключала службы и обновление виджетов", getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()),
            () -> startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        perm("Местоположение (примерное)", "Погода по геолокации", granted(android.Manifest.permission.ACCESS_COARSE_LOCATION),
            () -> requestPermissions(new String[] {android.Manifest.permission.ACCESS_COARSE_LOCATION}, 2));
        perm("Bluetooth", "Заряд наушников в островке", Build.VERSION.SDK_INT < 31 || granted(android.Manifest.permission.BLUETOOTH_CONNECT),
            () -> requestPermissions(new String[] {android.Manifest.permission.BLUETOOTH_CONNECT}, 1));
        perm("Уведомления приложения", "Показ работы служб отпечатка и зарядки", Build.VERSION.SDK_INT < 33 || granted(android.Manifest.permission.POST_NOTIFICATIONS),
            () -> requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 3));
        box = main; box = card("Если пункт не включается");
        label(box, "Android 13 и выше блокирует такие доступы для приложений не из магазина. Открой сведения о приложении, нажми ⋮ и выбери «Разрешить ограниченные настройки», потом вернись сюда.", 13);
        button(box, "Открыть сведения о приложении", false, () -> startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        box = main;
    }
    @Override protected void onResume() { super.onResume(); if (page == 16) permissions(); }
    void finger() {
        screen(3, "Отпечаток");
        SharedPreferences p = Draw.prefs(this);
        label(box, "Анимация играет после разблокировки возле боковой кнопки.", 14);
        Switch en = new Switch(this); en.setText("Включить (в шторке будет уведомление)"); en.setTextColor(Color.WHITE);
        en.setChecked(p.getBoolean("fpen", false)); box.addView(en, -1, dp(56));
        en.setOnCheckedChangeListener((v, on) -> {
            p.edit().putBoolean("fpen", on).apply(); Draw.refresh(this);
            if (on && !android.provider.Settings.canDrawOverlays(this))
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        });
        section("Тип анимации"); iconOptions("fpmode", new int[] {3, 17}, new String[] {"Скрипты и GIF", "Волны от кнопки"}, this::finger);
        if (p.getInt("fpmode", 0) == 1) {
            section("Вид волны"); iconOptions("fpstyle", new int[] {17, 18, 19}, new String[] {"Капля", "Волна", "Импульс"}, null);
            section("Цвет");
            choices("fpcol", new String[] {"Фиолетовый", "Синий", "Зелёный", "Белый", "Свой"}, new String[] {"#8b5cf6", "#2f7bff", "#33ff88", "#ffffff", null});
            section("Настройка");
            slider(box, "Длительность, мс", "fpdur", 600, 3000, 1400); slider(box, "Колец", "fprings", 1, 6, 3); slider(box, "Размах, % экрана", "fpreach", 50, 200, 120);
        } else {
            pickGrid("fp", "ring.py", this::finger);
            button(box, "Импорт GIF или .py", false, () -> pick(1));
        }
        label(box, "Где показывать", 16);
        LinearLayout pos = row(box);
        String[] pn = {"У кнопки", "Центр", "Крупно"};
        for (int i = 0; i < 3; i++) {
            int k = i;
            button(pos, pn[i], p.getInt("fppos", 0) == i, () -> { p.edit().putInt("fppos", k).apply(); finger(); });
        }
        slider(box, "Размер, % ширины экрана", "fpsize", 20, 100, 40);
        slider(box, "Высота кнопки, % сверху", "fpy", 10, 90, 45);
        Switch sw = new Switch(this); sw.setText("Показывать и при включении экрана"); sw.setTextColor(Color.WHITE);
        sw.setChecked(p.getBoolean("fpon", false)); box.addView(sw, -1, dp(60));
        sw.setOnCheckedChangeListener((v, on) -> p.edit().putBoolean("fpon", on).apply());
        button(box, "Проверить", true, () -> { if (Anim.live != null && android.provider.Settings.canDrawOverlays(this)) Anim.live.fp.show(); else toast("Включи переключатель и разреши показ поверх окон"); });
    }
    void write(File f, String s) { try { Files.write(f.toPath(), s.getBytes("UTF-8")); } catch (Exception e) { toast(e.toString()); } }
    void open(String n) {
        screen(1, "Виджет");
        File f = new File(Draw.dir(this), n);
        ImageView img = new ImageView(this); int pwid = getResources().getDisplayMetrics().widthPixels - dp(32); box.addView(img, -1, pwid);
        int[] pw = {400}, ph = {400};
        label(box, "Так виджет выглядит на экране. Меняй настройки ниже, результат виден сразу.", 13);
        LinearLayout pre = row(box); String[] pn = {"Квадрат", "Широкий", "Высокий"}; int[][] ps = {{400, 400}, {640, 300}, {300, 520}};
        for (int i = 0; i < 3; i++) {
            int k = i;
            button(pre, pn[i], false, () -> { pw[0] = ps[k][0]; ph[0] = ps[k][1]; img.getLayoutParams().height = pwid * ph[0] / pw[0]; img.requestLayout(); });
        }
        LinearLayout main = box; box = card("Размер и положение");
        float z = Draw.prefs(this).getFloat("z" + n, 1f);
        TextView zl = label(box, "Масштаб: " + Math.round(z * 100) + "%", 16);
        SeekBar bar = new SeekBar(this); bar.setMax(250); bar.setProgress(Math.round(z * 100) - 50); box.addView(bar, -1, dp(40));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                Draw.prefs(Main.this).edit().putFloat("z" + n, (v + 50) / 100f).apply(); zl.setText("Масштаб: " + (v + 50) + "%");
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { Draw.refresh(Main.this); }
        });
        slider(box, "Сдвиг влево / вправо", "ox" + n, -150, 150, 0);
        slider(box, "Сдвиг вверх / вниз", "oy" + n, -150, 150, 0);
        box = main; box = card("Оформление");
        label(box, "Рамка", 14);
        choices("br" + n, new String[] {"Без рамки", "Белая", "Красная", "Синяя", "Свой"},
            new String[] {"", "#ffffff", "#ff2030", "#2f7bff", null});
        label(box, "Фон", 14);
        choices("bk" + n, new String[] {"Прозрачный", "Стекло", "Чёрный", "Белый", "Свой"},
            new String[] {"#00000000", "#66000000", "#05070b", "#ffffff", null});
        label(box, "Цвет анимации", 16);
        choices("tint" + n, new String[] {"Как в коде", "Красный", "Синий", "Белый", "Свой"},
            new String[] {"", "#ff2030", "#2f7bff", "#ffffff", null});
        label(box, "Размер на виджете", 16);
        LinearLayout fits = row(box);
        String[] fn = {"Вписать", "Заполнить"};
        TextView[] fb = new TextView[2];
        for (int i = 0; i < 2; i++) {
            int k = i;
            fb[i] = button(fits, fn[i], Draw.prefs(this).getInt("fit" + n, 0) == i, () -> {
                Draw.prefs(this).edit().putInt("fit" + n, k).apply(); Draw.refresh(this);
                for (int q = 0; q < 2; q++) mark(fb[q], q == k);
            });
        }
        box = main;
        button(box, "Поставить как живые обои", false, () -> {
            Draw.prefs(this).edit().putString("wp", n).apply();
            ComponentName wc = new ComponentName(this, Wall.class);
            try { startActivity(new Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, wc)); }
            catch (Exception e) { startActivity(new Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); }
        });
        button(box, id != 0 ? "Поставить этот виджет" : "Добавить на главный экран", true, () -> {
            if (id != 0) {
                Draw.prefs(this).edit().putString("w" + id, n).apply();
                Draw.refresh(this);
                setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
                finish();
            } else {
                Draw.prefs(this).edit().putString("pending", n).apply();
                AppWidgetManager m = AppWidgetManager.getInstance(this);
                if (Build.VERSION.SDK_INT < 26 || !m.requestPinAppWidget(new ComponentName(this, Widget.class), null, null))
                    toast("Добавь виджет WidgetLab вручную с главного экрана");
            }
        });
        LinearLayout code = new LinearLayout(this); code.setOrientation(LinearLayout.VERTICAL); code.setVisibility(View.GONE);
        TextView codeBtn = button(box, "Код", false, () -> code.setVisibility(code.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
        box.addView(code, -1, -2);
        if (Draw.media(n)) codeBtn.setVisibility(View.GONE);
        String text = "";
        try { if (!Draw.media(n) && f.length() < 300000) text = new String(Files.readAllBytes(f.toPath()), "UTF-8"); } catch (Exception e) { toast(e.toString()); }
        EditText[] ed = new EditText[1];
        button(code, "Сохранить код", true, () -> { write(f, ed[0].getText().toString()); Draw.refresh(this); });
        LinearLayout outer = box; box = code; ed[0] = field(text); box = outer;
        ed[0].setTypeface(Typeface.MONOSPACE); ed[0].setTextSize(12);
        ed[0].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        button(box, "Удалить виджет", false, () -> new AlertDialog.Builder(this).setMessage("Удалить этот виджет?")
            .setPositiveButton("Удалить", (d, w) -> { f.delete(); home(); }).setNegativeButton("Отмена", null).show());
        tick = () -> work.execute(() -> {
            Bitmap bm = Draw.frame(this, n, SystemClock.elapsedRealtime() / 1000.0, pw[0], ph[0]);
            h.post(() -> { if (page == 1 && img.isAttachedToWindow()) { img.setImageBitmap(bm); h.postDelayed(tick, 16); } });
        });
        h.post(tick);
    }
    void mark(TextView b, boolean on) {
        b.setTextColor(Color.WHITE);
        b.setBackground(shape(on ? 0xFF8B5CF6 : 0xFF1F1530, on ? 0xFFC4B5FD : 0xFF3A2757));
    }
    // подсвечивает выбранный вариант; незнакомое значение означает «Свой»
    void marks(TextView[] b, String key, String[] values) {
        String def = key.equals("mscol") ? "#8b5cf6" : key.equals("fpcol") ? "#8b5cf6" : key.equals("kvcol") ? "#8b5cf6" : key.equals("chcol") ? "#33ff88" : key.equals("stcol") ? "#8b5cf6" : key.equals("sncolor") ? "#ffffff" : key.equals("ifc1") ? "#2f7bff" : key.equals("iftx") ? "#ffffff" : key.equals("ifbg") ? "#000000" : key.equals("isbg") ? "#000000" : key.equals("istx") ? "#ffffff" : key.equals("isbd") ? "#55ffffff" : key.equals("ckc1") ? "#ffffff" : key.equals("ckc2") ? "#ff2030" : key.equals("ckbg") ? "#00000000" : !key.startsWith("bk") ? "" : key.endsWith(".gif") ? "#00000000" : "#05070b";
        String cur = Draw.prefs(this).getString(key, def);
        int sel = values.length - 1;
        for (int i = 0; i < values.length; i++) if (cur.equalsIgnoreCase(values[i])) sel = i;
        for (int i = 0; i < b.length; i++) mark(b[i], i == sel);
    }
    void choices(String key, String[] names, String[] values) {
        HorizontalScrollView sc = new HorizontalScrollView(this); box.addView(sc, -1, -2);
        LinearLayout r = new LinearLayout(this); sc.addView(r);
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            String val = values[i];
            TextView b = all[i] = button(r, names[i], false, () -> {
                if (val != null) { save(key, val); marks(all, key, values); return; }
                int init = Color.WHITE;
                try { init = Color.parseColor(Draw.prefs(this).getString(key, "#ffffff")); } catch (Exception ignored) { }
                pickColor(init, hex -> { save(key, hex); marks(all, key, values); });
            });
            b.setLayoutParams(new LinearLayout.LayoutParams(dp(120), dp(48)));
        }
        marks(all, key, values);
    }
    String hex(int c) { return Color.alpha(c) == 255 ? String.format("#%06x", c & 0xFFFFFF) : String.format("#%08x", c); }
    // палитра: оттенок, насыщенность, яркость, прозрачность и готовые цвета
    void pickColor(int initial, java.util.function.Consumer<String> done) {
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(1); lay.setPadding(dp(16), dp(8), dp(16), 0);
        View prev = new View(this); lay.addView(prev, -1, dp(52));
        TextView code = label(lay, "", 14);
        float[] hsv = new float[3]; Color.colorToHSV(initial, hsv); int[] al = {Color.alpha(initial)};
        SeekBar[] bars = new SeekBar[4]; int[] max = {360, 100, 100, 255};
        String[] bn = {"Оттенок", "Насыщенность", "Яркость", "Прозрачность"};
        Runnable upd = () -> { int c = Color.HSVToColor(al[0], hsv); prev.setBackgroundColor(c); code.setText(hex(c)); };
        int[] sw = {0xFFFFFFFF, 0xFFFF2030, 0xFFFF8A00, 0xFFFFD60A, 0xFF33FF88, 0xFF00E5FF, 0xFF2F7BFF, 0xFF8B5CF6, 0xFFFF4FD8, 0xFF000000};
        LinearLayout row = new LinearLayout(this); lay.addView(row, -1, dp(40));
        for (int c : sw) {
            View v = new View(this); v.setBackgroundColor(c);
            v.setOnClickListener(x -> {
                Color.colorToHSV(c, hsv); al[0] = 255;
                bars[0].setProgress((int) hsv[0]); bars[1].setProgress((int) (hsv[1] * 100)); bars[2].setProgress((int) (hsv[2] * 100)); bars[3].setProgress(255);
                upd.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1); lp.setMargins(3, 3, 3, 3); row.addView(v, lp);
        }
        int[] start = {(int) hsv[0], (int) (hsv[1] * 100), (int) (hsv[2] * 100), al[0]};
        for (int i = 0; i < 4; i++) {
            label(lay, bn[i], 13);
            SeekBar b = bars[i] = new SeekBar(this); b.setMax(max[i]); b.setProgress(start[i]); lay.addView(b, -1, dp(32));
            if (i == 0) {
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[] {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000});
                g.setCornerRadius(dp(8)); b.setBackground(g);
            }
            b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int v, boolean user) {
                    if (!user) return;
                    hsv[0] = bars[0].getProgress(); hsv[1] = bars[1].getProgress() / 100f; hsv[2] = bars[2].getProgress() / 100f; al[0] = bars[3].getProgress(); upd.run();
                }
                public void onStartTrackingTouch(SeekBar s) { }
                public void onStopTrackingTouch(SeekBar s) { }
            });
        }
        upd.run();
        new AlertDialog.Builder(this).setTitle("Палитра").setView(lay)
            .setPositiveButton("Выбрать", (d, w) -> done.accept(hex(Color.HSVToColor(al[0], hsv)))).setNegativeButton("Отмена", null).show();
    }
    void save(String key, String value) { Draw.prefs(this).edit().putString(key, value).apply(); Draw.refresh(this); }
    void section(String t) {
        TextView s = new TextView(this); s.setText(t.toUpperCase()); s.setTextColor(0xFF8B5CF6); s.setTextSize(11); s.setLetterSpacing(.08f); s.setPadding(0, dp(10), 0, dp(4)); box.addView(s);
        View line = new View(this); line.setBackgroundColor(0xFF3A2757); box.addView(line, -1, 1);
    }
    void mark(LinearLayout t, Ico ic, boolean on) { t.setBackground(shape(on ? 0xFF8B5CF6 : 0xFF1F1530, on ? 0xFFC4B5FD : 0xFF3A2757)); ic.on = on; ic.invalidate(); }
    // выбор из нескольких вариантов плитками со значками
    void iconOptions(String key, int[] icons, String[] names, Runnable after) {
        int cur = Draw.prefs(this).getInt(key, 0);
        LinearLayout row = new LinearLayout(this); box.addView(row, -1, -2);
        LinearLayout[] tiles = new LinearLayout[icons.length]; Ico[] ics = new Ico[icons.length];
        for (int i = 0; i < icons.length; i++) {
            int k = i; LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.setGravity(Gravity.CENTER); t.setPadding(dp(4), dp(8), dp(4), dp(6));
            Ico ic = ics[i] = new Ico(this, icons[i]); t.addView(ic, dp(30), dp(30));
            TextView cap = new TextView(this); cap.setText(names[i]); cap.setTextSize(11); cap.setTextColor(Color.WHITE); cap.setGravity(Gravity.CENTER); cap.setSingleLine(); t.addView(cap);
            tiles[i] = t; LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.setMargins(dp(3), dp(4), dp(3), dp(4)); row.addView(t, lp);
            t.setOnClickListener(v -> { Draw.prefs(this).edit().putInt(key, k).apply(); Draw.refresh(this); for (int q = 0; q < tiles.length; q++) mark(tiles[q], ics[q], q == k); if (after != null) after.run(); });
            mark(t, ic, i == cur);
        }
    }
    void options(String key, String... names) {
        TextView[] all = new TextView[names.length];
        LinearLayout r = null;
        for (int i = 0; i < names.length; i++) {
            if (i % 3 == 0) r = row(box);
            int k = i;
            all[i] = button(r, names[i], Draw.prefs(this).getInt(key, 0) == i, () -> {
                Draw.prefs(this).edit().putInt(key, k).apply(); Draw.refresh(this);
                for (int q = 0; q < all.length; q++) mark(all[q], q == k);
            });
        }
    }
    void clock() {
        screen(4, "Часы");
        ImageView img = new ImageView(this); img.setBackground(shape(0xFF150E20, 0xFF3A2757)); box.addView(img, -1, dp(190));
        button(box, "Добавить часы на экран", true, () -> {
            if (!AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this, Clock.class), null, null))
                toast("Добавь «WidgetLab часы» вручную");
        });
        LinearLayout main = box;
        box = card("Шрифт"); options("ckstyle", "Готика", "Пиксель", "Контур", "Жирный", "Классика", "Свой");
        button(box, "Загрузить свой шрифт .ttf", false, () -> pick(3));
        box = main; box = card("Цвет и градиент");
        String[] cn = {"Белый", "Красный", "Синий", "Чёрный", "Свой"};
        String[] cv = {"#ffffff", "#ff2030", "#2f7bff", "#000000", null};
        label(box, "Первый цвет", 14); choices("ckc1", cn, cv);
        label(box, "Второй цвет", 14); choices("ckc2", cn, cv);
        options("ckdir", "Сверху вниз", "Слева направо", "По диагонали");
        label(box, "Фон", 14); choices("ckbg", new String[] {"Прозрачный", "Стекло", "Чёрный", "Белый", "Свой"},
            new String[] {"#00000000", "#66000000", "#000000", "#ffffff", null});
        box = main; box = card("Фото");
        button(box, "Выбрать фото (лучше PNG без фона)", false, () -> pick(4));
        options("ckphoto", "Без фото", "Между", "На фоне");
        slider(box, "Размер фото", "cksize", 30, 150, 100);
        slider(box, "Наклон фото", "cktilt", -45, 45, -15);
        box = main;
        tick = () -> work.execute(() -> {
            Bitmap bm = Clock.render(this, 800, 400);
            h.post(() -> { if (page == 4 && img.isAttachedToWindow()) { img.setImageBitmap(bm); h.postDelayed(tick, 400); } });
        });
        h.post(tick);
    }
    // берёт картинку-превью обоев: сначала через API Steam, потом со страницы
    void steam(String link) {
        toast("Ищу...");
        work.execute(() -> {
            StringBuilder log = new StringBuilder();
            try {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("id=(\\d+)").matcher(link);
                if (!m.find()) m = java.util.regex.Pattern.compile("(\\d{4,})").matcher(link);
                if (!m.find()) throw new Exception("в ссылке нет номера обоев");
                String id = m.group(m.groupCount());
                String url = null;
                try {
                    String r = new String(post("https://api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/",
                        "itemcount=1&publishedfileids%5B0%5D=" + id), "UTF-8");
                    org.json.JSONObject d = new org.json.JSONObject(r).getJSONObject("response").getJSONArray("publishedfiledetails").getJSONObject(0);
                    url = d.optString("preview_url", null);
                    if (url == null || url.isEmpty()) log.append("API: нет превью; ");
                } catch (Exception e) { log.append("API: ").append(e.getMessage()).append("; "); }
                if (url == null || url.isEmpty()) {
                    String html = new String(get("https://steamcommunity.com/sharedfiles/filedetails/?id=" + id), "UTF-8");
                    java.util.regex.Matcher o = java.util.regex.Pattern.compile("(?:og:image|twitter:image)[^>]*?content=\"([^\"]+)\"").matcher(html);
                    if (o.find()) url = o.group(1).replace("&amp;", "&");
                    else {
                        o = java.util.regex.Pattern.compile("(https://[^\"'\\s]*(?:steamuserimages|steamusercontent)[^\"'\\s]*)").matcher(html);
                        if (o.find()) url = o.group(1).replace("&amp;", "&");
                    }
                }
                if (url == null || url.isEmpty()) throw new Exception("превью не найдено");
                byte[] data = get(url);
                File f;
                if (data.length > 3 && data[0] == 'G' && data[1] == 'I' && data[2] == 'F') {
                    f = new File(Draw.dir(this), "steam" + id + ".gif"); Files.write(f.toPath(), data);
                } else {
                    Bitmap bm = BitmapFactory.decodeByteArray(data, 0, data.length);
                    if (bm == null) throw new Exception("файл не картинка");
                    f = new File(Draw.dir(this), "steam" + id + ".png");
                    try (OutputStream out = new FileOutputStream(f)) { bm.compress(Bitmap.CompressFormat.PNG, 100, out); }
                }
                h.post(() -> { toast("Добавлено в «Виджеты»"); wallpapers(); });
            } catch (Exception e) { h.post(() -> toast("Не вышло: " + e.getMessage() + " " + log)); }
        });
    }
    static byte[] post(String u, String body) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
        c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(10000); c.setReadTimeout(15000);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes("UTF-8")); }
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return out.toByteArray();
        }
    }
    static byte[] get(String u) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/120"); c.setRequestProperty("Accept-Language", "en-US,en;q=0.9"); c.setRequestProperty("Cookie", "birthtime=0; wants_mature_content=1"); c.setConnectTimeout(10000); c.setReadTimeout(15000);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return out.toByteArray();
        }
    }
    void chooseApps() { chooseApps("isapps", 5, "Приложения островка"); }
    void chooseApps(String key, int max, String title) {
        android.content.pm.PackageManager pm = getPackageManager();
        java.util.List<android.content.pm.ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        l.sort((x, y) -> x.loadLabel(pm).toString().compareToIgnoreCase(y.loadLabel(pm).toString()));
        String[] names = new String[l.size()], pk = new String[l.size()]; boolean[] on = new boolean[l.size()];
        String cur = "," + Draw.prefs(this).getString(key, "") + ",";
        for (int i = 0; i < l.size(); i++) {
            names[i] = l.get(i).loadLabel(pm).toString(); pk[i] = l.get(i).activityInfo.packageName; on[i] = cur.contains("," + pk[i] + ",");
        }
        new AlertDialog.Builder(this).setTitle(title).setMultiChoiceItems(names, on, (d, i, c) -> on[i] = c)
            .setPositiveButton("Готово", (d, w) -> {
                StringBuilder sb = new StringBuilder(); int n = 0;
                for (int i = 0; i < on.length && n < max; i++) if (on[i]) { sb.append(pk[i]).append(','); n++; }
                Draw.prefs(this).edit().putString(key, sb.toString()).apply(); Draw.refresh(this);
            }).show();
    }
    boolean previewOpen, noteFullPreview;
    void sw(String title, String key, boolean def, Runnable extra) {
        Switch w = new Switch(this); w.setText(title); w.setTextColor(Color.WHITE); w.setChecked(Draw.prefs(this).getBoolean(key, def)); box.addView(w, -1, dp(50));
        w.setOnCheckedChangeListener((v, on) -> { Draw.prefs(this).edit().putBoolean(key, on).apply(); if (extra != null) extra.run(); Draw.refresh(this); });
    }
    // после обновления приложения система иногда не подключает доступ к уведомлениям, поэтому просим подключить его заново
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == 2 && res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) Weather.locate(this, r -> h.post(() -> toast(r)));
        if (page == 16) permissions();
    }
    void rebind() {
        String en = android.provider.Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (en != null && en.contains(getPackageName()) && Island.live == null)
            android.service.notification.NotificationListenerService.requestRebind(new ComponentName(this, Island.class));
    }
    void island() {
        screen(5, "Островок");
        SharedPreferences p = Draw.prefs(this);
        FrameLayout prev = new FrameLayout(this); prev.setBackground(shape(0xFF0A0612, 0xFF3A2757)); prev.setPadding(0, dp(14), 0, dp(14));
        box.addView(prev, -1, dp(190));
        label(box, "Так будет выглядеть сообщение в игре. Нажми, чтобы прочитать целиком.", 13);
        FrameLayout prev2 = new FrameLayout(this); prev2.setBackground(shape(0xFF0A0612, 0xFF3A2757)); prev2.setPadding(0, dp(14), 0, dp(14));
        box.addView(prev2, -1, dp(190));
        Bitmap ico = BitmapFactory.decodeResource(getResources(), R.drawable.icon);
        label(box, "Список сообщений: так он выглядит. Долгое нажатие на островок или нажатие на всплывшее сообщение открывает его.", 13);
        FrameLayout prev3 = new FrameLayout(this); prev3.setBackground(shape(0xFF0A0612, 0xFF3A2757)); prev3.setPadding(0, dp(14), 0, dp(14));
        box.addView(prev3, -1, dp(320));
        TextView stat = label(box, "", 13);
        Runnable chk = () -> stat.setText("Доступ к уведомлениям: " + (Island.live != null ? "работает" : "не подключён (выключи и включи доступ)")
            + "\nПоверх приложений: " + (android.provider.Settings.canDrawOverlays(this) ? "разрешено" : "нет")
            + "\nПоказ сообщений: " + (p.getBoolean("isnotif", false) ? "включён" : "выключен"));
        rebind();
        tick = () -> {
            chk.run();
            IslandView.Data d = new IslandView.Data();
            d.music = true; d.open = previewOpen; d.playing = true; d.title = "Название трека"; d.artist = "Исполнитель"; d.progress = .4f;
            d.battery = p.getBoolean("ishp", false) ? 80 : -1; d.apps = p.getInt("ismode", 0) != 0; d.toggle = () -> previewOpen = !previewOpen;
            for (String pkg : p.getString("isapps", "").split(",")) if (!pkg.isEmpty()) d.pkgs.add(pkg);
            IslandView.Data n = new IslandView.Data();
            n.note = true; n.open = true; n.noteFull = noteFullPreview; n.title = "Алекс"; n.art = ico;
            n.artist = "Привет! Го в игру вечером? Я уже в лобби, жду тебя. Если не зайдёшь, начну без тебя.";
            n.toggle = () -> noteFullPreview = !noteFullPreview;
            IslandView.Data l = new IslandView.Data(); l.open = true; l.list = new java.util.ArrayList<>();
            String[][] sm = {{"Telegram", "Дарья", "Ты где? Уже все собрались, ждём только тебя"}, {"Discord", "Игровой чат · Макс", "Заходим в катку через 5 минут, не опаздывай"}, {"monobank", "Покупка", "−249,00 ₴ · Сільпо · Баланс 4 120,50 ₴"}};
            for (String[] r : sm) { IslandView.Msg m = new IslandView.Msg(); m.app = r[0]; m.title = r[1]; m.text = r[2]; m.icon = ico; l.list.add(m); }
            prev3.removeAllViews();
            prev3.addView(IslandView.build(this, l), new FrameLayout.LayoutParams(IslandView.widthMsg(this), -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP));
            prev2.removeAllViews();
            prev2.addView(IslandView.build(this, n), new FrameLayout.LayoutParams(IslandView.widthMsg(this), -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP));
            prev.removeAllViews();
            prev.addView(IslandView.build(this, d), new FrameLayout.LayoutParams(IslandView.width(this, previewOpen), -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP));
            if (page == 5 && prev.isAttachedToWindow()) h.postDelayed(tick, 600);
        };
        h.post(tick);
        label(box, "Нажми на островок в предпросмотре, чтобы раскрыть его.", 13);
        LinearLayout main = box; box = card("Включение");
        sw("Показывать островок", "isl", false, null);
        sw("Прятать в горизонтальном режиме", "ishide", true, null);
        sw("Прятать в играх (нужна служба из «Слои»)", "ishidegames", true, null);
        button(box, "Ещё приложения, где прятать", false, () -> chooseApps("ishideapps", 40, "Прятать островок в..."));
        button(box, "1. Разрешить поверх приложений", false, () -> startActivity(new Intent(
            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        button(box, "2. Доступ к уведомлениям (для музыки)", false, () -> startActivity(new Intent(
            android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        label(box, "Что показывать", 14); options("ismode", "Музыка", "Приложения", "Оба");
        button(box, "Выбрать приложения (до 5)", false, this::chooseApps);
        box = main; box = card("Сообщения в островке");
        label(box, "Приходят даже в режиме «Не беспокоить» и в играх. Положение и вид те же, что у островка.", 13);
        sw("Показывать сообщения", "isnotif", false, null);
        sw("Только при «Не беспокоить» или в играх", "isnotifdnd", false, null);
        slider(box, "Сколько секунд", "isnotifsec", 2, 10, 5);
        slider(box, "Размер окошка сообщений, %", "nsscale", 50, 200, 100);
        slider(box, "Ширина окошка сообщений", "nsw", 150, 400, 320);
        button(box, "От каких приложений (пусто = все)", false, () -> chooseApps("isnotifapps", 40, "Приложения для сообщений"));
        box = main; box = card("Низкий заряд");
        sw("Предупреждать о низком заряде", "lowon", true, null);
        label(box, "Пороги заряда в процентах через запятую, например 20,10,2:", 14);
        EditText lvl = field(p.getString("lowlevels", "20,10,5"));
        button(box, "Сохранить пороги", false, () -> { p.edit().putString("lowlevels", lvl.getText().toString().replaceAll("[^0-9,]", "")).apply(); toast("Сохранено"); });
        button(box, "Показать пример", false, () -> { if (Island.live != null) Island.live.lowAlert(2); else toast("Сначала дай доступ к уведомлениям"); });
        box = main; box = card("Steam и игры");
        label(box, "Уведомления приложения Steam на телефоне показываются в островке с иконкой. Что именно, зависит от того, что присылает само приложение Steam.", 13);
        sw("Показывать события Steam", "stm", true, null);
        sw("Достижения", "stmach", true, null); sw("Новые предметы и обмены", "stmitem", true, null);
        sw("Друг зашёл в игру", "stmgame", true, null); sw("Синхронизация (часы, Steam Guard)", "stmsync", true, null);
        label(box, "Игры определяются по категории приложения (нужна служба из «Виджеты экрана»). Остальные добавь в «Ещё приложения, где прятать».", 13);
        box = main; box = card("Кнопки и содержимое");
        String[] ids = {"back", "prev", "play", "next", "fwd", "open"}, names = {"Назад на 10 с", "Предыдущий трек", "Пауза / пуск", "Следующий трек", "Вперёд на 10 с", "Открыть плеер"};
        java.util.List<String> on = new java.util.ArrayList<>(java.util.Arrays.asList(p.getString("isbtns", "prev,play,next").split(",")));
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            Switch w = new Switch(this); w.setText(names[i]); w.setTextColor(Color.WHITE); w.setChecked(on.contains(id)); box.addView(w, -1, dp(46));
            w.setOnCheckedChangeListener((v, c) -> {
                if (c) { if (!on.contains(id)) on.add(id); } else on.remove(id);
                StringBuilder sb = new StringBuilder();
                for (String k : ids) if (on.contains(k)) sb.append(k).append(',');
                p.edit().putString("isbtns", sb.length() == 0 ? "play" : sb.toString()).apply();
            });
        }
        slider(box, "Размер кнопок", "isbs", 16, 44, 26);
        sw("Полоса песни (можно перематывать)", "isprog", true, null);
        sw("Заряд наушников", "ishp", false, () -> {
            if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[] {android.Manifest.permission.BLUETOOTH_CONNECT}, 1);
        });
        label(box, "Обложка", 14); options("isart", "Показать", "Скрыть");
        box = main; box = card("Фон и вид");
        button(box, "Свой фон из фото", false, () -> pick(7));
        button(box, "Убрать фото", false, () -> { new File(getFilesDir(), "islandbg").delete(); IslandView.photo = null; Draw.refresh(this); });
        label(box, "Цвет фона", 14);
        choices("isbg", new String[] {"Чёрный", "Белый", "Красный", "Синий", "Свой"}, new String[] {"#000000", "#ffffff", "#8b0000", "#1f3fff", null});
        label(box, "Цвет текста и кнопок", 14);
        choices("istx", new String[] {"Белый", "Чёрный", "Красный", "Зелёный", "Свой"}, new String[] {"#ffffff", "#000000", "#ff2030", "#33ff88", null});
        label(box, "Рамка", 14);
        choices("isbd", new String[] {"Тонкая", "Нет", "Белая", "Красная", "Свой"}, new String[] {"#55ffffff", "#00000000", "#ffffff", "#ff2030", null});
        slider(box, "Размер, %", "isscale", 70, 150, 100);
        slider(box, "Ширина", "isw", 100, 260, 180);
        slider(box, "Скругление", "isr", 6, 30, 26);
        slider(box, "Прозрачность, %", "isa", 20, 100, 100);
        box = main; box = card("Положение");
        label(box, "Сверху или снизу", 14); options("ispos", "Сверху", "Снизу");
        slider(box, "Отступ", "isy", 0, 600, 4);
        slider(box, "Сдвиг влево / вправо", "isx", -400, 400, 0);
        label(box, "Горизонтальный экран: выключи «Прятать в горизонтальном режиме», нажми «Режим макета», поверни телефон и двигай островок. На панели кнопка «Сообщение» переключает между островком и окошком сообщений: у каждого свои положение и размер, отдельно для вертикального и горизонтального экрана.", 13);
        button(box, "Режим макета: двигать островок", true, () -> {
            if (Island.live == null) { toast("Сначала дай доступ к уведомлениям"); return; }
            if (!android.provider.Settings.canDrawOverlays(this)) { toast("Разреши «Поверх других приложений»"); permissions(); return; }
            Island.live.startEdit();
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        button(box, "Показать список сообщений на экране", false, () -> {
            if (Island.live != null) Island.live.demoList(); else toast("Сначала дай доступ к уведомлениям");
        });
        button(box, "Показать сообщение в игре (поверни телефон)", false, () -> {
            if (Island.live != null) Island.live.demoNote(); else toast("Сначала дай доступ к уведомлениям");
        });
        button(box, "Показать пример на экране", false, () -> { if (Island.live != null) Island.live.demo(); else toast("Сначала дай доступ к уведомлениям"); });
        box = main;
    }
    void settings() {
        screen(2, "Настройки");
        SharedPreferences p = Draw.prefs(this);
        LinearLayout main = box; box = card("Текст и цвет анимаций");
        EditText a = field(p.getString("text", "balance")), b = field(p.getString("color", "#2f7bff"));
        button(box, "Палитра для цвета анимаций", false, () -> pickColor(Color.parseColor("#2f7bff"), hx -> b.setText(hx)));
        button(box, "Сохранить", true, () -> {
            p.edit().putString("text", a.getText().toString()).putString("color", b.getText().toString().trim()).apply();
            Draw.refresh(this); home();
        });
        box = main; box = card("Звук і мікрофон");
        label(box, "Анімації зупиняються, щоб не навантажувати процесор і не заважати звуку та мікрофону.", 13);
        sw("Пауза під час дзвінків і Discord", "pausecall", true, null);
        sw("Пауза при перегріві телефону", "pausehot", false, null);
        sw("Пауза, коли грає відео або музика", "pausemusic", false, null);
        box = main; box = card("Экономия батареи");
        label(box, "При включённой системной экономии или низком заряде без зарядки приложение выключает снег, погоду, анимации в слоях и отпечатке, а живые обои замедляет.", 13);
        sw("Включить экономию", "saver", true, null);
        slider(box, "Порог заряда, %", "savlvl", 5, 50, 20);
        label(box, "При экономии погода и снег:", 14); options("savemode", "Облегчить", "Выключить");
        box = main; box = card("Расход ресурсов");
        TextView info = label(box, "", 14);
        Runnable upd = () -> {
            int pss = getSystemService(android.app.ActivityManager.class).getProcessMemoryInfo(new int[] {android.os.Process.myPid()})[0].getTotalPss() / 1024;
            info.setText("Память приложения: " + pss + " МБ\nОстровок: " + (Island.live != null ? "работает" : "выкл") + "\nСлои и снег: " + (Layers.live != null ? "работают" : "выкл")
                + "\nОтпечаток: " + (p.getBoolean("fpen", false) ? "работает" : "выкл"));
        };
        upd.run();
        button(box, "Обновить", false, upd);
        button(box, "Расход батареи в системе", false, () -> startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
        box = main;
    }
    String extOf(Uri u) {
        try (android.database.Cursor q = getContentResolver().query(u, new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst()) { String n = q.getString(0).toLowerCase(); if (n.endsWith(".js")) return ".js"; if (n.endsWith(".lua")) return ".lua"; }
        } catch (Exception ignored) { }
        return ".py";
    }
    void pick(int code) { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType(code == 5 ? "video/*" : code == 2 || code == 4 || code == 6 || code == 7 || code >= 10 ? "image/*" : "*/*"), code); }
    // ===== Steam =====
    // вход идёт на самом сайте Steam: после входа страница профиля открывается сама, и по её адресу определяется аккаунт
    boolean steamUrl(String url) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^https?://steamcommunity\\.com/(?:profiles/(\\d{17})|id/([^/?#]+))").matcher(url);
        if (url.contains("/login") || url.contains("/openid") || !m.find()) return false;
        String id = m.group(1) != null ? m.group(1) : m.group(2);
        String ck = android.webkit.CookieManager.getInstance().getCookie("https://steamcommunity.com");
        Draw.prefs(this).edit().putString("stid", id).putString("stcookie", ck == null ? "" : ck).apply();
        Steam.cookie = ck; Steam.me = null; Steam.error = null;
        h.post(this::steamTab); return true;
    }
    void steamLogin() {
        android.webkit.WebView wv = new android.webkit.WebView(this); wv.getSettings().setJavaScriptEnabled(true); wv.getSettings().setDomStorageEnabled(true);
        wv.getSettings().setUserAgentString("Mozilla/5.0 (Linux; Android 14; moto g54 5G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
        android.webkit.CookieManager.getInstance().setAcceptCookie(true); android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);
        wv.setWebViewClient(new android.webkit.WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(android.webkit.WebView v, android.webkit.WebResourceRequest r) { return steamUrl(r.getUrl().toString()); }
            @Override public void onPageStarted(android.webkit.WebView v, String u, Bitmap f) { steamUrl(u); }
            @Override public void onPageFinished(android.webkit.WebView v, String u) {
                String t = String.valueOf(v.getTitle());
                if (t.contains("Denied")) toast("Steam не пускает вход внутри приложения. Подключись по ссылке на профиль");
            }
        });
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setBackgroundColor(0xFF0D0714);
        l.addView(wv, new LinearLayout.LayoutParams(-1, 0, 1));
        Button cancel = new Button(this); cancel.setText("Отмена"); cancel.setOnClickListener(v -> steamTab()); l.addView(cancel, -1, -2);
        page = 15; setContentView(l); wv.loadUrl("https://steamcommunity.com/login/home/?goto=%2Fmy%2Fprofile");
    }
    void connectSteam(String s) {
        s = s.trim(); String id = s;
        java.util.regex.Matcher a = java.util.regex.Pattern.compile("/profiles/(\\d{17})").matcher(s), b = java.util.regex.Pattern.compile("/id/([^/?#\\s]+)").matcher(s);
        if (a.find()) id = a.group(1); else if (b.find()) id = b.group(1);
        if (id.isEmpty()) { toast("Вставь ссылку на профиль или SteamID"); return; }
        Draw.prefs(this).edit().putString("stid", id).remove("stcookie").apply(); Steam.cookie = null; Steam.me = null; Steam.error = null; steamTab();
    }
    void loadSteam(String id) {
        if (Steam.loading) return;
        Steam.loading = true; Steam.error = null;
        work.execute(() -> {
            try { Steam.load(id); } catch (Throwable e) { Steam.error = "Не вышло: " + e.getMessage() + ". Профиль и данные об играх должны быть публичными."; }
            Steam.loading = false; h.post(() -> { if (page == 15) steamTab(); });
        });
    }
    void steamMake(String type, Steam.Game g, String stat) {
        toast("Делаю виджет...");
        work.execute(() -> {
            try {
                int[] ach = g == null || !type.equals("game") ? null : Steam.achievements(Steam.me.id64, g.id);
                File f = Steam.widget(this, Steam.me, type, g, ach, stat, null);
                h.post(() -> { Draw.refresh(this); open(f.getName()); });
            } catch (Throwable e) { h.post(() -> toast("Не вышло: " + e.getMessage())); }
        });
    }
    void steamRefresh() {
        toast("Обновляю...");
        work.execute(() -> {
            try {
                Steam.load(Draw.prefs(this).getString("stid", "")); Steam.refreshAll(this);
                h.post(() -> { Draw.refresh(this); toast("Обновлено"); if (page == 15) steamTab(); });
            } catch (Throwable e) { h.post(() -> toast("Не вышло: " + e.getMessage())); }
        });
    }
    String steamDiag() {
        Steam.Profile q = Steam.me; Integer gc = q.counts.get("Игры");
        return "Уровень: " + (q.level >= 0 ? q.level : "не загрузился") + "\nСтатус: " + (q.status.isEmpty() ? (q.state.isEmpty() ? "не загрузился" : q.state) : q.status)
            + "\nИгры: " + (gc != null ? gc : "не загрузились") + " · часы: " + (Steam.games.isEmpty() ? "нет" : "есть для " + Steam.games.size())
            + "\nРамка аватара: " + (q.frame != null ? "есть" : "нет") + " · фон профиля: " + (q.bg != null ? "есть" : "нет") + " · значки: " + q.badges.size() + " · витрина: " + q.showcase.size()
            + (q.diag.length() > 0 ? "\n" + q.diag : "");
    }
    void steamTab() {
        screen(15, "Steam");
        SharedPreferences p = Draw.prefs(this); String id = p.getString("stid", "");
        if (Steam.cookie == null) Steam.cookie = p.getString("stcookie", null);
        Steam.apiKey = p.getString("stkey", "");
        ImageView pv = new ImageView(this); pv.setBackground(shape(0xFF0A0612, 0xFF3A2757)); pv.setScaleType(ImageView.ScaleType.FIT_CENTER); box.addView(pv, -1, dp(250));
        label(box, "Пример с твоими настройками рамки и фона. Нажми на картинку, чтобы переключить: профиль, игры, уровень, игра, часы.", 13);
        int[] gm = {0}; pv.setOnClickListener(v -> gm[0] = (gm[0] + 1) % 5);
        tick = () -> work.execute(() -> {
            try {
                Bitmap bm = SteamWidget.sample(this, SystemClock.elapsedRealtime() / 1000.0, gm[0], gm[0] == 0 || gm[0] == 3 ? 720 : 460, gm[0] == 0 ? 440 : gm[0] == 3 ? 420 : 460);
                h.post(() -> { if (page == 15 && pv.isAttachedToWindow()) { pv.setImageBitmap(bm); h.postDelayed(tick, 50); } });
            } catch (Throwable ignored) { }
        });
        h.post(tick);
        LinearLayout main = box; box = card("Аккаунт");
        label(box, id.isEmpty() ? "Не подключён" : Steam.me != null ? Steam.me.name + (Steam.me.status.isEmpty() ? "" : " · " + Steam.me.status) : Steam.error != null ? Steam.error : "Загружаю профиль...", 15);
        button(box, "Войти через сайт Steam", true, this::steamLogin);
        EditText link = field(""); link.setHint("Ссылка на профиль или SteamID");
        button(box, "Подключить по ссылке", false, () -> connectSteam(link.getText().toString()));
        EditText key = field(p.getString("stkey", "")); key.setHint("API-ключ Steam (необязательно)");
        button(box, "Сохранить ключ и обновить", false, () -> { p.edit().putString("stkey", key.getText().toString().trim()).apply(); Steam.me = null; Steam.error = null; steamTab(); });
        label(box, "Ключ берётся на steamcommunity.com/dev/apikey. С ним список игр и часы приходят надёжнее.", 13);
        if (!id.isEmpty()) button(box, "Выйти", false, () -> {
            p.edit().remove("stid").remove("stcookie").apply(); Steam.me = null; Steam.cookie = null; Steam.games.clear(); Steam.error = null;
            android.webkit.CookieManager.getInstance().removeAllCookies(null); steamTab();
        });
        label(box, "Вход идёт на сайте Steam, пароль приложение не видит. После входа сохраняются только номер аккаунта и сессия на этом телефоне.", 13);
        if (!id.isEmpty() && Steam.me == null && Steam.error == null) loadSteam(id);
        if (Steam.me != null) {
            box = main; box = card("Что загрузилось");
            label(box, steamDiag(), 13);
            button(box, "Обновить данные", false, this::steamRefresh);
            box = main; box = card("Вид виджетов");
            section("Фон"); iconOptions("stbg", new int[] {13, 14, 15, 16}, new String[] {"Профиль", "Игра", "Аврора", "Цвет"}, null);
            section("Рамка"); iconOptions("stframe", new int[] {7, 8, 9, 10}, new String[] {"Неон", "Золото", "Стекло", "Нет"}, null);
            sw("Рамка аватара из Steam", "stavframe", true, null);
            section("Витрина"); iconOptions("stshow", new int[] {11, 12}, new String[] {"Вся целиком", "Заполнить"}, null);
            sw("Анимация на экране (картинка менее чёткая)", "stanim", false, null);
            label(box, "Цвет", 14);
            choices("stcol", new String[] {"Фиолетовый", "Синий", "Зелёный", "Красный", "Свой"}, new String[] {"#8b5cf6", "#2f7bff", "#33ff88", "#ff2030", null});
            slider(box, "Автообновление, минут", "stsync", 15, 180, 30);
            box = main; box = card("Виджеты");
            label(box, "Появляются в «Виджеты»: их можно поставить на экран, в слои или на обои. Вид и цвет меняются сразу, данные обновляются сами.", 13);
            button(box, "Полный профиль", true, () -> steamMake("full", null, null));
            LinearLayout r1 = new LinearLayout(this); box.addView(r1, -1, -2);
            button(r1, "Мини: игры", false, () -> steamMake("mini", null, "games")); button(r1, "Мини: часы", false, () -> steamMake("mini", null, "hours"));
            LinearLayout r2 = new LinearLayout(this); box.addView(r2, -1, -2);
            button(r2, "Мини: уровень", false, () -> steamMake("mini", null, "level")); button(r2, "Мини: значки", false, () -> steamMake("mini", null, "badges"));
            box = main; box = card("Игры по часам");
            java.util.List<Steam.Game> top = new java.util.ArrayList<>(Steam.games.subList(0, Math.min(20, Steam.games.size())));
            for (Steam.Game g : top) {
                LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, dp(4), 0, dp(4)); box.addView(row, -1, -2);
                ImageView im = new ImageView(this); im.setScaleType(ImageView.ScaleType.CENTER_CROP); im.setBackground(shape(0xFF150E20, 0xFF3A2757)); row.addView(im, dp(96), dp(45));
                work.execute(() -> { Bitmap b = Steam.bmp("https://cdn.cloudflare.steamstatic.com/steam/apps/" + g.id + "/capsule_184x69.jpg"); if (b != null) h.post(() -> im.setImageBitmap(b)); });
                LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setPadding(dp(10), 0, dp(6), 0); row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
                TextView nm = new TextView(this); nm.setText(g.name); nm.setTextColor(Color.WHITE); nm.setTextSize(15); nm.setSingleLine(); nm.setEllipsize(android.text.TextUtils.TruncateAt.END); col.addView(nm);
                TextView hr = new TextView(this); hr.setText(Steam.fmt(g.hours) + " ч"); hr.setTextColor(0xFFC4B5FD); hr.setTextSize(13); col.addView(hr);
                TextView add = new TextView(this); add.setText("Карточка"); add.setTextColor(Color.WHITE); add.setTextSize(12); add.setPadding(dp(10), dp(8), dp(10), dp(8)); add.setBackground(shape(0xFF8B5CF6, 0xFFC4B5FD));
                add.setOnClickListener(v -> steamMake("game", g, null)); row.addView(add);
                TextView mn = new TextView(this); mn.setText("Часы"); mn.setTextColor(Color.WHITE); mn.setTextSize(12); mn.setPadding(dp(10), dp(8), dp(10), dp(8)); mn.setBackground(shape(0xFF1F1530, 0xFF5B3F8F));
                mn.setOnClickListener(v -> steamMake("mini", g, "gamehours")); LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, -2); ml.setMargins(dp(6), 0, 0, 0); row.addView(mn, ml);
            }
            if (top.isEmpty()) label(box, "Список игр пуст: открой в Steam «Данные об играх» или вставь API-ключ выше.", 13);
        } else if (Steam.error != null && !id.isEmpty()) {
            button(box, "Попробовать снова", false, () -> { Steam.error = null; Steam.me = null; steamTab(); });
        }
        box = main;
    }
    LinearLayout rootView;
    // скрипт проверяется до добавления, чтобы битый файл не ломал список виджетов
    void checkAndAdd(File f) {
        toast("Проверяю файл...");
        work.execute(() -> {
            String err;
            try { err = Scripts.check(f.getPath()); } catch (Throwable e) { err = "Не удалось проверить файл: " + e; }
            final String er = err == null ? "" : err;
            h.post(() -> {
                if (!er.isEmpty()) { f.delete(); new AlertDialog.Builder(this).setTitle("Файл не подошёл").setMessage(er).setPositiveButton("OK", null).show(); }
                else toast("Добавлено");
                Draw.refresh(this); home();
            });
        });
    }
    @Override protected void onActivityResult(int code, int res, Intent d) {
        if (res != RESULT_OK || d == null) return;
        Uri u = d.getData();
        try (BufferedInputStream in = new BufferedInputStream(getContentResolver().openInputStream(u))) {
            in.mark(4);
            boolean gif = in.read() == 'G' && in.read() == 'I' && in.read() == 'F';
            in.reset();
            File f = code > 1 ? new File(getFilesDir(), code >= 10 ? "collage" + (code - 10) : code == 2 ? "photo" : code == 3 ? "font.ttf" : code == 5 ? "wallpaper.mp4" : code == 6 ? "symphoto" : code == 7 ? "islandbg" : "clockphoto")
                : new File(Draw.dir(this), "import" + System.currentTimeMillis() + (gif ? ".gif" : extOf(u)));
            Files.copy(in, f.toPath(), StandardCopyOption.REPLACE_EXISTING);
            if (code == 1 && !gif) { checkAndAdd(f); return; }
            toast("Добавлено");
        } catch (Exception e) { toast(e.toString()); }
        Draw.refresh(this); if (code == 5) wallpapers(); else if (code == 6) symbols(); else if (code == 7) island(); else if (code > 2) clock(); else home();
    }
    @Override public void onBackPressed() { if (page != 0) home(); else super.onBackPressed(); }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); work.shutdownNow(); super.onDestroy(); }
}
