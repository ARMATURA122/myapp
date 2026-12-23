package com.anton.aipet;
import android.app.Activity;
import android.os.*;
import android.widget.*;
import android.view.*;
public class AskActivity extends Activity {
  static final StringBuffer log = new StringBuffer();
  protected void onResume(){ super.onResume(); if (PetService.self != null) PetService.self.visible(false); }
  protected void onPause(){ super.onPause(); if (PetService.self != null) PetService.self.visible(true); }
  public void onCreate(Bundle b){
    super.onCreate(b); requestWindowFeature(Window.FEATURE_NO_TITLE);
    LinearLayout l = new LinearLayout(this); l.setOrientation(1); l.setPadding(40,40,40,40);
    TextView chat = Glass.style(new TextView(this), 0x22FFFFFF);
    chat.setText(log.length() == 0 ? "Привет! Что сделать?" : log.substring(Math.max(0, log.length()-600)));
    EditText e = Glass.style(new EditText(this), 0x33FFFFFF); e.setHint("Напиши задачу…");
    Button go = Glass.style(new Button(this), (Face.color(this) & 0xFFFFFF) | 0xCC000000); go.setText("Отправить");
    go.setOnClickListener(v -> {
      String task = e.getText().toString().trim();
      if (task.isEmpty() || PetService.self == null) return;
      log.append("\nТы: ").append(task);
      finish(); PetService.self.run(task);
    });
    l.addView(chat); l.addView(e); l.addView(go); setContentView(l);
    Window w = getWindow();
    w.setBackgroundDrawable(Glass.bg(0xB0181826, 70));
    if (Build.VERSION.SDK_INT >= 31) w.setBackgroundBlurRadius(60);
    w.setLayout(-1,-2); w.setGravity(Gravity.BOTTOM);
  }
}
