package com.pvpvisuals;

import com.pvpvisuals.mixin.HandledScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** Alt + провести курсором по слотам: быстрый перенос предметов. */
public final class AltMove {
    private static Slot last;

    private AltMove() {
    }

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof HandledScreen<?> hs) || screen instanceof CreativeInventoryScreen) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                if (!Screen.hasAltDown()) {
                    last = null;
                    return;
                }
                Slot slot = ((HandledScreenAccessor) hs).pvp$focusedSlot();
                if (slot == last) return;
                last = slot;
                if (slot == null || !slot.hasStack() || client.player == null || client.interactionManager == null
                        || !hs.getScreenHandler().getCursorStack().isEmpty()) return;
                client.interactionManager.clickSlot(hs.getScreenHandler().syncId, slot.id, 0,
                        SlotActionType.QUICK_MOVE, client.player);
            });
        });
    }
}
