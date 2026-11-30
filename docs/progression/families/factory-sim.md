# factory-sim: the simulation engine and the three factory mods

Ian, 2026-11-30: "fit Satiscraftory, Minetorio, Resource Nodes into the progression, making sure it fits overall
into the system, works on the same simulation mechanism, uses existing systems, and supplements content", then "I do
want all the content to move to a simulation engine ideally" and "adjust and modify your content map and tier splits
to accommodate all of this". The engine is `docs/simulation-engine.md`; this page is the family's content.

| Mod | Namespace | Version | License | Where |
| --- | --- | --- | --- | --- |
| Manifold (engine) | `manifold` | port of 0.6.2-alpha (26.1.2) | GPLv3 | `mods/manifold` |
| Satiscraftory | `satiscraftory` | port of 0.6.2-alpha (26.1.2) | GPLv3 | `mods/satiscraftory` |
| Resource Nodes | `jd_resource_nodes` | fork of 1.1.1 (NeoForge 1.21.1) | Apache-2.0 | `mods/resource-nodes` |
| MineTorio | `minetorio` | 1.21.1-0.1.0-beta.112 (CurseForge 1771001, file 9862268) | All Rights Reserved, closed | `pack/mods/minetorio.pw.toml` |

Ledger: `ledger/factory-sim.csv`. The many-roads principle (README § Principles) is what lets these stand beside
Create: each kept piece names its lens and its verb, and must play differently from the road it sits beside.

## Resource Nodes: depleting throughput, purity, Act 7 remediation

Ian: throughput "should deplete" and "can be remediated with Act 7+ technology"; purity stays.

