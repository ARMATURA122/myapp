package com.armatura.widgetlab;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
// анимация при подключении зарядки: кольцо, волна или разряды с процентом
public class Charge extends View {
    final long start = SystemClock.uptimeMillis(); final int level, style, color; final long dur; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public Charge(Context c) {
        super(c);
        SharedPreferences s = Draw.prefs(c); Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        level = b == null ? 50 : b.getIntExtra("level", 50) * 100 / Math.max(1, b.getIntExtra("scale", 100));
        style = s.getInt("chstyle", 0); color = Color.parseColor(s.getString("chcol", "#33ff88")); dur = s.getInt("chsec", 3) * 1000L;
    }
    void bolt(Canvas cv, float cx, float cy, float u) {
        Path q = new Path(); q.moveTo(cx + .15f * u, cy - u); q.lineTo(cx - .55f * u, cy + .1f * u); q.lineTo(cx - .05f * u, cy + .1f * u);
        q.lineTo(cx - .2f * u, cy + u); q.lineTo(cx + .55f * u, cy - .15f * u); q.lineTo(cx + .05f * u, cy - .15f * u); q.close();
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); cv.drawPath(q, p);
    }
    @Override protected void onDraw(Canvas cv) {
        float t = (SystemClock.uptimeMillis() - start) / (float) dur;
        if (t >= 1) return;
        float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2;
        float a = Math.min(1, Math.min(t * 6, (1 - t) * 6)), e = 1 - (float) Math.pow(1 - Math.min(1, t * 1.6f), 3);
        int al = (int) (255 * a);
        cv.drawColor(Color.argb((int) (150 * a), 0, 0, 0));
        float R = Math.min(w, h) * .26f;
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
        } else {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * d);
            for (int k = 0; k < 3; k++) {
                float q = (t * 1.6f - k * .18f) % 1f; if (q < 0) continue;
                p.setColor(color); p.setAlpha((int) (al * (1 - q))); cv.drawCircle(cx, cy - R * .42f, R * (.3f + 1.6f * q), p);
            }
            bolt(cv, cx, cy - R * .42f, R * .3f);
        }
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setAlpha(al); p.setTextSize(R * .55f); p.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText((int) (level * e) + "%", cx, cy + R * .25f, p);
        p.setTextSize(R * .16f); p.setAlpha(al * 7 / 10); cv.drawText("Зарядка", cx, cy + R * .55f, p);
        postInvalidateOnAnimation();
    }
}
