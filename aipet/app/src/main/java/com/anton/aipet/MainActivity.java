package com.anton.aipet;
import android.app.*;
import android.app.WallpaperManager;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.io.*;
public class MainActivity extends Activity {
  LinearLayout box; int api;
  final String[] names = {"OpenRouter","OpenAI","Gemini","DeepSeek","Groq","Свой"};
  final String[] urls = {"https://openrouter.ai/api/v1","https://api.openai.com/v1","https://generativelanguage.googleapis.com/v1beta/openai","https://api.deepseek.com","https://api.groq.com/openai/v1",""};
  final EditText[] f = new EditText[3];
  Button button(String text, Runnable r){
    Button b = Glass.style(new Button(this), 0x33FFFFFF); b.setText(text); b.setOnClickListener(v -> r.run()); box.addView(b); return b;
  }
  void show(int i){
    api = i; SharedPreferences s = Face.prefs(this);
    f[0].setText(s.getString("url"+i, urls[i])); f[1].setText(s.getString("key"+i, ""));
    f[2].setText(s.getString("model"+i, i == 3 ? "deepseek-flash" : ""));
  }
  String text(int i){ return f[i].getText().toString().trim(); }
  public void onCreate(Bundle b){
    super.onCreate(b);
    box = new LinearLayout(this); box.setOrientation(1); box.setPadding(50,100,50,60);
    Button pick = button("", () -> {});
    String[] hints = {"Адрес API","API ключ","Модель"};
    for (int i = 0; i < 3; i++) { f[i] = Glass.style(new EditText(this), 0x22FFFFFF); f[i].setHint(hints[i]); f[i].setSingleLine(); box.addView(f[i]); }
    f[1].setInputType(129);
    show(Face.prefs(this).getInt("api", 0)); pick.setText("Сервис: " + names[api]);
    pick.setOnClickListener(v -> new AlertDialog.Builder(this).setItems(names, (d,i) -> { show(i); pick.setText("Сервис: " + names[i]); }).show());
    button("Сохранить", () -> {
      Face.prefs(this).edit().putInt("api", api)
        .putString("url"+api, text(0)).putString("key"+api, text(1)).putString("model"+api, text(2))
        .putString("url", text(0)).putString("key", text(1)).putString("model", text(2)).apply();
      Toast.makeText(this, "Сохранено", 0).show();
    });
    button("Выбрать питомца", () -> new AlertDialog.Builder(this).setItems(new String[]{"Щенок","Кот","Рыцарь","Своя картинка"}, (d,i) -> {
      Face.prefs(this).edit().putInt("skin", i).apply();
      if (i == 3) startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1);
    }).show());
    button("Включить помощника", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    button("Живые обои", () -> startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
      .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, PetWallpaper.class))));
    ScrollView s = new ScrollView(this); s.addView(box); s.setBackground(Glass.bg(0xFF1C1B33, 0)); setContentView(s);
  }
  protected void onActivityResult(int req, int res, Intent d){
    if (res != RESULT_OK || d == null) return;
    try (InputStream in = getContentResolver().openInputStream(d.getData()); OutputStream out = openFileOutput("skin.png", 0)) {
      byte[] buf = new byte[8192]; for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    } catch (Exception e) { Toast.makeText(this, "Не открылось", 0).show(); }
  }
}
