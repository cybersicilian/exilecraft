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
  - **Garden isles.** `gardens` isles (1 for an eyrie, 3 for a city) carry no building: bridged like the rest, the
    hilliest of the town, and dressed by the Sky Isle's own trees and flowers. Verb: none of their own; they are room to build on.
  - **An isle** is an ellipse through the corners of the ground it carries with `margin` to spare (5 or 6), its edge
    pushed out into capes. Its top is level, so nothing needs groundwork. Its underside is three blocks at the rim
    and hangs 35 to 90% of its half-width under the middle (at most `depth`, 14 or 26): some are shallow plates and
    some deep rocks. They are made as the major islands are: grass, three of dirt, then stone banded with andesite
    and tuff. The hall's isle reaches at least `radius` each way (20 or 26): room for the town to grow.
  - **Forms** (`SkyCluster.Form`, drawn by the seed; a town of under four isles is always a cluster):

    | Form | Setting out | Bridges | Heights |
    |---|---|---|---|
    | Cluster | Where the town plan put them, pushed apart | A tree, plus a loop or two where isles hang close | Each up to 3 from its neighbour, 4 under to 8 over the hall |
    | Ring | A ring round the hall's isle | Round the ring, and spokes to the hall (a third of the isles, two at least) | The ring 2 or 3 under the hall, or over it |
    | Spine | Two arms from the hall's isle, curling opposite ways | One after another along each arm | Rising and falling along the arms |
    | Stair | A spiral out from the hall's isle | One after another | Each higher than the last, up to 33 over the hall |

    After the form sets them out, the isles are pushed apart until 6 to 12 blocks of open sky lie between each pair.
    A town that would reach past 220 blocks from its hall is set out as a ring instead.
  - **Clear of the wild islands, isle by isle.** Every isle's rim keeps 44 blocks from each place a wild island may
    start, or the start gives up. So `clear_blocks` only needs to cover the hall's isle (112 or 128).
- **Bridges** (`SkyBridge`). A bridge is a windspar deck three wide with a rail each side, straight from rim to rim,
  climbing in half-block steps (slabs); none climbs more than 3. The form's own bridges are laid where the way is
  clear (over no third isle, across no other bridge), then the shortest that make one town of it. Verb: cross. The
  bridges are the town's streets: none is worn into the grass.
- **Terrain** (`SkyRelief`; Ian, 2026-12-18: "of course these islands should have terrain variation too"). An
  isle's top is not a table:

  | Feature | Where | How much |
  |---|---|---|
  | Knolls | Every isle | Up to 4 over its level on the hall's isle, 3 to 6 on a built isle, 6 to 10 on a garden isle |
  | Hollows | Every isle but the hall's | Up to 2 under its level |
  | Tarns | One isle in three | Its hollows hold water, filled to the isle's level |
  | Crags | Knolls 5 high or more | The crown is bare rock, in the isle's own bands |

  **The shape is Wayworks' land** (Ian: "wayworks, of course, would be of great assistance"). Each column reads
  Wayworks' terrain model, the one that shapes the overworld's ridges (`Relief`, through Exile Core's
  `WayworksRelief` and Wilderness's `ReliefLand`): its crags and hills are the knolls, and its channels run across
  an isle as becks and tarns. An isle reads the model against its own base (the level three columns in ten lie at
  or under), and 8 blocks of Wayworks height over that is its tallest knoll. Without the model (Command alone) an
  isle's own noise stands in. Wayworks' buildings and natural features on the isles are
  [#3601](https://github.com/cybersicilian/exilecraft/issues/3601).

  The ground stays level where something stands on it: under each building and two blocks round it, three blocks
  round each bridge end, ledge, dock gate and spire, and for a block and a half in from the rim (so no tarn stands
  at the edge). From there it eases into full relief over four blocks. A garden isle is 10 to 22 across so that it
  carries a real hill. The hall's isle has low knolls and no hollow, because growth builds there without groundwork
  and a new building cuts into a knoll (#3592).
- **Flyers' works** (`SkyWorks`; nothing here has a stair or a ladder, because its builders need none):
  - **A landing ledge** on each built isle but the dock's: a windspar deck three wide run 6 past the rim, no rail,
    a lantern on a post at each far corner. It takes the side furthest from the isle's bridges, and none is laid
    where another isle is in the way. Verb: land.
  - **A roost spire** at the middle of each garden isle: a windspar mast 12 to 20 tall with a perch arm every four
    blocks, turning as it climbs, and a railless platform with a lantern on top. Verb: perch.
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
| Hamlet | Sky eyrie | `settlement_sky_hamlet` | 72 chunks (about 66 tries) | 4 | 3 or 4: the hall, two buildings, a garden |
| Hub | Sky city | `settlement_sky_hub` | 120 chunks (about 24 tries) | 5 | 8 to 18 by its style and its sharing |

**Styles.** A town draws one building style from `styles` by its seed (`SkySite.styles`): Japanese, Byzantine,
Seljuk, Indian, Norman or Mayan. They are the pack's ground styles; a flyers' own style is open work (#3592).

Both stand between 800 and 5,300 blocks from the Foundry's axis: inside the Hardlands' sky, where the Fortress of
Solitude stands (6,000 to 7,200) and blights the islands 448 blocks round it. The wild islands and the peaks refuse a
share of the tries, so expect perhaps 6 to 10 cities and 30 eyries a world; tune on the boot tour. There are no sky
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
- Growth that raises a new isle and bridge for a new building; perches the Aviari use (they are scenery today), a flyers' own building style, the sky market (`site:sky`), working airship berths, the town's water, and
  the map and Ledger marks at the dock ([#3592](https://github.com/cybersicilian/exilecraft/issues/3592)).

## Where the code is

- Exile Command `role/growth/`: `SkySite` (the spot, the level, the `sky` settings), `SkyCluster` (the isles set out, pure),
  `SkyIsle` (one isle's shape, pure), `SkyBridge` (a bridge's columns, pure), `SkyWorks` (ledges and spires, pure), `SkyRelief` (the lie of a top, pure), `SkyIslePiece` (an isle's blocks and
  the dock), `SkyBridgePiece`, `SkyPeoples`, `SettlementStructure.skyTown`, `SettlementFounding`,
  `LiveGround`, `TownBuilds.Town.dock`; `compat/SettlementHubs` (the gate). Test: `SkyIsleTest`.
- Exile Core `world/gen/PaintsBiome`; Exile Wilderness `world/island/PaintedBiomeSource`, `SkyIslandStructure`.
- Data: `datapacks/exile-world/data/exile_command/worldgen/structure/settlement_sky_{hamlet,hub}.json`,
  `structure_set/settlement_sky_{hamlets,hubs}.json`, `tags/worldgen/biome/has_structure/sky_settlement.json`;
  mob levels in Exile Core's `exile/mob_levels/places.json`.
