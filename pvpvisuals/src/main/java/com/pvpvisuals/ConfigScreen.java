package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Плавающее окно настроек (стиль Windows) с гифкой на фоне и цветом темы. */
public class ConfigScreen extends Screen {
    private static final int W = 368, H = 172, TITLE = 16, BODY = H - TITLE;
    private static final int FRAMES = 25, BG_W = 440, BG_H = 181;
    private static final Identifier[] BG = new Identifier[FRAMES];

    static {
        for (int i = 0; i < FRAMES; i++) BG[i] = new Identifier("pvpvisuals", "textures/gui/bg/f" + i + ".png");
    }

    private static final String[] PAGES = {"HUD", "Удар", "Метка", "Мечи", "Круги", "Цвета", "Статы"};
    private static int page = 0;
    private static boolean collapsed = false;

    private final Screen parent;
    private int wx, wy;
    private boolean dragging = false;
    private int dragDX, dragDY;
    private Ctl dragCtl = null;

    // ---------- элементы управления (рисуются вручную) ----------
    private abstract static class Ctl {
        final String label;
        int rx, ry;
        static final int CW = 170, CH = 18;

        Ctl(String label) {
            this.label = label;
        }

        abstract void draw(DrawContext g, net.minecraft.client.font.TextRenderer tr, int x, int y, boolean hover);

        void click(int localX) {
        }

        void drag(int localX) {
        }

        boolean isSlider() {
            return false;
        }

        static void box(DrawContext g, int x, int y, boolean hover) {
            g.fill(x, y, x + CW, y + CH, hover ? 0xD01B2027 : 0xC0101419);
            Hud.border(g, x, y, CW, CH, Theme.argb(hover ? 0xFF : 0x99));
        }
    }

    private static final class Toggle extends Ctl {
        final BooleanSupplier get;
        final Consumer<Boolean> set;

        Toggle(String l, BooleanSupplier g, Consumer<Boolean> s) {
            super(l);
            get = g;
            set = s;
        }

        @Override
        void draw(DrawContext g, net.minecraft.client.font.TextRenderer tr, int x, int y, boolean hover) {
            box(g, x, y, hover);
            g.drawText(tr, label, x + 5, y + 5, 0xFFE8E8E8, true);
            boolean on = get.getAsBoolean();
            int pw = 30;
            int px = x + CW - pw - 4;
            g.fill(px, y + 3, px + pw, y + CH - 3, on ? Theme.argb(0xFF) : 0xFF2A2F37);
            String t = on ? "ВКЛ" : "ВЫКЛ";
            g.drawText(tr, t, px + (pw - tr.getWidth(t)) / 2, y + 5, on ? 0xFFFFFFFF : 0xFF8A93A0, false);
        }

        @Override
        void click(int lx) {
            set.accept(!get.getAsBoolean());
            PvpConfig.save();
        }
    }

    private static final class Cycle extends Ctl {
        final String[] names;
        final IntSupplier get;
        final IntConsumer set;

        Cycle(String l, String[] n, IntSupplier g, IntConsumer s) {
            super(l);
            names = n;
            get = g;
            set = s;
        }

        @Override
        void draw(DrawContext g, net.minecraft.client.font.TextRenderer tr, int x, int y, boolean hover) {
            box(g, x, y, hover);
            g.drawText(tr, label, x + 5, y + 5, 0xFFE8E8E8, true);
            String v = names[Math.max(0, Math.min(names.length - 1, get.getAsInt()))];
            g.drawText(tr, v, x + CW - 6 - tr.getWidth(v), y + 5, Theme.argb(0xFF) | 0xFF000000, true);
        }

        @Override
        void click(int lx) {
            set.accept((get.getAsInt() + 1) % names.length);
            PvpConfig.save();
        }
    }

    private static final class Slider extends Ctl {
        final int min, max;
        final IntSupplier get;
        final IntConsumer set;

        Slider(String l, int mn, int mx, IntSupplier g, IntConsumer s) {
            super(l);
            min = mn;
            max = mx;
            get = g;
            set = s;
        }

        @Override
        boolean isSlider() {
            return true;
        }

