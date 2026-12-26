package com.pvpvisuals;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Каталог моделей как в моде из видео: категории слева, плитки по центру, превью справа и кнопка «Готово». */
public class CatalogScreen extends Screen {
    private static final String[] CATS = {"Незеритовый меч", "Алмазный меч", "Железный меч", "Каменный меч",
            "Золотой меч", "Деревянный меч", "Арбалет (AWP)", "Лук (AK-47)", "Крылья", "Небо", "Цвет темы", "Шрифт",
            "Модули (настройки)"};
    private static final String[] SWORD_NAMES = {"Меч Гатса", "Frostmourne", "Готический", "Изогнутый", "С цепью", "Багровый"};
    private static final String[] AWP_NAMES = {"Genesis", "Белая", "Молния", "CS2"};
    private static final String[] AK_NAMES = {"Граффити", "Case Hardened", "Белый", "Rust"};
    private static final String[] WING_NAMES = {"Нет", "Дракон", "Ангел", "Летучая мышь", "Лёд"};
    private static final String[] FONT_NAMES = {"Roboto (Android)", "Minecraft"};
    private static final Identifier[] SWORD_IMG = new Identifier[6];
    private static final Identifier[] AWP_IMG = new Identifier[4];
    private static final Identifier[] AK_IMG = new Identifier[4];
    private static final Identifier[] WING_IMG = new Identifier[5];
    private static final Identifier[] SKY_IMG = new Identifier[6];

    static {
        for (int i = 0; i < 6; i++) SWORD_IMG[i] = new Identifier("pvpvisuals", "textures/gui/models/sword_" + i + ".png");
        for (int i = 0; i < 4; i++) {
            AWP_IMG[i] = new Identifier("pvpvisuals", "textures/gui/models/awp_" + i + ".png");
            AK_IMG[i] = new Identifier("pvpvisuals", "textures/gui/models/ak_" + i + ".png");
        }
        for (int i = 0; i < 5; i++) WING_IMG[i] = new Identifier("pvpvisuals", "textures/gui/models/wings_" + i + ".png");
        for (int i = 1; i < 6; i++) SKY_IMG[i] = new Identifier("pvpvisuals", "textures/sky/prev" + i + ".png");
    }

    private final Screen parent;
    private int cat = 0;
    private int wx, wy, ww, wh, sideW = 98, prevW = 104, rowH = 12;

