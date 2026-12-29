# Sky life: what grows and lives on the floating islands

Ian, 2026-12-07: "let's flesh out floating islands. certain crops should only grow up there, we need certain mobs,
etc." By card the same day he kept every piece offered: four sky crops (cloudcotton, starmoss, sunmelon, stormbloom),
four kinds of sky mob (gale-riders, Skrythe roosts, sky birds, catchable critters), rim updrafts, more island biomes,
and wild patches with a seed store. The islands themselves (shape, buildings, the sky chest) are in
[welkin.md](welkin.md) § Floating islands.

Status: **written, not compiled or seen in a client** (2026-12-07). Art is stand-in (§ Art). Open work: § Open work.

## Where sky crops grow

Ian, 2026-12-07, of a first draft that tested for open air under the soil: "we don't need aloft, do we? we can lock it
to the welkin or y level". So a sky crop grows only in its places, a dimension and a lowest y:

| Tag | Grows in | Plants |
|---|---|---|
| `#exile_core:crops/sky` | the Welkin, or the overworld from y 150 up (the lowest minor island's level) | cloudcotton, stormbloom; starmoss spreads by the same places |
| `#exile_core:crops/welkin` | the Welkin only | sunmelon |

A high mountain field at y 150 or more grows cloudcotton too; that's fair, it's high air.

- **Mist-fed.** Sky crops need no watering: they drink the mist of the high air. They grow at a watered crop's pace
  with no water near, and they are `#exile_core:crops/dry`, so a dry band doesn't parch them. Minor islands hold no
  water (it belongs to the drainage plan, [welkin.md](welkin.md)), so this keeps them farmable.
- **Too low, they wait.** Out of its places the crop doesn't grow, and the players near see a feather over it, the
  sky it wants (a why-mark, [diegetic-tells.md](diegetic-tells.md)).
- **Data.** Exile Core's `world/SkyGround` reads `data/<ns>/exile/sky_ground/*.json` (a tag and its `places`, each a
  `dimension` and an optional `min_y`) and is asked on every crop's `CropGrowEvent.Pre` from `FieldWater`. Files are
  read in name order and the first whose tag holds a plant decides.

## Sky crops

