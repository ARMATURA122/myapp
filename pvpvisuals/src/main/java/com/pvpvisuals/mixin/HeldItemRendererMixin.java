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
import org.spongepowered.asm.mixin.Shadow;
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

    @Shadow
    private void renderArmHoldingItem(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                               float equipProgress, float swingProgress, Arm arm) {}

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
            if (gun && c.gunArm && !player.isInvisible()) {
                matrices.push();
                if (anim) EquipAnim.apply(matrices, tickDelta);
                if (reload) EquipAnim.applyReload(matrices, tickDelta);
                Arm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
                this.renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                matrices.pop();
            }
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
