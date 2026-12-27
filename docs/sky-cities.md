# Sky cities

Ian, 2026-12-18: "I also want sky cities in the Welkin (and in the other 'layered' dimensions too, but let's start with
the Welkin)", then "(sky cities, of course should have predominantly, if not completely, flying races)".

Status: **written, not compiled or seen in a client** (2026-12-18, [#3589](https://github.com/cybersicilian/exilecraft/issues/3589)).
Ian's two sentences are the calls; everything else here is an agent default (README rule 10), recorded in
`docs/progression/DESIGN-CALLS.md` ("Welkin sky cities"). Open work: § Open work.

## What it is

A sky city is a settlement whose site is a cluster of floating isles of its own: every building on its own isle,
the isles joined by sky bridges (Ian, 2026-12-18: "I'm imagining structures on multiple islands joined by sky
bridges"). It is not a new system. It is a third **site kind** (`surface`, `cavern`, `sky`) on the one settlement
builder (`exile_command:settlement`, `docs/worldgen.md` § Settlements on the town layouts), as cavern towns are
([cavern-towns.md](cavern-towns.md)). Everything a surface town has, a sky town has the same way: the Town Ledger,
townsfolk, needs and mood, the stockpile, prices from stock, growth, ties. Only the site and the people differ.

**Its verb: *berth*.** A surface town is where you settle and a cavern town is where you stop on the way down; a sky
town is where you land. The wild islands hold one building and a chest each; nothing up there is a place with people,
a market and a dock.

## The site

The sky has no ground to score, so a sky start raises its own (`role/growth/SkySite`, `SkyCluster`, `SkyIsle`,
`SkyBridge`, and the pieces `SkyIslePiece` and `SkyBridgePiece`):

- **A clear spot of sky.** The spots round the placement point (every 16 blocks, out to `reach`) are measured against
  where the wild islands may start (`clear_of`: `exile_wilderness:major_sky_islands`, read from its spread by the seed
  alone), and the spot furthest from all of them is taken when it is `clear_blocks` off (152 for an eyrie, 192 for a
  city). Otherwise the start gives up, so a sky town never grows into a wild island.
- **Its level.** Drawn in the wild islands' band (380 or 400 to 540: over the cloud sea at 296, under the thin air at
  600), then raised until the lowest underside is 16 over the highest ground beneath it. A peak in the way past 540
  and the start gives up.
- **The isles** (`SkyCluster`). The town is planned first, on level ground at that height, as any town is. Then:
  - **Sharing.** Each building takes an isle, and may take one or two of its nearest neighbours onto it while the
    ground they cover stays under 30 a side (44 on the hall's). How readily is the town's own draw: never, sometimes
    or often. So one city is eleven small isles and another six broad ones.
  - **The roost isle and the wild ones.** A town has one **roost isle** (Ian, 2026-12-18: "one dedicated roost
    island per network"): no building, the flyers' roost on it (below), and set as high as its bridges let it stand.
    Then none to `gardens` wild isles more (1 for an eyrie, 3 for a city), by the seed: no building, the hilliest of
    the town, dressed by the Sky Isle's own trees and flowers. So two towns of one size differ in how many isles
    they have.
  - **An isle** is an ellipse through the corners of the ground it carries with `margin` to spare (5 or 6), its edge
    pushed out into capes. Its top is level, so nothing needs groundwork. Its underside is three blocks at the rim
    and hangs 35 to 90% of its half-width under the middle (at most `depth`, 14 or 26): some are shallow plates and
    some deep rocks. They are made as the major islands are: grass, three of dirt, then stone banded with andesite
    and tuff. The hall's isle reaches at least `radius` each way (20 or 26): room for the town to grow.
  - **Forms** (`SkyCluster.Form`, drawn by the seed; a town of under four isles is always a cluster). Ian,
    2026-12-18: "islands at somewhat different heights, and different numbers of islands and positions ... islands
    should not necessarily connect circularly, but in a graph".

    | Form | Setting out | Heights |
    |---|---|---|
    | Cluster | Where the town plan put them, each shifted up to 10 blocks | Each up to 6 from the isle it was reached from |
    | Ring (a scatter now; the name is from when it was a ring) | Round the hall's isle in two uneven shells: as many as fit near it, the rest further out | As a cluster |
    | Spine | Two arms of unlike length from the hall's isle, each turning 15 to 65 degrees an isle, now and then back | Rising and falling along the arms, by up to 6 |
    | Stair | A spiral out from the hall's isle, its turns uneven | Each higher than the last, up to 33 over the hall |

    Outside a stair an isle stands 9 under to 12 over the hall's. After the form sets them out, the isles are pushed
    apart until 9 to 21 blocks of open sky lie between each pair. A town that would reach past 220 blocks from its
    hall is set out as a scatter instead.
  - **The bridges make a web** (Ian, 2026-12-18: "like a web - some of them can be connected to more than one
    island"). In order: the form's own chain (spine and stair), then the shortest clear bridges that make one town
    of it, then half as many again to as many again as there are isles, between isles that hang within 36 blocks.
    No isle takes more than 4 bridges (the hall's 6), and none joins two isles more than 6 apart in height. In the
    test's 32 towns, three isles in four have two bridges or more.
  - **Clear of the wild islands, isle by isle.** Every isle's rim keeps 44 blocks from each place a wild island may
    start, or the start gives up. So `clear_blocks` only needs to cover the hall's isle (112 or 128).
- **Bridges** (`SkyBridge`; Ian, 2026-12-18: "bridges should be roughly parabolic and curvey and windy"). A bridge
  is a windspar deck three wide with a rail each side, hung from rim to rim like a rope bridge:

  | | How much |
  |---|---|
  | Sag | A parabola under the straight line between the two tops: 1 block per 6 of span, 5 at most |
  | Bow | To one side at mid-span: 1 block per 4 of span, 8 at most, 40 to 100% of that by the seed |
  | Wind | One way at the first quarter and the other at the third: 1 block per 8 of span, 4 at most |
  | Climb | Up to 6 between the two tops, less on a short bridge |

  The deck moves in half-block steps (slabs) and is never steeper than half a block a block, so it is walked, not
  jumped: a bridge sags less where it climbs more. Its two ends are straight and level for two blocks into each
  rim. A bridge passes over no third isle and touches no other bridge; where the winding way is blocked it is hung
  straight. Verb: cross. The bridges are the town's streets: none is worn into the grass.
- **Flyers' works** (`SkyWorks`; nothing here has a stair or a ladder, because its builders need none):
  - **A landing ledge** on each built isle but the dock's: a windspar deck three wide run 6 past the rim, no rail,
    a lantern on a post at each far corner. It takes the side furthest from the isle's bridges, and none is laid
    where another isle is in the way. Verb: land.
  - **The roost**, on the roost isle only: a spire at the middle (a windspar mast 12 to 20 tall with a perch arm
    every four blocks, turning as it climbs, and a railless platform with a lantern on top) and four lesser masts
    round it, 6 to 10 tall, each with a cross-perch and a lantern. Verb: perch.
- **Their biome.** The Welkin paints the isles with the Sky Isle (temperate, no snow), as it paints the wild islands
  (`PaintedBiomeSource`, now for any structure that `PaintsBiome`, an Exile Core interface), so their grass, flowers
  and trees are the Sky Isle's and the town's layout suits that biome, not the snow of the peaks.
- **The dock.** The isle furthest from the hall keeps it, facing out: a windspar jetty five wide runs 14 blocks over
  the rim to a mooring mast with a lantern. Its landward end is the town's **gate** (`TownBuilds.Town.dock`, Commons
  `RoadWorks.gate`), as a cavern town's mouth is: roads and merchants end there. It is where you land.
- **Growth stays on the isles.** A standing sky town's ground is read as a cavern's floor is (`LiveGround`): the air
  past a rim is a chasm, so no lot, street or paving is laid off an isle. New buildings therefore only fit on the
  hall's isle until growth can raise an isle of its own (#3592).

## Where they stand

| Size | Name | Structure | Grid | Act | Isles |
|---|---|---|---|---|---|
| Hamlet | Sky eyrie | `settlement_sky_hamlet` | 72 chunks (about 66 tries) | 4 | 3 to 5: the hall, one or two built isles, the roost, perhaps a wild isle |
| Hub | Sky city | `settlement_sky_hub` | 84 chunks (about 49 tries) | 5 | 8 to 20 by its style, its sharing and its wild isles |

**Styles.** A town draws one building style from `styles` by its seed (`SkySite.styles`): Japanese, Byzantine,
Seljuk, Indian, Norman or Mayan. They are the pack's ground styles; a flyers' own style is open work (#3592).

Both stand between 800 and 5,300 blocks from the Foundry's axis: inside the Hardlands' sky, where the Fortress of
Solitude stands (6,000 to 7,200) and blights the islands 448 blocks round it. The wild islands and the peaks refuse a
share of the tries, so expect perhaps 12 to 20 cities and 30 eyries a world. The city grid was 120 chunks until 2026-12-18, when a boot found one city from three spots and Ian said to build the doubling; the 84-chunk grid was booted the same evening (fresh world, seed 3589): eight different cities answered `/locate` from twelve spots 1,800 and 3,600 blocks out, each in 1 to 20 seconds, against four from the same twelve spots on the old grid. The server stopped clean. There are no sky
steadings: one homestead on its own island is what a wild island's aerie already is.

## The winged peoples

Only species that fly are drawn (`role/growth/SkyPeoples`). Today the creation sheet has one: the **Aviari**
(`aerieborn`: wings, they glide as on an elytra). So every sky town is wholly Aviari, named by Peoples as any town's
folk are (`docs/naming.md`). A new winged species joins by a line in `SkyPeoples.FLYERS` with its weight, and sky
towns then mix; which species to add is Ian's call ([#3590](https://github.com/cybersicilian/exilecraft/issues/3590)).

Their towns are built in the Japanese style first, then the Byzantine (`sky.styles`), where the pack's layouts have
them.

## Other layers

The `sky` site needs only open air, so another layered dimension gets sky towns by data alone: a structure and a set
with that layer's level band, palette, dock timber, the island sets to keep clear of, and a biome to paint where its
biome source paints ([#3591](https://github.com/cybersicilian/exilecraft/issues/3591)).

## Wayworks on the isles (#3601)

The current sky start still places the planned town's blueprint pieces, and its first garden isle still has the
`SkyWorks` roost mast. The live Wayworks building and site helpers cannot simply be waited on at each start: a
locate tries many starts, and `LiveTowns` only prefetches levelled ground-town pads. A zero-wait request alone also
cannot guarantee Wayworks content: the helper may be unavailable or not yet ready. A bounded, deterministic library
of suitably sized sky buildings and garden features is needed as a fallback, with any live plans chosen consistently
for a saved start. Do not add terrain-column reads before the existing wild-island clearance check.

Implementation needs to preserve the hall's founding metadata, ledger and beds, and match each building's actual
rotated footprint to its flattened isle area. Garden templates need their depth and footprint checked against the
isle's relief and bridge landing; replacing the mast must still leave a usable roost and its dwellers. Generate or
select a natural feature appropriate to the isle's habitat even when there is only one garden isle. Verify placement,
settlement founding and dwellers in a world, and compare start/locate timings with the baseline below. The game-slot
status command could not inspect processes in the restricted sandbox on 2026-12-27, so this verification remains open.

## Seen in a world

Booted on the pack server on 2026-12-18 (fresh worlds, seed 3589; `/locate` from twelve spots in the Welkin, then
the first sites force-loaded and their blocks counted):

- **They place.** Four cities and twelve eyries were found from twelve spots between 1,800 and 3,600 blocks out.
  The cities found were all west or south of the middle: about one city try in six places, so a world has few.
- **They stand.** Within 40 blocks of a city's hall isle: about 2,200 grass, 60 to 310 windspar planks, 17 to 69
  fences, a lantern. Eyries: 540 to 2,400 grass, 59 to 85 planks, 10 to 19 fences.
- **A search was slow where starts fail.** In the first boot one `/locate` held a server tick for a minute and the
  watchdog stopped the server. A start now plans its isles and checks the wild islands before it reads any ground
  (a column's height is a whole noise column), and reads 9 columns, not 17. After that every search answered in a
  second, but the first one after a boot took 12 to 69 seconds on a loaded machine; what it waits on is not found.
- **The cloud crossing crashed once** while a city loaded (`SkyCrossing`, a map written from several threads);
  fixed, and the next two boots ran clean.
- **Not yet seen:** a walk through one in a client, its people, its growth.

## What they look like

Offline pictures (2026-12-18, `python3 tools/worldgen/sky_city_preview.py OUT_DIR`): the isles, bridges and dock
from the real `SkyCluster`, `SkyIsle` and `SkyBridge`, the buildings from the real blueprint templates, in flat
colours. One grown city per form, each in a different style, and an eyrie as generated.

![A sky city: cluster, Japanese](places/img/sky-city-cluster.png)
![A sky city: ring, Byzantine](places/img/sky-city-ring.png)
![A sky city: spine, Seljuk](places/img/sky-city-spine.png)
![A sky city: stair, Indian](places/img/sky-city-stair.png)
![A sky eyrie](places/img/sky-eyrie.png)

What differs from the game: where each building stands before the cluster spreads them is the script's own street,
not `TownPlan`'s; the Sky Isle's trees, flowers and grass are not drawn (the garden isles look bare); no light, sky,
fog or people; slabs, fences and lanterns are drawn as full blocks.

## Open work

- Compile, boot and tour them: the counts, the clearances and the isle's look are first guesses (#3589).
- More peoples who fly (#3590). Sky towns in the other layers (#3591).
- [#3592](https://github.com/cybersicilian/exilecraft/issues/3592): `site:sky` now adds stone, ore and timber needs, including for existing towns with a recorded dock. Discovery asks for the dock gate through `WayIn` (map and Ledger); this needs an in-game check. The market still needs its cloudcloth, sunmelon and starheath supply and pricing: these are not yet Commons commodities. Growth raising new isles and bridges, usable perches and roost islets, a flyers' building kit, working airship berths and a water source remain to be built. The existing ledges and roost spires are scenery.

## Where the code is

- Exile Command `role/growth/`: `SkySite` (the spot, the level, the `sky` settings), `SkyCluster` (the isles set out, pure),
  `SkyIsle` (one isle's shape, pure), `SkyBridge` (a bridge's columns, pure), `SkyWorks` (ledges and the roost, pure), `SkyRelief` (the lie of a top, pure), `SkyIslePiece` (an isle's blocks and
  the dock), `SkyBridgePiece`, `SkyPeoples`, `SettlementStructure.skyTown`, `SettlementFounding`,
  `LiveGround`, `TownBuilds.Town.dock`; `compat/SettlementHubs` (the gate). Test: `SkyIsleTest`.
- Exile Core `world/gen/PaintsBiome`; Exile Wilderness `world/island/PaintedBiomeSource`, `SkyIslandStructure`.
- Data: `datapacks/exile-world/data/exile_command/worldgen/structure/settlement_sky_{hamlet,hub}.json`,
  `structure_set/settlement_sky_{hamlets,hubs}.json`, `tags/worldgen/biome/has_structure/sky_settlement.json`;
  mob levels in Exile Core's `exile/mob_levels/places.json`.
