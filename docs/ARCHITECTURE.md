# Implementation plan and source audit

Source audit performed 2026-12-09 using Loom/Vineflower against Mojang's actual 26.1, 26.2 and 26.3 artifacts. Decompiled game sources stay in the ignored `.research/` directory and are not distributed.

## Verified changes

| Area | 26.1 | 26.2 | 26.3 |
| --- | --- | --- | --- |
| Bed placement | `BedBlock.setPlacedBy` creates the head | Same entry point, simplified head placement | Inherited from `AbstractBedBlock` |
| Bed rendering | `BedRenderer.extractRenderState` / `submit`, `Model.Simple`, entity bed atlas | Bed block entities and renderer removed; ordinary block models with separate face textures | Ordinary block models retained |
| Sleeping body | `LivingEntityRenderer.setupRotations`, render state extraction | Same transform pipeline | Same injection point, with revised internal pose-stack methods |
| Camera | `Camera.alignWithEntity`, quaternion, basis vectors and cached view matrices | Same architecture, renamed camera accessor for tests | Same injection point, with a different default renderer |
| Storage | Fabric persistent chunk attachments | Same API family | Same API family |

Vanilla chest placement prefers the clockwise candidate, then counterclockwise. Its secondary-use special case may explicitly connect when clicking a chest's side; this mod deliberately follows the requested simpler rule that sneak placement always prevents connection.

## Planned increments

1. Implement immutable, bounded connection records and chunk-local indexes using Fabric's persistent, synchronized attachments. Store one reciprocal pair record in every intersecting chunk. Do not change any vanilla block-state definitions.
2. Connect only after successful vanilla bed placement. Skip sneak placement, incomplete beds, and beds already paired. Disconnect on structural block changes, independently of neighbour-update flags. Validate saved records when relevant chunks load, without forcing chunk loads.
3. Implement a 26.1 bed renderer adapter and cached connected geometry. Preserve texture density and pillows, remove the joining faces and legs, and map interior blanket pixels across the join using the active resource pack.
4. Add render-state-only sleeping roll and a first-person camera transform derived from the same bed-local axes. Keep all physical positions, server rotations and sleeping rules vanilla. Add a short time-based transition after static transforms work.
5. Add 26.2/26.3 model adapters using the actual Fabric model and renderer APIs. Keep separate artifacts with exact Minecraft dependencies until cross-version binary compatibility is proven.
6. Exercise real server GameTests, persistence, invalid metadata, all cardinal orientations, and render math. Launch graphical clients where possible; record evidence and every unverified case. Test each target independently.
7. Finish original branding, installation/build/manual-test documentation, CI and release artifacts. Publish 1.0.0 only after both features meet the validation bar; otherwise publish an explicitly marked prerelease with limitations.

## Persistence and synchronization decisions

Chunk storage works across the removal of bed block entities in 26.2. Fabric handles disk codecs, initial tracking synchronization, change synchronization and accepted-attachment negotiation. No serverbound connection mutations are registered. No scan of the world or tick-based adjacency discovery is needed.

Pair records contain a unique identity, the left head position, facing and dominant colour. Right is clockwise from the direction from foot to head. Four occupied block positions are derived, not trusted as independent input. Indexes are rebuilt only when immutable attachment values change. Stale copies cannot join a newly placed bed because all loaded copies must have the same pair identity.

Unloaded chunks are unknown, not empty. Cleanup is deferred until relevant chunks are available. Rendering may fall back to a normal bed while metadata or a necessary chunk has not arrived. Removing the mod leaves original vanilla bed blocks/items; connection attachments are nonessential extra data and may be discarded by subsequent saves without the mod.

## Model and camera transforms

The bed's facing points from its foot toward its head. Clockwise from facing is screen-right when looking down the mattress from the foot. The modern model adapter uses that coordinate to remove the inside leg and facing quad, then resamples the blanket and end-face strips at the same texel density. It keeps each pillow's full width. On 26.1 the adapter uses the same layout in the bed renderer's model axes and draws with vanilla's sprite, break overlay, and bed transform.

After vanilla places the player model on the mattress, local Y runs along its length and local negative Z points up. Roll is applied around local Y with opposite signs for the two halves. A small lift and arm adjustment clear the mattress. Body, skin layers, and equipment share the pose stack. The first-person camera uses local negative Z for its viewing direction toward the partner and local Y for screen-up toward the pillow. The final quaternion comes from that basis. Camera and body use the same eight-tick eased transition. When the connection or sleep state ends, vanilla's next camera update restores its rotation, position, and frustum.

Vanilla normally renders the camera's own body when the player sleeps. For the inward first-person view, world rendering skips that exception so the sleeper's head, skin layers, and equipment do not cover the camera. The partner and third-person poses still use the full model.

## References

- [Fabric 26.1 tooling and rendering changes](https://fabricmc.net/2026/03/14/261.html)
- [Fabric 26.2 rendering/backend changes](https://fabricmc.net/2026/06/15/262.html)
- [Fabric 26.3 changes](https://fabricmc.net/2026/09/15/263.html)
- Mojang version manifest and exact game JARs resolved by Loom.
- Fabric API source artifacts: attachment registry, target change listeners, synchronization negotiation, chunk lifecycle and GameTest APIs.
