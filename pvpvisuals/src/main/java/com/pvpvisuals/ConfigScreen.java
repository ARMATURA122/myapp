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
    private static final Identifier[] PREV = new Identifier[10];
    private static final Identifier[] SWORD_IMG = new Identifier[11];
    private static final Identifier[] AWP_IMG = new Identifier[9];
    private static final Identifier[] AK_IMG = new Identifier[9];
    private static final String[] SWORD_NAMES = {"Меч Гатса", "Frostmourne", "Готический", "Изогнутый", "Проклятый клинок", "Багровый", "Керамбит", "Бабочка", "Штык M9", "Мятежник", "Ямато"};
    private static final String[] AWP_NAMES = {"Genesis", "Белая", "Молния", "CS2", "Неон", "Лава", "Камуфляж", "Золото", "Из Metro"};
    private static final String[] AK_NAMES = {"Граффити", "Case Hardened", "Белый", "Rust", "Неон", "Лава", "Камуфляж", "Золото", "Из Metro"};
    private static final String[] VM_NAMES = {"Своё", "Ванильное", "Как на скрине", "Как в CS"};

    static {
        for (int i = 0; i < FRAMES; i++) BG[i] = new Identifier("pvpvisuals", "textures/gui/bg/f" + i + ".png");
        for (int i = 1; i < PREV.length; i++) PREV[i] = new Identifier("pvpvisuals", "textures/sky/prev" + i + ".png");
        for (int i = 0; i < 11; i++) SWORD_IMG[i] = new Identifier("pvpvisuals", "textures/gui/models/sword_" + i + ".png");
        for (int i = 0; i < 9; i++) {
            AWP_IMG[i] = new Identifier("pvpvisuals", "textures/gui/models/awp_" + i + ".png");
            AK_IMG[i] = new Identifier("pvpvisuals", "textures/gui/models/ak_" + i + ".png");
        }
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
            g.drawText(tr, Ui.t(Ui.fit(tr, label, w - 18)), x + 3, y + 2, 0xFFE0E4EA, true);
            Hud.border(g, x + w - 11, y + 2, 8, 8, Ui.argb(0xFF));
            if (get.getAsBoolean()) g.fill(x + w - 9, y + 4, x + w - 5, y + 8, Ui.argb(0xFF));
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
            g.drawText(tr, Ui.t(Ui.fit(tr, label + ": " + v, w - 6)), x + 3, y + 2, Ui.argb(0xFF) | 0xFF000000, true);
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
            g.fill(x, y, x + (int) (w * Math.max(0f, Math.min(1f, r))), y + ROW - 1, Ui.shade(0.7f, 0xB0));
            g.drawText(tr, Ui.t(Ui.fit(tr, label + ": " + get.getAsInt(), w - 6)), x + 3, y + 2, 0xFFFFFFFF, true);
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
            g.fill(x, y, x + w, y + ROW - 1, hover ? Ui.shade(0.9f, 0xE0) : Ui.shade(0.6f, 0xD0));
            g.drawText(tr, Ui.t(label), x + (w - tr.getWidth(Ui.t(label))) / 2, y + 2, 0xFFFFFFFF, true);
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
            return 4 * 23 + ROW;
        }

        @Override
        void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover) {
            int cur = PvpConfig.INSTANCE.skyPreset;
            for (int i = 0; i < PvpConfig.SKY_NAMES.length; i++) {
                int tx = x + (i % 3) * 39, ty = y + (i / 3) * 23;
                if (i == 0) g.fillGradient(tx, ty, tx + 36, ty + 20, 0xFF5B96E0, 0xFFBFE0FF);
                else g.drawTexture(PREV[i], tx, ty, 36, 20, 0f, 0f, 72, 40, 72, 40);
                if (i == cur) {
                    Hud.border(g, tx - 1, ty - 1, 38, 22, Ui.argb(0xFF));
                    Hud.border(g, tx, ty, 36, 20, Ui.argb(0xFF));
                } else {
                    Hud.border(g, tx, ty, 36, 20, 0x66FFFFFF);
                }
            }
            String nm = PvpConfig.SKY_NAMES[cur];
            g.drawText(tr, Ui.t(nm), x + (w - tr.getWidth(Ui.t(nm))) / 2, y + 4 * 23 + 2, 0xFFFFFFFF, true);
        }

        @Override
        void click(int lx, int ly, int button) {
            int col = lx / 39, row = ly / 23;
            int i = row * 3 + col;
            if (col < 3 && row < 4 && i < PvpConfig.SKY_NAMES.length && lx % 39 < 36 && ly % 23 < 20) {
                PvpConfig.INSTANCE.skyPreset = i;
            }
        }
    }

    /** Выбор модели с превью-картинками. */
    private static final class OModels extends Opt {
        final Identifier[] imgs;
        final String[] names;
        final boolean tall;
        final IntSupplier get;
        final IntConsumer set;

        OModels(String l, Identifier[] imgs, String[] names, boolean tall, IntSupplier g, IntConsumer s) {
            super(l);
            this.imgs = imgs;
            this.names = names;
            this.tall = tall;
            get = g;
            set = s;
        }

        private int th() {
            return tall ? 44 : 20;
        }

        @Override
        int h() {
            int rows = (imgs.length + 2) / 3;
            return rows * (th() + 3) + ROW;
        }

        @Override
        void draw(DrawContext g, TextRenderer tr, int x, int y, int w, boolean hover) {
            int cur = get.getAsInt();
            for (int i = 0; i < imgs.length; i++) {
                int tx = x + (i % 3) * 39, ty = y + (i / 3) * (th() + 3);
                g.fill(tx, ty, tx + 36, ty + th(), 0x40000000);
                g.drawTexture(imgs[i], tx, ty, 36, th(), 0f, 0f, 36, tall ? 44 : 20, 36, tall ? 44 : 20);
                Hud.border(g, tx, ty, 36, th(), i == cur ? Ui.argb(0xFF) : 0x55FFFFFF);
                if (i == cur) Hud.border(g, tx - 1, ty - 1, 38, th() + 2, Ui.argb(0xFF));
            }
            String nm = names[Math.max(0, Math.min(names.length - 1, cur))];
            int rows = (imgs.length + 2) / 3;
            g.drawText(tr, Ui.t(nm), x + (w - tr.getWidth(Ui.t(nm))) / 2, y + rows * (th() + 3) + 2, 0xFFFFFFFF, true);
        }

        @Override
        void click(int lx, int ly, int button) {
            int col = lx / 39, row = ly / (th() + 3);
            int i = row * 3 + col;
            if (col < 3 && i < imgs.length && lx % 39 < 36 && ly % (th() + 3) < th()) set.accept(i);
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
        mod(p, "3D-модель игрока", () -> c.hudModel, v -> c.hudModel = v);
        mod(p, "Время зелий", () -> c.buffHud, v -> c.buffHud = v);
        mod(p, "Клавиши и CPS", () -> c.keyHud, v -> c.keyHud = v);
        mod(p, "Полоски как в Rust", () -> c.rustBars, v -> c.rustBars = v);
        mod(p, "Мини-карта", () -> c.miniMap, v -> c.miniMap = v);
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
        mod(p, "Метка попадания", () -> c.hitMarker, v -> c.hitMarker = v);
        mod(p, "Звук убийства", () -> c.killSound, v -> c.killSound = v);
        mod(p, "Цвет удара", null, null).sets.add(new OCycle("Цвет", HitColor.NAMES, () -> c.hitColor, v -> c.hitColor = v));
        mod(p, "Монолит и серебро", null, null).sets.add(new OCycle("Убийство", KillFx.NAMES, () -> c.killStyle, v -> c.killStyle = v));
        mod(p, "Вспышка при уроне", () -> c.hurtFlash, v -> c.hurtFlash = v);
        mod(p, "Виньетка мало HP", () -> c.lowHpVignette, v -> c.lowHpVignette = v)
                .sets.add(new OSlider("Порог HP", 1, 20, () -> c.lowHpThreshold, v -> c.lowHpThreshold = v));
        panels.add(p);

        p = new Panel("Метка", 2);
        Module br = mod(p, "Метка на спине", () -> c.brandBack, v -> c.brandBack = v);
        br.sets.add(new OCycle("Метка у", PvpConfig.BRAND_WHO, () -> c.brandWho, v -> c.brandWho = v));
        br.sets.add(new OSlider("Пульс", 1, 10, () -> c.brandPulse, v -> c.brandPulse = v));
        br.sets.add(new OSlider("Размер %", 50, 150, () -> c.brandSize, v -> c.brandSize = v));
        Module au = mod(p, "Аура берсерка", () -> c.aura, v -> c.aura = v);
        au.sets.add(new OCycle("Режим", PvpConfig.AURA_MODES, () -> c.auraMode, v -> c.auraMode = v));
        au.sets.add(new OCycle("Стиль", PvpConfig.AURA_STYLES, () -> c.auraStyle, v -> c.auraStyle = v));
        au.sets.add(new OSlider("Плотность", 1, 8, () -> c.auraDensity, v -> c.auraDensity = v));
        mod(p, "Крылья", null, null).sets.add(new OCycle("Стиль", new String[]{"Нет", "Дракон", "Ангел", "Летучая мышь", "Лёд"}, () -> c.wings, v -> c.wings = v));
        mod(p, "Аксессуар на голову", null, null).sets.add(new OCycle("Вещь", CapePetRenderer.HATS, () -> c.hat, v -> c.hat = v));
        mod(p, "Плащ", null, null).sets.add(new OCycle("Плащ", CapePetRenderer.CAPES, () -> c.cape, v -> c.cape = v));
        mod(p, "Питомец", null, null).sets.add(new OCycle("Питомец", CapePetRenderer.PETS, () -> c.pet, v -> c.pet = v));
        mod(p, "Духи вокруг цели", () -> c.spirits, v -> c.spirits = v);
        mod(p, "Круг у цели", () -> c.targetRing, v -> c.targetRing = v)
                .sets.add(new OSlider("Скорость", 1, 10, () -> c.ringSpeed, v -> c.ringSpeed = v));
        mod(p, "Обводка цели", () -> c.targetBox, v -> c.targetBox = v);
        mod(p, "Частицы крыльев", () -> c.wingParticles, v -> c.wingParticles = v);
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
        mod(p, "Оружие за спиной", () -> c.sheath, v -> c.sheath = v)
                .sets.add(new OToggle("Ремни", () -> c.sheathStraps, v -> c.sheathStraps = v));
        Module vm = mod(p, "Положение рук", () -> c.viewModel, v -> c.viewModel = v);
        vm.sets.add(new OCycle("Пресет", VM_NAMES, () -> c.viewPreset, v -> applyPreset(c, v)));
        vm.sets.add(new OSlider("Сдвиг X", -50, 50, () -> c.vmX, v -> c.vmX = v));
        vm.sets.add(new OSlider("Сдвиг Y", -50, 50, () -> c.vmY, v -> c.vmY = v));
        vm.sets.add(new OSlider("Сдвиг Z", -50, 50, () -> c.vmZ, v -> c.vmZ = v));
        vm.sets.add(new OSlider("Масштаб %", 50, 150, () -> c.vmScale, v -> c.vmScale = v));
        vm.sets.add(new OSlider("Поворот", -30, 30, () -> c.vmRot, v -> c.vmRot = v));
        Module gm = mod(p, "Винтовки (AWP / AK)", null, null);
        gm.sets.add(new OCycle("Ориентация", new String[]{"Как есть", "Развернуть", "Перевернуть", "Оба"}, () -> c.gunFlip, v -> c.gunFlip = v));
        gm.sets.add(new OToggle("Рука под оружием", () -> c.gunArm, v -> c.gunArm = v));
        gm.sets.add(new OSlider("Угол ствола", -45, 45, () -> c.gunPitch, v -> c.gunPitch = v));
        Module rl = mod(p, "Перезарядка (клавиша R)", () -> c.reloadAnim, v -> c.reloadAnim = v);
        rl.sets.add(new OToggle("Звуки", () -> c.reloadSound, v -> c.reloadSound = v));
        rl.sets.add(new OAction("Тест перезарядки", () -> {
            client.setScreen(null);
            EquipAnim.startReload();
        }));
        panels.add(p);

        p = new Panel("Модели", 4);
        String[] swordItems = {"Незеритовый меч", "Алмазный меч", "Железный меч", "Каменный меч", "Золотой меч", "Деревянный меч"};
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            mod(p, swordItems[i], null, null).sets.add(new OModels(swordItems[i], SWORD_IMG, SWORD_NAMES, true,
                    () -> c.swordModel[idx], v -> c.swordModel[idx] = v));
        }
        mod(p, "Гардероб", null, null).sets.add(new OAction("Открыть", () -> client.setScreen(new WardrobeScreen(this))));
        mod(p, "Свой тотем", null, null).sets.add(new OAction("Нарисовать", () -> client.setScreen(new TotemEditorScreen(this))));
        mod(p, "Арбалет (AWP)", null, null).sets.add(new OModels("AWP", AWP_IMG, AWP_NAMES, false, () -> c.awpSkin, v -> c.awpSkin = v));
        mod(p, "Лук (AK-47)", null, null).sets.add(new OModels("AK", AK_IMG, AK_NAMES, false, () -> c.akSkin, v -> c.akSkin = v));
        panels.add(p);

        p = new Panel("Мир", 5);
        mod(p, "Низкий огонь", () -> c.lowFire, v -> c.lowFire = v);
        mod(p, "Низкий щит", () -> c.lowShield, v -> c.lowShield = v);
        mod(p, "Вид из противогаза", () -> c.maskView, v -> c.maskView = v);
        mod(p, "Живые облака", () -> c.liveClouds, v -> c.liveClouds = v);
        mod(p, "Атмосфера", null, null).sets.add(new OCycle("Сезон", Ambience.NAMES, () -> c.ambience, v -> c.ambience = v));
        mod(p, "Fullbright", () -> c.fullbright, v -> c.fullbright = v);
        mod(p, "Зум (клавиша C)", () -> c.zoomOn, v -> c.zoomOn = v)
                .sets.add(new OSlider("FOV", 30, 70, () -> c.zoomFov, v -> c.zoomFov = v));
        mod(p, "Своё время", () -> c.fixTime, v -> c.fixTime = v)
                .sets.add(new OSlider("Час", 0, 23, () -> c.timeHour, v -> c.timeHour = v));
        Module sky = mod(p, "Небо", null, null);
        sky.sets.add(new OSky());
        sky.open = true;
        panels.add(p);

        p = new Panel("Тема", 6);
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
        Module ui = mod(p, "Интерфейс", null, null);
        ui.sets.add(new OToggle("Инвентарь как в Rust", () -> c.rustUi, v -> c.rustUi = v));
        ui.sets.add(new OToggle("Своё главное меню", () -> c.customTitle, v -> c.customTitle = v));
        ui.sets.add(new OToggle("Пауза как в Rust", () -> c.rustPause, v -> c.rustPause = v));
        ui.sets.add(new OToggle("Меню-карточки", () -> c.cardMenu, v -> c.cardMenu = v));
        ui.sets.add(new OToggle("Чёрно-белый", () -> c.uiMono, v -> c.uiMono = v));
        ui.sets.add(new OToggle("Шрифт Roboto", () -> c.uiFont, v -> c.uiFont = v));
        ui.sets.add(new OToggle("Фон-гифка", () -> c.uiGif, v -> c.uiGif = v));
        ui.sets.add(new OSlider("Затемнение %", 0, 80, () -> c.uiDim, v -> c.uiDim = v));
        th.open = true;
        panels.add(p);
    }

    private static void applyPreset(PvpConfig c, int v) {
        c.viewPreset = v;
        if (v == 0) return;
        c.viewModel = true;
        c.vmX = 0; c.vmY = 0; c.vmZ = 0; c.vmRot = 0; c.vmScale = 100;
        if (v == 2) { c.vmX = -6; c.vmY = -2; c.vmZ = 4; c.vmRot = -8; c.vmScale = 110; }
        if (v == 3) { c.vmX = -3; c.vmY = -6; c.vmScale = 100; c.gunPitch = 0; }
        if (v == 1) c.viewModel = false;
    }

    // ---------- раскладка ----------
    @Override
    protected void init() {
        PvpConfig c = PvpConfig.INSTANCE;
        int cx = 6, cy = 18;
        for (int i = 0; i < 7; i++) {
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
        if (c.uiGif) {
            int f = (int) ((System.currentTimeMillis() / 60) % FRAMES);
            float want = (float) width / height, have = BG_W / (float) BG_H;
            int rw = BG_W, rh = BG_H;
            if (want >= have) rh = Math.round(BG_W / want);
            else rw = Math.round(BG_H * want);
            if (c.tintGif) g.setShaderColor(Ui.r(), Ui.g(), Ui.b(), 1f);
            g.drawTexture(BG[f], 0, 0, width, height, (BG_W - rw) / 2f, (BG_H - rh) / 2f, rw, rh, BG_W, BG_H);
            g.setShaderColor(1f, 1f, 1f, 1f);
        }
        if (c.uiDim > 0) g.fill(0, 0, width, height, ((int) (c.uiDim * 2.55f) << 24));
        if (!c.cardMenu) g.drawCenteredTextWithShadow(textRenderer, Ui.t("PvP Visuals  -  ЛКМ: вкл/выкл, ПКМ: настройки, колесо: прокрутка"), width / 2, 4, 0xFFFFFFFF);

        if (c.cardMenu) {
            renderCards(g, mx, my);
            return;
        }

        for (Panel p : panels) {
            clampScroll(p);
            int x = c.panelX[p.idx], y = c.panelY[p.idx];
            boolean collapsed = c.panelCollapsed[p.idx];
            int vis = collapsed ? 0 : visH(p);
            g.fillGradient(x, y, x + PW, y + HEAD, Ui.shade(0.6f, 0xF0), Ui.shade(0.25f, 0xF0));
            g.drawText(textRenderer, Ui.t(p.title), x + 5, y + 3, 0xFFFFFFFF, true);
            g.drawText(textRenderer, Ui.t(collapsed ? "+" : "-"), x + PW - 10, y + 3, 0xFFFFFFFF, true);
            if (!collapsed) {
                g.fill(x, y + HEAD, x + PW, y + HEAD + vis, 0xB0000000);
                final int top = y + HEAD, bot = y + HEAD + vis;
                g.enableScissor(x, top, x + PW, bot);
                walk(p, (m, s, rx, ry, rw2, rh2) -> {
                    if (ry + rh2 < top || ry > bot) return false;
                    boolean hover = in(mx, my, rx, ry, rw2, rh2) && my >= top && my < bot;
                    if (s == null) {
                        g.fill(rx + 2, ry, rx + rw2 - 2, ry + ROW - 1, hover ? 0x50FFFFFF : 0x28FFFFFF);
                        if (m.on != null) {
                            Hud.border(g, rx + 5, ry + 2, 8, 8, Ui.argb(0xFF));
                            if (m.on.getAsBoolean()) g.fill(rx + 7, ry + 4, rx + 11, ry + 8, Ui.argb(0xFF));
                        }
                        int tx = m.on != null ? rx + 17 : rx + 6;
                        g.drawText(textRenderer, Ui.t(Ui.fit(textRenderer, m.name, rw2 - 36)), tx, ry + 2,
                                (m.on != null && !m.on.getAsBoolean()) ? 0xFF9AA3B0 : 0xFFFFFFFF, true);
                        if (!m.sets.isEmpty()) g.drawText(textRenderer, Ui.t(m.open ? "-" : "+"), rx + rw2 - 12, ry + 2, 0xFFCFD6E0, true);
                    } else {
                        s.draw(g, textRenderer, rx, ry, rw2, hover);
                    }
                    return false;
                });
                g.disableScissor();
                Hud.border(g, x, y, PW, HEAD + vis, Ui.argb(0xFF));
            } else {
                Hud.border(g, x, y, PW, HEAD, Ui.argb(0xFF));
            }
        }
    }

    // ---------- меню карточками ----------
    private static final int SIDE = 74, CARD_H = 34;
    private int cat = 0, cardScroll = 0;
    private Module detail;

    private Panel category() {
        for (Panel p : panels) if (p.idx == cat) return p;
        return panels.get(0);
    }

    private int previewW() {
        return width > 320 ? 86 : 0;
    }

    private int areaW() {
        return width - SIDE - previewW() - 16;
    }

    private int cols() {
        return Math.max(1, areaW() / 92);
    }

    private final long openedAt = System.currentTimeMillis();
    private long lastFrame = System.currentTimeMillis();
    private float catY = -1f;
    private int shownCat = -1;
    private Module shownDetail;
    private long pageAt = 0;
    private final java.util.Map<Module, float[]> anim = new java.util.HashMap<>();

    private static void round(DrawContext g, int x, int y, int w, int h, int col) {
        g.fill(x + 3, y, x + w - 3, y + 1, col);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, col);
        g.fill(x, y + 3, x + w, y + h - 3, col);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, col);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, col);
    }

    private static int mix(int a, int b, float k) {
        int out = 0;
        for (int sh = 0; sh < 32; sh += 8) {
            int va = (a >>> sh) & 255, vb = (b >>> sh) & 255;
            out |= (int) (va + (vb - va) * k) << sh;
        }
        return out;
    }

    private static float ease(float k) {
        k = Math.max(0f, Math.min(1f, k));
        return 1f - (1f - k) * (1f - k) * (1f - k);
    }

    /** Значок для пункта меню по его названию. */
    private static net.minecraft.item.Item iconFor(String name) {
        if (name.equals("HUD") || name.toLowerCase().contains("hud")) return net.minecraft.item.Items.PAINTING;
        if (name.equals("Удар") || name.toLowerCase().contains("удар")) return net.minecraft.item.Items.IRON_SWORD;
        if (name.equals("Метка") || name.toLowerCase().contains("метка")) return net.minecraft.item.Items.ENDER_EYE;
        if (name.equals("Оружие") || name.toLowerCase().contains("оружие")) return net.minecraft.item.Items.CROSSBOW;
        if (name.equals("Модели") || name.toLowerCase().contains("модели")) return net.minecraft.item.Items.ARMOR_STAND;
        if (name.equals("Мир") || name.toLowerCase().contains("мир")) return net.minecraft.item.Items.GRASS_BLOCK;
        if (name.equals("Тема") || name.toLowerCase().contains("тема")) return net.minecraft.item.Items.PINK_DYE;
        if (name.equals("HP") || name.toLowerCase().contains("hp")) return net.minecraft.item.Items.GLISTERING_MELON_SLICE;
        if (name.equals("Броня") || name.toLowerCase().contains("броня")) return net.minecraft.item.Items.IRON_CHESTPLATE;
        if (name.equals("Статистика") || name.toLowerCase().contains("статистика")) return net.minecraft.item.Items.BOOK;
        if (name.equals("Инфо") || name.toLowerCase().contains("инфо")) return net.minecraft.item.Items.PAPER;
        if (name.equals("модель") || name.toLowerCase().contains("модель")) return net.minecraft.item.Items.PLAYER_HEAD;
        if (name.equals("зелий") || name.toLowerCase().contains("зелий")) return net.minecraft.item.Items.POTION;
        if (name.equals("Клавиши") || name.toLowerCase().contains("клавиши")) return net.minecraft.item.Items.STONE_BUTTON;
        if (name.equals("Rust") || name.toLowerCase().contains("rust")) return net.minecraft.item.Items.REDSTONE;
        if (name.equals("карта") || name.toLowerCase().contains("карта")) return net.minecraft.item.Items.FILLED_MAP;
        if (name.equals("Числа") || name.toLowerCase().contains("числа")) return net.minecraft.item.Items.NAME_TAG;
        if (name.equals("Макет") || name.toLowerCase().contains("макет")) return net.minecraft.item.Items.ITEM_FRAME;
        if (name.equals("Частицы") || name.toLowerCase().contains("частицы")) return net.minecraft.item.Items.BLAZE_POWDER;
        if (name.equals("убийств") || name.toLowerCase().contains("убийств")) return net.minecraft.item.Items.WITHER_SKELETON_SKULL;
        if (name.equals("Монолит") || name.toLowerCase().contains("монолит")) return net.minecraft.item.Items.OBSIDIAN;
        if (name.equals("Вспышка") || name.toLowerCase().contains("вспышка")) return net.minecraft.item.Items.GLOWSTONE_DUST;
        if (name.equals("Цвет") || name.toLowerCase().contains("цвет")) return net.minecraft.item.Items.RED_DYE;
        if (name.equals("Звук") || name.toLowerCase().contains("звук")) return net.minecraft.item.Items.NOTE_BLOCK;
        if (name.equals("попадания") || name.toLowerCase().contains("попадания")) return net.minecraft.item.Items.TARGET;
        if (name.equals("Крыл") || name.toLowerCase().contains("крыл")) return net.minecraft.item.Items.ELYTRA;
        if (name.equals("Плащ") || name.toLowerCase().contains("плащ")) return net.minecraft.item.Items.RED_BANNER;
        if (name.equals("Питомец") || name.toLowerCase().contains("питомец")) return net.minecraft.item.Items.SLIME_BALL;
        if (name.equals("голову") || name.toLowerCase().contains("голову")) return net.minecraft.item.Items.GOLDEN_HELMET;
        if (name.equals("Круг") || name.toLowerCase().contains("круг")) return net.minecraft.item.Items.HEART_OF_THE_SEA;
        if (name.equals("цели") || name.toLowerCase().contains("цели")) return net.minecraft.item.Items.SPYGLASS;
        if (name.equals("Аура") || name.toLowerCase().contains("аура")) return net.minecraft.item.Items.NETHER_STAR;
        if (name.equals("Анимац") || name.toLowerCase().contains("анимац")) return net.minecraft.item.Items.FEATHER;
        if (name.equals("спиной") || name.toLowerCase().contains("спиной")) return net.minecraft.item.Items.SHIELD;
        if (name.equals("Перезаряд") || name.toLowerCase().contains("перезаряд")) return net.minecraft.item.Items.ARROW;
        if (name.equals("Винтовки") || name.toLowerCase().contains("винтовки")) return net.minecraft.item.Items.BOW;
        if (name.equals("Арбалет") || name.toLowerCase().contains("арбалет")) return net.minecraft.item.Items.CROSSBOW;
        if (name.equals("Лук") || name.toLowerCase().contains("лук")) return net.minecraft.item.Items.BOW;
        if (name.equals("меч") || name.toLowerCase().contains("меч")) return net.minecraft.item.Items.NETHERITE_SWORD;
        if (name.equals("тотем") || name.toLowerCase().contains("тотем")) return net.minecraft.item.Items.TOTEM_OF_UNDYING;
        if (name.equals("Гардероб") || name.toLowerCase().contains("гардероб")) return net.minecraft.item.Items.CHEST;
        if (name.equals("облака") || name.toLowerCase().contains("облака")) return net.minecraft.item.Items.WHITE_WOOL;
        if (name.equals("Атмосфера") || name.toLowerCase().contains("атмосфера")) return net.minecraft.item.Items.SNOWBALL;
        if (name.equals("огонь") || name.toLowerCase().contains("огонь")) return net.minecraft.item.Items.FLINT_AND_STEEL;
        if (name.equals("щит") || name.toLowerCase().contains("щит")) return net.minecraft.item.Items.SHIELD;
        if (name.equals("Небо") || name.toLowerCase().contains("небо")) return net.minecraft.item.Items.BLUE_STAINED_GLASS;
        if (name.equals("Fullbright") || name.toLowerCase().contains("fullbright")) return net.minecraft.item.Items.TORCH;
        if (name.equals("Зум") || name.toLowerCase().contains("зум")) return net.minecraft.item.Items.SPYGLASS;
        if (name.equals("время") || name.toLowerCase().contains("время")) return net.minecraft.item.Items.CLOCK;
        return net.minecraft.item.Items.COMPASS;
    }

    private void renderCards(DrawContext g, int mx, int my) {
        long now = System.currentTimeMillis();
        float step = Math.min(1f, (now - lastFrame) / 90f);
        lastFrame = now;
        if (shownCat != cat || shownDetail != detail) {
            shownCat = cat;
            shownDetail = detail;
            pageAt = now;
        }
        float open = ease((now - openedAt) / 220f);
        float scale = 0.9f + 0.1f * open;
        g.getMatrices().push();
        g.getMatrices().translate(width / 2f * (1 - scale), height / 2f * (1 - scale), 0f);
        g.getMatrices().scale(scale, scale, 1f);

        g.fillGradient(0, 0, width, height, 0x90080A14, 0xC0150B26);
        for (int i = 0; i < 28; i++) {
            int px = (int) ((i * 97 + now / (30 + i % 7 * 9)) % (width + 10));
            int py = (int) (height - (i * 53 + now / (22 + i % 5 * 11)) % (height + 10));
            g.fill(px, py, px + 1 + i % 2, py + 1 + i % 2, Ui.argb(0x70));
        }
        round(g, 3, 3, width - 6, height - 6, Ui.argb(0x90));
        round(g, 4, 4, width - 8, height - 8, 0xEC10121C);
        round(g, 8, 24, SIDE - 4, height - 32, 0xFF171A27);
        g.drawText(textRenderer, Ui.t("PvP Visuals"), 11, 11, 0xFFFFFFFF, true);
        float target = 26 + cat * 18;
        catY = catY < 0 ? target : catY + (target - catY) * step;
        round(g, 10, Math.round(catY), SIDE - 8, 16, Ui.shade(0.55f, 0xFF));
        g.fill(10, Math.round(catY) + 3, 12, Math.round(catY) + 13, Ui.argb(0xFF));
        for (Panel pn : panels) {
            g.getMatrices().push();
            g.getMatrices().translate(14f, 28f + pn.idx * 18, 0f);
            g.getMatrices().scale(0.75f, 0.75f, 1f);
            g.drawItem(new net.minecraft.item.ItemStack(iconFor(pn.title)), 0, 0);
            g.getMatrices().pop();
            g.drawText(textRenderer, Ui.t(pn.title), 29, 30 + pn.idx * 18, 0xFFFFFFFF, true);
        }

        int x0 = SIDE + 8;
        Panel p = category();
        g.drawText(textRenderer, Ui.t(detail == null ? p.title : "< " + detail.name), x0, 11, 0xFFFFFFFF, true);
        g.enableScissor(x0 - 2, 24, x0 + areaW(), height - 8);
        if (detail == null) {
            int cw = areaW() / cols();
            for (int i = 0; i < p.mods.size(); i++) {
                Module m = p.mods.get(i);
                float in = ease((now - pageAt - i * 25) / 200f);
                int x = x0 + (i % cols()) * cw, y = 26 + (i / cols()) * (CARD_H + 4) - cardScroll;
                boolean on = m.on != null && m.on.getAsBoolean();
                boolean hover = in(mx, my, x, y, cw - 4, CARD_H);
                float[] v = anim.computeIfAbsent(m, k -> new float[2]);
                v[0] += ((hover ? 1f : 0f) - v[0]) * step;
                v[1] += ((on ? 1f : 0f) - v[1]) * step;
                int dy = y + Math.round((1 - in) * 14 - v[0] * 2);
                if (in <= 0f) continue;
                round(g, x, dy, cw - 4, CARD_H, mix(mix(0xFF1B1F2E, Ui.shade(0.32f, 0xFF), v[1]), 0xFF4A5270, v[0] * 0.45f));
                g.drawText(textRenderer, Ui.t(Ui.fit(textRenderer, m.name, cw - 30)), x + 5, dy + 5, 0xFFFFFFFF, true);
                g.drawItem(new net.minecraft.item.ItemStack(iconFor(m.name)), x + cw - 24, dy + 2);
                if (m.on != null) {
                    int sx = x + 5, sy = dy + 21;
                    round(g, sx, sy, 20, 9, mix(0xFF3A4054, Ui.argb(0xFF), v[1]));
                    int knob = sx + 1 + Math.round(11 * v[1]);
                    round(g, knob, sy + 1, 7, 7, on ? 0xFF10131C : 0xFFFFFFFF);
                }
                if (!m.sets.isEmpty()) g.drawText(textRenderer, Ui.t("Настр."), x + cw - 40, dy + 21, 0xFFE4E8EE, true);
            }
        } else {
            int w = Math.min(160, areaW() - 4), y = 26 - cardScroll;
            int slide = Math.round((1 - ease((now - pageAt) / 200f)) * 30);
            for (Opt s : detail.sets) {
                s.draw(g, textRenderer, x0 + slide, y, w, in(mx, my, x0, y, w, s.h()));
                y += s.h() + 2;
            }
        }
        g.disableScissor();
        if (previewW() > 0 && client.player != null) {
            int cx = width - previewW() / 2 - 6;
            round(g, width - previewW() - 8, 24, previewW(), height - 60, 0x50202428);
            net.minecraft.client.gui.screen.ingame.InventoryScreen.drawEntity(g, cx, height - 44,
                    Math.min(60, height / 4), cx - mx, height / 2f - my, client.player);
        }
        round(g, width - 80, height - 30, 68, 18, in(mx, my, width - 80, height - 30, 68, 18) ? Ui.argb(0xFF) : Ui.shade(0.65f, 0xFF));
        g.drawText(textRenderer, Ui.t("Готово"), width - 64, height - 25, 0xFFFFFFFF, true);
        g.getMatrices().pop();
    }

    private void clickCards(double mx, double my, int button) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (in(mx, my, width - 80, height - 30, 68, 18)) {
            close();
            return;
        }
        for (Panel p : panels) {
            if (in(mx, my, 8, 26 + p.idx * 18, SIDE - 8, 16)) {
                cat = p.idx;
                detail = null;
                cardScroll = 0;
                return;
            }
        }
        int x0 = SIDE + 8;
        if (detail != null && my < 24 && mx >= x0) {
            detail = null;
            cardScroll = 0;
            return;
        }
        if (my < 24 || my > height - 8 || mx < x0 || mx >= x0 + areaW()) return;
        if (detail == null) {
            Panel p = category();
            int cw = areaW() / cols();
            for (int i = 0; i < p.mods.size(); i++) {
                Module m = p.mods.get(i);
                int x = x0 + (i % cols()) * cw, y = 26 + (i / cols()) * (CARD_H + 4) - cardScroll;
                if (!in(mx, my, x, y, cw - 4, CARD_H)) continue;
                boolean settings = !m.sets.isEmpty()
                        && (button == 1 || m.on == null || (mx > x + cw - 46 && my > y + 17));
                if (settings) {
                    detail = m;
                    cardScroll = 0;
                } else if (m.on != null) {
                    m.setOn.accept(!m.on.getAsBoolean());
                }
                PvpConfig.save();
                return;
            }
        } else {
            int w = Math.min(160, areaW() - 4), y = 26 - cardScroll;
            for (Opt s : detail.sets) {
                if (in(mx, my, x0, y, w, s.h())) {
                    s.click((int) mx - x0, (int) my - y, button);
                    if (s.slider()) {
                        dragOpt = s;
                        dragSX = x0;
                        dragSW = w;
                    }
                    PvpConfig.save();
                    return;
                }
                y += s.h() + 2;
            }
        }
    }

    private void scrollCards(double amount) {
        int total = 0;
        if (detail == null) {
            total = ((category().mods.size() + cols() - 1) / cols()) * (CARD_H + 4);
        } else {
            for (Opt s : detail.sets) total += s.h() + 2;
        }
        cardScroll = Math.max(0, Math.min(cardScroll - (int) (amount * 20), Math.max(0, total - (height - 40))));
    }

    // ---------- мышь ----------
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (c.cardMenu) {
            clickCards(mx, my, button);
            return true;
        }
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
        if (c.cardMenu) {
            scrollCards(amount);
            return true;
        }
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
