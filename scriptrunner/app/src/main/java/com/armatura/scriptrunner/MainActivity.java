package com.armatura.scriptrunner;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MainActivity extends Activity {
    static final File DIR = new File(Environment.getExternalStorageDirectory(), "PyScripts");
    Spinner spin; EditText ed; TextView logv; ScrollView sv;
    final List<String> names = new ArrayList<>();
    final Handler h = new Handler(Looper.getMainLooper());
    volatile boolean running = false;
    Python py;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    Button btn(String t, View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setOnClickListener(c);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return b;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Python.isStarted()) Python.start(new AndroidPlatform(this));
        py = Python.getInstance();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(8), dp(8), dp(8), dp(8));

        LinearLayout r1 = new LinearLayout(this);
        spin = new Spinner(this);
        spin.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2));
        r1.addView(spin);
        r1.addView(btn("+ Новый", v -> newScript()));
        root.addView(r1);

        ed = new EditText(this);
        ed.setTypeface(Typeface.MONOSPACE);
        ed.setTextSize(13);
        ed.setGravity(Gravity.TOP);
        ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ed.setHorizontallyScrolling(false);
        root.addView(ed, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout r2 = new LinearLayout(this);
        r2.addView(btn("Сохранить", v -> save()));
        r2.addView(btn("▶ Запуск", v -> runScript()));
        r2.addView(btn("■ Стоп", v -> stop()));
        root.addView(r2);

        LinearLayout r3 = new LinearLayout(this);
        r3.addView(btn("Доступность", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        r3.addView(btn("Доступ к файлам", v -> startActivity(new Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:" + getPackageName())))));
        root.addView(r3);

        logv = new TextView(this);
        logv.setTypeface(Typeface.MONOSPACE);
        logv.setTextSize(12);
        sv = new ScrollView(this);
        sv.addView(logv);
        root.addView(sv, new LinearLayout.LayoutParams(-1, dp(140)));
        setContentView(root);

        spin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int i, long id) { load(); }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        h.post(poll);
    }

    @Override protected void onResume() { super.onResume(); refresh(null); }

    final Runnable poll = new Runnable() {
        @Override public void run() {
            try {
                String s = py.getModule("runner").callAttr("read_log").toString();
                if (!s.isEmpty()) log(s);
            } catch (Exception e) { }
            h.postDelayed(this, 300);
        }
    };

    void log(String s) {
        logv.append(s);
        CharSequence t = logv.getText();
        if (t.length() > 8000) logv.setText(t.subSequence(t.length() - 6000, t.length()));
        sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
    }

    String cur() {
        Object o = spin.getSelectedItem();
        return o == null ? null : o.toString();
    }

    void refresh(String select) {
        String keep = select != null ? select : cur();
        names.clear();
        if (Environment.isExternalStorageManager()) {
            DIR.mkdirs();
            File[] fs = DIR.listFiles((d, n) -> n.endsWith(".py"));
            if (fs == null || fs.length == 0) { copyExamples(); fs = DIR.listFiles((d, n) -> n.endsWith(".py")); }
            if (fs != null) { Arrays.sort(fs); for (File f : fs) names.add(f.getName()); }
        } else {
            log("Нажми «Доступ к файлам» и разреши.\n");
        }
        spin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        if (keep != null && names.contains(keep)) spin.setSelection(names.indexOf(keep));
    }

    void copyExamples() {
        try {
            for (String n : getAssets().list("examples")) {
                try (InputStream in = getAssets().open("examples/" + n);
                     FileOutputStream out = new FileOutputStream(new File(DIR, n))) {
                    byte[] buf = new byte[4096]; int r;
                    while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
                }
            }
        } catch (Exception e) { log("Ошибка примеров: " + e + "\n"); }
    }

    void load() {
        String n = cur();
        if (n == null) return;
        try { ed.setText(new String(Files.readAllBytes(new File(DIR, n).toPath()), StandardCharsets.UTF_8)); }
        catch (Exception e) { log("Не прочитать: " + e + "\n"); }
    }

    void save() {
        String n = cur();
        if (n == null) return;
        try {
            Files.write(new File(DIR, n).toPath(), ed.getText().toString().getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        } catch (Exception e) { log("Не сохранить: " + e + "\n"); }
    }

    void newScript() {
        if (!Environment.isExternalStorageManager()) { refresh(null); return; }
        int i = 1; File f;
        do { f = new File(DIR, "script_" + (i++) + ".py"); } while (f.exists());
        try {
            Files.write(f.toPath(), "from phone import *\n\n# tap(500, 1000)\n# sleep(1)\n".getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { log(e + "\n"); }
        refresh(f.getName());
    }

    void runScript() {
        String n = cur();
        if (n == null || running) return;
        if (!Phone.ready()) log("Включи службу ScriptRunner в «Доступность» — без неё нажатия не работают.\n");
        save();
        final String path = new File(DIR, n).getAbsolutePath();
        running = true;
        PhoneService s = PhoneService.inst;
        if (s != null) s.showStop(this::stop);
        new Thread(() -> {
            try { py.getModule("runner").callAttr("run", path); }
            catch (Exception e) { }
            finally {
                running = false;
                PhoneService x = PhoneService.inst;
                if (x != null) x.hideStop();
            }
        }).start();
    }

    void stop() {
        try { py.getModule("phone").callAttr("request_stop"); } catch (Exception e) { }
    }
}
