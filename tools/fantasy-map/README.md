# The fantasy map

A hand-drawn world map of one world, in a pannable, zoomable web viewer (tiles painted in the page, layers, search,
labels). Ian, 2026-12-10: "make a world map in a fantasy style (and make a utility) that makes a DnD-esque fantasy world
map that plots everything for a given server ... a Google Maps-esque utility".

It draws terrain, biomes, relief, coasts, rivers and lakes, regions and their names, the rings, Annal's settlements
(living seats, sized by people) and roads, the fallen seats (the delves' sites), landmarks, the wayside, the Sunken
Foundry, and, for a live world, the chunks it has generated. The look is the pack's: parchment, brass, Resonance
blue-white for what is chosen, one font (IM Fell English), no expository text.

## Run it

```sh
node tools/fantasy-map/build.mjs --seed 2027                                  # out/2027/: the simulation's terrain + seed 2027's seats
node tools/fantasy-map/build.mjs --world pack-run/server-bc2027/bc2027        # a live world: its export, seats and region files
node tools/fantasy-map/build.mjs --export <worldmap.json> [--seats <annal-seats.txt>] [--out <dir>]
node tools/fantasy-map/serve.mjs [dir]                                        # then open http://localhost:8790/ (PORT=… for another)
```

`build.mjs` writes `<out>/atlas.json` beside a copy of `web/`, so the folder is the page: open it through `serve.mjs`
or publish the folder as it is (the artifact below). Node only; no packages.

## Where the data comes from

| Piece | With a real export | Without one (`--seed`) |
|---|---|---|
| Terrain, biomes, water, regions, names | the world-map export (`/exile_wilderness worldmap`, docs/worldmap.md), read as written | the globe's reference simulation (`tools/globe/js/world.js`): the pack's rules on stand-in noise, not the game's terrain |
| Streams | the export's drainage plan (version 2 since 2026-12-09), else its river biomes | the simulation's drainage plan |
| Settlements, fallen seats, roads | Annal's `annal-seats 1`: `<world>/annal/seats.txt`, else `pack/config/exile_command/annal-seats-<seed>.txt`, else Annal's `seats` tool if built | same |
| Landmarks, structures | the export's places (`places.at`, every forecast structure) | the simulation's landmarks, ziggurats and wayside |
| Generated chunks | the world's `region/*.mca` headers (`--world` only) | none |

Seats follow the game's rules (`AnnalSeats`): a seat counts where a settlement start could stand within 128 blocks
(`REACH`) on dry ground, and nothing stands on the Foundry's own ground (512 blocks); the others are left off and
counted in the build's output. Settlement names come from the region's voice (`tools/globe/js/names.js`, the
culture name sets); the game names its towns itself, so names can differ. Sizes: city 700+ people, town 400+,
village 150+, else hamlet.

## The modules

| File | Does |
|---|---|
| `build.mjs` | the command: picks the sources, writes the bundle |
| `lib/terrain-sim.mjs`, `lib/terrain-export.mjs` | one terrain model from either source |
| `lib/classes.mjs` | biome id → glyph class (trees, conifers, marsh, desert, peaks, …) and wash colour |
| `lib/rivers.mjs` | a drainage grid walked into stream polylines, simplified |
| `lib/seats.mjs`, `lib/roads.mjs` | Annal's seats placed and named; roads routed by A* on the terrain |
| `lib/regionfiles.mjs` | generated chunks from region file headers |
| `web/js/atlas.js` | loads and decodes the bundle (gzip + base64 grids, as the world-map export) |
| `web/js/paint.js`, `glyphs.js`, `lines.js`, `noise.js` | a tile painted by hand: wash, relief, inked coasts, ripples, borders, glyphs, rivers, roads |
| `web/js/marks.js`, `labels.js`, `features.js` | symbols and names over the tiles, placed by priority without overlap |
| `web/js/view.js`, `ui.js`, `main.js` | camera, tile cache and input; search, layers, place card, readout, scale |

Reuse: the tile painter takes only the bundle, so an in-game diegetic map can draw from the same `atlas.json`
(the drawing rules are in `paint.js` and `glyphs.js`; a Java port would read the same grids).
