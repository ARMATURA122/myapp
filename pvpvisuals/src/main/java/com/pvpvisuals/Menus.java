package com.pvpvisuals;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.glfw.GLFW;

/** Своё главное меню и клавиша игрового оверлея (F8). */
public final class Menus {
    public static final long SESSION = System.currentTimeMillis();
    public static boolean vanillaOnce = false;

    private Menus() {
    }

    public static void init() {
        KeyBinding overlay = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("Оверлей", GLFW.GLFW_KEY_F8, "PvP Visuals"));
        KeyBinding photo = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("Фоторежим", GLFW.GLFW_KEY_F9, "PvP Visuals"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (photo.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new PhotoScreen());
            }
            if (PvpConfig.INSTANCE.customTitle && !vanillaOnce && mc.world == null && mc.getOverlay() == null
                    && mc.currentScreen != null && mc.currentScreen.getClass() == TitleScreen.class) {
                mc.setScreen(new MainMenuScreen());
            }
            while (overlay.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new OverlayScreen(null));
            }
        });
    }
}
