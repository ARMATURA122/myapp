package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.Random;

/** Анимации доставания оружия, положение рук и наклон винтовок (первое лицо). */
public final class EquipAnim {
    public enum Kind {
        GUTS(22), ARTHAS(22), FLIP(16), DRAW(14), SPIN(18), PULSE(14), AWP(16), AK(14);

        final int ticks;

        Kind(int ticks) {
            this.ticks = ticks;
        }
    }

    public static boolean pushed = false;
    private static Item lastItem = null;
    private static Kind kind = null;
    private static long start = -1000;
    private static float dur = 10;
    private static final Random RND = new Random();

    // перезарядка
    private static Kind rKind = null;
    private static long rStart = -1000;
    private static float rDur = 36;
    private static boolean rSnd1, rSnd2;
    private static boolean wasUsing = false;
    private static long pullStart = 0;

    private static final float[][] AWP_KEYS = {
            {0.00f, 0f, 0f, 0f, 0f, 0f}, {0.15f, -0.05f, 0.04f, 0f, 8f, -28f}, {0.30f, -0.05f, 0.03f, 0.10f, 6f, -26f},
            {0.42f, -0.05f, 0.03f, -0.04f, 6f, -26f}, {0.55f, -0.03f, 0f, 0f, 4f, -12f}, {0.72f, 0f, -0.12f, 0.02f, 22f, 0f},
            {0.88f, 0f, -0.03f, 0f, 4f, 0f}, {1.00f, 0f, 0f, 0f, 0f, 0f}};
    private static final float[][] AK_KEYS = {
            {0.00f, 0f, 0f, 0f, 0f, 0f}, {0.18f, 0f, -0.30f, 0.05f, 38f, 10f}, {0.38f, 0f, -0.34f, 0.06f, 42f, 14f},
            {0.45f, 0.02f, -0.34f, 0.05f, 42f, 12f}, {0.55f, -0.02f, -0.33f, 0.05f, 40f, 10f}, {0.70f, 0f, -0.12f, 0f, 12f, 3f},
            {0.82f, 0f, 0.02f, 0.03f, -8f, 0f}, {1.00f, 0f, 0f, 0f, 0f, 0f}};

    private EquipAnim() {
    }

    public static Kind kindFor(Item i) {
        if (i == Items.NETHERITE_SWORD) return Kind.GUTS;
        if (i == Items.DIAMOND_SWORD) return Kind.ARTHAS;
        if (i == Items.IRON_SWORD) return Kind.FLIP;
        if (i == Items.STONE_SWORD) return Kind.DRAW;
        if (i == Items.GOLDEN_SWORD) return Kind.SPIN;
        if (i == Items.WOODEN_SWORD) return Kind.PULSE;
        if (i == Items.CROSSBOW) return Kind.AWP;
        if (i == Items.BOW) return Kind.AK;
        return null;
    }

