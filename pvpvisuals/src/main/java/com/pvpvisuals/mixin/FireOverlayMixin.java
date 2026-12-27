package com.pvpvisuals.mixin;

import com.pvpvisuals.PvpConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public abstract class FireOverlayMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"))
    private static void pvp$fireHead(MinecraftClient client, MatrixStack matrices, CallbackInfo ci) {
        matrices.push();
        if (PvpConfig.INSTANCE.lowFire) matrices.translate(0f, -0.3f, 0f);
    }

    @Inject(method = "renderFireOverlay", at = @At("RETURN"))
    private static void pvp$fireReturn(MinecraftClient client, MatrixStack matrices, CallbackInfo ci) {
        matrices.pop();
    }
}
