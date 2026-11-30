package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
public class Main extends Activity {
    int id, page; LinearLayout box; Handler h = new Handler(Looper.getMainLooper()); Runnable tick;
    @Override public void onCreate(Bundle s) {
        super.onCreate(s);
        id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        getWindow().setStatusBarColor(Color.BLACK); getWindow().setNavigationBarColor(Color.BLACK);
        try {
            for (String n : getAssets().list("widgets")) {
                File f = new File(Draw.dir(this), n);
                if (n.endsWith(".py") && !f.exists()) try (InputStream in = getAssets().open("widgets/" + n)) { Files.copy(in, f.toPath()); }
            }
        } catch (Exception e) { toast(e.toString()); }
        Draw.refresh(this);
        home();
    }
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }
    GradientDrawable shape(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(22)); g.setStroke(dp(1), stroke); return g;
    }
    void screen(int p, String title) {
        page = p; h.removeCallbacksAndMessages(null);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16), dp(20), dp(16), dp(24));
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(Color.BLACK); sv.addView(box); setContentView(sv);
        LinearLayout top = row(box);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this); logo.setImageResource(p == 0 ? R.drawable.icon : android.R.drawable.ic_media_previous);
        if (p != 0) logo.setOnClickListener(v -> home());
        top.addView(logo, dp(48), dp(48));
        TextView t = label(top, title, 22); t.setPadding(dp(12), 0, 0, 0);
    }
    LinearLayout row(LinearLayout to) { LinearLayout r = new LinearLayout(this); to.addView(r, -1, -2); return r; }
    TextView label(LinearLayout to, String s, int size) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE); t.setPadding(0, dp(10), 0, dp(6)); to.addView(t); return t;
    }
    TextView button(LinearLayout to, String s, boolean main, Runnable r) {
        TextView b = new TextView(this); b.setText(s); b.setTextSize(16); b.setGravity(Gravity.CENTER);
        b.setTextColor(main ? Color.BLACK : Color.WHITE);
        b.setBackground(shape(main ? 0xFFEDEDF2 : 0xFF141416, 0x66FFFFFF));
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = to.getOrientation() == 0 ? new LinearLayout.LayoutParams(0, dp(52), 1) : new LinearLayout.LayoutParams(-1, dp(52));
        lp.setMargins(dp(4), dp(5), dp(4), dp(5)); to.addView(b, lp); return b;
    }
    EditText field(String text) {
        EditText e = new EditText(this); e.setText(text); e.setTextColor(Color.WHITE); e.setBackground(shape(0xFF101012, 0x44FFFFFF));
        e.setPadding(dp(14), dp(12), dp(14), dp(12)); box.addView(e, -1, -2); return e;
    }
    void home() {
        screen(0, id != 0 ? "Выбери виджет" : "Мои виджеты");
        LinearLayout tabs = row(box);
        button(tabs, "Виджеты", true, this::home);
        button(tabs, "Отпечаток", false, this::finger);
        String[] names = names();
        int w = (getResources().getDisplayMetrics().widthPixels - dp(32)) / 2;
        LinearLayout r = null;
        ImageView[] cards = new ImageView[names.length];
        for (int i = 0; i < names.length; i++) {
            if (i % 2 == 0) r = row(box);
            String n = names[i];
            ImageView c = cards[i] = new ImageView(this);
            c.setBackground(shape(0xFF0C0C0E, 0x88FFFFFF)); c.setPadding(dp(6), dp(6), dp(6), dp(6));
            c.setContentDescription(n); c.setOnClickListener(v -> open(n));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w - dp(10), w - dp(10));
            lp.setMargins(dp(5), dp(5), dp(5), dp(5)); r.addView(c, lp);
        }
        // миниатюры рисуются по одной, чтобы экран не зависал
        int[] i = {0};
        tick = () -> {
            if (i[0] >= names.length) return;
            cards[i[0]].setImageBitmap(Draw.frame(this, names[i[0]], 4.0)); i[0]++; h.postDelayed(tick, 30);
        };
        h.postDelayed(tick, 50);
        label(box, "Добавить своё", 16);
        LinearLayout a = row(box), b = row(box);
        button(a, "+ Новый код", false, () -> {
            File f = new File(Draw.dir(this), "my" + System.currentTimeMillis() + ".py");
            write(f, "def draw(c, t, o):\n    c.circle(200, 200, 60 + 40 * c.sin(t * 2), o['color'])\n");
            open(f.getName());
        });
        button(a, "Импорт .py / GIF", false, () -> pick(1));
        button(b, "Моё фото", false, () -> pick(2));
        button(b, "Настройки", false, this::settings);
    }
    String[] names() {
        String[] n = Draw.dir(this).list((d, s) -> s.endsWith(".py") || s.endsWith(".gif"));
        Arrays.sort(n); return n;
    }
    void finger() {
        screen(3, "Отпечаток");
        SharedPreferences p = Draw.prefs(this);
        label(box, "Анимация появляется после разблокировки. Включи службу WidgetLab в специальных возможностях.", 14);
        button(box, "Открыть спец. возможности", true, () -> startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        String cur = p.getString("fp", "ring.py");
        LinearLayout r = null;
        String[] all = names();
        for (int i = 0; i < all.length; i++) {
            if (i % 3 == 0) r = row(box);
            String n = all[i];
            ImageView c = new ImageView(this);
            c.setBackground(shape(0xFF0C0C0E, n.equals(cur) ? 0xFFFF2030 : 0x55FFFFFF));
            c.setImageBitmap(Draw.frame(this, n, 4.0, 200, 200, true));
            c.setOnClickListener(v -> { p.edit().putString("fp", n).apply(); finger(); });
            r.addView(c, dp(104), dp(104));
        }
        button(box, "Импорт GIF или .py", false, () -> pick(1));
        label(box, "Где показывать", 16);
        LinearLayout pos = row(box);
        String[] pn = {"У кнопки", "Центр", "Крупно"};
        for (int i = 0; i < 3; i++) {
            int k = i;
            button(pos, pn[i], p.getInt("fppos", 0) == i, () -> { p.edit().putInt("fppos", k).apply(); finger(); });
        }
        Switch sw = new Switch(this); sw.setText("Показывать и при включении экрана"); sw.setTextColor(Color.WHITE);
        sw.setChecked(p.getBoolean("fpon", false)); box.addView(sw, -1, dp(60));
        sw.setOnCheckedChangeListener((v, on) -> p.edit().putBoolean("fpon", on).apply());
        button(box, "Проверить", true, () -> { if (Fp.live != null) Fp.live.show(); else toast("Сначала включи службу"); });
    }
    void write(File f, String s) { try { Files.write(f.toPath(), s.getBytes("UTF-8")); } catch (Exception e) { toast(e.toString()); } }
    void open(String n) {
        screen(1, "Виджет");
        File f = new File(Draw.dir(this), n);
        ImageView img = new ImageView(this); box.addView(img, -1, getResources().getDisplayMetrics().widthPixels - dp(32));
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
        label(box, "Фон", 16);
        choices("bk" + n, new String[] {"Прозрачный", "Стекло", "Чёрный", "Белый", "Свой"},
            new String[] {"#00000000", "#66000000", "#05070b", "#ffffff", null});
        label(box, "Цвет анимации", 16);
        choices("tint" + n, new String[] {"Как в коде", "Красный", "Синий", "Белый", "Свой"},
            new String[] {"", "#ff2030", "#2f7bff", "#ffffff", null});
        label(box, "Размер на виджете", 16);
        LinearLayout fits = row(box);
        String[] fn = {"Вписать", "Заполнить"};
        for (int i = 0; i < 2; i++) {
            int k = i;
            button(fits, fn[i], false, () -> { Draw.prefs(this).edit().putInt("fit" + n, k).apply(); Draw.refresh(this); toast(fn[k]); });
        }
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
        if (n.endsWith(".gif")) codeBtn.setVisibility(View.GONE);
        String text = "";
        try { text = new String(Files.readAllBytes(f.toPath()), "UTF-8"); } catch (Exception e) { toast(e.toString()); }
        EditText[] ed = new EditText[1];
        button(code, "Сохранить код", true, () -> { write(f, ed[0].getText().toString()); Draw.refresh(this); });
        LinearLayout outer = box; box = code; ed[0] = field(text); box = outer;
        ed[0].setTypeface(Typeface.MONOSPACE); ed[0].setTextSize(12);
        ed[0].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        button(box, "Удалить виджет", false, () -> new AlertDialog.Builder(this).setMessage("Удалить этот виджет?")
            .setPositiveButton("Удалить", (d, w) -> { f.delete(); home(); }).setNegativeButton("Отмена", null).show());
        tick = () -> { img.setImageBitmap(Draw.frame(this, n, SystemClock.elapsedRealtime() / 1000.0)); h.postDelayed(tick, 120); };
        tick.run();
    }
    void choices(String key, String[] names, String[] values) {
        HorizontalScrollView sc = new HorizontalScrollView(this); box.addView(sc, -1, -2);
        LinearLayout r = new LinearLayout(this); sc.addView(r);
        for (int i = 0; i < names.length; i++) {
            String val = values[i];
            TextView b = button(r, names[i], false, () -> {
                if (val != null) { save(key, val); return; }
                EditText e = new EditText(this); e.setHint("#00ff88");
                new AlertDialog.Builder(this).setTitle("Цвет").setView(e).setPositiveButton("OK", (d, w) -> {
                    String s = e.getText().toString().trim();
                    try { Color.parseColor(s); save(key, s); } catch (Exception x) { toast("Нужен формат #rrggbb"); }
                }).show();
            });
            b.setLayoutParams(new LinearLayout.LayoutParams(dp(120), dp(48)));
        }
    }
    void save(String key, String value) { Draw.prefs(this).edit().putString(key, value).apply(); Draw.refresh(this); }
    void settings() {
        screen(2, "Настройки");
        Switch bg = new Switch(this); bg.setText("Фоновый режим (плавнее и живые часы, но есть уведомление)");
        bg.setTextColor(Color.WHITE); bg.setChecked(Draw.prefs(this).getBoolean("bg", false)); box.addView(bg, -1, dp(72));
        label(box, "Текст в анимации", 16); EditText a = field(Draw.prefs(this).getString("text", "balance"));
        label(box, "Цвет (#rrggbb)", 16); EditText b = field(Draw.prefs(this).getString("color", "#2f7bff"));
        label(box, "Кадров в секунду в фоновом режиме (1–15)", 16); EditText c = field("" + Draw.prefs(this).getInt("fps", 8));
        button(box, "Сохранить", true, () -> {
            int fps = 8;
            try { fps = Math.max(1, Math.min(15, Integer.parseInt(c.getText().toString().trim()))); } catch (Exception ignored) { }
            Draw.prefs(this).edit().putBoolean("bg", bg.isChecked()).putString("text", a.getText().toString())
                .putString("color", b.getText().toString().trim()).putInt("fps", fps).apply();
            Draw.refresh(this); home();
        });
    }
    void pick(int code) { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType(code == 2 ? "image/*" : "*/*"), code); }
    @Override protected void onActivityResult(int code, int res, Intent d) {
        if (res != RESULT_OK || d == null) return;
        Uri u = d.getData();
        try (BufferedInputStream in = new BufferedInputStream(getContentResolver().openInputStream(u))) {
            in.mark(4);
            boolean gif = in.read() == 'G' && in.read() == 'I' && in.read() == 'F';
            in.reset();
            File f = code == 2 ? new File(getFilesDir(), "photo")
                : new File(Draw.dir(this), "import" + System.currentTimeMillis() + (gif ? ".gif" : ".py"));
            Files.copy(in, f.toPath(), StandardCopyOption.REPLACE_EXISTING); toast("Добавлено");
        } catch (Exception e) { toast(e.toString()); }
        Draw.refresh(this); home();
    }
    @Override public void onBackPressed() { if (page != 0) home(); else super.onBackPressed(); }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy(); }
}
