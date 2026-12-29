package com.pvpvisuals;

import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Ножи из настоящих 3D-моделей (треугольные сетки). Варианты меча 6, 7, 8. */
public final class KnifeMesh {
    private static final String[] NAMES = {"karambit", "butterfly", "m9"};
    private static final float[][][] MESH = new float[3][][];

    private static final float[][] PIVOT = {
            {0.7259f, 0.6051f, 0.5009f}, {0.6963f, 0.7422f, 0.4997f}};

    private KnifeMesh() {
    }

    private static float[][] load(String name) {
        List<float[]> out = new ArrayList<>();
        try (InputStream in = KnifeMesh.class.getResourceAsStream("/assets/pvpvisuals/meshes/" + name + ".txt")) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split(" ");
                if (p.length != 24) continue;
                float[] f = new float[24];
                for (int i = 0; i < 24; i++) f[i] = Float.parseFloat(p[i]);
                out.add(f);
            }
        } catch (Exception ignored) {
        }
        return out.toArray(new float[0][]);
    }

    public static void init() {
        for (int i = 0; i < 3; i++) MESH[i] = load(NAMES[i]);
        Item[] swords = {Items.NETHERITE_SWORD, Items.DIAMOND_SWORD, Items.IRON_SWORD, Items.STONE_SWORD,
                Items.GOLDEN_SWORD, Items.WOODEN_SWORD};
        for (int s = 0; s < swords.length; s++) {
            final int sword = s;
            BuiltinItemRendererRegistry.INSTANCE.register(swords[s], (stack, mode, matrices, vcp, light, overlay) -> {
                int k = PvpConfig.INSTANCE.swordModel[sword] - 6;
                if (k < 0 || k > 2) return;
                int parts = k == 1 ? 3 : 1;
                for (int t = 0; t < parts; t++) {
                    matrices.push();
                    if (k == 1 && t > 0 && mode.isFirstPerson()) {
                        float[] c = PIVOT[t - 1];
                        float angle = t == 1 ? 165f * KnifeAnim.topClosed : -165f * KnifeAnim.bottomClosed;
                        matrices.translate(c[0], c[1], c[2]);
                        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(angle));
                        matrices.translate(-c[0], -c[1], -c[2]);
                    }
                    MatrixStack.Entry e = matrices.peek();
                    VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(
                            new Identifier("pvpvisuals", "textures/knife/" + NAMES[k] + "_" + t + ".png")));
                    for (float[] f : MESH[k]) {
                        if ((int) f[0] != t) continue;
                        for (int i = 4; i < 24; i += 5) {
                            vc.vertex(e.getPositionMatrix(), f[i], f[i + 1], f[i + 2]).color(255, 255, 255, 255)
                                    .texture(f[i + 3], f[i + 4]).overlay(overlay).light(light)
                                    .normal(e.getNormalMatrix(), f[1], f[2], f[3]).next();
                        }
                    }
                    matrices.pop();
                }
            });
        }
    }
}
