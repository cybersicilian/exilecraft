# Shared client memory checks for .8

Track both profiles in [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) and the
[nine-row release matrix](static-sprite-memory.md#nine-follow-ups-before-source-cutoff).
These changes are in exile-core. No heap, render distance, shader, mip or quality settings change.

## Release switches

These four experiments are **off by default** in both profiles until matched live evidence is available.
Enable them for QA with the JVM properties below. Check the running JVM arguments. A launcher choice for
`atlasRows` alone does not enable any of these. Test each in isolation and then together.
`-Dexilecraft.fullAtlas=true` bypasses the three sprite experiments.

| JVM argument | Scope | Live comparison |
|---|---|---|
| `-Dexilecraft.optimize.smallAtlases=true` | Mip-zero vanilla GUI, paintings, particles and mob effects. Repack only when a complete layout fits half the original area. Keep gather order and power-of-two dimensions. | Compare actual atlas sizes, GUI edges, paintings, effect icons, particle UVs and animation. Separately verify the block/item layout from h-9ffed7. |
| `-Dexilecraft.optimize.shrinkAtlas=true` | Remove the previous size floor for those four atlases and blocks. Keep the full new stitch size. | Large → small → large pack changes and repeated F3+T. Check GPU allocations, stale sprites, Sodium UVs, shader maps and seams. |
| `-Dexilecraft.optimize.frameStrips=true` | Match every RGBA byte within a sheet, preserve the timed sequence and leave one image and ticker per sprite. Selected hats, weapons and machines plus bundled fluids from Create Diesel Generators, Delightful Creators, Create Cafe and Garnished. Skip explicit sequences, interpolation, custom loaders, foreign packs or metadata and detected companion maps. | Inspect flowing and still fluids, hats including pohatoe, the soul great sword and machines. Compare frame order, timing, transparency, item edges and every mip. Change PNG and metadata independently, add companion maps, remove overrides and reload. |
| `-Dexilecraft.optimize.shareTargets=true` | Lend an idle, size-matched sketch target to a cinematic hold. Overlapping uses have independent targets. | Visit a Ledger sketch, trigger boss holds, resize, draw pages during a hold, repeat, switch shaders, disconnect and rejoin. Check depth, color, frame pacing and target counts. |

## Shared changes active in both profiles

- Seasonal and swinging block models reuse immutable data only when the parent supplied the empty singleton. Check custom properties, bud, bloom, seed and swing transitions. Include state IDs, collisions, Sable physics and registry sync from the other #3709 changes.
- The recipe index freezes ordered sets after construction. The catalogue shares normalized mod search text. Advancement examples share the current resource index and reset on reload. Compare IDs, duplicate suppression, makers, ordering, tags, overrides, removal, JEI and discovery on both servers.
- Ten Ledger page objects are created on demand. Check title settings, opening and searching each chapter, tree drag and first-use latency. Record loaded classes and metaspace separately.
- Disconnect drops Ledger snapshots, home levels, resource indexes, failed drawings and idle render targets. Verify fresh pages, world changes, held frames, repeated joins and retained memory.
- Room projection reuses transform coefficients. Ledger callbacks and nature links are reused per screen or snapshot. Compare sketches in all four orientations, skill links, book navigation, hover hit order and allocations per frame.

## Offline replay

Run `~/.local/bin/agent-check -- bash tools/perf/check-shared-client.sh "$GAME"` with a staged client,
Java 21 and the prepared moddev classpath. Both values of the Compact property run with the mip limiter
disabled to isolate the new layout policy. No window or GL context is created.

The extended .7 asset replay checked 320 strips. It repacked 86 and compared 2,376 timed frames at levels 0–4,
saving 7,182,824 decoded pixel bytes in that fixture (4,430,272 more than before). It also checked PNG, metadata and normal map bypasses.
Of 512 seeded layouts, 128 fit half the area. All retained gather order, bounds and non-overlap.
The woven NeoForge loader passed 18 size checks. Other checks cover target ownership with a mock texture,
immutable model data, ordered recipe queries, home cache release and four projections of 3,000 cells.
Three selected classes had 25 lambda call sites versus 52 in .7. This counts bytecode sites only.

No process RAM, GPU savings, startup or gameplay benefit can be inferred from these figures alone.
Compare matched .7 and .8 installs with the same world, route, hardware and per-profile settings.
Record peak and settled process RAM, post-GC heap, metaspace, native and GPU memory, GC pauses,
frame time percentiles, first use, join and reload times. Repeat with shaders off, on where supported,
and back off. Check logs for failed injections, missing textures, stale resources and closed images.
Keep experiments disabled if any visual, feature, timing or reload regression remains.
