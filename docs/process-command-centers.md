# Process command centres: every diegetic process against the Cooking for Blockheads bar

Ian, 2026-12-07: "Audit every diegetic process, make sure there's an intuitive flow, that it can be done manually,
and that there's a multiblock version that acts as a command center (moving items automatically, but not shortcutting
timing, and shows stages for multiple tasks), and is generally more intuitive - all to the standard of Cooking with
Blockheads."

Audited 2026-12-07 against the process registry (53 processes, docs/process-registry.md), the code under
`mods/exile-core` and `mods/exile-tinkers`, and docs/processes.md. The live matrix is the **Hub** column and the
**Command centres** table of [process-audit.md](process-audit.md), written by `python3 tools/diegetics/audit.py`
from the registry's `hub` field and [tools/diegetics/hubs.json](../tools/diegetics/hubs.json).

## The bar

What Cooking for Blockheads does well, and what each hub is held to:

| Check | Cooking for Blockheads | Our rule |
| --- | --- | --- |
| **Manual** | Every appliance (oven, sink, fridge) works on its own | Every stage works alone at its station, by hand, with no hub. The hub is never the only road (soft gates) |
| **Pick** | The cooking table lists what you can make from every connected store; missing items show | One pick at the hub's rack: lit cards can be made now, dim ones are one short, from the room's chests, crates and your pack |
| **Moves** | The table pulls from the fridge and counters; the oven takes and gives through its slots | The hub carries the item from store to station and between stations, loading it as a hand would. The carry is seen: a carried ghost along a dust trail at walking pace |
| **Timing** | The oven still takes its time per item | Each stage runs at its station on the station's own clock. **The hub never makes a stage faster than the same station worked by hand at the same grade.** Hand strokes still speed a stage. Hub upgrades add courier speed, job slots and parallel stations, never stage time |
| **Stages** | The oven's slots show each item cooking | The hub's plate shows every job as a row of stage chips (done, running with time left, waiting, stopped with its why-mark); the panel's Jobs tab is the same table, filterable by stopped. Icon and figure first, words on hover |

