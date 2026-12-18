package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/** Анимации доставания мечей в первом лице. */
public final class EquipAnim {
    public enum Kind {
        GUTS(16), ARTHAS(18), FLIP(10), DRAW(8), SPIN(14), PULSE(10);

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

    private EquipAnim() {
    }

    public static Kind kindFor(Item i) {
        if (i == Items.NETHERITE_SWORD) return Kind.GUTS;
        if (i == Items.DIAMOND_SWORD) return Kind.ARTHAS;
        if (i == Items.IRON_SWORD) return Kind.FLIP;
        if (i == Items.STONE_SWORD) return Kind.DRAW;
        if (i == Items.GOLDEN_SWORD) return Kind.SPIN;
        if (i == Items.WOODEN_SWORD) return Kind.PULSE;
        return null;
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
    }

    /** Повторить анимацию для меча в руке (кнопка «Тест»). */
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
                for (int i = 0; i < 22; i++) {
                    mc.world.addParticle(ParticleTypes.SNOWFLAKE, hand.x + (RND.nextDouble() - 0.5) * 0.7,
                            hand.y + RND.nextDouble() * 0.5, hand.z + (RND.nextDouble() - 0.5) * 0.7,
                            0, 0.03, 0);
                }
                break;
            case DRAW:
                mc.world.addParticle(ParticleTypes.SWEEP_ATTACK, hand.x, hand.y, hand.z, 0, 0, 0);
                break;
            default:
                for (int i = 0; i < 8; i++) {
                    mc.world.addParticle(ParticleTypes.CRIT, hand.x, hand.y, hand.z,
                            (RND.nextDouble() - 0.5) * 0.3, RND.nextDouble() * 0.2, (RND.nextDouble() - 0.5) * 0.3);
                }
                break;
        }
    }

    public static boolean active(float td, net.minecraft.item.ItemStack stack) {
        if (kind == null || stack.getItem() != lastItem || !PvpConfig.INSTANCE.equipAnim) return false;
        return ((State.tick - start) + td) / dur < 1f;
    }

    private static float outCubic(float t) {
        float u = 1f - t;
        return 1f - u * u * u;
    }

    private static float inOutCubic(float t) {
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }

    private static float outBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    private static void around(MatrixStack m, float px, float py, float pz, org.joml.Quaternionf q) {
        m.translate(px, py, pz);
        m.multiply(q);
        m.translate(-px, -py, -pz);
    }

    public static void apply(MatrixStack m, float td) {
        float side = MinecraftClient.getInstance().options.getMainArm().getValue() == Arm.RIGHT ? 1f : -1f;
        float t = MathHelper.clamp(((State.tick - start) + td) / dur, 0f, 1f);
        float px = 0.5f * side, py = -0.4f, pz = -0.8f;
        switch (kind) {
            case GUTS: {
                float q = 1f - outBack(t);
                m.translate(0.6f * q * side, 0.85f * q, -0.05f * q);
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-65f * q * side));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-75f * q));
                break;
            }
            case ARTHAS: {
                float q = 1f - outCubic(t);
                m.translate((float) Math.sin(t * 60f) * 0.012f * (1f - t), -1.0f * q, 0f);
                around(m, px, py, pz, RotationAxis.POSITIVE_Y.rotationDegrees(200f * q));
                break;
            }
            case FLIP:
                around(m, px, py, pz, RotationAxis.POSITIVE_X.rotationDegrees(-360f * inOutCubic(t)));
                break;
            case DRAW: {
                float q = 1f - outCubic(t);
                m.translate(-0.9f * q * side, -0.15f * q, 0f);
                around(m, px, py, pz, RotationAxis.POSITIVE_Z.rotationDegrees(85f * q * side));
                break;
            }
            case SPIN:
                around(m, px, py, pz, RotationAxis.POSITIVE_Y.rotationDegrees(360f * inOutCubic(t)));
                break;
            default: {
                float s = MathHelper.lerp(outBack(t), 0.2f, 1f);
                m.translate(px, py, pz);
                m.scale(s, s, s);
                m.translate(-px, -py, -pz);
                break;
            }
        }
    }
}
