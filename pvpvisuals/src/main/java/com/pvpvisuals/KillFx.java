package com.pvpvisuals;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Эффекты убийства: монолит из земли и серебряная статуя противника. */
public final class KillFx {
    public static final String[] NAMES = {"Нет", "Монолит", "Серебро", "Монолит + серебро",
            "Демонические клинки", "Затмение", "Кости", "Неон-сбой"};
    private static final long LIFE = 7000;

    private record Kill(Vec3d pos, Vec3d stone, float height, float width, float yaw, long time) {
    }

    private static final List<Kill> KILLS = new ArrayList<>();

    private KillFx() {
    }

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(KillFx::render);
    }

    public static void spawn(PlayerEntity p, LivingEntity t) {
        if (PvpConfig.INSTANCE.killStyle == 0) return;
        Vec3d pos = t.getPos();
        Vec3d away = pos.subtract(p.getPos()).multiply(1, 0, 1).normalize();
        KILLS.add(new Kill(pos, pos.add(away.multiply(2.2)), t.getHeight(), t.getWidth(), t.bodyYaw,
                System.currentTimeMillis()));
        p.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 0.8f, 0.6f);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            t.getWorld().addParticle(ParticleTypes.END_ROD, pos.x, pos.y + 0.1, pos.z,
                    Math.cos(a) * 0.15, 0.02, Math.sin(a) * 0.15);
        }
    }

    private static void render(WorldRenderContext ctx) {
        if (KILLS.isEmpty() || ctx.consumers() == null) return;
        long now = System.currentTimeMillis();
        KILLS.removeIf(k -> now - k.time > LIFE);
        Vec3d cam = ctx.camera().getPos();
        MatrixStack m = ctx.matrixStack();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(Fx.WHITE));
        int style = PvpConfig.INSTANCE.killStyle;
        for (Kill k : KILLS) {
            float t = (now - k.time) / 1000f;
            float end = Math.max(0f, t - (LIFE / 1000f - 1.2f)) / 1.2f;
            if (style >= 4) {
                extra(m, vc, k, cam, style, t, end);
                continue;
            }
            if ((style & 2) != 0) {
                m.push();
                m.translate(k.pos.x - cam.x, k.pos.y - cam.y - end * k.height, k.pos.z - cam.z);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-k.yaw));
                MatrixStack.Entry e = m.peek();
                float h = k.height, w = Math.min(1f, k.width);
                float shine = Math.max(0f, 1f - t);          // вспышка при превращении
                int body = mix(0xB8C0CC, 0xFFFFFF, shine);
                box(e, vc, body, -w * 0.36f, 0f, -w * 0.2f, -w * 0.04f, h * 0.38f, w * 0.2f);
                box(e, vc, body, w * 0.04f, 0f, -w * 0.2f, w * 0.36f, h * 0.38f, w * 0.2f);
                box(e, vc, body, -w * 0.4f, h * 0.38f, -w * 0.22f, w * 0.4f, h * 0.73f, w * 0.22f);
                box(e, vc, body, -w * 0.68f, h * 0.4f, -w * 0.18f, -w * 0.42f, h * 0.73f, w * 0.18f);
                box(e, vc, body, w * 0.42f, h * 0.4f, -w * 0.18f, w * 0.68f, h * 0.73f, w * 0.18f);
                box(e, vc, body, -w * 0.34f, h * 0.74f, -w * 0.34f, w * 0.34f, h, w * 0.34f);
                m.pop();
            }
            if ((style & 1) != 0) {
                float rise = Math.min(1f, t / 2.2f);
                rise = rise * rise * (3f - 2f * rise);
                m.push();
                m.translate(k.stone.x - cam.x, k.stone.y - cam.y - (1f - rise) * 4.2f - end * 4.2f, k.stone.z - cam.z);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45f + (1f - rise) * 90f));
                MatrixStack.Entry e = m.peek();
                box(e, vc, 0x14121C, -0.55f, 0f, -0.55f, 0.55f, 1.4f, 0.55f);
                box(e, vc, 0x1B1826, -0.45f, 1.4f, -0.45f, 0.45f, 2.8f, 0.45f);
                box(e, vc, 0x221E30, -0.33f, 2.8f, -0.33f, 0.33f, 3.7f, 0.33f);
                box(e, vc, 0x2A2440, -0.18f, 3.7f, -0.18f, 0.18f, 4.2f, 0.18f);
                int glow = mix(0x2060A0, 0x60F0FF, (float) (Math.sin(t * 5) * 0.5 + 0.5));
                for (int i = 0; i < 6; i++) {
                    float y = 0.3f + i * 0.55f, r = y < 1.4f ? 0.56f : y < 2.8f ? 0.46f : 0.34f;
                    box(e, vc, glow, -r, y, -0.05f, r, y + 0.06f, 0.05f);
                    box(e, vc, glow, -0.05f, y + 0.15f, -r, 0.05f, y + 0.21f, r);
                }
                m.pop();
            }
        }
    }

    private static void extra(MatrixStack m, VertexConsumer vc, Kill k, Vec3d cam, int style, float t, float end) {
        m.push();
        m.translate(k.pos.x - cam.x, k.pos.y - cam.y - end * 2.5f, k.pos.z - cam.z);
        MatrixStack.Entry e;
        if (style == 4) {            // красные мечи падают с неба и втыкаются
            for (int i = 0; i < 7; i++) {
                float fall = Math.min(1f, Math.max(0f, (t - i * 0.12f) * 3f));
                m.push();
                double a = i * Math.PI * 2 / 7;
                m.translate(Math.cos(a) * 1.1, (1 - fall) * 7, Math.sin(a) * 1.1);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (-a * 180 / Math.PI)));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(12f));
                e = m.peek();
                box(e, vc, 0xE01828, -0.1f, 0f, -0.03f, 0.1f, 1.3f, 0.03f);
                box(e, vc, 0xFF8080, -0.025f, 0.05f, -0.035f, 0.025f, 1.25f, 0.035f);
                box(e, vc, 0x2A0A10, -0.3f, 1.3f, -0.07f, 0.3f, 1.4f, 0.07f);
                box(e, vc, 0x140508, -0.05f, 1.4f, -0.05f, 0.05f, 1.8f, 0.05f);
                m.pop();
            }
        } else if (style == 5) {     // чёрное солнце с кровавым кольцом
            float grow = Math.min(1f, t / 1.5f) * (1f - end);
            m.translate(0, 3.2, 0);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 30f));
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20;
                m.push();
                m.translate(Math.cos(a) * grow * 1.3, Math.sin(a) * grow * 1.3, 0);
                box(m.peek(), vc, 0xC01018, -0.11f, -0.11f, -0.05f, 0.11f, 0.11f, 0.05f);
                m.pop();
            }
            for (int i = -8; i <= 8; i++) {
                float y = i / 8f, w = (float) Math.sqrt(1 - y * y * 0.98f);
                e = m.peek();
                box(e, vc, 0x050204, -w * grow * 1.15f, y * grow * 1.15f, -0.02f, w * grow * 1.15f,
                        y * grow * 1.15f + 0.15f * grow, 0.02f);
            }
        } else if (style == 6) {     // кости из земли и синее сердце
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                float up = Math.max(0f, Math.min(1f, (t - i * 0.07f) * 4f));
                float h = (0.9f + (i % 3) * 0.35f) * up;
                m.push();
                m.translate(Math.cos(a) * 1.2, 0, Math.sin(a) * 1.2);
                e = m.peek();
                box(e, vc, 0xF0EEE4, -0.07f, 0f, -0.07f, 0.07f, h, 0.07f);
                box(e, vc, 0xF0EEE4, -0.15f, h, -0.08f, -0.01f, h + 0.14f, 0.08f);
                box(e, vc, 0xF0EEE4, 0.01f, h, -0.08f, 0.15f, h + 0.14f, 0.08f);
                m.pop();
            }
            m.translate(0, 1.4 + Math.min(t, 3f) * 0.4, 0);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 120f));
            e = m.peek();
            String[] heart = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
            for (int y = 0; y < heart.length; y++) {
                for (int x = 0; x < 7; x++) {
                    if (heart[y].charAt(x) == '#') {
                        box(e, vc, 0x2050FF, (x - 3.5f) * 0.09f, (3 - y) * 0.09f, -0.05f, (x - 2.5f) * 0.09f,
                                (4 - y) * 0.09f, 0.05f);
                    }
                }
            }
        } else {                     // цифровой сбой: силуэт рассыпается на кубики
            java.util.Random r = new java.util.Random(k.time);
            e = m.peek();
            for (int i = 0; i < 90; i++) {
                float x = (r.nextFloat() - 0.5f) * k.width, y = r.nextFloat() * k.height;
                float z = (r.nextFloat() - 0.5f) * k.width, s = 0.04f + r.nextFloat() * 0.06f;
                float spread = 1f + t * t * 0.35f * r.nextFloat();
                float jitter = r.nextInt(5) == (int) (t * 14) % 5 ? 0.18f : 0f;
                float px = x * spread + jitter, py = y + t * r.nextFloat() * 0.6f, pz = z * spread;
                box(e, vc, i % 3 == 0 ? 0xFF2090 : i % 3 == 1 ? 0x20F0FF : 0xF8F020, px - s, py - s, pz - s,
                        px + s, py + s, pz + s);
            }
        }
        m.pop();
    }

    private static int mix(int a, int b, float k) {
        int out = 0;
        for (int s = 0; s < 24; s += 8) {
            int x = (a >> s) & 255, y = (b >> s) & 255;
            out |= (int) (x + (y - x) * k) << s;
        }
        return out;
    }

    private static void box(MatrixStack.Entry e, VertexConsumer vc, int c, float a, float b, float d,
                            float x, float y, float z) {
        quad(e, vc, mix(0, c, 0.8f), a, b, d, x, b, d, x, y, d, a, y, d);
        quad(e, vc, mix(0, c, 0.9f), a, b, z, x, b, z, x, y, z, a, y, z);
        quad(e, vc, mix(0, c, 0.6f), a, b, d, a, b, z, a, y, z, a, y, d);
        quad(e, vc, mix(0, c, 0.7f), x, b, d, x, b, z, x, y, z, x, y, d);
        quad(e, vc, c, a, y, d, x, y, d, x, y, z, a, y, z);
    }

    private static void quad(MatrixStack.Entry e, VertexConsumer vc, int c, float... v) {
        for (int i = 0; i < 12; i += 3) {
            Fx.vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), v[i], v[i + 1], v[i + 2], 0.5f, 0.5f, c, 255,
                    Fx.FULL, 0f, 1f, 0f);
        }
    }
}
