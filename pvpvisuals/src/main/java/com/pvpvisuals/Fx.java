package com.pvpvisuals;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Эффекты в мире: метки-частицы, круги, 3D-мечи и добивания (рисуются вручную, без реестров). */
public final class Fx {
    public static final Identifier BRAND = new Identifier("pvpvisuals", "textures/brand.png");
    public static final Identifier BRAND_GLOW = new Identifier("pvpvisuals", "textures/brand_glow.png");
    private static final Identifier RING = new Identifier("pvpvisuals", "textures/ring.png");
    public static final Identifier WHITE = new Identifier("pvpvisuals", "textures/white.png");

    private static Identifier fxTex(String n) {
        return new Identifier("pvpvisuals", "textures/fx/" + n + ".png");
    }

    // формы частиц: 0 метка, 1 звезда, 2 сердце, 3 снежинка, 4 свечение, 5 светлячок, 6 пузырь
    private static final Identifier[] SHAPE_TEX = {BRAND, fxTex("star"), fxTex("heart"), fxTex("snowflake"),
            fxTex("bloom"), fxTex("firefly"), fxTex("bubble")};
    private static final float[] SHAPE_GRAV = {0.004f, -0.012f, -0.012f, -0.006f, 0f, 0.002f, 0f};
    public static final int FULL = 15728880;
    private static final Random RND = new Random();

    // порядок = EquipAnim.Kind: GUTS, ARTHAS, FLIP, DRAW, SPIN, PULSE
    private static final String[] NAMES = {"netherite", "diamond", "iron", "stone", "golden", "wooden", "karambit", "butterfly", "m9", "rebellion", "yamato"};
    private static final Identifier[] TEX = new Identifier[11];
    private static final float[][][] MODELS = SwordModels.MODELS;
    private static final float[] LEN = SwordModels.LEN;

    static {
        for (int i = 0; i < 11; i++) TEX[i] = new Identifier("pvpvisuals", "textures/item/" + NAMES[i] + "_3d.png");
    }

    private static final class Part {
        double x, y, z, px, py, pz, vx, vy, vz;
        float size, rot, spin, grav;
        int shape;
        int age, max;
    }

    private static final class Ring {
        double x, y, z;
        float r0, r1;
        long born;
        int max;
    }

    private static final class Fin {
        int k;
        double x, y, z;
        float h, yaw, tilt, dir;
        double ax, az;
        long born;
    }

    private static final List<Part> parts = new ArrayList<>();
    private static final List<Ring> rings = new ArrayList<>();
    private static final List<Fin> fins = new ArrayList<>();
    private static boolean lastGround = true;

