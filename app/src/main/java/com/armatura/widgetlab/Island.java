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
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setOnClickListener(v -> r.run()); return t;
    }
    void toggle() { open = !open; update(); }
    void update() {
        h.post(() -> {
            remove();
            if (live == null || player == null || !Draw.prefs(this).getBoolean("isl", false)
                    || !android.provider.Settings.canDrawOverlays(this) || !open && !playing(player)) return;
            MediaMetadata m = player.getMetadata();
            String title = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_TITLE);
            String artist = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            Bitmap art = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); view.setPadding(dp(10), dp(5), dp(10), dp(5));
            GradientDrawable bg = new GradientDrawable(); bg.setColor(Color.BLACK); bg.setCornerRadius(dp(26));
            bg.setStroke(1, 0x55FFFFFF); view.setBackground(bg);
            LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); view.addView(top, -1, dp(open ? 48 : 24));
            ImageView img = new ImageView(this); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (art != null) img.setImageBitmap(art); else img.setImageResource(R.drawable.icon);
            top.addView(img, dp(open ? 44 : 22), dp(open ? 44 : 22));
            top.addView(text(title == null ? "Музыка" : open && artist != null ? title + " · " + artist : title, open ? 15 : 12, this::toggle),
                new LinearLayout.LayoutParams(0, -1, 1));
            top.addView(text("♫", 16, this::toggle), dp(24), -1);
            if (open) {
                LinearLayout row = new LinearLayout(this); view.addView(row, -1, dp(46));
                MediaController.TransportControls t = player.getTransportControls();
                boolean on = playing(player);
                row.addView(text("⏮", 22, t::skipToPrevious), new LinearLayout.LayoutParams(0, -1, 1));
                row.addView(text(on ? "⏸" : "▶", 22, () -> { if (on) t.pause(); else t.play(); }), new LinearLayout.LayoutParams(0, -1, 1));
                row.addView(text("⏭", 22, t::skipToNext), new LinearLayout.LayoutParams(0, -1, 1));
            }
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(dp(open ? 320 : 180), -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; lp.y = dp(Draw.prefs(this).getInt("isy", 4));
            getSystemService(WindowManager.class).addView(view, lp);
        });
    }
}
