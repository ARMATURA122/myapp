package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

/** Частицы: эффект удара, эффект убийства, аура берсерка. */
public final class Effects {
    private Effects() {
    }

    private static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(
                new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), size);
    }

    private static ParticleEffect hitEffect(int style) {
        switch (style) {
            case 1:
                return dust(0xC00505, 1.3f);
            case 2:
                return ParticleTypes.ELECTRIC_SPARK;
            case 3:
                return ParticleTypes.FLAME;
            case 4:
                return ParticleTypes.ENCHANTED_HIT;
            default:
                return ParticleTypes.CRIT;
        }
    }

    public static void hitBurst(LivingEntity e) {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) return;
        PvpConfig c = PvpConfig.INSTANCE;
        Random r = w.getRandom();
        double x = e.getX();
        double y = e.getY() + e.getHeight() * 0.6;
        double z = e.getZ();
        if (c.hitBubble) Fx.bubble(x, y, z);
        if (c.hitStyle >= 5) {
            Fx.shapeBurst(c.hitStyle - 5, x, y, z, c.hitCount, c.hitSize / 100f);
            return;
        }
        ParticleEffect fx = hitEffect(c.hitStyle);
        for (int i = 0; i < c.hitCount; i++) {
            w.addParticle(fx,
                    x + (r.nextDouble() - 0.5) * 0.5, y + (r.nextDouble() - 0.5) * 0.5, z + (r.nextDouble() - 0.5) * 0.5,
                    (r.nextDouble() - 0.5) * 0.4, r.nextDouble() * 0.3, (r.nextDouble() - 0.5) * 0.4);
        }
    }

    public static void killBurst(LivingEntity e) {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) return;
        Random r = w.getRandom();
        Fx.brandBurst(e.getX(), e.getY() + e.getHeight() * 0.5, e.getZ(), 18);
        for (int i = 0; i < 30; i++) {
            w.addParticle(ParticleTypes.TOTEM_OF_UNDYING,
                    e.getX() + (r.nextDouble() - 0.5) * 0.6, e.getY() + r.nextDouble() * e.getHeight(),
                    e.getZ() + (r.nextDouble() - 0.5) * 0.6,
                    (r.nextDouble() - 0.5) * 0.5, 0.2 + r.nextDouble() * 0.4, (r.nextDouble() - 0.5) * 0.5);
        }
    }

    private static ParticleEffect auraEffect(PvpConfig c) {
        switch (c.auraStyle) {
            case 1:
                return ParticleTypes.FLAME;
            case 2:
                return ParticleTypes.SOUL_FIRE_FLAME;
            case 3:
                return ParticleTypes.LARGE_SMOKE;
            default:
                return dust(Theme.rgb(), 1.2f);
        }
    }

    public static boolean auraActive(ClientPlayerEntity p, PvpConfig c) {
        switch (c.auraMode) {
            case 0:
                return true;
            case 1:
                return p.getHealth() <= c.lowHpThreshold;
            default:
                return State.combo >= 3;
        }
    }

    public static void tick(MinecraftClient mc) {
        PvpConfig c = PvpConfig.INSTANCE;
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (!c.aura || p == null || w == null || !p.isAlive()) return;
        if (!auraActive(p, c)) return;
        Random r = w.getRandom();
        ParticleEffect fx = auraEffect(c);
        int n = c.auraDensity * 2;
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double rad = 0.45 + r.nextDouble() * 0.2;
            w.addParticle(fx,
                    p.getX() + Math.cos(a) * rad, p.getY() + r.nextDouble() * p.getHeight(), p.getZ() + Math.sin(a) * rad,
                    0, 0.06 + r.nextDouble() * 0.05, 0);
        }
    }
}
