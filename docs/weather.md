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

**Heights.** WS&T's storm clouds sit at 200, under the Welkin's cloud layer at 256 (`docs/welkin.md` § The cloud
layer), so a storm hangs below the overcast and none of its sprites cut into it.

**Levels with weather of their own.** WS&T runs in the overworld only. A level may install its own `Sky.Source`
(`Sky.install(level, source)`), which answers there in place of the engine: the Welkin's thunderheads over the cloud
sea (#1608, `docs/welkin.md`, rules `weather/CloudSea`), dry thunder cells that build over summits, so the Storm Lens,
the Gale Orrery's call and lightning seeking metal work above the clouds.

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

## Vanilla's rain under a local sky

WS&T keeps vanilla's world-wide rain off. With WS&T loaded, Core answers vanilla's own rain questions from `Sky` (`mixin/weather`, [#481](https://github.com/cybersicilian/exilecraft/issues/481)).

- **`Level.isRainingAt(pos)`** (server side): rain falls on a block when all of these hold:
  - a storm is precipitating over it
  - the sky above it is open, with nothing motion-blocking overhead
  - the biome rains there

  So farmland drinks, entities count as in the rain (fire on them goes out), and a fishing bobber bites faster. Every mod that asks per block sees the storm.
- **Fire:** vanilla first asks "is it raining anywhere", then "is it raining next to me". Under a local sky the first answer is always yes, so the storm overhead puts fire out and stops it spreading.
- **The `weather_check` loot condition** (Channeling's "only in a thunderstorm", weather loot) is asked at the loot context's origin.

- **Cauldrons:** vanilla's precipitation tick asks the positionless `isRaining()`. After it, the block on top of the column catches the rain or snow of the storm overhead (`Sky.catchPrecipitation`), so a cauldron under a storm fills and one under a clear sky doesn't. Snow cover is not added: that is WS&T's snow buildup, which the pack keeps off.
- **Sleeping:** a bed by day under a thunderstorm (`Sky.thunderingAt` over the bed) lets you sleep and keeps you asleep, through NeoForge's `CanPlayerSleepEvent` and `CanContinueSleepingEvent` (`world/weather/StormSleep`). Monsters nearby still keep you up, as in vanilla.

Both are [#510](https://github.com/cybersicilian/exilecraft/issues/510). `level.isRaining()` and `isThundering()` themselves are left alone, because `ServerLevel.advanceWeatherCycle` broadcasts rain to every client from them. So vanilla's own lightning and skeleton-horse traps stay off (WS&T strikes its own lightning), and any other mod that asks "is it raining at all" still hears no.

**Our own code asks `Sky`, never the world-wide flags** (2026-12-16). `python3 tools/weather/check_rain.py` lists any line in `mods/exile-*` that calls `isRaining()`, `isThundering()` or `setWeatherParameters()`.

| To ask | Call |
|---|---|
| Is a storm raining here, whatever the biome? | `Sky.rainingNear(level, pos)` |
| Does rain or snow fall here, in a biome that has any? | `Sky.precipitating(level, pos)` |
| Is a thunderstorm overhead? | `Sky.thunderingNear(level, pos)` |
| What falls now, what comes next and when? | `Sky.outlook(level, pos)`: the weather radio, the weatherglass, Smell Rain, Read the Smoke and Weather Sign all read it (rules `Forecast.outlook`) |
| Bring rain, or keep it raining | `Sky.summonRain(level, pos, ticks)`: the rainmaker brew and Rain Dance. Rain already overhead is given more water; under a dry sky a new front comes. Nothing in the Welkin, above the clouds |

Without WS&T nothing changes, because `Sky.local()` is false. A re-entrant call (an engine asking vanilla back) gets vanilla's answer.

## Disasters in a town, and relief

Core fires `WeatherEvents` as disasters happen:
- a wildfire when it is lit, and at every step it burns
- a flood as it rises
- a funnel once a second while it is on the ground, with its F scale

Legends' `relief/ReliefHooks` listens. When one of these events falls inside a town (`SettlementData.townAt`, the town's 96-block radius), the town is struck. It can be struck by each kind only once every 6 days ([#482](https://github.com/cybersicilian/exilecraft/issues/482)). The numbers are in `relief/ReliefRules`.

**Stores spoil.**

| Disaster | Timber | Cloth | Grain | Produce | Glass | Stone |
|---|---|---|---|---|---|---|
| Fire | 30% | 25% | 15% | | | |
| Flood | | 20% | 40% | 30% | | |
| Funnel | 25% | | | | 30% | 15% |

A flood that rises two blocks takes 1.5 times as much. A funnel's losses scale with its F scale: half as much at F0, up to 1.75 times at F5.

**The town is shaken.** Safety falls by 8, more for a strong funnel or a two-block flood. Every townsperson gets a folk memory of -3 that fades over 6 days; it reaches Commons' mood through Legends' folk.

**The Chronicle records it** ("the river rose over Brookmere."), and players within 384 blocks of the town hear of it.

**Relief is asked for.** Two urgent asks go up on the town's notice board, due in 4 days:
- They ask for the two goods the town loses most, at least one unit per townsperson.
- They show in any town, even one too small for a reeve.
- Goods go to them before the reeve's everyday asks.

**When a relief ask is met,** everyone who brought at least a quarter of it counts as having brought relief:
- Every townsperson's regard for them rises by 12 (`Relationship.Event.RELIEF`), the warmest a town gives, more than for a finished work order.
- The town remembers them by name for 10 days.
- The Chronicle names them ("Ada brought forty grain to Brookmere after the flood.").
- The towns linked to it by road hear of it: each of their people gives a liked gift's +5.

Smaller shares, and shares of relief that lapsed, count as a kindness (+5).

**Relief that lapses** with less than half brought leaves the town feeling abandoned: a -4 memory, community down 5, and a Chronicle line.

## Bosses

Frontier's Gale Orrery and the Recurrence asked vanilla for thunder, which WS&T locks off. They now ask `Sky`: the Storm
Lens works under a thunderstorm over the player, the Orrery flees when the storm over it passes, and the Recurrence
summons a WS&T thunderstorm over its arena (`Sky.summonThunder`, as WS&T's own `/weather2 summon storm_lightning`) and
clears it at the end. Above the clouds the Welkin's own sky answers the same calls with its thunderheads.

## Data and config

- `mods/exile-core/src/main/resources/data/exile_core/exile/weather/weather.json`: every number above (`WeatherTable`).
- `pack/config/Weather2/*.toml`: WS&T's config. Changed from its defaults: block breaking fires the cancellable event
  (claims and protections hold), weather in the Overworld only, Deflector from stage 4, sand and snow buildup off, the
  wind turbine's FE 0. Everything else is WS&T's default; particle rates need a spark profile in a client (see Open).
- `datapacks/exile-progression/data/weather2/recipe/`: the instruments on Create parts (brass, copper sheets, electron
  tubes; the Deflector on steel and precision mechanisms). Cut: wind turbine (a second FE source), wind vane
  (Supplementaries' is the one), anemometer, sand layer. Ledger rows: `docs/progression/ledger/nature.csv`.
- `WeatherEvents.listen` hears wildfires (lit, burning, out), floods (rising, receding) and funnels on the ground; Legends' relief listens.

## Tests

- `libs/exile-rules`: `WeatherRulesTest` (12): arrival times, the worst storm wins, bearings, ring caps, drought by
  season and biome, fire runs downwind, flood rise and drain, soaking, whiteout hazards, frost caps.
- Core GameTests, batch `exile_weather` (7): a front runs downwind and stops at a stone firebreak; rain puts it out; a
  flood fills over a bank and drains to exactly what was there; a blizzard chills unless warm or roofed; a sandstorm
  wears armour; only a storm pours; vanilla's `isRainingAt` and `weather_check` follow a local storm (#481).
- Legends: `ReliefRulesTest` (5): losses and relief asks, severity by size, who has brought relief, one disaster at a
  time; GameTest `aFloodedTownAsksForReliefAndRemembersWhoBroughtIt`: a flood event spoils a town's grain, posts two
  relief asks once, and 64 wheat on the board meets one and raises regard by 12, with both in the Chronicle.
- With `-PwithWeather2`, batch `exile_weather2` (2): a summoned WS&T thunderstorm is thunder to `Sky` and clears; an F4
  funnel near the Foundry is held back and capped at F0. `Weather2GameTest` has no `@GameTestHolder` (NeoForge loads
  every holder class, and this one can't load without WS&T); `Weather2Compat` registers it.

## Open

Nothing here has been seen in a client yet.

- ~~[#480](https://github.com/cybersicilian/exilecraft/issues/480)~~ (closed): boot the pack with WS&T, a client tour of each storm kind, a spark profile to set the particle rates.
- [#511](https://github.com/cybersicilian/exilecraft/issues/511): towns send relief to each other.
