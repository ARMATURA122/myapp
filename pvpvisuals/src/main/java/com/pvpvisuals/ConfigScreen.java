package com.pvpvisuals;

import net.minecraft.client.font.TextRenderer;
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

/** Меню-списки как в модах: панели с модулями, ЛКМ — вкл/выкл, ПКМ — настройки. Фон — гифка. */
public class ConfigScreen extends Screen {
    private static final int PW = 124, HEAD = 15, ROW = 13;
    private static final int FRAMES = 25, BG_W = 440, BG_H = 181;
    private static final Identifier[] BG = new Identifier[FRAMES];
    private static final Identifier[] PREV = new Identifier[6];

    static {
        for (int i = 0; i < FRAMES; i++) BG[i] = new Identifier("pvpvisuals", "textures/gui/bg/f" + i + ".png");
        for (int i = 1; i < PREV.length; i++) PREV[i] = new Identifier("pvpvisuals", "textures/sky/prev" + i + ".png");
    }

    // ---------- настройки модуля ----------
    private abstract static class Opt {
        final String label;

        Opt(String l) {
            label = l;
        }

        int h() {
            return ROW;
        }

        abstract void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover);

        void click(int lx, int ly, int button) {
        }

        void drag(int lx, int w) {
        }

        boolean slider() {
            return false;
        }

