# Shared Variant Data

[#3865](https://github.com/cybersicilian/exilecraft/issues/3865) · [Memory Budget](memory-budget.md) · [Nightly .10](https://github.com/cybersicilian/exilecraft/issues/3838)

## Compatibility Boundary

Each registry keeps every public block and item ID. All saved palettes, stack components,
recipe ingredients and outputs, tags, commands, drops and network keys keep their names.
Only the in-memory representation changes. Memory figures below describe **different,
overlapping workloads**. Adding them would double count. Whole-game memory, load time and
frame rates still need the paired release check.

Start with a wood. A log cut with a knife becomes that wood's stump through `LogStumps`.
The loot function copies `exile_core:craft_cells` back to its item and uses the block's own
loot sequence. A Minecraft item tag can accept several woods but cannot say which wood a
particular saved stack was. An item component can encode it, but existing recipes, mods and
saves can require the original item identity. Converting a wood axis to a block property
would also retain the combinations of wood and other state properties.

[The identity check](../tools/perf/variants/identity.py) reads installed and source definitions.
It verifies 81 four-facing stumps, 82 each of chests, barrels, crates and specimen cases,
409 exact self-drops and 328 exact recipe results. Oak's case keeps its unsuffixed legacy name.
It also checks all 112 wearable dye recipes against their existing color component definitions.
Separate casts, eggs, parts and third-party items get the same shared lookup and rendering
paths where eligible. Similar filenames alone never change their registration or behavior.

## Coverage

The inventory includes every provider independently, before pack priority or runtime conditions.
File counts include overrides. Some development files and installed files describe the same ID.

| Inputs | Model Files | Blockstate Files | Recipe Files | Loot Tables |
| --- | ---: | ---: | ---: | ---: |
| Managed .9 installation | 287,388 | 52,806 | 61,914 | 33,584 |
| Other pinned mods and generated server data | 20,820 | 8,373 | 16,952 | 9,688 |
| Checkout | 10,825 | 2,784 | 8,666 | 6,119 |

The scanner verified 435 installed mod archives against the managed manifest. Of 416 packwiz
pins, 401 matched that installation and 15 matched other local archives by hash. It also read
vanilla 1.21.1, 386 nested jars, four embedded zips, internal pack roots, resource packs,
generated resources, two generated server data roots, 21 source resource roots, two generated
source roots and five data packs. The generated server cache is a separate input, with its own
age and enabled mods. Runtime-only registrations and the active override order need the game.

Each scope emits `coverage.tsv`, `tables.tsv`, `recipe-ids`, `paths`, selector fixtures and
`invalid.json`. Coverage records explicit references including IDs that have no model. A
string reference does not prove a recipe is enabled. Missing references never prove that a
public ID is safe to remove. Progression exports serve tooling. Small integer levels already
reuse boxed values and specimen rows include the individual find's identity.

Four supplied files failed strict JSON decoding in the installation. One Beachparty parasol
definition and three Pam's cooked tofu rabbit recipes contained trailing data. Their filenames
remain in the inventory. The offline model reader also rejected three definitions with
missing model names in every configuration, `iceandfire:tinkers_fluid`,
`weather2:tornado_sensor_new` and `weather2:tornado_siren_manual`. Other loaders may
handle these resources. Leave them intact.

A read-only pass over an existing control-world copy verified SHA-256 before and after
reading the level, player data, 16 terrain region files (3,439 chunks) and five populated
entity regions (18 chunks). Eight other entity files were empty. The installed inventory
contained paths for **all 571 block IDs, 35 item IDs and five recipe-book IDs** observed
in the world. Thirteen records named `fluid` described an empty fluid, counted separately.

Adding 557 source structure templates brought the total to 1,177 block IDs, 3,416 distinct
block/property combinations and 39 item IDs. Across all inputs only one block lacked a
model definition. [The entity marker](../mods/monster-expansion/src/main/java/net/saksolm/monsterexpansion/block/EntityMarkerBlock.java)
explicitly returns `RenderShape.INVISIBLE`. There were 2,474 matches for named selectors
on 1,079 block IDs in the installed data. Matching filenames does not establish registry
completeness, multipart behavior or a successful save round trip.

## What Changed

### Furniture and Gameplay Tables

The grouped tables keep one namespace per group and one entry per exact path. Equal immutable
profiles share storage within a reload. Furniture materializes and caches its full scoring ID
at first use. Unqualified keys preserve their original spelling. State, exact, tag and namespace
precedence stays with the existing resolver. Foods keep their own IDs, servings and dish history.
Experience rows keep skills, order and values. No loader serializes the index.

Java instrumentation measured reachable bytes for each direct lookup table, including
keys and backing arrays. Shared skills, types and enum constants are excluded. These graphs
can include data reachable elsewhere. Each run loads fresh JSON into the old and new listeners
and checks every direct value, auxiliary rules where applicable, and empty reloads.

| Table | Direct IDs | Before | Loaded | All IDs Resolved |
| --- | ---: | ---: | ---: | ---: |
| Furniture, installed | 2,762 | 1,065,392 | 328,512 | 638,576 |
| Furniture, checkout | 6,288 | 2,462,824 | 700,120 | 1,405,680 |
| Food | 3,114 | 1,228,096 | 779,088 | 779,088 |
| Skill XP | 206 | 45,536 | 21,328 | 21,328 |
| Act XP | 212 | 43,176 | 26,912 | 26,912 |
| Machine XP, installed | 460 | 96,432 | 82,384 | 82,384 |
| Machine XP, checkout | 589 | 123,392 | 105,216 | 105,216 |
| Field Finds, checkout | 102 | 51,928 | 38,464 | 38,464 |
| Perk Uses | 21 | 6,232 | 4,528 | 4,528 |
| Genome Strips | 17 | 4,976 | 3,808 | 3,808 |

The checkout includes 3,526 more direct furniture rows than the installed sample.
The namespace index is used for furniture, food, skill XP and act XP. The other tables
reuse immutable values inside their existing maps. The index trades an extra lookup for
a smaller graph. Fully resolving all furniture still saves 43% in the checkout.

The stock pool stores IDs and acts in parallel arrays. A draw keeps one integer index array
and visits both act groups in their original order. Across 960 seeded rolls per case, the
results and next random values matched, including duplicate rows, empty input and linked
lists. Checkout stock after exclusions (10,186 entries) used 812,576 bytes, down from
1,016,280. Allocated bytes per roll fell from 129,669 to 42,224. The 10,179 installed
entries used 812,088 bytes, down from 1,015,648. Pools with fewer than four entries keep
the original list.

### Models and Blockstates

The client sizes each independent variant list for one to nine choices and keeps the original
allocation path for larger lists and invalid input. One definition can reuse an immutable
`Variant` only after a full equality check and a rotation identity check. Nonstandard list and
model classes pass through. Extra instance fields or non-final fields on `Variant` turn off
leaf sharing. Maps, lists, selector conditions and selection weights remain independent.

Repeated selector text can reuse an equal string in a weakly held table of 8,192 slots.
The table holds no models and a collection can discard it entirely. Leaf matching uses at most
4,096 temporary references per definition. A collision can prevent a saving. Neither pool can
substitute a different value.

The transformed Minecraft deserializers replayed 63,959 named and multipart sections,
including 494 Every Compat Handcrafted furniture files with 316,664 selectors. Five runs
matched on 1,046,226 ordered choices and 1,058,231 model entries, including weight, model
ID, UV lock and rotation matrix. The runs included Standard and Compact with sharing on
and off, plus Standard with selector sharing off. Five invalid inputs and 4,096 seeded
weighted selections also matched. Multipart sections were replayed separately in source order.
The check does not evaluate their predicates against registered block states.

ModernFix bounds the definition cache at 100 in the pinned version. For a mixed sample,
draw 3,200 installed definitions without replacement (seed 3865), then make 32 groups
of 100. Count each affected object once per group with instrumentation. This covers the
list backing arrays, model variants, resource locations and selector string objects, excluding
string backing arrays. All 32 groups shrank in each profile. Across the groups, Standard went
from 7,460,064 to 4,366,864 bytes, Compact to 4,366,920 bytes. The average difference was
about 94 KiB per group, with a range of 36,728 to 282,736 bytes. With the selector pool
disabled the Standard total was 4,727,064 bytes.

The first 100 furniture definitions make a separate, deliberately dense workload. Post-GC JVM
heap growth fell from 24,833,656 to 15,795,760 bytes on Standard and from 24,833,464 to
16,679,176 bytes on Compact. These measurements vary with GC and string deduplication.
Parsing the complete installed sample took 2.05 s of thread CPU before and 2.26 s after in
the Standard run. Holding every parsed definition at once exaggerates the live working set.

[The existing model index](model-files.md) can encode a repeated material path and a repeated
tail as two 14-bit indices. It considers the first underscore in the last path segment as a
possible split. Each word has to pay for its dictionary entry. Collisions and rare fragments
stay literal. Lookup checks exact characters without constructing a new name. Each listing
owns its dictionaries. Existing eligibility, pack overlay order and resource metadata still apply.

The isolated name storage for 278,406 model paths shrank from 11,404,192 to 5,027,352
bytes. For 49,112 blockstate paths it fell from 1,269,528 to 825,696 bytes. Those counts
include names from providers that may never use the index.

The file-backed replay used the relative archive root provided by SecureJar, 436 archives
including vanilla, and three generated folders in fixed order. Each run opened 266,869 files
and read 145,376,878 bytes. Sorted IDs and raw bytes produced SHA-256
`37871a22d085f5f4845b58020cdebc4d1645966b38bb2743e4b9a4a8b1714d9c`
in all five runs. This exercises real file providers with controlled ordering. In-game pack
priority, fallback providers and eligibility can differ.

| Mode | Previous Heap Growth | New Heap Growth | Difference | Index Build Time |
| --- | ---: | ---: | ---: | ---: |
| Standard | 22,240,480 B | 16,344,848 B | 5.62 MiB | 393 to 1,038 ms |
| Compact | 22,236,224 B | 16,349,048 B | 5.61 MiB | 302 to 514 ms |

Both comparisons use post-GC heap with the pre-existing index enabled on both sides.
The raw listing used 55,517,680 bytes. Each time is a single wall-clock observation on a
shared Mac. Index construction temporarily retains the input and pays extra CPU at reload.

### Tags and Recipes

Tag snapshots try four slots in the existing registry-local scratch table. Sharing requires
the same ordered sequence of tag references, including any duplicates. Rebinding discards
the table. The installed and generated direct membership fixture covered 42,840 item
holders and 41,552 block holders. Compared with the existing .9 sharing, distinct item sets
fell from 13,725 to 12,027 and block sets from 15,889 to 14,232. The replay checks ordered
contents and rebinding. Counts depend on identity hashes. Nested tags still need a game reload.

The rule index points an exact ID to its first rule. Every earlier wildcard still has priority.
It publishes an immutable ordered snapshot at reload and preserves the Ledger's output order.
Compare all 74,885 distinct recipe paths plus 18 pattern witnesses against both versions
of the rule listeners. The first match and its values agreed for all 74,903 inputs, including
1,125 hits for 75 installed skill rules and 1,136 hits for 81 checkout rules. The three sky rules
matched four inputs. Shuffled overlaps exercise exact, prefix, bare and general glob cases.

Median thread CPU per complete lookup pass in the checkout run fell from 85.8 to 0.92 ms for
skills (nine paired passes) and from 5.84 to 0.63 ms for sky rules (15 pairs). A warmed pass
allocated 199,306,696 and 13,798,024 bytes respectively before indexing and zero measured
bytes afterwards. General globs can still allocate. The index adds a small map at reload.
These timings cover lookup only. Recipe definitions, results and the order of the rules are unchanged.

### When a Stack Component Costs More

Run a synthetic 58,809-entry registry with Minecraft's patched registry and component maps
and minimal item and stack shells. For 4,000 variants in groups of eight, the incremental
registry plus one fresh stack per variant used 1,834,000 bytes with separate IDs and
975,752 bytes with one ID per group and an integer component. At four fresh stacks each
that reversed to 2,938,088 versus 3,327,840. At 16 it was 7,354,088 versus 12,735,840.

A new component on an otherwise empty stack cost about 104 extra bytes in both profiles.
An already patched stack cost about 16 extra bytes. Copies could share existing patches.
The crossover moved with registry capacity in a second trial of 16,384 variants in groups
of 64. The fixture excludes real item implementations, models, recipes and network costs.
It does not justify removing any existing public ID. New content whose identity is inherently
a property of the stack can follow the wearable dye pattern.

## Reproduce the Checks

Use Java 21, Python 3.11 or newer and the existing local NeoForge development dependencies.
The tests compile isolated files against installed jars, including the pinned ModernFix resolver.
The original listeners come from `e6de95877ae1680bff6ce7e0a892ff5a2016bd36`. Logging,
mod discovery and player-level access use stand-ins in the table tests. Unexpected player-level
access fails. The tests never register the pack, open a world for play or contact a server.

Set `GAME` to the managed .9 `.minecraft`, `COPY` to a disposable pre-change world copy and
`OUT` to a new scratch directory. Use the shared governor for local batches.

```sh
python3 -B tools/perf/variants/scan.py "$PWD" "$GAME" "$OUT"
python3 -B tools/perf/variants/saved.py "$PWD" "$COPY" "$OUT"
bash tools/perf/check-variant-data.sh "$GAME" "$OUT"
bash tools/perf/check-model-files.sh "$GAME" --variants "$OUT"
EXILE_TAG_BASELINE="$GAME/mods/exile_core.jar" bash tools/perf/check-tag-sets.sh "$GAME" pack-run/server/dynamic-data-pack-cache
bash tools/perf/check-derived-components.sh "$GAME" --variants
bash tools/perf/check-consolidation.sh "$GAME"
bash tools/perf/check-path-heap.sh "$GAME"
```

## Live Checks and Rollback

On the release owner's next cleared build, compare Standard and Compact against the same
pre-change copy with identical resource order. Include multiplayer with the matching dedicated
server. Run `StumpWoodsGameTest`, `StumpWorkGameTest` and the existing storage and crafting
tests. Check an occupied and waterlogged furniture group, rotate and replace pieces, place and
break each wood family, reopen the saved grid and inventory, and craft both exact and tagged
recipes. Compare ingredient display, Ledger unlocks, XP and drops before and after reload, save,
reopen and reconnect. Capture the [furniture probe](everycomp-models.md), process memory,
first-use time, reload time and frame times on the same route.

For a diagnostic restart, `-Dexilecraft.optimize.variantData=false` disables the model-leaf,
selector and list changes. The older `exilecraft.experiment.furnitureLeaves` flag supplies the
default when explicitly set. Use `-Dexilecraft.optimize.variantSelectors=false` to isolate text
sharing and `-Dexilecraft.optimize.variantPaths=false` to restore the previous path encoding.
The existing `modelPaths` and `tagSets` optimization switches disable their entire features.
For the gameplay tables and rule index, restore the previous build. No migration is required
for these representation changes.
