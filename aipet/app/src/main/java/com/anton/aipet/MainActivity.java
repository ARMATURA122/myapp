package com.anton.aipet;
import android.app.*;
import android.app.WallpaperManager;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
public class MainActivity extends Activity {
  LinearLayout box;
  EditText field(String key, String hint, String def){
    EditText e = new EditText(this); e.setHint(hint); e.setSingleLine();
    e.setText(Face.prefs(this).getString(key, def)); e.setTag(key); box.addView(e); return e;
  }
  void button(String text, Runnable r){
    Button b = new Button(this); b.setText(text); b.setOnClickListener(v -> r.run()); box.addView(b);
  }
  public void onCreate(Bundle b){
    super.onCreate(b);
    box = new LinearLayout(this); box.setOrientation(1); box.setPadding(40,80,40,40);
    EditText[] f = {
      field("url", "Адрес API", "https://openrouter.ai/api/v1"),
      field("key", "API ключ", ""),
      field("model", "Название модели", ""),
      field("color", "Цвет (#RRGGBB)", "#7C4DFF"),
      field("size", "Размер (40-150)", "70")};
    f[1].setInputType(129);
    button("Сохранить", () -> {
      SharedPreferences.Editor ed = Face.prefs(this).edit();
      for (EditText e : f) ed.putString((String)e.getTag(), e.getText().toString().trim());
      ed.apply();
      Toast.makeText(this, "Сохранено", 0).show();
    });
    button("Включить помощника (спец. возможности)", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    button("Поставить живые обои", () -> startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
      .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, PetWallpaper.class))));
    ScrollView s = new ScrollView(this); s.addView(box); setContentView(s);
  }
}
