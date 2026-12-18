package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** Отрисовка HUD: цель, броня, статистика, урон, экранные эффекты. */
public final class Hud {
    private Hud() {
    }

    private static int hpColor(float ratio) {
        return 0xFF000000 | MathHelper.hsvToRgb(MathHelper.clamp(ratio, 0f, 1f) * 0.33f, 0.85f, 1f);
    }

    public static void render(DrawContext g, float tickDelta) {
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
        if (c.targetHud && State.targetVisible()) drawTarget(g, mc, c, vw, vh);
        if (c.armorHud) drawArmor(g, mc, p, c, vw, vh);
        if (c.statsHud) drawStats(g, mc, p, c, vw, vh);
        m.pop();

        if (c.damageNumbers) drawPopups(g, mc, sw, sh);
    }

    // ---------- цель ----------
    private static void drawTarget(DrawContext g, MinecraftClient mc, PvpConfig c, int vw, int vh) {
        LivingEntity t = State.target;
        if (t == null) return;
        int w = 150;
        int h = 44;
        int x = (int) ((vw - w) * c.targetX / 100f);
        int y = (int) ((vh - h) * c.targetY / 100f);
        float max = Math.max(t.getMaxHealth(), 1f);
        float hp = Math.max(t.getHealth(), 0f);
        float ratio = hp / max;
        int col = hpColor(ratio);

        g.fill(x, y, x + w, y + h, 0xAA101216);
        g.fill(x, y, x + w, y + 2, col);

        if (t instanceof AbstractClientPlayerEntity ap) {
            Identifier tex = ap.getSkinTexture();
            g.drawTexture(tex, x + 6, y + 6, 32, 32, 8f, 8f, 8, 8, 64, 64);
            g.drawTexture(tex, x + 6, y + 6, 32, 32, 40f, 8f, 8, 8, 64, 64);
        } else {
            g.fill(x + 6, y + 6, x + 38, y + 38, 0xFF2B313B);
            String ch = t.getName().getString();
            g.drawText(mc.textRenderer, ch.isEmpty() ? "?" : ch.substring(0, 1).toUpperCase(), x + 19, y + 18, 0xFFFFFFFF, true);
        }

        g.drawText(mc.textRenderer, t.getName().getString(), x + 44, y + 6, 0xFFFFFFFF, true);
        int bx = x + 44;
        int by = y + 19;
        int bw = 100;
        g.fill(bx, by, bx + bw, by + 8, 0xFF1A1D23);
        g.fill(bx, by, bx + (int) (bw * MathHelper.clamp(ratio, 0f, 1f)), by + 8, col);
        float abs = t.getAbsorptionAmount();
        if (abs > 0) {
            g.fill(bx, by + 9, bx + (int) (bw * MathHelper.clamp(abs / max, 0f, 1f)), by + 11, 0xFFFFD23F);
        }
        g.drawText(mc.textRenderer, String.format("%.1f / %.0f", hp, max), x + 44, y + 31, 0xFFE8E8E8, true);
        String armor = "Броня " + t.getArmor();
        g.drawText(mc.textRenderer, armor, x + w - 6 - mc.textRenderer.getWidth(armor), y + 31, 0xFF9FB3C8, true);
    }

    // ---------- броня ----------
    private static void drawArmor(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, PvpConfig c, int vw, int vh) {
        List<ItemStack> rows = new ArrayList<>();
        for (int i = 3; i >= 0; i--) {
            ItemStack st = p.getInventory().armor.get(i);
            if (!st.isEmpty()) rows.add(st);
        }
        if (c.armorShowHands) {
            if (!p.getOffHandStack().isEmpty()) rows.add(p.getOffHandStack());
            if (!p.getMainHandStack().isEmpty() && p.getMainHandStack().isDamageable()) rows.add(p.getMainHandStack());
        }
        if (rows.isEmpty()) return;
        int w = 96;
        int h = rows.size() * 18 + 4;
        int x = (int) ((vw - w) * c.armorX / 100f);
        int y = (int) ((vh - h) * c.armorY / 100f);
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
            g.drawText(mc.textRenderer, txt, x + 22, ry + 5, color, true);
            ry += 18;
        }
    }

    // ---------- статистика ----------
    private static void drawStats(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, PvpConfig c, int vw, int vh) {
        List<String> lines = new ArrayList<>();
        if (c.showCps) lines.add("CPS: " + State.clicks.size());
        if (c.showCombo) lines.add("Комбо: " + State.combo);
        if (c.showReach) lines.add("Дистанция: " + (State.lastReach < 0 ? "-" : String.format("%.2f", State.lastReach)));
        if (c.showFps) lines.add("FPS: " + mc.getCurrentFps());
        if (c.showPing && mc.getNetworkHandler() != null) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
            if (e != null) lines.add("Пинг: " + e.getLatency() + " мс");
        }
        if (lines.isEmpty()) return;
        int tw = 0;
        for (String l : lines) tw = Math.max(tw, mc.textRenderer.getWidth(l));
        int w = tw + 10;
        int h = lines.size() * 11 + 6;
        int x = (int) ((vw - w) * c.statsX / 100f);
        int y = (int) ((vh - h) * c.statsY / 100f);
        g.fill(x, y, x + w, y + h, 0x77000000);
        int ly = y + 4;
        for (String l : lines) {
            g.drawText(mc.textRenderer, l, x + 5, ly, 0xFFFFFFFF, true);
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
            g.drawText(mc.textRenderer, txt, x, y, (a << 24) | 0xFF5555, true);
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
