package com.anton.aipet;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;
class Glass {
  static GradientDrawable bg(int color, float radius){
    GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(radius);
    g.setStroke(2, 0x55FFFFFF); return g;
  }
  static <T extends TextView> T style(T v, int color){
    v.setTextColor(-1); v.setHintTextColor(0x99FFFFFF); v.setBackground(bg(color, 40)); v.setPadding(36,28,36,28);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,10,0,10); v.setLayoutParams(p);
    return v;
  }
}
