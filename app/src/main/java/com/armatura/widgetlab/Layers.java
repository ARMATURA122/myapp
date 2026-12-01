package com.armatura.widgetlab;
import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.util.DisplayMetrics;
import android.widget.ImageView;

// слои поверх экрана блокировки и главного экрана: часы, инфо о телефоне, анимации
public class Layers extends AccessibilityService {
    static Layers live;
    final Handler h = new Handler(Looper.getMainLooper());
    final ImageView[] views = new ImageView[3]; final String[] keys = new String[3]; final Runnable[] loops = new Runnable[3];
    boolean home; long demo;
    final BroadcastReceiver rx = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { eval(); } };
    @Override protected void onServiceConnected() {
        live = this;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(rx, f);
        h.postDelayed(new Runnable() { public void run() { if (live == null) return; eval(); h.postDelayed(this, 30000); } }, 30000);
        eval();
    }
    String launcher() {
        ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return r == null ? "" : r.activityInfo.packageName;
    }
    int PackageManagerFlag() { return android.content.pm.PackageManager.MATCH_DEFAULT_ONLY; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (p.equals("com.android.systemui") || p.contains("inputmethod") || p.contains("keyboard")) return;
        home = p.equals(launcher());
        eval();
    }
    void eval() {
        h.post(() -> {
            boolean locked = getSystemService(KeyguardManager.class).isKeyguardLocked();
            boolean off = !getSystemService(PowerManager.class).isInteractive();
            SharedPreferences s = Draw.prefs(this);
            for (int i = 0; i < 3; i++) {
                int type = s.getInt("ly" + i + "t", 0), where = s.getInt("ly" + i + "w", 0);
                boolean want = type > 0 && !off && (System.currentTimeMillis() < demo || locked && where != 1 || !locked && home && where != 0);
                if (want) show(i, type); else hide(i);
            }
        });
    }
    void reload() { for (int i = 0; i < 3; i++) keys[i] = null; eval(); }
    void demo() { demo = System.currentTimeMillis() + 5000; reload(); h.postDelayed(this::eval, 5100); }
    void hide(int i) {
        if (loops[i] != null) { h.removeCallbacks(loops[i]); loops[i] = null; }
        if (views[i] != null) { try { getSystemService(WindowManager.class).removeView(views[i]); } catch (Exception ignored) { } views[i] = null; }
        keys[i] = null;
    }
    void show(int i, int type) {
        SharedPreferences s = Draw.prefs(this);
        String key = type + "," + s.getInt("ly" + i + "x", 50) + "," + s.getInt("ly" + i + "y", 20) + "," + s.getInt("ly" + i + "s", 60) + "," + s.getString("ly" + i + "n", "ring.py");
        if (views[i] != null && key.equals(keys[i])) { if (type < 3) views[i].setImageBitmap(render(i, type)); return; }
        hide(i); keys[i] = key;
        DisplayMetrics m = getResources().getDisplayMetrics();
        int w = m.widthPixels * s.getInt("ly" + i + "s", 60) / 100, ht = type == 1 ? w / 2 : type == 2 ? w * 3 / 4 : w;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, ht, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = m.widthPixels * s.getInt("ly" + i + "x", 50) / 100 - w / 2; lp.y = m.heightPixels * s.getInt("ly" + i + "y", 20) / 100 - ht / 2;
        ImageView v = new ImageView(this); views[i] = v;
        try { getSystemService(WindowManager.class).addView(v, lp); } catch (Exception e) { views[i] = null; return; }
        if (type < 3) { v.setImageBitmap(render(i, type)); return; }
        String name = s.getString("ly" + i + "n", "ring.py");
        new Thread(() -> {
            try {
                double[] l = Draw.loop(this, name);
                Bitmap[] f = new Bitmap[30];
                for (int j = 0; j < 30; j++) f[j] = Draw.frame(this, name, l[0] + l[1] * j / 30, 256, 256, true);
                h.post(() -> {
                    if (views[i] != v) return;
                    int[] at = {0};
                    loops[i] = new Runnable() { public void run() { v.setImageBitmap(f[at[0]++ % 30]); h.postDelayed(this, (long) Math.max(33, l[1] * 1000 / 30)); } };
                    loops[i].run();
                });
            } catch (Exception ignored) { }
        }).start();
    }
    Bitmap render(int i, int type) {
        int w = getResources().getDisplayMetrics().widthPixels * Draw.prefs(this).getInt("ly" + i + "s", 60) / 100;
        return type == 1 ? Clock.render(this, w, w / 2) : Info.render(this, w, w * 3 / 4);
    }
    @Override public void onInterrupt() { }
    @Override public void onDestroy() {
        for (int i = 0; i < 3; i++) hide(i);
        live = null;
        try { unregisterReceiver(rx); } catch (Exception ignored) { }
        super.onDestroy();
    }
}
