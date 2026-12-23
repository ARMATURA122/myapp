package com.anton.aipet;
import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
public class AskActivity extends Activity {
  public void onCreate(Bundle b){
    super.onCreate(b); setTitle("Что сделать?");
    LinearLayout l = new LinearLayout(this); l.setOrientation(1);
    EditText e = new EditText(this); e.setMinWidth(700);
    Button go = new Button(this); go.setText("Выполнить");
    go.setOnClickListener(v -> {
      String task = e.getText().toString().trim();
      finish();
      if (!task.isEmpty() && PetService.self != null) PetService.self.run(task);
    });
    l.addView(e); l.addView(go); setContentView(l);
  }
}
