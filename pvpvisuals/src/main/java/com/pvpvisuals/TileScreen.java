package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Общая основа: фон с частицами и кнопки с плавной подсветкой. */
public abstract class TileScreen extends Screen {
    protected record Btn(String label, int x, int y, int w, int h, Runnable run) {
    }

    protected final List<Btn> buttons = new ArrayList<>();
    private final float[] glow = new float[64];

    protected TileScreen(String title) {
        super(Text.literal(title));
    }

    protected void backdrop(DrawContext g, int top, int bottom) {
        g.fillGradient(0, 0, width, height, top, bottom);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 45; i++) {
            int x = (int) ((i * 131 + now / (40 + i % 9 * 8)) % (width + 8));
            int y = (int) (height - (i * 71 + now / (25 + i % 6 * 9)) % (height + 8));
            g.fill(x, y, x + 1 + i % 2, y + 1 + i % 2, Ui.argb(0x80));
        }
    }

    protected void drawButtons(DrawContext g, int mx, int my) {
        for (int i = 0; i < buttons.size() && i < glow.length; i++) {
            Btn b = buttons.get(i);
            boolean over = mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h;
            glow[i] += ((over ? 1f : 0f) - glow[i]) * 0.25f;
            int lift = Math.round(glow[i] * 2);
            g.fill(b.x - lift, b.y, b.x + b.w + lift, b.y + b.h, ((0xA0 + Math.round(glow[i] * 0x50)) << 24) | 0x141828);
            g.fill(b.x - lift, b.y, b.x - lift + 2, b.y + b.h, Ui.argb(0xFF));
            g.drawCenteredTextWithShadow(textRenderer, Ui.t(b.label), b.x + b.w / 2, b.y + (b.h - 8) / 2,
                    over ? 0xFFFFFFFF : 0xFFC8CCDA);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Btn b : new ArrayList<>(buttons)) {
            if (mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h) {
                b.run.run();
                return true;
            }
        }
        return false;
    }
}
