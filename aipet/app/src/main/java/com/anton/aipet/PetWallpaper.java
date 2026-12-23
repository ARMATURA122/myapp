package com.anton.aipet;
import android.graphics.*;
import android.os.*;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
public class PetWallpaper extends WallpaperService {
  public Engine onCreateEngine(){ return new Engine(){
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable frame = this::paint;
    void paint(){
      h.removeCallbacks(frame);
      SurfaceHolder s = getSurfaceHolder();
      Canvas c = s.lockCanvas();
      if (c != null) {
        c.drawColor(0xFF101018);
        float bob = (float)Math.sin(System.currentTimeMillis()/600.0) * 20;
        Face.draw(c, c.getWidth()/2f, c.getHeight()*.6f + bob, c.getWidth()*.2f, Face.color(PetWallpaper.this));
        s.unlockCanvasAndPost(c);
      }
      if (isVisible()) h.postDelayed(frame, 50);
    }
    public void onVisibilityChanged(boolean v){ if (v) paint(); else h.removeCallbacks(frame); }
    public void onSurfaceDestroyed(SurfaceHolder s){ h.removeCallbacks(frame); }
  };}
}
