package com.pvpvisuals;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Живые облака: плывут, дышат и меняют прозрачность. */
public final class LiveClouds {
    private static final Identifier TEX = new Identifier("pvpvisuals", "textures/fx/cloud.png");

    private LiveClouds() {
    }

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(LiveClouds::render);
    }

    private static void render(WorldRenderContext ctx) {
        if (!PvpConfig.INSTANCE.liveClouds || ctx.consumers() == null) return;
        Vec3d cam = ctx.camera().getPos();
        double time = (ctx.world().getTime() + ctx.tickDelta()) * 0.04;
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(TEX));
        MatrixStack m = ctx.matrixStack();
        MatrixStack.Entry e = m.peek();
        double span = 192, cell = 48;
        for (int gx = 0; gx < 4; gx++) {
            for (int gz = 0; gz < 4; gz++) {
                int seed = gx * 7 + gz * 13;
                double wx = gx * cell + time + (seed % 5) * 6, wz = gz * cell + (seed % 7) * 5;
                double x = Math.floorMod((long) ((wx - cam.x) * 100), (long) (span * 100)) / 100.0 - span / 2;
                double z = Math.floorMod((long) ((wz - cam.z) * 100), (long) (span * 100)) / 100.0 - span / 2;
                double edge = 1 - Math.max(Math.abs(x), Math.abs(z)) / (span / 2);
                float y = (float) (28 + (seed % 4) * 3 + Math.sin(time * 0.3 + seed) * 1.2);
                float sx = 16 + seed % 9 + (float) Math.sin(time * 0.5 + seed) * 1.5f, sz = sx * 0.55f;
                int alpha = (int) (Math.max(0, Math.min(1, edge * 2)) * 190);
                if (alpha < 8) continue;
                // два слоя дают объём
                for (int layer = 0; layer < 2; layer++) {
                    float yy = y + layer * 1.6f, k = 1f - layer * 0.25f;
                    float x0 = (float) x - sx * k, x1 = (float) x + sx * k, z0 = (float) z - sz * k, z1 = (float) z + sz * k;
                    put(e, vc, x0, yy, z0, 0, 0, alpha);
                    put(e, vc, x0, yy, z1, 0, 1, alpha);
                    put(e, vc, x1, yy, z1, 1, 1, alpha);
                    put(e, vc, x1, yy, z0, 1, 0, alpha);
                }
            }
        }
    }

    private static void put(MatrixStack.Entry e, VertexConsumer vc, float x, float y, float z, float u, float v, int a) {
        Fx.vtxc(vc, e.getPositionMatrix(), e.getNormalMatrix(), x, y, z, u, v, 0xFFFFFF, a, Fx.FULL, 0f, 1f, 0f);
    }
}
