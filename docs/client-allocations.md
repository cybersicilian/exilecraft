# Client memory and drawing checks

[#3709](https://github.com/cybersicilian/exilecraft/issues/3709) seeks multiplayer on an 8 GB Windows computer.
The first target is **6 GB for the whole client process**. An allocation saved while
parsing a file can disappear before the title screen. Only a fresh play session can
show the effect on the process, paging and frame times.

## Live baseline, 27 Dec 2026

Nightly .7, launcher 1.1.5 (106), client `5724fe596b2b`, server archive
`bc3d113da9fa`. On the 128 GiB Apple M5 Max, Compact requested and reported
4096 MiB heap, 4 processors and a 1708 by 960 framebuffer. 444 mods loaded
from the active directory with Distant Horizons parked. The launcher, host
download and two authenticated connections agreed with the release. The public
server status omits the archive hash.

| First minute from the in-game event | Physical median / peak GiB | Heap median / peak MiB | Full collections | GC pause seconds |
|---|---:|---:|---:|---:|
| .6b, Distant Horizons excluded | 8.535 / 8.550 | 4016 / 4024 | 25 | 36.433 |
| .7 first visit | 8.806 / 8.838 | 3714 / 3850 | 0 | 0.569 |
| .7 rejoin, death screen | 8.642 / 8.651 | 3816 / 3864 | 0 | 0.224 |

The same .7 process connected in 21.212 s, disconnected normally and reconnected
in 19.799 s. On visit one the local player synced and terrain and HUD were visible.
There was one 2,324 ms frame warning during connection. Focus changes opened the
menu, then the character died at 51 s. The first 50 s had 0.551 s of GC pauses
and a median footprint of 8.806 GiB. Visit two showed the death screen throughout.
There was a 1.150 s full collection **during the second connection**, before that minute.
Both connections logged nonfatal UDP, catwalk and projectile errors. Neither hit the
oversized packet or slot exception. The maximum lifetime footprint was 8.909 GiB.

These observations establish reconnect and lower GC pauses in the measured windows.
They leave two living, focused visits and Windows acceptance open. The title-only
run and later standby session are excluded. The .8 changes below were absent from .7.

## Controls for the next client

The launcher supplies `-Dexilecraft.optimize.KEY=true` or `false` before loading.
Missing flags use the defaults below. An explicit choice can override the profile.
It cannot force an absent or mismatched mod into the game.

| Default | Keys | Limits |
|---|---|---|
| Both profiles | `stateIds` | [NeoForge 21.1.267 registry](memory-budget.md#neoforge-block-state-ids). Disable to restore the original reverse map. |
| Both profiles | `vertex`, `emptyPatch`, `modelPrefix`, `hud` | Original drawing order is preserved. Disabling `hud` restores the old per-pixel fill calls. |
| Both profiles | `decocraft`, `registryNames`, `punchy`, `streamGeometry` | `punchy` controls tuning exports separately from deferred geometry. `exilecraft.fullGeometryStrings=true` wins over streaming. |
| Both profiles | `airScan`, `culling`, `skyKeys`, `biomeColors` | `exilecraft.originalFrameLoops=true` bypasses all four. |
| Both profiles | `hullSettings` | [Create Deep Seas 3.4.8](#submarine-hulls) only. Disable to restore the original config and sync paths. |
| Both profiles | `tooltips` | Quark 4.1-489 only. Disable to restore the eager map per stack. |
| Compact | `meshes`, `locations`, `sky` | `exilecraft.eagerClientAssets=true` bypasses meshes and picker locations. |

The GeckoLib hook serves `animationKeys` and `geometry` independently.
The presence of FancyMenu or Iris is separate from the `locations` and `sky`
optimizations. The pinned .7 inventory allowed removal of the FancyMenu and Drippy
pair, and Iris with both bridges, in the declared dependency graph. Other mods
reference Iris classes. Check both combinations at startup and in a world before
accepting them. A requested switch alone cannot prove its hook executed.

## Isolated Java 21 comparisons

Each row measures its own fixture. Do not add rows or subtract them from the live baseline.

| Fixture | Observed change | Cost and remaining check |
|---|---|---|
| CelesTech 0.601.2, 53 actual assets, 2,596 pieces | Exact decimal reuse alone reduced parsing allocations from 1,998 to 1,239 MiB. With cold meshes packed, retained data fell from 68.8 to 16.6 MiB before use and the sampled loading heap peak fell from 114.0 to 81.2 MiB. | Parsing took about 215 ms more CPU time. Median first open took 0.775 ms, p95 4.37 ms, slowest 9.42 ms. All meshes opened retained 68.9 MiB. Check machines, normals and reload. |
| FancyMenu 3.11.0, 376,210 paths | The picker index held 56.8 → 3.0 MiB before opening. | Opening the picker took about 234 ms and restored 57.1 MiB. Check the editor and pack changes. |
| [Quark 4.1-489](#item-tooltip-maps), 393,573 synthetic stacks | Unread maps saved 6.01 MiB over the Compact wrapper and 18.02 MiB over stock. | An immediate read creates a full map. Check potions, resets, slots and hover. |
| FerriteCore 7.0.3, two canonical empty resets | 184 → 120 allocated bytes per stack. All 72,000 mutation steps agreed, including 57,637 callbacks each for Lithium and Accessories and 14,278 validations. | Each owner retains its own mutable map. Check the first real write after copy or restore. |
| Species 4.1, model key prefixes | Temporary allocation fell from 127.2 to 29.2 MiB. 470,805 comparisons agreed, including the same nine matches on the inventory. | Check emissive layers on reload. |
| Iris 1.8.14-beta.1+mc1.21.1, 4,116 points | 8,640 fewer bytes per blend in the isolated path. All 216 ordered fetches and result bits matched. | A higher-priority Sodium redirect can win. Count no live saving without execution evidence. |
| HUD, 256 six-gauge examples | Fill calls fell from 75,811 to 56,335, and with injuries from 149,527 to 97,291. All 53,269 cases and 21,614,409 ordered pixel writes agreed on the recording canvas. | Check small scales, short bars, numeric shadows, injuries, bandages and kit buttons in the client. The drawing harness measures no FPS. |

## Biome Colors

Alex’s Caves 1.1.3 blends light, sky, fog and underwater fog at the camera.
Each blend visits 216 biome coordinates. In the .7 Compact recordings the
allocation samples included vector additions in this loop and RGB conversions
inside the mod’s color fetchers. The .8 pilot has the same Alex’s Caves jar.
The recording identifies where objects were created. It cannot tell us how
much memory they kept alive.

Both profiles now use the same arithmetic as the existing sky blend. The
mod still chooses the position, calls each color getter in order and applies
its own brightness and dimension adjustments. Zero-weight samples still
run. A 4,096-slot table stores one immutable vector and its exact RGB key
per occupied slot. A collision replaces the entry. The table holds no
biomes or worlds. Float blends and the unblended fog path are unchanged.
The launcher’s **Biome Colors** switch controls all three hooks independently
of Iris. Use `-Dexilecraft.optimize.biomeColors=false` to restore the mod’s
original code.

Run `bash tools/perf/check-biome-colors.sh "$GAME"` with Java 21. The
offline check transforms the installed jar, isolates its three color
callbacks and supplies a test level and biomes. It compares 10,240 results
byte for byte, checks the sequence of 2,211,840 lookups by digest and covers
custom vector types and changing RGB values. The measured batch uses the six
bundled cave biomes, plains and lush caves for sky, fog and water colors.
Light uses a test vector. Each process performs 16,384 blends per measured
batch. The order of implementations reverses between profiles.

| Allocation per Batch | Original | Shared Blend | Blend and RGB Reuse |
| --- | ---: | ---: | ---: |
| Normal, eight biomes | 371.88 MiB | 102.50 MiB | 1.25 MiB |
| Compact, eight biomes | 371.88 MiB | 102.50 MiB | 2.00 MiB |
| Normal, 256 including synthetic colors | 371.88 MiB | 102.50 MiB | 10.36 MiB |
| Compact, 256 including synthetic colors | 371.88 MiB | 102.50 MiB | 11.11 MiB |

The final eight-biome loop took 58 ms of thread CPU compared with 74 ms
in Normal and 61 ms compared with 72 ms in Compact. The 256-color stress
case was mixed (73 → 70 ms and 72 → 78 ms respectively). Smaller tables
had more collisions. A full table with compressed references costs roughly
272 KiB including entries and vectors. Allocation figures are cumulative on
the calling thread. They do not measure process footprint or FPS. Verify
color transitions in air and underwater, dimension changes and reload
with and without Iris in the combined client.

## Submarine hulls

The .7 Compact allocation samples led to Create Deep Seas 3.4.8 loading
`config/submarine_hull.json` and replacing settings on server sync.
The local file has 51,642 block rows and 554 distinct depth and probability
pairs. Both profiles now stream the generated version 3 layout into a
temporary insertion-ordered table. The mod still owns edits, migration,
backups, default calculation and saves. Unexpected fields, older formats
and parse failures go through the original reader.

Each read or incoming packet can reuse up to 1,024 distinct immutable rules.
The index is local to that operation. More distinct rules remain independent.
The decoder still reads each key and value, retains signed zero and leaves
NaNs separate. No installed configuration or packet format changes.

| Java 21 replay | Original | Compact | Normal |
|---|---:|---:|---:|
| Allocated by the config reader, MiB | 49.40 | 17.04 | 17.04 |
| Parsed map after GC, MiB | 7.52 | 4.87 | 4.87 |
| Median CPU per read, ms, first run | 84.83 | 66.07 | 67.31 |
| Median CPU per read, ms, repeat | 74.70 | 58.26 | 83.10 |
| Rule objects after applying a sync | 51,642 | 554 | 554 |

The table uses separate 164 MiB Serial GC processes with one processor and
tier 1 compilation. CPU varied across batches of five warm reads. Normal
was slower on the repeat. Both runs agreed on allocation. The parsed map
is temporary. The sync result saves 51,088 record objects in the replay.
These measurements cannot establish the change in whole-process RAM.

The offline check uses the installed mod's parser and network codec with
a temporary config directory. It compares every key, raw float, encoded
packet, migration flag and backup result with the unmodified mod. Check
hull edits, diving, reconnecting and reloading in the live client after
#3750 clearance.

## Item tooltip maps

Quark allocated a new hash map for every stack, including recipe ingredients.
The prior Compact hook kept a small forwarding map instead. Both profiles now
wait for a getter or potion capture before creating the stack's own mutable
`HashMap`. Hover resets detach previous views without allocating. Only the getter
and reset synchronize on the stack. The hook checks the merged field, both
constructors, both reads and the reset before changing any instruction.

| 393,573 synthetic stacks, MiB | Stock Quark | Prior Compact | Compact | Normal |
|---|---:|---:|---:|---:|
| Allocated during construction | 24.02 | 39.04 | 6.01 | 6.01 |
| Retained after construction | 24.02 | 12.01 | 6.01 | 6.01 |
| Additional allocation to read every map once | 0 | 0 | 18.02 | 18.02 |
| Allocation to reset every map | 18.02 | 18.02 | 0 | 0 |

The count comes from the .6b Compact ingredient stacks. The test keeps the
actual transformed constructor prefix, getter, potion capture and reset,
with registry-dependent arguments supplied by fixtures. It excludes the
rest of each stack. All four cases run in separate 164 MiB Java 21 VMs.
The prior Compact wrapper also ran on some low-memory Normal configurations.
Compare those against the prior Compact column. A simple empty check on
every stack before reset would retain 12.01 MiB more than that wrapper.
Only the Quark mixin and its interface named the getter or potion capture
in the installed .7 class scan. Verify use in the full client after #3750
clearance, including modded equipment, potions, hovering and rejoining.

## Derived item components

**Item data** applies to Compact and Normal. With owo-lib
`0.12.15.6-beta.1+1.21`, each item stack has an outer component map and an
owo wrapper that can derive more components. The wrapper now reads its base
directly until the first nonempty derived patch. It then keeps a private
mutable delegate. The item still runs its callback, including on copied stacks.
Existing derived values clear before the next callback. No stacks, writable
maps or callbacks are shared. Use `-Dexilecraft.optimize.emptyPatch=false`
to disable this and the separate FerriteCore empty-copy optimization.

A bytecode search of 192,153 classes in 731 installed .7 archives including
nested libraries found `deriveStackComponents` only in owo's default method and
its caller. That default does nothing. This search cannot exclude runtime
injections. On an owo upgrade, recheck the constructor, both restore calls,
the two read methods and all other access to the private delegate together.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-derived-components.sh "$GAME"`
using Java 21 and the .7 managed game directory. It verifies the constructor
and four derivation sites on the actual NeoForge ItemStack bytecode. The
replay uses registry-free item and stack fixtures with those call sites.
It transforms the installed owo wrapper, stack hooks and Minecraft component
maps, including the Accessories, Lithium, ModernFix and FerriteCore mixins.
It omits registry codecs. The reference keeps the existing FerriteCore
optimization enabled to isolate this change.

| 494,325 plain stacks | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Allocation on the creation thread, MiB | 126.34 | 69.77 | 126.34 | 69.77 |
| Retained after construction, MiB | 62.24 | 43.38 | 62.24 | 43.38 |
| Retained after seven read passes, MiB | 62.29 | 43.42 | 62.29 | 43.42 |
| CPU per read pass, ms | 33.21 | 21.31 | 32.55 | 20.86 |

Each case uses a fresh 164 MiB Serial GC JVM, one processor and tier 1
compilation. Read CPU is the median of the last five passes. Each pass checks
a present value, a missing value and key count on every stack. All four cases
also exercised an item with changing derived values, removal, exceptions,
copy isolation, mutation observers and 32,000 seeded edits and copies.

A second comparison replaced the JVM tier limit with `-Xbatch` for
synchronous optimizing compilation. Construction retained the same amounts.
Median CPU per read pass fell from 10.59 to 7.23 ms in Normal and from
11.21 to 6.99 ms in Compact. These are isolated lookups on a busy machine.
Frame times depend on the rest of the client.

The stack count comes from a .6b Compact object count. The synthetic workload
assumes one empty derivation per stack, saving 40 retained bytes per such stack
in this JVM. It does not establish the live stack mix or the .8 process size.
After #3750 clearance, verify equipment, component tooltips, accessory edits,
inventory sync, recipe browsing, disconnect and rejoin on both profiles.

## Repeat the checks

Use Java 21 with the pinned client libraries and existing ModDev classpath. Set
`GAME` to the managed instance's `.minecraft` directory. The checks read files
offline and create isolated test classes. Keep the loader stubs off the game classpath.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-hull-settings.sh "$GAME"
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-tooltips.sh "$GAME"
~/.local/bin/agent-check -- bash tools/perf/check-client-memory.sh "$GAME" --allocations-only
python3 -B tools/pack-audit/mixin_statics.py
```

Omit `--allocations-only` for the integrated library, texture and reload replays.
The option suite covers both profiles, enabled, disabled and default values,
wrong versions, absent mods and diagnostic bypasses. Helper checks cover cold
records, failure fallback, concurrent reads, independent reloads, live map views,
component ownership and exact sky sampling. They do not launch Minecraft.

For hardware acceptance follow [the Windows procedure](performance.md#check-a-windows-multiplayer-session).
Launch through Exilecraft. Check startup, join, a full minute of focused living
play, movement, inventory, hover, reload, disconnect and rejoin in one process.
Report absolute process memory, paging, GC and frame times together. Keep heap,
OS footprint and graphics categories separate because they overlap.
