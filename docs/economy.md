# The economy: needs, prices and trade

Ian, 2026-12-03: work on the NPC trade systems: a simulated economy with supply and demand, trading (player and NPC,
NPC and NPC, town and town), and NPC needs and wants that drive what they buy, make and pay. Then: "I would also like a
web UI so I can see this info even if I'm NOT in game."

Status (2026-12-03): **the first loop is built and unit-tested, not yet seen in a world.** Who lives in a town now sets
what it wants, that sets its prices, and every shop, link, merchant and wage reads those prices. The economy's web page
reads a snapshot the game writes each day. Off-screen trade between towns nobody visits has its rules in Rust, not yet
called by the module. Open work is under § Open work.

## What was already there

Most of the market was built before this pass; this doc ties it together and fills the gap in the middle.

| Piece | What it does | Code (Exile Commons unless said) |
| --- | --- | --- |
| Market | A town's stock of each good and its purse (treasury) | `economy/Market` |
| Price | Price follows stock against target: `base × clamp((target / stock)^0.6, ¼, 4)` | `economy/PriceRule`, now over `libs/exile-rules` `economy/PriceCurve` |
| Price level | One server-wide multiplier from the money in circulation (inflation) | `economy/PriceLevel`, `WorldEconomy` |
| Production | Each worker makes their trade's product from its inputs, by skill and mood | `town/Settlement.produce`, `exile/economy/defaults.json` professions |
| Jobs by pay | A newcomer takes the trade that pays best at today's prices | `Settlement.pay`, `work/Wages` |
| Shops | A working townsperson sells their product and buys their inputs, in lots, at the town's prices × mood × goodwill × hygiene | `world/TownShop`, `economy/ShopLots` |
| Market counter | Point at a tray to hear its price; beads on the counter buy it; hold a good to it to sell | `world/MarketStallBlock` (#1838) |
| Export Post | Sells piped-in goods to the town | `world/TradePostBlockEntity` |
| Town to town | Each day surplus goes down each link to a town short of it, at the midpoint price, under the realm's tolls, food and staples on the tab | `economy/trade/TownTrade`, `world/TownLinks` |
| Regional staples | Each town's two or three cheap staples from its land, and what it can't make | `economy/trade/RegionalStaples` (not yet called, #1459) |
| Merchants | Lasting travellers who buy where cheap and sell where dear along the roads | Exile Legends `roads/Merchant`, `MerchantRules` |
| Law on the roads | Tolls, embargoes, toll posts | `libs/exile-rules` `realm/trade/TradeLaw`, `TollPost` |

## The gap this pass fills

Demand was one number a head. A town's target stock of a good was `daily_use × population × 4`: every person wanted the
same things, nobody wanted anything because of who they were, a dear good was used up as fast as a cheap one, and
going without non-food goods cost nobody anything.

## The loop

```
who lives here ──► each person's appetite ──► the town's demand ──► target stock ──► price
   (trade, species,        (needs and wants)          (sum)            (4 days)      (stock vs target)
    tier, climate)                                                                      │
        ▲                                                                               ▼
   mood, migration ◄── what each got of what they wanted ◄── the day's use ◄── shops, links, merchants,
   (MoodModifiers)          (Provisioning.content)          (demand curve)      wages, job choice
```

A newcomer who wants a good raises its target at the same stock, so its price rises. The shop counter quotes the higher
price, players and merchants bring it in, linked towns send their surplus, and the trade that makes it pays more, so
the next newcomer may take it up. Each day the town uses what it can afford along the demand curve, and what each
person got moves their mood, which moves their prices, their output and whether they stay.

## Appetites: needs and wants

Every person goes through each good's `daily_use` a day, as before. On top of that, each **trait** a person carries
adds a **basket** of goods, and may scale their whole day.

| Trait | Who carries it | Example basket (default data) |
| --- | --- | --- |
| `trade:<id>` | their trade | a miner wants drink and needs meat; a cook needs salt; a tailor wants dyes |
| `specialist:<id>` | a Frontier specialist | none yet |
| `species:<id>` | their species (docs/characters.md) | a Deep One needs fish and wants abyssal goods; a Kobold wants gems; the Wrought need fuel and ingots |
| `tier:<tier>` | everyone in a town that size | a town wants glass, furniture and books; a city gems and flasks |
| `climate:cold`, `climate:hot` | everyone in a town whose centre is in such a biome | the cold need fuel, hides and cloth; the heat wants drink and needs salt |
| `child` | children | everything × ½ |

Each portion is a **need** or a **want**. Food, staples and tools are needs for everyone; anything a basket marks as a
need is one for that person. A need is bought at nearly any price and costs mood when short; a want is cut back when
dear and gives mood when met.

Data: `data/<ns>/exile/economy/*.json`, an `appetites` block (`needs`, and `baskets` of trait to `{"good": {"need": n}}`
or `{"want": n}`, with an optional `scale`). Later files add to a trait's basket, so any mod can give its species or
specialist a taste. Default table: `exile_commons/exile/economy/appetites.json`. A trait nobody has a basket for costs
nothing, so glue passes every trait it knows; another mod adds traits with `TownWants.addTraits`.

## The demand curve

How much of a portion people take at today's price, as a ratio to base (the stock multiplier above, so the server's
price level moves nothing here): `taken = portion × min(cap, ratio^-e)`.

| | Elasticity e | Cap | At double the price | When cheap |
| --- | --- | --- | --- | --- |
| Need | 0.15 | 1 | 90% | the whole portion, no more |
| Want | 1.0 | 1.5 | 50% | up to half again |

Food still goes by the town's meals (`Settlement.eat`, which counts variety and cooking); the curve governs every
other good. Target stock is four days of the town's portions at base price, so the curve changes how fast stores run
down, not what the town aims to hold.

## A day's use and mood

Each day the town takes each non-food good along its curve, as far as its stores reach. For each person, the mean
share met of the goods they need and of the goods they want makes their content, worth `-12 × (1 - needs met) + 6 ×
wants met` in mood, through `MoodModifiers` (which caps every outside offset at ±25 together). A cold town with no fuel
is unhappy; a town that drinks well is a little cheerier, so its prices are a little kinder (`Mood.priceFactor`).

## Prices, and the shopkeeper's reserve

Prices are as built: the stock curve, the price level, then the seller's mood, the buyer's goodwill and hygiene. One
addition: **a shopkeeper keeps a day of the town's need back** (`TownWants.reserve`). The last of the fuel in a cold town
is not for sale at any price; the tray for it shows sold out. Wants have no reserve.

## Who trades with whom

| Who | Where | Price |
| --- | --- | --- |
| Player and townsperson | The shop window, the market counter, the Export Post | The town's price × mood × goodwill × hygiene |
| Townsperson and town | The town's stores: a trade's product goes in, its inputs come out; each buys the day's use from them with their own purse | The town's price; wages come from the treasury |
| Town and town (near players or not) | Commons' daily step along each link | Midpoint of the two prices, less loss and toll; food and staples on the tab |
| Merchant and town | At the square | Buys at the town's price, sells where it fetches most per day walked |
| Realm towns nobody visits | The off-screen simulation, each season | The same curves, as rows (below) |

### Purses

Each townsperson has their own purse (Ian, 2026-12-03: "each their own"; `Townsperson.purse`, saved, and counted in the
money census). Each day, in `Households` (libs/exile-rules) through `TownWants.payWages` and `TownWants.use`:

1. **Wages.** Every adult with a trade who is at work (not employed by a player, not away) is owed half the town's pay
   (`Settlement.pay`) from the treasury. A short treasury pays everyone the same share of what they are owed.
2. **Needs first.** Each good's needed portions are taken along the demand curve and shared out when stores run short.
   Each pays what they can at today's price; the town covers the rest as alms, so nobody freezes for want of a coin, but
   it costs the treasury.
3. **Wants after,** from what is left, each only as far as their purse reaches: a good wage buys a drink, an empty purse
   does not. A dear want is bought less, and bought less still by the poor.
4. A day's buy of a good is paid rounded up to the whole copper (garnet bead), so small daily portions are never free.

Coin only moves between purses and the treasury, so the census still balances. A town's wages flow back through its
stores, and a rich trade's folk drink better than a poor one's.

## What the player sees

No chat or actionbar text, and no flat menus (docs/feedback.md, the diegetic-menu rule).

- **Built:** the market counter's trays and the shop window show today's price. A need held in reserve shows as sold out.
- **The market board** (#2123): a board at the market square, a `WorldBoard` (as the stockpile's tally board, #1737)
  that everyone near sees: each good the town
  deals in, as icon, price and an arrow against yesterday, with a mark where the town is short (it buys) or glutted (it
  sells). Icons before words.
- **Wants in talk** (#2124): a townsperson whose need went short says so once in plain words ("No fuel in town for two
  days."), from `TownWants.lastDay`.
- **Price slips** (#2125): copy the market board onto paper with a quill; the slip keeps that town's prices and day, and
  the Ledger's Plan page reads the slips you carry to show where a good sells best. Prices travel by players, as they
  would.
- **Haggling** (#2126): a short haggle at the counter (Ian's call). Offer under the asking price; the keeper meets you
  within a band that Bartering widens and goodwill shifts. A bad offer sours them for the day; a blind offer is
  never worse than the asking price.

## Seeing it outside the game

Each in-game day the server writes `<world>/exile/economy.json` (every town's market: stock, target, use a day, need or
want, price, the share of yesterday's use met, the reserve; who drives its demand; the roads and what went along them)
and adds a line of each town's prices to `economy-history.jsonl` (`world/EconomyExport`, shape in `economy/EconomyView`).

The page is `libs/exile-sim/view/economy.html`, beside the simulation's web view, with no build:

    EXILE_WORLD=<path to the world's save folder> libs/exile-sim/view/preview.sh
    # then open http://localhost:8774/view/economy.html

It reloads each minute. Without a world it shows `economy-sample.json`, three made-up towns; "Open" takes any
`economy.json` or history file. Tabs: the chosen town's **Market** (with each good's price over time once a history is
there), **People** (each person's trade, purse, yesterday's wage, needs and wants met, mood), **Who wants what** (the traits behind its demand) and **Prices across towns** (each good's price in every town,
with where to buy and where to sell). Towns and roads are tables; a row picks a town.

The same rows are what a town sends up as its aggregate to the off-screen simulation (#1920), so the page will read a
live world from Maincloud through the same shape (#2127; Ian chose "live from Maincloud", so this comes first among
the web page's work, and the save file stays the fallback).

## What runs where

The one test from docs/spacetime.md: a loaded chunk or an answer this tick is the sandbox's; anything else is the
simulation's.

| | Minecraft (Java, Commons) | SpacetimeDB (Rust, `libs/exile-sim`) |
| --- | --- | --- |
| The player's towns | Every Commons town, loaded or not: the daily step runs from ledgers, so it needs no chunks | Each town's aggregate row once a season, for the realm turn and far towns to read (#1920) |
| Far realm towns | Nothing | Population, purse, stores and what each makes, as rows; a season of making, using and trade along realm roads under the law (`econ::trade::season`) |
| Prices | `PriceCurve`, `DemandCurve` in `libs/exile-rules` | `econ::price_multiplier`, `econ::demand_share`: the same curves, one shared fixture (`libs/exile-rules/src/test/resources/economy/curves.txt`) |
| Players see | Counters, boards, talk, slips | The web page; far famines reach the game as rumours and prices on the roads |

## Ian's calls

Asked as question cards on 2026-12-03 and answered the same day:

1. **Purses: each their own.** Every townsperson has a purse, is paid a wage and buys for themself (§ Purses).
2. **Haggling: a short haggle** at the counter that Bartering widens (#2126).
3. **The web page: live from Maincloud** (#2127), with the save file as the fallback.

## Decisions taken by default

Recorded in `docs/progression/DESIGN-CALLS.md` § The economy's needs and wants.

1. Everyday use stays each good's `daily_use`; baskets add to it. One source for each number, and every existing town
   prices as before until a trait with a basket arrives.
2. Food keeps its meal rules; the demand curve governs other goods.
3. Target stock is four days at base price, unchanged by the curve.
4. A shop holds back a day of the town's need, none of a want.
5. Species baskets wait on townsfolk carrying a species (the species lane's `Townsperson.species`); the trait hook is in
   place.
6. The off-screen trade is written in Rust first, since the module is where it runs; the curves are shared with the Java
   by a fixture, not by a port.

## Code

- `libs/exile-rules` `economy/`: `Appetite`, `Appetites`, `DemandCurve`, `Provisioning`, `PriceCurve`, `Households`
  (`EconomyCurvesTest` with the shared fixture, `HouseholdsTest`).
- Exile Commons `economy/TownWants` (appetites into targets, wages, the day's buying, mood, reserve; `TownWantsTest`),
  `economy/EconomyView` (the snapshot), `world/EconomyExport` (writes it), `EconomyData` (`appetites` block),
  `ShopLots.sells` with a reserve, `TownShop`, `Settlement.target` and `useGoods`.
- `libs/exile-sim/rules/src/econ/` (curves, `trade::season`; `cargo test econ`).
- `libs/exile-sim/view/economy.html`, `js/economy.js`, `economy.css`, `economy-sample.json`.

## Open work

- #1459: call `RegionalStaples` so towns' land gives them cheap staples and price gaps.
- #1920: the module's town rows and a seasonal reducer calling `econ::trade::season`; far famines as rumours.
- #2123: the market board. #2124: wants in talk. #2125: price slips. #2126: the short haggle.
- #2127: the web page reads a live world from SpacetimeDB.
- #2131: see the loop in the world (a boot with townsfolk arriving, the price moving on the counter).
- #2128: species baskets for townsfolk, once `Townsperson.species` is on `main`.
- #26, #619, #1525, #1526, #1915, #1916, #1918, #1919, #1926 stay as filed; each now prices from this demand.
