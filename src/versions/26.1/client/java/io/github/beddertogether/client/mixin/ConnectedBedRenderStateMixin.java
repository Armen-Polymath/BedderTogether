package io.github.beddertogether.client.mixin;

import io.github.beddertogether.client.ConnectedBedRenderState;
import net.minecraft.client.renderer.blockentity.state.BedRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BedRenderState.class)
abstract class ConnectedBedRenderStateMixin implements ConnectedBedRenderState {
    @Unique private int beddertogether$side;
    @Override public int beddertogether$side() { return beddertogether$side; }
    @Override public void beddertogether$side(int side) { beddertogether$side = side; }
}
