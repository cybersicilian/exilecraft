# Seasons: weathering them and using them

Ian, 2026-12-04: "If seasonal gameplay is going to be part of the game, then we need ways to mitigate and support it
both from the player but from the simulative NPC layer too."

Status: **N1 and N2 built** (2026-12-04, compiled and unit-tested on both sides, not yet seen in a running world);
the rest is design. Ian answered three cards the same day (§ Ian's calls). The other calls were made by default
(README rule 10). Each piece has an issue (§ Issues).

## In short

- **The seasons are already real for the land.** Crops grow only in their season, the south is half a year on, the
  tropics barely turn ([sky.md](sky.md) § Seasons), migrants come and go ([migrants.md](migrants.md)), winter brings
  blizzards ([weather.md](weather.md)) and summer dries the land for wildfire.
- **Players already have most of the answers** (§ What players have). This design adds one missing piece, storage that
  follows the season, and one small readout.
- **The NPC layer feels none of it today.** Commons' trades and the economy's land staples (`econ::life` dawn,
  `econ::trade::season`) make the same amount every day of the year, nothing spoils (#2207), and the realms' `Famine`
  shock exists but nothing raises it. Most of this design is here.
- **One rule joins the two layers: the land yields by the month, and stores carry the year.** Towns harvest in their
  months, preserve the surplus, eat it down through winter, and go hungry when it runs out. Prices follow by
  themselves through the curves both layers already share. The player's seasonal play is the gap between the two:
  carry grain from Reaping to Hunger, fill a famine, keep a winter caravan going.

## What a season presses on

| Season | The land | A player feels | A town feels (after this design) |
| --- | --- | --- | --- |
| Spring (Thaw, Sowing, Blossom) | Ice off the rivers, sowing, orchards flower, shearing | Fields go in; migrants return; stores are at their lowest | Stores at their lowest; prices at their highest; armies muster |
| Summer (Haying, Highsun, Reaping) | Hay, the longest days, low water, the grain harvest | Wildfire weather; the first big harvest | Grain comes in at Reaping; prices fall; the campaign season |
| Autumn (Cider, Leaffall, Salting) | Fruit, the last crops, slaughter and salting | Preserve the harvest; Harvest Home | Salting month: surplus becomes stores; armies go home |
| Winter (Frost, Longnight, Hunger) | Hard ground, short days, blizzards | Crops stop (bar frost-hardy ones); blizzards; food lasts longer | The land yields little; towns eat their stores; famine if they run out; roads slow |

South of the equator each row is half a year on, and toward the equator the swing fades (`LocalSeason.swing`). Every
rule below reads the season **where the town or player stands**, never the calendar's month alone.

## What players have

The answers already in the pack. Nothing here is new; the table is the check that each pressure has an answer.

| Pressure | Answer | Status |
| --- | --- | --- |
| Crops stop out of season | Frost-hardy winter crops (`#exile_core:crops/frost_hardy`); Serene Seasons' greenhouse glass; greenhouses through the room scanner (#872, #21); warm springs in cold biomes (biomes.md) | Built, bar #872 |
| Food runs short before spring | Shelf life ×3 at the world's pace; salting ×3 on top; smoking (Smoker), drying rack, crocks and storage jars (`Spoilage.Container`) | Built |
| Storage | Cellar, icebox, cold room and hot room rates in `Spoilage.Storage`, read from `RoomClimate` | Rule built; containers don't apply it yet (#84 item 2) |
| Blizzards | Leather, a Warm Belly dish, a fire within 3 blocks, a roof | Built |
| Hunting has seasons | Migrants arrive and leave by latitude and season | Built (#1780) |
| Knowing the season | The Calendar (date, month's work, next feast, next season where you stand, #2236); grass and leaf colour; the season sensor | Built |
| Fishing | Tide's fish read the local season | Built |

## New for players

### P1. Storage follows the season ([#84](https://github.com/cybersicilian/exilecraft/issues/84) item 2)

#84 already has the rates; this adds where they come from. A container ages food at its **room's** storage rate
(`RoomClimate.Reading.storage()`), and the room's outdoor climate already reads the local season
(`RoomClimates.outdoor`). So with no new block:

- **In winter every unheated shed is a cellar**, and an outdoor chest in a cold place an icebox. Winter itself is the
  mitigation for winter's food: what you harvest late keeps.
- **In summer the same shed is a warm room**, and a room by the furnace a hot one. A cellar dug under earth
  (`INSULATING`, cover above) stays cool all year.
- **Ice cut in winter keeps an icehouse into summer.** Ice and snow are already `room_cold`. Ice melts only by bright block light, so
  the winter's ice carried into a dark, insulated room is the summer's cold store (packed ice never melts). That is the verb:
  **keep cool**.
- The food tooltip shows the stack's storage as an icon (snowflake, cellar, sun) with the rate on hover (icons before
  words).

Rule: the age a stack gains in a container is its days there × the room's rate (× the container's), applied when the
stack leaves or the container is opened, as `Spoilage` already re-stamps whole days. The room is read once per open
from `RoomClimates.nearby`'s cache.

### P2. The year ahead, where you stand ([#2236](https://github.com/cybersicilian/exilecraft/issues/2236))

One line on the Calendar's tooltip: the next change of season **here** ("Frost in 9 days" with the season's icon), from
`LocalSeasons.at(level, pos)`. In the south it names the south's next season. A seed's tooltip already lists its
seasons (Serene Seasons). No new item and no screen.

### P3. Towns are your larder in lean months (from N1-N3)

Not a player feature of its own: once towns keep stores, a tavern serves meals and the market sells grain and stores
all winter, at the season's price. A player whose own harvest failed buys at Hunger's price. A player with a full
granary sells at it.

### P4. Every season leaves the player work (a check, no issue)

A season with nothing to do is a hole (README rule "never leave a hole"). Winter's work already in the pack: hunting the
winter migrants, frost-hardy crops and greenhouses, cutting ice for P1, felling (Dynamic Trees), mining, every station
craft, the Hearthwatch muster. Summer's: the harvest, fishing, wildfire watch. Recheck this table when a seasonal
system lands.

## New for the NPC layer

The rules live once, in Rust (`libs/exile-sim/rules/src/econ/`) for the live economy and in Java (`libs/exile-rules`)
for Commons' fallback, sharing one fixture as the price curves do (`economy/curves.txt`). A town's month comes from
`LocalSeason` at its centre. The game sends it with the town in `econ_push`, so the database never needs the globe.

### N1. The harvest calendar ([#2237](https://github.com/cybersicilian/exilecraft/issues/2237))

Each land-grown commodity gets **twelve monthly yields** in `economy/defaults.json` (`season_yield`), averaging 1, so a
year's total is what it is today. They apply to anything made **from the land**: the town's staples (`makes`) and the
trades with no inputs (farmer, fisher). Crafts follow their inputs. In the tropics the curve flattens toward 1 by
`swing`.

Draft curves (Thaw to Hunger; balance waits, README rule "don't block on balance"):

| Good | Thaw | Sow | Blos | Hay | High | Reap | Cider | Leaf | Salt | Frost | Long | Hung |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| grain | 0 | 0 | 0 | 0.5 | 0.5 | 6 | 3 | 1 | 1 | 0 | 0 | 0 |
| produce | 0.3 | 0.6 | 1 | 1.5 | 2 | 2 | 1.8 | 1.2 | 0.8 | 0.4 | 0.2 | 0.2 |
| meat | 0.8 | 0.8 | 0.8 | 0.8 | 0.8 | 0.8 | 1 | 1.2 | 2.4 | 1.2 | 0.8 | 0.6 |
| fish | 1.2 | 1.4 | 1.4 | 1.2 | 1 | 1 | 1.2 | 1.2 | 1 | 0.6 | 0.4 | 0.4 |
| wool | 0.5 | 1 | 3 | 3 | 1 | 0.5 | 0.5 | 0.5 | 0.5 | 0.5 | 0.5 | 0.5 |
| timber | 1 | 1 | 1 | 0.8 | 0.8 | 0.8 | 0.8 | 1 | 1 | 1.3 | 1.3 | 1.2 |

**Off-season work.** A land trade whose product yields under 0.5 this month works its `off_season` product instead
(farmer: timber; gardener: fuel, the winter's firewood; fisher keeps fishing). Field hands fell and haul in winter,
as they did. No one stands idle, and winter timber is part of why timber peaks then. A trade's pay follows the
month's work too, so in Reaping the farmhouse pays best and spare hands go to the harvest (seats allowing).

### N2. Stores: spoilage and the preserver ([#2207](https://github.com/cybersicilian/exilecraft/issues/2207), [#2238](https://github.com/cybersicilian/exilecraft/issues/2238))

- **Spoil rates** (#2207): each food good gets a daily spoil share at the world's pace, scaled by the town's season as
  P1 scales a player's shed (summer ×1, spring and autumn ×0.75, winter ×0.5). Draft: fish 0.08, meals 0.10, meat 0.05,
  produce 0.04, grain 0.003.
- **One new good, `stores`**: salted, smoked and dried food, cheese and flour sacks counted as one (spoil 0.005).
  Townsfolk eat fresh food first and stores when it runs out, as the market hour already orders meals first.
- **One new trade, the preserver** (work room: kitchen; skill: cooking): salts meat into stores (half a unit of meat
  and a tenth of salt a unit, two units a day). It takes only the town's **surplus** (`"surplus": true`): an input
  above the town's target stock of it. It needs no season of its own, so it is busiest in Salting, when the
  slaughter comes in. Still to come: the preserver standing at the Smoker's station in the world, so watching them
  pays as other observed artisans do (#2238, with #2211).
- **No granary cap** in the first pass: spoilage bounds the stores. A cap by storage rooms is a later lever if stores
  pile up.

### N3. Lean months and famine ([#2239](https://github.com/cybersicilian/exilecraft/issues/2239))

The economy already works out how fed each person is. This turns hunger into consequences, in order:

1. **Hungry**: a person fed under 75% of their needs loses mood (with #2208, which feeds needs-met into mood).
2. **Leaving**: after 14 days under 50%, the unfed with somewhere to go move to the nearest fed town on an open road.
3. **Famine**: a town where a quarter of its people are under 50% for 14 days reports a `Famine` shock to its realm's
   turn (Commons' report to the world turn, #1845). The realm's existing answers follow: opinion falls unless the
   liege helps, a mandate for grain goes on the reeve boards, and a player can fill it.
4. **Deaths** (Ian's card: "Famine can kill"): after 28 days under 25%, one of the starving dies every 7 days, elders
   and the sick first, with a Chronicle line ("In Hunger, year 63 of the Fall, the old miller of Saltmarsh starved").
   Specialists eat first, so a town keeps its shops (the same people the ageing rules spare, npc-deepening.md). A
   player's spouse eats from the player's house first. Townsfolk are not essential.

Famine ends when a quarter of the town is back over 50% for 7 days. Food brought by a player during a famine raises
their standing in the town and with its liege.

### N4. Winter roads ([#2206](https://github.com/cybersicilian/exilecraft/issues/2206))

Folded into terrain travel time: in a town's winter a trail runs at half its pace and a road at three-quarters;
a river route stops while its river is frozen (cold winter, `swing` over 0.5); a pass above the snow line closes
from Frost to Thaw. Cut-off towns then live on their stores, and their prices show it. A player's caravan or escort
that gets through in winter is worth more.

### N5. Campaign season ([#2240](https://github.com/cybersicilian/exilecraft/issues/2240))

Ian's card: a soft season. In the realms' `Wars` and `Siege` steps:

- **Musters in spring.** A realm that means war declares it at the spring turn by preference.
- **Harvest home.** An army in the field at the autumn turn loses levies to the harvest (a share go home).
- **Winter campaigns are allowed and cost.** A siege or march through a winter turn loses men to the cold and draws on
  the realm's stores (N2's stores in the towns it holds). A starving realm cannot keep an army in the field.
- The deep history runs the same rules, so its wars cluster in summer, as real annals do.

### N6. Seasonal asks and talk ([#2241](https://github.com/cybersicilian/exilecraft/issues/2241))

No new system. The reeve board's asks carry a "due by" season already; a town now asks for what its season needs:
seed before Sowing, salt and barrels before Salting, firewood before Frost, grain in Hunger. Rumours carry far
famines ("grain is dear in Saltmarsh"). Townsfolk talk names the season's work and their stores ("we'll eat well till
Longnight"). Exile AI's seasonal narrative events (#1662) read the same stores and famines.

Built (#2241): `reeve/ReeveRules.SEASON_ASKS` posts the season's good first (grain in Thaw, salt in Leaffall, fuel in
Salting, grain in Hunger, by the month where the town stands), laid in up to twice its target; barrels have no
commodity, so Salting asks for salt alone. `talk/SeasonTalk` adds the month's work and how far the stores carry
("we'd eat till Longnight") to the town topic, and "grain is dear in X" (a town within 3,000 blocks under half its
grain target) to the news after the world turn's own rumours. Still to come: the famine mandate and famine rumours
(with #2239's famine), and Exile AI reading the stores.

### N7. The history keeps the same year ([#2242](https://github.com/cybersicilian/exilecraft/issues/2242))

The deep history (#1421) runs four turns a year. Its towns (`history/towns.rs`) get a harvest each autumn turn, rolled
from the land's yield and that year's weather (a drought or a flood shock spoils it), stores carried through winter,
and the same famine rule. So a famine in the Chronicle has a cause: a bad harvest, a siege through winter, a cut road.

## Where the two layers meet

| A player does | The NPC side it touches |
| --- | --- |
| Carries grain from Reaping to Hunger | N1's prices across the year (both curves already shared) |
| Fills a famine | N3's famine; opinion and the liege's mandate (realms.md); the town's standing |
| Sells a harvest to a town in autumn | The town's stores (N2), which then last longer |
| Gets a caravan through in winter | N4's slowed roads; a cut-off town's price |
| Breaks a siege before winter, or holds one through it | N5's winter cost |
| Hires on or trades with the preserver | N2's trade, observed at the Smoker |

## Calls made by default

1. **The yields average 1.** A year's output stays what it is today; only its timing changes. Balance is then a
   matter of the curve's shape, not of the economy's totals.
2. **Yield is on the commodity, applied to production from the land.** Crafts follow their inputs, so no trade needs
   its own season.
3. **One preserved good, `stores`,** not a good per method. Methods are the player's verbs; the town needs only to know
   that food keeps.
4. **Season-scaled spoilage, the same rule for players and towns.** Winter keeps food for both.
5. **No granary cap** at first; spoilage bounds stores.
6. **No new player block.** Storage, ice and the Calendar already exist; P1 and P2 only wire them to the season.

## Ian's calls

Asked as question cards on 2026-12-04 and answered the same day:

1. **Lean months: famine can kill.** Hunger, leaving and the famine report as recommended, and a long famine kills the
   starving, elders first (N3 step 4).
2. **War season: soft.** Spring musters, home for the harvest, winter campaigns allowed at a cost (N5).
3. **Winter cold for players: keep it to storms.** No body-temperature system; winter presses through food, migrants
   and blizzards. (2026-12-11: body temperature, docs/body-temperature.md, keeps this by biting only at extremes:
   a temperate winter never chills; snowy winters, peaks and the Nether do, #3304.)

## Issues

| Piece | Issue |
| --- | --- |
| P1 storage follows the season | [#84](https://github.com/cybersicilian/exilecraft/issues/84) item 2 (comment) |
| P2 the next season on the Calendar | [#2236](https://github.com/cybersicilian/exilecraft/issues/2236) |
| N1 harvest calendar and off-season work | [#2237](https://github.com/cybersicilian/exilecraft/issues/2237) |
| N2 spoil rates | [#2207](https://github.com/cybersicilian/exilecraft/issues/2207) (comment) |
| N2 stores and the preserver | [#2238](https://github.com/cybersicilian/exilecraft/issues/2238) |
| N3 lean months and famine | [#2239](https://github.com/cybersicilian/exilecraft/issues/2239) |
| N4 winter roads | [#2206](https://github.com/cybersicilian/exilecraft/issues/2206) (comment) |
| N5 campaign season | [#2240](https://github.com/cybersicilian/exilecraft/issues/2240) |
| N6 seasonal asks and talk | [#2241](https://github.com/cybersicilian/exilecraft/issues/2241) |
| N7 the history's harvests | [#2242](https://github.com/cybersicilian/exilecraft/issues/2242) |

Order: N1 and N2 first (everything else reads stores), then N3, then N4-N7 in any order. P1 rides with #84.

## How N1 and N2 are built

| Part | Where |
| --- | --- |
| The rule (yield by month and swing, spoil by season, the off-season line) | `libs/exile-rules` `economy/SeasonYield`; Rust twin `libs/exile-sim/rules/src/econ/season.rs`; shared cases `libs/exile-rules/src/test/resources/economy/seasons.txt` |
| The data | `mods/exile-commons/.../exile/economy/defaults.json`: `season_yield` and `spoil` on goods, the `stores` good, `off_season` and `surplus` on trades; the `exile_commons:commodities/stores` item tag |
| Commons' own day (towns the database doesn't run) | `town/Settlement`: `spoil`, `today` (the month's work and yield), surplus inputs, stores eaten last; `world/DailyTick` sets each town's `LocalSeason` before its day |
| The database's clock | `econ::trade::Town::harvest` (dawn), `econ::life::World::today`, `begin`'s kept stock, `eat`'s order; the module carries `season_yield`, `off_season`, `surplus` and each town's `month` and `swing` (new columns with defaults, so a live database updates in place) |
| What the game sends | `economy/EconomyView`: goods' `spoil` and `seasonYield`, recipes' `offSeason` and `surplus`, towns' `month` and `swing` |

Checks: `cd libs/exile-sim/rules && cargo test econ`; `tools/game-slot/build.py :exile-rules:test :exile-commons:test`
(`SeasonYieldTest`, `SeasonsTest`).
