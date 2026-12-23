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
        Face.draw(PetWallpaper.this, c, c.getWidth()/2f, c.getHeight()*.65f + bob, c.getWidth()*.22f);
        s.unlockCanvasAndPost(c);
      }
      if (isVisible()) h.postDelayed(frame, 50);
    }
    public void onVisibilityChanged(boolean v){ if (v) paint(); else h.removeCallbacks(frame); }
    public void onSurfaceDestroyed(SurfaceHolder s){ h.removeCallbacks(frame); }
  };}
}
