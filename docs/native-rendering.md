# .8 renderer memory checks

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · Both Compact and Standard · 29 December 2026

Rebuild Exile Core and Exile Tinkers together with the launcher. All three options default on.
Switch each off separately in the launcher or pass `-Dexilecraft.optimize.<key>=false`.
Use Java 21, the existing NeoForge moddev cache, .8 client 99e7c49eea6e and the installed natives.
Run `bash tools/perf/check-native-rendering.sh "$GAME"` with GAME pointing to its .minecraft folder.
The offline test checks the client registrations and weaves the actual SpriteLoader, Sodium and NeoTinkers
classes in isolation. Five call sites must match, including the optional Sodium constructor injection.
A separate replay compares buffer contents and mip pixels without a game or GL context.
See [Compact mip limits](atlas-rows.md#compact-after-hardware-detection) for the second-launch GPU case.

| Key | Mechanism | Offline evidence |
|---|---|---|
| `chunkBuffers` | Sodium 0.8.13 starts each builder at 8,192 vertices in Compact and 16,384 in Standard. Growth and destruction stay in Sodium. | At stride 20, 21 builders initially request 3.28 / 6.56 MiB versus 52.50 MiB. Two passes per size, 131,076 vertices each, matched the original bytes through repeated growth. Scratch is temporary. |
| `panoramaCopies` | Exclude only the six bundled menu faces each from Quark and Ascended Quark collected by Re-Avaritia’s misc directory. Menu CubeMaps load directly. Keep overrides, custom constructors, other paths and other namespaces. | A separate replay of the original .8 loader on these 12 PNGs removed 6.18 / 47.21 MiB of decoded base images. No guaranteed change in block atlas dimensions. |
| `inlays` | After normal palette mapping, keep sparse RGBA data for Exile Tinkers loose and askew overlays in the current armor atlas generation. Upload independent full-UV textures on first draw using the same non-decal armor pass. Retire them with that generation. | 3,024 variants, 602,532 bytes of pixel payload plus Java objects. All 8,249,472 pixels through mip 4 matched the dense reference. Vanilla and ModernFix stitching of 5,282 declared 64 × 32 variants plus missing texture went from 4096² to 4096 × 2048 after deferral, 42.625 MiB less nominal RGBA8 storage. |

### Armor Reload Memory

Sodium 0.8.13 fills transparent pixels with a tint when constructing each sprite. Counting
nonzero pixels sent **all 3,024** loose and askew inlays down the dense path. The vanilla
replay missed this because transparent black stays zero. Store one transparent background
per inlay and retain every pixel that differs, including invisible RGB. Prefer zero when it
gives fewer exceptions. More than 512 exceptions still selects the ordinary sprite.

The test runs both render paths in fresh JVMs per profile. It applies Sodium’s image accessor,
sprite constructor and mip generator, then calls ModernFix 5.28.0’s rectangle packer directly
on declared sprite dimensions. The old test for zero reproduced the .8 pilot’s 4096 × 4096
sheet. The corrected result of 4096 × 2048 still needs confirmation in a combined client.

Each vanilla palette supplier now closes its private inlay image before its task returns. The loader
still applies the real palette and releases the shared source. Only the exact armor sheet and owned
permutation IDs qualify. The 16 × 16 marker is created after the batch succeeds. If a pack uses
that ID, the loader restores ordinary sprites. Custom suppliers pass through unchanged.

The offline replay used Minecraft’s palette codec, two loader threads and the installed PNGs.
In Compact and Standard the completed tasks held **0 instead of 24,772,608 native base bytes**
for 3,024 inlays, leaving 602,532 bytes of sparse data plus map and object overhead.
The encoder reads native pixels directly in two passes without a full-size Java array.
The comparison includes every mip pixel, transparent RGB, a marker collision and an aborted load.
These figures describe retention at the join and allocation traffic. Actual simultaneous memory
depends on active workers, allocator reuse and other reloads. Measure process peak and reload time
in both profiles with `inlays` on and off.

Inlays still incur base decoding at reload. The old 31.47 MiB of CPU pixel data includes those base images and all four mip levels. Each distinct worn
variant can add a small texture and render type. The normal atlas path remains for nonstandard dimensions,
custom constructors, dense overlays and other trims. Only the pinned NeoTinkers 1.21.1-3.12.1-v1.33-dev
renderer is covered. Check for direct third-party lookups of the internal inlay sprite names on updates.
The offline stitch assumes uniform input dimensions and excludes nested packs, live loaders and driver costs.
Do not add these estimates or subtract them from a measured process footprint.

## In-game checks

- Check effective flags, loaded jar versions and actual block and armor atlas dimensions. Open both Quark
  config menus. Check a panorama override. Compare shader modes, terrain motion, dense translucent meshes,
  join stalls, memory and frame times against a matched control.
- Equip loose and askew inlays, leggings and chest pieces, vanilla and mod metals. Compare first use,
  repeated wear, foil, nearby players, hidden armor looks, and an overridden palette. Confirm no missing
  sprites or ordering problems. Repeat F3+T, disconnect and rejoin. Watch stale textures and native growth.
- Compare [process measurements](static-sprite-memory.md) separately on a physical 8 GB machine. A 6 GiB
  process footprint and smooth play are unverified.
