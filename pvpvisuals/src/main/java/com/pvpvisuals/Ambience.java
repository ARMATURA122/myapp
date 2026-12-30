package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.random.Random;

/** Атмосфера вокруг игрока и духи вокруг цели. */
public final class Ambience {
    public static final String[] NAMES = {"Нет", "Зима", "Пепел", "Весна", "Светлячки", "Зона"};
    /** Расстояние до ближайшей аномалии, -1 если режим выключен. */
    public static double anomaly = -1;

    private Ambience() {
    }

    /** Аномалии стоят на месте: по одной в каждом квадрате 24×24 блока. */
    private static void zone(MinecraftClient mc, Random r) {
        int cx = Math.floorDiv(mc.player.getBlockX(), 24), cz = Math.floorDiv(mc.player.getBlockZ(), 24);
        double best = 999;
        for (int i = -1; i <= 1; i++) {
            for (int k = -1; k <= 1; k++) {
                long seed = (cx + i) * 341873128L + (cz + k) * 132897987L;
                double x = (cx + i) * 24 + 4 + Math.floorMod(seed >> 3, 16L);
                double z = (cz + k) * 24 + 4 + Math.floorMod(seed >> 7, 16L);
                double y = mc.world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, (int) x, (int) z) + 0.6;
                best = Math.min(best, Math.hypot(x - mc.player.getX(), z - mc.player.getZ()));
                boolean fire = (seed & 1) == 0;
                for (int n = 0; n < 2; n++) {
                    mc.world.addParticle(fire ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK,
                            x + (r.nextDouble() - 0.5) * 1.6, y + r.nextDouble() * (fire ? 0.3 : 1.4),
                            z + (r.nextDouble() - 0.5) * 1.6, 0, fire ? 0.06 : 0, 0);
                }
            }
        }
        anomaly = best;
        // детектор пищит тем чаще, чем ближе аномалия
        int every = (int) Math.max(3, Math.min(40, best * 2));
        if (best < 24 && mc.world.getTime() % every == 0) {
            mc.player.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 0.25f, 1.8f);
        }
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null || mc.isPaused()) return;
        PvpConfig c = PvpConfig.INSTANCE;
        ParticleEffect type = switch (c.ambience) {
            case 1 -> ParticleTypes.SNOWFLAKE;
            case 2 -> ParticleTypes.WHITE_ASH;
            case 3 -> ParticleTypes.CHERRY_LEAVES;
            case 4 -> ParticleTypes.END_ROD;
            default -> null;
        };
        Random r = mc.world.getRandom();
        if (c.ambience == 5) zone(mc, r);
        else anomaly = -1;
        if (type != null) {
            int count = c.ambience == 4 ? 1 : c.ambience == 2 ? 8 : 3;
            for (int i = 0; i < count; i++) {
                mc.world.addParticle(type, mc.player.getX() + (r.nextDouble() - 0.5) * 24,
                        mc.player.getY() + r.nextDouble() * 9, mc.player.getZ() + (r.nextDouble() - 0.5) * 24,
                        0, c.ambience == 4 ? 0.01 : -0.03, 0);
            }
        }
        if (c.spirits && State.targetVisible() && State.target.isAlive()) {
            double t = State.tick * 0.25;
            for (int i = 0; i < 3; i++) {
                double a = t + i * Math.PI * 2 / 3;
                mc.world.addParticle(Effects.dust(i == 1 ? 0xFFFFFF : 0xB060FF, 0.9f),
                        State.target.getX() + Math.cos(a) * 0.9,
                        State.target.getY() + State.target.getHeight() * (0.5 + 0.35 * Math.sin(t * 0.7 + i)),
                        State.target.getZ() + Math.sin(a) * 0.9, 0, 0, 0);
            }
        }
    }
}
