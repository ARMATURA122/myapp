package com.armatura.scriptrunner;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Path;

/** Вызывается из Python (phone.py). */
public class Phone {
    public static boolean ready() { return PhoneService.inst != null; }

    public static boolean hold(int x, int y, int ms) {
        PhoneService s = PhoneService.inst;
        if (s == null) return false;
        Path p = new Path();
        p.moveTo(x, y);
        return s.gesture(p, ms);
    }

    public static boolean swipe(int x1, int y1, int x2, int y2, int ms) {
        PhoneService s = PhoneService.inst;
        if (s == null) return false;
        Path p = new Path();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        return s.gesture(p, ms);
    }

    public static boolean back() {
        PhoneService s = PhoneService.inst;
        return s != null && s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
    }

    public static boolean home() {
        PhoneService s = PhoneService.inst;
        return s != null && s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME);
    }
}
