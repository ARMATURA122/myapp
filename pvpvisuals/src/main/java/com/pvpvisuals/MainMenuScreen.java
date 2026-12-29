package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;

/** Главное меню. */
public class MainMenuScreen extends TileScreen {
    public MainMenuScreen() {
        super("Меню");
    }

    @Override
    protected void init() {
        buttons.clear();
        int w = 150, x = width / 2 - w / 2, h = Math.max(14, Math.min(20, (height - 70) / 7)), y = 52;
        add("Одиночная игра", x, y, w, h, () -> client.setScreen(new SelectWorldScreen(this)));
        add("Сетевая игра", x, y += h + 3, w, h, () -> client.setScreen(new MultiplayerScreen(this)));
        add("Визуалы", x, y += h + 3, w, h, () -> client.setScreen(new ConfigScreen(this)));
        add("Настройки", x, y += h + 3, w, h, () -> client.setScreen(new OptionsScreen(this, client.options)));
        add("Обычное меню", x, y += h + 3, w, h, () -> {
            Menus.vanillaOnce = true;
            client.setScreen(new TitleScreen());
        });
        add("Выйти", x, y + h + 3, w, h, () -> client.scheduleStop());
        add("Цвет фона", width - 74, height - 20, 70, 16, () -> {
            PvpConfig c = PvpConfig.INSTANCE;
            c.themeHue = (c.themeHue + 1) % 8;
            PvpConfig.save();
        });
    }

    private void add(String s, int x, int y, int w, int h, Runnable r) {
        buttons.add(new Btn(s, x, y, w, h, r));
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        int[] tones = {0x2A1050, 0x50101C, 0x0E3A2A, 0x10285A, 0x503A10, 0x4A1040, 0x104A50, 0x202028};
        backdrop(g, 0xFF07080F, 0xFF000000 | tones[Math.floorMod(PvpConfig.INSTANCE.themeHue, 8)]);
        g.getMatrices().push();
        g.getMatrices().translate(width / 2f, 16f, 0f);
        g.getMatrices().scale(3f, 3f, 1f);
        g.drawCenteredTextWithShadow(textRenderer, Ui.t("MY SERVER"), 0, 0, 0xFFFFFFFF);
        g.getMatrices().pop();
        drawButtons(g, mx, my);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
