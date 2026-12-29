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
import net.minecraft.client.item.ClampedModelPredicateProvider;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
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
        AltMove.init();
        RustInventory.init();
        Totem.init();
        Music.init();
        for (net.minecraft.item.Item axeItem : new net.minecraft.item.Item[]{net.minecraft.item.Items.NETHERITE_AXE,
                net.minecraft.item.Items.DIAMOND_AXE, net.minecraft.item.Items.IRON_AXE, net.minecraft.item.Items.STONE_AXE,
                net.minecraft.item.Items.GOLDEN_AXE, net.minecraft.item.Items.WOODEN_AXE}) {
            net.minecraft.client.item.ModelPredicateProviderRegistry.register(axeItem,
                    new net.minecraft.util.Identifier("pvpvisuals", "axe"),
                    (stack, world, entity, seed) -> PvpConfig.INSTANCE.axeModel * 0.1f);
        }
        Menus.init();
        KillFx.init();
        KnifeMesh.init();
        LiveClouds.init();

        // обводка цели (проверяется глубина: сквозь стены не видно)
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if (!PvpConfig.INSTANCE.targetBox || ctx.consumers() == null || !State.targetVisible() || !State.target.isAlive()) return;
            net.minecraft.util.math.Vec3d cam = ctx.camera().getPos();
            net.minecraft.client.render.WorldRenderer.drawBox(ctx.matrixStack(),
                    ctx.consumers().getBuffer(net.minecraft.client.render.RenderLayer.getLines()),
                    State.target.getBoundingBox().offset(-cam.x, -cam.y, -cam.z), Ui.r(), Ui.g(), Ui.b(), 1f);
        });

        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pvpvisuals.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.pvpvisuals"));

        // выбор модели оружия: предикат читает настройку, модели-варианты подключены в json предметов
        Identifier variant = new Identifier("pvpvisuals", "variant");
        Item[] swords = {Items.NETHERITE_SWORD, Items.DIAMOND_SWORD, Items.IRON_SWORD, Items.STONE_SWORD,
                Items.GOLDEN_SWORD, Items.WOODEN_SWORD};
        for (int i = 0; i < swords.length; i++) {
            final int idx = i;
            ModelPredicateProviderRegistry.register(swords[i], variant,
                    (ClampedModelPredicateProvider) (stack, world, entity, seed) -> PvpConfig.INSTANCE.swordModel[idx] * 0.1f);
        }
        ModelPredicateProviderRegistry.register(Items.CROSSBOW, variant,
                (ClampedModelPredicateProvider) (stack, world, entity, seed) -> PvpConfig.INSTANCE.awpSkin * 0.1f);
        ModelPredicateProviderRegistry.register(Items.BOW, variant,
                (ClampedModelPredicateProvider) (stack, world, entity, seed) -> PvpConfig.INSTANCE.akSkin * 0.1f);

        Tweaks.zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pvpvisuals.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.pvpvisuals"));

        Tweaks.reloadKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pvpvisuals.reload", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.pvpvisuals"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            State.tick(mc);
            EquipAnim.tick(mc);
            Tweaks.tick(mc);
            Effects.cursedTick(mc);
            HitColor.tick(mc);
            Ambience.tick(mc);
            MiniMap.track(mc);
            if (PvpConfig.INSTANCE.rustPause && mc.world != null
                    && mc.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen
                    && !net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(mc.currentScreen).isEmpty()) {
                mc.setScreen(new RustPauseScreen());
            }
            while (openKey.wasPressed()) {
                mc.setScreen(new ConfigScreen(mc.currentScreen));
            }
        });

        HudRenderCallback.EVENT.register(Hud::render);

        // метка жертвы на спине игрока
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer renderer) {
                registrationHelper.register(new BrandFeatureRenderer(renderer));
                registrationHelper.register(new SheathFeatureRenderer(renderer));
                registrationHelper.register(new WingsFeatureRenderer(renderer));
                registrationHelper.register(new CapePetRenderer(renderer));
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
