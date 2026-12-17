# History, December 2026 (moved out of HANDOFF.md on 2026-12-05 to get it under 60 KB)

> This file is an index: it was over the 60 KB a file budget, so its text lives in the parts below (`history-2026-12/`), in their original order, each at most 24 KB and named by its first heading. Search them with `grep -rn <word> history-2026-12/`. Add new text to the part where its topic is (a list kept newest first starts in part 1). When a part passes 24 KB, move its tail to a new file beside it, `NNa-<first heading>.md`, and list it here.

## Contents

1. [Recent passes, 6 to 8 December (moved from HANDOFF.md § Current state, 9 Dec)](history-2026-12/01-recent-passes-6-to-8-december-moved-from-handoffmd-current.md)
   - [Current-state entries, 6 Dec](history-2026-12/01-recent-passes-6-to-8-december-moved-from-handoffmd-current.md#current-state-entries-6-dec)
2. [Current-state entries, 4 and 5 Dec](history-2026-12/02-current-state-entries-4-and-5-dec.md)
3. [Current-state entries, 4 and 5 Dec (continued): Rhev Boul's Emporium](history-2026-12/03-current-state-entries-4-and-5-dec-continued-rhev-bouls.md)
   - [Open work, in full](history-2026-12/03-current-state-entries-4-and-5-dec-continued-rhev-bouls.md#open-work-in-full)
4. [Older Deltas](history-2026-12/04-older-deltas.md)
   - [Moved from HANDOFF Current state, 2026-12-06](history-2026-12/04-older-deltas.md#moved-from-handoff-current-state-2026-12-06)


## Pointers moved from HANDOFF.md Current state on 2026-12-12

**Recent passes** (6-7 Dec, newest first; each entry in full, with its issues and code paths, is in [docs/handoff/history-2026-12-06-07.md](docs/handoff/history-2026-12-06-07.md)):
- 2026-12-08: the ticket sweep in three lanes (morning to evening), all **unbuilt**, play checks on [#2489](https://github.com/cybersicilian/exilecraft/issues/2489); each entry in full is in [docs/handoff/history-2026-12-08.md](docs/handoff/history-2026-12-08.md).
- 6 and 7 December passes (boss wreck, sky life, bestiary, settlements, process hubs, holders, anvils, districts, perks, Ice and Fire and more): [docs/handoff/history-2026-12-06-to-07.md](docs/handoff/history-2026-12-06-to-07.md).

Entries of 4–5 December and earlier summaries: [December history](docs/handoff/history-2026-12.md).

**Older entries of 1 to 4 Dec, a file per pass:** parts 21 to 132 of [docs/handoff/pack-state/](docs/handoff/pack-state/), newest last; `grep -rn <word> docs/handoff/pack-state/` finds one.


## Open-work detail moved from HANDOFF.md on 2026-12-15 (to keep it under 60 KB)

- [#3436](https://github.com/cybersicilian/exilecraft/issues/3436), [#3438](https://github.com/cybersicilian/exilecraft/issues/3438) — Graded storage (bench grade adds slots plus one trait) and every furnace a multiblock (dug pit kiln, hearth, smokehouse); the pack's own chest and barrel ([#3437](https://github.com/cybersicilian/exilecraft/issues/3437), closed: done in data, other mods' chests folded) ride on the same compile: design in [docs/plans/graded-storage-and-hearths.md](docs/plans/graded-storage-and-hearths.md) (Ian, 2026-12-12). Written unbuilt in b73ccba8 and 8be06ec9; #3436 rounded out unbuilt on 2026-12-12 (crates show their grade in fittings via `GradedBoxBlock`, chest and barrel recipes ask Construction 5 in `exile/recipe_skills/pack_storage.json` with Rough below it, `GradedStorageGameTest.madeCrateCarriesItsGrade`): compile Core, Commons and Command (`PackWoodCrates` and `PackWoodStumps` gained archwood, dreadwood and seven Twilight Forest woods), run `GradedStorageGameTest` and `SpecimenCaseGameTest`, then look at a crate and a chest of each grade and a stove's chimney breast in a client. Basket, sack and bound chest grade models: [#3441](https://github.com/cybersicilian/exilecraft/issues/3441).
- [#1648](https://github.com/cybersicilian/exilecraft/issues/1648) — Biome expansion (epic): #1661 and #1663 built (boot and export left), next #1667, #1669, #1670, #1671; their blocks and verbs [#3266](https://github.com/cybersicilian/exilecraft/issues/3266) gorse, [#3267](https://github.com/cybersicilian/exilecraft/issues/3267) resin tap, [#3268](https://github.com/cybersicilian/exilecraft/issues/3268) oak galls, [#3269](https://github.com/cybersicilian/exilecraft/issues/3269) cork oak, [#3270](https://github.com/cybersicilian/exilecraft/issues/3270) reindeer lichen, [#3271](https://github.com/cybersicilian/exilecraft/issues/3271) rock flour, [#3272](https://github.com/cybersicilian/exilecraft/issues/3272) black opal and gem pebbles, [#3273](https://github.com/cybersicilian/exilecraft/issues/3273) tar pits, [#3274](https://github.com/cybersicilian/exilecraft/issues/3274) termite clay, [#3275](https://github.com/cybersicilian/exilecraft/issues/3275) tepui endemics.

## The Welkin's first wave, moved from HANDOFF.md on 2026-12-17 (to keep it under 60 KB)

**Welkin first wave 12/15 (#3426):** compiled (`:exile-rules:test` WaterCapture, `:exile-core`/`:exile-wilderness` compileJava). `WelkinLifeGameTest` (6 tests) passes: starheath opens at night above 320 and gives a flower, bolts fuse summit sand to fulgurite, dew cairns stand in cloud, the star chart's rule holds only in the Welkin, the Starwatch dome keeps its log, the windspar family and Core's crate/stump/specimen case register. Windspar's own art in `tools/textures/designs_windspar.py` (placeholder script gone); crates and stores redrawn. Left in #3426: the client look (motes, fog, art in game, windspar on summits and Gale Isles), Every Compat's pick-up, windspar track textures (`gen_train_parts.py` reads the installed jar: rerun after the next pack install). Wind-flagged crown: #3540. Wilderness GameTests 55/56: #3541 (Core floor, not Welkin).

## Ian's overrule calls, moved from HANDOFF.md on 2026-12-17 (to keep it under 60 KB)

**Ian's overrule calls 12/15 ([#3485](https://github.com/cybersicilian/exilecraft/issues/3485)):** the last two build lines are done. **Spatial IO into Cyberspace** ([#2375](https://github.com/cybersicilian/exilecraft/issues/2375)): a captured build stands at full size in a bay in its owner's Cyberspace (`cyber/CyberBays`, `compat/ae2/CyberSpatial`, three `mixin/compat/ae2/Spatial*` mixins). AE2's spatial dimension is cut. Written against the AE2 19.2.20 and Cyberspace 5.0.2 jars and type-checked with `javac`; `CyberBaysTest` passes; no Gradle build or boot yet (#2375 open for that). **Formed machines in Blender** ([#2550](https://github.com/cybersicilian/exilecraft/issues/2550)): the pipeline is built (`tools/blender/sculpt.py`, `model_look.py`, `tools/multiblocks/sculpts/run.py`, docs/multiblock-look-and-panels.md § "The pipeline as built"), and the trip-hammer forge is sculpted as its proof (picture: `docs/media/formed/trip_hammer_forge.png`). The other machines are still on their cuboid models (#2550 open).
