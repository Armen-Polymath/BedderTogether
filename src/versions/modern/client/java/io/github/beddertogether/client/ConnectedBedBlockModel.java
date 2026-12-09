package io.github.beddertogether.client;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.*;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.*;
import java.util.function.Predicate;

/** Bakes connected variants from the active pack's vanilla bed models, preserving their materials and UV density. */
final class ConnectedBedBlockModel extends WrapperBlockStateModel {
    record Key(DyeColor color, Direction facing, BedPart part) {}
    private record GeometryKey(ConnectedBedBlockModel model, boolean left) {}
    private final Map<Key, ConnectedBedBlockModel> library;
    private final Mesh leftMesh, rightMesh;

    static Key key(DyeColor color, BlockState state) {
        return new Key(color, state.getValue(BedBlock.FACING), state.getValue(BedBlock.PART));
    }

    ConnectedBedBlockModel(BlockStateModel original, BlockState state, Map<Key, ConnectedBedBlockModel> library) {
        super(original);
        this.library = library;
        var source = Renderer.get().mutableMesh();
        var emitter = source.emitter();
        List<BlockStateModelPart> parts = new ArrayList<>();
        original.collectParts(RandomSource.create(0), parts);
        for (BlockStateModelPart part : parts) part.emitQuads(emitter, direction -> false);
        leftMesh = bake(source, state, true);
        rightMesh = bake(source, state, false);
    }

    @Override public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state,
                                    RandomSource random, Predicate<Direction> cullTest) {
        var connection = ClientBedConnections.connected(level, pos);
        ConnectedBedBlockModel model = connection == null ? null : library.get(key(connection.color(), state));
        if (model == null) { wrapped.emitQuads(emitter, level, pos, state, random, cullTest); return; }
        (connection.isLeft(pos) ? model.leftMesh : model.rightMesh).outputTo(emitter);
    }

    @Override public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        var connection = ClientBedConnections.connected(level, pos);
        ConnectedBedBlockModel model = connection == null ? null : library.get(key(connection.color(), state));
        return model == null ? wrapped.createGeometryKey(level, pos, state, random) : new GeometryKey(model, connection.isLeft(pos));
    }

    private static Mesh bake(MutableMesh source, BlockState state, boolean left) {
        var result = Renderer.get().mutableMesh();
        var emitter = result.emitter();
        Direction facing = state.getValue(BedBlock.FACING), right = facing.getClockWise();
        boolean head = state.getValue(BedBlock.PART) == BedPart.HEAD;
        source.forEach(quad -> {
            float minX = 1, maxX = 0, maxY = 0;
            for (int i = 0; i < 4; i++) {
                float x = across(quad, i, right);
                minX = Math.min(minX, x); maxX = Math.max(maxX, x); maxY = Math.max(maxY, quad.y(i));
            }
            // Remove all faces of the inner leg, and the complete hidden joining face of the mattress/frame.
            if (maxY <= 3.001F/16 && (left ? (minX + maxX) > 1 : (minX + maxX) < 1)) return;
            if (left ? minX > 0.999F : maxX < 0.001F) return;
            boolean fullWidth = minX < 0.001F && maxX > 0.999F;
            boolean top = quad.lightFace() == Direction.UP && Math.abs(maxY - 9F/16) < 0.001F;
            if (fullWidth && (top || quad.lightFace() == Direction.DOWN || quad.lightFace().getAxis() == facing.getAxis())) {
                if (head && top) emitPatch(emitter, quad, right, facing, 0,1,0,1,0,0.5F);
                float start = head && top ? 0.5F : 0;
                if (left) {
                    emitPatch(emitter, quad, right, facing, 0,14F/16,0,14F/16,start,1);
                    emitPatch(emitter, quad, right, facing, 14F/16,1,6F/16,8F/16,start,1);
                } else {
                    emitPatch(emitter, quad, right, facing, 0,2F/16,8F/16,10F/16,start,1);
                    emitPatch(emitter, quad, right, facing, 2F/16,1,2F/16,1,start,1);
                }
            } else {
                emitter.copyFrom(quad).ambientOcclusion(TriState.FALSE).emit();
            }
        });
        return result.immutableCopy();
    }

    private static float across(QuadView quad, int i, Direction right) {
        return 0.5F + (quad.x(i)-0.5F)*right.getStepX() + (quad.z(i)-0.5F)*right.getStepZ();
    }
    private static float along(QuadView quad, int i, Direction facing) {
        if (quad.lightFace().getAxis() != Direction.Axis.Y) return (quad.y(i)-3F/16)/(6F/16);
        return 0.5F - (quad.x(i)-0.5F)*facing.getStepX() - (quad.z(i)-0.5F)*facing.getStepZ();
    }

    /** Bilinear subdivision changes sampled columns without stretching or changing the exterior dimensions. */
    private static void emitPatch(QuadEmitter emitter, QuadView quad, Direction right, Direction facing,
                                  float x0, float x1, float u0, float u1, float y0, float y1) {
        emitter.copyFrom(quad).ambientOcclusion(TriState.FALSE);
        for (int i = 0; i < 4; i++) {
            float x = across(quad, i, right) < 0.5F ? x0 : x1;
            float sourceX = across(quad, i, right) < 0.5F ? u0 : u1;
            float y = along(quad, i, facing) < 0.5F ? y0 : y1;
            float px=0, py=0, pz=0, u=0, v=0;
            for (int j = 0; j < 4; j++) {
                boolean highX = across(quad, j, right) > 0.5F, highY = along(quad, j, facing) > 0.5F;
                float weight = (highX ? x : 1-x) * (highY ? y : 1-y);
                float uvWeight = (highX ? sourceX : 1-sourceX) * (highY ? y : 1-y);
                px += quad.x(j)*weight; py += quad.y(j)*weight; pz += quad.z(j)*weight;
                u += quad.u(j)*uvWeight; v += quad.v(j)*uvWeight;
            }
            emitter.pos(i, px, py, pz).uv(i, u, v);
        }
        emitter.emit();
    }
}
