package com.anton.aipet;
import android.content.*;
import android.graphics.*;
class Face {
  static volatile int mood = 0; // 0 спокоен, 1 смотрит, 2 рад, 3 грустит, 4 спит
  static volatile boolean walking;
  static final String[][] SKINS = {
   {"............",".dd......dd.","dddooooooddd","dddooooooddd","dd.okoooko.d","...oooooooo.","...oowkkwoo.","....owrrwo..","....oooooo..","...oowwwwoo.","...oowwwwoo.","...dd....dd."},
   {"............",".o........o.",".oo......oo.",".oooooooooo.",".oooooooooo.",".ookooookoo.",".ooowrrwooo.","..oowwwwoo..","...oooooo...","..oooooooo.d","..oooooooodd","..ww....ww.."},
   {".....bb.....","....bbbb....","...oooooo...","..oooooooo..","..odddddd o.","..odkddkdo..","..oooooooo.w","...oooooo..w","..bbbyybbb.w",".obbbbbbbboy","...oo..oo...","...dd..dd..."}};
  static SharedPreferences prefs(Context c){ return c.getSharedPreferences("s", 0); }
  static int color(Context c){
    try { return Color.parseColor(prefs(c).getString("color", "#7C4DFF")); }
    catch (Exception e) { return 0xFF7C4DFF; }
  }
  static void draw(Context ctx, Canvas c, float x, float y, float r){
    int skin = prefs(ctx).getInt("skin", 0);
    long t = System.currentTimeMillis();
    Paint p = new Paint();
    float hop = mood == 2 || walking ? (t/150 % 2) * r*.08f : 0;
    Bitmap own = skin == 3 ? BitmapFactory.decodeFile(ctx.getFilesDir()+"/skin.png") : null;
    if (own != null) c.drawBitmap(own, null, new RectF(x-r, y-r-hop, x+r, y+r-hop), p);
    else {
      int k = skin % 3; float u = r/6;
      int[] body = {0xFFD99A52, 0xFF8E93A6, 0xFFC7CDD8}, dark = {0xFF8A5530, 0xFF595E70, 0xFF6B7280};
      for (int j = 0; j < 12; j++) for (int i = 0; i < 12; i++) {
        char ch = SKINS[k][j].charAt(i);
        if (ch == '.' || ch == ' ') continue;
        if (ch == 'k' && (mood == 4 || t % 3500 < 150)) ch = 'd';
        if (ch == 'r' && mood != 2) ch = 'w';
        p.setColor(ch=='o' ? body[k] : ch=='d' ? dark[k] : ch=='k' ? 0xFF1B1B24 : ch=='r' ? 0xFFFF6B81 : ch=='b' ? 0xFF3D6BE0 : ch=='y' ? 0xFFF2C14E : 0xFFFFF4E6);
        float left = x-r+i*u, top = y-r+j*u - hop;
        if (j == 11 && walking && (i < 6) == (t/200 % 2 == 0)) top -= u/2;
        c.drawRect(left, top, left+u+1, top+u+1, p);
      }
    }
    if (mood == 4) { p.setColor(0xFFFFFFFF); p.setTextSize(r*.35f); c.drawText("z", x+r*.6f, y-r*.55f, p); }
  }
}
