# Block states, multipart models and class loading

[Memory #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Release checks](play-measurements.md) · [Class and texture diagnostics](compact-residency.md)

**Published .8 and .9** · Leave full traits and lighting disabled. See the
[air field compatibility check](#block-state-layout-choices).

These nineteen independent client trials are off by default. Compact accepts the individual
flags below. Standard additionally needs `-Dexilecraft.experiment.shared=true`
([shared trials](content-consolidation.md)). They use Exile Core
and the stock pack pins. No launcher setting, registry entry, asset, mod or heap limit
changes. Omit the property and relaunch to disable each trial.

| JVM argument for one isolated comparison | Scope | Main risk |
|---|---|---|
| `-Dexilecraft.experiment.stateTraits=true`, `reactions` or `lighting` | NeoForge 21.1.267, [layout choices](#block-state-layout-choices) | Additional read, private field compatibility |
| `-Dexilecraft.experiment.stateSlots=true` | NeoForge, ModernFix, FramedBlocks and More Culling, share empty cache fields | Extra read and write cost, active row count, threaded reload |
| `-Dexilecraft.experiment.stateCodecs=true` | NeoForge 21.1.267, defer standard block state serializers | First use, custom saves and retention after use |
| `-Dexilecraft.experiment.stateViews=true` | FerriteCore 7.0.3, defer full property maps | Private field access, concurrent first use and warmed lookup cost |
| `-Dexilecraft.experiment.multipartIndex=true` | FerriteCore 7.0.3 and ModernFix 5.28.0, release unused multipart parents and children | Extra baking after collection, contention |
| `-Dexilecraft.experiment.smallSelectors=true` | NeoForge 21.1.267, start multipart selector maps at capacity for four entries | Extra resizing on complex models |
| `-Dexilecraft.experiment.menuScreens=true` | NeoForge 21.1.267, defer 298 screens from 23 mods | First menu latency |
| `-Dexilecraft.experiment.deferredScreens=true` | Oritech 1.2.14, link typed factories on first use | First menu latency and extra wrappers after all menus open |
| `-Dexilecraft.experiment.registrySuppliers=true` | NeoForge 21.1.267, shared typed registration factory classes | Registry compatibility, first invocation |
| `-Dexilecraft.experiment.entitySuppliers=true` | NeoForge 21.1.267, [defer selected nonliving entities](#deferred-nonliving-entity-factories) | First spawn or projectile latency |
| `-Dexilecraft.experiment.sceneSuppliers=true` | Ponder 1.0.87, [defer selected guide classes](#deferred-ponder-scenes) in 17 mods | First guide and reload latency |
| `-Dexilecraft.experiment.pieceSuppliers=true` | NeoForge 21.1.267, [defer structure piece loaders](#deferred-structure-piece-loaders) in three mods | First local structure load |
| `-Dexilecraft.experiment.blockSuppliers=true` | NeoForge 21.1.267, defer block entity classes across 18 mods | First chunk latency |
| `-Dexilecraft.experiment.elementFaces=true` | [Reuse Handcrafted faces before baking](#reusing-model-faces-before-baking) | Cache misses, mutable faces and first draw |
| `-Dexilecraft.experiment.faceBytes=true` | [Pack private face caches](#baked-face-layout) in Sodium and More Culling | Shader compatibility, bake and render timing |
| `-Dexilecraft.experiment.quadFaces=true` | FerriteCore 7.0.3, share identical baked faces | Extra bake CPU, object identity and cache mutations |
| `-Dexilecraft.experiment.faceOrder=true` | NeoForge 21.1.267, [skip redundant face sorting](#avoiding-redundant-face-sorting) | Corner order and UV compatibility |
| `-Dexilecraft.experiment.bakeKeys=true` | ModernFix 5.28.0, insertion-ordered model keys during reload | Index growth and event compatibility |
| `-Dexilecraft.experiment.bakeVariants=true` | ModernFix 5.28.0, reuse repeated model variant strings | Grid order, cost for unique grids |

The older .8 scans reporting 222 embedded archives used the conventional
JarJar directory. The [expanded survey](mod-costs.md#published-8-coverage)
also follows declarations in nested libraries. Use its counts when reviewing
the scope of compatibility checks below.

## Where deferral can help

The sealed .7 Compact multiplayer control on Dec 27 used a 4 GiB heap on
the 128 GiB Mac. The target is 6,000,000,000 bytes for the entire process.
These are medians from the title interval and the first 50 seconds of the
first visit, before death. Focus changes and menus limit frame comparisons.

| Phase | Physical samples | Footprint GB | Gap MiB | JVM samples | Heap used MiB | Metaspace used MiB |
|---|---:|---:|---:|---:|---:|---:|
| Title | 34 | 8.511 | 2,395 | 3 | 3,759 | 976 |
| First visit | 50 | 9.455 | 3,295 | 4 | 3,694 | 1,053 |

Source is the operator's `compact7` control for `5724fe596b2b`. Verify
`proc.csv`, `heap.log` and `intervals.json` against `SHA256SUMS`. Take
`physical_MiB` and the JVM's heap and Metaspace used KiB separately over
the half-open windows. Metaspace already includes class space. Heap usage
includes garbage. These counters overlap the OS total and cannot be added
or subtracted to estimate native memory.

Title Metaspace use was 93% of the first visit's median.
Prioritize startup classes that stay unused through travel and rejoin.
For factories, measure after the first real chunk or menu as well as at
registration. The [block factory replay](#deferred-block-entity-factories)
lost most of its initial advantage after every link. Class metadata alone
is smaller than the gap. Even the [89 MiB state layout estimate](#block-state-layout-choices)
and [17 MiB face replay](#sharing-baked-faces) each cover under 3% of it.
Keep full-process measurement, graphics and native allocations on the same
[play route](play-measurements.md). The [older OS breakdown](compact-memory.md)
comes from another build and cannot explain a .7 or .8 delta.

The offline survey found 835 constructor references implementing EntityType.EntityFactory
in 20 archives, including 311 at Goety's ModEntityType and 102 at Tide's
TideFish. For comparison, 1,644 EntityRendererProvider and 613
BlockEntityRendererProvider references include factories that a reload may
invoke immediately. One class may appear at several sites. The scan of 667
archives including nested dependencies grouped LambdaMetafactory sites by
method and factory interface, retained groups of five or more and counted
constructor handles. The .7 recording used aggregate class counts and sampled
allocations. Neither establishes when each constructor class loaded.
Before widening [the factory patch](#deferred-block-entity-factories), check
the concrete targets in the [diagnostic class log](compact-residency.md)
through title, reload, play and rejoin. Test attribute registration for
early links and check first-spawn frame time.

### Nightly .9 Startup and Model Memory

**Test `bakeKeys` and `bakeVariants` together first on Compact.** They
target temporary allocation in a phase that filled the 4 GiB heap. Use
the same release without the flags as control. This result does not
establish that either option prevents a full collection. Keep the
[matched play route](play-measurements.md) separate from attribution runs.

The published client manifest starts with `bc98cbc57710`. All 32 #3709
runtime commits are ancestors of the .9 tag `d5a2a9661f`. Of the 435 mod
paths, 419 matched published .8 byte for byte. Of 16 changed archives,
14 had changed file contents. Across them 2,209 class entries, 46 block
state descriptions and 237 model files were added, changed or removed.
No nested JAR payload changed. The full recursive scan counted 384 nested
occurrences, including dependencies in other dependencies, for 761 distinct
archive digests including roots. These are package counts. Loader selection
matters. For example, both startup logs selected Accessories beta.54 and
left the copy of beta.48 inside Aether out of the state replay.

#### Recorded Startup

The release owner's two offline starts both reported 4,801 permanent
top-level models, 4,802 after initial baking, and 2,755 FramedBlocks
metadata caches for 74,180 states. The interval below begins at ModernFix's
initial bake completion and ends at the creation log for the blocks atlas.
Count G1 pauses by their end timestamp inside that interval.

| Profile | Heap Limit | Interval | Pauses | Total Pause Time |
|---|---:|---:|---:|---:|
| Compact | 4 GiB | 14.736 s | 12 | 789.35 ms |
| Standard | 8 GiB | 15.060 s | 5 | 166.00 ms |

Compact recorded five evacuation failures across startup. Two ended 580
and 1,387 ms after initial baking. GC 125 then compacted 4,096 MiB to
2,440 MiB in **598.446 ms**. Standard recorded no evacuation failure or
full collection. The profiles used different worker settings, heaps and
atlas sizes. A single startup per profile cannot establish causality,
steady memory or FPS. In particular, reducing the heap cap without
first reducing peak demand risks longer pauses.

#### Published Code Replays

Use the .9 Core and Compat bytecode with dependencies checked against
the .9 manifest. The offline Mixin service uses the logged selection,
grouping state hooks by package. It does not reproduce the whole game
loader or unrelated mod initialization.

* **State layout.** Both logs had the same 34 state hooks, adding Iris
  and Footing to the .8 Light selection. The three-class layout measured
  128 bytes per state, 88 with traits, 120 with slots or 80 with both.
  Charge 48 bytes per distinct traits record and 24 per populated slot
  row separately. The replay checked constructor writes, callbacks,
  lighting branches and cache races. These are object sizes. The number
  of live rows and the cost of extra reads still need measurement.
* **Ponder.** In each profile the 395 callbacks linked 12 of 129 scene
  classes with deferral. All 129 resolved later. The Metaspace difference
  fell from 2.53 MiB at registration to 0.48 MiB after resolution.
  The slowest first resolution took 1.18 and 1.62 ms of thread CPU in
  opposite orders. Actual first scene rendering remains untested.
* **Handcrafted.** The paired replay matched vertices, sprite identity,
  tint, direction, shade and ambient occlusion for 471,450 faces in
  11,903 models using stand-in textures. Face order alone saved 31.96 MiB
  of allocation per fresh bake, faster in four of eight fresh and seven
  of eight repeat comparisons. Whole-face sharing lost all eight repeat
  comparisons, separately and together with face order. Keep it off.

#### Model Key Allocation

The recursive file scan yielded 14,439 complete grids with 319,198 keys.
Add 573,706 keys from the **older Light generated cache** as a stress
input. File order, duplicate handling and generation follow the
[combined replay](#combined-model-key-replay). The input does not claim
to reproduce the .9 registry. The 892,904 keys had 28,720 distinct variant
strings. Run Java 21 G1 with one active processor, C1 and a 448 MiB maximum.
Each row averages two fresh processes in opposite orders. The repeat keeps
FerriteCore's string pool. The heap column measures the first set live
after collection, relative to the warmed harness.

| Builder and Index | First Allocation MiB | Repeat Allocation MiB | First Heap MiB | First CPU ms | Repeat CPU ms |
|---|---:|---:|---:|---:|---:|
| Original | 148.49 | 146.36 | 49.99 | 795 | 796 |
| Both published options | 40.05 | 37.92 | 32.19 | 409 | 385 |
| Both plus direct row generation | 38.89 | 36.76 | 32.17 | 428 | 413 |

The private patch advances property indices directly on cache misses,
including the first encounter. A second patch reuses the unchanged
prefix of each row. It saved 1.15 MiB over the published pair, with first
CPU 395 versus 432 ms and repeat 401 versus 393 ms in its own comparison.
Neither change materially improved the live set. Keep both private.
Order, distinct keys, pooled string identity and membership matched
for the catalog and 624,859 additional keys across 400 varied grids.
Controls included duplicates, collisions, reordered options, cache
limits and 131,072 keys from unique grids.

The 108.44 MiB per-pass allocation difference includes temporary work.
Do not add it to the 17.80 MiB live difference or subtract either from
Mac physical memory. Check peak, idle, rejoin, reload, model replacement,
first use and frame-time tails before changing a profile. Private evidence
for #3709 is under `work/night9/evidence.zip`, including the archive
inventory, timing windows, source pins, two patches and failed probes.

### What the .8 Light pilot adds

One closed Compact Light recording on the busy Mac used the pre-release ABCD
manifest `99e7c49eea6e`, Java 21, a 4 GiB heap, 6 chunks, 3456 × 2168 and
a 60 FPS cap. The client shares 426 of 435 archive hashes with published
`69531844ea99`. Neither visit had a continuous 60-second focused HUD window.
Do not compare these numbers with the .7 route as a patch effect or use them
to certify FPS. This build predates the published package.

| Remote visit | Focused stretches | OS readings | Median physical GB | Peak in stretches GB |
|---|---:|---:|---:|---:|
| First | 4 | 30 | 9.806 | 9.819 |
| Rejoin | 5 | 85 | 10.041 | 10.332 |
| Pooled | 9 | 115 | 9.936 | 10.332 |

The pooled median exceeded six billion bytes by **3,935,872,256 bytes**.
Session high water was **10,691,289,440 bytes**. Even charging the full
4,294,967,296-byte heap leaves at least 5,640,904,960 bytes outside that heap
at the median. This lower bound cannot identify graphics memory or imply any
particular amount can be freed. At this heap commitment, a 6 GB budget leaves
1,705,032,704 bytes outside the heap if all of it is physically charged.

The closed operator evidence is ABCD/attempt-01. Verify the digests of
play.jfr (`83f0980ab839`), foreground.tsv and os.csv (`c5b4a50c7108`) from
focused-segments.json. Pool unique physicalBytes readings with unixNs inside
its half-open intervals. High water is the maximum peakBytes across the whole
file. The pilot debug log (`033b25578161`) reports 2,755 FramedBlocks caches
for 74,180 states and 4,784 permanent top-level baked models after ModernFix
initial baking. Neither counts the active state-held model references later in
play. The pilot lacks [cache sweeps](#measuring-state-cache-occupancy).

### Separating the window resize from class and heap growth

All 115 focused readings above came **after** the only recorded pixel-size
change. Within the same half-open intervals, the client reported these
independent medians. The counters have different sample times and overlap
the physical footprint.

| Counter | Samples | Median |
|---|---:|---:|
| Heap committed | 123 | 4,294,967,296 B |
| Heap used at periodic checks | 123 | 3,535,678,848 B |
| Heap just after collection | 10 | 3,013,551,732 B |
| Metaspace used, including class space | 10 | 1,043,222,116 B |
| Loaded classes, net | 63 | 254,551 |
| Direct buffer memory | 63 | 47,126,747 B |

Across the 22,415 frames, 914 state readings and 182 collections, there
was no full GC. Post-collection heap includes objects that may be collected
later. It cannot identify retained block states, quads or models. For that,
sample the state and model counters on the same route with the same window
size before and after the first guide, chunk load, resource reload and rejoin.

At 950.621 to 950.763 seconds after launch, frames 11,452 and 11,453 in a
remote menu changed from 1708 × 960 to 3456 × 2168. The enclosing pair of OS
readings at 949.934 and 950.934 seconds rose from 8,493,523,056 to
9,648,038,000 bytes. That **1,154,514,944-byte** rise was the largest
positive step in 1,128 readings. No collection fell inside the step.
The two state checks around the frame transition still showed 4 GiB
committed. Used heap grew 58,720,256 bytes between them. The surrounding
class samples were 230 classes apart. These clocks are asynchronous and the
OS step alone cannot attribute bytes to a framebuffer. A later 1,246,003,848-byte
drop in the menu coincided with heap commitment falling to 3,072,327,680
bytes at unchanged resolution. Keep both signals in a repeated resize test.
Use identical gameplay resolution across optimization arms.

A separate constant-pool survey across all 435 published .8 client archives
found 168 relevant constructor, resize or framebuffer method references in
95 classes across 43 archives. One reference can execute repeatedly or never.
The scan cannot see every graphics allocation. The private #3709 candidate
for Vampirism 1.10.13 uses the [existing scratch image](cave-effects.md)
for its bundled blood vision chain. Its JSON writes swap before the handler
reads it. Custom chain resources retain the original path. With an existing
same-size pooled image, a separate RGBA8 color image holds 29,970,432 bytes
at 3456 × 2168. This describes pixel storage only. Credit zero process
savings until matched measurements. The offline transformation and gate
checks leave Werewolves unchanged. Verify pack source identity, stencil,
shader packs, overlapping effects, reload, first draw and frame tails before
considering integration. This candidate is outside the .9 cut.

### Standalone Textures and Atlas Headroom

See the [generated sprite replay](#generated-sprites-and-atlas-rows) for the revised Compact estimate. The table below omits the dynamic cache.

**Keep the combined trial private.** On the .9 files, test the three
filters together and repeat with [row trimming](atlas-rows.md). In
Compact the smaller padded atlas has less than 2 MiB of spare space
for extra 16 × 16 tiles. Row trimming still saves most of the graphics
storage when those tiles force a larger allocation.

These are alternative modeled RGBA8 allocations in MiB. Each includes
the base and every mip. The last two columns add 2,048 synthetic tiles
to the trial. The separate native row counts pixels that the loader
no longer decodes for the atlas. It includes the earlier CelesTech trial.

| Profile | Stock | 99 copies skipped | Also trim rows | Extra tiles | Extra tiles and trim |
|---|---:|---:|---:|---:|---:|
| Compact, mip 2 | 336 | 168 | 168 | 336 | 178.50 |
| Compact, mip 4 | 341 | 170.50 | 170.50 | 341 | 181.16 |
| Standard, mip 4 | 1,364 | 682 | 575.44 | 682 | 575.44 |
| Native base avoided, Compact | 0 | 91.25 | 91.25 | 91.25 | 91.25 |
| Native base avoided, Standard | 0 | 167.35 | 167.35 | 167.35 | 167.35 |

#### Which Copies Can Be Skipped?

* **34 CelesTech glow masks.** Keep the [standalone textures and ordinary
  machine sprites](#celestech-machine-glow-masks).
* **38 Superb Warfare sheets.** The GUI and particle paths use an icon.
  The base model declares layer0 but ends at builtin/entity. NeoForge
  21.1.267's UnbakedGeometryHelper reads particle there. The separate
  renderer has a PNG binding. The filter checks 0.8.9.2 and the source
  and combined digest of 192 files, including two more models that
  share the Glock 17 base. Missing or changed inputs disable this group.
* **27 overlays and effects.** Re-Avaritia adds every namespace's misc
  directory. The selected files have separate PNG readers. Keep the
  powder-snow overlay because Punchy supplies a replacement. Keep the
  Keres sheets because the direct references were inconclusive.

Keep Sodium's coverage test. Of 72 equipment and machine sheets, 64
stopped early because less than 70% of the solid area survived. On the
AK-47 sheet only 4,816 of 512² samples passed the solid threshold after
one step, versus 51,009 of 1,024² before it. That retains 38% of the
area. The two groups explain 81.27 of the 85.47 MiB difference between
filters. This difference overlaps the native savings above.

#### Evidence and Limits

The offline replay used Java 21, NeoForge's sprite suppliers, Sodium
0.8.13 and ModernFix 5.28.0's actual packer. The 819-archive scan and
resource checks cannot see every dynamic use. The replay exercised the
missing sprite, standalone decoding, explicit constructors, overrides,
icon pixels, model changes and pack order with simulated loader metadata.
The three finders passed 25,216,596 lookups across both input sets,
row modes and overflow controls. The modeled Sodium V endpoints stayed
inside their sprites after the active bias correction.

The table starts from 92,218 directory sprites, adds the missing tile
and 1,376 estimated inputs (1,046 additional directory images, 54
single sources and 276 palette variants). It uses source frame sizes
for these additions. Fourteen unresolved names, custom generators,
overrides, shader behavior, reload minima and the real upload remain
open. Both unmodified padded sizes match the .9 startup logs. Compact
held at 8,192 × 4,096 with another 1 MiB of tiles. At 2 MiB it needed
8,192 square. Standard held at 16,384 × 8,192 with another 92 MiB and
returned to 16,384 square at 96 MiB.

The Dec 28 performance workspace holds work/alpha9/evidence.zip and
standalone.patch. This patch replaces the private masks.patch. Its
independent switches under exilecraft.experiment are machineMasks,
equipmentSheets and overlayCopies. Standard also requires shared.
Full atlas mode or an unknown pack list bypasses the filter. A pack
ID alone cannot detect changed content. All switches stay off by default.

For #3750 check generated models, HUD overlays, particles, item icons,
first and third person rendering, lights and shaders through reload
and rejoin. Compare process footprint, first draw and frame times on
matched routes. No process or FPS improvement has been measured here.

### Generated Sprites and Atlas Rows

**Use this estimate for Compact in place of the earlier 168 MiB estimate.**
With the generated sprites included, the 99 exclusions alone no longer
shrink the padded Compact atlas. Test them with row trimming in Compact.
In Standard the exclusions still halve the padded allocation. Trimming
adds only 21.31 MiB of savings there and changes texture coordinates.

| Modeled RGBA8 MiB | Original | Trim only | Skip 99 only | Skip 99 and trim |
|---|---:|---:|---:|---:|
| Compact, mip 2 | 336 | 325.50 | 336 | 199.50 |
| Compact, mip 4 | 341 | 330.34 | 341 | 202.47 |
| Standard, mip 4 | 1,364 | 895.13 | 682 | 660.69 |

The .9 Lens control cache added 12,679 frame IDs to the previous table.
The installed .8 cache had the same additional IDs and header layouts,
with different file hashes. In each cache the scan checked 125,274
generated model files and 11,882 block-state files for the 99 excluded
names. It found no direct JSON values referencing them. Runtime references
remain possible. The replay uses the .9 cache pixels and the .9 release
pack lists. It also includes 21 new sprites and 445 replacements from
built-in packs. NeoForge resolved all 82 animation size sentinels.
Compact's existing override budget changed 1,819 frame sizes compared
with Standard. The modeled new frames occupied 18.75 and 63.37 MiB
respectively before mipmaps.

Neither cache capture itself would enable the private 99-image filter.
Lens changed pack order, added its own mod and omitted Fluid & Foolish.
The installed .8 log included Exilecraft Icons. Keep the two original
.9 pack order checks. Treat the combined table as a projection for those
lists. Check actual loaded packs before comparing runs.

ModernFix placed 106,295 tiles including the missing sprite, or 106,196
after exclusions. With both options on, Compact used 8,192 × 4,864 and
Standard used 16,384 × 7,936. All 11,474,514 queries across the Fabric,
AE2 and GuideME finders matched. Sodium's corrected default terrain
calculation kept all 2,549,892 tested vertical endpoints inside. These
checks cover complete sprite edges at eight subtexel bits. Check fractional
UVs, alternate shaders, moving edges and foliage in game. A reload can
keep a larger allocation because SpriteLoader uses the previous dimensions
as minimums. Start comparisons in fresh processes.

#### Releasing Generated Mip Images

The separate `work/generated9/generated.patch` uses the existing
[static sprite lifetime](static-sprite-memory.md#change-in-8) for
Every Compat block and item images from `moonlight:merged_pack`.
It preserves the override budget, base image and GPU mip levels. Only
a successful synchronous upload can release the secondary CPU images.
The private opt-in is `exilecraft.experiment.generatedMips`. Standard
also needs `exilecraft.experiment.shared`. No .10 defaults changed.

| Mode | Eligible static sprites | Secondary pixels released |
|---|---:|---:|
| Compact, mip 2 | 11,859 | 5.43 MiB |
| Compact, mip 4 | 11,859 | 5.77 MiB |
| Standard, mip 4 | 11,859 | 20.59 MiB |

Java 21 used the .9 sprite loader and Sodium mip hooks with the recorded
pack ID supplied by the test. Stock, disabled and enabled runs matched
on frame dimensions and the digest of all decoded mip pixels. The replay
simulated upload completion, checked that released buffers were closed,
compared every regenerated level pixel by pixel and kept the rebuilt
chain on subsequent use. It also checked 64 switch combinations, queued
uploads, animations, user packs and custom constructors. The source ID,
real upload, lazy model readers, repeat uploads, frame times, physical
memory and Windows remain open under #3709 and #3750. Keep native image
bytes separate from graphics estimates and process measurements.

### CelesTech Machine Glow Masks

**Keep the 34 mask exclusions private.** On .9 the ordinary CelesTech
machine sheets can be read from the block atlas by `ArmazonEnChunk`. Leave
them there. The glow path takes a separate PNG through `LucesDatos.mascara`
to `TiposRender.aditivo` and the entity vertex buffer. Both the machine
renderer and the Create kinetic transducer use this path. No PNG, model,
material or glow pass is removed by the trial.

A scan of 435 client archives plus 384 embedded archives included 193,578
class entries, 158,459 model paths and 109 atlas paths. No direct reference
to the 34 mask sprite IDs was found. Dynamic paths, runtime-generated
models and replacements can evade a file scan. The private filter checks
CelesTech 0.601.2, an explicit list of keys, the source pack and the
ordered pack IDs logged for each .9 profile. Pack IDs cannot detect
content changes under the same name. The filter leaves explicit sprite
constructors and texture overrides with the original loader. Auto, full
atlas mode, an unknown pack list or version, or Standard without shared
trial permission bypasses it.

The Java 21 replay used the .9 client, NeoForge 21.1.267 and Sodium 0.8.13
mip generation. The fixture resolved all 34 standalone paths through the
installed mask method, decoded their PNGs and compared ordinary machine
and override pixels to stock in both profiles. It used real sprite
suppliers and the missing-texture entry. An earlier isolated single null
supplier failed because `Util.sequence` uses `List.of` for one result.
Minecraft prepends the missing texture to the block batch. Keep this
filter scoped to that batch.

| Modeled storage, MiB | Compact, mip 2 | Compact, mip 4 | Standard, mip 4 |
|---|---:|---:|---:|
| Duplicate native base pixels avoided | 41.82 | 41.82 | 103.72 |
| Whole padded atlas RGBA8, stock → trial | 336 → 336 | 341 → 341 | 1,364 → 682 |
| With [row trimming](atlas-rows.md), stock → trial | 294 → 231 | 298.38 → 234.44 | 809.88 → 639.38 |

The control used 92,218 directory sprites and the trial 92,184. The two
atlas rows are alternatives. Each includes the base and all GPU mip
levels. Ignore unused space unless the allocation changes. Across the
four layouts and three profile settings, all 9,957,708 Fabric, AE2 and
GuideME queries found the original sprite. The Sodium encoder and modeled
default shader kept every checked integer endpoint inside the sprite.
No GL allocation, gameplay FPS or process delta was measured.

ModernFix 5.28.0's own packer with the missing tile reproduced these
padded sizes. Standard still fit 16,384 × 8,192 with 32 MiB of additional
16 × 16 sprites. At 36 MiB it needed 16,384 × 16,384 again. The potential
682 MiB difference depends on actual generated sprites, nested sources,
load order and reload minima. Start with a fresh atlas. An unchanged size
earns no credit for graphics storage.

**Include Sodium in Compact comparisons.** Without its image hooks, 1,110
Compact sprite sizes changed on the same files. In that control the atlas
appeared to shrink to 8,192 × 4,096 after excluding the glow copies. Both
.9 startup logs include Sodium's mip generator. With the hooks active,
Compact had 85.47 MiB more unaligned base pixels before exclusions, mostly
Superb Warfare and CelesTech, and both padded layouts stayed 8,192 square.
The [earlier row estimates](atlas-rows.md) use other input sets and do
not establish this saving. Preserve coverage checks and compare actual
pixel filters before changing any mip selection.

#### Why Keep the Base Images for Other Sprites?

A separate lossless palette replay matched 132,223,212 bytes of eligible
Compact pixels and 323,969,836 bytes in Standard including transparent RGB.
Replacing the native pixels with just the measured Java arrays and records
would reduce that isolated payload by 93.50 and 238.32 MiB respectively.
Those estimates exclude the cost of integration. They overlap the glow
mask trial. They also move 32.60 or 70.64 MiB onto the Java heap.

Do not free level zero through a getter patch. JEI and Particular read
`byMipLevel` directly. GuideME and other mods access `originalImage`.
Those readers could reach released native memory. The separate palette
test kept its originals and restored into new images only for comparison.

The private `work/ink9/evidence.zip` in the Dec 28 mod performance
workspace contains the code, input checks, results and `REPLAY`.
The opt-in `masks.patch` requires `exilecraft.experiment.machineMasks`
and the usual shared gate for Standard. It stays outside .10. After
#3750 clearance, verify the mask filter actually runs, record dimensions
including generated sprites and inspect lit machines, transducers,
chunk geometry, overrides and shader packs. Check first draw, reload,
rejoin, frame tails and physical footprint on matched routes.

### Pixel Access After Model Upload

**Keep the original images in the game.** A private storage replay in
`work/pixel9/evidence.zip` tested whether palette encoding could preserve
model reads through the original NativeImage object. The first version
answered single pixel reads from the palette. A bulk read, edit or request
for an address restored a full allocation once. The second version packed
only images up to 1,024 pixels and restored them on the first valid pixel
read too. Both require exclusive ownership when releasing the original
buffer. A previously borrowed pointer could remain in use.

The .9 Lens control logged nine mixins targeting NativeImage. Seven
interfaces expose its native address through five distinct method names.
The scanner checked 193,578 class entries in 819 archives plus the two
NeoForge developer files. Particular's leaf color utility reads the mip
array directly and can request a native address. Both prototypes returned
the same nonzero address across repeated calls through each of the seven
interfaces in isolated tests. The original image and mip array entry kept
their identity. Copies, resize destinations, edits, invalid coordinates,
release before and after restoration, and repeated closes were exercised.

Three external field reads can bypass these interfaces. Moonlight
3.8.5 reads the pointer in SpriteUtils.readImageWithStb and checks it
in TextureImage.isAllocated. Iris has a direct read in its better mipmaps
mixin, absent from this log. Skin Layers also checks the field in a
mixin. A packed image has a zero address in the underlying field. A reader
bypassing restoration could see a closed image. Static references do not
prove those callers reach these sprites. The fixture omits the Skin Layers
check, Veil redirect and full transformation chain. Verify lifetime and
access before any client trial.

The file replay used the same .9 inputs as the earlier palette test,
including Sodium's mip generator and RGB fill. It checked 81,236 static
candidates in Compact and 81,211 in Standard after simulating synchronous
upload. Each packed image had every RGBA pixel and transparency result
checked, with a second upload preparation sampled by enumeration order.
Both fixtures bypass animations, custom constructors and resource pack
replacements at the loader boundary. No GPU texture changed.

The table compares modeled native pixel bytes released minus the extra
live heap for the stored image data. Java 21 measured 48 bytes for a
NativeImage with and without the extra field. Restoring an image costs
another 48-byte owner object. The first variant also keeps a 24-byte
holder. Positive numbers mean fewer live bytes. Every tenth and largest
1% are separate hypothetical access patterns. These estimates overlap
the earlier palette and glow mask estimates. None measures the Mac
process or the amount of data rendered in a scene.

| Mode | Storage | Packed | Unopened MiB | Every Tenth Restored MiB | Largest 1% Restored MiB | All Restored MiB |
|---|---|---:|---:|---:|---:|---:|
| Compact | Palette reads | 80,449 | 91.66 | 81.73 | 56.72 | −5.52 |
| Standard | Palette reads | 80,162 | 236.49 | 217.27 | 95.78 | −5.50 |
| Compact | Small images | 80,196 | 60.42 | 53.98 | 57.73 | −3.67 |
| Standard | Small images | 77,573 | 75.71 | 67.80 | 73.32 | −3.55 |

On Java 21 the isolated test read 524,288 pixels from 1,024 shuffled
16 × 16 images. Each process warmed seven passes before timing nine.
For each condition compare the mean of two process medians per arm,
reversing order, using one active processor and caller CPU time. The
original palette version took 3.01 times stock with no images restored
and 5.21 times stock with half restored. Even after restoring all of
them, it took 3.82 times stock. In the separate file replay the slowest
single full restoration used 16.20 ms in Compact and 35.95 ms in Standard.
These are CPU samples on a busy machine, outside the game.

The small-image variant dropped the extra holder and restored the image
on first use. The slowest individual restore took 0.195 ms in Compact and
0.165 ms in Standard. First reads of 1,024 separate 16 × 16 images took
3.12–3.41 ms of caller CPU versus 0.05–0.07 ms on stock. Warm reads took
2.10 times stock when all images were restored. Replacing restored
images with ordinary uncompressed images in the same patched class
still cost 1.55 times stock when none of the restored images remained.
The access check affects a common path even when few images are eligible.

The original timing pair used the Sodium accessor. The smaller variant
also included the six extra accessor interfaces on the trial side. The
stock control kept Sodium throughout. The two timing series exercise
different mixes of images. Compare each against its own control. Neither
establishes FPS, first-frame latency, live occupancy or a reduction in
physical memory. Keep both overlays out of .10 and the private game
queue. Track live reads and address lifetimes under #3709 and #3750.

### Blur Shader Reloads

A private #3709 patch releases the full-window color image that owo-lib
0.12.15.6-beta.1+1.21 replaces on shader setup. This change is outside .9.
The original BlurProgram owns one input. Resizing releases its old storage.
Running the setup callback again allocates a fresh TextureTarget and overwrites
the input without releasing its predecessor. GlProgram retains the same
program instance through the registered callback.

The trial remembers only the exact TextureTarget installed after successful
setup. It queues deletion behind earlier render work. Immediate destruction
failed a test where a pending resize recreated the old buffer. The queued
version restores unrelated read and draw framebuffer bindings and the active
2D texture binding. Deletion waits for queue processing, so both images can
exist briefly. Neither the first allocation nor the draw or resize path changes.

| Extra successful setups at 3456 × 2168 | Stock live images | Trial live images | Excess RGBA8 bytes avoided |
|---|---:|---:|---:|
| 0 | 1 | 1 | 0 |
| 1 | 2 | 1 | 29,970,432 |
| 5 | 6 | 1 | 149,852,160 |
| 10 | 11 | 1 | 299,704,320 |

The Java 21 replay used the pinned program, its real setup and resize
callbacks and NeoForge 21.1.267's TextureTarget and RenderTarget. Simulated
GL handles tracked texture creation, dimensions, sampler selection and
deletion. The table excludes the main target and uses settled counts after
draining the render queue. With failed setup, queued creation, queued resize
and 440 uses per arm, explicit teardown of the current and main targets left
17 outstanding handles in the control and zero in both trial profiles.
The probe checked the nine recorded RenderTarget mixins separately by
inspection. Veil restores wrapper state when destruction starts. It does
not initiate cleanup on shader replacement. The replay omits those mixins,
real shaders, driver storage and GPU scheduling.

The Light log records one ResourceManager reload and two Veil shader
observations. Those observations do not count setup callbacks. Attribute
**zero** of the recorded resize jump or physical footprint to this fix.
After #3750 clearance compare stock and trial after 0, 1, 5 and 10 confirmed
setups on the same window size. Include menu blur pixels, ordinary resizes,
shader switching, resource packs, reconnect, slow frames and OS physical
memory. Verify binding restoration with Veil and Iris before promotion.
The isolated patch uses the shared trial gate with the individual
`exilecraft.experiment.blurReload` property. Main has no such option.

### First Aid Screen Effects

The private #3709 trial in `work/postfx/medicine.patch` uses the newer
[shared color buffer](cave-effects.md). Both the Light pilot and the
published .8 Core lack that hook. The trial stays outside .9. It requires
NeoForge 21.1.267, First Aid 1.3.6+neoforge1.21.1, Alex's Caves 1.1.3,
the existing Effect Buffer Memory option and the individual shared trial
flag `exilecraft.experiment.medicineTargets` in the patched client.

The controller selects one of six bundled composite tiers. Each writes
saturation to `swap`, reads it into `swap2` for the pain pulse, then blits
to main. Neither intermediate needs depth. Only the first may borrow a
color image because the middle pass needs both at once. Keep separate
stencil attachments when requested. Preserve main depth, all three passes,
the existing strength controls and the original path for pack overrides.

| Active Effect at 3456 × 2168 | Additional Image Bytes | Difference in MiB |
|---|---:|---:|
| Original | 119,881,728 | 0 |
| Trial with an empty pool | 59,940,864 | 57.16 |
| Trial with a matching pooled color | 29,970,432 | 85.75 |

These simulated storage figures assume four bytes per color or depth
pixel and no stencil. They exclude main, any existing pool allocation,
driver overhead and nested draws. At 1708 × 960 the corresponding
differences are 12.51 and 18.76 MiB. The Light log reports First Aid
setting a uniform 82.87 seconds before the first focused interval.
Its duration is unknown. Credit zero against the gameplay median.

The private replay in `work/postfx/evidence.zip` checks the pinned
accessor, three renderer entry points and 256 option combinations.
The woven PostChain reads the six shipped files. Simulated draw calls
check distinct input and output images, uniform defaults and ordering
over 48 loads, 1,440 ordinary calls and 72 nested calls. It checks 31
fallback cases, repeated resizes, both disposal orders and standalone
stencil and packed mask handling. No simulated handles remained live.
After #3750, verify the actual source pack ID, other renderer mixins,
pixel parity with and without stencil, reloads, effect transitions,
physical memory and frame times before considering promotion.

## Offline evidence

With Java 21, Python 3.11+, the cached ModDev dependencies and an installed client,
run `bash tools/perf/check-state-memory.sh "$GAME"` from the repository root with
GAME pointing to its .minecraft directory. The isolated JVMs use a mock mod list
for option checks and instrumentation for object sizing. They never attach to the game.
The checks exercise pinned bytecode and the rewrite helpers separately from a full mod load.

For the combined layout test add `--stack` after `"$GAME"` and supply the .7 Compact
operator control, including its original debug.log. The fixture checks the manifest
digest, order of the 30 logged state mixins and hashes of the contributing JARs.
It replays those hooks plus .8 state IDs, Sable property sharing, shape sharing and
the state-trait marker. It then runs the layout rewrite on the result. This isolates
the fields of three classes. It omits other loader services, coremods, plugin selection
and game initialization. Recheck with a new pin and log after dependency changes.

* **Block states.** With Java 21 and compressed references, the combined field layout
  of StateHolder → BlockStateBase → BlockState measured **128 bytes before and 88 after**.
  The plain NeoForge hierarchy measured 96 → 56. The earlier nine-field and ten-field
  versions measured 104 and 96 bytes respectively with the mixins. All three use a
  48-byte shared row. The current version compares destroy speed by raw float bits,
  preserving signed zeros and distinct NaN payloads. References still compare by identity.

  The constructor now stores the lava ignition flag and piston reaction in one byte
  before the map-color callback. The five pinned piston reactions and null all round-trip.
  Keep NeoForge’s private air field for the outer block read.
  The original piston override runs before consulting that byte. Liquid, map color and
  occlusion keep their own fields. Quark 4.1-489 exposes mapColor to LeafCarpetBlock and
  More Culling reads canOcclude. The eleven later values still come from the properties
  **after** the callback. The replay executes both rewritten instruction sequences with a
  callback that mutates the inputs between them. It checks both observations and rejects
  altered copy sequences, extra writes and changed visibility. Recheck accessors, enum
  values, reflection and field consumers on upgrades.

  The weak per-thread cache retains no mutable properties object. Runs of 1, 2, 4 and
  64 equal states saved −8, 16, 28 and 39.25 bytes per state. The six .7 censuses agree
  on 2,405,090 states for 51,697 blocks. One row per block gives
  (40 × 2,405,090 − 48 × 51,697) / 2²⁰ = **89.38 MiB**, replacing the earlier
  71.03 MiB estimate. Actual row counts, heap retention and physical savings remain
  unmeasured. Frequent changes of speed or other properties can reduce sharing.
* **Baked models.** The actual allocator after Mixin transformation keeps the same
  fastutil identity map, per-state BitSets and growth behavior. Map plus backing arrays
  fell from 368 to 176 bytes at 0–4 entries and to 240 at 8. Sizes matched at 16, 32
  and 512 entries. Tests used distinct identity keys that all compare equal. The number
  of resident small maps remains unknown. Never multiply this delta by all block states.
* **Screens.** The pinned JAR matched packwiz. With the original handler lambdas linked,
  isolated registration loaded 160 classes versus 51, including 21 versus zero Oritech
  screen classes. Metaspace grew by about 1.51 MB versus 0.14 MB in two comparisons.
  Other paths may already load these classes in game. The harness checked all 37 keys
  in order and the original typed factories, including the narrower centrifuge handler.
  Two passes through the wrappers linked all 20 factories and the same 21 screen classes.
  Metaspace then exceeded the initial control by roughly 39 kB. This replay replaces
  registry writes and stops before GUI construction. The saving is temporary.

## Before enabling anything

Wait for the #3750 operator and stability clearance. Use the same manifest, gameplay
route, active packs, camera, heap, window and settings. Check each trial separately
against Compact Auto, then measure the combination independently. Confirm the actual
transform with diagnostic evidence outside timed runs. Repeat alive visits, reload
and reconnect. Separate remote play and integrated play.

Check mining speed and drops with the correct and incorrect tools, piston overrides,
moving blocks, lava ignition, liquids, leaf carpets, maps, redstone, suffocation,
view blocking, emissive and post effects, flower offsets,
break particles, note sounds and replacement. Check occlusion with More Culling,
multipart fences and furniture in motion. Compare first and repeat opens of every
machine, including the centrifuge. Reject any content difference, first-use hitch,
worse frame-time tails, reduced FPS or increase in steady process memory. Use physical
footprint for the 6,000,000,000-byte Mac target. Windows still needs direct validation.

## Block state layout choices

**Keep `stateTraits=true` and `stateTraits=lighting` off on published
.8 and .9.** These optional rewrites remove the private `isAir` field.
NeoForge 21.1.267 delegates the state getter to the block, whose default
implementation reads that same field as a Java nestmate. Looking only
at methods on the state missed this caller. Neither profile enables
these experiments by default.

The checkout preserves the field and its original constructor write.
The offline test runs the actual outer method in an isolated class
hierarchy with the rewritten field layout. Both published helpers
produced `NoSuchFieldError` in the full and lighting cases. The corrected
version returned both true and false. The old results below can still
describe field sizes, but cannot establish runtime compatibility.
The correction has no effect on stock or `reactions`.

Use one value of `-Dexilecraft.experiment.stateTraits` for each isolated run.
Omitting the argument keeps the original fields. All three experimental values require
the pinned NeoForge client. Standard also requires the shared flag above.

| Value | State | With stateSlots | Additional trait storage |
|---|---:|---:|---|
| Omitted | 128 B | 120 B | None |
| `reactions` | 120 B | 112 B | None |
| `true` | 88 B | 80 B | 48 B per distinct live snapshot object |
| `lighting` | 88 B | 80 B | Full storage plus 24 B per live lighting row |

These Java 21 sizes use the corrected code with ordinary headers.
Deferred views add eight bytes with full traits, including when slots
are active. The plugin falls back to full traits if lighting and views
are both requested. Cache rows have a separate cost.
The stateTraits options overlap. At 2,405,090 states, packing only reactions
would save **18.35 MiB** of shallow heap regardless of how often properties change.
The full option saves another 32 bytes per state less the snapshot rows. It beats
the smaller change below 1,603,394 rows. At one row per block the estimated total
remains 89.38 MiB. All three still need in-game memory and FPS checks.

On a corrected build compare full traits alone first. To isolate the
piston and lava change use `reactions`. This version leaves the air copy, all
eleven later fields and all their getters in place. It packs a nullable piston
reaction and the lava ignition flag in a byte before the map-color callback.
No per-state snapshot, cache or lookup map is needed. FerriteCore's neighbour
table remains intact. The pinned builder sets it and checks it on repeat
population. Dropping that field alone would leave the full layout at 88 bytes.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-memory.sh "$GAME" --stack`
with the same .7 control. The checker compares every method's instruction trace.
Only the constructor, ignitedByLava and getPistonPushReaction change in this
mode. It executes the constructor segment and both getters with a controlled
block override, testing all five enum values and null, both lava values and
all override results. Five changed layouts bypass the rewrite. The option
checks cover disabled, malformed, Compact and Standard settings and version pins.

With the installed mixins, 1,048,576 pairs of lava and fallback piston reads
took 7.457 ms stock and 7.707 ms packed in the shared checkout. A private repeat
took 9.488 and 8.853 ms. These are median thread CPU times over nine alternating
C1 samples after four warmups. The differences changed direction. Check real
piston overrides, lava, saves, frame times and process memory after #3750.

### Published .8 replay

Pass the same [Nightly directory](#comparing-the-published-8-client) used in the
registry comparison. Run the following with Java 21 to compare the packaged
helpers and the checkout on the same provider files.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-memory.sh "$GAME" --stack "$NIGHTLY8_DIR"
```

Use either the .7 Compact control or the private .8 Light pilot for GAME.
Include the matching operator log. The .7 control has 30 recorded mixins
and 28 dependency archives including nested providers. The Light pilot has
32 and 27 respectively. It parked Iris and already included the Exilecraft
shape, state ID and Sable hooks. The replay verifies each log's ordered list
and applies grouped configurations, with the layout passes tested separately.
It verifies provider hashes and checks the two recorded Core and Compat
classes for .7 or all five for Light against the published replacements.
The packaged plugin and helper origins are checked before sizing. An altered
manifest and changed core were rejected separately. Neither input establishes
the published client's live order, state counts, row occupancy or play memory.

The two full layouts agreed without views. The published full trial
used 88 bytes per state and 48 per snapshot. The layout with stateSlots used
80 per state plus cache rows. The newer full-face sharing change affects
the number of private cache rows, leaving shallow state size unchanged.
The packaged comparison checks layouts and transformed instructions.
The full-face execution and concurrent write checks use the checkout.

### Keeping light emission on the state

A private layout probe left the emission integer in place. Moving map color,
liquid and shape alone left the state at 88 bytes. Including the reaction byte
reached 80 bytes, or 88 with stateViews. The alternative snapshot held color,
liquid, shape and reaction alongside the full traits. Its size rose from 48
to 56 bytes. If the .7 census had one original snapshot per block, one color
row per block would save an additional 17.95 MiB, four would save 9.67 MiB
and sixteen would **cost** 23.46 MiB. These scenarios exclude index overhead.

Discarded before implementation. A synthetic probe used padded Java objects,
64 states per block and 1, 4 or 16 color variants. Each sample read light
and shape 1,048,576 times with stride 317 over 8,192 or 65,536 states. After
eight warmups the median of eleven alternating thread CPU samples was slower
in all twelve comparisons. The six C1 increases ranged from 18.7% to 101.8%
and the six tiered increases from 14.9% to 56.7%. Emission alone and a mix
including color, tool, reaction and liquid gave inconsistent results.
The probe excludes constructor work, real rendering and FPS.

### Sharing light and shape values

The optional `lighting` mode requires The Sift 2.0.6. It puts emission, shape
occlusion, liquid and the packed lava and piston flags into one immutable object
that points to the full snapshot. Early constructor callbacks see only values
already assigned. The Sift still handles null properties and raises emission to
at least 12 on ichorlogged states. The constructor assigns the final reference
after that private hook returns. Changed hook instructions, missing reads, extra
direct accesses or unexpected writes in the target bypass this pass. The .7
scan of 667 archives including nested dependencies (184,316 classes) found
no direct field references from mods to the three private game fields on this
hierarchy. The Sift uses a mixin shadow. Reflection and later rewrites remain risks.

With the air field restored, lighting and full traits occupy the same
space on Java 21. Each live lighting row costs an additional 24 bytes.
Leave this mode off. The 1,024 initial rows consume about 28 KiB including
their array. Each constructing thread also has 1,024
weak slots. A 32-slot hash made 8,192 rows for a repeating 64-value grid.
Direct indexing retained just 64 in that replay. Out-of-range lights still
compare their full integer values and can displace other entries. The plugin falls back to full traits with deferred views.

The same `--stack` check verifies both sizes, five changed inputs and 1,536 cases
per cache layout using the transformed assignments and Sift branches. It supplies
the ichor predicate result and samples each stage with controlled inputs.
The corrected probe uses 88-byte objects on both sides. For 1,048,576
reads the repeated grid took 1.198 → 1.482 ms for emission and 2.714 →
3.504 ms for mixed reads. Across 128 block groups with four lights each
the same checks took 1.073 → 1.905 ms and 3.086 → 4.310 ms. These are
median thread CPU times over nine alternating samples after six warmups.

The extra read slowed all four comparisons. Check ichorlogged lighting,
chunk rebuilds, median and slow-frame times
against both stock and full on the same route before considering it. A smaller
object alone cannot establish a process or frame-time win.

## Sparse block-state caches

The client trial `stateSlots` collects three private fields in an immutable row.
ModernFix 5.28.0 still owns the model's soft reference, FramedBlocks 10.6.3 owns
its cache and More Culling 1.0.11 owns the face array. NeoForge is pinned at
21.1.267. The transformation checks the three fields, both shared array initializers,
LazyCullShapes stale flag and the readers and writers after the other mixins run.
The .7 scan of 667 archives found no outside field references. Generated code,
access transformers and reflection need review on upgrades.

States with no model reference or frame cache share one of two rows when
their face array is exactly More Culling's empty or full-block array. A change to
any reference publishes a replacement with a compare-and-set on the state.
It never dereferences the model, locks a state, clones an array, or coalesces
content-equal caches. Clearing the last model or frame reference restores the
corresponding shared row when the array qualifies. A redundant null write
to the nonvolatile frame field returns after a volatile read. This skips
the second compare-and-set in normal state construction. Model writes always
retain volatile publication, including writes of null.
The original volatile stale flag and synchronized refill guard still protect
the contents of a face array during its construction. Before the first assignment
all three reads retain Java's null defaults.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-memory.sh "$GAME" --stack`
against the pinned .7 Compact control. The offline Java 21 check weaves 30 installed
state mixins and the additional client markers, applies the plugin's slot pass and
checks the field sites with ASM. It executes the injected binding, default creation
and access sequences under the original class name with an isolated frame type.
It also checks eleven changed layouts, both profile gates, four pins, 512 rounds
of three competing writers and soft-reference clearing on a separate fixture.
It does not bootstrap registries or run a rendering thread.

| Java 21 compressed references | Original | With slots |
|---|---:|---:|
| BlockState hierarchy | 128 B | 120 B |
| Hierarchy with stateTraits=reactions | 120 B | 112 B |
| Hierarchy with stateTraits=true | 88 B | 80 B |
| New cache row per private state, plus two shared | 0 B | 24 B |

With stateViews the full-trait row becomes 96 B and 88 B. The additional saving over
each baseline is approximately (8 × states − 24 × (private rows + 2)) bytes.
A state holding several caches pays for one row. A cleared soft reference still
occupies a private row until the field is reset. At 2,405,090 states the theoretical
ceiling is **18.35 MiB** and the break-even count is about **802,000 private rows**,
excluding static fields, the VarHandle and transient updates.

| Assumed private rows | Net saving |
|---:|---:|
| 74,196 (the .7 FramedBlocks state count alone) | 16.65 MiB |
| 250,000 | 12.63 MiB |
| 500,000 | 6.91 MiB |
| 1,000,000 | −4.54 MiB |

These scenarios are not estimates of live occupancy. In an isolated hot loop,
1,048,576 model and face read pairs took 2.83 → 3.69 ms of median thread CPU under
C1 and 2.42 → 2.73 ms with tiered compilation. Clearing 8,192 model references
while keeping custom faces allocated an extra 192 KiB. An alternative that
extended SoftReference did not improve the paired read test and was dropped.

### Full-block cache rows

The updated replay checks that full and empty arrays use separate shared
rows, that a clone of the full array keeps its own identity, and that
dropping either cache restores sharing only when the other is absent.
A cleared soft reference stays private. Three concurrent writers alternate
between active, empty and full states. The read instructions are unchanged
from the previous typed trial.

For 65,536 states with the same full-block array and no frame cache, the
previous helper allocated 1,572,864 bytes when clearing model references.
The new helper allocated **zero bytes** during that operation and all states
ended on one 24-byte row created at class initialization. One equal but
separate array supplied to all states retained 65,536 distinct rows. The
difference in row storage is 1,572,840 bytes. How often all three conditions
hold on a live client remains unknown.

| Clear 65,536 model references | Median C1 ms | Median tiered ms | Allocated bytes |
|---|---:|---:|---:|
| Previous helper, full array | 1.461 | 0.367 | 1,572,864 |
| Updated helper, equal copy | 1.518 | 0.332 | 1,572,864 |
| Updated helper, full array | 1.430 | 0.155 | 0 |

The updated cases alternate over ten samples after six warmups. The
previous helper ran separately with the same inputs. The updated paired
read test took 2.125 → 3.008 ms under C1 and 1.714 → 1.818 ms under
tiered compilation for stock and trial. A private alternative storing
a lone face array or model reference directly avoided more rows, but a
shuffled mix took 3.285 ms per million tiered read pairs against 2.113
for the typed trial. That alternative was discarded.

Keep this off. After #3750 verify the transformed class and count live StateSlots
rows outside timed runs at join, after travel, after reloading packs and on
reconnect. Check FramedBlocks placement and caches, culling during threaded
meshing, model replacement, GC, physical footprint, FPS and frame-time tails
with and without stateTraits. Reject a regression even if the object layout shrinks.

### Frame Caches and Note Instruments

FramedBlocks 10.6.3 adds a cache reference to every block state. Its .9
Lens control log reports 2,755 unique caches for 74,180 states. The census
contains 2,170,563 states across 44,162 blocks. The FramedBlocks namespace
alone contains 74,196 states. Use the log count for a populated-cache
scenario. Namespace membership does not prove cache occupancy.

The private `frameNote` patch replaces two fields on BlockStateBase with
one volatile reference. It holds the note instrument until a cache is
assigned. A state with a cache stores both references in an immutable
pair. Clearing the cache restores the instrument alone. The same cache
used by many states still costs one pair per populated state. Updates
use compare-and-set to preserve the other reference, including a cache
installed during the color callback before the instrument assignment.
The original FramedBlocks ownership and initialization checks remain.
The marker in the existing client plugin requires NeoForge 21.1.267,
ModernFix 5.28.0, More Culling 1.0.11 and FramedBlocks 10.6.3. Explicit
stateSlots, stateViews and trait trials take precedence. This replaces
the note-only trial and must be tested separately.

The Java 21 offline replay applied 34 hooks from 25 pinned providers in
27 package groups, followed by the private plugin pass. It measured
128 → 120 bytes on the three-level state with compressed references,
plus 24 per pair. Charging 74,180 pairs gives a modeled reduction of
15,584,184 bytes (14.86 MiB). At 723,521 pairs the saving disappears.
No reference to a state or its owner is added to a global table.

Exactly five methods changed. They were the constructor, class initializer,
instrument getter and two cache methods. The other 145 matched in the
instruction comparison. The plugin passed 640 option and version cases
and rejected ten altered classes. Isolated access sequences ran with
stand-in objects, covering early writes, cache replacement, clearing and
512 simultaneous writes to both properties. The diagnostic sweep counted
the same populated states on the two layouts without opening a property
map or reading a soft referent.

A scan of 1,742 classes in the pinned FramedBlocks archive found the
field name in the state mixin alone. Six classes referenced the public
IFramedBlock.getCache method, including FramedBlockModel and CullingHelper.
The direct renderer fields stayed unchanged, but these callers could
pay for an extra volatile read and indirection. The earlier instrument
survey also found NoteBlock, Zeta and Hollow Knock. Review reflection
and other mixins before using either layout.

#### Census and Read Costs

**Keep the current fields.** In the synthetic .9 census, four separate
Java 21 G1 processes ran stock, trial, trial, stock with one active
processor, C1 and a 480 MiB heap limit. They copied the woven field
widths and inheritance, used stand-in references, and distributed 74,180
cache assignments evenly across the census with 2,755 cache objects.
Each heap reading followed three collections. Mean live heap growth
fell from 274.12 to 259.24 MiB, a **14.89 MiB** saving. This includes
the reference array. State and pair allocation alone fell by exactly
15,584,184 bytes. Mean caller CPU for constructing the states rose from
58.69 to 155.40 ms. Assigning the caches took 41.33 and 44.36 ms.
The absolute costs varied on the busy host.

Separate tiered JVMs used seeds 3709 and 10972, eight warmup pairs
and twelve alternating measured pairs each. Instrument reads used the
census ratio of framed states. The other loops populated all 74,180
test cache entries. Model and face reads used the existing fields,
without drawing. The percentage is the median paired CPU change.
Repeated writes used the same object and could skip the replacement.

| Shuffled Operations | Count | Stock ms | Trial ms | Change | Slower Pairs |
|---|---:|---:|---:|---:|---:|
| Instrument identity | 262,144 | 2.186 | 3.580 | +58.8% | 24/24 |
| Frame cache identity | 74,180 | 0.890 | 1.841 | +102.5% | 24/24 |
| Model and face references | 262,144 | 4.561 | 4.633 | +0.3% | 12/24 |
| Reassign same cache | 74,180 | 19.855 | 6.300 | −71.2% | 0/24 |

These costs exclude actual model construction, frame geometry, registry
initialization and ownership checks. Repeated identical writes cannot
offset a read penalty without evidence about the ratio in play. Do not
add these savings to the note-only or slot trials. Keep this patch out
of .10. Any successor should preserve direct frame reads before the
#3750 checks on FramedBlocks placement, moving structures, notes, GC,
reload, rejoin, frame times and physical memory. Source and timings
are in `work/frame9/evidence.zip` under #3709.

### Model references and render lists

The private #3709 trials below use Java 21 and NeoForge 21.1.267 with published
.8 providers and the Light pilot's recorded mixin order. They are outside .9.
The pilot JFR has no individual class loads or allocation samples. File counts
and isolated allocations cannot establish live model counts or total process RAM.

**Prefer the smaller render-list patch for a future trial.** SimpleBakedModel
creates two immutable singleton lists for a nonempty RenderTypeGroup. When the
ordinary and Fabulous item types are the same object, reuse the first list
within that model. This saves 24 bytes per match. Distinct instances, including
equal ones, still get separate lists. Empty groups retain two null fields.
There is no global table, extra field, helper class or change to block render
sets. A consumer comparing list identities could observe the difference.

In the Light Every Compat cache, only two block models declare cutout directly.
Following parent hints through generated models and matching mod archives
found 81,918 block and 4,904 item descriptions with cutout, including those two.
The check covered 111,481 block and 11,359 item files. It verified 15 parent
archives and left 13,825 paths into Minecraft assets unresolved. Pack priority,
custom loaders and dynamic baking can all change which models materialize.
NeoForge's built-in cutout uses the same item type in both modes.

With **one synthetic construction per cutout description**, the two list
assignments allocated 2,083,728 fewer bytes (1.99 MiB). The replay used the
real group record with stand-in render types. It executed the constructor
segment after weaving all five recorded model hooks and compared it with
the stock segment. Fields and existing non-constructor method traces matched
between weaves after normalizing Mixin session and handler IDs. This excludes
geometry construction, GPU work and rendering.

| 86,822 constructions | Allocation saved | Tiered G1, ms | Tiered Serial, ms | C1 Serial, ms |
|---|---:|---:|---:|---:|
| Matching types | 2,083,728 B | 1.517 → 1.214 | 1.265 → 0.914 | 9.187 → 8.867 |
| Different types | 0 | 1.619 → 1.641 | 1.133 → 1.135 | 9.797 → 9.848 |
| Mixed | 1,041,888 B | 1.427 → 1.259 | 0.981 → 0.830 | 9.288 → 9.320 |
| Empty | 0 | 0.933 → 0.895 | 0.516 → 0.496 | 8.177 → 8.434 |

Medians are thread CPU over 11 alternating pairs after five warmups. A second
G1 run saved the same bytes and took 1.649 → 1.281 ms for matching types
and 1.868 → 1.840 ms for split types. Small changes varied in direction. Mixed
cycles through matching, matching with another type, empty and distinct.
A registry table saved twice as much on named matches but slowed custom
types under C1 from 10.29 to 15.83 ms. Leave it out. Before promotion check
the two constructor sites again, actual loaded classes, pack reload, regular
and Fabulous item rendering, shaders, cutout pixels, first draw, frame-time
tails, FPS and physical memory after #3750. Do not combine the list estimates.

**Leave ModernFix references alone.** BlockModelShaper installs a model after
a cache miss and resets references on reload. The fixture assigned one model
identity per distinct complete variant description across 583,593 entries in
10,633 generated block-state files. That produced 398,022 synthetic identities.
Actual model identity and access order are unknown. These are separate tests
from the render-list replay, each with eight alternating pairs after two warmups.

| Sharing method | Ordered MiB saved | Shuffled MiB saved | Shuffled setter CPU, tiered Serial, ms |
|---|---:|---:|---:|
| 1,024 registry ID hints | 7.07 | 0.04 | 22.64 → 151.27 |
| Previous registry ID | 5.73 | 2.87 | 23.07 → 48.09 |
| Reference on SimpleBakedModel | 7.08 | 7.08 | 29.27 → 39.20 |

The last method used existing padding in the 56-byte field layout. Models
were collectible under pressure with the states live. But if every model
remains independently held after reset, all 398,022 wrappers can remain too
(15.18 MiB at 40 bytes each). Unique assignments saved zero. Sharing changes
soft-reference access timestamps and couples clearing across states. Keep the
original getter and setter. Use the [occupancy probe](#measuring-state-cache-occupancy)
to bound the population before further work.

### Cutout Layers in Baked Models

The .9 control with Exile Lens recorded **2,170,563 block states in
44,162 blocks** across 272 namespaces. Every Compat accounts for 727,125
states. Applying the [codec row](#sharing-codec-and-neighbor-references)
formula to this census gives **15.55 MiB** at eight bytes per state less
24 bytes per block. That replaces the .7 projection for this scenario.
If alignment absorbs the change it costs 1.01 MiB instead.

The private `work/layer9/layers.patch` combines the earlier paired item
lists with a single shared cutout layer set. Use `bakedLayers` alone in
place of `pairedLists`. Both require NeoForge 21.1.267. No .10 default
changes. SimpleBakedModel now reuses the immutable set only for the exact
built-in cutout type while its layer ID still matches. Concurrent initial
calls may build equivalent copies. The static reference holds one set
between reloads, with no model, sprite or render type attached.

Of 193,578 class entries in 819 pinned .9 mod archives, the direct accessor
scan found three callers of getBits on the set. Aeronautics and Create
Submarine modify the separate all-layers set. Sodium's multipart model
reads child bits into a new BitSet. A new mutating accessor, reflection or
an identity-sensitive reader could invalidate sharing. Recheck on upgrades.

In the .9 control (manifest `bc98cbc57710`, no mod omitted), 81,918
block and 4,904 item descriptions pointed to cutout through Every Compat
and 16 hash-checked parent archives. Another 13,825 parent chains ended
at unresolved Minecraft assets. ModernFix reported 4,671 permanent
top-level baked models after initial baking. Neither count measures
how many matching instances coexist.

The Java 21 replay executes the layer and list assignments extracted
from both transformed constructors. Both used the five recorded model
hooks and real NeoForge sets and groups, with stand-in render types.
The comparison checks membership, iteration, union, intersection,
concurrent construction, changed IDs and invalid layers. Instance fields
and existing non-constructor method traces matched after removing Mixin
session IDs. There is no new draw hook.

| 86,822 assignments | Fewer live bytes | G1 ms | Serial ms | Serial C1 ms |
|---|---:|---:|---:|---:|
| Cutout and identical item types | 7,640,272 | 2.625 → 1.396 | 2.211 → 1.073 | 12.396 → 10.145 |
| Cutout and different item types | 5,556,544 | 1.902 → 1.185 | 1.511 → 1.088 | 13.240 → 10.341 |
| Custom and different item types | 0 | 1.800 → 1.834 | 1.493 → 1.677 | 9.690 → 9.713 |
| Mixed | 3,299,184 | 1.749 → 1.232 | 1.198 → 0.960 | 6.923 → 6.176 |
| Empty | 0 | 0.933 → 0.674 | 0.349 → 0.357 | 5.000 → 5.057 |

Medians use thread CPU over eleven alternating pairs after five warmups.
Mixed cycles through the first, third, fifth and second cases above.
Bytes count live identities at 24 per list and 64 per set including
its BitSet and backing words. The first row's **7.29 MiB** includes
the paired lists. The layer change contributes **5.30 MiB** by itself.
At 1,000 matching models the combined saving would be about 86 KiB.
Custom types saw a small CPU cost. Keep the trial private until #3750
can check real occupancy, reloads, cutout edges, shaders, both item
modes, first draw, frame times and physical memory.

### Directional Face Lists

**Keep the stock builder.** The private #3709 trial is in `work/directions/direction-lists.patch`, outside .9.
SimpleBakedModel.Builder allocates a list for each of six directions before
seeing any faces. FerriteCore later freezes those lists and shares the empty
map. Keep the same EnumMap, create a mutable list on the first insertion per
direction, and fill missing entries with empty immutable lists at build time.
The trial requires NeoForge 21.1.267 and FerriteCore 7.0.3 with modelSides on.
All three builder injections are required together when the option is enabled.

The .8 Light Every Compat cache contained 122,840 descriptions. Following
parent files through the cache, 15 hash-checked mod jars and cached Minecraft
assets yielded 111,481 block and 9,624 item face layouts. The remaining 1,735
items were unresolved. With one construction per resolved description,
98,213 had no culled faces and 623,841 of 726,630 side lists stayed empty.
Pack selection, rotations, custom loaders, overrides and actual demand affect
what gets built in play.

Java 21 executed the transformed builder and model with all five recorded
model mixins. The replay supplied existing test quads in the counts from
each description, preserving order within each side. It verified 4,145,724
returned face references per pass, including with face sharing, plus failures,
repeated builds, immutable lists, empty map reuse and the disabled path.
The final model and quad classes matched after normalizing session IDs.
The platform configuration reader and texture data were stand-ins.

The two-element starting capacity saved 21.77 MiB on the catalog but added
10.94 MiB across 8,192 models with 20 faces per side. Restoring ArrayList's
normal growth eliminated that penalty. The final version allocated 134,393,416
bytes per catalog versus 154,209,800 stock. The 18.90 MiB difference matches
623,841 lists at 24 bytes and 121,105 Direction arrays at 40 bytes each.
No model storage is saved after construction.

| Java 21, same JVM | Stock CPU ms | Trial CPU ms | Median paired change | Slower pairs |
|---|---:|---:|---:|---:|
| Tiered | 347.894 | 384.164 | +9.30% | 7/8 |
| C1 | 639.679 | 582.486 | −7.71% | 2/8 |

The same-JVM test alternated order over eight pairs after two warmup pairs.
Only the builder and harness classes used separate loaders. The CPU columns
show separate medians. Separate JVMs also showed a tiered slowdown with
and without the shortcut for empty maps. All measurements cover construction
with supplied faces, excluding geometry generation, frame time and process RAM.

A scan of 435 pinned .8 client jars and 222 embedded entries found 13 class
entries mentioning the builder. None also named its private side lists.
Reflective access could still observe partial maps before build. Revisit only
if a different design preserves lookup and build costs and shows a material
in-game benefit. Keep the private flag `directionLists` off.

### Runtime object sizes

Use Java 21 for the offline transformations. The optional last argument is an
absolute JDK 25 home for isolated layout checks. Both test VMs receive the same
field-only classes, a size agent and the header probe. The game, launcher and
its Java selection stay untouched.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-object-layouts.sh "$GAME" "$NIGHTLY8_DIR" "$JDK25_HOME"
```

The Light pilot order used 32 state mixins with 27 dependency archives
checked against published .8. Use the pinned .7 control as an alternate order.
The face replay uses the checkout pins for Sodium, FerriteCore and More Culling.
The export keeps the instance field order, primitive widths and inheritance,
replaces reference types with Object and models the optional stateViews boolean.
Sizes below are shallow bytes with compressed references and 8-byte alignment
on this Mac. No JVM compatibility or gameplay conclusion follows from the replay.

| Object | Java 21 | Java 25 ordinary headers | Java 25 compact headers |
|---|---:|---:|---:|
| Stock block state | 128 | 128 | 120 |
| Reactions only | 120 | 120 | 120 |
| Full traits | 88 | 88 | 88 |
| Full traits and slots | 80 | 80 | 80 |
| Trait snapshot | 48 | 48 | 48 |
| Lighting or cache row | 24 | 24 | 24 |
| FerriteCore property view | 16 | 16 | 16 |
| Baked face | 48 | 48 | 48 |
| Packed face | 40 | 40 | 40 |
| Face vertex array of 32 ints | 144 | 144 | 144 |

Compact headers save **18.35 MiB** across 2,405,090 stock states and nothing
further on full traits or packed faces. Against compact-header stock the full
layout saves 32 bytes per state before snapshot costs. With 51,697 snapshots
that gives **71.03 MiB** versus **89.38 MiB** against ordinary headers. Adding
18.35 MiB to 89.38 MiB double-counts the same bytes. Reactions alone save
zero on compact headers. Slots still save 8 bytes per state before row costs.
After the air correction, lighting measured 88 bytes with ordinary
headers and 80 with compact headers. Full traits with deferred views
measured 96 and 88 respectively. The plugin selects full traits when
lighting and views are both requested.
Keep the current runtime and trial defaults pending live performance checks.

### Neighbor Table References

The full and lighting rows below predate the air correction. Do not use
these historical sizes for current projections.

FerriteCore 7.0.3 with neighbor lookup replacement enabled and neighbor table
population disabled still assigns a reference to every StateHolder. A
single-state definition uses an empty immutable table. Multiple states use
the same CrashNeighborTable sentinel. The existing getter distinguishes
both cases from an uninitialized holder. An arbitrary table can also arrive
through the public setter. Nulling the field or always returning the sentinel
would break those contracts.

The .8 Light field replay used 32 installed state mixins and 27 verified
archives. The Java 21 size agent compared the same three-level hierarchy
before and after replacing the two reference fields for the FastMap and
neighbor table with one reference. Values are shallow bytes per block state.

| State layout | Original | One fewer reference | With stateViews | With stateViews and one fewer reference |
|---|---:|---:|---:|---:|
| Stock | 128 | 120 | 128 | 120 |
| Reactions | 120 | 120 | 120 | 120 |
| Full traits | 88 | 88 | 88 | 88 |
| Lighting | 80 | 80 | 88 | 80 |

Each `stateSlots` combination measured eight bytes less in every column.
Alignment consumes the entire saving with full traits and with reactions.
At the .7 census scale of 2,405,090 states, eight bytes per state would
save 18.35 MiB before paying for shared objects. One 24-byte row for each of 51,697
definitions would leave 17.17 MiB. At 801,697 live rows the saving disappears.
These counts model a layout choice. They do not measure .8 retention or FPS.

The private #3709 follow-up `work/neighborcheck/neighbor-rows.patch` pairs
references by identity. Separate weak entries cover pending, initialized
and single-state definitions. Interleaved construction, collection or custom
tables can require extra rows. One row per state would cost 36.70 MiB over
stock at that census size. The candidate checks FerriteCore's resolved
`POPULATE_NEIGHBOR_TABLE` option after the holder transformation. Only a
confirmed false allows the rewrite. The Light pilot's file sets this to
false and enables lookup replacement.

The published .8 scan covered 435 pinned archives and 222 embedded JarJar
entries. Of 181,940 class entries, 48 matched field or API search terms.
Constant-pool inspection found direct table references in the FerriteCore
holder mixin and a ModernFix mixin requiring `!ferritecore`. The pilot log
shows Accessories, FerriteCore and Create mixing into StateHolder.
No scanned configuration declared a FerriteCore disabled-options override.
This check cannot exclude indirect reflection, generated code or a different
runtime mixin order.

**Reject both private neighbor layouts.** The Java 21 weave identified the
FastMap marker as MixinMerged from FerriteCore's FastMapStateHolderMixin.
The original table can retain an empty annotation list during transformation.
The updated guard checks the marker owner and accepts an empty list. An
unsigned configuration fixture could not share FerriteCore's signed package.
The isolated replay substitutes only a different configuration class name
in the helper and supplies the verified options in the builder. Real loader
configuration access remains unverified.

Both versions ran with the three recorded StateHolder hooks, with and
without deferred views. Checks covered twelve changed layouts, enabled
or failing configuration queries, repeated application, concurrent map
opening, replacement and initialization, all transitions on a 4,096-state
grid and 36,736 model keys per combination. The first version reads both
references through a pair. It took longer on shuffled lookups in all ten
tiered pairs with each view setting. The second keeps the FastMap itself
for a completed ordinary state and reconstructs the sentinel. Only pending,
singleton and custom cases need a pair. All 4,096 completed states stored
the same map in the direct replay.

The direct variant still lost the shuffled comparison in **all sixteen
warmed tiered pairs** in both modes. Positive percentages mean more CPU.
Each parenthesis gives the number of slower pairs out of sixteen.

| JVM | Deferred views | Transitions | Ordered reads | Shuffled reads |
|---|---|---:|---:|---:|
| Tiered | Off | +3.31% (14) | +0.21% (9) | +21.39% (16) |
| Tiered | On | +2.92% (11) | −0.23% (7) | +7.08% (16) |
| C1 | Off | +7.31% (13) | +3.22% (14) | +3.50% (15) |
| C1 | On | +5.64% (12) | +2.18% (12) | +9.47% (16) |

The repeat reversed the initial order and alternated sides in the same
JVM after 30 warmup pairs. Entries are median paired changes in thread CPU
time for 262,144 transitions, 1,048,576 ordered iterations and 261,120
shuffled iterations across 32,640 states. The initial ten-pair direct run
also lost 9/10 and 10/10 tiered transition pairs. This is a CPU warning.
No live FPS impact was measured. Keep the original fields and leave both
private patches in the #3709 replay archive `work/rowcost/evidence.zip`.

### Sharing Codec and Neighbor References

**Keep codecRows private.** The .9 replay paired two references on
StateHolder while retaining the original FerriteCore property table,
index and lookup methods. This alternative replaces the earlier neighbor
experiments. It removes a protected field. Unseen subclass reads,
reflection and other transformations could break linkage. Do not use
this layout on an unreviewed pack or combine the separate patches.

On construction the holder stores the original codec. When a table is
installed, it stores an immutable pair instead. Each worker holds a weak
hint to its last pair. Reuse requires both identities to match. Clearing
the table restores the codec alone. A volatile write publishes the pair.
The two transition methods pass null for the unused table only after
checking that FerriteCore sends that argument to its redirect and that
the redirect never reads it. All actual table requests retain the
original identity, including custom tables.

The .9 scan checked 193,578 class entries in 819 mod archives and the
merged 21.1.267 game classes. Only StateHolder directly read or wrote the
propertiesCodec field in that scan. Both profile logs selected Accessories,
FerriteCore and Create for this class. The replay checked that the Accessories
accessor preserved codec identity through table changes. It invoked
the game's codec selector separately. It covered concurrent writers, empty and repeated
initialization, table replacement, all transitions on 4,096 states,
36,736 model keys per combination and sixteen rejected changes or settings.
Check actual save and network codecs separately.

#### When the Layout Pays Off

Use the .9 three-level field replay on Java 21 with compressed references.
The holder comes from each fresh transformation. Subclasses preserve
field widths and inheritance. The .7 census fixture has 2,405,090 states
in 51,697 definitions. One 24-byte record per definition costs 1.18 MiB.
At 801,697 records the eight-byte reduction ceases to pay for them.
Concurrent construction, custom tables and changing definitions can
increase the count.

| Layout | Original → paired bytes | Modeled net saving |
|---|---:|---:|
| Stock, with or without deferred property views | 128 → 120 | 17.17 MiB |
| Full traits | 88 → 88 | −1.18 MiB |
| Full traits and deferred views | 96 → 88 | 17.17 MiB |
| Five packed flags | 120 → 120 | −1.18 MiB |
| Five packed flags and deferred views | 128 → 120 | 17.17 MiB |

These are changes against each row's own control. Object alignment
absorbs the missing reference in two rows. Keep full traits and lighting
off on published .8 and .9.

#### Shuffled Property Reads

The first shared-JVM tiered comparison lost all 16 shuffled pairs both
with and without deferred maps. The median penalties were 85% and 182%.
In separate order checks the result changed direction. With ordinary
maps the second implementation took 5.43% longer when it was the trial,
then 3.37% longer when it was the original. Same-code controls used
separate class loaders as well. Do not attribute those results to one
field read.

The follow-up held the property objects themselves identical across
four isolated loaders, two per arm. Two new shuffle seeds reversed
loader placement. Each run used 36 warmups and 24 rounds with balanced
execution order. Values are the median percentage change in summed
thread CPU per arm. Positive values are slower.

| Property views | Shuffle seed | 261,120 shuffled iterations | 262,144 transitions |
|---|---:|---:|---:|
| Original | 1187 | +0.94% | −0.76% |
| Original | 5939 | −2.27% | −1.29% |
| Deferred | 1187 | +1.41% | −0.63% |
| Deferred | 5939 | +0.74% | +1.66% |

Within-arm comparisons of identical code ranged from −2.71% to +6.04%
on shuffled reads. The initial slowdown did not reproduce consistently.
Several conditions changed together on a busy Mac. This does not isolate
the cause or establish FPS parity.

The Dec 28 performance workspace holds work/cold9/cold.patch and
evidence.zip. Run python3 -B verify.py in a fresh extraction. Keep
exilecraft.experiment.codecRows off outside the pinned private trial.
Before further use, repeat the field scan on the exact release, verify
Mixin order, count distinct pairs in play and check save, registry,
fluid and network behavior. Compare matched frame times and physical
footprint through #3750. No credit toward measured process memory yet.

### Full Census Replay

The combined rows below predate the air correction. With full traits
and deferred views together, allow another 18.35 MiB of shallow heap
at this census size on Java 21. Recheck physical memory separately.

How much of the 6 GB gap could the largest state changes cover together?
The .7 Compact census has 2,405,090 states and 51,697 blocks. Its largest
200 blocks account for 479,966 states. Use their exact sizes and spread
the rest as evenly as possible within each of 277 namespace totals.
This yields 444 singleton definitions, the minimum compatible with those
counts. Even allowing the other extreme without a top-200 cutoff changes
the modeled wrapper payload by under 0.78 MiB. Which maps get opened
matters much more.

The isolated JVMs replay the .8 Light field widths after 32 state mixins
from 27 verified archives, retaining the three inheritance levels. They
use plain references and omit game methods. The trial uses the checkout
snapshot routine with reference types widened to Object. Speed is constant
within each block and distinct across blocks, so there is one 48-byte
snapshot per block. For illustration, 250,000 states require private
24-byte cache rows. All states of nonsingleton blocks have 16-byte
wrapper objects unless views are deferred. The last case opens every
fourth eligible index in the registry order, keeping 601,161 wrappers
instead of 2,404,646. These are controlled inputs. Actual cache, trait
and map occupancy still require the diagnostic below.

Run the private replay from `work/rowcost/evidence.zip` with
`cd full && bash recheck.sh`. Eight separate Java 21 G1 processes used
a 64 MiB initial heap, a 600 MiB maximum, one active processor and C1.
Run the four rows in order and then in reverse. Each process holds the
entire population live. Compare against its own warmed empty fixture,
allowing two forced collections at both measurement points in this offline
fixture only. For physical memory take the median of five Mac physical
footprint readings at each point. Compare the two-run medians of the
increases. All numbers below are MiB.

| Layout | Heap increase | Heap saved | Physical increase, forward | Physical increase, reverse | Physical saved |
|---|---:|---:|---:|---:|---:|
| Stock | 340.08 | 0 | 393.50 | 451.70 | 0 |
| Full traits | 250.68 | 89.40 | 298.64 | 334.53 | 106.02 |
| Full traits and slots | 238.10 | 101.98 | 292.14 | 311.13 | 120.97 |
| Full traits, slots and deferred views | 210.54 | 129.53 | 271.56 | 278.59 | 147.52 |

Heap differences use unrounded values. Shallow layout predictions were
within 0.04 MiB of each observed heap difference. Physical results were
less stable. Stock physical growth varied by 58.20 MiB even with 570 MiB
committed in both runs. The two combined runs committed 355 and 459 MiB.

A second series used the same counts and method, setting initial and maximum
heap to 600 MiB. All eight processes reported 600 MiB committed at both
measurement points. The full layout replay reproduced every shallow size.

| Layout | Heap increase | Heap saved | Physical increase, forward | Physical increase, reverse | Physical saved |
|---|---:|---:|---:|---:|---:|
| Stock | 339.79 | 0 | 364.53 | 358.50 | 0 |
| Full traits | 250.46 | 89.33 | 270.86 | 270.78 | 90.70 |
| Full traits and slots | 237.70 | 102.09 | 258.45 | 258.45 | 103.06 |
| Full traits, slots and deferred views | 210.18 | 129.61 | 230.91 | 230.89 | 130.62 |

With equal commitment the combined physical difference was **130.62 MiB**,
close to the **129.61 MiB** heap difference. The earlier 147.52 MiB physical
difference did not repeat. Two runs per layout cannot isolate the cause.
The controls test the memory occupied by these data structures. Keep the
launcher heap settings unchanged. The follow-up evidence is in
`work/fixedcensus/evidence.zip`.

These assumptions change the result considerably. With a million private
rows and all eligible maps opened, the modeled saving falls to **84.84 MiB**.
If each definition then needs up to sixteen snapshots (one per state for
smaller grids), it falls to **55.73 MiB**. Giving every state its own snapshot
and private row and opening every map would instead cost **55.05 MiB**.
The arithmetic here excludes fixed class and shared object costs, including
the two 24-byte common slot rows accounted for by the live diagnostic.

The combined object saving is 135,818,624 bytes, about **3.45%** of the
[pre-release pilot gap](#what-the-8-light-pilot-adds) for scale. It includes
the full trait, slot and deferred wrapper savings once. No neighbor layout
is included. Do not subtract this from the game measurement. The test omits
graphics, gameplay, reloads, most classes and the rest of the live heap.
The 4 GiB game heap can keep pages committed even if objects shrink.
Keep these options off until the frame, memory and content checks pass.

### Block State Break-Even Points

The .9 Exile Lens control has 2,170,563 states across 44,162 blocks.
Use the [corrected air field](#block-state-layout-choices) and ordinary
Java 21 headers. The diagnostic counts tell us when the changes pay off.

* **Cache slots** save eight bytes per state and cost 24 bytes per
  private row plus two shared rows. At 723,519 private rows they break
  even. More rows increase heap use.
* **Deferred views with full traits** add eight bytes per state and
  avoid 16 bytes per unopened map. They need at least **1,085,282**
  unopened maps to improve on full traits alone at equal cache occupancy.
  Opening every map costs 16.56 MiB extra. Without full traits, the flag
  fits in the existing layout.
* **Full traits** save 40 bytes per state before the cost of views and
  48 bytes per distinct snapshot. With 250,000 private rows and one
  snapshot per block, traits and slots together save 91.62 MiB.
  If three quarters of eligible views stay unopened, all three changes
  save 99.41–99.89 MiB. If every state has a private snapshot and row
  and every map opens, the combination costs 66.24 MiB.

Even with no private rows, one snapshot per block and every eligible
map unopened, this model saves at most **113.89 MiB**, about 3% of the
[earlier Mac gap](#what-the-8-light-pilot-adds) for scale. The model
assumes all multi-state holders support deferral. Singletons already
share an empty map. After removing the largest 200 blocks from namespace
totals, each remaining block can have between one and 1,088 states.
Each non-singleton absorbs one to 1,087 extra states. This bounds the
singleton count between 446 and 42,279 across the 272 namespaces.

The calculation in `work/restore9/evidence.zip` uses the .9 census
from `work/layer9/evidence.zip` and checks the bounds against exhaustive
small grids. These are conditional object sizes. Live occupancy, snapshot
sharing, frame times and physical memory still require a corrected client.
Do not sum these estimates with the older census or other layout variants.

### Keeping Renderer Reads Direct

The private #3709 patch keeps the state fields that the inspected
renderers read. Sodium 0.8.13 calls emissiveRendering and isViewBlocking
in LightDataAccess.compute. BlockRenderer.renderModel calls
hasOffsetFunction and getOffset. The NeoForge 21.1.267 renderer also
checks these properties, and its particle path reads the terrain
particle flag. These are direct call sites. The scan cannot measure
their frequency or rule out indirect calls.

The trial uses the same early lava and piston byte as full traits.
After the map-color callback it shares destroy speed, conductor,
suffocation, post-processing and instrument values in a 32-byte record.
It compares float bits and reference identity, keeping only a weak hint
to the last record per constructing thread. All other late reads stay
on the state. This is an alternative to full traits.

The Light pilot order with 32 mixins from 27 verified archives produced
identical instruction traces for nine retained methods with and without
the slot patch. The replay executed the constructor spans with changed
callback inputs and rejected eleven altered layouts. It also exercised
the private selection through a mock loader on both profiles. The trial
uses a separate field so the existing diagnostic cannot misidentify the
32-byte record as a 48-byte full snapshot.

#### After Opening Property Maps

Repeat the [census](#full-census-replay) with 2,405,090 states, all
2,404,646 eligible 16-byte map wrappers present and slots off. Keep
one trait snapshot per block. The fixture preserves field widths and
inheritance and supplies synthetic values. It excludes actual game
objects behind the references. Each row averages two Java 21 G1
processes in forward and reverse order with a fixed 600 MiB heap.
Heap and physical growth are measured from each warmed empty fixture.
The last column is absolute macOS process footprint after collection.

Layout | State Bytes | Heap Growth MiB | Physical Growth MiB | Process MiB
--- | ---: | ---: | ---: | ---:
Stock | 128 | 339.99 | 331.27 | 409.46
Full traits | 88 | 250.71 | 249.55 | 316.49
Direct renderer reads | 104 | 286.70 | 265.00 | 344.69

The new patch saved **53.30 MiB of heap** against stock. Its absolute
process footprint was 64.77 MiB lower. With slots the shallow state was
96 bytes. The deferred view flag fit both sizes. Neither combination
was included in these census numbers.

The saving depends on sharing. At 24 bytes saved per state and 32 bytes
per record, more than 1,803,817 records would erase the advantage.
A separate stress run changed speed on every state. Both trial layouts
used about 18.5 MiB more heap than stock. Real record counts are unknown.

#### Read Costs

The timing fixture used the actual snapshot helpers with field-only
state classes, simple predicate functions and synthetic accesses.
The first distribution used the first 262,144 states of the largest
58 blocks. The second spread 262,144 states across all 51,697 blocks.
Each comparison took 262,144 reads per layout after twelve warmups,
rotating the three layouts, with twelve measured rounds in each of two
fresh tiered JVMs with opposite ordering. Values are median paired
changes in thread CPU relative to stock. Positive numbers took longer.

Access Across All Blocks | Full Traits | Direct Renderer Reads
--- | ---: | ---:
512-state palette, light and view | +11.0% | −0.8%
512-state palette, offset and particles | +20.7% | 0.0%
512-state palette, mixed | +27.0% | +0.8%
Random, light and view | +16.0% | −0.5%
Random, offset and particles | +25.8% | −2.7%
Random, mixed | +22.1% | −3.1%
Sequential, mixed | +47.4% | −1.7%
Random, speed and three shared predicates | +42.4% | +43.3%

Mixed combines both renderer groups with the ID, tool and replacement
flags. On the largest blocks the direct trial's mixed reads ranged
from 2.5% to 0.9% faster than stock. Reading speed and the shared
predicates together was slower in every round in both distributions.
Those calls matter for interactions, redstone and world updates.
These timings do not measure FPS.

Keep this private. Before selecting a layout, measure the number of
actual records with a separate diagnostic, then compare lighting, chunk
rebuilds, interactions, saves, reload, physical footprint and frame
times after #3750. Use the same route and renderer. No .9 default
changed. The private patch and logs are in work/meshtraits/evidence.zip.
Run `python3 -B verify.py` after extraction. REPLAY lists the inputs,
the guard checks and the commands for fresh runs.

### Keeping Predicates on the State

**Test the private two-byte layout before sharing predicate records.**
In the .9 replay both approaches measured 112 bytes per state. Sharing
suffocation, post-processing and instrument data also needed a 24-byte
record per run. The two-byte approach leaves every predicate, destroy
speed, light, offset, air and occlusion on the state. One byte holds lava,
liquid and the nullable piston reaction before the map-color callback.
The other holds the tool, particle and replacement flags and a nullable
note instrument after the callback. No enum ordinal is saved to disk.

The .9 audit checked 193,578 mod class entries. It found no direct reads
of the replaced fields through BlockStateBase or BlockState by those mods.
The separate NeoForge scan **did** find the outer air reader. The final
replays require that field. The earlier packed run without it is invalid.
Access transformers, coremods, indirect reflection and later mixins still
require review. Two Alloyed access rules target fields of the instrument
enum. The fixture uses the 23 declared constant names, without loading
the sound registry. Check actual pack instruments before promotion.

The 34-hook .9 replay exercised all seven getters before and after a
callback that changed the source properties. Each of 4,608 combinations
ran with slots on and off. Only the constructor and seven getter names
changed. Both versions rejected 13 altered constructors, six field changes
and a field collision. Mock profile and version checks ran separately.

#### Allocation and Read Costs

The [census](#full-census-replay) used 2,405,090 states, 2,404,646 open
property wrappers, slots off and a fixed 600 MiB heap. Two runs per layout
reversed the order. Compared with stock, the packed layout reduced heap
growth by **36.74 MiB** and macOS physical growth by **36.32 MiB**.
The absolute process difference after collection was 38.23 MiB. Varying
the inputs at every state still saved 36.74 MiB of heap in a stress run.
These figures exclude rendering, the game registries and most classes.
With deferred views the packed state measures 120 bytes, halving the
shallow saving before wrapper costs. Slots subtract eight bytes in either
case and can add private cache rows.

The table uses separate loops for each workload, a stratified sample
across all 51,697 blocks, and the same 262,144 accesses per layout.
Each result is median paired thread CPU change from stock across 24
rounds in two tiered JVMs. Positive values mean slower. Both private
versions pack identical fields. The mask variant returns a zero or one
integer for each boolean at the JVM level.

| Reads | Boolean Helpers | Integer Masks |
|---|---:|---:|
| Mixed renderer, 512-state palette | −1.2% | +0.4% |
| Mixed renderer, shuffled | −4.6% | −0.2% |
| Mixed renderer, sequential | −4.5% | −1.5% |
| Shuffled speed and three predicates | +1.8% | +0.4% |
| Shuffled speed and tool | +3.7% | +3.7% |
| Shuffled note instrument | +21.7% | +25.7% |
| Shuffled lava, liquid and piston | +40.4% | +34.1% |

The shuffled lava, liquid and piston loop took 1.96 ms stock, 2.79 ms
with booleans and 2.61 ms with masks. Instrument reads took 1.37, 1.71
and 1.61 ms respectively. Treat these as possible costs even though the
mixed renderer loops usually improved. The original shared-record trial
kept renderer, mining and conductor reads direct but cost 18.50 MiB of
extra heap when adjacent states always needed different records.

Keep these alternatives private. Verify terrain particles, redstone,
tool requirements, piston overrides, liquids, replacement, note blocks,
reload, server join, physical memory and frame-time tails after #3750.
The private #3709 archive `work/hot9/evidence.zip` contains `flags.patch`,
`mask.patch`, `direct.patch` and the separate `occupancy.patch` for
counting partial record runs. The latter was checked through JFR and
the reader with controlled frames. Its projections apply to the two
partial layouts on Java 21 only. None of these savings can be added
to the full-trait estimate.

### Keeping Tool and Piston Reads Direct

For a future trial that prioritizes frame times, test the note instrument
alone first. Leave all three private #3709 alternatives off today. They
replace one another and the earlier trait layouts. No setting in published
.9 enables them. The Java 21 comparison used the same 34 state hooks and
census as the [two-byte comparison](#keeping-predicates-on-the-state).

| Private alternative | State | With slots | Heap growth saved, MiB | Main tradeoff |
|---|---:|---:|---:|---|
| Lookup by packed byte | 112 B | 104 B | 36.74 | Less decoding work, extra array load |
| Pack just five booleans | 120 B | 112 B | 18.38 | Direct enum reads, slower tool checks |
| Note instrument alone | 120 B | 112 B | 18.38 | One changed getter, slower instrument reads |

The heap columns use slots off with 2,405,090 synthetic states and
2,404,646 open property wrappers. Turning on deferred views raised each
trial's shallow size by eight bytes, erasing the smaller layouts' advantage
when all maps are opened. Each memory comparison used two JVMs per
layout in opposite orders. For the note-only patch, median physical growth
fell from 316.90 to 292.53 MiB. Stock grew by 327.60 MiB in the separate
lookup comparison despite identical median heap growth. Use the heap and
field measurements to compare layouts. These are isolated processes.

The note-only patch replaces the private final reference with a byte
at its original assignment after the color callback. Zero means null.
The getter returns the exact enum member. No code is serialized. In a
fresh VM, null encoding and decoding did not initialize the instrument
enum, its lookup array, SoundEvents or the outer StateTraits class.
The transformed methods matched stock instruction traces except for
the constructor and instrument getter. Ten modified inputs were rejected.
Each layout preserved all seven results before and after input mutation
in 4,608 combinations with slots on and off using the stand-in enum.
The separate selection check read the pinned enum definition.

Across 819 archives with 193,578 mod class entries plus the merged
NeoForge jar, three classes directly referenced that getter in their
constant pools. They were NoteBlock, Zeta's BlockUtils and Exilecraft's
MiningPerks for Hollow Knock. This does not establish frequency or
exclude indirect calls, field access through reflection or later rewrites.

Each timing set rotated stock, the previous packed layout and two new
layouts across 24 measured rounds in two tiered JVMs. Each round used
262,144 accesses. The two sets ran separately. Values are median paired
CPU changes versus the same round's stock, with positive values slower.

| Shuffled access | Packed A | Lookup A | Booleans A | Packed B | Note B | Booleans B |
|---|---:|---:|---:|---:|---:|---:|
| Mixed renderer and interaction | −3.5% | −3.3% | −3.5% | −2.8% | −0.6% | −4.1% |
| Destroy speed and tool | +7.6% | +8.6% | +8.3% | +14.1% | −0.4% | +7.9% |
| Lava, liquid and piston | +48.1% | +15.3% | −0.7% | +62.8% | +2.1% | +2.0% |
| Instrument ordinal | +53.1% | +38.2% | −0.1% | +59.4% | +68.2% | +2.1% |
| Instrument identity | — | — | — | +61.2% | +60.6% | +0.3% |

In set B the note-only version took 2.254 → 3.591 ms for the full
shuffled identity loop and lost every pair. This tests only the BASEDRUM
comparison. The mixed test split 12/24, and the separate offset and
particle loop was 4.3% slower in the median. The fixture cannot establish
an FPS gain. Before use check actual loader ordering, note placement
and sound, Hollow Knock, reload, rejoin, physical memory and frame-time
tails on the same route after #3750. Keep the control if performance drops.

Private evidence and independent patches are in
`work/lookup9/evidence.zip`. Run `python3 -B verify.py` after extraction.

### Measuring state cache occupancy

Run separately from frame comparisons on an operator-approved build containing
the probe. The published .8 package predates this diagnostic. Give the existing
private frame/state recorder one extra JVM option,
`-Dexilecraft.diagnostic.stateOccupancy=true`. Use normal title, play, travel,
pack reload and rejoin intervals. Keep each scene stable long enough for several
sweeps. Remove the option for timing. No second observer or forced GC is needed.
After the recording closes, run from the checkout with Java 21.

```sh
~/.local/bin/agent-check --gib 1 -- python3 -B tools/perf/state_occupancy.py "$EVIDENCE/play.jfr"
python3 -B tools/perf/test_state_occupancy.py
```

The probe visits at most 4,096 state IDs per recorded frame. At 2,405,090 states
one pass spans 588 frames, about ten seconds at 60 FPS. It emits one
`exilecraft.StateOccupancy` event per complete pass. A gap, scene change, visit
change or size change restarts the pass. The reader checks frame coverage,
world, visit and diagnostic flags. Inspect allFocused and allAlive before using
a sweep. Measurements span time. Collection and cache changes can occur within
a pass, even without a scene change. Discard passes overlapping transitions.
A missing field, denied lookup or registry hole stops sampling for that launch.
Keep the normal module access rules. Missing observations give no estimate.

* **present** counts states with a soft model reference whose referent had
  not cleared at observation. **cleared** counts empty reference objects that
  still occupy the field. The reader uses `refersTo(null)`, never `get()`.
  Several states may refer to the same model. No models are loaded or retained
  by the scan. Neither count measures distinct models, faces or texture bytes.
* **framed**, **custom** and **full** count non-null frame caches, nonstandard
  face arrays and the canonical full-block array. **needsRow** counts the union
  of all model references, frame caches and custom faces. With the slot trial
  active, **privateRows** counts actual rows other than the two shared defaults.
  **slotEstimateBytes** uses privateRows for the current packed layout and
  needsRow as a projection for stock. Negative values indicate a cost.
* **traitRuns** counts adjacent identity runs within batches. Shared snapshots
  crossing a batch boundary or recurring later are counted again. Under stable
  registry contents, **traitEstimateFloorBytes** uses this upper bound on
  snapshot count for a conservative full-trait layout estimate. It is absent
  as a number without the full layout. The reader subtracts 48 bytes per run
  from 40 bytes per state, or 32 with compact headers or deferred views.
* **directViews** counts states using the FerriteCore direct path. The subset
  **unopenedViews** has no materialized property map at observation. The probe
  reads the fields without calling the map getter. **unopenedViewBytes**
  projects 16 bytes for each such wrapper avoided. A later getter can open it.
  A disabled or absent view trial gives no byte estimate.

**headerBytes** comes from the diagnostic VM settings on Java 21 and 25.
**headerSource** marks the ordinary Java 21 layout as assumed for legacy
recordings. Unsupported layouts retain counts with null byte estimates.
The reader rejects inconsistent markers and changing layouts. All projections
use the [offline sizes](#runtime-object-sizes) and exclude class and static
overhead. Measure physical footprint separately.

The offline checks use the normal JFR settings, interrupted sequences, an
instrumented reference whose getter fails the test, a 2,405,090-visit synthetic
sweep and an actual transformed cache fixture. Confirm private field access,
coverage and the mixin layout in a live diagnostic before using the projections.

## Sharing registration factory classes

Each registration keeps its key, order and distinct supplier. Up to 96 sites share
one generated supplier class. Each instance captures an index. A local switch
invokes the same private method on every request. This avoids class generation
without delaying registration, caching a game object or adding a render hook.

The original client trial covers item and block suppliers. The extension adds
1,916 callbacks in 52 classes across 25 mods, including 436 entity types,
378 particles, 261 block entity types and 166 component types. These extra
groups require the exact DeferredRegister.register(String, Supplier) overload,
DeferredHolder return and a pinned result descriptor for the private method.
All groups require the mod and NeoForge versions, expected site count, literal
keys and adjacent capture-free lambdas with unique local synthetic bodies.
Computed keys, constructor references and other overloads stay untouched.
A count or body mismatch skips the owner before editing. Keep this off by default.

### Comparing the published .8 client

Run with Java 21 and the installed .7 Compact archive as GAME. NIGHTLY8_DIR
contains the published client manifest.json (SHA-256 starting 69531844ea99)
and Nightly.mrpack. The check verifies the packaged core against the manifest,
loads its plugin, marker and helper for both published arms and verifies every
selected input against both its pack pin and the .8 client manifest.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-registry-suppliers.sh "$GAME" "$NIGHTLY8_DIR"
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-registry-suppliers.sh "$GAME"
```

The .8 comparison uses the same 16,694 callbacks from 141 classes in 72 archives
in each arm. The .7 control includes three additional registration classes from
Burnt Dynamic Trees, Create Gunsmithing and Nuclear Science. Their 921 sites are
absent from **all** .8 arms. No test alters the manifest or a managed install.

| .8 replay, Compact / Standard | Published off | Published on | Expanded on |
|---|---:|---:|---:|
| Rewritten sites | 0 | 14,778 | 16,694 |
| Supplier classes | 16,694 | 2,114 | 252 |
| Metaspace growth through 32 passes, MiB | 30.01 | 9.41 | 6.80 |
| Heap growth after collection, MiB | 9.54 / 8.98 | 4.16 | 3.21 |
| Linking thread allocation, MiB | 128.54 | 19.64 | 5.34 |
| Link CPU, ms | 806 / 672 | 160 / 161 | 116 / 102 |
| First calls CPU, ms | 32.2 / 28.2 | 23.5 / 23.9 | 23.1 / 22.6 |
| Passes 3–32 median CPU, ms | 3.73 / 2.38 | 2.13 / 2.37 | 1.96 / 1.82 |

The expansion saved **2.61 MiB of Metaspace** and **0.95 MiB of post-GC heap**
over the published opt-in trial. Against the off control the respective differences
were 23.21 MiB and 5.76–6.33 MiB. Each arm retained 267,104 shallow bytes of
suppliers. The heap delta includes linkage and the test harness. Allocation
includes temporary objects. These measurements overlap earlier trials.
The full .7 control went from 17,615 to 263 supplier classes in 144 owners
across 75 archives. The block entity, entity and structure piece replays passed
separately. Their target classes and dependencies can overlap.

The check uses a mock mod list and real Mixin transformations. ASM verifies the
initializers and generated methods. Restoring just the supplier expressions must
recover the original instruction traces. A separate loader replays the linkage,
replacing registration and constructor bodies with observable callbacks. Checks
cover keys, order, identity, late invocation, repeat calls, exceptions, eight
target mutations, version mismatches and profile gates. Each arm uses a fresh
single-processor C1 JVM, reversing order on Standard. Both GC samples retain
the fixture inputs. The timed region excludes transformation and real construction.

An earlier unbounded switch cost 199–202 ms on the second pass. Keep the group
limit and test first use. Before enabling, compare registry and sync IDs, recipes,
tabs, world generation, particles, spawns, server joins, startup, GC, frame times
and physical footprint on the release JDK. These checks establish neither FPS nor
whole-process memory savings.

### Mixed Registry Suppliers

Private #3709 trial against the .9 client. Keep the existing option and
this extension off by default. The patch shares a supplier class across
up to 96 local callbacks with different result types. Registration still
happens in order. Each switch arm calls the original private static body
with its original return descriptor. Only the shared supplier uses the
erased Object result, so linking the factory need not resolve each result
type. No game object is cached and no render hook is added.

The scan checked 193,578 class entries across all 435 root archives and
384 nested occurrences. It inspected 82,578 lambda sites in static
initializers. Eligible additions require a top-level archive, matching
mod ID and version in both launch logs, a non-interface owner outside the
existing list and at least eight matching sites. They use literal names,
capture-free local lambdas and the exact NeoForge register overload on
DeferredRegister, Items or Blocks. Source line markers stay in place.
The scan excludes interface owners, including 12 callbacks on NeoVitae's
SentientEntityEffect. Those registrations stay unchanged.

The patch covers **2,548 more sites** in 111 classes across 52 mods.
Of those, 51 classes mix return types. The new groups use 117 supplier classes.
Compare all arms on the same 19,242 sites including the 16,694 already
eligible for the published option.

| .9 Replay, Compact / Standard | Published Off | Published On | With Private Extension |
|---|---:|---:|---:|
| Supplier classes | 19,242 | 2,800 | 369 |
| Metaspace growth after calls, MiB | 34.51 | 11.30 | 7.92 |
| Heap growth after GC, MiB | 11.59 | 3.03 / 3.36 | 3.86 |
| Linking thread allocation, MiB | 146.63 | 23.81 | 4.86 |
| Link CPU, ms | 673 / 563 | 187 / 122 | 74 / 80 |
| First calls CPU, ms | 34.36 / 26.68 | 27.89 / 23.68 | 22.41 / 23.55 |
| Passes 3–32 median CPU, ms | 3.72 / 3.16 | 3.03 / 2.70 | 2.60 / 3.07 |

**Test the published option first.** Adding the private extension
avoided 2,431 generated classes, 3.38 MiB of Metaspace growth and
18.95 MiB of allocation over the published option. Post-GC heap growth
was 0.49–0.83 MiB higher. The 19,242 suppliers themselves occupied
307,872 shallow bytes in every arm. Repeat CPU moved in opposite
directions. These figures cannot establish FPS or process savings.

A separate loader probe used the 386 distinct result names of the
additional sites with stand-in classes. The published option loaded
all 386 at registration, the extension zero, and the extension with
its flag off all 386. All three resolved every type by the first pass.
Other game paths can load these types earlier. This is a timing shift
and gives no permanent reduction in result classes.

The test used the .9 client plugin with a fixture mod list. It checked
exact instruction traces after undoing the supplier substitutions,
bytecode validity, version and profile gates, eight mutations per
transformed owner, original keys, ordering, supplier identity, return
types, repeated calls and a thrown exception’s identity. Registration
writes and game construction used stand-ins. Each timing arm ran in a fresh
single-core Java 21 C1 JVM with the same 388 result types preloaded.
For 11 owners the comparison needed a control pass through Mixin’s
frame writer on the unchanged input to match recomputed stack maps.
Timing excludes transformation. Heap deltas include the harness.

Reproduce from the private `work/reg9/evidence.zip` with the matched
release files and paths in `inputs`. Run `refresh.sh` then `all.sh` in
the shared queue. The archive includes the private `mixed.patch`,
`selected.tsv`, scan and replay sources, rejected attempts and logs.
The trial requires NeoForge 21.1.267, the published `registrySuppliers`
option and the additional `exilecraft.experiment.mixedSuppliers` flag.
Standard also requires `exilecraft.experiment.shared`. Before considering
promotion, compare registry keys and IDs, client and server sync,
first-use stalls, GC, rejoin, reload, frame times and physical memory
with the actual loader. No profile or release inputs changed.

### Registrate Builder Callbacks

Private #3709 experiment in `work/registrate/builder-callbacks.patch`, outside .9.
The published .8 manifest scan covered 435 pinned client jars and 222 embedded
jar entries, including duplicates. All eight Registrate copies matched
`MC1.21-1.3.0+67` byte for byte. Its normal registration path can skip storing
data generators after Java has already linked the callbacks. Add-ons can override
those methods, so the patch preserves the calls and all their arguments.

Across 44 initializers in 24 mods, 2,052 capture-free callbacks share 86 generated
classes. Each callback keeps its own instance and invokes its original static
method via a typed switch. These include 344 blockstate and 169 model callbacks.
This avoids creating classes at registration without moving model baking into
gameplay. It does not reduce the number of block states, models or renderers.
The 271 renderer suppliers target client setup in the stock library. Five sites
inside loops stay unchanged to preserve reuse across iterations.

The isolated Java 21 replay used the original bootstrap signatures and generated
factories with reporting stubs for the target bodies. Each row covers two
pairs in opposite order. Both arms started with parsed class trees. The trial
includes the transformer, dispatch methods and factory linkage. Neither arm
includes the full loader, game data or Mixin pipeline.

| JVM | Less Metaspace at registration | Less after 32 calls per site | Setup CPU, stock → trial | Warm CPU per 2,052 calls, stock → trial |
|---|---:|---:|---:|---:|
| Tiered | 2.78 MiB | 2.14 MiB | 97–153 → 71–96 ms | 0.248–0.364 → 0.371–0.591 ms |
| C1 | 2.68 MiB | 2.77 MiB | 72–75 → 54–57 ms | 0.220–0.227 → 0.287–0.300 ms |

Every arm checked target order, identity, arguments, results, exceptions and
2,139 invalid argument casts. Separate offline weaves verified original
instructions after restoring the sites, 352 rejection cases and the three
pilot mixins from Azimuth, Railways and Sable on two Create classes. MixinExtras
renumbered bridges. The comparison matched definitions and references by
ordinal and checked their bodies. A changed callback class or stack trace can
still affect custom code, and repeated dispatch took more CPU in this fixture.

Before integration, recheck the library bytes separately because Registrate
is a game library. The client gate checks NeoForge 21.1.267, Create 6.0.10,
owner versions, site layouts and the private `builderCallbacks` switch. After
#3750, compare both profiles with identical settings, registrations, scene,
resource reloads, block and item visuals, first use, frame times and physical
footprint. These figures give no whole-process or FPS credit.

### Event Subscriber Classes

**Count distinct handler methods.** The .8 Light log lists 1,901 automatic class
scans but only 1,896 distinct owners. Four classes repeat on the game bus.
Rocketnautics' JetpackItem repeats a game tick subscription and registers a
capability handler on two mod buses. Keep the registrations. The bus 8.0.5
factory caches constructors by reflected method. It defines a hidden class
on a cache miss. An extra subscription does not imply another hidden class,
and a class can declare several subscribed methods.

The [expanded .8 scan](mod-costs.md#published-8-coverage) matched 1,592
owners on unchanged providers. It recovered two Mortaar classes in Chalk
but excluded two previously matched MidnightLib classes with differing
bytes. Of the 1,592 owners, 941 used the game bus, 603 used a mod bus
and 48 routed individual handlers. Comparing each class in seven changed
Exilecraft archives recovered another 282 byte-identical owners. Exclude
three changed definitions, six conflicts and 13 missing owners, including
platform code. This comparison omits manual registrations and consumer
lambdas.

The private replay in `work/buscheck/evidence.zip` uses Java 21, Serial GC
and bus 8.0.5. It recreates the signatures, routing, access and priority
of 4,257 static handlers on 1,874 owners for 344 event types. It skips one
ineligible signature. A shared listener stores a typed method handle per
registration. A disposable classpath redirect changes one factory call.
The mod-only arm shares 1,500 handlers. The combined arm also shares 2,757
game handlers. Stand-in classes and events isolate dispatch from gameplay.

Each fresh process constructs both sets of listeners, runs a first pass
and 15 further passes, then repeats each bus in batches of 32, with six
warmup and 15 timed batches. The table reports the median increase from
before registration across two processes per arm in forward and reverse
order. Heap readings follow two explicit collections. The last columns
give the range across the two process medians of caller CPU microseconds
per full pass. These passes call the underlying callbacks directly and
give equal weight to every handler. Real event frequencies differ.

| JVM | Shared listeners | Classes loaded at setup | Setup metadata MiB | Setup heap MiB | Final metadata MiB | Final heap MiB | Game µs | Mod µs |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| Tiered | None | 4,259 | 6.41 | 3.66 | 23.47 | 4.81 | 2,223–3,435 | 858–1,649 |
| Tiered | Mod | 2,758 | 4.19 | 2.93 | 20.59 | 4.08 | 2,380–3,577 | 921–1,790 |
| Tiered | Both | 1 | 0.10 | 1.59 | 15.22 | 2.89 | 2,768–2,891 | 1,002–1,209 |
| C1 | None | 4,258 | 6.21 | 3.66 | 15.04 | 4.96 | 119–146 | 63–66 |
| C1 | Mod | 2,758 | 4.02 | 2.93 | 12.76 | 4.24 | 131–170 | 192–199 |
| C1 | Both | 1 | 0.00 | 1.59 | 8.55 | 2.89 | 379–458 | 148–208 |

With tiered compilation, sharing both buses saved **8.25 MiB of Metaspace
and 1.92 MiB of heap** after warmup. The game dispatch ranges overlap.
Limiting compilation to C1 increased game dispatch CPU to 3.15 times stock
with both buses shared. Even the mod-only arm took 3.04 times stock CPU
on the mod events in C1. These ratios compare the two-process medians.

Checks cover event and target identity, access flags, priority, duplicate
registration, wrong event types and thrown exception identity. A separate
cancellable event and instance listener exercise the original wrapper.
The fixture supplies the mod-event marker from log routing. It does not
test module access, class initialization, all loader paths or real bodies.

**Leave the factory unchanged.** A hidden adapter can be avoided here, but
the savings are small against the process gap. CPU varied on this shared
Mac. The classpath redirect is not a deployable loader patch. Do not
extrapolate these timings to FPS or add these figures to the state replay.

### Retained Mixin Methods

**Keep the global cache intact.** The [earlier server audit](memory-budget.md)
forced target classes to load, including a client-only dependency. Mixin
0.8.7 keeps another source of heap use. Each `MixinInfo.State` retains the
original ASM tree even after releasing its validation copy. It visits the
original again to produce independent copies for target transformations.
Reclaiming part of that tree would save Java heap. It would leave the
loaded classes and JVM Metaspace in place.

The Light pilot recorded 6,286 applications of 6,146 distinct config and
mixin pairs. Checking the [published .8 archives](mod-costs.md#published-8-coverage)
matched 5,329 pairs in 299 unchanged providers, covering 5,434 applications.
Exclude 624 on changed providers, 186 with multiple matches and seven absent.
Only 35 matched pairs appeared more than once. These counts omit other
inspection calls, unused registrations and future reloads.

The private replay in `work/mixinmeta/evidence.zip` constructs the pinned
State and ClassInfo from each source definition with an offline service.
It uses no game classes, live mixin configs or plugins. It creates the
validation copy, invokes `complete` and requests the recorded number of
copies per source in catalog order. The outer mixin owner is null.
Tests compare serialized bytes and ASM text traces before and after
mutating one returned copy, check ClassInfo identity and repeat reads with
both regular and expanded stack frames. They exercise the source files
before loader transformations. Real plugin edits, class loading order and
thread safety remain untested.

**Whole trees.** An isolated classpath patch serialized each original
after its first post-validation copy and decoded it again on later reads.
All 5,329 sources passed both checks. Across eight Java 21 processes it
saved 56.11–59.09 MiB after repeated reads. Caller CPU for the first pass
increased by 156–174 ms, and repeated passes took 3.42–3.43 times stock
CPU. Exclude this approach from the release.

**Method lists.** Two further replays leave the loader unchanged. After
the first pass, a single sweep replaces plain method lists on the source
trees with serialized data. The first later read restores the full list
and releases the payload. Both variants packed 5,315 of 5,329 sources
and passed the same equivalence checks. The second keeps the method name
and descriptor strings and trims new array lists on restoration. Neither
runs a scan on the render loop.

The table compares post-collection heap against stock at the same stage.
Positive numbers mean less heap. The partial read requests every tenth
source (533 total). The final read includes all sources again. Each row
uses the median difference between two fresh processes per arm in
opposite order. All replays used Serial GC, one active processor, a 384 MiB
heap limit and three explicit collections per heap reading.

| Method Lists | Stack Frames | After Sweep MiB | After 533 Reads MiB | After All Reads MiB |
|---|---|---:|---:|---:|
| Plain | Regular | 53.07 | 48.58 | −4.18 |
| Plain | Expanded | 56.04 | 51.36 | −4.30 |
| Reused strings and trimmed lists | Regular | 52.82 | 48.53 | −2.10 |
| Reused strings and trimmed lists | Expanded | 55.79 | 51.31 | −2.22 |

The revised sweep consumed 109–125 ms of caller CPU and allocated
97–117 MiB during the pass. Reading 533 sources cost an extra 12–13 ms in
total. In the subsequent full pass the extra cost was 54–55 ms. Even
after three further passes, warm allocation matched stock but median
CPU over seven passes ranged from 1.02 to 1.72 times stock across the
two frame modes. The timings come from a shared machine.

**Keep both variants private.** The savings depend on how often the loader
rereads applied mixins. Reopening the entire set erases the gain and leaves
a small heap penalty. Do not mutate live method lists without verifying
exclusive access and compatibility with transformed classes. Before any
loader integration, measure actual repeat reads and when they happen,
then compare first-use latency, reloads, frame times and physical memory
in both profiles after #3750. No FPS or process savings are established.

### Restoring Mixin Methods on Reuse

**Keep this patch private.** The .9 offline replay tests whether the loader
can defer rebuilding method trees until another copy is requested.
It avoids sweeping all sources at once. It changes neither the number of
defined classes nor the game's block or model inventory.

The .9 Exile Lens control with no omissions logged 7,394 applications of
7,241 distinct configuration and mixin pairs. Checking 435 top-level and
384 nested archives against the inventory matched 7,210 sources, including
189 with identical copies. Exclude 29 conflicting pairs and two missing.
The 7,363 matched lines contained 153 repeat applications across 62
sources. The first use of 6,447 sources preceded block atlas creation.
Another 194 first appeared before integrated server startup, 291 before
login and 278 afterwards. Internal inspections can go unlogged.

The per-archive table in `work/restore9/evidence.zip` covers all 435
top-level files and groups embedded jars with their parent. Of 7,210
sources, 7,022 resolve to a single top-level archive across 311 files.
Keep the remaining 188 in a shared bucket. Exile Core supplied 584,
including 31 first seen after login. Sable supplied 455, including 44
first seen after login. Check these late copies during play. A zero
count means no unique match on this route. Counts do not measure RAM.

The private overlay checks the digest of Mixin 0.8.7's `MixinInfo.State`.
After `complete` clears its validation copy, the next successful copy packs
plain method lists once. A later access restores an ordinary list and
drops its byte array. Copies of a given source are synchronized. The
bounded version skips sources above 256 instruction list entries.
Both leave the class node, fields and ClassInfo objects in place.

The [offline fixture](#retained-mixin-methods) constructs all states
before replaying applications in log order. Both stack frame modes passed
byte and ASM trace comparisons for all matched sources with the uncapped
patch, including a mutated result and two further copies. Four callers
also made 30 copies each of one source. The replay checks work counts
across all three arms. It omits full validation, actual loader and plugin
edits, outside references to method nodes and module boundaries.

The table gives median heap savings relative to stock in MiB.
Each of 12 Java 21 processes subtracts its starting heap before State
construction. All retain the original input bytes, use Serial GC with
a 448 MiB maximum and one active processor, and collect three times per
reading. Each frame mode runs twice per arm in opposite orders. After
the trace, the test rereads every tenth source (721), then every source.
The last column follows another full copy pass and ten warmup and timing
passes after restoration. Negative values mean more retained heap.

| Stack Frames | Method Packing | After Trace | After 721 Reads | After Warm Full Reads |
|---|---|---:|---:|---:|
| Regular | Uncapped | 69.88 | 62.63 | −2.89 |
| Regular | Capped | 46.26 | 41.50 | −2.28 |
| Expanded | Uncapped | 73.98 | 66.32 | −4.10 |
| Expanded | Capped | 48.90 | 43.87 | −2.42 |

The uncapped patch packed 7,190 sources and reopened 62 during the trace.
It added 160–267 ms of caller CPU and 130–156 MiB of allocations across
the trace. The cap packed 6,781, reopened 59 and still added 145–205 ms
and 103–120 MiB. Among the 279 calls after login, median p99 caller time
was 39–48 µs for stock, 153–193 µs uncapped and 84–133 µs capped across
the two frame modes. Each p99 includes clock overhead. On warmed full
passes, CPU was 1.26–1.94 times stock uncapped and 1.05–1.38 times stock
capped across individual pairs. Timing varied on the busy Mac.

Both approaches lost their heap benefit when reread in full. The first
full read left 2.29–3.04 MiB more heap than stock. The next pass briefly
showed an unexplained 17.22–17.97 MiB excess before the warm readings
above. Warm allocation per pass matched stock. Recheck actual source
reads, plugin access and
loader compatibility before considering integration. No process, FPS or
Metaspace reduction is established. Leave the loader unchanged for .10.

### Class Lists During Mod Discovery

FML 4.0.45 keeps each file's scan results accessible through ModFile and
ModList. The records contain ASM types, annotations and interface sets.
They describe classes without loading them into the game. Deferring a
record therefore saves heap independently of JVM class loading.

The private #3709 survey checked 189,512 class files across all 435
published .8 client jars and 282 embedded archives. It also checked
NeoForge 21.1.267 and the pinned FML loader. Within the client jars, 21
methods in 18 providers referenced getAllScanData. Only Twilight Forest's
ListInjector directly referenced ModFileScanData.getClasses. Its bean
context gets the owning file's scan result. The injector filters by
package before loading classes. The experiment leaves its class selection
and initialization alone. Static references include optional jars and
method handles. They cannot rule out reflection or runtime transformations.

The replay used published bytes with the Light pilot's 418 active and
17 parked paths. The pilot and publication have 426 matching jar digests.
The replay included top-level classes outside META-INF, excluding module
descriptors. Nested providers were checked for calls and excluded from
heap measurements because actual dependency selection was unavailable.
This left 138,144 class records in 403 nonempty jars and 132,596 annotation
records. There were 105,337 classes with no interfaces. The replay checked
the scanner output of each input against a compact fixture without method
bodies, including 3,161 comparisons requiring a deeper value check.

**Private loader patch.** Collect annotations immediately, pooling equal
annotation types, parents, single interfaces and member names per file.
Keep annotation payload maps independent. Store class type, parent and
interfaces in an ordered array. Preserve multi-interface sets verbatim.
On first access, create the ordinary mutable LinkedHashSet of records,
restore separate empty and singleton interface sets, and release the
array. Synchronize that first access and publish through a volatile field.
Retain no cross-file pool. The ordinary annotation path needs no lock.

The candidate checks the exact scanner class digest. A small classpath
test ran the actual scanner before and after patching with a file provider
that enumerated the same input twice. A separate replay used FML's visitor
and the patched collector for every fixture class. It checked record and
annotation order, types, member names, nested payloads, duplicate handling
and reference identity between each annotation and its class. Additional
cases covered four concurrent readers, mutations, colliding interface
names, Unicode and a missing parent.

A first prototype copied the results after scanning. It cost an extra
189 ms of setup CPU in a Java 21.0.11 replay without string deduplication.
For the revised version, four fresh Minecraft Java 21.0.13.1 processes
used G1, string deduplication, C1, one active processor and a 128 to
512 MiB heap. The order was control, trial, trial, control. The table
shows median thread CPU in milliseconds per operation across two runs.

| Operation | Original | During Scan |
|---|---:|---:|
| Visit fixture classes and collect records | 929 | 968 |
| Walk annotations after warmup | 29.94 | 30.89 |
| Open Twilight Forest's 1,943 records | 0.009 | 1.20 |
| Open and walk every tenth file | 8.57 | 19.83 |
| Walk all files, opening the remainder | 52.65 | 97.74 |
| Repeat full walk, median of five | 44.10 | 46.52 |

The first access figure covers obtaining the set. It excludes bean
creation and Class.forName. All timings exclude file discovery and
explicit collections. The two prototypes used different JVM settings.
Use only within-run comparisons.

**Physical Footprint on the Mac**

Eight further processes released the input bytes, forced collections
and paused for five OS readings per stage. Each series used two pairs
with reversed order. The first stage below opens only Twilight Forest's
class list, leaving 136,201 records deferred. At the second stage every
class list is open. All figures are MiB. The heap and physical columns
show original minus trial for each pair. Positive numbers favor the patch.

| Minimum and Maximum Heap | Lists Open | Heap Saved | Committed Heap Saved | Physical Footprint Saved |
|---|---|---:|---:|---:|
| 512 and 512 | Twilight Forest | 36.66, 36.66 | 0, 0 | 0.20, 2.42 |
| 512 and 512 | All | 14.44, 14.45 | 0, 0 | −1.30, 0.14 |
| 128 and 512 | Twilight Forest | 34.50, 34.37 | 117, 117 | 120.36, 123.52 |
| 128 and 512 | All | 12.33, 12.36 | 117, 117 | 118.55, 120.95 |

When G1 could shrink, its commitment after explicit collections fell from
344 to 227 MiB. The original processes already used 7 to 9 MiB more
physical memory at the input stage. The size of this effect depends on
collection timing and heap sizing. No additional mod classes were
loaded in either fixture. The class counts matched at the Twilight Forest
stage and differed by two after opening all lists.

Four control processes with the 128 to 512 MiB limits ran without
forcing any collection. With only Twilight Forest's list open, the
two pairs used **62.44 and 61.03 MiB less physical memory**. Their
starting differences were +4.78 and −25.94 MiB. Next the test allocated
1 GiB cumulatively in 8 KiB arrays, keeping the latest 128 in a ring.
After this synthetic workload, the footprint differences grew to 156.00
and 163.97 MiB alongside 153 and 160 MiB less committed heap. **Peak**
footprint through the full test fell by just **23.27 and 30.98 MiB**.
Uncollected heap readings changed sign across pairs. None of the larger
commitment changes can be treated as bytes removed from the live records.
The pilot's median committed game heap was 4 GiB during focused play.
Do not subtract these figures from its measured footprint.

**Keep the patch private.** An ordinary game mixin would arrive too late for
this scanner. The experiment returns a subclass of ModFileScanData and
shares immutable values. Check exact-class and identity assumptions, early
loader integration, duplicate and invalid entries, module boundaries,
dependencies and launcher rollback before considering a loader change.
Measure both profiles through startup, first use, reload and rejoin after
#3750. Verify real consumers, loaded classes, whole-process footprint,
GC pauses and frame times. The private source patch and tests are in
`work/scanheap/evidence.zip` under `fused/`. No runtime setting changed.

## Deferred block entity factories

The client trial `blockSuppliers` keeps 554 of 580 concrete block entity classes
unloaded at the end of an isolated registration replay. It saves **11.30–11.36 MiB**
of Metaspace at that point. After resolving every constructor the difference
shrinks to **0.85–0.88 MiB**. These are increments in used JVM class metadata.
Other game code can load the same classes early. The replay cannot predict total
process memory, world coverage or FPS.

Across 19 registration methods in 18 pinned mods, 609 supplier expressions
include 24 custom targets and five intermediate return types. Those 29 stay
unchanged. Five of the remaining 580 keep their original eager factories.
In preliminary tests, deferring everything in a smaller set of 520 led to
13.44 ms of thread CPU for one lookup. Keeping the boss spawner, crafting
machine, crystal assembler, pulverizer and enchanting Wixie cauldron eager
also links 20 Minetorio peers and one Ars Nouveau base class.

The other 575 factories use 20 shared lambda classes. Each site captures a
slot in its own instance. Groups of up to 96 use a direct switch to call the
original constructor with the supplied position and state. A cast to the
common BlockEntity type lets the verifier check the return without looking
up the concrete classes. The patch leaves the registry writes in place and
does no reflective lookup on the creation path. It checks the owner, version,
method, bootstrap, signatures, count and any required eager target before
rewriting. The flag is independent of `registrySuppliers`.

### Offline checks

Use Java 21, Python 3.11+, cached ModDev dependencies and the private .7
Compact installation as `$GAME`. Run sequentially from the checkout.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-block-suppliers.sh "$GAME"
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-block-suppliers.sh "$GAME" --cold
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-registry-suppliers.sh "$GAME"
```

Each mode checks archive hashes and applies the pinned Ars Nouveau access
rule for Entity.setRemoved to a temporary copy. A mock mod list exercises
the actual Mixin plugin, including disabled profiles and changed inputs.
The test verifies the transformed instructions, restores only the selected
expressions and compares the original registration traces. It then isolates
factory creation from mod setup. Class logs check which real classes load.
A separate probe resolves each real constructor handle twice without invoking it.
Finally, instrumented stand-ins exercise the extracted factories with 32 passes
and a throwing pass. All 19,140 calls per case check the argument identities,
constructor selection on successful calls and propagation of the same exception.

| One CPU, C1, stock → trial | Preloaded, forward | Cold, reverse |
|---|---:|---:|
| Concrete classes at registration | 580 → 26 | 580 → 26 |
| Factory classes | 580 → 25 | 580 → 25 |
| Registration Metaspace, MiB | 13.19 → 1.89 | 13.60 → 2.24 |
| After all lookups, MiB | 13.20 → 12.35 | 13.60 → 12.72 |
| Registration CPU, ms | 430.45 → 53.97 | 457.73 → 61.45 |
| Total first lookup CPU, ms | 0.98 → 350.26 | 1.11 → 324.11 |
| First lookup p95, ms | 0.002 → 1.673 | 0.002 → 1.693 |
| Slowest first lookup, ms | 0.320 → 5.827 | 0.371 → 4.772 |
| All repeat lookups, ms | 0.84 → 2.11 | 1.01 → 1.74 |
| First pass of 580 stand-ins, ms | 2.176 → 3.584 | 2.426 → 3.393 |
| Passes 3–32 median, ms | 0.163 → 0.172 | 0.166 → 0.166 |
| Passes 3–32 maximum, ms | 0.283 → 1.855 | 0.264 → 1.020 |

The forward run uses Compact gating and inspects the constructors of BlockPos,
BlockState and BlockEntity first. The reverse run uses Standard shared gating
and omits that preload. The modes test sensitivity to ordering. They cannot
isolate a profile effect. Registration omits transformation time. Class
logging adds overhead and the lookup probe differs from the direct game call.

Keep this off. First-use work may cluster when entering a machine-heavy chunk.
After #3750, compare with and without this flag on the same release and route.
Check registry IDs, saved NBT, placement, rendering, ticking, unloading, reload
and reconnect. Measure physical footprint and frame times on matched live
visits in both profiles. Collect class logs separately. Reject regressions in
first-chunk latency, FPS or frame pacing even if startup improves.

### Registrate Block Entity Factories

Keep this extension private under [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).
It saved around 4.7 MiB of Metaspace at registration. A burst of 16 first
lookups could cost over 11 ms more CPU in the isolated test. This makes it a
poor candidate for a player entering a machine room with little frame time
to spare. There is no measured process or FPS improvement.

The .9 survey covered 435 mod archives and 384 embedded archives. It found
521 Registrate factory sites, including 515 direct constructors in static
initializers. The experiment selected 403 sites in 18 owners with at least
five eligible sites and matching mod versions in both startup logs. Create
6.0.10 and these add-ons use a three-argument factory. Registrate
MC1.21-1.3.0+67 wraps it in a supplier that passes the type, position and
state through when creating the block entity. This extends the existing
two-argument rewrite without changing that call or caching a game object.

Deferring all 403 before other mixins saved 8.58–8.73 MiB at registration,
but one first link took 15.58 ms. Keep all 46 classes exceeding 2 ms in
either discovery order eager. Both .9 logs also show Sable 2.0.6 adding a
redstone contact to Create. A negative test caught a fallback that could
mistake a modified contact for the ordinary list. The final experiment
checks the contact field, verifies the ordered constructor names against
the corresponding digest and leaves the added factory eager.

The comparison below uses the actual Sable contact mixin in both arms.
Of 404 factory instances, 49 stay eager and 355 use 19 generated classes.
The fixture checked 13,332 calls per process with instrumented constructors,
including argument identity, fresh results, exceptions and target order.
It separately resolved all real constructor handles without initializing
the mod registries. Each column compares one pair of Java 21 C1 processes
with Serial GC and class logging. The reverse order omits the base-type
preload and uses Standard shared gating.

| Measurement | Forward | Reverse |
|---|---:|---:|
| Concrete classes linked at registration, stock → trial | 365 → 55 | 365 → 55 |
| Less Metaspace at registration | 4.70 MiB | 4.72 MiB |
| Less after every link | 0.45 MiB | 0.45 MiB |
| Maximum first lookup CPU, stock → trial | 0.35 → 1.84 ms | 0.28 → 1.90 ms |
| First 404 stand-in calls, stock → trial | 1.54 → 2.47 ms | 1.78 → 2.75 ms |

Two fresh shuffled orders without class logging checked sensitivity to
early links. In a second pair for each seed, the fixture also loaded the
81 targeted classes mentioned as mixin destinations in both stock logs.
This models early access elsewhere. The logs cannot establish that all
81 would load independently. The advantage then shrank to 3.76–3.77 MiB.
Peak summed thread CPU across 16 consecutive lookups was 8.81–10.41 ms
with these early links and 11.92–12.16 ms without, versus 0.35–0.48 ms
in the corresponding controls. These windows test clustered work. They
do not identify how many lookups a real frame contains.

Private evidence is in `work/class9/evidence.zip` beside `registrate.patch`
in the Dec 28 mod performance workspace. Run `python3 -B verify.py` in
an extracted copy. See `REPLAY` for the inputs and serial checks. Keep
`registrateFactories` out of .10. Before reconsidering it, check actual
class loads, Sable contacts and machine-heavy chunk timing through travel,
reload and rejoin, plus footprint and frame times on the same release.

## Deferred nonliving entity factories

The client trial `entitySuppliers` applies to 210 of 484 constructor sites
in eight pinned mods. Of 480 distinct target classes, 331 linked during the
isolated registration test. That left **149 unloaded**, saving 3.23–3.24 MiB
of used Metaspace. Linking everything reduced the difference to 0.22–0.24 MiB.
Other startup code could already have loaded these classes.

| Owner | Distinct classes selected | Still unloaded at registration in the private replay |
|---|---:|---:|
| Goety | 115 | 72 |
| Create Big Cannons | 20 | 20 |
| Ars Nouveau | 19 | 15 |
| Ice and Fire CE | 19 | 12 |
| Botania | 14 | 12 |
| The Factory Must Grow | 8 | 8 |
| Create Things and Misc | 7 | 7 |
| The Sift | 6 | 3 |

The [survey](#where-deferral-can-help) includes repeated constructors and
methods outside static initialization. A wider 12-mod test with 640 targets
saved about 14 MiB after loading 362 classes with direct references in
registration or attribute handlers. That shortcut missed indirect users.
Resolving Twilight Forest's Yeti took 26 ms in one reverse-order pass.
Expanding the scan to 15 pinned mods identified 433 LivingEntity subclasses
by ancestry and 19 further directly referenced classes. The narrower
selection keeps all of them eager. A subsequent nine-mod test still saw a
9.7 ms first lookup for a Create contraption. Leave Create's own registration
untouched. Keep the Botania mana minecart, Ars spell wall, cannon carriage,
pitch-oriented contraption and machine-gun projectile eager too.

The same two-argument factory emitter now serves block entities and entities.
Each captured slot selects the original constructor with the same arguments.
The two trials have independent client markers and switches. For entities,
each pin also checks SHA-256 over the ordered internal constructor owner names,
encoded as UTF-8 with a zero byte after every name. Each pair of zero-based
indices selects a range including its start and excluding its end, among
eligible constructor expressions only. A changed name, order, count or
unsupported shape bypasses the rewrite. No hierarchy scan runs in the game.

### Checking the entity replay

Use the same Java 21 and private .7 Compact snapshot as the block factory test.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-block-suppliers.sh "$GAME" --entities
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-block-suppliers.sh "$GAME" --entities --cold
```

| Shared checkout, original → trial | Forward, common types preloaded | Reverse, cold |
|---|---:|---:|
| Distinct factory classes | 484 → 283 | 484 → 283 |
| Metaspace saved at registration, MiB | 3.23 | 3.24 |
| Saved after all constructor links, MiB | 0.22 | 0.24 |
| First lookup p95 thread CPU, ms | 0.004 → 0.906 | 0.003 → 0.818 |
| Slowest lookup thread CPU, ms | 0.534 → 2.009 | 0.709 → 2.580 |

The fixture verifies archive hashes and reproduces the pinned Ars Nouveau
and Ice and Fire access rules on private class copies. It checks both profile
gates, changed pins, an altered constructor with an unchanged site count,
argument order, distinct factories, exception propagation and original call
order. It loads the 267 living classes and direct attribute and registration
references without initialization as a separate checkpoint. All were already
linked in these eight owners. Every run makes 15,972 calls with inert
constructors. Real classes are resolved separately without spawning entities.
The Metaspace readings exclude transformation and game initialization.
Latency varies with link order, compilation and other work.

Keep this disabled. After #3750 clearance, compare observed target loads at
title, join and rejoin with the [class log](compact-residency.md). In separate
timed visits, measure first launches of volleys, cannon shells, spells and
contraptions, reload, save restoration, p95/p99 frame times and total process
footprint. Check both client profiles and a local world. Reject any first-use
stalls, rendering differences or FPS loss.

The regression replays on the same checkout still deferred 554 of 580
block entity targets in both orders. One forward block entity lookup took
7.83 ms, so the existing first-chunk latency check remains important.
At that revision the block and item patch handled 15,699 sites with 209
supplier classes. Do not add the three tests' Metaspace deltas together.
Their class dependencies overlap.

## Deferred structure piece loaders

`pieceSuppliers` changes client-side registration of saved structure piece
deserializers in Aether 1.5.10, Spawn 4.0.8-1.21.1 and Twilight Forest
4.8.3345. Remote play makes these worth testing because the server normally
reads the structure starts. A client hosting a local world can use them.
The patch leaves registry keys, generation rules, saved tag formats and the
dedicated server untouched. Keep it off pending tests with a copied local save
and a remote server.

The shared two-argument factory emitter now accepts the actual interface
method name. Here it emits `load(StructurePieceSerializationContext, CompoundTag)`
for the structure piece interface. It validates the exact pinned constructor order
and signatures before changing a registration class. Four factory classes
cover 187 sites. The other eight keep their original factories. Twilight
Forest's separate static `TwilightJigsawPiece.defaultDeserialize` remains intact.

Deferring all 195 constructors saved 3.11–3.35 MiB of used Metaspace at
registration in a preliminary isolated test. The worst first lookup took
23.77 ms forward and 44.11 ms in reverse. Keeping only Hollow Hill eager
still produced a 6.81 ms reverse lookup. The final selection keeps each
constructor that crossed 4 ms in either initial run. The test names all eight
in `tools/perf/block-suppliers/compare.py`. Their dependencies consume part
of the apparent saving. The final replay also links the original static
jigsaw factory in both arms.

| Stock → trial | Preloaded, forward | Cold, reverse |
|---|---:|---:|
| Loaded piece classes at registration | 195 → 80 | 195 → 80 |
| Factory classes for constructor sites | 195 → 12 | 195 → 12 |
| Registration Metaspace, MiB | 3.15 → 1.67 | 3.46 → 1.96 |
| After all lookups, MiB | 3.16 → 2.93 | 3.46 → 3.23 |
| Registration CPU, ms | 145.88 → 59.82 | 88.10 → 53.67 |
| First lookup p95, ms | 0.002 → 1.157 | 0.002 → 0.893 |
| Slowest first lookup, ms | 0.528 → 2.774 | 0.271 → 2.097 |

The eight eager sites pulled in 72 additional Twilight Forest classes.
That left **115 unloaded** out of 195 until forced linkage. Factory counts
exclude the unchanged jigsaw site. The forward run preloads constructors of
the base piece, serialization context and tag. The reverse run omits that step.

Run sequentially on the pinned .7 Compact fixture with the same Java 21
environment as the block entity replay.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-block-suppliers.sh "$GAME" --pieces
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-block-suppliers.sh "$GAME" --pieces --cold
```

The fixture checks real class loads, not full mod startup. It verifies the
registration instruction trace and resolves each real constructor handle
twice. Stand-ins exercise 6,435 calls per arm, including exception identity.
No real world data is deserialized. Registration timing excludes transformation and
includes class logging. Other mods and startup hooks may load more classes.
Before enabling, check loaded classes at title and after remote travel and
rejoin, then reopen a copied single-player world with saved structures from
all three mods. Compare saved tags, missing-piece warnings, chunk stalls,
slow frames and physical footprint with the same route and settings.

## Deferred Ponder scenes

With `sceneSuppliers`, the client can register a guide without linking the
classes that build its scenes. In the .8 Light log the Ponder registry ran
on a reload worker. The selected runtime is Ponder 1.0.87+mc1.21.1 from
Superb Warfare. Create 6.0.10 bundles 1.0.82. The trial requires the former.
`PonderStoryBoardEntry` stores each callback. `PonderSceneRegistry.compileScene`
invokes its `program` method later. Other mods, guide previews or localization
generation can request scenes before the player opens a guide.

The trial covers 18 registration methods in 17 mods. Only zero-capture
static methods taking exactly SceneBuilder and SceneBuildingUtil qualify.
Check mod versions, method descriptors, call count and lambda shape before
rewriting. Keep the original registration instructions around each callback.
A switch in the original caller forwards both objects directly and preserves
exceptions. Each registration gets a separate callback. Repeating registration
can change object identity compared to the JVM's cached method references.
Nothing runs on a frame timer. The trial adds no scene, image or geometry cache.

With all 395 callbacks rewritten, registration linked zero of 129 target
classes and saved about 4.33 MiB of Metaspace in isolation. In a separate
pass without class logging the slowest first resolution cost 17.01 ms of
thread CPU. Keep one original reference for each class crossing 4 ms in
either order during selection. The first 11 reduced the peak to 3.15 ms
forward and 4.36 ms in reverse. Keep MillstoneScenes eager as well.
The final list in `tools/perf/ponder/compare.py` leaves 12 classes eager
and 117 deferred. These cutoffs describe the sample on this Mac. They
cannot guarantee a maximum on another machine or with a different order.

### Reproduce the guide check

Use Java 21 and the [published .8 client](#comparing-the-published-8-client)
with the Light directory supplying the matching archives.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-ponder.sh "$LIGHT" "$NIGHTLY8_DIR"
```

The harness verifies the published archive hashes, including the source of
Ponder and the nested Simulated dependency for Create Propulsion. It checks
both profile gates, missing or mismatched mods and six invalid bytecode cases
per registration method. It transforms the real owners, checks their stack
operations and extracts just the callback expressions and generated helpers.
The JVM class log checks the exact set of loaded scene classes at each step.
Resolve all original method handles without initializing the scene classes.
In a separate loader, recording methods check each callback in both orders,
both argument identities, call counts and propagation of the same exception.

| Stock → trial | Compact, forward | Standard, reverse |
|---|---:|---:|
| Scene classes at registration | 129 → 12 | 129 → 12 |
| Callback classes | 395 → 31 | 395 → 31 |
| Registration Metaspace, MiB | 4.44 → 1.91 | 4.44 → 1.91 |
| After resolving all targets, MiB | 4.45 → 3.96 | 4.45 → 3.96 |
| Registration CPU, ms | 245.87 → 65.46 | 212.23 → 67.38 |
| All lookups CPU, ms | 1.50 → 73.58 | 1.50 → 75.96 |
| Lookup p95, ms | 0.004 → 0.771 | 0.004 → 0.771 |
| Slowest lookup, ms | 0.489 → 2.184 | 0.488 → 2.316 |
| Warm recording pass CPU, ms | 0.302 → 0.286 | 0.427 → 0.286 |

Four separate Java 21 processes used C1 and class logging. Each resolved
all 129 classes and passed 13,035 recording calls, including exceptions.
Warm figures are the upper median of the final 24 of 32 passes over the
395 callbacks. The lookup distribution includes repeat targets. This test
shifts work to the first guide. After every link the initial **2.53–2.54 MiB**
Metaspace benefit fell to **0.49 MiB**. The values include isolated caller
classes and harness overhead. They exclude transformer startup, other
registration work, scene construction, rendering and frame times.

Leave this off. The real mod loader, other Ponder hooks and external class
references can change both savings and timing. Before enabling, compare
the guide index, tags, ordering, translated text and scene animation on
both profiles. Open multi-scene guides first in different mods, then reload
resources and repeat. Measure first-open latency, frame-time tails, FPS and
whole-process memory through travel and rejoin. Reject missing guides,
visual changes or hitches.

## Model keys during baking

ModernFix 5.28.0+mc1.21.1 constructs a ModelBakeEventHelper for ModifyBakingResult
and another for BakingCompleted. Each prepares an ordered set of block, item and
additional model locations. Its registry wrappers expose read-only or filtered views.
The .7 Compact debug log records the Alex's Caves visibility restriction in both passes.

With `bakeKeys` the client plugin changes only the allocation of the private final
`topLevelModelLocations` set. It checks the owner, field, constructor and assignment
before substituting ModelKeySet. The keys, insertion order, namespace filter and
on-demand model supplier stay with ModernFix. FerriteCore already shares variant strings.
No extra string pool, model bake, frame callback or cross-reload cache is involved.

AppendOnlySet keeps the original objects in insertion order in 4,096-entry pages.
Its general hash table stores one-based positions. The table can index just a subset
of the pages' keys, so growth rehashes only occupied slots and positions use the full
integer. The old hash tags depended on the table being larger than the entire set.
The collection requires a single writer, stable keys, no removals and safe publication
before concurrent reads. Check all four assumptions and the wrappers on upgrades.

ModelKeySet indexes the first contiguous run per resource ID. It budgets one
ID per 16 expected keys, clamped between 1,024 and 131,072.
The first variant is tested directly. Another 3,072 fit in a local table of
16-bit offsets at 75% load. A later inventory key for the same ID, an oversized
tail, an unrelated object or null goes through the general table after checking
for duplicates. Each insertion still appends the exact object to the same pages.
An equal ID and variant must imply model key equality in this pinned release.

While a grid exactly matches the previous grid's prefix, it can read that
grid's table. Linear probing inserts offsets in order. A bucket belonging to
a later key was empty during prefix construction, so it terminates a search.
A divergence builds a private table from the prefix before inserting anything.
A completed private table can also share an earlier array of the same length
after comparing every slot. Offsets always address the current ID's keys.
Only unshared arrays go back into the builder's scratch space. A lookup never
constructs a key or touches the model value. A retained registry view can still
keep the entire index alive. Scattered IDs and unique layouts can cost extra
memory and resizing compared with the earlier flat experiment.

Use Java 21 with the .7 Compact census and optionally the .8 Light pilot.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-bake-keys.sh "$GAME" "$LIGHT"
```

The offline check verifies the installed ModernFix pin and the transformed constructor
with the real plugin and a mock mod list. It exercises the pinned lazy entry iterator
with a stand-in registry, including key-only scans with zero value reads, explicit
access and writes. It tests collisions, reordered keys, repeated grids, late additions,
growth, object identity, filters and unsupported removal. The optional second path
adds an isolated copy of the two hash-checked pilot index classes to both comparisons.

The census sample used 2,405,090 states plus 65,442 items. It includes 404,440
actual generated Handcrafted variant keys with synthetic groups of 64 to fill
the count. The Light sample uses 583,593 Every Compat JSON variant entries in
sorted file order without filler. Neither reconstructs all game keys, registry
order, visibility, overrides or overlaps. The pilot column is its opt-in code
replayed offline. The pilot was a pre-release build.

The ModernFix archive and both earlier index classes also matched the published
.8 client (manifest SHA-256 prefix 69531844ea99). Check the ModernFix SHA-512
in modrinth.index.json and compare AppendOnlySet and AppendOnlySet$1 from
overrides/mods/exile_core.jar with the two class digests in inputs.py.

The Java agent measures the set, auxiliary records and distinct backing arrays,
excluding the same model keys in all arms. Construction allocation uses the
current thread's counter. Timings are thread CPU under Java 21 C1. Ranges
cover four measurements with the outer arms reversed and pilot in the middle.

| Sample | Index | Storage MiB | Allocated MiB | Add ms | Scan ms | Find ms |
|---|---|---:|---:|---:|---:|---:|
| Census | stock | 48.00 | 48.00 | 535.3–923.8 | 338.3–566.7 | 754.4–1209.2 |
| Census | pilot | 25.45 | 25.45–25.49 | 270.6–368.5 | 19.8–28.8 | 284.4–355.1 |
| Census | grouped | 12.87 | 12.88 | 81.0–95.9 | 16.4–22.4 | 136.8–165.1 |
| Light | stock | 12.00 | 12.00 | 92.4–138.8 | 44.6–83.0 | 122.6–154.4 |
| Light | pilot | 6.24 | 6.24 | 35.9–48.2 | 5.2–7.8 | 33.7–51.0 |
| Light | grouped | 4.40 | 4.41 | 50.5–70.9 | 5.6–6.7 | 37.4–45.8 |

On census inputs this saves **35.13 MiB** against stock, **12.58 MiB** over
the earlier trial. The all-generated sample saves **7.60 MiB** against stock
and **1.83 MiB** over the earlier trial. These are alternate fixtures. The
synthetic grids share unusually regular layouts. Construction on the generated
sample could take longer than the earlier trial. Check cold reloads directly.

An adverse control inserts 135,000 unique IDs, then revisits all of them in order
with a second variant. Before limiting group count by expected size the trial
used 7.03 MiB, exceeding stock's 6.00 MiB. The bounded version used 3.67 MiB
and preserved identity, lookups and encounter order. Very small sets and ID
distributions different from these samples can still lose memory.

Each figure covers one event set. The two lifetimes may be disjoint. Do not
double the savings or deduct them from sustained process memory. The Light log
shows 21.04 s in ModifyBakingResult delivery to mods. That includes other work
outside this replay. No end-to-end time, FPS or process delta has been measured.

After #3750 clearance, confirm both transformations and compare cold start, resource
reload, peak footprint, GC, world entry, alive play, reconnect and frame times.
Check mod visibility, item overrides, missing-model warnings, alternate packs and
rendering with Sodium and Iris. Keep the switch off until these checks pass.

## Repeated model variants

ModernFix 5.28.0 builds one ModelLocationBuilder per event. It resolves each
block's properties, walks their Cartesian product, joins each row with commas and
creates a ModelResourceLocation per row. FerriteCore 7.0.3 deduplicates the variant
strings in that constructor. The `bakeVariants` trial skips repeated products and
string construction earlier, independently of the `bakeKeys` set allocation.

The client hook runs just before Guava's product. ModernFix still computes each
block's ordered lists of options. A 1 KiB bit set tracks which hashes have appeared.
A new hash takes the original path. On a repeat, reuse requires equal strings in
equal order across all lists. A hash collision can only trigger earlier insertion.
Every row still gets a new model location with the current block ID, through the
same constructor and in the same order. This has no per-frame hook.

Each builder keeps at most 512 grids with at most 8,192 variant references in total.
It evicts least recently used grids so late blocks can benefit. Only immutable
option lists with 1–16 axes, 2–2,048 combinations and joined length at most 256
are eligible. No blocks or models are stored. The cache lives with the single-threaded
builder. Recheck local capture, iteration order, builder lifetime and threading on
upgrades. An unmatched injection leaves the original generator in place.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-bake-variants.sh "$GAME"`.
The Java 21 replay verifies the two installed JARs, FerriteCore's variant setting
and client gates. It weaves the actual builder and the FerriteCore constructor hook,
substituting generated property maps for the default block state's values. It
reconstructs complete grids in file order from 9,785 Every Compat blockstate files
and skips 1,678 files without a complete nonempty grid. The order and domains are
fixture inputs, not a trace of runtime registry order. Checks compare every key in
order, distinct location identities and pooled string identity. They cover hash
collisions, reordered values, duplicates, both limits, fallback and fresh builders.

| Current-thread replay, either order, Java 21 C1 | Allocation saved | Stock CPU | Trial CPU |
|---|---:|---:|---:|
| 580,260 generated keys, 5,013 cached variants | 63.39–63.73 MiB | 417–421 ms | 237–254 ms |
| 20,480 synthetic keys first, then the same 580,260 | 63.35 MiB | 398–458 ms | 267–279 ms |
| 12,288 synthetic keys from 768 unique grids | −0.05 MiB | 7.34–7.98 ms | 7.54–8.81 ms |

The first design stopped admitting grids when full and allocated an extra 0.56 MiB
in a prefilled replay. Eviction restored the benefit. Waiting for a repeated hash
cut the extra allocations in the all-unique control from 0.39 to 0.05 MiB with
the string pool warmed. These are **temporary allocation** measurements. They
cannot be deducted from steady process memory or added to index storage savings.
After #3750 verify both event passes, resource pack replacements, visual variants,
GC, startup and reload peaks, sustained footprint, gameplay FPS and frame-time tails
on the same release JDK before considering a default change.

### Combined Model Key Replay

**Keep FerriteCore's string pool.** The larger opportunity is in the work
before a string reaches it. Test `bakeVariants` and `bakeKeys` together on
the next cleared client. The former skips repeated Cartesian products.
The latter shrinks the ordered index. Neither removes a model. These are
still opt-in and this replay excludes graphics, real baking and FPS.

The published .8 provider scan checked 435 pinned archives and 222 embedded
JarJar entries. In 31,524 blockstate files it found 14,427 complete, nonempty
grids in 197 top-level archives, yielding 319,104 keys. The four largest
contributors were Handcrafted (60,884), Steam ’n’ Rails (26,381), Macaw’s
Roofs (18,467) and Chipped (13,760). This is a file survey. It uses first
encounter in archive order, skips four duplicate eligible IDs and excludes
one unparseable Beachparty file (`beach_parasol.json`, extra JSON data).
Partial, multipart and empty descriptions cannot supply complete grids.

The pre-release Light cache added 9,693 grids with 573,706 keys. Together
the inputs have **892,810 keys but only 28,708 distinct variant strings**.
They do not reconstruct resource pack priority, which blocks register, or
which variants are ever used. The comparison uses the real ModernFix
builder with fixture properties, the woven FerriteCore constructor, and
either the original ordered set or the checkout's ModelKeySet. A separate
chunked replay compared every key for equality, order, distinct location
objects, identical string references and membership. Each full replay
also checked size, membership and the ordered hash.

| Serial GC trial | First allocation MiB | Repeat allocation MiB | First CPU ms | Repeat CPU ms |
|---|---:|---:|---:|---:|
| Stock | 148.48 | 146.35 | 1,016 | 1,046 |
| Variant reuse | 57.01 | 54.88 | 767 | 724 |
| Grouped index | 131.51 | 129.38 | 901 | 839 |
| Both | 40.05 | 37.91 | 539 | 515 |

Each row reports medians from two Java 21 C1 processes with one active
processor, first in table order, then reversed. Each process warms all
paths on the first 200 grids and clears the isolated string pool. Each
pass creates a fresh set and builder. The repeat keeps the pool. The
timed region includes construction and generation, excluding verification.
The shared trial avoided **108.43 MiB of thread allocation** per pass.
This includes temporary objects. Do not add the separate trials or count
these bytes as persistent savings.

Four fresh G1 processes ran stock, both, both, stock with the same heap
settings and GC logging enabled. With one set live, the post-collection
heap difference was **17.95 MiB** on the first pass and **17.77 MiB** on
repeat. After dropping the sets, clearing FerriteCore's 28,708-entry pool
recovered 3.25 MiB in both arms. Serial GC reported zero at this last
step even with thread-local allocation buffers disabled. Use the G1
readings for this comparison. Only the offline fixture forces collection
and clears the pool.

These keys describe a temporary stage of model loading. The test does
not measure the retained size of the baked models or prove any change
in gameplay memory. The per-archive coverage, checks and replay scripts
are in the private #3709 archive `work/fixedcensus/evidence.zip`.

### Who Reads the Model Keys

The two ModernFix events have different readers. ModifyBakingResult
includes code that walks a whole key set or entry set. BakingCompleted
runs on the render thread in the Light pilot. A listener that only
fetches a model by ID needs neither enumeration nor a new list of keys.
ModernFix forwards that call to its backing registry and checks a
separate set of namespaces on a miss. Its containsKey path also checks
the event's key index. A filtered view can still walk all the keys.

The private #3709 check verified 435 published .8 client archives and
282 embedded archives, including entries declared outside the conventional
JarJar directory. Scanning 189,512 class files found 102 referencing the
events or helper. The expanded scan yielded the same two grid input hashes
as the [combined replay](#combined-model-key-replay) above.

Across those archives, 13 completion methods called the map getter,
excluding the ModernFix dispatcher. They occurred in eight distinct
class files by digest. Six copies of the same Flywheel handler iterate
Flywheel's own collection and look up individual models in the event map.
The three FramedBlocks helpers also looked up individual keys. None of
the eight classes walked the event map directly in those methods.
Balm delegates to a resolver and Zeta exposes the map to consumers.
Static calls cannot exclude an indirect scan, retained reference or
another runtime transformation. This search includes optional content
and counts references, without assuming every listener actually runs.

The private patch uses the existing bakeKeys and bakeVariants hooks. For
a new block ID with a repeated, ordered grid of 8 to 2,048 lowercase,
unique variants, it reserves positions in the event's ordered pages.
A shared offset table answers membership and duplicate checks without
allocating the individual model keys. Other inputs follow the existing
path. On first traversal a synchronized method creates the real keys
in those positions and publishes them to readers. Subsequent traversals
return those same objects. No registry, model or key survives into
another event through this change.

The control was the existing grouped index with variant reuse. Both
arms used Java 21, G1, one active processor, C1, the ModernFix builder
and the FerriteCore constructor hook. The mixed grid inputs represent
file coverage, including the Light cache, without resolving pack
priority or reconstructing which blocks register. Each of four fresh
processes in control, trial, trial, control order ran two passes. Each
pass created its own set. The second kept the variant string pool.

The patch delayed **811,675 of 892,810** model keys. Each row shows the
median of two processes at the same pass. Heap columns are increases in
used heap after collection with one set live. CPU times include building
the set and, where shown, walking it once while hashing each key.

| Pass | Index | Heap Before Walk MiB | Heap After Walk MiB | Build ms | First Walk ms | Combined ms |
|---|---|---:|---:|---:|---:|---:|
| First | Control | 32.19 | 32.19 | 557 | 25 | 582 |
| First | Delayed | 12.18 | 30.77 | 130 | 384 | 515 |
| Repeat | Control | 28.74 | 28.74 | 567 | 24 | 591 |
| Repeat | Delayed | 8.70 | 27.28 | 118 | 370 | 488 |

Before traversal, the patch reduced live heap by **20.01 to 20.04 MiB**.
After traversal, **1.42 to 1.46 MiB** remained. The first scan cost an
extra 320 to 378 ms of thread CPU in the four paired comparisons. Building
and walking together still took 43 to 119 ms less. A second walk took
22 to 28 ms in the trial and 23 to 26 ms in the control. The timed work
excludes collection and equivalence checks. It measures no graphics work.

The equivalence pass also checked all 892,810 entries in batches against
the original builder, including membership before enumeration, order,
equality, separate key objects and identical pooled string references.
Four concurrent readers checked stable object identity. Separate cases
covered a filtered namespace view, hash collisions, upper and lower case
duplicates, late inventory and extra keys, small grids, nulls, cache
limits and the different ways a caller can begin traversal.

Do not enable this by default. Measure each event separately, including
which listener first walks the keys, whether any view escapes the event
and whether first use moves onto a playable frame. Check both profiles
through reload, rejoin, the first visible frame, filtered models and
missing model fallback. Compare physical footprint and frame times.
These objects exist during model loading. A smaller transient index does
not establish savings on the baked models or while playing.

Private evidence for #3709 is in `work/keydemand/evidence.zip`. The
patch requires both existing trials to realize savings. Leaving the
patch out restores the measured control when both trials are on.

### Mutable Variant Lists

The private #3709 patch changes only the initial ArrayList allocation in
NeoForge 21.1.267's MultiVariant deserializer. Give a single model one
slot and arrays of 1–256 entries their declared size. Leave larger and
empty arrays on the original path to bound allocation before validation.
Each list remains independently mutable. An append can trigger earlier
growth and an explicit capacity request can invalidate an iterator sooner.
There is no new draw or model selection code.

The .8 Light Every Compat cache supplied 10,633 variant definitions.
Skip 725 multipart or other inputs out of 11,358 files. Each of
583,593 lists contained exactly one variant. On this Java 21 runtime
each backing array shrank from 56 to 24 bytes. Every row below measures
the arrays directly, including alignment. Rows are alternative windows.

| Definitions Held | Lists | Array Storage Saved |
|---|---:|---:|
| First 100 after a seeded shuffle | 5,385 | 0.16 MiB |
| 100 with the most keys | 107,648 | 3.29 MiB |
| Entire generated catalog | 583,593 | 17.81 MiB |

ModernFix [caches up to 100 definitions](everycomp-models.md#measure-residency-before-implementing-a-switch)
across packs. The largest window bounds this catalog's contribution
through that cache alone. Other references can survive eviction.
The seed samples files uniformly, without player access frequencies.
Already baked quads, model textures and graphics allocations are unchanged.

Eight isolated JVMs used a fixed 520 MiB heap and a single active processor.
Each configuration ran twice, reversing control and trial order, with
furniture sharing off and on. Each process warmed on 300 files, ran three
collections per hold and sampled Mac physical footprint five times. The
largest window follows the full hold, so its process footprint includes
pages touched earlier.

With the full catalog held, mean heap use fell by 17.74 MiB with furniture
sharing off and 17.83 MiB with it on. Mac process memory rose by 0.06 and
2.26 MiB respectively. Mean parsing CPU fell by 163 ms with sharing off
and rose by 119 ms with it on. These small samples establish neither a
process saving nor a speedup. The fixed heap can keep freed pages resident.

The offline Mixin service applied the ModernFix 5.28.0 parent resolver
and the published .8 furniture hook in both arms. The digest of every key, list
order, model location, weight, UV lock and rotation matrix matched.
The same four malformed inputs failed and the same 4,096 seeded weighted
draws selected the same children (1,007 and 3,089) with stub child models.
Append, remove, replace, wet and dry independence, the 256-entry boundary
and 64 option and version cases passed. The actual game loader, other
weighted renderer hooks and reload timing remain untested.

Keep this trial private. The replay is in the #3709 handoff under
`work/modellists/evidence.zip` with its patch, source pins, measurements
and verifier. For another check use the existing [residency probe](everycomp-models.md#measure-residency-before-implementing-a-switch)
first. A small parser allocation saving alone does not justify a new
client hook. Check physical memory, reload, first view and frame times
under the same route before considering either profile.

## Deferred property maps

FerriteCore 7.0.3 assigns each multi-state holder a shared property table, a row
index and an individual FastMapEntryMap pointing back to that holder. Point lookups
on the map read the table and row. The stateViews client trial defers the wrapper
until a caller requests a full map. It leaves every state, row, property, owner,
codec, matrix and registry ID in place. The changes apply to StateHolder, including
fluid states and the integrated server on a client.

The StateHolder rewrite runs after FerriteCore converts the original array-map field
to the map interface. It checks all nine field reads and both writes before adding a
marker interface. The neighbor builder independently verifies the exact allocation
and uses the deferred path only for marked holders. If either transformation is missing,
the factory keeps allocating the original view. Single-state definitions still use
FerriteCore's empty map. Disabling property replacement retains the original maps.

A per-state flag keeps reads of individual values, membership and property names
on the same direct table path before and after first use. A full map request publishes a real
FastMapEntryMap once per state using a volatile field and synchronized first access.
The public and FerriteCore getters return the same instance. Explicit replacements
return point lookups to the replacement map. No global map tracks the states. Reflection on the private field and
other transformations added after these checks require separate compatibility review.

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-views.sh "$GAME"`
with Java 21 and the pinned client. The harness checks six JAR hashes and four
FerriteCore settings. It applies the actual Accessories, Create and FerriteCore mixins,
FerriteCore's post-apply rewrite and the client plugin, using a mock mod list.
It substitutes the verified configuration constants for game configuration queries
in the isolated neighbor builder. Integer and Boolean properties form synthetic grids.

The 4,096-state transition replay covers property identity, optional reads, invalid
values, empty maps and explicit replacement. Four readers race first access via both
getters. The fixture also checks each half of the transformation on its own.
The 30-mixin layout check in `check-state-memory.sh "$GAME" --stack` accounts for the
additional mode flag. The original layout stayed at 128 bytes. With stateTraits the
flag increases the corrected layout from 88 to 96 bytes.

| 262,144 synthetic holders | Original wrappers | Deferred wrappers | Wrapper space saved |
|---|---:|---:|---:|
| No map requests | 262,144 | 0 | 4 MiB |
| A quarter opened | 262,144 | 65,536 | 3 MiB |
| All opened | 262,144 | 262,144 | 0 |

Java 21 measured 16 bytes per wrapper. At 2,405,090 block states, the absolute ceiling
from removing one such wrapper per state is 36.70 MiB, before excluding single-state
blocks and maps opened by other mods. Actual coverage and process savings are unknown.
Do not add this upper bound to the layout estimate as measured savings.

**Keep this experiment off in normal play.** A first version that branched on the
map reference itself slowed warmed reads. With the separate mode flag, the paired
test below shows a smaller penalty after opening maps. Two more variants using
virtual calls on the holder or a narrower property argument also took longer at
full use. The retained version follows FerriteCore's interface calls.

| Full maps opened | Original median CPU | Trial median CPU |
|---|---:|---:|
| 0% | 39.76 ms | 34.11 ms |
| 25% | 28.08 ms | 30.16 ms |
| 100% | 27.81 ms | 29.41 ms |

Each timing covers 1,048,576 iterations of two point reads and a membership check.
The original comparison warmed both implementations and alternated order with four samples per side
in the same isolated JVM. Cold-map observations overlapped widely. The full-use
difference was about 1.6 ms per million iterations on this run. Neither this result
nor smaller retained heap establishes a frame-rate improvement.

A shared-checkout repeat measured 17.61 → 19.12 ms unopened, 20.55 → 19.75 ms
at quarter use and 19.75 → 20.41 ms fully open. Total heap growth after collection
went from 16.63 → 12.69 MiB unopened, 16.63 → 13.69 MiB at quarter use and
14.84 → 14.90 MiB fully open. Those totals include surrounding objects and GC noise.
Only the wrapper counts above isolate their contribution.

After #3750 clearance, measure the actual fraction of opened maps and both remote
and integrated play. Compare startup, reload, reconnect, property cycling, fluid
updates, collisions, rendering, registry synchronization, peak and steady memory,
frame times and tick times. Reject any regression before considering a default.

### Model names without opening property maps

With `stateViews` enabled, building a model name on an ordinary block state can
keep the property map closed. On a cache miss ModernFix 5.28.0's
`ModelLocationCache$1` calls `BlockModelShaper.stateToModelLocation`.
Previously the two-argument method asked for the full map. That created a
16-byte FerriteCore wrapper retained by the state, then a temporary entry set
and entries just to iterate the properties.

The shortcut replaces the adjacent map read and formatter call. It checks the
call site, formatter length, delimiters and property naming methods. The same
model ID and constructor still handle the result. The helper uses the same
property set in its current iteration order and looks up each value through
the holder. It keeps no cache. Only a concrete BlockState with an installed
direct-access flag can take this path. Construction, singletons, subclasses,
explicit map replacements and holders missing the marker use the original
formatter. Full map requests still return one stable map. Recheck custom
properties that mutate the state while formatting, later transformers and
changes to either getter on upgrades. The guards cannot detect all of them.

Use Java 21, the .8 Light pilot or .7 Compact control and the optional
[published .8 directory](#comparing-the-published-8-client).

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-views.sh "$LIGHT" "$NIGHTLY8_DIR"
```

The second argument adds the previous opt-in alongside the published off
control and the checkout opt-in. It verifies the manifest, core and six provider
pins. The replay applies the three holder mixins, FerriteCore's post-processing,
PropertyLayoutMixin and the ModernFix, Confluence Magic Lib and More Culling
shaper mixins in the order recorded in Light. It extracts the actual transformed
static formatting methods and substitutes a synthetic StateHolder subtype for
BlockState. It bypasses game startup, registry lookup, model caches and rendering.
The mixed sample shuffles two sets of eight grids. Each grid has 64 integer
values and between zero and seven Boolean properties. All names are checked
against the original formatter. Additional cases cover a mutated key set,
custom maps, missing hooks, six changed instruction sequences and later access.

| Synthetic inputs | .8 off | .8 on | Checkout on |
|---|---:|---:|---:|
| Full maps after 4,096 names | 4,096 | 4,096 | 0 |
| Full maps after 32,640 mixed names | 32,640 | 32,640 | 0 |
| Thread allocation for mixed names, MiB | 25.24 | 25.73 | 16.44 |

The mixed replay avoided **522,240 retained wrapper bytes** versus both .8
controls at that checkpoint. The construction counter includes temporary
allocations and the output array. Its reduction of **9.29 MiB** against
the .8 opt-in includes the avoided wrappers. These figures overlap each
other and the deferred-map ceiling above. A later map request still opens
the view. Live savings require states that reach this path before a full map
request and keep the view closed afterwards.

Thread CPU below is median milliseconds of six measurements per arm after
warmup, rotating and reversing order in one Java 21 tiered JVM. The two
columns within each cell show the isolated replay and a checkout repeat.
Naming rebuilds 32,768 locations on the small grid. Point reads cover the
same uniform workload as the earlier table. Mixed reads do 261,120 iterations
of one integer lookup, a hit and a same-name identity miss on shuffled grids.
The percentages apply to full maps opened before the point-read measurements.
The naming sample repeats over warmed states.

| Operation | .8 off | .8 on | Checkout on |
|---|---:|---:|---:|
| Model names | 8.68 / 11.02 | 9.19 / 11.58 | 5.98 / 8.84 |
| Uniform reads, 0% | 15.85 / 41.33 | 19.49 / 48.48 | 19.45 / 50.29 |
| Uniform reads, 25% | 15.04 / 40.35 | 18.91 / 51.18 | 18.78 / 50.80 |
| Uniform reads, 100% | 13.56 / 43.71 | 17.09 / 49.31 | 17.16 / 48.62 |
| Mixed reads, 0% | 42.32 / 96.22 | 15.42 / 48.75 | 19.87 / 49.82 |
| Mixed reads, 25% | 63.46 / 100.27 | 34.57 / 48.57 | 32.53 / 51.95 |
| Mixed reads, 100% | 63.18 / 97.13 | 32.48 / 51.56 | 43.02 / 56.11 |

The name shortcut was faster than either .8 arm in these tests. The existing
deferred map option was slower than off on the uniform reads and faster on the
mixed ones. The shortcut leaves those point reads unchanged. Timing varied
between runs. Keep the option off pending live verification of names and
overrides, first draw, FPS, frame-time tails and total process memory in both
profiles during travel, resource reload and reconnect.

### Read-Only Property Access

The .8 provider inventory found 38 direct calls to full state maps across
21 archive paths. It examined 189,512 class entries in the 435 published
client archives and 282 embedded providers. Of these calls, 34 requested
block maps, one requested a fluid map and three used FerriteCore's own
getter. This counts repeated archive copies, including a byte-identical
Accessories class. The NeoForge 21.1.267 development archives add ten
sites in six classes, counted once across the two copies. Static bytecode
does not establish which sites run or how often.

ModernFix's model location builder requests the default state's keys
once per block. Its wall shape mixin can read every wall state. Keep
that work separate from the existing wall trial. The [model name
shortcut](#model-names-without-opening-property-maps) does not cover
StateHolder's own description and codec methods. With deferred views,
a call to either can still make a full map permanent.

The private #3709 candidate leaves the public map getter unchanged.
It checks the shape of both methods after FerriteCore's rewrite. In
the codec selection it checks the same property count as the original
map. For state text it writes the owner first and takes a temporary view
of the same table. It captures all property keys and values in order
before invoking any custom naming code. This preserves the original
snapshot even if the first name callback changes the property set.
Explicit replacements, subclasses and holders without direct access
take the original branches. The revision adds no fields and changes no model keys or registry IDs.

The Java 21 replay uses the [same six pins and installed transformations](#model-names-without-opening-property-maps).
The codec fixture uses a unit property codec and checks selection, with
no saved-world IO. It verifies 4,096 states, an empty definition, explicit
replacements and a subclass overriding the getter. The text check includes a
custom property with Unicode names which removes another key when called.
Fourteen altered instruction sequences kept the shortcut off.

The initial candidate iterated the entry snapshot and applied the original
function. It reduced thread allocation by 17.46 MiB over 32,640 descriptions
but used more CPU in 22 of 24 paired comparisons against the current trial.
The revision snapshots the same keys and values into one array before
appending names. It avoided 32,640 retained wrappers in the mixed replay.
The published off and on paths, current trial and revision produced
identical strings. A later map request still returns
the same instance through both public and FerriteCore accessors.

| Comparison | Thread Allocation MiB | No Prior Map Request, CPU ms | Maps Already Open, CPU ms |
|---|---:|---:|---:|
| Tiered, current trial | 51.58 | 39.76 | 40.94 |
| Tiered, revision | 18.97 | 18.43 | 18.79 |
| C1, current trial | 53.57 | 82.56 | 100.11 |
| C1, revision | 18.97 | 46.34 | 50.46 |

The tiered run substituted a test class name in the type check. C1 used
the unchanged candidate, a separately compiled current trial and isolated
holders named BlockState and FluidState. The timing rows use the block
fixture. Both fixtures produced identical checksums and retained no new
views with the candidate. Neither loads the real subclasses or a renderer.
The 48 paired CPU comparisons all favored the revision over the current
trial. The median paired improvements ranged from 43% to 53%.

Allocation covers the first mixed pass after small-grid checks. CPU is
the median of 12 warmed passes of 32,640 states in rotating and reversed
order with the published off control. Each timing includes the text hash.
In the first timing column the control and current trial open all maps
during warmup. The revision keeps them closed. The second column forces
all maps open before timing. Timings varied on the shared Mac.

The 522,240 wrapper bytes are included in the allocation change. This
saving overlaps the previous model-name comparison and the full census
whenever the same state appears in both. Track actual calls and open
maps before interpreting it as a process saving. Keep the candidate in
`work/viewscan/state-text.patch` out of .9. Verify modded names, codecs,
saved worlds, resource reload, class loading, memory and frame-time tails
in both profiles after #3750.

## Entity Model Cubes

Keep the private #3709 experiment out of both profiles. In the replay,
deferring cubes saved up to 25.1 MiB of heap before use. All the savings
disappeared when every model was accessed. First access can land on a frame
that also pays for textures, visibility and other models.

The survey checked 189,512 classes in 435 published .8 client jars and 282
embedded archives plus the platform separately. Among the 418 top-level
jars on active Light paths it found 17,188 calls to CubeListBuilder.addBox.
The fixture recovered 15,395 of those calls in 10,055 part builders from
1,186 methods. Goety accounted for 2,972 boxes and Monster Expansion for
2,029. These are code locations. The number of layers created or actually
used in a world is unknown.

Sodium 0.8.13 stores a ModelCuboid alongside the original polygons. Its
fallback still reads the polygons. Fusion inside Create Submarine directly
reads and replaces the polygon array. Leaving it empty until the first
vanilla draw would break that contract. Instead, the prototype keeps the
part tree and poses eager, then bakes each eligible list of cubes on its
first content read. Size and emptiness checks need no geometry. It accepts
only immutable definition lists with the builder's original default face
set by identity. Caller-supplied sets remain eager. The bounded version
limits how many cubes can be deferred in each LayerDefinition.bakeRoot
call, even if the layer contains many parts.

### Measuring First Access

The fixture makes one flat layer per method with constant texture width
and height. It replays literal box chains with their offsets, dimensions,
mirror settings, growth and UV origins. It uses synthetic poses, unique
child names and one instance per chain. It retains all source layers.
It does not execute mod control flow or reproduce animation, conditional
registration, nested transforms, repeated replacement or GeckoLib models.

Each row compares two separate trial JVMs with their paired controls.
Java 21, G1, C1, one processor, a 100 to 384 MiB heap and string
deduplication were fixed. The weave uses NeoForge 21.1.267, ModernFix
5.28.0 cube deduplication, Sodium's cube patch and Moonlight 3.8.5 part
dimensions. Other part mixins and GPU rendering were outside this test.
After the contract checks these runs had no catalog warmup. Positive
values are mean reductions in retained heap following forced collections
in the fixture. The first sample visits every tenth method starting with
the first, 119 layers. The next visits the rest.

| Deferred per layer | Boxes delayed | Before use MiB | After sample MiB | After all MiB | First read p99 ms | Worst read ms |
|---|---:|---:|---:|---:|---:|---:|
| All eligible | 15,395 | 25.09 | 21.76 | −0.28 | 0.348–0.353 | 3.161 |
| Up to 64 | 14,149 | 22.83 | 19.91 | −0.32 | 0.152–0.168 | 2.174 |
| Up to 32 | 12,756 | 20.64 | 18.05 | −0.34 | 0.101–0.110 | 2.331 |

The times measure thread CPU for iterating a layer and reading bounds.
Eager controls reached 0.024–0.035 ms at p99 and 0.151 ms at worst.
After three full warmups the 32-cube limit peaked at 0.122 ms, but
retained 0.27 MiB extra after full use. Its median pass over all layers
after repeated reads took 0.955–1.111 ms against 1.012–1.017 ms eager.
Reading just the first layer during setup still left a 2.461 ms outlier
with that limit. Several layers can still add work to the same frame.

All 30 isolated processes, including a Serial GC cross-check without
Moonlight, matched the same digest of cube identity relationships,
bounds, polygon order, normals, positions, UVs and Sodium data for
12,674 distinct cubes. Checks covered shared ModernFix cubes with
independent poses, concurrent first reads, immutable contents and custom
face sets. A concrete list type change, mutable mesh extensions, cache
insertion order, reloads and early reads from other mods remain risks.

The local evidence is in work/entitycube/evidence.zip. Run
`python3 -B review.py` in a fresh extraction for the recorded comparisons.
See REPLAY for the inputs and isolated commands. Neither FPS nor process
memory follows from these heap and CPU numbers. After #3750, first count
which lists survive unused in both profiles. Only consider a patch if
many remain unopened through play and rejoin. Compare first encounters,
crowds, resource reloads, transformed models, shader and fallback draws,
physical footprint and frame-time tails under #3709 before changing defaults.

## Baked face layout

The optional `faceBytes` setting reduces the shallow size of a standard
BakedQuad from 48 to 40 bytes on Java 21 with compressed references. It
requires NeoForge 21.1.267, Sodium 0.8.13+mc1.21.1, More Culling 1.0.11
and FerriteCore 7.0.3. It can run alone or alongside the two sharing
trials. Those trials inspect both layouts and bypass unknown fields.

Sodium's getQuadFlags produces only partial, parallel and aligned bits.
The trial uses a byte for the private flags field. The public getter still
returns an int. A second byte replaces More Culling's nullable Boolean.
Zero means untested. The low bit stores the answer and the next bit marks
a valid entry. A hit reads this byte once, including during a concurrent
reset. A miss uses the original sprite opacity call. Reset clears only the
opacity byte. Normal, facing, shade, tint, ambient occlusion and vertex
data are unchanged. No side table or shared face ownership is required.

The rewrite checks the ten-field layout, private types, field users,
flag producer call, cache branch targets and opcode sequences after the
three installed mixins. A scan of 435 published .8 client archives plus
nested dependencies found no external field references to either cache
on BakedQuad. Exile Core's two existing face trials use reflective access.
Review later transformations, reflection, shader mods and changes to the
three-bit producer on upgrades. A version check cannot catch a rewrite
inside that producer. The private field types also affect subclasses.

### Reproduce the baked face comparison

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-quad-pool.sh "$LIGHT" --bytes
```

Use the .8 Light fixture. All five contributing mod archives matched
the published .8 hashes. The harness weaves the real providers and uses
synthetic sprites, without native images or a graphics context. It checks
both profile gates, six incompatible layouts, opacity changes and resets,
and field comparisons in both sharing trials. The Handcrafted catalog
produced 471,450 faces from 11,903 models in all five runs. Vertex digest
`6d60c50b8cd8ca70` and flag digest `9a060b02275c66c` matched across arms.
Each flags result was checked against Sodium's own computation.

| Catalog retained | Face bytes | Unique faces | Post-GC heap MiB | Thread allocation MiB |
|---|---:|---:|---:|---:|
| Off | 48 | 471,450 | 48.997 | 558.876 |
| Compact, faceBytes | 40 | 471,450 | 45.404 | 555.280 |
| Standard, faceBytes | 40 | 471,450 | 45.398 | 555.280 |
| quadFaces alone | 48 | 97,104 | 32.165 | 560.125 |
| Both | 40 | 97,171 | 31.453 | 556.518 |

The saving in plain face objects is 3,771,600 bytes or **3.60 MiB**.
With sharing, the observed additional heap reduction was **0.71 MiB**.
The number of reused faces varies with identity hashes and collisions.
The heap totals include the harness. Allocation and retention overlap.

The following paired medians measure 1,048,576 reads of both the flags
and warmed opacity per sample. Two isolated implementations use identical
synthetic inputs in one tiered JVM. Change the stride and working set,
warm up for twelve rounds and alternate which runs first for sixteen pairs.
Times are thread CPU in milliseconds. Each cell shows stock → trial.

| Faces | Stride | Private | Checkout |
|---:|---:|---:|---:|
| 4,096 | 1 | 1.274 → 1.113 | 0.835 → 0.715 |
| 4,096 | 317 | 1.445 → 1.202 | 0.917 → 0.810 |
| 65,536 | 1 | 1.018 → 0.895 | 0.829 → 0.717 |
| 65,536 | 317 | 2.480 → 2.229 | 1.445 → 1.188 |

An earlier encoding using addition and a shift slowed one of the four
patterns. The final bit mask was faster in 54 of 64 private pairs and
59 of 64 checkout pairs. Whole-catalog bake CPU was variable in separate
processes. In the checkout pass the stock bake took 274 ms against 295 ms
and 479 ms with packing in Compact and Standard. This evidence establishes
a layout saving and a faster median in these read samples only.

Keep the option off. Check actual face counts, shader and no-shader scenes,
translucent edges, ambient occlusion, lighting, chunk rebuilds and resource
reloads. Compare first draw, FPS, frame-time tails and process memory
through travel and reconnect before considering a default change.

### Sharing Private Face Fields

**Reject the 32-byte layout.** The Handcrafted replay held 471,450
faces across 11,903 models. Sharing their private fields saved another
**3.56 MiB of post-collection heap** over the 40-byte faceBytes trial.
The first pass took more CPU in all four comparisons. Repeated mixed
reads also slowed in both tiered runs. Leave both profiles unchanged.

The private #3709 fixture in `work/facerows/evidence.zip` uses the
same .8 Light providers and placement as the faceBytes comparison.
It leaves vertices, sprite, tint and direction on the face. An immutable
record holds shade, ambient occlusion, flags, packed normal, normal facing
and opacity. Cache writes replace the record using compare-and-set.
The lookup table holds no faces, vertices or sprites. The replay measured
32 bytes per face and 24 bytes per record with Java 21. With compressed
references the two lookup arrays use 16,544 bytes in total.

Eight fresh Serial GC processes compared both layouts in forward and
reverse order for each compiler mode. Vertex, flag and mixed output
digests matched. All runs passed opacity reset, concurrent cache update
and 65,536 arbitrary normal cases. This fixture uses synthetic sprites
and a test-only field. It does not enable the two sharing trials that
read private fields. The results cannot establish mod compatibility or FPS.

| Caller CPU ms, median of two processes | 40 bytes | 32 bytes |
|---|---:|---:|
| Tiered, first pass | 30.039 | 41.331 |
| C1, first pass | 58.330 | 70.501 |
| Tiered, warmed mixed reads in order | 0.488 | 0.696 |
| Tiered, warmed mixed reads at stride 317 | 0.957 | 1.218 |
| C1, warmed mixed reads in order | 2.492 | 2.355 |
| C1, warmed mixed reads at stride 317 | 4.866 | 3.454 |

The first pass reads normals, facing, opacity and shading across the
catalog after the existing flags and opacity tests. The warmed checks
use the first 65,536 faces and 262,144 reads per pass, taking the median
of 15 after 12 warmups. C1 mixed reads and isolated flags and opacity
timings varied. The whole set produced 91 packed normals. Sodium classified
308,930 faces along an axis and 162,520 as unassigned. After warmup,
667 distinct records including table-only entries reduced face and record
storage from 18,858,000 to 15,118,952 bytes including the arrays.
At 1,000 live faces even the cold table would cost 9,312 extra bytes.

A separate pair checked the apparent 2.37 MiB tiered heap increase on
dropping the catalog. After the measuring method returned, all 11,903
weak references in each run cleared and the live histograms contained
no BakedQuad instances. The difference was then 104,328 bytes, including
53,400 bytes of records after the arbitrary normal stress test. The
earlier reading inside that method cannot establish a leak.

Results depend on the diversity and order of the faces. A synthetic check
reserved slots for 1,248 common combinations, turning a modeled 320,000-byte
loss into a 462,688-byte saving on 61,440 axis-aligned faces. Cycling 512
quantized non-axis normals with eight shading and opacity combinations
three times instead cost 235,232 extra bytes. Checking four adjacent
slots still cost 234,344 bytes. Neither sequence represents measured play.

## Sharing baked faces

FerriteCore already shares equal vertex arrays. This experiment checks whether the
whole face can be reused just before SimpleBakedModel.Builder appends it to a list.
Draws, model lookups and mesh traversal have no new hooks. List order, multiplicity,
face culling and all models stay intact. Enable only for an isolated comparison.

A match requires the same 32-int array and sprite by identity, the same direction,
tint, shading and ambient occlusion, and identical Sodium flags, cached normal,
normal face and More Culling translucency. Only plain BakedQuad instances qualify.
The builder resolves the four private fields once. A different instance field count
or unavailable handles disable sharing. An 8,192-slot weak table cannot keep faces or
sprites alive. A competing vertex array must miss twice in a slot to displace a
live entry. A hash or racing write can influence retention, never establish equality.
The first version replaced every collision. It saved 17.53 MiB on the full input
but allocated an extra 0.98 MiB per 32,768 distinct insertions. Waiting for another
miss reduced that overhead to 0.036 MiB.

### Offline test

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-quad-pool.sh "$GAME"`
with the .7 Compact control. The fixture verifies the four mod archives against pack
hashes. It applies Sodium 0.8.13, FerriteCore 7.0.3 and More Culling 1.0.11 to
BakedQuad, FerriteCore to the real builder and Handcrafted 4.0.3 to the element
parser. It uses the NeoForge face baker and normal packing in isolated Java 21
processes. The option checks simulate the mod list. This excludes game startup,
a real atlas, other loader hooks, shaders, world rotations and dynamic eviction.

Of 12,109 Handcrafted block model files, 11,903 supplied elements directly or through
in-pack parents. The test bakes those elements once at identity rotation, assigning
synthetic atlas tiles by texture name. It checks every output against its source,
including the complete vertex array, and obtains the same stream checksum on both
paths. The catalog uses unculled insertion. Separate checks cover both insertions,
eleven mismatches, four concurrent callers, weak collection, reload, and an extra
unknown field that must disable sharing.

| Models held in file order | Unique vertex arrays, both | Face objects before | Face objects after | Face storage saved |
|---|---:|---:|---:|---:|
| All 11,903 | 26,490 | 471,450 | 98,092 | 17.09 MiB |
| First 1,000 | 7,790 | 39,630 | 10,042 | 1.35 MiB |
| None | 0 | 0 | 0 | 0 MiB |

The table uses 48 bytes per transformed face, excluding the table itself. Slot
assignment depends on identity hashes. In the shared-checkout run, whole test
heap after collection went from 48.282 to 31.505 MiB with all models held.
With none held, heap grew from 24.721 to 25.034 MiB, consistent with the index
and its cleared 32-byte references. The 1,000-model intermediate heap reading
included other objects, so use face counts for that comparison. An alternative
weak vertex pool cost about 0.8 MiB with the full set live and saved 2.8 MiB once
all models were dropped. That alternative remains outside the client.

The builder microbenchmark includes fresh quads and cloned arrays. Each median
covers seven batches of 32,768 insertions after four warmups. With 256 repeating
arrays, thread CPU increased from 2.65 to 3.33 ms. With distinct arrays it rose
from 3.89 to 5.02 ms. The private repeat showed penalties of 1.41 and 2.20 ms.
This cost can affect on-demand bakes. Do not infer a change in FPS or physical
footprint from the full-catalog stress test. ModernFix loads only needed models.

Before changing defaults, check both profiles on the same live furniture route
after #3750 clearance. Compare retained faces, first draws, p95 and p99 frame
times, chunk rebuilds and process memory with the option off and on. Include
shader changes, resource reloads and rejoin. Check for consumers that attach
data by face identity or modify a face after insertion, especially cache resets.
Reject a regression in rendering, frame time or first-use latency.

## Avoiding redundant face sorting

`faceOrder` reduces temporary allocations during baking. It has no cache of
models or vertices. It reuses a private array for two direction counts and
one read-only scan. It bypasses FaceBakery's winding pass only for rectangles
already in the corner order required by FaceInfo. Each fixed coordinate and
pair of endpoints must match bit for bit. Bounds must stay inside the game's
±999 sentinels and both spans must exceed the matching tolerance or equal
its boundary. This leaves each UV pair with a single exact source corner.
Mixed zero signs, coincident corners, NaN, infinities, out-of-range coordinates
and unexpected layouts fall through. The original face creation, rotation,
normal packing, lighting and tinting code still runs.

With the same Java 21 .7 control and cached dependencies as the face-sharing
check, run the two commands sequentially.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-quad-pool.sh "$GAME"
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-quad-pool.sh "$GAME" --winding
```

The first test still uses a generic ModelState. NeoForge treats it as
potentially arbitrarily rotated and skips winding. The second uses the
game's BlockModelRotation.X0_Y0 for the full set of 11,903 models, includes
both Sift 2.0.6 rotation mixins, and checks the three direction call sites.
All four cases produced the same vertex stream checksum `6d60c50b8cd8ca70`
across 471,450 faces. The older control checksum differs because the
transformation and winding path differ.

| Isolated catalog | Allocated MiB | Face objects held | Heap MiB |
|---|---:|---:|---:|
| Original | 558.151 | 471,450 | 48.710 |
| faceOrder | 525.971 | 471,450 | 48.713 |
| quadFaces | 559.407 | 97,562 | 31.920 |
| Both | 527.316 | 97,286 | 31.898 |

The allocation column covers all work on the test thread during the catalog
pass, including JSON and test copies. The heap column follows collection
with the entire catalog held. Face sharing accounts for the retained reduction.
Avoiding redundant sorting reduces allocation pressure. Keep those figures
separate. Real residency depends on ModernFix and the player's route.
In this run the four catalog passes used 430.6, 360.0, 350.1 and 504.4 ms of
thread CPU respectively. With both switches enabled that was slower than
stock. These single passes also include parsing, checks and class loading.

The checker tested 98,304 inputs against the shortcut. For all 34,069
accepted inputs it ran the original sort and compared every word. It also
compared pairs of complete bakes on 4,998 combinations of six directions,
16 block rotations plus generic identity and 49 bounding boxes, including
UV restoration, face data and independent vertex arrays.

| Builder | Rotation | CPU ms, original → faceOrder | Bytes per face, original → faceOrder |
|---|---|---:|---:|
| Original | Zero degrees | 2.154 → 1.702 | 510 → 286 |
| Original | All 16 | 2.292 → 2.116 | 510 → 409 |
| Original | Generic identity | 1.599 → 1.567 | 326 → 286 |
| quadFaces | Zero degrees | 2.891 → 2.382 | 510 → 286 |
| quadFaces | All 16 | 3.275 → 2.882 | 510 → 409 |
| quadFaces | Generic identity | 2.274 → 2.216 | 326 → 286 |

These are median thread CPU times and allocated bytes per face for a baker
and builder on one thread. Each sample bakes 16,384 faces with one builder
per 32 faces. The test alternates the two bakeries in one JVM for nine samples
after five warmups, then repeats with face sharing in another JVM. Compare
within each pair. Full catalog CPU varied across processes. No GPU, real
atlas, shader or in-world frame timing is involved.

Keep both options off pending #3750. Check model rotations, texture seams,
Sift Euler rotations, custom resource packs, first draws, shader changes,
reload, reconnect, GC, physical memory and frame times. Compare stock, each
flag alone and both together. Reject any visual or frame pacing regression.

### Temporary storage during face baking

A private candidate for #3709 extends the existing faceOrder experiment.
It is outside the .9 source snapshot `79f66405c3`. Both controls and the
candidate used a Java 21 offline replay with NeoForge 21.1.267 and JOML
1.10.5. Handcrafted, Sodium, More Culling, FerriteCore and The Sift matched
the published .8 client and the .9 source pins.

The first change computes the face direction with scalar math. It keeps
JOML's multiply-add order, normalization, finite check, default direction
and tie order. This alone saved 120.15 MiB in the first-tier replay and
zero under warmed tiered compilation. The second change backs up four
texture coordinates in method locals during the original bake. Other
array lengths still use the original copy. Neither change holds model
data after baking or adds a render hook.

The candidate's `check-quad-pool.sh "$GAME" --normals` mode compares
against the earlier faceOrder mixin and plugin from the .9 snapshot.
Both paths use the same pre-parsed 11,903 models, synthetic atlas tiles,
471,450 faces and unculled insertion. Two warmups precede eight alternating
pairs. Each repeat keeps its first set live. These are median thread CPU
times and **cumulative thread allocations per pass** for the final patch.

| Compiler and pass | Prior MiB | Candidate MiB | Prior ms | Candidate ms | Faster pairs |
|---|---:|---:|---:|---:|---:|
| C1 fresh | 1,044.020 | 909.480 | 437.730 | 377.106 | 6/8 |
| C1 repeat | 1,043.520 | 908.979 | 394.022 | 367.748 | 7/8 |
| Tiered fresh | 198.234 | 183.846 | 96.593 | 95.112 | 5/8 |
| Tiered repeat | 197.734 | 183.346 | 87.733 | 85.454 | 4/8 |

The warmed saving of **14.39 MiB** equals 32 bytes per face. The C1
saving of **134.54 MiB** includes those same bytes. All faces remain
available. Neither result reduces the estimated gap to six billion
physical bytes without new measurements. The warmed timing result was
mixed, especially for repeat bakes.

Both multiply-add settings matched the original direction on 262,144
inputs each. The tests cover 4,998 full bake pairs, 98,304 corner cases,
96 UV restoration cases with four array lengths and seven altered layouts
that bypass the backup change. The .7 control replay also retained the
vertex checksum `6d60c50b8cd8ca70` with and without face sharing.

Before integration, recheck transforms on the new pins, especially other
modifications of calculateFacing or bakeQuad. After #3750 compare visual
output, first-draw latency, reload, GC, physical footprint, FPS and slow
frames on the same route in each profile. Keep the trial off by default.

## Matched face bakes

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-quad-pool.sh "$GAME" --paired`
against the same .7 Compact snapshot. This isolates the work of baking and
inserting faces. One Java 21 process loads four separately transformed pairs
of FaceBakery and SimpleBakedModel.Builder. They share the parsed elements,
resolved synthetic tiles and transformed quad class. The run uses the same
11,903 models at X0_Y0 with unculled insertion. Each pass verifies per-model
lengths and compares all 471,450 faces in sequence to the original, including
every vertex word, sprite identity, direction, tint, shade and ambient occlusion.
The reference vertex checksum is `6d60c50b8cd8ca70`.

After two warmups, eight rounds rotate the four configurations so each
runs twice in each position. Before each pair the fixture resets FerriteCore
and requests collection. The repeat builds a second set with the first
still live, without another reset. Both use new builders. The columns show
median thread CPU, median thread allocation, the range of additional face
objects and the number of rounds faster than the corresponding original.
Only bake and insertion work, including builder creation and storage, is
timed. Checks, reset and parsing are outside the timed region.

| Pass | Options | CPU ms | Allocated MiB | New live faces | Faster |
|---|---|---:|---:|---:|---:|
| Fresh | Original | 192.174 | 230.191 | 471,450 | — |
| Fresh | faceOrder | 180.495 | 198.234 | 471,450 | 6/8 |
| Fresh | quadFaces | 281.342 | 231.445 | 96,403–98,027 | 0/8 |
| Fresh | Both | 278.074 | 199.491 | 96,091–97,995 | 0/8 |
| Repeat | Original | 188.278 | 229.690 | 471,450 | — |
| Repeat | faceOrder | 164.778 | 197.734 | 471,450 | 8/8 |
| Repeat | quadFaces | 292.631 | 230.774 | 94,417–96,166 | 0/8 |
| Repeat | Both | 273.859 | 198.821 | 94,252–96,322 | 0/8 |

Each additional face costs 48 bytes on this JVM. The repeat counts only
identities absent from the first set. Table cost, other retained objects
and garbage collection affect the actual heap delta. A second full set
is a reuse stress test. ModernFix can keep far fewer live models in play.

The initial private comparison at 262eef421 had fresh CPU medians of
169.0 ms for the original and 227.3 ms with both trials. On the repeat
they were 156.4 and 246.1 ms. Three alternatives failed to reverse that
result. Storing the bindings in a record, passing constant field handles
with 32,768 slots, and moving cache comparisons into the builder with
8,192 slots all lost to their same-run control in eight out of eight
fresh and repeat comparisons with both options. The larger index lowered
fresh face counts to 50,646–51,573, but its repeat took 315.5 ms against
191.7 ms. It also quadrupled the table's slot count. None of these
alternatives changed the shipped paths.

Keep the trials disabled. Test faceOrder independently first. A faster
repeated bake would still need a first-draw and p95/p99 frame-time check
on the same route. A slower isolated bake signals a risk to on-demand
loading and does not establish an FPS loss.

On the shared checkout, faceOrder alone cut temporary allocations by
31.96 MiB per pass. Its CPU medians fell by 6% fresh and 12% on repeat.
With both options, the first set avoided about 17.1 MiB of face objects
before table costs. The repeat avoided another 17.2 MiB while the first
set stayed live. Both passes took about 45% more thread CPU than stock.
These percentages describe the fixture only. No player setting changed.

### Vertex Hashing and Small Scenes

**Leave the private hash and weak face patches off.** FerriteCore 7.0.3
already compares all vertex words under its existing lock. One trial
changes the hash of the 32 words to use four independent accumulators.
The equality check, shared vertex arrays, lock and reload listener stay
in place. The second trial replaces the fixed 8,192-slot quadFaces index.
It starts at 512 slots and doubles after twice the capacity in successful
reuses, stopping at 16,384. It drops the previous entries as it grows.
A match requires the same canonical vertex array, sprite, face values
and private cache values. No draw method changes.

The full-catalog run of a fixed 2,048-slot prototype missed the earlier
target of fewer than 120,000 distinct Handcrafted faces. Simulations in
file order and with shuffle seed 3709 informed the growing version. The
actual Java 21 replay used seed 10972. Net bytes count 48 per avoided
face less 32 per occupied weak entry, eight per slot and 104 fixed bytes.
Cleared entries are charged. These are estimated retained object bytes
while all listed models stay live. They exclude class metadata. The
separate pre-bake element cache was off throughout.

| Catalog | Shuffled models | Faces avoided | Index bytes | Net bytes saved |
|---|---:|---:|---:|---:|
| Handcrafted | 256 | 549 | 20,584 | 5,768 |
| Handcrafted | 2,048 | 14,584 | 157,512 | 542,520 |
| Handcrafted | 11,903 | 262,685 | 534,632 | 12,074,248 |
| Every Compat | 256 | 459 | 20,584 | 1,448 |
| Every Compat | 2,048 | 8,617 | 144,616 | 269,000 |
| Every Compat | 4,018 | 29,227 | 315,112 | 1,087,784 |

The full Handcrafted replay in file order retained 75,761 distinct faces
and saved 18,452,296 bytes. The smaller samples barely covered their index
when shuffled. Eviction can reverse the saving. After a larger scene, the
index retains its capacity. The two catalogs share one index in game.

The growing index with faceOrder and the new hash took **more CPU than
stock in all 48 pairs** across both catalogs, combining fresh, repeat
and shuffled bakes. The shuffled median paired penalty was 32.2% in
Handcrafted and 10.0% in Every Compat. Omit the weak index. Without it,
adding the hash to faceOrder beat faceOrder alone in 46/48 pairs. A
distribution check on 26,490 and 48,254 unique vertex arrays found zero
and one full hash collisions respectively with each implementation.
The exact equality test still handles collisions.

#### Separating the Hash and Face Layout

A second comparison isolated the baked face class as well as the bakery,
builder and FerriteCore pool for each version. The first comparison
shared the baked face class. Both used Java 21, the same assets and
eight rotations per workload after two warmup rounds. The second used
shuffle seed 3838. Absolute CPU times shifted substantially on the busy
Mac. Compare within the same process. The first timed harness failed to
resolve a method because the expected return class came from the parent
loader. The corrected test resolves it from the same loader as the bakery
and verifies each face size before timing.

| Median thread CPU ms | Stock | Hash | Hash and faceOrder | Both and faceBytes |
|---|---:|---:|---:|---:|
| Handcrafted fresh | 224.33 | 242.21 | 231.65 | 251.39 |
| Handcrafted repeat | 190.93 | 224.64 | 195.64 | 209.84 |
| Handcrafted shuffled | 241.08 | 253.01 | 221.91 | 236.01 |
| Every Compat fresh | 76.57 | 85.69 | 85.56 | 84.32 |
| Every Compat repeat | 80.35 | 84.03 | 72.05 | 70.90 |
| Every Compat shuffled | 93.84 | 98.38 | 89.00 | 88.67 |

Hash alone beat stock in **12 of 48** pairs. With faceOrder it won
23/48 against stock, down from 45/48 in the first set. With faceBytes
added it won 18/48. There is no repeatable reason here to replace
FerriteCore's hash. The second set did not compare against faceOrder
alone. Keep the original provider.

The three changes together reduced fresh allocation from 230.19 to
194.64 MiB for Handcrafted and 75.94 to 63.55 MiB for Every Compat.
Only the faceBytes step shrank the retained faces, by eight bytes each,
or **3.60 and 1.18 MiB** if every face is live in its respective sample.
That is the [existing face layout saving](#baked-face-layout). It is
already inside the allocation difference. Hash alone saved no allocation.
The packed flag and opacity reader won 57/64 paired samples. These checks
do not establish a change in frame times or total process memory.

The private #3709 evidence is in `work/weak9/evidence.zip`. Run
`python3 -B verify.py` after extraction to check both tables. All six
source mod archives matched the .9 inventory and the package enabled
FerriteCore vertex sharing. Models came from the .7 Compact snapshot.
The replay checked 471,450 Handcrafted and 155,130 Every Compat faces
against the reference, including vertex words, order, sprite identity,
direction, tint, shading and ambient occlusion. The second comparison
also checked Sodium flags. Separate tests covered both profile gates,
opacity reset, changed fields, weak lifetime, concurrency and reload.
Actual residency, custom models, shaders, first draw, p95 and p99 frame
times and visual parity in play remain open under #3750.

## Reusing model faces before baking

`elementFaces` tests the Handcrafted 4.0.3 block catalog under NeoForge
21.1.267. The earlier `quadFaces` trial looks for matches after geometry
creation. This one looks up a face before calling BlockModel.bakeFace in
ElementsModel.addQuads. A hit still goes through the original culled or
unculled builder call, including FerriteCore. The trial adds no draw hook.

The original catalog path accepts `handcrafted:block/`. The
[generated furniture trial](#generated-furniture-and-small-model-sets)
also accepts `everycomp:block/hc/` with an ordinary Handcrafted sprite in
`block/table/sheet/` or `block/fancy_bed/cushion/`. Only the stock block
context, simple builder, sprite, element, UV class, default face data and
identity block rotation qualify. Ordinary element rotations are part of the
key. A non-null quaternion from The Sift bypasses the cache even for an
element with a zero angle. Other model states, including root transforms,
take the original path. This experiment also pins The Sift 2.0.6, Sodium
0.8.13, FerriteCore 7.0.3 and More Culling 1.0.11. Different face or rotation
field layouts or a failed private lookup leave caching disabled.

The index checks all six coordinates and four UV words by raw float bits,
UV rotation, element rotation origin, axis, angle and rescale, input side,
sprite identity, tint and shading. An eligible miss bakes on a copy of the
four UV values because the stock baker temporarily shrinks them in place.
A hit checks the final direction, ambient occlusion, 32 vertex words and
four mod cache fields against the saved result. A replaced but equal vertex
array is valid. A changed result forces a miss. A collision can only lose
reuse. A second miss with the same hash can displace a live entry.
The hint holds no objects and never establishes equality. The entries hold weak references to the faces and never store sprite
or model references directly.

### Offline catalog replay

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-quad-pool.sh "$GAME" --elements`
on the same .7 Compact fixture. This uses the [matched bake protocol](#matched-face-bakes)
with four combinations of element reuse and winding. The weave check runs
both lists through ElementsModel.addQuads with the actual BlockModel.bakeFace,
stubbed model construction and material lookup. It verifies collection,
namespace and item exclusions with the trial enabled and disabled.
The timed loop calls the
same cache implementation directly with the real transformed FaceBakery,
quad and builder. It supplies eligible models and synthetic sprite tiles.
It excludes the redirect's caller checks, model resolution and rendering.
Tests also exercise changed provider versions, unsupported layouts, signed
zero, mutated UVs, Euler overrides, changed vertex and mod fields, weak
collection and three concurrent callers.

The first 4,096-slot attempt replaced the entry on every miss. Shuffling
made it allocate 276.57 MiB against 230.19 MiB stock and it lost all four
CPU pairs. Requiring a second miss reduced replacement work. With 8,192
slots the private shuffled replay allocated 163–164 MiB and still lost
all four pairs. The version below uses 16,384 slots and static field handles.

| File order | Options | CPU ms | Allocated MiB | Additional faces | Faster than stock |
|---|---|---:|---:|---:|---:|
| fresh | stock | 114.828 | 230.191 | 471,450 | — |
| fresh | order | 107.201 | 198.234 | 471,450 | 7/8 |
| fresh | elements | 76.473 | 61.112 | 71,603–71,608 | 8/8 |
| fresh | combined | 76.835 | 56.688 | 71,603–71,608 | 8/8 |
| repeat | stock | 108.617 | 229.690 | 471,450 | — |
| repeat | order | 98.957 | 197.734 | 471,450 | 7/8 |
| repeat | elements | 77.833 | 55.069 | 66,768 | 8/8 |
| repeat | combined | 73.628 | 51.057 | 66,768 | 8/8 |

A second check shuffles whole models with seed 3709. It keeps face order
within each model and checks the corresponding reference spans. The medians
below cover eight rounds using the same balanced four-mode schedule.

| Shuffled | CPU ms | Allocated MiB | New faces | Faster than stock |
|---|---:|---:|---:|---:|
| stock | 106.002 | 230.191 | 471,450 | — |
| order | 99.725 | 198.234 | 471,450 | 7/8 |
| elements | 99.864 | 119.681 | 161,284 | 7/8 |
| combined | 96.145 | 109.370 | 161,284 | 8/8 |

The 16,384 slots use about 4.38 MiB when full. Each uses a 128-byte
entry, a 144-byte copy of the vertex words, a four-byte slot and a
four-byte replacement hint.
Cleared weak entries still occupy space until replaced. Face storage below
uses the measured 48-byte face size. Thread allocation includes short-lived
objects and cannot be subtracted from process memory.

With all models held and the full index cost charged once, the first set
saved about **13.93 MiB** of face storage in catalog order and **9.82 MiB**
shuffled. Compute this as 48 times the reduction in face count less 16,384
times 280 bytes. A full index needs more than 95,573 avoided faces to pay
for itself. Smaller live sets, reload and eviction can erase the benefit.

Test `elementFaces` with `faceOrder` first after #3750 clearance. In this
run that combination beat stock in all eight fresh, repeat and shuffled
rounds. The shuffled median CPU fell 9% and allocation fell 52%. The cache
alone was less consistent. In an earlier four-pair shuffle with the final
cache it won only two pairs, taking 120.07 ms against 113.39 ms stock.
Keep both options off by default. Check actual model names and eligible
hits, live faces after GC, textures, lighting, culling and resource reload.
Compare first draws, p95/p99 frame times, FPS and physical footprint on
the same furniture route. The Handcrafted catalog test covers no generated Every Compat models
and does not measure gameplay or establish a process-level saving.

## Generated furniture and small model sets

Run `~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-quad-pool.sh "$GAME" --generated`
on the completed .7 Compact control above. The replay verifies the Every Compat
1.21-2.11.62 JAR and a digest of the generated sample. Of 80,561 distinct model
names used by a variant with only the model field, take the first 4,096 by
SHA-256 of the name. Sort those by name and omit 78 vanilla cube parents.
The 4,018 Handcrafted children inherit geometry, resolve their own textures
and produce 155,130 faces. Stock vertex digest `6bf2c15ab8d44c2c`.
This samples different woods and furniture. Player request frequencies are unknown.

Use the same four separately woven bake paths as above. Start with a new
index per fresh or shuffled pass, outside the timed interval. Retain the
same index and the first pass models for the repeat. In a separate untimed
pass walk progressively larger prefixes of the seed 3709 shuffle. Charge
8 bytes for every slot plus 272 for every occupied entry, count each
avoided face at 48 bytes and omit fixed object headers. This assumes the
same compressed reference layout as the earlier replay. A negative result
means the cache costs memory. Model eviction can make that cost larger.

A private attempt waited for a second miss even at an empty slot and tried
every eligible generated face. It saved 54,667 face objects but filled
12,165 slots, costing **815,936 bytes net** at 4,018 models. On the original
Handcrafted shuffle this admission rule with faceOrder lost seven of eight
CPU comparisons against stock. Discarded. The sample has 653 different
wood textures, 65 cushion textures, 17 table sheets and 16 bed sheets.

The first fabric filter looked for those words in each face reference.
It passed artificial names and then got **zero** hits on the sample.
The real parents use numbered keys, including `#0` for both fabric and
wood. The corrected test supplies named sprite contents and uses numbered
keys at the actual mixin site. Of 155,130 face references, 65,021 resolve
through cushion, sheet or sheets aliases. It checks included and excluded namespaces,
the two face lists and collector bypass. The timing loop passes a constant
qualifying model name and the resolved sprite. It omits context and builder
type checks and uses synthetic atlas positions as in the source test.

Indexing all six fabric families with the original admission policy cost
0.68, 0.77 and 0.33 MiB at 256, 1,024 and 2,048 models. It saved 0.84 MiB
at 4,018, with 5,231 occupied slots. The narrower trial below looks at
the two families with the best observed reuse of identical geometry
across wood species. It leaves the original Handcrafted path unchanged
and uses its existing index. The Every Compat version is now also
required at the mixin gate. Launch options are unchanged.

| Shuffled models held | Faces | Avoided | Entries | Net saving in MiB |
|---:|---:|---:|---:|---:|
| 256 | 10,308 | 924 | 791 | -0.29 |
| 1,024 | 40,920 | 5,746 | 1,357 | -0.21 |
| 2,048 | 79,806 | 12,027 | 1,492 | +0.04 |
| 4,018 | 155,130 | 25,221 | 1,549 | +0.63 |

| Shuffle | Median CPU ms | Allocated MiB | Faster than stock |
|---|---:|---:|---:|
| stock | 74.519 | 75.938 | — |
| order | 71.054 | 64.737 | 3/8 |
| elements | 77.269 | 65.476 | 1/8 |
| combined | 72.491 | 55.973 | 5/8 |

The narrowed trial with faceOrder saved **0.63 MiB** of face storage
when all 4,018 models stayed live. At 1,024 models it still cost 0.21 MiB.
The shuffled median allocation fell 26% against stock. The combination
beat stock in five CPU pairs and trailed faceOrder alone on median CPU.
In name order, first-pass medians were 90.517 ms stock and 82.975 ms
combined, with 75.938 and 55.993 MiB allocated respectively.

The original `--elements` regression matched all 471,450 faces in 11,903
Handcrafted models. Under the same updated protocol, the first 256, 1,024
and 2,048 shuffled models cost 1.47, 1.71 and 0.78 MiB respectively.
Holding the entire set saved **10.69 MiB** with 13,149 occupied entries.
The previous 9.82 MiB estimate charged a completely full index.
Combined median CPU in source order fell from 129.878 to 82.251 ms.
Shuffled CPU rose from 159.601 to 163.118 ms despite winning five of eight
pairs. The earlier shuffled CPU win did not reproduce consistently.

Keep the trial disabled. Test a mixed furniture route and eviction with
the release operator. The two catalogs can compete for the same slots,
so their savings cannot be added together. Confirm the sprites in the
active packs, check first-draw and p95/p99 frame times and FPS, and
measure the process after leaving the area and after resource reload.
A positive offline result on a fully retained sample does not establish
a live memory reduction.

### Cache admission for small scenes

Keep the current `elementFaces` option off. Waiting for a second request
reduces the memory penalty when a player sees only a few models. It can also
force extra geometry work on the first visit. None of the measured admission
rules removes the penalty at 256 shuffled Handcrafted models.

The #3709 private Java 21 replay at `0ed31c210` compared insertion on
misses 1, 2, 3, 4, 6 and 8. Each slot keeps a hash hint and, after admission,
a weak face reference with an exact input and output snapshot. Hash collisions
can change admission. Reuse always requires the full comparison. The control
admits immediately to empty slots and needs a second miss to displace a live
entry. The private change also needs two matching hints on cold slots. Neither
touches drawing, assets, the list order, save data or any other cache size.

The first shuffle (seed 3709) took the Handcrafted 256-model cost from
1.48 to 0.53 MiB on the second miss, 0.21 MiB on the third and 0.13 MiB on
the eighth. Waiting until the eighth dropped the full-catalog saving from
10.62 to 6.10 MiB. Only the second-miss rule went on to timing.

The second shuffle (10972) used the same input models and sprites for
four implementations in each JVM. All faces matched stock in 32 vertex
words, sprite identity, tint, direction, shade and ambient occlusion.
The two catalogs are separate. Positive values below indicate net storage
saved against no sharing. Negative values indicate extra memory. The estimate
uses 48 bytes per avoided face, charges 272 bytes per occupied slot plus
131,072 bytes for index and hint array payloads, and excludes array headers
and fixed wrapper objects. It assumes every sampled model remains live.

| Shuffled set | Models | Current MiB | Second miss MiB |
|---|---:|---:|---:|
| Handcrafted | 256 | −1.529 | −0.503 |
| Handcrafted | 1,024 | −1.762 | −1.242 |
| Handcrafted | 2,048 | −0.798 | −0.793 |
| Handcrafted | 11,903 | +10.686 | +10.794 |
| Every Compat | 256 | −0.325 | −0.233 |
| Every Compat | 1,024 | −0.195 | −0.195 |
| Every Compat | 2,048 | +0.043 | +0.035 |
| Every Compat | 4,018 | +0.633 | +0.563 |

Eight shuffled passes used the balanced four-way order above. Both cache
arms used faceOrder. Values are median thread CPU in milliseconds and
allocated MiB for a fresh bake. This includes geometry and the woven builder,
with the same synthetic atlas tiles as above. Desktop contention limits
timing precision. The experiment does not measure FPS or process memory.

| Catalog | Stock | faceOrder | Current with faceOrder | Second miss with faceOrder |
|---|---:|---:|---:|---:|
| Handcrafted | 224.38 / 230.19 | 227.73 / 198.23 | 258.77 / 108.60 | 266.43 / 112.53 |
| Every Compat | 78.47 / 75.94 | 66.64 / 64.74 | 65.68 / 55.88 | 75.87 / 56.59 |

The private change won three of eight CPU pairs against the current trial
in Handcrafted and two of eight in Every Compat. It lost all eight against
stock in Handcrafted. Full-catalog retention improved by only 0.11 MiB
there and fell by 0.07 MiB in Every Compat. Leave the trial and this
candidate out of the default path. Next, measure live eligible model counts
and cache occupancy before spending more CPU on geometry reuse.

Local #3709 follow-ups live under
`~/Documents/Codex/2026-12-28/goal-in-exilecraft-go-through-every/work/`.
The rejected admission experiment is `coldfaces/admission.patch` with
`coldfaces/evidence.zip`. The separate [bake scratch](#temporary-storage-during-face-baking)
and [blood vision](#separating-the-window-resize-from-class-and-heap-growth)
experiments are `normals/bake-scratch.patch` and `phase8/blood-vision.patch`.
All three are outside .9.

## Deferring NeoForge menu screens

The client trial covers 305 direct constructor registrations in 23 pinned mods.
Each menu retains its original key and registration order. Two constructors stay
eager. For the other 303 registrations a shared factory class per owner captures
an index. Creating a screen links that branch’s original typed factory through
the JVM, preserving its argument casts. Every request still creates a new screen.
There is no background loading, saved GUI instance, frame hook or registry edit.

`DeferredScreens.NeoForge` lists the owners, mod versions, methods and site counts.
It requires NeoForge 21.1.267. The largest groups include Electrodynamics (60),
CelesTech (32), Immersive Engineering (27) and Nuclear Science (21). Custom
factories and wrapper calls stay unchanged. Unexpected constructor shapes, missing
eager exceptions, changed counts or a previously transformed method bypass the
rewrite for that owner. The Oritech experiment uses a separate flag and API.

### Reproduce the linkage checks

From the root, use Java 21, Python 3.11+, the cached ModDev artifacts and the
private .7 Compact game directory as `$GAME`. Run the checks sequentially.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-menu-screens.sh "$GAME"
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-menu-screens.sh "$GAME" --cold
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-memory.sh "$GAME"
```

The first comparison checks Compact gating and preloads InventoryScreen and the
291 menu parameter classes, inspecting their constructors without initialization.
The .7 debug log showed InventoryScreen and AbstractContainerScreen about 45 seconds
before the Tinker Station and CelesTech surgery screen mixins. It does not establish
that all menu types loaded early. The cold comparison uses the Standard shared
opt-in without preloading those types. Both use the same dependencies. The two
conditions measure sensitivity to class loading order, not a profile difference.

The test verifies the mod files against pack hashes and uses a mock mod list.
It applies Ice and Fire’s exact LivingEntity access rule in the temporary test
directory. It runs the Mixin plugin on each owner, verifies the changed methods,
then restores just the factory sites in memory and compares the registration
instruction traces with the originals. For timing it extracts the actual factory
expressions and new dispatchers into isolated owners. Registry writes become
callbacks. Two passes link all deferred factories, stopping before GUI construction.
JVM class logs check zero target screens before registration, 300 on the original
path, two on the trial path, three after the first deferred request and all 300
after all requests.

### What the JVM retained

A first version delayed all 300 screen classes. In a cold replay the first link
of Aether’s accessories screen took 17.38 ms of thread CPU, and Draconic Evolution’s
generator screen took 32.62 ms. Both now use their original eager registrations.
The number of factory classes at registration falls from 305 to 25. These classes
are distinct from the actual screens.

One paired replay per condition, before an unrelated Superb Warfare gate change,
provided the timings below. The table reports the change in used JVM Metaspace between baseline and trial
while registering the isolated owners. First-use costs are thread CPU times
for the first pass through 303 deferred sites. Times include dispatch, class
logging and the test callback. They exclude rendering, GUI construction and
the time spent waiting for I/O.

| Shared classes | Metaspace saved at registration | Median | p95 | Slowest |
|---|---:|---:|---:|---:|
| Preloaded | 5.75 MiB | 0.367 ms | 1.411 ms | 2.89 ms |
| Cold | 8.94 MiB | 0.295 ms | 1.239 ms | 3.66 ms |

A private replay found the same savings to two decimals and maximum link costs
of 1.61 ms preloaded and 6.23 ms cold. With the additional gate, a preloaded
repeat saved 5.75 MiB with a 6.06 ms maximum. The extra cold run was interrupted
when checks slowed down. It contributes no data.

After linking every deferred factory twice, the trial used 60 KiB more Metaspace with
dependencies preloaded and 3 KiB less with cold dependencies. The opportunity
is in menus a player never opens. Other code may load the same classes earlier.
The measurement excludes transformation and registry overhead. It cannot be
subtracted from game process memory.

Keep this opt-in until #3750 permits matched .8 play. Check first and repeat opens
for both eager exceptions, a CelesTech workstation, Tinker Station, Electrodynamics
and each remaining owner. Verify the inventory, screen controls, rejoin and resource
reload. Compare first-interactive latency, p95 and p99 frame times, FPS and physical
process memory on the same alive route and with identical content and settings.
Collect class logs separately from frame timings. Reject the change if first use
or frame pacing regresses. Do not enable it based on a registration replay alone.

## Deferred block state codecs

NeoForge 21.1.267 builds a serializer for each state definition. Every property
adds a field codec, a default lookup and a mapping to the next state. All states
of that block receive the same chain. The client trial `stateCodecs` builds
the chain on first use. It keeps the exact supplier of the default state for
each definition. Serialized keys, their order and the original calls to
`appendPropertyCodec` come from the existing immutable layout. A failed first
construction propagates the error and allows a later call to try again.

The constructor redirect applies only to blocks and only if **every** property
has exactly the vanilla BooleanProperty, IntegerProperty, DirectionProperty or
EnumProperty class. Subclasses can override valueCodec. Those definitions,
empty definitions and non-block owners retain the original path. The second
redirect shares only the result of `fieldOf` during deferred construction.
It requires the identical property, its canonical name object and its own
value codec. A 512-slot table holds weak references to properties and field
codecs. Collisions replace a slot. All mappings and default suppliers stay local
to a definition, including when two blocks use the same properties. No render,
state transition or packet handler changes.

### Reproduce the codec checks

Run from the root with Java 21, Python 3.11+, the cached ModDev dependencies and
the private .7 Compact game directory in `$GAME`.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-codecs.sh "$GAME"
```

The check verifies the installed ModernFix 5.28.0 hash, weaves its state
definition constructor change into both versions and runs the client hook
in isolation. It checks option gates with mock loader data. To avoid a
registry bootstrap the positive case changes the woven Block type guard
to accept String owners. A second run keeps the guard intact and verifies
that String owners bypass the patch. The original StateDefinition builder,
state transitions, property types and DataFixerUpper codecs run in all cases.

The comparisons include empty definitions, both ends of the state list as
defaults, booleans, integers, facing and axis, unknown and invalid values,
custom property bypass, compressed and regular JSON, keys and binary NBT.
Encoded fixtures matched byte for byte. Decoding returned the original states
by identity. Separate checks cover simultaneous first access, retries and
equal but distinct property objects. These tests do not load a saved world.

### Retained heap and CPU

The following comparison predates the smaller adapters below. Each isolated JVM retained 3,072 definitions of three booleans and 24,576
states. The first case reuses three property instances. The second creates
fresh ones for each definition. Each measurement is the net increase in
used heap after collection under Serial GC. The first encoding pass uses
the first state of each definition in order. The table shows MiB from the
shared checkout, with savings calculated before rounding.

| Property instances | Definitions encoded | Control | Trial | Saved |
|---|---:|---:|---:|---:|
| Repeated | None | 23.44 | 17.86 | 5.58 |
| Repeated | 25% | 23.40 | 18.79 | 4.62 |
| Repeated | All | 23.40 | 21.72 | 1.68 |
| Distinct | None | 27.59 | 22.01 | 5.58 |
| Distinct | 25% | 27.55 | 23.43 | 4.12 |
| Distinct | All | 27.55 | 27.88 | −0.33 |

First JSON encode p95 thread CPU increased from 4 to 6 µs with repetition
and from 4 to 7 µs with distinct properties. A private repeat saw 4 to 6 µs
and 6 to 10 µs. Repeat throughput varied. Across 3,072 repeated-property
encodes the two comparisons took 5.34 → 4.93 and 5.06 → 6.54 ms. A first
prototype delayed the entire chain without sharing field codecs and retained
more memory after all definitions were used even with repeated properties.
The bounded table avoids that cost when properties repeat.

These numbers depend on the number of definitions, property mix and fraction
used. Do not multiply by the 2.4 million states or count this as physical memory
saved. Default to off. After #3750 clearance compare both profiles with identical
world copies, default and non-default blocks, chunks saved in both directions,
datapack reload, registry sync, integrated and remote joins and rejoin. Measure
which definitions actually build serializers, live heap, physical process memory,
save latency and p95/p99 frame times. Reject any load, save or frame regression.

### Property mappings after first use

The .8 opt-in still retained a pair of mapping wrappers and a name supplier
per field after first access. In the checkout the same option retains one
adapter around the original DFU 8.0.16 pair codec. Both functions, the field
codec, the default supplier and ordered state transitions stay intact. The
adapter concatenates both key streams because compressed input depends on
how DFU enumerates them. It retains the original error and lifecycle handling.
Only the deferred branch for standard properties uses the adapter. An unfamiliar
pair implementation still handles its own mapping. Recheck these contracts on
any NeoForge or DFU update. The default stays off.

Pass the published .8 directory as a second argument to include the shipped
hook and helper. The replay checks the manifest, archive hashes, class origins,
constructor and mapping calls. It selects the hook explicitly. Launcher and
mod-list checks run separately against checkout code with a mock loader.

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-state-codecs.sh "$LIGHT" "$NIGHTLY8_DIR"
```

Each cell gives the private replay followed by the shared checkout repeat.
Both used the .8 Light pilot for ModernFix. The input has 3,072 definitions,
three Boolean properties per definition and 24,576 states. Heap is net used
MiB after collection, following both encoding and decoding. First encode p95
uses thread CPU in microseconds per definition. Warm times are median thread
CPU in milliseconds for 3,072 operations over nine passes after four warmups.
Each arm uses a separate Java 21 C1 process with one active processor and Serial GC.

| Properties | Mode | Heap MiB | First p95 µs | Encode ms | Decode ms |
|---|---|---:|---:|---:|---:|
| Repeated | Off | 23.38 / 23.39 | 4.00 / 6.00 | 4.96 / 5.44 | 11.41 / 12.75 |
| Repeated | .8 on | 21.73 / 21.73 | 8.00 / 12.00 | 4.55 / 4.92 | 11.72 / 11.90 |
| Repeated | Checkout on | 20.44 / 20.44 | 10.00 / 8.00 | 4.86 / 5.73 | 12.49 / 13.65 |
| Distinct | Off | 27.53 / 27.53 | 6.00 / 6.00 | 7.15 / 7.96 | 13.54 / 14.60 |
| Distinct | .8 on | 27.89 / 27.89 | 18.00 / 11.00 | 6.28 / 6.29 | 14.05 / 14.16 |
| Distinct | Checkout on | 26.60 / 26.60 | 13.00 / 8.00 | 5.21 / 4.92 | 11.73 / 13.74 |

Both samples retained about **1.29 MiB less** than the .8 trial after use.
With distinct properties this also reversed the earlier increase versus off.
The shared checkout allocated 216 → 72 bytes per mapping when creating 8,192
adapters around the same pair with the same functions on a warmed thread.
That difference overlaps the heap result. It applies once per property of
an eligible, used definition, regardless of the number of states it defines.
For scale, the [Every Compat grids](#repeated-model-variants) have 25,710 axes
across 9,785 files. At 144 bytes per axis that would mean 3.53 MiB of avoided
construction allocation if those axes were all eligible and used. Model
variants alone do not establish either condition.

The fixtures matched through six properties, including key duplicates, compressed
JSON, binary NBT and exact decoded state identity. The shared output digest was
`9725066f74d41a48aa5bd766bc033aff2d503e83bfea8ba85beb22effab59f6e`.
Separate checks compared mapped errors, partial results and lifecycle, and exercised
the non-pair fallback. The new arm was slower on repeated properties and faster
on distinct properties in both separate-process warm comparisons.

A separate private probe alternated the original xmap and the new adapter
inside one JVM. It toggled only adapter construction in a test copy of the
helper, used the last state of each definition for both directions and
alternated timing order for 16 pairs after ten warmups. Median thread CPU
in ms per 3,072 operations follows. The ordinary tiered run used blocking
compilation. These timings cannot establish a frame-rate improvement.

| Properties | Operation | C1 old → new | Tiered old → new | Tiered faster pairs |
|---|---|---:|---:|---:|
| Repeated | Write | 5.277 → 5.786 | 3.241 → 2.307 | 16/16 |
| Repeated | Read | 13.220 → 13.480 | 4.079 → 3.264 | 12/16 |
| Distinct | Write | 6.411 → 6.450 | 3.716 → 2.987 | 13/16 |
| Distinct | Read | 14.941 → 14.615 | 3.568 → 3.614 | 8/16 |

The change has no render hook. Verify real chunk and saved-world compatibility,
first access and frame times during travel, reload and reconnect after #3750.
Keep this experiment disabled pending those checks.

## Multipart model lifetime

The client experiment `multipartIndex` requires FerriteCore 7.0.3 and ModernFix
5.28.0+mc1.21.1. Leave it off until measured in play. FerriteCore normally holds
a strong map from lists of selector and model pairs to their multipart parents
until reload. A key alone can keep every child alive. An on-demand model loader
can evict its own entries while that second map still holds the entire tree.

The redirect in `Deduplicator.makeMultipartModel` keeps the same factory, list
equality and ordering. NeoForge 21.1.267 parents retain their exact selector lists.
Both references in each index entry are weak, so the index alone cannot keep
either side alive. There are 32 independently locked groups of 128 direct slots.
A hit in a direct slot needs no lock. Live collisions use a weak-key map with
weak values under the group's construction lock. The lock covers construction
to keep simultaneous requests for an equal list from making different models.
FerriteCore's reload listener starts a fresh index at the point where it clears
the multipart map. A bake already in progress can finish only in its old index.
The patch has no hook in a draw, culling test, block state read or frame loop.
It does not alter FerriteCore's separate vertex, predicate or variant pools.

### Reproduce the lifetime check

Use Java 21, Python 3.11+, the cached ModDev dependencies and the private
.7 Compact directory in `$GAME`. From the root run

```sh
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-multipart.sh "$GAME"
```

The isolated Mixin check uses a mock mod list and tests both profile gates,
independent pins and both opt-ins. It verifies the installed JAR hashes and
the ordered application grouping. It transforms the real FerriteCore builder
and multipart hooks on NeoForge as well as the deduplicator and reload listener.
Tests cover equivalent and reordered lists, different predicates, forced hash
collisions, equal lists surviving a previous parent, four concurrent builders,
reload during a construction and reuse after collection. There is no game,
renderer, ModernFix eviction policy, pack precedence or full mixin stack here.

The replay uses 407 multipart blockstate files. Minecraft contributes 70,
Amendments 1, Chipped 119, Create 83, FramedBlocks 5, Macaw's Fences and Walls
113 and Supplementaries 16. The fixture groups identical JSON `apply` values
into 3,305 child descriptions. Each receives a synthetic six-face model.
Vertex arrays stay strongly held in both runs. A common predicate stands in
for actual matching. The counts below are tracked references, including equal
selectors that share a parent. They are not counts of distinct live game models.

| Retained by caller | Stock parent / child references | Trial parent / child references | Net heap saved |
|---|---:|---:|---:|
| One pass, all models | 407 / 3,305 | 407 / 3,305 | −0.024 MiB |
| One pass, every fourth model | 407 / 3,305 | 105 / 901 | 0.855 MiB |
| One pass, no models | 407 / 3,305 | 0 / 0 | Counts only |
| Eight passes, newest only | 3,256 / 26,440 | 407 / 3,305 | 8.324 MiB |

The last case deliberately supplies fresh child identities each pass without a
resource reload. The original cache kept all eight sets until reload. The trial
released all seven obsolete sets. Java heap growth after collection was 10.758
versus 2.434 MiB, including weak observation probes. A private repeat reproduced
the counts and heap deltas. This is a stress case. A session with stable child
identities or many live soft references can retain everything and pay the extra
index cost. The measurements give no whole-process memory credit.

| Thread CPU per batch, median of seven after three warmups | Stock ms | Trial ms | Private stock ms | Private trial ms |
|---|---:|---:|---:|---:|
| 8,192 identical requests | 2.189 | 1.866 | 1.915 | 1.948 |
| 8,192 requests rotating over 512 live keys | 2.170 | 1.981 | 1.732 | 2.063 |
| 2,048 new keys | 0.808 | 1.039 | 0.596 | 1.178 |

Timing varied with the run. New keys were slower in both. Rebuilding a collected
model on a return visit could also cause a hitch. Before enabling, compare alive
visits in both profiles with the same packs, settings and route after #3750 clears.
Include fences, walls, pipes, connected textures and overlapping selectors.
Travel away and return, reload a resource override, restore it and reconnect.
Compare bake counts, retained models, first draws, physical footprint, p95/p99
frame times, FPS and chunk rebuilds. Reject a rendering error, contention issue
or frame regression. Check the selector-list ownership and reload hook again on
every loader or provider upgrade.
