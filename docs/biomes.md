# Biomes: variety in every ring (#334)

**Expansion (2026-12-01, #1648):** [biome-expansion.md](biome-expansion.md) measures what a player actually sees and
plans the rest: slot sharing by ecoregion (built), less sea, the ten biomes below still to build, about 40 more of our
own, altitude bands, cave biomes, sub-biomes and a second wave of microbiomes.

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
mod, and none repeats a Terralith biome. Exile Frontier's own (Verdigris Wilds and the Scintillant Sands now; the Dissonance and
the Starfall craters planned) and the redwood grove are not repeated here.

## Terralith biomes moved inward

| Ring | Added |
|---|---|
| Wake (0) | Shield clearing, rocky shrubland; sunflower plains moved in from the Settling |
| Settling (1 to 2) | Lavender valley, moonlight valley, cold shrubland, brushland, alpine highlands; Autumnity's maple forest and pumpkin fields (2026-11-29) |
| Frontier (3 to 4) | Sakura valley, hot shrubland, arid highlands, rocky jungle, lush desert, red oasis, amethyst rainforest, jungle mountains, white cliffs, stony spires |
| Hardlands (5 to 6) | Snowy cherry grove, snowy badlands, warped mesa, basalt cliffs, Siberian grove, snowy maple forest |
| Outlands (7 to 9) | Alpha islands (both) |

**Spawn's ten biomes** (Spawn 4.0.8, added 2026-11-29; they reach the climate map through Blueprint's biome slices and
Lithostitched injectors). The deep warm ocean and the seagrass meadow are oceans and the rocky shore is a beach, so they
pass through every ring like any coast. The six islands (cold, dodo, sandy, tide pool, tropical, volcanic) are land
biomes inside the sea: they are listed in the Wake by Spawn's own tag `#spawn:is_island`, so an island keeps its biome in
any ring instead of being held back to the Frontier or swapped. Ant Gardens, an inland biome of anthills, is a Settling
biome (Acts 1 to 2).

The amethyst rainforest is also on the Frontier's `guaranteed` list: amethyst trees are Act 2, and until now the only
guaranteed home for them was the Outlands' amethyst canyon.

## Thirteen of our own

