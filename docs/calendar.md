# The calendar: the Reckoning of the Fall

Ian, 2026-12-01: "I would like there to be a lore-friendly calendar and history of events." This is the calendar. The
history it dates is [lore/history.md](lore/history.md).

Status: **built** (2026-12-01), compiled and unit-tested, not booted. The calls below were made by default (README
rule 10); Ian can overrule any of them.

## In short

- **Years count from the Starfall.** "Year 62 of the Fall"; before it, "212 years before the Fall". Year 1 is the year
  the stars came down. The Founding Record's sixty years are years 1 to 60, and **the Wake falls in year 61**.
- **Twelve months of fourteen days**, three to a season. Each month is one of Serene Seasons' twelve sub-seasons, so
  the month on the calendar is the season outside in the north. South of the equator the season is half a year on, and
  it fades toward the equator ([sky.md](sky.md) § Seasons, #1786); the calendar itself is one for the world. A year is
  168 days, which is twenty-one moons.
- **Four feasts**, one a season, each with one verb.
- The Starwatch keep the count; the townsfolk name the months for their work. There are no weekdays: nothing in the
  pack runs on a week.

## The months

| # | Month | Season | Serene Seasons | Days of the year | The work |
| --- | --- | --- | --- | --- | --- |
| 1 | Thaw | spring | early spring | 1-14 | The ice goes off the rivers and the ploughs come out |
| 2 | Sowing | spring | mid spring | 15-28 | Seed goes into the ground |
| 3 | Blossom | spring | late spring | 29-42 | The orchards flower and the bees go out |
| 4 | Haying | summer | early summer | 43-56 | Grass is cut, dried and stacked |
| 5 | Highsun | summer | mid summer | 57-70 | The longest days, and the water runs low |
| 6 | Reaping | summer | late summer | 71-84 | The grain comes in. The stars fell in this month |
| 7 | Cider | autumn | early autumn | 85-98 | Apples are picked and pressed |
| 8 | Leaffall | autumn | mid autumn | 99-112 | The woods turn and the last crops come in |
| 9 | Salting | autumn | late autumn | 113-126 | Meat and fish are salted against the winter |
| 10 | Frost | winter | early winter | 127-140 | The ground hardens and the herds come in |
| 11 | Longnight | winter | mid winter | 141-154 | The longest nights of the year |
| 12 | Hunger | winter | late winter | 155-168 | The stores run thin before the thaw |

A date reads "the 9th of Haying, year 62 of the Fall". Chronicle lines open with it ("On the 9th of Haying, year 62
of the Fall, Mara of Saltmarsh fell to ..."). Lines from before the Fall give only the season ("In the spring, 212
years before the Fall, ...").

## The feasts

Each feast does one thing, through a system the pack already has.

| Feast | Date | Verb | What happens | Plugs into | Status |
| --- | --- | --- | --- | --- | --- |
| **Bellmorn** | 1st of Thaw | ring | The year turns. The Chronicle opens it with a line naming the towns whose bells rang it in | Legends' Chronicle and each town's hall (`calendar/CalendarHooks`) | **Built**: three peals at every town hall with a player in earshot, by day ([#1641](https://github.com/cybersicilian/exilecraft/issues/1641)) |
| **Starfall Night** | 7th of Reaping | watch | The night the stars came down, in year 1. From Act 1, shards streak over the sky and some come down | Starfall nights (story Act 1; the O19 track, [music.md](music.md)); `calendar/StarfallNight` | **Built** once the Tolling Ring has fallen: the Ring's star streaks over every overworld player under the sky, a few fallen stars come down near them, and O19 takes the ground layer till dawn ([#1641](https://github.com/cybersicilian/exilecraft/issues/1641)). About one other night a month is a random Starfall night, rolled from the world's seed and the day (`StarfallNights`, [#3276](https://github.com/cybersicilian/exilecraft/issues/3276); not compiled) |
| **Harvest Home** | 7th of Leaffall | feast | The autumn feast: folk gather in the town square, Community rises, a merchant detours there, gifts can be given | Every town that can hold one (fed, with a tavern or feast hall) gathers at its square from the market hour to nightfall; Community +10 once; a merchant on its roads detours there; any of its folk takes a present as a liked gift. A rung meeting bell calls the same festival by day, once a week (Legends `calendar/HarvestHome`, Commons `town/Festivals`, [#1181](https://github.com/cybersicilian/exilecraft/issues/1181)) | Built (not compiled, not booted) |
| **Hearthwatch** | 7th of Longnight | keep | The longest night. Hearths stay lit till dawn. The Hollowed keep it as **the Taking**, and a town at odds with them is heralded a muster | Legends' invasions (herald, waves); `calendar/Hearthwatch` | **Built**: at dusk on the 6th of Longnight a watched town hostile to the Hollowed is heralded the Hollowed Muster (no chance, pace or rest; unlock and one-at-a-time still hold), so it comes on Hearthwatch night ([#1641](https://github.com/cybersicilian/exilecraft/issues/1641)) |

The Starfall was in the spring in the Founding Record's first draft. It now falls on Starfall Night, late in the
summer, and the order's first survey posts go up in the autumn and winter after it.

## Where players see it

- **The Calendar** (Serene Seasons' paper calendar, Act 0: paper and ink at the workbench, Construction 1). Its twelve
  pictures already follow the sub-season, which is the month. Its tooltip reads the date, the year of the Fall, the
  month's work and the next feast ("Harvest Home in 12 days"; on the day, what the feast is). Hang it in a frame.
- **The Chronicle.** Every line is dated in the Reckoning. The players' years open with the Wake, and each year with
  Bellmorn's line. The Founding Record's sixty years read as years 1 to 60 of the Fall.
- **Storied items** date their deeds, and **the reeve's board** says which season an ask is due by, in the real
  42-day seasons.
- **"A Reckoning of the Year"**, a Starwatch keeper's lore book in observatory chests, tells the months and the
  feasts in the world's voice.

## How the clock keeps time

The calendar follows the **season clock**, not the day counter. Serene Seasons waits on an empty server
(`progress_season_while_offline = false`, [pacing.md](pacing.md)), but the overworld's day time runs on. On a
dedicated server left empty overnight, that is about 24 world days with no season change. So:

- `WorldCalendar` (Exile Core, saved with the overworld) counts Serene Seasons' days: its day of the year, plus a year
  each time it wraps. Without Serene Seasons it counts world days.
- **World days** (overworld day time / 24000) are still what the rules count with: Commons' daily step, Legends'
  rules, moon phases. **Calendar days** are what people read.
- Each Chronicle entry carries both (`day` and `dated`), so its date stays exact however far the two drift apart.
  Other world-day stamps (storied items, reeve asks) are dated from today's gap, which is off only across an
  empty-server stretch. Ian, 1 Dec 2026, settled it as it is ([#1642](https://github.com/cybersicilian/exilecraft/issues/1642)): on an
  empty server the seasons wait and the rest of the world keeps its days.

## For other systems

| Need | Use |
| --- | --- |
| Dates, seasons, feasts, as pure code (server, client, world-generation simulations) | `Reckonings.FALL` in `libs/exile-rules` `calendar/` (`date`, `day`, `season`, `seasonStart`, `feastOn`, `next`, `format`) |
| The season at a place (it differs by hemisphere) | `LocalSeasons.at(level, pos)` in Exile Core `sky/` ([sky.md](sky.md) § Seasons) |
| Today in a running world | `WorldCalendar.today(server)`, `date(server)`, `wakeDay(server)` |
| A world day as a calendar day | `WorldCalendar.dated(server, worldDay)`; on the client `CalendarSync.clientDated(worldDay)` |
| Something on a given day (a feast, a new year, a new season) | `CalendarEvents.register`: called once per calendar day crossed, in order, so sleeping never skips a feast |
| A Chronicle line on a given date | `ChronicleData.recordOn(server, dated, ...)` |
| The sun's place: solstices, equinoxes, day length where you stand | `sky/Sky` and `SkyCalibration.FALL` in `libs/exile-rules`; in game `LocalSky` ([sky.md](sky.md)) |

**The realms' world turn** runs once a season (docs/realms.md, R4): 42 days, three months. Its deep history (R7,
[#1421](https://github.com/cybersicilian/exilecraft/issues/1421)) runs four turns a year from 300 years before the
Wake: years 240 to 1 before the Fall. Date turn *t*'s Chronicle lines `Reckonings.FALL.seasonStart(year, season)` and
write them through `recordOn`, so they read "In the autumn, 212 years before the Fall".

**The sun keeps the calendar** ([sky.md](sky.md)): Hearthwatch is the longest night, the 7th of Highsun the longest
day, the 7th of Sowing and Harvest Home the equinoxes. New worlds wake on the **1st of Sowing**
(`starting_sub_season = 2`), so the Wake's year opens without its Bellmorn and the first Bellmorn rings a month
before the first anniversary.

**Changing the month length** means changing `sub_season_duration` in `pack/config/sereneseasons/seasons.toml` and
`Reckonings.FALL` together. `ReckoningTest` fails while they differ.

## Calls made by default

1. **Count from the Starfall**, not from the Wake (a count only the eleven would keep) or from the order's founding
   (nobody living uses it). The Hollowed count the same years but call the night the Taking.
2. **The townsfolk's month names**, for their work. The order's constellations, shaped like machine signs, are Act 4's
   reveal, so they are not on a calendar from day one.
3. **Four feasts**, one a season, each one verb on an existing system. No feast adds a mechanic of its own.
4. **The calendar follows the north's seasons**, so the calendar and the land agree there (the south is half a year on, #1786). The cost is the drift above.
   Ian kept it (1 Dec 2026, [#1642](https://github.com/cybersicilian/exilecraft/issues/1642)): the seasons wait on an
   empty server; towns, rules and day time do not.
5. **The Starfall moves to Starfall Night**, late summer of year 1 (it was a random spring day).
6. **No weekdays.** A week would be vocabulary with nothing to do.

## Where the code lives

- Rules: `libs/exile-rules/.../calendar/` (`Reckoning`, `Reckonings`, `Month`, `Feast`, `Season`, `CalendarDate`,
  `StarfallNights`); `ReckoningTest`, `StarfallNightsTest`.
- Exile Core: `calendar/WorldCalendar` (clock, saved data, sync), `CalendarEvents`, `CalendarSync`,
  `client/CalendarTooltip`; `compat/sereneseasons/Seasons.dayOfYear` feeds the clock.
- Exile Legends: `Chronicle.Entry.dated`, `ChronicleText` (dates in the Reckoning), `calendar/CalendarHooks`
  (Bellmorn's line and peals), `calendar/StarfallNight`, `calendar/Hearthwatch` (with
  `InvasionManager.heraldNow`), `record/FoundingRecord` (the sixty years on the calendar), `RecordJob` (the Wake's line);
  `legends/chronicle/calendar.json` and `record.json` (`record_ring_fell`).
- The lore book: `exile_core/exile/books/reckoning_of_the_year.json`, in `exile_wilderness` observatory chests.

## Checks

```bash
cd libs/exile-rules && ../../gradlew test --tests '*ReckoningTest'
```

```bash
./gradlew :exile-legends:test
```

Not yet seen in game: the Calendar's tooltip in a client, a Bellmorn line after a year turns (`/time add` across the
1st of Thaw), the Wake line in a fresh world's Chronicle, and the three feast verbs (#1641): Bellmorn's peals, Starfall
Night's streaks, stars and O19, and Hearthwatch's muster heralded at dusk on the 6th of Longnight.
