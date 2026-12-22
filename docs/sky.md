# The sky over the globe

Ian, 2026-12-01: "celestial bodies - especially with celestech, we should now properly model day and night and
celestial bodies based on where you are on the sphere. Perfectly calibrate rotation and positional speeds of course
though to match the standard Minecraft day / night cycle."

The overworld is a sphere ([globe.md](globe.md)), so the sun, moon and stars stand where they would over each place on
it, and day and night follow the sun over you, not one world clock.

## The planet

- **It spins once every 24,000 ticks**, vanilla's day. The axis runs through the Foundry and the Rising at the equator's
  reading, and is turned off them nearer the poles, so the Foundry has a day and a night (§ More day than night).
  The stars wheel round the celestial pole.
- **It is tilted like Earth**, 23.44° (Ian's card: "Foundry pole, start at equinox"). The sun goes round the ecliptic
  once a calendar year (168 days, [calendar.md](calendar.md)):

  | Day | Sun | Day at the Foundry |
  |---|---|---|
  | 7th of Sowing | spring equinox | 58% of the clock |
  | 7th of Highsun | longest day (summer solstice) | 64% |
  | Harvest Home | autumn equinox | 58% |
  | Hearthwatch, 7th of Longnight | shortest day (winter solstice) | 53% |

  Days lengthen toward summer; the south has its summer in Longnight, and the seasons go with the sun (§ Seasons).
- **New worlds wake on the 1st of Sowing** (Serene Seasons `starting_sub_season = 2`), a week before the equinox, in the
  morning: at the Foundry the sun stands 10° to 20° up.
- **The moon** goes round its phases every 8 days, vanilla's: full when vanilla draws it full, with each phase 45° of
  elongation from the sun. Its orbit is tilted 5.14° to the ecliptic. It is no longer always opposite the sun: a
  waxing crescent follows the sun down in the evening.

## More day than night

Ian, 2026-12-02: the cycle should be "a little bit more "natural" at all latitudes, regardless of hyper realism", with
"more daylight than night especially in the starting area". Three numbers in `SkyCalibration` bend the planet's plain
sky; none of them touches the equator's own day.

- **The pole is turned off the Foundry** (`poleTurn`, 50° by the sine of the latitude; `Sky.place`). Every time zone
  meets at the spin pole, so a place there can have no day of its own. Turned, the Foundry has the sky of 40° north on
  the prime meridian's clock: the sun rises in the map's east, stands in its south at noon and sets in its west.
- **Half the seasonal climb** (`sunSwing`): the sun goes 11.7° either way through the year, not 23.4°. The seasons
  themselves still use the full tilt (§ Seasons).
- **The sun leans toward you** (`sunLean`, 20° by the sine of the sky latitude), so winter days stay longer than nights.

| Where | Day (sun over 4° up), shortest to longest |
|---|---|
| Foundry, and the Rising half a year on | 53% to 64% |
| 560 blocks north of the Foundry on the map | 53% to 70% |
| Equator, every meridian | 54% all year |
| Anywhere | over 51% all year (`SkyTest`) |

**The still points.** A world with time zones has one place in each half where they meet. They lie on the far side's
meridian (180°), 51° north and south: about 2,100 blocks north of the Foundry on the map, and as far from the Rising. Round
them the sun circles above the horizon and it is hardly ever night; beds do not open there by day.

## Calibration

A place's **local time** is the world clock shifted by its longitude, a day per 360°. The sun's hour angle follows
vanilla's time-of-day curve at that local time, the curve that lingers round noon so days run longer than nights.

- **On the equator at an equinox**, every place has vanilla's day exactly, at its own local time.
- **On the prime meridian** (due south of the Foundry, where the map's compass and the globe's agree) the world clock
  is the local time: on its equator at an equinox the sun, the light and every darkness rule are vanilla's, tick for
  tick, and sleep ends at 24,000 as vanilla's does.
- **Toward the still points** the curve fades to a steady turn (weighted by the cosine of the sky latitude), because
  local time means nothing where the meridians meet; the sky stays continuous over them.
- **Light is vanilla's formula on the real sun.** Every vanilla rule that reads the time of day (sky colour, light
  level, darkness, stars, fog, clouds) reads the time of day whose sun stands as high as the real one, on the same side
  of noon. Full day from 14.5° up, vanilla's "day" from about 4° up, full night from 14.5° down.