The shared core that does this is one framework ([#2669](https://github.com/cybersicilian/exilecraft/issues/2669)):
the workshop table's batch grows into a job with a route of stages from the registry's `feeds`; a courier moves the
item; a stage board draws it. Every hub below is a consumer of it, not its own system.

## Findings

1. **Manual: all 53 pass.** Every process has steps, a how-to card, a test kit and a GameTest, and each station works
   by hand alone. Nothing needs a hub to be done.
2. **One hub is close to the bar: the lab.** The Chemist's bench picks from storage, sends each batch to an idle
   appliance that runs it in full time, and puts products in an out crate. It falls short only on stages: its panel
   shows one batch and a count of busy appliances, not a row per batch.
3. **The kitchen, the model for all this, fails it.** The Cook's Table cooks the dish on the table on its own clock
   (`Kitchen.cookSeconds`, faster with each appliance kind); the cooking pot, stove and kettle are only checked as
   present, so a dish skips their steps and time. One dish at a time, so no stages for several.
4. **Four chains have no hub at all**: the cellar (kegs, barrels, crocks, hooks), the kiln yard (form, dry, fire),
   the smithy chain (bloomery, hearth, arm, quench, assembly) and breeding in the greenhouse. Each is carried by hand
   between steps, and the only way to find what is ready is to walk to each block.
5. **Two hubs half meet it**: the apothecary (repeats from the shelves, but water, heat, bellows and bottling are by
   hand, and no view of the cauldrons together) and the textile room (drying racks outside the room, hides carried by
   hand, no drying rate shown).
6. **Three meet it by being one-stage**: the joinery's recipe rack and the Arcana study craft at once from storage,
   which is the Cooking for Blockheads table itself; the factory is Act 9's own command centre over machines.
7. **Twenty-three processes stand alone on purpose**, each with its reason in the registry's `standalone`: knapping
   and carving (the hand on the piece is the work), one-verb or one-wait processes whose multiblock is another
   machine (salt pan: evaporation tower #2341; rod holder: fish weir #2354), and storage, town and infrastructure
   blocks that hubs draw on but that have no stages.
8. **Intuitive flow**: twelve hand steps still surprise (the stump's second use, the bow drill's hidden odds, the pit
   kiln's lining checked only at lighting, a cold cauldron that looks fine, a too-cold forge blow that cracks, and
   more). They are listed with a fix each in [#2677](https://github.com/cybersicilian/exilecraft/issues/2677).

## Hub by hub

| Hub | Host | Act | Processes | Short of the bar | Issue |
| --- | --- | --- | --- | --- | --- |
| Lab | Chemist's bench | 0 | lab, flame test | Stages: a row per batch | [#2670](https://github.com/cybersicilian/exilecraft/issues/2670) (proof of the core) |
| Kitchen | Cook's Table | 1 | prep table, cooking pot, stove, tea kettle, cook's table | Moves, timing, stages: cook at the real appliances, several dishes | [#2671](https://github.com/cybersicilian/exilecraft/issues/2671) |
| Cellar | Larder | 1 | keg, fermentation barrel, pickling, larder | No hub: pick, fill, list days left | [#2672](https://github.com/cybersicilian/exilecraft/issues/2672) |
| Kiln yard | Built kiln, formed | 1 | clay forming, pit kiln, charcoal pit, kiln | No hub: carry drying to firing to chests | [#2673](https://github.com/cybersicilian/exilecraft/issues/2673) |
| Smithy | Trip-hammer forge, formed | 7 | crucible, blast furnace, forge, assembly, salvage, vise | No carrying between bloomery, hearth, arm, quench, bench | [#2674](https://github.com/cybersicilian/exilecraft/issues/2674) |
| Apothecary | Alchemy bench | 0 | cauldron, apothecary | Water, heat, draught, bottling by hand; no board | [#2675](https://github.com/cybersicilian/exilecraft/issues/2675) |
| Textile | Loom table | 1 | tanning, textile | Racks outside the room; no drying rate | [#2676](https://github.com/cybersicilian/exilecraft/issues/2676) |
| Greenhouse | Greenhouse, formed | 3 | genomics | No hub: cross, grow, read, replant | [#2678](https://github.com/cybersicilian/exilecraft/issues/2678) |
| Joinery | Carpenter's table, bench ladder | 0 | stump, recipe rack | Meets it (one-stage, from storage) | — |
| Arcana | Arcana bench | 1 | arcana | Meets it (one-stage, from storage) | — |
| Factory | Factory controller | 9 | factory | Stages partial (Works lists machines) | — |

Where a hub is a formed machine (kiln, trip-hammer forge, greenhouse), the hand road is the act before it: the pit
kiln and Act 0 crucible stay finite early (rule 5), and the hub is the multiblock version the same process grows into.

## Order of work

1. [#2669](https://github.com/cybersicilian/exilecraft/issues/2669) the core, proved on the lab
   ([#2670](https://github.com/cybersicilian/exilecraft/issues/2670)).
2. [#2671](https://github.com/cybersicilian/exilecraft/issues/2671) the kitchen, the one that names the bar.
3. The four with no hub, by act: cellar #2672, kiln yard #2673, then smithy #2674 and greenhouse #2678.
4. Apothecary #2675 and textile #2676.
5. [#2677](https://github.com/cybersicilian/exilecraft/issues/2677) intuitive-flow fixes, any time: they are tells,
   independent of the core.

## Keeping it true

A new process names its hub in its registry entry (`"hub": "<id>"`), or `"hub": "none"` with a `"standalone"`
reason. A hub's checks live in `tools/diegetics/hubs.json`; when a hub issue lands, set its checks to `yes` and run
`python3 tools/diegetics/audit.py`. The audit faults an unknown hub or a `none` without a reason, and counts every
process whose hub is short of the bar.
