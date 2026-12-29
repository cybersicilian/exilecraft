# The layered globe

Ian, 2026-12-01: "the core of the overworld is the undergarden, and the core of that is the nether - and going down
gets you into those lower dimensions - and then can spit you out on the other side. We'll also need a small "core"
dimension where we'll put the end game content. The sunken foundry should descend you into the undergarden, and its
antipode should rise accordingly - these should be the only two ingress / egress points from the nether /
undergarden." The doors between layers are see-through, on a portal mod of our own (§ Exile Portals).

Status: **planned**, epic #1570. Ian's calls are in § Calls; everything else is a default (README rule 10).

## The layers

The overworld is a sphere of radius **3,189** (Ian, 2026-12-01: "a sphere with radius 3,189, not a circle with
radius 10,000"; half the Earth's, a block to 2 km), drawn as its azimuthal-equidistant map round the Foundry, the
north pole: a point's distance from the Foundry is its true distance from the pole, and the rim at pi x 3,189 =
**10,019** is the south pole. A great circle is 20,037 blocks. Every layer below is a smaller sphere round the same
centre, mapped the same way, so a dimension's portal scale is the ratio of its sphere to the crust's, and every
layer's disc is its pole distance (`sphere_radius` in `rings/overworld.json`; `BoundarySea.pole()`). The scales the pack already uses for the
Undergarden and the Nether are exactly the ones nested shells would give.

| Layer | Dimension | Scale | Disc radius | Sphere radius (fiction) | Acts |
|---|---|---|---|---|---|
| Sky | the Aether | 1:1 | 10,019 | (above the crust) | 5 to 7 |
| Cloud layer | **the Welkin** (new) | 1:1 | 10,019 | (above the crust) | 0 on |
| Crust | overworld | 1:1 | 10,019 (land to 9,763, then the Boundary Seas) | 3,189 | 0 to 9 |
| Hive | **the biter world** (MineTorio's) | 1:2 | 5,009 | 1,595 | 7 |
| Mantle | the Undergarden | 1:4 | 2,505 | 797 | 4 (catacombs 5) |
| Outer core | the Nether | 1:8 | 1,252 | 399 | 4 to 5 |
| Inner core | **the Core** (new) | 1:16 | 626 | 199 | 10 |

**Above the crust** the layers stack by altitude, not by scale (`docs/welkin.md`, #1610): the Welkin carries the
overworld's great mountains on through a cloud deck to y 1,295 at the same x, y and z, and the Aether's portal lights
only there. Rise to 293 to enter the Welkin; fall below 284 to leave it, both inside one cloud layer you see through.

Earth's order fits: a liquid outer core (the Nether's lava seas) round a solid inner core. The acts don't change.
The Undergarden was already Act 4 and the Nether Acts 4 to 5, so putting the Undergarden first moves no ledger rows.

**Topology.** The overworld wraps as the sphere does, over the south pole (Ian, 2026-12-01; it replaced the square
torus the Boundary Seas first had). Sail past the rim on any bearing and you come back in on the opposite bearing,
as far short of the rim as you went past it, still moving the same way on the map, which now heads toward the
Foundry: due south down one meridian, over the pole, due north up the other (`GlobeMap.overPole`, `SeaWrap`). Sail
straight out from the Foundry and you come home from the far side after one great circle, 20,037 blocks. Circling
the Foundry never wraps: that's sailing a parallel. The rim is a single point on the sphere but a circle on the map,
so the crossing is a seam: two ships crossing side by side change sides, as two ships sailing south on neighbouring
meridians do at a real pole. It lies in the middle of the Boundary Seas, open water with nothing on it to show the
seam. The map stretches east-west distances as it goes out (1.57 times at the equator, 5,009 out; much more near
the south pole), which a flat world can't avoid; distances out from the Foundry are true. Generation works on the
ball and only draws onto the map (§ Generated on the sphere). The lower layers are
plain discs with the edge wind and no wrap (default f): their rims are solid rock, where a tunnel dug over the seam
would come out beside the wrong rock.

## Generated on the sphere

Ian, 2026-12-01: "Let's reconfigure world generation to be a sphere topological." Epic #1612.

The game world is the sphere's azimuthal-equidistant map. Distance out from the Foundry is true. Along the rim the map
stretches by `1 / k`, where `k = sin(r / R) / (r / R)` and R is 3,189:

| Out from the Foundry | 2,500 | 5,009 (equator) | 7,800 | 9,000 | 9,488 |
|---|---|---|---|---|---|
| Stretch along the rim | 1.1× | 1.57× | 3.8× | 9× | 18× |

Content laid out on the flat map comes back onto the ball as slivers pinched into the south pole: regions, rivers,
roads and spacing all fan in round the Rising. So every generator works on the ball, and the map only draws it:

1. **Fields on the ball.** Terrain, climate and warp noise are sampled at the sphere point `toSphere(x, z)`, not at
   (x, z) (#1614). Ian, 2026-12-01: "we need to apply a distortion factor so it looks uniform as a sphere". So every
   noise is sampled this way, 2D and 3D, detail noise included, with no flat-map fallback. A 3D noise reads the
   block at `(R·xzScale + y·yScale)·n`, where n is the column's unit direction on the ball. A 2D field reads
   `R·xzScale·n`. Shifted noise moves along the column's local east and north. On the ball every feature then has
   the same size everywhere. On the map it is stretched by `1 / k` along the rim, which is the distortion the map
   must show.
2. **Great-circle distances.** Spacing, reach and path lengths are measured on the ball: `arc` for distances,
   `stepLen` for steps (#1613).
3. **Cells on the ball.** Ring and region cells come from a 3D jittered lattice whose centres are projected onto the
   surface; a point's cell is its nearest centre (#1615).
4. **Amounts count ball area.** Catchments weigh each column by `k` (#1616), and so do the biome niches RingNiches
   samples (#1639). Counted things are kept with
   probability `k`: regions, settlements, landmarks, structures and wayside finds (#1617, the `globe_density`
   placement modifier and the `globe_spread` structure placement). Structure sets on another mod's placement type
   (Moogs' `advanced_random_spread`, YUNG's, Goety's, Supplementaries'), or whose override another generator writes,
   keep their placement and are thinned by the structure_set tag `#exile_wilderness:thinned_on_the_ball` instead
   (`GlobeThinned`, #1628). `tools/worldgen/structure_spread.py` writes both and its `--check` fails while any
   overworld set on a spacing grid is left at the map's density. Per-block decoration that the player walks among stays per column: trees, ores, boulders
   and grass.

**What it means in game.** Past the equator, everything runs long east-west, as a map's polar regions do. Mountains,
lakes and regions are 4 to 9 times longer along the rim than out from the Foundry, so the outer rings play as belts.
The rings keep their radii, acts and travel times. But their share of the ball shrinks: the Wake is 3.5% of it, the
Settling 17%, the Frontier 35.6%, the Hardlands 32% and the Outlands 11.6% (39% of the map). So the outer rings hold
fewer regions, settlements and landmarks per block walked. RingAudit must still place every gating biome family
(#1615).

**Land and sea** (Ian, 2026-12-01: "make the world more land", "go for 65% land"; #1673). The ball is 35% sea
inside the shore band, by ball area, on every seed: `boundary_sea.sea_share` in rings/overworld.json. `SeaShare` lifts
the Boundary Seas' eased continentalness (`SeaContinents.lift`, the same move as raising Tectonic's `ocean_offset`)
until 3,000 points spread evenly on the ball give that share, so the coasts stay the noise's own. A column is sea
when the final terrain has no ground at the water's top (sea level less one) nor 12 blocks above it; the old
preliminary-surface test read about 20 points wetter than the exported surface (80% against 58% on seed
7345393490440590965), counting low coasts as sea. Without `sea_share` the ball keeps the share the flat map gives
the seed, by scaling the continents' broadest noise. Round the Foundry, `boundary_sea.home` makes the Wake mostly land,
its deepest seas left as sea (docs/worldgen.md § The home land). The log line "Generated on the sphere: ... lifted by"
gives each world's numbers, and a warning follows it when the share wasn't reached.

**Measuring.** `/exile_wilderness sphere bench [r] [chunks]` (op 2) times noise fill and biomes for the same fresh
chunks round a parallel, flat map against ball, in one running server, and counts noise reads per chunk: the ball's
terrain differs, and splines read some noises only on some ground, so a cost per read separates the warp's own cost
from the terrain's (#1637). `/exile_wilderness sphere survey [points]` gives the share of sea by ring and land
heights, by ball area, flat against ball.

**Still laid on the map, on purpose** (#1638). After #1614 every noise is read on the ball, but a few pieces of
generation still lay themselves out on the flat map. Each stays that way deliberately:

| What | On the map because | What it does near the rim |
|---|---|---|
| The aquifer cell grid (vanilla's `NoiseBasedAquifer`, cells of 16×12×16) | Its noises (barrier, floodedness, spread, lava) are on the ball; only the grid that picks each cell's water level is square on the map. It is underground detail the player walks among, like per-block decoration (rule 4), and moving it means replacing vanilla's aquifer | Pockets of water are cut finer along the rim, up to 5× at r 9,000 |
| Carvers (canyons and old-style caves) | Per-chunk random walks: underground detail the player walks among, measured in the blocks walked, so they stay per chunk like per-block decoration | About 1/k more carver starts per area of ball along the rim |
| Ore veins' per-block randomness | Nothing to move: the per-block draw (ore or filler, raw-ore blocks) has no scale, so reading it at the map's block or the ball's gives the same spread. The vein noises themselves are on the ball | None |
| `old_blended_noise`'s vertical smear | `SphereBlended` drops it: the smear quantizes the lattice's y, which points along the radius only at the Foundry | The base terrain's texture differs slightly from vanilla's everywhere |
| Shells | A 3D noise reads `(R·xzScale + y·yScale)·n`, so each height is its own concentric shell, as on a real ball: about 6% finer at build height than at bedrock in the overworld, about 20% in the Undergarden and Nether, more in the Core | None by radius: the difference is by height, the same at every r |
| Other mods' density function types | Left as they are and named in the boot's warning ("keeps … as they are"). The only known one is `lithostitched:fast_noise`, in Tectonic's off-by-default jungle pillars. The BC2027 boot (pack-run/server-bc2027) warned of none, and no climate field was left on the map | Whatever such a type reads stays on the map |
| The End | Not a layer of the globe: it keeps its own origin (§ Coordinates) and stays flat | None |

**Reference.** `tools/globe/` draws a real world-map export (`/exile_wilderness worldmap`, docs/worldmap.md) on a
3D cutaway globe. The world forms as a reveal, from noise to the finished map. It simulates nothing: what the export
lacks, it doesn't show. `js/sphere.js` holds the primitives that #1613 ported to `GlobeMap`. The old generator in
`tools/globe/` stays as the reference implementation of these rules (its README lists it).

The lower layers follow the same rules on their own spheres (#1618). They still don't wrap (default f).

## Coordinates

Ian, 2026-12-01: "convert coordinates as far as display goes to latitude, longitude, altitude". Blocks stay the game's
own (commands, data, `/tp` and command output keep x, y, z); every place shown to a player on the globe reads as
latitude, longitude and altitude.

- **Latitude** falls evenly with distance from the Foundry: 90° N at the Foundry, 0° at half the pole distance (5,009
  out), 90° S at the rim (10,019). One degree is about 55.7 blocks north-south.
- **Longitude** is the angle round the Foundry, east positive. 0° is the meridian running due south (+z) of the
  Foundry, where the map's compass and the globe's agree: north toward the Foundry, east toward +x. It runs 90° E
  along +x, 90° W along −x and 180° due north (−z). A point in the margin past the rim reads as the point that far
  short of it on the opposite bearing.
- **Altitude** is metres (blocks) above the layer's sea level; the Welkin reads from the overworld's, since it shares
  the overworld's heights.
- **Every layer** that maps the sphere (`rings/dimensions.json`: a listed disc that follows the overworld's centre: the
  Undergarden, the Nether, the Core, the Welkin, the Aether, the Otherside and the biter world) uses its own pole
  distance, so the point under a spot has that spot's latitude and longitude in every layer. Dimensions centred on
  their own origin (the End, the Twilight Forest, the Quiet, Cyberspace, the moon), unlisted ones and a world without
  the Boundary Seas keep showing x, y and z.

Where: the rule is `world/Geo` in `libs/exile-rules` (tested); Exile Wilderness publishes each dimension's frame at
server start (`world/globe/GlobeFrames`) and Exile Core sends them to every client (`geo/GeoFrames`, `geo/GeoText`).
Shown on vanilla's F3 in creative and spectator (`geo/client/GeoClient`; in survival F3 is the instrument roll, whose
sextant, theodolite and GPS read it), BetterF3’s coordinate lines, the optional Sodium Extra readout in Creative and Spectator,
and the Gravestone obituary (Exile Compat
`mixin/betterf3`, `mixin/gravestone`), the Ledger's places and library finds, and both web maps (`tools/globe`,
the world map viewer), which keep the blocks beside it in grey. Directions (F3's Facing, the Ledger's "a way NE")
keep the map's compass (Ian, #1630): north is −z, where the vanilla compass agrees. The sun now follows the globe
([sky.md](sky.md)) and rises where its sky shows, so it agrees with the map's compass on the prime meridian and round the Foundry; headings
keep the map's compass all the same (Ian, [#1690](https://github.com/cybersicilian/exilecraft/issues/1690)).

## The sky

The sun, moon and stars stand where they would over each place on the sphere, and day and night follow the sun over
you, with more day than night everywhere: the sky's pole is turned off the Foundry so the starting area has a day of
its own, and the prime meridian's equator at an equinox has vanilla's day tick for tick. See [sky.md](sky.md).

## Climate by latitude

Ian, 2026-12-11 (#3372): "Full latitude climate". Ian, 2026-12-13, on what that would move: lower the weight so
**latitude only tints**. Both poles run a little cooler and the equator ring (5,009 out) a little warmer; the climate
map's own noise still decides each column's band, and no ring's palette moves. **On in the ring data (2026-12-13, not
compiled, not seen on a map).**

- **Rule:** exile-rules `world/LatitudeClimate` (`LatitudeClimateTest`). A column `r` blocks from (0, 0) stands at
  latitude 90 degrees less its arc on the sphere. Its climate temperature becomes the map's own noise blended toward
  the latitude's target (`pole` at 90 north or south, `equator` at 0, by the sun's cosine) at `weight`; the rest stays
  noise, so a band's edge is ragged. Wetness and the ground's shape are untouched, so terrain doesn't move.
- **Wiring:** Wilderness `world/rings/LatitudeSampler` gives the climate map a sampler with that temperature;
  `RingBiomeSource.climate` uses it for every column, and `RingInstaller` and `RingAudit` read the map through it, so
  niches, anchors and the audit see the same climate the world is laid with.
- **The pack's setting:** the `latitude_climate` block in `rings/overworld.json`,
  `{"weight": 0.15, "equator": 0.75, "pole": -0.75}` (`LatitudeClimate.TINT`). Adding it changed the ring cache's
  key, so niches and anchors are sampled again on the next start. With no block nothing is tinted.
- **What keeps it a tint:** `LatitudeClimate.TINT_MAX` (0.16). Up to that weight a column the noise makes frozen
  still reads frozen on the equator and one it makes hot still reads hot at a pole, so every band is found at every
  latitude (`tints()`, held by the test). No home ground is set: at this weight the Wake needs none.

What the tint does to a column with no noise of its own (the lean), ring by ring:

| Ring | Blocks out | Latitude | Latitude's target | Lean on the temperature | Guaranteed biomes |
| --- | --- | --- | --- | --- | --- |
| Wake | 0 to 1,200 | 90 to 68 N | -0.75 to -0.20 | -0.11 to -0.03 | kept |
| Settling | 1,200 to 3,000 | 68 to 36 N | -0.20 to 0.46 | -0.03 to +0.07 | kept |
| Frontier | 3,000 to 5,400 | 36 N to 7 S | 0.46 to 0.75 | +0.07 to +0.11 | kept |
| Hardlands | 5,400 to 7,800 | 7 to 50 S | 0.74 to 0.21 | +0.11 to +0.03 | kept: its snow biomes still find frozen ground, a little less of it |
| Outlands | 7,800 to 9,763 | 50 to 85 S | 0.21 to -0.63 | +0.03 to -0.09 | kept |

A climate band is 0.30 to 0.35 wide, so the largest lean is a third of a band. The full version (weight 0.75) would
have made the Hardlands hot to temperate and thrown out their five snow biomes, and the Wake polar; that is what
Ian's answer avoids, and why no act's biomes are moved.

**To see on Ian's build:** a world-map export where snow and ice are a little commoner toward both poles and hot
biomes toward the equator ring, with every ring's guaranteed biomes still placed, and `biome_audit.py --check`.

## The poles

The ways between the overworld and the underground are the two poles and the Outlands' burrows down into the hive
(§ Burrows).

- **North: the Descent** (Exile Frontier). The Foundry's floor opens onto the **Undergarden**, not the Nether, at
  Undergarden (0, y, 0), with the Ascent gate beside the landing. The Nether is reached only by going down through
  the Undergarden's floor. Undergarden portal frames never light, as Nether frames already don't
  (`NetherPortalLockout`).
- **South: the Rising.** The Foundry sits at the centre, so its antipode is the whole rim of the disc. A sphere's
  south pole is one point, but on the map it is the full circle. The south pole is set **due south** (+z) on
  every layer's rim:
  - In the overworld at (0, 9,876), in the Boundary Seas 143 blocks short of the pole. The Rising comes up there as
    the bore of the **Stellar Cannon**, with the Vigil, Maserrinth's city of the dead, round it
    ([stellar-cannon.md](stellar-cannon.md)). The lower mouths are the Cannon's barrel and breech.
  - In the lower layers, a mouth 16 blocks inside each rim: Undergarden (0, 2,488), Nether (0, 1,236),
    Core (0, 610).

  Each mouth leads up to the next layer's mouth (Ian's call 3), so an Act 4 player can cross 2,505 blocks of
  Undergarden and come up in the Outlands. The only thing stopping them is danger.
  - *Default:* the hatch (the tompion, at the foot of the Cannon's bore) opens from below first. Once someone has come up through it, it works both ways.
    That keeps the Foundry Keeper as the only first way down.

## Going down

- **Through a floor.** The hive's floor opens onto the Undergarden's roof (one way: the roof stays bedrock), the
  Undergarden's floor onto the Nether's roof, and the Nether's floor onto the Core's roof, wherever a player digs
  through. Going down at (x, z) comes out at (x/2, z/2) in the layer below. Going up
  through a roof at (x, z) comes out at (2x, 2z) in the layer above.
- **Soft gates, no flags.** The bottom of each floor is a seam rock that takes that layer's pick: Act 7 for the hive's floor, Act 4 for the
  Undergarden's floor and endgame for the Nether's floor. The wrong pick (or a hand) doesn't wear
  through at all (Ian's Q4, 2026-12-16): no break speed, a break cancelled with the wrong-tool mark (`SeamRefusal`).
  Before, it only dropped nothing and was slow. The gate is still the tool and its tags, never a flag.

**On plain teleports (built, #1574, #1575).** Exile Wilderness's `world/globe` package:

- **Seams.** `LayerSeamFeature` swaps the bedrock in the bottom and top six layers for seam rock wherever a floor
  or roof opens onto another layer: the hive's floor, the Undergarden's floor, the Nether's roof and floor, and the
  Core's roof and floor. The overworld's floor and the Undergarden's roof stay bedrock: the overworld meets the
  underground only at the poles and the burrows, and the hive's floor opens one way. It runs from the biome
  modifier `layer_seams` (tag `#exile_wilderness:has_layer_seams`, which takes the overworld's biomes for the hive,
  whose biomes they are), and the world updates `globe_seams` and `hive_burrows` replay it into land generated
  before them. Hive seam: starsteel, adamant or a tier-8 Tinkers head (Act 7); it shares mantle seam art. Mantle seam: `needs_iron_tool` (Act 4). Core seam:
  `needs_diamond_tool` and `#exile_tinkers:needs_tier_8_tool` (Enderite, Act 8). A wrong pick mines them slowly
  with no drops, as Exile Tinkers' tier 8 does: a soft gate.
- **Roof height.** The roof's top is read from the generator's noise settings, not the dimension type, because
  Amplified Nether raises the Nether's noise to 256 high and keeps vanilla's logical height of 128. The Nether's
  roof seam is therefore at 250 to 255.
- **Down.** Anything below a layer's floor (y < min - 1) is moved at the end of that server tick, at half its
  x and z, into a hollow just under the next layer's roof band.
- **Up.** A player who breaks the top block of a seamed roof from below climbs to twice their x and z, into a
  hollow just over the floor band of the layer above.
- **Through the centre.** Falling through the Core's floor lands at the antipode in the Core (`GlobeMap.antipode`,
  radius 626, `GlobeLayers.coreRadius`), above the floor, with yaw turned to 180 - yaw.
- **Arrivals.** Each arrival is a 3x3x3 hollow walled in that layer's rock (depthrock, blackstone, stone), with a
  lantern in one corner. A second crossing to the same spot finds the lantern and reuses the hollow, so it never
  carves through what a player built. The player digs out from there. Nothing lands in lava or over a drop.
- **Not yet:** a see-through hole (Exile Portals, #1572) and a hollow that keeps the player falling. GameTests in
  `GlobeGameTest` cover the seams, each scale and the turn through the centre. `GlobeMapTest` (JUnit) covers the
  antipode map.

## Burrows

Ian, 2026-12-03: "I'd like Biter nests to be scattered around the world that are portals to the biter world rather
than other normal portals", and "It should be canonically between the undergarden and the underground, and you should
be able to access the undergarden from it". By card: burrows only in the Outlands (Act 7), and MineTorio's dimension
gate is cut ([#1952](https://github.com/cybersicilian/exilecraft/issues/1952)).

- **The hive** is MineTorio's biter world (`minetorio:biter_dimension`), the globe's layer between the crust and the
  mantle at **1:2** (`GlobeLayers.HIVE`; border 5,009 in `rings/dimensions.json`; `coordinate_scale` 2 in
  `datapacks/exile-world`, so maps and waypoints read it at 1:2). Its look is MineTorio's own, sky and all.
- **Burrows** are its only doors from the overworld. A burrow is a biter nest: a 3x3 shaft nine blocks down under
  a mound of packed mud and old bones, guarded by three of MineTorio's biter spawners, so its biters, worms and
  blight come with it. They stand on dry land from the Outlands ring (7,800) out, about one per 1,500 chunks of
  ball (`placed_feature/burrow.json`, `globe_density`), so they lead to 3,900 to 4,882 out in the hive.
- **Through.** At the shaft's foot lies the mouth (`exile_wilderness:burrow`): unseen, unbreakable, no item. Drop
  onto it and you come out on the rim of the matching burrow in the hive at (x/2, z/2), dug the first time anyone
  comes through (unguarded: the hive has nests enough). That one leads back up to (2x, 2z), by the burrow you went
  down. Players only; biters and items stay at the foot. `Burrows`, `BurrowCrossing`.
- **Known to the guides (#2764).** A burrow is a placed feature, so nothing can locate one later: each is written
  down as it is dug (`BurrowIndex`, saved with the overworld) or when a player first drops through one, and cavern
  towns' guides sell the way to one within 3,000 blocks (`BurrowWays`, through Core's `Descents`).
- **On to the Undergarden.** The hive's floor is mantle seam (iron pick, Act 4), and digging through it lands at
  (x/2, z/2) under the Undergarden's roof, as any floor does (§ Going down). It opens **one way**: the Undergarden's
  roof stays bedrock, so nobody climbs from the Undergarden (Act 4) into the hive (Act 7). Back up is the Ascent or
  the Rising.
- **Past MineTorio's guard.** MineTorio cancels every crossing of its biter world that its own gate doesn't make, so
  the globe's crossings run inside `DeliberateTravel`, which lifts that one cancel for them alone.
- **The gate's things.** The dimension gate, its frame and the Biter Frame are cut (ledger, `factory-sim.csv`); the
  nest horn, worm resin and biter carapace that built the frame are alchemy ingredients now (Thorn, Sapping and Bane
  Oil, `biter_parts.json`).
- **Not yet:** the Rising's hive mouth (#1576) and a see-through shaft (Exile Portals, #1572). Seen in a client:
  #1952.

## Through the centre

The Core's floor faces the very centre. A hole dug through it at distance c on a bearing opens onto the underside of
the floor on the opposite side, at **626 - c on the bearing + 180°**. The player goes down, turns over, and comes up
(`SeeThroughPortals.Turn.FLIP`: the half turn about the east-west axis, which keeps the player unmirrored). This map
is its own inverse. It sends the centre column to the south pole (the Rising's Core mouth), so the polar axis runs
on from the Foundry:

Descent → Undergarden centre → Nether centre → Core centre → through the centre → Core south pole → the Rising →
the overworld's south pole.

From anywhere else, crossing the centre comes out in the Core's far half. From there a player climbs the roofs at
twice the coordinates each time, back to the Undergarden, and leaves by either pole.

In the overworld's own terms, the antipode of a point at distance r on a bearing is 10,019 - r on the opposite
bearing. The Wake (0 to 1,200) sits opposite the Boundary Seas and the outer Outlands (8,819 to 10,019).

## The Core

A small dimension for the endgame (Act 10). This plan gives it a disc of 626 (1:16 of the pole's 10,019), a roof the Nether's floor opens onto,
and a floor at the very centre. The endgame content gets its own plan.

Built (#1575): `exile_wilderness:core`, which is 192 high (-64 to 127), always dark, ultrawarm and without beds. It
has one fixed biome, `exile_wilderness:core`, which is empty until the endgame plan fills it. Its noise is vanilla's
cave settings with deepslate for stone and a lava sea at -40. Its world border is 1:16 (`rings/dimensions.json`).
Nothing but the Nether's floor leads in.

**Its heart: the Hearth and Kaplan's Keep** (Ian, 2026-12-03: "The final boss that you fight in the Core is Kaplan,
Lieutenant of Einhar. There should be a massive, imposing, Bowser-esque arena in the core."; [#1942](https://github.com/cybersicilian/exilecraft/issues/1942)). At the centre a
cavern 300 blocks across and 150 high is carved into the Core's terrain over its lava sea (the density function
`exile_wilderness:hollow` wraps the noise's final density). A rock plinth stands in it with the Pit open through it,
and on the plinth is Kaplan's Keep (`exile_wilderness:kaplans_keep`): a Causeway over the lava, two colossi, a
curtain and towers, the colliers' Bailey, and the Pit Hall, where the Great Span crosses the Pit to his throne. The
fight and every position are in [bosses/23-kaplan.md](bosses/23-kaplan.md). New Core chunks only; seen in a client: [#1943](https://github.com/cybersicilian/exilecraft/issues/1943).

## Exile Portals

Immersive Portals left the pack for its cost (#1228): it reroutes every block raycast, overwrites entity tracking,
runs extra world renderers, and needed four patches against Sable. Ian (2026-12-01): see-through portals are
"specifically for this case; portals to other realms; and ziggurats", and "feel free to make your own version since
we can constrain and optimize it for very specific cases". `mods/exile-portals` is that version. It is the
implementation behind Exile Core's `compat/portals/SeeThroughPortals`, so every caller keeps its plain teleport when
the mod is absent.

| Constraint | What it saves |
|---|---|
| Windows only: static, axis-aligned rectangles up to 8x8, each with a far end and a `Turn` (NONE, FLIP, YAW_*) | No moving or rotating portal math. Dimensions scale only where the far end is, never local geometry |
| The far side is a box: a few chunks round the far end, ticketed only while a player is within 64 blocks; sections sent once, then block deltas | No second client world and no extra chunk manager |
| One mesh per window, drawn through a stencil after solid terrain; at most two windows a frame, nearest first | Bounded frame cost |
| No recursion: a window seen through a window shows its glow | No nested render passes |
| Crossing: the server moves a player when their eyes cross the plane, keeping speed and heading turned by the window's Turn. The client skips the loading screen and draws the far box until the chunks arrive. Items and mobs cross by plain teleport | No cross-dimension entity tracking |
| No global hooks: no raycast or entity-tracking overwrites, no Sable patches | What sank Immersive Portals |

**The spike (#1571, `mods/exile-portals-spike`): go, with changes.**

- **With Sodium, the stencil window works.** It costs 0.1 ms GPU and 0.5 ms CPU for an 83k-quad box. A crossing
  skips the loading screen and draws the far box until the player's section compiles, about 230 ms later. The scene is
  the same on both sides, so the only artefact is one hitch at the level switch.
- **With Iris and Exile Lantern, the stencil still works, but the pack lights the far side by the near world's
  rules.** A sky-less cave seen from the overworld goes soot-black, and drawing it costs about 1 ms GPU. The unshaded
  draw beats the glow as the fallback: GLOW is invisible under the pack's composite.

What #1572 takes from the spike:

1. **The far world's lightmap** goes with every window.
2. **Under shaders, an unshaded far image** is composited after the pack. It must keep the held item in front.
   Under Exile Lantern the stencil draw is back (#1601, written 2026-12-09, not yet booted): the mod sets the pack's
   `exileWindow` uniform (1 + the far world's `DIM_*` code) on the terrain program while the far mesh draws, and the
   pack lights it with that world's ambient and sun, and composite fogs it with that world's fog
   (`mods/exile-portals/.../client/LanternWindow.java`, `lib/lighting.glsl`, `fogOf` in `lib/atmosphere.glsl`).
   Another shader pack, which doesn't declare the uniform, keeps the flat fallback.
3. **The far mesh is culled** to the view through the window.
4. **Remeshing is per section.** The spike's whole-box rebuild took 426 ms.
5. **Meshes are built in the active renderer's vertex format.** Iris swaps in its 52-byte terrain format inside
   world passes.
6. **Sounds carry across the crossing.** `Minecraft.setLevel` stops them all. Written (#2993,
   `mixin/MinecraftSoundCarryMixin`): on a crossing only place-bound sounds (blocks, creatures, weather, jukeboxes)
   stop; music, ambience and the player's own sounds play on.
7. **The client predicts the camera dip** through the plane.

**The one blocker was crossing with shaders on.** Iris destroys and recompiles its whole pipeline on every dimension
change, 2.3 to 3.7 s on Ian's Mac. It does this even when `dimension.properties` maps both worlds to one folder, and no
screen trick hides it.

**Ian's call (#1611, 2026-12-11): "Fix it with a mixin". Written 2026-12-13, not compiled, not seen in a client.**
Exile Portals keeps Iris's pipelines for the one level change a crossing makes (`client/IrisPipelines`):
- `mixin/IrisPipelineManagerMixin` (client, pseudo, not required) asks at the head of Iris's
  `PipelineManager.destroyPipeline()`. It is skipped once per crossing, and only when the client already stands in the
  window's far world, so `pipelinesPerDimension` then serves the far world's pipeline. Any other dimension change and
  every shader reload destroy them as before.
- The far world's pipeline is compiled ahead of time when a window into another world opens for the player (within 64
  blocks of it, shaders on): the two to four seconds are spent once, in front of the door, and Iris is put back on the
  near world's pipeline.
- Iris is reached by reflection, so the mod builds without it. A wrong name logs once and Iris rebuilds as it always
  did. `-Dexile_portals.iris.rebuild=true` turns it off.
- Cost: one more pipeline's render targets in VRAM per far world seen (tens of MB at 3456x2168), until the next
  ordinary dimension change or shader reload.
- To check in a client with Exile Lantern on: an Overworld, Undergarden, Overworld round trip has no frame over 100 ms
  after the pre-warm; the shadow map, `worldTime` and the DIMENSION-dependent look are right on the reused pipeline;
  terrain draws with the arriving world's programs; VRAM growth is measured.

**Consumers:** the Descent and Ascent; the seams, the Core's floor and the Rising; realm portals (the Twilight Forest
pool and the other realm gates); the ziggurat's lit Egress Stone, which shows the foot. Factory doors keep their
teleport. The Fold (#681, #721) needs mirrors, scaling and loops, which this design leaves out on purpose.

## Phases

1. #1571 Exile Portals spike, a remote-volume window under Sodium and Iris. Done 2026-12-01: go, with changes
   (§ Exile Portals).
2. #1572 Exile Portals: windows, far-side sync, render and crossing. **Written** (2026-12-09, `mods/exile-portals`), not yet compiled or booted. Follow-ups written 2026-12-13 (#2993): sound carry-over, far light after block changes, a pool's way back cut to its cells; the far image under a shader pack other than Exile Lantern stays a flat glow.
3. #1573 the Descent lands in the Undergarden; Undergarden portals never light. **Built** (15e1b7fb): Exile Frontier `foundry/Below`, landing at (0, 48, 0); `NetherPortalLockout` denies both Catalysts.
4. #1574 layer seams: dig through a floor into the layer below. **Built** (01344283).
5. #1575 the Core dimension and the crossing through the centre. **Built** (01344283).
6. #1576 the Rising, the south-pole shaft with mouths in every layer. The overworld's mouth is **built** as the
   Stellar Cannon's muzzle and the Vigil (2026-12-03, [stellar-cannon.md](stellar-cannon.md)); the lower mouths and
   the crossings are not.
7. #1577 realm portals and the ziggurat's Egress on Exile Portals. The Twilight Forest pool (`compat/twilight`) and
   the ziggurat's lit Egress Stone (Exile Frontier `ziggurat/ZigguratEgressWindow`) are **written**, uncompiled; the
   other realm gates are not.
   Left (2026-12-10): the Aether portal (`aether`) and the Otherside portal (`deeperdarker`) are the pack's other
   realm gates. Each needs a `TwilightPortalLitMixin`-style hook plus `TwilightPools`' convert path, but the jars
   aren't in this checkout, so the lit-portal method names can't be checked: read them from the pack jars first. The
   pack has no biter-world mod, so there is no burrow gate to convert; the Outlands burrows are Exile's own (`Descents`).

#1573, #1574 and #1575 use plain teleports; the Rising's lower mouths and crossings (#1576) are written, not compiled (2026-12-13:
`world/globe/RisingCrossing`, docs/stellar-cannon.md).
See-through seams and the Rising remain to be integrated and verified. Their GameTests are written but not yet run.
Follow-ups: #1592 seam art, #1593 cutting the Catalysts from the ledger, #1594 the Slag Regent's Forge on the Nether's polar axis.

## Calls

Ian's, 2026-12-01:

1. **The layers:** overworld, then the Undergarden, then the Nether, then a small Core dimension for the endgame.
2. **The poles:** the Foundry descends into the Undergarden; its antipode rises. These are the only two ways between
   the overworld and the underground.
3. **The Rising's mouths** (card): at every layer's rim, not only from the Core. Recommended was "only from the
   Core", which would have kept the Outlands out of reach from the Undergarden; Ian chose access, gated by danger.
4. **The Core's size** (card): 1:16, radius 625 (626 once the overworld became a sphere of 3,189).
5. **See-through portals:** our own constrained mod (Exile Portals), for the globe, realm portals and ziggurats.
6. **The hive** (2026-12-03): MineTorio's biter world is the layer between the crust and the Undergarden, reached by
   biter-nest burrows instead of a portal, and it opens onto the Undergarden. Burrows only in the Outlands (card;
   recommended was the Frontier ring, Act 3); the dimension gate is cut (card). The Undergarden's roof staying
   bedrock (one way down) is a default that keeps the hive at Act 7.
   Immersive Portals stays out (#1228).
6. **Generated on the sphere** (card, Other): "Let's reconfigure world generation to be a sphere topological."
   Read as "everything on the sphere", terrain included: every generator works on the ball and the map only draws it
   (§ Generated on the sphere, #1612). The card's options were big features only (recommended; hills and rivers
   would stay block-scale on the map), everything, or keeping the game on the disc.

Defaults applied:

- a. The south pole is due south (+z) on every rim (for the Rising; a ship crosses the overworld's pole anywhere).
- b. The Rising is a sea stack in the Boundary Seas at (0, 10,000), 19 blocks short of the pole. *Superseded*
  (Ian, 2026-12-03): the Rising is the Stellar Cannon, its muzzle at (0, 9,876) with the Vigil round it
  ([stellar-cannon.md](stellar-cannon.md)).
- c. The overworld hatch opens from below first.
- d. Seams open anywhere a floor is dug through, with the scales above. Seam rock takes an Act 4 pick in the
  Undergarden and an endgame pick in the Nether.
- e. Acts unchanged; no ledger rows move.
- f. The lower layers don't wrap; they keep the edge wind.
- g. Worlds whose Descent already opened onto the Nether are re-pointed on start.
- h. Design call "undergarden" 3 (its portal frame of deepslate masonry) is superseded: the frame never lights.