## The local sun drives the game

Ian's card: "Local sun drives the game".

- **Server.** Whatever is being ticked asks the sun over itself (`sky/SkyContext`, one stack per thread, since Async
  ticks entities on several): entities (undead burn, endermen,
  foxes), players (sleep is kept up), block entities (daylight sensors, CelesTech's solar panels and star sights), and
  getting into bed. Monster spawning reads the sun over the very block. Outside a tick the level alone answers with
  the world clock, the prime meridian's sun, so our own systems that ask there (events, interactions, random ticks,
  server-wide jobs) ask `LocalSky` for the place instead (#1689, § Night outside a tick).
- **Sleep** opens by your local night. Half the players in a dimension asleep skip the night: a new world starts with
  `playersSleepingPercentage` at 50 (`sky/SleepShare`, in place of Morpheus, Ian 2026-12-09; vanilla's default is 100,
  and `/gamerule` still changes it). When enough are asleep, the clock runs on to the last sleeper's own
  morning: the sun as high as vanilla's at waking (12.4°), or its highest that day if it climbs no higher, at most a
  day. A sleeper in a polar night sleeps one day round. Asleep by day (through a storm), you wake the morning after the
  night to come, as in vanilla.
- **Phantoms** skip vanilla's world-wide darkness gate and come only where it is dark over the player (vanilla's
  darkness 5).
- **Afflictions.** Vampirism's sun burn reads the time of day, so it is local already. Werewolves' night and full
  moon read the world clock; Exile Compat's `werewolves.LocalNightMixin` (`afflictions/LocalNight`, #3057) puts them
  on the time of day too (the sun below the horizon), with the moon's phase the world's, as for our own werewolf
  form. `LocalNightGameTest` checks both at a night column and a day column at one clock.
- **Client.** The camera's sky is worked out once per tick and chunk (`sky/client/ClientSky`); every colour and light
  level reads it, and the sky renderer turns the sun, moon and stars by its frame.

## Night outside a tick

Exile Core's `LocalSky` answers for a block from anywhere on the server: `dayAt` and `isNightAt` (vanilla's `isDay`
and `isNight` there), `timeOfDayOver` (`getTimeOfDay`), `tickOfDayAt` (the hour in vanilla's ticks, 0 sunrise, 18,000
midnight) and `localDayAt` (the day count, turning at the local sunrise). Where the sun is not local they give the
level's own answer, and on the client the camera's. Code run inside a tick (player, entity and block entity ticks and
their events) may ask the level as vanilla does.

