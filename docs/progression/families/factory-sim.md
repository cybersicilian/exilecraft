# factory-sim: the simulation engine and the three factory mods

Ian, 2026-11-30: "fit Satiscraftory, Minetorio, Resource Nodes into the progression, making sure it fits overall
into the system, works on the same simulation mechanism, uses existing systems, and supplements content", then "I do
want all the content to move to a simulation engine ideally" and "adjust and modify your content map and tier splits
to accommodate all of this". The engine is `docs/simulation-engine.md`; this page is the family's content.

| Mod | Namespace | Version | License | Where |
| --- | --- | --- | --- | --- |
| Manifold (engine) | `manifold` | port of 0.6.2-alpha (26.1.2) | MIT | `mods/manifold` |
| Satiscraftory | `satiscraftory` | port of 0.6.2-alpha (26.1.2) | GPLv3 | `mods/satiscraftory` |
| Resource Nodes (cut 2026-11-30) | `jd_resource_nodes` | was a fork of 1.1.1 | Apache-2.0 | removed |
| MineTorio | `minetorio` | 1.21.1-0.1.0-beta.112 (CurseForge 1771001, file 9862268) | All Rights Reserved, closed | `pack/mods/minetorio.pw.toml` |

Ledger: `ledger/factory-sim.csv`. The many-roads principle (README § Principles) is what lets these stand beside
Create: each kept piece names its lens and its verb, and must play differently from the road it sits beside.

## Resource Nodes: cut (2026-11-30)

