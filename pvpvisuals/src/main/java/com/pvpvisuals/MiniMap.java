package com.pvpvisuals;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.Heightmap;

/** Мини-карта: вид сверху, мобы точками и крестик на месте гибели. */
public final class MiniMap {
    public static final int SIZE = 72;
    private static NativeImageBackedTexture texture;
    private static Identifier id;
    private static long lastUpdate;
    private static int centerX, centerZ;
    private static BlockPos death;

    private MiniMap() {
    }

    /** Запоминает место гибели (вызывается каждый тик, даже на экране смерти). */
    public static void track(MinecraftClient mc) {
        if (mc.player != null && mc.player.getHealth() <= 0) death = mc.player.getBlockPos();
    }

    private static void update(MinecraftClient mc, ClientPlayerEntity p) {
        if (texture == null) {
            texture = new NativeImageBackedTexture(SIZE, SIZE, true);
            id = mc.getTextureManager().registerDynamicTexture("pvp_minimap", texture);
        }
        NativeImage img = texture.getImage();
        if (img == null) return;
        centerX = p.getBlockX();
        centerZ = p.getBlockZ();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = 0; x < SIZE; x++) {
            int previous = Integer.MIN_VALUE;
            for (int z = 0; z < SIZE; z++) {
                int wx = centerX - SIZE / 2 + x, wz = centerZ - SIZE / 2 + z;
                int top = mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, wx, wz) - 1;
                pos.set(wx, top, wz);
                BlockState state = mc.world.getBlockState(pos);
                int rgb = state.getMapColor(mc.world, pos).color;
                float light = previous == Integer.MIN_VALUE || top == previous ? 0.86f : top > previous ? 1f : 0.7f;
                previous = top;
                int r = (int) (((rgb >> 16) & 255) * light), g = (int) (((rgb >> 8) & 255) * light);
                int b = (int) ((rgb & 255) * light);
                // формат пикселя ABGR
                img.setColor(x, z, 0xFF000000 | (b << 16) | (g << 8) | r);
            }
        }
        texture.upload();
    }

    public static void render(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, int x, int y) {
        long now = System.currentTimeMillis();
        if (now - lastUpdate > 500) {
            lastUpdate = now;
            update(mc, p);
        }
        if (id == null) return;
        g.fill(x - 2, y - 2, x + SIZE + 2, y + SIZE + 2, Ui.argb(0xFF));
        g.drawTexture(id, x, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
        for (Entity e : mc.world.getEntities()) {
            if (e == p || !(e instanceof LivingEntity) || e.isInvisible()) continue;
            int dx = e.getBlockX() - centerX + SIZE / 2, dz = e.getBlockZ() - centerZ + SIZE / 2;
            if (dx < 1 || dz < 1 || dx >= SIZE - 1 || dz >= SIZE - 1) continue;
            int col = e instanceof PlayerEntity ? 0xFFFFFFFF : e instanceof Monster ? 0xFFFF3040 : 0xFFFFD040;
            g.fill(x + dx - 1, y + dz - 1, x + dx + 1, y + dz + 1, col);
        }
        if (death != null && !p.isDead()) {
            int dx = Math.max(3, Math.min(SIZE - 4, death.getX() - centerX + SIZE / 2));
            int dz = Math.max(3, Math.min(SIZE - 4, death.getZ() - centerZ + SIZE / 2));
            for (int i = -2; i <= 2; i++) {
                g.fill(x + dx + i, y + dz + i, x + dx + i + 1, y + dz + i + 1, 0xFF40F0FF);
                g.fill(x + dx + i, y + dz - i, x + dx + i + 1, y + dz - i + 1, 0xFF40F0FF);
            }
        }
        PvpConfig c = PvpConfig.INSTANCE;
        if (c.homeSet) {
            // метка базы: если далеко, прижимается к краю карты в нужную сторону
            int hx = Math.max(3, Math.min(SIZE - 4, c.homeX - centerX + SIZE / 2));
            int hz = Math.max(3, Math.min(SIZE - 4, c.homeZ - centerZ + SIZE / 2));
            g.fill(x + hx - 3, y + hz - 3, x + hx + 3, y + hz + 3, 0xFF000000);
            g.fill(x + hx - 2, y + hz - 2, x + hx + 2, y + hz + 2, 0xFF40FF60);
            String far = (int) Math.hypot(c.homeX - p.getBlockX(), c.homeZ - p.getBlockZ()) + " м";
            g.drawText(mc.textRenderer, Ui.t(far), x + 2, y + SIZE - 10, 0xFF40FF60, true);
        }
        // стрелка игрока
        g.getMatrices().push();
        g.getMatrices().translate(x + SIZE / 2f, y + SIZE / 2f, 0f);
        g.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(p.getYaw() + 180f));
        for (int i = 0; i < 6; i++) g.fill(-i / 2 - 1, -4 + i, i / 2 + 1, -3 + i, 0xFFFFFFFF);
        g.getMatrices().pop();
        g.drawText(mc.textRenderer, Ui.t("С"), x + SIZE / 2 - 2, y + 2, 0xFFFFFFFF, true);
        String where = p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
        g.drawText(mc.textRenderer, Ui.t(where), x + (SIZE - mc.textRenderer.getWidth(Ui.t(where))) / 2,
                y + SIZE + 4, 0xFFFFFFFF, true);
    }
}
