package io.github.beddertogether.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

final class VisualTestPlatform {
    private VisualTestPlatform() {}
    static void hideHud(Minecraft client) { client.options.hideGui = true; }
    static Camera camera(Minecraft client) { return client.gameRenderer.getMainCamera(); }
    static void waitForRender(TestSingleplayerContext world) { world.getClientLevel().waitForChunksRender(); }
    static void waitForChunks(TestSingleplayerContext world) { world.getClientLevel().waitForChunksDownload(); }
}
