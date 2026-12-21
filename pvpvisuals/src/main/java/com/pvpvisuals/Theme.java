package com.pvpvisuals;

/** Цвет темы (по умолчанию красный) — используется везде: окно, HUD, метка, частицы. */
public final class Theme {
    private Theme() {
    }

    public static int rgb() {
        return PvpConfig.INSTANCE.themeRGB & 0xFFFFFF;
    }

    public static float r() {
        return ((rgb() >> 16) & 255) / 255f;
    }

    public static float g() {
        return ((rgb() >> 8) & 255) / 255f;
    }

    public static float b() {
        return (rgb() & 255) / 255f;
    }

    public static int argb(int a) {
        return (a << 24) | rgb();
    }

    /** Затемнённый вариант цвета темы (f от 0 до 1). */
    public static int shade(float f, int a) {
        int r = (int) (((rgb() >> 16) & 255) * f);
        int g = (int) (((rgb() >> 8) & 255) * f);
        int b = (int) ((rgb() & 255) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
