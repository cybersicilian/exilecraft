# Biome audit (2026-12-11)

Ian asked to audit every biome for content after the Dissonance look pass (#3358). Each biome is scored 0 to 2 on three things: **look** (terrain, palette, set pieces you see from afar), **life** (creatures and plants that belong to it) and **verb** (something to do or gather there that you can't elsewhere).

## What changed with the audit

- **Air for every Wilderness biome.** None had particles or land-made sounds except Foxfire Hollows. `mods/exile-wilderness/tools/atmosphere.py` holds one line of air per biome (chalk dust, seed fluff, petals, snow, ash, salt...); the four Act 10 Reaches got theirs by hand. AmbientSounds still owns the sound beds by biome tag, so the table adds only particles and, for Obsidian Flows, the basalt-delta sound.
- **Data-only set pieces for the blandest biomes.** `mods/exile-wilderness/tools/setpieces.py` uses the landform shapes we already have (column, boulders, log, bowl) and flower patches by noise: loess pillars, steppe erratics and old tusks, tundra and krummholz erratics, gorse common erratics, scree needles, meadow drifts in Hay Meads and Bloom Isle, fen pools on Sky Fen, calcite boulders on Gale Isle.
- Both tables are applied by `biomegen.write_biome`, so regenerating a ring keeps them, and `--patch` re-applies them to the JSON in place.
- Not compiled or booted. Needs a Lens tour of the changed biomes (#3396).

## Still owed (issues)

- #3392 The four Act 10 Reaches (Glassmelt, Long Noon, Stillwork, Strikefields) have ore and mobs only: each needs its set pieces.
- #3393 The Welkin and Sky Isle need flora of their own.
- #3394 Sargasso and Trench need a reason to go there.
- #3395 Verdigris Wilds needs a native creature or its shrine's verb.
- Broad `is_overworld` biome modifiers add fairies, gnomes, lunar craters and life crystals to every biome, the Dissonance included. Worth a pass when each biome gets its own roster.

## Every biome

| Biome | Where | Look | Life | Verb | Verdict |
|---|---|---|---|---|---|
| `exile_frontier:dissonance` | Settling (Act 2) | strong | some | strong | Rebuilt 2026-12-11 (#3358): glassed trees, spires, rifts, swell vents, tuning posts, ringing ground, own sound. |
| `exile_frontier:scintillant_sands` | Frontier | strong | some | strong | Keep: violet dunes, glimmer crystals, eternal twilight, the ziggurat. |
| `exile_frontier:verdigris_wilds` | Frontier | strong | thin | some | Keep the look (moss floor, azalea groves, verdigris boulders). Owed: a native creature or the Mossback shrine's verb (#3395). |
| `exile_frontier:glassmelt` | Act 10 Reach | thin | strong | some | Bland: ore and mobs only, no features. Needs its glass crust, magma vents and heat set pieces (#3392). Air added (ash, nether additions). |
| `exile_frontier:long_noon` | Act 10 Reach | thin | strong | some | Bland: ore and mobs only. Needs the mirror fields and prism spires (#3392). Air added (light motes). |
| `exile_frontier:stillwork` | Act 10 Reach | thin | strong | some | Bland: ore and mobs only. Needs the stopped clockwork set pieces (#3392). Air added (brass motes). |
| `exile_frontier:strikefields` | Act 10 Reach | thin | strong | some | Bland: no features at all. Needs coil spires and strike-glass (#3392). Air added (sparks). |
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
| `exile_wilderness:shoals` | Sea | some | thin | some | Thin but fine for a crossing; seagrass and sand. |
| `exile_wilderness:barrier_reef` | Sea | strong | some | some | Keep: the reef. |
| `exile_wilderness:kelp_forest` | Sea | strong | some | some | Keep: kelp, rocks. |
| `exile_wilderness:sargasso` | Sea | some | thin | some | Thin: weed mats. Owed: something under the weed (#3394). |
| `exile_wilderness:ice_shelf` | Sea | some | some | some | Keep: shelf with holes. Snow added. |
| `exile_wilderness:trench` | Deep sea | some | thin | thin | Thin: a dark floor. Owed: a reason to dive (#3394). |
| `exile_wilderness:vent_field` | Deep sea | strong | thin | some | Keep: smokers on the floor. |
| `exile_wilderness:boundary_sea` | World edge | thin | thin | thin | Empty on purpose: the sea at the world's edge. |
| `exile_wilderness:brine_caves` | Cave | strong | thin | some | Keep: brine pools. Salt in the damp added. |
| `exile_wilderness:foxfire_hollows` | Cave | strong | strong | strong | Keep: foxfire, glowworms, spore air. |
| `exile_wilderness:guano_caves` | Cave | some | some | some | Keep: guano. Dust added. |
| `exile_wilderness:rime_caves` | Cave | strong | thin | some | Keep: rime floor and ceiling. Snow drift added. |
| `exile_wilderness:selenite_caves` | Cave | strong | thin | some | Keep: selenite. Crystal light added. |
| `exile_wilderness:core` | The Core | thin | thin | some | Thin: layer seams only. Owned by the globe work (docs/globe.md); ash added. |
| `exile_wilderness:welkin` | The Welkin | thin | some | some | Bland: bare islands. Owed: the Welkin's own flora (#3393). Cloud wisps added. |
| `exile_wilderness:sky_isle` | The Welkin | thin | strong | some | Bland: meadow flowers only. Owed with #3393. Cloud wisps added. |
| `exile_wilderness:bloom_isle` | The Welkin | thin | some | some | Was bland. Now flower drifts and falling petals. |
| `exile_wilderness:gale_isle` | The Welkin | thin | some | some | Was bland. Now wind-scoured calcite boulders and wisps. |
| `exile_wilderness:sky_fen` | The Welkin | thin | some | some | Was bland. Now moss-rimmed pools on the islands. |
| `exile_scp:the_quiet` | Exile SCP | some | some | some | Not audited in depth: its own lane. |
| `terramity:scorched_caves` | Terramity port | strong | some | some | Keep: igneostone and deltas. |
