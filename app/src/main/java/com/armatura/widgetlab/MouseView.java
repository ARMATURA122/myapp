package com.armatura.widgetlab;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
// показывает кнопки мыши и колесо
public class MouseView extends View {
    boolean l, r, m, edit; long wheel; int wheelDir; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public MouseView(Context c) { super(c); }
    void mouse(boolean l, boolean r, boolean m) { this.l = l; this.r = r; this.m = m; postInvalidateOnAnimation(); }
    void scroll(float dy) { wheel = SystemClock.uptimeMillis(); wheelDir = dy > 0 ? 1 : -1; postInvalidateOnAnimation(); }
    @Override protected void onDraw(Canvas cv) {
        int color = Color.parseColor(Draw.prefs(getContext()).getString("mscol", "#8b5cf6"));
        float w = getWidth(), h = getHeight(); boolean spin = SystemClock.uptimeMillis() - wheel < 450;
        RectF body = new RectF(w * .12f, h * .1f, w * .88f, h * .96f); float rad = w * .38f;
        Path path = new Path(); path.addRoundRect(body, rad, rad, Path.Direction.CW);
        cv.save(); cv.clipPath(path); p.setStyle(Paint.Style.FILL); p.setColor(color); p.setAlpha(255);
        float split = body.top + body.height() * .42f;
        if (l) cv.drawRect(body.left, body.top, w / 2, split, p);
        if (r) cv.drawRect(w / 2, body.top, body.right, split, p);
        if (m || spin) cv.drawRoundRect(w * .45f, body.top + h * .06f, w * .55f, body.top + h * .26f, 8, 8, p);
        cv.restore();
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2, w * .04f)); p.setColor(color); p.setAlpha(edit ? 230 : (l || r || m || spin ? 255 : 120));
        cv.drawPath(path, p); cv.drawLine(body.left, split, body.right, split, p); cv.drawLine(w / 2, body.top, w / 2, split, p);
        if (spin) { p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setAlpha(255); p.setTextSize(w * .3f); p.setTextAlign(Paint.Align.CENTER); cv.drawText(wheelDir > 0 ? "▲" : "▼", w / 2, h * .08f + w * .1f, p); postInvalidateOnAnimation(); }
    }
}
