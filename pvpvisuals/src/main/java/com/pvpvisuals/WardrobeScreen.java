package com.pvpvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

/** Гардероб: выбираешь карточку и сразу видишь результат. */
public class WardrobeScreen extends TileScreen {
    private static final String[] CATS = {"Ножи и мечи", "Топоры", "Головные", "Плащи", "Питомцы", "Убийство", "Калаш", "AWP", "Тотем"};
    private static final String[] GUNS = {"Скин 1", "Скин 2", "Скин 3", "Скин 4", "Неон", "Лава", "Камуфляж", "Золото", "Metro"};
    private static final String[] AXES = {"Обычный", "Томагавк", "Спасатель"};
    private final Screen parent;
    private int cat = 0;

    public WardrobeScreen(Screen parent) {
        super("Гардероб");
        this.parent = parent;
    }

    private String[] names() {
        return switch (cat) {
            case 0 -> new String[]{"Меч 1", "Меч 2", "Меч 3", "Меч 4", "Меч 5", "Меч 6", "Керамбит", "Бабочка", "M9", "Мятежник", "Ямато"};
            case 1 -> AXES;
            case 2 -> CapePetRenderer.HATS;
            case 3 -> CapePetRenderer.CAPES;
            case 4 -> CapePetRenderer.PETS;
            case 5 -> KillFx.NAMES;
            case 6, 7 -> GUNS;
            default -> TotemSkins.NAMES;
        };
    }

    private int selected() {
        PvpConfig c = PvpConfig.INSTANCE;
        return switch (cat) {
            case 0 -> c.swordModel[0];
            case 1 -> c.axeModel;
            case 2 -> c.hat;
            case 3 -> c.cape;
            case 4 -> c.pet;
            case 5 -> c.killStyle;
            case 6 -> c.akSkin;
            case 7 -> c.awpSkin;
            default -> {
                for (int i = 0; i < TotemSkins.NAMES.length; i++) {
                    if (java.util.Arrays.equals(Totem.pixels(), TotemSkins.pixels(i))) yield i;
                }
                yield -1;
            }
        };
    }

    private void pick(int i) {
        PvpConfig c = PvpConfig.INSTANCE;
        switch (cat) {
            case 0 -> java.util.Arrays.fill(c.swordModel, i);
            case 1 -> c.axeModel = i;
            case 2 -> c.hat = i;
            case 3 -> c.cape = i;
            case 4 -> c.pet = i;
            case 5 -> c.killStyle = i;
            case 6 -> c.akSkin = i;
            case 7 -> c.awpSkin = i;
            default -> c.totemPixels = TotemSkins.pixels(i);
        }
        PvpConfig.save();
    }

    @Override
    protected void init() {
        buttons.clear();
        int h = Math.max(10, Math.min(20, (height - 40) / (CATS.length + 1) - 2));
        for (int i = 0; i < CATS.length; i++) {
            final int k = i;
            buttons.add(new Btn(CATS[i], 8, 24 + i * (h + 2), 76, h, () -> cat = k));
        }
        buttons.add(new Btn("Готово", 8, height - 22, 76, 18, this::close));
    }

    private int cols() {
        return Math.max(2, (width - 92 - 100) / 62);
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        backdrop(g, 0xF00A0B14, 0xF0181028);
        g.drawTextWithShadow(textRenderer, Ui.t("Гардероб — " + CATS[cat]), 10, 10, 0xFFFFFFFF);
        String[] names = names();
        for (int i = 0; i < names.length; i++) {
            int x = 92 + (i % cols()) * 62, y = 26 + (i / cols()) * 56;
            boolean on = selected() == i;
            boolean over = mx >= x && mx < x + 58 && my >= y && my < y + 52;
            g.fill(x, y, x + 58, y + 52, on ? Ui.shade(0.4f, 0xF0) : over ? 0xF0303650 : 0xE01A1E2E);
            if (on) Hud.border(g, x, y, 58, 52, Ui.argb(0xFF));
            icon(g, i, x + 29, y + 4);
            g.drawCenteredTextWithShadow(textRenderer, Ui.t(Ui.fit(textRenderer, names[i], 56)), x + 29, y + 41,
                    0xFFFFFFFF);
        }
        if (client.player != null) {
            float turn = (float) Math.sin(System.currentTimeMillis() / 900.0) * 60f;
            InventoryScreen.drawEntity(g, width - 50, height - 24, Math.min(58, height / 4), turn, -10f, client.player);
        }
        drawButtons(g, mx, my);
    }

    /** Картинка на карточке: настоящая модель или значок. */
    private void icon(DrawContext g, int i, int cx, int y) {
        if (cat == 0) {
            g.drawTexture(new Identifier("pvpvisuals", "textures/gui/models/sword_" + i + ".png"),
                    cx - 14, y, 0, 0, 28, 35, 28, 35);
            return;
        }
        if (cat == 6 || cat == 7) {
            g.drawTexture(new Identifier("pvpvisuals", "textures/gui/models/" + (cat == 6 ? "ak_" : "awp_") + i + ".png"),
                    cx - 26, y + 6, 0, 0, 52, 29, 52, 29);
            return;
        }
        if (cat == 8) {
            int[] p = TotemSkins.pixels(i);
            for (int k = 0; k < 256; k++) {
                if (p[k] == 0) continue;
                int x0 = cx - 16 + (k % 16) * 2, y0 = y + 3 + (k / 16) * 2;
                g.fill(x0, y0, x0 + 2, y0 + 2, p[k]);
            }
            return;
        }
        if (cat >= 2 && cat <= 5) {
            g.drawTexture(new Identifier("pvpvisuals", "textures/gui/icons/" + cat + "_" + i + ".png"),
                    cx - 16, y + 3, 0, 0, 32, 32, 32, 32);
            return;
        }
        ItemStack stack = switch (cat) {
            case 1 -> new ItemStack(Items.NETHERITE_AXE);
            case 2 -> new ItemStack(Items.GOLDEN_HELMET);
            case 3 -> new ItemStack(Items.ELYTRA);
            case 4 -> new ItemStack(Items.SLIME_BALL);
            default -> new ItemStack(Items.NETHER_STAR);
        };
        int old = PvpConfig.INSTANCE.axeModel;
        if (cat == 1) PvpConfig.INSTANCE.axeModel = i;
        g.getMatrices().push();
        g.getMatrices().translate(cx - 16f, y + 1f, 0f);
        g.getMatrices().scale(2f, 2f, 1f);
        if (i == 0 && cat != 1) {
            g.drawCenteredTextWithShadow(textRenderer, "—", 8, 4, 0xFF888888);
        } else {
            g.drawItem(stack, 0, 0);
        }
        g.getMatrices().pop();
        PvpConfig.INSTANCE.axeModel = old;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        for (int i = 0; i < names().length; i++) {
            int x = 92 + (i % cols()) * 62, y = 26 + (i / cols()) * 56;
            if (mx >= x && mx < x + 58 && my >= y && my < y + 52) {
                pick(i);
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() {
        PvpConfig.save();
        client.setScreen(parent);
    }
}
