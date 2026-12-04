# Weather and natural disasters

Ian, 2026-11-29: "Better weather systems, please (more dynamic weather and events, maybe even natural disasters?)".
His calls the same day: **Weather, Storms & Tornadoes (WS&T) is the engine**, and the first slice has all four
disasters: **wildfire, flash flood, tornado, and blizzard and sandstorm**.

## The split

| Piece | Owner | What it does |
|---|---|---|
| Storm fronts, clouds, rain under each storm, thunder and lightning, hail, high wind, funnels (F0 to F5 over land, C0 to C5 over water), sandstorms, snowstorms, wind, the forecast radar, sensors, sirens, the Deflector | WS&T 2.8.7 (`pack/mods/weather-storms-tornadoes.pw.toml`, with CoroUtil) | The weather itself: what forms, where it moves, how it looks and sounds |
| "Is it raining here?", "how does the wind blow?", "which storms are near?" | Exile Core `world/weather/Sky` | One question point for the pack. WS&T's rain is local, so `level.isRaining()` is no longer the answer; everything asks `Sky` |
| How strong a funnel may grow where it stands | Core `compat/weather2`, `libs/exile-rules` `weather/TornadoCaps` | Rings of danger round the Foundry, as the biomes and acts are |
| Wildfire | Core `world/weather/Wildfires`, rules `weather/Wildfire` | Lightning on dry land becomes a fire front that runs downwind |
| Flash floods | Core `world/weather/Floods`, rules `weather/Flood` | Rivers and swamps rise under a long downpour, then drain |
| Blizzard and sandstorm exposure | Core `world/weather/WeatherHazards`, rules `weather/Exposure` | Frost in a snowstorm, grit in a sandstorm, both only under the open sky |
| Feeling a storm coming | Core `WeatherHazards`, rules `weather/Forecast` | The Weatherwise feat and the Fisher background warn of the worst storm on its way |
| Seasons | Serene Seasons (`compat/sereneseasons`) | Summer dries land twice as fast for wildfire, winter half as fast |

