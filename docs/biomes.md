# Biomes: variety in every ring (#334)

Draft for Ian, 2026-11-29. Ian wants "quite a bit of biome variety". It comes from two places:

1. **Every Terralith biome is now in a ring** (`rings/overworld.json`). 39 of Terralith's 95 were unlisted, so they
   could only appear from the Hardlands out. The land and mountain ones are now spread by climate and act, so the inner
   rings are as varied as the outer ones: Wake 13 biomes, Settling 20, Frontier 32, Hardlands 37, Outlands 16. Caves,
   oceans, beaches and rivers follow the terrain in every ring, as before.
2. **Thirteen biomes of our own**, below, two or three a ring. Each fills a gap in its ring and gives one thing to do
   that exists nowhere else, through a system we already have (one signature verb per material, the cohesion rule).
   Each needs at most one new block family, drawn in vanilla style.

Biomes O' Plenty and Oh The Biomes We've Gone were read as a catalogue of *kinds* of place (wetlands, moors, salt
country, karst, hot springs, petrified forests), not as content: no name, block, texture or layout comes from either
mod, and none repeats a Terralith biome. Exile Frontier's own (Verdigris Wilds now; the Dissonance and the Starfall
craters planned) and the redwood grove are not repeated here.

## Terralith biomes moved inward

| Ring | Added |
|---|---|
| Wake (0) | Shield clearing, rocky shrubland; sunflower plains moved in from the Settling |
| Settling (1 to 2) | Lavender valley, moonlight valley, cold shrubland, brushland, alpine highlands |
| Frontier (3 to 4) | Sakura valley, hot shrubland, arid highlands, rocky jungle, lush desert, red oasis, amethyst rainforest, jungle mountains, white cliffs, stony spires |
| Hardlands (5 to 6) | Snowy cherry grove, snowy badlands, warped mesa, basalt cliffs, Siberian grove, snowy maple forest |
| Outlands (7 to 9) | Alpha islands (both) |

The amethyst rainforest is also on the Frontier's `guaranteed` list: amethyst trees are Act 2, and until now the only
guaranteed home for them was the Outlands' amethyst canyon.

## Thirteen of our own

