# Mod costs on an 8 GB PC

[All 448 decisions](http://exo/office/o-de855dfb3b37) · [Tracking issue](https://github.com/cybersicilian/exilecraft/issues/3709) · [Release checks](play-measurements.md)

## Coverage

The installed Nightly .7 Compact run used 444 client JARs. One more, Distant Horizons, was parked.
Together with three server-only files this covers the 426 packwiz pins and 22 additional bundled JARs.
The audit verified the manifest digest, each applicable release hash and each pin. It inspected
223 nested archives inside their parent JARs. Libraries can occur in several archives or have several IDs.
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

## Client patches

Use [Optimizations](launcher-optimizations.md) to turn one control off and relaunch for comparison.
Auto applies six switches in both profiles when dependencies are present.
The Generated file names option is experimental and off by default because a full listing costs more. The hook versions are
pinned. No gameplay registry, network packet, resource pack, save or heap limit changes.

| Control | Mechanism | In-game check |
|---|---|---|
| Generated file names | Keep one folder prefix per run of generated paths, plus byte ranges for ASCII basenames. Rebuild immutable IDs only when enumerated. Requires Generated resource folders. | Visit generated furniture, replace a model and reload twice. Check listing peaks and time. |
| Accessory checks | Accessories 1.1.0-beta.54+1.21.1 skips the diagnostic name on a successful bounds check. Invalid indices still reach its original logger. | Equip gear, change slot counts, check active and cosmetic slots, then reconnect. |
| Accessory sorting | Accessories Compatibility Layer 0.1.13 reads a sorted stream into an array at first traversal. Keep its comparator, tie order and handler conversion. No inventory is cached. | Swap Create goggles, stack air tanks and check the overlay and depletion order. |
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
