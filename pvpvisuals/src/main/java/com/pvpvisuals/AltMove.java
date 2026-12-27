package com.pvpvisuals;

import com.pvpvisuals.mixin.HandledScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** Alt + провести курсором по слотам: быстрый перенос предметов. */
public final class AltMove {
    private static Slot last;
    private static final List<long[]> RINGS = new ArrayList<>();

    private static void ping(HandledScreen<?> hs, Slot slot) {
        HandledScreenAccessor a = (HandledScreenAccessor) hs;
        RINGS.add(new long[]{a.pvp$x() + slot.x + 8, a.pvp$y() + slot.y + 8, System.currentTimeMillis()});
    }

    private static void circle(DrawContext g, int cx, int cy, int r, int color) {
        for (int i = 0; i < 48; i++) {
            double t = Math.PI * 2 * i / 48;
            int x = cx + (int) Math.round(Math.cos(t) * r), y = cy + (int) Math.round(Math.sin(t) * r);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static void drawRings(DrawContext g, int mx, int my) {
        long now = System.currentTimeMillis();
        RINGS.removeIf(r -> now - r[2] > 400);
        g.getMatrices().push();
        g.getMatrices().translate(0f, 0f, 400f);
        for (long[] r : RINGS) {
            float k = (now - r[2]) / 400f;
            int col = ((int) (255 * (1 - k)) << 24) | 0x50FF50;
            circle(g, (int) r[0], (int) r[1], 4 + (int) (10 * k), col);
            circle(g, (int) r[0], (int) r[1], 3 + (int) (10 * k), col);
        }
        if (Screen.hasAltDown()) {
            circle(g, mx, my, 7, 0xFF50FF50);
            circle(g, mx, my, 6, 0xA050FF50);
        }
        g.getMatrices().pop();
    }

    private AltMove() {
    }

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof HandledScreen<?> hs) || screen instanceof CreativeInventoryScreen) return;
            RINGS.clear();
            ScreenMouseEvents.beforeMouseClick(screen).register((s, mx, my, button) -> {
                Slot f = ((HandledScreenAccessor) hs).pvp$focusedSlot();
                if (f != null && f.hasStack() && Screen.hasShiftDown()) ping(hs, f);
            });
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                if (PvpConfig.INSTANCE.rustUi) drawRings(ctx, mx, my);
                if (!Screen.hasAltDown()) {
                    last = null;
                    return;
                }
                Slot slot = ((HandledScreenAccessor) hs).pvp$focusedSlot();
                if (slot == last) return;
                last = slot;
                if (slot == null || !slot.hasStack() || client.player == null || client.interactionManager == null
                        || !hs.getScreenHandler().getCursorStack().isEmpty()) return;
                ping(hs, slot);
                client.interactionManager.clickSlot(hs.getScreenHandler().syncId, slot.id, 0,
                        SlotActionType.QUICK_MOVE, client.player);
            });
        });
    }
}
