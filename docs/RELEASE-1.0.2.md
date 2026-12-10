# Bedder Together 1.0.2

This patch fixes an obstructed first-person view when sleeping in a connected bed. Your own head, arms, and equipment stay out of the camera so you can see your partner. Both player models and their equipment still appear in third person. The sleeping-arm fix from 1.0.1 is included.

Replace the old JAR in your client’s `mods` folder with the one for your exact Minecraft Java Edition version (26.1, 26.2, or 26.3). The camera fix is client-side. Fabric Loader 0.20.1 or later, the matching [Fabric API](https://modrinth.com/mod/fabric-api), and Java 25 or later are required.

All three builds passed the graphical regression suite and 13 server GameTests each. The graphical tests checked both arm widths from first person and confirmed the partner’s face stayed visible even when the viewer wore a dragon head. [Test guide and screenshot](https://github.com/Armen-Polymath/BedderTogether/blob/v1.0.2/docs/TESTING.md)
