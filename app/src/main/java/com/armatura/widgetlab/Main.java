package com.armatura.widgetlab;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
public class Main extends Activity {
    int id; LinearLayout box; Handler h = new Handler(Looper.getMainLooper()); Runnable tick;
    @Override public void onCreate(Bundle s) {
        super.onCreate(s);
        id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        try {
            for (String n : getAssets().list("widgets")) {
                File f = new File(Draw.dir(this), n);
                if (!f.exists()) try (InputStream in = getAssets().open("widgets/" + n)) { Files.copy(in, f.toPath()); }
            }
        } catch (Exception e) { toast(e.toString()); }
        Anim.start(this);
        home();
    }
    void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }
    void screen() {
        h.removeCallbacksAndMessages(null);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(32, 64, 32, 32);
        ScrollView sv = new ScrollView(this); sv.addView(box); setContentView(sv);
    }
    void button(String t, Runnable r) { Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setOnClickListener(v -> r.run()); box.addView(b); }
    EditText field(String text) { EditText e = new EditText(this); e.setText(text); box.addView(e); return e; }
    void home() {
        screen();
        TextView t = new TextView(this); t.setTextSize(24);
        t.setText(id != 0 ? "Выбери виджет для экрана" : "Мастерская виджетов"); box.addView(t);
        for (String n : Draw.dir(this).list()) button(n, () -> open(n));
        button("+ Новый виджет", () -> {
            File f = new File(Draw.dir(this), "my" + System.currentTimeMillis() % 100000 + ".py");
            write(f, "def draw(c, t, o):\n    c.circle(200, 200, 60 + 40 * c.sin(t * 2), o['color'])\n    c.text(200, 360, o['text'])\n");
            open(f.getName());
        });
        button("Импортировать .py", () -> pick(1));
        button("Выбрать фото", () -> pick(2));
        button("Настройки", this::settings);
    }
    void write(File f, String s) { try { Files.write(f.toPath(), s.getBytes("UTF-8")); } catch (Exception e) { toast(e.toString()); } }
    void open(String n) {
        screen();
        File f = new File(Draw.dir(this), n);
        ImageView img = new ImageView(this); box.addView(img, -1, 600);
        if (id != 0) button("Поставить на экран", () -> {
            Draw.prefs(this).edit().putString("w" + id, n).apply();
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
            finish();
        });
        String code = "";
        try { code = new String(Files.readAllBytes(f.toPath()), "UTF-8"); } catch (Exception e) { toast(e.toString()); }
        EditText[] e = new EditText[1];
        button("Сохранить и показать", () -> write(f, e[0].getText().toString()));
        button("Удалить", () -> new AlertDialog.Builder(this).setMessage("Удалить " + n + "?")
            .setPositiveButton("Удалить", (d, w) -> { f.delete(); home(); }).setNegativeButton("Отмена", null).show());
        button("Назад", this::home);
        e[0] = field(code); e[0].setTypeface(android.graphics.Typeface.MONOSPACE); e[0].setTextSize(12);
        e[0].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        tick = () -> { img.setImageBitmap(Draw.frame(this, n, SystemClock.elapsedRealtime() / 1000.0)); h.postDelayed(tick, 150); };
        tick.run();
    }
    void settings() {
        screen();
        button("Текст и цвет (#rrggbb), кадры в секунду (1-15)", () -> {});
        EditText a = field(Draw.prefs(this).getString("text", "balance")), b = field(Draw.prefs(this).getString("color", "#2f7bff")),
            c = field("" + Draw.prefs(this).getInt("fps", 8));
        button("Сохранить", () -> {
            int fps = 8;
            try { fps = Math.max(1, Math.min(15, Integer.parseInt(c.getText().toString().trim()))); } catch (Exception ignored) { }
            Draw.prefs(this).edit().putString("text", a.getText().toString()).putString("color", b.getText().toString().trim()).putInt("fps", fps).apply();
            home();
        });
    }
    void pick(int code) {
        startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType(code == 2 ? "image/*" : "*/*"), code);
    }
    @Override protected void onActivityResult(int code, int res, Intent d) {
        if (res != RESULT_OK || d == null) return;
        Uri u = d.getData();
        File f = code == 2 ? new File(getFilesDir(), "photo") : new File(Draw.dir(this), "import" + System.currentTimeMillis() % 100000 + ".py");
        try (InputStream in = getContentResolver().openInputStream(u)) {
            Files.copy(in, f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            toast("Добавлено");
        } catch (Exception e) { toast(e.toString()); }
        home();
    }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy(); }
}
