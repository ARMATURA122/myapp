package com.armatura.widgetlab;
import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.ImageView;
public class Fp extends AccessibilityService {
    static Fp live;
    final Handler h = new Handler(Looper.getMainLooper());
    ImageView view; volatile int run;
    final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) hide();
            else if (Intent.ACTION_USER_PRESENT.equals(i.getAction()) || Draw.prefs(c).getBoolean("fpon", false)) show();
        }
    };
    @Override protected void onServiceConnected() {
        live = this;
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(rx, f);
    }
    void show() {
        hide();
        int mine = run;
        int pos = Draw.prefs(this).getInt("fppos", 0);
        String name = Draw.prefs(this).getString("fp", "ring.py");
        int screen = getResources().getDisplayMetrics().widthPixels;
        int size = pos == 0 ? screen * 2 / 5 : pos == 1 ? screen * 3 / 5 : screen;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        lp.gravity = pos == 0 ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.CENTER;
        view = new ImageView(this);
        getSystemService(WindowManager.class).addView(view, lp);
        new Thread(() -> {
            try {
                double from = Draw.loop(this, name)[0];
                long begin = SystemClock.elapsedRealtime();
                while (run == mine && SystemClock.elapsedRealtime() - begin < 2500) {
                    Bitmap b = Draw.frame(this, name, from + (SystemClock.elapsedRealtime() - begin) / 1000.0, 400, 400, true);
                    h.post(() -> { if (run == mine && view != null) view.setImageBitmap(b); });
                    Thread.sleep(40);
                }
            } catch (Exception ignored) { }
            h.post(() -> { if (run == mine) hide(); });
        }).start();
    }
    void hide() {
        run++;
        if (view != null) { getSystemService(WindowManager.class).removeView(view); view = null; }
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { hide(); }
    @Override public void onDestroy() {
        hide(); live = null;
        try { unregisterReceiver(rx); } catch (Exception ignored) { }
        super.onDestroy();
    }
}
