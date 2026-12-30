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

/** Оружие, топоры и маска из настоящих 3D-моделей (треугольные сетки). */
public final class KnifeMesh {
    private static final java.util.Map<String, float[][]> CACHE = new java.util.HashMap<>();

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

    private static float[][] mesh(String name) {
        return CACHE.computeIfAbsent(name, KnifeMesh::load);
    }

    /** Какую сетку рисовать для предмета (null — никакую). */
    private static String nameFor(Item item, Item[] swords, Item[] axes) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (item == Items.BOW) return c.akSkin == 8 ? "metro_ak" : null;
        if (item == Items.CROSSBOW) return c.awpSkin == 8 ? "tikhar" : null;
        for (Item a : axes) {
            if (a == item) return c.axeModel == 1 ? "tomahawk" : c.axeModel == 2 ? "rescue" : null;
        }
        String[] models = {"karambit", "butterfly", "m9", "rebellion", "yamato"};
        for (int i = 0; i < swords.length; i++) {
            int k = c.swordModel[i] - 6;
            if (swords[i] == item) return k >= 0 && k < models.length ? models[k] : null;
        }
        return null;
    }

    /** Рисует одну часть сетки с её текстурой. */
    public static void part(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider vcp,
                            String name, int t, int light, int overlay) {
        MatrixStack.Entry e = null;
        VertexConsumer vc = null;
        for (float[] f : mesh(name)) {
            if ((int) f[0] != t) continue;
            if (vc == null) {
                e = matrices.peek();
                vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(
                        new Identifier("pvpvisuals", "textures/knife/" + name + "_" + t + ".png")));
            }
            for (int i = 4; i < 24; i += 5) {
                vc.vertex(e.getPositionMatrix(), f[i], f[i + 1], f[i + 2]).color(255, 255, 255, 255)
                        .texture(f[i + 3], f[i + 4]).overlay(overlay).light(light)
                        .normal(e.getNormalMatrix(), f[1], f[2], f[3]).next();
            }
        }
    }

    public static void init() {
        Item[] swords = {Items.NETHERITE_SWORD, Items.DIAMOND_SWORD, Items.IRON_SWORD, Items.STONE_SWORD,
                Items.GOLDEN_SWORD, Items.WOODEN_SWORD};
        Item[] axes = {Items.NETHERITE_AXE, Items.DIAMOND_AXE, Items.IRON_AXE, Items.STONE_AXE,
                Items.GOLDEN_AXE, Items.WOODEN_AXE};
        List<Item> all = new ArrayList<>(List.of(swords));
        all.addAll(List.of(axes));
        all.add(Items.BOW);
        all.add(Items.CROSSBOW);
        for (Item item : all) {
            BuiltinItemRendererRegistry.INSTANCE.register(item, (stack, mode, matrices, vcp, light, overlay) -> {
                String name = nameFor(item, swords, axes);
                if (name == null) return;
                for (int t = 0; t < 5; t++) {
                    matrices.push();
                    if (name.equals("butterfly") && t > 0 && t < 3 && mode.isFirstPerson()) {
                        float[] c = PIVOT[t - 1];
                        float angle = t == 1 ? 165f * KnifeAnim.topClosed : -165f * KnifeAnim.bottomClosed;
                        matrices.translate(c[0], c[1], c[2]);
                        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(angle));
                        matrices.translate(-c[0], -c[1], -c[2]);
                    }
                    part(matrices, vcp, name, t, light, overlay);
                    matrices.pop();
                }
            });
        }
    }
}
