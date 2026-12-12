package com.armatura.widgetlab;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.graphics.drawable.Drawable;
import android.service.notification.StatusBarNotification;
import android.bluetooth.*;
import android.content.*;
import android.content.res.Configuration;
import android.content.pm.ApplicationInfo;
import android.graphics.*;
import android.hardware.display.DisplayManager;
import android.media.MediaMetadata;
import android.media.session.*;
import android.media.session.MediaController;
import android.os.*;
import android.service.notification.NotificationListenerService;
import android.view.*;
import android.widget.*;
import java.util.List;
// читает только музыкальные сессии, тексты уведомлений не обрабатываются
public class Island extends NotificationListenerService {
    static Island live;
    final Handler h = new Handler(Looper.getMainLooper());
    MediaSessionManager sessions; MediaController player; IslandView.Root view; View pill;
    boolean open, edit; long demoUntil, noteUntil; int hp = -1;
    String noteTitle, noteText; Bitmap noteIcon; PendingIntent noteIntent; boolean noteOpen, listOpen, callIncoming, editMsg, callCollapsed; long callExpandAt; IslandView.Msg call; java.util.List<Notification.Action> callActs = new java.util.ArrayList<>(); long listUntil, demoListUntil;
    final java.util.ArrayList<IslandView.Msg> msgs = new java.util.ArrayList<>(), demoMsgs = new java.util.ArrayList<>();
    IslandView.Msg msg(StatusBarNotification sbn) {
        Notification n = sbn.getNotification(); IslandView.Msg m = new IslandView.Msg();
        m.key = sbn.getKey(); m.pkg = sbn.getPackageName(); m.intent = n.contentIntent;
        CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE), x = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (x == null) x = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        m.title = t == null ? "" : t.toString(); m.text = x == null ? "" : x.toString();
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            m.app = pm.getApplicationLabel(pm.getApplicationInfo(m.pkg, 0)).toString();
            Drawable dr = pm.getApplicationIcon(m.pkg);
            m.icon = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888); dr.setBounds(0, 0, 96, 96); dr.draw(new Canvas(m.icon));
        } catch (Exception e) { m.app = m.pkg; }
        return m;
    }
    void openList() {
        listOpen = true; listUntil = System.currentTimeMillis() + 25000; noteUntil = 0; update();
        h.postDelayed(() -> { if (listOpen && System.currentTimeMillis() >= listUntil) { listOpen = false; update(); } }, 25100);
    }
    // сообщения: всплывающее окошко и список последних, в том числе в режиме «Не беспокоить» и в играх
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        SharedPreferences s = Draw.prefs(this);
        if (Notification.CATEGORY_CALL.equals(sbn.getNotification().category) && s.getBoolean("iscall", true) && !sbn.getPackageName().equals(getPackageName())) {
            Notification cn = sbn.getNotification(); call = msg(sbn); callCollapsed = false; scheduleCollapse(); callIncoming = cn.extras.getInt("android.callType", 1) != 2;
            callActs = cn.actions == null ? new java.util.ArrayList<>() : java.util.Arrays.asList(cn.actions); update(); return;
        }
        boolean steam = sbn.getPackageName().equals(STEAM) && s.getBoolean("stm", true);
        if (!s.getBoolean("isnotif", false) && !steam || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if ((n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_GROUP_SUMMARY)) != 0) return;
        String cat = n.category == null ? "" : n.category;
        if (cat.equals(Notification.CATEGORY_TRANSPORT) || cat.equals(Notification.CATEGORY_PROGRESS) || cat.equals(Notification.CATEGORY_SERVICE)) return;
        String only = s.getString("isnotifapps", "");
        if (!steam && !only.isEmpty() && !("," + only).contains("," + sbn.getPackageName() + ",")) return;
        IslandView.Msg m = msg(sbn);
        if (steam) {
            String low = (m.title + " " + m.text).toLowerCase(), kind = null, key = null;
            if (low.matches("(?s).*(achievement|достижени|досягнен).*")) { kind = "Достижение"; key = "stmach"; }
            else if (low.matches("(?s).*(item|предмет|инвентар|інвентар|trade|обмен|обмін).*")) { kind = "Предмет"; key = "stmitem"; }
            else if (low.matches("(?s).*(playing|в игре|у грі|грає|in-game).*")) { kind = "Друг в игре"; key = "stmgame"; }
            else if (low.matches("(?s).*(sync|синхрон|steam guard).*")) { kind = "Синхронизация"; key = "stmsync"; }
            if (key != null && !s.getBoolean(key, true)) return;
            m.app = kind == null ? "Steam" : "Steam · " + kind;
        }
        if (m.title.isEmpty() && m.text.isEmpty()) return;
        for (int i = msgs.size() - 1; i >= 0; i--) if (msgs.get(i).key.equals(m.key)) msgs.remove(i);
        msgs.add(0, m); while (msgs.size() > 30) msgs.remove(msgs.size() - 1);
        if (s.getBoolean("isnotifdnd", false)) {
            boolean dnd = getSystemService(NotificationManager.class).getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
            if (!dnd && !hiddenFor(Layers.fg)) { update(); return; }
        }
        noteTitle = m.app + (m.title.isEmpty() ? "" : " · " + m.title); noteText = m.text; noteIcon = m.icon; noteIntent = m.intent; noteOpen = false;
        long ms = s.getInt("isnotifsec", 5) * 1000L; noteUntil = System.currentTimeMillis() + ms;
        update(); h.postDelayed(this::update, ms + 200);
    }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        boolean changed = false;
        if (call != null && call.key.equals(sbn.getKey())) { call = null; changed = true; }
        for (int i = msgs.size() - 1; i >= 0; i--) if (msgs.get(i).key.equals(sbn.getKey())) { msgs.remove(i); changed = true; }
        if (changed) update();
    }
    final MediaController.Callback changes = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { update(); }
        @Override public void onMetadataChanged(MediaMetadata m) { update(); }
        @Override public void onSessionDestroyed() { choose(sessions.getActiveSessions(me())); }
    };
    final MediaSessionManager.OnActiveSessionsChangedListener list = this::choose;
    // заряд наушников приходит системным сообщением, если наушники его отправляют
    final BroadcastReceiver bt = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = String.valueOf(i.getAction());
            if (a.endsWith("BATTERY_LEVEL_CHANGED")) { int l = i.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1); if (l >= 0) hp = l; }
            else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(a)) hp = -1;
            else poll();
            update();
        }
    };
    final Runnable ticker = new Runnable() { public void run() {
        if (view != null && view.bar != null && player != null) view.bar.set(Math.max(0, progress()));
        h.postDelayed(this, 1000);
    } };
    final DisplayManager.DisplayListener rot = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { }
        @Override public void onDisplayRemoved(int id) { }
        @Override public void onDisplayChanged(int id) { update(); }
    };
    boolean landscape() { Point p = new Point(); getSystemService(WindowManager.class).getDefaultDisplay().getRealSize(p); return p.x > p.y; }
    // игры определяются по категории приложения или по списку, который выбрал пользователь
    boolean hiddenFor(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        SharedPreferences s = Draw.prefs(this);
        if (pkg.startsWith("com.nvidia.geforcenow") && s.getBoolean("ishidegames", true)) return true;
        if (("," + s.getString("ishideapps", "") + ",").contains("," + pkg + ",")) return true;
        if (!s.getBoolean("ishidegames", true)) return false;
        try { ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0); return ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0; }
        catch (Exception e) { return false; }
    }
    ComponentName me() { return new ComponentName(this, Island.class); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); update(); }
    @Override public void onListenerConnected() {
        live = this;
        sessions = getSystemService(MediaSessionManager.class);
        sessions.addOnActiveSessionsChangedListener(list, me(), h);
        IntentFilter f = new IntentFilter("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED");
        f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED); f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(bt, f, Context.RECEIVER_EXPORTED); else registerReceiver(bt, f);
        getSystemService(DisplayManager.class).registerDisplayListener(rot, h);
        registerReceiver(pw, new IntentFilter(Intent.ACTION_POWER_CONNECTED));
        registerReceiver(batRx, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        poll();
        choose(sessions.getActiveSessions(me()));
    }
    @Override public void onListenerDisconnected() {
        live = null;
        try { unregisterReceiver(bt); } catch (Exception ignored) { }
        getSystemService(DisplayManager.class).unregisterDisplayListener(rot);
        try { unregisterReceiver(pw); unregisterReceiver(batRx); } catch (Exception ignored) { }
        if (sessions != null) sessions.removeOnActiveSessionsChangedListener(list);
        if (player != null) player.unregisterCallback(changes);
        remove();
    }
    final BroadcastReceiver pw = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!Draw.prefs(c).getBoolean("ischarge", true)) return;
            Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int lv = b == null ? 0 : b.getIntExtra("level", 0) * 100 / Math.max(1, b.getIntExtra("scale", 100));
            Bitmap ic = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(ic); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF33CC66); cv.drawCircle(48, 48, 48, p); p.setColor(Color.WHITE);
            Path q = new Path(); q.moveTo(54, 14); q.lineTo(26, 54); q.lineTo(46, 54); q.lineTo(40, 82); q.lineTo(70, 40); q.lineTo(50, 40); q.close(); cv.drawPath(q, p);
            noteTitle = "Зарядка"; noteText = lv + "% · заряжается"; noteIcon = ic; noteIntent = null; noteOpen = false;
            h.postDelayed(() -> {
                String inf = Draw.chargeInfo(Island.this);
                if ("Зарядка".equals(noteTitle) && System.currentTimeMillis() < noteUntil && !inf.isEmpty()) { noteText = lv + "% · " + inf; update(); }
            }, 1300);
            noteUntil = System.currentTimeMillis() + 5000; update(); h.postDelayed(Island.this::update, 5200);
        }
    };
    void poll() {
        try {
            int best = -1;
            for (BluetoothDevice d : getSystemService(BluetoothManager.class).getAdapter().getBondedDevices()) {
                int v = (Integer) d.getClass().getMethod("getBatteryLevel").invoke(d);
                if (v >= 0 && v <= 100) best = Math.max(best, v);
            }
            if (best >= 0) hp = best;
        } catch (Throwable ignored) { }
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
    float progress() {
        try {
            MediaMetadata m = player.getMetadata(); PlaybackState st = player.getPlaybackState();
            long dur = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
            if (st == null || dur <= 0) return -1;
            long pos = st.getPosition();
            if (st.getState() == PlaybackState.STATE_PLAYING) pos += (long) ((SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime()) * st.getPlaybackSpeed());
            return Math.max(0, Math.min(1, pos / (float) dur));
        } catch (Exception e) { return -1; }
    }
    void seekBy(long ms) {
        try {
            long dur = player.getMetadata().getLong(MediaMetadata.METADATA_KEY_DURATION);
            player.getTransportControls().seekTo(Math.max(0, Math.min(dur, (long) (progress() * dur) + ms)));
        } catch (Exception ignored) { }
    }
    static final String STEAM = "com.valvesoftware.android.steam.community";
    String gamePkg; long gameStart; int lastLevel = -1;
    Bitmap iconOf(String pkg) {
        try { Drawable dr = getPackageManager().getApplicationIcon(pkg); Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888); dr.setBounds(0, 0, 96, 96); dr.draw(new Canvas(b)); return b; }
        catch (Exception e) { return null; }
    }
    String labelOf(String pkg) {
        try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { return pkg; }
    }
    // через несколько секунд карточка звонка сама сворачивается в кружок, нажатие на кружок снова раскрывает её
    void scheduleCollapse() {
        int sec = Draw.prefs(this).getInt("callauto", 6); callExpandAt = System.currentTimeMillis();
        if (sec > 0) h.postDelayed(() -> { if (call != null && !callCollapsed && System.currentTimeMillis() - callExpandAt >= sec * 1000L - 100) { callCollapsed = true; update(); } }, sec * 1000L);
    }
    void showNote(String title, String text, Bitmap icon, long ms) {
        noteTitle = title; noteText = text; noteIcon = icon; noteIntent = null; noteOpen = false;
        noteUntil = System.currentTimeMillis() + ms; update(); h.postDelayed(this::update, ms + 200);
    }
    // игра запущена или закрыта: короткое окошко с иконкой и временем сессии
    void fgChanged(String old, String pk) {
        if (!Draw.prefs(this).getBoolean("gamelaunch", true)) return;
        boolean g = hiddenFor(pk);
        if (g && !pk.equals(gamePkg)) { gamePkg = pk; gameStart = System.currentTimeMillis(); showNote("Вы в игре", labelOf(pk), iconOf(pk), 3500); }
        else if (!g && gamePkg != null) {
            long min = (System.currentTimeMillis() - gameStart) / 60000; String name = labelOf(gamePkg), was = gamePkg; gamePkg = null;
            if (min >= 2) showNote("Игра закончена", name + " · " + (min >= 60 ? min / 60 + " ч " + min % 60 + " мин" : min + " мин"), iconOf(was), 4500);
        }
    }
    void lowAlert(int lv) {
        Bitmap ic = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(ic); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFE53935); cv.drawCircle(48, 48, 48, p); p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6);
        cv.drawRoundRect(28, 30, 68, 70, 8, 8, p); p.setStyle(Paint.Style.FILL); cv.drawRect(41, 24, 55, 30, p); cv.drawRect(34, 62 - lv * 28 / 100f, 62, 64, p);
        showNote("Низкий заряд", lv + "% · подключи зарядку", ic, 6000);
    }
    final BroadcastReceiver batRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int lv = i.getIntExtra("level", 0) * 100 / Math.max(1, i.getIntExtra("scale", 100)); boolean plug = i.getIntExtra("plugged", 0) != 0;
            SharedPreferences s = Draw.prefs(c);
            if (lastLevel >= 0 && !plug && s.getBoolean("lowon", true)) {
                for (String t : s.getString("lowlevels", "20,10,5").split(",")) {
                    try { int th = Integer.parseInt(t.trim()); if (lastLevel > th && lv <= th) { lowAlert(lv); break; } } catch (Exception ignored) { }
                }
            }
            lastLevel = lv;
        }
    };
    final java.util.HashMap<String, Bitmap> artCache = new java.util.HashMap<>(); final java.util.HashSet<String> artLoading = new java.util.HashSet<>();
    // обложка берётся из метаданных плеера, а если там только ссылка, она подгружается отдельно
    Bitmap artOf(MediaMetadata m) {
        if (m == null) return null;
        for (String k : new String[] {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) { Bitmap b = m.getBitmap(k); if (b != null) return b; }
        for (String k : new String[] {MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI}) {
            String u = m.getString(k); if (u == null || u.isEmpty()) continue;
            Bitmap c = artCache.get(u); if (c != null) return c;
            if (artLoading.add(u)) new Thread(() -> {
                try {
                    Bitmap b;
                    if (u.startsWith("http")) { byte[] dt = Main.get(u); b = BitmapFactory.decodeByteArray(dt, 0, dt.length); }
                    else try (java.io.InputStream in = getContentResolver().openInputStream(android.net.Uri.parse(u))) { b = BitmapFactory.decodeStream(in); }
                    if (b != null) { if (artCache.size() > 20) artCache.clear(); artCache.put(u, Bitmap.createScaledBitmap(b, 256, 256, true)); h.post(this::update); }
                } catch (Throwable ignored) { }
                artLoading.remove(u);
            }).start();
        }
        return null;
    }
    String lastSig;
    void remove() {
        lastSig = null;
        h.removeCallbacks(ticker);
        if (view != null) { try { getSystemService(WindowManager.class).removeView(view); } catch (Exception ignored) { } view = null; }
    }
    void demoList() {
        demoMsgs.clear();
        Bitmap ic = BitmapFactory.decodeResource(getResources(), R.drawable.icon);
        String[][] d = {{"Telegram", "Дарья", "Ты где? Уже все собрались, ждём только тебя"}, {"Discord", "Игровой чат · Макс", "Заходим в катку через 5 минут, не опаздывай"},
            {"monobank", "Покупка", "−249,00 ₴ · Сільпо · Баланс 4 120,50 ₴"}};
        for (String[] r : d) { IslandView.Msg m = new IslandView.Msg(); m.app = r[0]; m.title = r[1]; m.text = r[2]; m.icon = ic; demoMsgs.add(m); }
        demoListUntil = System.currentTimeMillis() + 12000; update(); h.postDelayed(this::update, 12200);
    }
    void demoNote() {
        noteTitle = "Алекс"; noteText = "Привет! Го в игру вечером? Я уже в лобби, жду тебя. Если не зайдёшь, начну без тебя.";
        noteIcon = BitmapFactory.decodeResource(getResources(), R.drawable.icon); noteIntent = null; noteOpen = false;
        noteUntil = System.currentTimeMillis() + 7000; update(); h.postDelayed(this::update, 7200);
    }
    void demo() { demoUntil = System.currentTimeMillis() + 4000; update(); h.postDelayed(this::update, 4100); }
    void toggle() { open = !open; update(); }
    void startEdit() {
        if (!android.provider.Settings.canDrawOverlays(this)) return;
        edit = true;
        LinearLayout row = new LinearLayout(this); row.setBackgroundColor(0xEE1A1126); row.setPadding(24, 12, 24, 12);
        for (String t : new String[] {"−", "+", "Сообщение", "Готово"}) {
            TextView b = new TextView(this); b.setText(t); b.setTextColor(Color.WHITE); b.setTextSize(22); b.setPadding(36, 12, 36, 12);
            b.setOnClickListener(v -> {
                if (t.equals("Сообщение")) { editMsg = !editMsg; update(); return; }
                if (t.equals("Готово")) { edit = false; editMsg = false; if (pill != null) { getSystemService(WindowManager.class).removeView(pill); pill = null; } update(); return; }
                String sk = editMsg ? "nsscale" : "isscale"; int cur = Draw.gk(this, sk, 100);
                Draw.prefs(this).edit().putInt(Draw.k(this, sk), Math.max(50, Math.min(200, cur + (t.equals("+") ? 10 : -10)))).apply(); update();
            });
            row.addView(b);
        }
        pill = row;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.y = 160;
        try { getSystemService(WindowManager.class).addView(pill, lp); } catch (Exception e) { pill = null; edit = false; return; }
        update();
    }
    void update() {
        h.post(() -> {
            h.removeCallbacks(ticker);
            SharedPreferences s = Draw.prefs(this);
            boolean note = System.currentTimeMillis() < noteUntil;
            boolean callMode = call != null && s.getBoolean("iscall", true);
            boolean demoL = System.currentTimeMillis() < demoListUntil, listMode = !callMode && (demoL || listOpen && !msgs.isEmpty());
            boolean msgView = note || listMode || callMode || edit && editMsg;
            boolean fake = edit || System.currentTimeMillis() < demoUntil, on = player != null && playing(player);
            int mode = s.getInt("ismode", 0);
            boolean music = mode != 1 && player != null && (on || open), apps = mode != 0;
            if (live == null || !note && !listMode && !callMode && (!music && !apps && !fake || !fake && !s.getBoolean("isl", false))
                    || !android.provider.Settings.canDrawOverlays(this)) { remove(); return; }
            if (!fake && !note && !listMode && !callMode && (s.getBoolean("ishide", true) && landscape() || hiddenFor(Layers.fg))) { remove(); return; }
            MediaMetadata m = music && player != null ? player.getMetadata() : null;
            IslandView.Data d = new IslandView.Data();
            d.music = music || fake; d.apps = apps; d.open = open; d.playing = on || fake && player == null;
            d.battery = s.getBoolean("ishp", false) ? hp : -1;
            d.title = m != null ? m.getString(MediaMetadata.METADATA_KEY_TITLE) : fake ? "Название трека" : apps ? "Приложения" : null;
            d.artist = m == null ? (fake ? "Исполнитель" : null) : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            d.art = artOf(m);
            d.progress = music && player != null ? progress() : fake ? .4f : -1;
            MediaController.TransportControls t = player == null ? null : player.getTransportControls();
            long dur = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
            d.toggle = this::toggle;
            d.prev = () -> { if (t != null) t.skipToPrevious(); };
            d.next = () -> { if (t != null) t.skipToNext(); };
            d.play = () -> { if (t != null) { if (on) t.pause(); else t.play(); } };
            d.back = () -> seekBy(-10000); d.fwd = () -> seekBy(10000);
            d.seek = f -> { if (t != null && dur > 0) t.seekTo((long) (f * dur)); };
            d.openApp = () -> { try { PendingIntent pi = player.getSessionActivity(); if (pi != null) pi.send(); } catch (Exception ignored) { } };
            for (String pkg : s.getString("isapps", "").split(",")) if (!pkg.isEmpty()) d.pkgs.add(pkg);
            d.launch = pkg -> {
                Intent go = getPackageManager().getLaunchIntentForPackage(pkg);
                if (go != null) { open = false; startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); update(); }
            };
            if (note && !listMode && !callMode) {
                d.note = true; d.music = false; d.open = true; d.title = noteTitle; d.artist = noteText; d.art = noteIcon;
                d.noteFull = noteOpen;
                // первое нажатие раскрывает сообщение, чтобы его прочитать, второе открывает приложение
                d.toggle = this::openList;
            }
            if (callMode) {
                d.note = true; d.music = false; d.apps = false; d.open = true; d.title = callIncoming ? "Входящий звонок" : "Звонок";
                d.artist = call.title.isEmpty() ? call.text : call.title; d.art = call.icon; d.collapsed = callCollapsed;
                d.toggle = () -> { callCollapsed = !callCollapsed; if (!callCollapsed) scheduleCollapse(); update(); };
                d.acts = new java.util.ArrayList<>(); d.actRuns = new java.util.ArrayList<>();
                for (Notification.Action act : callActs) {
                    d.acts.add(String.valueOf(act.title));
                    d.actRuns.add(() -> { try { if (act.actionIntent != null) act.actionIntent.send(); } catch (Exception ignored) { } });
                }
            }
            if (edit && editMsg && !note && !listMode && !callMode) {
                d.note = true; d.music = false; d.apps = false; d.open = true; d.title = "Telegram · Алекс"; d.artist = "Так будет выглядеть сообщение";
                d.art = BitmapFactory.decodeResource(getResources(), R.drawable.icon);
            }
            d.card = d.note && !callMode && !listMode && landscape();
            d.longPress = () -> { if (!msgs.isEmpty()) openList(); };
            if (listMode) {
                d.list = new java.util.ArrayList<>(demoL ? demoMsgs : msgs); d.open = true; d.music = false; d.apps = false;
                d.clear = () -> { msgs.clear(); demoMsgs.clear(); demoListUntil = 0; listOpen = false; update(); };
                d.close = () -> { demoListUntil = 0; listOpen = false; update(); };
                d.openMsg = mm -> { try { if (mm.intent != null) mm.intent.send(); } catch (Exception ignored) { } listOpen = false; demoListUntil = 0; update(); };
            }
            // окно пересоздаётся только при изменении данных или настроек, иначе только двигается полоса песни
            StringBuilder sg = new StringBuilder();
            sg.append(d.title).append('|').append(d.artist).append('|').append(d.open).append(d.playing).append(d.note).append(d.music).append(d.apps)
              .append(d.battery).append(d.list == null ? -1 : d.list.size()).append(d.list != null && !d.list.isEmpty() ? d.list.get(0).text : "")
              .append(d.acts == null ? 0 : d.acts.size()).append(edit).append(note).append(listMode).append(callMode).append(demoL)
              .append(d.art == null ? 0 : d.art.getGenerationId()).append(msgView).append(d.collapsed).append(d.card).append(msgView ? IslandView.widthMsg(this) : IslandView.width(this, open));
            for (java.util.Map.Entry<String, ?> en : s.getAll().entrySet()) if (en.getKey().startsWith("is") || en.getKey().startsWith("ns")) sg.append(en.getKey()).append(en.getValue());
            String sig = sg.toString();
            if (view != null && sig.equals(lastSig)) {
                if (view.bar != null) view.bar.set(Math.max(0, d.progress));
                if (open && d.music && on && s.getBoolean("isprog", true)) h.postDelayed(ticker, 1000);
                return;
            }
            lastSig = sig;
            IslandView.Root old = view;
            view = d.card ? IslandView.buildCard(this, d) : IslandView.build(this, d); view.block = edit;
            float dn = getResources().getDisplayMetrics().density;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(d.collapsed ? IslandView.circle(this) : d.card ? IslandView.cardWidth(this) : msgView ? IslandView.widthMsg(this) : IslandView.width(this, open), -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
            lp.gravity = (s.getInt("ispos", 0) == 0 ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL;
            lp.preferredRefreshRate = 120f;
            int px = s.getInt(Draw.k(this, "isx"), s.getInt("isx", 0)), py = s.getInt(Draw.k(this, "isy"), s.getInt("isy", 4));
            if (msgView) { px = s.getInt(Draw.k(this, "nsx"), s.getInt("nsx", px)); py = s.getInt(Draw.k(this, "nsy"), s.getInt("nsy", py)); }
            String pb = msgView ? "ns" : "is";
            lp.y = (int) (py * dn); lp.x = (int) (px * dn);
            if (d.card && !s.contains(Draw.k(this, "nsx"))) { lp.gravity = Gravity.TOP | Gravity.END; lp.x = (int) (12 * dn); lp.y = (int) (12 * dn); }
            if (edit) {
                int sign = s.getInt("ispos", 0) == 0 ? 1 : -1; float[] o = new float[2];
                view.setOnTouchListener((vw, ev) -> {
                    if (ev.getAction() == MotionEvent.ACTION_DOWN) { o[0] = ev.getRawX() - lp.x; o[1] = ev.getRawY() - sign * lp.y; }
                    else if (ev.getAction() == MotionEvent.ACTION_MOVE) {
                        lp.x = (int) (ev.getRawX() - o[0]); lp.y = (int) (sign * (ev.getRawY() - o[1]));
                        getSystemService(WindowManager.class).updateViewLayout(view, lp);
                    } else if (ev.getAction() == MotionEvent.ACTION_UP) {
                        s.edit().putInt(Draw.k(this, pb + "x"), Math.round(lp.x / dn)).putInt(Draw.k(this, pb + "y"), Math.max(0, Math.round(lp.y / dn))).apply();
                    }
                    return true;
                });
            }
            try { getSystemService(WindowManager.class).addView(view, lp); } catch (Exception e) { view = null; return; }
            if (old != null) { try { getSystemService(WindowManager.class).removeView(old); } catch (Exception ignored) { } }
            if (open && d.music && on && s.getBoolean("isprog", true)) h.postDelayed(ticker, 1000);
        });
    }
}
