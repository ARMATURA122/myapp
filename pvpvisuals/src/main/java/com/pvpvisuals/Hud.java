package com.pvpvisuals;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** Отрисовка HUD: блоки (цель, броня, статистика, инфо), урон, экранные эффекты. */
public final class Hud {
    public enum Block {
        TARGET("Цель"), ARMOR("Прочность брони"), STATS("Статистика"), INFO("Инфо");

        public final String title;

        Block(String title) {
            this.title = title;
        }
    }

    private Hud() {
    }

    public static int hpColor(float ratio) {
        return 0xFF000000 | MathHelper.hsvToRgb(MathHelper.clamp(ratio, 0f, 1f) * 0.33f, 0.85f, 1f);
    }

    public static void border(DrawContext g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    public static void render(DrawContext g, float tickDelta) {
        net.minecraft.client.gui.screen.Screen open = MinecraftClient.getInstance().currentScreen;
        if (open != null && !(open instanceof net.minecraft.client.gui.screen.ChatScreen)) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.options.hudHidden) return;
        PvpConfig c = PvpConfig.INSTANCE;
        int sw = g.getScaledWindowWidth();
        int sh = g.getScaledWindowHeight();

        screenEffects(g, p, c, sw, sh);

        float s = c.hudScale / 100f;
        int vw = (int) (sw / s);
        int vh = (int) (sh / s);
        MatrixStack m = g.getMatrices();
        m.push();
        m.scale(s, s, 1f);
        for (Block b : Block.values()) {
            if (!c.enabled(b)) continue;
            if (b == Block.TARGET && !State.targetVisible()) continue;
            int[] r = rect(b, mc, p, c, vw, vh, false);
            if (r == null) continue;
            draw(b, g, mc, p, c, r[0], r[1], false);
        }
        m.pop();

        if (c.hudModel) {
            // персонаж повторяет бег и удары игрока
            net.minecraft.client.gui.screen.ingame.InventoryScreen.drawEntity(g, sw - 98, sh / 2 + 34, 26, 0f, 0f, p);
        }
        if (c.miniMap) MiniMap.render(g, mc, p, 6, 68);
        if (c.hat == 5 && c.maskView && mc.options.getPerspective().isFirstPerson()) {
            // стёкла противогаза: тёмные края и рамка посередине
            for (int i = 0; i < 30; i++) {
                int a = (30 - i) * 8 << 24;
                g.fill(0, i * 2, sw, i * 2 + 2, a);
                g.fill(0, sh - i * 2 - 2, sw, sh - i * 2, a);
                g.fill(i * 3, 0, i * 3 + 3, sh, a);
                g.fill(sw - i * 3 - 3, 0, sw - i * 3, sh, a);
            }
        }
        if (Ambience.anomaly >= 0) {
            String det = "Аномалия: " + (int) Ambience.anomaly + " м";
            g.drawText(mc.textRenderer, Ui.t(det), sw / 2 - mc.textRenderer.getWidth(Ui.t(det)) / 2, 8,
                    Ambience.anomaly < 5 ? 0xFFFF4040 : 0xFF80FF60, true);
        }
        if (c.buffHud) drawBuffs(g, mc, p, sw);
        if (c.rustBars && !p.isCreative() && !p.isSpectator()) RustInventory.bars(g, sw - 156, sh - 46);
        if (c.keyHud) drawKeys(g, mc, sw - 70, sh / 2 - 10);
        if (c.hitMarker && State.tick - State.lastHitTick < 6) {
            for (int i = 4; i < 9; i++) {
                for (int dx = -1; dx <= 1; dx += 2) {
                    for (int dy = -1; dy <= 1; dy += 2) {
                        int hx = sw / 2 + dx * i, hy = sh / 2 + dy * i;
                        g.fill(hx, hy, hx + 1, hy + 1, 0xFFFFFFFF);
                    }
                }
            }
        }

        if (c.damageNumbers) drawPopups(g, mc, sw, sh);
    }

