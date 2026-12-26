package com.pvpvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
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
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Оружие из хотбара (не в руке) висит на спине вертикально рукоятью вверх, на ремнях — как у Гатса. */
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

        boolean gun = EquipAnim.isGun(st);
        boolean chest = !p.getEquippedStack(EquipmentSlot.CHEST).isEmpty();
        float zs = ((chest ? 3.0f : 2.0f) + 0.06f) / 16f;
        m.push();
        getContextModel().body.rotate(m);
        if (c.sheathStraps) straps(m, vcp, light, zs);
        m.translate(gun ? 0f : -0.07f, 0.34f, zs + 0.03f);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(gun ? 300f : 231f));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180f));
        m.scale(0.5f, 0.5f, 0.5f);
        MinecraftClient.getInstance().getItemRenderer().renderItem(st, ModelTransformationMode.FIXED, light,
                OverlayTexture.DEFAULT_UV, m, vcp, p.getWorld(), p.getId());
        m.pop();
    }

    /** Два голубых ремня крест-накрест и пояс. */
    private static void straps(MatrixStack m, VertexConsumerProvider vcp, int light, float z) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(Fx.WHITE));
        MatrixStack.Entry e = m.peek();
        band(e, vc, light, z, 0.17f, 0.01f, -0.17f, 0.64f, 0.06f, 0xAEB6EE);
        band(e, vc, light, z, -0.17f, 0.01f, 0.17f, 0.64f, 0.06f, 0xAEB6EE);
        band(e, vc, light, z + 0.002f, 0.2f, 0.56f, -0.2f, 0.56f, 0.07f, 0x8C7A62);
    }

    private static void band(MatrixStack.Entry e, VertexConsumer vc, int light, float z,
                             float x0, float y0, float x1, float y1, float w, int rgb) {
        Matrix4f mat = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        float hw = w / 2f;
        boolean horizontal = Math.abs(y1 - y0) < 0.001f;
        float ax = horizontal ? 0f : hw, ay = horizontal ? hw : 0f;
        Fx.vtxc(vc, mat, nm, x0 - ax, y0 - ay, z, 0f, 0f, rgb, 255, light, 0f, 0f, 1f);
        Fx.vtxc(vc, mat, nm, x0 + ax, y0 + ay, z, 1f, 0f, rgb, 255, light, 0f, 0f, 1f);
        Fx.vtxc(vc, mat, nm, x1 + ax, y1 + ay, z, 1f, 1f, rgb, 255, light, 0f, 0f, 1f);
        Fx.vtxc(vc, mat, nm, x1 - ax, y1 - ay, z, 0f, 1f, rgb, 255, light, 0f, 0f, 1f);
    }
}