        @Override
        void draw(DrawContext g, net.minecraft.client.font.TextRenderer tr, int x, int y, boolean hover) {
            box(g, x, y, hover);
            float r = (get.getAsInt() - min) / (float) (max - min);
            g.fill(x + 2, y + 2, x + 2 + (int) ((CW - 4) * Math.max(0f, Math.min(1f, r))), y + CH - 2, Theme.shade(0.75f, 0xAA));
            g.drawText(tr, label, x + 5, y + 5, 0xFFFFFFFF, true);
            String v = String.valueOf(get.getAsInt());
            g.drawText(tr, v, x + CW - 6 - tr.getWidth(v), y + 5, 0xFFFFFFFF, true);
        }

        private void setFrom(int lx) {
            float r = Math.max(0f, Math.min(1f, (lx - 2) / (float) (CW - 4)));
            set.accept(min + Math.round(r * (max - min)));
        }

        @Override
        void click(int lx) {
            setFrom(lx);
        }

        @Override
        void drag(int lx) {
            setFrom(lx);
        }
    }

    private static final class Action extends Ctl {
        final Runnable run;

        Action(String l, Runnable r) {
            super(l);
            run = r;
        }

        @Override
        void draw(DrawContext g, net.minecraft.client.font.TextRenderer tr, int x, int y, boolean hover) {
            g.fill(x, y, x + CW, y + CH, hover ? Theme.shade(0.8f, 0xE0) : Theme.shade(0.55f, 0xD0));
            Hud.border(g, x, y, CW, CH, Theme.argb(0xFF));
            g.drawText(tr, label, x + (CW - tr.getWidth(label)) / 2, y + 5, 0xFFFFFFFF, true);
        }

        @Override
        void click(int lx) {
            run.run();
        }
    }

    private final List<Ctl> ctls = new ArrayList<>();