Ian, 2026-11-30: "Universally, I don't like the ore system in the vision of the mod I have." Resource Nodes (our fork
in `mods/resource-nodes`), its depleting nodes (`NodeStrain`), the node index, the configurator and the Act 7 node
pressurizer left the pack, with its config, recipes and the `exile_ores:node_*` features (#1142, #1221 closed). Its
ledger rows stay as cuts. Of Satiscraftory he said "I like that quite a bit and want to also preserve it, though the
infinite ore patches will have to be tweaked", and asked for "resource scanners on [buildings] (and also as a map
filter) that dictates throughput" and "some sort of world generation cue to indicate it far enough out". So there are
no special node blocks: ore is the world's ore.

- **A miner reads the ground (#1271).** Its resource scanner counts ore blocks by kind (`#c:ores/<kind>`, so every
  mod's ores count) in a 13 by 13 column under its drill head, down to the bottom of the world
  (`factory_component/miner/GroundScan`). **The player picks the ore**: every kind with at least 6 blocks is offered,
  commonest first, and sneak-use on the miner with an empty hand moves to the next (`OreChoice`; the actionbar reads
  "iron: 45 ore, 15/min (1 of 3)"). A new miner mines the commonest; the pick is saved, holds through rescans, and falls
  back to the commonest if the ground stops offering it. The output is the picked kind's ore block's own drop (raw ore
  or gem), and that kind's count sets the pace (`OreRichness`): one item a minute per 3 ore blocks, at most 120 a
  minute (Satisfactory's Mk1 on a pure node); placing is refused with the count only when no kind reaches 6. Ordinary
  iron ground gives about 15 a minute; a deposit 60-120. One miner to a patch: a column another miner reads is refused.
  It removes nothing; it scans when placed and again once a day while loaded, and runs unloaded on the engine at the
  cached pace of the picked kind.
- **Rich deposits, far out (#1271).** `datapacks/exile-ores` (`gen_ores.py`, `ore_table.json` key `deposits`) places
  `exile_ores:deposit_<ore>` for coal, copper, iron, zinc, redstone, tin, gold, lapis, diamond, nickel and lead: one
  chunk in 128 for each ore, held by `exile_wilderness:ring` to the Frontier ring or beyond (diamond the Hardlands,
  nickel the Outlands). Exile Wilderness's `exile_wilderness:deposit` feature puts 4-6 veins of the ore (size 24) at
  its own depths, and on the ground above a **tell**: a boulder of the host rock (cobblestone and stone, or cobbled
  deepslate and deepslate) with the ore showing through, sunk into the ground, so rich ground is read from the surface.
  `check_datapacks.py` fails a deposit held nearer spawn than the Frontier. The Nether has none.
- **Yield preview (#3871).** At Mining 45 a pulse also samples the selected ore in the 13×13 column below the player's feet. Stand where the drill head will go and rescan after moving. The dial shows the base rate per minute before speed upgrades. Hover for the block count and six-block minimum. Claimed means a loaded miner overlaps the column. Unread means part of the column is unloaded. The server checks the same ground and overlap rules as placement.
- **The scanner is a map filter (#1271).** The resource scanner's radial lists the kinds of ore; a scan counts that
  ore in every loaded chunk within 16 chunks from each section's palette (nothing loaded, nothing walked block by block)
  and the HUD draws the counts top-down, north up (`ResourceScanMap`), and marks chunks with at least twice the median
  on its bearing bar (`RichnessMap`). The pack has no world-map mod with an overlay API, so the scanner draws its own;
  a filter on the Wilderness minimap is #1329.
- **Presence first, richness at Act 6 (#2370).** Seeing the unseen is Act 6's signature (prospecting), so at Act 4 the
  scanner says only which chunks hold the kind: every such chunk shades alike and none is marked rich
  (`RichnessMap.presence`). From Mining 45, where Act 6's band starts and the prospector's pick reads a vein's size,
  the same scan reads the counts, beside IE's core sample. The rule is Satiscraftory's `ScanReading` hook, installed by
  Exile Compat's `ScannerReading`: a skill level, never an unlock flag.
- **What is left of "finite early".** Hand and Create drills still mine the ore table's finite veins. The miner is Act
  6 and endless on its patch, but a patch worth a miner is far out; whether a miner's ground should drain is Ian's
  call (DESIGN-CALLS, "Resource Nodes cut").

## Satiscraftory: port and fold in

**Buildings are crafted (Ian, 2026-11-30: "move the Factorio stuff into the normal crafting").** Every engine
building (miner, biomass burner, power pole, container, constructor, splitter, merger, lane belts Mk1-3) is made at
the bench like any block: big-grid specs `tools/progression/big_recipes/satiscraftory.json` and `manifold.json`, in
the materials the old building costs asked for (engineering bench for Acts 6-7, grand assembly table for 8-9; belts
32 and poles 4 to a craft). Each `building_costs` file now names the building itself (belts 16 per 16 lane blocks,
so one belt a block), so the build gun spends crafted buildings and demolishing hands them back; a building placed
by hand works the same. MineTorio's kept pieces were already plain bench recipes, and its hand crafting is gone
(below).

| Piece | Verdict | Act | Lens and verb |
| --- | --- | --- | --- |
| Resource scanner | Select an ore to see its presence by chunk. Mining 45 adds richness and the base yield underfoot. | 4 | Survey a drill site |
| Grid interface | Exchange Manifold power and FE in either direction at 2 kW per FE/t, up to 1,000 FE/t. | 6 | Connect a factory to the electrical grid |
| Build gun | Keep (places a crafted building from your inventory at reach; demolish refunds the building) | 2 | build: place at range |
| Miner on rich ground | Keep: reads the real ore under it and mines the kind the player picks (sneak-use cycles; the commonest by default) at a pace set by its count (built, #1271) | 6 | tech: simulated extraction |
| Container (rate-limited bridge) | Keep: the engine's edge to chests, Create funnels and AE2 | 6 | tech |
| Biomass burner | Keep: the engine grid's first generator, fed from the fuel table's organic fuels | 6 | husbandry: burn the harvest |
| Power poles and cables | Keep: the engine's grid (W, FE at its edges); IE overhead wire stays Acts 3-6 | 6 | tech: simulated power |
| Transmission tower (#1351) | Keep: the grid's long span. Steel, 8 blocks tall, 2 connections; a cable between two towers spans 128 blocks, any other span stays 32 (`PowerLinkable.getMaxCableSpan`, the shorter end wins). Poles and towers relay MineTorio's red and green circuit wires as far as their power span (Exile Compat `minetorio.CircuitRelays`, `#exile_core:circuit_relays`); circuits never touch rotation directly | 6 | tech: carry the grid far |
| Item transport | Create belts, funnels, tunnels and arms serve the factory ports. | 0–9 | Move stock |
| Machine (constructor) | Keep, recipes from pack data; its recipe menu stays until stations pick recipes by out-crate sample (#693) | 7 | tech |
| Its resource nodes | Cut: miners read real ore and deposits form far out (#1271). Its worldgen stays off; node blocks kept for old worlds (no items) | - | |
| Its plates, rods, wire | Merge into `#c:plates/iron`, `#c:rods/iron`, `#c:plates/copper`, `#c:wires/copper` (built; Almost Unified folds and hides them) | - | |
| Its screws, cable | Keep: screws (no live screw; `tfmg:screw` is cut) pay miner and machine costs; the cable is the grid's power link | 6 | tech |
| Its tier unlocks | Cut: research does it (below). Built: every building is in reach; the buildings' bench recipes in each act's materials are the gate | - | |
| Its flat MW power | Cut: W and FE (#35) | - | |

## MineTorio: the audit

MineTorio is all of Factorio: 311 items, blocks and mobs, 190 technologies, its own pollution, power, belts,
trains, robots and biters. Ian: take what we lack and merge it in as systems. Its config turns pollution, biters and
research off one by one, and its technologies are data (`data/minetorio/technology/*.json`: prerequisites, kit
ingredients, count, time, unlocks), so the engine reads the same format. On 2026-11-30 Ian kept it, narrowed: "keep the
biter raids and nests, especially played up for horror, and parts of the logistics systems and base defense systems".
So the bot network and the base defence came back from the cut list (below, and § "Bot network and base defence").

**Taken: what the pack lacks**

| What | How it is merged | Act |
| --- | --- | --- |
| **Research**: labs, kits, a tech tree, a world-wide queue | Reimplemented on the engine: a lab is a consumer fed by a Create funnel or chute (its item edge) or the engine's containers, reading technologies in MineTorio's JSON format from `data/<ns>/technology/`; the tree is the pack's (one tree in the Ledger, #22, #3256), one kit per act: brass (1), Shardglass (2), gearwork (3), foundry (4), echo (6), star (7), seal (8), orbit (9), each only from Create sequenced assembly; one technology per act and ledger family plus one large-batch capstone per act (`tools/progression/generators/research`, #1145, #3258: 200 to 2,500 units requiring every technology of the act, unlocking its flagship automation patterns without skipping a boss). MineTorio's own research off (`ENABLE_RESEARCH=false`), its lab and 190 technologies hidden | 1-9 |
| **Biters**: biters, spitters, worms, flyers, burrowers, bombardiers, chargers, tankers, nests that expand | Kept from the jar. The world's cumulative pollution (evolution, #1115) raises raid pressure, so bands grow and come more often (raids only, Ian); waves come through the raid framework (built: the biter raid force and Smog Night, below), drawn by Exile Core's air (MineTorio's pollution off), and **Smog Night** (raid 8) is theirs. Breaches stay repairable (`BITERS_DESTROY_MACHINES=false`) | 3 (small) to 7 (behemoth) |
| **The biter dimension** (the hive) | Kept: an expedition world, four times the nests and rich nodes. Its gate is cut (Ian, 2026-12-03): it is the globe's layer between the crust and the Undergarden at 1:2, reached down the Outlands' burrows, biter nests that lead into it, and its floor opens onto the Undergarden (docs/globe.md § Burrows, #1952) | 7 |
| **Queen and overmind** | Bosses of the biter dimension; each gets a rung and a core in the bosses family | 7, 8 |
| **Numeric signals**: arithmetic, decider and constant combinators, red and green wire, display panel, speaker | Kept as the numeric road beside the four boolean wire colours (#22) and CC: Tweaked's programs; a spike checks they read Create and engine containers | 4 |
| **Combat drone capsules** (defender, distractor, destroyer) | Kept as Summoning's tech road | 5-7 |
| **Spidertron** and its remote | Kept as the late legged vehicle | 9 |
| **Base defence** (2026-11-30, Ian): stone walls and gates, gun turret with firearm and piercing magazines, land mines, repair packs, flamethrower turret, laser turret, artillery turret with its shells and remote | Kept as the biters' counterpart: MineTorio's biters land their structure damage only on its walls, gates and machines, which crack and are mended (repair pack, construction robot), never razed. Each keeps one verb beside the pack's other defences (below) | 3-7 |
| **The bot network** (2026-11-30, Ian): roboport, logistic and construction robots, the five logistic chests | Kept as the flying road: robots carry items between chests and mend biter damage anywhere in a roboport's square, with no track. Blueprints and planners stay cut, so construction robots repair; they don't build | 6 |
| **Withered leaves** | Exile Core's air withers leaves into MineTorio's withered leaf blocks (its own tree-killing off); built, see below | 3 |
| **Production and pollution stats** | Reimplemented from engine rates as the Ledger planner (#22) | 1 |

**Cut: the pack already has a road from the same lens with the same verb (rule 1: same lens, same verb)**

| MineTorio | The pack's road |
| --- | --- |
| Belts, underground belts, splitters, inserters | Create (0-6), lane belts (7+) |
| Rails, trains, stops, signals, wagons | Create trains, Steam 'n' Rails |
| The upgrade planner, the flying robot frame, personal roboports | nothing left to upgrade; the robots' own recipes carry their body; armor is gear (rule 6) |
| Poles, substations, boilers, steam engines and turbines, solar, accumulators, heat pipes, nuclear, power switch | Crafts & Additions, Oritech (its big solar panel is the solar road), the energy wires, FE breakers (#1117). Every MineTorio machine takes FE straight into its own side, so no pole is needed; a pole would also give FE out, a second wireless carrier beside the wires |
| Pumpjack, refinery, chemical plant, barrels, oil, sulfur, plastic | Oritech's refinery and oil springs, TFMG |
| Drills, furnaces, ore patches and deposits, offshore pump | Satiscraftory miners on rich deposits (#1271), Create, the ore table; infinite water waits for Act 7 |
| Modules and beacons | Drive shards and echo cores (#1116) |
| Armor and equipment grid | Tinkers gear, prefabs, CelesTech implants (rule 6); equipment ideas go to the gear family |
| Hand guns, shotguns, rocket launcher, flamethrower (hand), grenades, uranium and shotgun rounds, cannon shells, tank, car | The gun line, Superb Warfare, Create Big Cannons |
| Rocket silo and satellite | Cosmonautics; the satellite becomes the orbit kit's source |
| Chunk loader, plain chests, lamps, pipes, landfill, wrench, copy tool, hand-craft queue | Create, Exile Core, stations (chunk loading is never offered) |
| Minimap (2026-12-03) | The Wilderness atlas and its minimap |
| Intermediates (plates, gears, sticks, cable, circuits, engines, battery) | Merged into the pack's `#c:` items by Almost Unified; the rest hidden |
| Guide book, Factorio art from an installed copy | Hidden; art off (the Ledger explains) |

Concrete and hazard concrete stay as looks (a Chipped group, decor family).

## The content map, re-split

New rows by act. Act 6, the thinnest act per level (#1092), takes the engine's first pieces.

| Act | New |
| --- | --- |
| 0 | Unloaded Create lines keep running at measured rates |
| 1 | The lab and brass kits; the planner |
| 2 | Build gun; Shardglass kits |
| 3 | Small biters and their nests wake where the air is bad; withered leaves; gearwork kits; stone walls, gates, the gun turret and firearm magazines, land mines, repair packs |
| 4 | Resource scanner at Engineering 22; combinators and numeric signals; medium biters and spitters; foundry kits; the radar (Create Things and Misc's, the pack's one) |
| 5 | Worms, chargers and burrowers; defender capsules; the flamethrower turret (light oil from biodiesel), piercing magazines |
| 6 | Bombardiers; miner on rich ground (deposits from the Frontier out), container, biomass burner, power poles and Grid Interface at Engineering 38; big biters; distractor capsules; echo kits; echo cores (#1116); the roboport, logistic and construction robots, Create depots with filtered requests, the laser turret |
| 7 | Constructor; biter dimension, its flyers and the queen; behemoths and tankers; Smog Night; destroyer capsules; star kits; geothermal vents (#1118); breakers (#1117); the artillery turret, its shells and remote |
| 8 | The overmind; seal kits |
| 9 | Spidertron; orbit kits; factory halls run on the engine |

The pacing overlay (`pacing.json`) carries these as moves with reasons; `pacing.py report` is the check that no act
became a crowd or a valley.

## Open in this family

Epic #1139: engine port #1140, Satiscraftory #1141, Resource Nodes #1142 (cut), miners on real ore and deposits #1271, the minimap filter #1329, two clocks #1143, adapters #1144, research #1145, MineTorio into the pack #1146, Flywheel #1147, ledger and pacing #1148. Related: #1115 (cumulative pollution sizes the biters), #1116 (echo cores), #1117, #1118, #22.

## Applied (2026-11-30, #1146, #1148)

**What is written.** `tools/progression/generators/minetorio/gen_minetorio.py INDEX_DIR` (INDEX_DIR: `index_jars.py`
output for the jar) writes `ledger/factory-sim.csv`: one row for each of the 311 ids in MineTorio's en_us lang file
(168 items, 105 blocks, 34 entities, 4 both), ten rows for its systems and config, and one placeholder `hook` row each
for Manifold (#1140), Satiscraftory (#1141) and Resource Nodes (#1142). 324 rows: cut 196, hide 39, hook 44, keep 18,
recipe 19, merge 5, config 3. It also writes its `deposits` biome modifier as `neoforge:none` (ore patches off, in the
biter dimension too, whose biomes are the Overworld's; its starting patches and crude oil, laid round a new world's
spawn on its first start, are cut by Exile Compat's `minetorio.NoStartingPatchesMixin`, 2026-12-01, #1703), twelve small recipes in pack materials
(`datapacks/exile-progression/data/minetorio/recipe/`), and a recipe rule removing the jar's other 218 recipes
(`recipe_rules/progression/minetorio.json`). The seven key pieces (two combinators, three capsules, the dimension gate
(cut 2026-12-03, #1952), the spidertron) are big-grid specs, `tools/progression/big_recipes/minetorio.json` (#700); `big_recipes.py` writes
them and the generator writes the same station and ring note, so the two agree. The Biter Frame went with the gate it built
(cut 2026-12-03); its horns, carapace and resin are alchemy ingredients now (`biter_parts.json`).

**How its recipes load.** They are ordinary data: 238 files in `data/minetorio/recipe/`, 232 of type
`minetorio:machine` (a `category`: crafting 175, crafting_with_fluid 22, chemistry 13, conversion 10, smelting 4,
centrifuging 4, oil_processing 3, advanced_crafting 1), plus two `minecraft:smelting`, three vanilla crafting and one
`minetorio:researched_shaped` (the dimensional converter, which a crafting table makes only after its research). So
they reach the RecipeManager and Exile Core's recipe rules remove them like any mod's. Its hand crafting is
removed (Ian, 2026-12-02): Exile Compat neither registers nor binds its G key (`minetorio.CutKeysMixin`) and
leaves its tab out of the row beside the inventory (`minetorio.HiddenTabsMixin`), so nothing opens its screen. The
Power suit and Research tabs are hidden with it (Ian, the same day); their keys (V, Y) are not touched. Its 190
technologies stay as data, unused with research off.

**Its minimap is gone too** (Ian, 2026-12-03: "We need to rely on our atlas system to provide mapping"). Exile
Compat stops its HUD layer and the tile requests that fed it (`minetorio.NoMinimapMixin`), and cuts its three keys
(on/off, bigger, smaller) with the hand-craft key (`minetorio.CutKeysMixin`). The Wilderness atlas and its minimap
(docs/worldgen.md § The minimap) are the pack's mapping. Its full map screen lost its key, M, on 2026-12-04 (Ian: "The
M key still shows a map"), and nothing else opens it. What it did folds into the atlas (Ian, 2026-12-04, "Fold into
atlas", [#2105](https://github.com/cybersicilian/exilecraft/issues/2105)): its map tags and display panels are atlas
marks, and a right-click on the atlas with a connected spidertron remote sends the spidertron (Exile Core
`compat/client/MineTorioMapLayer`). Nests a radar charts and the air come from Exile Core (`pollution/NestChart`,
`AirMap`). Its rail signals and stops left with its trains, and its pollution is off. The map data stays for the
radar's nest charting and the artillery.

**Config** (`pack/config/minetorio-server.toml`, a server config with no sections; `minetorio-client.toml`; keys read
from the jar's `ModConfigSpec`): `enablePollution=false` (its own pollution-drawn attacks stop with it, so waves must
come through Exile Core's invasions, #1146), `pollutionKillsTrees=false`, `enableBiters=true`,
`nestMinDistanceFromSpawn=3000` (nests from the Frontier ring), `bitersDestroyMachines=false`,
`meltdownDestroysMachines=false`, `enableResearch=false`, `trainsLoadChunks=false`, and (2026-11-30) `joulesPerFe=100`
(one FE is 100 J, the pack's unit); client `factorioArt="OFF"`.

**Where the audit moved.** Its guide says flyers live only in the biter dimension, so all flyers and their drops
(acid gland, flyer stinger, pincer claw) are Act 7, not 5. By its evolution order: chargers and burrowers 5,
bombardiers 6, tankers 7, overminds 8 (they lead attack groups from 80% evolution). Stone brick (0), concrete (1) and
refined concrete (4) stay as paving floors, because MineTorio's floors make walkers faster, stop mob spawns, and
burrowers can't dig under concrete. Its assemblers and the dimensional converter are cut (its walls and gate came
back with the base defence, 2026-11-30). Its death
"body" block is cut: no config key turns it off, so Exile Compat's `minetorio.NoBodyMixin` stops its death listener
and Gravestone alone keeps a dead player's things (#1195).

**Pacing.** No moves were needed: the generator writes each row at its act, and `pacing.py check` passes (the
material-acts audit moves none of these rows). `pacing.py report`, live rows before and after: Act 0 1426 to 1428,
Act 1 1280 to 1282, Act 3 1027 to 1031, Act 4 803 to 809, Act 5 609 to 617, Act 6 283 to 290 (35 to 36 a level),
Act 7 408 to 434 (45 to 48 a level), Act 8 635 to 637, Act 9 465 to 467. No new crowd or valley. Act 7 stays below
Act 8 a level, and Act 10 is still the one valley.

**Checks.** `build.py` validates 23,179 rows with 0 errors. `big_recipes.py --check`, `check_holes.py` (no MineTorio
hole), `recipe_rules.py check`, `check_datapacks.py`, `fixup_datapack.py`, `scrub_gear_loot.py`, `pacing.py check`,
`progression_map.py --check` and `check_problems.py --check` pass. `check_merges.py` reports two problems, both
older ones in late-tech. These ran against `pack-run/content-index` with the jar's own index added. That index is
older than the committed outputs of ten other families, so `build.py --write` wrote only this family's files, and
`regen.sh --check` and `build.py --verify` wait for a full index run after the jar is installed
(`pack/tools/boot-test.sh`, then `tools/progression/index_pack.sh`).

**Open.**
- Do the combinators read other mods' containers (Create, engine containers)? Its guide says inserters work with any
  container, but says nothing about wires on a chest. Checked at the boot.
- (Closed 2026-12-03: the dimension gate, which charged 50 GJ from FE and kept both ends loaded while open, is cut;
  burrows replace it, #1952.)
- Evolution grows with time, pollution and nests killed. With its pollution off, #1115 drives raid pressure from
  Exile Core's cumulative air instead (Ian: raids only; it never scales invasion groups). Its own evolution still
  picks what its nests spawn, which nothing here touches.
- Seven biter drops had no use ("no use yet" in its guide). Since 2026-12-01 (#1403, toward #1133) each is an
  alchemy ingredient: `datapacks/exile-progression/data/minetorio/exile/alchemy_ingredients/biter_parts.json` walks
  the acid gland to Rot Oil, the flyer stinger to Sting Oil, the pincer claw to Hooked Oil, the charger horn to
  Shatter Oil, the plasma bladder to Fire Oil, the digging claw to the Quarry Draught and the tanker plate to Iron.
  The walks are defaults, and each ingredient still needs its name in Exile Core's lang
  (`exile_core.alchemy.ingredient.<key>`). The Queen's Heart walks to Bane Oil and the Overmind Ganglion to Hooked Oil (#1529); both always drop in MineTorio's code. They are optional named mid-bosses, with no ladder core.
- The recipes are defaults picked by material role. The materials family may revise them, and the decor family may
  fold the floors into a Chipped group.

**Boot checks for #632.** These run with the jar installed and Exile Core in the pack:
- The recipe-rule log line counts MineTorio's 197 removals (218 before the bot network and base defence came back, 2026-11-30).
- EMI shows no cut MineTorio item, and the hidden tag lists 211 (232 before 2026-11-30).
- Controls lists no MineTorio Hand Crafting key, G opens only the accessories, and the row beside the inventory has no Hand crafting, Power suit or Research tab.
- `minetorio-server.toml` loads with the keys above (joulesPerFe = 100 since 2026-11-30).
- No ore patch appears in a new Overworld or biter-dimension chunk.
- A new world's first start logs no `Laid ... starting resource patches` or `Laid the starting crude oil` line.
- No nest appears within 3000 blocks of spawn, and world spawn sits near (0, 0).
- The thirteen big-grid recipes, twenty-seven small recipes and two mixing recipes show at their stations.
- A gate charges from an FE source.
- Dying leaves a Gravestone grave, not a MineTorio body.
- Polluting a test region far out draws a biter wave (the hook below): `/legends raid <town>` at Act 3+ with the
  town's air pressure at 0.1 or more sends biters at the polluter; Smog Night needs the Wither's flag and 0.25.
- A forest beside heavy smog withers from the top (withered leaves appear), and the log line counts 10 withering
  leaves.

## Biters through the raids, withered leaves (built, 2026-11-30, #1146)

All by entity and block ids and data; no MineTorio class is referenced. Each file waits for MineTorio (`requires`,
checked with `ModList`), so the pack runs the same without it.

- **The polluter band.** `mods/exile-legends/.../legends/raid_forces/biters.json`, a raid force (Legends
  `RaidForce`, docs/invasions-and-defense.md "raid forces"). A town whose air pressure (mean over 4 chunks) is at
  least 0.1, watched by a player at Act 3 or later, gets a biter band instead of the generic one, and it marches on
  the polluter: Exile Core's new `PollutionAccess.polluter`, the strongest emitter in the dirtiest chunk near the
  town. Kinds by the ledger's acts: small biters 3; medium biters and spitters 4; chargers and burrowers (sappers) 5;
  big biters, big spitters and bombardiers 6; behemoths and tankers 7. The band's size is the raid pressure's, which
  already holds the town's air and evolution (#1115); nothing scales by evolution on its own. Like every band it rolls
  only at night and slips away at first light. Over heavy smoke (0.4) from Act 5 a third of it (at least one) are
  burrowers that **erupt** inside the town instead of marching (below).
- **Smog Night** (invasion 8): `legends/invasions/smog_night.json`. After the Wither (`killed/minecraft:wither`), at a
  town over pressure 0.25, four waves of Act 7's ground force on the polluter. `dark_only`: waves come only in the
  dark, and the wave on the field at first light is its last. Its wave-2 burrowers are erupters.

**Played for horror (Ian, 2026-11-30, #1327).** Four small touches on the systems above; design calls in
[DESIGN-CALLS.md](../DESIGN-CALLS.md) § "Biters played for horror (2026-11-30)", Ian's open choices in #1328.

- **Night, fog and chittering.** A pack of biters near the player (3 or more of `#exile_legends:dread` within 48
  blocks, thickest at 9) closes the fog in to 18 blocks and darkens it to a dried red-brown, easing in and out over
  about two seconds; a pack heard but not seen (20 to 96 blocks, no line of sight) chitters from its direction
  (MineTorio's biter voice, low). Client only, from the entities the client already tracks (`raids/Dread`,
  `raids/client/DreadClient`); nests' guards count too, so a hive is felt before it is seen.
- **Nests creep.** Exile Core's pollution step finds MineTorio's biter spawners in the block entity pass it already
  makes and, per nest and 30 s step, blights 3 random columns within 10 blocks (leaves wither by the withering table;
  biters come from the Dissonance, so the spawner row's own `blights` sour the ground to Exile Frontier's sour turf,
  soil and stone as `sours_to.json` does and clear the plants on it, and without Frontier the global rows turn grass
  and moss to coarse dirt; DESIGN-CALLS 2026-12-12), and about once in 20 minutes founds a new spawner 20 blocks
  toward the strongest polluter within 8 chunks, bending up to 30 degrees off the line. It halts 48 blocks short of
  the polluter (nests besiege a factory, never found inside it), and never within 3000 of spawn, 32 of a player,
  8 of a nest, or past 6 nests within 48 blocks. The `nests` and `blights` rows of
  `exile_core/exile/pollution/minetorio.json`; rules in exile-rules `NestCreep`, glue `pollution/NestBlight`.
  MineTorio's own random expansion (pinned at NORMAL, 30 minutes) runs beside it.
- **Burrowers erupt.** `"eruption"` in a raid force or invasion (Legends `raids/Eruption`, glue `raids/Eruptions`):
  over a town at the line, the erupters are queued instead of mustered; after the delay (30 s for the band, 20 for
  Smog Night) a spot 6 to 24 blocks from the polluter inside the town's ground is chosen, the earth there trembles for
  3 s (its dust, a dull knock, chittering below), and they burst out and join the band (their points join the bar).
  Only through earth (`#exile_legends:burrowable`), never through MineTorio's concrete, even buried two blocks under
  (`#exile_legends:stops_burrowers`); with nowhere open they march in. Concrete stays the counter, as it stops the
  marching burrowers' own tunnels.
- **The dread dimension.** Its day turns normally (Ian, #1328: no midnight pin, so solar panels work there). Its effects id, which MineTorio never registered, is now the hive's (`raids/client/DreadSky`): no clouds,
  thick fog solid at 40 blocks, the colour of old blood, and biter and worm calls all round. The hive hunts
  (`raids/DreadHunt`): after two minutes inside, a Queen or Overmind (`#exile_legends:hunters`) with nothing to fight
  that hears the player (48 blocks, growing 8 a minute to 160; half while crouching) screeches and comes for them.
  The biomes stay the Overworld's (the dimension shares them), so nothing there is a biome override.
- **Left out on purpose.** Worms (Factorio's are nest turrets; they don't march) and flyers (its guide keeps them in
  the biter dimension, and fliers are Storm Night's verb). Both stay where its nests and the dimension put them.
- **Withered leaves.** Exile Core's pollution step withers leaves where a chunk's pressure is at least
  `wither_pressure` (0.5): it tries `wither_columns` (4) random columns per such chunk and step, and turns the leaf on
  top, and up to three under it, into MineTorio's withered leaf of the same wood
  (`exile_core/exile/pollution/minetorio.json`, ten woods). Sampled, never ticked per block, and neighbours get no
  shape update, so a dead crown doesn't make the tree decay. Withered leaves absorb 0.4 air a minute against living
  leaves' 1.5, so a forest under heavy smog stops cleaning it.
- **Not verified in game** (no runs): biters following our navigation to the polluter while their own raid goal
  idles (MineTorio's pollution is off), the leader's camp for a biter leader who escapes (still the raiders' camp),
  withering's look and pace, and every horror touch above (#1327).

## Bot network and base defence (2026-11-30, #1146)

Ian kept MineTorio narrowed: biters and nests, and "parts of the logistics systems and base defense systems". 21 ids
came back from the cut list, each with a data-pack recipe at its own id (`datapacks/exile-progression/data/minetorio/
recipe/`), six of them big grids (`tools/progression/big_recipes/minetorio.json`), dropped from the hand-kept removal
rule (`recipe_rules/progression/minetorio.json`, 218 to 197 removals) and set in the ledger by hand. Design calls:
`DESIGN-CALLS.md` § "MineTorio's bot network and base defence return"; Ian's questions: #1336; in-game checks: #1335.

**How they run (read from the jar with `javap`).** Every MineTorio machine block registers NeoForge's item, fluid and
energy capabilities (`registry/ModCapabilities`). The energy side only takes FE (`ElectricBuffer$1`), so the pack's
energy wires power the roboport and laser turret straight into their side, and no pole comes
back (a pole also gives FE out: a second wireless FE carrier). `joulesPerFe = 100` makes one FE 100 J, the pack's unit.
Gun and artillery turrets take ammo through their item handler (hand, hopper, Create funnel, logistic robot). Biters'
structure damage (`biter/StructureDamage`) lands only on MineTorio walls, gates, poles and machines, which crack and
are mended by a repair pack or a construction robot.

| Piece | Act | Station, skill | Verb | Power or ammo | The road beside it |
| --- | --- | --- | --- | --- | --- |
| Stone wall, gate | 3 | Masonry table, Construction 15 | Hold a breach you can mend; the gate lets your own through | None; mended with repair packs | Sandbags soak blasts, barbed wire slows, plain walls aren't the biters' target |
| Gun turret | 3 | Workbench (4x3), Engineering 15 | Turn a supply line of magazines into a wall's guns | Firearm or piercing magazines by item handler; no power | Arrow turret (arrows from racks), coin turret (spends coins), guardian beam turrets (held beams) |
| Firearm magazine | 3 | Workbench, Engineering 15 | Feed a turret (lead bullets, lead's role) | - | The gun line's cartridges feed hand guns only |
| Land mine | 3 | Workbench, Engineering 15 | Mine the ground biters walk: only a hostile sets it off | - | Claymore: directional, the gate trap |
| Repair pack | 3 | Workbench, Construction 15 | Mend a cracked wall or machine | - | - |
| Radar | 4 | Cut 2026-11-30: merged into Create Things and Misc's radar | Its verb, finding the nests, is that radar's now: a pulse points at the 3 nearest nests within 7 chunks (cue marks and dials) and charts them on MineTorio's map (Exile Core `pollution/NestRadar`) | none (handheld) | The pack's one radar (DESIGN-CALLS "One radar") |
| Flamethrower turret | 5 | Engineering bench (5x3), Engineering 30 | Burn a band, not a target | MineTorio light oil (biodiesel and slime in a heated mixer, Act 5) or crude oil (the pack's crude, Act 7) by pipe | No other area turret |
| Piercing magazine | 5 | Workbench, Engineering 30 | Pierce a big biter's flat armour | - | - |
| Roboport, logistic and construction robots, five logistic chests | 6 | Engineering bench (5x3) for the port, workbench for the rest, Engineering 38 | Fly items and mends anywhere in a square, with no track | 50 kW idle, recharge up to 4 MW (2,000 FE/t) | Create packages and frogports (addressed, along chains), AE2 (stored as data) |
| Laser turret | 6 | Engineering bench (5x3), Engineering 38 | Turn the grid into a wall's guns | 8,000 FE a shot from a 2 MJ store | Guardian beam turrets |
| Artillery turret, shell, remote | 7 | Engineering bench (5x3) for the turret, Engineering 46 | Clear nests from home: fires by itself at nests and worms out to 224 blocks | Shells by item handler; no power | Create Big Cannons (you build and aim), Superb Warfare's mortar (over the wall) |
| Blueprint, book, deconstruction planner, copy and cut-paste tools (Ian, #1336) | 6 | Workbench, Engineering 38 | Have the bots build, tear down or move a layout | Construction robots and the logistic network's chests | Create schematics and the schematicannon (you place the cannon and feed it) |
| Uranium magazine (Ian, #1336) | 8 | Workbench, Engineering 55 | Stop a behemoth | Item handler | Piercing magazine (Act 5) |

**Still cut.** MineTorio's own electric poles and substations (the wires carry FE; its circuit wires hop the Satiscraftory poles and towers instead, #1351), the flying robot frame (the robots' recipes carry
their body: propellers, a lithium cell, a precision mechanism), the upgrade planner and personal roboports, hand guns, the hand flamethrower and its ammo, cannon shells, vehicles.
MineTorio's oil fluids stay unpumped; the two mixing recipes are their only source.

**Not verified in game** (the game-slot hold): every line of #1335.

