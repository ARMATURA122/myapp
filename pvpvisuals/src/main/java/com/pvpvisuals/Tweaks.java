package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

/** Мелкие функции мира: Fullbright, зум, своё время. */
public final class Tweaks {
    public static KeyBinding zoomKey;
    public static KeyBinding reloadKey;
    private static boolean fbApplied = false;
    private static boolean zooming = false;
    private static int savedFov = 70;

    private Tweaks() {
    }

    public static void tick(MinecraftClient mc) {
        PvpConfig c = PvpConfig.INSTANCE;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) {
            fbApplied = false;
            zooming = false;
            return;
        }
        if (c.fullbright) {
            StatusEffectInstance cur = p.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (cur == null || cur.getDuration() < 400) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1200, 0, false, false, false));
            }
            fbApplied = true;
        } else if (fbApplied) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            fbApplied = false;
        }

        if (reloadKey != null && mc.currentScreen == null) {
            while (reloadKey.wasPressed()) EquipAnim.startReload();
        }

        if (c.fixTime) {
            long t = ((c.timeHour - 6) * 1000L + 24000L) % 24000L;
            mc.world.setTimeOfDay(t);
        }

        boolean want = c.zoomOn && zoomKey != null && zoomKey.isPressed() && mc.currentScreen == null;
        if (want && !zooming) {
            savedFov = mc.options.getFov().getValue();
            zooming = true;
        }
        if (zooming) {
            if (want) {
                mc.options.getFov().setValue(c.zoomFov);
            } else {
                mc.options.getFov().setValue(savedFov);
                zooming = false;
            }
        }
    }
}
