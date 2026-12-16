package com.armatura.scriptrunner;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class PhoneService extends AccessibilityService {
    static volatile PhoneService inst;
    private Button stopBtn;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onServiceConnected() { inst = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    @Override public boolean onUnbind(Intent i) { inst = null; return super.onUnbind(i); }

    boolean gesture(Path p, long ms) {
        ms = Math.max(1, Math.min(ms, 59000));
        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build();
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] ok = {false};
        boolean sent = dispatchGesture(g, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) { ok[0] = true; latch.countDown(); }
            @Override public void onCancelled(GestureDescription d) { latch.countDown(); }
        }, null);
        if (!sent) return false;
        try { latch.await(ms + 3000, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { }
        return ok[0];
    }

    void showStop(final Runnable onStop) {
        ui.post(() -> {
            if (stopBtn != null) return;
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            stopBtn = new Button(this);
            stopBtn.setText("■ STOP");
            stopBtn.setOnClickListener(v -> onStop.run());
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            try { wm.addView(stopBtn, lp); } catch (Exception e) { stopBtn = null; }
        });
    }

    void hideStop() {
        ui.post(() -> {
            if (stopBtn == null) return;
            try { ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(stopBtn); } catch (Exception e) { }
            stopBtn = null;
        });
    }
}
