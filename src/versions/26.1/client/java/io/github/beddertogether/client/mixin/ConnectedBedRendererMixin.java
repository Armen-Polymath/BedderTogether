package io.github.beddertogether.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.beddertogether.client.ConnectedBedModels;
import io.github.beddertogether.client.ConnectedBedRenderState;
import io.github.beddertogether.connection.BedConnection;
import io.github.beddertogether.connection.BedConnections;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.renderer.blockentity.state.BedRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Unit;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BedRenderer.class)
abstract class ConnectedBedRendererMixin {
    @Shadow @Final private SpriteGetter sprites;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/BedBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/BedRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("RETURN"))
    private void beddertogether$extractConnection(BedBlockEntity bed, BedRenderState state, float partialTicks, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay, CallbackInfo ci) {
        BedConnection connection = bed.getLevel() == null ? null : BedConnections.connected(bed.getLevel(), bed.getBlockPos());
        ((ConnectedBedRenderState) state).beddertogether$side(connection == null ? 0 : connection.isLeft(bed.getBlockPos()) ? 1 : -1);
        if (connection != null) {
            state.color = connection.color();
            // All four pieces use identical block/sky light, avoiding a lighting seam at the join.
            int sky = 0, block = 0;
            for (BlockPos pos : connection.positions()) {
                int light = LevelRenderer.getLightCoords(bed.getLevel(), pos);
                sky = Math.max(sky, light & 0xFFFF0000);
                block = Math.max(block, light & 0xFFFF);
            }
            state.lightCoords = sky | block;
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/BedRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("HEAD"), cancellable = true)
    private void beddertogether$submitConnected(BedRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        int side = ((ConnectedBedRenderState) state).beddertogether$side();
        if (side == 0) return;
        poses.pushPose();
        poses.mulPose(BedRenderer.modelTransform(state.facing));
        collector.submitModel(ConnectedBedModels.get(state.part, side > 0), Unit.INSTANCE, poses, state.lightCoords,
                OverlayTexture.NO_OVERLAY, -1, Sheets.getBedSprite(state.color), sprites, 0, state.breakProgress);
        poses.popPose();
        ci.cancel();
    }
}
