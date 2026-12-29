# .8 renderer memory checks

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · Both Compact and Standard · 27 December 2026

Rebuild Exile Core and Exile Tinkers together with the launcher. All three options default on.
Switch each off separately in the launcher or pass `-Dexilecraft.optimize.<key>=false`.
Use Java 21, the existing NeoForge moddev cache, .7 client 5724fe596b2b and the installed natives.
Run `bash tools/perf/check-native-rendering.sh "$GAME"` with GAME pointing to its .minecraft folder.
The offline test checks the client registrations and weaves the actual SpriteLoader, Sodium and NeoTinkers
classes in isolation. Five call sites must match, including the optional Sodium constructor injection.
A separate replay compares buffer contents and mip pixels without a game or GL context.
See [Compact mip limits](atlas-rows.md#compact-after-hardware-detection) for the second-launch GPU case.

| Key | Mechanism | Offline evidence |
|---|---|---|
| `chunkBuffers` | Sodium 0.8.13 starts each builder at 8,192 vertices in Compact and 16,384 in Standard. Growth and destruction stay in Sodium. | At stride 20, 21 builders initially request 3.28 / 6.56 MiB versus 52.50 MiB. Two passes per size, 131,076 vertices each, matched the original bytes through repeated growth. Scratch is temporary. |
| `panoramaCopies` | Exclude only the six bundled menu faces each from Quark and Ascended Quark collected by Re-Avaritia’s misc directory. Menu CubeMaps load directly. Keep overrides, custom constructors, other paths and other namespaces. | A separate replay of the original .8 loader on these 12 PNGs removed 6.18 / 47.21 MiB of decoded base images. No guaranteed change in block atlas dimensions. |
| `inlays` | After normal palette mapping, keep sparse RGBA data for Exile Tinkers loose and askew overlays in the current armor atlas generation. Upload independent full-UV textures on first draw using the same non-decal armor pass. Retire them with that generation. | 3,024 variants, 590,436 bytes of pixel payload plus Java objects. All 8,249,472 pixels through mip 4 matched the dense reference. Vanilla stitching of 5,282 declared 64 × 32 variants plus missing texture went from 4096² to 4096 × 2048 after deferral, 42.625 MiB less nominal RGBA8 storage. |

### Armor reload memory

Each vanilla palette supplier now closes its private inlay image before its task returns. The loader
still applies the real palette and releases the shared source. Only the exact armor sheet and owned
permutation IDs qualify. The 16 × 16 marker is created after the batch succeeds. If a pack uses
that ID, the loader restores ordinary sprites. Custom suppliers pass through unchanged.

The offline replay used Minecraft’s palette codec, two loader threads and the installed PNGs.
In Compact and Standard the completed tasks held **0 instead of 24,772,608 native base bytes**
for 3,024 inlays, leaving 590,436 bytes of sparse data plus map and object overhead.
Direct pixel reads also avoid 23.625 MiB of cumulative temporary Java array payload per reload.
The comparison includes every mip pixel, transparent RGB, a marker collision and an aborted load.
These figures describe retention at the join and allocation traffic. Actual simultaneous memory
depends on active workers, allocator reuse and other reloads. Measure process peak and reload time
in both profiles with `inlays` on and off.

Inlays still incur base decoding at reload. Their old CPU mip chains totaled 31.47 MiB. Each distinct worn
variant can add a small texture and render type. The normal atlas path remains for nonstandard dimensions,
custom constructors, dense overlays and other trims. Only the pinned NeoTinkers 1.21.1-3.12.1-v1.33-dev
renderer is covered. Check for direct third-party lookups of the internal inlay sprite names on updates.
The offline stitch assumes uniform input dimensions and excludes nested packs, live loaders and driver costs.
Do not add these estimates or subtract them from the .7 process footprint.

## In-game checks

- Check effective flags, loaded jar versions and actual block and armor atlas dimensions. Open both Quark
  config menus. Check a panorama override. Compare shader modes, terrain motion, dense translucent meshes,
  join stalls, memory and frame times against a matched control.
- Equip loose and askew inlays, leggings and chest pieces, vanilla and mod metals. Compare first use,
  repeated wear, foil, nearby players, hidden armor looks, and an overridden palette. Confirm no missing
  sprites or ordering problems. Repeat F3+T, disconnect and rejoin. Watch stale textures and native growth.
- Compare [process measurements](static-sprite-memory.md) separately on a physical 8 GB machine. A 6 GiB
  process footprint and smooth play are unverified.
