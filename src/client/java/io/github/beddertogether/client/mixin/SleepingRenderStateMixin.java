package io.github.beddertogether.client.mixin;

import io.github.beddertogether.client.SleepingRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
abstract class SleepingRenderStateMixin implements SleepingRenderState {
    @Unique private float beddertogether$roll;
    @Override public float beddertogether$roll() { return beddertogether$roll; }
    @Override public void beddertogether$roll(float value) { beddertogether$roll = value; }
}
