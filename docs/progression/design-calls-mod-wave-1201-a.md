# Design calls: mod wave 1201, lane A (three mods Ian listed, 1 Dec 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. Lane A of the 1 Dec wave: FastSuite,
Fast Server Pings and Underground Bunkers. Every call below is a default by the content rules, and each can be
reversed by the line that names it. Nothing was booted (Ian runs the tests).

## FastSuite (performance, both sides)

Already pinned at `1.21.1-6.0.7` (ROSTER, "Performance and shaders"). Modrinth's newest NeoForge 1.21.1 build is still
6.0.7 (19 Jun 2026); the newer builds are for 26.1. **No change.** Its one job stays cached recipe lookups for
crafters, furnaces and Create.

## Fast Server Pings: not added, port candidate

Every Modrinth build is Fabric, for 1.21.11 and the 26.x snapshots: no 1.21.1 build on any loader, no NeoForge build.
It is a client-side rewrite of the server-list ping (Netty I/O and stale-while-revalidate caching). The pack is
played mostly multiplayer (Ian, 2026-12-01), so every player opens the server list: **port it** as a small client
mixin into the server-list pinger, license permitting. Until then it is not in the pack. Port
[#1467](https://github.com/cybersicilian/exilecraft/issues/1467); ROSTER row under "No NeoForge 1.21.1 build found".

## Underground Bunkers: the Buried Vault (bosses and dungeons family, Act 3)

`underground-bunkers` 1.0.4 (mod id `underground_bunkers`, ARR, both sides: the server generates it). One jigsaw
structure, `underground_bunkers:underground_bunker` (size 6, buried at y -20 under taiga, hill, mountain, forest,
jungle, plains, meadow, snowy plains and desert biomes): corridors, catwalks, rooms, spawner rooms, TNT traps (its
processor turns a magenta glazed terracotta marker into TNT), redstone lamps and iron doors on levers. Three chest
tables (normal, supply, treasure). No items, blocks or mobs of its own. Generator:
`tools/progression/generators/_waves/fit_wave_1201_a.py` (structure set, processor list, ring hold, adopted name,
one `bosses.csv` row); loot by `tools/progression/structure_loot.py`. In-world checks:
[#1466](https://github.com/cybersicilian/exilecraft/issues/1466).

Its verb is **a buried vault to break into**: the one underground, trapped, wired dungeon in the overworld rings.
D&T's crypts and camps are small rooms; Old Workings (mineshafts) are tunnels; the bunker is the old order's sealed
works, with traps to read and doors on levers.

1. **Keep, Act 3, the Frontier ring and out.** It sits at y -20, under the surface biomes, so the ring filter (which
   works through biomes) can't hold it. `rings/structures.json` gives it the Frontier as its innermost ring
   (`RingStructures`, #618). Act 3 because it is a trapped, spawner-guarded dungeon beside the Reliquary and the
   desert shrine, not a first-week find; ledger row in `bosses.csv` ("from frontier, levels 20-28", like Explorify's
   Act 3 structures).
2. **Sparse.** Random spread 25/20 chunks becomes 48/24 (`datapacks/exile-progression/data/underground_bunkers/
   worldgen/structure_set/minor_structures.json`, the mod's salt kept): worldgen rule 3, each one worth finding; finite
   early.
3. **Artificer, by its palette.** Stone bricks, andesite, polished deepslate, waxed oxidised copper and redstone lamps
   already read as the old order's weathered works. Its processor scattered 5% black concrete over polished
   deepslate, a modern block; that output is now cracked deepslate tiles (processor list override; the rest of its
   weathering kept). It is adopted in `landmarks/adopted.json` as "The Sealed Vault of %s" / "%s Vault", label
   "Buried Vault". Remaining odd blocks (white stained glass, cyan terracotta, quartz) are judged on the Lens tour
   (#1466). The leather boots and player heads are not placed blocks: they are the spawner zombies' dress (leather or
   iron armour, a skinned player head as a helmet, read from the 35 templates on 2026-12-08). A spawned mob sheds
   vanilla armour as it joins the level (`TinkersBuilds.dress`, #2503), so no vanilla gear reaches a player.
4. **Loot by place.** `structure_loot.json` tiers: `underground_bunkers:*` Act 3, the treasure table Act 4 (both
   inside the Frontier's 3-4). The rebuild removes all its vanilla gear (iron and diamond armour, enchanted swords),
   turns diamonds into the act's materials and emeralds into coins, and adds the act's coin pools. Cobweb is found-loot
   filler (`loot_filler.json`, #1451) and is gone from both tables that had it. Kept as it ships: bones, skeleton
   skulls, books, gunpowder (the TNT room's supply), coal and charcoal, flint, string, slime, spruce planks, iron and
   gold ingots. A contents-less `minecraft:potion` (it reads "Uncraftable Potion") is now a water bottle: the loot
   rules give any bare potion `set_potion` water (`gen_loot.py`, #1466). Rerun on main 2026-12-08 with
   `--only 'underground_bunkers:*'`: normal and treasure came out unchanged, supply only gained the water.
5. **Spawners and TNT kept.** The spawner rooms and traps are the verb; whether the spawners' mobs suit the Frontier
   is a #1466 check.
6. **Its manifest range** reads Minecraft `[1.21,1.21.1)`, like More Culling's and Ars Additions'. If NeoForge refuses
   it on 1.21.1, it is cut or repackaged (#1466). It loads: the 1 Dec 2026 pack server (`pack-run/server-bc2027`)
   found it valid, built its mod container and reached "Done" on 1.21.1; the 4 Dec client (`perf-1204-before`) loaded it too.
