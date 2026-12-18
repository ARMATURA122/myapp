package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Плавающее окно настроек в стиле Windows с анимированным фоном-гифкой. */
public class ConfigScreen extends Screen {
    private static final int W = 330, H = 152, TITLE = 16, BODY = H - TITLE;
    private static final int FRAMES = 25, BG_W = 440, BG_H = 181;
    private static final Identifier[] BG = new Identifier[FRAMES];

    static {
        for (int i = 0; i < FRAMES; i++) BG[i] = new Identifier("pvpvisuals", "textures/gui/bg/f" + i + ".png");
    }

    private static final String[] PAGES = {"HUD", "Эффекты", "Берсерк", "Статистика"};
    private static int page = 0;
    private static boolean collapsed = false;

    private final Screen parent;
    private int wx, wy;
    private boolean dragging = false;
    private int dragDX, dragDY;
    private int col = 0, row = 0;

    private record Placed(ClickableWidget w, int rx, int ry) {
    }

    private final List<Placed> placed = new ArrayList<>();

    public ConfigScreen(Screen parent) {
        super(Text.literal("PvP Visuals"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- виджеты ----------
    private <T extends ClickableWidget> T place(T w, int rx, int ry) {
        placed.add(new Placed(w, rx, ry));
        addDrawableChild(w);
        return w;
    }

    private int nextRX() {
        return 8 + col * 160;
    }

    private int nextRY() {
        return TITLE + 32 + row * 24;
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
        }).dimensions(0, 0, 154, 20).build();
        place(b, nextRX(), nextRY());
        advance();
    }

    private void cycle(String label, String[] names, IntSupplier get, IntConsumer set) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(label + ": " + names[get.getAsInt()]), btn -> {
            set.accept((get.getAsInt() + 1) % names.length);
            btn.setMessage(Text.literal(label + ": " + names[get.getAsInt()]));
            PvpConfig.save();
        }).dimensions(0, 0, 154, 20).build();
        place(b, nextRX(), nextRY());
        advance();
    }

    private void slider(String label, int min, int max, IntSupplier get, IntConsumer set) {
        place(new IntSlider(0, 0, 154, 20, label, min, max, get.getAsInt(), set), nextRX(), nextRY());
        advance();
    }

    private void action(String label, Runnable r) {
        place(ButtonWidget.builder(Text.literal(label), b -> r.run()).dimensions(0, 0, 154, 20).build(), nextRX(), nextRY());
        advance();
    }

    @Override
    protected void init() {
        placed.clear();
        col = 0;
        row = 0;
        PvpConfig c = PvpConfig.INSTANCE;
        if (c.windowX < 0 || c.windowY < 0) {
            c.windowX = (width - W) / 2;
            c.windowY = (height - H) / 2;
        }
        wx = c.windowX;
        wy = c.windowY;
        clampWindow();

        for (int i = 0; i < PAGES.length; i++) {
            final int idx = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(PAGES[i]), btn -> {
                page = idx;
                clearAndInit();
            }).dimensions(0, 0, 76, 20).build();
            b.active = page != i;
            place(b, 7 + i * 80, TITLE + 6);
        }

        switch (page) {
            case 0 -> {
                toggle("HP цели", () -> c.targetHud, v -> c.targetHud = v);
                toggle("Броня", () -> c.armorHud, v -> c.armorHud = v);
                toggle("Статистика", () -> c.statsHud, v -> c.statsHud = v);
                toggle("Инфо (броня/HP)", () -> c.infoHud, v -> c.infoHud = v);
                toggle("Числа урона", () -> c.damageNumbers, v -> c.damageNumbers = v);
                toggle("Руки в броне", () -> c.armorShowHands, v -> c.armorShowHands = v);
                slider("Масштаб %", 50, 200, () -> c.hudScale, v -> c.hudScale = v);
                action("Редактор макета", () -> client.setScreen(new LayoutScreen(this)));
            }
            case 1 -> {
                toggle("Частицы удара", () -> c.hitParticles, v -> c.hitParticles = v);
                cycle("Стиль", PvpConfig.HIT_STYLES, () -> c.hitStyle, v -> c.hitStyle = v);
                slider("Кол-во частиц", 1, 40, () -> c.hitCount, v -> c.hitCount = v);
                toggle("Эффект убийства", () -> c.killEffect, v -> c.killEffect = v);
                toggle("Меч Гатса", () -> c.killSword, v -> c.killSword = v);
                toggle("Вспышка при уроне", () -> c.hurtFlash, v -> c.hurtFlash = v);
                toggle("Виньетка мало HP", () -> c.lowHpVignette, v -> c.lowHpVignette = v);
                slider("Порог HP", 1, 20, () -> c.lowHpThreshold, v -> c.lowHpThreshold = v);
            }
            case 2 -> {
                toggle("Метка на спине", () -> c.brandBack, v -> c.brandBack = v);
                cycle("Метка у", PvpConfig.BRAND_WHO, () -> c.brandWho, v -> c.brandWho = v);
                slider("Пульс", 1, 10, () -> c.brandPulse, v -> c.brandPulse = v);
                toggle("Аура берсерка", () -> c.aura, v -> c.aura = v);
                cycle("Режим", PvpConfig.AURA_MODES, () -> c.auraMode, v -> c.auraMode = v);
                cycle("Стиль ауры", PvpConfig.AURA_STYLES, () -> c.auraStyle, v -> c.auraStyle = v);
                cycle("Цвет (пыль)", PvpConfig.COLORS, () -> c.auraColor, v -> c.auraColor = v);
                slider("Плотность", 1, 8, () -> c.auraDensity, v -> c.auraDensity = v);
            }
            default -> {
                toggle("CPS", () -> c.showCps, v -> c.showCps = v);
                toggle("Комбо", () -> c.showCombo, v -> c.showCombo = v);
                toggle("Дистанция удара", () -> c.showReach, v -> c.showReach = v);
                toggle("FPS", () -> c.showFps, v -> c.showFps = v);
                toggle("Пинг", () -> c.showPing, v -> c.showPing = v);
            }
        }
        reposition();
    }

    private void clampWindow() {
        wx = Math.max(0, Math.min(width - W, wx));
        wy = Math.max(0, Math.min(height - (collapsed ? TITLE : H), wy));
    }

    private void reposition() {
        for (Placed p : placed) {
            p.w().setX(wx + p.rx());
            p.w().setY(wy + p.ry());
            p.w().visible = !collapsed;
        }
    }

    // ---------- отрисовка ----------
    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        int h = collapsed ? TITLE : H;
        g.fill(wx + 4, wy + 4, wx + W + 4, wy + h + 4, 0x55000000);

        if (!collapsed) {
            int f = (int) ((System.currentTimeMillis() / 60) % FRAMES);
            g.drawTexture(BG[f], wx, wy + TITLE, W, BODY, 0f, 0f, BG_W, BG_H, BG_W, BG_H);
            g.fill(wx, wy + TITLE, wx + W, wy + H, 0x38000000);
        }

        // заголовок
        g.fillGradient(wx, wy, wx + W, wy + TITLE, 0xFF2D2D36, 0xFF1A1A20);
        g.drawTexture(Fx.BRAND, wx + 5, wy + 2, 6, 12, 0f, 0f, 64, 128, 64, 128);
        g.drawText(textRenderer, "PvP Visuals", wx + 16, wy + 4, 0xFFFFFFFF, true);

        int bx = wx + W - 23;
        boolean hClose = in(mx, my, bx, wy, 23, TITLE);
        boolean hMin = in(mx, my, bx - 23, wy, 23, TITLE);
        if (hClose) g.fill(bx, wy, bx + 23, wy + TITLE, 0xFFE81123);
        if (hMin) g.fill(bx - 23, wy, bx, wy + TITLE, 0x55FFFFFF);
        int cx = bx + 11, cy = wy + 8;
        for (int i = 0; i < 7; i++) {
            g.fill(cx - 3 + i, cy - 3 + i, cx - 2 + i, cy - 2 + i, 0xFFFFFFFF);
            g.fill(cx + 3 - i, cy - 3 + i, cx + 4 - i, cy - 2 + i, 0xFFFFFFFF);
        }
        int mxc = bx - 12;
        if (collapsed) {
            Hud.border(g, mxc - 4, cy - 4, 9, 8, 0xFFFFFFFF);
        } else {
            g.fill(mxc - 4, cy + 2, mxc + 4, cy + 3, 0xFFFFFFFF);
        }

        if (!collapsed) {
            g.drawText(textRenderer, "Тяни окно за заголовок", wx + 8, wy + H - 11, 0xFF8A93A0, true);
        }

        super.render(g, mx, my, delta);
        Hud.border(g, wx, wy, W, h, 0xFF8A8F99);
    }

    // ---------- мышь ----------
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            int bx = wx + W - 23;
            if (in(mx, my, bx, wy, 23, TITLE)) {
                close();
                return true;
            }
            if (in(mx, my, bx - 23, wy, 23, TITLE)) {
                collapsed = !collapsed;
                clampWindow();
                reposition();
                return true;
            }
            if (in(mx, my, wx, wy, W - 46, TITLE)) {
                dragging = true;
                dragDX = (int) mx - wx;
                dragDY = (int) my - wy;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            wx = (int) mx - dragDX;
            wy = (int) my - dragDY;
            clampWindow();
            PvpConfig.INSTANCE.windowX = wx;
            PvpConfig.INSTANCE.windowY = wy;
            reposition();
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging) {
            dragging = false;
            PvpConfig.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void removed() {
        // освобождаем видеопамять кадров гифки
        for (Identifier id : BG) client.getTextureManager().destroyTexture(id);
        super.removed();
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