| Biome | Ring (act) | Climate | The one thing it gives | Plugs into | New blocks |
|---|---|---|---|---|---|
| **Sedgemere** | Wake (0) | Mild, wet river floodplain | Rush beds: rushlights, woven rush | Act 0 cordage and thatch, fishing (#351) | Rush |
| **Chalk Downs** | Wake (0) | Mild, dry rolling hills | Flint nodules in chalk: the Act 0 knapper's quarry | Knapping, Tinkers' flint parts, whitewash decor | Chalk family |
| **Hazel Coppice** | Wake (0) | Mild woodland | Coppice stools: withies for wattle, hurdles and baskets | Act 0 building, livestock pens, Construction | Coppice stool |
| **Blackmoss Fen** | Settling (1 to 2) | Cool, very wet bog | Peat: the slow fuel that cold-smokes food; sphagnum dressings | Smoking and salting (#169), First Aid | Peat, sphagnum |
| **Heathmoor** | Settling (1 to 2) | Cool, windy upland | Heather honey and granite tors | Bees and genetics, granite masonry | Heather |
| **Fogwood** | Settling (1 to 2) | Cool, misty coast forest | Wild fungi on fallen trunks | Foraging, alchemy reagents, slugs for terrariums (#314) | Shelf fungus |
| **Banded Scarps** | Frontier (3 to 4) | Warm, dry stepped cliffs | Rock strata in cross-section, fossil beds | Rockhounding (#315), jasper, shale, limestone | None |
| **Saltcrust Flats** | Frontier (3 to 4) | Hot, dry salt pans | Bulk rock salt and brine | One salt (#169), chemistry | Salt crust, rock salt |
| **Sinkwater Karst** | Frontier (3 to 4) | Warm, wet limestone jungle | Sinkholes into flooded caves: cave fish, drowned Artificer finds | Fishing (#351), archaeology, Drowned Quarter siting | None |
| **Stormglass Erg** | Frontier (3 to 4) | Hot, stormy dune sea | Lightning strikes far more often | Crafts & Additions lightning rods (Acts 3 to 4), fulgurite decor | Fulgurite |
| **Smokewater Hollows** | Hardlands (5 to 6) | Cold, with hot springs | Open water and natural heat in deep winter | Winter fishing, greenhouses with no fuel | None |
| **Tusk Steppe** | Hardlands (5 to 6) | Cold, dry grass steppe | Mammoths and bison to tame | Husbandry (#330), pack animals | None |
| **Stonewood Barrens** | Outlands (7 to 9) | Dry, high badland | Petrified trees: a stone wood, opal and agate | Rockhounding (#315), decor (a full stone family) | Petrified wood family |

### Wake (Act 0)

**Built** (2026-11-29, Exile Wilderness, not Frontier: they are plain nature biomes, beside the redwood grove).
`tools/gen_wake.py` writes their data; `WakeBlocks`, `RushBlock` and `CoppiceStoolBlock` are the code; textures are
`tools/textures/designs_wild.py`. TerraBlender gives them the swamp, sunflower plains and dark forest slots in
Wilderness's region, and the Wake ring lists and guarantees all three. Lens tour: `-PlensTour=wake`. As built: rush
drops 1 to 2 rush (two twist into cordage, four lay as Quark thatch); chalk, polished chalk and chalk bricks each
have stairs, a slab and a wall, cut at the masonry table; flinty chalk drops 1 to 2 flint; a coppice stool cuts 2 to 3
withies at full growth (four weave a basket; with sticks, wattle fences and gates). The rushlight waits on a tallow
source, and the chalk family's Chipped group on #297.

**Sedgemere.** Low, flat ground along the rivers: shallow pools, waist-high sedge and rush beds, clay banks, old oaks
leaning over the water. Palette: wet sage, straw gold, grey clay. Rush (new) is cut for cordage and thatch; dipped in
tallow it is a rushlight, a short-lived hand light. Frogs (moved in from the Settling's swamps), ducks and dragonflies
(Naturalist); bass and catfish for the Tide engine. Placed on low, humid river ground, so it hugs rivers.

**Chalk Downs.** Rolling, close-grazed grass over white chalk, cut by dry valleys; chalk shows where the turf breaks.
Palette: short green, chalk white, flint black. The chalk family (new: chalk, polished, bricks) holds flint nodules that
fall out when it is broken: the easy flint the Act 0 knapper needs. Chalk burns to lime for whitewash. Sheep, rabbits
and crows.

**Hazel Coppice.** Open woodland of cut-back hazel stools under a few tall oaks, with bluebell-blue flowers in spring
(Serene Seasons). Palette: fresh green, hazel brown, blue. A coppice stool (new) regrows straight withies every few
days when cut: wattle walls and hurdle fences for Act 0 pens, and baskets. Deer and hedgehogs (Naturalist), foxes.

### Settling (Acts 1 to 2)

**Blackmoss Fen.** A flat, open bog: black pools, sphagnum mats that slow walking, bog cotton, stunted birch and
spruce. Palette: rust brown, olive, black water, white tufts. Peat (new) is dug with a spade, dried on a rack and
burned slowly: the one fuel that cold-smokes meat and fish, with potash in its ash. Sphagnum (new) is the dressing
First Aid's bandage takes in Act 1. A brush on a peat face can turn up a Settler relic (bog finds, a Chronicle line).
Moose and crows (Alex's Mobs), frogs, dragonflies.

**Heathmoor.** Open upland of purple heather and bracken, wind-bent, with granite tors on the crests. Palette:
heather purple, bracken rust, granite grey. Heather (new) flowers in late summer and gives a honey of its own to bees
kept nearby, a variety the bee genetics track. The tors are the Settling's granite. Rabbits, crows, bald eagles
(Alex's Mobs).

**Fogwood.** Coastal forest of mossy spruce and fallen trunks in near-constant fog, ferns underneath. Palette: dark
green, moss, fog grey. Shelf fungus (new) grows on fallen logs: a forage food and alchemy reagent. Banana slugs
(Alex's Mobs) and snails (Naturalist) for terrariums. Fog is the biome's fog colour and distance, nothing else.

### Frontier (Acts 3 to 4)

**Banded Scarps.** Stepped cliffs and mesas where the stone lies in horizontal bands: grey shale, ochre jasper, pale
limestone, a dark coal seam. Badlands are terracotta; the Scarps are rock. Palette: slate, ochre, bone white. Fossil
beds on the band boundaries give rockhounding specimens. Roadrunners and rattlesnakes (Alex's Mobs), lizards and
vultures (Naturalist).

**Saltcrust Flats.** Dead-flat white pans cracked into hexagons, shallow brine pools tinted muted rose, saltbush on
the margins. Palette: bone white, dusty rose, sage. Salt crust (new) breaks into rock salt; a Create basin evaporates
brine. The Act 0 salt pan makes a little salt by hand; this is the bulk source for cellar salting and chemistry's
sodium and potassium. Jerboas (Alex's Mobs), desert scorpions (Naturalist).

**Sinkwater Karst.** Limestone jungle full of round sinkholes with clear water at the bottom, opening into flooded
caves. Palette: limestone cream, jungle green, turquoise. Cave fish live only here; drowned Artificer finds lie in the
flooded caves (the Drowned Quarter rebuild could sit here). Capuchin monkeys (Alex's Mobs), toucans.

**Stormglass Erg.** A sea of tall dunes under frequent storms; lightning strikes here far more often than anywhere
else, and fuses the sand it hits into fulgurite (new: a branching glass block, decor and a lens ingredient). It is the
place to put Crafts & Additions' lightning rods (Acts 3 to 4). Palette: pale sand, storm grey, glass green.
Roadrunners, emus (Alex's Mobs).

### Hardlands (Acts 5 to 6)

**Smokewater Hollows.** Snowy basins with steaming pools ringed in calcite and tuff terraces; the snow melts back and
the grass stays green. Palette: snow white, calcite cream, teal, green. The pools read warm to Exile Core's climate:
the one place in the Hardlands where crops grow in winter and fish can be caught through the season. Snow leopards
(Alex's Mobs) on the rims.

**Tusk Steppe.** Cold, dry, endless grass under a big sky, frost-killed in winter. Palette: pale gold, frost blue.
Mammoths (Naturalist) and bison (Alex's Mobs) in herds. A tamed mammoth carries chests like a llama, so it joins the
pack animals as the biggest one. Wolves follow the herds.

### Outlands (Acts 7 to 9)

**Stonewood Barrens.** High, dry badland where a forest turned to stone: standing and fallen trunks of petrified
wood, banded inside. Palette: rust, cream, opal glints. Petrified wood (new) is a stone family with a wood grain, so
it gets the full stone set; breaking a trunk's heart can give opal or agate specimens. Vultures, lizards.

## How they would be built

- **Where:** Exile Frontier owns biomes (TerraBlender regions, `data/exile_frontier/worldgen/biome/`), as with the
  Verdigris Wilds. Each joins its ring's list in `rings/overworld.json`, and its `guaranteed` list only if what it
  gives is needed for progression (Chalk Downs, Blackmoss Fen and Saltcrust Flats would be).
- **Rows owed for each:** a climate row (Exile Core), Systema habitat lines for its creatures, a fish table (#351),
  a ledger row per new block, and a Lens tour stop.
- **Art:** the new blocks above are textures for the art thread, in vanilla style; variants go in Chipped groups.
- **Order:** a ring at a time from the Wake outward, so the first hour gets its variety first.

## Not taken

Kinds of place in both catalogues that we already have, or that break the look: maple and autumn forests
(Terralith, Serene Seasons' autumn), lavender and flower fields (Terralith), cherry and blossom groves (vanilla,
Terralith), redwoods (ours), volcanoes and calderas (Terralith), floating and crystal biomes, and glowing or
candy-coloured forests (vanilla-plus rule). Cave biomes: Terralith already has eleven, and caves follow the terrain
in every ring, so a cave biome of ours couldn't be tied to an act.
