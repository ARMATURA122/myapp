package com.armatura.widgetlab;
import android.graphics.*;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
// живые обои: играют любую анимацию из мастерской, пока экран виден
public class Wall extends WallpaperService {
    @Override public Engine onCreateEngine() {
        return new Engine() {
            volatile boolean run; Thread th;
            @Override public void onVisibilityChanged(boolean visible) { if (visible) start(); else stop(); }
            @Override public void onSurfaceDestroyed(SurfaceHolder holder) { stop(); super.onSurfaceDestroyed(holder); }
            void stop() { run = false; }
            void start() {
                stop(); run = true;
                th = new Thread(() -> {
                    long begin = SystemClock.elapsedRealtime(); Thread me = Thread.currentThread();
                    while (run && th == me) {
                        long t0 = SystemClock.elapsedRealtime();
                        try {
                            SurfaceHolder sh = getSurfaceHolder();
                            Rect f = sh.getSurfaceFrame();
                            if (f.width() > 0) {
                                float k = 540f / Math.max(f.width(), f.height());
                                Bitmap b = Draw.frame(Wall.this, Draw.prefs(Wall.this).getString("wp", "yinyang.py"),
                                    (t0 - begin) / 1000.0, Math.max(1, (int) (f.width() * k)), Math.max(1, (int) (f.height() * k)));
                                Canvas cv = sh.lockCanvas();
                                if (cv != null) { cv.drawBitmap(b, null, f, null); sh.unlockCanvasAndPost(cv); }
                            }
                            Thread.sleep(Math.max(5, 33 - (SystemClock.elapsedRealtime() - t0)));
                        } catch (Exception e) { try { Thread.sleep(500); } catch (Exception ignored) { } }
                    }
                });
                th.start();
            }
            @Override public void onDestroy() { stop(); super.onDestroy(); }
        };
    }
}
