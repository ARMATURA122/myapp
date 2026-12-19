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
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Китайская шляпа над головой в цвете темы. */
public class ChinaHatFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Identifier WHITE = new Identifier("pvpvisuals", "textures/white.png");

    public ChinaHatFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                       float headYaw, float headPitch) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (!c.chinaHat || p.isInvisible() || p.isSpectator()) return;
        if (c.brandWho == 0 && p != MinecraftClient.getInstance().player) return;

        float size = c.hatSize / 100f;
        float r = 0.55f * size;
        float base = -0.53f;
        float apex = base - 0.36f * size;
        float t = p.age + tickDelta;
        int a = (int) (150 + 40 * Math.sin(t * 0.15));
        int rgb = Theme.rgb();
        int n = 28;

        m.push();
        getContextModel().head.rotate(m);
        MatrixStack.Entry e = m.peek();
        Matrix4f mat = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE));
        for (int i = 0; i < n; i++) {
            double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
            float x0 = (float) Math.cos(t0) * r, z0 = (float) Math.sin(t0) * r;
            float x1 = (float) Math.cos(t1) * r, z1 = (float) Math.sin(t1) * r;
            Fx.vtxc(vc, mat, nm, 0f, apex, 0f, 0f, 0f, rgb, a, Fx.FULL, 0f, -1f, 0f);
            Fx.vtxc(vc, mat, nm, x0, base, z0, 0f, 0f, rgb, a, Fx.FULL, 0f, -1f, 0f);
            Fx.vtxc(vc, mat, nm, x1, base, z1, 0f, 0f, rgb, a, Fx.FULL, 0f, -1f, 0f);
            Fx.vtxc(vc, mat, nm, 0f, apex, 0f, 0f, 0f, rgb, a, Fx.FULL, 0f, -1f, 0f);
            // яркий ободок по краю
            float ix0 = x0 * 0.93f, iz0 = z0 * 0.93f, ix1 = x1 * 0.93f, iz1 = z1 * 0.93f;
            Fx.vtxc(vc, mat, nm, ix0, base, iz0, 0f, 0f, rgb, 255, Fx.FULL, 0f, -1f, 0f);
            Fx.vtxc(vc, mat, nm, x0, base + 0.005f, z0, 0f, 0f, rgb, 255, Fx.FULL, 0f, -1f, 0f);
            Fx.vtxc(vc, mat, nm, x1, base + 0.005f, z1, 0f, 0f, rgb, 255, Fx.FULL, 0f, -1f, 0f);
            Fx.vtxc(vc, mat, nm, ix1, base, iz1, 0f, 0f, rgb, 255, Fx.FULL, 0f, -1f, 0f);
        }
        m.pop();
    }
}
