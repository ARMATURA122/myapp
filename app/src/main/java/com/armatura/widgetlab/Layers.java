package com.armatura.widgetlab;
import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.HashMap;
// слои поверх экрана блокировки и главного экрана: часы, инфо о телефоне, анимации
public class Layers extends AccessibilityService {
    static final int N = 6;
    static Layers live;
    int gi(SharedPreferences s, String base, int def) { return s.getInt(Draw.k(this, base), s.getInt(base, def)); }
    final android.hardware.display.DisplayManager.DisplayListener rot = new android.hardware.display.DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { }
        @Override public void onDisplayRemoved(int id) { }
        @Override public void onDisplayChanged(int id) { for (int i = 0; i < N; i++) keys[i] = null; eval(); }
    }; static String fg = "";
    static final HashMap<String, Bitmap[]> cache = new HashMap<>();
    static final HashMap<String, int[]> ready = new HashMap<>();
    static final java.util.concurrent.ConcurrentHashMap<String, Double> lens = new java.util.concurrent.ConcurrentHashMap<>();
    final Handler h = new Handler(Looper.getMainLooper());
    Object modeL; Charge charge; KeyView keyView; MouseView mouseView; String keySig = "", mouseSig = ""; boolean keyEdit; int keySel = -1; View keyPill;
    // служба получает физические клавиши и мышь только для показа на экране, события она не перехватывает
    @Override protected boolean onKeyEvent(KeyEvent e) {
        int kc = e.getKeyCode();
        // гучність і медіакнопки завжди проходять без змін
        if (kc == KeyEvent.KEYCODE_VOLUME_UP || kc == KeyEvent.KEYCODE_VOLUME_DOWN || kc == KeyEvent.KEYCODE_VOLUME_MUTE || kc == KeyEvent.KEYCODE_HEADSETHOOK
                || kc == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || kc == KeyEvent.KEYCODE_MEDIA_NEXT || kc == KeyEvent.KEYCODE_MEDIA_PREVIOUS || kc == KeyEvent.KEYCODE_POWER) return false;
        if (keyView != null) {
            int a = e.getAction(); String k = KeyView.label(e.getKeyCode());
            if (a == KeyEvent.ACTION_DOWN || a == KeyEvent.ACTION_UP) keyView.key(k, a == KeyEvent.ACTION_DOWN);
        }
        return false;
    }
    public void onMotionEvent(MotionEvent ev) {
        if (mouseView == null) return;
        int b = ev.getButtonState();
        mouseView.mouse((b & MotionEvent.BUTTON_PRIMARY) != 0, (b & MotionEvent.BUTTON_SECONDARY) != 0, (b & MotionEvent.BUTTON_TERTIARY) != 0);
        if (ev.getActionMasked() == MotionEvent.ACTION_SCROLL) mouseView.scroll(-ev.getAxisValue(MotionEvent.AXIS_VSCROLL));
    }
    void demoKeys() {
        h.post(() -> {
            Draw.prefs(this).edit().putBoolean("kvon", true).putBoolean("msvon", true).apply(); eval();
            h.postDelayed(() -> { if (keyView != null) { keyView.key("Shift", true); keyView.key("W", true); } if (mouseView != null) mouseView.mouse(true, false, false); }, 300);
            h.postDelayed(() -> { if (keyView != null) keyView.key("Space", true); if (mouseView != null) mouseView.scroll(1); }, 900);
            h.postDelayed(() -> {
                if (keyView != null) { keyView.key("W", false); keyView.key("Space", false); keyView.key("Shift", false); }
                if (mouseView != null) mouseView.mouse(false, true, false);
            }, 1500);
            h.postDelayed(() -> { if (mouseView != null) mouseView.mouse(false, false, false); }, 2200);
        });
    }
    void flags(boolean on) {
        try {
            android.accessibilityservice.AccessibilityServiceInfo si = getServiceInfo();
            if (si != null) {
                int fl = on ? si.flags | android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                    : si.flags & ~android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
                if (fl != si.flags) { si.flags = fl; setServiceInfo(si); }
            }
        } catch (Exception ignored) { }
    }
    void rm(View v) { try { getSystemService(WindowManager.class).removeView(v); } catch (Exception ignored) { } }
    // окно клавиш или мыши; в режиме макета его можно двигать пальцем
    boolean place(View v, int w, int ht, int cx, int cy, String kx, String ky, int which) {
        int[] sc = Draw.screen(this);
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | (keyEdit ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, ht, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START; lp.preferredRefreshRate = 120f;
        lp.x = sc[0] * cx / 100 - w / 2; lp.y = sc[1] * cy / 100 - ht / 2;
        if (keyEdit) {
            v.setBackgroundColor(keySel == which ? 0x668B5CF6 : 0x33FFFFFF);
            float[] d = new float[2];
            v.setOnTouchListener((vw, ev) -> {
                if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                    d[0] = ev.getRawX() - lp.x; d[1] = ev.getRawY() - lp.y; keySel = which;
                    if (keyView != null) keyView.setBackgroundColor(which == 0 ? 0x668B5CF6 : 0x33FFFFFF);
                    if (mouseView != null) mouseView.setBackgroundColor(which == 1 ? 0x668B5CF6 : 0x33FFFFFF);
                } else if (ev.getAction() == MotionEvent.ACTION_MOVE) {
                    lp.x = (int) (ev.getRawX() - d[0]); lp.y = (int) (ev.getRawY() - d[1]); getSystemService(WindowManager.class).updateViewLayout(v, lp);
                } else if (ev.getAction() == MotionEvent.ACTION_UP) {
                    Draw.prefs(this).edit().putInt(Draw.k(this, kx), Math.max(0, Math.min(100, (lp.x + w / 2) * 100 / sc[0])))
                        .putInt(Draw.k(this, ky), Math.max(0, Math.min(100, (lp.y + ht / 2) * 100 / sc[1]))).apply();
                }
                return true;
            });
        }
        try { getSystemService(WindowManager.class).addView(v, lp); return true; } catch (Exception e) { return false; }
    }
    void syncKeys(SharedPreferences s) {
        boolean ko = s.getBoolean("kvon", false) || keyEdit, mo = s.getBoolean("msvon", false) || keyEdit;
        flags(s.getBoolean("kvon", false) || keyEdit);
        int[] sc = Draw.screen(this);
        int kw = sc[0] * gi(s, "kvsize", 60) / 100, kx = gi(s, "kvx", 25), ky = gi(s, "kvy", 85);
        String ksig = ko + "," + kw + "," + kx + "," + ky + "," + keyEdit + keySel;
        if (keyView != null && (!ko || !ksig.equals(keySig))) { rm(keyView); keyView = null; }
        if (ko && keyView == null) { keySig = ksig; keyView = new KeyView(this); keyView.edit = keyEdit; if (!place(keyView, kw, kw / 3, kx, ky, "kvx", "kvy", 0)) keyView = null; }
        int mw = sc[0] * gi(s, "mssize", 12) / 100, mx = gi(s, "msx", 88), my = gi(s, "msy", 85);
        String msig = mo + "," + mw + "," + mx + "," + my + "," + keyEdit + keySel;
        if (mouseView != null && (!mo || !msig.equals(mouseSig))) { rm(mouseView); mouseView = null; }
        if (mo && mouseView == null) { mouseSig = msig; mouseView = new MouseView(this); mouseView.edit = keyEdit; if (!place(mouseView, mw, mw * 3 / 2, mx, my, "msx", "msy", 1)) mouseView = null; }
    }
    void startKeyEdit() {
        keyEdit = true; keySel = -1;
        LinearLayout row = new LinearLayout(this); row.setBackgroundColor(0xEE1A1126); row.setPadding(24, 12, 24, 12);
        for (String t : new String[] {"−", "+", "Готово"}) {
            TextView b = new TextView(this); b.setText(t); b.setTextColor(Color.WHITE); b.setTextSize(22); b.setPadding(36, 12, 36, 12);
            b.setOnClickListener(v -> {
                if (t.equals("Готово")) { keyEdit = false; if (keyPill != null) { rm(keyPill); keyPill = null; } reload(); return; }
                if (keySel < 0) return;
                String k = keySel == 1 ? "mssize" : "kvsize"; int cur = gi(Draw.prefs(this), k, keySel == 1 ? 12 : 60), step = keySel == 1 ? 2 : 5;
                Draw.prefs(this).edit().putInt(Draw.k(this, k), Math.max(5, Math.min(120, cur + (t.equals("+") ? step : -step)))).apply(); reload();
            });
            row.addView(b);
        }
        keyPill = row;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.y = 160;
        getSystemService(WindowManager.class).addView(keyPill, lp);
        eval();
    }
    final BroadcastReceiver pw = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_POWER_CONNECTED.equals(i.getAction())) showCharge(false);
            eval();
        }
    };
    // анимация зарядки поверх всего, в том числе на экране блокировки
    void setFg(String pk) {
        if (pk.equals(fg)) return;
        String old = fg; fg = pk;
        if (Island.live != null) Island.live.update();
    }
    View chPill;
    View makePill(Runnable minus, Runnable plus, Runnable done) {
        LinearLayout row = new LinearLayout(this); row.setBackgroundColor(0xEE1A1126); row.setPadding(24, 12, 24, 12);
        String[] t = {"−", "+", "Готово"}; Runnable[] r = {minus, plus, done};
        for (int i = 0; i < 3; i++) {
            Runnable run = r[i];
            TextView b = new TextView(this); b.setText(t[i]); b.setTextColor(Color.WHITE); b.setTextSize(22); b.setPadding(36, 12, 36, 12);
            b.setOnClickListener(v -> run.run()); row.addView(b);
        }
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.y = 160;
        getSystemService(WindowManager.class).addView(row, lp); return row;
    }
    // режим макета зарядки: анимация повторяется, её центр идёт за пальцем
    void startChargeEdit() {
        h.post(() -> {
            if (charge != null) { rm(charge); charge = null; }
            Charge v = new Charge(this); v.edit = true; charge = v;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
            v.setOnTouchListener((vw, ev) -> {
                int[] sc = Draw.screen(this);
                Draw.prefs(this).edit().putInt(Draw.k(this, "chx"), Math.max(0, Math.min(100, (int) (ev.getRawX() * 100 / sc[0]))))
                    .putInt(Draw.k(this, "chy"), Math.max(0, Math.min(100, (int) (ev.getRawY() * 100 / sc[1])))).apply();
                return true;
            });
            try { getSystemService(WindowManager.class).addView(v, lp); } catch (Exception e) { charge = null; return; }
            chPill = makePill(() -> chSize(-10), () -> chSize(10), () -> { rm(v); charge = null; if (chPill != null) { rm(chPill); chPill = null; } });
        });
    }
    void chSize(int d) {
        SharedPreferences s = Draw.prefs(this); int cur = gi(s, "chscale", 100);
        s.edit().putInt(Draw.k(this, "chscale"), Math.max(50, Math.min(200, cur + d))).apply();
    }
    void showCharge(boolean force) {
        SharedPreferences s = Draw.prefs(this);
        if (!force && !s.getBoolean("chon", true)) return;
        h.post(() -> {
            if (charge != null) { try { getSystemService(WindowManager.class).removeView(charge); } catch (Exception ignored) { } charge = null; }
        if (keyView != null) { rm(keyView); keyView = null; }
        if (mouseView != null) { rm(mouseView); mouseView = null; }
        if (keyPill != null) { rm(keyPill); keyPill = null; }
            Charge v = new Charge(this); charge = v;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED, PixelFormat.TRANSLUCENT);
            lp.preferredRefreshRate = 120f;
            try { getSystemService(WindowManager.class).addView(v, lp); } catch (Exception e) { charge = null; return; }
            h.postDelayed(() -> { if (charge == v) { try { getSystemService(WindowManager.class).removeView(v); } catch (Exception ignored) { } charge = null; } }, s.getInt("chsec", 3) * 1000L + 300);
        });
    }
    final ImageView[] views = new ImageView[N]; final String[] keys = new String[N]; final Runnable[] loops = new Runnable[N];
    boolean home, bouncer, edit; long lastCheck; Snow snow;
    final Runnable clearer = () -> { bouncer = false; eval(); }; int sel = -1; long demo; View pill;
    final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { bouncer = false;
            if (snow != null && Intent.ACTION_SCREEN_ON.equals(i.getAction()) && Draw.prefs(c).getInt("snwhere", 2) != 1) snow.setVisibility(View.VISIBLE);
            eval(); h.postDelayed(Layers.this::eval, 400); h.postDelayed(Layers.this::eval, 1500); }
    };
    // кадры анимации готовятся заранее и по одному, поэтому слой появляется сразу
    static synchronized Bitmap[] frames(Context c, String name) {
        if (cache.containsKey(name)) return cache.get(name);
        boolean still = name.endsWith(".png") || name.endsWith(".steam") && !Draw.prefs(c).getBoolean("stanim", false); int cnt = still ? 1 : 30, sz = still ? 700 : 256;
        Bitmap[] f = new Bitmap[cnt]; int[] r = {0};
        cache.put(name, f); ready.put(name, r);
        Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                double[] l = Draw.loop(app, name); lens.put(name, l[1]);
                for (int j = 0; j < cnt; j++) { f[j] = Draw.frame(app, name, l[0] + l[1] * j / cnt, sz, sz, true); r[0] = j + 1; }
            } catch (Exception ignored) { }
        }).start();
        return f;
    }
    @Override protected void onServiceConnected() {
        live = this;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(rx, f);
        IntentFilter pf = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
        pf.addAction(Intent.ACTION_POWER_DISCONNECTED); pf.addAction(Intent.ACTION_BATTERY_LOW); pf.addAction(Intent.ACTION_BATTERY_OKAY);
        pf.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        registerReceiver(pw, pf);
        if (Build.VERSION.SDK_INT >= 31) {
            try { modeL = (android.media.AudioManager.OnModeChangedListener) m -> eval(); getSystemService(android.media.AudioManager.class).addOnModeChangedListener(getMainExecutor(), (android.media.AudioManager.OnModeChangedListener) modeL); }
            catch (Throwable ignored) { }
        }
        getSystemService(android.hardware.display.DisplayManager.class).registerDisplayListener(rot, h);
        h.postDelayed(new Runnable() { public void run() { if (live == null) return; Weather.refresh(Layers.this, false, null); eval(); h.postDelayed(this, snow != null ? 2000 : 30000); } }, 30000);
        reload();
    }
    String launcher() {
        ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r == null ? "" : r.activityInfo.packageName;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (p.equals(getPackageName()) || p.equals("android")) return;
        if (p.equals("com.android.systemui")) {
            // экран ввода пароля, PIN или ключа: слои и снег прячутся
            long now = SystemClock.uptimeMillis();
            if (now - lastCheck < 250) return;
            lastCheck = now;
            boolean b = String.valueOf(e.getClassName()).toLowerCase().contains("bouncer");
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) {
                for (String id : new String[] {"keyguard_pin_view", "pinEntry", "passwordEntry", "lockPatternView", "keyguard_password_view",
                        "keyguard_pattern_view", "bouncer_container", "keyguard_bouncer_container", "keyguard_security_container", "pin_pad"}) {
                    List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByViewId("com.android.systemui:id/" + id);
                    if (l != null && !l.isEmpty()) { b = true; break; }
                }
                root.recycle();
            }
            if (b) { h.removeCallbacks(clearer); if (!bouncer) { bouncer = true; eval(); } }
            else if (bouncer) { h.removeCallbacks(clearer); h.postDelayed(clearer, 700); }
            return;
        }
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || p.contains("inputmethod") || p.contains("keyboard")) return;
        setFg(p);
        home = p.equals(launcher());
        eval();
    }
    void eval() {
        h.post(() -> {
            // реальное окно на переднем плане: так снег не остаётся в приложениях
            try {
                AccessibilityNodeInfo r = getRootInActiveWindow();
                if (r != null && r.getPackageName() != null) {
                    String pk = r.getPackageName().toString();
                    if (!pk.equals("com.android.systemui") && !pk.equals(getPackageName()) && !pk.equals("android")) {
                        home = pk.equals(launcher());
                        setFg(pk);
                    }
                    r.recycle();
                }
            } catch (Exception ignored) { }
            boolean locked = getSystemService(KeyguardManager.class).isKeyguardLocked();
            boolean off = !getSystemService(PowerManager.class).isInteractive();
            SharedPreferences s = Draw.prefs(this);
            boolean saver = Draw.saver(this);
            for (int i = 0; i < N; i++) {
                int type = s.getInt("ly" + i + "t", 0), where = s.getInt("ly" + i + "w", 0);
                boolean want = type > 0 && !(type == 3 && saver) && !off && (edit || System.currentTimeMillis() < demo
                    || locked && !bouncer && where != 1 || !locked && home && where != 0);
                if (want) show(i, type); else hide(i);
            }
            int sw = s.getInt("snwhere", 2);
            boolean snowOn = s.getBoolean("snon", false) || s.getBoolean("wxon", false);
            if (snowOn && snow == null) {
                snow = new Snow(this); snow.setVisibility(View.INVISIBLE);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED, PixelFormat.TRANSLUCENT);
                lp.preferredRefreshRate = 120f;
                try { getSystemService(WindowManager.class).addView(snow, lp); for (int q = 0; q < N; q++) keys[q] = null; h.post(this::eval); } catch (Exception ex) { snow = null; }
            } else if (!snowOn && snow != null) {
                try { getSystemService(WindowManager.class).removeView(snow); } catch (Exception ignored) { }
                snow = null;
            }
            // окно снега остаётся на месте, меняется только видимость, поэтому нет задержки и мигания
            if (snow != null) {
                // при выключенном экране снег уже стоит видимым, поэтому на блокировке он появляется сразу
                boolean vis = !edit && !(saver && s.getInt("savemode", 0) == 1) && Weather.effect(this) >= 0 && (off ? sw != 1 : locked && !bouncer && sw != 1 || !locked && home && sw != 0);
                int want = vis ? View.VISIBLE : View.INVISIBLE;
                if (snow.getVisibility() != want) snow.setVisibility(want);
            }
        });
    }
    void reload() {
        Weather.refresh(this, false, null);
        cache.clear(); ready.clear();
        for (int i = 0; i < N; i++) {
            keys[i] = null;
            if (Draw.prefs(this).getInt("ly" + i + "t", 0) == 3) frames(this, Draw.prefs(this).getString("ly" + i + "n", "ring.py"));
        }
        eval();
    }
    void demo() { demo = System.currentTimeMillis() + 5000; reload(); h.postDelayed(this::eval, 5100); }
    void startEdit() {
        edit = true; sel = -1;
        LinearLayout row = new LinearLayout(this); row.setBackgroundColor(0xEE000000); row.setPadding(24, 12, 24, 12);
        String[] t = {"−", "+", "Готово"};
        for (String s : t) {
            TextView b = new TextView(this); b.setText(s); b.setTextColor(Color.WHITE); b.setTextSize(22); b.setPadding(36, 12, 36, 12);
            b.setOnClickListener(v -> {
                if (s.equals("Готово")) { edit = false; if (pill != null) { getSystemService(WindowManager.class).removeView(pill); pill = null; } reload(); return; }
                if (sel >= 0) {
                    int cur = gi(Draw.prefs(this), "ly" + sel + "s", 60);
                    Draw.prefs(this).edit().putInt(Draw.k(this, "ly" + sel + "s"), Math.max(10, Math.min(100, cur + (s.equals("+") ? 5 : -5)))).apply();
                    reload();
                }
            });
            row.addView(b);
        }
        pill = row;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.y = 160;
        getSystemService(WindowManager.class).addView(pill, lp);
        reload();
    }
    void hide(int i) {
        if (loops[i] != null) { h.removeCallbacks(loops[i]); loops[i] = null; }
        if (views[i] != null) { try { getSystemService(WindowManager.class).removeView(views[i]); } catch (Exception ignored) { } views[i] = null; }
        keys[i] = null;
    }
    void show(int i, int type) {
        SharedPreferences s = Draw.prefs(this);
        String name = s.getString("ly" + i + "n", "ring.py");
        String key = type + "," + gi(s, "ly" + i + "x", 50) + "," + gi(s, "ly" + i + "y", 20) + "," + gi(s, "ly" + i + "s", 60) + "," + name + edit + sel;
        if (views[i] != null && key.equals(keys[i])) { if (type < 3) views[i].setImageBitmap(render(i, type)); return; }
        hide(i); keys[i] = key;
        DisplayMetrics m = new DisplayMetrics(); m.setTo(getResources().getDisplayMetrics());
        int[] scr = Draw.screen(this); m.widthPixels = scr[0]; m.heightPixels = scr[1];
        int w = m.widthPixels * gi(s, "ly" + i + "s", 60) / 100, ht = type == 1 ? w / 2 : type == 2 ? w * 3 / 4 : w;
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
            | (edit ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, ht, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START; lp.preferredRefreshRate = 120f;
        lp.x = m.widthPixels * gi(s, "ly" + i + "x", 50) / 100 - w / 2; lp.y = m.heightPixels * gi(s, "ly" + i + "y", 20) / 100 - ht / 2;
        ImageView v = new ImageView(this); views[i] = v;
        if (edit) {
            v.setBackgroundColor(sel == i ? 0x66FF2030 : 0x33FFFFFF);
            float[] d = new float[2];
            v.setOnTouchListener((view, ev) -> {
                if (ev.getAction() == MotionEvent.ACTION_DOWN) { d[0] = ev.getRawX() - lp.x; d[1] = ev.getRawY() - lp.y; if (sel != i) { sel = i; keys[i] = null; } }
                else if (ev.getAction() == MotionEvent.ACTION_MOVE) {
                    lp.x = (int) (ev.getRawX() - d[0]); lp.y = (int) (ev.getRawY() - d[1]);
                    getSystemService(WindowManager.class).updateViewLayout(v, lp);
                } else if (ev.getAction() == MotionEvent.ACTION_UP) {
                    Draw.prefs(this).edit().putInt(Draw.k(this, "ly" + i + "x"), Math.max(0, Math.min(100, (lp.x + w / 2) * 100 / m.widthPixels)))
                        .putInt(Draw.k(this, "ly" + i + "y"), Math.max(0, Math.min(100, (lp.y + ht / 2) * 100 / m.heightPixels))).apply();
                    keys[i] = null; eval();
                }
                return true;
            });
        }
        try { getSystemService(WindowManager.class).addView(v, lp); } catch (Exception e) { views[i] = null; return; }
        if (type < 3) { v.setImageBitmap(render(i, type)); return; }
        Bitmap[] f = frames(this, name); int[] r = ready.get(name); int[] at = {0};
        double len = lens.getOrDefault(name, 4.0);
        loops[i] = new Runnable() { public void run() {
            int n = Math.max(1, r == null ? 30 : r[0]);
            if (f[at[0] % n] != null) v.setImageBitmap(f[at[0] % n]);
            at[0]++; h.postDelayed(this, (long) Math.max(33, len * 1000 / 30));
        } };
        loops[i].run();
    }
    Bitmap render(int i, int type) {
        int w = Draw.screen(this)[0] * gi(Draw.prefs(this), "ly" + i + "s", 60) / 100;
        return type == 1 ? Clock.render(this, w, w / 2) : Info.render(this, w, w * 3 / 4);
    }
    @Override public void onInterrupt() { }
    @Override public void onDestroy() {
        for (int i = 0; i < N; i++) hide(i);
        if (snow != null) { try { getSystemService(WindowManager.class).removeView(snow); } catch (Exception ignored) { } snow = null; }
        live = null;
        try { unregisterReceiver(rx); } catch (Exception ignored) { }
        try { unregisterReceiver(pw); } catch (Exception ignored) { }
        if (Build.VERSION.SDK_INT >= 31 && modeL != null) { try { getSystemService(android.media.AudioManager.class).removeOnModeChangedListener((android.media.AudioManager.OnModeChangedListener) modeL); } catch (Throwable ignored) { } }
        if (charge != null) { try { getSystemService(WindowManager.class).removeView(charge); } catch (Exception ignored) { } charge = null; }
        getSystemService(android.hardware.display.DisplayManager.class).unregisterDisplayListener(rot);
        super.onDestroy();
    }
}
