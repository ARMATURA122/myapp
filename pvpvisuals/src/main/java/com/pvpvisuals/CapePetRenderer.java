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

/** Плащ и маленький летающий питомец (видны только у вас). */
public class CapePetRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public static final String[] CAPES = {"Нет", "Проклятый", "Кровавый", "Ледяной", "Золотой"};
    public static final String[] PETS = {"Нет", "Дух", "Слизень", "Огонёк"};
    private static final int[][] CAPE_RGB = {{0, 0}, {0x2A0A4A, 0x9B30FF}, {0x3A0508, 0xC0101C}, {0x0A3A5A, 0x78DCFF}, {0x6A4A00, 0xFFD23F}};
    private static final int[] PET_RGB = {0, 0xC8E8FF, 0x6BD65A, 0xFF8A20};

    public CapePetRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                       float headYaw, float headPitch) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (p != MinecraftClient.getInstance().player || p.isInvisible()) return;
        float t = p.age + tickDelta;
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(Fx.WHITE));
        if (c.cape > 0 && c.cape < CAPE_RGB.length) {
            m.push();
            getContextModel().body.rotate(m);
            MatrixStack.Entry e = m.peek();
            float lift = Math.min(1f, limbDistance) * 0.55f;
            float py = 0.02f, pz = 0.2f;
            for (int i = 1; i <= 8; i++) {
                float k = i / 8f;
                float y = 0.02f + k * (1.05f - lift * 0.4f);
                float z = 0.2f + k * lift + (float) Math.sin(t * 0.15f - k * 4f) * 0.04f * k;
                int col = (i == 8 || i == 1) ? CAPE_RGB[c.cape][1] : CAPE_RGB[c.cape][0];
                quad(e, vc, light, col, -0.28f, py, pz, 0.28f, py, pz, 0.28f, y, z, -0.28f, y, z);
                quad(e, vc, light, CAPE_RGB[c.cape][1], -0.3f, py, pz, -0.25f, py, pz + 0.002f, -0.25f, y, z + 0.002f, -0.3f, y, z);
                quad(e, vc, light, CAPE_RGB[c.cape][1], 0.25f, py, pz + 0.002f, 0.3f, py, pz, 0.3f, y, z, 0.25f, y, z + 0.002f);
                py = y;
                pz = z;
            }
            m.pop();
        }
        if (c.pet > 0 && c.pet < PET_RGB.length) {
            m.push();
            m.translate(0.75f, -0.25f + (float) Math.sin(t * 0.12f) * 0.08f, 0.1f);
            MatrixStack.Entry e = m.peek();
            float s = 0.13f;
            int col = PET_RGB[c.pet];
            quad(e, vc, light, col, -s, -s, -s, s, -s, -s, s, s, -s, -s, s, -s);
            quad(e, vc, light, col, -s, -s, s, s, -s, s, s, s, s, -s, s, s);
            quad(e, vc, light, dim(col), -s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s);
            quad(e, vc, light, dim(col), s, -s, -s, s, -s, s, s, s, s, s, s, -s);
            quad(e, vc, light, col, -s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s);
            quad(e, vc, light, dim(col), -s, s, -s, s, s, -s, s, s, s, -s, s, s);
            float f = -s - 0.002f;
            quad(e, vc, light, 0x101018, -0.08f, -0.04f, f, -0.03f, -0.04f, f, -0.03f, 0.03f, f, -0.08f, 0.03f, f);
            quad(e, vc, light, 0x101018, 0.03f, -0.04f, f, 0.08f, -0.04f, f, 0.08f, 0.03f, f, 0.03f, 0.03f, f);
            m.pop();
        }
    }

    private static int dim(int c) {
        return (c >> 1) & 0x7F7F7F;
    }

    private static void quad(MatrixStack.Entry e, VertexConsumer vc, int light, int rgb, float... v) {
        for (int i = 0; i < 12; i += 3) {
            Fx.vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), v[i], v[i + 1], v[i + 2], 0.5f, 0.5f, rgb, 255, light, 0f, 1f, 0f);
        }
    }
}