    public static boolean isGun(ItemStack st) {
        return st.isOf(Items.CROSSBOW) || st.isOf(Items.BOW);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) {
            lastItem = null;
            return;
        }
        Item cur = p.getMainHandStack().getItem();
        if (cur != lastItem) {
            lastItem = cur;
            begin(mc, p, kindFor(cur));
        }
        PvpConfig c = PvpConfig.INSTANCE;
        boolean using = p.isUsingItem() && isGun(p.getActiveItem());
        if (using && !wasUsing) pullStart = State.tick;
        if (wasUsing && !using && isGun(p.getMainHandStack()) && c.reloadAnim && State.tick - pullStart > 8) startReload();
        wasUsing = using;
        if (rKind != null && c.reloadSound) {
            float t = ((State.tick - rStart)) / rDur;
            if (!rSnd1 && t >= (rKind == Kind.AWP ? 0.20f : 0.20f)) {
                rSnd1 = true;
                p.playSound(rKind == Kind.AWP ? SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN : SoundEvents.ITEM_CROSSBOW_LOADING_START, 0.5f, 1.5f);
            }
            if (!rSnd2 && t >= (rKind == Kind.AWP ? 0.50f : 0.68f)) {
                rSnd2 = true;
                p.playSound(rKind == Kind.AWP ? SoundEvents.ITEM_CROSSBOW_LOADING_END : SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 0.6f, 1.4f);
            }
        }
    }

    /** Перезарядка винтовки (клавиша R или после выстрела). */
    public static void startReload() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        Kind k = kindFor(mc.player.getMainHandStack().getItem());
        if (k != Kind.AWP && k != Kind.AK) return;
        rKind = k;
        rStart = State.tick;
        rDur = (k == Kind.AWP ? 42f : 34f) * 100f / PvpConfig.INSTANCE.equipSpeed;
        rSnd1 = false;
        rSnd2 = false;
    }

    public static boolean reloadActive(float td, ItemStack stack) {
        if (rKind == null || !isGun(stack)) return false;
        return ((State.tick - rStart) + td) / rDur < 1f;
    }

    public static void applyReload(MatrixStack m, float td) {
        float side = side(true);
        float t = MathHelper.clamp(((State.tick - rStart) + td) / rDur, 0f, 1f);
        float[][] k = rKind == Kind.AWP ? AWP_KEYS : AK_KEYS;
        int i = 0;
        while (i < k.length - 2 && t > k[i + 1][0]) i++;
        float f = MathHelper.clamp((t - k[i][0]) / (k[i + 1][0] - k[i][0]), 0f, 1f);
        f = f * f * (3f - 2f * f);
        float[] v = new float[6];
        for (int j = 1; j < 6; j++) v[j] = MathHelper.lerp(f, k[i][j], k[i + 1][j]);
        float px = 0.5f * side, py = -0.4f, pz = -0.8f;
        m.translate(side * v[1], v[2], v[3]);
        around(m, px, py, pz, RotationAxis.POSITIVE_X.rotationDegrees(v[4]));
        around(m, px, py, pz, RotationAxis.POSITIVE_Z.rotationDegrees(v[5] * side));
    }

    /** Повторить анимацию для оружия в руке (кнопка «Тест»). */
    public static void replay() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        Kind k = kindFor(mc.player.getMainHandStack().getItem());
        if (k != null) begin(mc, mc.player, k);
    }

    private static void begin(MinecraftClient mc, ClientPlayerEntity p, Kind k) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (k == null || !c.equipAnim) {
            kind = null;
            return;
        }
        kind = k;
        start = State.tick;
        dur = Math.max(3f, k.ticks * 100f / c.equipSpeed);
        if (c.equipFx && mc.world != null) fx(mc, p, k);
    }

    private static void fx(MinecraftClient mc, ClientPlayerEntity p, Kind k) {
        Vec3d look = p.getRotationVec(1f);
        Vec3d hand = p.getEyePos().add(look.multiply(0.9)).add(0, -0.35, 0);
        switch (k) {
            case GUTS: {
                Vec3d back = p.getPos().add(look.multiply(-0.45)).add(0, 1.2, 0);
                Fx.brandBurst(back.x, back.y, back.z, 8);
                break;
            }
            case ARTHAS:
                for (int i = 0; i < 18; i++) {
                    mc.world.addParticle(ParticleTypes.SNOWFLAKE, hand.x + (RND.nextDouble() - 0.5) * 0.7,
                            hand.y + RND.nextDouble() * 0.5, hand.z + (RND.nextDouble() - 0.5) * 0.7, 0, 0.03, 0);
                }
                break;
            case DRAW:
                mc.world.addParticle(ParticleTypes.SWEEP_ATTACK, hand.x, hand.y, hand.z, 0, 0, 0);
                break;
            case AWP:
                for (int i = 0; i < 8; i++) {
                    mc.world.addParticle(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z,
                            (RND.nextDouble() - 0.5) * 0.4, RND.nextDouble() * 0.2, (RND.nextDouble() - 0.5) * 0.4);
                }
                break;
            case AK:
                for (int i = 0; i < 4; i++) {
                    mc.world.addParticle(ParticleTypes.CRIT, hand.x, hand.y, hand.z,
                            (RND.nextDouble() - 0.5) * 0.2, RND.nextDouble() * 0.15, (RND.nextDouble() - 0.5) * 0.2);
                }
                break;
            default:
                for (int i = 0; i < 6; i++) {
                    mc.world.addParticle(ParticleTypes.CRIT, hand.x, hand.y, hand.z,
                            (RND.nextDouble() - 0.5) * 0.3, RND.nextDouble() * 0.2, (RND.nextDouble() - 0.5) * 0.3);
                }
                break;
        }
    }

    public static boolean active(float td, ItemStack stack) {
        if (kind == null || stack.getItem() != lastItem || !PvpConfig.INSTANCE.equipAnim) return false;
        return ((State.tick - start) + td) / dur < 1f;
    }

    // ---------- сглаживание ----------
    private static float outCubic(float t) {
        float u = 1f - t;
        return 1f - u * u * u;
    }

    private static float outQuart(float t) {
        float u = 1f - t;
        return 1f - u * u * u * u;
    }

    private static float inOutSine(float t) {
        return -(float) (Math.cos(Math.PI * t) - 1f) / 2f;
    }

    private static float outBack(float t) {
        float c1 = 1.0f;
        float c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    private static float side(boolean mainHand) {
        Arm main = MinecraftClient.getInstance().options.getMainArm().getValue();
        return (mainHand == (main == Arm.RIGHT)) ? 1f : -1f;
    }

    private static void around(MatrixStack m, float px, float py, float pz, Quaternionf q) {
        m.translate(px, py, pz);
        m.multiply(q);
        m.translate(-px, -py, -pz);
    }

    // ---------- положение рук ----------
    public static void viewModel(MatrixStack m, boolean mainHand) {
        PvpConfig c = PvpConfig.INSTANCE;
        float side = side(mainHand);
        m.translate(side * c.vmX / 100f, c.vmY / 100f, c.vmZ / 100f);
        float px = 0.5f * side, py = -0.4f, pz = -0.8f;
        if (c.vmRot != 0) around(m, px, py, pz, RotationAxis.POSITIVE_Z.rotationDegrees(side * c.vmRot));
        if (c.vmScale != 100) {
            float s = c.vmScale / 100f;
            m.translate(px, py, pz);
            m.scale(s, s, s);
            m.translate(-px, -py, -pz);
        }
    }

    /** Опускаем ствол винтовки вперёд. */
    public static void gunPitch(MatrixStack m, boolean mainHand) {
        float side = side(mainHand);
        PvpConfig c = PvpConfig.INSTANCE;
        float px = 0.5f * side, py = -0.4f, pz = -0.8f;
        around(m, px, py, pz, RotationAxis.POSITIVE_X.rotationDegrees(c.gunPitch));
        if ((c.gunFlip & 1) != 0) around(m, px, py, pz, RotationAxis.POSITIVE_Y.rotationDegrees(180f));
        if ((c.gunFlip & 2) != 0) around(m, px, py, pz, RotationAxis.POSITIVE_Z.rotationDegrees(180f));
    }

    // ---------- анимация доставания ----------
    public static void apply(MatrixStack m, float td) {
        float side = side(true);
        float t = MathHelper.clamp(((State.tick - start) + td) / dur, 0f, 1f);
        float px = 0.5f * side, py = -0.4f, pz = -0.8f;
        switch (kind) {
            case GUTS: { // тяжёлый плавный выхват из-за спины
                float q = 1f - outCubic(t);
                m.translate(0.50f * q * side, 0.55f * q - 0.03f * (float) Math.sin(Math.PI * t), 0.10f * q);
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-38f * q * side));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-52f * q));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(18f * q * side));
                break;
            }
            case ARTHAS: { // меч мягко поднимается снизу
                float q = 1f - outQuart(t);
                m.translate(0f, -0.65f * q + 0.012f * (float) Math.sin(t * Math.PI * 2) * (1f - t), 0f);
                around(m, px, py, pz, RotationAxis.POSITIVE_Y.rotationDegrees(40f * q * side));
                break;
            }
            case FLIP: { // плавный взмах снизу-слева
                float q = 1f - outCubic(t);
                m.translate(-0.35f * q * side, -0.25f * q, 0f);
                around(m, px, py, pz, RotationAxis.POSITIVE_Z.rotationDegrees(45f * q * side));
                around(m, px, py, pz, RotationAxis.POSITIVE_Y.rotationDegrees(60f * q * side));
                break;
            }
            case DRAW: { // иай: выхват от бедра
                float q = 1f - outCubic(t);
                m.translate(-0.6f * q * side, -0.25f * q, 0.10f * q);
                around(m, px, py, pz, RotationAxis.POSITIVE_Z.rotationDegrees(60f * q * side));
                break;
            }
            case SPIN: { // мягкий полуоборот
                float q = 1f - inOutSine(t);
                m.translate(0f, -0.12f * q, 0f);
                around(m, px, py, pz, RotationAxis.POSITIVE_Y.rotationDegrees(-120f * q * side));
                break;
            }
            case PULSE: {
                float s = MathHelper.lerp(outBack(t), 0.6f, 1f);
                m.translate(px, py, pz);
                m.scale(s, s, s);
                m.translate(-px, -py, -pz);
                break;
            }
            case AWP: { // как в CS: поднимаем и передёргиваем затвор
                float q = 1f - outCubic(t);
                m.translate(0f, -0.45f * q, 0.10f * q + 0.05f * (float) Math.sin(MathHelper.clamp((t - 0.5f) / 0.3f, 0f, 1f) * Math.PI));
                around(m, px, py, pz, RotationAxis.POSITIVE_X.rotationDegrees(50f * q));
                break;
            }
            default: { // AK: подброс вверх
                float q = 1f - outCubic(t);
                m.translate(0f, -0.55f * q, 0f);
                around(m, px, py, pz, RotationAxis.POSITIVE_X.rotationDegrees(75f * q));
                around(m, px, py, pz, RotationAxis.POSITIVE_Z.rotationDegrees(12f * q * side));
                break;
            }
        }
    }
}
