package com.armatura.widgetlab;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
// эффекты на экране: снег, дождь, гроза, ночное небо с луной; настройки читаются каждый кадр
public class Snow extends View {
    float[] x = new float[0], y, r, v, ph; int n; long last, nextFlash; float flash; boolean demo;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final java.util.Random rnd = new java.util.Random();
    public Snow(Context c) { super(c); p.setTextAlign(Paint.Align.CENTER); }
    void next(boolean light) { if (light) postInvalidateDelayed(66); else postInvalidateOnAnimation(); }
    void init(int count) {
        n = count; x = new float[n]; y = new float[n]; r = new float[n]; v = new float[n]; ph = new float[n];
        for (int i = 0; i < n; i++) { x[i] = rnd.nextFloat() * getWidth(); y[i] = rnd.nextFloat() * getHeight(); r[i] = rnd.nextFloat(); v[i] = 40 + rnd.nextFloat() * 80; ph[i] = rnd.nextFloat() * 6.28f; }
    }
    @Override protected void onDraw(Canvas cv) {
        SharedPreferences s = Draw.prefs(getContext());
        int mode = Weather.effect(getContext());
        if (demo) { int f = s.getInt("wxforce", 0); mode = f > 0 ? f - 1 : mode >= 0 ? mode : 0; }
        if (getWidth() == 0 || mode < 0) { postInvalidateDelayed(400); return; }
        boolean light = Draw.saverFast(getContext());
        int amount = s.getInt("snamount", 120);
        if (light) amount = Math.min(amount, 40);
        if (n != amount) init(amount);
        float d = getResources().getDisplayMetrics().density, speed = s.getInt("snspeed", 100) / 100f, wind = s.getInt("snwind", 20) / 100f;
        float size = s.getInt("snsize", 4) * d; int shape = s.getInt("snshape", 0), alpha = s.getInt("snopacity", 85) * 255 / 100;
        String cs = s.getString("sncolor", "#ffffff");
        int color = Color.parseColor(mode == 1 || mode == 3 ? (cs.equals("#ffffff") ? "#a8d4ff" : cs) : cs);
        long now = SystemClock.uptimeMillis(); float dt = Math.min(.05f, (now - last) / 1000f); last = now;
        float t = now / 1000f, w = getWidth(), h = getHeight();
        if (mode == 2) {
            for (int i = 0; i < n; i++) {
                p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFF4D6); p.setAlpha((int) (alpha * (.25f + .75f * Math.abs((float) Math.sin(t * 1.2 + ph[i])))));
                cv.drawCircle(x[i], y[i] * .8f, d * (.4f + r[i] * 1.4f), p);
            }
            float cx = w * .78f, cy = h * .13f, R = 30 * d * Math.max(.6f, Math.min(1.8f, size / (4 * d)));
            p.setAlpha(255); p.setShader(new RadialGradient(cx, cy, R * 3, 0x55FFF4D6, 0, Shader.TileMode.CLAMP)); cv.drawCircle(cx, cy, R * 3, p); p.setShader(null);
            Path moon = new Path(), cut = new Path(); moon.addCircle(cx, cy, R, Path.Direction.CW); cut.addCircle(cx + R * .5f, cy - R * .18f, R * .88f, Path.Direction.CW);
            moon.op(cut, Path.Op.DIFFERENCE); p.setColor(0xFFFFF1C9); p.setAlpha((int) Math.max(120, alpha)); cv.drawPath(moon, p);
            next(light); return;
        }
        if (mode == 3 && now > nextFlash) { flash = 1; nextFlash = now + 2500 + rnd.nextInt(7000); }
        if (flash > 0) { cv.drawColor(Color.argb((int) (flash * 110), 255, 255, 255)); flash -= dt * 3; }
        for (int i = 0; i < n; i++) {
            if (mode == 0) {
                y[i] += v[i] * d * speed * dt * (.5f + r[i]);
                x[i] += (wind * 90 * d * (.5f + r[i]) + (float) Math.sin(t + ph[i]) * 18 * d) * dt;
            } else {
                y[i] += v[i] * 7 * d * speed * dt * (.6f + r[i]);
                x[i] += wind * 260 * d * dt;
            }
            if (y[i] > h + size * 2) { y[i] = -size * 2; x[i] = rnd.nextFloat() * w; }
            if (x[i] > w + size) x[i] = -size; else if (x[i] < -size) x[i] = w + size;
            p.setColor(color); p.setAlpha((int) (alpha * (.4f + .6f * r[i])));
            if (mode == 0) {
                float sz = size * (.4f + r[i] * 1.1f); p.setStyle(Paint.Style.FILL);
                if (shape == 0) cv.drawCircle(x[i], y[i], sz, p); else { p.setTextSize(sz * 3); cv.drawText(shape == 1 ? "❄" : "✦", x[i], y[i], p); }
            } else {
                float len = (10 + size * 2.5f * (.5f + r[i])), dx = wind * 1.2f * len;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d * (.8f + r[i])); cv.drawLine(x[i], y[i], x[i] - dx, y[i] - len, p);
            }
        }
        next(light);
    }
}
