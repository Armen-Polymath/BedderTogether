package io.github.beddertogether.connection;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;

import java.util.*;

/** Immutable snapshot with a derived O(1) position index. No per-frame map construction. */
public final class ChunkConnections {
    // 26 bytes/record on the wire. This bounds allocation and fits below Fabric's 1 MiB limit.
    public static final int MAX_CONNECTIONS = 32768;
    public static final ChunkConnections EMPTY = new ChunkConnections(List.of());
    public static final Codec<ChunkConnections> CODEC = BedConnection.CODEC.listOf(0, MAX_CONNECTIONS)
            .comapFlatMap(ChunkConnections::decode, ChunkConnections::connections);
    public static final StreamCodec<RegistryFriendlyByteBuf, ChunkConnections> STREAM_CODEC = new StreamCodec<>() {
        @Override public ChunkConnections decode(RegistryFriendlyByteBuf buffer) {
            int count = buffer.readVarInt();
            if (count < 0 || count > MAX_CONNECTIONS) throw new DecoderException("Invalid bed connection count");
            List<BedConnection> values = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                UUID id = buffer.readUUID();
                BlockPos head = buffer.readBlockPos();
                int facing = buffer.readUnsignedByte();
                int color = buffer.readUnsignedByte();
                if (facing > 3 || color > 15) throw new DecoderException("Invalid bed connection enum");
                values.add(new BedConnection(id, head, Direction.from2DDataValue(facing), DyeColor.byId(color)));
            }
            return ChunkConnections.decode(values).getOrThrow(DecoderException::new);
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ChunkConnections value) {
            buffer.writeVarInt(value.connections.size());
            for (BedConnection connection : value.connections) {
                buffer.writeUUID(connection.id());
                buffer.writeBlockPos(connection.leftHead());
                buffer.writeByte(connection.facing().get2DDataValue());
                buffer.writeByte(connection.color().getId());
            }
        }
    };

    private final List<BedConnection> connections;
    private final Map<BlockPos, BedConnection> byPosition;

    public ChunkConnections(List<BedConnection> values) {
        if (values.size() > MAX_CONNECTIONS) throw new IllegalArgumentException("Too many bed connections in one chunk");
        connections = List.copyOf(values);
        Map<BlockPos, BedConnection> index = new HashMap<>();
        Set<UUID> identities = new HashSet<>();
        for (BedConnection connection : connections) {
            if (!connection.facing().getAxis().isHorizontal() || !identities.add(connection.id()))
                throw new IllegalArgumentException("Invalid or duplicated bed connection");
            for (BlockPos pos : connection.positions()) {
                if (index.putIfAbsent(pos, connection) != null)
                    throw new IllegalArgumentException("Overlapping bed connections");
            }
        }
        byPosition = Map.copyOf(index);
    }

    private static DataResult<ChunkConnections> decode(List<BedConnection> values) {
        try { return DataResult.success(new ChunkConnections(values)); }
        catch (IllegalArgumentException ex) { return DataResult.error(ex::getMessage); }
    }

    public List<BedConnection> connections() { return connections; }
    public BedConnection at(BlockPos pos) { return byPosition.get(pos); }
    public ChunkConnections with(BedConnection connection) {
        List<BedConnection> values = new ArrayList<>(connections);
        values.add(connection);
        return new ChunkConnections(values);
    }
    public ChunkConnections without(UUID id) {
        return new ChunkConnections(connections.stream().filter(connection -> !connection.id().equals(id)).toList());
    }
}
