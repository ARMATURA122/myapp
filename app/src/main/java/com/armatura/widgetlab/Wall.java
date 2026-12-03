package com.armatura.widgetlab;
import android.graphics.*;
import android.media.MediaPlayer;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import java.io.File;
// живые обои: анимации из мастерской или видео mp4
public class Wall extends WallpaperService {
    @Override public Engine onCreateEngine() {
        return new Engine() {
            volatile boolean run; Thread th; MediaPlayer mp;
            boolean video() { return Draw.prefs(Wall.this).getBoolean("wpv", false) && new File(getFilesDir(), "wallpaper.mp4").exists(); }
            @Override public void onVisibilityChanged(boolean visible) {
                if (video()) {
                    stop();
                    try {
                        if (mp == null) {
                            mp = new MediaPlayer(); mp.setSurface(getSurfaceHolder().getSurface());
                            mp.setDataSource(new File(getFilesDir(), "wallpaper.mp4").getPath());
                            mp.setLooping(true); mp.setVolume(0, 0); mp.prepare();
                        }
                        if (visible) mp.start(); else mp.pause();
                    } catch (Exception e) { release(); }
                } else { release(); if (visible) start(); else stop(); }
            }
            @Override public void onSurfaceDestroyed(SurfaceHolder holder) { stop(); release(); super.onSurfaceDestroyed(holder); }
            void release() { if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; } }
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
                            Thread.sleep(Math.max(2, (Draw.saver(Wall.this) ? 100 : 16) - (SystemClock.elapsedRealtime() - t0)));
                        } catch (Exception e) { try { Thread.sleep(500); } catch (Exception ignored) { } }
                    }
                });
                th.start();
            }
            @Override public void onDestroy() { stop(); release(); super.onDestroy(); }
        };
    }
}
