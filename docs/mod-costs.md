# Mod costs on an 8 GB PC

[All 448 decisions](http://exo/office/o-de855dfb3b37) · [Tracking issue](https://github.com/cybersicilian/exilecraft/issues/3709) · [Release checks](play-measurements.md)

## Coverage

The installed Nightly .7 Compact run used 444 client JARs. One more, Distant Horizons, was parked.
Together with three server-only files this covers the 426 packwiz pins and 22 additional bundled JARs.
The audit verified the manifest digest, each applicable release hash and each pin. It inspected
223 nested archives under `META-INF/jarjar/`. These historical counts and sample assignments
predate the [expanded client scan](#published-8-coverage). Multiple providers can make a
previously unique class ambiguous. Libraries can occur in several archives or have several IDs.
Keep the loader's selection and dependency order. No fork or content removal is required for these changes.

The sheet gives one decision per top-level file. Candidate rows include the mods exercised by a shared
patch. Check shared patch identifies a plausible shared path to test, without assuming it is active.
The launcher group column names the available controls and dependency groups in source.
A count of zero means the recording did not attribute a sample to the file in that window.

* The .7 Compact recording on the 128 GiB M5 Max contains 2,701 loading, 181 title, 164 first join
  and 454 first-visit allocation samples in the selected intervals. The 50 seconds alive include
  menu time. Exclude the death screen and second visit. No CPU sampling or FPS is inferred here.
* Assign the first uniquely owned mod class on each stack after skipping known wrappers.
  The 1,986 assigned samples cover 219 archives, 41 during the living window. 106 samples had
  ambiguous owners. Other stacks lack an identifiable mod frame. The method is the largest by
  sampled byte weight in the first available window in priority order of alive, title, join, load.
  Wrapper frames, library selection, sparse samples and transformed code can obscure the true caller.
* State counts use unique namespace matches in the Dec 18 server census. They can drift. Blank means
  unknown. File RGBA MiB is the sum of texture PNG width × height × 4 before filtering, deduplication,
  mipmaps, loading or driver residency. It cannot be added to a process measurement. Generated caches
  are measured separately. Vampirism's empty hunter_hat_1.png contributed no pixels.
* Re-test sound physics chunk copies in caves, Sable light updates on moving ships and Create's
  worn gear lookups in factories before changing those features. Compare control and treatment
  with equal movement, visibility and sound sources. Preserve flight checks and culling behavior.

## Published .8 coverage

The .7 worksheet remains the source for the recorded samples. For .8, compare the
client manifest (SHA-256 starting 69531844ea99) with the .7 control (5724fe596b2b)
by path and digest. Include both downloaded files and overrides. Compare the
server file map (b6d3eb72a060) separately. Of 435 client and 385 server files,
379 match across sides. The result is 441 distinct archives at 439 paths.

* Carry forward the static inventory for 420 equal client hashes and three
  server-only pins verified against the pack index (Chunky, Simple Backups, Async).
  Keep server profiling separate. Twelve older client paths are absent in .8.
* Verify each of the other 18 archives against its side's digest. Run
  `mod_costs.scan` on the embedded bytes, including nested libraries. The server
  variants of Commons and Wilderness have four and one additional class entries
  respectively. Writer is server-only. Test their sync and startup on the server.
* The 15 changed or new client files are grouped below. Keep the stock behavior
  until a load trace identifies a live cost. Old sample weights do not transfer.

| Client files | Check first |
|---|---|
| Core, Compat, Wilderness, Tinkers | Model loading and reload. Core alone has 4,826 model files and 1,464 blockstate files. Tinkers has 15,009 texture files. |
| Frontier, Legends, SCP, Tide | Measure texture residency and entity first use. Frontier's PNG dimensions imply 266.74 MiB at RGBA8 if all decoded together. Check base, glow and cracks separately. |
| decor-audit, native-audit | Verify replacement block and item variants on reload. Together they contain 323 model files and 218 blockstate files. |
| Command, Commons, Early Window, HBM, Satiscraftory | Record class loading through title and first use. Keep registration order and early initialization intact. |

The expanded scan checks all 435 client pins and 282 embedded archives.
It follows each path in `META-INF/jarjar/metadata.json` recursively and
includes conventional `META-INF/jarjar/*.jar` entries once. A missing
declared file fails the audit. The additional 60 archives across 38
top-level files contribute 7,558 class entries and 45 model descriptions.
For example, Chalk declares Mortaar under `META-INF/jars/`. Keep separate
copies in the inventory even when they have the same class names. Loader
selection determines which definition runs.

Across the full client set there are 189,470 class entries outside
`META-INF/`, 138,798 model files and 31,524 blockstate files. Add 294 PNGs
to the earlier 117,454 texture count for a revised 117,748. The additional
45 model files come from three copies of Foundation. No additional
blockstate files were found. Within the 60 extra archives, 5,276 distinct
class names account for 5,441 distinct name and byte combinations.
Exclude generated assets from these totals. Archive entries cannot
establish loaded classes, retained models, visual parity or process RAM.

For the [state and model trials](state-memory.md), all 12 new class
entries mentioning BakedQuad are in Foundation. The three copies use
identical MimicQuads bytecode. Its only `getVertices` call immediately
clones the array. No new class names both BakedQuad and `flags` or uses
`moreculling$hasTranslucency`. None names the three sparse state fields.
The three FruitLeavesBlock hits for StateHolder and `values` call
`Direction.values()`. Expandability mixes into BlockStateBase for fluid
collision. Check mimicked blocks, leaves and fluid collision during live
validation. These byte searches cannot exclude reflection or later mixins.

Chipped 4.0.2 has 6,981 blockstate and 16,832 model files. Only 39 model files
define elements. Match a single unnamed variant specifying only a model, no
other blockstate keys, and an item file containing only that model as parent.
Of 4,092 such pairs, 3,729 use cube_all with **3,729 distinct texture maps**.
Another 1,427 blockstate files use Athena loaders. Avoid merging by parent or
assuming every file produces unique geometry. Check whether block and item
bakes coexist and have equal transforms, render metadata and sprites first.
See [the registration comparison](state-memory.md#sharing-registration-factory-classes)
for the matched .8 class trial.

## Client patches

Use [Optimizations](launcher-optimizations.md) to turn one control off and relaunch for comparison.
Auto applies six switches in both profiles when dependencies are present.
The Generated file names option is experimental and off by default because a full listing costs more. The hook versions are
pinned. No gameplay registry, network packet, resource pack, save or heap limit changes.

| Control | Mechanism | In-game check |
|---|---|---|
| Generated file names | Keep one folder prefix per run of generated paths, plus byte ranges for ASCII basenames. Rebuild immutable IDs only when enumerated. Requires Generated resource folders. | Visit generated furniture, replace a model and reload twice. Check listing peaks and time. |
| Accessory checks | Accessories 1.1.0-beta.54+1.21.1 skips the diagnostic name on a successful bounds check. Invalid indices still reach its original logger. | Equip gear, change slot counts, check active and cosmetic slots, then reconnect. |
| Accessory sorting | Accessories Compatibility Layer 0.1.13 [sorts a single snapshot](#equipment-scans) at first traversal. Keep its comparator, tie order and handler conversion. No inventory is cached. | Swap Create goggles, stack air tanks and check the overlay and depletion order. |
| Instrument checks | Scan carried and active worn stacks together once per tick, including nested fused parts. Keep server queries unchanged. | Change a watch, compass and fused GPS, check F3 and the compass bar, then reconnect. |
| Fairy Lights | Fairy Lighting 8.0.16 returns no fastener for unrelated block entities. Skip their calls during chunk collection. Preserve event subclasses and the capability path for fasteners. | Cross a chunk boundary with connected fences and moving lights. Break and reconnect them. |
| Menu buttons | FancyMenu 3.11.0 reuses its most recent weak lookup probe under its own lock. Ownership, registered keys, invalidation and freshness stay with FancyMenu. Requires Animated menus. | Switch layers, click buttons, drag a slider and reload. |
| Season checks | Serene Seasons 10.1.0.9 reuses a single name by immutable dimension ID identity. Check the live list each time. | Check foliage and sky after dimension changes and a whitelist edit. |

The independent Every Compat registration filter work shares the same loading hotspot. Use one hook
per rule. The generated file index here changes a different stage, after Moonlight builds its resource tree.

## Offline evidence

Java 21, serial GC, two processors. Pinned classes were woven with the isolated Mixin service.
The screen and season tests use the original methods with no GPU. The season config framework,
block entities and chunk are fixtures. The Survey replay uses the production scan methods with
synthetic item masks. Original, patched, patched and original ran in separate processes.

| Operation | Before, allocated bytes per call | After, allocated bytes per call |
|---|---:|---:|
| Named valid slot, one million checks | 32 | 0 |
| Sorted values, 21 slots, 100,000 scans | 784.4–818.6 | 448.0–461.2 |
| Same menu layer, one million hits | 32 | 0 |
| Fairy Lights, 512 block entities, 20,000 passes | 8,312 | 120 |
| Dimension in a two-entry list, 200,000 checks | 67–95 | 9–28 |

Two repeat series of slot tests use the installed validity method with a test size and logger plus the installed bridge
with a mutable map. They compare valid and invalid indices, absent names, diagnostics, reverse order,
tied comparisons, changes before first use and repeated iterator exhaustion. The JVM can still allocate
during sorting. These numbers cover the query in the replay and exclude game rendering.

During the isolated .7 Compact integrated run at six render chunks and five simulation chunks,
the 4 GiB heap ran out while the recipe book copied unchanged Moonlight alternatives. This stack
identifies the failing allocation. It does not establish what retained the rest of the heap.
A separate experiment copied the unchanged list by index. On 4,096 alternatives that reduced
allocation from 32,848 to 16,448 bytes but raised thread CPU from 1.91–2.32 to 9.89–11.45 μs.
We excluded that change. Test world entry separately from the equipment patches.

The season timings varied across runs. No frame rate claim follows from these allocations.
All 16,384 inventory and nested accessory combinations matched. For 41 empty carried slots
and eight empty worn slots the scan visited 49 slots instead of 343.

The generated index comparison checked 149,450 files, 133,648,283 bytes, 6,333 folder probes
and 1,541 lookups. The full listing deliberately pins all suppliers at once. ModernFix's
[model index](model-files.md) can discard many of those names, so measure both cases separately.

Two warmed pairs with Java 21, a 512 MiB fixed heap and C1 compilation measured the folder
index at 20.39 MiB with shared folders and 7.61 MiB with packed names. Holding the full listing
as well raised the respective totals to 37.28–37.29 and 43.32 MiB. The listing took
1.97–2.61 and 3.91–4.81 seconds of thread CPU, respectively. Treat this as a tradeoff. A first same-process trial produced an impossible
negative delta, so each reported configuration ran in a fresh JVM after a warmup, with four
test-only collections per reading. No game code forces a collection.

### Equipment Scans

The .7 in-world allocation sample includes the Accessories bridge during Create goggles
and backtank checks. The .8 Compact pilot loaded the same bridge hook. Its recording lacks
allocation stacks. The comparison below uses the published .8 client `69531844ea99`.

With **Accessory Sorting** enabled, the bridge sorts the slots in one array on the first
iterator read. Key, value and entry scans still use the bridge’s comparators. Stable ties
keep encounter order. Conversion to a handler stays lazy and the next scan sees new gear.
The patch requires the exact three instruction patterns in Compatibility Layer 0.1.13.
Changing a comparator accessor leaves that factory alone. Unknown sizes use a sorted stream.
Disable `slotOrder` or set `exilecraft.originalFrameLoops=true` to bypass the patch.

Each cell shows allocated bytes per scan of 21 slots over 100,000 iterations. The previous
column is a separate run of the original .8 optimization on the same inputs. The two right
columns use fresh JVMs with opposite run orders and the live unmodifiable map wrapper.

| Scan | Hook Off, Normal / Compact | Previous Hook | Normal | Compact |
|---|---:|---:|---:|---:|
| Slot keys | 814.5 / 795.6 | 505.3 | 243.0 | 242.3 |
| Slot values | 1,592 / 1,592 | 944 | 608 | 608 |

The earlier sorted-values row used a plain map. Repeating that case yielded 216–238 bytes
per scan. The replay also exercises the installed filtered map. Accessories beta.54 reported
20 entries but yielded zero in this fixture, even without the hook. Sorting follows actual
iteration and never inserts phantom slots. Verify live equipment swaps, restricted slot
types, overlays and depletion order in game. This measures allocation traffic only.
Frame times and whole-process RAM remain open.

## Reproduce

Run from the repository root with Java 21, Python 3.11+, populated ModDev and compiled Exile Core
classes. GAME is the managed .minecraft directory. The inventory requires matching pins and
a matching client receipt. Use a private allocation recording with stacks, not the default
stack-free measurement recording. WINDOWS contains chronological non-overlapping triples, for
example `[["alive","2026-12-27T22:12:38.685-07:00","2026-12-27T22:13:28.685-07:00"]]`.

```sh
python3 -B tools/perf/test_mod_costs.py
~/.local/bin/agent-check -- exo-python tools/perf/mod_costs.py "$GAME" "$JFR" "$WINDOWS" "$OUT/mods.csv"
~/.local/bin/agent-check -- bash tools/perf/check-mod-scans.sh "$GAME"
~/.local/bin/agent-check -- bash tools/perf/check-mod-overhead.sh "$GAME"
~/.local/bin/agent-check -- exo-python launcher/build.py --test --out "$OUT/launcher"
```

| Reference | SHA-256 |
|---|---|
| Client index | `5724fe596b2bd2c7b5c0f675cf9cd15566115b2a3f91c24a886ed312d4d33760` |
| Compact .7 JFR | `179c5e9ea55fd7d818e65e6efdfbe114b7491fee166091051ce4092e3408db5c` |
| State census | `a380a30f934d75756c248d5fc16c74ba1fe874f2d7518013dafb829f3f16e145` |

[Windows acceptance](performance.md#check-a-windows-multiplayer-session) remains open.
Start on Compact Auto with the default 4,096 MiB heap and Distant Horizons parked.
Check the whole process against 6,000,000,000 bytes, system paging, VRAM, GC, frame times and
two focused living multiplayer visits including reload and reconnect. Keep integrated-world
results separate. No billable GPU resources were used for this replay.
