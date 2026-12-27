package com.pvpvisuals.mixin;

import com.pvpvisuals.PvpConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class RustSlotMixin {
    @Inject(method = "drawSlot", at = @At("HEAD"), require = 0)
    private void pvp$rustSlot(DrawContext g, Slot slot, CallbackInfo ci) {
        if (!PvpConfig.INSTANCE.rustUi) return;
        int x = slot.x, y = slot.y;
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xF0756F64);
        g.fill(x, y, x + 16, y + 16, 0xF04A463F);
        if (slot.hasStack() && slot.getStack().isDamageable()) {
            // полоска прочности слева, как в Rust
            int max = slot.getStack().getMaxDamage();
            int h = Math.max(1, 16 * (max - slot.getStack().getDamage()) / max);
            g.fill(x, y + 16 - h, x + 2, y + 16, 0xFF8BC34A);
        }
    }

    @Inject(method = "render", require = 0, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V"))
    private void pvp$rustPanel(DrawContext g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!PvpConfig.INSTANCE.rustUi
                || (Object) this instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen) return;
        HandledScreenAccessor a = (HandledScreenAccessor) this;
        // мягкое затемнение: стрелки печи и окно персонажа остаются видны
        g.fill(a.pvp$x() + 3, a.pvp$y() + 3, a.pvp$x() + a.pvp$width() - 3, a.pvp$y() + a.pvp$height() - 3, 0x605A5142);
    }
}
