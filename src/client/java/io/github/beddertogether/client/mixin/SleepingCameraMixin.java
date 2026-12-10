package io.github.beddertogether.client.mixin;

import io.github.beddertogether.client.SleepPose;
import io.github.beddertogether.client.SleepingViewCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class SleepingCameraMixin implements SleepingViewCamera {
    @Shadow private Entity entity;
    @Shadow private boolean detached;
    @Shadow private boolean isPanoramicMode;
    @Shadow private Vec3 position;
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private int matrixPropertiesDirty;
    @Shadow protected abstract void setPosition(Vec3 position);
    @Unique private boolean beddertogether$inwardView;

    @Override public boolean beddertogether$isInwardView() {
        return beddertogether$inwardView;
    }

    @Inject(method = "alignWithEntity", at = @At("RETURN"))
    private void beddertogether$alignSleepingEyes(float partialTicks, CallbackInfo ci) {
        beddertogether$inwardView = false;
        if (detached || isPanoramicMode || !(entity instanceof LivingEntity living)) return;
        SleepPose.Sample sample = SleepPose.sample(living, partialTicks);
        if (sample == null) return;
        beddertogether$inwardView = true;
        rotation.slerp(SleepPose.cameraRotation(sample.connection().facing(), sample.connection().inward(sample.head())), sample.progress());
        rotation.transform(0, 0, -1, forwards);
        rotation.transform(0, 1, 0, up);
        rotation.transform(-1, 0, 0, left);
        xRot = (float) Math.toDegrees(-Math.asin(Math.clamp(forwards.y, -1, 1)));
        yRot = (float) Math.toDegrees(Math.atan2(-forwards.x, forwards.z));
        setPosition(position.lerp(SleepPose.eyePosition(sample, living.getScale()), sample.progress()));
        matrixPropertiesDirty |= 3;
        // Vanilla resets rotation, basis and position on the next alignWithEntity call.
    }
}
