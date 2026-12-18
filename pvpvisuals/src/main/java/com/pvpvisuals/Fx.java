package com.pvpvisuals;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Частицы-метки жертвы и меч Гатса при убийстве (рисуются вручную, без реестров). */
public final class Fx {
    public static final Identifier BRAND = new Identifier("pvpvisuals", "textures/brand.png");
    public static final Identifier BRAND_GLOW = new Identifier("pvpvisuals", "textures/brand_glow.png");
    private static final Identifier SWORD_TEX = new Identifier("pvpvisuals", "textures/item/dragonslayer.png");
    public static final int FULL = 15728880;
    private static final Random RND = new Random();

    private static final class Part {
        double x, y, z, px, py, pz, vx, vy, vz;
        float size, rot, spin;
        int age, max;
    }

    private static final class Sword {
        double x, y, z;
        float yaw, tilt;
        long born;
    }

    private static final List<Part> parts = new ArrayList<>();
    private static final List<Sword> swords = new ArrayList<>();

    private Fx() {
    }

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(Fx::render);
    }

    public static void clear() {
        parts.clear();
        swords.clear();
    }

    public static void brandBurst(double x, double y, double z, int n) {
        for (int i = 0; i < n && parts.size() < 400; i++) {
            Part p = new Part();
            p.x = p.px = x + (RND.nextDouble() - 0.5) * 0.4;
            p.y = p.py = y + (RND.nextDouble() - 0.5) * 0.4;
            p.z = p.pz = z + (RND.nextDouble() - 0.5) * 0.4;
            p.vx = (RND.nextDouble() - 0.5) * 0.28;
            p.vy = 0.02 + RND.nextDouble() * 0.13;
            p.vz = (RND.nextDouble() - 0.5) * 0.28;
            p.size = 0.10f + RND.nextFloat() * 0.10f;
            p.rot = (RND.nextFloat() - 0.5f) * 0.8f;
            p.spin = (RND.nextFloat() - 0.5f) * 0.16f;
            p.max = 16 + RND.nextInt(10);
            parts.add(p);
        }
    }

    public static void spawnSword(LivingEntity victim, double fromX, double fromZ) {
        Sword s = new Sword();
        s.x = victim.getX();
        s.y = victim.getY();
        s.z = victim.getZ();
        double dx = fromX - s.x;
        double dz = fromZ - s.z;
        s.yaw = (float) Math.toDegrees(Math.atan2(dx, dz)) + 35f;
        s.tilt = 0.14f * (RND.nextBoolean() ? 1f : -1f);
        s.born = State.tick;
        swords.add(s);
        if (swords.size() > 8) swords.remove(0);
    }

    public static void tick() {
        if (MinecraftClient.getInstance().world == null) {
            clear();
            return;
        }
        for (int i = parts.size() - 1; i >= 0; i--) {
            Part p = parts.get(i);
            p.px = p.x; p.py = p.y; p.pz = p.z;
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
            p.vx *= 0.88; p.vz *= 0.88; p.vy = p.vy * 0.9 + 0.004;
            p.rot += p.spin;
            if (++p.age >= p.max) parts.remove(i);
        }
        swords.removeIf(s -> State.tick - s.born > 55);
    }

    public static void vtx(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                           float u, float v, int a, int light, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color(255, 255, 255, a).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
    }

    public static void vtxc(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                            float u, float v, int rgb, int a, int light, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, a).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
    }

    private static void render(WorldRenderContext ctx) {
        VertexConsumerProvider vcp = ctx.consumers();
        if (vcp == null || (parts.isEmpty() && swords.isEmpty())) return;
        MatrixStack m = ctx.matrixStack();
        Vec3d cam = ctx.camera().getPos();
        float td = ctx.tickDelta();

        if (!parts.isEmpty()) {
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(BRAND));
            int rgb = Theme.rgb();
            for (Part p : parts) {
                float k = (p.age + td) / p.max;
                float fade = k < 0.15f ? k / 0.15f : 1f - (k - 0.15f) / 0.85f;
                int a = (int) (255 * MathHelper.clamp(fade, 0f, 1f));
                if (a < 6) continue;
                float sz = p.size * (0.6f + 0.8f * Math.min(1f, k * 4f));
                double ix = MathHelper.lerp(td, p.px, p.x);
                double iy = MathHelper.lerp(td, p.py, p.y);
                double iz = MathHelper.lerp(td, p.pz, p.z);
                m.push();
                m.translate(ix - cam.x, iy - cam.y, iz - cam.z);
                m.multiply(ctx.camera().getRotation());
                m.multiply(RotationAxis.POSITIVE_Z.rotation(p.rot));
                MatrixStack.Entry e = m.peek();
                float hw = sz * 0.47f, hh = sz;
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), -hw, -hh, 0f, 1f, 1f, rgb, a, FULL, 0f, 1f, 0f);
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), -hw, hh, 0f, 1f, 0f, rgb, a, FULL, 0f, 1f, 0f);
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), hw, hh, 0f, 0f, 0f, rgb, a, FULL, 0f, 1f, 0f);
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), hw, -hh, 0f, 0f, 1f, rgb, a, FULL, 0f, 1f, 0f);
                m.pop();
            }
        }

        if (!swords.isEmpty()) {
            VertexConsumer sv = vcp.getBuffer(RenderLayer.getEntityTranslucent(SWORD_TEX));
            MinecraftClient mc = MinecraftClient.getInstance();
            for (Sword s : swords) {
                float age = (State.tick - s.born) + td;
                float alpha = age > 38f ? 1f - (age - 38f) / 14f : 1f;
                if (alpha <= 0f) continue;
                float drop = age < 5f ? (float) Math.pow(1f - age / 5f, 2) * 4.0f : 0f;
                float shake = (age > 5f && age < 18f) ? (float) Math.sin((age - 5f) * 2.2f) * (1f - (age - 5f) / 13f) * 0.06f : 0f;
                int light = mc.world != null
                        ? WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(s.x, s.y + 1.0, s.z)) : FULL;
                float u = 2.4f / 16f;
                m.push();
                m.translate(s.x - cam.x, s.y - 0.35 + drop - cam.y, s.z - cam.z);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s.yaw));
                m.multiply(RotationAxis.POSITIVE_Z.rotation(s.tilt + shake));
                m.scale(u, u, u);
                drawSword(m.peek(), sv, (int) (255 * alpha), light);
                m.pop();
            }
        }
    }

    // ---- меч Гатса «Убийца драконов», остриём вниз (единицы = пиксели модели) ----
    private static final float[] BLADE = {0f, 0f, 0.5f, 0.5f};
    private static final float[] EDGE = {0.5f, 0f, 1f, 0.5f};
    private static final float[] GRIP = {0f, 0.5f, 0.5f, 1f};
    private static final float[] METAL = {0.5f, 0.5f, 1f, 1f};

    private static void drawSword(MatrixStack.Entry e, VertexConsumer vc, int a, int light) {
        box(e, vc, -1.75f, 0f, -0.9f, 1.75f, 1.5f, 0.9f, BLADE, EDGE, a, light);       // острие
        box(e, vc, -2.5f, 1.5f, -1.0f, 2.5f, 3f, 1.0f, BLADE, EDGE, a, light);        // скос
        box(e, vc, -3f, 3f, -1.2f, 3f, 14.5f, 1.2f, BLADE, EDGE, a, light);           // клинок
        box(e, vc, -0.7f, 3.5f, -1.3f, 0.7f, 14f, 1.3f, METAL, METAL, a, light);      // дол
        box(e, vc, -4f, 14.5f, -1.6f, 4f, 16f, 1.6f, METAL, METAL, a, light);         // гарда
        box(e, vc, -0.8f, 16f, -0.8f, 0.8f, 20.5f, 0.8f, GRIP, GRIP, a, light);       // рукоять
        box(e, vc, -1.5f, 20.5f, -1.2f, 1.5f, 22f, 1.2f, METAL, METAL, a, light);     // навершие
    }

    private static void box(MatrixStack.Entry e, VertexConsumer vc,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            float[] big, float[] edge, int a, int light) {
        Matrix4f m = e.getPositionMatrix();
        Matrix3f n = e.getNormalMatrix();
        face(vc, m, n, big, a, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(vc, m, n, big, a, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(vc, m, n, edge, a, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(vc, m, n, edge, a, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(vc, m, n, edge, a, light, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(vc, m, n, edge, a, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private static void face(VertexConsumer vc, Matrix4f m, Matrix3f n, float[] uv, int a, int light,
                             float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        vtx(vc, m, n, ax, ay, az, uv[0], uv[3], a, light, nx, ny, nz);
        vtx(vc, m, n, bx, by, bz, uv[2], uv[3], a, light, nx, ny, nz);
        vtx(vc, m, n, cx, cy, cz, uv[2], uv[1], a, light, nx, ny, nz);
        vtx(vc, m, n, dx, dy, dz, uv[0], uv[1], a, light, nx, ny, nz);
    }
}