| Plant | Where it grows | Verb | Its job | Act | Found |
|---|---|---|---|---|---|
| **Cloudcotton** | Farmland in the Welkin, or the overworld from y 150 | loft | Bolls spin into **cloudcloth**, the lift cloth: 2 cloudcloth and 2 rods make 8 airship envelopes (Create Aeronautics), the farmed road beside wool's 4 | 0 | Wild on minor and major islands; the glasshouse seed store |
| **Starmoss** | Hangs under the islands' rock, spreading slowly where sky crops grow | scrape | The real species for alchemy's starmoss (it was moss carpet): the weatherglass draught (Act 1) and the moonstep draught (Act 4) | 1 | In clumps under every island's hanging rock |
| **Sunmelon** | Farmland in the Welkin only | bask | Slices to eat; dried by a campfire, the climbers' ration for the summits and the thin air | 4 | Wild on major islands, thickest on Bloom Isles; the seed store |
| **Stormbloom** | The eighth keystone herb, where cloudcotton grows | catch | Opens only under a thunderstorm: an overworld storm over a minor island, or a Welkin thunderhead. Its bloom is an alchemy ingredient (a long stride north, a turn east); its brew is the **soaring draught** (#2704: stormbloom, sugar and gold dust; 3 minutes under open sky an updraft rises under your paraglider) | 4 | Wild on major islands, most on Gale Isles; one or two in the seed store |

How each is had:

- **Cloudcotton** grows wild as ripe stands on island grass (a ripe stand holds on bare soil; a sown seed wants
  farmland). Breaking a ripe one gives 2 to 4 bolls and seeds; a boll also splits into 2 seeds. Four bolls weave one
  cloudcloth.
- **Starmoss** is broken off from below (it drops itself) and hangs again under any sturdy block. It creeps to a
  neighbouring underside only where sky crops grow (the Welkin, or the overworld from y 150), so it spreads across an
  island's belly. It glints at night.
- **Sunmelon** drops 2 to 4 slices when ripe; a slice gives a seed. A slice dried by a campfire (30 s) or on a
  drying rack (2 minutes) is dried sunmelon. In the food tables (#2705) a slice is raw fruit (90 calories) and the
  dried one a preserved ration (150, cooked tier), which keeps for weeks; both are in `#c:foods/fruit`, so species
  that relish or dislike fruit taste them so.
- **Stormbloom** is picked like the other keystone herbs: use the open flower for its bloom, break the plant to move
  it. The coaxing draught opens it too, as it opens the rest.

Code: Exile Wilderness `block/sky/` (`SkyBlocks`, `SkyCropBlock`, `StarmossBlock`); stormbloom is Exile Core's
`alchemy/KeystoneHerbBlock.Herb.STORMBLOOM`, moment `KeystoneBloom.Moment.STORM_ALOFT` (`KeystoneBloomTest`). Recipes:
`data/exile_wilderness/recipe/sky/`. Alchemy: `exile/alchemy_ingredients/roster.json` (`starmoss`, `stormbloom`).

## The peaks' own plant and tree (#3393, 2026-12-12)

The summits (the Welkin's own biome, "Above the Clouds") had nothing that grew only there. Two now do, and both grow
on Gale Isles too.

| Plant | Where | Verb | Its job |
|---|---|---|---|
| **Starheath** | A low cushion on snow, stone or turf, holding only at y 320 and up; wild on the peaks and Gale Isles | gather by night | Shut by day; under the stars in the Welkin it opens and glints. Used open it gives a **starheath flower** and shuts till the next night. The flower is chart ink (`#exile_core:chart_ink`, the star chart) and an alchemy ingredient (roster `starheath`) |
| **Windspar** | A stunted Dynamic Trees conifer (`exile_core:windspar`) in thin stands on the summit flanks and Gale Isles; no other tree grows up there | rig | The rigging wood (calls dashboard, 2026-12-12): light, springy timber. Four planks round a stripped log make two Aeronautics wooden propellers (`recipe/sky/windspar_propeller`). A whole wood family (`WoodSet`, `tools/wood/gen_woods.py`) and its needles |

Code: `block/sky/StarheathBlock` (`OPEN`, `MIN_Y`) and `StarheathBlockEntity` (per-plant harvest night), `SkyBlocks.STARHEATH`, `STARHEATH_FLOWER`; worldgen
`configured_feature/starheath`, `placed_feature/starheath{,_isle}` in `welkin.json` and `gale_isle.json`;
`WildBlocks.WINDSPAR`, `WINDSPAR_LEAVES`, `WildBoats.WINDSPAR`; Exile Core `trees/exile_core/{families,species,leaves_properties}/windspar.json`
and its `world_gen/default.json` entry. Art: starheath in `tools/textures/sky_crops.py`; the flower's icon fitted from
a ChatGPT draft (`tools/textures/starheath_draft/`); the windspar's own art in `tools/textures/designs_windspar.py`
(wind-scoured twisted bark, off-centre rings, straw timber, a ship's door and grating hatch, needles streaming leeward),
built by `build_families.py --family windspar`. Its crates and stores redraw from the planks (`gen_crates.py`,
`gen_pack_chests.py`). Checked by `WelkinLifeGameTest`.

## Each isle's own plant and creature (2026-12-17)

Ian, 2026-12-17: "The Welkin Isles should get its on flora and fauna", then "Go for it and get things built in for the
Welkin." Before this the isles' cover was overworld flowers, cane and lilies under the sky crops, and their small life
was overworld birds. Each island biome now has one plant and one creature found nowhere else.

| Isle | Plant | Verb | Creature | Verb |
|---|---|---|---|---|
| Bloom Isle | **Parasol bloom**: a rose cup that ripens by day in the Welkin into a white clock of seed-parasols. Picked ripe it gives a bloom to plant; left alone the seeds lift off and a few root within 4 blocks, never more than 5 to a stand | sow | **Petal skimmer** (*Petalopteryx florivaga*): flits among the flowers by day, a loose petal until it moves | catch |
| Sky Isle | **Kitegrass**: tall straw seed-heads that naturally lean toward the windward rim. Look along that edge for rising air; a straight line can miss it. Hand-planted grass follows its planter and is not a compass | read | **Driftlark** (*Alauda nubivaga*): a lark that sings on the wing over the meadow | — it sings at dawn; a cage holds it |
| Sky Fen | **Mistreed**: a pale reed that beads water out of the cloud. A glass bottle on a beaded reed fills; it beads again in time. A slow well on a bare island or a platform | tap | **Mere skater** (*Gerris nubicola*): skates the skin of the meres by day and never leaves the water | catch |
| Gale Isle | (starheath and the windspar, above) | | **Gale swift** (*Apus procellarum*): screaming parties round the calcite bands | — a cage holds it |

How each is built:

- **The plants** are `block/sky/IslePlantBlock` and its three (`ParasolBloomBlock`, `KitegrassBlock`,
  `MistreedBlock`), registered in `SkyBlocks`. Each stands on soil anywhere, so it can be carried home, but ripens or
  beads only in the Welkin. Each is its own item (no seed item) and drops itself.
- **Where they grow.** They are in each island's `wild` palette (`worldgen/structure/{bloom,fen}_sky_island.json`,
  `major_sky_island.json`, `sky_lake.json`), so the island places them in patches as it does the sky crops. A plant
  with a facing is set to the island's long axis (`SkyIslandPiece`, `IslandShape.lean`). The Bloom Isle lost
  `flower_default` and `flower_plains` and the Sky Fen lost `patch_sugar_cane_swamp`, so the new plants replace
  overworld cover instead of joining it. Islands already generated keep what they have: a structure is not redrawn,
  and no world update can add to one.
- **The critters** are two more `SkyCritter.Kind`s on the moth's boxes (`SkyCritterRenderer`), with their own skins:
  placeholder looks like the skyjelly's and the moth's, until remodel drafts (#2785). The skater's rule is
  `SkyCritter.spot`: open air resting on water. Spawns: `bloom_isle_petal_skimmer`, `sky_fen_mere_skater`.
- **The birds** are two more `WildBird.Kind`s (perching build), so they sing in the dawn chorus of their isle, flee
  and are caged like the woods' birds. Homes: `tags/worldgen/biome/spawns/{driftlark,gale_swift}.json`. Calls are
  synthesised (`tools/sounds/wild_voices.py`). Each lays its own egg into hay and twig nests
  (`tools/bestiary/gen_bird_eggs.py`, 2026-12-17: Ian, "yep, eggs and nests"). That generator's backlog is cleared:
  the Hardlands' six carrion birds are hostile parted beasts and the Fossils moa is cut, so none of them nests.
- **Words.** Systema names, accounts, anatomy notes and Herbarium pages are rows in `tools/bestiary/`; ledger rows in
  `nature.csv` and `fauna.csv`; a look-hint for each plant (`exile/hints/processes.json`).
- **Art.** Plants: `tools/textures/sky_crops.py` (kitegrass has a side and a front texture on its own two-plane
  model, so the lean shows). Skins: `tools/textures/wild_creatures.py`.
- **Checked by** `block/sky/IslePlantsGameTest`.

## Rim updrafts

Air rises off every island's windward rim: the end of its long axis that faces its heading. A few open columns
just off the rim there carry an **updraft** at the underside's level and at the top's (`IslandShape.updraft`,
`SkyIslandPiece`). An updraft has no body; it shows as wisps drifting up. Paragliders lifts a glider in it as over a
fire (`data/exile_wilderness/paraglider/wind_sources/updraft.json`), so a glider climbs from one island to the next.
Verb: ride. The block (`exile_wilderness:updraft`) is placed only by islands.

## Island biomes

The Welkin's major islands now come in four biomes. Each is its own structure JSON in the one structure set (16
chunks apart, as before), and the Welkin paints each island with its biome (`dimension/welkin.json` `paints`):

| Island | Biome | Look | Wild plants | Building drawn | Weight |
|---|---|---|---|---|---|
| `major_sky_island` | Sky Isle | Meadow, birch and oak | cloudcotton, sunmelon, stormbloom | the six (welkin.md) | 3 |
| `sky_lake` | Sky Isle | A lake half the island | cloudcotton, sunmelon | boathouse, drowned dome | 2 |
| `gale_sky_island` | **Gale Isle** | The biggest (radius 28 to 40) and highest (to 600), bare grass on calcite-banded stone, no trees, a pond on 3 in 20 | stormbloom (twice as often), cloudcotton | **wyvern roost** 4, fallen aerie 2, lookout 1 | 2 |
| `bloom_sky_island` | **Bloom Isle** | Thick with flowers | sunmelon (twice as often), cloudcotton | glasshouse 4, pegasus mews 2, lookout 1 | 2 |
| `fen_sky_island` | **Sky Fen** | A broad shallow mere on mud and moss, reeds, lilies | cloudcotton | boathouse 3, drowned dome 1 | 2 |

Wild plants are the island palette's `wild` list (`IslandSpec.Palette`, saved in the plan): patches a few blocks
across over about one column in twenty-five, each of one kind (`IslandShape.wild`). Minor islands' meadow palette
grows cloudcotton; sandy and badlands palettes grow none.

## Sky mobs

| Mob | From | Where | Verb | State |
|---|---|---|---|---|
| Pegasus | Mobs of Mythology | All four island biomes; the mews | tame | Built (spawns widened to `#exile_wilderness:sky_isles`) |
| **Sunbird** | Alex's Mobs | Over the cloud sea and every island biome | watch | Built (`sky_isle_sunbird`) |
| **Hummingbird** | Alex's Mobs | Bloom and Sky Isles; minor islands | — they pollinate | Built (`sky_isle_hummingbird`; minor islands' `spawn_overrides`) |
| **Crow** | Alex's Mobs | Sky Isles, Bloom Isles, fens; minor islands | — they raid sky crops; keeping them off is the farmer's problem, answered any way that works | Built (`sky_isle_crow`; `spawn_overrides`) |
| Bald eagle | Alex's Mobs | Peaks, Sky and Gale Isles | — | Built (widened to Gale Isles) |
| **Skrythe** | Monster Expansion | A **wyvern roost** on Gale Isles | raid | Built: the roost and its wyvern. Its overworld lair is gone: `skrythe_biomes` now names the Gale and Sky Isles, which its jigsaw lair never finds, and its hunt quests point there |
| **Gale-riders** | Exile Frontier (new) | Thunderstorms over minor islands; Welkin thunderheads; Storm Night | dive (you take cover) | Written, not compiled (#2702): `exile_frontier:gale_rider`, Frontier `galerider/` (`GaleDive`, `GaleRiderSpawns`); placeholder art |
| **Skyjelly** | Exile Wilderness (new) | Drifts round every Welkin island biome (Sky Fens too) by day, bobbing; an updraft carries it up | catch (for the terrarium) | Built, uncompiled (`sky_isle_skyjelly`; #2703). Placeholder look (#2785) |
| **Sky moth** | Exile Wilderness (new) | Round minor islands and, from 2026-12-17, every Welkin island biome at night (`sky_isle_sky_moth`), drawn to light: lanterns on a sky platform by an island bring them | catch (for the terrarium) | Built, uncompiled (minor islands' `spawn_overrides`, ambient; #2703). Placeholder look (#2785) |

Minor islands float in the overworld's biomes, so their creatures come from the structure's `spawn_overrides`
(hummingbirds and crows), which replace the ground's creatures inside the island's box: no cows on a sky island.

**Sky critters** (#2703, Exile Wilderness `entity/SkyCritter`). Both are ambient fliers with no weight, and both are
bestiary critters, so the critter net takes them whole, netted ones fold into a critter jar, and
`#supplementaries:jar_catchable` lets a Supplementaries jar on a shelf hold one (the terrarium for now; #2714 makes
the critter jar one).

- **Skyjelly** (*Nephelomedusa diurna*, Act 4): spawns by local day in `#exile_wilderness:sky_isles` (2 to 4, ambient,
  weight 8), in open air with ground within 12 blocks above or below, in the sky (`SkyGround.skyward`). It drifts slowly
  round its island, its bell bobbing, and an updraft block under it lifts it.
- **Sky moth** (*Aerobiston lucipeta*, Act 1): spawns by local night in `#exile_wilderness:sky_isles` (ambient, 2 to 4,
  weight 10; Ian, 2026-12-17: the Welkin isles get their own fauna, so the islands have a night shift to the skyjelly's
  day) and inside a minor island's box (its
  `spawn_overrides`, ambient: 2 to 4, weight 10; this replaces the ground's bats there), by the same open-air,
  near-land and sky tests. Every half second it tries eight spots within 6 blocks and flies to the one with the most
  block light; at block light 12 it has found its lamp and circles. A platform's lanterns draw the moths of an island
  near it; a platform far from any island draws none, since moths spawn only on the islands.
- Neither wanders to a spot with no ground within 12 blocks, so they never drift off over the void. Neither drops
  anything: the verb is catch.

**The wyvern roost** (`WyvernRoost`, a pad building): a ring of torn-up dark oak logs and mangrove roots 13 across,
a lining of hay and bone over coarse dirt, three skulls, the island's sky chest sunk as a barrel under the middle
(the hoard), and a Skrythe at home. One wyvern per roost; once it is killed the roost stands empty. Without Monster
Expansion the roost is still built, empty.

## Art

Drawn in #2701. The plants on their blocks are drawn in code by pixel_style's rules, like the keystone herbs and the dye
plants: `tools/textures/sky_crops.py` draws cloudcotton's and sunmelon's eight stages and starmoss, and
`keystone_herbs.py` draws stormbloom's bud and bloom (its eighth herb). Cloudcotton stands as three stalks whose
bolls close green, split, then open as white puffs with a sky-blue underside. Sunmelon is a low vine that flowers,
then sets a fruit that ripens to a round gold melon. The item icons (both seeds, the boll, cloudcloth, the slice,
dried sunmelon, starmoss and the picked stormbloom) are one ChatGPT sheet, `tools/textures/item_drafts/sky_life_*`,
fitted by `item_drafts.py`.

The skyjelly and the sky moth are drawn by a **placeholder** renderer (Exile Wilderness `client/SkyCritterRenderer`,
flat-fill skins `textures/entity/sky/`). Their briefs are rows in `tools/textures/creature_drafts/briefs.py`; the
drafts and their `Remodel.ALL` rows are #2785.

## Open work

- #2785 the sky critters' models: remodel drafts in place of the placeholder look. Play-check #2703 on #2489.
- Look in a client: wild patches, starmoss density, updraft lift and height in Paragliders, the three new biomes,
  the roost and its Skrythe, crows and hummingbirds on minor islands — on #1635.

## Where the code is

| Piece | Where |
|---|---|
| Where sky crops grow | Exile Core `world/SkyGround`, `world/FieldWater.onPre`; data `exile_core/exile/sky_ground/`, tags `crops/sky`, `crops/welkin`, `crops/dry` |
| Stormbloom | Exile Core `alchemy/KeystoneHerbBlock`, rules `alchemy/KeystoneBloom` (+test); assets `exile_core:stormbloom*`; soil `keystone_soil/stormbloom` |
| Sky crops, starmoss, updraft | Exile Wilderness `block/sky/`; assets and loot under `exile_wilderness`; recipes `recipe/sky/` |
| Island growth | `world/island/IslandShape` (`starmoss`, `updraft`, `wild`; `IslandShapeTest`), `SkyIslandPiece`, `IslandSpec.Palette.wild`, `IslandPlan` (saves `wild`) |
| Biomes and islands | `worldgen/biome/{gale_isle,bloom_isle,sky_fen}.json`, `worldgen/structure/{gale,bloom,fen}_sky_island.json`, `structure_set/major_sky_islands.json`, `dimension/welkin.json`, `tags/worldgen/biome/sky_isles.json` |
| Roost | `world/island/WyvernRoost`, `IslandBuilding.WYVERN_ROOST`; Monster Expansion `tags/worldgen/biome/skrythe_biomes.json` |
| Spawns | `neoforge/biome_modifier/sky_isle_{pegasus,sunbird,hummingbird,crow,skyjelly}.json`, `welkin_bald_eagle.json`; `minor_sky_island.json` `spawn_overrides` |
| Sky critters | Exile Wilderness `entity/SkyCritter` (registered in `WildEntities.SKY_CRITTERS`), `entity/SkyCrittersGameTest`, `client/SkyCritterRenderer` (skins from `tools/textures/wild_creatures.py`); bestiary `exile/bestiary/{skyjelly,sky_moth}.json`; `supplementaries/tags/entity_type/jar_catchable.json`; names in `tools/bestiary/` |
| Seed store | `loot_table/chests/sky_glasshouse.json` |
