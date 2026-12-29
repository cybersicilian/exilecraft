# The Welkin: above the clouds

Ian, 2026-12-01: "I would like mountains of a certain size to peak through a cloud layer, so we can have them go much,
much taller than the world would typically allow - able to fly up there, and to get to the aether; you have to build
your portal up there", then "(so the "cloud layer" would be a separate dimension below the aether)".

Status: **built, not yet seen in a client** (epic #1610; open work in § Open work). The cloud layer and see-through
crossing replaced the cloud banks on 2026-12-02 (#1887). Ian's words are the calls; everything else is a
default (README rule 10) recorded in `docs/progression/DESIGN-CALLS.md` ("The Welkin").

## The sky's layers

The layered globe (`docs/globe.md`) stacks dimensions under the overworld. The Welkin starts the stack above it.

| Layer | Dimension | Heights | How you cross |
|---|---|---|---|
| Aether | `aether:the_aether` | Aether's own | Up: an Aether portal, lit only in the Welkin. Down: the portal, or fall out of the Aether |
| Cloud layer | **the Welkin** (`exile_wilderness:welkin`) | 272 to 1,295 | Down: fall below 284 |
| Crust | overworld | -64 to 320 | Up: rise to 293 by any means |

The Welkin has the same x, z and y as the overworld (1:1, no offset), so F3 shows true altitude all the way up. The
world's build limit is still 320. Above it, the Welkin carries the mountains on for another thousand blocks.

## The cloud layer

Ian, 2026-12-02, on the first look: "The top of tall mountains have a cloud skybox around them - I would ideally
actually like it to be the immersive portals type dimension", then, by card: "Just have a robust cloud layer, with a
see-through seam occluded by clouds". So the two dimensions meet inside one cloud layer over the whole world, and you
see through the seam: inside the cloud there is fog, never a whiteout, and the terrain goes on in sight across the
crossing. The cloud hides only where each world stops.

- **From below** (overworld): the layer's underside stands at **256** over the whole sky, about two thirds cloud over
  the lowlands, broken by a slow noise that drifts east, so the sun still comes through (`CloudCover.broken`). Over
  every chunk whose ground reaches 256, and far enough round it, the layer is **closed**: no line of sight from under
  it passes beside a mountain to where the overworld stops at 320 (`CloudCover.reach`: 0.8 of the render distance
  plus a chunk, 170 blocks at 12 chunks, thinning into the broken layer over 96 more). Only ground counts: a column is
  followed 128 blocks down, and an island, a skyland or a tower that reaches 256 closes no cloud. The underside is
  darker where the cloud is thick and curls up a few blocks where it thins. Climbing toward it the fog closes from 240,
  and the underside fades out over the last 6 blocks under it, so you rise into the cloud rather than through a sheet.
- **Inside the cloud** (both dimensions): you see **18 blocks** (`DeckRules.IN_CLOUD`). The overworld stops at 320
  and the Welkin at its floor, 272; the fog always ends 2 blocks short of either (`DeckRules.fog`), so their edges
  are never in sight, a fast flyer's overshoot included.
- **The crossing**: anything that rises to **293** in the overworld is moved to the Welkin at the same x, y, z, with its
  speed, heading, fall distance and riders. Anything that falls below **284** in the Welkin is moved back the same way.
  Both lie in the middle of the band where the two worlds hold the same terrain (272 to 320) and under the sea's top,
  so you cross in cloud on both sides with the same slope around you. The 9 blocks between are the hysteresis, so
  nothing flickers between the two and there is room to build without changing worlds (it was 3, with 290, until
  2026-12-17). A player on foot never crosses upward in the middle of a jump: they cross when they land, or 5 blocks
  higher regardless (`Welkin.JUMP_ROOM`). The terrain screen does not open in the cloud (`client/sky/DeckCrossingScreen`,
  240 to 320, so held keys stay held), and the far side's chunks round a player are made ready from 240 up and from
  320 down (`SkyCrossing.ready`).
- **From above** (Welkin): the layer's top is a sea of cloud at **296**, closed to the horizon. Rising out of the
  cloud the sea fades in over the first 6 blocks above it, and the fog clears by 320.

**Two heights of cloud, one sky** (Ian, 2026-12-07: "we do need to improve the cloud cover"; his screenshot showed
three cloud renderers tangled; then "Cut Better Clouds", #2668). WS&T's storm clouds hang at 200
(`Cloud_Layer0_Height` in `pack/config/Weather2/Misc.toml`; the default, 264, put its sprites through the underside,
which cut them into hard-edged rectangles), and this layer's underside stands at 256 over them. Vanilla's clouds don't
draw in the overworld (`mixin/OwnCloudsMixin`); in the Welkin they are the cloud sea's tops. The underside's texture
is a soft field of billows 50 to 200 blocks wide, linear filtered, one repeat per 768 blocks
(`tools/textures/cloud_deck.py`); the old streaky 64 px tile, repeated every 96 blocks, aliased into a ripple toward
the horizon.

The layer is broken from below and closed from above. Each side sees only its own face, so nobody sees the two
disagree; from above, a break would look down on the Welkin's empty floor.

**Why the walk is seamless.** The Welkin's terrain is the overworld's own: when the overworld loads, Exile Wilderness
wires its noise once, and the Welkin adopts the same router and climate sampler. A slope at y 275 is the same slope
in both dimensions, so you walk up through the cloud and keep walking. Above the overworld's top (320) the same
function simply carries on.

### The shared band

Ian, 2026-12-17: "we need some way to make sure the player can place blocks / not fall down without wanting to, so
maybe there should be a few blocks of vertical overlap". The two worlds already overlapped from 272 to 320, but only in
terrain: what a player built stood on one side, so a tower, stair or bridge was gone the moment they crossed. Now the
band is **one place** (`world/sky/SkyBand`, fed by `mixin/SkyBandMixin`): place or break a block there in either world
and it is placed or broken in both.

- **One rule.** When a cell changes from A to B on one side, the other side's becomes B if it was A. Where the two
  differ (a tree on one side only, an old build) nothing is touched, so nothing is ever overwritten.
- **A mirrored pair is one block.** Breaking either drops once and takes both; pistons and explosions too.
- **No copy:** block entities (chests, machines), liquids, portals, fire, redstone's sources and pistons, falling
  blocks, and `#exile_wilderness:stays_on_its_side` (scaffolding, leaves, saplings, Dynamic Trees' branches). Cross
  standing on one of these, either way, and its top 3x3 is rebuilt in snow on the far side where that side is air.
- **Unloaded far side:** the change waits, saved with its world (`exile_wilderness_sky_band`), until that chunk loads.

## Mountains of a certain size

Tectonic shapes the overworld from a 2D *offset*: the ground lies near y = 128 × (1 + offset). The wiring wraps that
offset in `exile_wilderness:uplift`, which leaves every column below a natural height alone and lifts those above it:

    lift = rise × clamp((h - from) / span, 0, 1) ^ power,   h = 128 × (1 + offset)

Defaults (`data/exile_wilderness/sky/welkin.json`): from 240, span 128, rise 780, power 1.6. So a mountain that would
have stood at 256 reaches about 283 (into the deck but not out of it), 270 becomes about 345, 300 about 530, and the
tallest Tectonic ground (about 368) about 1,150. Valleys and lowland are unchanged, and so is the local craggy detail,
since only the offset is lifted, not the jaggedness. The lift is steepest at the top, so the great peaks are steep and
spired, which is what a mountain over the clouds looks like.

Tectonic fades its terrain out from 290 to 310 so mountains never hit the build limit. The wiring turns that fade
off (`tectonic:__constants/slope_upper` reads 1), because the deck already hides the overworld's top; in the overworld
a great mountain simply runs to 320 inside the cloud.

**Tuning.** `/exile_wilderness welkin survey [radius]` samples the overworld on a grid and reports how much land
pierces the deck, the highest summits and where they are; `/exile_wilderness welkin peak` points at the nearest summit
above the clouds. Change the numbers in the data file, not the code.

## The Welkin itself

- **One biome, "Above the Clouds"** (`exile_wilderness:welkin`): cold, never rains, deep blue sky. Surfaces are
  packed snow, with bare stone where it is steep; vanilla's freeze step lays snow and ice. The snow line is the cloud
  line: from the layer's underside (256) up, the overworld's ground is built by the Welkin's own surface rule too, so
  the two copies of the band (272 to 320) are the same block for block and the ground doesn't change as you cross
  (`CloudLine`, applied to the overworld only by `mixin/CloudLineMixin`; #1888).
- **Major floating islands**, **summits** (both below) and **life**: goats, snow leopards and bald eagles on the
  peaks, pegasi, eagles, sunbirds, hummingbirds and crows on the islands, and a Skrythe on every wyvern roost
  ([sky-life.md](sky-life.md)). Starheath and the windspar grow on the peaks (§ Living above the clouds). No
  ores of its own. **Thin air** above 600 and **thunderheads** over the cloud sea (both below).
- **Border.** 1:1 with the overworld, as the Aether: a disc of 10,019, the sphere map's south pole
  (`rings/dimensions.json`). The Boundary Seas' wrap is the overworld's alone.
- **Cost.** The Welkin's generator (`exile_wilderness:welkin`, a noise generator) skips every chunk whose lifted
  ground stays under its floor: most of the Welkin is empty cloud sea and costs nothing to generate. Only chunks
  round a piercing mountain run the noise.

## Floating islands

Ian, 2026-12-01: "Floating islands should come in Minor and Major varieties. Minor ones are accessible in the main
surface dimension, major ones are in the welkin", then "I'm thinking Terraria style floating islands as "major" with
skylakes etc."

One structure type makes both, `exile_wilderness:sky_island`: its JSON says what kind of island it is, so the kinds
differ only in numbers (`worldgen/structure/minor_sky_island.json`, `major_sky_island.json`, `sky_lake.json`).

| | Minor | Major |
|---|---|---|
| Structures | `minor_sky_island` | `major_sky_island` and `sky_lake`, 3 to 2 |
| Where | The overworld's sky, over dry land | The Welkin, over the cloud sea |
| Height | Level 150 to 226: at least 24 blocks clear of the ground, never into the fog at 240 | Level 350 to 620 (sky lakes 340), underside never below 304 (the cloud sea is at 296), 16 clear of any peak |
| Size | Radius 5 to 12 | Radius 20 to 36 (sky lakes 18 to 30), with up to three islets round it |
| Made of | The land below it: grass and dirt over banded stone, andesite and tuff, overgrown; sand over sandstone in deserts and on beaches; red sand over banded terracotta in badlands. The biome's own plants, trees and ores dress it; wild cloudcotton on the grassy ones | Grass and dirt over banded stone, andesite and tuff, overgrown, in a biome of its own: the **Sky Isle** (temperate, no rain, the Welkin's sky: birch and oak, meadow flowers, grass), or since 2026-12-07 a **Gale Isle**, **Bloom Isle** or **Sky Fen** ([sky-life.md](sky-life.md) § Island biomes). Sky crops grow wild on them |
| On it | Nothing built: the bare island and its own plants and ores (the climbers' scaffold was cut, Ian 2026-12-07: "hideous") | **A building** with the sky chest on every one, one of six (below); a pond on 2 in 5. **Sky lakes**: a lake about half the island across, 4 to 6 deep on clay, with a **boathouse** or a **drowned dome** holding the sky chest |
| Water | None: overworld water belongs to the drainage plan | Every lake sits in a basin and spills over the rim by a stream that meanders down a valley; the waterfall drops 48 blocks and ends in mist |
| How often | A try every 24 chunks (about 384 blocks); water and mountains rule some out | A try every 16 chunks (256 blocks) |

**What stands on the islands** (`IslandBuilding`, 2026-12-02; Ian: "We need at least a dozen options"). Each island's
JSON lists the kinds it may get with weights (`hut.buildings`); one is drawn, and when the island has no room for it
the others are tried in turn. Every kind holds the island's chest and has a verb of its own:

| Kind | Where | What it is | Verb |
|---|---|---|---|
| Lookout aerie | Major, pad (weight 3) | Brick hall under a hipped copper roof, a ladder tower to a railed deck | keep watch |
| Fallen aerie | Major, pad (2) | The same roofless, walls broken to stubs, the tower lying across the grass with its cap and rod | search |
| Pegasus mews | Major, pad (2) | Two stalls under a spruce gable, hay and a trough in each, a pegasus in one and often both | tame |
| Glasshouse | Major, pad (2) | Copper frame glazed on a brick wall, two wild beds, a cauldron, the seed store (`sky_glasshouse`) | gather |
| Airship wreck | Major, pad (2) | Dark oak hull nosed into the ground, envelope ribs and torn canvas, a cabin, spilled cargo (`airship_salvage`: Create and Aeronautics parts) | salvage |
| Aether gate | Major, pad (2) | A glowstone frame on a pale dais with two or three blocks fallen out, a full cauldron; the sky chest's glowstone mends it | mend |
| Boathouse | Sky lake, shore (1) | On stilts over the water, a slip open to the lake, a jetty to the bank, Tide tackle (`sky_boathouse`) | fish |
| Drowned dome | Sky lake, bed (1) | A copper-ribbed glass dome on the bed at the middle, dry inside round a sea lantern | dive |
| Wyvern roost | Gale Isle, pad (4) | A ring of torn-up logs and roots round a hay-and-bone lining, a Skrythe at home, the chest sunk under the middle as its hoard ([sky-life.md](sky-life.md)) | raid |
| Aviari loft | Major (2), Bloom Isle (1), pad | A round windspar tower with no way in at the ground: four flight-holes two-thirds up, a perch beam under each, a floor of nests inside, a peaked cap | reach |
| Wind shrine | Major (2), Bloom Isle (2), pad | Six windspar poles of unlike heights in a ring, a bell, an amethyst chime or a lantern hung from each, round a calcite dais | ring |
| Fledging ledge | Major (2), Gale Isle (2), pad | A deck on four tall posts with a plank run out over nothing, a windsock, hay heaped below | leap |
| Sky biers | Major (1), Gale Isle (2), pad | Three platforms on single poles, bones and a skull on each under white wool; the grave goods on the tallest | pay respects |
| Watch spire | Major (2), Gale Isle (2), pad | One mast 22 tall, braced at the foot, a crow's nest two-thirds up and a signal deck with a brazier on top | signal |
| Twin towers | Major (2), Gale Isle (1), pad | Two square windspar towers of unlike heights, a flight-hole near each top, joined high up by a sagging, railless rope bridge | cross |
| Tiered roost | Major (2), Gale Isle (2), pad | A mast with five open rings of perches, each narrower than the one below, nests on the lowest | perch |
| Stilt granary | Major (2), Bloom Isle (2), pad | A round bin under a thatch cap on four long legs with rat-guards, its only opening a hatch under the eaves | gather |
| Wind wheel | Major (2), Bloom Isle (1), pad | A tapering tower with a four-armed wheel of wool sails and an open lantern room on top | read the wind |
| Fortress of Solitude | Its own island over the Hardlands, pad (certain; one per world) | A dark-stone curtain wall, four spired towers and a keep with the throne and the phylactery, and a sky bridge out to each of three lieutenants' castles on their own islets; its blight taints the islands within 448 blocks ([places/fortress-of-solitude.md](places/fortress-of-solitude.md)) | storm |

Nine of these are **the Aviari's** (Ian, 2026-12-18: "more aviari themed structures as well in the welkin", then
"more structures, towers, etc."): the loft, the wind shrine, the fledging ledge and the sky biers (`AviariBuildings`),
and the watch spire, the twin towers, the tiered roost, the stilt granary and the wind wheel (`AviariTowers`). They are built in windspar and for
wings: none has a ground door, a stair or a ladder, so whoever comes on foot brings blocks to climb by. **A loft is
lived in:** the island's piece is a `HouseholdSite` (Exile Core, `world/gen`), and Exile Command founds a steading of
two Aviari on its nest floor the first time the island's start chunk loads (`HouseholdFounding`; it needs Commons,
and is not yet seen in a game, [#3623](https://github.com/cybersicilian/exilecraft/issues/3623)). The other eight
stand empty. `AviariGameTest` builds each and
writes its blocks out; `python3 tools/worldgen/aviari_preview.py DUMP_DIR OUT.png` draws them in flat colours:

![The four Aviari buildings](places/img/aviari-buildings.png)

Half the islets of major islands and sky lakes that float level enough (a rise of at most one in two) are joined to
the island by a **plank bridge** three wide, sagging a little, in half-block steps (`IsletBridge`; `bridges` in the
JSON). Verb: cross. Islands generated before this change keep their aerie (the plan is saved whole).

**The sky chest.** The building's chest (`loot_table/chests/sky_aerie.json`) holds one mobility accessory, as Terraria's
do: the Lucky Horseshoe (no fall damage), a Cloud in a Bottle, Bunny Hoppers or the Helium Flamingo; and 3 to 8
glowstone, a start on an Aether portal's frame without the Nether's (many roads); and 10 to 30 coins, as the elder
redwoods' chambers. Like the other Exile Wilderness tables it is written by hand for where it stands, and the
structure-loot pass leaves it alone (`exile_*:*` is in its skip list).

**Other floating things.** Tinkers' sky slime islands stay (slime's source, their own job). Terralith's skylands stay
in the Outlands. Moog's two floating islands stay cut, the minor islands now in their place. The Skyland anchor
landmark (Act 9) is unchanged.

**How an island is drawn** (`world/island/`). The start picks a spot in its chunk, draws a radius and a level, then
raises the level until the underside clears the highest ground under the island, and gives up when that passes the
ceiling or, for a minor island, when water stands at the spot. The ground under the centre picks the palette.
`IslandShape` (pure, `IslandShapeTest`) decides every block; water stands at the level and land is at least one
block over it, so water is held everywhere but at its lip:

- **Outline**: an ellipse drawn out up to 1.3 along a heading, bent by six angular waves into bays and capes, its
  edge ragged by a block. Every ray from the centre leaves it once, so the island is one piece.
- **Top**: rolling ground on a dome whose crest sits off the centre (a few blocks high on the big islands), falling to
  the rim. A lake sits in a basin with a shore a block over the water; its stream leaves on the side the lake leans
  to, meanders down a valley and pours over the rim at one lip, where a fluid tick starts the waterfall once the chunk
  is live. A padded building stands on a level pad that the ground blends into.
- **Underside**: a rounded mass with a few hanging lobes, the biggest near the middle, roughened in blobs a few
  blocks across (no column hangs more than 4 below its neighbours), and a rim 2 to 4 blocks thick under the level.
- **Blocks**: the palette's top, 2 to 4 of soil, then rock in warped bands three blocks deep (`strata`). An
  `overgrown` palette (the grassy ones) hangs vine curtains down the rim, hanging roots under rooted dirt where the
  soil reaches the underside, and now and then a glow berry vine under the rock.
- **Islets** are rock chunks set just off the rim, most a little lower, as if broken from it.

**Waterfalls end in the air.** In the Welkin a fall of water (or any flowing fluid) runs 48 blocks, counted from the
first block of the fluid above its foot, and never comes below 320, where the cloud sea's fog thins out; then it stops
in the air and breathes mist at its foot, so no fall threads down into the cloud sea. The stopped foot spreads
nowhere, not even sideways, so the column ends clean rather than fanning into a sheet; a fall that lands on rock
within its drop spreads as anywhere. Numbers: `falls` in `sky/welkin.json` (`max_drop`, `floor`); rule `Falls`
(`FallsTest`), applied by `FallFoot` through `FallEndMixin` (server) and `FallMistMixin` (the mist, client).

Everything the start chose is saved with the piece (`IslandPlan`), so every chunk draws the same island. A world
that generated part of an island before 2026-12-02 draws the rest in the new shape, with a seam: look in a new world.
`tools/worldgen/island_preview.py` renders islands from the real `IslandShape` without a game (below). In the Welkin, the generator paints each major island's box with
the Sky Isle once a chunk's biomes are filled (`PaintedBiomeSource`, the Welkin's biome source now), so its own
decoration dresses the island and its lake doesn't freeze.

**Sky cities** (2026-12-18, #3589): towns of the winged Aviari on isles of their own, an eyrie or a city with a dock at
the rim, kept clear of the wild islands: [sky-cities.md](sky-cities.md).

**What grows and lives there** is in [sky-life.md](sky-life.md): sky crops that grow only high up
(cloudcotton, starmoss, sunmelon, stormbloom), updrafts off the windward rims, the four island biomes, and the sky
mobs.

## Summits

Every great peak above the clouds has a name, and its top carries a landmark with that name (#1608). The name comes
from the overworld's geography under it (the Welkin is 1:1 with the overworld's map): the region's named peak when the
peak's own climb ends on this summit, else a peak name of its own in the region's voice ("Greywether Pike", "Mount
Aelor"). Walking onto the top records it like any landmark: the arrival bell, the map and the Ledger.

- **Summit cairn**. Verb: *summit*. Dry stone heaped in a tapering cone on the top block (steps round
  each course, loose stones about it), a pole with a white flag, a sign on its face with the peak's name and height,
  and a barrel at its foot holding the **Summit Register**, a writable book: a party takes it,
  signs it and puts it back for the next climbers. No other loot: the summit is the prize.
- **Storm-watch** (broad summits only). Verb: *call*. The Artificers read the sky from here: a stepped dais with a copper
  post and a lightning rod (3 over the top, as the siting assumes), paving out to three pin footings 7 blocks off at
  120 degrees (oxidized copper under a grate, where the Orrery's storm pins strike), one ring of the old armillary
  standing broken and half buried between two pins, and two stretches of wind-break wall 13 out, lee in the fight. It stands
  only on a summit that passes the Gale Orrery's test (most columns within 12 blocks no more than 3 below the top), so
  its rod is a ready place to hold up a Storm Lens in a thunderstorm (`docs/bosses/08-gale-orrery.md`). Thunderheads
  build readiest over summits (below), so a storm comes to it in a few minutes.
- **Signal beacon**. Verb: *signal*. A stepped stone base and basin holding a campfire laid on a hay bale, unlit; lit,
  it sends up a signal fire's tall smoke, seen from the peaks round about. A woodpile and spare hay beside it.
- **Eyrie**. Verb: *rob*. A great nest of mangrove roots and sticks lined with hay, a skull and bones, a pair of bald
  eagles at home, and their hoard in a barrel under the lining (`eyrie_hoard`).
- **Trig station** (Artificer). Verb: *chart*. A stone pillar with its copper mount, a plate with the peak's name and
  height, and the trig log on a lectern, which charts the three nearest places on the reader's map (as a survey note).
- **Last camp** (summits at 600 and up, in the thin air). Verb: *recover*. A lost expedition's camp: a standing tent, a
  fallen one, a dead fire, a bedroll, drifted snow, and the pack they left (`lost_expedition`).

- **Starwatch dome** (2026-12-12, #3393). Verb: *observe*. The Starwatch's high observatory, ruined: a paved floor,
  the north half of its wall standing and the south broken to stubs, two copper ribs of the dome still arched over it
  and a third fallen, the telescope on its mount aimed at the northern sky, and on a lectern the keeper's **chart log**
  (`LandmarkPages.starwatchChart`), a Starwatch chart page: the stars over the crater line on the night of the fall,
  and the one that stayed.

One kind is drawn per summit by weight (storm-watch 6, last camp 3, the rest 2 each); when its summit test fails (the
storm-watch's breadth, the last camp's height) the next is drawn from the rest, so a narrow summit never loses its
landmark.

**Where they stand.** One per summit, with no placement grid: every Welkin chunk asks whether it owns a summit of the
land's broad shape (the lifted offset, `SkyWiring.ground`, crags left out), and only the chunk the summit stands in
answers (`SummitSearch`). A summit counts when its real top block is at 320 or higher (above the cloud sea) and nothing
on the broad shape within 96 blocks stands higher, so a knob on a ridge is no peak. The landmark goes on the highest
real block within 12 of it. Data: `worldgen/structure/summit_cairn.json`, `storm_watch.json`, `signal_beacon.json`,
`eyrie.json`, `trig_station.json` and `lost_expedition.json` (`"summit"`:
`min_height`, `prominence`, `min_breadth`), `worldgen/structure_set/welkin_summits.json` (every chunk a candidate; the
check is cheap, one height read, where the broad ground is low).

## Living above the clouds (the first wave, 2026-12-12)

The first wave of the Welkin proposal (#3393; "Expanding the Welkin: a proposal"), built with its recommended options (calls dashboard, 2026-12-12):
the windspar is rigging wood, and the draw is canon. Each piece is small and plugs into a system the pack has.

- **Cloud water.** Inside the cloud layer (the overworld from the underside at 256 up, the Welkin up to the sea's top at
  296) a **dew cairn** under open sky drinks the cloud itself: 1,000 mB a day, all day, not a dawn's dew
  (`WaterCapture.inCloud`, `cloudMb`; Core `capture/Catch.inCloud`). Snowflakes off its stones are the rime. No rain
  falls above the clouds and falls stop after 48 blocks, so this is how a base on a flank just over the cloud lives.
- **Storm-struck summits.** A thunderhead's bolt that comes down on sand fuses it: the struck block turns to Immersive
  Weathering's fulgurite and a block or two under it to vitrified sand (`WelkinSky.fuse`). Snow and rock take no mark,
  so lay sand where storms strike: round a storm-watch's rod. The bolt still lights and breaks nothing.
- **The draw** (canon, `docs/lore/history.md`). The islands float because their rock still holds the Resonance of the
  stars that fell, and the Hollow Star draws on it. Nothing says so: at night faint motes rise off the islands into the
  dark (`client/sky/TheDraw`, over `#exile_wilderness:sky_isles`). The Starwatch dome's log notices it.
- **Starheath and the windspar**, the peaks' own plant and tree: [sky-life.md](sky-life.md).
- **The star chart is drawn above the clouds**: it comes off a station only at night in the Welkin
  (`exile/sky_workings/above_the_clouds.json`, the rule's `above_clouds`); elsewhere the station refuses it with the
  place mark. Its ink is glow ink or starheath (`#exile_core:chart_ink`).

## Thin air

From y 600 up the air thins (#1608): a soft gate on the highest summits, never a wall and never a kill. It is the
Deep's pressure sickness turned upward (`thin_air.json`, an `area` exposure source in the Welkin): every hundred
blocks higher is one more band of dose, about 21 minutes to sickness at 600, 3.5 on the tallest summits (six bands).
Pressure sickness slows you and drains stamina; it airs out once you are back below 600, and sleeping in a sealed room
cures it. Many roads (README rule 13):

- **Worn air**: Create's diving helmet on a charged backtank (spends one air a second while it works, the rate it
  breathes underwater); a Tinkers armour tank of oxygen from electrolysis (Exile Tinkers' `BreathingTank`, 2 mB a
  second, so 1,000 mB lasts about eight minutes); or any sealed helmet in `#exile_core:air_supplies` (none yet).
- **The clearbreath draught**: Alchemy's lung ward also counts as worn air up here.
- **Shelter**: a built, enclosed room keeps it off, so a hut on the climb is a rest stop.
- **Pace**: go up, come down, let it air out. A Wrought body has no lungs and never takes it.

## Storms over the cloud sea

No rain falls above the clouds; the weather engine (WS&T) runs only in the overworld. The Welkin has weather of its
own (#1608, `WelkinSky`): **thunderheads** that tower out of the cloud sea near players. About once a minute each
player's sky may build one, over the highest of a few spots within 384 blocks: one in three when that is a summit 48
blocks clear of the sea (warm air climbs the flanks), one in eight over open cloud, never more than two about. A cell
covers 48 to 112 blocks, drifts with the overworld's wind at that column (at most 1.5 blocks a second), builds over a
quarter of its three-to-eight-minute life, holds and fades. At full strength it flashes about every five seconds: a
bolt on a peak inside it, else in the cloud top. The flashes are light and sound only.

A cell is a dry thunderstorm to everything that asks (`Sky.thunderingAt`), so above the clouds:

- the **Storm Lens** works and a **storm-watch** can call the **Gale Orrery** (`docs/bosses/08-gale-orrery.md`);
- **lightning seeks metal** (Core's `SkyHooks`, rules `weather/Lightning`): the real danger on a stormy summit,
  answered as below the clouds: carry less metal, get under a roof, or carry a rod that takes the strike;
- you may **sleep through** a thunderhead as through a storm below.

A summoned storm (a boss's) is a full-strength cell of 96 blocks for five minutes. Cells live in memory: weather, not
world, gone after a restart. Rules: `CloudSea` (`libs/exile-rules`, `CloudSeaTest`).

**What the sea shows** (#1679). Every two seconds the server sends each player in the Welkin the weather within 1,024
blocks (`SeaStorms`, each patch a `SeaPatch`), and the client's cloud sea draws it point by point (`SeaWeather`, `DeckMesh.sea`, a 64-cell grid
round the camera):

| Weather | On the sea's top |
|---|---|
| A Welkin thunderhead | A dark swell standing up to 16 blocks out of the sea, as strong as the cell is now; it drifts and fades with it. Its flashes are the server's bolts |
| Overworld rain or snow below (WS&T, same x and z) | A grey patch, 2 blocks of swell |
| An overworld thunderstorm or high wind below | Darker, 5 blocks of swell, and lightning inside it: a patch of cloud 72 blocks across lights up (a stroke, a dip, a second stroke), about one in four seconds a storm, and low, muffled thunder follows, late by its distance |
| Hail; a funnel | Darker still, 7 and 9 blocks of swell, flashing |
| A sandstorm or a dry front | Nothing: it never reaches the cloud tops |

The overworld's storms are WS&T's, which forms them round players in the overworld: with everyone above the clouds,
only the storms already about drift under the sea. Under vanilla weather (no engine) rain covers the whole sea.

## The Aether's portal

The Aether's own code lights a portal only in its *return dimension* or in the Aether itself. The pack sets the return
dimension to the Welkin (`pack/config/aether-server.toml`, `[Modpack] Sets portal return dimension`), so:

- An Aether portal lights only above the clouds. Build it on a summit, on a tower, on an airship's deck, anywhere in
  the Welkin.
- The Aether's portal takes you between the Aether and the Welkin. The Gale Orrery's dimension lock still holds.
- Falling out of the bottom of the Aether drops you into the Welkin's sky, then through the cloud sea into the
  overworld. Wear a glider.

## Getting up there

Many roads, no keys (README rule 13): the only test is altitude.

- **Climb** a piercing mountain. ParCool helps; the last stretch is steep.
- **Fly**: a jetpack, an elytra, a paraglider on a strong updraft. Crossing keeps your speed.
- **Build** a tower to 293 and keep building: the tower stands on both sides.
- **Airships** fly through with their crew (#1607): see Gotchas.

## Gotchas

- Crossing is still a dimension change: sounds and music stop, and with a shader pack on Iris rebuilds its pipeline, a
  freeze of a few seconds (#1611). Not yet seen in a client (#1609).
- **Ships fly through the deck (Ian's call, #1607, 2026-12-11; built uncompiled, exile-compat `sable/ShipCrossing`).**
  A Sable sub-level is not an entity, so `SkyCrossing` can't carry it. A ship whose pose rises to 293 in the overworld
  moves whole into the Welkin, and one that sinks below 284 there comes back, at the same x, y and z, keeping its speed
  and the players aboard. The move is Sable's own `/sable clone`: plot saved, a sub-level allocated in the far level,
  the plot loaded into it, the old one removed. **The height:** a ship's blocks are stored in its plot at the height
  it was assembled, and the Welkin holds nothing under its floor (272). Sable saves a plot's sections by index, not
  height, so loaded into the Welkin they land 336 higher (the two floors' difference), above 272; block entities and
  the rotation point move by the same amount (`PlotShift`), so the ship stays where it is in the world. Scheduled block
  ticks are dropped. A ship whose Welkin plot reaches past the overworld's top section (built above y 655 there) stays
  up. Players aboard near the deck carry the scoreboard tag `exile_wilderness.aboard`, and `SkyCrossing` leaves them to
  the ship. GameTests: `ShipCrossingGameTest`. Not yet seen in a client.
- The lift changes overworld terrain above 240 in **new chunks only**. An existing world shows a seam where old high
  ground meets newly generated chunks; start a new world.
- Building in the band (272 to 320) from before 2026-12-17 stands on one side only; what is placed or broken since is
  mirrored (§ The shared band). Scaffolding and machines never are. A difference shows within 18 blocks of the crossing. The ground itself is
  the same on both sides (`CloudLine`, #1888); what each world's features place on it (trees, boulders, snow layers)
  is still its own, and `steep` may read differently in the last few blocks over the Welkin's floor and under the
  overworld's top, out of sight of the crossing. Chunks generated before #1888 keep the old ground.
- The layer is broken from below and closed from above (§ The cloud layer). A flyer who comes down through the sea
  over the lowlands may find a break overhead once under the layer.
- A waterfall in the Welkin stops in the air after its drop, so a long fall a player builds there (a water ladder
  down a cliff) stops too. `falls.max_drop` in `sky/welkin.json` lengthens it.
- WS&T forms storms round players in the overworld only, so with nobody below, few storms show on the sea.
- Under a minor island the ground has no trees or grass: decoration lands on the island's top, which is the
  highest block in those columns.
- **Previewing islands without a game.** `python3 tools/worldgen/island_preview.py out.png` compiles the real
  `IslandShape` with a small harness and renders major islands, a sky lake and a minor island from above and below,
  so shape changes can be judged without a game slot.

## Open work

- #1606: look at the cloud layer, the crossing and the Aether portal in a client (Sodium and Iris), run the survey,
  tune.
- #1888: the ground of the crossing band is the same on both sides (`CloudLine`); still to look at in a client on
  three peaks.
- #1609: cross without the loading screen (with #1572).
- #1672: summits, Welkin life and Welkin weather in a client: where cairns and storm-watches stand, their names and
  signs, the register, the spawns, what the per-chunk summit check costs, how thin air feels and how often
  thunderheads come and flash.
- #1635: look at minor and major floating islands in a client and tune their spacing and sizes.

## Where the code is

Exile Wilderness: `world/sky/` (the Welkin's key and heights, `Lift` and `Uplift`, `SkyWiring` for the noise,
`WelkinGenerator`, `SkyCrossing`, `WelkinCommands`, `WelkinGameTest`), `world/noise/NoiseRewiring` (wrapping
registered density functions while a level's noise is built, shared with the Boundary Seas' `SeaWiring`),
`DeckRules` and `CloudCover` (the layer's fog and cover, pure), `client/sky/` (`CloudDeck`, `DeckMesh`, `DeckFootprint`,
`DeckCrossingScreen`, `WelkinEffects`, `SeaWeather`), `world/sky/Falls` and `FallFoot`
with `mixin/FallEndMixin` and `FallMistMixin` (waterfalls end in the air). Data: `data/exile_wilderness/` `dimension`,
`dimension_type`, `worldgen/noise_settings` and `worldgen/biome` `welkin.json`, `sky/welkin.json`,
`tags/entity_type/below_the_clouds.json`. Unit tests: `LiftTest`, `DeckRulesTest`, `CloudCoverTest`.

Thin air and storms: `exile/exposure/thin_air.json` (Wilderness data; Core's `Area` counts its altitude bands, Core's
`SicknessSources.shielding` spends a backtank's air, registered in `compat/CreateCompat`, the draught in
`alchemy/DraughtVerbs`, Exile Tinkers' oxygen tank in `modifier/BreathingTank`), `world/sky/WelkinSky` (the Welkin's `Sky.Source`, installed per level with
`Sky.install(level, source)`), `world/sky/SeaStorms` and `SeaPatch` (the weather the cloud sea shows, sent to clients),
`libs/exile-rules` `weather/CloudSea`. Unit tests: `AreaTest`, `CloudSeaTest`, `FallsTest`, `SeaPatchTest`.

Summits: `world/landmark/` (`SummitSearch`, `SummitSite`, `SummitBuilders`, `SummitFinds`, `SignLines`; `LandmarkStructure`'s
`summit` field), `world/places/Places.under` (the overworld's geography under the Welkin). Data:
`worldgen/structure/summit_cairn.json`, `storm_watch.json`, `worldgen/structure_set/welkin_summits.json`,
`starwatch_dome.json`, `loot_table/chests/summit_register.json`, `eyrie_hoard.json`, `lost_expedition.json`, `geography/overworld.json` (`landmark_titles`, `{summit}`); spawns in
`worldgen/biome/welkin.json` (goats) and `neoforge/biome_modifier/welkin_*.json`, `sky_isle_pegasus.json`. Unit test:
`SummitSearchTest`.

Floating islands: `world/island/` (`SkyIslandStructure`, `SkyIslandPiece`, `IslandSpec`, `IslandPlan`,
`IslandShape`, `IslandBuilding` with its builders `Aerie`, `SkyBuildings`, `AirshipWreck`, `LakeBuildings`,
`IsletBridge`, `PaintedBiomeSource`, `SkyIslands`). Data: `worldgen/structure` and `worldgen/structure_set`
`*sky_island*`, `sky_lake`, `worldgen/biome/sky_isle.json` (its birches and oaks are Dynamic Trees', from Exile Core's
`trees/exile_core/world_gen/default.json`),
`tags/worldgen/biome/has_structure/*_sky_island.json`, `loot_table/chests/sky_aerie.json`, `sky_glasshouse.json`,
`airship_salvage.json`, `sky_boathouse.json`. Unit test: `IslandShapeTest`.
