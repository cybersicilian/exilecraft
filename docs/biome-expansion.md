# Biome expansion: the most places, still vast

Ian, 2026-12-01: "We'll need to flesh out biomes and generation a bit. Only 24 biomes ain't a lot", then "I want to
maximize the amount of content we'll see in the game while still preserving expansiveness and immersiveness." Epic
#1648. His calls are in [design-calls-biomes.md](progression/design-calls-biomes.md); the biomes built so far are in
[biomes.md](biomes.md), the generator in [worldgen.md](worldgen.md) § "The world in rings".

## Measured, not counted

The game registers plenty of biomes. The trouble is what a player sees. The 2026-12-01 world-map export (seed
7345393490440590965, flat-map noise, before #1614) holds 162 biomes, but:

| Ring | Land biomes present | Effective | Commonest | Listed biomes that are ghosts |
|---|---|---|---|---|
| Wake | 20 | **5.8** | plains 42% (meadow 21%) | 11, our three Wake biomes among them |
| Settling | 52 | 29.4 | cold shrubland 9% | 7 |
| Frontier | 78 | 43.5 | plains 10% | 18, the redwood grove and the Scintillant Sands among them |
| Hardlands | 97 | 49.2 | dark forest 8% | 24 |
| Outlands | 120 | 55.7 | plains 6% | 9 |

*Effective* is exp(Shannon entropy) of the land shares: how many equally common biomes would give the same variety.
A *ghost* is a biome the ring data lists for that ring that holds under 0.25% of its land. Sea and coast are **68%**
of the ball. One run of a biome is about 320 blocks across, weighted by area. That is the expansiveness to keep.

Two causes:

1. **An allowed biome keeps its whole climate slot.** The ring layer only swaps biomes from later rings, so plains in
   the Wake hold every plains slot the climate map gives them.
2. **Our biomes are crowded out.** Sedgemere, Chalk Downs, Hazel Coppice and the redwood grove take vanilla slots in
   Exile Wilderness's TerraBlender region (weight 2). Under Terralith those slots almost never come up, so they never
   appear. The Hazel Coppice's anchors find no column they fit, because its niche was never sampled.

`tools/worldgen/biome_audit.py <export> [--check]` measures all of this. The targets are in
`tools/worldgen/biome_targets.json`:

- effective land biomes: Wake 18, Settling 30, Frontier 40, Hardlands 45, Outlands 45;
- commonest biome: at most 15% of the Wake's land and 10 to 12% of the others';
- no ghosts;
- patch width at least 300 blocks;
- sea and coast 55 to 62% of the ball.

## 1. Slot sharing by ecoregion (built, #1653)

Ian's call: share by ecoregion. Each column's climate slot is shared by the biomes its ring allows that fit the slot's
niche, `ClimateMatch.within`. These are biomes of the same kind (land or mountain) within `reach` (0.45, the swap fit
already in use), up to `most` (6), nearest first. **One of them is chosen per ecoregion**, a clump of whole ring
cells about `ecoregion_size` (640) blocks across on the ball (`RingCells.ecoregionOf`, a second `SphereCells`
lattice).

- Plains in the Wake take turns with sunflower plains, Chalk Downs, shield and valley clearings and the like. One
  ecoregion is chalk downland, the next golden grass. Patches stay as large as the climate map made them, or larger.
  A named region reads as one kind of country, and its kind and name follow (worldgen.md § Regions).
- Every slot picks on its own salt, so within one ecoregion plains may be Chalk Downs while forest is Hazel Coppice.
- **Own slots.** `#exile_wilderness:own_slot` keeps a biome to its own slot. It neither shares it nor takes another's.
  That covers sub-biomes that are small by nature (edges, glades, clearings, oases) and showpieces with one site per
  patch: the Scintillant Sands, whose ziggurat must not multiply, and the Verdigris Wilds.
- **Like.** `slot_sharing.like` gives a biome the climate map rarely or never places another biome's sampled ground,
  so it shares only slots whose ground suits it: Sedgemere like swamp, Chalk Downs like plains, Hazel Coppice like
  forest, the redwood grove like old growth spruce taiga. Every new biome below gets a `like` row.
- **Swaps go by ecoregion too.** Stand-ins for a later ring's biome are now picked per ecoregion instead of per cell,
  so swapped country is just as coherent.
- **Untouched:** beyond the last ring, anchors (they still guarantee gating biomes) and passing kinds (oceans, coasts,
  caves, `rings_pass`). Data: `rings/overworld.json` `slot_sharing`. Code: `RingBiomeSource.shares`,
  `RingCells.ecoPick`. Tests: `ClimateMatchTest`, `RingCellsTest.ecoregionsClumpWholeCells`.

Land generated before this keeps its biomes. New chunks next to old ones may change biome at the seam, as with any
world update that changes biomes (worldgen.md § "World updates").

**Measured** (`tools/worldgen/biome_audit.py --check`; effective count is the exponential of the land's biome entropy):

| Export | Seed | Sea and coast | Wake | Settling | Frontier | Hardlands | Outlands | Ghosts |
|---|---|---|---|---|---|---|---|---|
| Before: 1 Dec 2026, no slot sharing, flat-map noise (`biome_targets.json` baseline) | | 68% | 5.8 (42% plains) | 29.4 | 43.5 | 49.2 | 55.7 | 69 |
| Interim: 2 Dec 2026 globe export (`pack-run/globe-server`), slot sharing and the ball (#1614), before #1659's `like` rows | 1952937156 | 27% | 12.6 (lush valley 29%) | 23.4 | 35.5 | 57.1 | 51.6 | 71 (9, 12, 20, 23, 7) |
| Target (`biome_targets.json`) | | 33% to 42% | 18+, top 15% | 30+, top 12% | 40+, top 10% | 45+, top 10% | 45+, top 10% | none |

The interim run misses the Wake, Settling and Frontier counts, Wake and Settling top shares, the sea share and every
ring's ghosts. Ghosts are counted against today's ring lists, so biomes added since the export (#1659 and later) count
as ghosts there. Still to do in a game slot (#1653): a fresh export with this checkout, the audit, then `slot_sharing`
tuned (`ecoregion_size`, `reach`, `most`) and the after row filled in. The Wake's count needs the new Wake biomes
(#1661) before 18 is in reach.

## 2. Less sea, and the sea shared (#1657)

Ian's call: both. Lower the sea a little and fill the rest.

- **Less sea.** Bring sea and coast from 68% of the ball to 55 to 62% by raising the continents' offset. That happens
  in the sphere work's continent tuning (#1614, `CONTINENTS.sea` in `tools/globe/js/terrain.js` mirrors it). The
  Boundary Seas stay as they are, and so do voyages between continents.
- **The sea shares slots too.** Oceans, coasts and rivers still cross every ring, because nothing at sea is gated by
  act. They share slots with the sea and coast biomes below by the same rule, one per ecoregion, from a sea palette
  (`#exile_wilderness:sea_palette`) that ignores rings.

## 3. The catalogue

Ian's call: our own, a big catalogue. Every row follows the house rules (biomes.md, README § "Rules every family
follows"):

- **One verb** through a system we already have.
- **At most one new block family**, drawn in vanilla style with variants as Chipped groups. A Dynamic Trees species
  counts as the family.
- **Vanilla-plus:** no neon, no candy, nothing floating.

A new biome joins as data:

- the biome JSON;
- a row in `#exile_wilderness:palette_only` (built, #1654). Exile Wilderness's TerraBlender region adds each biome
  in that tag at a climate point nothing reaches (`world/PaletteOnly`): five units out on all six axes, plus an
  offset larger than any real slot's distance from any climate. So it is a possible biome (feature order and
  structure checks cover it) that the climate map never returns, and it appears only through slot sharing. The rings
  warn at start about a palette-only biome with no `like` row;
- its ring list entry and `like` row.

Each also owes:

- a climate row (Exile Core);
- Systema habitat lines for its creatures;
- a fish table (#351);
- a ledger row per new block;
- a Lens tour stop;
- a biome icon (#1261).

### 3a. The ten already drafted (#1659, built 2026-12-01)

Blackmoss Fen, Heathmoor and Fogwood (Settling); Banded Scarps, Saltcrust Flats, Sinkwater Karst and Stormglass Erg
(Frontier); Smokewater Hollows and Tusk Steppe (Hardlands); Stonewood Barrens (Outlands). Their designs are in
biomes.md, with how they were built ("The ten ring biomes: as built"); `tools/gen_ring_biomes.py` writes them. They
came first because other work already waited on them:

- nine of the eighteen rare dye plants (dyes.md, #1536) grow in them;
- gem homes (gemstones.md), such as the Saltcrust Flats' evaporites.

### 3b. New land biomes (#1661 for Wake and Settling, #1663 for the rest)

**Wake and Settling built (#1661, 2026-12-11, uncompiled):** the first eight rows, as biomes.md "The Wake and Settling's
eight: as built" describes, with Gorse Common on Terralith steppe ground (design call 20). Gorse, the resin tap and oak
galls are #3266-#3268.

**Frontier, Hardlands and Outlands built (#1663, 2026-12-11, uncompiled):** the other nine rows, as biomes.md "The far
rings' nine: as built" describes. Seven sit on other ground than the `Like` column, for reach (design call 21): the
Termite Savanna on Blooming Nature's baobab savanna, the Cactus Forest on savanna plateau, Polygon Tundra on Terralith
steppe, Lichen Woodland and the Outwash Plain on taiga (the Hardlands export has almost no snowy ground, so the three
are cold but not snowy, like the Tusk Steppe), Obsidian Flows on volcanic crater and Titan's Rest on arid highlands
(the Outlands has no desert or ashen savanna). Most "New blocks" are the pack's: Wilder Nature's termite mound, Dynamic
Trees Plus' saguaro, Immersive Weathering's permafrost, plus our own cork oak (#3269), reindeer lichen (#3270),
rock flour (#3271), tar pits (#3273), termite clay (#3274) and tepui endemics (#3275). Still to come: black opal and
the other pebbles (#3272).

| Biome | Ring | Like | The one thing it gives | Plugs into | New blocks |
|---|---|---|---|---|---|
| **Orchard Vale** | Wake | flower forest | Wild apple, pear and plum standing in old grass: scions before anyone plants an orchard | Grafting (#696), foraging | None (Fruits Delight trees) |
| **Hedgerow Country** | Wake | plains | Small fields walled by old hawthorn and blackthorn: sloes and haws, and hedges laid into stock fences | Act 0 pens, foraging, brewing | None (Quark hedges) |
| **Hay Meads** | Wake | plains | Tall meadow grass, cut with a scythe into hay | Husbandry fodder (#330), thatch | None |
| **Gall-Oak Pasture** | Wake | forest | Wide old oaks over grazed grass; oak galls make iron-gall ink | Black dye's plant source (dyes.md), written maps | None (an item) |
| **Pinewood Barrens** | Settling | taiga | Fire-scarred pines on sand, tapped for resin and boiled to pitch | Waterproofing boats and barrels, chemistry (rosin) | Resin tap |
| **Wild Rice Mere** | Settling | swamp | Shallow lakes with stands of wild rice, gathered from a boat | Rice before paddies (Farmer's Delight), fishing | None |
| **Loess Bluffs** | Settling | Terralith highlands | Wind-laid silt in steep, easily dug bluffs: the richest soil | Exile Core soil and farming (#21) | None (Immersive Weathering's silt) |
| **Gorse Common** | Settling | Terralith steppe | Gorse burns fast and hot: faggots that fire an oven or kiln quickly | Kitchen ovens, kilns, yellow dye | Gorse |
| **Tepui** | Frontier | Terralith jungle mountains | Sheer table mountains whose tops hold plants and critters found nowhere else | Collecting (#314), alchemy reagents | None |
| **Termite Savanna** | Frontier | savanna | Cathedral mounds of baked clay; the clay is the best refractory | Kiln and smeltery linings, pottery | Termite mound |
| **Cactus Forest** | Frontier | desert | Saguaro and prickly pear: cochineal and cactus water | Dyes (cochineal, #1584), desert travel | Saguaro |
| **Cork Dehesa** | Frontier | savanna | Open cork-oak wood pasture, its bark stripped every few years | Stoppers for brews (alchemy), net floats (fishing) | Cork oak (DT species) |
| **Polygon Tundra** | Hardlands | snowy plains | Patterned frozen ground; permafrost holds frozen finds: ivory, old bones | Archaeology, the museum | Permafrost |
| **Lichen Woodland** | Hardlands | snowy taiga | Open spruce over reindeer lichen | Orchil, the lichen purple (dyes.md), winter fodder | Reindeer lichen |
| **Outwash Plain** | Hardlands | Terralith wintry lowlands | Braided glacial streams over gravel; their silt is rock flour | Polishing powder for gem cutting | None (an item) |
| **Obsidian Flows** | Outlands | Terralith ashen savanna | Fresh black lava plains with skylights into lava tubes | Caves, obsidian | None |
| **Titan's Rest** | Outlands | desert | A white pan strewn with the bones of giants | Archaeology, the museum, lore | None (vanilla bone) |

### 3c. Sea and coast (#1667)

**Built (#1667, 2026-12-11, uncompiled):** all nine as data, written by `mods/exile-wilderness/tools/gen_sea_biomes.py`.
Each is palette-only and tagged ocean or beach, so the sea's slot sharing (#1782) deals it in on its `like` water, one an
ecoregion: Kelp Forest on cold ocean, Shoals on ocean, Ice Shelf on frozen ocean, Trench on deep ocean, Vent Field on
deep lukewarm ocean, Sargasso on lukewarm ocean, Salt Marsh and Tidal Flats on beach, Black Sand Coast on snowy beach.
Features and spawns start from that water's own; sea floors are disks of their own ground, the Vent Field has tuff and
basalt smokers crowned with magma and the fumarole in its floor, the Ice Shelf freezes solid with fishing holes cut
after the freeze. Tide's saltwater fish bite in all nine by Tide's tags. Stand-ins until their issues land: each
biome's own catch and owed rows #3347, manganese nodules, sargassum and a deeper Trench
#3349, glasswort and soda ash #3350, black sand and iron sand #3351. The Kelp Forest grows its own giant kelp, dried for the Chemist's iodine (#3348). Lens tour `sea-biomes`.

| Biome | Where | The one thing it gives | Plugs into | New blocks |
|---|---|---|---|---|
| **Kelp Forest** | Cold and temperate shallows | Giant kelp columns rising toward the surface; dried to kelp for iodine (`#3348`) | Chemistry (`exile_core:lab/iodine`), fishing | Giant kelp (`exile_wilderness:giant_kelp`) |
| **Shoals** | Temperate open sea | Sand banks a boat can run aground on; spawning grounds | The richest fish table at sea (#351) | None |
| **Ice Shelf** | Frozen sea | Sea ice to walk on, with holes through it | Ice fishing in deep winter | None |
| **Trench** | Deep sea | Deeper than deep ocean, floored with manganese nodules (`#3349`, deep terrain separate) | Chemistry (`exile_core:recipe/mixing/purple_stained_glass` via `chemlib:manganese_oxide_dust`), abyssal fish | Manganese nodule (`exile_wilderness:manganese_nodule`, `#3349`, uncompiled) |
| **Vent Field** | Deep warm sea | Black smokers on the sea floor | Sulphides (sulphur, copper, zinc), vent critters | None (the fumarole vent, under water) |
| **Sargasso** | Warm, still sea | Floating weed mats (`#3349`) over deep water, eel nurseries | Fishing (eels), compost (`0.65`) | Sargassum (`exile_wilderness:sargassum`, `#3349`, uncompiled) |
| **Salt Marsh** | Temperate low coast | Creeks and glasswort; leached/burned glasswort gives soda ash | Glass flux (chemistry), salt (#169) | Glasswort (#3350, uncompiled) |
| **Tidal Flats** | Temperate coast | Mud bared at low water, clams beneath | Clam digging (food), bait | None |
| **Black Sand Coast** | Volcanic and cold coasts | Black sand panned/washed for iron sand | A second road to iron (rule 13), bloomery | Black sand (#3351, uncompiled) |

### 3d. Altitude bands (#1668)

Biomes are 3D in 1.21, so the ring layer can read height. Above a treeline that falls as the climate cools,
mountain and highland columns take a band biome. A climb passes through three places, and the peak keeps its name
(worldgen.md § Peaks).

| Band | Where | The one thing it gives | Plugs into |
|---|---|---|---|
| **Krummholz** | The treeline: about y 170 in mild country, 130 in cold | Wind-dwarfed trees with juniper berries | Brewing and alchemy |
| **Alpine Tundra** | Above the trees | Cushion plants and alpine herbs (edelweiss, gentian) | Alchemy reagents |
| **Summit Scree** | The tops, 40 blocks over the trees | Loose scree to run down and snowfields that melt to water | A fast way down, water on the heights |

**Built (#1668, uncompiled).** The ring data's `altitude_bands` (rings/overworld.json) and `world/rings/AltitudeBands`:
after the rings have picked a land or mountain column's biome, a quart at or over the treeline takes the highest band
it reaches. The treeline is y 130 at a base temperature of 0.0 or less and y 170 at 0.8 or more, straight between; the
Krummholz starts at it, the Alpine Tundra 12 blocks over, the Summit Scree 40 over. Oceans, rivers, beaches and caves
pass. The three biomes are written by `mods/exile-wilderness/tools/gen_ring_biomes.py`, palette-only (so possible) and
`own_slot` (so slot sharing never deals them out), mountain-tagged (frost wild gardens grow in each):

- **Krummholz**: grove's features less its trees; a sparse Dynamic Trees spruce (exile-core `default.json`), a thicker
  frost wild garden of its own (`krummholz_juniper`, where juniper berries are foraged), grass, podzol and coarse dirt.
- **Alpine Tundra**: snowy slopes' features; Alpine Whispers' snow gentian and Christmas rose (the alpine herbs) and
  hoarfrost-grass cushions in short turf over grass, coarse dirt and bare stone; goats and rabbits; no trees.
- **Summit Scree**: jagged peaks' features; loose ground of gravel, andesite, tuff and snow-block snowfields, one to
  three deep; goats; no trees.

The verbs (2026-12-10, uncompiled; rules in exile-rules `world/Heights` with `HeightsTest`, game side in
exile-wilderness `world/heights/HeightsEvents`):

- **Scree run.** Sprinting downhill over loose scree (`#exile_wilderness:scree`: gravel, andesite, tuff) in Summit
  Scree adds 30% speed for each block the ground falls under the next step, up to 60% (two blocks; a cliff is a fall),
  and kicks up grit. Sneaking digs the heels in and stops it. A transient speed modifier, gone the tick the run ends.
- **Snowmelt.** In any of the three bands, an empty bucket on a snow block takes the block as a bucket of water, and a
  glass bottle draws a water bottle from it, by day, under open sky, outside winter (the local season). Otherwise it
  is frozen hard and says so.
- **Alpine herbs.** Snow gentian ends on Hearthblood (cold resistance), hoarfrost grass on Surefoot (full speed through
  snow), the Christmas rose (hellebore, an old purge) on Purging (exile-wilderness `alchemy_ingredients/alpine.json`,
  checked with `tools/pack-audit/alchemy_walks.py`).

### 3e. Cave biomes by depth (#1669)

**Built (#1669, 2026-12-11, uncompiled):** the four Exile caves, written by `mods/exile-wilderness/tools/gen_cave_biomes.py`
and placed by TerraBlenderCompat's overlay: Rime Caves under cold ground (depth 0.2 to 0.55, packed ice and snow floors,
icicles from ice ceilings), Selenite Caves deep under hot, dry ground (depth 0.6 and down, calcite ground and standing
selenite crystals), Guano Caves under hot, wet ground (many bats; Alex's Caves' guano block and layer on
the floors), Brine Caves under the coast (water pools in calcite basins; Meadow's alpine salt ore in the walls).
Feature lists are dripstone caves' without the dripstone. Verbs: guano leaches to saltpetre in the Chemist's tub
(two guano and a potash make two) and feeds soil like a fertiliser (#3384); a salt pan by a brine pool leaves salt, as
seawater does (#3385). The Selenite Caves grow the selenite crystal (`exile_wilderness:selenite_crystal`), mined for gypsum that burns to plaster in the pit kiln, and hold the selenite gem's pockets (#3383; the crystal and gypsum wear placeholder art until drawn). Check with `tools/worldgen/cave_volume.py` on a full export.

**Terralith's eleven (#3386, uncompiled):** `TerraBlenderCompat.terralith` fills the inland cells the four and the hollows
leave. Shallow: granite, diorite and andesite caves under mild, dry ground by erosion (mountains, hills, flats: a
stand-in for the country rock), fungal caves under mild, wet ground, tuff caves under hot, dry ground. Deep: frostfire
under the cold, thermal and the underground jungle under hot ground beside the Selenite Caves, deep caves under mild,
dry ground, infested caves under cool, wet ground beside the hollows. Mantle caves at the bottom under hot ground, clear
of the deep dark. Lush caves keep the wettest temperate deep cell. Skipped when Terralith is absent.

Like the Foxfire Hollows, each lies under the surface climate that suits it, by depth. Caves still cross rings,
because depth is their gate. Terralith's eleven cave biomes get the same placement instead of almost never
appearing: thermal caves under volcanic land, fungal under wet woods, the underground jungle under jungle, andesite,
diorite and granite under their stone's country.

| Biome | Under, how deep | The one thing it gives | Plugs into | New blocks |
|---|---|---|---|---|
| **Rime Caves** | Snow and ice country, y 0 to 40 | Frozen falls and hoarfrost | Cold brews (alchemy) | None |
| **Selenite Caves** | Hot, dry country, below y -20 | Giant gypsum crystals; gypsum burns to plaster | Plaster, the selenite gem home | Selenite crystal |
| **Guano Caves** | Warm, wet country, y 0 to 40 | Bat roosts over guano; guano gives saltpetre | Gunpowder (guns-and-brewing.md), fertiliser | Guano |
| **Brine Caves** | Salt flats and coasts, y 0 to 30 | Brine pools and halite | Salt (#169), chemistry (sodium, chlorine) | None |

### 3f. Sub-biomes (#1670)

Real biomes 64 to 128 blocks across inside a parent. Placed as Blooming Nature's are, through Biolith if its data can
take ours, else by a fine blob field in the ring layer. Each is in `own_slot`.

**Built (#1670, 2026-12-11, uncompiled):** no mod ships Biolith placement data the pack could take, so the ring layer
lays them: `world/rings/SubBiomes` reads `sub_biomes` in rings/overworld.json and, after the rings name a column, gives
it the sub-biome when it lies in one of that sub-biome's blobs and its biome is a parent (blobs `size` across, one in a
square of twice that at `chance`, the edge wobbling, so a blob follows its forest's edge). Rows are
`mods/exile-wilderness/tools/ring_sub.py`, written by gen_ring_biomes.py; each is palette-only and own_slot, so neither
slot sharing nor a stand-in ever deals one. Stand-ins until the pack has them: brown mushrooms for morels and fireweed,
blueberry and sweet berry bushes for bilberry and lingonberry, moss over mud for sphagnum.

| Sub-biome | Inside | The one thing it gives | Plugs into |
|---|---|---|---|
| **Burnt Wood** | Forests and taiga | A fire scar: charred stumps, fireweed, morels | Foraging (morels), charcoal without a kiln |
| **Windthrow** | Forests | Trees blown down | Lumber without felling, beetles for terrariums (#314) |
| **Bluebell Wood** | Hazel Coppice, forests | A spring carpet of bluebells | Bees (spring nectar), blue dye |
| **Sphagnum Hollow** | Taiga | A wet hollow of sphagnum | First Aid dressings nearer to hand than the Fen |
| **Wildflower Sward** | Plains, meadows | Dense flowers | Bees, dyes |
| **Berry Heath** | Cold taiga | Bilberry and lingonberry | Foraging food |

### 3g. Microbiomes, second wave (#1671)

**Nine built (#1671, 2026-12-11, uncompiled):** pingo, hoodoos, mud pots, tufa towers, whale fall and the driftwood
strand on the shapes that existed; the natural arch and the fairy ring on two new shapes (`arch` in `RockShapes`,
`ring` in `LandformFeature`); the sea stack, a cone allowed into ten blocks of water (`WET` in `gen_microbiomes.py`).
Then four on cliff faces (2026-12-11, uncompiled): the sea cave and painted shelter on the `alcove` shape, the frozen
waterfall and bird cliff on the `curtain` shape (`CliffShapes`: the steepest face near the chunk's centre, nothing
without one). Thirteen of the wave's eighteen (biomes.md § Microbiomes); the lava tube skylight was the first wave's.
Then the last four (2026-12-12, uncompiled): the beaver dam and the cut bank on the drainage plan's own streams, built
by the drainage pass after its carve (`StreamWorks`: a dam on one in five straight runs of a stream, ponding it upstream;
a cut bank on one in three hard bends, its outer bank stood sheer in bands with a point bar opposite); the bee tree on a
new `snag` shape (`TreeShapes`: a dead trunk with a bee nest full of bees); the quicksand flat on the vents shape with
Blooming Nature's quicksand (guarded on the mod). That closes the wave; the quicksand's buried caches are the loot
thread's, and the two stream works have no Lens stop yet (#3428).

The landform feature has 12 microbiomes. This wave brings it to 30. Each is a row on the existing feature, named and
toured like the first wave (biomes.md § Microbiomes). Two new shapes are needed: an arch and a column.

| Microbiome | Where | Shape | The one thing it gives | Plugs into |
|---|---|---|---|---|
| **Pingo** | Tundra, Hardlands | cone | An ice core to dig in summer | Ice, cold storage |
| **Hoodoos** | Badlands, deserts | boulders | Stone spires; specimens in their caps | Rockhounding (#315) |
| **Sea stack** | Coasts | cone in the sea | Seabird eggs | Food |
| **Sea cave** | Cliff coasts | shaft | Goods from wrecks, washed in | Archaeology, loot |
| **Beaver dam** | Cool forest streams | log | A pond held back, with trout in it | Fishing |
| **Mud pots** | Volcanic and warm, wet land | vents | Fine clay slip | Pottery |
| **Natural arch** | Badlands, deserts, coasts | arch (new) | A landmark and lookout | Named geography (#1038) |
| **Whale fall** | Beaches | log (bone) | Whale bone and ambergris | Alchemy, bone |
| **Driftwood strand** | Beaches | log | Driftwood for Act 0 building | Building |
| **Painted shelter** | Cliffs, every ring | shaft | Old paintings: a Chronicle line | Lore |
| **Bird cliff** | Sea cliffs | boulders | Guano and eggs | Saltpetre, food |
| **Tufa towers** | Salt lakes, Frontier | boulders | Tufa, a light porous stone | Masonry |
| **Fairy ring** | Meadows, old forests | bowl | Mushrooms in a ring | Foraging, alchemy |
| **Bee tree** | Old forests | log (standing) | A wild hive | Bee genetics (wild strains) |
| **Lava tube skylight** | Volcanic, Outlands | shaft | A way down into a lava tube | Caves |
| **Frozen waterfall** | Cold cliffs, Hardlands | column (new) | Clear ice | Ice, building |
| **Cut bank** | River bends, from the Wake | bowl | Clay and fossils in the bank | Pottery, rockhounding |
| **Quicksand flat** | Deserts, Frontier | bowl | A hazard with buried caches | Danger, loot |

## Order of work

1. **Slot sharing** (built). Next: one boot, a world-map export, the audit, then tuning `ecoregion_size`, `reach` and
   `most` until the targets are met (#1653).
2. **Mechanisms:** palette-only registration (built, #1654), then less sea with the sea shared (#1657).
3. **The ten drafted biomes** (#1659), which unblock the dye plants and gem homes.
4. **New land, sea and coast biomes** (#1661, #1663, #1667).
5. **Depth and detail:** altitude bands (#1668), cave biomes (#1669), sub-biomes (#1670), microbiomes (#1671).

After each wave, rerun `biome_audit.py --check` on a fresh export. A new biome that comes out a ghost needs a better
`like`, a ring that fits it, or a cut.

## Latitude tints the climate (Ian, 2026-12-13, #3372)

The climate map's temperature leans toward the latitude's by a third of a band at the most (`latitude_climate` in
`rings/overworld.json`, weight 0.15; docs/globe.md § Climate by latitude). It moves no palette: every ring keeps the
biomes listed here, and slot sharing and the niches are learnt from the tinted climate, so they agree with what is
laid. The measured shares in the table above were taken before the tint and need a fresh export to be re-read.
