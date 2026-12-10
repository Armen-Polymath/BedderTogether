package io.github.beddertogether.client.mixin;

import io.github.beddertogether.client.SleepingRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class SleepingArmsMixin {
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("RETURN"))
    private void beddertogether$restArms(HumanoidRenderState state, CallbackInfo ci) {
        float roll = ((SleepingRenderState) state).beddertogether$roll();
        if (roll == 0) return;
        float progress = Math.abs(roll) / (float) (Math.PI / 2);
        // The model's X inversion puts its left shoulder against the bed for a positive roll.
        beddertogether$restArm(leftArm, progress, roll > 0);
        beddertogether$restArm(rightArm, progress, roll < 0);
    }

    @Unique
    private static void beddertogether$restArm(ModelPart arm, float progress, boolean againstMattress) {
        var shoulder = arm.getInitialPose();
        // Keep the upper arm at its shoulder. Tuck the lower pivot into the torso for mattress
        // clearance, then pitch the rigid arm forward at that pivot so the cuff can rest in front.
        // Baked pivots keep the skin, its sleeve children and the chestplate aligned.
        float targetX = againstMattress ? shoulder.x() * 0.2F : shoulder.x();
        float targetZ = againstMattress ? shoulder.z() - 1.25F : shoulder.z();
        float pitch = againstMattress ? -28.0F : -6.0F;
        arm.setPos(Mth.lerp(progress, arm.x, targetX), Mth.lerp(progress, arm.y, shoulder.y()), Mth.lerp(progress, arm.z, targetZ));
        arm.setRotation(Mth.rotLerpRad(progress, arm.xRot, pitch * Mth.DEG_TO_RAD),
                Mth.rotLerpRad(progress, arm.yRot, 0), Mth.rotLerpRad(progress, arm.zRot, 0));
    }
}
