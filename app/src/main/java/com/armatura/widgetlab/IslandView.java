package com.armatura.widgetlab;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import java.util.function.Consumer;
// рисует островок: им пользуются и сам островок, и предпросмотр в приложении
class IslandView {
    static class Data {
        String title, artist; Bitmap art; boolean music, apps, playing, open, fake, note, noteFull, collapsed, card;
        List<String> acts; List<Runnable> actRuns;
        List<Msg> list; Runnable clear, close, longPress; Consumer<Msg> openMsg; float progress = -1; int battery = -1;
        Runnable toggle, prev, play, next, back, fwd, openApp; Consumer<Float> seek; List<String> pkgs = new ArrayList<>(); Consumer<String> launch;
    }
    static class Msg { String key = "", pkg, app = "", title = "", text = ""; Bitmap icon; android.app.PendingIntent intent; }
    static TextView txt(Context c, String s, float sp, int color, float den, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextColor(color); t.setTextSize(sp * den / c.getResources().getDisplayMetrics().density);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t;
    }
    // список последних сообщений: откуда пришло, от кого и текст
    static void list(Context c, Root v, Data d, float den, int tx) {
        LinearLayout head = new LinearLayout(c); head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(txt(c, "Сообщения · " + d.list.size(), 15, tx, den, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView clr = txt(c, "Очистить", 12, tx, den, false); clr.setPadding(dp(den, 10), dp(den, 6), dp(den, 10), dp(den, 6));
        clr.setOnClickListener(x -> { if (d.clear != null) d.clear.run(); });
        TextView cl = txt(c, "✕", 16, tx, den, false); cl.setPadding(dp(den, 10), dp(den, 6), dp(den, 6), dp(den, 6));
        cl.setOnClickListener(x -> { if (d.close != null) d.close.run(); });
        head.addView(clr); head.addView(cl);
        v.addView(head, -1, dp(den, 40));
        ScrollView sv = new ScrollView(c); LinearLayout col = new LinearLayout(c); col.setOrientation(LinearLayout.VERTICAL); sv.addView(col);
        for (Msg m : d.list) {
            LinearLayout row = new LinearLayout(c); row.setPadding(0, dp(den, 6), 0, dp(den, 6));
            ImageView ic = new ImageView(c); ic.setImageBitmap(m.icon != null ? m.icon : placeholder(m.app));
            row.addView(ic, new LinearLayout.LayoutParams(dp(den, 38), dp(den, 38)));
            LinearLayout tc = new LinearLayout(c); tc.setOrientation(LinearLayout.VERTICAL); tc.setPadding(dp(den, 10), 0, 0, 0);
            TextView a = txt(c, m.app + (m.title.isEmpty() ? "" : " · " + m.title), 12, tx & 0xCCFFFFFF | 0xCC000000, den, true); a.setSingleLine();
            a.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView b = txt(c, m.text, 14, tx, den, false); b.setMaxLines(3); b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tc.addView(a); tc.addView(b); row.addView(tc, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(x -> { if (d.openMsg != null) d.openMsg.accept(m); });
            col.addView(row);
        }
        if (d.list.isEmpty()) col.addView(txt(c, "Нет сообщений", 14, tx, den, false));
        v.addView(sv, -1, Math.min(dp(den, 340), dp(den, 64) * Math.max(1, d.list.size())));
    }
    static class Root extends LinearLayout {
        boolean block; Bar bar;
        Root(Context c) { super(c); }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return block; }
    }
    static class Bar extends View {
        float f; Consumer<Float> seek; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); int color;
        Bar(Context c) { super(c); }
        void set(float v) { f = v; invalidate(); }
        @Override protected void onDraw(Canvas cv) {
            float h = getHeight() / 4f, y = getHeight() / 2f - h / 2, w = getWidth();
            p.setColor(color & 0x55FFFFFF | 0x55000000); cv.drawRoundRect(0, y, w, y + h, h, h, p);
            p.setColor(color); cv.drawRoundRect(0, y, w * f, y + h, h, h, p); cv.drawCircle(w * f, y + h / 2, h * 1.6f, p);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (seek == null) return false;
            getParent().requestDisallowInterceptTouchEvent(true);
            f = Math.max(0, Math.min(1, e.getX() / getWidth())); invalidate();
            if (e.getAction() == MotionEvent.ACTION_UP) seek.accept(f);
            return true;
        }
    }
    // значки рисуются кодом, поэтому одного цвета с текстом и без эмодзи
    static class Ic extends View {
        final int type, color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Ic(Context c, int type, int color) { super(c); this.type = type; this.color = color; }
        void tri(Canvas cv, float... a) { Path q = new Path(); q.moveTo(a[0], a[1]); q.lineTo(a[2], a[3]); q.lineTo(a[4], a[5]); q.close(); cv.drawPath(q, p); }
        @Override protected void onDraw(Canvas cv) {
            float u = Math.min(getWidth(), getHeight()) / 24f;
            cv.translate((getWidth() - 24 * u) / 2, (getHeight() - 24 * u) / 2); cv.scale(u, u);
            p.setColor(color); p.setStyle(Paint.Style.FILL); p.setStrokeWidth(2f); p.setStrokeCap(Paint.Cap.ROUND);
            switch (type) {
                case 0: cv.drawRect(5, 5, 7.5f, 19, p); tri(cv, 19, 5, 9, 12, 19, 19); break;
                case 1: tri(cv, 8, 5, 19, 12, 8, 19); break;
                case 2: cv.drawRoundRect(6, 5, 10, 19, 1.5f, 1.5f, p); cv.drawRoundRect(14, 5, 18, 19, 1.5f, 1.5f, p); break;
                case 3: cv.drawRect(16.5f, 5, 19, 19, p); tri(cv, 5, 5, 15, 12, 5, 19); break;
                case 4: case 5:
                    if (type == 5) cv.scale(-1, 1, 12, 12);
                    p.setStyle(Paint.Style.STROKE); cv.drawArc(4, 4, 20, 20, -50, 280, false, p);
                    p.setStyle(Paint.Style.FILL); tri(cv, 4, 2, 10, 5, 4, 8);
                    cv.scale(type == 5 ? -1 : 1, 1, 12, 12); p.setTextSize(8); p.setTextAlign(Paint.Align.CENTER); cv.drawText("10", 12, 15, p); break;
                case 6:
                    p.setStyle(Paint.Style.STROKE); cv.drawRoundRect(4, 7, 17, 20, 3, 3, p); cv.drawLine(11, 13, 20, 4, p); cv.drawLine(14, 4, 20, 4, p); cv.drawLine(20, 4, 20, 10, p); break;
                default:
                    p.setStyle(Paint.Style.STROKE); cv.drawArc(4, 3, 20, 19, 180, 180, false, p);
                    p.setStyle(Paint.Style.FILL); cv.drawRoundRect(3, 12, 7, 20, 2, 2, p); cv.drawRoundRect(17, 12, 21, 20, 2, 2, p);
            }
        }
    }
    static class Cover extends Drawable {
        final Bitmap b; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Cover(Bitmap b) { this.b = b; }
        @Override public void draw(Canvas cv) {
            Rect r = getBounds(); if (r.isEmpty()) return;
            float k = Math.max(r.width() / (float) b.getWidth(), r.height() / (float) b.getHeight());
            int w = (int) (r.width() / k), h = (int) (r.height() / k), x = (b.getWidth() - w) / 2, y = (b.getHeight() - h) / 2;
            cv.drawBitmap(b, new Rect(x, y, x + w, y + h), r, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    static Bitmap photo; static long photoTime;
    // если обложки нет, рисуется своя: цвета зависят от названия, а не иконка приложения
    static Bitmap placeholder(String s) {
        String t = s == null ? "" : s.contains(" · ") ? s.substring(s.lastIndexOf(" · ") + 3) : s;
        int hash = t.hashCode(); float hue = Math.abs(hash % 360);
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 96, 96, Color.HSVToColor(new float[] {hue, .65f, .85f}), Color.HSVToColor(new float[] {(hue + 50) % 360, .8f, .45f}), Shader.TileMode.CLAMP));
        cv.drawRoundRect(0, 0, 96, 96, 20, 20, p); p.setShader(null);
        p.setColor(0xDDFFFFFF); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(52);
        String ch = t.isEmpty() ? "♪" : t.substring(0, 1).toUpperCase(); if (!Character.isLetterOrDigit(ch.charAt(0))) ch = "♪";
        cv.drawText(ch, 48, 68, p);
        return b;
    }
    static Bitmap placeholderGray(String s) {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 96, 96, 0xFF4A4A4A, 0xFF111111, Shader.TileMode.CLAMP)); cv.drawRoundRect(0, 0, 96, 96, 20, 20, p); p.setShader(null);
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(52);
        cv.drawText(s == null || s.isEmpty() ? "?" : s.substring(0, 1).toUpperCase(), 48, 68, p); return b;
    }
    static int cardWidth(Context c) { return dp(c.getResources().getDisplayMetrics().density * Draw.gk(c, "nsscale", 100) / 100f, 240); }
    // горизонтальный экран: сообщение целиком в чёрно-белой квадратной карточке, как уведомление в Discord
    static Root buildCard(Context c, Data d) {
        float den = c.getResources().getDisplayMetrics().density * Draw.gk(c, "nsscale", 100) / 100f;
        String app = d.title == null ? "" : d.title, who = ""; int i = app.indexOf(" · ");
        if (i >= 0) { who = app.substring(i + 3); app = app.substring(0, i); }
        Root v = new Root(c); v.setOrientation(LinearLayout.VERTICAL); v.setPadding(dp(den, 14), dp(den, 12), dp(den, 14), dp(den, 12)); v.setMinimumHeight(dp(den, 150));
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF2000000); g.setCornerRadius(dp(den, 18)); g.setStroke(dp(den, 1), 0x66FFFFFF); v.setBackground(g);
        LinearLayout head = new LinearLayout(c); head.setGravity(Gravity.CENTER_VERTICAL); v.addView(head, -1, -2);
        ImageView ic = new ImageView(c); ic.setScaleType(ImageView.ScaleType.CENTER_CROP); ic.setImageBitmap(d.art != null ? d.art : placeholderGray(app)); head.addView(ic, dp(den, 28), dp(den, 28));
        TextView an = txt(c, app, 12, 0xFFB0B0B0, den, false); an.setPadding(dp(den, 8), 0, 0, 0); an.setSingleLine(); head.addView(an, new LinearLayout.LayoutParams(0, -2, 1));
        if (!who.isEmpty()) { TextView w = txt(c, who, 16, Color.WHITE, den, true); w.setPadding(0, dp(den, 8), 0, 0); w.setSingleLine(); w.setEllipsize(android.text.TextUtils.TruncateAt.END); v.addView(w); }
        TextView m = txt(c, d.artist == null ? "" : d.artist, 14, Color.WHITE, den, false); m.setPadding(0, dp(den, 4), 0, 0); m.setMaxLines(8); m.setEllipsize(android.text.TextUtils.TruncateAt.END); v.addView(m);
        v.setOnClickListener(x -> { if (d.toggle != null) d.toggle.run(); }); return v;
    }
    static int dp(float den, float v) { return (int) (v * den); }
    static int circle(Context c) { return dp(c.getResources().getDisplayMetrics().density * Draw.gk(c, "nsscale", 100) / 100f, 44); }
    static int width(Context c, boolean open) {
        SharedPreferences s = Draw.prefs(c);
        return dp(c.getResources().getDisplayMetrics().density * Draw.gk(c, "isscale", 100) / 100f, Draw.gk(c, "isw", 180) + (open ? 140 : 0));
    }
    // окошко сообщений, звонков и списка имеет свои размер и ширину
    static int widthMsg(Context c) {
        return dp(c.getResources().getDisplayMetrics().density * Draw.gk(c, "nsscale", 100) / 100f, Draw.gk(c, "nsw", 320));
    }
    static Root build(Context c, Data d) {
        SharedPreferences s = Draw.prefs(c);
        float den = c.getResources().getDisplayMetrics().density * Draw.gk(c, d.note || d.list != null ? "nsscale" : "isscale", 100) / 100f;
        int tx = Color.parseColor(s.getString("istx", "#ffffff")), rad = dp(den, d.collapsed ? 40 : s.getInt("isr", 26));
        Root v = new Root(c); v.setOrientation(LinearLayout.VERTICAL); v.setPadding(dp(den, 10), dp(den, 5), dp(den, 10), dp(den, 5));
        GradientDrawable base = new GradientDrawable(); int fill = Color.parseColor(s.getString("isbg", "#000000"));
        base.setColor(Color.argb(s.getInt("isa", 100) * 255 / 100, Color.red(fill), Color.green(fill), Color.blue(fill))); base.setCornerRadius(rad);
        Drawable bg = base; File pf = new File(c.getFilesDir(), "islandbg");
        if (pf.exists() && s.getBoolean("isphoto", true)) {
            if (photo == null || photoTime != pf.lastModified()) {
                Bitmap b = Draw.load(pf, 700); photoTime = pf.lastModified();
                photo = b;
            }
            if (photo != null) {
                GradientDrawable dim = new GradientDrawable(); dim.setColor(0x88000000); dim.setCornerRadius(rad);
                Drawable bd = new Cover(photo);
                bg = new LayerDrawable(new Drawable[] {base, bd, dim});
            }
        }
        v.setBackground(bg); v.setClipToOutline(true);
        v.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), rad); } });
        GradientDrawable st = new GradientDrawable(); st.setColor(0); st.setCornerRadius(rad); st.setStroke(dp(den, 1), Color.parseColor(s.getString("isbd", "#55ffffff"))); v.setForeground(st);
        if (d.collapsed) {
            v.setPadding(dp(den, 6), dp(den, 6), dp(den, 6), dp(den, 6)); v.setGravity(Gravity.CENTER);
            ImageView ic = new ImageView(c); ic.setScaleType(ImageView.ScaleType.CENTER_CROP); ic.setImageBitmap(d.art != null ? d.art : placeholder(d.title));
            v.addView(ic, dp(den, 32), dp(den, 32)); v.setOnClickListener(x -> { if (d.toggle != null) d.toggle.run(); }); return v;
        }
        if (d.list != null) { list(c, v, d, den, tx); return v; }
        LinearLayout top = new LinearLayout(c); top.setGravity(Gravity.CENTER_VERTICAL); v.addView(top, -1, d.noteFull ? -2 : dp(den, d.open ? 48 : 24));
        if (s.getInt("isart", 0) == 0 && (d.music || d.note)) {
            ImageView img = new ImageView(c); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setImageBitmap(d.art != null ? d.art : placeholder(d.title));
            top.addView(img, dp(den, d.open ? 44 : 22), dp(den, d.open ? 44 : 22));
        }
        TextView t = new TextView(c); t.setText(d.note ? d.title + "\n" + d.artist : d.title == null ? "Музыка" : d.open && d.artist != null ? d.title + " · " + d.artist : d.title);
        t.setTextColor(tx); t.setTextSize((d.open ? 15 : 12) * den / c.getResources().getDisplayMetrics().density); if (d.note) t.setMaxLines(d.noteFull ? 8 : 2); else t.setSingleLine(); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER); t.setOnClickListener(x -> { if (d.toggle != null) d.toggle.run(); });
        t.setOnLongClickListener(x -> { if (d.longPress != null) d.longPress.run(); return true; });
        top.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        if (d.battery >= 0) {
            top.addView(new Ic(c, 7, tx), dp(den, 14), dp(den, 14));
            TextView b = new TextView(c); b.setText(d.battery + "%"); b.setTextColor(tx); b.setTextSize(10 * den / c.getResources().getDisplayMetrics().density);
            top.addView(b, new LinearLayout.LayoutParams(-2, -1));
        }
        if (d.acts != null && !d.acts.isEmpty()) {
            LinearLayout row = new LinearLayout(c); row.setPadding(0, dp(den, 4), 0, dp(den, 2)); v.addView(row, -1, -2);
            for (int i = 0; i < d.acts.size() && i < 3; i++) {
                int k = i; TextView b = txt(c, d.acts.get(i), 13, tx, den, true); b.setGravity(Gravity.CENTER); b.setSingleLine(); b.setEllipsize(android.text.TextUtils.TruncateAt.END);
                GradientDrawable g = new GradientDrawable(); g.setColor(i == d.acts.size() - 1 && d.acts.size() > 1 ? 0x6633CC66 : 0x44FFFFFF); g.setCornerRadius(dp(den, 18));
                b.setBackground(g); b.setPadding(dp(den, 6), dp(den, 10), dp(den, 6), dp(den, 10));
                b.setOnClickListener(x -> d.actRuns.get(k).run());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.setMargins(dp(den, 4), 0, dp(den, 4), 0); row.addView(b, lp);
            }
        }
        if (d.open && d.music && d.progress >= 0 && s.getBoolean("isprog", true)) {
            Bar bar = new Bar(c); bar.color = tx; bar.f = d.progress; bar.seek = d.seek; v.bar = bar; v.addView(bar, -1, dp(den, 18));
        }
        if (d.open && d.music) {
            LinearLayout row = new LinearLayout(c); v.addView(row, -1, dp(den, 46));
            int size = dp(den, s.getInt("isbs", 26));
            for (String id : s.getString("isbtns", "prev,play,next").split(",")) {
                int type; Runnable r;
                switch (id) {
                    case "prev": type = 0; r = d.prev; break;
                    case "play": type = d.playing ? 2 : 1; r = d.play; break;
                    case "next": type = 3; r = d.next; break;
                    case "back": type = 4; r = d.back; break;
                    case "fwd": type = 5; r = d.fwd; break;
                    case "open": type = 6; r = d.openApp; break;
                    default: continue;
                }
                FrameLayout cell = new FrameLayout(c); Runnable run = r;
                cell.setOnClickListener(x -> { if (run != null) run.run(); });
                cell.addView(new Ic(c, type, tx), new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
                row.addView(cell, new LinearLayout.LayoutParams(0, -1, 1));
            }
        }
        if (d.open && d.apps) {
            LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER); v.addView(row, -1, dp(den, 52));
            PackageManager pm = c.getPackageManager();
            for (String pkg : d.pkgs) {
                try {
                    ImageView ic = new ImageView(c); ic.setImageDrawable(pm.getApplicationIcon(pkg));
                    ic.setOnClickListener(x -> { if (d.launch != null) d.launch.accept(pkg); });
                    row.addView(ic, new LinearLayout.LayoutParams(dp(den, 42), dp(den, 42)));
                } catch (Exception ignored) { }
            }
        }
        return v;
    }
}
