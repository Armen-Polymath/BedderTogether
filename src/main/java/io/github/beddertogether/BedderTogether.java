package io.github.beddertogether;

import io.github.beddertogether.connection.BedConnections;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.*;

public final class BedderTogether implements ModInitializer {
    private static final Map<ServerLevel, Set<ChunkPos>> PENDING_VALIDATION = new IdentityHashMap<>();

    @Override public void onInitialize() {
        BedConnections.initialize();
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
                PENDING_VALIDATION.computeIfAbsent(level, key -> new HashSet<>()).add(chunk.getPos()));
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            Set<ChunkPos> pending = PENDING_VALIDATION.remove(level);
            if (pending == null) return;
            Set<LevelChunk> loaded = new HashSet<>();
            for (ChunkPos pos : pending) {
                // A 2x2 bed can cross both axes at a chunk corner.
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    if (level.getChunkSource().getChunk(pos.x() + x, pos.z() + z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)
                        loaded.add(chunk);
                }
            }
            loaded.forEach(chunk -> BedConnections.validateChunk(level, chunk));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PENDING_VALIDATION.clear());
    }
}
