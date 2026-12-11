package com.armatura.widgetlab;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.ImageView;
// кадры готовятся заранее, поэтому после разблокировки анимация играет без тормозов
class Fp {
    final Context c; final Handler h = new Handler(Looper.getMainLooper());
    ImageView view; View rip; int run; volatile Bitmap[] frames; volatile int version; String last;
    Fp(Context c) { this.c = c; }
    // волны от кнопки рисуются на лету, кадры заранее не готовятся
    void showRipple() {
        if (!android.provider.Settings.canDrawOverlays(c)) return;
        Ripple r = new Ripple(c); rip = r; int mine = run;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        lp.preferredRefreshRate = 120f;
        try { c.getSystemService(WindowManager.class).addView(r, lp); } catch (Exception e) { rip = null; return; }
        h.postDelayed(() -> { if (mine == run) hide(); }, Draw.prefs(c).getInt("fpdur", 1400) + 150L);
    }
    void prepare() {
        if (Draw.prefs(c).getInt("fpmode", 0) == 1) { frames = null; return; }
        String name = Draw.prefs(c).getString("fp", "ring.py");
        StringBuilder key = new StringBuilder(name + new java.io.File(Draw.dir(c), name).lastModified());
        for (String k : new String[] {"z", "ox", "oy", "fit", "tint", "bk", "br"}) key.append(Draw.prefs(c).getAll().get(k + name));
        key.append(Draw.prefs(c).getString("text", "")).append(Draw.prefs(c).getString("color", ""));
        if (key.toString().equals(last)) return;
        last = key.toString();
        int mine = ++version; frames = null;
        new Thread(() -> {
            try {
                String n = Draw.prefs(c).getString("fp", "ring.py");
                double from = Draw.loop(c, n)[0];
                Bitmap[] f = new Bitmap[90];
                for (int i = 0; i < f.length && mine == version; i++) f[i] = Draw.frame(c, n, from + i / 60.0, 256, 256, true);
                if (mine == version) frames = f;
            } catch (Exception e) { android.util.Log.e("WidgetLab", "fp", e); }
        }).start();
    }
    void show() {
        hide();
        if (Draw.saver(c)) return;
        if (Draw.prefs(c).getInt("fpmode", 0) == 1) { showRipple(); return; }
        Bitmap[] f = frames;
        if (f == null || !android.provider.Settings.canDrawOverlays(c)) return;
        int pos = Draw.prefs(c).getInt("fppos", 0);
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        int size = m.widthPixels * Draw.prefs(c).getInt("fpsize", 40) / 100;
        if (pos == 2) size = m.widthPixels;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        lp.alpha = 0.8f;
        lp.preferredRefreshRate = 120f;
        lp.gravity = pos == 0 ? Gravity.END | Gravity.TOP : Gravity.CENTER;
        if (pos == 0) lp.y = Math.max(0, m.heightPixels * Draw.prefs(c).getInt("fpy", 45) / 100 - size / 2);
        view = new ImageView(c);
        try { c.getSystemService(WindowManager.class).addView(view, lp); } catch (Exception e) { view = null; return; }
        int mine = run; long begin = SystemClock.uptimeMillis();
        h.post(new Runnable() { public void run() {
            if (mine != run || view == null) return;
            int i = (int) ((SystemClock.uptimeMillis() - begin) * 60 / 1000);
            if (i >= f.length) { hide(); return; }
            view.setImageBitmap(f[i]); view.postOnAnimation(this);
        }});
    }
    void hide() {
        run++;
        if (rip != null) { try { c.getSystemService(WindowManager.class).removeView(rip); } catch (Exception ignored) { } rip = null; }
        if (view != null) { c.getSystemService(WindowManager.class).removeView(view); view = null; }
    }
}
