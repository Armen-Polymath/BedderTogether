package io.github.beddertogether.client.mixin;

import io.github.beddertogether.client.SleepingRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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
        float t = Math.abs(roll) / (float) (Math.PI / 2);
        // Bring the arms forward so the lower shoulder is not buried under the mattress after rolling.
        leftArm.x += (1 - leftArm.x) * t;
        rightArm.x += (-1 - rightArm.x) * t;
        leftArm.z += (-5 - leftArm.z) * t;
        rightArm.z += (-5 - rightArm.z) * t;
        leftArm.xRot *= 1 - t;
        rightArm.xRot *= 1 - t;
        leftArm.zRot *= 1 - t;
        rightArm.zRot *= 1 - t;
    }
}