    public ConfigScreen(Screen parent) {
        super(Text.literal("PvP Visuals"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- построение страниц ----------
    private void add(Ctl c) {
        int i = ctls.size();
        c.rx = 8 + (i % 2) * 176;
        c.ry = TITLE + 26 + (i / 2) * 22;
        ctls.add(c);
    }

    private void toggle(String l, BooleanSupplier g, Consumer<Boolean> s) {
        add(new Toggle(l, g, s));
    }

    private void cycle(String l, String[] n, IntSupplier g, IntConsumer s) {
        add(new Cycle(l, n, g, s));
    }

    private void slider(String l, int mn, int mx, IntSupplier g, IntConsumer s) {
        add(new Slider(l, mn, mx, g, s));
    }

    private void action(String l, Runnable r) {
        add(new Action(l, r));
    }

    private void build() {
        ctls.clear();
        PvpConfig c = PvpConfig.INSTANCE;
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
                slider("Размер частиц %", 50, 200, () -> c.hitSize, v -> c.hitSize = v);
                toggle("Пузырь при ударе", () -> c.hitBubble, v -> c.hitBubble = v);
                toggle("Эффект убийства", () -> c.killEffect, v -> c.killEffect = v);
                toggle("Добивание мечом", () -> c.killSword, v -> c.killSword = v);
                toggle("Вспышка при уроне", () -> c.hurtFlash, v -> c.hurtFlash = v);
                toggle("Виньетка мало HP", () -> c.lowHpVignette, v -> c.lowHpVignette = v);
                slider("Порог HP", 1, 20, () -> c.lowHpThreshold, v -> c.lowHpThreshold = v);
            }
            case 2 -> {
                toggle("Метка на спине", () -> c.brandBack, v -> c.brandBack = v);
                cycle("Метка у", PvpConfig.BRAND_WHO, () -> c.brandWho, v -> c.brandWho = v);
                slider("Пульс", 1, 10, () -> c.brandPulse, v -> c.brandPulse = v);
                slider("Размер %", 50, 150, () -> c.brandSize, v -> c.brandSize = v);
                toggle("Аура берсерка", () -> c.aura, v -> c.aura = v);
                cycle("Режим ауры", PvpConfig.AURA_MODES, () -> c.auraMode, v -> c.auraMode = v);
                cycle("Стиль ауры", PvpConfig.AURA_STYLES, () -> c.auraStyle, v -> c.auraStyle = v);
                slider("Плотность", 1, 8, () -> c.auraDensity, v -> c.auraDensity = v);
            }
            case 3 -> {
                toggle("Анимация доставания", () -> c.equipAnim, v -> c.equipAnim = v);
                slider("Скорость %", 50, 200, () -> c.equipSpeed, v -> c.equipSpeed = v);
                toggle("Эффекты доставания", () -> c.equipFx, v -> c.equipFx = v);
                action("Тест анимации (меч в руке)", () -> {
                    client.setScreen(null);
                    EquipAnim.replay();
                });
            }
            case 4 -> {
                toggle("Круг у цели", () -> c.targetRing, v -> c.targetRing = v);
                toggle("Круг при прыжке", () -> c.jumpCircle, v -> c.jumpCircle = v);
                slider("Скорость круга", 1, 10, () -> c.ringSpeed, v -> c.ringSpeed = v);
                toggle("Китайская шляпа", () -> c.chinaHat, v -> c.chinaHat = v);
                slider("Размер шляпы %", 50, 150, () -> c.hatSize, v -> c.hatSize = v);
            }
            case 5 -> {
                String[] names = new String[PvpConfig.THEME_NAMES.length + 1];
                System.arraycopy(PvpConfig.THEME_NAMES, 0, names, 0, PvpConfig.THEME_NAMES.length);
                names[names.length - 1] = "Свой";
                cycle("Тема", names, () -> {
                    for (int i = 0; i < PvpConfig.THEME_RGB.length; i++)
                        if (PvpConfig.THEME_RGB[i] == (c.themeRGB & 0xFFFFFF)) return i;
                    return PvpConfig.THEME_RGB.length;
                }, v -> {
                    if (v < PvpConfig.THEME_RGB.length) c.themeRGB = PvpConfig.THEME_RGB[v];
                });
                toggle("Цвет на гифке", () -> c.tintGif, v -> c.tintGif = v);
                slider("Красный (R)", 0, 255, () -> (c.themeRGB >> 16) & 255,
                        v -> c.themeRGB = (v << 16) | (c.themeRGB & 0x00FFFF));
                slider("Зелёный (G)", 0, 255, () -> (c.themeRGB >> 8) & 255,
                        v -> c.themeRGB = (v << 8) | (c.themeRGB & 0xFF00FF));
                slider("Синий (B)", 0, 255, () -> c.themeRGB & 255,
                        v -> c.themeRGB = v | (c.themeRGB & 0xFFFF00));
            }
            default -> {
                toggle("CPS", () -> c.showCps, v -> c.showCps = v);
                toggle("Комбо", () -> c.showCombo, v -> c.showCombo = v);
                toggle("Дистанция удара", () -> c.showReach, v -> c.showReach = v);
                toggle("FPS", () -> c.showFps, v -> c.showFps = v);
                toggle("Пинг", () -> c.showPing, v -> c.showPing = v);
            }
        }
    }

    @Override
    protected void init() {
        PvpConfig c = PvpConfig.INSTANCE;
        if (c.windowX < 0 || c.windowY < 0) {
            c.windowX = (width - W) / 2;
            c.windowY = (height - H) / 2;
        }
        wx = c.windowX;
        wy = c.windowY;
        clampWindow();
        build();
    }

    private void clampWindow() {
        wx = Math.max(0, Math.min(width - W, wx));
        wy = Math.max(0, Math.min(height - (collapsed ? TITLE : H), wy));
    }

    // ---------- отрисовка ----------
    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static final int TAB_W = 48, TAB_GAP = 4;

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        PvpConfig cfg = PvpConfig.INSTANCE;
        int h = collapsed ? TITLE : H;
        g.fill(wx + 4, wy + 4, wx + W + 4, wy + h + 4, 0x55000000);

        if (!collapsed) {
            int f = (int) ((System.currentTimeMillis() / 60) % FRAMES);
            if (cfg.tintGif) g.setShaderColor(Theme.r(), Theme.g(), Theme.b(), 1f);
            float want = (float) W / BODY, have = BG_W / (float) BG_H;
            int rw = BG_W, rh = BG_H;
            if (want >= have) rh = Math.round(BG_W / want);
            else rw = Math.round(BG_H * want);
            g.drawTexture(BG[f], wx, wy + TITLE, W, BODY, (BG_W - rw) / 2f, (BG_H - rh) / 2f, rw, rh, BG_W, BG_H);
            g.setShaderColor(1f, 1f, 1f, 1f);
            g.fill(wx, wy + TITLE, wx + W, wy + H, 0x44000000);
        }

        // заголовок
        g.fillGradient(wx, wy, wx + W, wy + TITLE, Theme.shade(0.55f, 0xFF), Theme.shade(0.22f, 0xFF));
        g.setShaderColor(1f, 1f, 1f, 1f);
        g.drawTexture(Fx.BRAND, wx + 5, wy + 2, 6, 12, 0f, 0f, 96, 204, 96, 204);
        g.drawText(textRenderer, "PvP Visuals", wx + 17, wy + 4, 0xFFFFFFFF, true);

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
        if (collapsed) Hud.border(g, mxc - 4, cy - 4, 9, 8, 0xFFFFFFFF);
        else g.fill(mxc - 4, cy + 2, mxc + 4, cy + 3, 0xFFFFFFFF);

        if (!collapsed) {
            // вкладки
            for (int i = 0; i < PAGES.length; i++) {
                int tx = wx + 5 + i * (TAB_W + TAB_GAP);
                int ty = wy + TITLE + 4;
                boolean act = i == page;
                boolean hov = in(mx, my, tx, ty, TAB_W, 16);
                g.fill(tx, ty, tx + TAB_W, ty + 16, act ? Theme.shade(0.8f, 0xF0) : (hov ? 0xD01B2027 : 0xB0101419));
                Hud.border(g, tx, ty, TAB_W, 16, Theme.argb(act ? 0xFF : 0x77));
                g.drawText(textRenderer, PAGES[i], tx + (TAB_W - textRenderer.getWidth(PAGES[i])) / 2, ty + 4,
                        act ? 0xFFFFFFFF : 0xFFC8CED8, true);
            }
            for (Ctl c : ctls) {
                int x = wx + c.rx, y = wy + c.ry;
                c.draw(g, textRenderer, x, y, in(mx, my, x, y, Ctl.CW, Ctl.CH));
            }
            if (page == 5) {
                g.fill(wx + 184, wy + H - 26, wx + 352, wy + H - 8, Theme.argb(0xFF));
                Hud.border(g, wx + 184, wy + H - 26, 168, 18, 0xFFFFFFFF);
            }
            g.drawText(textRenderer, "Тяни окно за заголовок", wx + 8, wy + H - 13, 0xFF9AA3B0, true);
        }
        Hud.border(g, wx, wy, W, h, Theme.argb(0xFF));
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
                return true;
            }
            if (in(mx, my, wx, wy, W - 46, TITLE)) {
                dragging = true;
                dragDX = (int) mx - wx;
                dragDY = (int) my - wy;
                return true;
            }
            if (!collapsed) {
                for (int i = 0; i < PAGES.length; i++) {
                    if (in(mx, my, wx + 5 + i * (TAB_W + TAB_GAP), wy + TITLE + 4, TAB_W, 16)) {
                        page = i;
                        build();
                        return true;
                    }
                }
                for (Ctl c : new ArrayList<>(ctls)) {
                    int x = wx + c.rx, y = wy + c.ry;
                    if (in(mx, my, x, y, Ctl.CW, Ctl.CH)) {
                        c.click((int) mx - x);
                        if (c.isSlider()) dragCtl = c;
                        return true;
                    }
                }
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
            return true;
        }
        if (dragCtl != null) {
            dragCtl.drag((int) mx - (wx + dragCtl.rx));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging || dragCtl != null) {
            dragging = false;
            dragCtl = null;
            PvpConfig.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void removed() {
        for (Identifier id : BG) client.getTextureManager().destroyTexture(id);
        super.removed();
    }

    @Override
    public void close() {
        PvpConfig.save();
        client.setScreen(parent);
    }
}