    private Fx() {
    }

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(Fx::render);
    }

    public static void clear() {
        parts.clear();
        rings.clear();
        fins.clear();
    }

    // ---------- создание эффектов ----------
    public static void brandBurst(double x, double y, double z, int n) {
        shapeBurst(0, x, y, z, n, 1f);
    }

    public static void shapeBurst(int shape, double x, double y, double z, int n, float scale) {
        for (int i = 0; i < n && parts.size() < 400; i++) {
            Part p = new Part();
            p.shape = shape;
            p.grav = SHAPE_GRAV[shape];
            p.x = p.px = x + (RND.nextDouble() - 0.5) * 0.4;
            p.y = p.py = y + (RND.nextDouble() - 0.5) * 0.4;
            p.z = p.pz = z + (RND.nextDouble() - 0.5) * 0.4;
            p.vx = (RND.nextDouble() - 0.5) * 0.28;
            p.vy = 0.02 + RND.nextDouble() * 0.13;
            p.vz = (RND.nextDouble() - 0.5) * 0.28;
            p.size = (shape == 0 ? 0.10f + RND.nextFloat() * 0.10f : 0.07f + RND.nextFloat() * 0.08f) * scale;
            p.rot = (RND.nextFloat() - 0.5f) * 0.8f;
            p.spin = (RND.nextFloat() - 0.5f) * 0.16f;
            p.max = 16 + RND.nextInt(10);
            parts.add(p);
        }
    }

    /** Светящийся пузырь в точке удара. */
    public static void bubble(double x, double y, double z) {
        if (parts.size() >= 400) return;
        Part p = new Part();
        p.shape = 6;
        p.x = p.px = x;
        p.y = p.py = y;
        p.z = p.pz = z;
        p.size = 0.35f;
        p.max = 10;
        parts.add(p);
    }

    public static void addRing(double x, double y, double z, float r0, float r1, int max) {
        Ring r = new Ring();
        r.x = x; r.y = y; r.z = z; r.r0 = r0; r.r1 = r1; r.max = max; r.born = State.tick;
        rings.add(r);
        if (rings.size() > 12) rings.remove(0);
    }

    private static void spray(ParticleEffect e, double x, double y, double z, int n, double spread, double up) {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) return;
        for (int i = 0; i < n; i++) {
            w.addParticle(e, x + (RND.nextDouble() - 0.5) * spread, y + (RND.nextDouble() - 0.5) * spread,
                    z + (RND.nextDouble() - 0.5) * spread, (RND.nextDouble() - 0.5) * 0.2, up * RND.nextDouble(),
                    (RND.nextDouble() - 0.5) * 0.2);
        }
    }

    /** Добивание: у каждого меча своё. */
    public static void finisher(LivingEntity v, ClientPlayerEntity att) {
        EquipAnim.Kind k = EquipAnim.kindFor(att.getMainHandStack().getItem());
        if (k == null || k.ordinal() > 5) return;
        Fin f = new Fin();
        f.k = k.ordinal();
        f.x = v.getX(); f.y = v.getY(); f.z = v.getZ();
        f.h = v.getHeight();
        f.yaw = (float) Math.toDegrees(Math.atan2(att.getX() - f.x, att.getZ() - f.z)) + 35f;
        f.tilt = 0.14f * (RND.nextBoolean() ? 1f : -1f);
        f.ax = att.getX();
        f.az = att.getZ();
        f.dir = (float) Math.toDegrees(Math.atan2(f.x - att.getX(), f.z - att.getZ()));
        f.born = State.tick;
        fins.add(f);
        if (fins.size() > 6) fins.remove(0);
        double cy = f.y + f.h * 0.5;
        switch (k) {
            case GUTS:
                brandBurst(f.x, cy, f.z, 14);
                addRing(f.x, f.y + 0.05, f.z, 0.3f, 2.6f, 14);
                spray(new DustParticleEffect(new Vector3f(0.75f, 0.02f, 0.06f), 1.5f), f.x, f.y + f.h * 0.55, f.z, 40, 1.4, 0.15);
                spray(ParticleTypes.CRIT, f.x, f.y + f.h * 0.55, f.z, 18, 1.6, 0.1);
                break;
            case ARTHAS:
                spray(ParticleTypes.SNOWFLAKE, f.x, cy, f.z, 26, 1.4, 0.2);
                spray(ParticleTypes.SOUL, f.x, f.y + 0.3, f.z, 8, 0.8, 0.12);
                addRing(f.x, f.y + 0.05, f.z, 0.2f, 2.4f, 18);
                break;
            case FLIP:
                spray(ParticleTypes.SWEEP_ATTACK, f.x, cy, f.z, 2, 0.6, 0);
                spray(ParticleTypes.CRIT, f.x, cy, f.z, 14, 1.0, 0.2);
                break;
            case DRAW:
                spray(ParticleTypes.SWEEP_ATTACK, f.x, cy, f.z, 3, 0.8, 0);
                spray(ParticleTypes.CRIT, f.x, cy, f.z, 10, 1.0, 0.2);
                break;
            case SPIN:
                spray(ParticleTypes.ENCHANTED_HIT, f.x, cy, f.z, 18, 1.4, 0.2);
                break;
            default:
                spray(ParticleTypes.DAMAGE_INDICATOR, f.x, cy, f.z, 10, 1.0, 0.2);
                brandBurst(f.x, cy, f.z, 8);
                addRing(f.x, f.y + 0.05, f.z, 0.3f, 2.0f, 12);
                break;
        }
    }

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            clear();
            lastGround = true;
            return;
        }
        ClientPlayerEntity p = mc.player;
        boolean g = p.isOnGround();
        if (lastGround && !g && p.getVelocity().y > 0.2 && PvpConfig.INSTANCE.jumpCircle) {
            addRing(p.getX(), p.getY() + 0.03, p.getZ(), 0.3f, 1.8f, 16);
        }
        lastGround = g;

        for (int i = parts.size() - 1; i >= 0; i--) {
            Part q = parts.get(i);
            q.px = q.x; q.py = q.y; q.pz = q.z;
            q.x += q.vx; q.y += q.vy; q.z += q.vz;
            q.vx *= 0.88; q.vz *= 0.88; q.vy = q.vy * 0.9 + q.grav;
            q.rot += q.spin;
            if (++q.age >= q.max) parts.remove(i);
        }
        fins.removeIf(f -> State.tick - f.born > 56);
        rings.removeIf(r -> State.tick - r.born > r.max);
    }

    // ---------- вершины ----------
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

    // ---------- рендер ----------
    private static void render(WorldRenderContext ctx) {
        VertexConsumerProvider vcp = ctx.consumers();
        MinecraftClient mc = MinecraftClient.getInstance();
        PvpConfig c = PvpConfig.INSTANCE;
        if (vcp == null || mc.world == null) return;
        boolean tr = c.targetRing && State.target != null && State.targetVisible();
        if (parts.isEmpty() && fins.isEmpty() && rings.isEmpty() && !tr) return;
        MatrixStack m = ctx.matrixStack();
        Vec3d cam = ctx.camera().getPos();
        float td = ctx.tickDelta();

        renderParts(ctx, vcp, m, cam, td);
        renderRings(vcp, m, cam, td, tr, c);
        renderFins(mc, vcp, m, cam, td);
    }

    private static void renderParts(WorldRenderContext ctx, VertexConsumerProvider vcp, MatrixStack m, Vec3d cam, float td) {
        if (parts.isEmpty()) return;
        int rgb = Theme.rgb();
        for (int sh = 0; sh < SHAPE_TEX.length; sh++) {
            VertexConsumer vc = null;
            for (Part p : parts) {
                if (p.shape != sh) continue;
                float k = (p.age + td) / p.max;
                float fade = sh == 6 ? (1f - k) * 0.8f : (k < 0.15f ? k / 0.15f : 1f - (k - 0.15f) / 0.85f);
                int a = (int) (255 * MathHelper.clamp(fade, 0f, 1f));
                if (a < 6) continue;
                if (vc == null) vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SHAPE_TEX[sh]));
                float sz = sh == 6 ? p.size * (0.4f + 1.6f * k) : p.size * (0.6f + 0.8f * Math.min(1f, k * 4f));
                double ix = MathHelper.lerp(td, p.px, p.x);
                double iy = MathHelper.lerp(td, p.py, p.y);
                double iz = MathHelper.lerp(td, p.pz, p.z);
                m.push();
                m.translate(ix - cam.x, iy - cam.y, iz - cam.z);
                m.multiply(ctx.camera().getRotation());
                m.multiply(RotationAxis.POSITIVE_Z.rotation(p.rot));
                MatrixStack.Entry e = m.peek();
                float hw = sh == 0 ? sz * 0.47f : sz, hh = sz;
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), -hw, -hh, 0f, 1f, 1f, rgb, a, FULL, 0f, 1f, 0f);
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), -hw, hh, 0f, 1f, 0f, rgb, a, FULL, 0f, 1f, 0f);
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), hw, hh, 0f, 0f, 0f, rgb, a, FULL, 0f, 1f, 0f);
                vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), hw, -hh, 0f, 0f, 1f, rgb, a, FULL, 0f, 1f, 0f);
                m.pop();
            }
        }
    }

    private static void quadXY(MatrixStack.Entry e, VertexConsumer vc, float hw, float hh, int rgb, int a) {
        Matrix4f mat = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        vtxc(vc, mat, nm, -hw, -hh, 0f, 0f, 0f, rgb, a, FULL, 0f, 0f, 1f);
        vtxc(vc, mat, nm, hw, -hh, 0f, 1f, 0f, rgb, a, FULL, 0f, 0f, 1f);
        vtxc(vc, mat, nm, hw, hh, 0f, 1f, 1f, rgb, a, FULL, 0f, 0f, 1f);
        vtxc(vc, mat, nm, -hw, hh, 0f, 0f, 1f, rgb, a, FULL, 0f, 0f, 1f);
    }

    private static void ringQuad(MatrixStack m, VertexConsumer vc, float r, float rot, int a) {
        m.push();
        m.multiply(RotationAxis.POSITIVE_Y.rotation(rot));
        MatrixStack.Entry e = m.peek();
        Matrix4f mat = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        int rgb = Theme.rgb();
        vtxc(vc, mat, nm, -r, 0f, -r, 0f, 0f, rgb, a, FULL, 0f, 1f, 0f);
        vtxc(vc, mat, nm, -r, 0f, r, 0f, 1f, rgb, a, FULL, 0f, 1f, 0f);
        vtxc(vc, mat, nm, r, 0f, r, 1f, 1f, rgb, a, FULL, 0f, 1f, 0f);
        vtxc(vc, mat, nm, r, 0f, -r, 1f, 0f, rgb, a, FULL, 0f, 1f, 0f);
        m.pop();
    }

    private static void renderRings(VertexConsumerProvider vcp, MatrixStack m, Vec3d cam, float td, boolean tr, PvpConfig c) {
        if (rings.isEmpty() && !tr) return;
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(RING));
        for (Ring r : rings) {
            float k = MathHelper.clamp(((State.tick - r.born) + td) / r.max, 0f, 1f);
            float e = 1f - (1f - k) * (1f - k);
            int a = (int) (255 * (1f - k));
            if (a < 5) continue;
            m.push();
            m.translate(r.x - cam.x, r.y - cam.y, r.z - cam.z);
            ringQuad(m, vc, MathHelper.lerp(e, r.r0, r.r1), k * 1.5f, a);
            m.pop();
        }
        if (tr) {
            LivingEntity t = State.target;
            double ix = MathHelper.lerp(td, t.prevX, t.getX());
            double iy = MathHelper.lerp(td, t.prevY, t.getY());
            double iz = MathHelper.lerp(td, t.prevZ, t.getZ());
            float phase = (State.tick + td) * (0.06f + 0.02f * c.ringSpeed);
            float rad = t.getWidth() * 0.8f + 0.3f;
            for (int i = 0; i < 3; i++) {
                float ph = phase - i * 0.45f;
                double yy = iy + (0.5 + 0.5 * Math.sin(ph)) * t.getHeight();
                m.push();
                m.translate(ix - cam.x, yy - cam.y, iz - cam.z);
                ringQuad(m, vc, rad, (State.tick + td) * 0.12f, (int) (255 * (1f - i * 0.35f)));
                m.pop();
            }
        }
    }

    // ---------- 3D-мечи ----------
    private static float[] swatch(int idx) {
        int sx = idx % 8, sy = idx / 8;
        return new float[]{(sx * 8 + 1) / 64f, (sy * 8 + 1) / 64f, (sx * 8 + 7) / 64f, (sy * 8 + 7) / 64f};
    }

    private static void model(MatrixStack m, VertexConsumerProvider vcp, int k, int a, int light) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(TEX[k]));
        MatrixStack.Entry e = m.peek();
        for (float[] b : MODELS[k]) box(e, vc, b[0], b[1], b[2], b[3], b[4], b[5], swatch((int) b[6]), a, light);
    }

    private static final Identifier STEEL = new Identifier("pvpvisuals", "textures/fx/solid_steel.png");
    private static final Identifier RED = new Identifier("pvpvisuals", "textures/fx/solid_red.png");
    private static final Identifier GLOWTEX = new Identifier("pvpvisuals", "textures/fx/solid_glow.png");

    private static int mi(int k) {
        return PvpConfig.INSTANCE.swordModel[k];
    }

    private static float unit(int k, float blocks) {
        return blocks / LEN[k];
    }

    private static int alphaFor(float age, float fadeStart, float len) {
        return (int) (255 * MathHelper.clamp(1f - (age - fadeStart) / len, 0f, 1f));
    }

    /** Меч остриём вниз: остриё в начале координат, потом масштаб. */
    private static void tipDown(MatrixStack m, int k, float unit) {
        m.scale(unit, unit, unit);
        m.translate(0, LEN[k], 0);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180f));
    }

    private static void renderFins(MinecraftClient mc, VertexConsumerProvider vcp, MatrixStack m, Vec3d cam, float td) {
        for (Fin f : fins) {
            float age = (State.tick - f.born) + td;
            int light = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(f.x, f.y + 1.0, f.z));
            m.push();
            m.translate(f.x - cam.x, f.y - cam.y, f.z - cam.z);
            switch (f.k) {
                case 0: { // Гатс: широкий горизонтальный взмах — рассекает врага пополам
                    float sw = MathHelper.clamp((age - 1f) / 4f, 0f, 1f);
                    float ez = sw * sw * (3f - 2f * sw);
                    float phi = MathHelper.lerp(ez, -95f, 95f);
                    int a = alphaFor(age, 9f, 6f);
                    float px = (float) (f.ax - f.x), pz = (float) (f.az - f.z), py = f.h * 0.55f;
                    if (age >= 1f && age < 18f) { // дуга-след взмаха
                        VertexConsumer tv = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE));
                        m.push();
                        m.translate(px, py, pz);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f.dir));
                        MatrixStack.Entry te = m.peek();
                        float fadeT = MathHelper.clamp(1f - (age - 5f) / 12f, 0f, 1f);
                        int seg = 14;
                        float r0 = 1.2f, r1 = 4.4f;
                        for (int i = 0; i < seg; i++) {
                            float a0 = (float) Math.toRadians(MathHelper.lerp(i / (float) seg, -95f, phi));
                            float a1 = (float) Math.toRadians(MathHelper.lerp((i + 1) / (float) seg, -95f, phi));
                            int al = (int) (200 * fadeT * (i + 1) / seg);
                            if (al < 4) continue;
                            Matrix4f tm = te.getPositionMatrix();
                            Matrix3f tn = te.getNormalMatrix();
                            vtxc(tv, tm, tn, (float) Math.sin(a0) * r0, 0f, (float) Math.cos(a0) * r0, 0f, 0f, 0xFFFFFF, al / 4, FULL, 0f, 1f, 0f);
                            vtxc(tv, tm, tn, (float) Math.sin(a0) * r1, 0f, (float) Math.cos(a0) * r1, 0f, 1f, 0xFFFFFF, al, FULL, 0f, 1f, 0f);
                            vtxc(tv, tm, tn, (float) Math.sin(a1) * r1, 0f, (float) Math.cos(a1) * r1, 1f, 1f, 0xFFFFFF, al, FULL, 0f, 1f, 0f);
                            vtxc(tv, tm, tn, (float) Math.sin(a1) * r0, 0f, (float) Math.cos(a1) * r0, 1f, 0f, 0xFFFFFF, al / 4, FULL, 0f, 1f, 0f);
                        }
                        m.pop();
                    }
                    if (a > 0 && age >= 0.5f) { // сам меч
                        m.push();
                        m.translate(px, py, pz);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f.dir + phi));
                        m.translate(0, 0, 0.45f);
                        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
                        float u = unit(mi(0), 3.9f);
                        m.scale(u, u, u);
                        model(m, vcp, mi(0), a, light);
                        m.pop();
                    }
                    if (age > 2.5f && age < 14f) { // светящаяся линия разреза на уровне пояса
                        float grow = Math.min(1f, (age - 2.5f) / 1.5f);
                        float fa = MathHelper.clamp(1f - (age - 5f) / 9f, 0f, 1f);
                        VertexConsumer lv = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE));
                        m.push();
                        m.translate(0, py, 0);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f.dir));
                        MatrixStack.Entry le = m.peek();
                        quadXY(le, lv, 1.3f * grow, 0.20f, Theme.rgb(), (int) (110 * fa));
                        quadXY(le, lv, 1.3f * grow, 0.04f, 0xFFFFFF, (int) (255 * fa));
                        m.pop();
                    }
                    break;
                }
                case 1: { // Артас: Frostmourne поднимается из-под земли
                    int a = alphaFor(age, 40f, 14f);
                    if (a > 0) {
                        float t = Math.min(1f, age / 6f);
                        float rise = 1f - (1f - t) * (1f - t);
                        m.translate(0, -3.9f + 2.5f * rise, 0);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f.yaw + age * 6f));
                        float u = unit(mi(1), 3.6f);
                        m.scale(u, u, u);
                        model(m, vcp, mi(1), a, light);
                    }
                    break;
                }
                case 2: { // железный: клинок кружит вокруг цели
                    if (age < 10f) {
                        int a = alphaFor(age, 6f, 4f);
                        m.translate(0, f.h * 0.55f, 0);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(age * 70f));
                        m.translate(1.25f, 0, 0);
                        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
                        float u = unit(mi(2), 3.2f);
                        m.scale(u, u, u);
                        m.translate(0, -LEN[mi(2)] / 2f, 0);
                        model(m, vcp, mi(2), a, light);
                    }
                    break;
                }
                case 3: { // каменный: две косые сечки крест-накрест
                    for (int s = 0; s < 2; s++) {
                        float t = (age - s * 4f) / 4f;
                        if (t < 0f || t > 1.6f) continue;
                        float pos = (MathHelper.clamp(t, 0f, 1f) * 2f - 1f) * 2.4f;
                        int a = (int) (255 * (t > 1f ? 1f - (t - 1f) / 0.6f : 1f));
                        m.push();
                        m.translate(0, f.h * 0.55f, 0);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f.yaw));
                        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s == 0 ? 40f : -40f));
                        m.translate(pos, 0, 0);
                        float u = unit(mi(3), 3.2f);
                        m.scale(u, u, u);
                        m.translate(0, -LEN[mi(3)] / 2f, 0);
                        model(m, vcp, mi(3), a, light);
                        m.pop();
                    }
                    break;
                }
                case 4: { // золотой: цепи затягиваются, потом удар сверху
                    if (age < 26f) {
                        int a = alphaFor(age, 18f, 8f);
                        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(STEEL));
                        float tr = Math.min(1f, age / 12f);
                        float[] sw = {0.1f, 0.1f, 0.9f, 0.9f};
                        for (int i = 0; i < 12; i++) {
                            float ang = (float) Math.toRadians(i * 30f + age * 25f);
                            float rad = age < 16f ? MathHelper.lerp(tr, 1.6f, 0.5f) : 0.5f + (age - 16f) * 0.25f;
                            float y = f.h * (i / 12f) + 0.1f;
                            m.push();
                            m.translate(Math.cos(ang) * rad, y, Math.sin(ang) * rad);
                            m.multiply(RotationAxis.POSITIVE_Y.rotation(-ang));
                            box(m.peek(), vc, -0.07f, -0.11f, -0.05f, 0.07f, 0.11f, 0.05f, sw, a, light);
                            m.pop();
                        }
                    }
                    if (age > 9f && age < 40f) {
                        int a = alphaFor(age, 30f, 10f);
                        float d = age < 14f ? (float) Math.pow(1f - (age - 9f) / 5f, 2) * 3.2f : 0f;
                        m.translate(0, -0.3 + d, 0);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f.yaw));
                        tipDown(m, mi(4), unit(mi(4), 3.0f));
                        model(m, vcp, mi(4), a, light);
                    }
                    break;
                }
                default: { // деревянный: красные шипы из земли и удар
                    VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(RED));
                    VertexConsumer gv = vcp.getBuffer(RenderLayer.getEntityTranslucent(GLOWTEX));
                    float[] red = {0.1f, 0.1f, 0.9f, 0.9f};
                    float[] glow = red;
                    for (int i = 0; i < 8; i++) {
                        float g = age < 4f ? age / 4f : (age < 12f ? 1f : 1f - (age - 12f) / 6f);
                        if (g <= 0f) break;
                        float ang = (float) Math.toRadians(i * 45f + 22.5f);
                        float hgt = 2.4f * g;
                        m.push();
                        m.translate(Math.cos(ang) * 1.0, 0, Math.sin(ang) * 1.0);
                        m.multiply(RotationAxis.POSITIVE_Y.rotation(-ang));
                        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-14f));
                        box(m.peek(), vc, -0.09f, 0f, -0.09f, 0.09f, hgt, 0.09f, red, 255, light);
                        box(m.peek(), gv, -0.06f, hgt, -0.06f, 0.06f, hgt + 0.25f, 0.06f, glow, 255, FULL);
                        m.pop();
                    }
                    if (age > 3f && age < 44f) {
                        int a = alphaFor(age, 34f, 10f);
                        float d = age < 8f ? (float) Math.pow(1f - (age - 3f) / 5f, 2) * 3.5f : 0f;
                        m.translate(0, -0.3 + d, 0);
                        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f.yaw));
                        m.multiply(RotationAxis.POSITIVE_Z.rotation(f.tilt));
                        tipDown(m, mi(5), unit(mi(5), 3.0f));
                        model(m, vcp, mi(5), a, light);
                    }
                    break;
                }
            }
            m.pop();
        }
    }

    private static void box(MatrixStack.Entry e, VertexConsumer vc,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            float[] uv, int a, int light) {
        Matrix4f m = e.getPositionMatrix();
        Matrix3f n = e.getNormalMatrix();
        face(vc, m, n, uv, a, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(vc, m, n, uv, a, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(vc, m, n, uv, a, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(vc, m, n, uv, a, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(vc, m, n, uv, a, light, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(vc, m, n, uv, a, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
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
