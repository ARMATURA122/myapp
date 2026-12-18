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

/** Пульсирующая метка жертвы на спине (цвет берётся из темы). */
public class BrandFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final float ASPECT = 96f / 204f;

    public BrandFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                       float headYaw, float headPitch) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (!c.brandBack || p.isInvisible() || p.isSpectator()) return;
        if (c.brandWho == 0 && p != MinecraftClient.getInstance().player) return;

        float t = p.age + tickDelta;
        float speed = 0.06f + 0.03f * c.brandPulse;
        float beat = (float) Math.pow(0.5 + 0.5 * Math.sin(t * speed), 3);

        boolean chest = !p.getEquippedStack(EquipmentSlot.CHEST).isEmpty();
        float z = ((chest ? 3.0f : 2.0f) + 0.08f) / 16f;
        float cy = 6.0f / 16f;
        float size = c.brandSize / 100f;
        float hh = 5.6f / 16f * size * (1f + 0.12f * beat);
        float hw = hh * ASPECT;
        int rgb = Theme.rgb();

        m.push();
        getContextModel().body.rotate(m);
        MatrixStack.Entry e = m.peek();

        VertexConsumer glow = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(Fx.BRAND_GLOW));
        quad(e, glow, cy, z - 0.0004f, hw * 1.5f, hh * 1.25f, rgb, (int) (255 * (0.35f + 0.55f * beat)));
        VertexConsumer main = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(Fx.BRAND));
        quad(e, main, cy, z, hw, hh, rgb, (int) (255 * (0.75f + 0.25f * beat)));
        m.pop();
    }

    private static void quad(MatrixStack.Entry e, VertexConsumer vc, float cy, float z, float hw, float hh, int rgb, int a) {
        Matrix4f mat = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        // смотрим со спины: u растёт в сторону модельного -x
        Fx.vtxc(vc, mat, nm, hw, cy - hh, z, 0f, 0f, rgb, a, Fx.FULL, 0f, 0f, 1f);
        Fx.vtxc(vc, mat, nm, hw, cy + hh, z, 0f, 1f, rgb, a, Fx.FULL, 0f, 0f, 1f);
        Fx.vtxc(vc, mat, nm, -hw, cy + hh, z, 1f, 1f, rgb, a, Fx.FULL, 0f, 0f, 1f);
        Fx.vtxc(vc, mat, nm, -hw, cy - hh, z, 1f, 0f, rgb, a, Fx.FULL, 0f, 0f, 1f);
    }
}