    private static void drawBuffs(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, int sw) {
        int y = 70;
        for (net.minecraft.entity.effect.StatusEffectInstance e : p.getStatusEffects()) {
            int sec = e.getDuration() / 20;
            String time = e.isInfinite() ? "∞" : String.format("%d:%02d", sec / 60, sec % 60);
            String line = e.getEffectType().getName().getString()
                    + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "") + "  " + time;
            int w = mc.textRenderer.getWidth(Ui.t(line));
            g.fill(sw - w - 10, y - 2, sw - 2, y + 10, 0x90000000);
            g.drawText(mc.textRenderer, Ui.t(line), sw - w - 6, y,
                    0xFF000000 | e.getEffectType().getColor(), true);
            y += 14;
        }
    }

    private static void key(DrawContext g, MinecraftClient mc, String label, boolean down, int x, int y, int w) {
        g.fill(x, y, x + w, y + 18, down ? 0xD0FFFFFF : 0x80000000);
        g.drawText(mc.textRenderer, Ui.t(label), x + (w - mc.textRenderer.getWidth(Ui.t(label))) / 2, y + 5,
                down ? 0xFF000000 : 0xFFFFFFFF, false);
    }

    private static void drawKeys(DrawContext g, MinecraftClient mc, int x, int y) {
        net.minecraft.client.option.GameOptions o = mc.options;
        key(g, mc, "W", o.forwardKey.isPressed(), x + 21, y, 18);
        key(g, mc, "A", o.leftKey.isPressed(), x + 1, y + 20, 18);
        key(g, mc, "S", o.backKey.isPressed(), x + 21, y + 20, 18);
        key(g, mc, "D", o.rightKey.isPressed(), x + 41, y + 20, 18);
        key(g, mc, "ЛКМ " + State.clicks.size(), o.attackKey.isPressed(), x + 1, y + 40, 38);
        key(g, mc, "ПКМ", o.useKey.isPressed(), x + 41, y + 40, 22);
        key(g, mc, "___", o.jumpKey.isPressed(), x + 1, y + 60, 62);
    }

    // ---------- геометрия блоков ----------
    /** {x, y, w, h} в «виртуальных» координатах (после масштаба HUD) или null, если блок скрыт. */
    public static int[] rect(Block b, MinecraftClient mc, ClientPlayerEntity p, PvpConfig c, int vw, int vh, boolean preview) {
        int[] sz = size(b, mc, p, c, preview);
        if (sz == null) return null;
        int x = (int) ((vw - sz[0]) * c.px(b) / 100f);
        int y = (int) ((vh - sz[1]) * c.py(b) / 100f);
        return new int[]{x, y, sz[0], sz[1]};
    }

    public static int[] size(Block b, MinecraftClient mc, ClientPlayerEntity p, PvpConfig c, boolean preview) {
        switch (b) {
            case TARGET:
                return new int[]{160, 52};
            case ARMOR: {
                List<ItemStack> rows = armorRows(p, c);
                if (rows.isEmpty()) return preview ? new int[]{96, 22} : null;
                return new int[]{96, rows.size() * 18 + 4};
            }
            case STATS: {
                List<String> lines = statLines(mc, p, c);
                if (lines.isEmpty()) return preview ? new int[]{90, 17} : null;
                int tw = 0;
                for (String l : lines) tw = Math.max(tw, mc.textRenderer.getWidth(Ui.t(l)));
                return new int[]{tw + 10, lines.size() * 11 + 6};
            }
            default: {
                int tw = 0;
                for (String l : infoLines(p)) tw = Math.max(tw, mc.textRenderer.getWidth(Ui.t(l)));
                return new int[]{tw + 10, 3 * 11 + 6};
            }
        }
    }

    public static void draw(Block b, DrawContext g, MinecraftClient mc, ClientPlayerEntity p, PvpConfig c, int x, int y, boolean preview) {
        switch (b) {
            case TARGET: {
                LivingEntity t = State.target != null ? State.target : (preview ? p : null);
                if (t != null) drawTarget(g, mc, t, x, y);
                break;
            }
            case ARMOR:
                drawArmor(g, mc, p, c, x, y);
                break;
            case STATS:
                drawStats(g, mc, p, c, x, y);
                break;
            default:
                if (preview || !PvpConfig.INSTANCE.rustBars) drawInfo(g, mc, p, x, y);
                break;
        }
    }

    // ---------- цель ----------
    private static void drawTarget(DrawContext g, MinecraftClient mc, LivingEntity t, int x, int y) {
        int w = 160;
        int h = 52;
        float max = Math.max(t.getMaxHealth(), 1f);
        float hp = Math.max(t.getHealth(), 0f);
        float ratio = hp / max;
        int col = hpColor(ratio);

        g.fill(x, y, x + w, y + h, 0xC00E1015);
        g.fill(x, y, x + w, y + 2, Ui.argb(255));
        border(g, x, y, w, h, Ui.argb(0x99));

        RenderSystem.enableBlend();
        g.setShaderColor(Ui.r(), Ui.g(), Ui.b(), 0.35f);
        g.drawTexture(Fx.BRAND, x + w - 16, y + 6, 11, 24, 0f, 0f, 96, 204, 96, 204);
        g.setShaderColor(1f, 1f, 1f, 1f);

        // иконка врага в рамке
        g.fill(x + 5, y + 6, x + 45, y + 46, Ui.argb(255));
        g.fill(x + 7, y + 8, x + 43, y + 44, 0xFF14171D);
        if (t instanceof AbstractClientPlayerEntity ap) {
            Identifier tex = ap.getSkinTexture();
            g.drawTexture(tex, x + 9, y + 10, 32, 32, 8f, 8f, 8, 8, 64, 64);
            g.drawTexture(tex, x + 9, y + 10, 32, 32, 40f, 8f, 8, 8, 64, 64);
        } else {
            SpawnEggItem egg = SpawnEggItem.forEntity(t.getType());
            if (egg != null) {
                MatrixStack m = g.getMatrices();
                m.push();
                m.translate(x + 9, y + 10, 0);
                m.scale(2f, 2f, 1f);
                g.drawItem(new ItemStack(egg), 0, 0);
                m.pop();
            } else {
                String ch = t.getName().getString();
                g.drawText(mc.textRenderer, Ui.t(ch.isEmpty() ? "?" : ch.substring(0, 1).toUpperCase()), x + 23, y + 21, 0xFFFFFFFF, true);
            }
        }

        g.drawText(mc.textRenderer, Ui.t(Ui.fit(mc.textRenderer, t.getName().getString(), 100)), x + 52, y + 7, 0xFFFFFFFF, true);
        int bx = x + 52;
        int by = y + 19;
        int bw = 100;
        g.fill(bx, by, bx + bw, by + 8, 0xFF1A1D23);
        g.fill(bx, by, bx + (int) (bw * MathHelper.clamp(ratio, 0f, 1f)), by + 8, col);
        float abs = t.getAbsorptionAmount();
        if (abs > 0) {
            g.fill(bx, by + 9, bx + (int) (bw * MathHelper.clamp(abs / max, 0f, 1f)), by + 11, 0xFFFFD23F);
        }
        g.drawText(mc.textRenderer, Ui.t(String.format("%.1f / %.0f", hp, max)), bx, y + 31, 0xFFE8E8E8, true);

        MatrixStack m = g.getMatrices();
        m.push();
        m.translate(bx, y + 41, 0);
        m.scale(0.5f, 0.5f, 1f);
        g.drawItem(new ItemStack(Items.IRON_CHESTPLATE), 0, 0);
        m.pop();
        g.drawText(mc.textRenderer, Ui.t("Броня: " + t.getArmor()), bx + 11, y + 41, 0xFF9FB3C8, true);
    }

    // ---------- броня ----------
    private static List<ItemStack> armorRows(ClientPlayerEntity p, PvpConfig c) {
        List<ItemStack> rows = new ArrayList<>();
        for (int i = 3; i >= 0; i--) {
            ItemStack st = p.getInventory().armor.get(i);
            if (!st.isEmpty()) rows.add(st);
        }
        if (c.armorShowHands) {
            if (!p.getOffHandStack().isEmpty()) rows.add(p.getOffHandStack());
            if (!p.getMainHandStack().isEmpty() && p.getMainHandStack().isDamageable()) rows.add(p.getMainHandStack());
        }
        return rows;
    }

    private static void drawArmor(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, PvpConfig c, int x, int y) {
        List<ItemStack> rows = armorRows(p, c);
        if (rows.isEmpty()) {
            g.fill(x, y, x + 96, y + 22, 0x77000000);
            g.drawText(mc.textRenderer, Ui.t("Броня: пусто"), x + 5, y + 7, 0xFF9FB3C8, true);
            return;
        }
        int w = 96;
        int h = rows.size() * 18 + 4;
        g.fill(x, y, x + w, y + h, 0x77000000);
        int ry = y + 2;
        for (ItemStack st : rows) {
            g.drawItem(st, x + 2, ry);
            g.drawItemInSlot(mc.textRenderer, st, x + 2, ry);
            String txt;
            int color = 0xFFFFFFFF;
            if (st.isDamageable()) {
                int max = st.getMaxDamage();
                int left = max - st.getDamage();
                float pct = left / (float) Math.max(max, 1);
                txt = left + " (" + (int) (pct * 100) + "%)";
                color = hpColor(pct);
            } else {
                txt = "x" + st.getCount();
            }
            g.drawText(mc.textRenderer, Ui.t(txt), x + 22, ry + 5, color, true);
            ry += 18;
        }
    }

    // ---------- статистика ----------
    private static List<String> statLines(MinecraftClient mc, ClientPlayerEntity p, PvpConfig c) {
        List<String> lines = new ArrayList<>();
        if (c.showCps) lines.add("CPS: " + State.clicks.size());
        if (c.showCombo) lines.add("Комбо: " + State.combo);
        if (c.showReach) lines.add("Дистанция: " + (State.lastReach < 0 ? "-" : String.format("%.2f", State.lastReach)));
        if (c.showFps) lines.add("FPS: " + mc.getCurrentFps());
        if (c.showPing && mc.getNetworkHandler() != null) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
            if (e != null) lines.add("Пинг: " + e.getLatency() + " мс");
        }
        return lines;
    }

    private static void drawStats(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, PvpConfig c, int x, int y) {
        List<String> lines = statLines(mc, p, c);
        if (lines.isEmpty()) {
            g.fill(x, y, x + 90, y + 17, 0x77000000);
            g.drawText(mc.textRenderer, Ui.t("Статистика"), x + 5, y + 4, 0xFF9FB3C8, true);
            return;
        }
        int tw = 0;
        for (String l : lines) tw = Math.max(tw, mc.textRenderer.getWidth(Ui.t(l)));
        g.fill(x, y, x + tw + 10, y + lines.size() * 11 + 6, 0x77000000);
        int ly = y + 4;
        for (String l : lines) {
            g.drawText(mc.textRenderer, Ui.t(l), x + 5, ly, 0xFFFFFFFF, true);
            ly += 11;
        }
    }

    // ---------- инфо (моя броня, HP, еда) ----------
    private static List<String> infoLines(ClientPlayerEntity p) {
        List<String> l = new ArrayList<>();
        l.add("Броня: " + p.getArmor());
        float abs = p.getAbsorptionAmount();
        l.add("HP: " + String.format("%.1f", p.getHealth()) + (abs > 0 ? " +" + String.format("%.0f", abs) : ""));
        l.add("Еда: " + p.getHungerManager().getFoodLevel());
        return l;
    }

    private static void drawInfo(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, int x, int y) {
        List<String> lines = infoLines(p);
        int tw = 0;
        for (String l : lines) tw = Math.max(tw, mc.textRenderer.getWidth(Ui.t(l)));
        g.fill(x, y, x + tw + 10, y + lines.size() * 11 + 6, 0x77000000);
        int[] cols = {0xFF9FB3C8, hpColor(p.getHealth() / Math.max(p.getMaxHealth(), 1f)), 0xFFE0A050};
        int ly = y + 4;
        for (int i = 0; i < lines.size(); i++) {
            g.drawText(mc.textRenderer, Ui.t(lines.get(i)), x + 5, ly, cols[i], true);
            ly += 11;
        }
    }

    // ---------- всплывающий урон ----------
    private static void drawPopups(DrawContext g, MinecraftClient mc, int sw, int sh) {
        for (State.Popup pp : State.popups) {
            float age = State.tick - pp.born;
            float k = 1f - age / 30f;
            int a = (int) (255 * k);
            if (a < 16) continue;
            String txt = "-" + String.format("%.1f", pp.dmg);
            int x = (int) (sw / 2f + 14 + pp.dx);
            int y = (int) (sh / 2f - 12 - age * 1.2f);
            g.drawText(mc.textRenderer, Ui.t(txt), x, y, (a << 24) | 0xFF5555, true);
        }
    }

    // ---------- экранные эффекты ----------
    private static void screenEffects(DrawContext g, ClientPlayerEntity p, PvpConfig c, int w, int h) {
        if (c.lowHpVignette && p.isAlive() && p.getHealth() <= c.lowHpThreshold) {
            float pulse = 0.55f + 0.45f * (float) Math.sin(State.tick * 0.25);
            vignette(g, w, h, 0xB01010, 0.5f * pulse);
        }
        if (c.hurtFlash) {
            long age = State.tick - State.hurtFlashTick;
            if (age >= 0 && age < 10) {
                int a = (int) (90 * (1f - age / 10f));
                if (a > 4) g.fill(0, 0, w, h, (a << 24) | 0xFF0000);
            }
        }
    }

    private static void vignette(DrawContext g, int w, int h, int rgb, float intensity) {
        int steps = 14;
        int t = Math.max(3, Math.min(w, h) / (steps * 3));
        for (int i = 0; i < steps; i++) {
            float k = 1f - i / (float) steps;
            int a = Math.min(255, (int) (255 * intensity * k * k));
            if (a < 3) continue;
            int col = (a << 24) | rgb;
            g.fill(0, i * t, w, (i + 1) * t, col);
            g.fill(0, h - (i + 1) * t, w, h - i * t, col);
            g.fill(i * t, 0, (i + 1) * t, h, col);
            g.fill(w - (i + 1) * t, 0, w - i * t, h, col);
        }
    }
}
