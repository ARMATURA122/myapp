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

/** Пульсирующая метка жертвы на спине. */
public class BrandFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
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
        float hw = 2.7f / 16f * (1f + 0.12f * beat);
        float hh = 5.4f / 16f * (1f + 0.12f * beat);

        m.push();
        getContextModel().body.rotate(m);
        MatrixStack.Entry e = m.peek();

        VertexConsumer glow = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(Fx.BRAND_GLOW));
        quad(e, glow, cy, z - 0.0004f, hw * 1.9f, hh * 1.5f, (int) (255 * (0.35f + 0.55f * beat)));
        VertexConsumer main = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(Fx.BRAND));
        quad(e, main, cy, z, hw, hh, (int) (255 * (0.70f + 0.30f * beat)));
        m.pop();
    }

    private static void quad(MatrixStack.Entry e, VertexConsumer vc, float cy, float z, float hw, float hh, int a) {
        Matrix4f mat = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        // смотрим со спины: u растёт в сторону модельного -x
        Fx.vtx(vc, mat, nm, hw, cy - hh, z, 0f, 0f, a, Fx.FULL, 0f, 0f, 1f);
        Fx.vtx(vc, mat, nm, hw, cy + hh, z, 0f, 1f, a, Fx.FULL, 0f, 0f, 1f);
        Fx.vtx(vc, mat, nm, -hw, cy + hh, z, 1f, 1f, a, Fx.FULL, 0f, 0f, 1f);
        Fx.vtx(vc, mat, nm, -hw, cy - hh, z, 1f, 0f, a, Fx.FULL, 0f, 0f, 1f);
    }
}
