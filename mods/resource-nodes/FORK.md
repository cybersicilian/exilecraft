# Resource Nodes, forked for Exilecraft

Upstream: https://github.com/JammingDino/Resource-Nodes, branch `feat/ore-replacement-1.21`, commit `3244eb7`
(2026-10-26, "fix(scanner): ignore the scan key while it is unbound"): `mod_version=1.1.1`, Minecraft 1.21.1,
NeoForge 21.1.215, the source of `jd_resource_nodes-1.1.1-1.21.1-neoforge.jar`. Upstream's release tags (`v1.1.1.58`
to `.60`) all point at an April commit on `main`, so the branch head is the real 1.1.1 for 1.21.1; `build/1.21` is
the 1.21 (NeoForge 21.0) build and `1.20.1-main` the Forge one. Licence Apache-2.0 (`LICENSE.txt`, kept; upstream
ships no NOTICE file). Upstream's `gradle.properties` said `mod_license=All Rights Reserved`; the fork sets
`Apache-2.0` to match the licence file. Changed files keep their notices; every change is marked
`Exilecraft fork (FORK.md, change N)` in the source. The fork is for the private pack only.

The fork came in with `git subtree add --squash` (commits "Squashed 'mods/resource-nodes/' content from commit
3244eb7d" and "Bring in Resource Nodes 1.1.1 ..."), so the base is recorded in history as `git-subtree-split: 3244eb7...`.

Why a fork: Ian, 2026-11-30: node throughput "should deplete" and "can be remediated with Act 7+ technology"; purity
stays. Design: `docs/progression/families/factory-sim.md` § Resource Nodes and `docs/simulation-engine.md`; issue #1142
(part of #1139).

## Ids (from the code)

Mod id and namespace `jd_resource_nodes`; package `com.jamming_dino.jd_resource_nodes`.

- Nodes: `jd_resource_nodes:node_<ore>_<purity>`, purity `impure`, `normal`, `pure`; `<ore>` is `coal`,
  `deepslate_coal`, `copper`, `deepslate_copper`, `iron`, `deepslate_iron`, `gold`, `deepslate_gold`, `nether_gold`,
  `redstone`, `deepslate_redstone`, `lapis`, `deepslate_lapis`, `emerald`, `deepslate_emerald`, `diamond`,
  `deepslate_diamond`, `nether_quartz`, `ancient_debris` (57 blocks, each with a block item). Custom nodes from config:
  `jd_resource_nodes:node_custom_<id>_<purity>`.
- One block entity type for all nodes: `jd_resource_nodes:resource_node_be`.
- Items: `jd_resource_nodes:node_configurator` (upstream's op tool that opens the node manager screen).
- Fork: block, item and block entity type `jd_resource_nodes:node_pressurizer`.
- Feature `jd_resource_nodes:ore_to_node` (biome modifiers `ore_to_node_overworld`, `ore_to_node_nether`); fork: feature
  `jd_resource_nodes:ore_node` (change 7, no biome modifier of its own); attachment
  `jd_resource_nodes:scanner_data`, creative tab `jd_resource_nodes:general`.
- Config: `config/jd_resource_nodes.json` (Gson, upstream's own file, not a NeoForge TOML).

## Build

Java 21, one ModDevGradle project in the house pattern (ModDevGradle 2.0.148, NeoForge 21.1.267, Parchment
2024.11.17), a member of the root composite (`includeBuild 'mods/resource-nodes'`). `build` copies the jar to
`dist/jd_resource_nodes.jar`; the root `./gradlew buildMods` builds it and `pack/tools/export.sh` collects it.

    cd mods/resource-nodes
    ../../gradlew build                  # compiles, runs the NodeStrain JUnit tests, writes dist/jd_resource_nodes.jar
    ../../gradlew runGameTestServer      # NodeStrainGameTest; waits for the GameTest slot (AGENTS.md)

Upstream's own wrapper (Gradle 9.2.0) is kept but not needed. Datagen (`runData`) still writes the lang, models and
tags into `src/generated/resources`; the fork's lines are in the providers too, so a rerun keeps them.

## Updating from upstream

    git subtree pull --prefix mods/resource-nodes https://github.com/JammingDino/Resource-Nodes.git feat/ore-replacement-1.21 --squash

Then rebuild, rerun the tests and the GameTest, and check the changes below still apply (search for "Exilecraft
fork").

## Pack changes

1. **NodeStrain, the depletion rule** (`strain/NodeStrain`, `StrainRules`, `Purity`; pure Java, no Minecraft types;
   JUnit in `src/test/java/.../strain/NodeStrainTest`). Each harvest adds one strain. The reserve, in harvests before a
   node is spent, is set by purity: impure 64, normal 160, pure 400. The yield per harvest is upstream's 1, 2 and 4
   (`ResourceNodeTier.getDropCount` now reads it from the rule). The refill after a harvest takes
   `base x (1 + strain / reserve x 3)`, using the strain the node carried when it was mined, so a fresh node refills at
   the base time (upstream's `regeneration_ticks`, 600; upstream has one base for every purity) and the last harvest
   before spent takes nearly four times as long. At strain at or above the reserve the node is **spent**: it stays its
   base block and never refills. Every number is in `StrainRules` and in the config's `strain` block.
2. **Strain per node.** `ResourceNodeBlockEntity` saves `Strain` (a double, NBT) beside upstream's `Timer`. A hand
   harvest (`ResourceNodeBlock.deplete`) and a machine harvest (Create drill: the `onRemove` revive path) both call
   `harvest()`; the machine path carries the strain over the block's re-placement, and a spent node broken by a machine
   stays spent (upstream would restart its timer). The ticker never counts a spent node down; a regenerating node with
   no timer (a spent node revived) starts its refill on the next tick.
3. **Remediation is open; the node pressurizer is its first road.** Ian, 2026-11-30: "Solutions to problems shouldn't
   be specific, but allow creativity" (README § Principles). `NodeStrain.relieve(strain, relief)` takes relief
   *delivered*, in harvests of strain, from any source. `api/NodeStrainAccess` is the public, server-side way in for
   any system: `isNode`, `strain`, `reserve`, `isSpent`, `relieve(level, pos, relief)` (returns the strain actually
   removed, so a caller charges only for what it did) and `rule()`. A spent node revives as soon as strain falls below
   its reserve. A magic ritual, a fertilizer or a Create contraption can call it later with no change here; gates
   belong to the caller, never to the API.
   The **node pressurizer** (`jd_resource_nodes:node_pressurizer`, `pressurizer/`; Satisfactory's resource well
   pressurizer) is the first caller. It takes FE on every face (NeoForge `Capabilities.EnergyStorage.BLOCK`; buffer 40
   ticks of its rated draw, intake 4 ticks' worth per tick, never gives power back) and each tick spends up to its rated
   draw (`pressurizer_rated_draw_fe`, 128 FE/t, a first draft) on every adjacent node that carries strain, turning FE
   into relief with `NodeStrain.reliefFromPower`: one harvest's strain per base refill time at the rated draw, in
   proportion below it. That is exactly what a node mined as fast as it refills adds, so a powered node holds steady at
   its base rate, for any purity. It draws nothing while its nodes carry no strain.
   A finding the tests pin down: because strain also slows the refill, part power settles a node at a slower steady
   rate instead of running it out. Any share above `1 / (1 + stretch)` (a quarter) holds a node forever; half power
   holds it at twice the base time; below a quarter it still runs out, later. So nodes become infinite on power from
   Act 7, as designed, and the power you spend sets the rate.
   The Act 7 gate is on the pressurizer block itself (its recipe, below), not in this mod. Its model is a placeholder
   that borrows vanilla's blast furnace textures (art is a follow-up).
4. **Config defaults for the pack** (`ResourceNodesConfig`; the fork changes defaults, so an instance with no file
   gets them):
   - `scanner_enabled=false`, and the scan key is unbound (upstream: V). The resource scanner is Satiscraftory's item
     (factory-sim.md); the V-key scanner and its `/scanner unlock` stay in the jar, off.
   - `disabled_nodes_global` starts with the six emerald nodes (rule 8: emeralds are a gem, never a renewable). A
     disabled node breaks like a plain block and world generation skips it.
   - `silk_touch_pickup=false`: a picked-up node came back as a fresh item, which would reset its strain (rule 5).
   - The pack's own ores as custom nodes: `pack-nodes.example.json` (data only) has the `custom_nodes` for tin
     (Exile Wilderness's cassiterite), zinc (Create), nickel (Oritech) and lead (TFMG), stone and deepslate, plus the
     pack's purity weights (60/30/10). Copper, iron and coal need no entry: the built-in nodes wrap the vanilla ore
     blocks the ore pack places. Silver has none: the pack has no silver ore, and silver is cupelled from lead, so the
     lead node is its road. Custom nodes register at mod construction from `config/jd_resource_nodes.json`, so the
     array goes into `pack/config/jd_resource_nodes.json` (pack/ is another lane's; listed as a follow-up).
5. **GameTests** (`gametest/NodeStrainGameTest`, template `jd_resource_nodes:empty`): a node refills at the base
   time, slower after every harvest, and is spent after exactly its reserve and stays spent; a pressurizer fed its
   rated draw brings a harvested pure node back to zero strain by refill and the next refill is the base time again; a
   powered pressurizer revives a spent node; and relief through `NodeStrainAccess` alone (no power) revives one.

6. **Harvesters that do not break the node** (`api/NodeStrainAccess`: `view`, `addStrain`, `isNodeBlock`,
   `baseRefillTicks`). Satiscraftory's miner (#1141) mines a node on the factory engine, also while unloaded, so it
   never breaks the block: it reads the node (`view`: output item, purity, strain), runs the strain rule itself on its
   own clock, and settles the strain it owes with `addStrain` whenever both are loaded. A node that strain spends turns
   to its base block and stays spent, as after a hand harvest, and the pressurizer revives it the same way.

7. **Placement by data, the pack's per act ring** (#1221; `world/OreNodeFeature`, feature `jd_resource_nodes:ore_node`).
   Config `{"ores": [block ids or a #tag]}`: per placement it picks one block of those ores in the placement's chunk,
   uniformly at random (one pass, reservoir sampling; sections whose palette lacks the ores are skipped), and turns it
   into that ore's node, purity rolled from the config's weights; disabled nodes are skipped. Built-in nodes are found
   by their ore, custom nodes by their configured `ready_block` id (so the lookup does not depend on block
   registration order). The mod knows no world layout: where and how often is the placed feature's placement. The pack
   places it from `datapacks/exile-ores` (written by `datapacks/tools/gen_ores.py`, table `ore_table.json` key `nodes`):
   one placed feature per ore, `exile_ores:node_<ore>`, a `rarity_filter` of 256 chunks (a node of each ore every 250-odd
   blocks) and Exile Wilderness's `exile_wilderness:ring` filter set to the ring of the ore's act (wake 0, settling 1-2,
   frontier 3-4, hardlands 5-6, outlands 7-9), so an ore's nodes appear in its ring and beyond, never nearer spawn. The
   Nether's quartz, gold and debris nodes take no ring (the dimension is its act). Upstream's global replacement
   (`OreToNodeFeature`, 1 in `ore_replacement_chance` ore blocks, built-in nodes only) stays in the jar, off in the
   pack (`ore_replacement_enabled: false`). Resource Nodes carries no Exile dependency: the ring filter is named only in
   the pack's data, under a `mod_loaded` condition.
8. **A harvest is mining the ore** (#1222; `ResourceNodeBlock.handlePlayerBreak`). Upstream cancels the break event of a
   hand harvest (the block stays, as its base block), so listeners after it never saw the break: Exile Core's Mining
   XP (`WorkEvents`, lowest priority, cancelled events skipped) paid nothing. Before a normal harvest the fork posts a
   `BlockEvent.BreakEvent` for the node's ready block (the ore) at the node's position, the convention RightClickHarvest
   already uses for crops: every break listener (skill XP, exposure, claims) sees mining the ore, and if one cancels it
   the harvest does not happen. No dependency either way: Exile Core keys its Mining XP on `#c:ores`, which the ore
   blocks carry. Removing a node (sneak, creative) is an ordinary break of the node block and posts nothing extra.
9. **The node index and `api/NodeFinder`** (#1271; `world/NodeIndex`). A per-dimension saved index of every node the
   level has loaded: position, yield and purity. A node's block entity adds itself in `onLoad` (server side, enabled
   nodes only) and removes itself in `setRemoved` unless the chunk is unloading (`onChunkUnloaded` sets a flag), so a
   node broken for good leaves and one in an unloaded chunk stays known; a drill's revive (remove, then re-place)
   comes back on the re-place. `NodeFinder.kinds()` lists the kinds of node (one per yield, enabled in the config,
   either side) and `NodeFinder.nearest(level, from, range, item, max)` the nearest known nodes of a yield; an entry
   whose chunk is loaded but holds no node is dropped on the way. Nothing loads or scans a chunk. Satiscraftory's
   resource scanner and `/findnode` read it. GameTests (`gametest/NodePlacementGameTest`, written 2026-11-30, not yet
   run): the ore-node feature turns a listed ore into its node, and a loaded node is found until it leaves the world.

10. **Load order for custom nodes.** Custom nodes resolve their `ready_block` and output while blocks register, so `neoforge.mods.toml` declares optional `ordering="AFTER"` dependencies on the mods whose ores the pack's nodes wrap (Create, Exile Wilderness, Oritech, TFMG, Chemlib). Without it, alphabetical order put `jd_resource_nodes` before `oritech` and `tfmg`, and the nickel and lead nodes fell back to stone.

11. **A bonus roll on every harvest** (#1116; `ResourceNodeBlock.HARVEST_BONUS`, `rollHarvestBonus`). Each harvest, by
   hand (normal or sneak) or by machine, rolls the loot table `jd_resource_nodes:harvest_bonus` once, beside the
   node's own output, and its drops take the same `spawnSmartDrops` path (the inventory below first). Block params:
   origin (the node), block state, tool (the held item; empty for a machine) and this entity (the player, when there
   is one). The fork ships the table empty, so it stays independent of the pack; Exile Core adds to it with a global
   loot modifier keyed on the id (`exile_core:node_drive_shards`: a drive shard 1 in 50 in the Act 3 ring or beyond).
   A harvest with the wrong tool drops nothing and rolls nothing.

## Still to do (follow-ups)

- **Done 2026-11-30:** the pressurizer's recipe (`tools/progression/big_recipes/jd_resource_nodes.json`), the ledger
  rows (`factory-sim.csv`, from `gen_minetorio.py`) and `pack/config/jd_resource_nodes.json`.
- **Done 2026-11-30, unrun:** placement in the act rings (#1221, change 7).
- **Done 2026-11-30, unrun:** Mining XP on a node harvest (#1222 part 1, change 8).
- **Done 2026-11-30:** art for the node pressurizer (#1222 part 2). Its own textures replace the borrowed blast
  furnace ones, drawn by `python3 tools/textures/fe_machines.py`: a riveted steel pressure housing whose every side
  carries a copper pipe stub on a bolted flange (it works on every face), a brass-bezelled pressure gauge with its
  needle in the red on the lid, a ribbed steel foot below. Original, by the pack's pixel rules (`tools/textures/README.md`).
