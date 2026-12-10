package io.github.beddertogether.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.beddertogether.client.SleepingViewCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
abstract class SleepingVisibilityMixin {
    // Vanilla makes an exception to first-person body culling for the sleeping camera entity.
    @WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"))
    private boolean beddertogether$showCameraEntity(LivingEntity sleeper, Operation<Boolean> original,
                                                   @Local(argsOnly = true) Camera camera) {
        return original.call(sleeper) && !((SleepingViewCamera) camera).beddertogether$isInwardView();
    }
}
