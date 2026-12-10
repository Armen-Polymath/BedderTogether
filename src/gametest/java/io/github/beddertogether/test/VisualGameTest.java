package io.github.beddertogether.test;

import com.mojang.authlib.GameProfile;
import io.github.beddertogether.client.SleepPose;
import io.github.beddertogether.connection.BedConnections;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.UUID;
import java.util.Properties;
import org.joml.Vector3f;

/** Real graphical smoke test. Test avatars are client-side fixtures, not a multiplayer certification. */
public final class VisualGameTest implements FabricClientGameTest {
    private static final BlockPos LEFT = new BlockPos(0, 1, -1), RIGHT = new BlockPos(1, 1, -1);

    @Override public void runTest(ClientGameTestContext context) {
        verifyCameraAxes();
        context.runOnClient(client -> SleepingArmPoseTest.verify(client.getEntityModels()));
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            save = world.getWorldSave();
            world.getServer().runCommand("gamerule players_sleeping_percentage 101");
            world.getServer().runCommand("time set noon");
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                for (int x = -6; x <= 8; x++) for (int z = -6; z <= 8; z++) level.setBlockAndUpdate(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState());
                bed(level, LEFT, "red");
                bed(level, RIGHT, "blue");
                if (!BedConnections.afterPlacement(level, RIGHT, false)) throw new AssertionError("Scene pair was not created");
                bed(level, LEFT.east(3), "red");
                bed(level, LEFT.east(4), "blue");
            });
            world.getServer().runCommand("tp @a 4 3 6 155 25");
            context.runOnClient(VisualTestPlatform::hideHud);
            VisualTestPlatform.waitForRender(world);
            context.waitFor(client -> BedConnections.connected(client.level, LEFT) != null);
            context.waitTicks(12);
            capture(context, "connected-and-separate");
            context.runOnClient(client -> placeSleepers(client.level, false, false));
            context.waitTicks(12);
            capture(context, "inward-sleeping-test-avatars");
            world.getServer().runCommand("tp @a 2.8 3 2.8 145 38");
            context.waitTicks(6);
            capture(context, "inward-sleeping-close");
            context.runOnClient(client -> placeSleepers(client.level, true, true));
            context.waitTicks(12);
            world.getServer().runCommand("tp @a 2.8 3 2.8 145 38");
            context.waitTicks(6);
            capture(context, "inward-sleeping-armored");
            SleepingCameraViewTest.verify(context, 900000, 900001);
            context.runOnClient(client -> client.level.removeEntity(900000, Entity.RemovalReason.DISCARDED));
            world.getServer().runCommand("time set midnight");
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().startSleeping(LEFT));
            context.waitFor(client -> client.player.getSleepingPos().filter(LEFT::equals).isPresent());
            context.setScreen(() -> null);
            context.waitTicks(12);
            capture(context, "first-person-left");
            context.runOnClient(client -> {
                var camera = VisualTestPlatform.camera(client);
                if (camera.forwardVector().x() < 0.99 || Math.abs(camera.forwardVector().y()) > 0.01 || camera.upVector().z() > -0.99)
                    throw new AssertionError("Camera does not look east with north screen-up: " + camera.forwardVector() + "/" + camera.upVector()
                            + ", sleeping " + client.player.getSleepingPos() + ", camera at " + camera.position()
                            + ", entity is local player " + (camera.entity() == client.player));
            });
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().stopSleeping());
            context.waitFor(client -> !client.player.isSleeping());
            world.getServer().runCommand("tp @a 4 3 6 155 25");
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (VisualTestPlatform.camera(client).upVector().y() < 0.8) throw new AssertionError("Camera roll persisted after waking");
            });
            capturePalette(context, world);
        }
        try (TestSingleplayerContext world = save.open()) {
            VisualTestPlatform.waitForChunks(world);
            context.waitFor(client -> BedConnections.connected(client.level, LEFT) != null);
            context.runOnClient(client -> {
                if (BedConnections.raw(client.level, LEFT.east(3)) != null) throw new AssertionError("Separate bed connected on reload");
            });
            world.getServer().runCommand("time set midnight");
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().startSleeping(RIGHT));
            context.waitFor(client -> client.player.getSleepingPos().filter(RIGHT::equals).isPresent()
                    && VisualTestPlatform.camera(client).forwardVector().x() < -0.99
                    && VisualTestPlatform.camera(client).upVector().z() < -0.99);
            world.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(LEFT, Blocks.AIR.defaultBlockState()));
            context.waitFor(client -> BedConnections.raw(client.level, LEFT) == null);
            context.waitFor(client -> client.player.isSleeping() && VisualTestPlatform.camera(client).upVector().y() > 0.99);
        }
        verifyDedicatedTracking(context);
    }

    private static void placeSleepers(ClientLevel level, boolean swapSides, boolean armored) {
        level.removeEntity(900000, Entity.RemovalReason.DISCARDED);
        level.removeEntity(900001, Entity.RemovalReason.DISCARDED);
        for (int i = 0; i < 2; i++) {
            int entityId = 900000 + i;
            boolean slim = (i == 0) != swapSides;
            // These UUIDs select the same default skin with the two different baked arm widths.
            GameProfile profile = new GameProfile(new UUID(0, slim ? 1 : 10), slim ? "SlimSleeper" : "ClassicSleeper");
            var avatar = new RemotePlayer(level, profile) {
                @Override public boolean isModelPartShown(PlayerModelPart part) {
                    return part == PlayerModelPart.LEFT_SLEEVE || part == PlayerModelPart.RIGHT_SLEEVE;
                }
            };
            if (avatar.getSkin().model() != (slim ? PlayerModelType.SLIM : PlayerModelType.WIDE))
                throw new AssertionError("Wrong arm width for screenshot fixture " + profile.name());
            avatar.setId(entityId);
            if (armored) avatar.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            avatar.startSleeping(i == 0 ? LEFT : RIGHT);
            level.addEntity(avatar);
            if (!avatar.isSleeping() || level.getEntity(entityId) != avatar)
                throw new AssertionError("Could not place sleeping fixture " + profile.name());
        }
    }

    private static void verifyCameraAxes() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (Direction inward : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
                var orientation = SleepPose.cameraRotation(facing, inward);
                var forward = orientation.transform(0, 0, -1, new Vector3f());
                var up = orientation.transform(0, 1, 0, new Vector3f());
                if (forward.distance(inward.getUnitVec3f()) > 0.0001F || up.distance(facing.getUnitVec3f()) > 0.0001F)
                    throw new AssertionError("Invalid sleeping camera basis for " + facing + " toward " + inward);
            }
        }
    }

    private static void verifyDedicatedTracking(ClientGameTestContext context) {
        // NW head at (15, 15) and south/east partners straddle both chunk axes.
        BlockPos first = new BlockPos(15, 1, 15);
        BlockPos second = first.east();
        Properties properties = new Properties();
        properties.setProperty("server-ip", "127.0.0.1");
        try (var dedicated = context.worldBuilder().createServer(properties)) {
            try (var connection = dedicated.connect()) {
                dedicated.runCommand("tp @a 15.5 3 19.5 180 25");
                context.waitFor(client -> client.level != null && client.level.hasChunkAt(first) && client.level.hasChunkAt(second.south()));
                dedicated.runOnServer(server -> {
                    ServerLevel level = server.overworld();
                    bed(level, first, "green");
                    bed(level, second, "pink");
                    if (!BedConnections.afterPlacement(level, second.south(), false)) throw new AssertionError("Cross-corner pair was not created");
                });
                context.waitFor(client -> BedConnections.connected(client.level, first) != null);
            }
            try (var reconnected = dedicated.connect()) {
                context.waitFor(client -> BedConnections.connected(client.level, second) != null);
                dedicated.runOnServer(server -> server.overworld().setBlockAndUpdate(second.south(), Blocks.AIR.defaultBlockState()));
                context.waitFor(client -> BedConnections.connected(client.level, first) == null
                        && BedConnections.raw(client.level, first) == null);
            }
        }
    }

    private static void bed(ServerLevel level, BlockPos head, String color) {
        bed(level, head, color, Direction.NORTH);
    }

    private static void bed(ServerLevel level, BlockPos head, String color, Direction facing) {
        var bed = (BedBlock) BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:" + color + "_bed"));
        var state = bed.defaultBlockState().setValue(BedBlock.FACING, facing);
        BlockPos foot = head.relative(facing.getOpposite());
        level.setBlockAndUpdate(head.below(), Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(foot.below(), Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlock(foot, state.setValue(BedBlock.PART, BedPart.FOOT), 2);
        level.setBlock(head, state.setValue(BedBlock.PART, BedPart.HEAD), 3);
    }

    private static void capturePalette(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("time set noon");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            DyeColor[] colors = DyeColor.values();
            for (int i = 0; i < colors.length; i++) {
                Direction facing = Direction.from2DDataValue(i % 4);
                BlockPos head = paletteHead(i);
                BlockPos adjacent = head.relative(facing.getClockWise());
                bed(level, head, colors[i].getName(), facing);
                bed(level, adjacent, "red", facing);
                if (!BedConnections.afterPlacement(level, adjacent, false)) throw new AssertionError("Could not place colour " + colors[i]);
            }
        });
        world.getServer().runCommand("tp @a 28.5 14.5 28.5 180 90");
        VisualTestPlatform.waitForRender(world);
        context.waitFor(client -> {
            for (DyeColor color : DyeColor.values()) {
                var pair = BedConnections.connected(client.level, paletteHead(color.getId()));
                if (pair == null || pair.color() != color) return false;
            }
            return true;
        });
        context.waitTicks(10);
        capture(context, "all-colours-and-orientations");
        world.getServer().runCommand("tp @a 4 3 6 155 25");
        context.waitTicks(4);
    }

    private static BlockPos paletteHead(int index) {
        return new BlockPos(22 + index % 4 * 4, 1, 22 + index / 4 * 4);
    }

    private static void capture(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