        static void bg(DrawContext g, int x, int y, int w, boolean hover) {
            g.fill(x, y, x + w, y + ROW - 1, hover ? 0x50FFFFFF : 0x30000000);
        }
    }

    private static final class OToggle extends Opt {
        final BooleanSupplier get;
        final Consumer<Boolean> set;

        OToggle(String l, BooleanSupplier g, Consumer<Boolean> s) {
            super(l);
            get = g;
            set = s;
        }

        @Override
        void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover) {
            bg(g, x, y, w, hover);
            g.drawText(tr, tr.trimToWidth(label, w - 18), x + 3, y + 2, 0xFFE0E4EA, true);
            Hud.border(g, x + w - 11, y + 2, 8, 8, Theme.argb(0xFF));
            if (get.getAsBoolean()) g.fill(x + w - 9, y + 4, x + w - 5, y + 8, Theme.argb(0xFF));
        }

        @Override
        void click(int lx, int ly, int button) {
            set.accept(!get.getAsBoolean());
        }
    }

    private static final class OCycle extends Opt {
        final String[] names;
        final IntSupplier get;
        final IntConsumer set;

        OCycle(String l, String[] n, IntSupplier g, IntConsumer s) {
            super(l);
            names = n;
            get = g;
            set = s;
        }

        @Override
        void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover) {
            bg(g, x, y, w, hover);
            String v = names[Math.max(0, Math.min(names.length - 1, get.getAsInt()))];
            g.drawText(tr, tr.trimToWidth(label + ": " + v, w - 6), x + 3, y + 2, Theme.argb(0xFF) | 0xFF000000, true);
        }

        @Override
        void click(int lx, int ly, int button) {
            int n = names.length;
            set.accept(button == 1 ? (get.getAsInt() + n - 1) % n : (get.getAsInt() + 1) % n);
        }
    }

    private static final class OSlider extends Opt {
        final int min, max;
        final IntSupplier get;
        final IntConsumer set;

        OSlider(String l, int mn, int mx, IntSupplier g, IntConsumer s) {
            super(l);
            min = mn;
            max = mx;
            get = g;
            set = s;
        }

        @Override
        boolean slider() {
            return true;
        }

        @Override
        void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover) {
            bg(g, x, y, w, hover);
            float r = (get.getAsInt() - min) / (float) (max - min);
            g.fill(x, y, x + (int) (w * Math.max(0f, Math.min(1f, r))), y + ROW - 1, Theme.shade(0.7f, 0xB0));
            g.drawText(tr, tr.trimToWidth(label + ": " + get.getAsInt(), w - 6), x + 3, y + 2, 0xFFFFFFFF, true);
        }

        private void setFrom(int lx, int w) {
            float r = Math.max(0f, Math.min(1f, lx / (float) w));
            set.accept(min + Math.round(r * (max - min)));
        }

        @Override
        void click(int lx, int ly, int button) {
            setFrom(lx, PW - 10);
        }

        @Override
        void drag(int lx, int w) {
            setFrom(lx, w);
        }
    }

    private static final class OAction extends Opt {
        final Runnable run;

        OAction(String l, Runnable r) {
            super(l);
            run = r;
        }

        @Override
        void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover) {
            g.fill(x, y, x + w, y + ROW - 1, hover ? Theme.shade(0.9f, 0xE0) : Theme.shade(0.6f, 0xD0));
            g.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + 2, 0xFFFFFFFF, true);
        }

        @Override
        void click(int lx, int ly, int button) {
            run.run();
        }
    }

    /** Выбор неба с превью. */
    private static final class OSky extends Opt {
        OSky() {
            super("Небо");
        }

        @Override
        int h() {
            return 2 * 23 + ROW;
        }

        @Override
        void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover) {
            int cur = PvpConfig.INSTANCE.skyPreset;
            for (int i = 0; i < PvpConfig.SKY_NAMES.length; i++) {
                int tx = x + (i % 3) * 39, ty = y + (i / 3) * 23;
                if (i == 0) g.fillGradient(tx, ty, tx + 36, ty + 20, 0xFF5B96E0, 0xFFBFE0FF);
                else g.drawTexture(PREV[i], tx, ty, 36, 20, 0f, 0f, 72, 40, 72, 40);
                if (i == cur) {
                    Hud.border(g, tx - 1, ty - 1, 38, 22, Theme.argb(0xFF));
                    Hud.border(g, tx, ty, 36, 20, Theme.argb(0xFF));
                } else {
                    Hud.border(g, tx, ty, 36, 20, 0x66FFFFFF);
                }
            }
            String nm = PvpConfig.SKY_NAMES[cur];
            g.drawText(tr, nm, x + (w - tr.getWidth(nm)) / 2, y + 2 * 23 + 2, 0xFFFFFFFF, true);
        }

        @Override
        void click(int lx, int ly, int button) {
            int col = lx / 39, row = ly / 23;
            int i = row * 3 + col;
            if (col < 3 && row < 2 && i < PvpConfig.SKY_NAMES.length && lx % 39 < 36 && ly % 23 < 20) {
                PvpConfig.INSTANCE.skyPreset = i;
            }
        }
    }

    private static final class Module {
        final String name;
        final BooleanSupplier on;
        final Consumer<Boolean> setOn;
        final List<Opt> sets = new ArrayList<>();
        boolean open;

        Module(String n, BooleanSupplier on, Consumer<Boolean> s) {
            name = n;
            this.on = on;
            setOn = s;
        }
    }

    private static final class Panel {
        final String title;
        final int idx;
        final List<Module> mods = new ArrayList<>();
        int scroll;

        Panel(String t, int i) {
            title = t;
            idx = i;
        }
    }

    private interface RowFn {
        boolean row(Module m, Opt s, int x, int y, int w, int h);
    }

    private final Screen parent;
    private final List<Panel> panels = new ArrayList<>();
    private Panel dragPanel;
    private int dragOX, dragOY;
    private Opt dragOpt;
    private int dragSX, dragSW;

    public ConfigScreen(Screen parent) {
        super(Text.literal("PvP Visuals"));
        this.parent = parent;
        build();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- содержимое ----------
    private Module mod(Panel p, String name, BooleanSupplier on, Consumer<Boolean> set) {
        Module m = new Module(name, on, set);
        p.mods.add(m);
        return m;
    }

    private void build() {
        PvpConfig c = PvpConfig.INSTANCE;
        Panel p = new Panel("HUD", 0);
        mod(p, "HP цели", () -> c.targetHud, v -> c.targetHud = v);
        mod(p, "Броня", () -> c.armorHud, v -> c.armorHud = v)
                .sets.add(new OToggle("Руки в броне", () -> c.armorShowHands, v -> c.armorShowHands = v));
        Module st = mod(p, "Статистика", () -> c.statsHud, v -> c.statsHud = v);
        st.sets.add(new OToggle("CPS", () -> c.showCps, v -> c.showCps = v));
        st.sets.add(new OToggle("Комбо", () -> c.showCombo, v -> c.showCombo = v));
        st.sets.add(new OToggle("Дистанция", () -> c.showReach, v -> c.showReach = v));
        st.sets.add(new OToggle("FPS", () -> c.showFps, v -> c.showFps = v));
        st.sets.add(new OToggle("Пинг", () -> c.showPing, v -> c.showPing = v));
        mod(p, "Инфо (броня/HP)", () -> c.infoHud, v -> c.infoHud = v);
        mod(p, "Числа урона", () -> c.damageNumbers, v -> c.damageNumbers = v);
        Module lay = mod(p, "Макет HUD", null, null);
        lay.sets.add(new OSlider("Масштаб %", 50, 200, () -> c.hudScale, v -> c.hudScale = v));
        lay.sets.add(new OAction("Редактор макета", () -> client.setScreen(new LayoutScreen(this))));
        panels.add(p);

        p = new Panel("Удар", 1);
        Module hp = mod(p, "Частицы удара", () -> c.hitParticles, v -> c.hitParticles = v);
        hp.sets.add(new OCycle("Стиль", PvpConfig.HIT_STYLES, () -> c.hitStyle, v -> c.hitStyle = v));
        hp.sets.add(new OSlider("Кол-во", 1, 40, () -> c.hitCount, v -> c.hitCount = v));
        hp.sets.add(new OSlider("Размер %", 50, 200, () -> c.hitSize, v -> c.hitSize = v));
        hp.sets.add(new OToggle("Пузырь", () -> c.hitBubble, v -> c.hitBubble = v));
        mod(p, "Эффект убийства", () -> c.killEffect, v -> c.killEffect = v)
                .sets.add(new OToggle("Добивание мечом", () -> c.killSword, v -> c.killSword = v));
        mod(p, "Вспышка при уроне", () -> c.hurtFlash, v -> c.hurtFlash = v);
        mod(p, "Виньетка мало HP", () -> c.lowHpVignette, v -> c.lowHpVignette = v)
                .sets.add(new OSlider("Порог HP", 1, 20, () -> c.lowHpThreshold, v -> c.lowHpThreshold = v));
        panels.add(p);

        p = new Panel("Метка", 2);
        Module br = mod(p, "Метка на спине", () -> c.brandBack, v -> c.brandBack = v);
        br.sets.add(new OCycle("Метка у", PvpConfig.BRAND_WHO, () -> c.brandWho, v -> c.brandWho = v));
        br.sets.add(new OSlider("Пульс", 1, 10, () -> c.brandPulse, v -> c.brandPulse = v));
        br.sets.add(new OSlider("Размер %", 50, 150, () -> c.brandSize, v -> c.brandSize = v));
        mod(p, "Китайская шляпа", () -> c.chinaHat, v -> c.chinaHat = v)
                .sets.add(new OSlider("Размер %", 50, 150, () -> c.hatSize, v -> c.hatSize = v));
        Module au = mod(p, "Аура берсерка", () -> c.aura, v -> c.aura = v);
        au.sets.add(new OCycle("Режим", PvpConfig.AURA_MODES, () -> c.auraMode, v -> c.auraMode = v));
        au.sets.add(new OCycle("Стиль", PvpConfig.AURA_STYLES, () -> c.auraStyle, v -> c.auraStyle = v));
        au.sets.add(new OSlider("Плотность", 1, 8, () -> c.auraDensity, v -> c.auraDensity = v));
        mod(p, "Круг у цели", () -> c.targetRing, v -> c.targetRing = v)
                .sets.add(new OSlider("Скорость", 1, 10, () -> c.ringSpeed, v -> c.ringSpeed = v));
        mod(p, "Круг при прыжке", () -> c.jumpCircle, v -> c.jumpCircle = v);
        panels.add(p);

        p = new Panel("Оружие", 3);
        Module ea = mod(p, "Анимация доставания", () -> c.equipAnim, v -> c.equipAnim = v);
        ea.sets.add(new OSlider("Скорость %", 50, 200, () -> c.equipSpeed, v -> c.equipSpeed = v));
        ea.sets.add(new OToggle("Эффекты", () -> c.equipFx, v -> c.equipFx = v));
        ea.sets.add(new OAction("Тест (оружие в руке)", () -> {
            client.setScreen(null);
            EquipAnim.replay();
        }));
        mod(p, "Оружие за спиной", () -> c.sheath, v -> c.sheath = v);
        Module vm = mod(p, "Положение рук", () -> c.viewModel, v -> c.viewModel = v);
        vm.sets.add(new OSlider("Сдвиг X", -50, 50, () -> c.vmX, v -> c.vmX = v));
        vm.sets.add(new OSlider("Сдвиг Y", -50, 50, () -> c.vmY, v -> c.vmY = v));
        vm.sets.add(new OSlider("Сдвиг Z", -50, 50, () -> c.vmZ, v -> c.vmZ = v));
        vm.sets.add(new OSlider("Масштаб %", 50, 150, () -> c.vmScale, v -> c.vmScale = v));
        vm.sets.add(new OSlider("Поворот", -30, 30, () -> c.vmRot, v -> c.vmRot = v));
        mod(p, "Наклон винтовок", null, null)
                .sets.add(new OSlider("Угол ствола", -90, 0, () -> c.gunPitch, v -> c.gunPitch = v));
        panels.add(p);

        p = new Panel("Мир", 4);
        mod(p, "Fullbright", () -> c.fullbright, v -> c.fullbright = v);
        mod(p, "Зум (клавиша C)", () -> c.zoomOn, v -> c.zoomOn = v)
                .sets.add(new OSlider("FOV", 30, 70, () -> c.zoomFov, v -> c.zoomFov = v));
        mod(p, "Своё время", () -> c.fixTime, v -> c.fixTime = v)
                .sets.add(new OSlider("Час", 0, 23, () -> c.timeHour, v -> c.timeHour = v));
        Module sky = mod(p, "Небо", null, null);
        sky.sets.add(new OSky());
        sky.open = true;
        panels.add(p);

        p = new Panel("Тема", 5);
        Module th = mod(p, "Цвет темы", null, null);
        String[] names = new String[PvpConfig.THEME_NAMES.length + 1];
        System.arraycopy(PvpConfig.THEME_NAMES, 0, names, 0, PvpConfig.THEME_NAMES.length);
        names[names.length - 1] = "Свой";
        th.sets.add(new OCycle("Пресет", names, () -> {
            for (int i = 0; i < PvpConfig.THEME_RGB.length; i++)
                if (PvpConfig.THEME_RGB[i] == (c.themeRGB & 0xFFFFFF)) return i;
            return PvpConfig.THEME_RGB.length;
        }, v -> {
            if (v < PvpConfig.THEME_RGB.length) c.themeRGB = PvpConfig.THEME_RGB[v];
        }));
        th.sets.add(new OSlider("Красный", 0, 255, () -> (c.themeRGB >> 16) & 255, v -> c.themeRGB = (v << 16) | (c.themeRGB & 0x00FFFF)));
        th.sets.add(new OSlider("Зелёный", 0, 255, () -> (c.themeRGB >> 8) & 255, v -> c.themeRGB = (v << 8) | (c.themeRGB & 0xFF00FF)));
        th.sets.add(new OSlider("Синий", 0, 255, () -> c.themeRGB & 255, v -> c.themeRGB = v | (c.themeRGB & 0xFFFF00)));
        th.sets.add(new OToggle("Цвет на гифке", () -> c.tintGif, v -> c.tintGif = v));
        th.open = true;
        panels.add(p);
    }

    // ---------- раскладка ----------
    @Override
    protected void init() {
        PvpConfig c = PvpConfig.INSTANCE;
        int cx = 6, cy = 18;
        for (int i = 0; i < 6; i++) {
            if (c.panelX[i] < 0 || c.panelY[i] < 0) {
                if (cx + PW > width - 4) {
                    cx = 6;
                    cy += 130;
                }
                c.panelX[i] = cx;
                c.panelY[i] = cy;
            }
            cx += PW + 6;
            c.panelX[i] = Math.max(0, Math.min(Math.max(0, width - PW), c.panelX[i]));
            c.panelY[i] = Math.max(0, Math.min(Math.max(0, height - HEAD), c.panelY[i]));
        }
    }

    private boolean walk(Panel p, RowFn fn) {
        PvpConfig c = PvpConfig.INSTANCE;
        int x = c.panelX[p.idx];
        int y = c.panelY[p.idx] + HEAD - p.scroll;
        for (Module m : p.mods) {
            if (fn.row(m, null, x, y, PW, ROW)) return true;
            y += ROW;
            if (m.open) {
                for (Opt s : m.sets) {
                    int h = s.h();
                    if (fn.row(m, s, x + 5, y, PW - 10, h)) return true;
                    y += h;
                }
            }
        }
        return false;
    }

    private int contentH(Panel p) {
        int h = 0;
        for (Module m : p.mods) {
            h += ROW;
            if (m.open) for (Opt s : m.sets) h += s.h();
        }
        return h + 2;
    }

    private int visH(Panel p) {
        int maxVis = Math.max(40, height - PvpConfig.INSTANCE.panelY[p.idx] - HEAD - 4);
        return Math.min(contentH(p), maxVis);
    }

    private void clampScroll(Panel p) {
        p.scroll = Math.max(0, Math.min(p.scroll, Math.max(0, contentH(p) - visH(p))));
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------- отрисовка ----------
    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        PvpConfig c = PvpConfig.INSTANCE;
        int f = (int) ((System.currentTimeMillis() / 60) % FRAMES);
        float want = (float) width / height, have = BG_W / (float) BG_H;
        int rw = BG_W, rh = BG_H;
        if (want >= have) rh = Math.round(BG_W / want);
        else rw = Math.round(BG_H * want);
        if (c.tintGif) g.setShaderColor(Theme.r(), Theme.g(), Theme.b(), 1f);
        g.drawTexture(BG[f], 0, 0, width, height, (BG_W - rw) / 2f, (BG_H - rh) / 2f, rw, rh, BG_W, BG_H);
        g.setShaderColor(1f, 1f, 1f, 1f);
        g.fill(0, 0, width, height, 0x70000000);
        g.drawCenteredTextWithShadow(textRenderer, "PvP Visuals  -  ЛКМ: вкл/выкл, ПКМ: настройки, колесо: прокрутка", width / 2, 4, 0xFFFFFFFF);

        for (Panel p : panels) {
            clampScroll(p);
            int x = c.panelX[p.idx], y = c.panelY[p.idx];
            boolean collapsed = c.panelCollapsed[p.idx];
            int vis = collapsed ? 0 : visH(p);
            g.fillGradient(x, y, x + PW, y + HEAD, Theme.shade(0.6f, 0xF0), Theme.shade(0.25f, 0xF0));
            g.drawText(textRenderer, p.title, x + 5, y + 3, 0xFFFFFFFF, true);
            g.drawText(textRenderer, collapsed ? "+" : "-", x + PW - 10, y + 3, 0xFFFFFFFF, true);
            if (!collapsed) {
                g.fill(x, y + HEAD, x + PW, y + HEAD + vis, 0xC00C0F14);
                final int top = y + HEAD, bot = y + HEAD + vis;
                g.enableScissor(x, top, x + PW, bot);
                walk(p, (m, s, rx, ry, rw2, rh2) -> {
                    if (ry + rh2 < top || ry > bot) return false;
                    boolean hover = in(mx, my, rx, ry, rw2, rh2) && my >= top && my < bot;
                    if (s == null) {
                        g.fill(rx + 2, ry, rx + rw2 - 2, ry + ROW - 1, hover ? 0x50FFFFFF : 0x28FFFFFF);
                        if (m.on != null) {
                            Hud.border(g, rx + 5, ry + 2, 8, 8, Theme.argb(0xFF));
                            if (m.on.getAsBoolean()) g.fill(rx + 7, ry + 4, rx + 11, ry + 8, Theme.argb(0xFF));
                        }
                        int tx = m.on != null ? rx + 17 : rx + 6;
                        g.drawText(textRenderer, textRenderer.trimToWidth(m.name, rw2 - 36), tx, ry + 2,
                                (m.on != null && !m.on.getAsBoolean()) ? 0xFF9AA3B0 : 0xFFFFFFFF, true);
                        if (!m.sets.isEmpty()) g.drawText(textRenderer, m.open ? "-" : "+", rx + rw2 - 12, ry + 2, 0xFFCFD6E0, true);
                    } else {
                        s.draw(g, textRenderer, rx, ry, rw2, hover);
                    }
                    return false;
                });
                g.disableScissor();
                Hud.border(g, x, y, PW, HEAD + vis, Theme.argb(0xFF));
            } else {
                Hud.border(g, x, y, PW, HEAD, Theme.argb(0xFF));
            }
        }
    }

    // ---------- мышь ----------
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        PvpConfig c = PvpConfig.INSTANCE;
        for (int pi = panels.size() - 1; pi >= 0; pi--) {
            Panel p = panels.get(pi);
            int x = c.panelX[p.idx], y = c.panelY[p.idx];
            boolean collapsed = c.panelCollapsed[p.idx];
            int vis = collapsed ? 0 : visH(p);
            if (!in(mx, my, x, y, PW, HEAD + vis)) continue;
            panels.remove(pi);
            panels.add(p);
            if (my < y + HEAD) {
                if (button == 0) {
                    dragPanel = p;
                    dragOX = (int) mx - x;
                    dragOY = (int) my - y;
                } else if (button == 1) {
                    c.panelCollapsed[p.idx] = !collapsed;
                    PvpConfig.save();
                }
                return true;
            }
            final int top = y + HEAD, bot = y + HEAD + vis;
            walk(p, (m, s, rx, ry, rw, rh) -> {
                if (in(mx, my, rx, ry, rw, rh) && my >= top && my < bot) {
                    if (s == null) {
                        if (button == 0) {
                            if (m.on != null) m.setOn.accept(!m.on.getAsBoolean());
                            else if (!m.sets.isEmpty()) m.open = !m.open;
                        } else if (button == 1 && !m.sets.isEmpty()) {
                            m.open = !m.open;
                        }
                    } else {
                        s.click((int) mx - rx, (int) my - ry, button);
                        if (s.slider()) {
                            dragOpt = s;
                            dragSX = rx;
                            dragSW = rw;
                        }
                    }
                    PvpConfig.save();
                    return true;
                }
                return false;
            });
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (dragPanel != null) {
            c.panelX[dragPanel.idx] = Math.max(0, Math.min(Math.max(0, width - PW), (int) mx - dragOX));
            c.panelY[dragPanel.idx] = Math.max(0, Math.min(Math.max(0, height - HEAD), (int) my - dragOY));
            return true;
        }
        if (dragOpt != null) {
            dragOpt.drag((int) mx - dragSX, dragSW);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragPanel != null || dragOpt != null) {
            dragPanel = null;
            dragOpt = null;
            PvpConfig.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        PvpConfig c = PvpConfig.INSTANCE;
        for (int pi = panels.size() - 1; pi >= 0; pi--) {
            Panel p = panels.get(pi);
            int x = c.panelX[p.idx], y = c.panelY[p.idx];
            if (!c.panelCollapsed[p.idx] && in(mx, my, x, y + HEAD, PW, visH(p))) {
                p.scroll -= (int) (amount * ROW * 2);
                clampScroll(p);
                return true;
            }
        }
        return super.mouseScrolled(mx, my, amount);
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
