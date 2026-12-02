package com.armatura.widgetlab;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.*;
import android.media.session.MediaController;
import android.os.*;
import android.service.notification.NotificationListenerService;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.List;
// читает только музыкальные сессии, тексты уведомлений не обрабатываются
public class Island extends NotificationListenerService {
    static Island live;
    final Handler h = new Handler(Looper.getMainLooper());
    MediaSessionManager sessions; MediaController player; LinearLayout view; boolean open; long demoUntil; boolean edit; View pill;
    final MediaController.Callback changes = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { update(); }
        @Override public void onMetadataChanged(MediaMetadata m) { update(); }
        @Override public void onSessionDestroyed() { choose(sessions.getActiveSessions(me())); }
    };
    final MediaSessionManager.OnActiveSessionsChangedListener list = this::choose;
    ComponentName me() { return new ComponentName(this, Island.class); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); update(); }
    @Override public void onListenerConnected() {
        live = this;
        sessions = getSystemService(MediaSessionManager.class);
        sessions.addOnActiveSessionsChangedListener(list, me(), h);
        choose(sessions.getActiveSessions(me()));
    }
    @Override public void onListenerDisconnected() {
        live = null;
        if (sessions != null) sessions.removeOnActiveSessionsChangedListener(list);
        if (player != null) player.unregisterCallback(changes);
        remove();
    }
    void choose(List<MediaController> all) {
        if (player != null) player.unregisterCallback(changes);
        player = null;
        if (all != null) for (MediaController c : all) {
            if (player == null || playing(c)) player = c;
            if (playing(c)) break;
        }
        if (player != null) player.registerCallback(changes, h);
        update();
    }
    boolean playing(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }
    float k() { return Draw.prefs(this).getInt("isscale", 100) / 100f; }
    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density * k()); }
    void remove() {
        if (view != null) { getSystemService(WindowManager.class).removeView(view); view = null; }
    }
    TextView text(String s, int size, Runnable r) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size * k());
        t.setTextColor(Color.parseColor(Draw.prefs(this).getString("istx", "#ffffff")));
        t.setGravity(Gravity.CENTER); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setOnClickListener(v -> r.run()); return t;
    }
    void startEdit() {
        edit = true;
        LinearLayout row = new LinearLayout(this); row.setBackgroundColor(0xEE1A1126); row.setPadding(24, 12, 24, 12);
        for (String t : new String[] {"−", "+", "Готово"}) {
            TextView b = new TextView(this); b.setText(t); b.setTextColor(Color.WHITE); b.setTextSize(22); b.setPadding(36, 12, 36, 12);
            b.setOnClickListener(v -> {
                if (t.equals("Готово")) { edit = false; if (pill != null) { getSystemService(WindowManager.class).removeView(pill); pill = null; } update(); return; }
                int cur = Draw.prefs(this).getInt("isscale", 100);
                Draw.prefs(this).edit().putInt("isscale", Math.max(50, Math.min(200, cur + (t.equals("+") ? 10 : -10)))).apply(); update();
            });
            row.addView(b);
        }
        pill = row;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.y = 160;
        getSystemService(WindowManager.class).addView(pill, lp);
        update();
    }
    void demo() { demoUntil = System.currentTimeMillis() + 4000; update(); h.postDelayed(this::update, 4100); }
    void toggle() { open = !open; update(); }
    void update() {
        h.post(() -> {
            remove();
            SharedPreferences s = Draw.prefs(this);
            boolean fake = edit || System.currentTimeMillis() < demoUntil, on = player != null && playing(player);
            int mode = s.getInt("ismode", 0);
            boolean music = mode != 1 && player != null && (on || open), apps = mode != 0;
            if (live == null || !music && !apps && !fake || !fake && !s.getBoolean("isl", false)
                    || !android.provider.Settings.canDrawOverlays(this)) return;
            if (s.getBoolean("ishide", true) && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) return;
            MediaMetadata m = music && player != null ? player.getMetadata() : null;
            String title = m != null ? m.getString(MediaMetadata.METADATA_KEY_TITLE) : fake ? "Название трека" : apps ? "Приложения" : null;
            String artist = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            Bitmap art = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            view = new LinearLayout(this) { @Override public boolean onInterceptTouchEvent(MotionEvent ev) { return edit; } }; view.setOrientation(LinearLayout.VERTICAL); view.setPadding(dp(10), dp(5), dp(10), dp(5));
            GradientDrawable bg = new GradientDrawable();
            int fill = Color.parseColor(s.getString("isbg", "#000000"));
            bg.setColor(Color.argb(s.getInt("isa", 100) * 255 / 100, Color.red(fill), Color.green(fill), Color.blue(fill)));
            bg.setCornerRadius(dp(s.getInt("isr", 26))); bg.setStroke(dp(1), Color.parseColor(s.getString("isbd", "#55ffffff")));
            view.setBackground(bg);
            LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); view.addView(top, -1, dp(open ? 48 : 24));
            if (s.getInt("isart", 0) == 0 && (music || fake)) {
                ImageView img = new ImageView(this); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                if (art != null) img.setImageBitmap(art); else img.setImageResource(R.drawable.icon);
                top.addView(img, dp(open ? 44 : 22), dp(open ? 44 : 22));
            }
            top.addView(text(title == null ? "Музыка" : open && artist != null ? title + " · " + artist : title, open ? 15 : 12, this::toggle),
                new LinearLayout.LayoutParams(0, -1, 1));
            top.addView(text(music ? "♫" : "⋯", 16, this::toggle), dp(24), -1);
            if (open && (music || fake)) {
                LinearLayout row = new LinearLayout(this); view.addView(row, -1, dp(46));
                MediaController.TransportControls t = player == null ? null : player.getTransportControls();
                row.addView(text("⏮", 22, () -> { if (t != null) t.skipToPrevious(); }), new LinearLayout.LayoutParams(0, -1, 1));
                row.addView(text(on ? "⏸" : "▶", 22, () -> { if (t != null) { if (on) t.pause(); else t.play(); } }), new LinearLayout.LayoutParams(0, -1, 1));
                row.addView(text("⏭", 22, () -> { if (t != null) t.skipToNext(); }), new LinearLayout.LayoutParams(0, -1, 1));
            }
            if (open && apps) {
                LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER); view.addView(row, -1, dp(52));
                PackageManager pm = getPackageManager();
                for (String pkg : s.getString("isapps", "").split(",")) {
                    if (pkg.isEmpty()) continue;
                    try {
                        ImageView ic = new ImageView(this); ic.setImageDrawable(pm.getApplicationIcon(pkg));
                        ic.setOnClickListener(v -> {
                            Intent go = pm.getLaunchIntentForPackage(pkg);
                            if (go != null) { open = false; startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); update(); }
                        });
                        row.addView(ic, new LinearLayout.LayoutParams(dp(42), dp(42)));
                    } catch (Exception ignored) { }
                }
            }
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(dp(s.getInt("isw", 180) + (open ? 140 : 0)), -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
            lp.gravity = (s.getInt("ispos", 0) == 0 ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL;
            lp.y = (int) (s.getInt("isy", 4) * getResources().getDisplayMetrics().density); lp.x = (int) (s.getInt("isx", 0) * getResources().getDisplayMetrics().density);
            if (edit) {
                float dn = getResources().getDisplayMetrics().density; int sign = s.getInt("ispos", 0) == 0 ? 1 : -1; float[] d = new float[2];
                view.setOnTouchListener((vw, ev) -> {
                    if (ev.getAction() == MotionEvent.ACTION_DOWN) { d[0] = ev.getRawX() - lp.x; d[1] = ev.getRawY() - sign * lp.y; }
                    else if (ev.getAction() == MotionEvent.ACTION_MOVE) {
                        lp.x = (int) (ev.getRawX() - d[0]); lp.y = (int) (sign * (ev.getRawY() - d[1]));
                        getSystemService(WindowManager.class).updateViewLayout(view, lp);
                    } else if (ev.getAction() == MotionEvent.ACTION_UP) {
                        s.edit().putInt("isx", Math.round(lp.x / dn)).putInt("isy", Math.max(0, Math.round(lp.y / dn))).apply();
                    }
                    return true;
                });
            }
            getSystemService(WindowManager.class).addView(view, lp);
        });
    }
}
