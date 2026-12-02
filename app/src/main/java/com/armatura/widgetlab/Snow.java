package com.armatura.widgetlab;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
// падающий снег: настройки читаются каждый кадр, поэтому изменения видны сразу
public class Snow extends View {
    float[] x = new float[0], y, r, v, ph; int n; long last;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final java.util.Random rnd = new java.util.Random();
    public Snow(Context c) { super(c); p.setTextAlign(Paint.Align.CENTER); }
    void init(int count) {
        n = count; x = new float[n]; y = new float[n]; r = new float[n]; v = new float[n]; ph = new float[n];
        for (int i = 0; i < n; i++) { x[i] = rnd.nextFloat() * getWidth(); y[i] = rnd.nextFloat() * getHeight(); r[i] = rnd.nextFloat(); v[i] = 40 + rnd.nextFloat() * 80; ph[i] = rnd.nextFloat() * 6.28f; }
    }
    @Override protected void onDraw(Canvas cv) {
        SharedPreferences s = Draw.prefs(getContext());
        if (getWidth() == 0) { postInvalidateOnAnimation(); return; }
        int amount = s.getInt("snamount", 120);
        if (n != amount) init(amount);
        float d = getResources().getDisplayMetrics().density, speed = s.getInt("snspeed", 100) / 100f, wind = s.getInt("snwind", 20) / 100f;
        float size = s.getInt("snsize", 4) * d; int shape = s.getInt("snshape", 0), alpha = s.getInt("snopacity", 85) * 255 / 100;
        int color = Color.parseColor(s.getString("sncolor", "#ffffff"));
        long now = SystemClock.uptimeMillis(); float dt = Math.min(.05f, (now - last) / 1000f); last = now;
        float t = now / 1000f;
        for (int i = 0; i < n; i++) {
            y[i] += v[i] * d * speed * dt * (.5f + r[i]);
            x[i] += (wind * 90 * d * (.5f + r[i]) + (float) Math.sin(t + ph[i]) * 18 * d) * dt;
            if (y[i] > getHeight() + size * 2) { y[i] = -size * 2; x[i] = rnd.nextFloat() * getWidth(); }
            if (x[i] > getWidth() + size) x[i] = -size; else if (x[i] < -size) x[i] = getWidth() + size;
            float sz = size * (.4f + r[i] * 1.1f);
            p.setColor(color); p.setAlpha((int) (alpha * (.4f + .6f * r[i])));
            if (shape == 0) cv.drawCircle(x[i], y[i], sz, p);
            else { p.setTextSize(sz * 3); cv.drawText(shape == 1 ? "❄" : "✦", x[i], y[i], p); }
        }
        postInvalidateOnAnimation();
    }
}
