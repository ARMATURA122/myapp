package com.anton.aipet;
import android.graphics.*;
import android.content.*;
class Face {
  static volatile int mood = 0; // 0 спокоен, 1 думает, 2 рад, 3 грустит
  static SharedPreferences prefs(Context c){ return c.getSharedPreferences("s", 0); }
  static int color(Context c){
    try { return Color.parseColor(prefs(c).getString("color", "#7C4DFF")); }
    catch (Exception e) { return 0xFF7C4DFF; }
  }
  static void draw(Canvas c, float x, float y, float r, int color){
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    long t = System.currentTimeMillis();
    p.setColor(color); c.drawCircle(x, y, r, p);
    p.setColor(Color.WHITE);
    float eh = t % 3000 < 150 ? r * .03f : r * .2f;
    float look = mood == 1 ? (float)Math.sin(t / 200.0) * r * .12f : 0;
    for (int s = -1; s <= 1; s += 2)
      c.drawOval(x + s*r*.35f - r*.14f + look, y - r*.15f - eh, x + s*r*.35f + r*.14f + look, y - r*.15f + eh, p);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * .1f); p.setStrokeCap(Paint.Cap.ROUND);
    if (mood == 2) c.drawArc(x-r*.4f, y, x+r*.4f, y+r*.55f, 20, 140, false, p);
    else if (mood == 3) c.drawArc(x-r*.4f, y+r*.35f, x+r*.4f, y+r*.85f, 200, 140, false, p);
    else c.drawLine(x-r*.2f, y+r*.4f, x+r*.2f, y+r*.4f, p);
  }
}
