# Acts 8-10: the End, the sky and the Reaches (2026-12-01)

The same pass as [acts-4-7.md](acts-4-7.md) for the last three act tabs ([granular-plan.md](granular-plan.md), #1376,
#1408). Read "Which tab a step sits in" there first: the End's own content sits past the Dragon, so most of the
ladder's Act 8 cells are steps of the Act 9 tab. Record only: no gate reads a node.
Sources: `tools/advancements/tabs/{ender_dragon,above_the_sky,hollow_star}.json`.

| Tab | Nodes | Required | Live today | Keyed on unbuilt content | Optional | Was (this morning) |
| --- | --- | --- | --- | --- | --- | --- |
| The Ender Dragon (Act 8) | 20 | 14 | 14 | 0 | 6 | 8 nodes, 6 required |
| Above the Sky (Act 9) | 23 | 16 | 13 | 3 (the war engines) | 7 | 13 / 8 |
| The Hollow Star (Act 10) | 9 | 9 | 1 | 8 (the cores, the Reach bosses, the Star) | 0 | 9 / 9 |

Act 8 is one short of fifteen and Act 10 is unchanged; both are explained under "Not done here".

## Pillars by act

**Bold** is required, plain is optional, *(hidden)* shows only once found, *(exists)* loads once its item registers.

| Pillar | Act 8 Ender Dragon | Act 9 Above the Sky | Act 10 The Hollow Star |
| --- | --- | --- | --- |
| Survive | **beacon, geiger** | **space_suit**, implant, hermetic_seal | none (#1076) |
| Settle | **essence_seeds** (the infusion altar) | ward_torch | none (#1074) |
| Build | **cannon_interface** | **factory_building** | none (#1076) |
| Make | deep_drill | **titanium_alloy** | none (#52) |
| Power | reactor, battery | **star_radar**, nebula_condenser | none (the Cannon is found, not built: Explore) |
| Store | **network, storage_bus, autocraft, requester, bulk_cell** | **ender_chest, shulker, spatial**, quantum_ring | none (#1077) |
| Move | airship | **rocket** | none (#1081) |
| Magic | none (see below) | **ender_jar** | none (#558) |
| Fight | **nether_star, dragon_falls**, apostle *(hidden)* | **dragons_breath**, **sapper_leviathan, crane_foreman, iron_harrier** *(exists)*, enderite, void_worm | **the three cores, escapement, crucible_wyrm, arc_tyrant, prism_choir, hollow_star** *(exists)* |
| Explore | **eyes, stronghold, the_end**, shipyard | **outer_end, orbit, moon** | **stellar_cannon** (reach it, 2026-12-03) |

## Act 8: The Ender Dragon, by strand

The tab covers the journey from the Nether Star to the Dragon. It includes work made possible by the star and the materials gathered along the way.

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| The star | **nether_star** | beacon, essence_seeds, geiger | apostle |
| The network | **network** | storage_bus, autocraft, requester, bulk_cell, cannon_interface | |
| The frame | **eyes** | stronghold, the_end | |
| Late works | | | shipyard, reactor, deep_drill, battery, airship |
| The boss | **dragon_falls** (from the_end) | | |

What changed in the old nodes:

- `eyes` asked for twelve eyes and the stronghold, and `dragon_falls` for the End and the kill: each is two nodes now
  (`eyes`, `stronghold`; `the_end`, `dragon_falls`). `stronghold` reads `#minecraft:eye_of_ender_located`, because
  YUNG's stronghold is `betterstrongholds:stronghold` and the old `minecraft:stronghold` never matched it.
- `shipyard` is optional and no longer holds the Dragon: the yard takes titanium plates, and titanium is an Act 9
  metal in today's ledger (`materials.csv` `chemlib:titanium_plate`; the plasma arc furnace that reduces it,
  `late-tech.csv` `celestech:plasma_arc_furnace`). `rocket` (Act 9) no longer waits on it.
- **Magic** has no step before the Dragon: the ender school opens with the End, the Ender Source Jar takes popped
  chorus and the archmage's book the ender reagent, so Magic's Act 8 cell is Act 9's `ender_jar`.

## Act 9: Above the Sky, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| The outer islands | **outer_end** | ender_chest, shulker, ender_jar | enderite, void_worm |
| The rocket | **titanium_alloy** | rocket, space_suit | |
| Above | **orbit** | moon, star_radar, spatial | nebula_condenser, quantum_ring, implant, hermetic_seal |
| Prometheum | **factory_building** | | ward_torch |
| The bosses | **sapper_leviathan, crane_foreman, iron_harrier** *(exists)* | | |

- `orbit` reads the dimension `rocketnautics:deep_space`, the id in the Cosmonautics jar. The old node (and the
  ledger's row) named `rocketnautics:space`, which no jar registers, so the node could never complete.
- `enderite` is live: Exile Wilderness registers the ore, raw enderite and the ingot (the ladder's Fight 8 cell still
  says designed, #1073). Displace is a trait, so the ingot is what the node reads.
- `hermetic_seal` is the implant held; whether it keeps a player breathing is #942's hook.

## Act 10: The Hollow Star

Nine nodes, as before: the three cores that open the act, the Stellar Cannon, the four Reach bosses and the Hollow
Star. Only the cannon is live: reaching the Stellar Cannon at the south pole ([../../stellar-cannon.md](../../stellar-cannon.md)),
since 2026-12-03 (it was placing CelesTech's, now the Portable Stellar Cannon). The plan's Reach nodes (per Reach: entered, its hazard answered, its exotic alloyed,
its resident rescued, its focus, its boss) need ids that do not exist yet: the ledger has the bosses and their keys
(`bosses.csv`) but no dimension, item or mob row for the Gearward, the Kiln, the Stormwire or the Prism, and the only
place the exotics appear is the alchemy map's reagents (`exile_core:<exotic>_reagent`, ingredient names, not items).
A node cannot name an id the ledger does not have (`check_ids.py`), and a guessed id would never load.

When the Reaches are built, each Reach adds five required nodes to the tab (twenty, with the nine here):

| Step | Reads | Needs first |
| --- | --- | --- |
| The Reach entered | `dimension` | a ledger row per Reach dimension |
| Its hazard answered | the gear's item | #1076 |
| Its exotic alloyed | `have` the alloy (spring steel, charged copper, starlit crystal) | #52, item rows |
| Its resident rescued | a hint or item from the rescue | #1074 (residents are town flags today) |
| Its focus made | `have` the focus | #736, #558 |

## What the check holds

`gen.py` refuses a tab that has no node for a pillar its ladder cell builds, or fewer than fifteen required nodes,
unless the tab's `gaps` says why (the rule is in [acts-4-7.md](acts-4-7.md)). Here that is Act 8's Magic and its
fourteen required, and Act 10's nine. Act 10's pillars are all designed, so the check asks for none of them yet; the
day a Reach cell is marked built or wired, it asks for that pillar's node.

## Not done here

- **Act 8 has 14 required, not 15.** The fifteenth is the shipyard once titanium is an Act 8 metal again, or the lead
  lining (#938), which has no item to key on.
- **Act 10's Reach nodes** wait on the Reach ids (above).
- **Act 8 Survive's lead lining (#938), Act 9 Settle's moon home (#1075), Make's carbide (#1080) and Magic's three
  mana implants (#558)** are designed or wired with no item to key a node on.
- Everything here is checked against the jars and the ledger only; #1251's boot confirms the criteria fire.

## Research capstones (Space Elevator batches, #3258)

Acts 8 and 9 each close their research tree (`tools/progression/generators/research/research.json`) on a large-batch capstone requiring every technology of that act; it unlocks world-wide automation patterns (never skipping a boss, #22 rule 4):

| Act | Capstone | Batch | Kits per unit | Unlocks (world-wide patterns) |
| --- | --- | --- | --- | --- |
| 8 | `exile:act8/ender_synthesis` (Ender Synthesis) | 2,000 | Seal Kit + Star Kit | `create:factory_gauge`, `create:redstone_requester`, `draconicevolution:crafting_core` |
| 9 | `exile:act9/orbital_assembly` (Orbital Assembly) | 2,500 | Orbit Kit + Seal Kit | `exile_core:factory_controller`, `exile_core:factory_port`, `merequester:wireless_requester_terminal` |
