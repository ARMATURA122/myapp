package com.pvpvisuals.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("focusedSlot")
    Slot pvp$focusedSlot();

    @Accessor("x")
    int pvp$x();

    @Accessor("y")
    int pvp$y();

    @Accessor("backgroundWidth")
    int pvp$width();

    @Accessor("backgroundHeight")
    int pvp$height();

    @Accessor("x")
    void pvp$setLeft(int x);

    @Accessor("y")
    void pvp$setTop(int y);

    @Accessor("backgroundWidth")
    void pvp$setWidth(int w);

    @Accessor("backgroundHeight")
    void pvp$setHeight(int h);
}