Without WS&T (Core's dev run, tests) `Sky` falls back to vanilla weather: rain everywhere at once, thunder as one
world-wide storm (a snowstorm over cold biomes), no wind. Every rule still runs.

## The disasters

**Tornadoes.** WS&T forms them where hot and cold air meet. Core caps each funnel by its straight-line distance from
(0, 0), the ring radii of docs/worldgen.md: F0 in the Wake (1,200), F1 in the Settling (3,000), F2 in the Frontier
(5,400), F3 in the Hardlands (7,800), the full scale only in the Outlands. A funnel that drifts inward weakens a stage
a pass. Funnels rip up wooden blocks, leaves, plants and fences (WS&T's refined grab rules: never dirt, grass, sand or
logs), so building in stone is the answer, and the Weather Deflector (Act 4, steel and precision mechanisms) turns
funnels away within 150 blocks. The Deflector is set to stage 4 and up, so ordinary storms, and the rain farms need,
still pass. The tornado sensor and siren (Act 3) warn a town.

**Wildfire.** Core remembers, per 64-block area, when it last rained there. Land that has had no rain for 3 game days
(1.5 in summer, 6 in winter) is tinder, if its biome is warm enough (temperature 0.5 or more) and not wet (downfall
0.8 or less: no jungle or swamp fires). Lightning on tinder starts a front: every 2 seconds it lights up to six fires in
a fan downwind (narrower and longer the stronger the wind) and drifts 1 to 3 blocks downwind. It goes out in rain, after
four steps with nothing to burn (a river, a firebreak, bare stone, a road), or after 3 minutes. Vanilla fire burns what
it lit. At most 4 fronts burn in a world at once. WS&T's own lightning fires are off, so only dry land burns.

**Flash floods.** Each 48-block square of a `#exile_core:floods` biome (rivers, swamps) near a player soaks while a heavy
storm (thunder, hail or a funnel, not a shower) pours on it, and dries four times slower than it soaks. After 2 minutes
of downpour the water rises a block, after 4 a second: new water sources spread out from the river's surface over its
banks, into low ground and open doors, a layer at a time, up to 1,500 a square. Every block placed is saved, and
2.5 minutes after the storm has gone exactly those blocks drain, so a flood never leaves new water in a finite world.

**Blizzards and sandstorms.** WS&T draws the whiteout. Core adds what it does to someone caught under the open sky. In a
snowstorm frost builds as in powder snow, up to a cap set by the storm's thickness: only a full blizzard (0.8 and up)
freezes you to the point of harm. Warm clothing (vanilla's freeze-immune wearables: leather), a Warm Belly dish or a fire
within 3 blocks keep it off. In a sandstorm grit wears every worn armour piece a point every 3 seconds and cuts a bare
face for half a heart (`exile_core:sandstorm` damage); any helmet (`#exile_core:face_covering`) keeps the face. A roof
over you ends both. Snow and sand buildup are off in WS&T's config (performance, and Snow! Real Magic is still a "Try").

## Reading the weather

A player with the Weatherwise feat ("feel a storm coming a day ahead") or the Fisher background gets one action-bar line
per storm, for the worst storm whose course will carry it over them within a game day: "You feel a tornado building to
the west, before long." Plain rain is never worth a warning, and a storm already overhead is no news. The forecast block
(WS&T's radar, Act 3) is the instrument for everyone else.

## Bosses

Frontier's Gale Orrery and the Recurrence asked vanilla for thunder, which WS&T locks off. They now ask `Sky`: the Storm
Lens works under a thunderstorm over the player, the Orrery flees when the storm over it passes, and the Recurrence
summons a WS&T thunderstorm over its arena (`Sky.summonThunder`, as WS&T's own `/weather2 summon storm_lightning`) and
clears it at the end.

## Data and config

- `mods/exile-core/src/main/resources/data/exile_core/exile/weather/weather.json`: every number above (`WeatherTable`).
- `pack/config/Weather2/*.toml`: WS&T's config. Changed from its defaults: block breaking fires the cancellable event
  (claims and protections hold), weather in the Overworld only, Deflector from stage 4, sand and snow buildup off, the
  wind turbine's FE 0. Everything else is WS&T's default; particle rates need a spark profile in a client (see Open).
- `datapacks/exile-progression/data/weather2/recipe/`: the instruments on Create parts (brass, copper sheets, electron
  tubes; the Deflector on steel and precision mechanisms). Cut: wind turbine (a second FE source), wind vane
  (Supplementaries' is the one), anemometer, sand layer. Ledger rows: `docs/progression/ledger/nature.csv`.
- `WeatherEvents.listen` hears wildfires and floods start and end, for Legends' Chronicle and Commons' mood.

## Tests

- `libs/exile-rules`: `WeatherRulesTest` (12): arrival times, the worst storm wins, bearings, ring caps, drought by
  season and biome, fire runs downwind, flood rise and drain, soaking, whiteout hazards, frost caps.
- Core GameTests, batch `exile_weather` (6): a front runs downwind and stops at a stone firebreak; rain puts it out; a
  flood fills over a bank and drains to exactly what was there; a blizzard chills unless warm or roofed; a sandstorm
  wears armour; only a storm pours.
- With `-PwithWeather2`, batch `exile_weather2` (2): a summoned WS&T thunderstorm is thunder to `Sky` and clears; an F4
  funnel near the Foundry is held back and capped at F0.

## Open

Nothing here has been seen in a client yet.

- [#480](https://github.com/cybersicilian/friendsgiving-mc-27/issues/480): boot the pack with WS&T, a client tour of each storm kind, a spark profile to set the particle rates.
- [#481](https://github.com/cybersicilian/friendsgiving-mc-27/issues/481): other mods (Tide's storm catches, farmland, Channeling, charged creepers) still ask vanilla for rain, which WS&T keeps off; recommended fix is a Core mixin on `Level.isRainingAt` that asks `Sky`.
- [#482](https://github.com/cybersicilian/friendsgiving-mc-27/issues/482): wildfire and flood `WeatherEvents` into Legends' Chronicle and Commons' town mood; tornado touchdowns near towns.
