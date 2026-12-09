package io.github.beddertogether.client;

import io.github.beddertogether.connection.BedConnection;
import io.github.beddertogether.connection.BedConnections;
import io.github.beddertogether.connection.ChunkConnections;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Publishes immutable snapshots for chunk-mesh worker threads; never reads a live server or chunk from them. */
final class ClientBedConnections {
    private static final Map<Long, ChunkConnections> CHUNKS = new ConcurrentHashMap<>();
    private static ClientLevel currentLevel;
    private ClientBedConnections() {}

    static void initialize() {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            if (currentLevel != level) { CHUNKS.clear(); currentLevel = level; }
            long key = chunk.getPos().pack();
            update(level, key, CHUNKS.get(key), chunk.getAttached(BedConnections.TYPE));
            chunk.onAttachedSet(BedConnections.TYPE).register((before, after) -> {
                if (currentLevel == level) update(level, key, before, after);
            });
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
            if (currentLevel == level) update(level, chunk.getPos().pack(), CHUNKS.get(chunk.getPos().pack()), null);
        });
    }

    static void clear() { CHUNKS.clear(); currentLevel = null; }

    private static void update(ClientLevel level, long key, ChunkConnections before, ChunkConnections after) {
        if (after == null) CHUNKS.remove(key); else CHUNKS.put(key, after);
        var sections = new HashSet<BlockPos>();
        for (ChunkConnections data : new ChunkConnections[]{before, after}) {
            if (data == null) continue;
            for (BedConnection pair : data.connections()) for (BlockPos pos : pair.positions())
                sections.add(new BlockPos(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4));
        }
        for (BlockPos section : sections) level.setSectionDirtyWithNeighbors(section.getX(), section.getY(), section.getZ());
    }

    private static BedConnection raw(BlockPos pos) {
        ChunkConnections data = CHUNKS.get(ChunkPos.pack(pos));
        return data == null ? null : data.at(pos);
    }

    static BedConnection connected(BlockAndTintGetter view, BlockPos pos) {
        if (view == BlockAndTintGetter.EMPTY) return null;
        BedConnection connection = raw(pos);
        if (connection == null) return null;
        for (BlockPos section : connection.positions()) {
            if (!connection.equals(raw(section))) return null;
            var state = view.getBlockState(section);
            if (!(state.getBlock() instanceof BedBlock)
                    || state.getValue(BedBlock.FACING) != connection.facing()
                    || state.getValue(BedBlock.PART) != (connection.isHead(section) ? BedPart.HEAD : BedPart.FOOT)) return null;
        }
        return connection;
    }
}
