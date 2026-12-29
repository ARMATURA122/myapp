package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Список треков и управление. */
public class MusicScreen extends TileScreen {
    private final Screen parent;
    private int page = 0;

    public MusicScreen(Screen parent) {
        super("Музыка");
        this.parent = parent;
        if (Music.TRACKS.isEmpty()) Music.scan();
    }

    private int perPage() {
        return Math.max(1, (height - 90) / 18);
    }

    @Override
    protected void init() {
        buttons.clear();
        String[] names = {"Играть/Пауза", "Дальше", "Тише", "Громче", "Обновить", "Назад"};
        Runnable[] runs = {Music::toggle, Music::next, () -> Music.addVolume(-1), () -> Music.addVolume(1),
                () -> {
                    Music.scan();
                    page = 0;
                    clearAndInit();
                }, this::close};
        int w = (width - 20) / names.length - 3;
        for (int i = 0; i < names.length; i++) {
            buttons.add(new Btn(names[i], 10 + i * (w + 3), height - 24, w, 18, runs[i]));
        }
        int rows = perPage();
        for (int i = 0; i < rows && page * rows + i < Music.TRACKS.size() && i < 24; i++) {
            final int n = page * rows + i;
            String name = Music.TRACKS.get(n).getFileName().toString();
            buttons.add(new Btn(Ui.fit(textRenderer, name.substring(0, name.length() - 4), width - 90),
                    20, 30 + i * 18, width - 40, 16, () -> Music.play(n)));
        }
        if (Music.TRACKS.size() > rows) {
            buttons.add(new Btn("Ещё >", width - 60, 6, 50, 16, () -> {
                page = (page + 1) % ((Music.TRACKS.size() + rows - 1) / rows);
                clearAndInit();
            }));
        }
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        backdrop(g, 0xF00A0B14, 0xF0181028);
        String now = Music.current >= 0 && Music.current < Music.TRACKS.size()
                ? Music.TRACKS.get(Music.current).getFileName().toString() : "ничего";
        g.drawTextWithShadow(textRenderer, Ui.t("Играет: " + now + "  | громкость " + Music.volume() + "/10  "
                + Music.status), 10, 10, 0xFFFFFFFF);
        if (Music.TRACKS.isEmpty()) {
            g.drawCenteredTextWithShadow(textRenderer, Ui.t("Положите файлы .ogg в папку:"), width / 2,
                    height / 2 - 20, 0xFFFFFFFF);
            g.drawCenteredTextWithShadow(textRenderer, Ui.t(Music.folder().toString()), width / 2,
                    height / 2 - 6, 0xFF9AD0FF);
        }
        drawButtons(g, mx, my);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
