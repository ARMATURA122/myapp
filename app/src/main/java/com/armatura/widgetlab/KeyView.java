package com.armatura.widgetlab;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import java.util.*;
// показывает нажатые клавиши и кнопки мыши, как программы для записи экрана на ПК
public class KeyView extends View {
    final LinkedHashSet<String> down = new LinkedHashSet<>(); final ArrayList<Object[]> hist = new ArrayList<>();
    boolean l, r, m; long wheel; int wheelDir;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public KeyView(Context c) { super(c); }
    static String label(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_SPACE: return "Space"; case KeyEvent.KEYCODE_SHIFT_LEFT: case KeyEvent.KEYCODE_SHIFT_RIGHT: return "Shift";
            case KeyEvent.KEYCODE_CTRL_LEFT: case KeyEvent.KEYCODE_CTRL_RIGHT: return "Ctrl"; case KeyEvent.KEYCODE_ALT_LEFT: case KeyEvent.KEYCODE_ALT_RIGHT: return "Alt";
            case KeyEvent.KEYCODE_ENTER: return "Enter"; case KeyEvent.KEYCODE_ESCAPE: return "Esc"; case KeyEvent.KEYCODE_TAB: return "Tab";
            case KeyEvent.KEYCODE_DEL: return "⌫"; case KeyEvent.KEYCODE_DPAD_UP: return "↑"; case KeyEvent.KEYCODE_DPAD_DOWN: return "↓";
            case KeyEvent.KEYCODE_DPAD_LEFT: return "←"; case KeyEvent.KEYCODE_DPAD_RIGHT: return "→";
            case KeyEvent.KEYCODE_VOLUME_UP: return "Vol+"; case KeyEvent.KEYCODE_VOLUME_DOWN: return "Vol−";
        }
        String s = KeyEvent.keyCodeToString(code).replace("KEYCODE_", "");
        return s.startsWith("BUTTON_") ? s.substring(7) : s;
    }
    boolean allowed(String k) {
        if (Draw.prefs(getContext()).getInt("kvmode", 0) == 1) return true;
        return k.length() > 1 || "WASDQERFCXZVG123456789".contains(k);
    }
    void key(String k, boolean isDown) {
        if (!allowed(k)) return;
        if (isDown) { if (down.add(k)) { hist.add(0, new Object[] {k, SystemClock.uptimeMillis()}); while (hist.size() > 5) hist.remove(hist.size() - 1); } } else down.remove(k);
        postInvalidateOnAnimation();
    }
    void mouse(boolean l, boolean r, boolean m) { this.l = l; this.r = r; this.m = m; postInvalidateOnAnimation(); }
    void scroll(float dy) { wheel = SystemClock.uptimeMillis(); wheelDir = dy > 0 ? 1 : -1; postInvalidateOnAnimation(); }
    float cap(Canvas cv, String s, float x, float y, float h, boolean held, int color, int alpha) {
        p.setTextSize(h * .5f); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER);
        float w = Math.max(h, p.measureText(s) + h * .5f);
        p.setStyle(Paint.Style.FILL); p.setColor(held ? color : 0xFF1F1530); p.setAlpha(alpha); cv.drawRoundRect(x, y, x + w, y + h, h * .22f, h * .22f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(h * .05f); p.setColor(color); p.setAlpha(alpha); cv.drawRoundRect(x, y, x + w, y + h, h * .22f, h * .22f, p);
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setAlpha(alpha); cv.drawText(s, x + w / 2, y + h * .66f, p);
        return w + h * .18f;
    }
    @Override protected void onDraw(Canvas cv) {
        int color = Color.parseColor(Draw.prefs(getContext()).getString("kvcol", "#8b5cf6"));
        float h = getHeight() * .3f, now = SystemClock.uptimeMillis(); boolean any = false;
        float x = 0;
        for (String k : down) { x += cap(cv, k, x, getHeight() - h - 4, h, true, color, 255); any = true; }
        x = 0;
        for (Object[] e : hist) {
            float age = (now - (Long) e[1]) / 1800f;
            if (age >= 1 || down.contains((String) e[0])) continue;
            x += cap(cv, (String) e[0], x, getHeight() - 2 * h - 12, h * .8f, false, color, (int) (255 * (1 - age))); any = true;
        }
        float mw = getHeight() * .7f, mx = getWidth() - mw, my = 2;
        if (l || r || m || now - wheel < 400) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(color); cv.drawRoundRect(mx, my, mx + mw * .7f, my + mw, mw * .35f, mw * .35f, p);
            p.setStyle(Paint.Style.FILL); p.setColor(color);
            if (l) cv.drawArc(mx, my, mx + mw * .7f, my + mw * .8f, 180, 90, true, p);
            if (r) cv.drawArc(mx, my, mx + mw * .7f, my + mw * .8f, 270, 90, true, p);
            if (m || now - wheel < 400) cv.drawRoundRect(mx + mw * .3f, my + mw * .12f, mx + mw * .4f, my + mw * .4f, 6, 6, p);
            if (now - wheel < 400) { p.setColor(Color.WHITE); p.setTextSize(mw * .35f); p.setTextAlign(Paint.Align.CENTER); cv.drawText(wheelDir > 0 ? "▲" : "▼", mx + mw * .35f, my + mw * .8f, p); }
            any = true;
        }
        if (any) postInvalidateOnAnimation();
    }
}
