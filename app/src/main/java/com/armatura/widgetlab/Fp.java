package com.armatura.widgetlab;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.ImageView;
// кадры готовятся заранее, поэтому после разблокировки анимация играет без тормозов
class Fp {
    final Context c; final Handler h = new Handler(Looper.getMainLooper());
    ImageView view; int run; volatile Bitmap[] frames; volatile int version; String last;
    Fp(Context c) { this.c = c; }
    void prepare() {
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
        c.getSystemService(WindowManager.class).addView(view, lp);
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
        if (view != null) { c.getSystemService(WindowManager.class).removeView(view); view = null; }
    }
}
