package com.pvpvisuals.mixin;

import com.pvpvisuals.EquipAnim;
import com.pvpvisuals.PvpConfig;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @org.spongepowered.asm.mixin.Unique
    private float pvp$aim;
    @org.spongepowered.asm.mixin.Unique
    private long pvp$aimTime;

    /** Рисует руку так, чтобы кисть была в точке (hx,hy,hz), а плечо в точке (sx,sy,sz). */
    @org.spongepowered.asm.mixin.Unique
    private void pvp$hand(MatrixStack matrices, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity player,
                          boolean right, float hx, float hy, float hz, float sx, float sy, float sz) {
        net.minecraft.client.render.entity.PlayerEntityRenderer renderer =
                (net.minecraft.client.render.entity.PlayerEntityRenderer) (Object) net.minecraft.client.MinecraftClient
                        .getInstance().getEntityRenderDispatcher().getRenderer(player);
        matrices.push();
        matrices.translate(hx, hy, hz);
        matrices.multiply(new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0f, 1f, 0f),
                new org.joml.Vector3f(hx - sx, hy - sy, hz - sz).normalize()));
        matrices.scale(0.8f, 0.8f, 0.8f);
        matrices.translate(right ? 0.375f : -0.375f, -0.75f, 0f);
        if (right) renderer.renderRightArm(matrices, vcp, light, player);
        else renderer.renderLeftArm(matrices, vcp, light, player);
        matrices.pop();
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void pvp$head(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                          float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                          VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        EquipAnim.pushed = false;
        PvpConfig c = PvpConfig.INSTANCE;
        boolean main = hand == Hand.MAIN_HAND;
        boolean knife = main && com.pvpvisuals.KnifeAnim.knife(item) >= 0;
        boolean anim = main && !knife && EquipAnim.active(tickDelta, item);
        boolean reload = main && EquipAnim.reloadActive(tickDelta, item);
        boolean gun = !item.isEmpty() && EquipAnim.isGun(item);
        boolean shield = c.lowShield && item.isOf(net.minecraft.item.Items.SHIELD);
        if (anim || reload || c.viewModel || gun || shield || knife) {
            matrices.push();
            if (c.viewModel) EquipAnim.viewModel(matrices, main);
            if (shield) matrices.translate(0f, -0.18f, 0f);
            if (gun && main) {
                // плавный переход к прицелу, пока зажата кнопка использования
                long now = System.currentTimeMillis();
                float step = Math.min(1f, (now - pvp$aimTime) / 120f);
                pvp$aimTime = now;
                boolean aiming = net.minecraft.client.MinecraftClient.getInstance().options.useKey.isPressed();
                pvp$aim += ((aiming ? 1f : 0f) - pvp$aim) * step;
                float side = player.getMainArm() == Arm.RIGHT ? -1f : 1f;
                matrices.translate(side * 0.42f * pvp$aim, 0.08f * pvp$aim, 0f);
            }
            if (gun && main && c.gunArm && !player.isInvisible()) {
                matrices.push();
                matrices.translate(0f, -0.6f * equipProgress, 0f);
                float m = player.getMainArm() == Arm.RIGHT ? 1f : -1f;
                // правая рука на рукояти, левая под цевьём
                pvp$hand(matrices, vertexConsumers, light, player, m > 0,
                        0.41f * m, -0.66f, -0.80f, 0.85f * m, -1.0f, -0.40f);
                pvp$hand(matrices, vertexConsumers, light, player, m < 0,
                        0.46f * m, -0.56f, -1.28f, -0.25f * m, -1.0f, -0.55f);
                matrices.pop();
            }
            if (gun) EquipAnim.gunPitch(matrices, main);
            if (anim) EquipAnim.apply(matrices, tickDelta);
            if (reload) EquipAnim.applyReload(matrices, tickDelta);
            if (knife) com.pvpvisuals.KnifeAnim.apply(matrices, player, item, swingProgress);
            EquipAnim.pushed = true;
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void pvp$return(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                            float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                            VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        if (EquipAnim.pushed) {
            matrices.pop();
            EquipAnim.pushed = false;
        }
    }
}
