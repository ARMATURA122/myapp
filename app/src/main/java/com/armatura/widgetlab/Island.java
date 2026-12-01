package com.armatura.widgetlab;
import android.content.ComponentName;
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
    MediaSessionManager sessions; MediaController player; LinearLayout view; boolean open;
    final MediaController.Callback changes = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { update(); }
        @Override public void onMetadataChanged(MediaMetadata m) { update(); }
        @Override public void onSessionDestroyed() { choose(sessions.getActiveSessions(me())); }
    };
    final MediaSessionManager.OnActiveSessionsChangedListener list = this::choose;
    ComponentName me() { return new ComponentName(this, Island.class); }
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
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    void remove() {
        if (view != null) { getSystemService(WindowManager.class).removeView(view); view = null; }
    }
    TextView text(String s, int size, Runnable r) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.parseColor(Draw.prefs(this).getString("istx", "#ffffff")));
        t.setGravity(Gravity.CENTER); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setOnClickListener(v -> r.run()); return t;
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); update(); }
    long demoUntil;
    void demo() { demoUntil = System.currentTimeMillis() + 4000; update(); h.postDelayed(this::update, 4100); }
    void toggle() { open = !open; update(); }
    void update() {
        h.post(() -> {
            remove();
            boolean fake = System.currentTimeMillis() < demoUntil, on = player != null && playing(player);
            if (live == null || player == null && !fake || !fake && !Draw.prefs(this).getBoolean("isl", false)
                    || !android.provider.Settings.canDrawOverlays(this) || !open && !on && !fake) return;
            android.content.SharedPreferences s = Draw.prefs(this);
            if (s.getBoolean("ishide", true) && getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) return;
            MediaMetadata m = player == null ? null : player.getMetadata();
            String title = m == null ? (fake ? "Название трека" : null) : m.getString(MediaMetadata.METADATA_KEY_TITLE);
            String artist = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            Bitmap art = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); view.setPadding(dp(10), dp(5), dp(10), dp(5));
            GradientDrawable bg = new GradientDrawable();
            int fill = Color.parseColor(s.getString("isbg", "#000000"));
            bg.setColor(Color.argb(s.getInt("isa", 100) * 255 / 100, Color.red(fill), Color.green(fill), Color.blue(fill)));
            bg.setCornerRadius(dp(s.getInt("isr", 26))); bg.setStroke(dp(1), Color.parseColor(s.getString("isbd", "#55ffffff"))); view.setBackground(bg);
            LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); view.addView(top, -1, dp(open ? 48 : 24));
            if (s.getInt("isart", 0) == 0) {
                ImageView img = new ImageView(this); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                if (art != null) img.setImageBitmap(art); else img.setImageResource(R.drawable.icon);
                top.addView(img, dp(open ? 44 : 22), dp(open ? 44 : 22));
            }
            top.addView(text(title == null ? "Музыка" : open && artist != null ? title + " · " + artist : title, open ? 15 : 12, this::toggle),
                new LinearLayout.LayoutParams(0, -1, 1));
            top.addView(text("♫", 16, this::toggle), dp(24), -1);
            if (open) {
                LinearLayout row = new LinearLayout(this); view.addView(row, -1, dp(46));
                MediaController.TransportControls t = player == null ? null : player.getTransportControls();
                row.addView(text("⏮", 22, () -> { if (t != null) t.skipToPrevious(); }), new LinearLayout.LayoutParams(0, -1, 1));
                row.addView(text(on ? "⏸" : "▶", 22, () -> { if (t != null) { if (on) t.pause(); else t.play(); } }), new LinearLayout.LayoutParams(0, -1, 1));
                row.addView(text("⏭", 22, () -> { if (t != null) t.skipToNext(); }), new LinearLayout.LayoutParams(0, -1, 1));
            }
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(dp(s.getInt("isw", 180) + (open ? 140 : 0)), -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
            lp.gravity = (s.getInt("ispos", 0) == 0 ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL;
            lp.y = dp(s.getInt("isy", 4)); lp.x = dp(s.getInt("isx", 0));
            getSystemService(WindowManager.class).addView(view, lp);
        });
    }
}
