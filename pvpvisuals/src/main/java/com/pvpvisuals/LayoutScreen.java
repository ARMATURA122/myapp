package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Редактор макета: блоки HUD перетаскиваются мышью. */
public class LayoutScreen extends Screen {
    private final Screen parent;
    private Hud.Block drag = null;
    private float offX, offY;
    private int vw, vh;
    private float s = 1f;

    public LayoutScreen(Screen parent) {
        super(Text.literal("Макет HUD"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void calc() {
        s = PvpConfig.INSTANCE.hudScale / 100f;
        vw = (int) (width / s);
        vh = (int) (height / s);
    }

    private int[] rect(Hud.Block b) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || !PvpConfig.INSTANCE.enabled(b)) return null;
        return Hud.rect(b, mc, p, PvpConfig.INSTANCE, vw, vh, true);
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        calc();
        PvpConfig c = PvpConfig.INSTANCE;
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        g.fill(0, 0, width, height, 0x66000000);
        g.drawCenteredTextWithShadow(textRenderer, Ui.t("Редактор макета: тяни блоки мышью"), width / 2, 8, 0xFFFFFFFF);
        g.drawCenteredTextWithShadow(textRenderer, Ui.t("R — сбросить позиции, ESC — готово"), width / 2, 20, 0xFFAAAAAA);
        if (p == null) return;

        MatrixStack m = g.getMatrices();
        m.push();
        m.scale(s, s, 1f);
        boolean any = false;
        for (Hud.Block b : Hud.Block.values()) {
            int[] r = rect(b);
            if (r == null) continue;
            any = true;
            Hud.draw(b, g, mc, p, c, r[0], r[1], true);
            Hud.border(g, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, b == drag ? 0xFFFFD23F : Ui.argb(0xDD));
            g.drawText(textRenderer, Ui.t(b.title), r[0], r[1] - 10, b == drag ? 0xFFFFD23F : 0xFFCFE0FF, true);
        }
        m.pop();
        if (!any) {
            g.drawCenteredTextWithShadow(textRenderer, Ui.t("Все блоки выключены — включи их во вкладке HUD"), width / 2, height / 2, 0xFFFF8888);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            calc();
            float x = (float) (mx / s);
            float y = (float) (my / s);
            Hud.Block[] all = Hud.Block.values();
            for (int i = all.length - 1; i >= 0; i--) {
                int[] r = rect(all[i]);
                if (r != null && x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3]) {
                    drag = all[i];
                    offX = x - r[0];
                    offY = y - r[1];
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag != null) {
            int[] r = rect(drag);
            if (r != null) {
                float nx = (float) (mx / s) - offX;
                float ny = (float) (my / s) - offY;
                int fx = vw - r[2];
                int fy = vh - r[3];
                int px = fx <= 0 ? 0 : Math.round(nx * 100f / fx);
                int py = fy <= 0 ? 0 : Math.round(ny * 100f / fy);
                PvpConfig.INSTANCE.setPos(drag, px, py);
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag != null) {
            drag = null;
            PvpConfig.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_R) {
            PvpConfig.INSTANCE.resetPositions();
            PvpConfig.save();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void close() {
        PvpConfig.save();
        client.setScreen(parent);
    }
}
