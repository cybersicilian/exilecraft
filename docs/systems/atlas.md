# System: atlas and maps

What it is: the pack's one map. Vanilla filled maps re-inked and lettered (`world/places/MapInking`, `PlaceMaps`,
`client/MapLabels`), gathered into the atlas (`world/atlas/`), which draws and continues them as you walk, opens on M as a
pan-and-zoom screen (`client/AtlasScreen`, `AtlasNames`, `AtlasPaper`, `AtlasBinding`), feeds the minimap
(`client/Minimap`) and carries other systems' layers (Exile Core `map/MapLayers`: air, nests, MineTorio, realm, delve
route slips). What a map shows follows the survey ladder (`libs/exile-rules survey/SurveyRules`, Exile Core
`survey/Survey`, `SurveySync`): outline from the atlas, terrain with compass and chain, sites and the graticule with the
sextant, ore regions and levels with the theodolite, the sky with the star chart. Outside the game: the web world map
(`tools/globe`, docs/worldmap.md) and the fantasy map (`tools/fantasy-map`). Docs: docs/worldgen.md § Maps and the atlas.

Status 2026-12-11: about 62% (was 58%). Everything below is written and landed except where it says; nothing of the
12-07 to 12-11 batches is compiled or seen in game. The last 20% is Ian's build and play check.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | The atlas: fills itself, binds loose maps, continues sheets, opens on M, lists and finds places, sends its maps without lag spikes, names never overlap | Built; lag pass and name culling wait on Ian's build and a held full atlas, #3154 |
| 2 | Every survey layer drawn when its tool and level are there, and not without: outline, terrain, sites, graticule (sextant), ore regions and area levels (theodolite), Starfall craters (star chart) | All built: outline to graticule (44911261); theodolite washes and reading, star chart craters (`world/atlas/SurveyReadings`, `client/SurveyReadingLayer`, 2026-12-11). Play check #1790 |
| 3 | The star chart shows the Reaches' entrances once found | Needs the Frontier to record a found rift, #3352 |
| 4 | A player can see a region's recommended levels in game | On the map: built, the theodolite's reading (DESIGN-CALLS § The atlas's theodolite and star chart layers). Without a theodolite too (Ian, 2026-12-11: "Yes"; #2843, built, not compiled): the location banner carries a badge, crossed swords and the figures, for the region's ring band or a dimension's own band (`PlaceSync.levelFrom/levelTo`, `CompassBar.tag`); the Ledger's place entries lead with the same badge (`LedgerPlaces.Place.lo/hi`) |
| 5 | The web atlas and fantasy map drawn for seed 2027 from a real world-map export | Needs a game boot and `/exile_wilderness worldmap quick`, Ian, #3205, #3206 |
| 6 | An in-game diegetic map in the fantasy map's look (shared drawing rules) | Antigravity, #3207 |
| 7 | Docs current: worldgen.md § Maps and the atlas says what is built and what is not | Done 2026-12-11 (survey layers bullet; stale "atlas screen not yet" line dropped) |
| 8 | Compiled and play-checked: atlas screen, minimap, layers, graticule, theodolite and star chart layers | Ian's build, #3154, #1790 |

## Waiting on

- **Ian's build:** #3154, #1790.
- **Ian's boot (world-map export):** #3205, #3206.
- **Antigravity:** #3207.
- **Another lane (the Frontier/Reaches):** #3352, the Reaches' entrances on the star chart.
- **Gotcha:** the Curios `atlas` slot data (`curios/slots/atlas.json`) still ships although DESIGN-CALLS § Accessory slots cut it; the accessories lane's to remove.
