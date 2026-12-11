package com.armatura.widgetlab;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
// волны от боковой кнопки с отпечатком, как круги от капли на воде; рисуются на лету, поэтому плавные и не занимают память
public class Ripple extends View {
    final long start = SystemClock.uptimeMillis(); final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final int style, rings, color; final long dur; final float oyF, reach, dp;
    public Ripple(Context c) {
        super(c); SharedPreferences s = Draw.prefs(c);
        style = s.getInt("fpstyle", 0); rings = Math.max(1, s.getInt("fprings", 3)); dur = s.getInt("fpdur", 1400); color = Color.parseColor(s.getString("fpcol", "#8b5cf6"));
        oyF = s.getInt("fpy", 45) / 100f; reach = s.getInt("fpreach", 120) / 100f; dp = c.getResources().getDisplayMetrics().density;
    }
    @Override protected void onDraw(Canvas cv) {
        float t = (SystemClock.uptimeMillis() - start) / (float) dur;
        if (t >= 1) return;
        float w = getWidth(), h = getHeight(), ox = w, oy = h * oyF, rmax = Math.max(w, h) * reach * .9f;
        int cr = Color.red(color), cg = Color.green(color), cb = Color.blue(color);
        for (int i = 0; i < rings; i++) {
            float q = (t - i * .09f) / (1f - rings * .09f);
            if (q <= 0 || q >= 1) continue;
            float e = 1 - (1 - q) * (1 - q) * (1 - q), r = rmax * e, a = (1 - q) * (1 - q);
            float band = (style == 1 ? .2f : style == 2 ? .08f : .06f) * rmax * (.4f + .6f * (1 - q)) + dp * 6;
            int c1 = Color.argb((int) Math.min(255, 150 * a * (style == 1 ? 1.3f : 1f)), cr, cg, cb);
            float outer = r + band, inner = Math.max(0, r - band) / outer, mid = r / outer;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(ox, oy, outer, new int[] {0, 0, c1, 0}, new float[] {0, inner, Math.max(inner, mid), 1f}, Shader.TileMode.CLAMP));
            cv.drawCircle(ox, oy, outer, p); p.setShader(null);
            if (style != 1) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp * (1.2f + 1.6f * (1 - q))); p.setColor(Color.argb((int) (210 * a), 255, 255, 255)); cv.drawCircle(ox, oy, r, p); }
        }
        if (t < .4f) {
            float f = 1 - t / .4f, rr = dp * 90 * (style == 2 ? 1.5f : 1f);
            p.setStyle(Paint.Style.FILL); p.setShader(new RadialGradient(ox, oy, rr, Color.argb((int) (220 * f), cr, cg, cb), 0, Shader.TileMode.CLAMP));
            cv.drawCircle(ox, oy, rr, p); p.setShader(null);
        }
        postInvalidateOnAnimation();
    }
}
