package com.pvpvisuals;

import com.pvpvisuals.mixin.HandledScreenAccessor;
import com.pvpvisuals.mixin.SlotAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.screen.slot.Slot;

/** Инвентарь на весь экран в стиле Rust. */
public final class RustInventory {
    private static int[][] original;

    private RustInventory() {
    }

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen inv) || client.player == null
                    || client.interactionManager == null || client.interactionManager.hasCreativeInventory()) return;
            var slots = inv.getScreenHandler().slots;
            if (slots.size() < 46) return;
            if (original == null) {
                original = new int[46][];
                for (int i = 0; i < 46; i++) original[i] = new int[]{slots.get(i).x, slots.get(i).y};
            }
            if (!PvpConfig.INSTANCE.rustUi) {
                for (int i = 0; i < 46; i++) move(slots.get(i), original[i][0], original[i][1]);
                return;
            }
            if (inv.getRecipeBookWidget().isOpen()) inv.getRecipeBookWidget().toggleOpen();
            Screens.getButtons(screen).clear();
            HandledScreenAccessor a = (HandledScreenAccessor) inv;
            a.pvp$setLeft(0);
            a.pvp$setTop(0);
            a.pvp$setWidth(w);
            a.pvp$setHeight(h);
            int gx = w / 2 - 85, hot = h - 24, main = hot - 62;
            for (int i = 0; i < 27; i++) move(slots.get(9 + i), gx + (i % 9) * 19, main + (i / 9) * 19);
            for (int i = 0; i < 9; i++) move(slots.get(36 + i), gx + i * 19, hot);
            for (int i = 0; i < 4; i++) move(slots.get(5 + i), 10 + i * 19, hot);
            move(slots.get(45), 10 + 4 * 19, hot);
            int cx = w / 2 + 96, cy = hot - 86;
            for (int i = 0; i < 4; i++) move(slots.get(1 + i), cx + (i % 2) * 19, cy + (i / 2) * 19);
            move(slots.get(0), cx + 46, cy + 9);
        });
    }

    private static void move(Slot s, int x, int y) {
        ((SlotAccessor) s).pvp$setX(x);
        ((SlotAccessor) s).pvp$setY(y);
    }

    public static void draw(DrawContext g, int mx, int my) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = g.getScaledWindowWidth(), h = g.getScaledWindowHeight();
        int gx = w / 2 - 85, hot = h - 24, main = hot - 62;
        g.fill(0, 0, w, h, 0xE61E201A);
        g.fill(w / 2 - 40, 4, w / 2 + 40, 20, 0xFF4A4A42);
        g.drawCenteredTextWithShadow(mc.textRenderer, Ui.t("КРАФТ"), w / 2, 8, 0xFFDDDDD5);
        g.drawText(mc.textRenderer, Ui.t("ИНВЕНТАРЬ"), gx, main - 12, 0xFFFFFFFF, true);
        g.drawText(mc.textRenderer, Ui.t("БЫСТРЫЙ КРАФТ"), w / 2 + 95, hot - 98, 0xFFFFFFFF, true);
        g.drawText(mc.textRenderer, Ui.t("->"), w / 2 + 132, hot - 73, 0xFFAAAAAA, false);
        if (mc.player != null) {
            InventoryScreen.drawEntity(g, 56, h - 36, Math.max(30, Math.min(80, (h - 60) / 2)),
                    56 - mx, h / 2f - my, mc.player);
            bars(g, w - 100, h - 46);
        }
    }

    /** Три полоски: здоровье, броня, еда. */
    public static void bars(DrawContext g, int x, int y) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        float[] val = {mc.player.getHealth(), mc.player.getArmor(), mc.player.getHungerManager().getFoodLevel()};
        float[] max = {mc.player.getMaxHealth(), 20f, 20f};
        int[] col = {0xFF8BC34A, 0xFF3D9BE9, 0xFFE0872E};
        String[] icon = {"+", "Б", "Е"};
        for (int i = 0; i < 3; i++) {
            int yy = y + i * 14;
            g.fill(x, yy, x + 92, yy + 12, 0xB0303028);
            g.fill(x + 12, yy + 1, x + 12 + Math.round(79 * Math.min(1f, val[i] / max[i])), yy + 11, col[i]);
            g.drawText(mc.textRenderer, Ui.t(icon[i]), x + 3, yy + 2, 0xFFFFFFFF, false);
            g.drawText(mc.textRenderer, Ui.t(String.valueOf((int) Math.ceil(val[i]))), x + 15, yy + 2, 0xFFFFFFFF, true);
        }
    }
}
