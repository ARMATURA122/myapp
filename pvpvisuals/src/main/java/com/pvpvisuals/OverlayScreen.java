package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

import java.time.LocalTime;

/** Оверлей в духе Steam: время сеанса, часы, FPS и быстрые кнопки. */
public class OverlayScreen extends TileScreen {
    private final Screen parent;

    public OverlayScreen(Screen parent) {
        super("Оверлей");
        this.parent = parent;
    }

    @Override
    protected void init() {
        buttons.clear();
        String[] names = {"Гардероб", "Визуалы", "Поиск Google", "YouTube", "Вики Minecraft",
                PvpConfig.INSTANCE.homeSet ? "Убрать метку базы" : "Отметить базу", "Музыка", "Фоторежим", "Закрыть"};
        Runnable[] runs = {
                () -> client.setScreen(new WardrobeScreen(this)),
                () -> client.setScreen(new ConfigScreen(this)),
                () -> Util.getOperatingSystem().open("https://google.com"),
                () -> Util.getOperatingSystem().open("https://youtube.com"),
                () -> Util.getOperatingSystem().open("https://ru.minecraft.wiki"),
                () -> {
                    PvpConfig c = PvpConfig.INSTANCE;
                    if (c.homeSet) {
                        c.homeSet = false;
                    } else if (client.player != null) {
                        c.homeSet = true;
                        c.homeX = client.player.getBlockX();
                        c.homeZ = client.player.getBlockZ();
                    }
                    PvpConfig.save();
                    clearAndInit();
                },
                () -> client.setScreen(new MusicScreen(this)),
                () -> client.setScreen(new PhotoScreen()),
                this::close};
        int w = Math.min(120, width / 3 - 8);
        for (int i = 0; i < names.length; i++) {
            buttons.add(new Btn(names[i], width / 2 - (w * 3 + 12) / 2 + (i % 3) * (w + 6),
                    height - 102 + (i / 3) * 24, w, 20, runs[i]));
        }
    }

    private void card(DrawContext g, int x, int y, String name, String value) {
        g.fill(x, y, x + 110, y + 34, 0xD0141828);
        g.fill(x, y, x + 110, y + 2, Ui.argb(0xFF));
        g.drawText(textRenderer, Ui.t(name), x + 6, y + 8, 0xFF9AA3B8, false);
        g.drawText(textRenderer, Ui.t(value), x + 6, y + 21, 0xFFFFFFFF, true);
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        backdrop(g, 0xB0050610, 0xD0100820);
        long sec = (System.currentTimeMillis() - Menus.SESSION) / 1000;
        LocalTime now = LocalTime.now();
        int ping = 0;
        if (client.player != null) {
            var entry = client.player.networkHandler.getPlayerListEntry(client.player.getUuid());
            if (entry != null) ping = entry.getLatency();
        }
        int x = width / 2 - 171;
        card(g, x, 20, "Сеанс идёт", String.format("%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60));
        card(g, x + 116, 20, "Время", String.format("%02d:%02d", now.getHour(), now.getMinute()));
        card(g, x + 232, 20, "FPS / пинг", client.getCurrentFps() + " / " + ping + " мс");
        if (client.player != null) {
            card(g, x, 60, "Координаты", (int) client.player.getX() + " " + (int) client.player.getY() + " "
                    + (int) client.player.getZ());
        }
        long used = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
        card(g, x + 116, 60, "Память игры", used + " МБ");
        drawButtons(g, mx, my);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
