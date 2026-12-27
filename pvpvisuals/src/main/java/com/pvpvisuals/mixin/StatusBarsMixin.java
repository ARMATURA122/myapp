package com.pvpvisuals.mixin;

import com.pvpvisuals.PvpConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class StatusBarsMixin {
    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true, require = 0)
    private void pvp$bars(DrawContext g, CallbackInfo ci) {
        if (PvpConfig.INSTANCE.rustBars) ci.cancel();
    }
}
