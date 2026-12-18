# Biome audit (2026-12-11)

Ian asked to audit every biome for content after the Dissonance look pass (#3358). Each biome is scored 0 to 2 on three things: **look** (terrain, palette, set pieces you see from afar), **life** (creatures and plants that belong to it) and **verb** (something to do or gather there that you can't elsewhere).

## What changed with the audit

- **Air for every Wilderness biome.** None had particles or land-made sounds except Foxfire Hollows. `mods/exile-wilderness/tools/atmosphere.py` holds one line of air per biome (chalk dust, seed fluff, petals, snow, ash, salt...); the four Act 10 Reaches got theirs by hand. AmbientSounds still owns the sound beds by biome tag, so the table adds only particles and, for Obsidian Flows, the basalt-delta sound.
- **Data-only set pieces for the blandest biomes.** `mods/exile-wilderness/tools/setpieces.py` uses the landform shapes we already have (column, boulders, log, bowl) and flower patches by noise: loess pillars, steppe erratics and old tusks, tundra and krummholz erratics, gorse common erratics, scree needles, meadow drifts in Hay Meads and Bloom Isle, fen pools on Sky Fen, calcite boulders on Gale Isle.
- Both tables are applied by `biomegen.write_biome`, so regenerating a ring keeps them, and `--patch` re-applies them to the JSON in place.
- Not compiled or booted. Needs a Lens tour of the changed biomes (#3396).

## Still owed (issues)

- #3392 The four Act 10 Reaches (Glassmelt, Long Noon, Stillwork, Strikefields): set pieces, Strikefields features/fulgurium ore, and four Lens tours added (`mods/exile-frontier/tools/gen_reach_setpieces.py`), pending Lens boot check.
- #3393 The Welkin and Sky Isle need flora of their own.
- #3394 Sargasso and Trench: submerged landmarks (`sargasso_drift_wreck`, `trench_whale_cache`), seafloor landforms (`gen_sea_finds.py`), and dive stops in `sea-biomes.json` added; pending compile/GameTest/Lens tour.
- #3395 done 2026-12-12: scrape verdigris off the boulders.
- Broad `is_overworld` biome modifiers add fairies, gnomes, lunar craters and life crystals to every biome, the Dissonance included. Worth a pass when each biome gets its own roster.

## Every biome

| Biome | Where | Look | Life | Verb | Verdict |
|---|---|---|---|---|---|
| `exile_frontier:dissonance` | Settling (Act 2) | strong | some | strong | Rebuilt 2026-12-11 (#3358): glassed trees, spires, rifts, swell vents, tuning posts, ringing ground, own sound. |
| `exile_frontier:scintillant_sands` | Frontier | strong | some | strong | Keep: violet dunes, glimmer crystals, eternal twilight, the ziggurat. |
| `exile_frontier:verdigris_wilds` | Frontier | strong | thin | strong | Keep the look (moss floor, azalea groves, verdigris boulders). Verb (#3395, 2026-12-12): scrape verdigris off the patina boulders with an axe, one dust per scrape, for cyan dye and verdigris alloy; plus the Mossback shrine. No native creature (the cap is Ian's). |
| `exile_frontier:glassmelt` | Act 10 Reach | strong | strong | some | Set pieces (#3392): magma vents, tinted-glass slag bowls, crucible arches, plus ash air and Lens tour (`reach-glassmelt`). Pending Lens boot check. |
| `exile_frontier:long_noon` | Act 10 Reach | strong | strong | some | Set pieces (#3392): calcite-quartz prism spires, terraced mirror fields, sun arches, plus light motes and Lens tour (`reach-long-noon`). Pending Lens boot check. |
| `exile_frontier:stillwork` | Act 10 Reach | strong | strong | some | Set pieces (#3392): cogwheel clockwork rings, pendulum arches, brass-and-copper columns, plus brass motes and Lens tour (`reach-stillwork`). Pending Lens boot check. |
| `exile_frontier:strikefields` | Act 10 Reach | strong | strong | some | Features enabled + `fulgurium_ore` + coil spires, strike-glass boulders, arc craters (#3392), plus sparks and Lens tour (`reach-strikefields`). Pending Lens boot check. |
| `exile_wilderness:grove_of_einhar` | Wake (spawn) | some | some | strong | Keep: the first hour's gathering place; stools, apple oaks. |
| `exile_wilderness:sedgemere` | Wake | some | some | strong | Keep. Rush beds and pools; seed-fluff added. |
| `exile_wilderness:chalk_downs` | Wake | strong | thin | strong | Keep: chalk scars and flint. Chalk dust added. |
| `exile_wilderness:hazel_coppice` | Wake | some | some | strong | Keep: coppice stools, bluebells. Light motes added. |
| `exile_wilderness:orchard_vale` | Wake | some | some | some | Keep: fruit trees far apart. Blossom drift added. |
| `exile_wilderness:hedgerow_country` | Wake | strong | some | some | Keep: hedged fields with gateways. Hawthorn petals added. |
| `exile_wilderness:hay_meads` | Wake | thin | some | some | Was bland (even speckle of flowers, no trees). Now flower drifts by noise, one colour at a time, plus chaff in the air. |
| `exile_wilderness:gall_oak_pasture` | Wake | some | some | strong | Keep: wide oaks, galls (#3268), fairy rings. |
| `exile_wilderness:blackmoss_fen` | Settling | strong | strong | strong | Keep: fen pools, peat, stunted trees. Bog cotton added. |
| `exile_wilderness:heathmoor` | Settling | strong | some | strong | Keep: tors, heather. Heather pollen added. |
| `exile_wilderness:fogwood` | Settling | strong | some | strong | Keep: dense fog, deadfall with sulphur shelf. |
| `exile_wilderness:pinewood_barrens` | Settling | some | some | some | Keep: sparse pines, bleached deadfall, resin (#3267). Pine pollen added. |
| `exile_wilderness:wild_rice_mere` | Settling | strong | strong | strong | Keep: meres of wild rice, herons, cranes. |
| `exile_wilderness:loess_bluffs` | Settling | thin | thin | some | Was bland (turf over silt). Now loess earth pillars with turf caps, and blowing loess. |
| `exile_wilderness:gorse_common` | Settling | some | some | some | Thin. Now granite erratics and gorse pollen; the gorse itself is #3266. |
| `exile_wilderness:redwood_grove` | Settling | strong | some | strong | Keep: 7x7 giants, hollow elders. Light motes added. |
| `exile_wilderness:banded_scarps` | Frontier | strong | some | strong | Keep: strata, fossil beds, tar pits, fumaroles. |
| `exile_wilderness:saltcrust_flats` | Frontier | strong | some | strong | Keep: hexagon salt pans, rose brine pools. Salt dust added. |
| `exile_wilderness:sinkwater_karst` | Frontier | strong | some | strong | Keep: sinkholes, cave fish, travertine. |
| `exile_wilderness:stormglass_erg` | Frontier | strong | some | strong | Keep: ten-high dunes, extra lightning, fulgurite (#1712). Blowing sand added. |
| `exile_wilderness:tepui` | Frontier | strong | strong | strong | Keep: sandstone tepui columns, pitchers. |
| `exile_wilderness:termite_savanna` | Frontier | strong | strong | strong | Keep: cathedral mounds, refractory clay (#3274). |
| `exile_wilderness:cactus_forest` | Frontier | strong | some | some | Keep: saguaro stands, prickly pear, cochineal. |
| `exile_wilderness:cork_dehesa` | Frontier | some | some | strong | Keep: oaks over grazed grass, cork (#3269). |
| `exile_wilderness:smokewater_hollows` | Hardlands (Act 5) | strong | some | strong | Keep: warm pools, winter crops. |
| `exile_wilderness:tusk_steppe` | Hardlands | thin | strong | strong | Was bland (grass only; the mammoths carried it). Now glacial erratics and old tusks in the grass. |
| `exile_wilderness:polygon_tundra` | Hardlands | some | some | some | Thin. Now erratics among the polygons and pingos; snow added. |
| `exile_wilderness:lichen_woodland` | Hardlands | some | some | strong | Keep: open spruce, reindeer lichen (#3270). |
| `exile_wilderness:outwash_plain` | Hardlands (Act 6) | strong | some | strong | Keep: braided streams, pebbles, rock flour (#3271). |
| `exile_wilderness:krummholz` | Mountains | some | thin | some | Thin. Now erratics among the junipers; snow added. |
| `exile_wilderness:alpine_tundra` | Mountains | some | some | some | Keep: herbs, cushions, zephyr deposits, gems. |
| `exile_wilderness:summit_scree` | Mountains | some | thin | some | Was thin. Now frost-split rock needles, snow-capped, out of the scree; heavy snow added. |
| `exile_wilderness:obsidian_flows` | Outlands (Act 7) | strong | some | strong | Keep: lava skylights, vents, tar pits. Ash and basalt-delta sound added. |
| `exile_wilderness:titans_rest` | Outlands (Act 8) | strong | some | strong | Keep: giants' bones, black opal. Bone dust added. |
| `exile_wilderness:stonewood_barrens` | Outlands (Act 9) | strong | some | strong | Keep: petrified forest, opal and agate. |
| `exile_wilderness:black_sand_coast` | Coast | some | some | some | Keep: black sand, basalt causeways, whale falls. |
| `exile_wilderness:salt_marsh` | Coast | some | some | some | Keep: marsh grass, causeways, driftwood. |
| `exile_wilderness:tidal_flats` | Coast | some | some | some | Keep: flats, whale falls, driftwood. |
| `exile_wilderness:shoals` | Sea | some | thin | some | Fish weir landmark (`fish_weir`, docs/oceans.md, #3501). |
| `exile_wilderness:barrier_reef` | Sea | strong | some | some | Keep: the reef. |
| `exile_wilderness:kelp_forest` | Sea | strong | some | some | Kelp cutters' raft (`kelp_cutters_raft`) + holdfast rocks (docs/oceans.md, #3501). |
| `exile_wilderness:sargasso` | Sea | strong | thin | strong | Dive finds (#3394): sunken drift wreck (`sargasso_drift_wreck`) + seafloor ballast mounds & prismarine pillars; dive stop in `sea-biomes.json`. |
| `exile_wilderness:ice_shelf` | Sea | some | some | some | Shelf with holes, snow; ice fishers' camp (`ice_fishers_camp`, docs/oceans.md, #3501). |
| `exile_wilderness:trench` | Deep sea | strong | thin | strong | Dive finds (#3394): abyssal whale-fall bone cache (`trench_whale_cache`) + cold seep columns & rib arches; dive stop in `sea-biomes.json`. |
| `exile_wilderness:vent_field` | Deep sea | strong | thin | some | Smokers; Sunk Bell (`sunk_bell`) + sulphide mounds with copper and zinc ore (docs/oceans.md, #3501). |
| `exile_wilderness:boundary_sea` | World edge | thin | thin | thin | Empty on purpose: the sea at the world's edge. |
| `exile_wilderness:brine_caves` | Cave | strong | thin | some | Keep: brine pools. Salt in the damp added. |
| `exile_wilderness:foxfire_hollows` | Cave | strong | strong | strong | Keep: foxfire, glowworms, spore air. |
| `exile_wilderness:guano_caves` | Cave | some | some | some | Keep: guano. Dust added. |
| `exile_wilderness:rime_caves` | Cave | strong | thin | some | Keep: rime floor and ceiling. Snow drift added. |
| `exile_wilderness:selenite_caves` | Cave | strong | thin | some | Keep: selenite. Crystal light added. |
| `exile_wilderness:core` | The Core | thin | thin | some | Thin: layer seams only. Owned by the globe work (docs/globe.md); ash added. |
| `exile_wilderness:welkin` | The Welkin | some | some | some | Wild cloudcotton, wind-bent krummholz sky trees draped in starmoss (#3393), and cloud wisps. |
| `exile_wilderness:sky_isle` | The Welkin | strong | strong | some | Wind-bent Welkin sky trees, wild cloudcotton/sunmelon, hanging under-island root tendrils (#3393), and cloud wisps. |
| `exile_wilderness:bloom_isle` | The Welkin | strong | some | some | Flower drifts, falling petals, blossoming Welkin trees draped in starmoss, and wild sunmelon/cloudcotton (#3393). |
| `exile_wilderness:gale_isle` | The Welkin | some | some | some | Wind-scoured calcite boulders, wild stormbloom/cloudcotton drifts, rim root wisps (#3393), and cloud wisps. |
| `exile_wilderness:sky_fen` | The Welkin | strong | some | some | Moss-rimmed pools, gnarled Welkin fen trees draped in hanging roots/starmoss, and wild cloudcotton tussocks (#3393). |
| `exile_scp:the_quiet` | Exile SCP | some | some | some | Not audited in depth: its own lane. |
| `terramity:scorched_caves` | Terramity port | strong | some | some | Keep: igneostone and deltas. |

# Full audit: every biome in the game (2026-12-12)

Ian: "Audit all biomes in the game for content, including structural use, decorative use and functional use, and
identify areas for improvement thereafter to add diversity of set pieces, and other components". The first pass above
covered our own 66; this one covers all **348** biomes in the pack (vanilla, Terralith, BloomingNature, Spawn,
Autumnity, Twilight Forest, the Undergarden, the Aether, Incendium, Nullscape, Deeper Darker, Alex's Caves, the Sift,
Fossils Legacy, rocketnautics and the rest), read from a booted pack's jars and data packs plus this checkout's own
biome files. Every biome's scores and what it has of its own are in [biome-audit-all.md](biome-audit-all.md); the
tools are in `tools/worldgen/biome_content/` (re-run after content lands).

- **Structural (S):** structures of its own, ones that start in at most twelve biomes of its dimension.
- **Decorative (D):** features found in at most eight biomes of its dimension, plus particles or land sound.
- **Functional (F):** ores and mobs of its own, by the same measure.

"Of its own" is the point: a feature every forest has makes no forest worth finding. The measure can't see systems
that read biomes without worldgen (Tide's catch tables, foraging, AmbientSounds), so F undercounts a little.

## How many biomes are thin, by dimension

| Dimension | Biomes | S thin | D thin | F thin | With air |
|---|---|---|---|---|---|
| Overworld (land, coast, sea) | 217 | 71 | 10 | 89 | 54 |
| Twilight Forest | 22 | 5 | 6 | 13 | 7 |
| Undergarden | 20 | 7 | 1 | 5 | 20 |
| Overworld caves | 14 | 5 | 0 | 4 | 12 |
| Nether | 13 | 0 | 1 | 0 | 13 |
| The Sift | 11 | 4 | 2 | 10 | 11 |
| Prehistoric (Fossils Legacy) | 10 | 10 | 2 | 2 | 0 |
| End | 8 | 1 | 4 | 7 | 2 |
| Moon | 7 | 5 | 4 | 5 | 0 |
| Welkin | 5 | 2 | 1 | 2 | 5 |
| Aether | 4 | 3 | 4 | 4 | 0 |
| Otherside | 4 | 3 | 1 | 1 | 3 |
| Act 10 Reaches | 4 | 4 | 2 | 0 | 4 |
| Utility and single-biome worlds | 9 | 8 | 5 | 5 | 2 |

The Nether (Incendium and its structure mods) is the model: every biome has structures, features and ores of its own.

## What the audit found

1. **Our own biomes have no structures of their own.** 36 Wilderness biomes score S=0: structure mods target
   vanilla tags, so ours only get the broad ones. Each needs a landmark built on its verb (#3402).
2. **Terralith and vanilla carry the overworld's bulk with no air and few things of their own.** 86 of Terralith's 95
   and 40 of vanilla's 45 have no particles; 53 Terralith biomes have no ore, plant or mob of their own, and its
   showpiece landforms (volcanic peaks, caldera, yellowstone, granite cliffs) have nothing on them (#3403).
3. **The Aether's four biomes are one biome** at four tree densities (#3404).
4. **The End and the Moon are thin** on decoration and give nothing of their own (#3405).
5. **Everywhere modifiers flatten the map:** fairies, gnomes, lunar craters and life crystals are added to every
   overworld biome, the Dissonance included (#3406).
6. **Twilight Forest, the Sift, the Prehistoric biomes:** air and one thing each, or mark unreachable (#3407).
7. Already open: Act 10 Reaches (#3392), the Welkin (#3393, its own thread), Sargasso and Trench (#3394), Verdigris
   Wilds (#3395), boot and Lens tour of the first pass (#3396).

## How to add variety: set pieces and other components

- **Two set pieces and a landmark per biome.** A set piece is a data-only feature from the landform shapes we already
  have (cone, bowl, shaft, boulders, log, vents, terraces, column, hedge, arch, ring, flowstone); a landmark is a
  small structure through the landmark system. Pick the two set pieces from different shapes so no biome reads as one
  repeated shape. `setpieces.py` is the table for ours; #3403 makes one for Terralith and vanilla.
- **One component of its own per biome**, the functional half: a plant to forage, a stone or ore, a creature, a
  catch. Each ties to a system we already have (rule: verbs, not numbers), as the thirteen in docs/biomes.md do.
- **Air everywhere:** particles from one table per mod (`atmosphere.py` for ours, now 54 biomes including the six
  sub-biomes and the Grove of Einhar).
- **Gate the broad things** so a biome's absence of something is also part of its character (#3406).
- **Re-score after each wave** with `tools/worldgen/biome_content`; a biome is done when S, D and F are all at least 1.

## Terralith and vanilla: air and set pieces (#3403, 2026-12-12)

`mods/exile-wilderness/tools/foreign_air.py` holds both tables for the biomes we don't own. **SETPIECES** gives 33
set pieces to 15 biomes from the landform shapes we have: fumarole vents, cinder cones and lava bombs on the volcanic
peaks; fumaroles and hot pools in the caldera; scoria in the volcanic crater; geyser cones and sinter terraces on
yellowstone; boulders, columns and an arch on the granite cliffs; tors and deadfall on the scarlet mountains;
ventifacts, a clay pan and lag boulders on the gravel desert; a pond, deadfall and fairy ring in the lush valley;
flowstone in each stone cave (andesite, diorite, granite, tuff); and needles, seracs, scree, arches and a moulin on the
frozen and jagged peaks and snowy slopes. They are written now (`--features`) into the mod's resources under
`exile_wilderness:foreign/`, each with a NeoForge biome modifier for its one biome, so Terralith's features stay
and no biome file is replaced. **AIR** gives a particle (and land sound on the volcanic ground) to 121 Terralith and
vanilla overworld biomes, 0.001-0.006 for most. Air can only be set by replacing a biome's whole file, so the writer
(`--from DIR`) starts from the original and adds only the keys it lacks. **Done 2026-12-12:** the originals were taken from the pack's own server (vanilla 1.21.1's extra jar, with
Terralith 2.6.2's copies over it) and the 121 overrides written into `datapacks/exile-world/data/{minecraft,terralith}/
worldgen/biome/`; each is the original plus its air, features unchanged. **Gotcha:** they pin Terralith 2.6.2's biome
files, so after a Terralith update re-extract and re-run the writer, or our copies hide Terralith's new features. Boot
and re-score: #3403.

### Vampire forest (2026-12-17)

Ian: "wherever the cursed grass is coming from, that biome needs touched up". Cursed grass (`vampirism:cursed_grass`)
is the surface of one biome, Vampirism's `vampirism:vampire_forest` (Hardlands ring): its TerraBlender surface rule
lays cursed grass over cursed earth, and the grass only spreads onto cursed earth, so it never leaves the biome. The
floor was one flat near-black (the grass top averages RGB 21, 21, 21) under two spruces of one shape, with black
tinted short grass, a few red roots and an orchid every fourth chunk. The same table now gives it four set pieces
under `exile_wilderness:foreign/vampire_*` (guarded by `mod_loaded: vampirism`) and its air:

| Piece | Step | How often | What |
|---|---|---|---|
| `vampire_litter` | local modifications | 1 chunk in 3 | a patch of podzol 3 to 6 across (needle litter; not cursed earth, so the grass does not creep back) |
| `vampire_deadfall` | vegetal | 1 in 4 | a fallen dark spruce, partly stripped, mushrooms on top |
| `vampire_tors` | vegetal | 1 in 7 | one or two boulders of dark stone and cobbled dark stone |
| `vampire_brush` | vegetal | every chunk | a thin patch of dead bushes and brown and red mushrooms on the ground |

Air: `minecraft:crimson_spore` at 0.006, written by `--from` into
`datapacks/exile-world/data/vampirism/worldgen/biome/vampire_forest.json` (the original from Vampirism 1.10.13 plus
that one key; re-extract and re-run after a Vampirism update). World update: epoch 9,
`vampire_forest_2026_12_17.json`. Left for Ian: the biome's colours (grass and leaves tinted 0x101010, sky 0x131313,
fog 0x171717, blood-red water) are Vampirism's own and unchanged; cursed hanging roots are in the Herbarium but no
feature places them; the hard line where cursed grass meets the neighbour's ground. Not compiled, not booted.

## Ambience pass (2026-12-17)

Ian: "I want every biome to feel ambient and *alive*." A survey of all 364 biomes for four signs of life (a sound bed
of its own, something in its air, small life, ground cover) is in [biome-ambience.md](biome-ambience.md), written by
`tools/worldgen/biome_content/ambience.py`. The earlier waves had given most biomes air and set pieces, so what was
dead was mostly sound and small life. Three tables, all data, no features and so no world update:

- **Sound beds** (`mods/exile-wilderness/tools/soundbeds.py`). AmbientSounds plays birds wherever trees stand and
  crickets wherever grass does; the beds with character (frogs, surf and gulls, the mesa's wind, the plain's night)
  go by words in the biome's id, and our English-country names hold none. 24 biomes are now named to a bed by files
  stacked onto AmbientSounds' own regions (`assets/ambientsounds/basic/regions/*.json`, `"stack": "add"`; nothing of
  its is copied): frogs in Sedgemere and Wild Rice Mere; the open plain's crickets on Chalk Downs, Hay Meads,
  Hedgerow Country, Loess Bluffs, Gorse Common, Bloom Isle, Terralith's blooming plateau and alpha islands; heavy wind
  on the Outwash Plain and the Welkin's open isles; the mesa's dry wind on the Saltcrust Flats and Titan's Rest;
  desert wind and cicadas on the Stormglass Erg; surf and gulls on Spawn's four small islands; jungle in the ant
  gardens; cold wind in Terralith's glacial chasm and winter skylands. Two wrong beds are taken out: Hazel Coppice
  and Wild Rice Mere both hold "ice" in their names, which gave the spawn wood and a warm mere the arctic wind.
- **Small life** (`mods/exile-wilderness/tools/critter_homes.py`). The wild birds, insects and amphibians live by
  vanilla's kinds of biome, and a biome in none had none, nor a dawn or insect chorus. 86 homes are added across 32
  biomes, each creature where it would live: Heathmoor gets quail, finches, crickets and grasshoppers; Krummholz
  finches and wrens; Smokewater Hollows tree frogs, newts and a kingfisher at its warm pools; Banded Scarps and
  Cactus Forest cicadas; Salt Marsh and Tidal Flats their herons; Terralith's valleys, clearings, shrublands, oases
  and sky islands what woods, grass and water get.
- **Air** (`mods/exile-wilderness/tools/mod_air.py`, and the Twilight Forest rows that were waiting in
  `gen_tf_sift_biomes.py`). 45 more biomes have a particle: 13 of BloomingNature's, Autumnity's two, Spawn's islands
  and ant gardens, the Aether's four (told apart in the air: golden pollen, cloud wisps, oak motes, cloud under the
  canopy), 15 Twilight Forest biomes, Ars Nouveau's archwood forest, Goety's peaks, and our larvikite and marble
  caves (`atmosphere.py`). All 0.0006 to 0.007. The other mods' rows are whole-file copies in
  `datapacks/exile-world`, each checked equal to its jar's file plus the one key; they pin the versions listed in
  `mod_air.PINNED` (re-run after an update).

Left alone on purpose: the open sea and rivers (no air, by the tables' rule); peaks, deserts, badlands and volcanic
ground (sparse is their character); the four Reaches, the Quiet, the Core and HBM's crater (their silence is the
point); the Welkin's creatures (docs/sky-life.md owns them); hostile spawns, colours, structures and gates
everywhere; and the vampire forest (its own thread). Still without air: the End (6), the Moon (7, airless), one
Otherside biome, Create Abyss (4), two Alex's Caves biomes. Thin ground cover remains on the cold open ground
(Smokewater Hollows, Outwash Plain, Polygon Tundra, Krummholz, Tusk Steppe, Black Sand Coast): new set pieces there
need a world update, so they wait for their own pass.

Not built, not booted, not heard. To check in game: the AmbientSounds log line "Loaded AmbientEngine" should count
the same regions as before (the stacked files add none); stand in Sedgemere at dusk for frogs and in Hazel Coppice
for no wind; `/exile` or F3 in Heathmoor for quail and crickets. If the beds are unchanged, the resource order is
the other way round and the stacked files need to move to a resource pack loaded above the mods.

## Consolidation (2026-12-17)

Ian: "go through biomes and consolidate redundant biomes that are unique or are functionally similar". Eight overworld biomes that
played the same as a neighbour (same climate, same trees and ground cover, same creatures, a different name) no longer
generate. Each is folded into one survivor by the `merged` table in `rings/overworld.json` (Java: `RingInstaller`,
`RingBiomeSource.ringed`): wherever the terrain would place the merged biome the survivor stands, and the merged biome is
retired, so no anchor cell or stand-in picks it. 364 biomes are registered before and after; 356 can now generate.
The Java is **not compiled** (no Gradle builds unless asked).

| Merged (no longer generates) | Survivor | Ring | Folded onto the survivor |
|---|---|---|---|
| `terralith:wintry_lowlands` | `terralith:wintry_forest` | Hardlands | Rimebloom (dye plant) |
| `terralith:shield_clearing` | `terralith:valley_clearing` | Wake | Woodpecker home |
| `terralith:rocky_jungle` | `terralith:jungle_mountains` | Frontier | Weepwort (dye plant); Mossy Temple may stand here |
| `minecraft:windswept_gravelly_hills` | `minecraft:windswept_hills` | Settling | nothing (it held nothing of its own) |
| `terralith:desert_canyon` | `minecraft:desert` | Hardlands, Frontier | nothing (see below) |
| `terralith:sandstone_valley` | `terralith:desert_spires` | Hardlands | Mowzie's structures may stand here |
| `terralith:sakura_valley` | `terralith:sakura_grove` | Frontier | nothing (same petals, same content) |
| `terralith:lavender_valley` | `terralith:lavender_forest` | Settling | Prismheath (dye plant) |

What stays as it was:

- **Registry ids, biome files, tags and modifiers of the merged biomes.** Chunks saved with them load and play
  unchanged; their air, spawns and structures still apply there. Nothing was deleted.
- **Nothing became unobtainable.** No tag, structure, spawn or feature was held by a merged biome alone
  (checked across the pack's jars and overlays). Where a merged biome was one of only a few homes, the survivor was
  added: the three dye plants above (`dye_plant/*.json`, `docs/progression/dyes.json`), `mossy_temple_biomes` and
  `has_mowzie_structure`.
- **Not folded on purpose:** Goety's Black Assembly and Buried Ritual list the Desert Canyon. Adding the vanilla desert
  would bring two Hardlands structures into the Frontier, and both have other homes.
- **Ambience.** Every survivor already had its own air row (`foreign_air.py`) and sound bed.

Existing worlds: generated chunks do not change. The ring cache is keyed on the table's text, so it is rebuilt once on
the next load and new chunks follow the new table; where new terrain meets old, a survivor may sit beside a patch of
the biome it replaced. No world update is needed (no placed feature was added).

### Left alone, for Ian to call

Each pair looks alike on paper but differs in something a player would notice or the pack depends on.

| Pair or group | Why it was left |
|---|---|
| `terralith:moonlight_valley` / `moonlight_grove` | The valley alone gets the bees' moonlight tree; the grove alone holds habitat and structure tags |
| `bloomingnature:fen`, `marshland` / Blackmoss Fen, Wild Rice Mere, Sedgemere | Each has its own flora; folding needs new placed features and a world update |
| `bloomingnature:brushland` / `terralith:brushland` | Same name, different plants and animals |
| `bloomingnature:desert_oasis` / `terralith:desert_oasis`, `red_oasis` | Different palms and pools; red oasis sits on red sand |
| `fishofthieves:tropical_island` / `spawn:tropical_island` | Each has its own fruit plants and fish |
| `goety:windswept_peaks` / vanilla peaks | Jade and the wind shrine: progression |
| `terralith:cold_shrubland` / `rocky_shrubland` | Same features, but tags treat one as snowy plains; both were placed deliberately |
| `terralith:steppe` / `valley_clearing` | Same content, but the steppe is a Settling biome and the ground four pack biomes are built on |
| `alpha_islands` / `alpha_islands_winter`, the four skylands | Season variants: the difference is the point |
| `terralith:siberian_grove` / `siberian_taiga` | One is mountain, one is land |
| `terralith:amethyst_canyon` / `amethyst_rainforest` | Both gate content |
| `terralith:tropical_jungle` / `minecraft:jungle` | Vanilla jungle is a guaranteed biome; the Terralith one is denser |
| `savanna_slopes`, `savanna_plateau`, `fractured_savanna` / `windswept_savanna` | Terrain shape differs more than content |
| `minecraft:eroded_badlands` / `badlands` | Surface differs (spires) |
| Old-growth pine taiga / old-growth spruce taiga | Vanilla pair; the redwood grove is built on the spruce one |
| `terralith:flower_glade` / `golden_glade`; `cold_grassland` / `highland_woods` | Close, but colour and tree cover differ |
| `bloomingnature:baobab_savanna` | The Termite Savanna is built on its ground |
| `terralith:rocky_mountains` / `stony_peaks`; `emerald_peaks` / `scarlet_mountains` | Mountain tops; emerald peaks carry ore |
| Duplicate seas and rivers (`spawn` / `terralith` deep warm ocean, `terralith:warm_river` / `river`) | Seas and rivers follow the terrain, outside the ring table; fishing and structures hang on them |

The Vampire Forest was left out (another thread has it).

## Ambience extras (2026-12-17)

Ian: "The Welkin Isles should get its on flora and fauna, I do like subtle soundbeds, and the End should get drifting
dust. The moon gets nothing". Data only, apart from two comment lines; not seen or heard in a client.

**Welkin isles.** Sky moths now fly over every island biome at night (`biome_modifier/sky_isle_sky_moth.json`,
`#exile_wilderness:sky_isles`, ambient, 2 to 4), so the islands have a night shift to the skyjelly's day. Nothing
else the pack ships is the sky's own and not already there: cloudcotton, sunmelon, stormbloom, starmoss, starheath
and the windspar are all placed, and the rest of the isles' cover is overworld flowers, cane and lilies. Flora and
fauna that are truly each isle's own need new blocks, models and textures, so they are listed for Ian, not built:

| Isle | Plant idea | Creature idea |
|---|---|---|
| Sky Isle | Kitegrass: tall seed-heads that lean with the island's heading, so the meadow shows which way it sails | Driftlark: a small bird that never lands off the island, nesting under the rim |
| Bloom Isle | Parasol bloom: its seed-parasols lift off and ride the updrafts; the isle's own flower in place of overworld ones | Petal skimmer: a critter that reads as a loose petal until it moves (catch) |
| Sky Fen | Mistreed: a pale reed that beads cloud water; replaces sugar cane up here | Mere skater: a water-strider on the fen pools (catch) |
| Gale Isle | (has starheath and the windspar) | Gale swift: colonies on the calcite bands, out in numbers before a storm |
| The peaks | (has starheath and the windspar) | none asked |

No placed feature was added, so no world update is needed and the vampire forest's epoch is untouched.

**Built the same day** (Ian: "Go for it and get things built in for the Welkin"): all seven, as three plant blocks,
two sky critters and two birds, placed by the islands' own wild palettes and spawn data. The Bloom Isle's overworld
flower patches and the Sky Fen's cane were taken out for them. See [sky-life.md](sky-life.md) § Each isle's own plant
and creature.

**Sound beds, kept sparse so the stillness still reads.** Vanilla biome sound, so they play without AmbientSounds.

| Biome | Bed | How often |
|---|---|---|
| `exile_frontier:long_noon` | no loop; one amethyst resonance | about once in 80 s |
| `exile_frontier:strikefields` | a low hum (the beacon's); an amethyst chime | chime about once a minute |
| `exile_frontier:stillwork` | its basalt loop, as before; metal ticks and creaks (basalt additions) | about once in 17 s |
| `exile_frontier:glassmelt` | unchanged (it already had a loop and additions) | |
| `exile_scp:the_quiet` | no loop; a far sigh (soul sand valley additions) | about once in 100 s |
| `exile_wilderness:core` | a low rumble (basalt loop); lava turning over | about once in 25 s |

**The End.** Faint dust in the six biomes that had none: `the_end`, `end_highlands`, `end_midlands`, `end_barrens`,
`small_end_islands` and `nullscape:void_barrens`, at 0.001 to 0.0015 (`mod_air.py`; the copies are Nullscape's files
for those ids plus the one key, in `datapacks/exile-world`). Crystal Peaks and the Shadowlands keep their own.

**The Moon.** Nothing, by Ian's word: it stays empty.

## Everywhere modifiers gated to fitting biomes (#3406, 2026-12-12)

None of the broad `#minecraft:is_overworld` modifiers below targets the whole overworld any longer, and none reaches `exile_frontier:dissonance`:

| Modifier / structure tag | Biome tag | Biome kinds |
|---|---|---|
| `terramity:pink_fairy_spawns` | `#terramity:pink_fairy_biomes` | Flower forests, cherry/sakura groves, blooming plateaus/valleys, lavender groves, orchards, hay meads, Bloom Isle |
| `terramity:green_fairy_spawns` | `#terramity:green_fairy_biomes` | Old-growth birch/pine/spruce forests, dark forests, lush valleys, forested highlands, Grove of Einhar, Hazel Coppice, Gall Oak Pasture, Redwood Grove |
| `terramity:blue_fairy_spawns` | `#terramity:blue_fairy_biomes` | Lush caves, moonlit groves/valleys, amethyst rainforest, emerald peaks, Fogwood, Foxfire Hollows, Selenite Caves |
| `terramity:has_structure/fairy_fountain_biomes` | `#terramity:fairy_biomes` | Union of the three fairy biome tags (flower, old-growth, and moonlit forests/caves) |
| `terramity:cave_gnome_spawns` | `#terramity:gnome_biomes` | Hills, forests, and underground caves (`#minecraft:is_hill`, `#minecraft:is_forest`, `#c:is_cave`, `#c:is_underground`, plus Wilderness downs/woods/heathmoor) |
| `celestisynth:lunar_crater` & `lunar_crater_ring` | `#celestisynth:lunar_crater_biomes` | Open dry ground: deserts, badlands, savannas, `#c:is_dry/overworld`, arid flats/scarps/ergs, Tusk Steppe, Outwash Plain, Summit Scree, Outlands flows/barrens, Scintillant Sands |
| `exile_core:life_crystal` | `#exile_core:has_life_crystal` | Caves and karst underground (`#c:is_cave`, `#c:is_underground`, lush/dripstone/deep-dark/Terralith caves, Sinkwater Karst) |
| `exile_core:mana_crystal` | `#exile_core:has_mana_crystal` | `#exile_core:has_life_crystal` plus amethyst canyons/rainforests and moonlit groves/valleys |

## Wilderness biome landmarks (#3402, 2026-12-12)

Every Exile Wilderness land biome that scored `S=0` in `docs/biome-audit-all.md` (all 32) now has one verb-grounded landmark of its own in `LandmarkKind` / `BiomeLandmarks.java`, generated with its own structure, `globe_spread` structure set, single-biome `#exile_wilderness:has_structure/<id>` tag, and Find loot table by `mods/exile-wilderness/tools/gen_biome_landmarks.py` (every loot container passes through `Placer.loot` -> take-only Find). Not compiled or booted; re-score with `tools/worldgen/biome_content` after the next server build.

## Aether's four biomes differentiated (#3404, 2026-12-12)

`mods/exile-wilderness/tools/gen_aether_biomes.py` writes 12 `exile_wilderness:landform` features and `mod_loaded: aether` biome modifiers under `exile_wilderness:aether/` (keeping the Welkin thread #3393's biomes untouched):

- **`aether:skyroot_meadow`**: `meadow_quicksoil_drift`, `meadow_flower_ring`, and `meadow_ambrosium_deposit` (D≥1, F≥1).
- **`aether:skyroot_grove`**: `grove_fallen_skyroot`, `grove_mossy_boulders`, and `grove_icestone_vein` (D≥1, F≥1).
- **`aether:skyroot_woodland`**: `woodland_berry_thicket`, `woodland_golden_windfall`, and `woodland_zanite_deposit` (D≥1, F≥1).
- **`aether:skyroot_forest`**: `forest_holystone_arch`, `forest_cloud_pillars`, and `forest_gravitite_ore` (D≥1, F≥1).

## End and Moon biomes given set pieces and Act 8/9 resources (#3405, 2026-12-12)

`mods/exile-wilderness/tools/gen_end_moon_biomes.py` writes 35 `exile_wilderness:landform` features and `mod_loaded`-guarded biome modifiers (105 JSONs) under `exile_wilderness:{end,moon}/` so every End (all 8) and Moon (all 7) biome scores at least `D≥1` and `F≥1`:

- **End (`exile_wilderness:end/`):** `the_end` (obsidian ring, end cairns, crystal vein), `end_barrens` (ventifacts, fracture bowl, enderite vein), `end_midlands` (purpur arch, chorus mounds, enderite ore), `small_end_islands` (shatter arch, star deposit), `end_highlands` (enderite deposit), `nullscape:void_barrens` (drifting debris, shattered arch, obsidian vein), `nullscape:crystal_peaks` (crystal spires, harvestable amethyst geode).
- **Moon (`exile_wilderness:moon/`, `mod_loaded: rocketnautics`):** `lunar_maria` (impact glass bowl, basalt ridges, titanium deposit), `lunar_highlands` (old lander wreckage, anorthosite vein), `lunar_megaregolith` (ejecta ring, boulder field, titanium ore), `lunar_aged_chasm` (terraces, arches, titanium vein), `lunar_basalt_chasm` (cooled vents, basalt columns, iron/titanium deposit), `lunar_aged_spikes` (talus boulders, quartz/titanium vein), `lunar_basalt_spikes` (glass cones, titanium vein).

## Twilight Forest, The Sift, and Prehistoric biomes (#3407, 2026-12-12)

- **Prehistoric (`fossilslegacy`, 10 biomes): unreachable in play — dropped from the audit.** Per `docs/plans/fossils-intake.md`, Fossils Legacy is integrated strictly as an overworld paleontology/revival chain (Banded Scarps fossil beds, badlands dig sites, Tusk Steppe permafrost) plus Anu's Nether Weighing Hall; no Prehistoric dimension travel exists on the progression ladder and revived animals have no wild spawns. Excluded via `UNREACHABLE_NS = {'fossilslegacy'}` in `tools/worldgen/biome_content/analyse.py`.
- **Twilight Forest (`exile_wilderness:twilight/`, `mod_loaded: twilightforest`):** `mods/exile-wilderness/tools/gen_tf_sift_biomes.py` adds 24 `exile_wilderness:landform` features/modifiers covering every `D=0` biome (`lake`, `stream`, `thornlands`, `final_plateau`, `glacier`, `underground`) and every `F=0` biome (all 13, via liveroot/carminite/trollsteinn/mazestone/deadrock/amber deposits), plus `TWILIGHT_AIR` rows for all 15 airless TF biomes (ready for `--from DIR` once the TF jar is unpacked on the build host).
- **The Sift (`exile_wilderness:sift/`, `mod_loaded: the_sift`):** `gen_tf_sift_biomes.py` adds 14 `exile_wilderness:landform` features/modifiers covering both `D=0` biomes (`siftslate_caves`, `corrupted_sift`) and all 10 `F=0` biomes (siftite, charoite, ichor, royal sculk, coal, and diamond veins/deposits). Every Sift biome now scores `D≥1` and `F≥1`.
