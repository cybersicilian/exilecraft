# Every Compat model ownership

See [Shared Variant Data](variant-data.md) for the later implementation and bounded cache measurements. The original census and in-game verification method follow.

[Memory #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Release #3750](https://github.com/cybersicilian/exilecraft/issues/3750) · 28 December 2026

**Keep the full sets.** The .7 parser creates equal descriptions separately. How many stay
reachable on the .8 furniture route remains unknown. ModernFix loads on demand. A global
pool could keep models alive past eviction. No production hook, new switch or RAM credit.

## Reproduce the census

The release operator h-d65612 owns all builds, launches and captures after Mac clearance.
The commands below only read a completed isolated Tester instance. From the checkout root
use Python 3.11+, Java 21 and the cached 21.1.267 ModDev artifacts. Supply the independent
operator pin for the managed manifest. Use a fresh run directory so logs and caches match.

```sh
python3 -B tools/perf/furniture_census.py "$GAME" "$PIN"
bash tools/perf/check-furniture-probe.sh "$GAME"
```

The script verifies the manifest, release marker and nine relevant JARs. The operator still
verifies the full package, helper, runtime settings and active packs. For the two .7 controls
the manifest SHA-256 was `5724fe596b2bd2c7b5c0f675cf9cd15566115b2a3f91c24a886ed312d4d33760`.
The seven external JARs also match pack metadata on main at 174fbb7b6. Exile Core and
Compat were checked against .7 only. Do not treat an interrupted build as .8.

Both .7 server censuses agree on 51,697 blocks and 2,405,090 states. Every Compat has
11,464 blocks and 735,230 states, Amendments 86,590 states, FramedBlocks 74,196 and
Handcrafted itself 60,948. Bakery's small cooking pot leads individual blocks at 25,728,
followed by the Abyssmarine brick wall at 9,720. Keep both. Rank proposed work by actual
retained objects and owner. The stock file lists only the largest 200 blocks.

Within the generated Every Compat namespace both profiles have 11,463 blockstate files,
124,183 model files and 12,313 texture files. The hc subtree has 80,813 block model files.
Registration and generated files need not correspond one to one. Both .7 logs report
21 generation failures in seven groups for Kaleidoscope Cookery. The first warnings name
stools lacking stripped logs. Recheck [#3744](https://github.com/cybersicilian/exilecraft/issues/3744)
and the other logged woods (chorus, ancient root, dreadwood, smoldering bamboo, corrupt
chorus and chip wood) on the next pin. Do not infer missing furniture from this warning.

| Generated hc selectors | Files | Keys | Identical wet/dry pairs |
|---|---:|---:|---:|
| Bench | 83 | 90,304 | 45,152 |
| Couch | 84 | 86,016 | 43,008 |
| Fancy bed | 84 | 86,016 | 0 |
| Chair | 81 | 11,016 | 5,508 |
| Table | 81 | 44,064 | 22,032 |
| Other pieces | 840 | 87,024 | 26,544 |
| Total | 1,253 | 404,440 | 142,244 |

The untransformed NeoForge parser replay found zero shared MultiVariant, list, Variant or
model ID identities across the equal pairs. No multipart files or unsupported pairs in
this input. The digest over sorted relative paths, NUL separators and binary SHA-256
file hashes was `e96f7f701b6c57ebbb8ba5035cd992429094e3a8dcb89c76d5bc54187422a856`.
A MultiVariant exposes its mutable list. Never intern it by equality alone. The bake cache
also uses the ID, transform and UV lock, so distinct parsed inputs can already share output.

## Measure residency before implementing a switch

ModernFix 5.28.0 dynamic resources was on in both logs. Its BlockStateModelLoaderMixin
caches up to 100 definitions across all packs. ModelBakeryMixin attempts cleanup every 200
ticks, targeting 1,000 entries in several maps while protecting permanent entries. The .7
logs counted 4,992 / 5,186 permanent top-level models in Compact / Standard, with 4,993 /
5,187 baked. Those are pack totals. Neither the cap nor those totals identify furniture.

For a separate QA visit only, include `tools/perf/FurnitureProbe.java` in the operator's
disposable `lab.exile` helper. Call on the client thread from the existing guarded Tester
route. Run census once after registry sync and snapshot at each named phase. The probe
does not request models, change the registry or retain a cache across calls.

```java
FurnitureProbe.census(java.nio.file.Path.of("logs", "all-blocks.tsv"));
note("furniture\t" + phase + "\t" + FurnitureProbe.snapshot(mc.getModelManager().getModelBakery()));
```

Run `python3 -B tools/perf/furniture_census.py "$GAME" "$PIN" --full "$GAME/logs/all-blocks.tsv"`.
The full list must have one unique row per block, match per-namespace counts, state sums
and each ranked row. Inspect registry-only and generated-only names against pack sources.
Archive the full list, generated digest, flags and ordered pack stack with the run.

Sample after initial reload, entry, drawing matching wet and dry pieces, 200+ settled ticks,
override reload, restore and reconnect. Confirm the relevant pieces actually drew. Treat
busy, inaccessible, unexpected or empty caches as missing coverage. The snapshot uses
ModernFix private fields and the bakery lock. Its fixture checks identity, separate pack
sources, block boundaries, ordered cache iteration, fresh caches and fallback. Validate
those fields on the actual transformed client. Compare equal and sameVariant within each
source, then hcRaw and sameBaked independently. Never add cache counts together. They
can overlap. Exclude missing models and check actual rendering before interpreting identity.

Only trial per-definition sharing of immutable leaves if repeated samples and retained
heap justify it. Keep selectors, sources, transforms, weights, fluids and block identities
independent. Reject subclasses, multipart, unsupported pack overrides and weighted lists.
Keep generatedFolders, modelPaths and exactVariants fixed. Leave exile.compactBenches off.
Stop on an existing shared result, retention growth or a gain within stock noise.

## Existing .7 controls

The operator's 7-compact-near-six and 7-standard-route evidence under night8/lab/runs
covers two focused 143.82 m integrated flights per process at 1708 × 960. Values below
use covered move1 and move2 windows, physical and post-GC heap in GiB, p99 in ms.
Stalls count frame intervals over 100 ms from the helper's nanosecond files.

| Profile and visit | Physical median | Peak | Process high water | Post-GC median | p99 | Stalls |
|---|---:|---:|---:|---:|---:|---:|
| Compact 6 GiB 1 | 10.854 | 10.880 | 10.880 | 4.166 | 30.49 | 3 |
| Compact 6 GiB 2 | 10.788 | 10.795 | 10.880 | 4.773 | 30.62 | 2 |
| Standard 8 GiB 1 | 23.948 | 24.060 | 24.067 | 5.584 | 65.81 | 6 |
| Standard 8 GiB 2 | 23.910 | 24.041 | 24.067 | 5.858 | 84.32 | 6 |

Stock Compact 4 GiB exhausted heap. The separate 6 GiB control used 6/5 distances and
shaders off. Standard used shaders with four link errors. These runs did not isolate
furniture or attribute native pixels. They cannot establish a multiplayer gain.

For a qualifying .8 trial, use fresh processes with no probes, one recorder and identical
heap, route, graphics, overrides and switches. Compare stock, each candidate, combined,
then stock again. Include both living visits, reload and rejoin. Capture the table above,
GC, native pixel ownership, missed samples and visual parity. Reject any regression with
vanilla rendering, Sodium, Iris, pack changes, placement, dye, occupied beds, waterlogging,
break drops, recipes or reconnect. Record unexercised paths. Keep the four GiB failure
separate from any larger-heap comparisons.

## Why leave the content intact

- Skyroot exemplars in Handcrafted 4.0.3 use cutout geometry and separate textures.
  Table sheets have nine distinct size/alpha masks, bed sheets four, bench and chair
  cushions two each including bare. Couch cushions have one mask but 16 distinct RGBA
  textures. A single multiply tint has no established pixel parity. Retain texture
  selection and occupied geometry. A four-dye filter would exclude 255,840 keys and
  95,664 equal pairs, leaving 46,580 equal pairs. No filter was applied.
- The seven Amendments adapters for bell, chain, covered, cross, festive, striped and
  tavern each have 1,536 states. Their six supports are block, post, wall, palisade, beam
  and stick. They track water, facing, lit and light level. Macaw's craftable wall
  versions face opposite the placer and emit 15, with facing alone. All seven generated
  block tags pair the original lantern with its Amendments adapter.
- `tools/perf/wall_lanterns.py` found no placed adapters in the two .7 Tester worlds.
  A separate literal ID scan covered those player and level files, 8,570 region chunks,
  111 entity chunks, 9,908 packaged structures, 67,119 recipes and 22,195 tags from
  top-level mod JARs and generated data. Macaw wall IDs appeared in both worlds.
  No adapter hits outside the tags in that scan. This excludes other saves, indirect
  references, nested JARs, unsupported region encodings and shared server inventories.
- No change to blocks, properties, dyes or shared saves is authorized. Require Ian's
  informed approval, a tested total remap on copies, paired clients/server, rejoin,
  rollback from untouched backups and a measured benefit before any content change.
