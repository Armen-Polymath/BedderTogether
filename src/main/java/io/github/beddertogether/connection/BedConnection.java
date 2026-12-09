package io.github.beddertogether.connection;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.DyeColor;

import java.util.List;
import java.util.UUID;

/** Left/right are viewed from the foot toward the head; facing points toward the head. */
public record BedConnection(UUID id, BlockPos leftHead, Direction facing, DyeColor color) {
    public static final Codec<BedConnection> CODEC = RecordCodecBuilder.<BedConnection>create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(BedConnection::id),
            BlockPos.CODEC.fieldOf("left_head").forGetter(BedConnection::leftHead),
            Direction.CODEC.fieldOf("facing").forGetter(BedConnection::facing),
            DyeColor.CODEC.fieldOf("color").forGetter(BedConnection::color)
    ).apply(instance, BedConnection::new)).validate(connection -> connection.facing.getAxis().isHorizontal()
            ? DataResult.success(connection) : DataResult.error(() -> "Bed connection facing must be horizontal"));

    public BedConnection {
        leftHead = leftHead.immutable();
    }

    public BlockPos rightHead() { return leftHead.relative(facing.getClockWise()); }
    public BlockPos leftFoot() { return leftHead.relative(facing.getOpposite()); }
    public BlockPos rightFoot() { return rightHead().relative(facing.getOpposite()); }
    public List<BlockPos> positions() { return List.of(leftHead, rightHead(), leftFoot(), rightFoot()); }
    public boolean isLeft(BlockPos pos) { return pos.equals(leftHead) || pos.equals(leftFoot()); }
    public boolean isHead(BlockPos pos) { return pos.equals(leftHead) || pos.equals(rightHead()); }
    public Direction inward(BlockPos pos) { return isLeft(pos) ? facing.getClockWise() : facing.getCounterClockWise(); }
}
