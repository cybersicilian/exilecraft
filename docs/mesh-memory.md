# Nightly .8 geometry memory

Both profiles can keep unused models smaller. The target is an 8 GB **computer** under
[#3709](https://github.com/cybersicilian/exilecraft/issues/3709). See [memory budgets](memory-budget.md)
for the rest of the process, the managed client and the live test plan. The Compact .7 run on
27 December reached 8.81 GiB median process footprint in the first minute on a unified-memory
Mac. That window includes a death and the rejoin reached a death screen. It does not establish
playability. None of these isolated Java measurements should be subtracted from that footprint.

## Which mods hold the geometry?

The .7 primary-namespace scan found 79,072 cubes. Three mods supplied 66,939. The last column
measures the added heap after opening all the previously packed models of one mod, with the others
held constant between collections. The values depend on order and JVM noise.

| Mod | Cubes scanned | Heap added on expansion |
|---|---:|---:|
| Superb Warfare | 33,954 | 23.85–26.78 MiB |
| CelesTech | 19,796 | 23.06 MiB |
| Exile Frontier | 13,189 | 12.11 MiB |
| NTGL | 2,107 | 2.72 MiB |
| CGS | 1,276 | 0.95 MiB |
| Oritech | 1,181 | 1.54 MiB |

GeckoLib 4.9.5 builds the mesh as usual. After a successful bake, the hook packs the cube lists
before the cache publishes them. A model retains its own mutable bones and locator extensions.
The [first cube request](#skeleton-lookups-and-first-draws) restores a mesh or attachment section
and releases its compressed data. Subsequent reads do no more decoding. No global eviction, file reads or second bake on the render thread.
Storing the parsed tree instead took more heap in an initial test and required repeating the bake.

Only the built-in factory and audited mod sources qualify. Models outside 16–2,048 cubes and
unsupported face layouts keep their original lists. In the replay 374 of 812 models qualified.
The byte buffer reserves up to 477 bytes per cube plus four per nonempty cube list. LZ4 uses the Java implementation already
in Minecraft. The test checks all 73,556 packed cubes and 1,414,472 vertices, including raw
floating-point bits, UVs, missing faces and identity sharing between corners. It exercises concurrent
first access, mutation, independent reloads, custom factories and pack overrides.

| Retained heap increase in the model replay | Previous | Packed |
|---|---:|---:|
| Before model use | 117.03–117.04 MiB | 44.06–46.93 MiB |
| After opening a seeded quarter of the files | 117.04–117.05 MiB | 68.83–71.69 MiB |
| After opening every model | 113.63–113.64 MiB | 113.67–113.68 MiB |

Two pairs of fresh JVMs used Serial GC and a 384 MiB heap, before and after adding the default-on switches. The baseline's drift shows the
noise in process-wide heap deltas. The seeded sample illustrates partial use. A real route may
load a different mix. This initial version recovered little after every mesh had been accessed. First access
to a packed model took 1.38–1.76 ms at p95. The slowest observations were 8.59 and 12.37 ms in these low-priority replays. Check simultaneous first
draws in inventory and combat, especially on a slower CPU. Packing adds temporary allocation
and CPU during reload. No frame-rate improvement or whole-game peak reduction is established here.

## Warm models and animations

This follow-up compares the earlier .8 code at `dd2ca4f9b` with the same packed models
and linear key sharing enabled on both sides. Each pair used fresh Java 21 processes,
384 MiB heaps, one processor and Serial GC with full compaction at every sample.
These are increases in **retained Java heap** in two separate offline replays.
Keep them separate from each other and from live process measurements.

| Post-GC MiB | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| 812 models loaded | 39.92 | 35.94 | 39.92 | 35.94 |
| Seeded quarter opened | 60.98 | 55.32 | 60.98 | 55.32 |
| All models opened | 113.64 | 103.69 | 113.64 | 103.69 |
| All 19,102 bones tracked twice | 113.64 | 107.23 | 113.64 | 107.23 |
| 258 animation files, nine mods | 26.21 | 21.82 | 26.21 | 21.82 |

The mesh encoder indexes immutable pivots, rotations and dimensions within one model.
It drops the hash table after packing. The first draw uses a dense array of references
and keeps editable normals and corners separate. Lists lose unused capacity. For the
374 packed models, untracked built-in bones release three identity matrices before
publication. A first matrix read or write restores the three together, once per bone.
Frontier bosses can enable tracking for an entire skeleton. Forcing this on every bone
spent 3.54 MiB of the initial 9.95 MiB warm saving. The other 6.41 MiB survived.
First access p95 was 1.64 ms in Normal and 1.48 ms in Compact in the matched pair.
Timing varied with host load. Check first draws and boss attachments live.

The animation replay covers the nine additional namespaces listed in
[memory budgets](memory-budget.md#nightly-8-mod-loading-and-effects). It preserves all
344,130 positions. The 340,735 replacements include 44,190 Catmull-Rom positions with
two constant control points and 74,258 other newly eligible positions. Sharing requires
the same built-in curve, endpoint and control point identities, argument order and
duration bits. Scripted values, custom curves, step keys and pack overrides stay separate.
The test samples the real interpolator at a quarter and three quarters of each replaced
key. The dictionary lives only during a file bake.

## Queued animation samples

Both clients use **Animation keys** for GeckoLib 4.9.5. During normal clip
playback, the controller queues points for three axes each of rotation,
position and scale. Untouched packed tracks have constant endpoints. This
version applies rotation sign and degree conversion only to nonconstant
expressions. Construct the point at the indexed lookup so its temporary
location can stay local, even when the point itself escapes into a queue.
Keep a fresh point per request. Edited lists, expressions and custom packs
use the original operation. Transitions, interpolation, event handling and
queue order stay with GeckoLib. Recheck all nine call sites on version changes.

With Java 21 and the managed .7 files, run
`~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-geometry.sh "$GAME" --queues`.
The control at `5d82a83de` already includes the single-use storage below. Each
profile runs both transformed controllers on the same thread in a 224 MiB JVM
with separate class loaders. Compact reverses the loading order. The first
four pairs warm up. The remaining ten alternate which version runs first.

The fixture uses eight ticks per clip, real bone queues and empty event lists.
It keeps positive finite clips with constant endpoints. Before timing, each
queued result must select the scanner's key object and exact local tick bits.
The replay checks queue lengths, durations, start and end values, edits
and reevaluation at the same tick. CPU and allocations are medians per sweep.
The paired CPU change is the median of ten individual relative changes.

| Clips | Profile | Allocated MiB | CPU ms | Paired CPU change | Faster pairs |
|---|---|---:|---:|---:|---:|
| Frontier, 1,176 | Normal | 32.085 → 32.085 | 26.61 → 26.49 | +0.1% | 4/10 |
| Frontier, 1,176 | Compact | 32.085 → 32.085 | 25.45 → 25.92 | +4.7% | 2/10 |
| Ten sources, 1,497 | Normal | 39.848 → 30.229 | 20.52 → 20.2 | -2.8% | 7/10 |
| Ten sources, 1,497 | Compact | 39.848 → 30.229 | 23.35 → 23.8 | +1.1% | 5/10 |

The four existing parser skips below were the same in both implementations.
A tested eight-slot point cache also reduced allocation, but increased CPU
by 15–17% on Frontier. Direct sampling keeps no additional cache.
The allocation figures are temporary bytes per sweep. The test does not
measure retained heap, frames or process RAM. Check first play, transitions,
scripted rotations, reloading and equipment swaps on both clients once
the #3750 safety hold clears.

For the earlier single-use change, `--paired` compares `f2d2abd37` with
the current lookup using the same alternating harness. Mode 0 samples
all axes, mode 1 uses batches of 128, and mode 2 passes those batches
through one animation point queue. The latter forces points to survive
the call. It exposed a mixed-track slowdown missed by the value-only
checks. This synthetic queue calls the individual sampler. Use `--queues`
to exercise the actual current-clip loop and individual bone queues.

## Single-use animation keys

The shared **Animation keys** setting in Normal and Compact now keeps qualifying
GeckoLib 4.9.5 axes compact until the first read or edit. For a linear key that
occurs once in its file and starts at the preceding endpoint, keep the endpoint
and exact duration. Keep the initial start separately. Share identical duration
arrays inside one file. Repeated keys, discontinuities and curves keep their
objects, even on mixed tracks. The first reader expands the private array in
place under a lock and publishes it once. Later reads use the existing sparse
time index. Edits still detach the axis. Only axes of 5–512 keys with at least
five eligible keys and a strict majority eligible use this representation.

The launcher switch `animationKeys` controls sharing, indexing and this storage
together. Custom packs bypass the hook. Enabling the separate experimental
`coldClips` option selects its own path for Frontier instead.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-geometry.sh "$GAME" --linear`
with Java 21 and the managed .7 inputs. The control at `f2d2abd37` already has
the sharing and playback changes below. Each pair uses fresh 224 MiB Serial GC
processes and a transformed controller. Order reverses for Compact. Heap deltas
are measured after collection, first after loading, then after looking up tick zero
on every fourth packed axis, then after sampling all deterministic tracks.
Quarter use is a sensitivity check. Actual play can select different tracks.

| Input | Profile | Before playback MiB | Quarter use MiB | After playback MiB | CPU ms per full pass | CPU ms in batches of 128 axes |
|---|---|---:|---:|---:|---:|---:|
| Frontier | Normal | 33.590 → 25.158 | 33.591 → 27.420 | 33.629 → 33.633 | 16.24 → 12.23 | 11.46 → 8.89 |
| Frontier | Compact | 33.592 → 25.159 | 33.593 → 27.420 | 33.631 → 33.633 | 16.12 → 24.98 | 12.37 → 16.58 |
| Ten sources | Normal | 19.394 → 18.520 | 19.435 → 18.790 | 19.462 → 19.465 | 20.15 → 13.89 | 12.00 → 10.53 |
| Ten sources | Compact | 19.392 → 18.523 | 19.433 → 18.792 | 19.460 → 19.466 | 15.26 → 13.77 | 11.06 → 10.99 |

The two sweeps each sampled twelve ticks per axis. The table shows median
thread CPU over the last five of seven passes. Times varied substantially.
Compact Frontier took 8.86 ms more per **696,204** lookups in the full sweep.
In the earlier Frontier-only run the increase was 1.55 ms. Keep first-use
latency and steady frame times open for both clients. A single result
construction in the indexed lookup lets HotSpot eliminate temporary objects
in this replay. Median allocation per Frontier pass fell from 15.93 to 0.00 MiB
at the reported precision. The ten-source sweep stayed at 18.22 MiB.

Loading allocated an extra 2.88–2.89 MiB in Frontier and 0.07 MiB elsewhere.
Touching all packed axes once across the two phases allocated an extra 9.88 MiB
and 1.04 MiB respectively. These are temporary allocation comparisons.
Retained savings diminish with use and disappear after full playback.

Both profiles matched both checksums per input. The controller passed 4,277,700
boundary comparisons, including raw tick bits. Separate fixtures cover signed
zero, discontinuities, shared keys, concurrent first reads, editing a cold track,
pack overrides and the size limits. The same four parser skips listed below
remain. Verify boss transitions, equipment swaps, reloads and process RAM on
8 GB Windows after #3750 clearance. No combined-client measurement yet.

## Bundled animation tracks

**Animation keys** now applies Frontier's per-file storage and playback index
to the nine mods above and Exile Core in Normal and Compact. Identical ordered
key references share arrays. Constant built-in curves use the same timing
index as linear tracks. A distinct editable list for each empty axis allocates
its backing storage on first write. Step, scripted and unsupported tracks keep
their original lists. Custom packs bypass the hook. The separate **Frontier
animations** option still selects the cold codec exclusively for Frontier.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-geometry.sh "$GAME" --tracks`
with the managed .7 assets and Java 21. The control at `ac9118f05` already
includes Frontier indexing and constant key sharing. Both sides run the same
transformed GeckoLib 4.9.5 controller in fresh 224 MiB Serial GC processes.

| Replay | Profile | Post-playback MiB before → after | CPU ms per pass before → after | Allocated MiB per pass before → after |
|---|---|---:|---:|---:|
| 270 files, ten sources | Normal | 21.633 → 19.445 | 19.15 → 19.17 | 17.74 → 18.22 |
| 270 files, ten sources | Compact | 21.632 → 19.446 | 14.71 → 15.59 | 17.74 → 18.22 |
| 124 Frontier files | Normal | 34.380 → 33.602 | 24.68 → 21.18 | 15.93 → 15.93 |
| 124 Frontier files | Compact | 34.382 → 33.601 | 21.73 → 21.08 | 15.93 → 15.93 |

Each pass sampled 775,092 points across ten sources or 696,204 in Frontier.
Checksums matched. CPU and allocation figures use the last five of seven
passes (median). The mixed replay allocated 0.48 MiB more per pass and
Compact took 0.88 ms longer. Timing varies with the host. Keep these isolated
heap results separate from process RAM, frame times and earlier comparisons.

Of 372,819 positions outside Frontier, 364,674 used packed lists. Axes with
nonconstant endpoints (4,233 positions) stayed unpacked and out of the
deterministic replay. The loader skipped the same four animations on both
sides (`attack_single`, `supernova`, `animation.qbz_95.edit`, `animation.vector.edit`).
Across both datasets, 4,277,700 boundary checks matched key identity and raw
tick bits. Recheck mod interactions, transitions, custom packs and reloads in
the combined client after #3750 clearance.

## Frontier animation playback

The original **Animation keys** playback change shared identical sequences inside a
bundled Exile Frontier file as well as individual constant keys. Each axis owns
its list. The first edit copies that axis and returns it to GeckoLib's ordinary
scanner. Linear axes of 24 keys or more store the exact accumulated times after
every eight keys. A binary search skips completed groups. The original controller
still evaluates rotation, values and easing. Empty, edited and unsupported lists
use its original lookup. Custom resource packs keep their own data. The experimental
**Frontier animations** setting selects the separate cold clip implementation.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-geometry.sh "$GAME" --playback`
with Java 21, GeckoLib 4.9.5 and the managed .7 installation. The replay uses 124
files with 1,057,314 key positions. It compares the selected key by identity and
the local tick by raw bits at every boundary and both adjacent doubles. It also
checks edits, zero durations, pack overrides and playback through the transformed
controller on ordinary lists. The control uses the original controller with the
previous per-file constant key sharing.

| Metric | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Retained heap after load, MiB | 36.81 | 34.30 | 36.81 | 34.30 |
| Retained heap after playback, MiB | 36.84 | 34.34 | 36.84 | 34.34 |
| Thread CPU per 696,204 animation points, ms | 21.91 | 16.55 | 14.36 | 10.00 |

Fresh 224 MiB Serial GC JVMs used one processor and synchronous compilation.
The CPU figures are medians of the last five of seven passes, sampling each
nonempty axis at twelve ticks spanning its duration. Both profiles produced the
same checksum. The transformed controller with ordinary lists took 17.76 ms in
a separate control. Timing varies with host load. These figures exclude rendering
and do not predict frame rate. Check boss transitions, interrupts, reloads and
actual frame times on the combined client after #3750 clearance.

## GeckoLib face and corner storage

Both profiles use this layout with the existing **GeckoLib meshes** option
(`exilecraft.optimize.geometry`). A rectangular face can store two opposite UV
pairs and its winding. Each pair uses 16-bit floats only if all four values
round-trip to the identical 32-bit words. The normal must match the direction
exactly, allowing a mirrored X component. Other faces retain full normals and UVs.
New corners can reuse identical coordinate bits from the first or most recent
corner. A separate index preserves which vertices share a mutable position.
No recalculation from model dimensions or disk cache is involved.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-geometry.sh "$GAME" --meshes`
on the pinned installation with Java 21. The check compares every packed model with
an independent bake. It also covers swapped UVs, signed zeros, a NaN payload, custom
normals, missing faces, coincident corners and a rejected ninth corner. The same
374 models qualified out of 812, with 73,556 packed cubes and 1,414,472 vertices.

Using this harness with the helper from `fe8e7ba63` and then the new helper gave
these retained heap increases in MiB. Each sample used a fresh 220 MiB Serial GC
JVM per profile with one processor. Compare within this table, since the class
loading baseline differs from the older measurements above.

| Model use | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Loaded | 31.62 | 24.88 | 31.61 | 24.88 |
| Seeded quarter opened | 50.99 | 46.22 | 51.00 | 46.22 |
| All opened | 99.37 | 99.37 | 99.37 | 99.37 |

The layout probe measured 13,258,362 → 6,206,523 compressed bytes. Opening every
packed model allocated 106.47 → 90.80 MiB on the calling thread. First-use CPU p95
was 1.15 → 1.07 ms in Normal and 1.41 → 1.04 ms in Compact. Wall times varied
widely, including a 1.17 s outlier in the Normal control. Test first draws and
reloads in combat on the combined client. These runs establish neither FPS nor
whole-process RAM on an 8 GB computer.

## Skeleton lookups and first draws

GeckoLib 4.9.5 uses the same bone tree for animation, attachments and drawing.
On bundled models supported by **GeckoLib meshes**, registering bones, taking animation
snapshots and looking up attachment names can now leave the cubes packed. The
first request for a previously populated cube list restores its section once.
The renderer skips hidden bones before asking for their cubes. Most models
use one section. [Superb Warfare](#superb-warfare-attachments) can keep
unused attachments compressed after the rest of a model opens.

This uses the existing `geometry` option and `exilecraft.eagerMeshes` bypass.
The pinned GeoBone only accesses its private cube list in the constructor and
`getCubes()`. Keep that invariant under review when changing mods. Every nonempty
owner must be an exact built-in bone with the hook. Mixed or unsupported owners
keep the previous first-traversal behavior. The same original lists are filled
even if bones have been detached or reordered. Concurrent readers share one
expansion. The bake and restore paths can reuse one weakly held byte buffer,
with exclusive access for each operation.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-geometry.sh "$GAME" --skeletons`
under Java 21. The reference uses the helper and mixins from `11699e298`.
The check transforms the installed bone class and calls the model hook with
the original bakery. It compares every eligible cube with an independent bake,
exercises concurrent reads and mutations, and tests a custom bone fallback.

The following measurements compared `11699e298` and `4d9025811` in separate
220 MiB Serial GC processes for each profile. The lookup workload registers all 19,102 bones across 812 models
via `AnimationProcessor.setActiveModel` and checks both registered names and
missing attachments. The rows accumulate in the order shown. The quarter-use
row opens a seeded quarter of the files after the lookups.

| Post-GC MiB over startup | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Loaded | 26.08 | 25.03 | 24.88 | 25.03 |
| After indexing Superb Warfare | 57.63 | 25.43 | 56.43 | 25.43 |
| Then CelesTech | 77.46 | 25.65 | 76.26 | 25.65 |
| Then Exile Frontier | 93.58 | 25.97 | 92.38 | 25.97 |
| All namespaces indexed | 102.01 | 26.51 | 100.81 | 26.51 |
| Quarter of files opened | 102.01 | 47.83 | 100.81 | 47.83 |
| All cube lists accessed | 102.03 | 100.97 | 100.83 | 100.97 |

The loaded baselines vary. Subtract each column's loaded value before
comparing the extra cost of lookups. In both profiles indexing added 75.93
MiB before and 1.48 MiB after. The difference was 53.13 MiB at quarter use
and within 0.02 MiB of zero at full use. These results only apply when models
are indexed ahead of rendering. They overlap with the packed geometry savings.

In separate runs without an earlier skeleton search, the hook added about
0.14 MiB of retained heap. Opening all packed models allocated 91.27 → 83.05
MiB in both modes. The first-use p95 on the calling thread changed from
1.37 → 1.79 ms in Normal and 1.54 → 1.10 ms in Compact. With the prior
search, decoding shifted to the first cube request. Its p95 CPU time was
1.14 ms in Normal and 1.53 ms in Compact. Elapsed times were noisy, with a
328 ms maximum in the previous direct-access control.

A scan of 731 installed archives, including nested dependencies, found no
external direct field access to the pinned GeoBone cube list. It cannot rule
out reflection or runtime transformations. Verify animation, held items,
attachments, hidden parts and first-use frame times in combat and inventory,
including reload and reconnect. Actual process memory and FPS remain unmeasured.

## Superb Warfare attachments

Both profiles use **GeckoLib meshes** for this optimization. The mod still selects
the active attachments. Numbered Scope, Magazine, Barrel, Stock, Grip and AmmoType
branches in bundled Superb Warfare models get separate compressed sections.
A section restores its original editable lists on first access, including any
unnumbered descendants. Switching attachments can open additional sections.
Opened sections stay open. Over 64 sections or mixed bone implementations
fall back to one block. Unsupported geometry leaves the entire bake untouched.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-geometry.sh "$GAME" --attachments`
with the same Java 21 setup as above. The replay loads 85 models from the
managed .7 Superb Warfare 0.8.9.2 jar, calls its `hideAllAttachments` on
registered bones and follows GeckoLib 4.9.5's visibility checks. It then
reveals every branch. Results below are MiB above startup after GC in
separate 220 MiB JVMs. The reference is `4d9025811`.

| Stage | Normal before | Normal after | Compact before | Compact after |
| --- | ---: | ---: | ---: | ---: |
| After indexing | 9.08 | 9.13 | 9.08 | 9.13 |
| 22,266 cubes visible | 40.22 | 29.78 | 40.21 | 29.78 |
| All 33,954 cubes visible | 40.23 | 40.31 | 40.22 | 40.32 |

Keeping 11,688 cubes packed reduced growth from indexing to first draw
by about 10.5 MiB in each profile. First draw allocated 23.07 MiB instead
of 34.58 MiB on the calling thread. Opening everything cost up to 0.10 MiB
extra in this replay. This is an inventory scenario across the whole mod.
The savings overlap with unopened model savings. Check actual attachment
switching and frame times in the game before drawing conclusions about FPS
or process memory on an 8 GB PC.

### Attachment name checks

**Weapon attachments** is on in Compact and Standard Auto. The Superb Warfare
0.8.9.2 client checks numbered bone names every time it draws a weapon. Four
calls to `String.split` can reuse the text of known prefixes and indices.
The table has a fixed 31 entries, including defaults. Each check gets a
fresh array. Unknown names and changed expressions go through the original
splitter. The mod still reads equipment, parses indices and sets visibility.
Disable with `-Dexilecraft.optimize.attachmentNames=false` or use the group
diagnostic `-Dexilecraft.originalFrameLoops=true`. Mesh storage is independent.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-attachment-names.sh "$GAME"`
with Java 21. The replay transforms the installed helper and uses the real
attachment enum and GeckoLib bones. Fixtures supply equipment and ammo indices.
Both profiles matched all 143,948 visibility and child visibility results,
including unknown names, malformed indices and previous visibility states.

| Full sweep of 5,015 bone names | Normal CPU ms | Compact CPU ms | Allocated bytes in either profile |
| --- | ---: | ---: | ---: |
| Inventory | 0.082 → 0.064 | 0.080 → 0.061 | 235,272 → 5,064 |
| Held | 0.090 → 0.066 | 0.089 → 0.060 | 235,272 → 5,064 |

The sweep visits all 85 models in the managed .7 jar. It covers 211 matching
bones with 23 distinct names. Each measurement averages 96 sweeps after 32
warmups. Compact reverses the process order. The allocation count covers
temporary objects on the calling thread. A frame normally draws a subset of
these models. Measure inventory and combat in the client for actual FPS,
garbage collection and process memory.

## CelesTech machine meshes

CelesTech 0.601.2 keeps loaded machine geometry across visits to different areas.
Previously the first lookup expanded an entire file until the next reload. Both clients
now compress the arrays of each piece separately. Repeated raw float values get a
palette index. Each column of indices is stored together and compressed with LZ4.
Positions, UVs, normals and signed zeros retain their original bits.
Small or poorly compressible arrays stay in their original form.

The package-private piece and its containing row retain their identities for GPU
lookups. Only the read-only arrays returned by `datos()` and `normales()` may be
recreated after collection. The four-argument constructor computes face normals
before the hook runs. Recheck direct readers, mutability and record construction
on upgrades. A scan of 731 .7 archives found references to the piece type only
inside CelesTech. Keep the loader, textures, split bounds, culling and GPU uploads intact.

Opening a buffer for CPU drawing releases its packed copy. After 300 client ticks
without a read (100 at higher adaptive pressure),
one task at a time on Minecraft's background executor can compress idle arrays.
Each sweep visits at most 64 entries and stops after processing at least 65,536
floats or exhausting its scan. It finishes the last array, capped at 300,000 floats.
The queue uses weak references so old assets can be collected after reload. A piece
read again during compression stays live. A rejected job leaves the data available.

### Retained heap in the machine replay

| MiB above warmed baseline | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Fresh catalogue | 13.91 | 13.74 | 13.90 | 13.73 |
| All opened | 67.49 | 67.83 | 67.48 | 67.84 |
| Keep using 13 of 53 files | 67.49 | 20.32 | 67.48 | 20.32 |
| Reopen everything, then leave idle | 67.49 | 13.76 | 67.48 | 13.76 |
| Reopen everything again | 67.49 | 67.70 | 67.48 | 67.71 |

Each column used a fresh Java 21 process with one processor, 384 MiB and compacting
Serial GC. Each process parsed and traversed the installed catalogue once to warm
the classes, then released it before measuring. Each active or idle interval simulated
1,200 ticks with a seeded selection. The harness drained each queued job after timing
the tick callback. The 47 MiB saving depends on the active subset. Keeping every piece
in use costs up to 0.36 MiB more here.

Opening all pieces of one file after eviction took 2.31–11.40 ms at p95 across
the replays, with an 18.46 ms maximum. The previous implementation kept the arrays
and reopened them in under 0.02 ms. The callback p99 was at most 0.044 ms but one
sample reached 23.24 ms. Background work took 261–1,507 ms total per interval.
These are host-dependent elapsed times in a synthetic loop. Check actual frame
pacing, CPU contention, post-GC heap and process RAM with the game running. Visit
a factory, leave it for at least a minute, return and check transparent materials,
animated assembly and GPU reuse. Repeat after F3+T and a same-process rejoin.

### Uploading machine vertices

In CelesTech 0.601.2 the stationary and moving upload paths both pass the vertices
straight to the buffer writer. A one-off upload now leaves compressed vertices in
place. A weak reference lets another reader reuse the identical array while a caller
holds it. If the collector reclaims it between uploads less than 40 ticks apart,
the next upload keeps the array live to prevent repeated decoding.

When CPU rendering already opened the vertices, the last upload makes them eligible
for background compression after 40 quiet ticks. The next CPU read restores the
ordinary window immediately, even on the same tick. Face normals keep their own
CPU access history. The worker limits, GPU buffers and cache keys stay unchanged.

| MiB after collection | Normal direct | Normal upload | Compact direct | Compact upload |
|---|---:|---:|---:|---:|
| Fresh catalogue | 13.71 | 13.71 | 13.70 | 13.71 |
| Read vertices only | 65.03 | 13.78 | 65.03 | 13.78 |
| All CPU arrays opened | 67.75 | 67.76 | 67.76 | 67.77 |
| After 240 ticks with 13 of 53 files active | 67.75 | 22.73 | 67.76 | 22.73 |
| Reopened, then idle for 1,200 ticks | 13.82 | 13.82 | 13.82 | 13.83 |

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-machine-meshes.sh "$GAME" --uploads`
with the same inputs as below. Each profile uses one Java 21 process with a 224 MiB
heap and Serial GC. The replay checks both call sites in the transformed class and
calls the injected reader with initialization disabled. It compares this with calling
`datos()` directly on an independently parsed copy. It checks each raw vertex word,
then the full catalogue digest after CPU rendering resumes and after idle recovery.

The table measures retained heap over a warmed baseline after forced collections.
The 240-tick case first opens all arrays, uploads every piece and then keeps 13 files
in active CPU use. Jobs drain synchronously after each tick. Savings overlap with
ordinary idle compression. They depend on uploads, collection and worker availability.
Check repeated uploads, frame times and process footprint in both clients. This
offline test exercises neither the graphics driver nor the game loop.

### Machine codec allocation

The CelesTech codec now borrows a single set of temporary arrays. Concurrent
callers allocate independent buffers when the slot is busy. The slot holds a
weak reference, so it can give back the memory at any collection. Each published
block owns its compressed bytes and each decoded mesh owns its returned floats.
The encoder records a palette index during the first pass and transposes those
indices without looking up every float again. The decoder reads unsigned byte
or 16-bit indices according to the current palette size.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-machine-meshes.sh "$GAME" --codec`
from the checkout with Java 21 and the inputs below. This comparison keeps the
upload hook fixed. It compiles the codec from `e75cb165c` as the reference and
transforms the same installed mod. Normal runs reference first, Compact runs
current first. Each variant runs in a fresh JVM with a 224 MiB heap, Serial GC
and one processor. Each pass opens the 53 files already parsed in memory,
verifies the full digest and simulates 1,200 idle ticks. Collection separates
the phases. The replay drains compression jobs on the measuring thread.

| Median per pass | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Open allocations, MiB | 97.07 | 66.25 | 97.07 | 66.25 |
| Repack allocations, MiB | 178.80 | 69.83 | 178.80 | 69.83 |
| Heap released when idle, MiB | 53.94 | 53.93 | 53.94 | 53.93 |
| Open thread CPU, ms | 71.19 | 70.52 | 62.13 | 67.03 |
| Repack thread CPU, ms | 508.26 | 289.02 | 513.17 | 289.20 |

Five passes follow two warmups. Allocation fell by about 140 MiB per full
open and repack cycle in both profiles. The figures describe cumulative
allocations on the measured thread. They cannot be added to the heap savings
from deferring uploads. Idle recovery stayed within 0.02 MiB of the reference.

The busy test host produced a wide range of timings. Repacking used less CPU
in these runs, but Compact used 4.9 ms more median CPU time to reopen all 53
files. The earlier CPU-only comparison on this host recorded individual file
reopens as long as 33 ms in Normal and 54 ms in Compact. Check factory returns
and frame-time percentiles on the actual client before drawing FPS conclusions.

### Reproduce

Run `~/.local/bin/agent-check -- bash tools/perf/check-machine-meshes.sh "$GAME" --compare`
with Java 21, cached ModDev dependencies and the .7 installation. The comparison
builds the previous mesh hook from `73eeb46de` in a temporary directory. It transforms
the installed mod in isolation with each implementation. The same 53 machine files,
1,500 bones and 2,596 pieces produced the same ordered digest of textures, vertices,
bounds, start indices and normals before and after idle collection and reopening.

The launcher option **Defer meshes** is on in Compact and in Normal Auto on an
8 GB computer. In Normal Auto it also applies with up to 12 GiB detected RAM or
up to four hardware threads. The replay explicitly enables the option in both modes.
Disable with `-Dexilecraft.optimize.meshes=false`. The existing
`-Dexilecraft.eagerClientAssets=true` diagnostic also takes precedence.

## Punchy geometry

Punchy 3.2c also reads every geo file for its own bone lookup. The .7 scan of 731 archives
including nested dependencies found no rp_geo_map.json file and no other class calling the
direct getGeoModel method. With no mapping files, defer bundled resources until requested.
A direct lookup uses Punchy's own parser once, including negative results. A mapping file
anywhere restores the eager path. User overrides and unfamiliar suppliers stay eager. Reload
replaces the lookup table. Punchy Moves, mod selection and export compression are independent.

In fresh JVMs the initial scan opened 812 files before and zero after. Cumulative thread
allocation fell from 421.58 to 0.24 MiB. Retained heap fell from 4.77 to 0.08 MiB. The offline
manager holds the source index on both sides, so live resource retention can differ. A separate
full traversal matched 19,102 bones and tested overrides, mappings and failed parse caching.

## Repeat and disable

Run `tools/perf/check-geometry.sh "$GAME"` with Java 21, the cached NeoForge 21.1.267 ModDev
artifacts and the .7 managed .minecraft directory. Use the local agent-check wrapper where
installed. The tests use the pinned jars, a logger stand-in, simulated packs and direct hook
calls. The bone check transforms the actual GeckoLib class in isolation. Other hooks
run directly and third-party factory registration remains a live check. Counts
are pinned to the measured corpus. The animation control logs the four existing .7 parse errors listed in [memory budgets](memory-budget.md#nightly-8-mod-loading-and-effects). Recheck the consumers, version gates and limits on upgrades.

| JVM property, default true | Set false to disable |
|---|---|
| `exilecraft.optimize.geometry` | Mesh packing, vector sharing and deferred bone matrices |
| `exilecraft.optimize.animationKeys` | Constant key sharing, editable track storage and playback indexes |
| `exilecraft.optimize.punchyGeometry` | Deferral of unmapped Punchy geometry |

The diagnostic overrides `-Dexilecraft.eagerMeshes=true` and `-Dexilecraft.eagerPunchyGeometry=true`
take precedence. Neither changes the JSON streaming switch. Verify both profiles with the next
combined build, including F3+T twice, a custom pack, different weapons, Frontier bosses and
CelesTech machines. Compare matched joins, active gameplay near new models, post-GC heap,
paging and frame stalls on 8 GB Windows hardware before revising player requirements.

## Punchy profile snapshots

The .6b Compact object count included 196,144 Punchy tuning entries and 394,007 poses after
collection. That count alone cannot tell us how many were identical or which maps owned them.
The .7 recording has no comparable object count.

In 3.2c the initial and baseline snapshots persist for profile comparisons. Both .8 profiles
now share identical entries within each privately owned capture of at least 1,024 items.
The index accepts up to 4,096 templates per capture. Exact comparisons include both hands,
item and arm transforms, signed zeros, kinds and flags. Custom selectors, extended payloads
and nonfinite poses stay separate. Rendering continues to use Punchy's live objects. The
existing compressed export and read-only delta calculation can use the shared entries.
Direct mutable access restores independent objects in place, preserving iteration order.

Run `~/.local/bin/agent-check -- bash tools/perf/check-punchy-snapshots.sh "$GAME" 98072`
with Java 21 and the same cached dependencies as the geometry tests. The test transforms
the installed mod in isolation and checks five capture sites and five delta reads. It uses
real tuning, capture and delta methods with generated IDs and 29 repeating arm offsets.
Every 256th item has a tool override. Two maps of 98,072 entries reproduce the earlier
entry count by construction. Their 116 distinct templates are specific to this fixture.

| Post-GC heap added in MiB | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Captures and export | 81.17 | 18.27 | 81.18 | 18.28 |
| All item lookups and two profile comparisons | 81.14 | 18.24 | 81.15 | 18.25 |
| Direct mutable access to both snapshots | 81.14 | 81.14 | 81.15 | 81.15 |

Each fresh 512 MiB Serial GC JVM measures from a populated live registry, with full compaction
at each sample. Export compression stays enabled in both arms. Opening both maps took 26–27 ms
and spent the savings. All-unique inputs kept the original map. Capture plus export timings
varied with machine load, from 1.46 to 1.33 s in Normal and 2.36 to 3.43 s in Compact.
Check reload latency, profile changes, save, export, first-person animation and post-GC
process memory on both clients before crediting any gain toward the 6 GB process target.

Use `-Dexilecraft.optimize.punchySnapshots=false` to disable just this sharing.
The existing `punchy` option gates the whole tuning mixin, pinned to 3.2c. No changes
to Punchy Moves, resource pack selection or geometry loading are required.

## Furniture pages

**Furniture pages** (`exilecraft.optimize.furniturePages`) extends **Furniture geometry**
to Decocraft lists with 1,537–4,608 quads. In both profiles, these lists can use the
same layout as smaller models. The list splits into two or three balanced
sections. Each holds at most 1,536 faces. One unsupported face anywhere leaves
the entire original list intact. Disabling Furniture pages restores the previous
1,536-face limit. Disabling Furniture geometry bypasses both sizes.

Indexed reads open just the requested section. When all sections have been read,
the renderer gets one flat list without further locking. Iteration and edits
can also open the whole list. Joining preserves the original order and any
previously returned objects, including changes to their vertex arrays.
Unopened sections decode directly into the final list.

Auto enables Furniture pages in Normal and Compact. Set
`-Dexilecraft.optimize.furniturePages=false` to bypass it. The
[bounded comparison](#comparing-the-options) on the managed .7 catalog
used one bake per variant with a simulated atlas. With surface sharing, rotations
and the parts index off, the measured heap above the warmed baseline after GC was as follows.

| Stage | Normal off | Normal on | Compact off | Compact on |
| --- | ---: | ---: | ---: | ---: |
| Baked, MiB | 93.56 | 61.83 | 93.56 | 61.83 |
| After 881 seeded opens, MiB | 121.57 | 95.26 | 121.57 | 95.27 |
| Packed quads | 749,818 | 962,858 | 749,818 | 962,858 |

Paging covered 99 more variants, replacing 213,040 eager quads with about
4.93 MiB of compressed payload. The first 881 opens allocated 40.39 MiB on
the calling thread with pages and 34.02 MiB without them. Of those opens,
16 were large models. Restoring their full lists took up to 2.83 ms CPU in
Normal and 1.58 ms in Compact. For the remaining 83 large models, p95 was
0.40 ms and 0.39 ms respectively. With paging disabled those lists were
already open. Timing varied on a busy machine. Measure actual first draws
in furnished areas, including after reload and reconnect.

The 140 MiB [streaming comparison](#cold-vertex-layout) matched all 964,046
quads. The six bounded runs matched placement, metadata and ordered geometry.
The replay releases models after the quarter sample. Savings disappear as
lists open and overlap with the earlier large furniture trial. These figures
do not establish a process RAM reduction or FPS improvement.

## Large furniture models

**Shared furniture surfaces** and **Furniture rotations** now run on Auto in
Normal and Compact. They can be switched off independently. **Furniture parts**
still defaults off. The version gate requires Decocraft 3.0.11.

**Shared furniture surfaces** (`exilecraft.optimize.furnitureColumns`) requires
**Furniture geometry**. Finishes with identical positions and normals can reuse
one compressed surface. The weak pool compares every compressed byte. Within
a scratch buffer, the encoder can skip recompression after an exact comparison
of the uncompressed words. Buffers are checked out exclusively. The collector
can reclaim idle buffers. Each page keeps its own sprite, UVs and flags.

If all faces have rectangular UVs, two opposite corners carry every coordinate.
The encoder checks all four repeated words of every face by raw bits. A one-bit
difference keeps all eight UV words for that page. The rectangular layout feeds
69 bytes per face into compression instead of 85. The scratch limit stays the
same. First use restores independent editable vertices. Opening one finish
leaves the others compressed. Switching surface sharing off restores the
single-stream format. **Furniture pages** controls the size limit in both formats.

### Isolating surface and rotation costs

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-furniture.sh "$GAME" --surfaces`
with Java 21, cached ModDev artifacts and the managed .7 directory. Each row
used a fresh single-processor 240 MiB Serial GC JVM, a simulated atlas, all
3,527 variants and 881 seeded opens. The order reversed between profiles.
Furniture pages stayed on and Furniture parts stayed off. The Off/Off row
for each profile reflects the previous defaults at `bd47b47da1`.

| Profile | Surfaces | Rotations | After bake, MiB | After 881 opens, MiB | Bake allocation, MiB | First read CPU p95, ms |
|---|---|---|---:|---:|---:|---:|
| Normal | Off | Off | 61.83 | 95.26 | 1,047.33 | 0.306 |
| Normal | On | Off | 46.17 | 83.87 | 1,052.10 | 0.302 |
| Normal | Off | On | 61.83 | 95.26 | 673.36 | 0.374 |
| Normal | On | On | 46.17 | 83.87 | 661.59 | 0.264 |
| Compact | Off | Off | 61.83 | 95.26 | 1,040.83 | 0.151 |
| Compact | On | Off | 46.17 | 83.87 | 1,041.28 | 0.314 |
| Compact | Off | On | 61.83 | 95.26 | 668.72 | 0.154 |
| Compact | On | On | 46.17 | 83.87 | 662.21 | 0.209 |

The first two memory columns measure additional retained Java heap after GC.
Bake allocation sums temporary and retained bytes on the calling thread.
The two changes together saved 15.66 MiB cold and 11.39 MiB at quarter use.
Do not add the earlier page comparison to these figures. The benefit shrinks
as models open. Timing varied across runs. Compact's p95 rose by 0.058 ms
in this run. Check actual first draws and frame times after #3750 clearance.

All eight runs matched ordered geometry, metadata, all 16 vanilla rotations
and a changing custom transform. The separate `--quads` check compares each
layout directly against the original 964,046 faces. All 962,858 packed faces
qualified for rectangular storage in this fixture. Recheck with the real atlas,
custom resource packs, animation, seats, reloads and reconnects on both clients
before revising system requirements.

## Furniture rotations

**Furniture rotations** (`exilecraft.optimize.furnitureTransforms`) requires **Furniture
models**. Decocraft 3.0.11 checks each vertex rotation
against a new identity matrix. The hook uses one private identity for exact JOML Matrix4f
comparisons. Subclasses still receive a fresh argument. Each model bake can also reuse
one local matrix for an absent rotation or a fixed vanilla BlockModelRotation. Other model
states still supply a fresh transform per face. Recheck these assumptions on upgrades.

## Furniture parts

**Furniture parts** (`exilecraft.optimize.furnitureIndex`) requires **Furniture models**.
It defaults off and works independently of face packing. After the loader links a bundled
model, equal names and type strings share storage within that model. Outliner cubes reuse
the immutable UUID of their part. The loader copies the completed HashMap into a fastutil
open hash map. Both are unordered. Check seat and animation readers on upgrades.
Custom map types and resource-manager Reader loads keep their original index.

### Comparing the options

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-furniture.sh "$GAME" --bounded`
with Java 21 and the managed game directory. The 240 MiB test compares the earlier
size limit, Furniture pages alone and Furniture pages with surfaces, rotations
and the parts index enabled. Geometry and face optimization stay enabled. It measures after
collection before opening any furniture and again after 881 seeded opens. It then releases
the variants as it checks every remaining face. The regular 640 MiB check retains them all.
Both compare ordered attributes, model metadata, 16 block rotations and a state that
changes on every face. The atlas is simulated. Test startup, animated seats, placement,
first draws, reload and reconnect in both profiles before enabling Furniture parts by default.

Before Furniture pages, the bounded test measured these heap increases in MiB
over a warmed baseline with the .7 catalog. Both profiles had the same rounded values.

| Decocraft catalog | Default | All three options on |
|---|---:|---:|
| Quads packed out of 964,046 | 749,818 | 962,858 |
| Before first use | 93.56 | 40.75 |
| After 881 opens | 121.57 | 78.31 |

Bake thread allocation fell from 1,150–1,151 to 661–663 MiB. This is cumulative
allocation. CPU timing varied. In Standard, the 95th percentile CPU time for the first
read in the initial 881 opens rose from 0.155 to 0.191 ms. In Compact it fell from
0.427 to 0.117 ms. Large lists previously returned immediately and can now take
extra time to open. These are single samples and do not establish FPS or process RAM.

## Decocraft furniture

[Decocraft 3.0.11](../pack/mods/decocraft.pw.toml) cached 635 unique models in 13 batches
in the .7 client log. Two independent changes apply in both .8 profiles. The existing editor
image exclusion stays on for both sides of the replay.

* The stream loader now keeps each cube's six faces in a small array map in source order.
  Within one model, equal texture indices and four bit-identical UV coordinates can reuse
  a face. The pinned bakery and animated renderer only read those fields. Recheck that
  contract on upgrades. There is no global pool. The separate Reader and JSON entry points
  keep their maps, as do partial or unfamiliar layouts.
* The model still bakes eagerly. The private list of ordinary untinted single-sprite quads
  can keep its exact vertex words, direction and shading in LZ4 storage until accessed.
  The original sprite stays with the model. Counts, empty checks and side lookups do not
  expand the list. First element access restores the mutable list once and releases the
  compressed bytes. Reopening has no file I/O, atlas lookup or second bake. Custom quad
  classes, nonstandard lighting or layouts and lists below 24 stay unchanged.
  The upper limit was 1,536 in the original comparison below. See
  [Furniture pages](#furniture-pages) for the current limit.

Run `~/.local/bin/agent-check -- bash tools/perf/check-furniture.sh "$GAME"` under Java 21.
The harness weaves the installed classes. Each fresh 640 MiB Serial GC JVM uses all 635
registered models, one unrotated bake per catalog entry and a simulated atlas. Each row
measures retained heap above the same registry setup after full compaction, in MiB.
The rows are cumulative stages and must not be added together.

| Stage | Normal before | Normal after | Compact before | Compact after |
|---|---:|---:|---:|---:|
| Parsed models | 53.56 | 31.42 | 53.56 | 31.42 |
| After baking | 225.79 | 108.94 | 225.79 | 108.94 |
| After opening 881 variants in seeded order | 225.79 | 132.98 | 225.79 | 132.98 |
| After opening all 3,527 | 225.79 | 203.08 | 225.79 | 203.08 |

The 42,802 cubes started with 256,812 faces and finished with 50,141 distinct faces.
All four runs matched SHA-256 over the ordered texture indices, UV bits, directions,
shading, ambient occlusion, tints and vertex words. The test also checks sprite identity,
concurrent first access, edits, separate loads and fallbacks. Model and variant counts
are different. Baking all 3,527 catalog entries yields 964,046 quads in this stress test.
The .6b object count had 833,677 baked quads across **all** mods. Actual blockstate rotations,
atlas layout, caches, renderer extensions and early list access can all change the result.

The table uses the first full comparison. Of 964,046 quads, 749,818 qualified.
At the first quarter, p95 first access took 1.20 ms in Normal and 1.60 ms in Compact.
The slowest observations across all variants were 21.52 and 74.92 ms respectively.
Baking alone took 3.27 → 6.75 s in Normal and 7.55 → 4.74 s in Compact on a busy Mac.
The measurements do not establish a load-time improvement.

A second four-way run, adding CPU timers, matched the same geometry digest and saved
89–93 MiB after opening a quarter and 22.71 MiB at full use. First-quarter CPU p95
was 0.46 ms (Normal) and 0.21 ms (Compact). The slowest Normal access took 175 ms
elapsed with 0.083 ms on the calling thread. A Compact **baseline** access also took
150 ms elapsed with 0.018 ms on that thread. Scheduling, JVM pauses and other sources
of delay were not separated. Test first use on the actual client before treating this
as a smooth frame budget.

The launcher furniture option gates both hooks. To isolate either change, set
`-Dexilecraft.optimize.decocraftFaces=false` or `-Dexilecraft.optimize.decocraftQuads=false`.
The combined build needs the pinned compile-only Decocraft dependency. Before changing
requirements check animations, placement, hit boxes, lighting, first draws, shaders, pack
overrides, two reloads and rejoining. Record process bytes and frame stalls on both profiles.

### Cold vertex layout

This comparison starts from the **already compressed** .8 source at `4b9d2a615`.
The earlier heap table above predates this layout. The original 85-byte layout stores one normal
per quad and groups corresponding positions and UVs for LZ4. It only omits repeated
normals, opaque white color and zero packed light after verifying every vertex.
A single exception keeps the entire original list. The temporary buffer uses native
byte order and stays inside one JVM. Each face needs 85 bytes of scratch instead of 129.
See [surface sharing](#large-furniture-models) for the current Auto layout.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-furniture.sh "$GAME" --quads`
for the 140 MiB streaming check. It weaves the installed 3.0.11 classes and compares
paired bakes, switching only the quad hook. All 964,046 faces across 3,527 variants
matched in order, including sprite identity, raw vertex words, tint, direction, shade
and ambient occlusion. The fixture also tests concurrent first reads, mutable output,
separate loads, nonstandard words and both size boundaries.

In two fresh single-processor Java 21 Serial GC replays, the old and new helpers
packed the same original lists directly. The order alternated by variant and flipped
between runs. Each run warmed both helpers on the first 70 entries. The atlas was
simulated, with one unrotated bake per catalog entry. The timers cover calling-thread
CPU through the first element read of each unopened list, excluding comparison work.

| All 3,293 eligible lists, 749,818 quads | Previous | New |
|---|---:|---:|
| Sum of compressed payloads, bytes | 36,325,643 | 19,936,883 |
| Total pack CPU, ms | 547 / 490 | 305 / 263 |
| Total first-open CPU, ms | 216 / 189 | 121 / 108 |
| First-open p95, µs | 202 / 170 | 109 / 98 |
| First-open p99, µs | 368 / 287 | 211 / 175 |
| Cumulative thread allocation on open, bytes | 232,072,016 | 199,080,480 |

No eligible list grew in this fixture. A simpler transpose of all 32 words used
20,933,519 bytes but increased first-open CPU in both runs, so we discarded it.
The 15.63 MiB payload difference assumes every eligible list is resident and unopened.
It vanishes as lists open. Allocation totals count transient work and cannot be
added to retained memory. Neither replay measures process footprint or FPS. Repeat
the client checks above with the renderer mixins active after #3750 clearance.

### Furniture buffer allocation

With **Furniture geometry** enabled, both profiles now reuse one pair of bake
buffers and one read buffer. Only one caller can borrow each at a time. Concurrent
calls can allocate independently. Idle buffers have weak references and grow only
to fit the largest page seen since collection. A full page needs 130,560 raw bytes.
The stored page owns its compressed bytes. Changing the layout cannot reuse a stale
geometry match.

Two pairs of Java 21 `--quads` runs compared the previous 85-byte layout with the
same layout using scratch buffers. The second pair reversed the order and included
concurrent bakes and layout changes in setup. Each pair used a fresh 140 MiB JVM per
side. These are cumulative allocations on the calling thread in MiB.

| Stage | Previous | Reused buffers |
|---|---:|---:|
| Construct all 3,527 models from catalog entries | 1,118.75 / 1,116.98 | 1,008.07 / 1,013.84 |
| First read of all 3,293 packed lists | 189.86 / 189.86 | 135.36 / 135.77 |

The compressed pages totaled 19,936,883 bytes with the same SHA-256 in all four runs.
The `--bounded` comparisons also matched every restored vertex, rotation and metadata
digest across Compact and Normal with the three trials on and off. At the time, retained
heap with the default settings after baking stayed at 93.56 MiB above baseline. The 157–165 MiB reduction in
allocation across both stages measures less temporary work. It gives no estimate
of process RAM or FPS.

### Punchy snapshot names

The experimental **Punchy snapshot names** switch (`exilecraft.optimize.poseKeys`) requires
Punchy pose snapshots. Auto leaves it off in both profiles. In Punchy 3.2c, two privately
held comparison snapshots with the same names in the same order can share a lookup table.
They keep their own poses. Export reuses JSON for repeated poses within a single copy,
up to 512 Ki characters. The encoder releases that temporary cache before returning.
Opening a snapshot for editing restores its own mutable map.

The index accepts plain HashMaps of 1,024 to 262,144 rows with repeated poses. It verifies
that rebuilding the editor map preserves iteration order. Out-of-order buckets, more than
eight names in one bucket, null keys, non-ASCII names, names longer than 1,024 characters
or a total over 16 MiB keep the existing map.

The snapshot test above accepts an optional third argument with one unique item ID per
line. It checks ordered lookup, independent edits, comparisons, exact compressed bytes,
collision handling and fallback. A Java 21 replay used 32,979 names from installed item
models, including 11,464 from Every Compat, with synthetic pose assignments. To check
overlap with Java string sharing, this comparison used a 256 MiB G1 heap, deduplication
from age one, a retained input list and repeated collections. The regular test uses
Serial GC. The reference includes the existing pose sharing in both profiles.

| MiB in the fixture | Reference | Compact indexed | Standard indexed |
|---|---:|---:|---:|
| Total allocated on the capture thread for two snapshots and export | 193.05 | 72.93 | 72.93 |
| Retained after lookups and two comparisons | 5.13 | 2.64 | 2.69 |
| Retained after opening both snapshots for editing | 26.23 | 26.18 | 26.23 |

Each retained figure is the post-GC increase over a populated fixture. Opening both
snapshots took 8 to 10 ms of additional thread CPU time in these single samples. Check
reload and editor latency, process footprint and frame times in matched game sessions
before changing defaults.
