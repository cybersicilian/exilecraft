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
   No neon biomes, no candy palettes, no floating junk: the one floating thing in the overworld's sky is the minor
   floating island, a clod of the land below it (Ian, 2026-12-01; `docs/welkin.md`, "Floating islands"). The bible's
   look holds: physical, made by hand, materials tell the act.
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
| Terrain | Tectonic | 3.0.28 | Continents, real mountains, deep valleys, big caves | Needs Lithostitched. Default preset, no config shipped (#40) |
| Library | Lithostitched | 1.8.1 | Worldgen modifiers, processor injection, compat glue | Also our tool for restyling vanilla structures |
| Biomes | Terralith | 2.6.2 | ~95 vanilla-plus biomes, no new blocks | Its own structures (mage towers, fortified villages) clash with the lore, and its recipe changes double vanilla's: both modules off (`pack/config/terralith.json`, #40) |
| Biome API | TerraBlender | 4.1.0.8 | How Exile Frontier's biomes join the world | Frontier depends on it |
| Nether | Incendium | 5.4.4 | Big, varied Nether biomes and structures | Alpha on 1.21.x; the Act 4 to 5 rework sits on it (#41) |
| Nether | Amplified Nether | 1.2.16 | A 256-high Nether: the "bigger Nether" | Same authors as Incendium, made to stack |
| End | Nullscape | 1.2.14 | A larger, stranger outer End for the Dragon rung | Restyled by Exile Frontier's `outside_end` feature (#2380): the outside palette over the outer islands' End stone, hanging bells and repeat stacks. No Nullscape file is overridden. Written 2026-12-13, not compiled |
| Structures | YUNG's API + Better Dungeons, Mineshafts, Desert Temples, Jungle Temples, Ocean Monuments, Witch Huts, Nether Fortresses, End Island | 1.21.1 NeoForge builds | Vanilla structures rebuilt, vanilla-plus | Kept because they replace rather than add: no new families. Spacing as shipped; their loot is the bosses family's (no vanilla gear), armour stands and item frames hold nothing, mineshaft ore deposits off (`pack/config/better*`, #40) |
| Structures | Create: Let The Adventure Begin | 4.1.1 | Create-themed ruins and outposts | Needs Create (#4); fits the brass-and-copper look; loot routed through Exile Core later |
| Water | Exile Wilderness (ours) | | Streams, lakes and their outlets from one plan; every water reaches the Boundary Seas | Replaced Streams Reflowing (Ian, 2026-12-01). [Water](#water), below |
| Structures | Abridged | 2.0.2 | Eleven bridges over creeks, rivers and canyons; two keep a chest | Replaced YUNG's Bridges (Ian, 2026-11-29): one bridge family, with canyon spans YUNG's lacked. Loot rewrite and a Tectonic placement check are #596 |

Left out, and why: When Dungeons Arise (huge medieval castles; a second architectural style that doesn't fit the
Starfall look), Towns and Towers and the other village packs (ARR or NC licences, and their houses don't follow
Commons' room rules), Biomes O' Plenty and Oh The Biomes We've Gone (they overlap Terralith; their kinds of place are
a catalogue for biomes of our own, drafted in [biomes.md](biomes.md), #334).

## Overworld

**Terrain.** Tectonic's default preset: continents with real inland, mountain ranges you can see from far off, and
river valleys. It keeps the world -64 to 320, except that mountains of a certain size are lifted through a cloud
deck at 256 and go on in the Welkin, a dimension above the overworld, to y 1,295; Tectonic's fade at the top of the
world is off (`docs/welkin.md`, #1610). The centre (0, 0) is where the Sunken Foundry goes; Frontier places it
with its own structure and terrain adaptation, and this pack keeps other structures out of a 512-block radius there
(#42). Frontier places the Foundry in code on first server start and owns the exclusion in code too: a hook skips
structure starts within 32 chunks of the origin, with the tag `exile_frontier:allowed_near_foundry` for exceptions. The Foundry itself is a labyrinth about 115 by 115
blocks (x and z from -57 to 57, y 24 down to the Descent chamber at -28) that Frontier overwrites solid and carves, so
ores and caves inside that box are simply replaced; the ore pack places nothing special there. The Wake Hall's door
must open onto grass and trees (the first binding is plant fibre): when fewer than 12 fibre plants or 3 trunks stand
within 32 blocks, Frontier raises a turf pad with grass, ferns and four young trees in front of it (`WakeGrove`, #213).
The land round the Foundry out to 192 blocks is the **Grove of Einhar**, a privileged place with a biome of its own,
the order's old coppice; Frontier builds Einhar's Oak and grave, his lodge, the colliers' hearth and a name stone by
the Wake Road with the Foundry ([grove-of-einhar.md](grove-of-einhar.md)).
Where you can't walk from that door to the land, Frontier builds a stair to the surface, up or down (`WakeStair`; Ian,
2026-12-02).
The Descent's landing under the Foundry, in the Undergarden (`foundry/Below`; the Foundry's lore is
[lore/foundry.md](lore/foundry.md) § Canon), is built a few seconds after first start, once its chunks have generated under
a ticket, never on the start-up tick (#424).

**Biomes.** Terralith over Tectonic, plus Frontier's three, the redwood grove, and Wilderness's three Wake biomes
(Sedgemere, Chalk Downs, Hazel Coppice; built 2026-11-29, `tools/gen_wake.py`). The other ten candidates of our own are
in [biomes.md](biomes.md) (#334). Biome colours (grass, foliage, water, fog, sky) stay
Terralith's until the tour says otherwise; any tuning goes in `datapacks/exile-world` as overrides, one biome a file.

**Fluids are finite.** `datapacks/exile-world` turns off `waterSourceConversion` and `lavaSourceConversion` on load,
so no infinite water or lava sources before Act 7, and `pack/config/create-server.toml` sets Create's
`hosePulleyBlockThreshold` to -1, so a hose pulley never treats a lake as infinite. This thread is the one owner of
every infinite-fluid setting (agreed in the redundancy audit, #49). Wells, rain collectors and draining rivers are
Exile Core's (#16). Streams and lakes are plain water too ([Water](#water)).

**Climate and soil.** Exile Core owns them (#21): temperature and rainfall from biome, altitude, season (Serene
Seasons) and pollution. World generation's part is that every biome Terralith adds gets a climate row; the ore and
climate tables share one biome list so nothing is missing (#21 carries the list).

## Water

(#1578) Ian, 2026-12-01: "I'd like all bodies of water to ultimately connect and flow out into the boundary sea, though streams
are allowed to go underground, or whatever to do this", then "rework streams reflowing into this system". Exile
Wilderness plans the overworld's water as one drainage system (`world/drainage/`, the pure core in `geo/drainage/`
with JUnit tests; data in `data/exile_wilderness/drainage/overworld.json`). It took Streams Reflowing's place: that
mod planned streams one 768-block watershed at a time, so nothing tied its lakes and dead ends to the sea, and its code
is closed (ARR, obfuscated), so this one is written from its public description, not its code.

- **The plan.** As soon as every level is made and wired (just before the spawn area is prepared; or on the first chunk
  that asks, if anything asks sooner), the whole disc is read from the terrain noise on a 32-block grid, on all but
  two cores, and cached in the level (`exile_wilderness_drainage`), so only a world's first start pays; a chunk that
  wants its water waits. Each thread reads with its own column-cached copy of the router (`world/noise/ColumnReads`:
  what is marked `flat_cache` once per 4x4 column at y = 0, as chunk fill takes it; `cache_2d` once per column; a shared
  holder once per point), and the loading screen counts its cells off (`WorldPrep`, below). Reading a `flat_cache` at
  the height being tried instead is further off wherever one hides a y (Tectonic's mountain ridges, a noise with
  `y_scale` 1): on BC2027, `/exile_wilderness drainage bench` found 187 of 1,500 heights different, and over 300 cells
  the plain read 2.3 blocks from the real ground on average (97 at worst) against the cached read's 0.8 (17 at worst,
  0.7 low on average), at a fortieth of the time. The ground is found from the full final density (a coarse scan of
  the smooth density, then its value on the noise cells' corners, with the top block where the line between two
  corners crosses zero, as chunk fill interpolates a cell; #1619: bisecting the point density read about a block low):
  the smooth density alone, which vanilla's aquifers read, strayed 16 blocks on average and 70 at worst from this
  pack's ground (Tectonic, the Boundary Seas' coast), leaving streams in the air or buried. A cell's ground is the
  lowest of a 3 x 3 square of columns over it (the centre read the long way, the rest searched from it), so in jagged
  peaks the plan stands water where the land's hollows are, not on a column that happened to land on a crag (#1620).
  Rain is the climate's humidity (at the centre).
  A priority-flood from the sea past the land's circle gives every cell the water top it would stand at with every
  basin filled, and the neighbour toward the sea over the lowest pass. Every cell drains to the sea that way.
- **Streams.** Rain gathers downstream (less in dry climates, `dry_floor`); a cell carrying `stream_area` (8) cells of
  it has a stream (12 until 1 Dec, about 350 km of them on seed 2027's disc; lowered so the network is as dense as
  Streams Reflowing's, most small valleys carrying one). Width grows with the square root of what it carries over
  `width_area` (8, kept equal to `stream_area` so only a headwater is a creek): about 4 blocks at its head, 8 once it
  carries 40 cells, 18 for a river (200 cells), 32 at the widest, from about 670 cells (Ian, 2 Dec: "Streams and rivers
  should be generally wider please; 4 blocks wide ain't nothing. (though small creeks can be that small)"; before,
  1 Dec: "streams should be wider", then "still very unimpressive rivers compared to the streams mod"). A river runs up
  to five deep. Width is laid when a chunk carves, so change it before a world is started, or old and new land meet
  at a seam. It never rises downstream.
- **Course** (`Reach`, `TerrainLattice`). The plan's cells only say where water goes; between them each stretch is
  fitted to the land, the way the water would find it. The ground is read on an 8-block lattice from the terrain
  noise (each node searched from its neighbour's answer, a handful of density readings where the land is smooth;
  tiles of 64 blocks kept in a bounded cache). A stream runs from the midpoint it shares with each cell flowing in to
  its cell's node, and on to the midpoint it shares with the next: each stretch takes the cheapest way through the
  low ground of a corridor around the straight line (Dijkstra on a 2-block grid, high ground and straying both
  costing), smoothed, then winds from side to side (about 3 blocks either way at a head, up to 6; wavelength 26
  blocks and longer for wider water; less on steep runs; never up the valley's side; `bow` scales it). Its water top
  follows the ground along the path: level with it (flush with the land), stepping down where the ground does,
  never rising, kept between the levels its ends are given and ramped into the lower one at no more than a block
  in two; where the ground rises ahead it cuts through. Where the lattice's ground falls faster than a block in four
  it is read for itself along the path, 4 blocks either side (the lattice blurs a cliff into an 8-block ramp, so a
  stream used to step down a notch it cut in the cliff's top): the water holds to the lip and falls from it. Where stretches meet, the water stands as high as the
  ground there, held between the plan's levels for the cells either side, so both agree. The width wanders a
  quarter about its trend and narrows to 0.6 down steep runs; the bed is U-shaped (deepest mid-stream, a block at
  the edges), and a fall of two or more digs a plunge pool up to three deeper below it, half as wide again as the
  stream under a fall of three or more. Every column still depends
  only on the plan, the seed and the terrain noise, so neighbouring chunks carve the same stream.
- **Running water** (`StreamWaterBlock`, `StreamFlowMixin`). A stream's water is running water: the same water (a
  source a bucket takes, plain water where it spreads) whose block keeps one of sixteen headings, the way the plan
  runs there. A mixin on `FlowingFluid.getFlow` hands that heading back, so the renderer draws the flowing texture
  turned downstream, and vanilla's own fluid push carries what floats: on the #1579 boot a dropped stick ran 41 blocks
  down a brook in 12 seconds. Sodium asks the same call but has not been looked at in the pack (#1579). A boat is
  pushed the same way; at 4 blocks a brook has room for one, though none has yet been seen afloat on one (#1579).
  Where it steps down a block, the upper water spills over the lower as a sheet of flowing water thinning a level a
  block, so the surface slopes down the step over seven blocks; a step of two or more falls as a curtain to the
  lower water (`Spill`). Each sheet block holds the amount vanilla's spreading would give it and flowing water over
  water never spreads, so none of it moves when the chunk wakes; sheets are worked out over the painted plan, so a
  spill across a chunk edge matches. A sheet keeps the stream's heading too; a curtain keeps vanilla's downward
  pull. A stream stands at its planned top over ground a block or two lower, on low levees; where the ground falls
  further, it falls in. Lakes stay still. This is the look Streams Reflowing gave (judged from its gallery and its
  config's descriptions, never its code).

  On the client it is alive (`client/stream`: `StreamEffects`, `FloatingParticle`, `SprayParticle`; our own sprites,
  drawn by vanilla's rules in `tools/textures/stream_particles.py`). Where water falls, foam spreads on the pool and breaks up as it rides a few blocks down,
  and spray is thrown up, more of both the taller the fall, with a little spray off the lip. Bubbles and flecks of
  froth ride the surface along the heading. Now and then a leaf (tinted by the foliage there, a quarter of them
  withered) or a twig floats down for 10 to 18 seconds, six times as often under trees, and is gone at a drop. A
  source murmurs (water's ambient sound, 1 sample in 64; vanilla already does this for flowing water) and a fall
  roars: the same sound, deeper and carrying further the taller it is (16 blocks, plus 2.4 for each block of fall up
  to 16), with a higher hiss over it. All of it rides vanilla's random sampling of blocks around the player
  (`animateTick`) on low odds per sample: a bubble 1 in 4, a lip check 1 in 2, a fall's foot 1 in 3 (its roar 1 in 3
  of those), debris 1 in 48. Floating things read the water under them every 4 ticks and never collide. Caps (vanilla
  `ParticleGroup`s): 64 foam, 64 spray, 96 bubbles, 24 leaves and twigs. Particles: Minimal shows none and Decreased
  halves the odds; sounds play at any setting.
- **Valley sides** (`Reach.rise`, `Channel.Columns.shapeBanks`, `Banks`). The land out to 12 blocks beyond the water
  takes its shape from the nearest stretch of it (each stream column's nearest reach sample handed out across the
  painted box in two raster passes: 25 microseconds a box, where stamping a 12-block skirt round every sample cost
  1.2 ms): on a straight run the side may stand about a block over the water for each block out (0.85 to
  1.45, wandering from place to place so it reads as earth, not stairs); through a bend the outside is a cut bank up
  to two and a half times as steep, and the inside a floodplain level with the water, as wide as the stream's
  half-width and a block more, before it rises gently. Ground over that is cut down to it, at most `tunnel_cover` (8) blocks by the water and
  less further out, nothing at 12, so the cut meets the untouched land without a step and higher ground stands over
  it as a gorge's wall; ground already lower is left as the terrain made it. Never under a tree, into anything
  built, or where it would let a pond out. The cross-section is the one delvr's MIT-licensed Streams gives its
  rivers (a reach sloping two a block on a meander's outside and lying flat for several blocks on its inside), read
  from its source (github.com/delvr/Farseek-Mods); before 1 Dec's second look, only ground steeper than one to two
  blocks a block was cut, five blocks out, so a stream ran in a ditch.
- **Shores** (`Shores`). Along wide, slow reaches (five blocks and more, no step near) gravel and sand bars grow in
  from a bank in places and islands stand mid-stream, the biggest crowned with grass, always with water running
  between; at a low waterline the bank turns to gravel or
  coarse dirt in patches; bare dirt from a levee or a cut grows grass again; the banks carry short and tall grass and
  ferns, sugar cane where it's warm; lily pads float on slow wide water and seagrass grows in pools three deep.
  Never on a spill; nothing on frozen ground.
- **Lakes.** A basin holds a lake when a stream runs into it, or when it is at least `lake_depth` deep and `lake_cells`
  across. A lake stands at its brim and spills out over its lowest pass, unless that is more than `lake_max_depth`
  over its floor or would cover more than `lake_max_cells`; then it stands lower and drains under its rim. Either
  way it drains out at one outlet, and the dry ground of its basin runs down into it (`LakeOutlets`, #1625; before,
  a lake below its brim poured out as a sheet of parallel streams, one per cell on its spill side). The outlet's way
  keeps the flood's route all the way to the next lake or the sea: kept only to the basin's edge, a way that stepped
  out over a rim cell and back in looped, and seed 2027's plan failed outright (#1579; `LakeOutletsTest`).
  Sea-level water shut in by land (an inland pool, a stranded stretch of river) stays at sea level and drains under
  the land at that level.
- **Lake shores** (`Channel.lakeAt`, `LakeShores`). Ian, 2026-12-04, of a lake cut square and walled off above a ravine: "your
  bodies of water have straight edges and are shit". A lake is no longer its cells' 32-block squares: each column
  blends its four nearest cells (lake 1, dry 0) at a point the seed wanders up to 0.3 of a cell, and is lake from a
  blend of 0.35, so corners round, edges meander and the footprint reaches a little past the cells; mostly the shore
  is where the ground rises over the water. Where the land past the footprint is lower than the water, it rises to
  meet it as a sloped rim (`LakeShores`): the column beside the water level with its top, each block out one to two lower
  (noise picks the slope), out to 6 blocks and at most 40 blocks of fill, with its own surface block on top. A lake's
  seal now runs down to the ground (64 at most) instead of hanging 8 blocks. Laid when a chunk carves, so lakes
  already generated keep their squares.
- **Underground.** Where a stream's planned top is more than `tunnel_cover` (8; 5 until 1 Dec's second look) blocks
  below the ground it runs in a tunnel with `headroom` of air; less than that, the ground is cut open over it, a
  gorge where it is deep. It comes out where the land falls
  below its level again, as a spring in a hillside.
- **Carving** (`DrainageFeature`, last of the top-layer step in every overworld biome; `Carve`). Each chunk carves its
  own columns from the plan, so neighbours agree across their edge whichever generates first. Reaches are Bezier
  curves through jittered cell nodes, bowed a little. Under standing water a stream only deepens the bed; open beds are
  gravel, sand on sand, clay in patches. Water is never left against open air, a cave or lava off the plan: those are
  sealed with the local ground, a low levee down to the ground under it. Where a stream steps down, the upper water is
  set to flow, so the step falls. Frozen biomes freeze it. A column holding anything built is left alone.
- **Rivers** (`Rivers`, `geo/drainage/RiverHeading`). Ian, 2 Dec: "Rivers should ideally have flows". The top two
  blocks of a river biome's sea-level water are laid as running water too, so a river shows the flowing texture, has the
  streams' bubbles and leaves, and carries a boat someone steers (#1581). Downstream is the way the land drains there
  (`Channel.drift`, the four nearest cells blended), bent within about 70 degrees to the heading with the most open
  water ahead, so it follows the river's own bends. Only the top two, because vanilla's fish and squid spawn only under
  plain water. Laid as chunks are made, so older chunks keep their plain rivers.
- **Currents** (`Currents`). Streams and the top of rivers carry what floats in them by their running water. A river's
  deeper water, and all of it in older chunks, is plain, so there items, mobs, an empty boat and a swimming player are
  pushed the way the land drains, at `current`. Fish and squid hold; lakes are still.
- **Names** (`geo/drainage/Watercourses`, `geo/PlannedWater`). Each stream's course is named, from its source to
  where it ends (the sea, a lake, or the bigger stream it joins; at a fork the branch that gathers the most rain keeps
  the course), and each lake the carving floods. A course that has gathered `river_area` (200) cells of rain by its
  end is a river (River Ash, the Ashbourne), the rest streams (the Ashbrook, Ash Beck, the Ash Burn), lakes as before
  (Ashmere): voices.json's `stream`, `river` and `lake` forms in the voice of the ring where the course ends. The place
  index asks the plan first (arrival toasts, the location tag, map labels, the gazetteer, `/exile_wilderness places`),
  then traces river biomes as before; a village by a brook takes its name from the brook when no river is near.
  Discovery XP counts streams (`stream`, weight 0.25).
- **Springs stay off.** Vanilla's water and lava springs are no-ops (`data/minecraft/worldgen/configured_feature/
  spring_*.json`, moved from Streams Reflowing's data pack): fluids stay finite.
- **Looking at it.** `/exile_wilderness drainage` gives the counts; `here` the cell you stand on (catchment, water,
  how far to the sea, the water's name, and the water laid below you with its heading); `nearest
  lake|stream|tunnel|sealed [tp|above]` the closest such place, `tp` to go and look at it, `above` to hang over it
  looking straight down, over mid-channel rather than the bank. The log reports how long the reading took and how far it strays from the ground. The Exile
  Lens tour `drainage` visits each kind in every ring; `drainage-look` looks down on a stream in each ring and drops a
  boat and a stick on one to watch them drift (`./gradlew :exile-wilderness:jar :exile-lens:runClient
  -PlensTour=drainage-look`).
- **Measured** (#1579, seed 2027, this Mac): the first start reads the plan in 58 to 106 s, as busy as the machine is
  (#1619), and solves it in 0.2 s; the reading is 0.8 blocks off the ground on average, 5 at worst. 10,579 stream
  cells (about 340 km) in about 1,270 courses (65 of them rivers), 738 lakes over 8 km² (307 drain underground),
  15,557 wet cells, 1,038 of them under ground.
- **Water life.** Streams and lakes lie in land biomes, so open water there borrows a river biome's fish
  (`WaterLife`, `SurfaceWater`, `SurfaceWaterFishMixin`; docs/progression/families/fishing.md, "Planned water").
- **Pools from the plan** (#1580, #1582). The microbiome pools stand on the plan's water, not by chance:
  `exile_wilderness:plan_water` (`PlanWaterPlacement`) puts a spring head a few blocks up the slope from each
  headwater, so a named stream rises at its foot (a warm spring on it in one cold source in six past the Settling),
  and a kettle pond or crater lake at the middle of each small named lake, as its bed and rim. With no plan they don't
  place. Check one with `/exile_wilderness drainage here`.
- **Not yet.** Streams have no river biome of their own for land spawns by water (ducks, frogs); the
  first read is slow (#1619); a planned lake that would carve fewer than two ground-lattice nodes (8 x 8 columns each)
  under its top gets no name (`Watercourses.CARVED_NODES`, #1620), and a planned body is only announced where there
  is water at hand.

## Lava

Ian, 2026-12-07: "I'd love it if you added lava streams for volcanoes or other accents as you need". Lava streams ride
the water's plan (`geo/drainage/LavaPlan`, `LavaChannel`, `world/drainage/Lava`, `LavaCarve`; data in
`data/exile_wilderness/drainage/lava.json`; JUnit `LavaPlanTest`).

- **Vents.** A cell of the drainage grid that no neighbour stands over, at least `vent_rise` (40) blocks above the sea,
  whose ground is in a `#exile_wilderness:lava_vents` biome (Terralith's volcanic peaks, volcanic crater and caldera,
  all in the Outlands), holds a vent `vent_chance` (0.7) of the time, highest first, no two within `vent_spacing` (4)
  cells. The tag is the hook for other accents: a biome added to it grows vents on its summits.
- **Flows.** Each vent sends up to `flows` (3) flows down its steepest flanks, each at least two of the eight headings
  from the others, then down the water's own way to the sea. Lava never climbs. A flow ends **quenched** where the
  next cell holds water (a stream, lake or the sea), **joined** where it runs into another flow no higher than it, or
  **cooled** after `min_cells` to `max_cells` (4 to 12) cells or where the way ahead climbs.
- **Course.** Node to node through its cells as the streams' `Reach`es (low ground, winding at `wind` 0.5 of a
  stream's swing, stepping down with the land), `min_half_width` 1.2 at the vent widening to 3.2 over `spread` 6 cells,
  at most `depth` 2 deep on a basalt bed with magma in patches. More than `tunnel_cover` of ground over it makes a lava
  tube with the streams' headroom. It is running lava (`StreamLavaBlock`: plain lava with the streams' sixteen
  headings, drawn flowing downhill by `StreamFlowMixin`); where it steps down a block it spills as sheets of 6, 4 and
  2 (lava thins two a block; `SpillPlan.of(cols, 2)`), and a taller step falls as a curtain, so nothing moves when the
  chunk wakes. Finite, as every fluid here: a bucket empties it for good.
- **Front.** Past its last node a flow's front is a tongue (most of the way toward the water that quenched it, half way
  toward the cell it cooled short of) or a lobe running straight on: two blocks of crust, basalt with blackstone and
  smooth basalt in patches, obsidian toward water, lumpy. Lava never touches water: a lava column with planned water
  in it or beside it is crust instead, and any water or air beside the lava is sealed (obsidian against water).
- **Scorch.** Within `scorch` (4) blocks of the lava, trees and plants are burnt off (lava sets fire to what grows
  near it), snow melts, the brink is basalt and dirt past it coarse dirt.
- **Not yet** ([#2728](https://github.com/cybersicilian/exilecraft/issues/2728)): no boot has looked at it; the log line "Lava: N vents send N flows" says how many there are.


## Ores: one table, keyed to the acts

This table and `datapacks/exile-ores` are the one source for ore placement (the pack plan points here, #49).
`datapacks/exile-ores` is the only thing that places ore. It removes vanilla's ore features from every Overworld
biome and adds its own, one per row below. Mods' own ore generation is switched off (Create's by data-pack override,
the rest by config as each mod joins in #4). `datapacks/tools/check_ores.py` fails if any ore block is placed twice
or if a vanilla ore feature is still active. Numbers are first drafts, to tune on the tour.

**Rich deposits (#1271).** Beside the plain veins, `exile_ores:deposit_<ore>` (Exile Wilderness's
`exile_wilderness:deposit` feature) puts 4-6 veins of an ore together at its own depths, one chunk in 64 per ore over
the whole map (held to its own rocks, below, and tried that much oftener there), only in the Frontier ring or beyond (or the ore's own act ring if farther), under a tell on the ground: a host-rock boulder
with the ore showing through. They are what a Satiscraftory miner is worth placing on (its throughput is the ore it
scans under it); `check_datapacks.py` fails a deposit held nearer spawn. Resource Nodes, which made nodes of ore blocks,
was cut (Ian, 2026-11-30).

Which chunk a deposit is tried in comes from the seed-time ore plan (#1674, `exile_wilderness:ore_plan`, `OrePlan`):
the same one-in-N odds as a rarity filter, rolled from the world seed, the ore and the chunk, so the realm history can
list a region's ore bodies (`geo/OreBodies`) before any chunk generates and the deposits stand where it read them.
Six landforms are placed by the same plan (`"reads_as"`, `"globe": true`: sinkhole, sea cave, painted shelter, cinder
cone, fumarole field, mud pots), so the history reads them as cave mouths and volcanic ground
(`docs/lore-generation.md` § Seed-time sources).

**Ore geodes (2026-12-09).** Ian: "let's have ore geodes and make ores look nicer; to help make things more
aesthetic". Five metals have a geode of their own, vanilla's geode feature (`exile_ores:geode_<metal>`,
`GEODES` in `datapacks/tools/gen_ores.py`) at the metal's depths, one chunk in 64 for each. The crust is smooth basalt
over calcite, as the amethyst geode's, so a crust in a cave wall reads as a geode; the lining and crystals say which
metal (Exile Wilderness's blocks, `WildOres.GEODES`, drawn in `tools/textures/designs_ores.py`):

| Metal | Act | Height | Lining (druse) | Crystals | Crystals break into |
|---|---|---|---|---|---|
| Iron | 1 | -24 to 56 | Hematite druse (kidney ore) | Hematite rose | 1-2 raw iron |
| Copper | 0 | -16 to 80 | Malachite druse (banded) | Native copper | 1-2 raw copper |
| Gold | 2 | -56 to 16 | Gold quartz druse | Wire gold | 1-2 raw gold |
| Tin | 1 | -8 to 64 | Cassiterite druse | Cassiterite cluster | 1-2 cassiterite dust |
| Zinc | 1 | -16 to 48 | Smithsonite druse | Sphalerite cluster | 1-2 raw zinc |

Crystals grow only beside the few lining blocks of the alternate layer (as amethyst grows off budding blocks), and
nothing regrows, so a geode gives a handful of raw ore and a wall of building stone: a find for a player with a pick,
not a mine. Deposits stay the miners' road. Fortune adds to a crystal; Silk Touch keeps it whole as decor. The druse
mines to itself (the metal's own tool tier). Amethyst geodes are vanilla's, unchanged.

**How ores look (2026-12-09, redrawn 2026-12-10).** Every placed ore is drawn as its real mineral, one overlay per ore on a clear ground
(`designs_ores.py`), in vanilla's ore grammar (`ore_grains.py`): six to nine small rounded grains spread evenly, lit
from the top-left inside each grain and sunk by its own dark lower rim, with no outline or cast shadow, so it sits in
any host rock. The first pass (big stamped shapes with a shadow) read as stickers in game. The mineral shows in the
colour and a companion speckled through the grains: coal in bedded lenses, iron as siderite with rust, copper with
malachite patina, gold with quartz, redstone as cinnabar, lapis with pyrite, diamond and emerald (upright prisms) with
glints, zinc as amber sphalerite, nickel as bronze pentlandite with pyrrhotite, Nether quartz and Nether gold as small
grains in netherrack. Seamless Ores
already draws each ore as host rock plus `seamlessores:block/<ore>_overlay`, so the one overlay restyles the ore in
every country rock; `tools/textures/ore_models.py` gives the base blocks (stone, deepslate and netherrack ores,
Create's zinc and Oritech's nickel, read from the ore table) the same two layers. Both are in Exile Core's `ore_look`
top pack, above every mod whatever the load order. Echo-bearing deepslate keeps its own full texture.
Seamless has no host variants for our tin stone, so it wears a cassiterite overlay too and has its own granite, diorite and andesite blocks, placed by the ore pack's host targets (`gen_ores.py` HOSTED, [#3129](https://github.com/cybersicilian/exilecraft/issues/3129)). Not yet seen in a client: [#3128](https://github.com/cybersicilian/exilecraft/issues/3128).

| Ore | Act | Height (blocks) | Vein size | Veins per chunk | Why there |
|---|---|---|---|---|---|
| Coal | 0 | 0 to 192, peak 96 | 17 | 18 | Fuel for the first fires and boilers; burning it pollutes |
| Copper | 0 | -16 to 112, peak 48 | 14 | 12 | The first metal: Create's andesite tier, the first Tinkers parts |
| Iron | 1 | -24 to 72, peak 24 | 9 | 10 | Create's brass tier, the smeltery's first casts |
| Zinc (Create) | 1 | -16 to 64, peak 24 | 9 | 6 | Brass. Placed only when Create is loaded |
| Redstone | 1 | -64 to 16, peak -32 | 8 | 5 | The wiring carrier (#22) |
| Tin (tin stone, cassiterite) | 1 | -16 to 80, peak 32; deepslate tin stone where a vein reaches the deepslate | 9 | 7 | Bronze. Exile Wilderness's blocks (#7, #1826); breaks into cassiterite dust, smelted to tin |
| Gold | 2 | -64 to 32, peak -16 | 9 | 4 | Shardglass parts and Resonance contacts |
| Silver (Immersive Engineering) | 2 | -48 to 40, peak -4 | 7 | 3 | Mirrors and wards, undead bane. Silver glance; IE's ore and raw silver, its own placement off (Ian, 2026-12-13, #1826). The cupel still parts silver from lead (#1125). Rich deposits in andesite and limestone country |
| Lapis | 3 | -64 to 32, peak -16 | 7 | 2 | Pigment and first multiblock lenses |
| Diamond | 6 | -64 to -40, deepslate only | 8 | 3 | The Deep Dark rung: echo resonators and enchanting tiers |
| Emerald | none | not placed | | | Emeralds leave the pack with emerald trading |
| Nether quartz | 4 | Nether, 10 to 117, in netherrack | 14 | 16 | The Nether's first find; vanilla's numbers (#41) |
| Nether gold | 4 | Nether, 10 to 117, in netherrack | 10 | 10 | Gold nuggets on the way in (#41) |
| Cobalt (Neo Tinkers) | 5 | Nether, 8 to 118, in netherrack | 5 | 6 | The first Nether-side Tinkers metal; Tinkers' own generation is off (#41) |
| Ancient debris | 5 | Nether, 8 to 24, any Nether stone, never exposed to air | 3 | 2 | Deep Nether, an Act 5 pick (#41) |
| Echo-bearing deepslate (Exile Wilderness) | 6 | -64 to -32, deepslate only | 5 | 2 | Echo shards mined, not only looted: the Hushed rung (#782) |
| Enderite-bearing end stone (Exile Wilderness) | 8 | outer End (not the main island), whole height, end stone only, half of air-exposed blocks discarded | 4 | 16 | Enderite, the Act 8 gear metal: Displace heads (#1073) |
| Monazite (Electrodynamics' thorium ore) | 8 | -40 to 24, stone and deepslate | 4 | one chunk in 6 | Thorium, the breeding fuel. The rarest Overworld ore: thorium's common road is the uranium leach's byproduct (Ian, 2026-12-13, #2782). Breaks into monazite sand, leached to thorianite |

Rubber trees (#7) are Exile Wilderness's: a straight jungle tree of rubber logs under jungle leaves, one in three
jungle chunks (`tools/gen_rubber.py`). A wild log weeps latex; a bowl held to it takes a Bowl of Latex (Act 0), and it
weeps again in a few minutes. There is no sapling, so rubber stays wild.

Not yet placed, each waiting on a decision elsewhere: lead (galena, Act 2, which mod supplies it once AlmostUnified
picks one item per metal, #4), Verdigris ore and Shardglass (Frontier's
biomes, rows owed to this pack), End and space ores (Act 8 to 9). In the Nether, the ore pack removes vanilla's six
Nether ore features from every Nether biome (Incendium's biomes list them too, in `underground_decoration`) and places
the four rows above in their place. Vanilla's giant copper and iron veins come from the terrain noise rather than features; they stay, since they
are Act 0 and 1 metals in big veins, which is what the table wants anyway.

Later acts, from the pack plan's old ore table (kept here so there is one source): the Nether gives cobalt and the
Nether alloys (Acts 4 to 7, #41); deepslate gives echo-bearing deepslate (Act 6, placed above); the End and space give
ores only the End and CelesTech's asteroid rockets return (Act 8); second-wave hangars drop engine bronze, gunmetal and
drill carbide as boss and hangar loot only (Act 9); each Reach has one exotic found only there (spring steel, kiln
glass, charged copper, starlit crystal; Act 10); and the maps and bosses give exotic materials that never generate in
the world. Create: Ore Excavation's endless veins and the asteroid rockets mine only their own rung's metals.

**Geothermal vents (#1118).** Exile Core's `exile_core:geothermal_vent`, Satisfactory's geyser as a site: a glowing
fissure set into the floor that breathes steam, can't be broken, pushed or carried, and drops nothing. Placed by
`data/exile_core/worldgen` (`simple_block`, scanning down from air onto `#exile_core:geothermal_vent_ground`, Nether stone
or deepslate and sculk, never a structure's bricks) in `underground_decoration`:

| Where | Rarity | Tries | Height | Ring |
| --- | --- | --- | --- | --- |
| Every Nether biome (`#minecraft:is_nether`) | 1 chunk in 16 | 4 | 8 above the floor to 16 below the roof | none (the Nether has no rings) |
| The deep dark (`minecraft:deep_dark`) | 1 chunk in 4 | 4 | -60 to 0 | Outlands (Act 7) out |

A vent does nothing alone: the Act 7 vent cap (nickel, engineering bench) set on it heats a Create boiler with no fuel,
so Nether vents seen from Act 4 are a promise, like the deep diamond below.

Mining tier still gates use: a Tinkers tool mines its own act's tier and below (design bible, content spec), so a
deep diamond seen early is only a promise.

### Country rock

The stone under a region is one kind (#1775), so its cliffs, riverbeds and boulders match. Each ecoregion (the 640-block
clumps the biomes share, `RingCells.ecoregionOf`) draws a rock by weight from `country_rock` in Exile Wilderness's
`rings/overworld.json`. `exile_wilderness:country_rock` (`world/rock/CountryRockFeature`, the first generation step, so
structures and ores come after) turns plain stone to it from about y 32 up. Below that stone and deepslate stay, so
cobble and the deep ores do too. A rock whose mod isn't loaded leaves its regions plain stone. Every rock is in
`#minecraft:base_stone_overworld` and `#minecraft:stone_ore_replaceables` (`everyCountryRockTakesOre`), so every plain
vein forms in all of them; only the rich deposits are held to rocks (`DEPOSIT_ROCKS` in `datapacks/tools/gen_ores.py`).
Vanilla's upper granite, diorite and andesite blobs are removed. Against land generated before it (world update 2) the
rock frays into the old stone over 11 blocks; a chunk already whole is never changed.

| Rock | Weight of 22 | Rich deposits | Gems whose home is that rock |
|---|---|---|---|
| Stone | 2 | Coal, iron | Rock Crystal, Pyrite (any stone) |
| Granite | 3 | Tin, gold | Spessartine, Smoky Quartz, Tourmaline (Heathmoor tors); Moonstone (Fogwood coast); Heliodor, Morganite, Cat's Eye, Kunzite (pegmatites) |
| Diorite | 2 | Copper, gold, nickel | none |
| Andesite | 2 | Copper, redstone, silver | none |
| Tuff | 2 | Redstone, diamond | none |
| Smooth basalt | 2 | Iron, nickel, diamond | Sunstone (cinder cones); Fire Opal, Peridot (the Nether's basalt deltas) |
| Sandstone | 2 | Coal, copper, lead | Ammolite (sandstone fossils) |
| Limestone (Create) | 3 | Zinc, lead, silver, lapis | Amazonite (Sinkwater Karst); Fluorite (Chalk Downs veins) |
| Shale (Quark) | 2 | Coal, zinc | Jet (coal's heart) |
| Cragstone (Blooming Nature) | 2 | Iron, gold, lapis | none |

Gem homes are biomes and sites (`docs/progression/gems.json`) and don't move with the country rock: the last column says
which gems belong to a rock of that kind, not that every region of it has them. Deposits are drawn by the region's rock
even in old land, where the stone above is still plain.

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
| Desert pyramid, deep (#1196) | **Star Tomb**: a pyramid over a winding stair of the pack's traps (darts, a warding eye, an iron-trapdoor pit, fire darts) down to a buried star muffled in wool | Artificer | Frontier (3), steered to deserts and the Stormglass Erg | Traps with tells; the chamber is sealed and opens by the star chart (three stars in the hall's ceiling, the fallen one amethyst; three levers and hatches at the stair's foot, #3429); four chests, one always holding a movement accessory and a Spirit Orb (`chests/star_tomb_chamber`); a second way in: the dead Hollowed robbers' shaft from the west face's first ledge (a black banner and spoil mark it) to the fourth flight, past three traps, their skulls lying at the fire run (#3454) | Built, uncompiled |
| Igloo | **Trapper's Lodge**: a sunk log cabin with a cold cellar | Settler | Hardlands (5) | Igloo chest in the cellar; the trapper's journal | Built |
| Jungle temple | **Overgrown Reliquary**: an Artificer tomb the jungle took | Artificer | Frontier (3), steered to jungles | A dart passage (trap faces and a skull on the plates are the tell); a lever puzzle, the order's mark over the true lever, a floor dart under each false one; the vault's two jungle-temple chests | Built, uncompiled |
| Woodland mansion | **Hollowed Hall**: a dark-oak manor with a shuttered gallery | Hollowed | Settling to Frontier (2) | Evokers and vindicators; mansion chests; the creed of the Hollow Star | Built |
| Trail ruins | **Ash-Buried Village**: four houses and a tower under ash, roofs showing | Settler | Frontier (3), steered to trail-ruin biomes | Suspicious gravel on the trail ruins' tables; a ladder down the tower | Built, uncompiled |
| Shipwrecks | **Foundered Barge**: a settlers' barge sunk at the coast, mast fallen across it | Settler | Settling (1) outward, shipwreck biomes | Supply barrel, map and strongbox chests | Built, uncompiled |
| Ocean ruins | **Drowned Quarter**: three broken Artificer houses on the sea floor | Artificer | Settling (1) outward, ocean-ruin biomes | Suspicious gravel (cold or warm table), two chests, two drowned | Built, uncompiled |
| Buried treasure | **Smuggler's Cache**: a strongroom under a beach, a cairn with a lantern over it | Settler | Settling (1) outward, beaches | The buried treasure chest; a find, not announced | Built, uncompiled |
| Monument | **Drowned Resonator**: an Artificer hall of prismarine on the deep sea floor round a resonator column banded in copper | Artificer | Hardlands (5), deep oceans | Guardians (spawn overrides), three elder guardians, eight gold blocks sealed under the floor, a sponge room; no chests, as vanilla's | Built, uncompiled |
| Trial chambers | Folded into the delves: the rising (#3155) | | Frontier (3; ominous 5) | Waves, a key each, a vault, in the delve | Set off (Ian, 2026-12-10); no landmark of its own |
| Stronghold | Sealed Gate | Artificer | Hardlands (portal at 8) | The End portal: a gatehouse over a newel stair to a vault with twelve frames round a lava well, the stronghold's corridor and library chests, the order's record, silverfish in the walls. Three in the Hardlands; eyes of ender fly to the nearest (LandmarkLocate). Strongholds are gone (Ian, 2026-12-01: "Ditch strongholds"; YUNG's Better Strongholds cut). Its guardian (a boss arena; the frames take eyes once it falls, replacing the Wither flag; Ian, 2026-11-29) is still to come; the frames' lock is built (`SealedGateLock`, #1543) and waits for the Wither until a guardian is named in `#exile_frontier:sealed_gate_guardians` | Built (guardian planned) |
| Ancient city | **Hushed City**: deepslate houses round an empty plaza in a cavern it carves for itself at y -40 (the structure's `floor_y`) | Artificer | Hardlands (6), the deep dark | The plaza is the Warden's arena (#2292, the bosses' bell); on its north the listening frame, a closed ring of reinforced deepslate the Sift is sung open in, its eight sonorous consoles in a row before it (#3202); sensors and shriekers on the ways in (they summon, as vanilla's, until the bell lands); the keeper's house: a plate in the door, a dart trap in each jamb (faces showing) and a skull before it; city and ice-box chests | Built, uncompiled |
| Mineshafts | **Old Workings**: an Artificer pit head (timber frame, winch and chain) over a 24-deep shaft, four railed galleries off its foot | Artificer | every ring (1), not announced | Mineshaft chests at the gallery ends; a cave spider nest whose webs thicken for eight blocks before it | Built, uncompiled |
| Villages | Settlements | Settler | by ring | Commons towns | #131 |
| Bastion remnant | **Gilded Hold**: a Hollowed hold of blackstone shot with gold, a rampart round a keep, sited on the Nether's floor under the roof (the structure's `floor_scan`) | Hollowed | the Nether (5) | Piglins, two brutes, two hoglins in a pen; the treasure, hoglin-stable, bridge and two other bastion chests; the hoard behind a dart run (plates across the keep, a trap at each end with its face showing, a skull on the plates) | Built, uncompiled; vanilla's `nether_complexes` lists the fortress alone (with Incendium, whose placement it keeps) |
| End city | **Mooring Spire**: a purpur spire of four floors on an end-stone footing, a gangway from its roof walk to a moored ship (`world/landmark/EndBuilders`); sited on the End's islands, never over the void | Starwatch | the End (8) | Shulkers on each floor and the ship; `end_city_treasure` chests; the ship's stern holds the Lootr elytra chest (`lootr:chests/elytra`, a wing membrane, #936) | **Built** 2026-12-13, not compiled; `minecraft:end_cities` off (frequency 0) |
| Fortress | Nether kind | | Acts 4 to 7 | Wither altar | **Kept**: YUNG's Better Fortresses stays (agent default, #3431): it holds the Wither's altar (#2293), and a rebuild would only move it |

**What pointed at a vanilla structure follows its rebuild** (#157, 2026-12-15). Switching a set off leaves every
hook keyed on the old id pointing at nothing, so each moves with it: shipwreck maps lead to the Smuggler's Cache
(`#minecraft:on_treasure_maps`), eyes of ender to the Sealed Gate (`#minecraft:eye_of_ender_located`), the Delver's
charts and his captivity to the Hushed City (`#exile_frontier:delver_maps`, read by `ChartDeep` and `DelverCaptive`).
Ars Additions and Goety include the Overgrown Reliquary in their jungle temple tags. Ars Additions also includes
the Drowned Resonator in its monument tag. These optional targets in `datapacks/exile-world` preserve earlier map
destinations (#3751).

Tide's monument catches (Aquathorn, monument treasure, Battlegill) bite in the Drowned Resonator and the Wrecker at the
Foundered Barge (overrides in Exile Wilderness `data/tide` and `data/fishofthieves`); the bestiary names the rebuild as
a vanilla mob's home (`tools/progression/generators/vanilla/bestiary.json`); and a rebuild takes its original's
mob-level floor (`gen_place_bands.py` reads the ledger's `replaced_by`). Each list keeps the vanilla id too, so the
mods still work without Exile Wilderness. Still keyed on vanilla ids with no rebuild to point at: Tide's Windbass and
trial-chamber treasure (trial chambers live on only in the delves), and modded mobs that spawn by their own mod's hook
on a vanilla structure (Goety's vizier and necromancer, Bok's Butterflies' peacemakers): #3527.

**Cultures.** Artificer (the old order who built the Foundry), Starwatch (the astronomers), Settler (the survivors)
and **Hollowed**, the raiders. Vanilla's illagers are the Hollowed, who serve the Hollow Star, the pack's last enemy.
Their watchtowers, halls and forts all carry that one thread. Each culture names its people in its own tongue (docs/naming.md).

**Other mods' structures** keep their buildings and join ours (#158). Boss lairs and ruins from Cataclysm, Mowzie's,
Iron's Spellbooks, Apotheosis, Incendium and Create: LTAB, plus the vanilla and YUNG's structures not yet rebuilt (only the fortress now), are
on `data/exile_wilderness/landmarks/adopted.json`. Each gets a generated name in a culture, the same discovery title and
the same map record. The tour then checks every one against the palette. One that clashes gets a processor list
(block swaps) or is cut, and each one moves into its act's ring. The YUNG's jars leave the roster as their rebuilds
pass the tour. Twilight Forest keeps its own names, because it is its own world.
Cut so far for clashing rather than restyled: Bok's Butterflies' lone grave of the Butterfly Lovers (a plain sign
with real-world names, and a grave the cold camps already make; 2026-12-11, DESIGN-CALLS).

**Walled places (Ian, 2026-12-17: "Areas inside of walls from structure generation, of course, should also count as locations").**
Any other structure counts too, once a player stands within its walls: `WalledPlaces` draws a plan of what stands at head
height and `geo/Enclosure` asks whether the ground is closed in (openings up to 4 wide are gates, 40 blocks of ground at
least, 60% of the bounds built and not natural). `landmarks/walled.json` picks the sort of name from the words in the
structure's id. The name is kept in the register of place names, so the Ledger, the map and the Chronicle all use it.

**Loot by place** (2026-11-29). Every structure's chests, brushable blocks, pots and spawner rewards roll the act of
where they stand: in the overworld the ring the chest is in (the `exile_wilderness:ring` loot condition picks the
ring's copy of the pools), in another dimension that dimension's act, with the structure's own tier held inside that
range. One tool writes them all: `python3 tools/progression/structure_loot.py` (data in `structure_loot.json`, the
calls in docs/progression/DESIGN-CALLS.md "structure loot by place"). Rerun it after adding a structure mod.

**Held to the rings** (#618). The ring filter works through biomes, and oceans and caves pass it, so a structure that
lives in them would start in every ring, by spawn too. `data/exile_wilderness/rings/structures.json` gives such a
structure its minimum ring, and `RingStructures` (a `tryGenerateStructure` hook, like Frontier's Foundry clearing)
refuses a start whose cell lies inside it. Held today: D&T's Trident Trial Monument (Hardlands) and Conduit Ruin
(Settling), Trek's Sunken City (Frontier), and the adopted story structures (#158): ancient cities and ocean
monuments, vanilla's and YUNG's (Hardlands, Acts 5 and 6), and trial chambers (Frontier, Act 3). D&T's crypt, house and deepslate camp and Trek's underwater sword stay
under every ring at Act 1. `/locate` and explorer maps skip a refused spot (#763). The `minecraft:` sets that Trek and D&T both
overwrite are held in `datapacks/exile-world`: pillager outposts at frequency 0 (the Hollowed Watch rebuilt them),
strongholds switched off (a random spread at frequency 0, so no ring positions are computed; the Sealed Gate replaces them), End cities on Nullscape's spacing 26 and separation 18, and Trek's
`stronghold_big` and four pillager outposts with no biomes.

**Artificer ruins** (ours, Acts 0 to 3): the old order's works, weathered to verdigris. They tell the story and
point the way to the centre. One family, several sizes:

| Piece | Look | Why you go |
|---|---|---|
| Relay pylons | Lines of toppled brass-and-copper pylons along ridges, all pointing toward the Foundry at (0, 0) | Navigation and lore: follow the line home. Scrap copper and brass |
| Survey posts | A collapsed hut with a cold lamp, a chart table and a Ledger page | Early loot, a Ledger page that fills in the map |
| Tuning towers | A tall broken tower with a bell frame, half buried | The Tolling Ring's lore; Act 1 materials |
| Workshop ruins | A roofless workshop with seized gearwork and a cracked kiln | Create parts, a first look at the brass tier |
| Old wells | A stone well head over a real aquifer shaft | Finite water: a well that already reaches the water table |

Relay pylons, survey posts and old wells are built (2026-11-29) as wayside kinds in code, not jigsaw templates, and
tuning towers and workshop ruins joined them (2026-12-09, #43): see "The wayside" below. Survivor camps are the
wayside's cold camps.

**Create: Let The Adventure Begin** fills the Create-flavoured gap (mills, outposts) with the same brass-and-copper
look. Its structures are checked on the tour; any that read as a different style are switched off. First pass
(2026-11-29, #40), from each template's block palette, since the tour waits for the next boot (#632): five are off
(structure set frequency 0 in `datapacks/exile-progression/data/create_ltab/`, cut rows in the bosses ledger). The
two castles are a medieval style (34,000 blocks of deepslate, spruce and stone bricks), a second architecture; the
bunker is modern and is placed in rings about 200 blocks from 0,0, inside the Wake; Juno's house is the author's joke
(green concrete); the Nether roof house sits above the bedrock ceiling. The rest stay for the tour to judge: the
biome houses and dungeons (spruce, dark oak, stone bricks and moss: the survivor look), the windmill, quarry, railroad,
ruins and snow fort, the grottos (half Create blocks, some copper), the water ruins with the oil rig, and the pillaged
works (oxidised copper shingles). Their loot is already held to the acts (bosses family).

**Dungeons and Taverns** (`nova_structures`, #569) brings taverns, firewatch towers, remnant towns, ruins, the
Hollowed's camps, hideouts and manor, keyed combat shrines, crypts and forts, and Nether and End forts. Each one sits
at the act of the earliest ring its biomes reach. The keyed and boss structures get a ring floor, a biome tag
`nova_structures:exile_ring/<name>`, so the combat shrines climb a tier per act and the stray fort and lone citadel
stand only in the Hardlands. Its villages, wells, mangrove witch hut, bee keeper and extra mesa mineshafts are off for
ours, and its two underground camps are thinned. Detail: `docs/progression/DESIGN-CALLS.md`, "Dungeons and Taverns".
Its templates' cut blocks are #620, and the Lens tour of its rings is #632.

Frontier's places (craters, Verdigris Wilds shrines, the Dissonance, the Sunken Foundry) sit on top of all this and
follow the same palette.

### Bridges

Ian, 2026-12-12 ("bridges and other structures should get some aesthetic improvements please", of a river bridge
that was a flat stone-brick deck on bare square pillars). Abridged's masonry bridges (stone, tuff and sandstone, over
creeks, rivers and canyons) are rebuilt as data in `datapacks/exile-world/data/abridged/`, written by
`tools/structures/bridges.py` (`--check` compares). Abridged still chooses where a bridge goes and how many 16-block
segments it has; we replace the segment templates, the processor lists and the configs' pier extensions:

- each segment is a segmental arch (span 12, rise 3) with a stair ring, a chiseled keystone and a lantern hung
  under the crown; piers are 4 long with rubble cutwaters rising as capped buttresses, extended to the river bed in
  brick that turns mossy at the waterline (the configs' `extensions`);
- a 5-wide cobble road between brick kerbs, wall parapets over a projecting drip course, and a lantern post over
  every pier and at each bank;
- the ends meet the first free bank block with a stair. The final piece reverses along the road. Wayworks
  also reverses across the road, so it centers each piece using its template width. The approach survey allows
  one block of bank height difference.
- both weathered bases keep the full road, lamps and parapets. Moss, vines and cracked blocks show age.
  Tuff uses the stone templates through the processor swap. Standing ruins keep their fittings and the river
  cut treats structural logs as timber when Dynamic Trees owns living wood.

Run tools/structures/test_bridges.py for assembled spans and tools/structures/bridges.py --check for
regeneration. Check both banks in fresh terrain (#3434).

The creek bridges in oak, spruce, birch and jungle are timber trestles from the same script: bents of log posts
with knee braces and a cap beam, a plank deck framed by log edge beams, fence rails between log posts, staggered
lanterns, and a gateway with a hung lantern at each bank. The high oak, pillager and badlands bridges keep their
original middle spans with matching stair approaches and continuous mine rails on the badlands deck.

### Weathering other mods' masonry

The 12 December jar survey (426 jars, 284 structure families) found many ruins, crypts and forts built of one
masonry block: Dungeons and Taverns' bunker is 93% stone bricks, Fossils' Mayan city 91% in seven block kinds, Iron's
Spells' catacombs 83%. Exile Wilderness's `Weathering` stage (after the motifs) weathers the templates listed in
`data/exile_wilderness/exile/weathering/*.json` as they are placed: about one stone brick in seven cracked, mossy
bricks, cobble, stairs, slabs and walls twice as often in the lowest quarter of a piece, cracked deepslate,
blackstone and nether bricks. The roll is a hash of the world position, so a piece's chunks agree. Only listed
template prefixes are touched (Exile Core notes each loaded template's id, `TemplateIds`, and `PieceStages.template()`
names the piece's), so towns and our own landmarks keep their look. Written unbuilt (#3434).

### Structure motifs: misused blocks become real decor

Ian, 2026-12-02, of a tavern loft railed with open spruce trapdoors: "Motifs like this in all structures should use
actual decorative blocks. Trapdoors, rails, etc. which are frequently used for alternate aesthetic purposes - should be
reconfigured to the decorative blocks." Every structure piece, from any mod and from ours, is rewritten as it is placed:
after its own processors, before its blocks are set (#1864; a stage of Exile Core's `PieceStages` on `StructureTemplate.processBlockInfos`
since #1869, Exile Wilderness `world/motif/`). No template is edited. This is #602's step 3 ("swap by processor") for the motifs; plain
one-for-one swaps by mod stay with #602.

| Motif (`id`) | What the builder placed | What stands instead | Hits (2026-12-02 scan) |
|---|---|---|---|
| Railing (`railing`) | An open trapdoor on a floor, its panel over a drop: loft edges, stairwells, galleries, flat roofs | Macaw's balcony rail of the trapdoor's wood, railed on that side (`mcwstairs:{wood}_balcony`) | 2,217 |
| Shutter (`shutter`) | An open trapdoor flat against a wall, beside glass, a pane, bars or a Macaw's window | Macaw's shutter of its wood, folded back and hinged on the window's side (`mcwwindows:{wood}_shutter`) | 1,428 |
| Table (`table`) | A fence post on a floor capped by a shut trapdoor, a pressure plate or a carpet | Handcrafted's table of the cap's wood (else the post's), joined with its neighbours; a carpet becomes its cloth | 1,213 |
| Seat (`seat`) | Stairs with arms: an open trapdoor or a wall sign hugging the stair's side | Handcrafted chair (one stair) or couch (a straight row of 2 to 4) of the stairs' wood; the arms go | 1,127 arms |
| Log strap (`log_strap`) | A flat, straight rail lying on a log (#1451); a sloped rail climbing toward a log, from the ground or a lower log (the village woodpiles' straps over the pile's shoulder; Ian, 2026-12-11); curves and rails anywhere else stay rails | An Exile Wilderness log strap, flat, or draped up the higher log's face (`rise`) | 309 |
| Floor (`floor`, #1987) | Shut trapdoors laid side by side as a floor: walkways across halls, galleries, lofts, decks. A group of one half at one height holding a 2×2 square and more than four trapdoors, or a straight bridge of 3+ over a drop with nothing solid beside it | Slabs of the trapdoors' wood at the same walking height: top-half trapdoors become top slabs; bottom-half ones sink into the block below (a top slab over air, planks in the floor they covered), else bottom slabs where the player still stands under what is over them | 2,206 (2026-12-03 scan, 10,644 templates) |
| Chair (`chair`, #1865) | A lone stair with no arms and no stair beside it, its open side drawn up to a Handcrafted table (one the `table` motif made or the template's own) | Handcrafted chair of the stairs' wood, facing the table | not in the scan; counted at the next one |
| Planter (`planter`, #1865) | A block of soil (dirt, grass, farmland) against a wall, boxed in by open trapdoors hugging its open sides; not soil over soil (a bed in the ground), nothing solid on it | Supplementaries' flower box hung on the wall (`face=wall`), the flower or sapling that grew on the soil moved into its middle slot; other plants on the soil and the trapdoors go | 313 |
| Edge railing (`edge_railing`, #1865) | An open trapdoor one high on a solid floor, its panel facing out of the piece (what lies past it is the next piece's), no wall at its back | The same balcony rail as `railing`: a rail is an upright panel, so it is never worse than the trapdoor whatever the neighbour places | 1,289 |
| Shelf (`shelf`, #1865) | A row of one to four shut top-half trapdoors with air under them, a wall on one side only that goes on solid and unglazed below, nothing solid over them and a floor within three blocks under | Dusty Decorations' large shelf of the trapdoors' wood (a chiselled variant of Handcrafted's shelf), its back to the wall | part of 5,970 shut top-half trapdoors over air; counted at the next scan |
| Glazing (`glazing`, Ian, 2026-12-17: plain panes feel "anachronistic") | A plain glass pane or glass block. The structure rewrites make each one crude glass first (`exile/structure_rewrites/glazing.json`), which also covers pieces built block by block | Each window, judged whole, takes the glass its walls call for (`Glaze`): crude in wood, cobble and mud; Chipped's leaded glass in dressed stone and metal, one lead pattern to a stone; square-leaded stained glass in tall lights of up to 16 cells; crystal in quartz, marble and calcite | not in the scan |

- **Which blocks.** The decor dedup picked them (`docs/progression/families/decor.md`): Handcrafted's chair, table
  and couch are kept over Macaw's hidden ones, Macaw's shutter is its group's base, and Macaw's balcony is not
  hidden. A modded wood uses Every Compat's copy (`everycomp:hc/{ns}/{wood}_table`, `mws` for Macaw's Stairs, `mcw`
  for Windows). A wood with no such piece (iron and copper trapdoors, a wood Every Compat skips) keeps its trapdoor:
  `WoodPieces` (Exile Core `world/decor/`) only answers with blocks the registry holds.
- **How it reads a piece.** `PieceView` (Exile Core `world/structure/`) holds the piece's blocks in world facing and
  turns each rewrite back to template facing, so a block that does not rotate itself (a balcony's sides, a table's
  shape) still stands right in a rotated or mirrored piece. It is the one view of a piece: Exile Core's structure
  rewrites and then the motifs run over it as stages (`PieceStages`, one mixin), and the piece is written once at the
  end (#1869). Motifs keep no state, so every chunk of a large piece gets the same answer. Only pieces
  placed into a world are rewritten (world generation, `/place`, a structure block): a Create schematic or a Ponder
  scene keeps the player's own blocks.
- **A motif can't crash world generation.** If one throws, the piece keeps its own mod's blocks and the error is
  logged once per motif (`exile_wilderness/motifs`). A null replacement is ignored (`PieceView.put`). Before this, a
  curved rail on a log handed the piece a null block and crashed the integrated server on the opening cutscene
  (2026-12-03).
- **Left alone, on purpose (#1865 settled each).** Wall panelling (open trapdoors flat on a wall, no window: 10,410)
  is a texture use, and no decor block does its job. Shutters swung out square to the wall (78): too few to read, and
  Macaw's shutter has no swung-out state. Ceiling, awning and lintel trapdoors (top-half rows under a ceiling, over a
  door or a window, or with no floor in reach; ceiling-hung: 2,870) stay: the pack's awnings are cloth, not a
  trapdoor's wood. L-shaped stair couches and rows longer than 4: Handcrafted's couch corners need the row's turn read
  both ways, and a long row is a bench or a stand. Fence-gate counters (shut trapdoor over a fence gate: 381): the
  counter is already a fence gate and a lid, and no kept counter is a single block of any wood. Iron and copper
  trapdoor railings stay: the pack has no metal balcony. Edge trapdoors stacked two high or with a wall at their back
  are panelling and stay; tracks on anything but logs stay. Of trapdoor floors: hatches (four or fewer, or over a ladder, vine, scaffolding or
  stair), ceilings (solid over more than a quarter of the group), lone rows beside a wall (shelves, awnings), and
  iron and copper trapdoors (no slab of their own). A floor cut by a piece's edge is judged on the part in each piece.
- **Order.** Motifs run one after another over the whole piece: seats and tables claim their trapdoors first, chairs
  next (so they find the tables made), then planters, railings, shutters and edge railings, then log straps and
  shelves, and floors judge only the shut trapdoors no other motif took.
- **Turning one off.** `config/exile_wilderness-motifs.toml`, `off = ["shutter"]` and so on; the piece then keeps its
  own blocks.
- **Found decor is the player's.** Breaking a structure's table gives a Handcrafted table before the player could make
  one: Ian's #602 call, "Any kept decor can appear in any ring, and players can take it."
- **Our own builders use real furniture too.** Ian, 2026-12-07, of the Wake Lodge's stair benches, trapdoor table and
  barrel nightstands: "you're not properly using furniture in your structure." The motifs only rewrite templates, so a
  structure built in code never gets them: it furnishes through its decor palette (`exile/decor_palettes/*.json`,
  `WakeFittings`, `FoundryFurnish`, `pl.decor`), where a stair, slab, fence, trapdoor or barrel stands only as the
  vanilla fallback for a run without the decor mods. A run of tables or benches is joined after it is placed
  (`join`), since builders set blocks without neighbour updates. The lodge now has Handcrafted fancy beds,
  nightstands, a joined table and dining benches; the Foundry archive's reader's stool and reading tables are
  Handcrafted chairs and tables.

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
| The Sunken Foundry (Act 4) | The order's last great work, sunk on purpose, its furnaces cut down through the Undergarden into the Nether ([lore/foundry.md](lore/foundry.md)) | What they were reaching for, and what they were hiding from |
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
- **Starts small.** Steadings and hamlets stay at hamlet tier; hubs start at village tier and grow on their own up
  to town tier (see "Settlement pattern" below). City tier is the player's doing.
- **Survivor style**: wood, stone, rope, raw copper, patched with salvaged brass and leaded glass from the ruins;
  lamps are plain oil lamps (no Resonance glow until a town earns it). One set per climate: temperate (timber and
  copper roofs), arid (sandstone and verdigris awnings), cold (spruce, slate and deep eaves), wet (stilts and
  boardwalks), and mountain (stone terraces cut into Tectonic's slopes).

**Rework (Ian, 2026-11-29; #131): villages are settlements built in code, placed by ring, named and mapped.**
Villages use the landmark machinery instead of jigsaw templates. That gives them the same ring placement, seeded
variety, generated names and discovery record as landmarks:

- **Placement.** `LandmarkPlacement` with copies per ring by size (see "Settlement pattern"). Nothing generates past
  the world border. Vanilla's `minecraft:villages` set and Terralith's `rare_village` are switched off (#2698):
  `tools/worldgen/structure_spread.py` writes them at frequency 0 from its `SWITCHED_OFF` table (Nova's village sets
  were already cut). So are Additional Structures' villager houses and Explorify's dark forest settlements (#2743):
  their houses hold vanilla villagers, each of whom would found a stray Commons town. The settlement structures join `#minecraft:village`
  (`datapacks/exile-world/data/minecraft/tags/worldgen/structure/village.json`), so discovery names them, the map
  lays them on its settlement layer and a founded town takes the same name. To bring vanilla villages back, drop
  the sets from `SWITCHED_OFF` and rerun the script.
- **Freeform layout.** A well or market square at the heart, then short lanes that follow the slope, with houses set
  along them at irregular angles and gaps. No grid and no two the same. Each house is built from the kit (walls,
  roofs, door, bed, light, furniture rows), so it passes Core's `HomeScore` on day one. The town hall holds the Town
  Ledger, so Commons registers the settlement when the village first loads. The stockpile yard holds the village's
  stock on the ground.
- **Climate sets** from the biome at the square: temperate, arid, cold, wet (stilts and boardwalks) and mountain
  (terraces).
- **Roads follow the hierarchy.** Each steading and hamlet gets a worn path (coarse dirt, gravel, the odd fallen
  milestone) to its nearest hub; hubs link to each other, within a ring and to the next ring's hub. Paths are laid
  chunk by chunk along the line between each pair, bending round water and cliffs. Commons' road builders later
  upgrade them, starting from the gates. Merchants route by profit over these links, so hubs become their crossroads.
- **Names and the map.** Each settlement gets a Settler-culture name (Ashford, Brackholm, Wethermere). Entering shows
  the name and records the place the same way as landmarks, so the map marks villages too (#130).

**How we build pieces.** In code, from one kit of parts per climate set (`LandmarkKind` builders), so a style change
is one edit. Each house type ships with a room-scanner game test.

### Settlements on the town layouts

**2026-12-07 (Ian: "start building out all of this content on top of the Millénaire work"; #131 on #2508).** The
settlement builder is the Millénaire adaptation's, not a separate kit: a settlement is a town layout
(`data/exile_command/command_town_layouts/`, 32 converted) started the way Kinniken's villages start, then grown by the
town itself (`role/growth/TownGrowth`). In Exile Command, `role/growth/`:

- **`SettlementStructure`** (`exile_command:settlement`, field `size`: steading, hamlet or hub; `culture`, default
  settler; `min_radius`/`max_radius`; `act`, default 1). At the chunk's middle it draws a layout for the culture that
  suits the biome (`Blueprints.layoutFor`) and gives up over ocean, river or beach.
- **`TownPlan`** lays out the first buildings from ground heights alone: the layout's `centre` (its hall) at the
  middle, then a street (#2804): a narrow road from the hall's door out (up to 56 blocks), bending round rises with a
  knot every 8 blocks as a walked road does (`StreetLine`, #2816), and the `start`
  buildings on lots beside it, nearest the hall first, fronts to the street, as growth places houses by a road
  (`Sites.edges`, `Sites.beside`). A hub whose street is full opens a cross street (#2808): square across it past
  its last house, up to 28 blocks each way, the street running on to meet it, and its later buildings line that. A
  building with no lot by a street spirals out from the hall with seeded gaps,
  facing it. None overlap or stand on a street, all on ground that rises and falls no more than 5 and is dry; a
  building that finds no ground is left for growth. Each street is cut back to its last house, worn into the ground
  as a dirt path as its chunks generate (`StreetPiece`, grass and soil only, by the trail rule Commons shares,
  `Trodden`, #2808, #2816), and `SettlementFounding` draws it as the town's road district for the road gang to pave.
  A cavern town's street wears into its chamber's floor instead, its rock smooth to the polished form (#2816), or,
  on a floor already polished (the Undergarden's polished depthrock), laid in the rock's bricks (#2826); it is drawn
  as the town's road too, and the town's growth, new streets and road gang read its chamber's floor, not the surface
  above (`LiveGround`, #2826). Once every drawn road of a town is lined, growth opens the next street off one, drawn
  with its first house (`StreetGrowth`, #2816). A
  steading is one homestead (a start building with beds), a hamlet is the hall and two start buildings, a hub is the
  hall, every start building and three core ones. No hall ground, no settlement.
- **`SettlementPiece`**, one per building: cuts the earth over the floor, fills hollows under it, sets the first
  stage's plan, and on the hall puts Commons' Town Ledger on Millénaire's first sign point.
- **`SettlementFounding`**: when a start's chunk first loads, Commons founds the town at the hall, named by the place
  (`PlaceNamer`), or the start joins a town already within reach. `TownBuilds` records each building as a finished
  site of its blueprint and the town's layout as the settlement's, so growth carries on from there. Settlers come for
  the beds (a steading 2, a hamlet 5, a hub 10 at most), the first taking the trades the buildings house
  (`VillagerConversion.settle`).
- **Only settlements and villages found towns** (#2744). A settler founds its town where it stands, and a villager
  inside a `#minecraft:village` structure or a faction capital founds one as before. A villager placed anywhere
  else (a tavern's keeper, a camp's or a fort's captive) founds none: it goes on the nearest town's books as a
  hireling or trader, takes no bedroom there and keeps to where it stood (`VillagerConversion.townSite`). Its day
  is kept at the post (#2746): work sites and beds within 24 blocks of it, the market hour at home, no hall, haunt,
  yard errand or migration (`FolkDay.POST_REACH`, `TownspersonEntity.keepsPost`). In a dimension with no town yet it
  is held by `PostKeepers` and goes on the books of the first town founded there.

Placement (`datapacks/exile-world/data/exile_command/worldgen/structure_set/settlement_*.json`, globe spread):
steadings on a 320-block grid, hamlets on 576 (kept 10 chunks from a hub), hubs on 1,440 between the Wake and the
Outlands (1,200 to 7,800). Each candidate is kept only where it lands on dry, fairly level land, so the land is
denser than the grid's empty cells suggest. Vanilla, Terralith, Nova and Trek villages no longer generate (#2698, 94a5d038;
Ian, 2026-12-08: "let's also get rid of vanilla villages as well"); the settlements carry the `#minecraft:village` tag
instead. A vanilla villager met anywhere else (a Trek castle, an outpost cage) founds no town: it joins the nearest
town's books (#2744). The boot check is #2697.

**Paths (#2699, [#3806](https://github.com/cybersicilian/exilecraft/issues/3806)).** All Commons towns in a
mapped region feed its founded capital or most populous town. The local chiefs link up toward the seat of
their holding, through its lieges to the crown. Outside recorded realms the regional roads still form.
Generated settlements there also keep their hub network (`TownLinks.hubs`, Exile Command `compat/SettlementHubs`).
Other links open within reach, 320 blocks for a trail or 640 for a road between villages. On a feeder a village
can pave all the way to a hamlet. Two hamlets start with a footpath. Wealth, terrain and danger determine
the surface when paving starts (see [Roads between towns](townsfolk-and-merchants.md#roads-between-towns)).
A fresh hub's gang is 2 hands at 24 blocks a day and paving costs 0.5
stone a block, so a hub-to-hub road still takes weeks (speed untuned; raise `TownLinks.GANG_PER` or
`Kind.ROAD.blocksPerBuilderDay` to change it). Every trail now wears a dirt footpath one block wide along its planned
route (Commons `world/RoadWorks.wear`, `Transport.Link.worn`), so a steading near a town has a path you can see
before anyone builds a road; a road later paves over it.

**Cavern settlements (#2661, docs/cavern-towns.md).** The same structure with `"site": "cavern"` stands on a cave
floor in the deepslate (`CavernPiece`): the first cave floor going down from y -8 to -48 with 40 blocks of rock over
it, or, with no cave there, a depth the seed picks. Its buildings are planned on level ground at that floor; a
chamber is cut round them (3 blocks of open floor round the footprints, 3 of air over the tallest, a cobbled deepslate
floor, walls and roof sealed where water or lava would come in, lanterns round the edge), and a spiral stair round a
polished deepslate post climbs from the chamber's west side to the ground, a lantern on top: the mouth. Cavern
steadings stand from the Settling ring out on a 640-block grid, cavern hamlets from the Frontier out on 2,048; no
overworld cavern hubs (the Undergarden's are #2662). The site is scored (`CavernSite`, 2026-12-08): water, a crossing
(three passages meeting or a spannable chasm) and shelter (a mineshaft, ancient city, trial chamber or cave ruin near),
one for a steading or a hamlet (two for a hub), on the best of five cave floors round the placement point; a start within 6
chunks of another settlement set is dropped, and at founding a cavern hall in a standing town's column is refused.
Paths to a cavern town end at its mouth (`RoadWorks.gate`). The Undergarden's towns (#2662, 2026-12-08): steadings,
hamlets and hubs on their own sets under the layer's roof (`cavern.ceiling`, no stair), a hub carving a ~120-block
hall (`HubHollow`), each peopled from the deep species by its site (`DeepPeoples`) and lit by lamps the local sun
turns up and down (`LampDay`); docs/cavern-towns.md § Undergarden towns as built.

### Settlement pattern

Ian (2026-11-29): "primitive, almost-post-apocalyptic settlement patterns; though I'd like a few larger than others
to act as naturally growing hubs." People live scattered in small holdouts, and a few places where everything a
settlement needs comes together have grown into hubs. Size is a parameter of the one settlement builder, not three
builders.

**Cavern towns** (Ian, 2026-12-07, by card) are the same builder with a second site kind, `cavern`: holdouts in the
overworld's deep caves and towns and hubs in the Undergarden, peopled by the deep species and built for going down
([cavern-towns.md](cavern-towns.md), #2661-#2663).

**Sky settlements (#3589, docs/sky-cities.md).** The same structure with `"site": "sky"` raises a floating isle of its
own in the Welkin, fitted round the town's lots and streets, with a dock at the rim as its gate, and is peopled by the
species that fly (`SkyPeoples`). `settlement_sky_hamlet` and `settlement_sky_hub`.

| Size | People at start | Look | Per ring (10,000-block world; tune on the tour) |
|---|---|---|---|
| Steading | 1 to 2 | One patched house or a squat in a ruin, a garden plot, a fence of scrap and stakes | Wake 8, Settling 12, Frontier 12, Hardlands 8, Outlands 4 |
| Hamlet | 3 to 5 | A few huts round a well inside a palisade, a shared stockpile | Wake 2, Settling 3, Frontier 3, Hardlands 2, Outlands 1 |
| Hub | 6 to 10 | Built into an Artificer ruin: market square, town hall, mill, smithy, a builder's yard, derelict houses and open plots | Wake 0, Settling 1, Frontier 1, Hardlands 1, Outlands 0 |

- **Sited for a reason.** A settlement scores five spots (its placement point and four 32 blocks out) for water, a
  crossing and shelter, and takes the dry spot meeting the most, the nearer on a tie. Steadings and hamlets need one, hubs
  two, a ruin or not (2026-12-10, #3091: with ruins thinned the old two/three-and-the-ruin left worlds almost townless);
  a seat of the world's history needs one size less and a ruin of history counts as shelter (`SiteHistory`, Annal, #3197;
  read from `<world>/annal/seats.txt` or `config/exile_command/annal-seats-<seed>.txt` by `AnnalSeats`, whose roads between
  living seats Commons builds as trunk roads, `TownLinks.history`). The spots, the needs, the pick and the ruin check are one shared scorer
  (`role/growth/SiteScore`, #2756) that both site kinds feed. Cavern sites read them in the rock (`CavernSite`, above). Surface sites
  (`role/growth/SurfaceSite`, #2752) read the ground from generation noise, one column read per point and kept:
  **water** is a stream, river, lake or the sea's shore within 20 blocks (the noise's standing water named by biome,
  and the drainage plan's streams, rivers and lakes through Core's `WaterPlan`, since the plan's water is painted
  after structures are placed); a **crossing** is a stream to ford, a river whose far bank is in reach (dry again 40
  blocks out: narrows to bridge), or a pass (on a 20-block ring, level ground two ways through and ground 8 or more
  higher on two sides); **shelter** is a ruin set (the structure's `surface.shelter_from`: Create's ruins, Explorify's,
  trail ruins, Nova's ruins, Goety's monastery) that may place within `shelter_chunks` (4; 6 for hubs), read from the
  sets' spreads by the seed. Roads are laid after settlements, so a road crossing doesn't count; an old well isn't read
  either. Spacing: hubs at least 2,500 apart, hamlets 600, steadings 250.
- **Primitive and post-collapse.** Palisades of stakes and scrap, lean-tos against old walls, roofs patched with
  salvaged copper sheet, leaded glass only where it was pulled from a ruin. Steadings look nearly abandoned; hubs look
  lived in but still mended, never new.
- **Hubs grow on their own; the rest don't.** A town grows only when it has a free bedroom (`Settlement.grow`), and
  unhappy people already move to a happier town with free beds nearby (`Migration.destination`), so steadings and
  hamlets feed their hub with no new code. What makes a hub grow is its builder, who makes bedrooms two ways, in
  order (Commons, #469):
  1. **Repairs a derelict house.** Hubs generate with 3 to 5 roofless, bedless houses in the kit's style. With
     timber and stone in stock, the builder mends one every few days: the roof goes on, a bed and light go in, and it
     passes the room scanner, adding a free bedroom.
  2. **Builds a new house on an open plot.** With no derelicts left, the builder takes a marked plot beside a lane
     and builds a kit house there, which costs more stock and takes longer.
  Steadings and hamlets have no builder and no plots, so they stay small unless a player helps. A hub ships with a
  mill and a smithy, so it reaches town tier (15) by itself; city tier needs a train station and a powered workshop,
  which the player brings.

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
everything progression needs lies within the world border, 10,000 blocks out (Ian, 2026-11-29: "expand it out to
about 10,000 blocks radius, and set a world border"). `mods/exile-wilderness` wraps the overworld's biome
source at server start (`world/rings/`), and the layout is data: `data/exile_wilderness/rings/overworld.json`.

- **The climate map still decides first.** Tectonic's terrain, Terralith's biomes and ours (through TerraBlender)
  pick every column as before. The ring layer only filters, so terrain shape never changes. A biome in
  `#exile_wilderness:palette_only` is the exception: the climate map can never return it, so the ring layer's slot
  sharing is the only thing that places it (#1654, docs/biome-expansion.md § 3).
- **Rings** (acts confirmed against the ledger, DESIGN-CALLS "world generation: the rings"; the Reaches take no quadrant):

  | Ring | Radius | Acts | Brings |
  |---|---|---|---|
  | Wake | 0 to 1,200 | 0 | Plains, forests, birch, flower forest, gentle Terralith valleys; meadow on high ground. Holds the Foundry's 512-block exclusion. |
  | Settling | 1,200 to 3,000 | 1 to 2 | Taiga, dark forest, swamp, savanna, lavender and moonlight groves; Autumnity's maple forest and pumpkin fields (Blueprint biome slice); windswept hills. |
  | Frontier | 3,000 to 5,400 | 3 to 4 | Redwood groves, old growth taiga, jungles, Verdigris Wilds, mangroves, desert, badlands; the first true peaks. |
  | Hardlands | 5,400 to 7,800 | 5 to 6 | Snow and ice, eroded and wooded badlands, bamboo; frozen and painted peaks. Unlisted Terralith biomes start here. |
  | Outlands | 7,800 to 10,000 | 7 to 9 | Volcanic craters and peaks, Yellowstone, skylands, amethyst canyon, cloud forest, caldera (mushroom fields retired 2026-11-30: the Foxfire Hollows replace them underground). |
  | Border | 10,000 | | The rings' reach (`world_border`). The land's circle is 9,763, the Boundary Seas past it, 256 blocks to the south pole at 10,019 (a sphere of radius 3,189), where a course crosses to the opposite bearing. |

- **Blooming Nature's sub-biomes take their parent's ring** (#581). Biolith places each inside a vanilla parent's
  climate (a share of it, or beside it), so each sits in the ring where its parent first appears: forest edge, flower
  and golden glades, aspen forest and cypress fields in the Wake (plains, forest, birch); brushland, baobab savanna,
  cold grassland, larch forest, highland woods, fen and marshland in the Settling (savanna, taiga, swamp); the desert
  oasis in the Frontier. Its cold, desert and jungle rivers pass as rivers. Alpine Whispers 1.0.4 and Meadow 1.4.11
  add no biomes (they decorate grove, snowy plains and meadow), so they need no ring.
- **Voronoi cells, not circles.** The map is cut into cells of about 320 blocks with jittered centres and noise-bent
  edges. Each cell belongs to one ring, chosen from its centre's distance with a per-cell offset, so ring borders
  wander and the pattern never repeats. `tools/ring_map.py` draws it for any seed.
- **What a ring does to a column.** Oceans, rivers, beaches and caves always pass through, so coasts and caves follow
  the terrain; so do the biomes in the `rings_pass` tag, which something else seeds (Alex's Caves' cave biomes, stony
  shores, Spawn's islands; Ian, 2026-12-01: "Biomes can cross rings too; it's just that they should be seeded
  according to biome"). A land or mountain biome from a later ring is swapped for an allowed biome of the same kind that fits
  its climate and ground (Ian, 2026-11-29: "make sure biome generation follows reasonable tectonics and
  climatology"). A ring allows its own biomes and every inner ring's.
- **Climate and ground decide the stand-in.** On each start Exile Wilderness samples the climate map (Tectonic's
  terrain, Terralith's biomes, TerraBlender's regions) and learns every biome's niche: its mean temperature and
  humidity (the climate) and continentalness, erosion and weirdness (the ground's shape), plus its own temperature,
  rainfall and snow (`RingNiches`, `ClimateMatch`). A swapped biome becomes the allowed biome nearest its niche, one
  of up to three close fits per cell, so the climate map's pattern stays and only its names change. Snow never
  replaces rain or the reverse. When nothing the ring allows fits, a biome that gates nothing keeps its place (the
  climate wins over the act's palette); a gating biome always gives way, to any fitting biome that gates nothing.
  `/exile_wilderness rings audit` counts the breaks against the bare climate map. Seed 2027, 96-block grid over the
  border: swaps that don't fit went from 94% to 3%, snow-for-rain breaks from 545 to 8 (the last resort is now
  snow-safe too; measured again in #632's boot), and frozen-beside-hot pairs are no more than the climate map's own.
  Follow-ups (startup cost, forced Wake anchors): #638.
- **Slots are shared by ecoregion** (Ian, 2026-12-01, #1653; [biome-expansion.md](biome-expansion.md) § 1). An allowed
  biome no longer keeps its whole climate slot. Up to six biomes its ring allows, of its kind and within the swap fit
  of its niche, take turns with it, one per ecoregion (a clump of whole cells about 640 blocks across). So a ring shows
  all of its palette in patches as large as before, and a region reads as one kind of country. Swaps go by ecoregion
  too. `#exile_wilderness:own_slot` keeps sub-biomes and one-site showpieces (the Scintillant Sands) to their own slot.
  `slot_sharing.like` gives a biome the climate map rarely places another's sampled ground. Settings are in the ring
  data's `slot_sharing`. `tools/worldgen/biome_audit.py` measures the result on a world-map export.
- **Only gating biomes are guaranteed** (Ian, 2026-11-29: "not every biome has to generate in that radius as long as
  no meaningful content is gated"). A ring's `guaranteed` list names the biomes that hold something found nowhere
  else: a boss's or landmark's site, a wood, a creature, a material. Each gets two anchor cells in its ring, sited in the
  cells whose natural ground suits it best (five samples a cell) and spread apart; an anchor takes only the columns
  it fits. A biome no cell of its ring suits is forced onto the nearest miss and logged, and even then never brings
  snow to rain. Every other biome appears where the climate map
  puts it, and may not appear inside the border at all. The lists came from the progression ledger's gate column:
  birch forest and Hazel Coppice (birch, withies); dark forest, swamp, taiga and savanna (Lantern, Hedge House, Observatory,
  woods); jungle, mangrove swamp, desert, badlands, cherry grove, jagged peaks, Verdigris Wilds and redwood grove
  (cocoa, Foliaath, mud, Reliquary, red sand, goats, woods); snowy plains and taiga, ice spikes, windswept savanna,
  frozen peaks and snowy slopes (Frostmaw, Umvuthi, the Monastery, Trapper's Lodge); amethyst
  canyon (mycelium, mooshrooms, amethyst trees). Sedgemere, Chalk Downs and flower forest left the Wake's list (#638):
  nothing they hold is found only there.
- **The land is a disc** (Ian, 2026-12-01: "use a disc, but move to a circular world builder"). Everything that
  knows the edge of the land treats it as a circle round the Foundry: the rings, the pregen and placement reach
  `world_border` (10,000); the coast is at 9,763, the Boundary Seas' inner edge.
- **The world is a sphere** (Ian, 2026-12-01: "world wrapping does need to be more cohesive and supportive of it being
  a sphere with radius 3,189, not a circle with radius 10,000"; `sphere_radius` in `boundary_sea`). The overworld is
  that sphere's azimuthal-equidistant map round the Foundry, the north pole: distance from the Foundry is true
  distance from the pole, and the rim at pi x 3,189 = 10,019 is the south pole. Everything else follows from it:
  where the sea ends, where a crossing comes out, and the other dimensions' discs (`docs/globe.md`).
- **The Boundary Seas** (Ian, 2026-12-01: "a 16 border radius of ocean around the edge of the world that wraps around
  to the ocean on the other side so you can circumnavigate"; 16 chunks; `boundary_sea` in the ring data,
  `world/sea/`). The polar sea round the south pole: from the land's circle (9,763, the pole less 256) out to the
  pole at 10,019, the same width on every bearing. One biome (`exile_wilderness:boundary_sea`, "Boundary Seas": deep
  ocean's features, darker water) and one named region ("Boundary Seas", `Regions.BOUNDARY_SEAS`). Sailing past
  the pole brings you back in on the opposite bearing, as far short of it as you went past (`SeaWrap`,
  `GlobeMap.overPole`), still heading the same way on the map, now toward the Foundry: sail due south over the pole
  and you come up due north on the far meridian, and a straight course out from the Foundry comes home from the
  other side after 20,037 blocks. A boat or mount goes with its riders, a relative teleport keeps speed and heading,
  and the water across is loaded ahead once you are within 96 blocks of the pole. Things nobody rides drift on over
  the line into more sea. *(Until 2026-12-01 the sea ran out to a square of half-side 10,256 that wrapped edge to
  edge like a Civilization map, a torus; the sphere replaced it.)*
  - *The coast.* The land falls to the sea over its last 512 blocks: when the overworld loads, `SeaWiring` wires its
    noise again with Tectonic's continentalness (`tectonic:noise/raw_continents`, or vanilla's without Tectonic)
    eased toward deep ocean (`SeaContinents`, a density function type), so heights, roughness, rivers and the biome
    climate all see the coast, and no land or Tectonic island stands past the circle. Two hooks, because the game maps
    a reference two ways: a function's argument (`SeaHolderMixin`) and a spline's coordinate (`SeaCoordinateMixin`,
    #1636). Tectonic reads its continents through nine spline coordinates and three arguments; before the second hook,
    neither the coast, the home land nor the lift reached the height splines. In code rather than a data
    pack override, so Tectonic's built-in pack can't win the load order. The coastline wanders inside the band with
    the land's own lie; the circle itself is always sea.
  - *The home land* (Ian, 2026-12-01: "The sunken foundry NEEDS to start on land"; then "the wake doesn't have to be
    all land - in fact, it can even have ocean, it just has to be mostly land"; #1673; designed in h-2b55ea). The same
    wrap lifts the continentalness round the Foundry, the north pole: within 300 blocks it is at least 0.1 (mid-inland in
    Tectonic's raw continents, whose coast is near -0.15), and the pull eases off over the next 1,500. Even deep sea is
    land 600 out; by 900 a middling sea is land and a deep one coast; at the Wake's edge (1,200) deep sea stays sea. So
    the Foundry stands on land, the Wake is mostly land, and its coasts are the noise's own, not a circle. Ground already higher keeps its own. Lakes and rivers
    still cut it. `boundary_sea.home` in the ring data (`radius`, `shore`, `continentalness`); `BoundarySea.Home`.
    The ball's noise drew the Wake mostly sea on both seeds measured (93% within 300 blocks on 7345393490440590965,
    95% on BC2027), with the Foundry under water.
  - *More land* (Ian, 2026-12-01: "go for 65% land"). `boundary_sea.sea_share` 0.35 holds the ball at 35% sea on
    every seed by lifting the continents (docs/globe.md § Land and sea).
  - *Ocean structures* (shipwrecks, ruins, monuments) may stand in the Boundary Seas, as in any deep ocean.
- **Land structures start on dry land** (Ian, 2026-12-01: "there are a number of places here that can't spawn in
  water; so you'll need to fix that"). Many mods' structures list broad biome tags (`#c:is_overworld` and the like),
  so their starts would stand on the open sea, a lake or a river. `DryLand` (run after
  `Structure.findValidGenerationPoint` by `DryLandMixin`, so generation, `/locate` and the world map agree) refuses a
  start that stands in or on water (the column's surface above its floor, the start within 8 blocks of either), unless
  the structure belongs there: every biome it may stand in is ocean, river, shore or marsh (`LevelTerrain`); or it is
  tagged `#exile_wilderness:starts_on_water` (ships, sea islands, bridges, swamp huts, ice structures whose biome
  lists also name land); or it is an Exile landmark or sky island, which site themselves. Starts far below the water
  (dungeons under the sea) or far above it (sky islands) are untouched.
- **World border.** On a world whose border is still vanilla's, Exile Wilderness sets vanilla's overworld border to
  a square 1,024 blocks past the pole (11,043 each way) once the server has started: a backstop for what drifts, its
  wall never seen, since players cross the pole first. A border set with `/worldborder` is left alone, save the land-sized one
  an earlier build set, which the sea outgrows. The overworld has no disc (`DiscBorder` is for the other dimensions,
  below).
- **The layered globe** (planned, `docs/globe.md`): the Undergarden, the Nether and a new 1:16 Core nest under the
  overworld as mantle, outer core and inner core. The Foundry's Descent (north pole) and the Rising (due south on the
  rim) are the only ways between the overworld and the underground, and digging through the Core's floor comes out
  on the far side.
- **Every dimension's border is scaled** (Ian, 2026-12-01: "Appropriately scale the other dimensions";
  `DimensionBorders`, data in `data/exile_wilderness/rings/dimensions.json`). Vanilla copies the overworld's border to
  every dimension unscaled; Exile Wilderness listens after that copy and sets each dimension to the overworld's sphere
  (twice the pole's distance, 2 x 10,019, not vanilla's border, which stands out past the pole) times its scale, as a disc
  (`DiscBorder`, a mixin on `WorldBorder`: in-bounds checks, the distance to the edge and the portal clamp answer for
  the circle inscribed in vanilla's square). Past a disc's edge a wind blows players back toward the centre
  (`EdgeWind`: a push that grows the farther out, a gust and its sound). A dimension reached through coordinate-mapped portals takes its portal's mapping and
  follows the overworld's centre: the Nether 1,252, the Undergarden 2,505, the biter dimension (the hive, a globe
  layer reached by the Outlands' burrows, docs/globe.md § Burrows) 5,009, the Aether and Otherside 10,019, so every exit from inside the overworld's disc lands inside its own. One placed by its content gets what the
  content needs, round its own origin: the End 4,000, Twilight Forest 1,500 (exile-world sets its coordinate scale to
  8, as the Nether's; it shipped 0.125, eight times the overworld), the Quiet 1,000, public cyberspace 2,000, the Moon
  2,500 as a square (Cosmonautics maps landings onto the border square). Dimensions that put rooms or plots far out
  (factory plots, Iron's pocket rooms, private cyberspace, Neo Vitae's dungeons, deep space, AE2's spatial storage)
  get no border. Each scale's reason is in the data file. Sable's ship plots, some 20 million blocks out in every
  level, keep Sable's answer: the disc only narrows vanilla's own square. Cosmonautics' one-time "limit the world
  border?" prompt is pre-answered in the shipped client config, since its Yes resizes the border to 40,000.
- **Story structures always generate.** Our landmarks are placed in code inside their ring (below), so they stand
  inside the border on every seed. Other mods' structures sparse enough to miss the disc are given the same placement
  by `tools/worldgen/structure_spread.py` (below). Other mods' story structures (ancient cities, monuments, trial
  chambers, woodland mansions, Mowzie's Monastery, Umvuthana Grove and Wrought Chamber) keep their own spread, thinned
  on the ball: each expects some hundreds of attempts inside the disc (`structure_spread.json`), and none needs a
  biome missing from the rings. Strongholds are gone (the Sealed Gate is a landmark). The ones that live in oceans or
  caves are held to their act's ring (below, #158).
- **Structure spread** (Ian, 2026-12-01: "better distribution for mods structures"). Mods tuned their spacing for
  endless worlds. `tools/worldgen/structure_spread.py` reads every structure set the pack ships, works out the annulus
  each may stand in (its rings, the Foundry clearing, its dimension's disc less 128 blocks) and the placement attempts
  it expects there; a set expecting fewer than 8 becomes landmark placement with `spread: even` (copies spread by area
  over the annulus at the golden angle, each steered toward its own biomes, findable by `/locate` through
  `LandmarkLocate`). Four today: Iron's citadel, the Nether devil and Nova's Nether structures in the Nether's small
  disc, and the shrine tower. The report (`structure_spread.json`) lists every set with its reason; rerun after
  adding a structure mod or changing the rings, and `--check` keeps the files in step.
- **Climate and soil** come from the biome (Exile Core), so they follow the rings: the world warms, dries, freezes and
  turns volcanic as you go out. **Redwood groves** sit in the Frontier ring. The four Reaches are
  their own pillar dimensions at Act 10, not part of this map; the outer ring is the Outlands, one ring with no
  quadrant split. Cell size, warp and radii are tuned in #638.
- **Start cost.** Sampling the niches and siting the anchors takes seconds; the result is kept in the level
  (`RingCache`, saved data `exile_wilderness_rings`) under a key of the seed, the ring data's text and the biome list,
  so later starts load it (#638). Changing any of the three makes the next start sample again.
- **Existing worlds** keep their wrapper in level.dat. Changing the JSON changes only chunks not yet generated.

## Landmarks

Ian (2026-11-29): "structures like this", meaning a ruined, overgrown observatory with a verdigris dome and a brass
telescope on a snowy hill at night, "that populate the world", each named, with flavour and lore, and marked on the map.

**Placement (`LandmarkPlacement`).** Every landmark type stands at least twice inside its ring, spread round the ring
and nudged toward its preferred biomes. Past `guaranteed_within` (10,000 blocks, the border) it appears again only on
widening circles, so with the border on there are none. Copies of one
type are never closer than 3,500 blocks, and the spacing grows 20% per circle, so the far world thins out instead of
repeating. Positions come from the world seed alone. `/exile_wilderness landmarks` lists them, and
`/exile_wilderness goto <set> [n]` flies there. `/locate`, explorer maps and eyes of ender find them too
(`LandmarkLocate`, a mixin on vanilla's search, which knows only rings and random spread).

**Built in code, ruined per copy.** Each type is a builder (`LandmarkKind`) laying its blocks from the copy's own
seed: which side fell in, which panels are missing, where the moss and vines grow, snow where it's cold. Two copies
share a plan but never the same ruin. Each copy picks the highest dry ground near its spot, so ruins stand on hills.

**Names and lore.** Each copy is named from its builders' culture: syllable sets for the Artificers (clipped,
brassy, Latinate), the Starwatch (long vowels, light), the Settlers (plain compounds) and the Hollowed (hard stops).
The syllables are the same tables the land is named from (`geography/voices.json`, "Named geography" below). Titles read like
"Aelaris Observatory" or "Observatory at Serwen". Each copy also generates a founder and a last keeper, named
by Exile Core's name engine in the same culture (`docs/naming.md`), and its
book is assembled from them plus lines drawn from its kind's pool. The books point toward the Foundry from wherever
they stand. Walking in for the first time shows the name as a title and records the place on the player
(`exile_wilderness:landmarks` in persistent data: name, kind, position, day). That record is what the map and the
Ledger mark (#130).

**The roster** (Act from the progression ledger; ring from `rings/overworld.json`):

| Landmark | Ring (Act) | Prefers | Culture | Story and what you get |
|---|---|---|---|---|
| **Starfall Observatory** (built) | Settling (1 to 2) | Taiga hills | Starwatch | Watched the Wandering Light; the night log points to the Foundry. Instruments, maps, amethyst |
| Relay pylon line (built, wayside) | Wake to Settling (0 to 2) | Ridges | Artificer | Toppled pylons pointing home (#43). Scrap brass |
| Survey post (built, wayside) | Wake to Settling (0 to 2) | Plains, forest | Artificer | The survey note: bearing and distance to the Foundry (#43) |
| Tuning tower (built, wayside) | Settling (1) | High ground | Artificer | A broken bell frame whose crown became the Tolling Ring; its omen hangs there (#43) |
| Workshop ruin (built, wayside) | Settling to Frontier (2 to 3) | Plains, forest, badlands | Artificer | Gearwork seized mid-fit and a day book stopping mid-sentence; Create parts (#43) |
| Old well (built, wayside) | Wake to Frontier | Dry land | Settler | A shaft that already reaches water (finite fluids) |
| **Drowned bell tower** (built, not compiled) | Settling (2) | Swamps | Settler | The Tolling Ring's lore; the bell still rings in storms |
| Toll bridge | Settling (2) | Rivers | Settler | A broken crossing and the toll keeper's ledger |
| Glasshouse | Frontier (3) | Jungle, lush | Artificer | A ruined conservatory of alchemy plants: rare ingredients and an alchemist's treatise |
| Smeltery outworks | Frontier (3 to 4) | Mountains, badlands | Artificer | Where the Foundry's ore came in. Ore hints, Create parts |
| **Lighthouse** (built, not compiled; `docs/oceans.md`) | Every ring; useful from Frontier (4) | Beaches and stony shores | Settler | A signal fire that still smokes and the keeper's log, which charts three places. A removable Focus Lens hangs in its lamp room; the herald-directed light remains #3503 |
| Waystation | Frontier (4) | Desert | Settler | A caravan stop on the old road. Trade maps |
| Archive of the Artificers | Hardlands (5) | Mountains | Artificer | A library: treatises (+1 skill) and the Resonance lore |
| Frozen airship | Hardlands (6) | Snow | Artificer | Iced into a slope. Engine parts, an early flight lore line |
| Orrery | Outlands (7) | Craters | Starwatch | A brass orrery the size of a house in a Starfall crater |
| Caldera forge | Outlands (8) | Volcanic | Artificer | A forge fed by the volcano. High-tier smithing |
| Skyland anchor | Outlands (9) | Skylands | Starwatch | The chains that held a floating island down, snapped |
| **Summit cairn** (built) | The Welkin (2) | Great peaks above the clouds | Settler | One per great peak, named for it; a flag, a sign with its height, the Summit Register a party signs (`docs/welkin.md`, "Summits") |
| **Storm-watch** (built) | The Welkin (5) | Broad summits above the clouds | Artificer | Its rod is a place to call the Gale Orrery; pin footings and a fallen ring arc. No loot |

**Summits.** A landmark structure with a `summit` field skips the ring placement and the highest-dry-ground search:
it stands on the top block of the summit its chunk owns, and takes the peak's name for `{summit}` in its sited titles
(`SummitSite`, `SummitSearch`). The Welkin's cairns and storm-watches use it; any kind can.

**Changing (2026-12-01):** landmarks become sites the history makes (`docs/lore-generation.md`). Each is founded
where its feature is (a peak, a ford, a coast, a crater) and the ring sets its era and act; its founder, keeper,
dates and book come from the site ledger, not from a random roll (#1633, #1634). The roster below is the list of
site kinds. Since #1634 a landmark near a ledger site its kind stands for (`LandmarkKind.stands`) bears that site's
name and its book tells the site's account; one on no site names no one. Steering placement onto sites is #3278.

Each new landmark is one `LandmarkKind` entry, a builder, a structure, a structure set and a loot table. Its book's
words live in `LandmarkPages` (pure, tested by `LandmarkPagesTest`); `LandmarkLore` makes the item. Issue #129 tracks the roster.

## The wayside

Ian (2026-11-29): "make a variety of structures to make the world feel more alive". Landmarks are a few per ring;
between them the land was empty. The wayside fills it with small traces of people: a few dozen blocks each, far more
common than landmarks, none announced. One family, still sparse (each kind is a find, a few hundred blocks apart
where its biomes are), and each one gives something small: a bed, water, a pack, a lookout, honey, a bearing home.
Two of them are alive: the apiary's bees are in their hives and the fold's sheep are in it.

| Kind | Look | Gives | Biomes | Band (blocks from the Foundry) | Spread (chunks) |
|---|---|---|---|---|---|
| Cold camp | A dead fire on trampled earth, logs to sit on, a lean-to over a bedroll, a woodpile; one in three has a grave | A bed, the pack (`chests/cold_camp`) | Plains, forest, taiga, meadow, savanna | to 3,000 | 26 / 9 |
| Wayside shrine | A stone-brick niche under a spruce gable, candles in it, potted flowers either side | A third are tended: candles lit, fresh flowers; the rest have dead bushes | Plains, forest, taiga, meadow, savanna, hills | everywhere | 30 / 10 |
| Old well | A well head with a windlass beam, a chain and a little roof over a lined shaft to the water table (sea level, 44 deep at most), two blocks of water at the bottom; a cauldron beside it | Finite water already found | Plains, savanna, meadow, forest, desert | to 5,400 | 34 / 12 |
| Hunter's stand | Four posts up to a railed platform under a slab roof, a ladder, a drying rack | A lookout, the barrel (`chests/hunters_stand`) | Forest, taiga, birch | everywhere | 30 / 10 |
| Apiary | Three to five hives on posts round a cold smoke fire, flowers sown between, an open shed | Live bees, honey in the hives, the shed barrel (`chests/apiary`) | Flower forest, plains, meadow, cherry and birch, Terralith's blooming and lavender biomes | to 5,400 | 36 / 12 |
| Sheepfold | A dry-stone pen (cobble capped with slabs, a block and a half: sheep can't jump it), a gate, hay, a trough | Three to six sheep, the shepherd's barrel (`chests/sheepfold`) | Meadow, plains, windswept hills, Terralith highlands | to 5,400 | 36 / 12 |
| Relay pylons | Five copper pylons in a row along the high ground, the row pointing at the Foundry; stone plinth, verdigris shaft with grates, a brass band on some, a crossarm with chains, a rod on top. Farther out, more are broken off or lie where they fell (15% near the centre, 80% at 4,600 and beyond) | Navigation home, scrap copper and brass | Plains, forest, taiga, hills, savanna, meadow, mountains | to 3,000 | 40 / 14 |
| Survey post | A one-room hut with its roof fallen in on one side, a chart table with a cold copper lamp, a lectern, a benchmark stone outside | The survey note (bearing and distance to the Foundry), the barrel (`chests/survey_post`) | Plains, forest, taiga, meadow, savanna | to 3,000 | 36 / 12 |
| Blade in the stone | A mossy boulder with a blade driven into its top, moss about it (#1181) | The blade: Construction 20 or a pry bar (a mattock) draws an unclaimed Act 1-2 melee artefact, else a legendary-graded sword of rolled materials | Plains, forest, taiga, meadow, savanna | 1,200 to 3,000 | 72 / 24 |
| Tuning tower | A square stone tower on the highest ground, sunk three blocks in its rubble, its top broken off on a slant; a spruce bell frame on the high corner with an empty chain; one to three bells fallen in the grass and a run of the verdigris hoop | The tuner's log (the crown that rang on and became the Tolling Ring), the barrel (`chests/tuning_tower`); the Ring's omen rises over the broken top | Plains, forest, taiga, meadow, hills, mountains | 1,200 to 3,000 | 44 / 16 |
| Workshop ruin | A roofless stone room, walls broken to stumps, a wide cart door; a cracked brick kiln with a cold hearth, a bench of andesite casing with a cog and shaft laid on it, a great cogwheel seized on its axle in the back wall | The day book that stops mid-sentence, the barrel (`chests/workshop_ruin`: Create parts, zinc and a first brass nugget) | Plains, forest, taiga, meadow, savanna, badlands | 2,000 to 5,400 | 40 / 14 |

**How they're built.** Each is a `LandmarkKind` with a `Siting` (`WAYSIDE_FLAT` skips spots whose footprint
strays more than 2 blocks from level; `WAYSIDE_HIGH`, for the pylons and the tuning tower, takes the highest ground). They use the
landmark structure type with vanilla's `random_spread` placement instead of the ring placement; the structure's
optional `min_radius` and `max_radius` keep a kind inside its rings. Builders are `SettlerWayside`,
`HusbandryWayside`, `RelayPylonBuilder`, `SurveyPostBuilder`, `TuningTowerBuilder` and `WorkshopRuinBuilder`; books
are in `WaysideLore`. Legends' Founding Record binds survey posts, tuning towers and workshop ruins as its site slots
(`legends/record/sites.json`). A builder that spans
chunks (the pylon line, the fold's walls) finds its ground with `Placer.groundY`, which asks the generator, so every
chunk agrees. Biome lists are tags, `exile_wilderness:has_structure/<kind>`; Terralith's biomes are optional entries.

**Checking them.** `/exile_wilderness build <kind> [facing]` builds one where you stand.
`/exile_wilderness goto exile_wilderness:<kind>` flies to the nearest candidate: `SpreadFinder` walks the spread's grid
outward and tests each candidate's placement, biome and radius band from noise alone (#499), instead of vanilla's
locate, which generated terrain and stalled a fresh Tectonic world for about 75 s a kind. A candidate can still fail
on the ground (too steep or wet), so the spot may be empty. The game test
`exile_wilderness:waysidegametest.waysidesbuild` builds all ten in each facing and checks each one's parts (fire,
candles, water, ladder, bees, flock, copper, note, bell, kiln, loot). The Lens tour `wayside` frames the nearest of each.

**Spacing** (recorded 2026-11-29, #499): spread is `spacing / separation` in chunks, so one copy per region of 26 to 40
chunks (416 to 640 blocks) where the kind's biomes are, at least 9 to 14 chunks apart. The commonest (cold camp) is
about one per 420 blocks of its biomes; the rarest (relay pylon line) one per 640. These are the drafts; the played
world (#632) says whether they read as alive without being a theme park, and the numbers move in
`worldgen/structure_set/<kind>.json`.

**Containers** (2026-12-11): no structure places a chest or barrel any more; loot sits in finds (crates, sacks, urns,
coffers: per player, take-only, never a container to carry home), docs/loot-finds.md.
**Loot.** Every chest of ours (wayside, landmarks, elder redwoods) goes through the pack's loot rules:
`mods/exile-wilderness/tools/wild_loot.py` runs the vanilla family's `fix_table` (act-correct items, no vanilla gear,
emeralds, XP bottles, enchanted books or potions) at each chest's act and adds the structure-chest coin pools. A new
chest names its act in that script.

**Not yet.** The wayside isn't on the map or in the Ledger by design; the survey note now charts landmarks (#130). More wayside kinds (a toll bridge, a fishing jetty, a charcoal burner's clearing) wait on the tour.

## Named geography

Ian (2026-11-29): "In the world gen, I'd like geography to have generated names and regions, just to make it feel
alive, and have villages, landmarks, etc., key off of terrain and the names. Rivers should have names, etc." (#485)

The land itself is named: regions, seas, islands, rivers, lakes and peaks. Like rings and landmarks, every name and position is
drawn from the seed, and every player sees the same map.

- **One name, one place; no articles** (Ian, 2026-12-01: "many of the locations are prefixed with 'the'. I don't like
  that. Also make sure there are no duplicate location names"). No form starts with "the": a sea is "Marl Sea", a
  river "Ashbourne" or "Aelys", the outer water "Boundary Seas", a landmark "Observatory on Greywether Pike".
  Every namer claims its name in the server's register, `geo/NameBook` (regions and peaks, lands, rivers and lakes
  traced or planned, landform sites, landmark and capital titles, adopted structures, a founded town's name): a place
  whose draw another place already holds (case and spacing aside) takes its next draw, and past 48 draws a numeral
  ("Oak Skerry II"). Founded towns' names are kept out of new draws, and a town's offered names leave out any a place
  holds. Owners carry the feature's kind, so a region the terrain reads differently is named afresh. The register is
  the one thing saved: `world/places/NameLedger` keeps it with the overworld, loaded before anything is named, so a
  place keeps its name across restarts whatever order places are found in. On the 2026-12-01 BC2027 export, before
  this, 694 of the 970 lands and waters began with "the" and 60 names repeated (Lake Cassium three times).
  `NameBookTest`, `UniqueNamesTest`.

- **Regions.** A region is a clump of the ring layout's cells claimed by one site. Its edge is where the biomes change,
  and it never crosses a ring. The regions are irregular on purpose (#1420), so they can carry baronies
  (docs/realms.md):
  - *Uneven sites.* Sites stand in slots 480 blocks apart, three by three to a block; each block keeps one site for
    certain and its other slots fill by a slow seeded density field, so sites run from 480 to about 1,440 blocks
    apart (mean near `region_size`, 960). Each site also draws a reach weight (0.75 to 1.35).
  - *Grown over the terrain.* Each site's claim spreads over a 96-block tile grid (`geo/RegionGrowth`, a Dijkstra
    to 2,400 blocks): open ground is cheap, wood, snow, marsh and peaks dearer, with a seeded roughness on top so
    borders wander even on a plain. Stepping onto water costs as much as 16 tiles of walking and coming ashore from
    the sea twice that; a slope steeper than 0.15 costs more the steeper it gets. So claims run along valleys and
    plains and stop at rivers, shores and ridges. A cell joins the site that claims its centre most cheaply.
  - *One piece.* Weighted claims can cut a site's land in two, so `geo/RegionClaims` keeps each region whole: a
    site's region is the run of its cells (4-connected, per ring) that holds its cheapest one, and any stray run goes
    whole to the cheapest neighbour whose region it touches. `RegionShapesTest` checks every region is one piece.
  - *What comes out.* On the test country (`RegionShapesTest`) areas run from one cell to forty, with a size spread
    (CV) of 0.6 to 0.8 against the old fixed lattice's 0.2; about one region in eight is long or ragged; and at most 8%
    of regions by a river (none or nearly none by a ridge) reach across it, against a third before. Sites step onto
    dry ground when their slot has any, so islands and coasts get their own regions, and a sea's claim keeps to sea.
  - *Cost.* The first key in new country reads the terrain round the sites that could claim it and its owner's
    neighbours (60 to 150 thousand reads on the test country); building the region then probes only its own cells
    (under 40 thousand, peak climb included). `RegionCostTest` holds both to a budget. Server-thread callers (map
    inking, a player walking, Exile Commons naming a town) use `Geography.keyNow`, `regionNow` and
    `settlementNamesNow`, which answer from the cache or queue the work.

  Its kind is read from probes over its own cells (biome and land height), as fine as the old 9 by 9 over a
  kilometre: sea, coast, range, fells (high, open ground; the Ledger says "Uplands"), snowfield, waste, marsh, vale (a
  river runs through it), wood, hills (rolling ground that is not high) or downs. Its name is drawn in the voice of its
  ring: "Sedge Moor", "Yarrow Vale" and "Rowan Knolls" in the Wake;
  "Vale of Oris" and "Heights of Caereth" where the Starwatch named the land; "Braxara Valley"
  where the Artificers did. A high region also names its highest point ("Harrowling Knott", "Mount Aurex").
  - *Fells only on open heights* (Ian, 2026-12-04: "Why are so many places named Fells? Let's improve the naming
    scheme for places"). Fells used to take any land region 45 blocks above the sea or with 60 blocks of relief, ahead
    of vales, woods and downs, so most hilly country came out fells, and half the Settler fells forms said Fell or
    Fells. Now high ground is fells only where it is open (wooded, a forest; cut by a river, a vale), relief alone
    makes hills ("Ash Knolls", "Rowan Howes"), and the Settler fells forms are eight upland words with one Fell
    (Moor, Heights, Tops, Uplands, High ..., Rigg, Heath). A voice keeps each kind word to one form. Existing worlds
    keep the names their register holds; a region the terrain now reads as another kind is named afresh.
    `RegionsTest.reliefAloneIsHillsNotFells`; the globe tool mirrors it (`tools/globe/js/geography.js`).
  - *Wide voices* (Ian, 2026-12-04: "continue to expand diversity"). Every kind, water, peak and town has six to ten
    forms in the Settler voice (160 forms to 258), which names nearly all of the Wake and the Settling; Starwatch (68
    to 116) and Artificer (63 to 107) got more forms too, and name their own towns now ("Seleth Rest", "Castra Velium",
    "Pons Aurex") where they borrowed Settler's. A form is mostly one voice's own, so a shared ending isn't drawn twice
    as often. On the globe tool's seed 20261201, distinct endings went from 71 to 97 of 141 regions, 33 to 50 of 77
    peaks and 22 to 36 of 58 towns, and no region ending is used more than 6 times. Neighbouring regions are not
    steered apart: with this many forms a repeat next door is about one in nine.
  - *Seas by shape* (Ian, 2026-12-01: "bodies of water need more variety"). A sea region's shape is read by
    `geo/SeaShape`: sixteen rays from its middle out to one and a half region spacings, each to the first land.
    Land close on two opposite bearings (the crossing under two thirds of a spacing) with open water two ways is a
    **strait** ("Wether Sound", "Kyle of Ash", "Strait of Oris", "Fretum Corant"); land on eleven or more
    bearings opening one way is a **bay** ("Kettle Bay", "Marl Firth", "Gulf of Ys", "Sinus Velex"); land on
    three or fewer is the open **deeps** ("Crow Main", "Deeps of Thal", "Oceanus Brax"); the rest stay a
    **sea** ("Rush Water", "Hollin Flow", "Waters of Serys", "Aequor Corus"). Tuned by `sea_shape` in `overworld.json`. On the
    2026-12-01 export of seed 7345393490440590965 the 210 sea regions read as 147 seas, 30 straits, 26 bays and 7
    deeps. The kinds are `RegionKind` BAY, STRAIT and DEEPS beside SEA (`kind.water()`), so discovery, maps and the
    Ledger treat them as seas.
  - *Neighbours don't share a stem.* That export also had "the Sea of Serwen" three times and 29 other names twice.
    A region keeps its first stem unless an earlier region (a lower site slot within two, in its ring or either next
    to it) drew the same first; then it draws again (`Regions.stem`). It stays a pure function of the key; names
    far apart can still repeat.
- **Privileged places** (Ian, 2026-12-02: the Foundry's surroundings "should be it's own privileged location -
  "Grove of Einhar""). A fixed, authored place that outranks the generated geography, the same in every world:
  `data/exile_wilderness/geography/privileged.json` (`geo/Privileged`, `world/places/PrivilegedPlaces`). Its name is
  reserved in the register (`privileged:<id>`) before anything is drawn, so no generated place takes it; inside it the
  location tag and maps name it where the region would be, it is recorded and credited like a region (kind
  `privileged/<kind>`, no Exploration XP), and landmarks inside nest under it; its biome, if set, is laid over every
  land column within its radius by the ring layer. The Grove of Einhar round the Foundry is the first
  ([grove-of-einhar.md](grove-of-einhar.md)).
- **Islands and lands** (Ian, 2026-12-01: "landmasses as well need their distinct names too"). A landmass is one
  connected run of dry ground; only the sea parts it, so rivers and shores don't cut an island in two
  (`geo/Landmass`, `geo/LandIndex`). It is traced on a 64-block grid over the biomes, or, for an islet the grid
  misses, on an 8-block one, and takes its name from its smallest sample, so it has one name wherever you land.
  Its size class names it in its ring's voice (`landmass.sizes` in `overworld.json`, forms in `voices.json`):
  - a **skerry** under 0.05 km2 ("Ash Skerry", "Tooth of Lumis", "Scopulus Vex");
  - an **islet** under 0.5 ("Whin Holm", "Swaleling Eyot", "Pearl of Selion", "Insula Corus Minor");
  - an **isle** under 3 ("Isle of Brack", "Otter Isle", "Insula Cororum");
  - an **island** under 15 ("Caeris", "Seraeth", "Insula Velara");
  - a **land** past that ("Terra Braxent", "Cinder Mainland", "Greywetherland").

  The 2026-12-01 export had land on 30% of the disc: 3 lands (43, 21 and 15 km2), 5 islands, 15 isles, 47 islets
  and some hundreds of skerries; the biggest trace is about 10,000 samples. `Geography.landAt`, `landNow` (never
  waits) and `landWithin` answer it. Landing on an islet or bigger for the first time is a discovery (`land/isle`
  and so on, `discovery_xp` kind `land`); maps letter land that covers a hundredth of the map or more
  (`Label.LAND`); `{land}` is a landmark-title token ("Observatory on Isle of Stan"); and
  `/exile_wilderness places` lists the land round you.
- **Rivers and lakes.** A river is one connected run of river biome, traced on an 8-block grid. It takes its name from
  its smallest sample, so it keeps one name ("Crowlingbrook", "Ysilara") from source to sea, wherever you
  meet it. A lake is a small run of still water that closes (a run bigger than the cap is open sea, which the coast
  regions name instead). A trace is capped (20,000 samples), and `/exile_wilderness places` notes a river that runs on
  past it.
- **Places key off it.**
  - *Villages* are named from where they stand. A village on a named river takes the river's stem with a crossing
    form: on the Ashbourne it is Ashford or Ashbridge. By a lake it takes the lake's stem; in the fells, a combe; on the
    coast, a hythe; in a wood, a ley.
  - The name is fixed at the village's start, so the discovery title and Commons' town agree: Exile Commons takes the
    namer over IMC (`settlement_names`) and falls back to `TownNames`.
  - *Landmarks* take their title from their site when their kind has sited titles: "Observatory on Greywether
    Fells", "Harrowling Knott Observatory", "Hedge House on Ashbourne". Founder and keeper are drawn as
    before. The wayside keeps its own names.
  - *Other mods' structures* on the adopted list (#158) either keep their culture title or take their place:
    "Stronghold on Sedge Moor", "Sealed Gate of Aurex in Ashdale" (`landmark_titles.adopted`, with `{label}`
    and `{own}`).
  - *One naming table.* Landmark names come from `voices.json` too: a landmark's name is its culture's `place`
    word. `LandmarkNames` reads the file from the mod's jar, so worldgen threads need no server; a datapack's copy
    renames the land, not the landmarks. People are named by one engine for the whole pack, Exile Core's
    (`docs/naming.md`, #1541): a landmark's founder and keeper are its culture's `person` form there (the culture ids
    are the same in both tables: settler, starwatch, artificer, hollowed), drawn from the landmark's seed, so they
    sound like the townsfolk, merchants and raid chiefs of the same people. Core's `PeopleNames` answers from its jar
    before any reload, so worldgen threads draw from it too. Commons' `TownNames` fallback is the Settler `place` part
    of the same engine. Exile Wilderness therefore requires Exile Core.
- **Players see it.**
  - Stepping into a region, onto a river or lake, or into a village for the first time records it on the player and
    rings the low arrival bell, the same way landmark discovery does; coming back rings it again (#518). There is no
    title card (#247): the compass bar's location tag says where you've arrived for a few seconds (below); the map
    and the Ledger read the record.
  - Places nest. A landmark, village, peak or river lies in a region: its record keeps the region (`in`), and the
    location tag names the innermost place first ("Hazelwyndcombe", with "Hazelwynd Fell" beneath).
  - Climbing within 24 blocks of a region's peak finds the peak.
  - **Landforms** (#1038). Walking onto a named microbiome (a tor, crater lake, kettle pond, warm spring, sinkhole,
    cinder cone and the rest; not a deadfall) finds it: "Hazelwynd Tor", "Bramley Tarn". The landform records its site
    on its chunk as it generates (`world/landform/LandformSite`); `Geography.siteName` names it in its region's voice
    from `voices.json` (a form per kind). On the location tag it is the innermost place unless a landmark or village is
    nearer in. `docs/biomes.md` "Names".
  - **Discovered by.** The first player on the server to find a place is written down
    (`world/places/Discoveries`, saved data `exile_wilderness_discoveries`). For a few seconds after you step into
    it, the location tag says "Discovered by" them under the place's name.
  - **Exploration XP** (Ian, 2026-11-29). Finding a place for the first time yourself trains Exploration; being first
    on the server adds a bonus (`first_bonus`, half again). Coming back gives nothing. The region and the land that hold
    the world spawn give nothing either (Ian, 2026-12-02: characters began at Exploration 20 to 25): every character
    wakes in them, so nobody finds them. They are still recorded, named and credited (`Geography.holds`). The XP is
    sized from a budget, not set by hand (`geo/DiscoveryXp`, `discovery_xp` in `overworld.json`):
    - Each kind's density per square kilometre over the area inside the border, times its weight and its ring's
      factor (`ring_growth`: each ring out is worth three times the one inside it, #1734), adds up to twice the XP of level
      99 (13,034,431). So everyone could reach 99 by finding everything, and nobody needs to. The rings' shares are
      measured on the ball; the area itself is still the map's, which counts too many places (#1692).
    - A place off the overworld's map (a Nether fortress, a Welkin summit) pays as one in the Frontier
      (`off_map_ring`).
    - The densities of regions, rivers, lakes and peaks were measured on the places tour; villages and landmarks are
      estimates, to refine with a census.
    - Exile Core does the awarding (`compat/WildernessExploration` hands its award over IMC as `exploration_xp`), so
      meals, home and calories apply as to every XP award. Without Core, places are still named and credited.
  - Regions, rivers and lakes are recorded on the player in `exile_wilderness:places` (key: name, kind, x, y, z, day;
    the same shape as the landmark record). Villages go into `exile_wilderness:landmarks` with kind `village`.
  - The map (#130) and the survey map (#239) read these records, and so does the Ledger's Places page, which lists the
    land (`exile_wilderness:places`) beside the buildings (`exile_wilderness:landmarks`), newest first, each with the
    region it lies in. Maps letter found landforms (`Label.SITE`) beside the villages and landmarks.
- **Checking it.** `/exile_wilderness places [radius]` lists the region and river you are on, what a village here
  would be called, every region round you with its kind, ring, voice and peak, and every river and lake. It works
  this out off the server thread and writes it to the log too. On server start, the places within 1,000 blocks of
  spawn are logged as `Places:` lines, with how long the regions and the water took and the biggest trace, and
  each first discovery logs a `Places: <player> found ...` line. The Lens tour `places` lists the places at spawn
  and in the Settling and flies to the nearest river and through the Wake.

**How it's built.**
- The core is plain Java in `mods/exile-wilderness/.../geo/`, with no Minecraft types, and has JUnit tests
  (`./gradlew :exile-wilderness:test`): `Voice` and `Voices`, `Regions` and `RegionKind`, `SeaShape`, `Flood`,
  `WaterIndex` and `LandIndex`, and `Geography`.
- It reads the world through two interfaces: `Cells` (the ring layout's cells, which `RingLayout` implements) and
  `Terrain` (ground and height). `world/places/LevelTerrain` reads those from the chunk generator, so names work on
  land that hasn't generated, from any thread.
- The data is `data/exile_wilderness/geography/`:
  - `voices.json` holds each culture's stems and forms per feature. A voice without a form borrows the Settler one.
  - `overworld.json` holds the region size and probe grid, the trace caps, which voices name each ring (by weight),
    `landmark_titles` (tokens `{region}`, `{on}`, `{peak}`, `{river}`, `{land}`, `{stem}`, `{name}`), `sea_shape`
    and `landmass`.
- The core lives in Exile Wilderness rather than `libs/exile-rules`. Putting it in the rules library would make
  Wilderness need Exile Core, and the Exile Lens runtime doesn't load Core. It has no Minecraft types, so it can move
  to `libs/exile-rules` when Wilderness takes Core as a dependency.

**On screen** (Ian, 2026-11-29: "a location tag at the top next to a compass bar"). `client/CompassBar`:
- Always, no compass needed (Ian, 2026-12-01: "always show it", "we don't need the compass at all"; until then only
  while you carried one), a strip across the top of the screen shows the way you face: cardinal letters (north in red), ticks between, and pips for the villages and
  landmarks you've found within 1,024 blocks and the Foundry. It sits under any boss bars.
- Under it, the location banner names where you are, innermost first, with the region and the water beneath; for a few
  seconds after a name changes, it also says who discovered the place first. It is the level-up banners' dusk band
  (`DuskBanner`, Ian 2026-12-02), with the place's pip as its emblem (a house, a landmark's diamond, a compass needle for
  a region), and it plays in when you arrive; a name that changes while it shows settles in afresh.
  The server sends it as a `PlaceSync` payload when it changes.
- In a building (Ian, 2026-12-02: "When you're in a building, it should show what the building is and who owns it as
  part of the location"), the tag names it first, with its owner beneath ("Tavern", "Owner: Baker of Ashford"), then the
  landmark or village, the region and the water. This works in every dimension. Going in counts as arriving. What a
  building is and whose: [houses.md](houses.md) § What a building is.
- Outside the overworld the card swings, as a compass does there, and marks nothing.
- The tag shows for four seconds when you arrive somewhere (Ian, 2026-12-01: "it should show briefly"), then fades
  over one and a half; until then it stayed up, and only while you carried a compass (the item tag
  `exile_wilderness:shows_compass_bar`, now gone). Arriving means a name comes into the sync that wasn't there a moment ago (a region, river, lake,
  village, landmark or landform walked into), and the same name pops at most once a minute, so walking a riverbank
  doesn't flash the river. Leaving a place for the one round it is not arriving. (`PlaceSync.arrived`, `CompassBar.brief`.)
- This is the one exception to the pack's "no words on the HUD" rule (`docs/feedback.md`), at Ian's request.

## Maps and the atlas

Ian (2026-11-29): the named geography goes into vanilla's own maps, improved, not a map of our own. The vanilla
filled map is the survey map (#239). The plan and what's left is #520.

- **Ink.** `mixin/MapInkMixin` wraps the call where vanilla's map drawing sets a pixel, and `world/places/MapInking`
  re-inks it by the pure rules in `geo/MapInk`:
  - Hill-shading is lit from the north-west, instead of vanilla's comparison with the pixel to the north.
  - A contour is drawn every 16 blocks of height (wider on zoomed-out maps), on the upper side, one pixel wide.
  - Region borders are dotted and ring edges solid.
  - Contours and borders use the darkest map shade, which vanilla never uses, so they read as ink.
  - Heights ignore leaves, so forests keep their contours; water keeps vanilla's ink.
  - Drawing follows the drawer's survey layers (#1789): without the terrain layer only the outline goes down. A
    drawer with the terrain layer redraws outline pixels; an outline-only drawer leaves finer pixels as they are
    (`MapInk.finerThanOutline`, #520), so a shared map never loses detail.
- **Names.** `world/places/PlaceMaps` letters an overworld map in your hand, or in your atlas, with the regions,
  seas, peaks, rivers and lakes it covers and the villages and landmarks you've found on it:
  - A name goes on only once the map is drawn there, and a river is lettered where it runs nearest the map's middle.
  - They are map decorations of our own types, drawn by `client/MapLabels` in ink with a parchment halo: regions
    brown, water blue italic, peaks, villages and landmarks with a small inked icon.
  - Vanilla doesn't save decorations, so they are put back whenever the map is held again.
- **Charting** (#130, `world/landmark/Charting`). Every landmark's book names two places its keeper knew of, and a
  survey post's note names three (the survey left its charts). Reading one, in the hand or on its lectern, writes the
  nearest landmarks you haven't found into your record as charted: the kind ("Failed Gate"), the spot, no name. They
  are lettered on your maps and shown on the compass bar and in the Ledger ahead of you; walking in replaces the entry
  with the found landmark, its name and its discovery credit. Each book charts once per player. Spots come from the
  ring placement, so a spot the ground refused (too wet or steep) can be charted and found empty. Villages join the
  record when settlements are named (#131).
- **Maps in the hotbar** keep drawing as you walk, as the one in your hand does.
- **The Atlas** (`world/atlas/`) holds maps. Bind a book, an empty map and a sheet of parchment.
  - It fills itself: nothing needs feeding to it (no paper, #2245). Filled maps carried loose go into it by themselves,
    except those in either hand and locked ones (kept for walls). Those show on a Bind strip in the open atlas's
    top-left corner: click one, or Bind all (`client/AtlasBinding`, `world/atlas/AtlasBind`, #2270).
  - The first one is found on Gepetto, a corpse slumped against the Wake Library's wall west of the door, over the
    open grave he was dug from, its earth heaped beside it, by a cairn with three candles burning on it (they light him, so
    he is seen from the door; looked at, he shows the TAKE mark), whose dressed stone is cut "Gepetto, Loyal Father"
    and in Urun under it, *Gepetto lurshel oda* (`WakeLibrary.gepetto`, `cairn_gepetto` in tools/urun/grove.py,
    `carving/CarvedStoneBlock`, #2270). He carries an atlas, his rations gone off (stale bread, spoiling mutton, Rot, by the loot function
    `exile_core:spoil`), a few coins, a ratty rag doll and a folded note from his child Silvie, *Onrot vahayo ummak* ("Keep
    safe, daddy"), which unfolds in the hands like every letter and note (`cue/client/LetterScreen`, #2272). He is
    `exile_frontier:looted_corpse` (loot `chests/wake_corpse`): each player searches him for their own atlas, as Lootr
    keeps chests (`corpse/LootedCorpseBlockEntity`). Any structure can lay such a corpse with `LootedCorpseBlock.place`.
  - It works anywhere in your inventory, best in its own Curios slot (`atlas`).
  - Carried, it draws the map you're on, starts a new map when you walk off every map it has (up to 512), and
    letters its maps. New maps go on vanilla's map grid at the atlas's scale (256 blocks a map), so each meets the
    last edge to edge.
  - Opened, it lists the peaks, villages, landmarks and landforms its maps letter (`client/LandmarkList`, #1814), so the
    list grows as you explore; the villages, landmarks and landforms wait for the sextant, as on the map. Hovering one
    rings it on the plate, or points to it from the edge; clicking brings it to the middle.
  - M opens the atlas you carry, wherever it is (`client/AtlasKey`, Ian, 2026-12-04); without one M does nothing.
  - **Find the party.** Your ring becomes a facing arrow when you carry a compass. Blue diamonds mark awake
    party members in this dimension. Edge pointers show which way to pan. A number groups nearby symbols
    (a plus on the minimap). Hover for names and distances. Press **F** to frame the party at the nearest
    practical scale and **Space** to centre on yourself. Distant members beyond the widest view keep their pointers.
  - **Write on the map.** With Waymark (Navigation 25), **Shift-click** explored ground in the open atlas, type
    a name and press Enter. Shift-click a red flag to rename or remove it. Search for pins in Landmarks and
    click a result to centre the map. A book holds 64 pins across dimensions. Anyone who carries the book
    can read them. Copying it gives the new atlas its own copy of the pins.
  - **Share a flag.** Choose **Share with party** when naming a pin or Shift-click an existing flag to share it.
    Everyone in the party can see the teal pennant in that dimension, including members who join later.
    The author can Shift-click to update the party pin, make a rename private or stop sharing. Withdrawing a
    flag keeps the book's own pin. The party can hold 64 flags. Leaving removes the flags you shared.
  - **Ping a spot.** On the open atlas, point at explored ground and press **P** or middle-click. Everyone in
    your party in that dimension gets a 15-second pulse. Click a pulse on the rim to centre on it.
    No perk is needed. A new ping replaces yours after a two-second cooldown.
  - **Read the margin of error.** Hover a pin or ping to see its radius. Navigation gives a maximum error of
    32 blocks to start, 16 at level 20, 8 at 45, 4 at 70 and an exact block at 99. Waymark still unlocks named
    pins at 25. An existing mark keeps its reading when shared or renamed. Party positions stay accurate.
  - Other systems' layers lie over its maps and the minimap (`client/AtlasLayers`, Exile Core's `map/MapLayers`;
    Ian, 2026-12-04: MineTorio's map screen "Fold into atlas", #2105): air pollution as a sooty wash per chunk,
    the biter nests a radar has charted (`pollution/NestChart`, shared by everyone in the dimension), MineTorio's
    map tags and display panels, and the scanner's richness. Each mark is its icon in a coloured ring, named on
    hover. Right-click with a connected spidertron remote in hand sends the spidertron there (Shift adds a stop).
    Voice chat's mute moved to Ctrl+M and Goety's lich night vision to Shift+M to make room.
  - **Survey layers** (#1790): what the open atlas shows follows the survey ladder (Core's `SurveyRules`, sent to the
    client by `survey/SurveySync`). The sextant (Exploration 30) adds a graticule, dotted parallels and meridians
    lettered on the plate's edges (`client/AtlasGraticule`). The theodolite (Exploration 50) washes each chunk faintly
    in its country rock's map colour and reads the ground under the cursor at the plate's foot: the rock, the rich
    deposits it holds there (read from each `exile_ores:deposit_*` feature's own rock and ring holds) and the ring's
    recommended levels. The star chart (Exploration 70) charts the Starfall craters on their spread as marks (a crater
    the ground refused can be charted and found empty; one that fell live is not charted). The server works these out
    (`world/atlas/SurveyReadings`, asked at most once a second while the atlas is open); the client layer is
    `client/SurveyReadingLayer`. The Reaches' entrances once found are #3352.
  - It sends the maps round you to your client itself (vanilla sends only maps carried loose), as patches of what
    changed.
- **The minimap** (`client/Minimap`): the atlas's maps laid edge to edge round you, north up, at the bottom right, with
  your position, companions and pins. It shows blank parchment where the atlas has no map, nothing without an atlas, and icons but no names.
  It is the pack's one minimap: MineTorio's is cut (Ian, 2026-12-03; Exile Compat's `minetorio.NoMinimapMixin`), and
  so is the key to its full map screen, M (Ian, 2026-12-04; `minetorio.CutKeysMixin`).
- **Checking it:** the Lens tour `atlas`.
- **Not yet** (#520):
  - Drawing by the drawer's skill: each pixel remembers its detail, and a more skilled drawer redraws it (the layers
    come from Core's `SurveyRules`, #239).
  - Merging maps of the same square at a cartography table.

**Not yet** (#485): tuning on the tour, and siting generated villages by fords (#131).

## Making a world: stages and the loading screen

Ian, 2026-12-01: "World generation should show a proper progress bar and live feedback please. I also don't want to
wait 30 minutes to get into a singleplayer world." Vanilla's loading screen counts only the spawn area, so it sat at 0%
through minutes of the drainage read. Exile Core's `world/prep/WorldPrep` makes the whole wait a list of stages:

| Order | Stage | Driven by | Counted |
|---|---|---|---|
| 0 | Opening the world | `ServerAboutToStartEvent` (`PrepLifecycle`) | no |
| 10 | Laying out the rings | `RingInstaller` | no |
| 20 | Opening the other dimensions | each level's `LevelEvent.Load` (its name as the detail) | no |
| 25 | The ages before the Wake | Exile Legends `RealmHistory`: the land survey, then the simulation's centuries | regions read, then years |
| 30 | Preparing the spawn area | `prepareLevels` (`mixin/world/PrepareLevelsMixin`) | the screen's own chunk count |
| 35 | Reading the land for rivers and lakes | `Drainage` | cells |
| 50 | Waking the world's systems | `ServerStartedEvent`, highest to lowest | no |
| 60 | Building the Sunken Foundry | `FoundryWorld` (singleplayer; a dedicated server builds it after start) | chunks |

Any mod adds one with `WorldPrep.declare(id, order, seconds, english)` at construction and reports with
`begin(total)`, `advance(n)`, `detail(text)`, `end()` from any thread; `WorldPrep.beforeSpawn(hook)` runs once every
level is wired. The screen (`client/prep/PrepPanel`, over `LevelLoadingScreen`) is laid out like Terraria's world
generation (Ian: "I am thinking of Terraria when I think of the world generation progress bar"): the step being waited
on in large type, a wide bar for the whole wait with its percentage (stages weighted by their usual seconds; an
uncounted stage creeps toward its usual time), a thin bar under it for that step, the step's count and time left, and
in small type "Step n of N" with the clock, the mod the server thread is in right now (`ModAtWork`, a stack sample) and
the server's latest INFO line (`PrepLog`). The log gets `World prep: ready in ... (stage times)` on both
sides, so a dedicated server's start is measured too. A new world's first spawn is the Foundry's centre
(`FoundryWorld.createSpawn`), so the spawn area is the Foundry's own ground, and in singleplayer the Foundry's chunks
load together under a region ticket instead of one by one.

**The ages before the Wake** (2026-12-06, a new world measured 183 s, 171 s of it this stage): almost all of it is the
land survey (Wilderness `RealmSurveyor`, every region's terrain read through `TerrainHeight` and `LevelTerrain`). Four
things keep it short. The sweep reads each new region's terrain (its probes and its peak's climb, `Regions.draft`) on
the survey's threads, and only names them on its own, in order (`Regions.build(Draft, ...)`), where it used to read
every region's terrain on that one thread; the names come out the same. `TerrainHeight` keeps its answers by column (`ColumnCache`, 16 MiB at most) and each thread keeps
its last four noise cells open, so a column beside one already read costs the interpolation, not a new fill of the
noise (`NoiseColumn.moveTo`; the answers are the ones a fresh column gives). A world still owed its history keeps the
lands it read in its save (`RealmData.surveyed`, versioned by `RealmHistory.SURVEY`: bump it when the survey changes),
so a start the simulation could not finish does not read the map again. And the simulation module takes a spec up to
512 KiB (a full globe's lands came to 159 KB, over the old 64 KiB cap, so every such world was refused its history and
read the map again at each start). The log gives `Land survey: ... the sweep N s, reading the regions N s`, so the
slower part shows. MineTorio's starting patches and crude oil, which read
their ground one chunk at a time after the start (about 20 s), are cut (Exile Compat's
`minetorio.NoStartingPatchesMixin`; its ore patches were already off, factory-sim).

## World updates: new worldgen in old land

The group's server pregenerates the disc's heart (Exile Core `SpawnPregen`), so every chunk there exists before a
release adds an ore, a plant, a structure or a biome. A **world update** carries that release's worldgen into land
generated before it (#1563; rules in `libs/exile-rules` `world/WorldUpdateLedger`, Minecraft side in Exile Core
`world/update/`).

- Every chunk is stamped with the newest update's epoch when it starts generating, and marked **settled** once it
  ticks (a player had it in view, or a ticket kept it loaded) or something builds in it with no player near (town
  roads call `WorldUpdates.settle`; anything else that builds remotely must too).
- A chunk stamped older than its dimension's newest update is stale. A stale chunk that was never settled and never
  inhabited is dropped as it is read, with the creatures saved with it, and **generates afresh**: new biomes,
  structures and features all arrive. Chunky and structure checks see it as missing too, so the next server start
  reruns the pregen and regenerates that land ahead of players. Players never see land they once saw change.
- Any other stale chunk keeps its blocks and has the update's **placed features replayed** into it as it loads (a few
  chunks a tick, once its neighbours are loaded), only in biomes whose biome modifiers carry the feature.
- Chunks generated before stamping existed (worlds made before #1563) only ever get replays, never regeneration,
  because their use was never recorded.

What an update cannot do in settled land: add structures or biomes, or change terrain (those arrive in unused and new
land only, so a new structure can be cut off where unused land meets used land), or remove anything already placed.
A light-giving ore replayed into stone keeps the old block light until the chunk relights. Chunky's pregen holds
chunks at plain full status, which doesn't tick, so pregenerated land stays unused; never set Chunky's
`chunky.tickingLoadDuration` property, or every pregenerated chunk ticks once and counts as used.

**Writing one.** When a release changes worldgen, add a file under `data/<namespace>/exile/world_updates/`, epoch one
higher than the newest (Exile Core's are in `mods/exile-core/src/main/resources/data/exile_core/exile/world_updates/`):

```json
{
  "epoch": 1,
  "note": "Tin ore joins the Act 1 table (#1234)",
  "dimensions": ["minecraft:overworld"],
  "replay": [
    "exile_ores:tin",
    { "feature": "exile_core:geothermal_vent_deep_dark", "max_inhabited_ticks": 6000 }
  ]
}
```

`dimensions` defaults to the Overworld. `replay` lists the new placed features (the ones the release's biome
modifiers add); leave it out if the update only needs unused land regenerated. Ores need no limit, since they only
replace stone. A feature that could land in a base (a vent, a boulder, a tree) takes `max_inhabited_ticks`: it is
replayed only where players spent at most that long (6,000 ticks is five minutes). Never renumber or delete a
shipped update; epochs only grow. The ledger is read once as the server starts.

**Cut mods' blocks (`rename_blocks`, #1569).** When a release cuts a mod (docs/progression/cuts.md), its blocks in old
land would load as air, since NeoForge drops a palette entry whose block is gone, leaving holes in builds and veins.
The release's update maps each such block to the one that replaces it:

```json
{
  "epoch": 3,
  "note": "Oldmod cut; its tin ore and marble carry over (#1234)",
  "rename_blocks": { "oldmod:tin_ore": "exile_ores:tin_ore", "oldmod:marble": "minecraft:calcite" }
}
```

Every kept stale chunk of the update's dimensions has those names rewritten in its stored section palettes, and in
the ids of its block entities, as it is read and before it is deserialised (`world/update/BlockRenames`); the catch-up
then stamps it current and it is saved renamed. A block's properties carry over where the new block has the same
ones; the rest take the new block's defaults. Renames across updates chain (a block renamed twice goes straight to its
last name) and land generated after the update is never touched. Items in containers, inventories and entities are
not renamed.

## How we look at it

`mods/exile-lens` is a dev-only client mod (not in the pack). With the worldgen stack on its runtime classpath,
`./gradlew runClient -PlensTour=survey` makes a fresh world, waits for it to load, flies to a ring of survey points
and fixed views, takes a screenshot at each with the HUD hidden at noon in clear weather, writes them to
`run/screenshots/lens-<tour>-*.png`, and quits. Tours are JSON in `mods/exile-lens/tours/` and run in spectator mode; `@biome <id>` flies to the nearest biome of that id (the `redwoods` tour uses it). The art thread and Ian
judge the shots; tuning goes back into the data packs.

**The world map** (Ian, 2026-12-01: "a web map that shows regions and biomes post world-generation").
`/exile_wilderness worldmap [step] [radius]` (op level 2) samples the dimension you stand in on a grid (16 blocks by
default, out to the Boundary Seas' wrapping square, or half the world border where there is no sea) and writes one
self-contained page, `<world>/exile_worldmap/<dimension>.html`, beside its data (`.json`, worldmap version 1). It asks
the level's own biome source at the land's height, as chunk generation does, so ungenerated land reads as it will
generate; the sea past the land's circle belongs to no ring or region, and anything past the wrap or the border is
left blank. In a ring-laid overworld it adds the rings and the named regions (`Geography`: title, kind, voice, peak). The
whole overworld disc takes a few minutes off the server thread (`world/worldmap/`).
- The page (`viewer.html` beside the classes) opens from disk with nothing else: drag and zoom, a readout of the
  column under the pointer (coordinates, height, biome, region, ring), layers for relief, region borders, names,
  rings and peaks, and biome colours from each biome's own climate (vanilla's grass colour map, water colour, ground
  kind) or one distinct hue each. A ledger beside it lists regions (kind, ring, area, peak), biomes (share of the land,
  rings they reach) and rings; choosing a row or clicking the map lights that land and flies to it.
- Heights come from `world/places/TerrainHeight`: the generator's own interpolated noise column with the aquifer and
  ore veins left out, which an aquifer only fills (water, lava or air) yet costs about half of `getBaseHeight`
  (profiled 2026-12-01). Region growth (`LevelTerrain`) reads the same. `/exile_wilderness worldmap probe` checks it
  against `getBaseHeight` on 4,000 random land columns and prints how often they agree and the time each takes.
- Opened without data it takes a `.json` the command wrote. `.claude/launch.json`'s `worldmap` serves
  `pack-run/worldmap/` for a local look.

## Who owns what

| Piece | Owner |
|---|---|
| Terrain, vanilla-plus biomes, redwoods (Exile Wilderness), ores, finite fluids, structure spacing, ruins, village pieces and pools, Exile Lens | This thread (world generation) |
| Dissonance, Verdigris Wilds, Starfall craters, Sunken Foundry, the Descent, portal lockout | Exile Frontier |
| Village simulation, Town Ledger block, settlements, roads built by towns | Exile Commons |
| Climate, soil, wells, pollution, loot rules | Exile Core |
| Textures and the palette | The art thread (`art/` in project files) |
