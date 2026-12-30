package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;

/** Фоторежим: позы, фильтры, поворот персонажа и снимок без интерфейса. */
public class PhotoScreen extends TileScreen {
    public static final String[] POSES = {"Обычная", "Охотник на демонов", "Мечник", "Сталкер", "Метро",
            "Победа", "Привал", "Руки скрестил"};
    private static final String[] FILTERS = {"Без фильтра", "Кино", "Зона", "Туннели", "Затмение", "Ч/б дымка"};
    /** Активная поза (0 — обычная). Читается миксином модели. */
    public static int pose = 0;

    private int filter = 0;
    private float turn = 0f;
    private boolean shoot = false, panel = true;
    private Perspective oldView;
    private boolean oldHidden;

    public PhotoScreen() {
        super("Фоторежим");
    }

    @Override
    protected void init() {
        if (oldView == null) {
            oldView = client.options.getPerspective();
            oldHidden = client.options.hudHidden;
            client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            client.options.hudHidden = true;
        }
        buttons.clear();
        if (!panel) return;
        String[] names = {"Поза: " + POSES[pose], "Фильтр: " + FILTERS[filter], "Повернуть <", "Повернуть >",
                "Камера", "СНИМОК", "Скрыть кнопки", "Выход"};
        Runnable[] runs = {
                () -> pose = (pose + 1) % POSES.length,
                () -> filter = (filter + 1) % FILTERS.length,
                () -> turn -= 30f,
                () -> turn += 30f,
                () -> client.options.setPerspective(client.options.getPerspective() == Perspective.THIRD_PERSON_FRONT
                        ? Perspective.THIRD_PERSON_BACK : Perspective.THIRD_PERSON_FRONT),
                () -> shoot = true,
                () -> panel = false,
                this::close};
        for (int i = 0; i < names.length; i++) {
            final Runnable run = runs[i];
            buttons.add(new Btn(names[i], 6, 24 + i * 19, 108, 16, () -> {
                run.run();
                if (client.currentScreen == this) clearAndInit();
            }));
        }
    }

    private void filterLayer(DrawContext g) {
        int[] tint = {0, 0, 0x2A50A030, 0x38A06010, 0x48800010, 0x50909090};
        if (tint[filter] != 0) g.fill(0, 0, width, height, tint[filter]);
        if (filter > 0) {
            // мягкая виньетка по краям
            for (int i = 0; i < 24; i++) {
                int a = (24 - i) * 6;
                g.fill(0, i * 2, width, i * 2 + 2, a << 24);
                g.fill(0, height - i * 2 - 2, width, height - i * 2, a << 24);
            }
        }
        if (filter == 1) {
            g.fill(0, 0, width, height / 9, 0xFF000000);
            g.fill(0, height - height / 9, width, height, 0xFF000000);
        }
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        if (client.player != null) {
            float yaw = client.player.getYaw() + turn;
            client.player.bodyYaw = client.player.prevBodyYaw = yaw;
            client.player.headYaw = client.player.prevHeadYaw = client.player.getYaw() + turn * 0.6f;
        }
        filterLayer(g);
        if (shoot) {
            // в этом кадре на экране только мир и фильтр
            shoot = false;
            g.draw();
            MinecraftClient mc = client;
            ScreenshotRecorder.saveScreenshot(mc.runDirectory, mc.getFramebuffer(),
                    text -> mc.execute(() -> mc.inGameHud.getChatHud().addMessage(text)));
            return;
        }
        if (panel) drawButtons(g, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!panel) {
            panel = true;
            clearAndInit();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void removed() {
        pose = 0;
        if (oldView != null) {
            client.options.setPerspective(oldView);
            client.options.hudHidden = oldHidden;
            oldView = null;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
