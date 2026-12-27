package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Крылья за спиной: дракон, ангел, летучая мышь, лёд. Машут в полёте и при прыжках. */
public class WingsFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final int[][] MEMBRANE = {{0}, {0xA51826, 0x3C0C10}, {0xF5F5FA, 0xBEC3D2}, {0x5A288C, 0x1E1432}, {0x78DCFF, 0x3C96D2}};

    public WingsFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                       float headYaw, float headPitch) {
        PvpConfig c = PvpConfig.INSTANCE;
        int style = c.wings;
        if (style <= 0 || p.isInvisible() || p.isSpectator()) return;
        if (c.brandWho == 0 && p != MinecraftClient.getInstance().player) return;
        float t = p.age + tickDelta;
        boolean air = !p.isOnGround();
        float flap = (float) Math.sin(t * (air ? 0.5f : 0.1f)) * (air ? 0.5f : 0.1f) + (air ? 0.15f : 0f);
        boolean chest = !p.getEquippedStack(EquipmentSlot.CHEST).isEmpty();
        float zb = ((chest ? 3.0f : 2.0f) + 0.5f) / 16f;

        m.push();
        getContextModel().body.rotate(m);
        MatrixStack.Entry e = m.peek();
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(Fx.WHITE));
        for (int side = -1; side <= 1; side += 2) {
            // несколько слоёв разной яркости дают толщину
            for (int layer = 0; layer < 5; layer++) {
                depth = layer * 0.012f;
                if (style == 1 || style == 3) membraneWing(e, vc, shaded(light, layer), side, flap, style);
                else featherWing(e, vc, shaded(light, layer), side, flap, style);
            }
            depth = 0f;
        }
        m.pop();
    }

    /** Задние слои темнее: уменьшаем освещение. */
    private static int shaded(int light, int layer) {
        int block = Math.max(0, (light & 0xFFFF) - (4 - layer) * 24);
        int sky = Math.max(0, (light >>> 16) - (4 - layer) * 24);
        return block | (sky << 16);
    }

    private static float depth = 0f;

    private static void pt(MatrixStack.Entry e, VertexConsumer vc, int light, int rgb, int side, float flap,
                           float u, float v, float zb) {
        float cf = (float) Math.cos(flap), sf = (float) Math.sin(flap);
        float uu = u * cf - v * sf, vv = u * sf + v * cf;
        Matrix4f mat = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        Fx.vtxc(vc, mat, nm, side * (0.13f + uu), 0.06f - vv, zb + depth + 0.15f * uu, 0f, 0f, rgb, 255, light, 0f, 0f, 1f);
    }

    private void tri(MatrixStack.Entry e, VertexConsumer vc, int light, int rgb, int side, float flap, float zb,
                     float[] a, float[] b, float[] c) {
        pt(e, vc, light, rgb, side, flap, a[0], a[1], zb);
        pt(e, vc, light, rgb, side, flap, b[0], b[1], zb);
        pt(e, vc, light, rgb, side, flap, c[0], c[1], zb);
        pt(e, vc, light, rgb, side, flap, a[0], a[1], zb);
    }

    private void membraneWing(MatrixStack.Entry e, VertexConsumer vc, int light, int side, float flap, int style) {
        int mem = MEMBRANE[style][0], bone = MEMBRANE[style][1];
        float s = style == 3 ? 0.75f : 1f;
        float[] r = {0f, 0f}, a = {1.5f * s, 0.8f * s}, f1 = {1.25f * s, 0.1f * s}, f2 = {0.9f * s, -0.45f * s}, f3 = {0.4f * s, -0.7f * s};
        float zb = 0.19f;
        tri(e, vc, light, mem, side, flap, zb, r, a, f1);
        tri(e, vc, light, mem, side, flap, zb, r, f1, f2);
        tri(e, vc, light, mem, side, flap, zb, r, f2, f3);
        float w = 0.03f;
        tri(e, vc, light, bone, side, flap, zb + 0.002f, r, a, new float[]{a[0] * 0.5f, a[1] * 0.5f + w});
        tri(e, vc, light, bone, side, flap, zb + 0.002f, r, f1, new float[]{f1[0] * 0.5f, f1[1] * 0.5f + w});
        tri(e, vc, light, bone, side, flap, zb + 0.002f, r, f2, new float[]{f2[0] * 0.5f, f2[1] * 0.5f + w});
    }

    private void featherWing(MatrixStack.Entry e, VertexConsumer vc, int light, int side, float flap, int style) {
        float zb = 0.19f;
        for (int k = 0; k < 5; k++) {
            int col = (k % 2 == 0) ? MEMBRANE[style][0] : MEMBRANE[style][1];
            float len = 1.45f - k * 0.17f;
            float ang = (float) Math.toRadians(32 - k * 16);
            float ex = (float) Math.cos(ang) * len, ey = (float) Math.sin(ang) * len;
            float[] r = {0f, -0.12f * k + 0.1f};
            float[] a = {ex, ey + 0.1f};
            float[] b = {ex - 0.04f, ey - 0.2f};
            pt(e, vc, light, col, side, flap, r[0], r[1], zb + 0.001f * k);
            pt(e, vc, light, col, side, flap, a[0], a[1], zb + 0.001f * k);
            pt(e, vc, light, col, side, flap, b[0], b[1], zb + 0.001f * k);
            pt(e, vc, light, col, side, flap, r[0], r[1] - 0.18f, zb + 0.001f * k);
        }
    }
}
