package com.pvpvisuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;

public class PvpVisualsClient implements ClientModInitializer {
    public static KeyBinding openKey;

    @Override
    public void onInitializeClient() {
        PvpConfig.load();
        Fx.init();

        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pvpvisuals.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.pvpvisuals"));

        Tweaks.zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pvpvisuals.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.pvpvisuals"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            State.tick(mc);
            EquipAnim.tick(mc);
            Tweaks.tick(mc);
            while (openKey.wasPressed()) {
                mc.setScreen(new ConfigScreen(mc.currentScreen));
            }
        });

        HudRenderCallback.EVENT.register(Hud::render);

        // метка жертвы на спине игрока
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer renderer) {
                registrationHelper.register(new BrandFeatureRenderer(renderer));
                registrationHelper.register(new ChinaHatFeatureRenderer(renderer));
                registrationHelper.register(new SheathFeatureRenderer(renderer));
            }
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && entity instanceof LivingEntity le) State.onAttack(le);
            return ActionResult.PASS;
        });

        // /pvpvisuals открывает настройки (удобно, если нет клавиатуры)
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("pvpvisuals").executes(ctx -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.send(() -> mc.setScreen(new ConfigScreen(null)));
                    return 1;
                })));
    }
}
