package io.github.beddertogether.test;

import com.mojang.serialization.JsonOps;
import io.github.beddertogether.connection.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class ConnectionGameTests {
    private static BedBlock bed(DyeColor color) { return (BedBlock) BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(color.getName() + "_bed")); }
    private static BedBlock redBed() { return bed(DyeColor.RED); }
    private static BedBlock blueBed() { return bed(DyeColor.BLUE); }
    private static final BlockPos CENTRE = new BlockPos(3, 2, 3);

    /** Exercises the actual item placement and Mixin, including secondary use. */
    private static BlockPos place(GameTestHelper test, BlockPos relativeFoot, BedBlock bed, Direction facing, boolean sneak) {
        ServerLevel level = test.getLevel();
        BlockPos foot = test.absolutePos(relativeFoot);
        level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(foot.relative(facing).below(), Blocks.STONE.defaultBlockState());
        Player player = test.makeMockPlayer(GameType.CREATIVE);
        player.setYRot(facing.toYRot());
        player.setShiftKeyDown(sneak);
        ItemStack stack = new ItemStack(bed.asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(foot.below()).add(0, 0.5, 0), Direction.UP, foot.below(), false);
        BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
        test.assertTrue(((BlockItem) bed.asItem()).place(context).consumesAction(), "Bed item placement succeeded");
        return foot.relative(facing);
    }

    private static void clear(GameTestHelper test) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) test.setBlock(x, 2, z, Blocks.AIR);
    }

    @GameTest public void connectionsAllDirectionsAndBothSides(GameTestHelper test) {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int sign : new int[]{1, -1}) {
            clear(test);
            BlockPos first = place(test, CENTRE, (BedBlock) redBed(), facing, false);
            BlockPos second = place(test, CENTRE.relative(facing.getClockWise(), sign), (BedBlock) blueBed(), facing, false);
            BedConnection connection = BedConnections.connected(test.getLevel(), first);
            test.assertTrue(connection != null && connection.equals(BedConnections.connected(test.getLevel(), second)), "Both beds have one reciprocal pair");
            test.assertTrue(connection.color() == ((BedBlock) redBed()).getColor(), "First-placed red dominates");
            test.assertTrue(test.getLevel().getBlockState(second).is(blueBed()), "Underlying blue bed is unchanged");
        }
        test.succeed();
    }

    @GameTest public void allDyeColorsCanBeDominant(GameTestHelper test) {
        for (DyeColor color : DyeColor.values()) {
            clear(test);
            BlockPos first = place(test, CENTRE, bed(color), Direction.NORTH, false);
            place(test, CENTRE.east(), bed(DyeColor.WHITE), Direction.NORTH, false);
            BedConnection connection = BedConnections.connected(test.getLevel(), first);
            test.assertTrue(connection != null && connection.color() == color, "First bed dominates for " + color);
        }
        test.succeed();
    }

    @GameTest public void explosionClearsConnections(GameTestHelper test) {
        BlockPos first = place(test, CENTRE, redBed(), Direction.NORTH, false);
        BlockPos second = place(test, CENTRE.east(), blueBed(), Direction.NORTH, false);
        Vec3 center = Vec3.atCenterOf(first);
        test.getLevel().explode(null, center.x, center.y, center.z, 1.5F, Level.ExplosionInteraction.TNT);
        test.assertTrue(!test.getLevel().getBlockState(first).is(redBed()), "Explosion destroys its target bed");
        test.assertTrue(BedConnections.raw(test.getLevel(), first) == null && BedConnections.raw(test.getLevel(), second) == null,
                "Explosion clears both connection references");
        test.succeed();
    }

    @GameTest public void sneakPlacementStaysSeparate(GameTestHelper test) {
        BlockPos first = place(test, CENTRE, (BedBlock) redBed(), Direction.NORTH, false);
        BlockPos second = place(test, CENTRE.east(), (BedBlock) redBed(), Direction.NORTH, true);
        test.getLevel().updateNeighborsAt(first, redBed());
        BedConnections.validateChunk(test.getLevel(), test.getLevel().getChunkAt(first));
        test.assertTrue(BedConnections.raw(test.getLevel(), first) == null && BedConnections.raw(test.getLevel(), second) == null, "Sneak pair stays separate after updates and validation");
        test.succeed();
    }

    @GameTest public void thirdAndFourthBedsFormTwoPairs(GameTestHelper test) {
        BlockPos first = place(test, new BlockPos(1,2,3), (BedBlock) redBed(), Direction.NORTH, false);
        place(test, new BlockPos(2,2,3), (BedBlock) redBed(), Direction.NORTH, false);
        BedConnection original = BedConnections.connected(test.getLevel(), first);
        BlockPos third = place(test, new BlockPos(3,2,3), (BedBlock) blueBed(), Direction.NORTH, false);
        test.assertTrue(BedConnections.raw(test.getLevel(), third) == null, "Third bed stays single");
        place(test, new BlockPos(4,2,3), (BedBlock) blueBed(), Direction.NORTH, false);
        test.assertTrue(original.equals(BedConnections.connected(test.getLevel(), first)), "Existing pair is unchanged");
        test.assertTrue(BedConnections.connected(test.getLevel(), third) != null && !original.equals(BedConnections.connected(test.getLevel(), third)), "Fourth bed forms a separate pair");
        test.succeed();
    }

    @GameTest public void commandRemovalEverySectionAndSide(GameTestHelper test) {
        for (int side = 0; side < 2; side++) for (boolean head : new boolean[]{true, false}) {
            clear(test);
            BlockPos first = place(test, CENTRE, (BedBlock) redBed(), Direction.NORTH, false);
            BlockPos second = place(test, CENTRE.east(), (BedBlock) blueBed(), Direction.NORTH, false);
            BlockPos removed = side == 0 ? first : second;
            if (!head) removed = removed.south();
            // Flag 2 suppresses neighbour updates, like a low-level command/mod replacement.
            test.getLevel().setBlock(removed, Blocks.AIR.defaultBlockState(), 2);
            test.assertTrue(BedConnections.raw(test.getLevel(), side == 0 ? second : first) == null, "Other bed loses metadata immediately");
            test.assertTrue(test.getLevel().getBlockState(side == 0 ? second : first).is(side == 0 ? blueBed() : redBed()), "Surviving bed identity preserved");
        }
        test.succeed();
    }

    @GameTest public void occupancyDoesNotDisconnect(GameTestHelper test) {
        BlockPos first = place(test, CENTRE, (BedBlock) redBed(), Direction.NORTH, false);
        place(test, CENTRE.east(), (BedBlock) blueBed(), Direction.NORTH, false);
        BedConnection original = BedConnections.connected(test.getLevel(), first);
        BlockState state = test.getLevel().getBlockState(first);
        test.getLevel().setBlockAndUpdate(first, state.setValue(BedBlock.OCCUPIED, true));
        test.assertTrue(original != null && original.equals(BedConnections.connected(test.getLevel(), first)), "Occupancy retains pair");
        test.succeed();
    }

    @GameTest public void twoPlayersKeepIndependentBeds(GameTestHelper test) {
        BlockPos first = place(test, CENTRE, redBed(), Direction.NORTH, false);
        BlockPos second = place(test, CENTRE.east(), blueBed(), Direction.NORTH, false);
        Player left = test.makeMockPlayer(GameType.SURVIVAL);
        Player right = test.makeMockPlayer(GameType.SURVIVAL);
        left.startSleeping(first);
        right.startSleeping(second);
        test.assertTrue(left.getSleepingPos().filter(first::equals).isPresent()
                        && right.getSleepingPos().filter(second::equals).isPresent(),
                "Each player retains their own sleeping position");
        test.assertTrue(test.getLevel().getBlockState(first).getValue(BedBlock.OCCUPIED)
                        && test.getLevel().getBlockState(second).getValue(BedBlock.OCCUPIED),
                "Both vanilla occupancy flags are set");
        right.stopSleeping();
        test.assertTrue(left.isSleeping() && test.getLevel().getBlockState(first).getValue(BedBlock.OCCUPIED)
                        && !test.getLevel().getBlockState(second).getValue(BedBlock.OCCUPIED),
                "Waking on one half leaves the other occupied");
        test.succeed();
    }

    @GameTest public void clockwiseCandidateWinsTie(GameTestHelper test) {
        BlockPos west = place(test, CENTRE.west(), blueBed(), Direction.NORTH, false);
        BlockPos east = place(test, CENTRE.east(), redBed(), Direction.NORTH, false);
        BlockPos middle = place(test, CENTRE, blueBed(), Direction.NORTH, false);
        BedConnection connection = BedConnections.connected(test.getLevel(), middle);
        test.assertTrue(connection != null && connection.inward(middle) == Direction.EAST
                        && east.equals(connection.rightHead()) && BedConnections.raw(test.getLevel(), west) == null,
                "Clockwise bed is selected when both sides are eligible");
        test.succeed();
    }

    @GameTest public void mismatchedFacingAndAlignmentStaySingle(GameTestHelper test) {
        for (Direction secondFacing : List.of(Direction.SOUTH, Direction.EAST, Direction.WEST)) {
            clear(test);
            BlockPos first = place(test, CENTRE, (BedBlock) redBed(), Direction.NORTH, false);
            place(test, CENTRE.east(2), (BedBlock) blueBed(), secondFacing, false);
            test.assertTrue(BedConnections.raw(test.getLevel(), first) == null, "Perpendicular or reversed bed remains separate");
        }
        clear(test);
        BlockPos first = place(test, CENTRE, (BedBlock) redBed(), Direction.NORTH, false);
        place(test, CENTRE.east().north(), (BedBlock) blueBed(), Direction.NORTH, false);
        test.assertTrue(BedConnections.raw(test.getLevel(), first) == null, "Offset bed stays separate");
        test.succeed();
    }

    @GameTest public void persistenceCodecRestoresPair(GameTestHelper test) {
        BlockPos first = place(test, CENTRE, (BedBlock) redBed(), Direction.NORTH, false);
        place(test, CENTRE.east(), (BedBlock) blueBed(), Direction.NORTH, false);
        var chunk = test.getLevel().getChunkAt(first);
        ChunkConnections data = chunk.getAttached(BedConnections.TYPE);
        var encoded = ChunkConnections.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        ChunkConnections restored = ChunkConnections.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        chunk.setAttached(BedConnections.TYPE, restored);
        test.assertTrue(data.at(first).equals(BedConnections.connected(test.getLevel(), first)), "Persisted connection survives codec round trip");
        test.succeed();
    }

    @GameTest public void staleMetadataCannotConnectReplacement(GameTestHelper test) {
        BlockPos first = place(test, CENTRE, (BedBlock) redBed(), Direction.NORTH, false);
        BlockPos second = place(test, CENTRE.east(), (BedBlock) blueBed(), Direction.NORTH, false);
        var chunk = test.getLevel().getChunkAt(first);
        ChunkConnections stale = chunk.getAttached(BedConnections.TYPE);
        test.getLevel().setBlockAndUpdate(second, Blocks.AIR.defaultBlockState());
        chunk.setAttached(BedConnections.TYPE, stale);
        test.assertTrue(BedConnections.connected(test.getLevel(), first) == null, "Stale data does not render a pair");
        BedConnections.validateChunk(test.getLevel(), chunk);
        test.assertTrue(BedConnections.raw(test.getLevel(), first) == null, "Stale metadata is cleaned");
        test.succeed();
    }
}
