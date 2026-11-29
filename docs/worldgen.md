# World generation, structures and villages

Owner: the world generation thread (started 2026-11-28). This is the working spec for how the world is shaped,
what spawns in it and how it looks. The design bible wins on order, numbers and style; the pack plan wins on what is
in the pack. Custom biomes (the Dissonance, Verdigris Wilds, Starfall craters) and the Sunken Foundry belong to Exile
Frontier; village simulation belongs to Exile Commons. This doc covers everything else in the world, and how
generated villages are built so Commons can run them.

## First rule: it has to look good

Ian, 2026-11-28: things get made pretty before more gets added. So world generation is judged by eye before it is
judged by features:

1. **Every change is looked at.** Exile Lens (`mods/exile-lens`) flies a camera tour of a fresh world and saves
   screenshots. A world-gen change lands with a tour from before and after it. Nothing ships on "it should look fine".
2. **Vanilla-plus, not a theme park.** Terrain is big and believable (Tectonic), biomes are vanilla-plus (Terralith).
   No neon biomes, no candy palettes, no floating junk. The bible's look holds: physical, made by hand, materials tell
   the act.
3. **Sparse structures, each one worth finding.** A world dotted with a hundred unrelated buildings reads as a mod
   list. We keep few structure families, spread them out, and make each fit the Starfall story.
4. **One palette for things people built.** Every generated building, ruin or village uses the bible's act materials:
   wood, stone, rope and raw copper for survivors (Acts 0 to 1); brass, copper, riveted iron and leaded glass for the
   old artificer order, now weathered to verdigris (ruins); Resonance blue-white only where Resonance really is.

**Blocks for built things** (agreed with the art thread, matching `art/palette.json`):

| Builder | Blocks |
|---|---|
| Survivor villages and camps | Spruce and dark oak; cobblestone, stone bricks, mud bricks; wool and hay for rope and cloth; unwaxed copper and cut copper, fresh or exposed; Create brass casing and brass blocks used sparingly; Create framed glass as leaded glass until ours exists |
| Artificer ruins | Weathered and oxidized copper (cut, chiseled, grates, unlit bulbs) with cracked stone bricks and moss; brass reads old and dull |
| Resonance | Never on vanilla light sources (soul lanterns are a different blue). In ruins only as starfall shards (art batch 09) |

## The stack

All pinned in `pack/mods/` (packwiz). Every one is NeoForge 1.21.1 and server-side (clients don't need them for
vanilla-plus blocks, but the pack ships them to both).

