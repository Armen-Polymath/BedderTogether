package io.github.beddertogether.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Path;

final class SleepingCameraViewTest {
    private SleepingCameraViewTest() {}

    static void verify(ClientGameTestContext context, int classicId, int slimId) {
        try {
            verifyView(context, classicId, PlayerModelType.WIDE, 1, "classic");
            verifyView(context, slimId, PlayerModelType.SLIM, -1, "slim");
        } finally {
            context.runOnClient(client -> client.setCameraEntity(client.player));
        }
    }

    private static void verifyView(ClientGameTestContext context, int id, PlayerModelType width, int direction, String name) {
        context.runOnClient(client -> {
            if (!(client.level.getEntity(id) instanceof RemotePlayer viewer) || !viewer.isSleeping() || viewer.getSkin().model() != width)
                throw new AssertionError("Unexpected " + name + " sleeping camera fixture");
            client.options.setCameraType(CameraType.FIRST_PERSON);
            client.setCameraEntity(viewer);
        });
        context.waitFor(client -> VisualTestPlatform.camera(client).forwardVector().x() * direction > 0.99);
        context.waitTicks(3);
        Path clearView = capture(context, name + "-first-person");
        try {
            // An oversized helmet deliberately intersects the eye point if vanilla submits the viewer's model.
            context.runOnClient(client -> ((RemotePlayer) client.getCameraEntity()).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DRAGON_HEAD)));
            context.waitTicks(3);
            Path helmetView = capture(context, name + "-first-person-own-dragon-head");
            assertUnchangedSightline(clearView, helmetView, name);
        } finally {
            context.runOnClient(client -> ((RemotePlayer) client.getCameraEntity()).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
        }
    }

    private static Path capture(ClientGameTestContext context, String name) {
        return context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    private static void assertUnchangedSightline(Path clearView, Path helmetView, String name) {
        try {
            var clear = ImageIO.read(clearView.toFile());
            var helmet = ImageIO.read(helmetView.toFile());
            int facePixels = 0;
            int changed = 0;
            // The partner's face fills the central area. Sample there to avoid unrelated world animation.
            for (int y = 240; y < 480; y++) {
                for (int x = 520; x < 760; x++) {
                    int color = clear.getRGB(x, y);
                    int red = (color >> 16) & 255, green = (color >> 8) & 255, blue = color & 255;
                    // Both fixtures use Ari. The face is warm brown against the cool sky and gray armor.
                    if (red > 64 && red > green + 15 && green > blue + 4) facePixels++;
                    if (color != helmet.getRGB(x, y)) changed++;
                }
            }
            if (facePixels < 240 * 240 / 2)
                throw new AssertionError(name + " view: the partner's face did not occupy the center of the screen");
            if (changed > 240 * 240 / 10)
                throw new AssertionError(name + " view: the viewer's own headgear changed " + changed + " face-area pixels");
        } catch (IOException ex) {
            throw new AssertionError("Could not read " + name + " sleeping camera captures", ex);
        }
    }
}
