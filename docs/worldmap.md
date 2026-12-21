# The world map

Ian, 2026-12-01: "a web map that shows regions and biomes post world-generation", then: "a 3D mode that does
cutaways, … make it spherical, … export an image or a video exploration … settlement layers, kingdom layers, region
layers". His calls: the cutaway does both (the layered globe and true-scale terrain slices); kingdoms wait for
Realms 2 (#1420) and appear when holdings exist in the world.

`/exile_wilderness worldmap [step] [radius]` (op 2) writes `<world>/exile_worldmap/<dimension>.html` and its data
(`.json`), plus `viewer.html`, the page without its data, which fetches `worldmap.json` beside it (for hosting). The
page opens from disk with nothing else but three.js from cdnjs. Run in the overworld, it also maps the globe: the
underground, the layers below and the sites. Each lower layer gets a step that gives it about as many samples across as
the crust (Undergarden 8, Nether 4, Core 2 at the default 16); the underground's grid is twice the step.
`/exile_wilderness worldmap quick [step] [radius]` maps only the surface, its sites and its names, with no underground
and no layers below: those take most of a full export's time, so quick is the one to run when checking the land share
or where sites start (#1673, #1683). Its page is the 2D map alone (no globe, no slices). `/exile_wilderness worldmap probe`
checks the height probe (`world/places/TerrainHeight`) against the generator. Code: `world/worldmap/` (Java) and the
viewer beside it in resources (`viewer.html` and its modules, inlined into one page on write).

## What the page shows

- **Map (2D).** The overworld disc, the sphere's azimuthal-equidistant map round the Foundry (`docs/globe.md`), cut at
  the south pole (the rim): biome colours (natural or distinct), relief, region borders and names, rings, peaks, the
  Boundary Seas, and the graticule (a parallel every 15° of latitude, a meridian every 30°). The readout gives latitude,
  longitude and altitude as the game shows them (`docs/globe.md` § Coordinates), the compass bearing from the
  Foundry, and x, z and y in grey. Layers: regions, rings, named lands and waters, settlements, landmarks, structures,
  and duchies and kingdoms once holdings exist.
- **Globe (3D).** `docs/globe.md`: each layer's disc read as an azimuthal-equidistant sphere map, the Foundry at the
  north pole, the rim the south pole, in GlobeMap's frame (`toSphere`, +Y toward the Foundry). Each layer's disc is its
  pole distance (crust 10,019, Undergarden 2,505, Nether 1,252, Core 626), so the Boundary Seas are on the ball too. The
  crust (overworld) carries relief. A wedge cutaway, facing a compass bearing, opens it to show the
  mantle (Undergarden), outer core (Nether) and inner core (Core), each a sphere wearing its own sampled map. The cut
  faces show the crust's underground (`volume`) along the cut.
- **Slice.** Draw a line on the map; the true-scale section under it from the volume: stone, water, lava, ore, air,
  cave biomes, the surface line.
- **Capture.** A PNG of the current view; a WebM of a tour (an automatic flight) or of what you do.

To check cave-biome presence for #1669, run `python3 tools/worldgen/cave_volume.py <world>/exile_worldmap/overworld.json` on a full export. It reports sample counts by band midpoint and fails for any missing requested biome; optional biome IDs replace the default list. The grid samples biome assignments, including solid ground, and its 32-block bands cannot prove carved cave volume, exact height boundaries, surface-climate fit or playable resources. Those require further checks in the world.

## Data: worldmap JSON, version 2

Version 1's fields stay at the top level and describe the overworld; version 2 adds `globe`, `maps`, `volume`,
`places`, `names`, the `water` grid and `drainage` (2026-12-09, #1627; readers treat them as optional) and (later)
`holdings`. A grid is a little-endian array, gzipped, then base64. Biome and region grids are
u16 with VOID (65535) for no sample; height grids are signed i16. Sample `(i, j)` of a grid of
`size` stands at `x = origin + i * step`, `z = origin + j * step`, row-major (`j * size + i`).

| Field | Meaning |
|---|---|
| `version` | 2 |
| `dimension`, `seed`, `made`, `millis` | The overworld's id, the seed (a string), when, how long the export took |
| `step`, `origin`, `size` | The overworld grid |
| `seaLevel`, `minY`, `maxY`, `border`, `void` | Heights; the land's radius; the VOID index (65535) |
| `sea` | `{radius, half, pole, sphere}`: the Boundary Seas, the land's radius, the pole in whole blocks, the south pole's distance from the Foundry and the sphere's radius (3,189). Nothing past the pole is sampled: the sea wraps over it |
| `rings` | `[{name, outer}]` |
| `biomes` | `[{id, name, ground, deep, temperature, downfall, water, grass?, foliage?, modifier}]`, shared by every grid |
| `regions` | `[{id, title, kind, voice, ring, levels?, x, z, peak?}]`, `levels` the recommended character levels, "50-200" |
| `grids` | `{biome: u16, height: u16, region: u16, ring: u8, water?: u8}` over the overworld grid. `water` (overworld, with the drainage plan on; #1627) is the pack's own water at each sample: 0 dry, 1 sea (ground under still sea water), 2 lake (inside the lake's painted shore), 3 stream (the sample's drainage cell carries running water), 4 buried stream (it runs under more than the plan's `tunnel_cover` of ground). A stream is marked over its whole drainage cell, so `drainage` is the way to ink its course; off the map, 0 |
| `drainage` | The drainage plan the overworld generates with (`geo/drainage/DrainagePlan`, #1627), at its own cells: `{cell, origin, size, streamArea, riverArea, kind: u8, down: u8, catchment: f32}`. Cell `(i, j)` covers blocks `origin + i * cell` to `origin + (i + 1) * cell` on each axis, row-major. `kind` uses the `water` codes. `down` is the neighbour the cell drains to, `0` where it reaches the sea, else `d` in 1 to 8 for `(di, dj)` = `(1,0) (1,1) (0,1) (-1,1) (-1,0) (-1,-1) (0,-1) (1,-1)` (east first, turning toward the south). `catchment` is the rain gathered there in cells of full rain: a cell of `streamArea` or more carries a stream, a course ending at `riverArea` or more is a river. Follow `down` to walk a course to the sea, or reverse it to run the rivers inland from the sea |
| `globe` | `{layers: [{name, dimension, scale, disc, sphere, map}]}`, crust first; `map` is -1 for the top-level map, else an index into `maps`; a layer whose dimension isn't loaded is left out |
| `maps` | `[{dimension, step, origin, size, seaLevel, minY, maxY, ceiling, grids: {biome: u16, height: i16}}]`: the lower layers. With a ceiling, `height` is the floor of the highest open space (down through the roof to the first open block, then on to the first solid one), or -32768 where the column is rock all the way down; the biome is read at the floor, or at sea level where the column is rock |
| `volume` | The overworld's underground: `{step, origin, size, minY, cellHeight, cells, kinds, cell: u8, bandHeight, bands, biome: u16}`. `cell[(j * size + i) * cells + c]` is an index into `kinds` (`air`, `stone`, `water`, `lava`, `ore`) for the cell `c` up from `minY`, read at the cell's middle with the aquifer and ore veins on (structures and carvers aren't in it). `biome[(j * size + i) * bands + b]` is the biome at band `b`'s middle y. New exports sample biomes every 8 blocks vertically, so the 12-block Krummholz band can appear in a volume (#1668). Off the map (past the border or the sea's square): VOID biome, air |
| `places` | `{kinds: [{id, name, layer, mod}], at: i32, towns: [{name, tier, population, x, z}], skipped: {placement type: sets}}`. `at` holds triples `(x, z, kind)`, the block the site's start stands on. `layer` is `settlement` (the `#minecraft:village` tag, or village, town, settlement, hamlet or steading in the id), `landmark` (Exile's landmark placement or namespace) or `structure`. Sites are forecast by replaying each structure set's placement (random spread, concentric rings, landmarks; other placement types are counted in `skipped`) and vanilla's weighted draw (Exile's ring holds included), a structure kept when its own start test passes: the one generation runs (`Structure.findValidGenerationPoint`: the structure's terrain checks, such as Moogs' no-liquid rule, Exile's dry-ground search or a delegating structure's spawn condition, the biome at its start, and `DryLand`, which keeps land structures off water). A cheap biome test on the surface grid comes first (for one below the surface, any biome under it), so only a plausible candidate runs the real test. A jigsaw's pieces aren't assembled, so a few may still not build. The export logs the starts `DryLand` refused, by structure. Towns are the settlements that have been founded, from Exile Commons over IMC ("towns") |
| `names` | `{lands: [{name, size, km2, x, z}], waters: [{name, kind, km2, x, z}]}`: the named geography (#485, #1602), every land and island (`size` its class: Skerry, Isle, Land, …) and every river and lake (`kind` `river` or `lake`), each at the point its name stands on, largest first. `km2` counts the ball: each sample's square shrinks by `GlobeMap.areaScale` toward the south pole. Open sea isn't named; seas, bays and straits are regions |
| `holdings` | Absent until Realms 2 (#1420): `{duchies: [{id, name, holder?, baronies: [region index]}], kingdoms: [{id, name, holder?, duchies: [duchy index]}]}` |

## The viewer's modules

`viewer.html` holds the layout and styles and inlines the modules on write (each under 600 lines): `map2d.js` (the
canvas map, ledger, readout), `layers.js` (places and holdings), `globe.js` (three.js: sphere maps, relief, cutaway),
`slice.js` (sections), `capture.js` (PNG, WebM). With no data inlined it fetches `worldmap.json` beside the page,
else asks for a file.
