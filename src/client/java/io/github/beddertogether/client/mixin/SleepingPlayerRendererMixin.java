package io.github.beddertogether.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.beddertogether.client.SleepPose;
import io.github.beddertogether.client.SleepingRenderState;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class SleepingPlayerRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("RETURN"))
    private void beddertogether$extractPose(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
        SleepPose.Sample sample = SleepPose.sample(entity, partialTicks);
        ((SleepingRenderState) state).beddertogether$roll(sample == null ? 0 : sample.roll());
        if (sample != null) {
            state.xRot *= 1 - sample.progress();
            state.yRot *= 1 - sample.progress();
        }
    }

    @Inject(method = "setupRotations", at = @At("RETURN"))
    private void beddertogether$rollBody(LivingEntityRenderState state, PoseStack poses, float bodyRot, float scale, CallbackInfo ci) {
        float roll = ((SleepingRenderState) state).beddertogether$roll();
        if (roll == 0) return;
        // Before vanilla's model-axis inversion, local -Z points up and local Y follows the bed.
        // Translation precedes roll, so the support-height correction stays vertical in world space.
        poses.mulPose(new Matrix4f().translation(0, 0, -SleepPose.lift(roll)).rotateY(roll));
    }
}
