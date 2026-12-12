# System: worldgen, terrain, structures and settlements

What it is: how the overworld is shaped and filled. Tectonic terrain under Terralith and our own biomes, laid out in
five rings that hold each act's content (Wake, Settling, Frontier, Hardlands, Outlands), with slot sharing by
ecoregion so many biomes appear and each stays vast; water from one drainage plan that reaches the Boundary Seas;
ores keyed to the acts; few structure families, each rebuilt in the pack's look as a landmark; generated villages,
hamlets and steadings that Exile Commons runs, joined by paths and roads. Docs: [worldgen.md](../worldgen.md),
[biomes.md](../biomes.md), [biome-expansion.md](../biome-expansion.md), [globe.md](../globe.md). Code: Exile Wilderness
(`world/rings`, `world/landform`, `world/landmark`, `world/drainage`, `world/sea`), generators in
`mods/exile-wilderness/tools/`, audits in `tools/worldgen/` and `tools/structures/`. Loot in structures belongs to the
loot rework (another thread); the Annal's history seats (#3197), townsfolk talk and the atlas have their own lanes.

Status 2026-12-11: 52% at the start of this lane (plan-100), about 58% at its end; about 62% after the second session (traps, sea catch, cliff microbiomes); about 65% after the third (2026-12-12: #1671's last four microbiomes, so the catalogue is built as data); about 67% after the Star Tomb (#1196) and the stream works' Lens stops (#3428); about 70% after the jungle temple and the ocean-floor and buried kinds (#157); about 72% after the deep kinds (2026-12-12: Old Workings, Drowned Resonator, Hushed City; trial chambers were already folded into the delves); about 73% after the ledger rows (#3430) and the Nether siting with the Gilded Hold for bastions (#3431). Nothing of the 12-01 to 12-11 biome batches has
been booted or exported; compiled and seen in game is the last 20% and is Ian's build.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | The biome catalogue is built as data (#1648's children): the ten drafted (#1659), Wake and Settling (#1661), far rings (#1663), altitude bands (#1668), sea and coast (#1667), cave biomes by depth (#1669), sub-biomes (#1670), microbiomes second wave (#1671) | Land, altitude and sea and coast (#1667, this lane: nine biomes) built as data, uncompiled; their own catch and habitats done (#3347); giant kelp, nodules and sargassum, glasswort, black sand wait on block art (#3348-#3351; the reuse of ChemLib's iodine, soda ash, manganese oxide and iron oxide is written on each); microbiomes second wave all 18 (#1671: six rows on existing shapes, the `arch` and `ring` shapes and a wet cone, the cliff-face `alcove` and `curtain` shapes; then the beaver dam and cut bank built on the drainage plan's streams by the drainage pass (`world/landform/StreamWorks`), the bee tree on a `snag` shape (`TreeShapes`) and the quicksand flat with Blooming Nature's quicksand; uncompiled; Lens stops for the two stream works #3428); cave biomes #1669: the four Exile caves built (this lane; verbs #3383-#3385, Terralith's eleven placed #3386); sub-biomes #1670 built (six, blobs in `SubBiomes`, uncompiled) |
| 2 | Each new biome's endemic verb exists (#3266-#3275) | Antigravity landed #3266-#3271, #3273-#3275 on 12-11; sprites #3315 (art); #3272 waits on the gems (#1509) |
| 3 | A fresh world-map export passes `tools/worldgen/biome_audit.py --check`: every new biome present, no ghosts | Ian's build: boot, `/exile_wilderness worldmap`, audit (#1661, #1663, #1648) |
| 4 | Vanilla structures rebuilt as landmarks with our look, names and ring placement (#157) | Land, ocean-floor and buried kinds done (2026-12-12, uncompiled: Overgrown Reliquary with a dart passage and lever puzzle, Foundered Barge, Drowned Quarter, Smuggler's Cache, Ash-Buried Village; their vanilla sets and YUNG's jungle temples off through structure_spread.py's SWITCHED_OFF); then the deep kinds (2026-12-12, uncompiled): Old Workings (mineshafts, vanilla's and YUNG's sets off), Drowned Resonator (monuments, vanilla's and YUNG's off), Hushed City (ancient cities, D&T's overhaul set off; underground on the new `floor_y` siting; its plaza is #2292's arena); trial chambers were folded into the delves (#3155). Ledger rows for every rebuild landed (#3430). The Nether siting (`floor_scan`) and the Gilded Hold (bastions, uncompiled) landed; left: the fortress (waits on the Wither altar, #2293) and the End city (Lootr elytra chest, #936), #3431. desert pyramid #1196 built as our own Star Tomb (YUNG's jar was retired; default recorded in DESIGN-CALLS; puzzle and chamber accessory #3429), Sunken Foundry #1198 (Antigravity); traps #1878 built (dart, warding eye, ram and hooked ram, spill trap, conjuring frame; all trap parts off DENY; uncompiled, a placed temple to watch fire is Ian's build; art #3391) |
| 5 | Settlements stand on the town layouts and are joined by a tree of paths and roads, and worldgen.md describes it | Tree built (#2699); hubs pave their feeds now (Ian's ruling, #2745, `TownLinks.ends`, uncompiled); docs § Paths describe both; road speed stands untuned |
| 6 | Every body of water belongs to the drainage plan, microbiome pools included | Built (#1580); boot check with `/exile_wilderness drainage here` waits on Ian's build |
| 7 | Ian's open calls on the system are answered or deferred on the record | Answered 2026-12-11 (DESIGN-CALLS § Worldgen rulings): #2745 pave now (built), #1648 keep both going, #1878 traps built on pack systems (design next, on #1878); loot #2845 is the loot thread's |
| 8 | Compiled and seen: Lens tours of the new biomes, towns, hamlets and roads near spawn on seed 2027 | Ian's build (#3197 tour, #3128 ores, #3091 sweep) |

## Waiting on

- **Ian's build:** the stream works' pond check and Lens stops (#3428), the Star Tomb's and Overgrown Reliquary's traps firing (the `-inside` stops), the five new kinds' Lens stops, the deep kinds' stops (`old_workings-inside`, `hushed_city-inside`); boot, export and audit (#1661, #1663, #1667), the drainage pool check (#1580), the seed 2027 tour
  (#3197), compiling the landform shapes and `TownLinks.ends`.
- **Next agent work:** the Star Tomb's puzzle (#3429, its accessory is the loot thread's), the fortress and End city (#3431; the fortress after #2293 says where the altar goes), then #3348-#3351's blocks once drawn. Plan-100's Claude-lane worldgen rows are all done.
- **Art:** trap models #3391; giant kelp, manganese nodule, sargassum, glasswort and black sand (#3348-#3351).
- **Antigravity:** #1198, #3296, the endemics.
- **Other threads:** structure loot (#2845), the Annal's seats (#3197), the Dissonance (its own thread).
