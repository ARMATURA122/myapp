package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.text.Text;

/** Меню паузы в стиле Rust: крупный список слева. */
public class RustPauseScreen extends Screen {
    private static final String[] ITEMS = {"СЕССИЯ", "ОВЕРЛЕЙ", "ВИЗУАЛЫ", "НАСТРОЙКИ", "ДОСТИЖЕНИЯ",
            "СТАТИСТИКА", "ОТКРЫТЬ ДЛЯ СЕТИ", "ВЫЙТИ"};
    private final float[] slide = new float[ITEMS.length];
    private final long opened = System.currentTimeMillis();

    public RustPauseScreen() {
        super(Text.literal("Пауза"));
    }

    private int rowH() {
        return Math.max(14, Math.min(20, (height - 60) / ITEMS.length));
    }

    private int top() {
        return height - 12 - rowH() * ITEMS.length;
    }

    private int at(double mx, double my) {
        int i = (int) Math.floor((my - top()) / rowH());
        return mx >= 16 && mx < 180 && i >= 0 && i < ITEMS.length ? i : -1;
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        float open = Math.min(1f, (System.currentTimeMillis() - opened) / 200f);
        g.fill(0, 0, width, height, ((int) (0xB0 * open) << 24) | 0x2A2618);
        // заголовок
        g.fill(18, 14, 38, 34, 0xFFCD412B);
        g.getMatrices().push();
        g.getMatrices().translate(42f, 16f, 0f);
        g.getMatrices().scale(2f, 2f, 1f);
        g.drawText(textRenderer, Ui.t("MY SERVER"), 0, 0, 0xFFE0DCD4, false);
        g.getMatrices().pop();
        int over = at(mx, my);
        for (int i = 0; i < ITEMS.length; i++) {
            slide[i] += ((over == i ? 1f : 0f) - slide[i]) * 0.3f;
            int x = 20 + Math.round(slide[i] * 8 - (1 - open) * 40), y = top() + i * rowH();
            if (over == i) g.fill(14, y, 17, y + rowH() - 3, 0xFFCD412B);
            int col = over == i ? 0xFFFFFFFF : i == 0 ? 0xFFEDE8DD : 0xFF8F8A7E;
            g.drawText(textRenderer, Ui.t(ITEMS[i]), x, y + (rowH() - 8) / 2, col, true);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        switch (at(mx, my)) {
            case 0 -> close();
            case 1 -> client.setScreen(new OverlayScreen(this));
            case 2 -> client.setScreen(new ConfigScreen(this));
            case 3 -> client.setScreen(new OptionsScreen(this, client.options));
            case 4 -> client.setScreen(new AdvancementsScreen(client.player.networkHandler.getAdvancementHandler()));
            case 5 -> client.setScreen(new StatsScreen(this, client.player.getStatHandler()));
            case 6 -> {
                if (client.isIntegratedServerRunning() && client.getServer() != null && !client.getServer().isRemote()) {
                    client.setScreen(new OpenToLanScreen(this));
                }
            }
            case 7 -> quit();
            default -> {
            }
        }
        return true;
    }

    private void quit() {
        boolean single = client.isInSingleplayer();
        client.world.disconnect();
        if (single) {
            client.disconnect(new MessageScreen(Text.translatable("menu.savingLevel")));
            client.setScreen(new TitleScreen());
        } else {
            client.disconnect();
            client.setScreen(new MultiplayerScreen(new TitleScreen()));
        }
    }
}
