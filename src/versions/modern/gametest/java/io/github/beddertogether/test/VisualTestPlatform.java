package io.github.beddertogether.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

final class VisualTestPlatform {
    private VisualTestPlatform() {}
    static void hideHud(Minecraft client) { if (!client.gui.hud.isHidden()) client.gui.hud.toggle(); }
    static Camera camera(Minecraft client) { return client.gameRenderer.mainCamera(); }
    static void waitForRender(TestSingleplayerContext world) { world.getConnection().waitForChunksRender(); }
    static void waitForChunks(TestSingleplayerContext world) { world.getConnection().waitForChunksDownload(); }
}
