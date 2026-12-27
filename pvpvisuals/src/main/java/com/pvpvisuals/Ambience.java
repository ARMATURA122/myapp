package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.random.Random;

/** Атмосфера вокруг игрока и духи вокруг цели. */
public final class Ambience {
    public static final String[] NAMES = {"Нет", "Зима", "Пепел", "Весна", "Светлячки"};

    private Ambience() {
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
