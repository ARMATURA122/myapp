package com.pvpvisuals.mixin;

import com.pvpvisuals.PvpConfig;
import com.pvpvisuals.RustInventory;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class RustInventoryMixin {
    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void pvp$background(DrawContext g, float delta, int mouseX, int mouseY, CallbackInfo ci) {
        if (!PvpConfig.INSTANCE.rustUi) return;
        RustInventory.draw(g, mouseX, mouseY);
        ci.cancel();
    }

    @Inject(method = "drawForeground", at = @At("HEAD"), cancellable = true)
    private void pvp$foreground(DrawContext g, int mouseX, int mouseY, CallbackInfo ci) {
        if (PvpConfig.INSTANCE.rustUi) ci.cancel();
    }
}
