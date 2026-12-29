package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Анимации ножей как в CS: доставание, осмотр (R) и удары. */
public final class KnifeAnim {
    private static int lastKnife = -1;
    private static long drawStart, inspectStart, lastSwingAt;
    private static float lastSwing;
    private static boolean leftCut;
    /** Насколько сложены рукояти бабочки: 0 открыта, 1 закрыта. */
    public static float topClosed, bottomClosed;

    private KnifeAnim() {
    }

    /** 0 керамбит, 1 бабочка, 2 M9, -1 не нож. */
    public static int knife(ItemStack s) {
        net.minecraft.item.Item[] swords = {Items.NETHERITE_SWORD, Items.DIAMOND_SWORD, Items.IRON_SWORD,
                Items.STONE_SWORD, Items.GOLDEN_SWORD, Items.WOODEN_SWORD};
        for (int i = 0; i < swords.length; i++) {
            if (s.isOf(swords[i])) {
                int k = PvpConfig.INSTANCE.swordModel[i] - 6;
                return k >= 0 && k <= 2 ? k : -1;
            }
        }
        return -1;
    }

    private static float progress(long start, float millis) {
        return MathHelper.clamp((System.currentTimeMillis() - start) / millis, 0f, 1f);
    }

    private static float ease(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    public static void apply(MatrixStack m, PlayerEntity p, ItemStack stack, float swing) {
        int k = knife(stack);
        if (k < 0) return;
        long now = System.currentTimeMillis();
        // нож только что достали (или в прошлый кадр его не было)
        if (k != lastKnife || now - lastSwingAt > 250) {
            drawStart = now;
            inspectStart = 0;
            lastKnife = k;
            p.playSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0.6f, 1.6f);
        }
        lastSwingAt = now;
        if (swing > 0f && (lastSwing == 0f || swing < lastSwing)) {
            leftCut = !leftCut;
            inspectStart = 0;
            p.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.35f, 1.7f);
        }
        lastSwing = swing;
        if (Tweaks.reloadKey.isPressed() && progress(inspectStart, 2000f) >= 1f
                && MinecraftClient.getInstance().currentScreen == null) {
            inspectStart = now;
        }

        float db = progress(drawStart, 900f);
        bottomClosed = db >= 1f ? 0f : Math.max(0f, 1f - ease(MathHelper.clamp(db / 0.45f, 0f, 1f))
                + (db > 0.45f ? (float) Math.sin((db - 0.45f) / 0.55f * Math.PI * 2) * 0.25f * (1f - db) : 0f));
        topClosed = db >= 1f ? 0f : 1f - ease(MathHelper.clamp((db - 0.35f) / 0.55f, 0f, 1f));
        float ib = progress(inspectStart, 2000f);
        if (ib > 0.3f && ib < 0.75f) {
            float q = (float) Math.sin((ib - 0.3f) / 0.45f * Math.PI);
            bottomClosed = q;
            topClosed = q * q * 0.6f;
        }

        float side = p.getMainArm() == net.minecraft.util.Arm.RIGHT ? 1f : -1f;
        float px = 0.56f * side, py = -0.42f, pz = -0.72f;
        m.translate(px, py, pz);

        float d = progress(drawStart, k == 0 ? 650f : k == 1 ? 900f : 550f);
        if (d < 1f) {
            float left = 1f - ease(d);
            m.translate(0f, -0.55f * left, 0f);
            if (k == 0) {                 // керамбит крутится на кольце
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 720f * left));
            } else if (k == 1) {          // бабочка раскрывается перекатами
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 90f * left));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.sin(d * Math.PI * 4) * 55f * (1f - d)));
            } else {                      // M9 подбрасывается
                m.translate(0f, (float) Math.sin(d * Math.PI) * 0.22f, 0f);
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360f * left));
            }
        }

        float in = progress(inspectStart, 2000f);
        if (in < 1f) {
            float show = MathHelper.clamp((float) Math.sin(in * Math.PI) * 1.8f, 0f, 1f);
            m.translate(-0.28f * side * show, 0.14f * show, 0.05f * show);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (float) Math.sin(in * Math.PI * 2) * 75f));
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 25f * show));
            if (k == 0 && in > 0.6f) {
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 360f * ease((in - 0.6f) / 0.4f)));
            }
        }

        if (swing > 0f) {
            float a = (float) Math.sin(swing * Math.PI);
            float cut = leftCut ? 1f : -1f;
            m.translate(-0.25f * side * a * (leftCut ? 1f : 0.3f), 0.06f * a, -0.15f * a);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * cut * 55f * a));
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-20f * a));
        }
        m.translate(-px, -py, -pz);
    }
}
