<img src="src/main/resources/assets/beddertogether/icon.png" width="96" alt="Bedder Together icon">

# Bedder Together
**Two beds. One blanket.**

Place two vanilla beds side by side to make a double bed with one blanket, two pillows, and four outer legs. Each sleeper rolls onto their side, facing the other pillow. The first-person camera rolls with them. Both halves keep their own occupancy, respawn point, colour, and drops.

![A connected double bed and two independent beds in a Minecraft test world](docs/screenshots/connected-and-separate.png)

## Installation

Pick the JAR for the **exact Minecraft version** in [GitHub Releases](https://github.com/Armen-Polymath/BedderTogether/releases). Put it and the matching [Fabric API](https://modrinth.com/mod/fabric-api) in your instance's `mods` folder. Use Fabric Loader **0.20.1 or later** and Java **25 or later**.

| Minecraft Java Edition | Fabric API tested |
|---|---|
| 26.1 | 0.145.1 |
| 26.2 | 0.161.1 |
| 26.3 | 0.169.0 |

For singleplayer, one installation covers both sides. For multiplayer, install Bedder Together and Fabric API on the dedicated server and on each client that should see the visuals. The server owns the connections. The Fabric attachment protocol negotiates support before sending them. Clients without the attachment see ordinary beds. A modded client on a vanilla server also sees ordinary beds.

## In game

- Place a bed beside a complete bed facing the same way, with both pillows at the same end. The existing bed's colour covers the pair. All sixteen vanilla colours can dominate.
- Hold sneak while placing the second bed to keep them separate. Beds already in a save stay separate until involved in a new placement.
- Break either end of either bed to separate the pair. The surviving bed returns to its original visual colour and keeps its original block and item identity.
- Sleep in either half to turn toward the other pillow, even if it is empty. Press F5 to see the posture in third person on the default controls.

![Two client test avatars lying on their sides and facing each other](docs/screenshots/inward-sleeping.png)

[See all sixteen bed colours in game](docs/screenshots/all-colours.png).

## Compatibility and saves

The connected design uses textures from the active pack. Packs that replace textures using the vanilla layout are the intended case. Packs that move bed texture regions, use custom connected textures, or replace bed geometry may show imperfect joins. Bulky equipment and bed decorations can also affect how close the sleeping camera feels.

The mod adds no registry entries or extra block states. Its connection records are stored in Fabric per-chunk data. Back up the world before a Minecraft version upgrade as usual. Removing the mod leaves the vanilla beds usable. Saving without Fabric or the mod may discard their connection records. A pair crossing a chunk boundary can display as two regular beds briefly while the required chunks and metadata arrive.

See the [validation and manual test guide](docs/TESTING.md) for verified configurations and open compatibility cases.

## Build from source

Use JDK 25. Run `./gradlew build -Pminecraft_version=26.1` on macOS/Linux or `./gradlew.bat build '-Pminecraft_version=26.1'` in PowerShell. Substitute 26.2 or 26.3 for the other targets. The installable JAR is under `build/<minecraft-version>/libs/`.

`build` also runs the dedicated server GameTests. Run the separate graphical suite with `runClientGameTest` on a machine that can run Minecraft. The [architecture notes](docs/ARCHITECTURE.md) describe the storage and rendering adapters.

The [distribution details](docs/DISTRIBUTION.md) collect the metadata and assets for a future Modrinth or CurseForge listing.
