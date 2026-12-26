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
    @Shadow
    private abstract void renderArmHoldingItem(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                               float equipProgress, float swingProgress, Arm arm);

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void pvp$head(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                          float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                          VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        EquipAnim.pushed = false;
        PvpConfig c = PvpConfig.INSTANCE;
        boolean main = hand == Hand.MAIN_HAND;
        boolean anim = main && EquipAnim.active(tickDelta, item);
        boolean reload = main && EquipAnim.reloadActive(tickDelta, item);
        boolean gun = !item.isEmpty() && EquipAnim.isGun(item);
        if (anim || reload || c.viewModel || gun) {
            matrices.push();
            if (c.viewModel) EquipAnim.viewModel(matrices, main);
            if (gun && c.gunArm && !player.isInvisible()) {
                matrices.push();
                if (anim) EquipAnim.apply(matrices, tickDelta);
                if (reload) EquipAnim.applyReload(matrices, tickDelta);
                Arm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
                this.renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                matrices.pop();
            }
            if (gun) EquipAnim.gunPitch(matrices, main);
            if (anim) EquipAnim.apply(matrices, tickDelta);
            if (reload) EquipAnim.applyReload(matrices, tickDelta);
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
