package com.pvpvisuals.mixin;

import com.pvpvisuals.PhotoScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
public abstract class PoseMixin {
    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void pvp$pose(LivingEntity entity, float a, float b, float c, float d, float e, CallbackInfo ci) {
        int pose = PhotoScreen.pose;
        if (pose == 0 || entity != MinecraftClient.getInstance().player) return;
        PlayerEntityModel<?> m = (PlayerEntityModel<?>) (Object) this;
        switch (pose) {
            case 1 -> {   // меч на плече, рука в сторону
                set(m.rightArm, -2.6f, -0.3f, 0.25f);
                set(m.leftArm, -0.2f, 0f, -0.9f);
                set(m.rightLeg, 0.15f, 0f, 0.1f);
                set(m.leftLeg, -0.25f, 0f, -0.12f);
                m.head.yaw = 0.35f;
                m.head.pitch = 0.2f;
            }
            case 2 -> {   // тяжёлый меч двумя руками за плечом, широкая стойка
                set(m.rightArm, -2.3f, -0.5f, 0.1f);
                set(m.leftArm, -1.9f, 0.9f, 0f);
                set(m.rightLeg, 0.35f, 0f, 0.28f);
                set(m.leftLeg, -0.45f, 0f, -0.25f);
                m.head.pitch = 0.3f;
            }
            case 3 -> {   // целится из автомата
                set(m.rightArm, -1.5f, -0.15f, 0f);
                set(m.leftArm, -1.45f, 0.65f, 0f);
                set(m.rightLeg, 0.3f, 0f, 0.08f);
                set(m.leftLeg, -0.3f, 0f, -0.08f);
                m.head.roll = 0.15f;
            }
            case 4 -> {   // оружие вниз, настороже
                set(m.rightArm, -0.7f, -0.35f, 0f);
                set(m.leftArm, -0.95f, 0.75f, 0f);
                set(m.rightLeg, -0.35f, 0f, 0.05f);
                set(m.leftLeg, 0.3f, 0f, -0.05f);
                m.head.yaw = -0.6f;
            }
            case 5 -> {
                set(m.rightArm, -2.9f, 0f, 0.35f);
                set(m.leftArm, -2.9f, 0f, -0.35f);
                m.head.pitch = -0.35f;
            }
            case 6 -> {   // сидит у костра
                set(m.rightArm, -0.9f, -0.25f, 0f);
                set(m.leftArm, -0.9f, 0.25f, 0f);
                set(m.rightLeg, -1.5f, 0.25f, 0f);
                set(m.leftLeg, -1.5f, -0.25f, 0f);
                m.head.pitch = 0.25f;
            }
            default -> {
                set(m.rightArm, -0.85f, -0.95f, 0f);
                set(m.leftArm, -0.75f, 0.95f, 0f);
            }
        }
        m.hat.copyTransform(m.head);
        m.rightSleeve.copyTransform(m.rightArm);
        m.leftSleeve.copyTransform(m.leftArm);
        m.rightPants.copyTransform(m.rightLeg);
        m.leftPants.copyTransform(m.leftLeg);
    }

    private static void set(ModelPart part, float pitch, float yaw, float roll) {
        part.pitch = pitch;
        part.yaw = yaw;
        part.roll = roll;
    }
}
