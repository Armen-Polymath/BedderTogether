package io.github.beddertogether.connection;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.*;

public final class BedConnections {
    public static final AttachmentType<ChunkConnections> TYPE = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("beddertogether", "connections_v1"), builder -> builder
                    .persistent(ChunkConnections.CODEC)
                    .syncWith(ChunkConnections.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private BedConnections() {}
    public static void initialize() { /* Triggers registration on both sides. */ }

    public static boolean isVanillaBed(BlockState state) {
        if (!(state.getBlock() instanceof BedBlock)) return false;
        Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key != null && key.getNamespace().equals("minecraft");
    }

    /** Never request or generate a missing chunk, including during rendering and chunk load events. */
    public static LevelChunk loadedChunk(Level level, BlockPos pos) {
        return level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) instanceof LevelChunk chunk ? chunk : null;
    }

    public static BedConnection raw(Level level, BlockPos pos) {
        LevelChunk chunk = loadedChunk(level, pos);
        if (chunk == null) return null;
        ChunkConnections data = chunk.getAttached(TYPE);
        return data == null ? null : data.at(pos);
    }

    public static BedConnection connected(Level level, BlockPos pos) {
        BedConnection connection = raw(level, pos);
        return connection != null && validate(level, connection) == Validity.VALID ? connection : null;
    }

    public enum Validity { VALID, INVALID, UNLOADED }

    public static Validity validate(Level level, BedConnection connection) {
        boolean unloaded = false;
        for (BlockPos pos : connection.positions()) {
            LevelChunk chunk = loadedChunk(level, pos);
            if (chunk == null) { unloaded = true; continue; }
            BlockState state = chunk.getBlockState(pos);
            ChunkConnections data = chunk.getAttached(TYPE);
            BedConnection other = data == null ? null : data.at(pos);
            if (!(state.getBlock() instanceof BedBlock)
                    || state.getValue(BedBlock.FACING) != connection.facing()
                    || state.getValue(BedBlock.PART) != (connection.isHead(pos) ? BedPart.HEAD : BedPart.FOOT)
                    || !connection.equals(other)) return Validity.INVALID;
        }
        // Check the head/foot identity as well as geometry: mixed colours are only allowed laterally.
        for (BlockPos head : List.of(connection.leftHead(), connection.rightHead())) {
            BlockPos foot = head.relative(connection.facing().getOpposite());
            LevelChunk a = loadedChunk(level, head), b = loadedChunk(level, foot);
            if (a != null && b != null && a.getBlockState(head).getBlock() != b.getBlockState(foot).getBlock()) return Validity.INVALID;
        }
        return unloaded ? Validity.UNLOADED : Validity.VALID;
    }

    public static boolean afterPlacement(ServerLevel level, BlockPos placedPos, boolean secondaryUse) {
        if (secondaryUse) return false;
        BlockState state = level.getBlockState(placedPos);
        if (!isVanillaBed(state)) return false;
        Direction facing = state.getValue(BedBlock.FACING);
        BlockPos head = state.getValue(BedBlock.PART) == BedPart.HEAD ? placedPos : placedPos.relative(facing);
        if (!eligible(level, head, facing)) return false;
        // Mirrors the predictable automatic candidate ordering in vanilla ChestBlock.
        for (Direction side : List.of(facing.getClockWise(), facing.getCounterClockWise())) {
            BlockPos candidate = head.relative(side);
            if (!eligible(level, candidate, facing)) continue;
            BedBlock existing = (BedBlock) level.getBlockState(candidate).getBlock();
            BlockPos leftHead = side == facing.getClockWise() ? head : candidate;
            BedConnection connection = new BedConnection(UUID.randomUUID(), leftHead, facing, existing.getColor());
            // Preflight every copy before making any mutation.
            Map<LevelChunk, ChunkConnections> updates = new LinkedHashMap<>();
            for (LevelChunk chunk : chunks(level, connection)) {
                ChunkConnections current = chunk.getAttachedOrElse(TYPE, ChunkConnections.EMPTY);
                if (current.connections().size() >= ChunkConnections.MAX_CONNECTIONS) return false;
                // A stale copy may mention a position in another chunk that has already forgotten it.
                for (BlockPos pos : connection.positions()) {
                    BedConnection old = current.at(pos);
                    if (old != null) {
                        if (validate(level, old) != Validity.INVALID) return false;
                        current = current.without(old.id());
                    }
                }
                updates.put(chunk, current.with(connection));
            }
            updates.forEach((chunk, data) -> chunk.setAttached(TYPE, data));
            return true;
        }
        return false;
    }