- **Where.** Pack ores become nodes (Resource Nodes' custom node definitions): each act ring's own ores, a node
  every few hundred blocks, purity weights impure 60, normal 30, pure 10. The mod's own vanilla-ore nodes are off
  where a pack ore replaces them (emerald nodes off: emeralds are a gem only).
- **Depletion (the fork's one rule, `NodeStrain`).** A node has a reserve set by purity (impure 64 harvests, normal
  160, pure 400; each harvest yields 1, 2 or 4 as the mod does). Each harvest adds strain, and the refill time
  stretches with strain (`base × (1 + strain / reserve × 3)`); at the full reserve the node is **spent**: it stays
  its base block and stops refilling. So an early node is a rich vein that slows, then ends (rule 5, finite early).
- **Remediation is a condition: strain.** Anything that delivers strain relief through the node's API answers it
  (README § Principles, open problems); the pressurizer is the first known road, and a ritual, a fertilizer or a
  contraption can be another.
- **Remediation, Act 7.** The **node pressurizer** (Satisfactory's resource well pressurizer; Engineering 46, an
  Oritech motor and a Crafts & Additions capacitor, the weave) sits beside a node or spent node and burns power to
  take strain off: at its rated draw a node holds steady at its pure rate, so a node becomes infinite only by
  spending power, from Act 7.
- **Harvesters.** By hand and Create drills (Acts 0+, live), the Satiscraftory miner (Act 6, simulated). Mining a
  node trains Mining like ore.
- **Scanner.** The mod's V-key scanner is off; Satiscraftory's resource scanner item finds nodes and shows purity
  (Exploration).

## Satiscraftory: port and fold in

| Piece | Verdict | Act | Lens and verb |
| --- | --- | --- | --- |
| Resource scanner | Keep (finds nodes and shows purity; its shader is adapted from Scannable, credited) | 1 | knowledge: sweep for nodes |
| Build gun | Keep (place from your inventory at reach, a material cost; demolish for a refund) | 2 | build: place at range |
| Miner on a node | Keep, mines Resource Nodes' nodes into the engine | 6 | tech: simulated extraction |
| Container (rate-limited bridge) | Keep: the engine's edge to chests, Create funnels and AE2 | 6 | tech |
| Biomass burner | Keep: the engine grid's first generator, fed from the fuel table's organic fuels | 6 | husbandry: burn the harvest |
| Power poles and cables | Keep: the engine's grid (W, FE at its edges); IE overhead wire stays Acts 3-6 | 6 | tech: simulated power |
| Lane belts, splitters, mergers | Keep (Ian: lanes from Act 7) | 7 | tech: simulated long-haul throughput |
| Machine (constructor) | Keep, recipes from pack data; its recipe menu stays until stations pick recipes by out-crate sample (#693) | 7 | tech |
| Its resource nodes | Merge into Resource Nodes (one node system) | - | |
| Its plates, rods, screws, wire, cable | Merge into the pack's `#c:` items; screws stay if nothing makes them (an iron part) | - | |
| Its tier unlocks | Cut: research does it (below) | - | |
| Its flat MW power | Cut: W and FE (#35) | - | |

## MineTorio: the audit

MineTorio is all of Factorio: 311 items, blocks and mobs, 190 technologies, its own pollution, power, belts,
trains, robots and biters. Ian: take what we lack and merge it in as systems. Its config turns pollution, biters and
research off one by one, and its technologies are data (`data/minetorio/technology/*.json`: prerequisites, kit
ingredients, count, time, unlocks), so the engine reads the same format.

**Taken: what the pack lacks**

| What | How it is merged | Act |
| --- | --- | --- |
| **Research**: labs, kits, a tech tree, a world-wide queue | Reimplemented on the engine: a lab is a consumer fed by lanes or containers, reading technologies in MineTorio's JSON format from `data/<ns>/technology/`; the tree is the pack's (one tree in the Ledger, #22), one kit per act: brass (1), Shardglass (2), gearwork (3), foundry (4), echo (6), star (7), seal (8), orbit (9). MineTorio's own research off (`ENABLE_RESEARCH=false`), its lab and 190 technologies hidden | 1-9 |
| **Biters**: biters, spitters, worms, flyers, burrowers, bombardiers, chargers, tankers, nests that expand | Kept from the jar. Their sizes follow the world's cumulative pollution (evolution, #1115); waves come through Exile Core's invasion framework, drawn by Exile Core's air (MineTorio's pollution off), and **Smog Night** (raid 8) is theirs. Breaches stay repairable (`BITERS_DESTROY_MACHINES=false`) | 3 (small) to 7 (behemoth) |
| **The biter dimension** and its gate | Kept: an expedition world, four times the nests and rich nodes, reached through the gate | 7 |
| **Queen and overmind** | Bosses of the biter dimension; each gets a rung and a core in the bosses family | 7, 8 |
| **Numeric signals**: arithmetic, decider and constant combinators, red and green wire, display panel, speaker | Kept as the numeric road beside the four boolean wire colours (#22) and CC: Tweaked's programs; a spike checks they read Create and engine containers | 4 |
| **Combat drone capsules** (defender, distractor, destroyer) | Kept as Summoning's tech road | 5-7 |
| **Spidertron** and its remote | Kept as the late legged vehicle | 9 |
| **Withered leaves** | Exile Core's air withers leaves into MineTorio's withered leaf blocks (its own tree-killing off) | 3 |
| **Production and pollution stats** | Reimplemented from engine rates as the Ledger planner (#22) | 1 |

**Cut: the pack already has a road from the same lens with the same verb (rule 1: same lens, same verb)**

| MineTorio | The pack's road |
| --- | --- |
| Belts, underground belts, splitters, inserters | Create (0-6), lane belts (7+) |
| Rails, trains, stops, signals, wagons | Create trains, Steam 'n' Rails |
| Logistic and construction robots, roboports, logistic chests, blueprints, planners, ghosts | AE2, Create packages and frogports, Create schematics, Schematic Energistics |
| Poles, substations, boilers, steam engines and turbines, solar, accumulators, heat pipes, nuclear, power switch | Crafts & Additions, Oritech, Ender IO wires, Create: New Age, FE breakers (#1117) |
| Pumpjack, refinery, chemical plant, barrels, oil, sulfur, plastic | Oritech's refinery and oil springs, TFMG |
| Drills, furnaces, ore patches and deposits, offshore pump | Resource Nodes, Create, the ore table; infinite water waits for Act 7 |
| Modules and beacons | Drive shards and echo cores (#1116) |
| Armor and equipment grid | Tinkers gear, prefabs, CelesTech implants (rule 6); equipment ideas go to the gear family |
| Guns, ammo, grenades, turrets, artillery, tank, car | The gun line, Superb Warfare, Create Big Cannons |
| Rocket silo and satellite | Cosmonautics; the satellite becomes the orbit kit's source |
| Radar, chunk loader, chests, lamps, pipes, landfill, repair packs, wrench, copy tool, hand-craft queue | Create, Exile Core, stations (chunk loading is never offered) |
| Intermediates (plates, gears, sticks, cable, circuits, engines, battery) | Merged into the pack's `#c:` items by Almost Unified; the rest hidden |
| Guide book, Factorio art from an installed copy | Hidden; art off (the Ledger explains) |

Concrete and hazard concrete stay as looks (a Chipped group, decor family).

## The content map, re-split

New rows by act. Act 6, the thinnest act per level (#1092), takes the engine's first pieces.

| Act | New |
| --- | --- |
| 0 | Resource nodes in every ring (depleting); unloaded Create lines keep running at measured rates |
| 1 | The lab and brass kits; resource scanner; the planner |
| 2 | Build gun; Shardglass kits |
| 3 | Small biters and their nests wake where the air is bad; withered leaves; gearwork kits |
| 4 | Combinators and numeric signals; medium biters and spitters; foundry kits |
| 5 | Worms and flyers; defender capsules |
| 6 | Miner on a node, container, biomass burner, power poles (the engine's grid); big biters; distractor capsules; echo kits; echo cores (#1116) |
| 7 | Lane belts, splitters, mergers, constructor; node pressurizer (nodes become infinite on power); biter dimension and the queen; behemoths; Smog Night; destroyer capsules; star kits; geothermal vents (#1118); breakers (#1117) |
| 8 | The overmind; seal kits |
| 9 | Spidertron; orbit kits; factory halls run on the engine |

The pacing overlay (`pacing.json`) carries these as moves with reasons; `pacing.py report` is the check that no act
became a crowd or a valley.

## Open in this family

Epic #1139: engine port #1140, Satiscraftory #1141, Resource Nodes #1142, two clocks #1143, adapters #1144, research #1145, MineTorio into the pack #1146, Flywheel #1147, ledger and pacing #1148. Related: #1115 (cumulative pollution sizes the biters), #1116 (echo cores), #1117, #1118, #22.
