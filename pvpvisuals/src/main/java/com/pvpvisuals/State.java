package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Состояние боя: цель, комбо, CPS, всплывающий урон. */
public final class State {
    public static class Popup {
        public final float dmg;
        public final long born;
        public final float dx;

        Popup(float dmg, long born, float dx) {
            this.dmg = dmg;
            this.born = born;
            this.dx = dx;
        }
    }

    public static long tick = 0;
    public static LivingEntity target = null;
    public static long targetSeen = -1000;
    public static int combo = 0;
    public static double lastReach = -1;
    public static long hurtFlashTick = -1000;
    public static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    public static final List<Popup> popups = new ArrayList<>();

    public static long lastHitTick = -1000;
    private static boolean lastAttackDown = false;
    private static int lastPlayerHurt = 0;
    private static LivingEntity hpTracked = null;
    private static float hpLast = 0f;
    private static boolean deathHandled = false;

    private State() {
    }

    private static void setTarget(LivingEntity e) {
        if (target != e) {
            target = e;
            deathHandled = false;
        }
        targetSeen = tick;
    }

    public static void onAttack(LivingEntity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null) return;
        setTarget(e);
        combo++;
        lastHitTick = tick;
        lastReach = reach(p, e);
        if (PvpConfig.INSTANCE.hitParticles) Effects.hitBurst(e);
    }

    private static double reach(ClientPlayerEntity p, Entity e) {
        Box b = e.getBoundingBox();
        Vec3d eye = p.getEyePos();
        double dx = Math.max(Math.max(b.minX - eye.x, 0), eye.x - b.maxX);
        double dy = Math.max(Math.max(b.minY - eye.y, 0), eye.y - b.maxY);
        double dz = Math.max(Math.max(b.minZ - eye.z, 0), eye.z - b.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static boolean targetVisible() {
        if (target == null) return false;
        if (target.isAlive()) return tick - targetSeen < 80;
        return tick - targetSeen < 30;
    }

    public static void tick(MinecraftClient mc) {
        tick++;
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null) {
            target = null;
            popups.clear();
            Fx.clear();
            return;
        }
        PvpConfig c = PvpConfig.INSTANCE;

        // CPS: считаем нажатия кнопки атаки
        boolean down = mc.options.attackKey.isPressed();
        if (down && !lastAttackDown) clicks.addLast(System.currentTimeMillis());
        lastAttackDown = down;
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.pollFirst();

        // цель под прицелом
        Entity t = mc.targetedEntity;
        if (t instanceof LivingEntity le && le != p) setTarget(le);

        // урон по цели
        if (target != null) {
            float hp = target.getHealth() + target.getAbsorptionAmount();
            if (hpTracked != target) {
                hpTracked = target;
                hpLast = hp;
            }
            float d = hpLast - hp;
            if (d > 0.05f && tick - lastHitTick <= 12 && c.damageNumbers) {
                popups.add(new Popup(d, tick, (float) (Math.random() - 0.5) * 40f));
            }
            hpLast = hp;
            if (!target.isAlive() && !deathHandled) {
                deathHandled = true;
                if (tick - lastHitTick <= 40) KillFx.spawn(p, target);
                if (c.killSound && tick - lastHitTick <= 40) {
                    p.playSound(net.minecraft.sound.SoundEvents.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
                }
                if (c.killEffect && tick - lastHitTick <= 40) {
                    Effects.killBurst(target);
                    if (c.killSword) Fx.finisher(target, p);
                }
            }
            if (!targetVisible()) target = null;
        }
        popups.removeIf(pp -> tick - pp.born > 30);

        // урон по нам: сброс комбо и вспышка
        int ht = p.hurtTime;
        if (ht > 0 && lastPlayerHurt == 0) {
            combo = 0;
            hurtFlashTick = tick;
        }
        lastPlayerHurt = ht;
        if (combo > 0 && tick - lastHitTick > 60) combo = 0;

        Effects.tick(mc);
        Effects.wingTick(mc);
        Fx.tick();
    }
}
