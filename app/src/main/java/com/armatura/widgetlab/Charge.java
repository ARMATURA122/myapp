package com.armatura.widgetlab;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
// анимация при подключении зарядки: кольцо, волна или разряды с процентом
public class Charge extends View {
    final String script; final double loopLen; long start = SystemClock.uptimeMillis(); String info = ""; long infoAt; boolean edit; final int level, style, color; final long dur; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public Charge(Context c) {
        super(c);
        SharedPreferences s = Draw.prefs(c); Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        level = b == null ? 50 : b.getIntExtra("level", 50) * 100 / Math.max(1, b.getIntExtra("scale", 100));
        style = s.getInt("chstyle", 0); color = Color.parseColor(s.getString("chcol", "#33ff88")); dur = s.getInt("chsec", 3) * 1000L;
        script = s.getString("chscript", "ring.py"); loopLen = style == 6 ? Math.max(.5, Draw.loop(c, script)[1]) : 1;
    }
    int gv(String base, int def) { SharedPreferences s = Draw.prefs(getContext()); return s.getInt(Draw.k(getContext(), base), s.getInt(base, def)); }
    void bolt(Canvas cv, float cx, float cy, float u) {
        Path q = new Path(); q.moveTo(cx + .15f * u, cy - u); q.lineTo(cx - .55f * u, cy + .1f * u); q.lineTo(cx - .05f * u, cy + .1f * u);
        q.lineTo(cx - .2f * u, cy + u); q.lineTo(cx + .55f * u, cy - .15f * u); q.lineTo(cx + .05f * u, cy - .15f * u); q.close();
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); cv.drawPath(q, p);
    }
    @Override protected void onDraw(Canvas cv) {
        float t = (SystemClock.uptimeMillis() - start) / (float) dur;
        if (edit && t >= 1) { start = SystemClock.uptimeMillis(); t = 0; }
        if (t >= 1) return;
        float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight(), cx = w * gv("chx", 50) / 100f, cy = h * gv("chy", 50) / 100f;
        float a = Math.min(1, Math.min(t * 6, (1 - t) * 6)), e = 1 - (float) Math.pow(1 - Math.min(1, t * 1.6f), 3);
        int al = (int) (255 * a);
        cv.drawColor(Color.argb((int) (150 * a), 0, 0, 0));
        float R = Math.min(w, h) * .26f * gv("chscale", 100) / 100f;
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD);
        if (style == 0) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(10 * d); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(color); p.setAlpha(al / 4); cv.drawCircle(cx, cy, R, p);
            p.setAlpha(al); p.setShadowLayer(22 * d, 0, 0, color); cv.drawArc(cx - R, cy - R, cx + R, cy + R, -90, 360f * level / 100 * e, false, p); p.clearShadowLayer();
            bolt(cv, cx, cy - R * .42f, R * .2f);
        } else if (style == 1) {
            Path wv = new Path(); float top = h - h * level / 100f * e; wv.moveTo(0, h); wv.lineTo(0, top);
            for (float xx = 0; xx <= w; xx += 12) wv.lineTo(xx, top + (float) Math.sin(xx * .02 + t * 14) * 14 * d);
            wv.lineTo(w, h); wv.close();
            p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(0, top, 0, h, Color.argb((int) (150 * a), Color.red(color), Color.green(color), Color.blue(color)), Color.argb((int) (40 * a), Color.red(color), Color.green(color), Color.blue(color)), Shader.TileMode.CLAMP));
            cv.drawPath(wv, p); p.setShader(null); bolt(cv, cx, cy - R * .42f, R * .2f);
        } else if (style == 2) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * d);
            for (int k = 0; k < 3; k++) {
                float q = (t * 1.6f - k * .18f) % 1f; if (q < 0) continue;
                p.setColor(color); p.setAlpha((int) (al * (1 - q))); cv.drawCircle(cx, cy - R * .42f, R * (.3f + 1.6f * q), p);
            }
            bolt(cv, cx, cy - R * .42f, R * .3f);
        } else if (style == 3) {
            float bw = R, bh = R * 1.3f, bx = cx - bw / 2, by = cy - bh - R * .05f;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5 * d); p.setColor(color); p.setAlpha(al);
            cv.drawRoundRect(bx, by, bx + bw, by + bh, 14 * d, 14 * d, p);
            p.setStyle(Paint.Style.FILL); cv.drawRect(cx - bw * .18f, by - 9 * d, cx + bw * .18f, by, p);
            float top = by + bh - bh * level / 100f * e; cv.save(); cv.clipRect(bx, top, bx + bw, by + bh);
            p.setAlpha(al * 6 / 10); cv.drawRoundRect(bx + 7 * d, by + 7 * d, bx + bw - 7 * d, by + bh - 7 * d, 8 * d, 8 * d, p); cv.restore();
            bolt(cv, cx, by + bh / 2, R * .22f);
        } else if (style == 4) {
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 70; i++) {
                float q = (t * 2.2f + i / 70f) % 1f, ang = i * 2.399f + t * 2, rr = R * 2.2f * (1 - q);
                p.setColor(color); p.setAlpha((int) (al * q)); cv.drawCircle(cx + rr * (float) Math.cos(ang), cy + rr * (float) Math.sin(ang), d * (1 + 4 * q), p);
            }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(color); p.setAlpha(al / 2); cv.drawCircle(cx, cy, R * .9f, p);
            bolt(cv, cx, cy - R * .42f, R * .2f);
        } else if (style == 5) {
            RectF rf = new RectF(4 * d, 4 * d, w - 4 * d, h - 4 * d);
            int c0 = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color));
            SweepGradient sg = new SweepGradient(cx, cy, new int[] {c0, color, c0}, new float[] {0f, .25f, .5f});
            Matrix mx = new Matrix(); mx.setRotate(t * 720, cx, cy); sg.setLocalMatrix(mx);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7 * d); p.setColor(color); p.setAlpha(al / 5); cv.drawRoundRect(rf, 40 * d, 40 * d, p);
            p.setShader(sg); p.setAlpha(al); p.setShadowLayer(18 * d, 0, 0, color); cv.drawRoundRect(rf, 40 * d, 40 * d, p); p.setShader(null); p.clearShadowLayer();
            bolt(cv, cx, cy - R * .42f, R * .2f);
        } else {
            Bitmap[] fr = Layers.frames(getContext(), script); int[] rd = Layers.ready.get(script);
            int n = Math.max(1, rd == null ? 1 : rd[0]), idx = (int) ((SystemClock.uptimeMillis() - start) / 1000.0 / loopLen * 30) % n;
            if (fr[idx] != null) { float sz = Math.min(w, h) * .7f; cv.drawBitmap(fr[idx], null, new RectF(cx - sz / 2, cy - sz * .75f, cx + sz / 2, cy + sz * .25f), p); }
        }
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setAlpha(al); p.setTextSize(R * .55f); p.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText((int) (level * e) + "%", cx, cy + R * .25f, p);
        p.setTextSize(R * .16f); p.setAlpha(al * 7 / 10); cv.drawText("Зарядка", cx, cy + R * .55f, p);
        if (SystemClock.uptimeMillis() - infoAt > 700) { infoAt = SystemClock.uptimeMillis(); info = Draw.prefs(getContext()).getBoolean("chinfo", true) ? Draw.chargeInfo(getContext()) : ""; }
        p.setTextSize(R * .15f); p.setAlpha(al * 8 / 10); cv.drawText(info, cx, cy + R * .82f, p);
        postInvalidateOnAnimation();
    }
}
