package io.github.beddertogether.mixin;

import io.github.beddertogether.connection.BedConnections;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class BedRemovalMixin {
    // Chunk unload does not call this. Occupancy changes deliberately keep the connection.
    @Inject(method = "setBlockState", at = @At("HEAD"))
    private void beddertogether$beforeStructuralChange(BlockPos pos, BlockState state, int flags,
            CallbackInfoReturnable<BlockState> cir) {
        BedConnections.beforeBlockChange((LevelChunk) (Object) this, pos, state);
    }
}
