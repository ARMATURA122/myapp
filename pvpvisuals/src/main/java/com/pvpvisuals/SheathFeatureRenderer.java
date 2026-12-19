package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.RotationAxis;

/** Оружие из хотбара (не в руке) висит на спине. */
public class SheathFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Item[] ORDER = {Items.NETHERITE_SWORD, Items.DIAMOND_SWORD, Items.IRON_SWORD,
            Items.STONE_SWORD, Items.GOLDEN_SWORD, Items.WOODEN_SWORD, Items.CROSSBOW, Items.BOW};

    public SheathFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    private static ItemStack pick(AbstractClientPlayerEntity p) {
        int sel = p.getInventory().selectedSlot;
        for (Item it : ORDER) {
            for (int i = 0; i < 9; i++) {
                if (i == sel) continue;
                ItemStack st = p.getInventory().getStack(i);
                if (st.getItem() == it) return st;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                       float headYaw, float headPitch) {
        PvpConfig c = PvpConfig.INSTANCE;
        if (!c.sheath || p.isInvisible() || p.isSpectator()) return;
        if (c.brandWho == 0 && p != MinecraftClient.getInstance().player) return;
        ItemStack st = pick(p);
        if (st.isEmpty()) return;

        boolean chest = !p.getEquippedStack(EquipmentSlot.CHEST).isEmpty();
        float z = ((chest ? 3.2f : 2.3f) + 0.15f) / 16f;
        m.push();
        getContextModel().body.rotate(m);
        m.translate(0f, 0.36f, z);
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180f));
        m.scale(0.5f, 0.5f, 0.5f);
        MinecraftClient.getInstance().getItemRenderer().renderItem(st, ModelTransformationMode.FIXED, light,
                OverlayTexture.DEFAULT_UV, m, vcp, p.getWorld(), p.getId());
        m.pop();
    }
}
