# December 28 Checks and Nightly .8

[December 28 checks for crafting, towns, healing, rendering and gear](../../docs/handoff/earlier-checks-2026-12-28-towns.md)

[Inventory, structures, perks, crafting, sails, lanterns, effects, web and guide checks](../../docs/handoff/earlier-checks-2026-12-28-late.md)

[Earlier checks for controls, machines, teaching, .8 art, guides and retention](../../docs/handoff/earlier-checks-2026-12-28-night.md)

**2026-12-28 · [Nightly .8](https://github.com/cybersicilian/exilecraft/issues/3750)** · Published paired Nightly at c30b8a8f1 per h-d65612 at 21:09 MST (night8/PROGRESS.md). No game validation or Seattle change. Review A–D and server overlays for .9.

**2026-12-28 · [Seattle](../../server/README.md#private-simulation-on-the-seattle-server)** · Private DB restored. 12 towns and 52 residents verified. Keep storage.py on updates.

[Boss damage, pack hardware, content review, compact architecture, generated content and title memory](../../docs/handoff/earlier-checks-2026-12-28-afternoon.md).

**2026-12-28 · Nightly .8 [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · [Detailed state and pending checks](../../docs/handoff/nightly-8-state-2026-12-28.md).

Build [launcher](../../docs/launcher-optimizations.md), satiscraftory and exile-{earlywindow, compat, core, frontier, legends, tinkers, wilderness} together. Exclude native diagnostics from timings. [Inlay reloads](../../docs/native-rendering.md#armor-reload-memory) passed offline. Check both clients live. Verify [states and physics](../../docs/memory-budget.md), [shape sharing](../../docs/memory-budget.md#block-shape-caches), [shape unions](../../docs/memory-budget.md#combining-shapes), [property layouts](../../docs/memory-budget.md#ferritecore-property-layouts), [tag resets](../../docs/memory-budget.md#registry-tags), [data pack text](../../docs/world-load-heap.md#data-pack-text) (112,052 entries matched, check loot and advancements live), [template records](../../docs/world-load-heap.md#shared-template-blocks) (8.08–9.33 MiB less retained offline, verify placement and eviction), [text](../../docs/shared-text.md), [model and blockstate files, Punchy IDs](../../docs/model-files.md) (28 Dec · 4.06 MiB heap in replay, live results pending), [archives](../../docs/compact-archives.md#one-archive-channel-per-copy) (128 staged in both profiles, 6.57–6.58 MiB less retained, 70 more descriptors, check Windows handles), [tints](../../docs/compact-memory.md), [Punchy and meshes](../../docs/mesh-memory.md), HUD, frames, uploads, scanner logout, overrides, F3+T, shaders, [ship smoke](../../docs/performance.md#sable-particle-contacts), Ichor and NeoVitae.
