# Validation and manual tests

## Automated coverage

The 1.0.0, 1.0.1, and 1.0.2 builds passed all 13 server GameTests and the graphical suite on each target (26.1, 26.2, and 26.3). The tests used Java 25 and Windows/OpenGL. The 1.0.1 arm regression also failed as expected against the original 26.3 pose before the fix.

Run `./gradlew build runClientGameTest -Pminecraft_version=<version>` on a machine that can run Minecraft. Windows PowerShell uses `./gradlew.bat` and quotes the property argument. The **build** task runs Fabric's dedicated server GameTests. The **runClientGameTest** task launches a real client and writes screenshots under `build/run/clientGameTest/screenshots/`.

The server suite verifies actual bed item placement, both sides and all facings, sneak placement, invalid alignment, clockwise tie breaking, a third and fourth bed, all sixteen dominant colours, removal of either section, TNT, independent occupancy, and connection serialization and cleanup.

The graphical suite checks both first-person views, camera axes in all eight combinations, wake and disconnection recovery, and synchronization when reopening a saved world. It renders all colours in a test world and captures two inward-facing client test avatars. A separate local dedicated server test checks a pair spanning four chunks, initial tracking after reconnecting, and synced removal.

The sleeping-arm regression checks the baked three-pixel and four-pixel player and chestplate models on both sides. It checks that the upper arm stays on the shoulder and the lower arm bends from torso depth without sinking significantly below it, then reuses each model in a standing pose to check for stale transforms. The in-game fixtures show [both arm widths with sleeves visible](screenshots/inward-sleeping.png), then [swap sides and equip chestplates](screenshots/inward-sleeping-armored.png).

The first-person visibility regression takes screenshots from the actual camera of each sleeping fixture. It checks that the partner's face fills the center of the image and [stays visible when the viewer equips a dragon head](screenshots/classic-sleeping-view.png). Before the fix, the classic viewer's own headgear replaced every pixel in the sampled face area on 26.3.

The primary configuration is the vanilla graphics pipeline with Fabric API. Minecraft 26.3 on Windows/OpenGL also passed with Sodium 0.9.3 and Iris 1.12.3, both with shaders disabled and with Complementary Reimagined r5.10.1 active. Iris logged an unknown biome uniform from the shader pack. Its lighting and shadows rendered and the suite passed. Vulkan, other shader packs, custom resource packs and broader optimization stacks were not verified.

Each packaged JAR also passed a dedicated process restart check. For each target, two fresh Fabric JVMs opened a copy of the same saved world. The pair retained its saved identity after the first shutdown, and removing one bed in the second process removed the connection from the region file.

The dedicated network suite uses one real client. Remote sleeping avatars in the screenshots are test fixtures. Two independently logged-in players, vanilla-client login, and player death or dimension changes while asleep remain manual cases. Integrated world close and reopen and dedicated client reconnect passed on all three.

## Manual checklist

1. Make a fresh creative world with cheats. Place two beds side by side in each cardinal direction. Try each side, mixed colours, holding sneak, and offset or perpendicular placement. With four in a row, check that two separate pairs form. Verify separately placed beds stay separate after a restart.
2. Put pairs over a gap you can walk beneath. Examine their sides, underside, pillows, joints, and outer legs with sunlight and nearby torches. Repeat with your preferred resource pack, shader pack, and renderer. Look for an interior leg, texture seams, flickering, or a gap.
3. Break each possible head or foot in survival and creative and confirm the remaining bed has its original colour. Repeat with `/setblock <x> <y> <z> air`, block replacement, and an explosion. Check drops and collision remain vanilla.
4. Build a pair across a chunk border (F3+G shows borders). Leave simulation and render distance, return, then save and restart the server. Reconnect and verify the pair persists. If both clients are available, join once with Bedder Together and once without it.
5. In an open area set `/time set midnight` and `/gamerule players_sleeping_percentage 101` so dawn does not interrupt the test. Sleep in both sides facing each direction, switch through both F5 views, and test with two players present and with the other bed empty. Have a second player remove the adjacent bed, then test waking, teleporting, dying and reconnecting. Compare the behaviour with a separate bed.
6. Revisit normal sleep and night skipping at the default sleeping percentage, set and use a respawn point, let a villager use a bed, and try a bed in a disposable Nether or End test world. Those paths are still vanilla. Test any mods that change them together with Bedder Together.