| Reads the sun over its place | Where |
|---|---|
| Werewolf form: its night, and which night (a call lasts from local dusk to dawn) | `forms/Werewolf` |
| Vampire's sun burn, a carrier's night bite | `forms/Vampire`, `forms/Forms` |
| Open-day and moonlit traits, hot country | `character/CharacterVerbs`, `OddVerbs` |
| Glass-roof sun for rooms, greenhouses, frost, crop bands, cellars | `world/RoomClimates.sunNow(level, pos)` |
| Dew cairns and cisterns at dawn | `world/capture/CaptureBlockEntity` |
| Campfire weather (drying racks, salt pans) | `food/campfire/CampWeather` |
| Night variants | `variant/VariantRules` |
| Stealth: how bright the sky is over the one seen | `stealth/WorldSight` |
| Night perks on events (Finale, Lord of Night, Dark Running, Catnap, Witching Hour, the night cue, stargazing) | `skills/`, `event/NicheActs` |
| Grave robbing: the witching hour and Restless Help | `crime/Graves` |
| Rum Run, the Night Market, a jail tunnel, townsfolk's "night" talk | Commons `law/`, `world/TownTopics` |
| A hall's bell by day, a night toll heard | Legends `calendar/CalendarHooks`, `raids/invasion/InvasionToll` |
| Starfall Night: each player's own night on the feast's date, and about one random night a month (#3276) | Legends `calendar/StarfallNight` |
| Shades of the restless dead, the Wreckers' shore lights | by the town's clock (`TownClock.night`) |
| Sun Disc's dazzle, Shadow Reap | Tinkers `artefact/verb/Act5Verbs`, `Act9Verbs` |
| Party watches use the defended town’s night. Ghost expires at the stolen-from room’s next waking sun, capped at one day as for sleep. | Legends `Undertakings`, Commons `law/Burglar` |
| Sun Dial, stargazing, Night Shift and Tracks at Dawn use the player’s sun and local day. | Core `WrittenFeatVerbs`, `OddJobsWaveTenPerks` |
| The Archivist's daytime refusal | Frontier `foundry/BoundCaptives` |

**Kept on the world clock** (the prime meridian's sun), on purpose:

- **Days are counted on the world clock**: pay, stock, the daily step, the calendar's dates and feasts
  ([calendar.md](calendar.md)), and the moon's phase (one moon for the world).
- **The nightly rolls for raids and invasions** (Legends `RaidManager`, `InvasionManager`): one roll a world night,
  or at any town's own night for raids. The raid or invasion itself then keeps its town's hours (`TownClock`, #2781).
- **Hearthwatch's muster herald** goes out at the world clock's dusk the evening before the feast: one herald for the
  world, as the feast is one date for the world.
- **Exile Command's alarms** step down at first light by each town's clock with Commons, and by the world clock only
  without it.
- **Enhanced Celestials' lunar events** (blood moon and the like) start and end on the world clock: one event over the
  whole world, as the moon's phase is. Its moon is drawn where the globe puts it (§ What draws it), and its spawn rules
  only matter where it is dark over the ground anyway, since monsters spawn by the sun over each block.
- **Other mods' own clocks**: Cosy Critters' moths (our `DaytimeMothGateMixin` only matches its rule) and anything else
  that reads `dayTime` itself rather than the level's time of day.

## Seasons

Ian, 2026-12-02: "It is intended that seasons do differ by hemisphere" ([#1786](https://github.com/cybersicilian/exilecraft/issues/1786)).

- **North of the equator** a place has the calendar's month. **South of it** the month is half the year on: Highsun's
  weather comes in Longnight.
- **The tropics fade.** Within 23.44° of the equator (the tilt) the swing shrinks with the latitude, down to none on
  the equator, where it is midsummer all year. A place there goes only part of the way from midsummer to winter and
  back, so the two halves meet without a seam, and a step of latitude never changes the season by more than a month.
- **Whole months.** A place's season changes only when the calendar's month does.
- **The calendar is one for the world**: months, feasts and dates ([calendar.md](calendar.md)). So is the weather's
  frequency (one level has one rain) and the wet and dry seasons of Serene Seasons' tropical biomes, which go by biome.
- **Off the globe** the season is the calendar's.

| Reads the season where it stands | How |
|---|---|
| Temperature, snow, ice, rain or snow, room climate | `SeasonHooksMixin` (Serene Seasons' `getBiomeTemperature`) |
| Melting | `RandomUpdateHandlerMixin`: the melt loop runs all year, each chunk at its own season's rate |
| Crops, "In its season" | `ModFertilityMixin`, `Seasons.onHarvest` |
| Grass, leaf and birch colours | `SeasonColorHandlersMixin`, `ModClientMixin` |
| Season sensor | `SeasonSensorBlockMixin` |
| Dynamic Trees' growth, fruit, seeds and melting | `SereneSeasonsSeasonProviderMixin` |
| Wildfire, pollen | `Wildfires.season(level, pos)` |
| Tide's fish | `SeasonsCompat.getSeason(level, pos)` (mods/tide FORK.md, change 13) |

**For other systems:** `LocalSeasons.at(level, pos)` in Exile Core `sky/` (either side, any thread, with or without
Serene Seasons) gives a `LocalSeason`: `month`, `season`, `dayOfYear`, `hemisphereDay` (before the tropics' fading) and
`swing` (0 on the equator, 1 from the tropics to the poles). The rule is `LocalSeason` in `libs/exile-rules` `sky/`.

## What draws it

- **Vanilla's renderer**: the sky frame replaces `rotY(-90) rotX(timeOfDay)`; the moon is turned to its place with its
  lit limb toward the sun (on the texture's left while waning, its right while waxing); the sunrise glow and the fog's
  sunrise tint open under the sun wherever it rises.
- **CelesTech**: `Cielo.giro`, the one turn every CelesTech body is placed by, answers with the same frame when asked
  for the time of day the level gives here, so its sun, planets, catalogue stars, comets, deep sky, solar panels and
  star sights all agree. Its detailed moon stands at the globe's moon, lit toward the sun.
- **Enhanced Celestials** keeps retexturing and sizing the moon; only where it stands changes.
- **Iris and Exile Lantern**: Iris's sun and moon positions and its shadow camera follow the frame (the real tilt,
  not the pack's Sun Path Tilt); four uniforms carry the frame to shader packs (`exileSkyX`, `exileSkyY`, `exileSkyZ`,
  `exileNorthPole`, zero off the globe). Exile Lantern wheels its stars in it and sets the **Hollow Star at the
  celestial pole**, the star the others wheel round (default call 4 below).
- **Holds**: a place can hold the sun at one height for the camera, turning the whole sky up or down the sun's
  vertical circle (`ClientSky.hold`). The Scintillant Sands hold it 2.9° down, eternal dusk; the server's day goes on.

## Dawn mist and rainbows (#1784)

- **Dawn mist** lies in low ground (the ground 12 blocks round you against the ground 56 blocks round) from first
  light until the sun stands about 16° up, where the biome is humid and the air cool; rain in the last twenty minutes
  makes drier country misty too. Vanilla's fog closes round an eye in it; Exile Lantern draws it per pixel under its top,
  so from a hill it lies in the valley (uniform `exileMist`: thickness, top). It is only ever nearer than the fog already
  there. The cloud layer and WS&T's storm clouds draw above it.
- **The loaded edge** (Ian, 2026-12-17: "chunks are popping in before the fog covers them"). A chunk must never load
  in clear view. Where nothing is drawn beyond the loaded chunks (no Distant Horizons, or no far land made there yet),
  the fog ends a chunk and a half inside the nearest chunk still missing ahead, so new chunks arrive inside it; where
  far land stands behind them the view stays open, and the fog opens again over about two seconds once it is made.
  Exile Core's `progress/client/FogCover` keeps the edge each tick (`HorizonCover` asks DH by compass sector, so
  turning never waits for an answer); vanilla's fog, DH's own fog and Exile Lantern (uniform `exileFogFar`: blocks,
  measured level, 0 while open) all draw it. Before this, Exile Lantern closed its fog at DH's distance whether or not
  DH had land there, and the edge without shaders was dropped on every turn of the head. DH's land is asked only in
  the current client level in any dimension, including multiplayer; unavailable DH data leaves the view open.
  Multiplayer and dimension behavior still need an in-game check (#3588).
- **A rainbow** stands 42° round the point opposite the local sun for about four and a half minutes after rain stops over
  you, while the sun is up and under 42°. The server tells a client when rain starts and stops (`RainSync`), because
  storms are local.
- Rules: `libs/exile-rules` `weather/DawnMist` and `weather/Rainbow` (`DawnMistRainbowTest`). Drawing: Exile Wilderness
  `client/sky/DawnMistClient`, `client/sky/RainbowClient`. The mist reads sixteen heights a second, and only at dawn.

## Moss on the shaded side (#1785)

Rock faces and thick trunks in damp, mild country carry moss on the side away from the sun's path: toward the celestial
pole north of the equator (the map's north round the Foundry), away from it south of it (`ShadedSide` in `libs/exile-rules`
`sky/`, checked against the noon sun in `ShadedSideTest`). It thins toward the equator and the still points and is not laid
within about 6 degrees of the equator. Exile Wilderness
`world/moss/ShadeMossFeature` lays it once a chunk in the last generation step, on `#exile_wilderness:moss_rock` and on
logs at least two across. The moss is Immersive Weathering's thin layer, the one owner of moss; without that mod none is
laid. Land generated before this keeps its bare rocks.

## Where the code lives

- `libs/exile-rules` `sky/`: `Sky` (the planet, calibration, views, time of day, waking), `SkyCalibration` (Earth's
  tilt on the Reckoning of the Fall, and the three numbers of § More day than night), `Rotation`, `Dir`. Tested in `SkyTest`.
- Exile Core `sky/LocalSky` (which levels, the day-of-year clock, per-chunk cache, sleep and phantoms),
  `sky/SkyContext` (the ticked place), `sky/client/ClientSky` (camera view and holds); mixins in `mixin/sky/` (Level,
  ServerLevel, ServerPlayer, block entity ticks, PhantomSpawner, LevelRenderer, FogRenderer) and
  `mixin/compat/celestech/`, `mixin/compat/iris/`. The season clock comes from `compat/sereneseasons/Seasons`.
- A level's sun is local when it has sky light and a turning day, draws the overworld's sky (overworld effects, or a
  layer that shares them: the Welkin, registered by Exile Wilderness) and the globe has its frame. Anywhere else the
  sky is vanilla's.
  The Sift (`the_sift:the_sift`, #3202) fails both: its type draws `the_sift:the_sift` effects, and it is not in
  `rings/dimensions.json`, so it has no frame. Its sun is its own type's clock, its rain vanilla's (WS&T keeps to the
  overworld) and its season the calendar's (Tide's fish too). Checked in the code, 2026-12-13; not yet booted.
- `libs/exile-rules` `sky/LocalSeason` (tested in `LocalSeasonTest`), Exile Core `sky/LocalSeasons`,
  `compat/sereneseasons/Seasons` and the mixins in `mixin/compat/sereneseasons/` and `mixin/compat/dynamictrees/`;
  `LocalSeasonsGameTest` runs with `-PwithSereneSeasons`.
- Exile Frontier's `client/SandsTwilight` is a hold.
- Towns keep the sun over their centre (#2781): Commons' `world/TownClock` falls back on `LocalSky.timeOfDayAt` when
  no source (a cavern town's lamp-day) speaks for a town, so its folk's day, shop and work hours, the alarm's first
  light and the raid and invasion night follow its own sun. Days are still counted on the world clock.
- Exile Lantern: `lib/common.glsl` (the uniforms), `lib/stars.glsl`.

## Limits

- **Kept: the stars keep their place against the sun through the year** (#1691). The frame turns with the sun, as
  vanilla's and CelesTech's do, so the night sky doesn't change with the seasons. A sidereal frame would need
  CelesTech's catalogue placed by true right ascension and vanilla's star buffer turned by a frame of its own, in
  every renderer that turns by ours (vanilla, CelesTech, Iris, Exile Lantern); left as it is until someone asks to
  see the winter sky.
- **Exile Lantern's Sun Path Tilt** applies only off the globe; its option says so. On the globe Iris's sun, moon and
  shadow camera follow the frame (the real tilt) and Lantern's stars wheel in it (#1691).
- **Other mods' suns.** Weather mods (Weather, Storms & Tornadoes, Immersive Weather) and Enhanced Celestials read
  the camera's time of day through vanilla, which is right for colour and light. One that turns a sun or moon of its
  own by vanilla's angle, not through `LocalSky.hereAt` or the renderer's frame, would still draw it at vanilla's
  place; Enhanced Celestials' moon is moved (§ What draws it). Kept (#1691).
- Headings (F3 Facing, the Ledger) keep the map's compass (#1630; Ian, [#1690](https://github.com/cybersicilian/exilecraft/issues/1690)),
  so the sun rises in the map's east on the prime meridian and round the Foundry. Elsewhere it rises where the sky shows.
- Not yet booted: [#1688](https://github.com/cybersicilian/exilecraft/issues/1688) is the look and play check.

## Calls made by default

1. **The world clock is the prime meridian's sun.** Vanilla and other mods asking outside a tick get it; our own
   systems ask `LocalSky` for their place (§ Night outside a tick), and the few kept on the world clock are listed
   there. Enhanced Celestials' lunar events stay one world-wide event on it.
2. **Waking matches vanilla's sun** (12.4° up), not "first light", so the prime meridian's equator sleeps exactly as
   vanilla does.
3. **The moon's lit limb faces the real sun**, and the moon's slot in shader packs stays opposite the sun, as packs
   expect for night shadows.
4. **The Hollow Star is the celestial pole** in Exile Lantern on the globe: "it never moves: the other stars wheel
   round it", 40° up in the map's north at the Foundry. Below the horizon south of the equator. Off the globe it
   hangs in the north as before.
5. **The equator is midsummer**, the one month Serene Seasons leaves temperature and colour alone, so a tropical place
   is the biome as it was generated.
6. **The sky's pole leaves the Foundry** (§ More day than night) rather than the sun being lifted over it: only a moved
   pole gives the starting area a day and a night. The still points go to the far side, the farthest from the prime
   meridian.
7. **The Sands hold keeps the sun's bearing**: dusk where the sun really is, so in the morning it is a held dawn.
