package com.pvpvisuals;

import com.pvpvisuals.mixin.OverlayTextureAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

/** Цвет вспышки на мобе при ударе. */
public final class HitColor {
    public static final String[] NAMES = {"Красный", "Белый", "Фиолетовый", "Голубой", "Зелёный", "Жёлтый"};
    private static final int[] RGB = {0xFF0000, 0xFFFFFF, 0x9B30FF, 0x30C8FF, 0x30FF60, 0xFFE030};
    private static int applied = 0;

    private HitColor() {
    }

    public static void tick(MinecraftClient mc) {
        int want = Math.max(0, Math.min(RGB.length - 1, PvpConfig.INSTANCE.hitColor));
        if (want == applied || mc.gameRenderer == null) return;
        NativeImageBackedTexture tex = ((OverlayTextureAccessor) mc.gameRenderer.getOverlayTexture()).pvp$texture();
        NativeImage img = tex.getImage();
        if (img == null) return;
        int c = RGB[want];
        // формат пикселя ABGR
        int abgr = 0xB2000000 | ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF);
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) img.setColor(x, y, abgr);
        }
        tex.upload();
        applied = want;
    }
}
