# Sky cities

Ian, 2026-12-18: "I also want sky cities in the Welkin (and in the other 'layered' dimensions too, but let's start with
the Welkin)", then "(sky cities, of course should have predominantly, if not completely, flying races)".

Status: **written, not compiled or seen in a client** (2026-12-18, [#3589](https://github.com/cybersicilian/exilecraft/issues/3589)).
Ian's two sentences are the calls; everything else here is an agent default (README rule 10), recorded in
`docs/progression/DESIGN-CALLS.md` ("Welkin sky cities"). Open work: § Open work.

## What it is

A sky city is a settlement whose site is a floating isle of its own. It is not a new system. It is a third **site
kind** (`surface`, `cavern`, `sky`) on the one settlement builder (`exile_command:settlement`, `docs/worldgen.md`
§ Settlements on the town layouts), as cavern towns are ([cavern-towns.md](cavern-towns.md)). Everything a surface town
has, a sky town has the same way: the Town Ledger, townsfolk, needs and mood, the stockpile, prices from stock,
growth, ties. Only the site and the people differ.

**Its verb: *berth*.** A surface town is where you settle and a cavern town is where you stop on the way down; a sky
town is where you land. The wild islands hold one building and a chest each; nothing up there is a place with people,
a market and a dock.

## The site

The sky has no ground to score, so a sky start raises its own (`role/growth/SkySite`, `SkyIsle`, `SkyIslePiece`):

- **A clear spot of sky.** The spots round the placement point (every 16 blocks, out to `reach`) are measured against
  where the wild islands may start (`clear_of`: `exile_wilderness:major_sky_islands`, read from its spread by the seed
  alone), and the spot furthest from all of them is taken when it is `clear_blocks` off (152 for an eyrie, 192 for a
  city). Otherwise the start gives up, so a sky town never grows into a wild island.
- **Its level.** Drawn in the wild islands' band (380 or 400 to 540: over the cloud sea at 296, under the thin air at
  600), then raised until the underside is 16 over the highest ground beneath it. A peak in the way past 540 and the
  start gives up.
- **The isle.** The town is planned first, on level ground at that height, and the isle is fitted round it: an ellipse
  through the corners of the box of its lots and streets, with `margin` to spare for growth (12 or 16) and never
  smaller than `radius` (36 or 64), its edge pushed out into capes. The top is level, so nothing needs groundwork. The
  underside is three blocks at the rim and hangs 16 or 28 under the middle in lobes. It is made as the major islands
  are: grass, three of dirt, then stone banded with andesite and tuff.
- **Its biome.** The Welkin paints the isle with the Sky Isle (temperate, no snow), as it paints the wild islands
  (`PaintedBiomeSource`, now for any structure that `PaintsBiome`, an Exile Core interface), so the isle's grass,
  flowers and trees are the Sky Isle's and the town's layout suits that biome, not the snow of the peaks.
- **The dock.** A windspar jetty five wide runs 14 blocks out over the rim to a mooring mast with a lantern. Its
  landward end is the town's **gate** (`TownBuilds.Town.dock`, Commons `RoadWorks.gate`), as a cavern town's mouth is:
  roads and merchants end there. It is where you land.
- **Growth stays on the isle.** A standing sky town's ground is read as a cavern's floor is (`LiveGround`): the air
  past the rim is a chasm, so no lot, street or paving is laid off it.

## Where they stand

| Size | Name | Structure | Grid | Act | Isle |
|---|---|---|---|---|---|
| Hamlet | Sky eyrie | `settlement_sky_hamlet` | 72 chunks (about 66 tries) | 4 | At least 36 each way, 16 deep |
| Hub | Sky city | `settlement_sky_hub` | 120 chunks (about 24 tries) | 5 | At least 64 each way, 28 deep |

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

## What they look like

Offline pictures (2026-12-18, `python3 tools/worldgen/sky_city_preview.py OUT_DIR`): the isle and dock from the real
`SkyIsle`, the buildings from the real Japanese blueprint templates, in flat colours.

![A sky eyrie](places/img/sky-eyrie.png)
![A sky city as generated](places/img/sky-city.png)
![A sky city grown](places/img/sky-city-grown.png)

What differs from the game: where each building stands is the script's own street, not `TownPlan`'s; the Sky Isle's
trees, flowers and grass are not drawn; no light, sky, fog or people; thin blocks are drawn as full ones.

What the pictures show (the agent's read): it is a village on a level table. The isle is wide and bare round the
town, the underside is shallow, the dock is small and no road reaches it, and nothing in the buildings says their
people fly.

## Open work

- Compile, boot and tour them: the counts, the clearances and the isle's look are first guesses (#3589).
- More peoples who fly (#3590). Sky towns in the other layers (#3591).
- The flyers' kit (perches, roost islets), the sky market (`site:sky`), working airship berths, the town's water, and
  the map and Ledger marks at the dock ([#3592](https://github.com/cybersicilian/exilecraft/issues/3592)).

## Where the code is

- Exile Command `role/growth/`: `SkySite` (the spot, the level, the `sky` settings), `SkyIsle` (the shape, pure),
  `SkyIslePiece` (the isle's blocks and the dock), `SkyPeoples`, `SettlementStructure.skyTown`, `SettlementFounding`,
  `LiveGround`, `TownBuilds.Town.dock`; `compat/SettlementHubs` (the gate). Test: `SkyIsleTest`.
- Exile Core `world/gen/PaintsBiome`; Exile Wilderness `world/island/PaintedBiomeSource`, `SkyIslandStructure`.
- Data: `datapacks/exile-world/data/exile_command/worldgen/structure/settlement_sky_{hamlet,hub}.json`,
  `structure_set/settlement_sky_{hamlets,hubs}.json`, `tags/worldgen/biome/has_structure/sky_settlement.json`;
  mob levels in Exile Core's `exile/mob_levels/places.json`.
