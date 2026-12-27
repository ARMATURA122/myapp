package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Редактор тотема 16x16. */
public class TotemEditorScreen extends Screen {
    private static final int[] PAL = {0xFF000000, 0xFFFFFFFF, 0xFF888888, 0xFFE02020, 0xFFFF8020, 0xFFFFE066,
            0xFFE8B82A, 0xFF40D040, 0xFF1F9E5A, 0xFF30C8FF, 0xFF2050E0, 0xFF9B30FF, 0xFFFF70C0, 0xFF7A4A20,
            0xFFFFC8A0, 0};
    private static final String[] BUTTONS = {"Очистить", "Стандарт", "Готово"};
    private final Screen parent;
    private int color = 0xFFE02020;

    public TotemEditorScreen(Screen parent) {
        super(Text.literal("Totem"));
        this.parent = parent;
        PvpConfig.INSTANCE.totemPixels = Totem.pixels().clone();
    }

    private int cell() {
        return Math.max(4, (height - 30) / 16);
    }

    private int gx() {
        return width / 2 - cell() * 8 - 30;
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        renderBackground(g);
        int s = cell(), x0 = gx(), y0 = 20, side = x0 + s * 16 + 10;
        g.drawText(textRenderer, Ui.t("Нарисуй свой тотем"), x0, 7, 0xFFFFFFFF, true);
        int[] p = PvpConfig.INSTANCE.totemPixels;
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i % 16) * s, y = y0 + (i / 16) * s;
            g.fill(x, y, x + s, y + s, p[i] != 0 ? p[i] : ((i % 16 + i / 16) % 2 == 0 ? 0xFF303030 : 0xFF404040));
        }
        for (int i = 0; i < PAL.length; i++) {
            int x = side + (i % 4) * 18, y = y0 + (i / 4) * 18;
            g.fill(x, y, x + 16, y + 16, PAL[i] == 0 ? 0xFF303030 : PAL[i]);
            if (PAL[i] == 0) g.drawText(textRenderer, "X", x + 5, y + 4, 0xFFFF5555, false);
            if (PAL[i] == color) Hud.border(g, x - 1, y - 1, 18, 18, 0xFFFFFFFF);
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            int y = y0 + 80 + i * 20;
            g.fill(side, y, side + 70, y + 16, 0x90000000);
            g.drawText(textRenderer, Ui.t(BUTTONS[i]), side + 6, y + 4, 0xFFFFFFFF, true);
        }
    }

    private boolean paint(double mx, double my) {
        int s = cell(), x = (int) Math.floor((mx - gx()) / s), y = (int) Math.floor((my - 20) / s);
        if (x < 0 || y < 0 || x > 15 || y > 15) return false;
        PvpConfig.INSTANCE.totemPixels[y * 16 + x] = color;
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (paint(mx, my)) return true;
        int side = gx() + cell() * 16 + 10;
        for (int i = 0; i < PAL.length; i++) {
            int x = side + (i % 4) * 18, y = 20 + (i / 4) * 18;
            if (mx >= x && mx < x + 16 && my >= y && my < y + 16) color = PAL[i];
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            int y = 100 + i * 20;
            if (mx >= side && mx < side + 70 && my >= y && my < y + 16) {
                if (i == 0) PvpConfig.INSTANCE.totemPixels = new int[256];
                if (i == 1) PvpConfig.INSTANCE.totemPixels = Totem.defaults();
                if (i == 2) close();
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return paint(mx, my);
    }

    @Override
    public void close() {
        PvpConfig.save();
        client.setScreen(parent);
    }
}
