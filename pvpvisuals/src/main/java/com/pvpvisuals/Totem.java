package com.pvpvisuals;

import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Свой тотем: картинка 16x16 из настроек, в мире рисуется объёмными пикселями. */
public final class Totem {
    private static final String[] DEF = {
            "................", ".....yyyyyy.....", ".....yooooy.....", ".....ygooGy.....",
            ".....yooooy.....", ".....yyooyy.....", "..yyyyyyyyyyyy..", ".yooooyyyyooooy.",
            "..yyy.yooy.yyy..", "......yooy......", ".....yyooyy.....", ".....yooooy.....",
            ".....yooooy.....", "......yyyy......", "................", "................"};

    private Totem() {
    }

    public static int[] defaults() {
        int[] p = new int[256];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                char ch = DEF[y].charAt(x);
                p[y * 16 + x] = ch == 'y' ? 0xFFE8B82A : ch == 'o' ? 0xFFFFE066 : ch == '.' ? 0 : 0xFF1F9E5A;
            }
        }
        return p;
    }

    public static int[] pixels() {
        int[] p = PvpConfig.INSTANCE.totemPixels;
        if (p != null && p.length == 256) {
            for (int v : p) if (v != 0) return p;
        }
        return defaults();
    }

    public static void init() {
        Identifier white = new Identifier("pvpvisuals", "textures/white.png");
        BuiltinItemRendererRegistry.INSTANCE.register(Items.TOTEM_OF_UNDYING, (stack, mode, matrices, vcp, light, overlay) -> {
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(white));
            MatrixStack.Entry e = matrices.peek();
            int[] p = pixels();
            float s = 1f / 16f, z0 = 0.5f - s / 2, z1 = 0.5f + s / 2;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int c = p[y * 16 + x];
                    if (c == 0) continue;
                    float x0 = x * s, x1 = x0 + s, y1 = 1f - y * s, y0 = y1 - s;
                    quad(e, vc, c, 1f, light, overlay, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
                    quad(e, vc, c, 1f, light, overlay, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
                    quad(e, vc, c, 0.65f, light, overlay, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
                    quad(e, vc, c, 0.65f, light, overlay, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
                    quad(e, vc, c, 0.85f, light, overlay, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
                    quad(e, vc, c, 0.5f, light, overlay, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
                }
            }
        });
    }

    private static void quad(MatrixStack.Entry e, VertexConsumer vc, int c, float shade, int light, int overlay,
                             float nx, float ny, float nz, float... v) {
        Matrix4f m = e.getPositionMatrix();
        Matrix3f n = e.getNormalMatrix();
        int r = (int) (((c >> 16) & 255) * shade), g = (int) (((c >> 8) & 255) * shade), b = (int) ((c & 255) * shade);
        for (int i = 0; i < 12; i += 3) {
            vc.vertex(m, v[i], v[i + 1], v[i + 2]).color(r, g, b, 255).texture(0.5f, 0.5f)
                    .overlay(overlay).light(light).normal(n, nx, ny, nz).next();
        }
    }
}
