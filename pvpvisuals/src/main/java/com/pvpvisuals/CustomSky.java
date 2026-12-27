package com.pvpvisuals;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.World;
import org.joml.Matrix4f;

/** Своё небо: сфера с панорамой вместо ванильного неба (только Верхний мир). */
public final class CustomSky {
    public static final Identifier[] TEX = new Identifier[10];

    static {
        for (int i = 1; i < TEX.length; i++) TEX[i] = new Identifier("pvpvisuals", "textures/sky/sky" + i + ".png");
    }

    private CustomSky() {
    }

    /** true — небо нарисовано нами, ванильное пропускаем. */
    public static boolean render(MatrixStack matrices, float tickDelta, Camera camera, boolean thickFog, Runnable fogCallback) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (c.skyPreset <= 0 || c.skyPreset >= TEX.length || thickFog) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return false;
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) return false;

        fogCallback.run();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.setShaderTexture(0, TEX[c.skyPreset]);

        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((mc.world.getTimeOfDay() % 24000L) / 24000f * 20f));
        Matrix4f mat = matrices.peek().getPositionMatrix();
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        int latN = 20, lonN = 40;
        float r = 100f;
        for (int i = 0; i < latN; i++) {
            double la0 = Math.PI / 2 - Math.PI * i / latN;
            double la1 = Math.PI / 2 - Math.PI * (i + 1) / latN;
            float v0 = i / (float) latN, v1 = (i + 1) / (float) latN;
            for (int j = 0; j < lonN; j++) {
                double lo0 = 2 * Math.PI * j / lonN;
                double lo1 = 2 * Math.PI * (j + 1) / lonN;
                float u0 = j / (float) lonN, u1 = (j + 1) / (float) lonN;
                vert(buf, mat, r, la0, lo0, u0, v0);
                vert(buf, mat, r, la1, lo0, u0, v1);
                vert(buf, mat, r, la1, lo1, u1, v1);
                vert(buf, mat, r, la0, lo1, u1, v0);
            }
        }
        BufferRenderer.drawWithGlobalProgram(buf.end());
        matrices.pop();

        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.depthMask(true);
        return true;
    }

    private static void vert(BufferBuilder b, Matrix4f m, float r, double la, double lo, float u, float v) {
        b.vertex(m, (float) (r * Math.cos(la) * Math.sin(lo)), (float) (r * Math.sin(la)),
                (float) (r * Math.cos(la) * Math.cos(lo))).texture(u, v).color(255, 255, 255, 255).next();
    }
}
