package io.github.beddertogether.test;

import com.mojang.authlib.GameProfile;
import io.github.beddertogether.connection.BedConnections;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.UUID;

/** Real graphical smoke test. Test avatars are client-side fixtures, not a multiplayer certification. */
public final class VisualGameTest implements FabricClientGameTest {
    private static final BlockPos LEFT = new BlockPos(0, 1, -1), RIGHT = new BlockPos(1, 1, -1);

    @Override public void runTest(ClientGameTestContext context) {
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
            context.runOnClient(client -> {
                for (int i = 0; i < 2; i++) {
                    RemotePlayer avatar = new RemotePlayer(client.level, new GameProfile(new UUID(0, i + 1), "Sleeper" + i));
                    avatar.setId(900000 + i);
                    avatar.startSleeping(i == 0 ? LEFT : RIGHT);
                    client.level.addEntity(avatar);
                }
            });
            context.waitTicks(12);
            capture(context, "inward-sleeping-test-avatars");
            world.getServer().runCommand("tp @a 2.8 3 2.8 145 38");
            context.waitTicks(6);
            capture(context, "inward-sleeping-close");
            context.runOnClient(client -> client.level.removeEntity(900000, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED));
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
        }
        try (TestSingleplayerContext world = save.open()) {
            VisualTestPlatform.waitForChunks(world);
            context.waitFor(client -> BedConnections.connected(client.level, LEFT) != null);
            context.runOnClient(client -> {
                if (BedConnections.raw(client.level, LEFT.east(3)) != null) throw new AssertionError("Separate bed connected on reload");
            });
            world.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(RIGHT, Blocks.AIR.defaultBlockState()));
            context.waitFor(client -> BedConnections.raw(client.level, LEFT) == null);
        }
    }

    private static void bed(ServerLevel level, BlockPos head, String color) {
        var bed = (BedBlock) BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:" + color + "_bed"));
        var state = bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlock(head.south(), state.setValue(BedBlock.PART, BedPart.FOOT), 2);
        level.setBlock(head, state.setValue(BedBlock.PART, BedPart.HEAD), 3);
    }

    private static void capture(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
