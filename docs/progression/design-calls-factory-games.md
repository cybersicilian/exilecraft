# Factorio and Satisfactory: what we take, what we already have, what we cut

Ian, 2026-11-30: "look at satisfactory-esque content and factorio content and how we can bring that in to our
progression". This page sorts every signature mechanic of the two games against the pack and the rules in
[README.md](README.md) § "Rules every family follows". The earlier plan is #22 (patterns, research kits, the
Artificer's Lab, the factory planner, pollution raids); this page keeps it and settles what it left open.

## The finding

The pack already has nearly all of the two games' **hardware**: belts, inserters and assemblers (Create), trains
(Create, Steam 'n' Rails), logistics bots (AE2, Create packages and frogports), blueprints (Create schematics),
circuits (#22 wiring, CC: Tweaked), resource nodes and a node drill (Oritech, Act 8), finite oil springs (Oritech,
Act 7), factory buildings (Factorissimo-style halls, Act 9), pollution with scrubbers and pollution raids (Exile Core,
`docs/invasions-and-defense.md`), one rule per planet (the Reaches, #1076), and one unit system (#35).

What is missing are the **loops** that make those games feel like themselves:

1. Research paid for by what your factory makes (Factorio's science packs). Planned in #22, not built.
2. Seeing your rates (Factorio's production stats, Satisfactory's per-machine efficiency). Planned in #22, not built.
3. A reason to pick *where* you build (Satisfactory's node purity and fixed sites). Partly there (Oritech nodes).
4. Found boosters that make exploration feed the factory (Satisfactory's power slugs and somersloops).
5. Pollution that the land answers (Factorio's absorption by trees and terrain). The air model has emit, spread and
   decay, but nothing absorbs.

## Mechanic by mechanic

Verdicts as in `docs/inspiration/`: **Take**, **Change** (reshaped to a system we have), **Fold in** (already ours),
**Cut** (breaks a rule).

| # | Mechanic | From | Verdict | Where it lands | Act | Rule check |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Science packs and labs | Factorio | **Take** (#22) | The Artificer's Lab eats one research kit per act; a kit's recipe is sequenced assembly, so only a line makes it. Research turns an act's hand recipes into patterns machines may run. The act's last research takes a big batch (Satisfactory's Space Elevator phase folded in: one system, not two) | 1+ | Bosses open acts; research never skips one (#22 rule 4) |
| 2 | Learn by hand first | Factorio's handcraft, Satisfactory's build gun | **Fold in** (#22) | Hand-crafting at the station writes the pattern | 0+ | Skeuomorphic first |
| 3 | Production stats, efficiency | both | **Take** (#22) | Engineer's goggles show a machine's rate and how busy it is; a Ledger page totals an area's inputs, outputs, stress, J and pollution | 1+ | Verbs, not numbers: this shows numbers, it adds no tier |
| 4 | Resource nodes with purity | Satisfactory | **Cut** (Ian, 2026-11-30) | Oritech's nodes (Act 8) and IE's finite mineral veins (Act 6) get a purity (impure, normal, pure) read by IE's core sample drill and the survey desk. Purity is placement, so the verb is "find the good site" (Exploration), not a better machine | 6, 8 | Finite early: IE veins stay finite; nodes stay Act 8 |
| 5 | Fixed sites for infinite things | Satisfactory (water and oil extractors, geothermal on geysers) | **Change** | Every Act 7+ infinite source is site-bound: Oritech oil springs (have), nodes (have), and one new site: **geothermal vents**, a Nether and deep-dark feature that runs a steam turbine with no fuel | 7 | Finite early; heat already has rungs |
| 6 | Overclocking with found shards | Satisfactory (power slugs, power shards) | **Change** | **Drive shards** found in Starfall crater digs and Act 6+ ruins, never crafted. One shard in any machine's upgrade slot: faster, more power, more pollution. At most three per machine | 3+ | Verbs, not numbers: one trade-off verb (rush), not a module tier ladder |
| 7 | Production amplifier | Satisfactory (somersloops) | **Change** | **Echo cores**: a boss and legendary drop, a handful per world. In a machine, it doubles the output at four times the power. The doc's "rare factory boosters" | 6+ | Coins can't be made: never in a mint or press; finite |
| 8 | Speed, productivity, efficiency modules | Factorio | **Cut**, replaced by 6 and 7 | One booster system, found not crafted | - | One mod per job; module tiers are numbers |
| 9 | Pollution absorbed by land | Factorio | **Take** | Trees, leaves, grass and water absorb air per chunk; deserts and stone absorb little; felling a forest near a factory brings raids sooner | 3+ | Hooks into the air model; Dynamic Trees are the trees |
| 10 | Raids that grow with total pollution | Factorio's evolution | **Fold in** | The raid pressure already reads the pollution line; add a world total (cumulative pollution) to the raid tier | 3+ | One threat system |
| 11 | Fuses that trip | Satisfactory | **Take** | An FE network drawing more than it makes trips its **breaker** and stops until someone resets it (Create already stalls an overstressed shaft, so this is the same lesson on the Act 7 FE network) | 7 | Skeuomorphic: a block you walk to and throw |
| 12 | Quality | Factorio: Space Age | **Fold in** | Tinkers grade is our quality. Machine-made parts are grade 0; a skilled hand at the station rolls grade. Automation is quantity, the hand is quality | 0+ | Keeps skills worth having after automation |
| 13 | Recycler | Factorio: Space Age | **Fold in** | Teardown (#37, #925) is the recycler; research automates it at the engineering bench's act | 3+ | One salvage table |
| 14 | Spoilage | Factorio: Space Age (Gleba) | **Fold in** | Food shelf life already does it | 0+ | |
| 15 | Planets with one rule | Factorio: Space Age | **Fold in** | The Reaches (#1076) | 10 | |
| 16 | Alternate recipes from hard drives | Satisfactory | **Cut** | A found **data core** in a crater dig grants a research or a pattern instead | - | Rule 1: one recipe per output |
| 17 | AWESOME Sink and coupons | Satisfactory | **Cut** | Surplus goes to teardown or to townsfolk orders | - | Coins can't be made; coupons would be minted currency |
| 18 | Biters' nests near the factory | Factorio | **Fold in** | Frontier spawners and raid targets (`polluter`) already do it | 3+ | |
| 19 | Factory in a box | Factorissimo | **Fold in** | Factory halls (Act 9, `docs/factory-buildings.md`) | 9 | |
| 20 | MAM: research by found things | Satisfactory | **Fold in** | Research by study and teardown (#37) feeds the same Ledger tree | 0+ | |

## Mods considered

None installed by default; each fails a rule or repeats what we have. Checked 2026-11-30.

| Mod | What it is | Call |
| --- | --- | --- |
| [MineTorio](https://www.curseforge.com/minecraft/mc-mods/minetorio) (NeoForge 1.21.1) | Factorio's whole tech tree, labs and science packs | Cut: a second tech tree beside the Ledger (rule 1), Factorio's packs, not our acts |
| [Researchd](https://modrinth.com/mod/researchd) (NeoForge 1.21.1, alpha) | Factorio research as a library, data-driven | Worth reading for its data model; not installed (alpha, extra library, the tree belongs in the Ledger) |
| [Satiscraftory](https://www.curseforge.com/minecraft/mc-mods/satiscraftory-mod) | Satisfactory miners on nodes | Cut: not on 1.21.1; Oritech's nodes do it |
| [Resource Nodes](https://www.curseforge.com/minecraft/mc-mods/resource-nodes) (NeoForge 1.21.1) | Renewable ore nodes with purity | Cut: a second node system beside Oritech's, and it makes ore infinite before Act 7 |
| [Overdrive it](https://www.curseforge.com/minecraft/mc-mods/overdrive-it) (NeoForge 1.21.1) | Overclocks any mod's machine, with heat and wear | Not installed: Ian chose our own upgrade slot (design call 2) |

## Design calls

Ian answered 2026-11-30 (question cards).

1. **Research kits and the batch phase are one system** (row 1). Applied: the act's last research is the Space
   Elevator moment. **Research itself waits (Ian: "not yet")**: #22 stays parked; only the small additions land now.
2. **Overclocking: build ours** (row 6, Ian). Drive shards on an Exile Core upgrade slot that reads our pollution
   table and J/W, so it works on Create, Oritech and IE alike. Overdrive it is not installed.
3. **Node purity: no** (row 4, Ian). IE's veins and Oritech's nodes stay as they are; row 4 is cut.
4. **Geothermal vents: yes** (row 5, Ian), Act 7.
5. **Breakers on the FE network: yes** (row 11, Ian), Act 7.
6. **Land absorbs pollution: yes** (row 9, default; completes a system we have), with the cumulative raid tier (row 10).
7. **Echo cores: yes** (row 7, Ian), boss and legendary drops only.

## Build order

1. Land absorption and the cumulative raid tier (rows 9-10), #1115.
2. Drive shards and echo cores (rows 6-7): one upgrade slot, two items, #1116. *Built 2026-11-30 (Exile Core `boost`), unrun; calls in
   `design-calls-sweep-1130.md`.*
3. Breakers (row 11), #1117.
4. Geothermal vents (row 5), #1118. *Built 2026-11-30 (Exile Core vent and vent cap on Create's boiler), unrun; calls in
   `design-calls-sweep-1130.md`.*
5. Later, when Ian unparks it: the Artificer's Lab, kits, patterns and rates (#22).