    public CatalogScreen(Screen parent) {
        super(Text.literal("PvP Visuals"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        ww = Math.min(width - 8, 430);
        wh = Math.min(height - 8, 250);
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;
        rowH = Math.max(9, Math.min(13, (wh - 30) / CATS.length));
    }

    // ---------- данные категорий ----------
    private int count() {
        if (cat <= 5) return 6;
        switch (cat) {
            case 6: case 7: return 4;
            case 8: return 5;
            case 9: return 6;
            case 10: return PvpConfig.THEME_RGB.length;
            case 11: return 2;
            default: return 0;
        }
    }

    private int selected() {
        PvpConfig c = PvpConfig.INSTANCE;
        if (cat <= 5) return c.swordModel[cat];
        switch (cat) {
            case 6: return c.awpSkin;
            case 7: return c.akSkin;
            case 8: return c.wings;
            case 9: return c.skyPreset;
            case 10:
                for (int i = 0; i < PvpConfig.THEME_RGB.length; i++) if (PvpConfig.THEME_RGB[i] == (c.themeRGB & 0xFFFFFF)) return i;
                return -1;
            case 11: return c.uiFont ? 0 : 1;
            default: return -1;
        }
    }

    private void select(int i) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (cat <= 5) c.swordModel[cat] = i;
        else if (cat == 6) c.awpSkin = i;
        else if (cat == 7) c.akSkin = i;
        else if (cat == 8) c.wings = i;
        else if (cat == 9) c.skyPreset = i;
        else if (cat == 10) c.themeRGB = PvpConfig.THEME_RGB[i];
        else if (cat == 11) c.uiFont = i == 0;
        PvpConfig.save();
    }

    private String name(int i) {
        if (i < 0) return "Свой цвет";
        if (cat <= 5) return SWORD_NAMES[i];
        switch (cat) {
            case 6: return AWP_NAMES[i];
            case 7: return AK_NAMES[i];
            case 8: return WING_NAMES[i];
            case 9: return PvpConfig.SKY_NAMES[i];
            case 10: return PvpConfig.THEME_NAMES[i];
            case 11: return FONT_NAMES[i];
            default: return "";
        }
    }

    // ---------- отрисовка картинок ----------
    private static void img(DrawContext g, Identifier id, int iw, int ih, int x, int y, int w, int h) {
        float sc = Math.min(w / (float) iw, h / (float) ih);
        int dw = Math.max(1, (int) (iw * sc)), dh = Math.max(1, (int) (ih * sc));
        g.drawTexture(id, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, 0f, 0f, iw, ih, iw, ih);
    }

    private void drawItem(DrawContext g, TextRenderer tr, int i, int x, int y, int w, int h) {
        if (cat <= 5) img(g, SWORD_IMG[i], 36, 44, x, y, w, h);
        else if (cat == 6) img(g, AWP_IMG[i], 36, 20, x, y, w, h);
        else if (cat == 7) img(g, AK_IMG[i], 36, 20, x, y, w, h);
        else if (cat == 8) img(g, WING_IMG[i], 36, 36, x, y, w, h);
        else if (cat == 9) {
            if (i == 0) g.fillGradient(x, y, x + w, y + h, 0xFF5B96E0, 0xFFBFE0FF);
            else img(g, SKY_IMG[i], 72, 40, x, y, w, h);
        } else if (cat == 10) g.fill(x, y, x + w, y + h, 0xFF000000 | PvpConfig.THEME_RGB[i]);
        else if (cat == 11) {
            String s = "Aa";
            Text tx = i == 0 ? Ui.t(s) : Text.literal(s);
            g.drawText(tr, tx, x + (w - tr.getWidth(tx)) / 2, y + h / 2 - 4, 0xFFFFFFFF, true);
        }
    }

    private int gx() {
        return wx + sideW + 6;
    }

    private int gridW() {
        return ww - sideW - prevW - 18;
    }

    private int cols() {
        return Math.max(1, gridW() / 44);
    }

    // ---------- рендер ----------
    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        PvpConfig c = PvpConfig.INSTANCE;
        g.fill(0, 0, width, height, 0x38000000);
        g.fill(wx, wy, wx + ww, wy + wh, 0xC0262A30);
        Hud.border(g, wx, wy, ww, wh, 0x88FFFFFF);
        g.drawText(textRenderer, Ui.t("PvP Visuals"), wx + 8, wy + 6, 0xFFFFFFFF, true);

        // категории
        for (int i = 0; i < CATS.length; i++) {
            int ry = wy + 20 + i * rowH;
            boolean act = i == cat, hov = mx >= wx + 4 && mx < wx + sideW && my >= ry && my < ry + rowH;
            if (act) g.fill(wx + 4, ry, wx + sideW - 2, ry + rowH - 1, Ui.argb(0x55));
            else if (hov) g.fill(wx + 4, ry, wx + sideW - 2, ry + rowH - 1, 0x30FFFFFF);
            g.drawText(textRenderer, Ui.t(Ui.fit(textRenderer, CATS[i], sideW - 14)), wx + 8, ry + (rowH - 8) / 2,
                    act ? 0xFFFFFFFF : 0xFFC0C6D0, true);
        }
        g.fill(wx + sideW, wy + 4, wx + sideW + 1, wy + wh - 4, 0x33FFFFFF);

        // плитки
        int n = count(), cols = cols(), sel = selected(), hover = -1;
        g.drawText(textRenderer, Ui.t(CATS[cat]), gx(), wy + 6, 0xFFFFFFFF, true);
        for (int i = 0; i < n; i++) {
            int tx = gx() + (i % cols) * 44, ty = wy + 22 + (i / cols) * 44;
            boolean hv = mx >= tx && mx < tx + 40 && my >= ty && my < ty + 40;
            if (hv) hover = i;
            g.fill(tx, ty, tx + 40, ty + 40, hv ? 0x66FFFFFF : 0x44000000);
            drawItem(g, textRenderer, i, tx + 2, ty + 2, 36, 36);
            Hud.border(g, tx, ty, 40, 40, i == sel ? Ui.argb(0xFF) : 0x44FFFFFF);
            if (i == sel) Hud.border(g, tx + 1, ty + 1, 38, 38, Ui.argb(0xAA));
        }
        if (n == 0) g.drawText(textRenderer, Ui.t("Нажми, чтобы открыть список модулей"), gx(), wy + 30, 0xFFC0C6D0, true);

        // превью справа
        int px = wx + ww - prevW - 6;
        g.fill(px, wy + 6, px + prevW, wy + wh - 6, 0x44000000);
        Hud.border(g, px, wy + 6, prevW, wh - 6 - 6, 0x44FFFFFF);
        int show = hover >= 0 ? hover : sel;
        if (show >= 0 && n > 0) {
            drawItem(g, textRenderer, show, px + 6, wy + 14, prevW - 12, wh - 86);
            String nm = name(show);
            g.drawText(textRenderer, Ui.t(Ui.fit(textRenderer, nm, prevW - 8)), px + (prevW - textRenderer.getWidth(Ui.t(Ui.fit(textRenderer, nm, prevW - 8)))) / 2, wy + wh - 62, 0xFFFFFFFF, true);
            String sub = show == sel ? "Выбрано" : "Нажми, чтобы выбрать";
            g.drawText(textRenderer, Ui.t(sub), px + (prevW - textRenderer.getWidth(Ui.t(sub))) / 2, wy + wh - 50, show == sel ? 0xFF7CFFA0 : 0xFFB0B6C0, true);
        }
        int bx = px + 8, by = wy + wh - 32, bw = prevW - 16;
        boolean hb = mx >= bx && mx < bx + bw && my >= by && my < by + 18;
        g.fill(bx, by, bx + bw, by + 18, hb ? 0xFF3FBF6A : 0xFF2F9F55);
        String ok = "Готово";
        g.drawText(textRenderer, Ui.t(ok), bx + (bw - textRenderer.getWidth(Ui.t(ok))) / 2, by + 5, 0xFFFFFFFF, true);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int i = 0; i < CATS.length; i++) {
                int ry = wy + 20 + i * rowH;
                if (mx >= wx + 4 && mx < wx + sideW && my >= ry && my < ry + rowH) {
                    if (i == CATS.length - 1) client.setScreen(new ConfigScreen(this));
                    else cat = i;
                    return true;
                }
            }
            int n = count(), cols = cols();
            for (int i = 0; i < n; i++) {
                int tx = gx() + (i % cols) * 44, ty = wy + 22 + (i / cols) * 44;
                if (mx >= tx && mx < tx + 40 && my >= ty && my < ty + 40) {
                    select(i);
                    return true;
                }
            }
            int px = wx + ww - prevW - 6, bx = px + 8, by = wy + wh - 32, bw = prevW - 16;
            if (mx >= bx && mx < bx + bw && my >= by && my < by + 18) {
                close();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void close() {
        PvpConfig.save();
        client.setScreen(parent);
    }
}