| Layer | Mod | Version | Role | Notes |
|---|---|---|---|---|
| Terrain | Tectonic | 3.0.28 | Continents, real mountains, deep valleys, big caves | Needs Lithostitched |
| Library | Lithostitched | 1.8.1 | Worldgen modifiers, processor injection, compat glue | Also our tool for restyling vanilla structures |
| Biomes | Terralith | 2.6.2 | ~95 vanilla-plus biomes, no new blocks | Its own structures (mage towers, fortified villages) clash with the lore: turn them off in its config (#40) |
| Biome API | TerraBlender | 4.1.0.8 | How Exile Frontier's biomes join the world | Frontier depends on it |
| Nether | Incendium | 5.4.4 | Big, varied Nether biomes and structures | Alpha on 1.21.x; the Act 4 to 5 rework sits on it (#41) |
| Nether | Amplified Nether | 1.2.16 | A 256-high Nether: the "bigger Nether" | Same authors as Incendium, made to stack |
| End | Nullscape | 1.2.14 | A larger, stranger outer End for the Dragon rung | |
| Structures | YUNG's API + Better Dungeons, Mineshafts, Strongholds, Desert Temples, Jungle Temples, Ocean Monuments, Witch Huts, Nether Fortresses, End Island, Bridges | 1.21.1 NeoForge builds | Vanilla structures rebuilt, vanilla-plus | Kept because they replace rather than add: no new families |
| Structures | Create: Let The Adventure Begin | 4.1.1 | Create-themed ruins and outposts | Needs Create (#4); fits the brass-and-copper look; loot routed through Exile Core later |

Left out, and why: When Dungeons Arise (huge medieval castles; a second architectural style that doesn't fit the
Starfall look), Towns and Towers and the other village packs (ARR or NC licences, and their houses don't follow
Commons' room rules), Biomes O' Plenty (new wood and blocks overlap Terralith's job; revisit only for plants, #21).

## Overworld

**Terrain.** Tectonic's default preset: continents with real inland, mountain ranges you can see from far off, and
river valleys. It keeps the world -64 to 320. The centre (0, 0) is where the Sunken Foundry goes; Frontier places it
with its own structure and terrain adaptation, and this pack keeps other structures out of a 512-block radius there
(#42). Frontier places the Foundry in code on first server start and owns the exclusion in code too: a hook skips
structure starts within 32 chunks of the origin, with the tag `exile_frontier:allowed_near_foundry` for exceptions. The Foundry itself is a labyrinth about 115 by 115
blocks (x and z from -57 to 57, y 24 down to the Descent chamber at -28) that Frontier overwrites solid and carves, so
ores and caves inside that box are simply replaced; the ore pack places nothing special there.

**Biomes.** Terralith over Tectonic, plus Frontier's three. Biome colours (grass, foliage, water, fog, sky) stay
Terralith's until the tour says otherwise; any tuning goes in `datapacks/exile-world` as overrides, one biome a file.

**Fluids are finite.** `datapacks/exile-world` turns off `waterSourceConversion` and `lavaSourceConversion` on load,
so no infinite water or lava sources before Act 7, and `pack/defaultconfigs/create-server.toml` sets Create's
`hosePulleyBlockThreshold` to -1, so a hose pulley never treats a lake as infinite. This thread is the one owner of
every infinite-fluid setting (agreed in the redundancy audit, #49). Wells, rain collectors and draining rivers are
Exile Core's (#16).

**Climate and soil.** Exile Core owns them (#21): temperature and rainfall from biome, altitude, season (Serene
Seasons) and pollution. World generation's part is that every biome Terralith adds gets a climate row; the ore and
climate tables share one biome list so nothing is missing (#21 carries the list).

## Ores: one table, keyed to the acts

This table and `datapacks/exile-ores` are the one source for ore placement (the pack plan points here, #49).
`datapacks/exile-ores` is the only thing that places ore. It removes vanilla's ore features from every Overworld
biome and adds its own, one per row below. Mods' own ore generation is switched off (Create's by data-pack override,
the rest by config as each mod joins in #4). `datapacks/tools/check_ores.py` fails if any ore block is placed twice
or if a vanilla ore feature is still active. Numbers are first drafts, to tune on the tour.

| Ore | Act | Height (blocks) | Vein size | Veins per chunk | Why there |
|---|---|---|---|---|---|
| Coal | 0 | 0 to 192, peak 96 | 17 | 18 | Fuel for the first fires and boilers; burning it pollutes |
| Copper | 0 | -16 to 112, peak 48 | 14 | 12 | The first metal: Create's andesite tier, the first Tinkers parts |
| Iron | 1 | -24 to 72, peak 24 | 9 | 10 | Create's brass tier, the smeltery's first casts |
| Zinc (Create) | 1 | -16 to 64, peak 24 | 9 | 6 | Brass. Placed only when Create is loaded |
| Redstone | 1 | -64 to 16, peak -32 | 8 | 5 | The wiring carrier (#22) |
| Gold | 2 | -64 to 32, peak -16 | 9 | 4 | Shardglass parts and Resonance contacts |
| Lapis | 3 | -64 to 32, peak -16 | 7 | 2 | Pigment and first multiblock lenses |
| Diamond | 6 | -64 to -40, deepslate only | 8 | 3 | The Deep Dark rung: echo resonators and enchanting tiers |
| Emerald | none | not placed | | | Emeralds leave the pack with emerald trading |

Not yet placed, each waiting on a decision elsewhere: tin and lead (which mod supplies them once AlmostUnified picks
one item per metal, #4), echo-bearing ores (Act 6, an Exile Core item), Verdigris ore and Shardglass (Frontier's
biomes, rows owed to this pack), cobalt and the Nether alloys (the Nether rework, #41), End and space ores (Act 8 to
9). Vanilla's giant copper and iron veins come from the terrain noise rather than features; they stay, since they
are Act 0 and 1 metals in big veins, which is what the table wants anyway.

Later acts, from the pack plan's old ore table (kept here so there is one source): the Nether gives cobalt and the
Nether alloys (Acts 4 to 7, #41); deepslate and the Deep Dark give echo-bearing ores (Act 6); the End and space give
ores only the End and CelesTech's asteroid rockets return (Act 8); second-wave hangars drop engine bronze, gunmetal and
drill carbide as boss and hangar loot only (Act 9); each Reach has one exotic found only there (spring steel, kiln
glass, charged copper, starlit crystal; Act 10); and the maps and bosses give exotic materials that never generate in
the world. Create: Ore Excavation's endless veins and the asteroid rockets mine only their own rung's metals.

Mining tier still gates use: a Tinkers tool mines its own act's tier and below (design bible, content spec), so a
deep diamond seen early is only a promise.

## Structures

Three kinds, one look: the rebuilt vanilla structures, our own ruins and landmarks, and other mods' structures brought in line.

**Vanilla structures, rebuilt** (Ian, 2026-11-29; #157). Vanilla structure generation goes off, and every vanilla
structure comes back as one of our landmarks: our look, one of our cultures' names, a lore book, a discovery title,
the map record (#130) and ring placement. Each rebuild switches off its vanilla structure set, and the YUNG's set
that replaced it, in the same commit (Exile Wilderness data sets the set's `frequency` to 0). Nothing goes off before
its rebuild exists. Loot keeps the vanilla table, which the progression data pack already remaps per act, so a
structure's content stays where the ledger put it.

| Vanilla | Rebuilt as | Culture | Ring (Act) | What's there | State |
|---|---|---|---|---|---|
| Swamp hut | **Hedge House**: a hedge alchemist's stilt house in the shallows | Settler | Settling (1) | A witch; cauldron, herbs, notes on the cauldron map | Built |
| Ruined portals (7) | **Failed Gate**: an Artificer ring of Foundry obsidian that took the note and failed | Artificer | Wake to Settling (1) | Ruined-portal chest; the report says the way below opens only at the Foundry | Built |
| Pillager outpost | **Hollowed Watch**: a blackened tower with tents and an empty cage | Hollowed | Settling to Frontier (1 to 2) | Pillagers; outpost chest; the creed of the Hollow Star | Built |
| Desert pyramid | **Reliquary**: an Artificer tomb half drowned in sand | Artificer | Frontier (3) | Brushable sand, a sealed vault, four chests, the plate | Built |
| Igloo | **Trapper's Lodge**: a sunk log cabin with a cold cellar | Settler | Hardlands (5) | Igloo chest in the cellar; the trapper's journal | Built |
| Jungle temple | Overgrown Reliquary | Artificer | Frontier (3) | Traps and puzzles | Planned |
| Woodland mansion | Hollowed Hall | Hollowed | Settling to Frontier (2) | Evokers and vindicators | Planned |
| Trail ruins | Ash-Buried Village | Settler | Frontier (3) | Archaeology | Planned (buried siting) |
| Shipwrecks | Foundered barge | Settler | Settling (1) | Supply and map chests | Planned (ocean siting) |
| Ocean ruins | Drowned Quarter | Artificer | Settling (1) | Archaeology, drowned | Planned (ocean siting) |
| Buried treasure | Smuggler's Cache | Settler | Settling (2) | Heart of the sea | Planned (buried siting) |
| Monument | Drowned Resonator | Artificer | Hardlands deep ocean (5) | Guardians, elder guardians | Planned |
| Trial chambers | Proving Halls | Artificer | Frontier (3; ominous 5) | Trial spawners and vaults | Planned (underground siting) |
| Stronghold | Sealed Gate | Artificer | Hardlands (portal at 8) | The End portal | Planned |
| Ancient city | Hushed City | Artificer | Hardlands (6) | The Warden's arena | Planned (underground siting) |
| Mineshafts | Old Workings | Artificer | under every ring (1) | Rails, cave spiders | Planned; YUNG's mineshafts until then |
| Villages | Settlements | Settler | by ring | Commons towns | #131 |
| Fortress, bastion, end city | Nether and End kinds | | Acts 4 to 8 | Wither altar, netherite, elytra | When the Nether rework settles; YUNG's fortresses and End island until then |

**Cultures.** Artificer (the old order who built the Foundry), Starwatch (the astronomers), Settler (the survivors)
and **Hollowed**, the raiders. Vanilla's illagers are the Hollowed, who serve the Hollow Star, the pack's last enemy.
Their watchtowers, halls and forts all carry that one thread.

**Other mods' structures** keep their buildings and join ours (#158). Boss lairs and ruins from Cataclysm, Mowzie's,
Iron's Spellbooks, Apotheosis, Incendium and Create: LTAB, plus the vanilla and YUNG's structures not yet rebuilt, are
on `data/exile_wilderness/landmarks/adopted.json`. Each gets a generated name in a culture, the same discovery title and
the same map record. The tour then checks every one against the palette. One that clashes gets a processor list
(block swaps) or is cut, and each one moves into its act's ring. The YUNG's jars leave the roster as their rebuilds
pass the tour. Twilight Forest keeps its own names, because it is its own world.

**Artificer ruins** (ours, Acts 0 to 3): the old order's works, weathered to verdigris. They tell the story and
point the way to the centre. One family, several sizes:

| Piece | Look | Why you go |
|---|---|---|
| Relay pylons | Lines of toppled brass-and-copper pylons along ridges, all pointing toward the Foundry at (0, 0) | Navigation and lore: follow the line home. Scrap copper and brass |
| Survey posts | A collapsed hut with a cold lamp, a chart table and a Ledger page | Early loot, a Ledger page that fills in the map |
| Tuning towers | A tall broken tower with a bell frame, half buried | The Tolling Ring's lore; Act 1 materials |
| Workshop ruins | A roofless workshop with seized gearwork and a cracked kiln | Create parts, a first look at the brass tier |
| Old wells | A stone well head over a real aquifer shaft | Finite water: a well that already reaches the water table |

They are built as jigsaw structures in `datapacks/exile-world` (templates authored as NBT, see "How we build
pieces" below), with spacing wide enough that each one is a find (#43).

**Create: Let The Adventure Begin** fills the Create-flavoured gap (mills, outposts) with the same brass-and-copper
look. Its structures are checked on the tour; any that read as a different style are switched off.

Frontier's places (craters, Verdigris Wilds shrines, the Dissonance, the Sunken Foundry) sit on top of all this and
follow the same palette.

## Storytelling through the world

Ian, 2026-11-28: the world itself should tell the story, and lore books scattered through it are logged in the
player's journal, Skyrim-style, with some books raising skills.

**Placement tells the story.** Nobody explains the Starfall; the world shows it, and the order things are found in
is the order the story is learned:

| Where you are | What the world shows | What you learn |
|---|---|---|
| Spawn and the first days (Act 0) | Survivor camps gone cold, a dead campfire and a bedroll by a survey post; a relay pylon line on the nearest ridge | Others came here before you, and didn't last. The pylons go somewhere |
| Along the pylon lines (Acts 0 to 1) | Pylons get less ruined as they near the centre; survey posts with charts that mark the line | The old order ran a network, and it all led to one place |
| Tuning towers and the first craters (Act 1) | Broken bell frames; a fresh crater after the Tolling Ring falls, with a survey post that saw an old one | Why bells, why stars, what Resonance is |
| Verdigris ruins and workshops (Acts 2 to 3) | Gearwork seized mid-task, tools laid down, a workshop log stopping mid-sentence | The order didn't fall in battle; their machines failed them |
| The Sunken Foundry (Act 4) | The order's last great work, sunk on purpose, its furnaces cut into the Nether | What they were reaching for, and what they were hiding from |
| The deep and the Nether (Acts 5 to 7) | Sealed vaults with archive shelves; fortress altars | The Hollow Star, named for the first time |

Environmental details follow the lore voice rule: nothing is mysterious for its own sake, and every detail could be
explained by someone who was there. A cold lamp is cold because its Resonance cell ran dry, and the player can find
that cell.

**Lore books.** The old artificers wrote things down. Books are found on lecterns and desks in ruins, in survey
posts, in villages' town halls and in dungeon loot, each placed where its writer would have left it.

- **Every book is logged in the Ledger** when first read, under a Library tab, with where it was found marked on the
  Ledger's map. Reading a book again from the Ledger is always possible, so nobody has to carry a library.
- **Three kinds**, with one look each (the art thread makes three covers):
  - **Journals and letters**: the story. Short, in the order's voice: practical, weary, proud. Most books are these.
  - **Field notes**: practical hints that are also lore (where a metal shows up, what a boss is weak to). The Ledger
    turns a field note into a map mark or a bestiary line.
  - **Treatises**: the skill books. Reading one for the first time raises its skill by one level, once per player
    per treatise, as in Skyrim. There are five per skill, placed so they arrive across the acts (an Act 0 Mining
    treatise in a survey post, the Act 6 one in a sealed vault), so they speed a skill up without replacing play.
- **Books are data**: one JSON per book (id, kind, title, author, act, text, skill for treatises), so writing a book
  needs no code, and AI-written content (#17) can add books later through the same format.
- **Placement is data too**: a loot-table entry or a structure template's lectern names the book, so a book's home
  is set where its structure is.

Who builds what: Exile Core owns the book item, the Ledger's Library tab and the treatise effect (it already owns
skills and the Ledger); this thread owns where books are placed and writes the first set; the design bible's lore
voice governs the text; the art thread makes the covers (#45).

## Villages

Commons runs towns as freeform rooms judged by rules (no schematics, no hut blocks), with stockpiles for blocks and
roads that towns build themselves. Generated villages are the seed of that system, so they are built to its rules,
not vanilla's:

- **Every home passes the room scanner**: a door, a light, a bed, and furniture with value rows. A generated
  townsperson has a real home on day one.
- **Every work building holds its work block**, so its profession is known without a job-site block hunt.
- **A town hall with the Town Ledger block** (Commons' `exile_commons:town_ledger`), which registers the settlement
  in Commons' ledger when the village first loads.
- **A market square with stalls** and **a stockpile yard**: the village's block stock sits on the ground, as the
  storage rule wants.
- **Gates and a short road stub at each side**, so the road links Commons' builders lay later start from a gate,
  not from a garden.
- **Starts at hamlet or village tier** (6 people at most), so growth is the player's doing.
- **Survivor style**: wood, stone, rope, raw copper, patched with salvaged brass and leaded glass from the ruins;
  lamps are plain oil lamps (no Resonance glow until a town earns it). One set per climate: temperate (timber and
  copper roofs), arid (sandstone and verdigris awnings), cold (spruce, slate and deep eaves), wet (stilts and
  boardwalks), and mountain (stone terraces cut into Tectonic's slopes).

**Rework (Ian, 2026-11-29; #131): villages are settlements built in code, placed by ring, named and mapped.**
Villages use the landmark machinery instead of jigsaw templates. That gives them the same ring placement, seeded
variety, generated names and discovery record as landmarks:

- **Placement.** `LandmarkPlacement` with more copies per ring: about 3 hamlets in the Wake, 4 villages each in the
  Settling and the Frontier, 3 in the Hardlands and 2 in the Outlands. Villages in a ring stay at least 900 blocks
  apart. Past 5,000 they keep a 1,500-block minimum spacing (they are people, not landmarks, so they stay commoner).
  Vanilla's `minecraft:villages` set is switched off once ours generate.
- **Freeform layout.** A well or market square at the heart, then short lanes that follow the slope, with houses set
  along them at irregular angles and gaps. No grid and no two the same. Each house is built from the kit (walls,
  roofs, door, bed, light, furniture rows), so it passes Core's `HomeScore` on day one. The town hall holds the Town
  Ledger, so Commons registers the settlement when the village first loads. The stockpile yard holds the village's
  stock on the ground.
- **Climate sets** from the biome at the square: temperate, arid, cold, wet (stilts and boardwalks) and mountain
  (terraces).
- **Roads between villages.** Neighbouring villages in a ring are known from the placement. A worn path (coarse
  dirt, gravel, the odd fallen milestone) is laid along the line between each pair, chunk by chunk, bending round
  water and cliffs. Commons' road builders later upgrade these paths, starting from the gates.
- **Names and the map.** Each settlement gets a Settler-culture name (Ashford, Brackholm, Wethermere). Entering shows
  the name and records the place the same way as landmarks, so the map marks villages too (#130).

**How we build pieces.** In code, from one kit of parts per climate set (`LandmarkKind` builders), so a style change
is one edit. Each house type ships with a room-scanner game test.

**Redwood groves (#71).** `mods/exile-wilderness` adds the pack's living-wood landmark. Redwood groves replace old
growth spruce and pine taiga through TerraBlender: cool, wet, inland. A grove has four size classes:

| Class | Trunk | Height | How often |
|---|---|---|---|
| Young | 1x1 | 22 to 32 | 2 per chunk |
| Mature | 3x3 | 45 to 70 | 1 per chunk |
| Great | 5x5 | 80 to 110 | 1 in 3 chunks |
| Elder | 7x7 | 130 to 170 | 1 in 28 chunks |

Every trunk tapers, flares at the foot and stands on buttress roots that reach into the ground. Elders are always
hollow:
- a doorway between two roots;
- a spiral stair up to a chamber with knot-hole windows, a lantern and a loot barrel;
- heartwood above the chamber;
- a root cellar below.

Saplings follow GregTech-style squares: the largest filled square of 1, 3, 5 or 7 decides the size, so a 7x7
planting grows an elder. Squares of 5 or more grow slowly and ignore bone meal. Logging XP for a giant tree scales
per tree, not per log (Exile Core). Textures are stand-ins until the art pass.

**Logical completion (Ian, #88).** A new wood gets every wood block. Exile Wilderness registers the whole vanilla
family for redwood, with its own wood type: logs, wood, stripped, planks, stairs, slab, fence, gate, door, trapdoor,
pressure plate, button, signs, hanging signs, boat and chest boat. Every other mod's wood family (Quark,
Supplementaries, Macaw's, Handcrafted, Farmer's Delight, Create and the rest) comes from Every Compat, which
generates them from our planks and log. New stone families need a generator of our own (#88).

**The world in rings (Ian, #106).** Biomes are laid out in rings around the Sunken Foundry, act rising outward, and
everything progression needs lies within about 5,000 blocks. `mods/exile-wilderness` wraps the overworld's biome
source at server start (`world/rings/`), and the layout is data: `data/exile_wilderness/rings/overworld.json`.

- **The climate map still decides first.** Tectonic's terrain, Terralith's biomes and ours (through TerraBlender)
  pick every column as before. The ring layer only filters, so terrain shape never changes.
- **Rings, drafted until the progression pass confirms the acts:**

  | Ring | Radius | Acts | Brings |
  |---|---|---|---|
  | Wake | 0 to 600 | 0 | Plains, forests, birch, flower forest, gentle Terralith valleys; meadow on high ground. Holds the Foundry's 512-block exclusion. |
  | Settling | 600 to 1,500 | 1 to 2 | Taiga, dark forest, swamp, savanna, lavender and moonlight groves; windswept hills. |
  | Frontier | 1,500 to 2,700 | 3 to 4 | Redwood groves, old growth taiga, jungles, Verdigris Wilds, mangroves, desert, badlands; the first true peaks. |
  | Hardlands | 2,700 to 3,900 | 5 to 6 | Snow and ice, eroded and wooded badlands, bamboo; frozen and painted peaks. Unlisted Terralith biomes start here. |
  | Outlands | 3,900 to 5,000 | 7 to 9 | Volcanic craters and peaks, Yellowstone, skylands, amethyst canyon, cloud forest, caldera, mushroom fields. |
  | Beyond | 5,000 and out | | Everything, unlimited. |

- **Voronoi cells, not circles.** The map is cut into cells of about 320 blocks with jittered centres and noise-bent
  edges. Each cell belongs to one ring, chosen from its centre's distance with a per-cell offset, so ring borders
  wander and the pattern never repeats. `tools/ring_map.py` draws it for any seed.
- **What a ring does to a column.** Oceans, rivers, beaches and caves always pass through, so coasts and caves follow
  the terrain. A land or mountain biome from a later ring is swapped for one of this ring's biomes of the same kind
  (land for land, mountain for mountain), one choice per cell, so a swap reads as a region. A ring allows its own
  biomes and every inner ring's.
- **Every biome is guaranteed.** Each ring's biomes get two anchor cells round the ring's middle at seed-rotated
  angles, where that biome is forced on the matching ground.
- **Climate and soil** come from the biome (Exile Core), so they follow the rings: the world warms, dries, freezes and
  turns volcanic as you go out. **Redwood groves** sit in the Frontier ring. The four Reaches are
  their own pillar dimensions at Act 10, not part of this map; the outer ring is the Outlands. The act per ring waits
  on the progression pass.
- **Existing worlds** keep their wrapper in level.dat. Changing the JSON changes only chunks not yet generated.

## Landmarks

Ian (2026-11-29): "structures like this", meaning a ruined, overgrown observatory with a verdigris dome and a brass
telescope on a snowy hill at night, "that populate the world", each named, with flavour and lore, and marked on the map.

**Placement (`LandmarkPlacement`).** Every landmark type stands at least twice inside its ring, spread round the ring
and nudged toward its preferred biomes. Past 5,000 blocks it appears again only on widening circles. Copies of one
type are never closer than 3,500 blocks, and the spacing grows 20% per circle, so the far world thins out instead of
repeating. Positions come from the world seed alone. `/exile_wilderness landmarks` lists them, and
`/exile_wilderness goto <set> [n]` flies there. Vanilla `/locate` can't see this placement.

**Built in code, ruined per copy.** Each type is a builder (`LandmarkKind`) laying its blocks from the copy's own
seed: which side fell in, which panels are missing, where the moss and vines grow, snow where it's cold. Two copies
share a plan but never the same ruin. Each copy picks the highest dry ground near its spot, so ruins stand on hills.

**Names and lore.** Each copy is named from its builders' culture: syllable sets for the Artificers (clipped,
brassy, Latinate), the Starwatch (long vowels, light) and the Settlers (plain compounds). Titles read like
"Aelaris Observatory" or "The Observatory at Serwen". Each copy also generates a founder and a last keeper, and its
book is assembled from them plus lines drawn from its kind's pool. The books point toward the Foundry from wherever
they stand. Walking in for the first time shows the name as a title and records the place on the player
(`exile_wilderness:landmarks` in persistent data: name, kind, position, day). That record is what the map and the
Ledger mark (#130).

**The roster** (Act from the progression ledger; ring from `rings/overworld.json`):

| Landmark | Ring (Act) | Prefers | Culture | Story and what you get |
|---|---|---|---|---|
| **Starfall Observatory** (built) | Settling (1 to 2) | Taiga hills | Starwatch | Watched the Wandering Light; the night log points to the Foundry. Instruments, maps, amethyst |
| Relay pylon line | Wake to Settling (0 to 2) | Ridges | Artificer | Toppled pylons pointing home (#43). Scrap brass |
| Survey post | Wake (0) | Plains, forest | Settler | First Ledger page that fills in the map (#43) |
| Old well | Wake to Settling | Dry land | Settler | A shaft that already reaches water (finite fluids) |
| Drowned bell tower | Settling (2) | Swamps | Settler | The Tolling Ring's lore; the bell still rings in storms |
| Toll bridge | Settling (2) | Rivers | Settler | A broken crossing and the toll keeper's ledger |
| Glasshouse | Frontier (3) | Jungle, lush | Artificer | A ruined conservatory of alchemy plants: rare ingredients and an alchemist's treatise |
| Smeltery outworks | Frontier (3 to 4) | Mountains, badlands | Artificer | Where the Foundry's ore came in. Ore hints, Create parts |
| Lighthouse | Frontier (4) | Coasts | Settler | Its lamp lens is a Resonance focus |
| Waystation | Frontier (4) | Desert | Settler | A caravan stop on the old road. Trade maps |
| Archive of the Artificers | Hardlands (5) | Mountains | Artificer | A library: treatises (+1 skill) and the Resonance lore |
| Frozen airship | Hardlands (6) | Snow | Artificer | Iced into a slope. Engine parts, an early flight lore line |
| Tuning tower | Hardlands (5 to 6) | Peaks | Artificer | A broken bell frame tuned to the Light (#43) |
| Orrery | Outlands (7) | Craters | Starwatch | A brass orrery the size of a house in a Starfall crater |
| Caldera forge | Outlands (8) | Volcanic | Artificer | A forge fed by the volcano. High-tier smithing |
| Skyland anchor | Outlands (9) | Skylands | Starwatch | The chains that held a floating island down, snapped |

Each new landmark is one `LandmarkKind` entry, a builder, a structure, a structure set and a loot table. Its lore
pool lives in `LandmarkLore`. Issue #129 tracks the roster.

## How we look at it

`mods/exile-lens` is a dev-only client mod (not in the pack). With the worldgen stack on its runtime classpath,
`./gradlew runClient -PlensTour=survey` makes a fresh world, waits for it to load, flies to a ring of survey points
and fixed views, takes a screenshot at each with the HUD hidden at noon in clear weather, writes them to
`run/screenshots/lens-<tour>-*.png`, and quits. Tours are JSON in `mods/exile-lens/tours/` and run in spectator mode; `@biome <id>` flies to the nearest biome of that id (the `redwoods` tour uses it). The art thread and Ian
judge the shots; tuning goes back into the data packs.

## Who owns what

| Piece | Owner |
|---|---|
| Terrain, vanilla-plus biomes, redwoods (Exile Wilderness), ores, finite fluids, structure spacing, ruins, village pieces and pools, Exile Lens | This thread (world generation) |
| Dissonance, Verdigris Wilds, Starfall craters, Sunken Foundry, the Descent, portal lockout | Exile Frontier |
| Village simulation, Town Ledger block, settlements, roads built by towns | Exile Commons |
| Climate, soil, wells, pollution, loot rules | Exile Core |
| Textures and the palette | The art thread (`art/` in project files) |