| Biome | Ring (act) | Climate | The one thing it gives | Plugs into | New blocks |
|---|---|---|---|---|---|
| **Sedgemere** | Wake (0) | Mild, wet river floodplain | Rush beds: rushlights, woven rush | Act 0 cordage and thatch, fishing (#351) | Rush |
| **Chalk Downs** | Wake (0) | Mild, dry rolling hills | Flint nodules in chalk: the Act 0 knapper's quarry | Knapping, Tinkers' flint parts, whitewash decor | Chalk family |
| **Hazel Coppice** | Wake (0) | Mild woodland | Coppice stools: withies for wattle, hurdles and baskets | Act 0 building, livestock pens, Construction | Coppice stool |
| **Grove of Einhar** | Round the Foundry only (0) | Mild woodland | The first gathering where every character wakes: stools thick under oak standards, apple oaks, sheep and pigs | Act 0's first hour; laid by its privileged place, not the climate map ([grove-of-einhar.md](grove-of-einhar.md)) | None |
| **Blackmoss Fen** | Settling (1 to 2) | Cool, very wet bog | Peat: the slow fuel that cold-smokes food; sphagnum dressings | Smoking and salting (#169), First Aid | Peat, sphagnum |
| **Heathmoor** | Settling (1 to 2) | Cool, windy upland | Heather honey and granite tors | Bees and genetics, granite masonry | Heather |
| **Fogwood** | Settling (1 to 2) | Cool, misty coast forest | Wild fungi on fallen trunks | Foraging, alchemy reagents, slugs for terrariums (#314) | Shelf fungus |
| **Banded Scarps** | Frontier (3 to 4) | Warm, dry stepped cliffs | Rock strata in cross-section, fossil beds | Rockhounding (#315), jasper, shale, limestone | None |
| **Saltcrust Flats** | Frontier (3 to 4) | Dry, cool high salt pans | Bulk rock salt and brine | One salt (#169), chemistry | Salt crust, rock salt |
| **Sinkwater Karst** | Frontier (3 to 4) | Warm, wet limestone jungle | Sinkholes into flooded caves: cave fish, drowned Artificer finds | Fishing (#351), archaeology, Drowned Quarter siting | None |
| **Stormglass Erg** | Frontier (3 to 4) | Hot, stormy dune sea | Lightning strikes far more often | Crafts & Additions lightning rods (Acts 3 to 4), fulgurite decor | Fulgurite |
| **Smokewater Hollows** | Hardlands (5 to 6) | Cold, with hot springs | Open water and natural heat in deep winter | Winter fishing, greenhouses with no fuel | None |
| **Tusk Steppe** | Hardlands (5 to 6) | Cold, dry grass steppe | Mammoths and bison to tame | Husbandry (#330), pack animals | None |
| **Stonewood Barrens** | Outlands (7 to 9) | Dry, high badland | Petrified trees: a stone wood, opal and agate | Rockhounding (#315), decor (a full stone family) | Petrified wood family |

### Wake (Act 0)

**Built** (2026-11-29, Exile Wilderness, not Frontier: they are plain nature biomes, beside the redwood grove).
`tools/gen_wake.py` writes their data; `WakeBlocks`, `RushBlock` and `CoppiceStoolBlock` are the code; textures are
`tools/textures/designs_wild.py`. TerraBlender gives them the swamp, sunflower plains and dark forest slots in
Wilderness's region; the Wake ring lists all three and guarantees the Hazel Coppice (#638). Lens tour: `-PlensTour=wake`. As built: rush
drops 1 to 2 rush (two twist into cordage, four lay as Quark thatch); chalk, polished chalk and chalk bricks each
have stairs, a slab and a wall, cut at the masonry table; flinty chalk drops 1 to 2 flint; a coppice stool cuts 2 to 3
withies at full growth (four weave a basket; with sticks, wattle fences and gates). Two rush and a fat (`naturalist:fat`,
from pigs, boars and polar bears: the pack's one tallow) make four rushlights (#471): a dim light (10) that burns out a
quarter of a day after it is set, with a hiss and a curl of smoke, and drops nothing. The chalk family's Chipped group
waits on #297.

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

### The ten ring biomes: as built (2026-12-01, #1659)

**Built** in Exile Wilderness, like the Wake's, as palette-only biomes (#1654): each has no climate slot of its own and
appears only where the rings' slot sharing puts it, on the ground of its `like` biome (Blackmoss Fen on swamp ground,
Heathmoor on windswept hills, Fogwood on taiga, Banded Scarps and the Stormglass Erg on savanna plateau, Saltcrust
Flats and Tusk Steppe on Terralith's steppe, Sinkwater Karst on jungle, Smokewater Hollows on taiga, Stonewood Barrens
on wooded badlands; why those and not desert or snowy taiga: design call 17). `tools/gen_ring_biomes.py` writes them from one table, each starting from one vanilla biome's feature
lists. Their ground is an `exile_wilderness:ground_cover` feature, not a surface rule: layers, horizontal strata (the
Scarps' shale, Create limestone and Quark jasper; the Barrens' terracotta) and dunes (the Erg's, ten blocks high).
Their landforms reuse the microbiomes' feature: fen pools, granite tors with specimens, fogwood deadfall with banana slugs
and snails, rose brine pools, limestone sinkholes (cave fish bite in them, `tools/fishing/gen_local_waters.py`), and warm
calcite springs that stay open all winter. Trees are Dynamic Trees'. Lens tour: `-PlensTour=ring-biomes`.

As built, the blocks the designs below name are settled this way (docs/progression/design-calls-biomes.md, calls 10-15):

- **Heather** is the Prismheath dye plant (a heather tuft), already built; Heathmoor gets purple allium and lilac.
- **Sphagnum** is cut: the First Aid bandage it dressed is gone, and moss blocks make the fen's mats.
- **Rock salt** is Expanded Delight's salt ore under the flats, and the crust's calcite grinds to Exile Core's rock
  salt; **fulgurite** is Immersive Weathering's, made where lightning strikes sand.
- **Shelf fungus** is the sulphur shelf (Laetiporus, #1709): an orange bracket on the deadfall's logs, food and an
  Alchemy reagent, that creeps along dead wood, so a shelf set on a log colonises the logs beside it
  (`SulphurShelfBlock`; art `tools/textures/designs_fogwood.py`).
- **Peat** is built (#1708): Exile Wilderness's `peat`, 2-4 blocks deep under the fen's moss, dug with a shovel, a
  slow fuel (2400 ticks, coal 1600). In a smoking station's wood slot it cold-smokes: slowest of every smoking
  material, and the food comes out the most nourishing (a `smoker:smoker_modifier` recipe, #1806). A peat face dug by
  hand with a shovel gives a rough jet now and then (Exile Core rockhounding, 1%), jet's rough stone. The drying rack
  and the brushed relics are cut as too much (#1806). **Salt crust** is built too (#1710).
- **Petrified wood** is built (#1711): Exile Wilderness's full stone family with a wood grain (the log is the raw
  member, a pillar; cobbled, polished, bricks, cracked and mossy bricks, tiles, shakes for shingles, pillar, a chiseled
  fern, Create-style cut, and stairs, slab and wall of four), from the log by 2x2, the stonecutter and the Chipped group
  (art `tools/textures/designs_petrified.py`, data `blockdata.py`). The Barrens' last feature step stands trunks one to
  six blocks tall with a **heart** a block or two up, and lays fallen ones (a landform `log`). A heart broken with a pick
  gives agate's geode nodule half the time (Exile Core rockhounding); Silk Touch gives the plain log, so each rolls
  once. Opal waits on a rough opal item (#2063). The Erg's extra lightning comes next (#1712).
- **The Fogwood's fog** is its grey fog colour and, in biomes tagged `#exile_wilderness:dense_fog`, a nearer fog: it
  starts at a third of the view distance and is solid by three quarters, eased in and out (Exile Wilderness
  `client/sky/DenseFog`, #1713). Client only.

### The Wake and Settling's eight: as built (2026-12-11, #1661)

**Built** in Exile Wilderness like the ten above: palette-only, each on its `like` ground, written by
`mods/exile-wilderness/tools/ring_home.py` (rows of `gen_ring_biomes.py`'s table; the feature shorthands are
`ringtable.py`'s). Not compiled, not booted. `tools/worldgen/slot_sharing.py` estimates each against the 2 Dec 2026
globe export: all are clear of the 0.25% ghost line.

| Biome | Ring | Like | As built | Est. share of ring |
|---|---|---|---|---|
| **Orchard Vale** | Wake | flower forest | Dynamic Trees apple oak, pear and plum (and an oak) far apart in old grass; deer, foxes, rabbits | 6.7% |
| **Hedgerow Country** | Wake | plains | Hedged fields: the landform `hedge` shape draws a field's four sides in Quark oak hedge (dark oak hedge for the blackthorn) along the ground, a gateway in each, flowers at the foot; hawthorns (Fruits Delight's hawberry) and oak standards | 4.3% |
| **Hay Meads** | Wake | plains | Thick tall grass with oxeye daisy, cornflower, dandelion and poppy; no trees; cut into straw (Farmer's Delight's knife, Tinkers' scythe) and hay; cows and horses | 4.3% |
| **Gall-Oak Pasture** | Wake | forest | Wide Dynamic Trees oaks far apart over short grazed grass; cows and sheep. Galls: #3268 | 8.1% |
| **Pinewood Barrens** | Settling | taiga | Meadow's pines and some spruce, sparse, on sand and coarse dirt; bleached fallen trunks, sweet berries. Resin: #3267 | 2.0% |
| **Wild Rice Mere** | Settling | swamp | Wide shallow meres on mud (landform bowls), Farmer's Delight wild rice standing in them, rushes; ducks and frogs | 1.4% |
| **Loess Bluffs** | Settling | Terralith highlands | Turf over five to nine blocks of Immersive Weathering's silt, which is the loess (its silty farmland is the rich soil) | 3.1% |
| **Gorse Common** | Settling | Terralith steppe | Scrub, bracken and dandelion drifts over thin turf; azalea bushes stand in for the gorse (#3266) | 5.2% |

The calls behind them are design-calls-biomes.md call 20.

### The far rings' nine: as built (2026-12-11, #1663)

**Built** in Exile Wilderness like the eight above: palette-only, each on its `like` ground, written by
`mods/exile-wilderness/tools/ring_far.py` (rows of `gen_ring_biomes.py`'s table). Not compiled, not booted.
`tools/worldgen/slot_sharing.py` estimates each against the 2 Dec 2026 globe export: all are clear of the 0.25% ghost
line. Seven grounds differ from the design table, for reach (call 21).

| Biome | Ring | Like | As built | Est. share of ring |
|---|---|---|---|---|
| **Tepui** | Frontier | Terralith jungle mountains | Stands of sheer sandstone columns 14 to 28 high with mossy tops (landform `column`, the site "tepui") of fern and lily of the valley; pitcher plants; sandstone strata; tree frogs, parrots, toucans. Endemics: #3275 | 0.80% |
| **Termite Savanna** | Frontier | Blooming Nature baobab savanna | Cathedral mounds of terracotta and packed mud, a Wilder Nature termite mound in some crowns (its termites work it), over dry grass; a lone acacia; gazelles, zebras, giraffes. Refractory clay: #3274 | 0.42% |
| **Cactus Forest** | Frontier | savanna plateau | Dynamic Trees Plus saguaro standing thick, a pillar cactus among them; Blooming Nature prickly pear between (cochineal, #1533); gravelly sand | 0.34% |
| **Cork Dehesa** | Frontier | Terralith hot shrubland | Wide Dynamic Trees oaks far apart over grazed grass and poppies; pigs, sheep, boar. Cork oak: #3269 | 1.83% |
| **Polygon Tundra** | Hardlands | Terralith steppe | Gravel-edged turf polygons (fine noise) over Immersive Weathering permafrost; Fossils Legacy's permafrost ore (frozen remains, a whole fossil to a shovel) as in the Tusk Steppe; reindeer, a polar bear | 0.72% |
| **Lichen Woodland** | Hardlands | taiga | Open Dynamic Trees spruce far apart over moss and podzol (the lichen ground's stand-in); reindeer herds, wolves. Reindeer lichen: #3270 | 0.68% |
| **Outwash Plain** | Hardlands | taiga | Braided streams (shallow landform bowls) over gravel and sand bars; gravel dug with a shovel gives worn pebbles of Imperial Topaz, alexandrite and kunzite (specimens/outwash.json). Rock flour: #3271; alexandrite and kunzite pebbles: #3272 | 1.43% |
| **Obsidian Flows** | Outlands | Terralith volcanic crater | Basalt, blackstone and obsidian flows; lava skylights (landform `shaft` with lava, the site "lava_skylight") and magma vents; the Collapsed Kingdom's biome list includes it. Tar pits: #3273 | 2.73% |
| **Titan's Rest** | Outlands | Terralith arid highlands | A white calcite and diorite pan over sand, giants' femurs (landform `log` of bone block with worldgen-only `opalised_bone` seams, the site "titan_bones") and standing ribs, vanilla fossils below; vultures. Black opal: #3272 | 2.29% |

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

## One place per act: Acts 5 to 9 (#2289)

Ian kept "one place per ring" (#533 call 1, 2026-12-05), so each of Acts 5 to 9 has one place on the map to go to for
that act's new things, from the drafts above and #1663's (no biome is designed here). A ring opens all of its places
at its first act (the Hardlands at 5, the Outlands at 7); the act a place is listed under is the act whose new content
it holds, so a player comes back to it. The calls behind the picks are in
[design-calls-acts-5-10.md](progression/design-calls-acts-5-10.md#one-place-per-act-2289-default-calls).

| Act | Place | Ring | Built | What it hosts at that act |
|---|---|---|---|---|
| 5 | **Smokewater Hollows** | Hardlands | yes (#1659) | Kyanite and tanzanite (Act 5 gems, [gems.md](progression/gems.md)); Rimebloom, the ring's dye plant; snow leopards; warm pools where crops grow and fish bite all winter |
| 6 | **Outwash Plain** | Hardlands | yes (#1663; rock flour #3271, alexandrite and kunzite #3272) | Rock flour, the gem-cutter's polish; the plain lies under the Hardlands mountains, and its gravel bars carry worn pebbles of their Act 6 gems (alexandrite, imperial topaz, kunzite), a second road to them that needs no climb |
| 7 | **Obsidian Flows** | Outlands | yes (#1663, tar pits #3273) | Obsidian and lava-tube skylights; the Collapsed Kingdom (Act 7, the Possessed Paladin) in its volcanic ground; the tar pits microbiome (`exile_wilderness:tar_pit`, Oritech crude oil seeps, so Act 7's oil has a place) by the flows' edge |
| 8 | **Titan's Rest** | Outlands | yes (#1663; black opal #3272) | Black opal (Act 8): the giants' bones lie opalised, and a bone broken with a pick may give a rough black opal, as opal comes from petrified wood in the Barrens |
| 9 | **Stonewood Barrens** | Outlands | yes (#1659) | The Sapper Leviathan's Stall under it (Act 9, [bosses/13](bosses/13-sapper-leviathan.md)), and the Pilot, Act 9's resident, found there; its petrified wood, opal, red beryl and Ghostbriar open earlier, with the ring at Act 7 |

Tusk Steppe opens at Act 5 too (its demantoid and charoite are Act 5 gems), and the Iron Harrier's shaft lies under
it at Act 9. The three places are built (#1663, uncompiled): the Collapsed Kingdom's biome list includes the Obsidian Flows, the
tar pits microbiome seeps Oritech crude oil by its edge (#3273), and the plain's gravel gives Rock Flour (#3271) and Imperial Topaz pebbles. Alexandrite, kunzite and black opal have no gem yet (#1509), so their
finds wait (#3272); until then those finds keep their old homes.

## Foxfire Hollows: the glowing mushroom caves (built 2026-11-30)

Ian (2026-11-30): "a glowing mushroom biome a la Terraria", as a deep cave biome that **replaces mushroom fields**, with
mooshrooms as Spore Cows. It overrides this file's "Not taken" line on cave and glowing biomes. Like Alex's Caves, a
cave biome can't be tied to a ring, so depth is its gate: it lies from about y 0 down, under mild, fairly wet inland
ground (TerraBlender overlay in `TerraBlenderCompat`, outside the lush caves' and dripstone caves' slots).

| Piece | What it does | Plugs into |
|---|---|---|
| **Foxfire** (glowing mushroom, light 10) | A living light: spreads by itself in the dark, bone meal grows a huge cap, so a cave is lit without fuel | Lighting, Alchemy (an ingredient heading east to the light and sight brews) |
| **Foxfire cap** (huge mushroom, light 13) | The hollows' canopy; breaks into foxfire | Building, decor |
| **Mycelium** floors | The hollows are now mycelium's only home | Mushroom farming, Spore Cow spawns |
| **Spore Cow** (the mooshroom renamed) | Red ones carry and shed foxfire; milked with a bowl for stew as before | Husbandry: a renewable foxfire source |
| **Glowworm** (*Arachnocampa luminosa*) | Hangs glowing threads from the ceilings; caught alive in a jar it is a terrarium critter; killed it gives a glowworm | Collecting (#314), fishing: the best-luck bait in Tide |
| **Spore air** | Below y -24, lung sickness in about 11 minutes | Respirators, the clearbreath draught, a good home's bed (Exile Core sickness) |

Mushroom fields are retired from the overworld (the ring data's `retired` list): every mushroom island becomes the
climate's nearest land biome. The hollows carry `c:is_mushroom`, so mushroom content keyed to it (Tide's mushroom fish,
mushroom creepers) follows them underground. Data: `mods/exile-wilderness/tools/gen_hollows.py`; art:
`tools/textures/designs_hollows.py` (families `foxfire_hollows`, `spore_cow`).

## The Scintillant Sands: the ziggurat's desert (built 2026-12-01)

Ian (2026-12-01): a desert with a mystical dune interior, crystals and glitter, in eternal twilight, with a haunted
27-floor ziggurat at its centre. Exile Frontier's biome `exile_frontier:scintillant_sands`, in the Frontier ring
(Acts 3 to 4), guaranteed twice there. Full design: `docs/ziggurat.md`.

| Piece | What it does | Plugs into |
| --- | --- | --- |
| **Scintillant sand** | Violet sand heaped into dunes, glittering; tagged as sand | Glass and anything sand does |
| **Glimmer crystals** (light 8) | Found lights on the dunes in the twilight | Lighting; the gem work may adopt them |
| **Eternal twilight** | The client draws the sky and light at dusk inside the biome; the server's day goes on | The ziggurat's mood |
| **The ziggurat** | A 27-floor run of combat, parkour and glyph trials, one per patch at its heart | Loot bands 1 to 9, Exile levels 20 to 100 |

## Microbiomes: small places inside the biomes

Draft for Ian, 2026-11-29 ("we'll of course need microbiomes like volcanoes, calderas, basins"). A microbiome is a
landform tens of blocks across, placed as a world-generation feature inside the biomes that suit it, not a biome of
its own: it doesn't take a climate slot, so any number can share one biome, and the ring layout doesn't have to
change. Terralith's volcanic peaks, volcanic crater and caldera stay as they are, whole biomes in the outer rings; the
small cone and crater below put the same kind of place in every ring, at a walk's distance.

Each is lean by the same rule as the biomes: one thing to do, through a system we already have, no new block family
unless noted (#503). Each is named by the named-geography thread (#485) when it is found ("Ashcone", "Kettle"), and
counts as a place the Lens can tour.

| Microbiome | Where (biome kind, ring) | Shape | The one thing it gives | Plugs into |
|---|---|---|---|---|
| **Cinder cone** | Dry hills and mountains, Settling outward | A cone of basalt, tuff and blackstone, 20 to 40 blocks high, a cold lava throat sealed in magma | Basalt, tuff and magma blocks above ground; heat from the throat for a forge or kiln built on it | Stations' heat, masonry |
| **Crater lake** | Small plan lakes in mountains and highlands, Frontier outward | A round crater rim of tuff around a still, deep lake | Clear deep water with its own fish table | Fishing (#351) |
| **Kettle pond** | Small plan lakes in plains, forests and the Wake | A round hollow, a pond in it, rush and clay at the edge | Clay and still water where there is no river | Act 0 pottery, fishing |
| **Dry basin** | Deserts, savanna, badlands | A shallow bowl with a cracked mud floor, a dried spring at the low point | Dig the low point for water in dry country | Wells and water (#16) |
| **Warm spring** | One in six stream sources in cold biomes, Settling outward (on the spring head) | A small steaming pool in a calcite rim, green grass round it in snow | A warm spot: Core's climate reads it warm, so a camp or a crop survives the winter there | Climate (#21), seasons |
| **Spring head** | Every named stream's source | A spring pouring out of a rock face into the river's first stream | The source of a river, named with it | Named geography (#485), Leads |
| **Sinkhole** | Limestone ground (Terralith karst, jungles), Frontier outward | A round shaft open to a cave below, water at the bottom | A way down into the caves without digging | Caves, archaeology |
| **Tor** | Moors, highlands, the Downs | A stack of granite or andesite boulders on a crest | A lookout and a quarry; rockhounding specimens in the cracks | Rockhounding (#315) |
| **Erratic** | Plains and tundra, anywhere | One huge boulder of a stone that doesn't belong there | A specimen of a stone from far off | Rockhounding (#315) |
| **Salt lick** | Grassland and steppe | A pale patch of salty mud, trampled bare | Wild grazers gather there at dawn and dusk; a little salt | Hunting, husbandry (#330), salt (#169) |
| **Deadfall** | Old forests, the redwood grove | A great fallen trunk, rotten, ferns and fungus on it | Forage and slugs or beetles for terrariums | Foraging, critters (#314) |
| **Fumarole field** | Volcanic and badland biomes, Hardlands outward | Steam vents through cracked ground, yellow-crusted | A hazard and a sulphur source; new block: a vent that puffs steam | Chemistry, Create |
| **Travertine terraces** (#1783) | Hills, mountain slopes, Sinkwater Karst, Terralith's Yellowstone, Settling outward | Four to six stepped rings of pools in calcite rims, the spring's own pool on top | Warm pools to camp by (the same warmth as a warm spring, over a whole hillside) | Climate (#21), masonry |
| **Basalt causeway** (#1783) | Beaches and stony shores, every ring | A stand of stepped basalt columns walking out into the sea (the column shape, #1671's) | Basalt on the coast, and a way out over the water | Masonry, fishing |
| **Flowstone** (#1783) | Caves under limestone, travertine or chalk, y 8 to 90, every ring | Calcite curtains and columns, and pools with cave pearls (dripstone nubs) | Calcite and dripstone; a named cave | Masonry, named geography (#485) |
| **Tar pit** (#3273) | Obsidian Flows and Outlands volcanic/badlands edges, Outlands ring | A dark blackstone and basalt bowl rimmed with bones, filled with Oritech crude oil | Surface crude oil seeps (`oritech:still_oil_block`, the `#c:crude_oil` Act 7 refines) | Act 7 oil refining (Oritech) |
| **Pingo** (#1671) | Cold plains, Polygon Tundra, Lichen Woodland, Outwash Plain; Hardlands outward | A frost mound of dirt and gravel over a packed-ice core | Ice dug out of the core in summer | Ice, cold storage |
| **Hoodoos** (#1671) | Badlands, deserts, Banded Scarps, Stormglass Erg; Frontier outward | Red sandstone and terracotta spires (the column shape), harder sandstone caps | Geode nodules in the caps | Rockhounding (#315) |
| **Mud pots** (#1671) | Yellowstone, volcanic crater, Smokewater Hollows, swamps; Settling outward | Bubbling ground of mud with clay vents (the vents shape) | Fine clay slip | Pottery |
| **Tufa towers** (#1671) | Saltcrust Flats, salt flats, deserts; Frontier outward | Pale calcite and dripstone towers (the column shape) | Tufa, a light porous stone | Masonry |
| **Whale fall** (#1671) | Beaches and stony shores, every ring | A whale's spine of bone blocks washed up (the log shape) | Bone for meal and carving | Bone, alchemy |
| **Driftwood strand** (#1671) | Beaches, every ring (unnamed, like the deadfall) | Pale stripped logs lying on the sand | Wood for Act 0 building on a treeless coast | Building |
| **Natural arch** (#1671) | Badlands, deserts, beaches, Banded Scarps; Settling outward | A sandstone span between two legs, open beneath (the arch shape) | A landmark to name, climb and look out from | Named geography (#1038) |
| **Fairy ring** (#1671) | Old forests, dark forests, meadows, Hazel Coppice; every ring | A circle of mushrooms on darker ground (the ring shape) | Mushrooms for the kitchen and the still | Foraging, alchemy |
| **Sea stack** (#1671) | Shallow sea and beaches, every ring | A lone pillar of rock standing in up to ten blocks of water (a cone) | A lookout at sea; seabird eggs wait on a nesting bird | Food |
| **Sea cave** (#1671) | Stony shores, beaches, Black Sand Coast; every ring | A hollow the sea cut into a cliff's foot, water below sea level (the alcove shape) | Wreck goods washed in (the loot thread's) | Archaeology, loot |
| **Painted shelter** (#1671) | Badlands, slopes, hills, windswept and savanna cliffs, Banded Scarps, Loess Bluffs; every ring | A shallow overhang in a cliff, ochre (terracotta) on its walls (the alcove shape) | Old paintings: a Chronicle line | Lore |
| **Frozen waterfall** (#1671) | Frozen and jagged peaks, snowy slopes and snowy land, the Ice Shelf; Hardlands outward | Packed and blue ice hung down a cliff, heaped at its foot (the curtain shape) | Clear ice to cut | Ice, building |
| **Bird cliff** (#1671) | Stony shores, Black Sand Coast; every ring (with Alex's Caves) | Nesting ledges down a sea cliff, guano on them and splashed on the face (the curtain shape, with ledges) | Guano for saltpetre | Saltpetre, food |
| **Beaver dam** (#1671) | Streams in forests, taiga, swamps, old growth, meadows, Sedgemere, Hazel Coppice, Lichen Woodland | A dam of roots, mud and logs across a straight run of a stream, the stream ponded behind it, a lodge in the pond, gnawed stumps on the banks (`StreamWorks`, built by the drainage pass) | Still water to fish, mud | Fishing, building |
| **Cut bank** (#1671) | Streams everywhere | The outside of a hard bend stood sheer in bands of dirt, gravel and clay, undercut with roots hanging, burrows in the face; a sand and gravel point bar opposite (`StreamWorks`) | Clay and gravel | Pottery, rockhounding |
| **Bee tree** (#1671) | Flower forests, meadows, birch forests, plains, forests, Hazel Coppice | A dead trunk with a bee nest full of bees two thirds up, flowers round its foot (the snag shape) | Honey, comb, a swarm | Apiary, food |
| **Quicksand flat** (#1671) | Deserts, Stormglass Erg, Saltcrust Flats; Frontier outward (with Blooming Nature) | A sand flat with quicksand hidden through it (the vents shape) | A hazard; caches are the loot thread's | Danger |

**Built (#503, Ian: "all twelve, each lean"):** Exile Wilderness's one `exile_wilderness:landform` feature
(`world/landform/`), shapes (cone, bowl, shaft, boulders, log, vents; since #1783 terraces, column and flowstone, in
`RockShapes`; since #1671 arch and ring, and the cliff-face alcove and curtain in `CliffShapes`, which find the
steepest face near the chunk's centre and place nothing without one, and the snag in `TreeShapes`; the beaver dam
and cut bank are built on the drainage plan's streams by the drainage pass, `StreamWorks`) configured in data. The table in
`mods/exile-wilderness/tools/gen_microbiomes.py` writes each one's configured and placed features, a biome tag
`exile_wilderness:has_microbiome/<name>` (biome kinds by `c:` tag, plus our own biomes by id), a biome modifier, and
the Lens tour `mods/exile-lens/tours/microbiomes.json` (one stop each). The ring hold is the placement filter
`exile_wilderness:ring` (`world/rings/RingFilter`), which any placed feature may use. Rarity runs from one in 30
chunks (the redwood grove's deadfall) to one in 170 (travertine terraces). The pools join the drainage plan instead
(#1580, #1582): `exile_wilderness:plan_water` (`world/drainage/PlanWaterPlacement`) stands a spring head a few blocks
up the slope from every headwater (`Watercourses.springs`), so the stream rises at its foot, and a kettle pond or a
crater lake at the middle of each small named lake (`Watercourses.smallLakes`, four and nine plan cells at most), whose
bed and rim they become; their landforms are `anchored` there rather than at the chunk's centre. The fumarole is the one new block. Shapes stay
within 19 blocks of their chunk's centre, the most a feature may write. Design calls: `docs/progression/DESIGN-CALLS.md`,
"microbiomes". Boot check (`place feature` and counts in force-loaded chunks) deferred to #632.

**Names** (#1038, 2026-12-01). Every microbiome but the deadfalls is a named place. Its configured feature carries
`site` (its kind), and as it generates it records itself on the chunk at its centre (`LandformSite`, a chunk attachment
that survives into the finished chunk and the save). Walking onto one finds it like a river or a peak: the arrival
bell, a record in `exile_wilderness:places` (`site/<kind>`), Exploration XP (kind `site`, a fortieth of a region), the
location tag, the Ledger's Places and your maps. Its name is drawn from the seed in its region's voice, a third of the
time on the region's stem: "Hazelwynd Tor", "Bramley Tarn", "Harrow Reeks" (forms per kind in `voices.json`; a
kind without forms stays unnamed). Only chunks generated after this landed carry sites.

**Finds** (`LandformFinds`, plain ids resolved at placement, so a row may name another mod's block or mob): a tor's or
erratic's boulders set a rockhounding specimen of their own stone (#315) in a notch on top now and then, granite a
quartz point or beryl, andesite and deepslate pyrite, diorite quartz, tuff a geode nodule (#788). A deadfall has a
critter or two in the litter beside its trunk for a terrarium (#314, #791): stag beetles (cage) in every deadfall, banana
slugs (jar) as well by the redwood's. They are placed with the trunk and kept (persistent), so the log is where to look.
A crater lake has its own catch (#789, `tools/fishing/gen_local_waters.py`): fresh water above y 63 with tuff within
12 blocks of the hook adds rainbow and brook trout, now and then a sturgeon, and the crystalline carp, which elsewhere
bites only in deep caves. These are Tide merger entries (`data/exile_wilderness/fishing/fish/crater_lake/`), so they add
bites without new journal entries, and Core's Fishing gates still apply.
A warm spring warms the air (#786, Core's `world/WarmSprings`): within 6 blocks sideways and 3 up or down of still water
lying on `#exile_core:warm_spring_bed` (calcite), the outdoor temperature reads at least 15 °C, the warm band, so a
camp or a crop there gets through the winter. Only cold spots look, the answer is cached per 4-block cell for a minute,
and unloaded chunks are never read. A flooded calcite geode would count too; that is rare enough to leave.
Grazers gather at salt licks at dawn and dusk (#787, Core's `world/SaltLicks`): a wild (untamed, unleashed) mob in
`#exile_core:grazers` looks now and then at dawn (22500 to 1000) and dusk (11500 to 13500) for a `#exile_core:salt_lick`
block on the ground within 24 blocks (the lick's calcite, or another mod's salt ore), walks there and stays about 20
seconds. The look reads only the top block of every other column, so a hunter or herder knows where and when to wait.

## How they are built

- **Where:** Exile Wilderness, as palette-only biomes (#1654): the biome JSON, a row in
  `#exile_wilderness:palette_only`, a `like` row and a ring entry in `rings/overworld.json`, and its `guaranteed` list
  only if what it gives is needed for progression. The Wake's three took TerraBlender slots before palette-only biomes
  existed. Exile Frontier keeps the biomes tied to its own content (the Verdigris Wilds, the Scintillant Sands).
- **Rows owed for each:** the climate the biome JSON and its `c:` tags give (Exile Core reads them), Systema habitat
  through those tags, a fish region (`tools/fishing/frontier_waters.json`, #351), a ledger row per new block, a Lens
  tour stop and a biome icon (`tools/biome-icons`).
- **Art:** the new blocks above are textures for the art thread, in vanilla style; variants go in Chipped groups.
- **Order:** a ring at a time from the Wake outward, so the first hour gets its variety first.

## Not taken

Maple forests and pumpkin fields came in with Autumnity (Ian, 2026-11-29) and sit in the Settling.
Kinds of place in both catalogues that we already have, or that break the look: lavender and flower fields (Terralith), cherry and blossom groves (vanilla,
Terralith), redwoods (ours), volcanic biomes and calderas (Terralith's are whole biomes; small cones and craters are microbiomes, above), floating and crystal biomes, and glowing or
candy-coloured forests (vanilla-plus rule; the Foxfire Hollows below ground are Ian's exception, 2026-11-30). Cave biomes: Terralith already has eleven, and caves follow the terrain
in every ring, so a cave biome of ours couldn't be tied to an act.

## Woodland mushrooms (#1776)

Chanterelle, oyster, puffball, ink cap, death cap and truffle: threads in woodland soil (the oyster on logs, the truffle
in a block of earth) that put up caps in their season **where they stand** (`LocalSeasons`) once rain has wetted them,
and die back when it dries (`Flush` and `Species` in `libs/exile-rules` `mushroom/`, `FlushTest`). Right-click picks the
caps and leaves the threads; Foraging XP. The puffball and the death cap are both a "White Button". A cap in the main
hand with paper in the off hand, used on a flat top, lays a spore print; after one local night it shows the colour, and
the cap lifted from it carries its real name (the death cap prints white, the puffball olive brown). A truffle is dug
from cracked earth, or rooted up by a pig on a lead (`#exile_wilderness:truffle_hunters`); a wild boar eats its own.
Code: Exile Wilderness `block/mushroom`; data, models and textures: `mods/exile-wilderness/tools/gen_mushrooms.py`.
Morels (#1670), mushroom rings (#1671) and shelf fungus (#1709) reuse `WoodlandMushroomBlock`.

## The Barrier Reef (#1782)

The first palette-only sea. Oceans are passed through by the rings, so `RingBiomeSource.seaShares` pools an ocean with
the palette-only seas whose `slot_sharing.like` row names it (here warm ocean) and gives each ecoregion one of them; the
sea biomes of #1667 need only their data and a `like` row. `world/reef/BarrierReefFeature` shapes it: a coral crest two
blocks under the surface, a sandy lagoon behind, the sea's own floor before it as the drop-off (`ReefProfile`,
`ReefProfileTest`). Sea fans, sea urchins (they prick; broken open they give roe) and sea anemones stand on the crest. An
anemone keeps a clownfish (vanilla's tropical fish in that pattern) and takes another in time. Shears or Silk Touch take
the block itself, to dress a tank. Tide pools (`TidePoolFeature`) lie on level beaches and stony shores: an urchin or an
anemone, and a small fish to bucket home. Tidal Flats (#1667) owns clams. Data: `mods/exile-wilderness/tools/gen_reef.py`;
tour `mods/exile-lens/tours/barrier-reef.json`.

## Larvikite Caverns and Marble Galleries: the Terraria stone caves (built 2026-12-11)

Ian (2026-12-11): optional underground sub-biomes inspired by Terraria's Granite and Marble caves, complete with full
logical-completion stone families, bespoke 8-piece modelled furniture sets, built chambers, and all four iconic guardians
— using Norway's real **Larvikite** ("Blue Pearl Granite", a midnight-blue plutonic granitoid whose ternary feldspar
crystals flash electric cyan-blue *schiller*) so vanilla's pink granite keeps its own place. Nothing on the main
progression spine requires finding either cave biome; instead, every stone, ruin and guardian offers helpful sidegrades,
early salvage shortcuts and QoL utility. Placed by depth and surface climate in `TerraBlenderCompat`
(`mods/exile-wilderness/tools/gen_cave_biomes.py`):

| Cave biome | Placement | Stone & built chambers | 8-piece furniture set (`exile:masonry_table`, Act 2) | Guardians & optional helpful hooks |
|---|---|---|---|---|
| **Larvikite Caverns** (`exile_wilderness:larvikite_caves`) | Deep (`depth 0.55..1.0`) under cool inland uplands and mountains | Full 24-block **Larvikite** family (`CavernStones`, `designs_caverns.py`, Chipped group `larvikite`) + glowing `schiller_larvikite` veins; stepped Blue Pearl shrines and cantilevered ledges (`larvikite_shrine`, `CavernChamberFeature`) with iron-bound coffer finds (#3322: ready-made Home Score couches/chandeliers, cores, geode nodules, caving supplies) | `larvikite_chair`, connecting `larvikite_couch`, connecting `larvikite_table`, `larvikite_lamp`, `larvikite_chandelier`, `larvikite_sconce` (lit by `#exile_wilderness:larvikite_lights`: core, schiller block or amethyst), `larvikite_pedestal` (`KeepsState` item display), `larvikite_vase` | **Larvikite Elemental** (curls orbiting plates into an arrow-proof shell, pried open by a pickaxe) & **Larvikite Golem** (crosses forearms in a 120° frontal guard). Drops **Larvikite Core**: **slotless** Tinkers helmet QoL modifier **Schiller Sight** (`exile_tinkers:schiller_sight`, cave/delve dark-sight), Owl-Eye alchemy road, lamp crystal, plus geode nodules |
| **Marble Galleries** (`exile_wilderness:marble_caves`) | Mid-to-deep (`depth 0.45..0.95`) under warm-temperate dry hills | Full 23-block **Marble** family (`CavernStones`, `designs_caverns.py`, Chipped group `marble`, unified with `#c:marble` and `#exile_core:chemistry/limestone` + pit-kiln quicklime calcining for glass, lye and sour soil); ruined Doric colonnades (`marble_gallery`, `CavernChamberFeature`) with sealed urn finds (#3322: Home Score klinai, bronze spearheads, quartz/pyrite specimens, honey/gold) | `marble_chair`, connecting `marble_kline`, connecting `marble_table`, `marble_brazier`, `marble_chandelier`, `marble_sconce`, `marble_plinth` (`KeepsState` item display), `marble_amphora` | **Hoplite** (hurls `ThrownJavelin`s at range, advances behind a round hoplon shield) & **Gorgon** (28-tick serpentine windup before her Petrifying Gaze freezes foes meeting her eyes and boosts fall/blunt shatter). Drops **Hoplite Spearhead** (180 mB molten bronze in early clay crucible or smeltery, Keen alchemy road, or **Phalanx Cast** `exile_tinkers:phalanx_cast`) & **Gorgon Eye** (Stoneskin alchemy road or defense-slot helmet/shield **Gorgon's Glare** `exile_tinkers:gorgons_glare`) |