    private static boolean eligible(ServerLevel level, BlockPos head, Direction facing) {
        BlockPos foot = head.relative(facing.getOpposite());
        LevelChunk hc = loadedChunk(level, head), fc = loadedChunk(level, foot);
        if (hc == null || fc == null) return false;
        BlockState hs = hc.getBlockState(head), fs = fc.getBlockState(foot);
        if (!isVanillaBed(hs) || fs.getBlock() != hs.getBlock()
                || hs.getValue(BedBlock.FACING) != facing || fs.getValue(BedBlock.FACING) != facing
                || hs.getValue(BedBlock.PART) != BedPart.HEAD || fs.getValue(BedBlock.PART) != BedPart.FOOT) return false;
        for (BlockPos pos : List.of(head, foot)) {
            BedConnection old = raw(level, pos);
            if (old != null) {
                if (validate(level, old) == Validity.INVALID) disconnect(level, old);
                else return false;
            }
        }
        return true;
    }

    private static Set<LevelChunk> chunks(Level level, BedConnection connection) {
        Set<LevelChunk> result = new LinkedHashSet<>();
        for (BlockPos pos : connection.positions()) {
            LevelChunk chunk = loadedChunk(level, pos);
            if (chunk != null) result.add(chunk);
        }
        return result;
    }

    public static void disconnect(ServerLevel level, BedConnection connection) {
        for (LevelChunk chunk : chunks(level, connection)) {
            ChunkConnections data = chunk.getAttached(TYPE);
            if (data == null || data.connections().stream().noneMatch(c -> c.id().equals(connection.id()))) continue;
            ChunkConnections remaining = data.without(connection.id());
            chunk.setAttached(TYPE, remaining.connections().isEmpty() ? null : remaining);
        }
    }

    public static void beforeBlockChange(LevelChunk chunk, BlockPos pos, BlockState replacement) {
        if (!(chunk.getLevel() instanceof ServerLevel level)) return;
        ChunkConnections data = chunk.getAttached(TYPE);
        BedConnection connection = data == null ? null : data.at(pos);
        if (connection == null) return;
        BlockState old = chunk.getBlockState(pos);
        if (old.getBlock() != replacement.getBlock()
                || !(replacement.getBlock() instanceof BedBlock)
                || old.getValue(BedBlock.FACING) != replacement.getValue(BedBlock.FACING)
                || old.getValue(BedBlock.PART) != replacement.getValue(BedBlock.PART)) disconnect(level, connection);
    }

    /** Called once for loaded chunks and their loaded neighbours, never as a world scan. */
    public static void validateChunk(ServerLevel level, LevelChunk chunk) {
        ChunkConnections data = chunk.getAttached(TYPE);
        if (data == null) return;
        for (BedConnection connection : data.connections()) {
            boolean belongs = connection.positions().stream().anyMatch(p -> (p.getX() >> 4) == chunk.getPos().x() && (p.getZ() >> 4) == chunk.getPos().z());
            if (!belongs) {
                ChunkConnections current = chunk.getAttached(TYPE);
                if (current != null) chunk.setAttached(TYPE, current.without(connection.id()));
            } else if (validate(level, connection) == Validity.INVALID) disconnect(level, connection);
        }
    }
}
