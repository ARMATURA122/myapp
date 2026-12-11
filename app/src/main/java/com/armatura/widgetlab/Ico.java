package com.armatura.widgetlab;
import android.content.Context;
import android.graphics.*;
import android.view.View;
// маленькие значки для выбора вместо длинных надписей
class Ico extends View {
    int type; boolean on; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Ico(Context c, int type) { super(c); this.type = type; }
    @Override protected void onDraw(Canvas cv) {
        float u = Math.min(getWidth(), getHeight()) / 24f; cv.translate((getWidth() - 24 * u) / 2, (getHeight() - 24 * u) / 2); cv.scale(u, u);
        int col = on ? Color.WHITE : 0xFFC4B5FD; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(col);
        switch (type) {
            case 0: cv.drawCircle(12, 12, 8, p); cv.drawLine(6.5f, 17.5f, 17.5f, 6.5f, p); break;
            case 1: cv.drawCircle(12, 12, 9, p); cv.drawLine(12, 12, 12, 6.5f, p); cv.drawLine(12, 12, 16, 14, p); break;
            case 2: cv.drawRoundRect(6, 2.5f, 18, 21.5f, 3, 3, p); cv.drawLine(9, 7, 15, 7, p); cv.drawLine(9, 11, 15, 11, p); cv.drawLine(9, 15, 13, 15, p); break;
            case 3: { Path t = new Path(); t.moveTo(8, 5); t.lineTo(19, 12); t.lineTo(8, 19); t.close(); p.setStyle(Paint.Style.FILL); cv.drawPath(t, p); break; }
            case 4: cv.drawRoundRect(5, 11, 19, 21, 2.5f, 2.5f, p); cv.drawArc(8, 3, 16, 14, 180, 180, false, p); break;
            case 5: { Path h = new Path(); h.moveTo(3, 12); h.lineTo(12, 4); h.lineTo(21, 12); h.moveTo(6, 10.5f); h.lineTo(6, 20); h.lineTo(18, 20); h.lineTo(18, 10.5f); cv.drawPath(h, p); break; }
            case 6: cv.drawRoundRect(3, 3, 15, 15, 3, 3, p); cv.drawRoundRect(9, 9, 21, 21, 3, 3, p); break;
            case 7: p.setStrokeWidth(2.6f); cv.drawRoundRect(3, 5, 21, 19, 4, 4, p); p.setStrokeWidth(1.2f); p.setAlpha(120); cv.drawRoundRect(1.5f, 3.5f, 22.5f, 20.5f, 5, 5, p); break;
            case 8: cv.drawRoundRect(3, 5, 21, 19, 4, 4, p); cv.drawRoundRect(6, 8, 18, 16, 2, 2, p); break;
            case 9: p.setStrokeWidth(1.2f); cv.drawRoundRect(3, 5, 21, 19, 4, 4, p); cv.drawLine(6, 8, 12, 8, p); break;
            case 10: p.setPathEffect(new DashPathEffect(new float[] {2, 2}, 0)); cv.drawRoundRect(3, 5, 21, 19, 4, 4, p); p.setPathEffect(null); break;
            case 11: cv.drawRoundRect(3, 4, 21, 20, 2, 2, p); cv.drawRoundRect(7, 8, 17, 16, 1, 1, p); break;
            case 12: p.setStyle(Paint.Style.FILL); cv.drawRoundRect(3, 4, 21, 20, 2, 2, p); break;
            case 13: cv.drawCircle(12, 8.5f, 4, p); cv.drawArc(4, 14, 20, 30, 200, 140, false, p); break;
            case 14: cv.drawRoundRect(2.5f, 7, 21.5f, 17, 5, 5, p); cv.drawLine(7, 10, 7, 14, p); cv.drawLine(5, 12, 9, 12, p); cv.drawCircle(16, 11, .6f, p); cv.drawCircle(18, 13, .6f, p); break;
            case 15: cv.drawArc(2, 6, 14, 24, 180, 180, false, p); cv.drawArc(8, 3, 22, 21, 180, 180, false, p); cv.drawLine(3, 21, 21, 21, p); break;
            case 17: for (int r = 5; r <= 13; r += 4) cv.drawArc(24 - r, 12 - r, 24 + r, 12 + r, 110, 140, false, p); break;
            case 18: { Path w = new Path(); w.moveTo(2, 12); w.quadTo(6, 4, 10, 12); w.quadTo(14, 20, 18, 12); w.quadTo(20, 8, 22, 12); cv.drawPath(w, p); break; }
            case 19: p.setStyle(Paint.Style.FILL); cv.drawCircle(12, 12, 3, p); p.setStyle(Paint.Style.STROKE); cv.drawCircle(12, 12, 7, p); p.setAlpha(120); cv.drawCircle(12, 12, 10.5f, p); break;
            default: p.setStyle(Paint.Style.FILL); cv.drawRoundRect(4, 4, 20, 20, 3, 3, p);
        }
    }
}
