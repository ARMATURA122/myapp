package com.pvpvisuals;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Цвета и шрифт интерфейса (чёрно-белый режим, шрифт Roboto как на Android). */
public final class Ui {
    private static final Identifier FONT = new Identifier("pvpvisuals", "ui");

    private Ui() {
    }

    public static Text t(String s) {
        Text x = Text.literal(s);
        if (PvpConfig.INSTANCE.uiFont) return x.copy().setStyle(Style.EMPTY.withFont(FONT));
        return x;
    }

    public static String fit(TextRenderer tr, String s, int w) {
        if (tr.getWidth(t(s)) <= w) return s;
        while (s.length() > 1 && tr.getWidth(t(s + "..")) > w) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    private static boolean mono() {
        return PvpConfig.INSTANCE.uiMono;
    }

    public static int rgb() {
        return mono() ? 0xFFFFFF : Theme.rgb();
    }

    public static float r() {
        return mono() ? 1f : Theme.r();
    }

    public static float g() {
        return mono() ? 1f : Theme.g();
    }

    public static float b() {
        return mono() ? 1f : Theme.b();
    }

    public static int argb(int a) {
        return mono() ? (a << 24) | 0xFFFFFF : Theme.argb(a);
    }

    public static int shade(float f, int a) {
        if (!mono()) return Theme.shade(f, a);
        int v = Math.max(0, Math.min(255, (int) (255 * f)));
        return (a << 24) | (v << 16) | (v << 8) | v;
    }
}
