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
    public static final String[] HATS = {"Нет", "Нимб", "Рога", "Корона", "Кошачьи уши", "Противогаз"};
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
        if (c.hat > 0 && c.hat < HATS.length) {
            m.push();
            getContextModel().head.rotate(m);
            MatrixStack.Entry e = m.peek();
            if (c.hat == 5) {
                for (int i = 0; i < 2; i++) {
                    KnifeMesh.part(m, vcp, "gasmask", i, light, net.minecraft.client.render.OverlayTexture.DEFAULT_UV);
                }
                // маска сменила текстуру: берём буфер заново
                vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(Fx.WHITE));
            } else if (c.hat == 1) {
                float y = -0.72f + (float) Math.sin(t * 0.1f) * 0.02f;
                for (int i = 0; i < 24; i++) {
                    double a = (i + t * 0.05) * Math.PI / 12;
                    cube(e, vc, Fx.FULL, 0xFFE860, (float) Math.cos(a) * 0.27f, y, (float) Math.sin(a) * 0.27f, 0.035f);
                }
            } else if (c.hat == 2) {
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 6; i++) {
                        cube(e, vc, light, i < 4 ? 0x3A0A10 : 0xC0182A, side * (0.2f + i * 0.035f),
                                -0.5f - i * 0.05f + i * i * 0.002f, -0.1f - i * i * 0.004f, 0.065f - i * 0.008f);
                    }
                }
            } else if (c.hat == 3) {
                for (int i = 0; i < 16; i++) {
                    float u = (i % 4) / 4f * 0.52f - 0.26f;
                    float x = i < 4 ? u : i < 8 ? 0.26f : i < 12 ? -u : -0.26f;
                    float z = i < 4 ? -0.26f : i < 8 ? u : i < 12 ? 0.26f : -u;
                    cube(e, vc, light, 0xE8B830, x, -0.54f, z, 0.045f);
                    if (i % 2 == 0) cube(e, vc, light, 0xFFD850, x, -0.61f, z, 0.03f);
                    if (i % 4 == 0) cube(e, vc, Fx.FULL, 0xE02040, x, -0.67f, z, 0.022f);
                }
            } else {
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 4; i++) {
                        cube(e, vc, light, 0x202028, side * 0.17f, -0.52f - i * 0.05f, 0f, 0.085f - i * 0.02f);
                    }
                    cube(e, vc, light, 0xFF90B0, side * 0.17f, -0.55f, -0.08f, 0.03f);
                }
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

    private static void cube(MatrixStack.Entry e, VertexConsumer vc, int light, int col, float x, float y, float z, float s) {
        float a = x - s, b = x + s, c = y - s, d = y + s, f = z - s, g = z + s;
        quad(e, vc, light, col, a, c, f, b, c, f, b, d, f, a, d, f);
        quad(e, vc, light, col, a, c, g, b, c, g, b, d, g, a, d, g);
        quad(e, vc, light, dim(col), a, c, f, a, c, g, a, d, g, a, d, f);
        quad(e, vc, light, dim(col), b, c, f, b, c, g, b, d, g, b, d, f);
        quad(e, vc, light, col, a, c, f, b, c, f, b, c, g, a, c, g);
        quad(e, vc, light, dim(col), a, d, f, b, d, f, b, d, g, a, d, g);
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
