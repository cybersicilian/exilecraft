# Where the client uses memory outside the heap

[Nightly .8 · #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · 27 December 2026

## What .7 used

Two passive macOS footprint snapshots of one Compact client on an Apple M5 Max, client
`5724fe596b2b`, 4 GiB heap, Distant Horizons parked. Values are dirty physical MiB.
The connected sample was on a death screen. It cannot establish active gameplay costs.

| macOS category | Title | Connected | Change |
|---|---:|---:|---:|
| Untagged, including JVM | 5,265.86 | 5,362.66 | +96.80 |
| Graphics, including driver allocations | 1,187.23 | 1,701.16 | +513.93 |
| Allocator tag used by LWJGL | 890.02 | 891.50 | +1.48 |
| Malloc | 654.84 | 712.11 | +57.27 |
| Other | 73.26 | 75.10 | +1.84 |
| Total | 8,071.21 | 8,742.52 | +671.31 |

Use `footprint -f bytes -p PID` on macOS outside timed play. Sum the dirty column for
rows marked (graphics). Count Malloc rows separately. The [LWJGL control](compact-memory.md)
grew CoreMedia Capture Data, which can also cover unrelated allocations. Graphics uses unified
memory here. Check VRAM separately on a discrete GPU.

The earlier two-join .7 JFR had a 4,096 MiB committed heap and about 1,058 MiB of metaspace
including class space. Direct-buffer pool usage was only about 37 MiB at peak.
Those measurements overlap OS categories. Subtracting *used* heap from footprint also counts
unused heap pages that are still resident. Direct-buffer counters miss native images and the driver.

The log lists 27 atlas creations. Summing width × height × 4 bytes at every logged mip level
gives 935 MiB at RGBA8, including blocks (672), armor trims (85.25) and particles (64).
These are raw graphics sizes. They cannot be added to the footprint or used to explain
the entire 514 MiB increase on connection. The atlases were created before title.

## Change in .8

Both profiles keep the base image for model queries, JEI, transparency, footsteps and leaf color.
For a bundled static block or item, release the smaller CPU images only after a successful
synchronous first upload. Keep the GPU mip chain and the existing background generation.
A second upload rebuilds the chain once with the active Minecraft generator and retains it.
Queued uploads retain all images. No tick work, allocator purge, forced GC or heap flag change.

Exclude custom constructors, resource overrides, animation metadata, non-RGBA images, other
atlas paths and TRMT's custom mip generation. Recheck mods on upgrades. The .7 scan covered
731 JARs including nested libraries. Particular and JEI read level zero, Fusion can supply a
constructor, and Sodium's interpolation needs animated images. Direct access to higher
levels by a future mod could break this assumption. Use `-Dexilecraft.keepSpriteMips=true`
to disable release independently. `-Dexilecraft.fullAtlas=true` bypasses the sprite wrapper.

The launcher can set these JVM properties independently. When a property is absent, the
table gives the default. Disable a switch explicitly with `false` and enable it with `true`.

| Property | Compact | Standard | Scope |
|---|---|---|---|
| `exilecraft.optimize.spriteMips` | On | On | Release secondary CPU images after upload |
| `exilecraft.optimize.textures` | On | Off | Apply Compact block and item budgets |
| `exilecraft.optimize.effects` | On | Off | Apply particle and Ichor budgets |

An explicit Standard pack budget still applies when the texture property is absent.
The diagnostic flags above take priority. `exilecraft.fullEffects` disables both effects.

## Offline evidence

Run `~/.local/bin/agent-check -- bash tools/perf/check-client-memory.sh "$GAME" --atlas-only`
from the checkout on this Mac with Java 21 and the [cached test inputs](memory-budget.md#repeating-the-8-checks).
The .7 corpus includes 91,779 primary-namespace block and item PNGs without sidecars.
All Standard base pixels matched. Checked rebuilt RGBA pixels, subsequent reuse, native close,
queued upload, pack and constructor bypass and disabled modes. The test simulates completion
at the upload boundary without GL. No stitching, renderer mixins or live selection are implied.

| Retained native pixels in MiB | .7 | .8 before release | .8 after release | Sprites released |
|---|---:|---:|---:|---:|
| Compact, two extra levels | 222.11 | 135.65 | 103.36 | 91,765 |
| Standard, four extra levels | 920.62 | 920.62 | 691.15 | 91,735 |

Compact combines [earlier .8 base reductions](memory-budget.md) with 32.29 MiB from this change.
The .7 Compact control used the installed loader. Standard uses the original full-size path
as control. A file inventory includes unused sprites and omits generated ones.

Separate Java 21 processes with two CPUs and a 1,000 MiB heap retained the full set,
generated mips on one worker and sampled a pixel per level on the caller. Compare .8
with release disabled and enabled. After simulating upload, allocate and fill another batch
of the same mip sizes on the worker. Each footprint followed a test-only GC and 1.3 s wait.

| Physical MiB, one run per case | Keep | Release | Difference |
|---|---:|---:|---:|
| Compact after upload | 319.19 | 316.85 | 2.34 |
| Compact after second batch | 356.69 | 322.77 | 33.92 |
| Standard after upload | 1,153.27 | 1,091.71 | 61.56 |
| Standard after second batch | 1,401.86 | 1,148.81 | 253.05 |

The allocator caches free pages. The second batch deliberately favors reuse, and footprint
also includes JVM variation. Avoid projecting these numbers onto a live game. Deferring
generation until upload moved 766 ms and 4,448 ms respectively into the simulated render
stage, so that variant was dropped.

## Combined Nightly .8 release checks

Track both profiles under [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).
[Owners and measurements](http://exo/office/o-940d12ed4967) · [Recorded .7 visits](client-allocations.md) ·
[Guide and overlay tests](memory-budget.md#guide-layers-and-damage-overlays-in-8)

### Nine follow-ups before source cutoff

- [ ] Collect `h-9ffed7` for lossless atlas packing and `h-c6799b` for the other eight rows
  before freezing .8. Both were working at the 22:51 MST check on 27 December. Record their
  final commits, exact offline commands, results, packaged classes, flags and outstanding gates.
  Verify each change against the chosen source and payload. Flag missing or rejected candidates
  in [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) instead of counting them as included.
- [ ] For each row use the live matrix below. Compare enabled and original behavior at matched
  settings wherever independently switchable. Check visuals, feature parity, peak and steady RAM,
  first-use latency, GC and frame pacing. Record evidence in each profile column. Investigate
  regressions or missing coverage before marking a row passed.

| Follow-up | Required comparison | Standard .8 | Compact .8 |
|---|---|---|---|
| Lossless atlas packing | Full .7/.8 inputs, occupied and allocated area, overlaps, UV precision under Sodium, seams, animated frames, mip and shader sampling | Open | Open |
| Shrink on reload | Large → small → large pack switches, GPU allocation recovery, texture placement and stale references | Open | Open |
| Compatible buffer sharing | Concurrent owners, different formats and sizes, independent writes, lifetime through upload, release and reload | Open | Open |
| Immutable state data | State IDs, properties, shapes and registry sync across worlds, isolated mutable values | Open | Open |
| Recipe and resource indexes | Result IDs, ordering, tags, pack priority and invalidation on replacement, removal and rejoin | Open | Open |
| Class loading | Loaded classes, metaspace, startup and first use of deferred features, optional mod compatibility | Open | Open |
| Session caches | Disconnect, different world, repeat join, retained heap and native growth, correct fresh state | Open | Open |
| Duplicate animation frames | Exact pixels, frame order, duration, interpolation, pack overrides and independent playback | Open | Open |
| Draw allocations | Matched movement and HUD scenes, pixel output, draw ordering, allocations per frame, CPU and GPU time | Open | Open |

Report the whole-process target in bytes. 6 GB is 6,000,000,000 bytes. Also show the
6 GiB comparison at 6,442,450,944 bytes. Keep GPU accounting separate where appropriate.

### Release package

- [x] Confirmed local main contains `86af3bbaf`, `163629cff`, `e7930c18c`, `866041a129` and
  `028fa26b22`. Include subsequent integrated work at the final source cutoff.
- [ ] Record final source SHA. Recheck ancestry and later changes. Rebuild `exile-earlywindow`,
  `exile-core` and `exile-frontier` together in the combined queue, including any other changed modules.
- [ ] Extract the actual release payload. Record client and JAR hashes. Compare packaged classes
  and mixin resources to the rebuilt outputs, including Earlywindow's `CompactArchives`, Core's
  `CompactGeometryMixin`, `CompactModelPathsMixin`, `CompactAnimationMixin`, `CompactTuningMixin`,
  `SeasonColorHandlersMixin`, `GuideLayers`, `GuideLayerMixin`, `CompactSprites` and `StaticSprite`,
  and Frontier's `CrackSteps`. Check archive preparation and mixin application in the live log.
- [ ] Run `tools/perf/check-client-memory.sh` and `tools/perf/check-texture-reloads.sh` with
  each reference game directory under the Mac test guard. Retain reports. Earlier offline
  guide/overlay tests covered 80 pack changes and 94 × 8 variants with simulated uploads.

### Live matrix

Use one recorder and one game at a time. Fill each column separately with results or a
specific blocker. Match .7 and .8 within each profile by machine, launcher, heap, CPU count,
resolution, route, view distance, shader pack and resource packs. Record any differences.
Use a safe living-player route and a compatible test server or world for each release.

| Live evidence | Standard .7 | Standard .8 | Compact .7 | Compact .8 |
|---|---|---|---|---|
| Effective settings and installed hashes | Open | Open | Prior run only | Open |
| Cold start, title, join and same-process rejoin | Open | Open | 21.212 s / 19.799 s entries | Open |
| Focused movement, first use and frame pacing | Open | Open | Unmatched | Open |
| Shader off, on and back off, fallback | Open | Open | Open | Open |
| Seven chapters and damage transitions | Open | Open | Open | Open |
| Repeated stock, override and restoration reloads | Open | Open | Open | Open |
| Post-reload memory trend and log review | Open | Open | Open | Open |

- [ ] For every phase capture peak and steady physical process RAM, post-GC heap, total and
  longest GC pauses, full collections, frame time percentiles and stalls. Mark missing events
  and focus loss. Measure first-use spikes and memory after equal settling windows per reload.
  The .7 Compact first 45 s had 0.443 s GC pauses. Death at 51 s and rejoining on that screen
  leave focused play unverified. Get matched evidence before claiming gains.
- [ ] Confirm full detail in Standard and the intended Compact settings, including Distant
  Horizons exclusion. Verify active shader state visually and in logs through each transition.
  If Compact locks shaders off, verify the restriction and fallback, mark shader-on untested
  and leave the restriction intact.
- [ ] Visit every NeoVitae chapter and inspect all three parallax layers. Exercise a damaged
  boss through changes in damage level. Compare first use with revisits under each supported
  shader mode. Check animations, JEI, leaf colors, Ichor, smoke and missing textures.
- [ ] Repeat F3+T with stock resources, a PNG override for `alchemy_array_base.png`, a
  metadata-only override for `altar_base.png`, a separate override of the shared source layer,
  and custom boss `_cracks.png`. Check independent chapter and layer behavior after each change.
  Remove the test pack, reload repeatedly and verify original art and correct shader fallback.
  Check for stale registrations, closed images, missing mips, warnings, errors and retained growth.
- [ ] Report each profile's matched .7 → .8 differences, route and evidence. Investigate
  repeatable regressions in joins, reloads, GC and frame pacing before accepting RAM savings.
  Verify the 6 GB process target on physical 8 GB Windows hardware separately.
