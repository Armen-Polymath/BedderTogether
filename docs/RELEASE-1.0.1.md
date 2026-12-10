# Bedder Together 1.0.1

This patch fixes sleeping arms that appeared to float in front of the player. The upper arm stays attached to its shoulder, and the arm against the mattress tucks forward. The fix applies to slim and classic player models, including sleeves and chestplate layers.

The arm fix is client-side. Replace the old JAR in your client’s `mods` folder with the file for your exact Minecraft Java Edition version (26.1, 26.2, or 26.3). Fabric Loader 0.20.1 or later, the matching [Fabric API](https://modrinth.com/mod/fabric-api), and Java 25 or later are required.

All three builds passed the graphical regression suite and 13 server GameTests each. The graphical tests cover both arm widths on both sides of the bed with sleeves and iron chestplates. [Test guide and screenshots](https://github.com/Armen-Polymath/BedderTogether/blob/v1.0.1/docs/TESTING.md)
