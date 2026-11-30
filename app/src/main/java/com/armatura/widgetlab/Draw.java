package com.armatura.widgetlab;
import android.content.*;
import android.graphics.*;
import com.chaquo.python.Python;
import org.json.JSONArray;
import java.io.File;
class Draw {
    static File dir(Context c) { File d = new File(c.getFilesDir(), "widgets"); d.mkdirs(); return d; }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("p", 0); }
    static Bitmap frame(Context c, String name, double t) {
        Bitmap b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF05070B);
        cv.drawRoundRect(0, 0, 400, 400, 36, 36, p);
        p.setTypeface(Typeface.MONOSPACE);
        try {
            SharedPreferences s = prefs(c);
            String json = Python.getInstance().getModule("engine").callAttr("render",
                new File(dir(c), name).getPath(), t, s.getString("text", "balance"), s.getString("color", "#2f7bff")).toString();
            JSONArray all = new JSONArray(json);
            for (int i = 0; i < all.length(); i++) {
                JSONArray a = all.getJSONArray(i);
                String k = a.getString(0);
                if (k.equals("p")) { photo(c, cv, p); continue; }
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.parseColor(a.getString(1)));
                float x = f(a, 2), y = f(a, 3);
                if (k.equals("t")) {
                    p.setTextSize(f(a, 4)); p.setTextAlign(Paint.Align.CENTER);
                    cv.drawText(a.getString(5), x, y, p);
                } else if (k.equals("c")) cv.drawCircle(x, y, f(a, 4), p);
                else if (k.equals("r")) cv.drawRect(x, y, x + f(a, 4), y + f(a, 5), p);
                else if (k.equals("l")) { p.setStrokeWidth(f(a, 6)); cv.drawLine(x, y, f(a, 4), f(a, 5), p); }
            }
        } catch (Exception e) {
            p.setColor(Color.RED); p.setTextSize(15); p.setTextAlign(Paint.Align.LEFT);
            String m = String.valueOf(e.getMessage());
            for (int i = 0; i * 40 < m.length() && i < 18; i++)
                cv.drawText(m.substring(i * 40, Math.min(m.length(), i * 40 + 40)), 12, 40 + i * 20, p);
        }
        return b;
    }
    static float f(JSONArray a, int i) throws Exception { return (float) a.getDouble(i); }
    static void photo(Context c, Canvas cv, Paint p) {
        String path = new File(c.getFilesDir(), "photo").getPath();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true; BitmapFactory.decodeFile(path, o);
        o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / 400);
        o.inJustDecodeBounds = false;
        Bitmap b = BitmapFactory.decodeFile(path, o);
        if (b == null) return;
        int n = Math.min(b.getWidth(), b.getHeight()), x = (b.getWidth() - n) / 2, y = (b.getHeight() - n) / 2;
        cv.drawBitmap(b, new Rect(x, y, x + n, y + n), new Rect(0, 0, 400, 400), p);
    }
}
