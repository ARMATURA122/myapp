package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class ConfigScreen extends Screen {
    private static final String[] PAGES = {"HUD", "Позиции", "Эффекты", "Берсерк", "Статистика"};
    private static int page = 0;
    private final Screen parent;
    private int col = 0;
    private int row = 0;

    public ConfigScreen(Screen parent) {
        super(Text.literal("PvP Visuals"));
        this.parent = parent;
    }

    private int nextX() {
        return width / 2 - 155 + col * 160;
    }

    private int nextY() {
        return 54 + row * 24;
    }

    private void advance() {
        col++;
        if (col == 2) {
            col = 0;
            row++;
        }
    }

    private Text onOff(String label, boolean v) {
        return Text.literal(label + ": " + (v ? "§aВКЛ" : "§cВЫКЛ"));
    }

    private void toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        ButtonWidget b = ButtonWidget.builder(onOff(label, get.getAsBoolean()), btn -> {
            set.accept(!get.getAsBoolean());
            btn.setMessage(onOff(label, get.getAsBoolean()));
            PvpConfig.save();
        }).dimensions(nextX(), nextY(), 150, 20).build();
        addDrawableChild(b);
        advance();
    }

    private void cycle(String label, String[] names, IntSupplier get, IntConsumer set) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(label + ": " + names[get.getAsInt()]), btn -> {
            set.accept((get.getAsInt() + 1) % names.length);
            btn.setMessage(Text.literal(label + ": " + names[get.getAsInt()]));
            PvpConfig.save();
        }).dimensions(nextX(), nextY(), 150, 20).build();
        addDrawableChild(b);
        advance();
    }

    private void slider(String label, int min, int max, IntSupplier get, IntConsumer set) {
        addDrawableChild(new IntSlider(nextX(), nextY(), 150, 20, label, min, max, get.getAsInt(), set));
        advance();
    }

    @Override
    protected void init() {
        col = 0;
        row = 0;
        PvpConfig c = PvpConfig.INSTANCE;

        int tw = 74;
        int x0 = width / 2 - (PAGES.length * (tw + 2)) / 2;
        for (int i = 0; i < PAGES.length; i++) {
            final int idx = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(PAGES[i]), btn -> {
                page = idx;
                clearAndInit();
            }).dimensions(x0 + i * (tw + 2), 24, tw, 20).build();
            b.active = page != i;
            addDrawableChild(b);
        }

        switch (page) {
            case 0 -> {
                toggle("HP цели", () -> c.targetHud, v -> c.targetHud = v);
                toggle("Броня", () -> c.armorHud, v -> c.armorHud = v);
                toggle("Статистика", () -> c.statsHud, v -> c.statsHud = v);
                toggle("Числа урона", () -> c.damageNumbers, v -> c.damageNumbers = v);
                toggle("Руки в броне", () -> c.armorShowHands, v -> c.armorShowHands = v);
                slider("Масштаб %", 50, 200, () -> c.hudScale, v -> c.hudScale = v);
            }
            case 1 -> {
                slider("Цель X %", 0, 100, () -> c.targetX, v -> c.targetX = v);
                slider("Цель Y %", 0, 100, () -> c.targetY, v -> c.targetY = v);
                slider("Броня X %", 0, 100, () -> c.armorX, v -> c.armorX = v);
                slider("Броня Y %", 0, 100, () -> c.armorY, v -> c.armorY = v);
                slider("Статистика X %", 0, 100, () -> c.statsX, v -> c.statsX = v);
                slider("Статистика Y %", 0, 100, () -> c.statsY, v -> c.statsY = v);
            }
            case 2 -> {
                toggle("Частицы удара", () -> c.hitParticles, v -> c.hitParticles = v);
                cycle("Стиль", PvpConfig.HIT_STYLES, () -> c.hitStyle, v -> c.hitStyle = v);
                slider("Кол-во частиц", 1, 40, () -> c.hitCount, v -> c.hitCount = v);
                toggle("Эффект убийства", () -> c.killEffect, v -> c.killEffect = v);
                toggle("Вспышка при уроне", () -> c.hurtFlash, v -> c.hurtFlash = v);
                toggle("Виньетка мало HP", () -> c.lowHpVignette, v -> c.lowHpVignette = v);
                slider("Порог HP", 1, 20, () -> c.lowHpThreshold, v -> c.lowHpThreshold = v);
            }
            case 3 -> {
                toggle("Аура берсерка", () -> c.aura, v -> c.aura = v);
                cycle("Режим", PvpConfig.AURA_MODES, () -> c.auraMode, v -> c.auraMode = v);
                cycle("Стиль ауры", PvpConfig.AURA_STYLES, () -> c.auraStyle, v -> c.auraStyle = v);
                cycle("Цвет (пыль)", PvpConfig.COLORS, () -> c.auraColor, v -> c.auraColor = v);
                slider("Плотность", 1, 8, () -> c.auraDensity, v -> c.auraDensity = v);
                slider("Порог HP", 1, 20, () -> c.lowHpThreshold, v -> c.lowHpThreshold = v);
            }
            default -> {
                toggle("CPS", () -> c.showCps, v -> c.showCps = v);
                toggle("Комбо", () -> c.showCombo, v -> c.showCombo = v);
                toggle("Дистанция удара", () -> c.showReach, v -> c.showReach = v);
                toggle("FPS", () -> c.showFps, v -> c.showFps = v);
                toggle("Пинг", () -> c.showPing, v -> c.showPing = v);
            }
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> close())
                .dimensions(width / 2 - 60, height - 28, 120, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx);
        ctx.drawCenteredTextWithShadow(textRenderer, "PvP Visuals — настройки", width / 2, 8, 0xFFFFFF);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        PvpConfig.save();
        client.setScreen(parent);
    }

    private static class IntSlider extends SliderWidget {
        private final String label;
        private final int min;
        private final int max;
        private final IntConsumer set;

        IntSlider(int x, int y, int w, int h, String label, int min, int max, int value, IntConsumer set) {
            super(x, y, w, h, Text.empty(), (double) (value - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.set = set;
            updateMessage();
        }

        private int current() {
            return min + (int) Math.round(this.value * (max - min));
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(label + ": " + current()));
        }

        @Override
        protected void applyValue() {
            set.accept(current());
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            PvpConfig.save();
        }
    }
}
