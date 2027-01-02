# The economy: needs, prices and trade

Ian, 2026-12-03: work on the NPC trade systems: a simulated economy with supply and demand, trading (player and NPC,
NPC and NPC, town and town), and NPC needs and wants that drive what they buy, make and pay. Then: "I would also like a
web UI so I can see this info even if I'm NOT in game."

Status (2026-12-03): **the first loop is built and unit-tested, not yet seen in a world.** Who lives in a town now sets
what it wants, that sets its prices, and every shop, link, merchant and wage reads those prices. The economy's web page
reads a snapshot the game writes each day. Off-screen trade between the realm's far towns runs in the module after
every season (#1920, § Realm towns nobody visits). Open work is under § Open work.

## What was already there

Most of the market was built before this pass; this doc ties it together and fills the gap in the middle.

| Piece | What it does | Code (Exile Commons unless said) |
| --- | --- | --- |
| Market | A town's stock of each good and its purse (treasury) | `economy/Market` |
| Price | Price follows stock against target: `base × clamp((target / stock)^0.6, ¼, 4)` | `economy/PriceRule`, now over `libs/exile-rules` `economy/PriceCurve` |
| Price level | One server-wide multiplier from the money in circulation (inflation); stepped at the economy database's dawn while linked (#2323: the game sends the census its rows lack, `EconomyExport.inflation`, and reads the level back) | `economy/PriceLevel`, `WorldEconomy`; rules crate `econ::price_level` |
| Ring factor | Each town's prices times its globe ring's factor (Ian's Q6, 2026-12-16): Wake 1, Settling 1.5, Frontier 3, Hardlands 8, Outlands 20, as money found grows ring on ring. Buying and selling alike, with the server's level on top; a travelling merchant and a room's rent go by the ring the player stands in. Not saved: the daily tick sets it from the town's centre each second | `economy/RingPrices`, `Market.level()` |
| Price level's 4x cap | Checked 2026-12-16 against `money.json` and the goods' daily spend: the level reaches 4 only when the value of beads in circulation reaches 16 times demand. A world of twelve towns holds about 236,000 garnets of demand; a player's reserve is 500 x step^2 (5 million at level 999). Four level-600 players holding 2 million each set the target at 1.05; one level-999 player holding 50 million at 3.1; eight holding 100 million each reach 4. So the cap binds only for very rich late-game hoards, never in Acts 0-7; the ring factor multiplies on top of it | `PriceLevel`, `econ::price_level` |
| Production | Each worker makes their trade's product from its inputs, by skill and mood | `town/Settlement.produce`, `exile/economy/defaults.json` professions |
| Jobs by pay | A newcomer takes the trade that pays best at today's prices | `Settlement.pay`, `work/Wages` |
| Shops | Workers sell their product, selected supplies and spare workshop batches. Funded bids take their inputs. Keep a day of needs on hand. | `world/TownShop`, `economy/ShopLots`, `economy/WorkshopCatalog` |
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

## Shop stock

Ian, 2026-12-11: "NPCs never have shops with stock." They didn't, because pricing a shop (and the market counter and the
Export Post) first set every good of the town to what its stockpiles held, starting from nought. Generated towns keep
their goods on the books (the daily step, or the database, makes them), so every shop was empty, and a linked town sent
the loss up as players' trades. Now:

- **The books are the stock.** `TownStock.refresh` only raises a good to what the town's stores hold, never lowers it: the
  stores are the part of the stock a player can see, the rest sits in workshops and back rooms.
- **A sale comes off the keeper's shelves first.** A worker's own workroom (`TownRooms.ownWorkrooms`, docs/houses.md §
  Whose room) is their shop: sold goods leave its containers first, then the town's stores, and the rest are handed
  over new from the workshop. Bought goods go onto those shelves, then into the stores, then into the workshop.
  A town with only workshop goods still trades. When a lot needs goods from a known shelf,
  the shop must simulate that withdrawal before the player takes the result.
- **What the stores can prove (#3091).** Settlement trade and counts use fixed public storage across
  the town's full height. A mount, a personal yard, a remote store or the contents of a pouch
  cannot swell the town's balance. Ordinary crafting keeps its own access to nearby storage.
  A fresh delivery counts immediately, even if the good was absent from the last survey. Each
  sale reduces that expectation by what physically left. The minimum survives a restart.
  A partial survey can establish a higher minimum. Automatic write-offs and shelf refills
  wait for the complete 96-block radius to be available. Servers with a short view distance
  may defer this indefinitely. Active trades and the daily production cycle still operate.
  With five newly delivered sacks and two left after a theft, a complete count deducts three
  once. No credit is awarded for a missing shelf or a replayed receipt.
  On older saves the first real transfer counts existing public goods before moving the load.
  The town remembers which chunks it has counted until the first full survey. Ten stored sacks
  plus a delivery of five, followed by a theft of three, leaves twelve after a restart and two
  counts. Workshop stock is never treated as proof of a delivery. A person moving stock between
  already seen and previously unseen areas before that first full survey can obscure its origin.
  Two sightings of the same five sacks cannot create a loss from workshop credit alone.
  The first partial count freezes how much of the opening balance might still be unseen.
  A simultaneous count proves distinct goods. While the rooms overlap, any additional inferred
  shortage is bounded by actual receipts. A transfer and an unobserved move can still look
  alike. The count resolves quantities and cannot identify individual sacks.
- **Sell what fits.** Inspect a construction notice by crouching. With two or more items
  available to hand in, a second price offers half the lot. The seller keeps any odd item.
  The price and available space are checked again at sale. If a store can take fewer than
  quoted, only those pieces change hands. A full board can give up an unclaimed notice
  for a second price. Accepted jobs and original construction orders keep their places.
- **What they make, they sell.** A keeper sells their own product however small the town; the tier gate still governs
  what they buy in.
- **Stock in trade.** A villager who becomes a townsperson brings four days of their trade's product
  (`Settlement.bringStockInTrade`), so a new town's shops open with goods on the first day.
- **A local counter.** A new realm hamlet or converted village starts with up to two local staples, eight
  units each. The first free adult keeps the counter. A worker fills in if needed. The keeper can sell down
  to a day's reserve. Travellers take ordinary surplus. A local order ends when the demand or money runs out.
  A basket can buy a smaller lot when money is tight. Opening a shop never replenishes the stock.
- **Gestures.** Choose **Find a trader** empty-handed for a bearing, distance and a glimpse of the goods.
  With a sample in hand, **Show item** marks nearby buyers and sellers and shows their lot sizes and prices.
  **Show needs** displays a supply gauge and how many units would cover today's shortfall. None of these
  moves an item. At the shop, right-click a sale to haggle. A check means a deal, arrows a counteroffer,
  a cross a refusal and an exclamation mark offence. Hover for the terms.
- Another keeper with nothing to trade says why: out of their goods, too few beads in the treasury to buy, no shop room of their own
  (docs/townsfolk-talk.md).
- **The jobless hawk from a basket** (#2280, #3456). A grown townsperson with no trade, post or calling
  sells a small lot (8 at most) of two goods the town has to spare and buys one small lot of the good it is shortest
  of, one lot of each a visit, at the town's prices (`TownShop.basket`; `TownShopGameTest.theJoblessSellFromABasket`).

## Manufacturing and Trade

See [Making, Buying and Manufacturing](progression/manufacturing.md) for the family matrix,
a builder's shopping list and the offline and in-world checks.

**Finding a part.** Start at the trade that makes it. A fletcher sells rope hinges and a builder
uses them. A joiner can sell the same hinge from town stock. The builder can put in a bid when
the shelf is empty. An ironmonger carries selected fittings. A glazier carries panes and casements.
An available shop type never guarantees that the settlement has a piece ready today.

| Stage | Examples | What Opens the Sale |
| --- | --- | --- |
| Hamlet | Prepared boards, pegs, frames, hinges, cordage, paddles, baskets, bricks and bowls | Available from Act 0 with the right producer or stock |
| Village | Panes, sails, shafts, cogs, belts, candles and wooden wheels | The trade and village stock |
| Village Metalwork | Iron, rods, sheets, screws, chain, rails and ordinary lanterns | Village and Act 1 |
| Town Metalwork | Hoppers, carts, brass stock, pipes and pumps | Town and Act 1 |
| Specialist Stock | Electron tubes, nails and later binders | Town and Act 2 for tubes, Act 3 for nails and binders |

### Regional Kitchens · Nightly .11.1

[Kingdoms Reborn](https://store.steampowered.com/app/1307890/Kingdoms_Reborn/) is a major reference for .11.1 city building. Start a town design with its land, then ask which households it can feed, which workers it can spare and what its neighbours will pay for. Keep autonomous construction and use the buildings players can walk into as the way to specialize.

A riverside village with a full fish crate can still run out of stew. Check its bowls before assigning another cook. A woodcutter can turn boards and pegs into bowls, or a trader can bring a shipment. Once bowls are plentiful, a Fisher’s Hut lets the kitchen use twice as much of the catch. Inland, a Potting Shed makes rolls a better use of a harvest. A road lets either town buy the other’s surplus.

| Dish | Earliest Counter | Kitchen Bill | Pieces per Cook | Room That Doubles Capacity |
|---|---|---|---:|---|
| Bone Broth | Hamlet · Act 0 | 1 bone, 2 bowls, 1 fuel | 2 | Hunting Lodge |
| Baked Cod Stew | Village · Act 1 | 2 fish, 1 produce, 2 bowls, 1 fuel | 2 | Fisher’s Hut |
| Cabbage Rolls | Village · Act 1 | 2 produce, 1 grain, 1 meat | 3 | Potting Shed |
| Apple Pie Slice | Town · Act 2 | 2 produce, 2 grain, 1 fuel | 4 | Bakery |

The four orders compete for cooks and kitchen seats. Each cook can take one workshop order per shift. The emptiest eligible shelf gets priority and ties rotate. An upgrade doubles throughput at the same cost per piece. Missing materials leave the cook free to take another order. The bills use town commodities and leave player recipes unchanged.

Households share these dishes as fresh food after regular meals and before preserved stores. Each distinct dish eaten counts toward variety. These dishes have a base spoilage rate of 8% per day before seasonal and storage effects, so sending a surplus down a road can be worth more than expanding the kitchen. See [#3895](https://github.com/cybersicilian/exilecraft/issues/3895) for the .11.1 pack check.

**Supplying the workshop.** `exile/economy/workshops.json` adds 107 products. Its 116 market
rows include nine existing goods. With all six matching springs and foils registered,
`workshops_fittings.json` adds six more products and revises the Redstone Contact bill and price.
Each order names one product. Its item tag determines the stack. A production row names the trade,
whole-batch inputs, yield, buyers, additional sellers and shop types. The Act 0 rope hinge uses a
peg and cordage. Nails and screws can fasten furniture and boats later.

**Choosing a Supplier.** A ready-made casement costs 70 garnet beads at base prices.
Two boards, two pegs, a rope hinge, two panes, a frame and a copper ingot cost 51 garnet beads
in all. Assembling the casement yourself saves 19 garnet beads. A village builder can supply
the finished casement from Act 1. Compare the local bid
before making one for sale. A trader may sell ingredients in lots or already have a full shelf.

**Restocking.** A newcomer can exchange up to half the value of their ordinary stock in trade
for useful parts once. The market gives no free samples on reopening a shop. Each day
`WorkshopOrders` favours the least filled shelves and rotates ties. It allocates a finite number
of workers and workroom seats, reserves the parts for competing batches together, and skips a
trade already doing physical work. Above the town's tier an order waits. The local act is checked
at retail, including imports, baskets and trays. Scarce inputs and unfilled jobs leave room for
players to supply a town from elsewhere.

**Equipment.** An improved room can double the work rate at the ordinary cost per piece.
A separate improved yield spends one bill on more pieces instead. A smith spends two ingots
on two rods by hand or four with the rolling equipment. Java room work and the linked town
simulation receive the same output rate and per-piece cost. Kilns fire clay into pots,
tanneries cut strips from hides and the scriptorium pays three sheets and canvas per book.
Physical storage and back-room stock share one count. A receipt for material already used
prevents the next shelf survey from adding that material a second time.

## Prices and Reserves

Markets settle trades in gem beads. The catalogue records each base price in garnet beads.
100 garnet beads make one topaz bead, 100 topaz beads make one sapphire bead, and 100 sapphire
beads make one diamond bead. For example, the purse shows a bucket priced at 150 garnet beads
as 1 topaz bead and 50 garnet beads.

Use the local stock curve, price level and ring, then apply the seller's mood, the buyer's
goodwill, hygiene and negotiated terms. For small orders, add one order size to both stock and
target in the curve. A craftsman can sell several pieces without the last fraction of a day's
demand moving the price to its cap. The town keeps one day of needs back. Wants have no reserve.

A local order can absorb up to the larger of one order size and twice target stock, less stock
already held. Treasury, storage policy and the size of a payable lot limit delivery. The quote
rechecks the real depth at one price. If a merchant and the counter can spend the same order,
the seller gets the better executable bid for this stack. They keep the remainder. Workshop
orders receive no unlimited travelling bid or generic perk payout. Ordinary goods retain the
traveller at 60% of base value adjusted for the price level.

The ask at stock `S` and the bid to restore it from `S − 1` share a 90% boundary at `S`.
Wholesale starts at 87.5% before adjustments. A fixed specialist import leaves local stock
unchanged, so competing specialist bids and resale protection use `S + 1`. Quantity, remaining
daily quota, town gates, Exact Change and haggling are checked on the whole offer. An import
cannot fall below its resale floor by rounding or splitting a bundle. Packed chests and drafts
are excluded from automatic payment and commodity sales.

Pay for inputs, improve the product or carry it where demand is high. Those are separate
sources of profit. The market tests purchase actual inputs and sell rods, frames, rails,
rope, lanterns, cogs, pumps and flutes under neutral conditions. A crowded shelf or an
unfunded buyer can change the result.

## Who trades with whom

| Who | Where | Price |
| --- | --- | --- |
| Player and townsperson | The shop window, the market counter, the Export Post | The town's price × mood × goodwill × hygiene |
| Townsperson and town | The town's stores: a trade's product goes in, its inputs come out; each buys the day's use from them with their own purse | The town's price; wages come from the treasury |
| Town and town (near players or not) | Commons' daily step along each link | Midpoint of the two prices, less loss and toll; food and staples on the tab |
| Merchant and town | At the square | Buys at the town's price, sells where it fetches most per day walked |
| Realm towns nobody visits | The off-screen simulation, each season | The same curves, as rows (below) |

### Realm towns nobody visits

After each season a world turns, the towns of its records trade a season's grain along their ties (towns on the same
or neighbouring land), under the realms' law on the roads (#1920; rules `econ::far`, module `far`, table `realm_far`).
The law is Java `TradeLaw`'s, ported: free within a realm, between allies and across land no realm holds; tolled by
standing, 2‰ a point below 60, at most 250‰; shut by war or by an embargo at standing -60 or below. Each town's land
grows 0.85 to 1.35 times what its people eat, a famine (the history's fed 450) about half of that; each keeps its stores
and purse from season to season, starting from its target and its treasury. So a far famine shows as dear grain and a
draining purse, eased by open neighbours and kept dear by an embargo. It changes nothing in the records: the world turn
and its golden histories stay as they are (as `TradeLaw` does), and the player's towns trade in the economy's database.

### Purses

Each townsperson has their own purse (Ian, 2026-12-03: "each their own"; `Townsperson.purse`, saved, and counted in the
money census). Each day, in `Households` (libs/exile-rules) through `TownWants.payWages` and `TownWants.use`:

1. **Wages.** Every adult with a trade who is at work (not employed by a player, not away) is owed half the town's pay
   (`Settlement.pay`) from the treasury. A short treasury pays everyone the same share of what they are owed.
2. **Needs first.** Each good's needed portions are taken along the demand curve and shared out when stores run short.
   Each resident pays what they can at today’s price. The town treasury covers the rest as alms.
3. **Wants after,** from what is left, each only as far as their purse reaches: a good wage buys a drink, an empty purse
   does not. A dear want is bought less, and bought less still by the poor.
4. Round the daily cost of each good up to the next whole garnet bead so even a small portion has a cost.

Beads move only between purses and the treasury, so the census still balances. A town's wages flow back through its
stores, and a rich trade's folk drink better than a poor one's.

## What the player sees

**Known Markets**

Use **←** and **→** or hold Shift and scroll over an item to switch views. The
underlined icon names the current view. Hold Alt for the visible names and expanded details.
Food opens on the loaf (**Nutrition**). The flask (**Chemistry**) lists elements.
The stall opens **Trading** and the bar chart opens **Economics**.
In **Trading**, compare nearby towns, nearest first.
Use **↑** and **↓** to page through towns or longer lists within a view.

**Trade Routes** pairs each profitable destination with its best known supplier.
Each row shows the gross gain, towns, quantity, purchase cost and proceeds. The
quantity fits both lots and stays within the advertised supply and demand. These
are alternative trips. Prices can change and you still need the purchase money.
**Logistics** shows the load in stone blocks for bulk goods, packed containers
and heavy items. Cart limits assume an empty hold. Hauling estimates cover the
extra calories to pull this stack by hand over 100 blocks.

**Sources** combines known sellers, field notes and studied creatures.
**Crafting** previews examples from the Ledger after a short hover. **Requests**
shows outstanding item hand-ins. **Legality** explains ownership marks and which
charters ban a good. Check the Smuggling atlas for a particular town.

Food can show **Storage** and **Hazards**. Sniff reveals time until rot.
Hold Shift for contamination amounts. **Cultivation** shows crop traits and
local seasons. **Energy** gives fuel value and burn time. Gear can show
**Equipment**, **Maintenance**, **Magic** and **History**. **Knowledge** shows
assay results, studies and skills trained by a workstation.

Read each row from your side of the trade. **Qty** is the number of items in one lot.
**Price** is the cost or payment for that whole lot. **Lots** tells you how many times
you can trade at that price. For example, a Buy row with 4 items, 12 garnets and 3 lots
offers up to 12 items for 36 garnets.

Trade reaches 512 blocks at level 1, 1,280 at 50 and 2,048 at 99, measured across the ground in
your dimension. Visiting a town, discovering its village, hearing a matching rumour, reading a
coach destination or understanding an errand that names it can put its prices on the card.
A mention alone leaves its Town Ledger pages private.

These are today's list prices for your character, including shops outside business hours.
The card compares prices per item and shows the best lot on each side. Merchants share stock,
so the card never adds their quantities together. For loose goods sold over the counter it
counts up to one stack, stopping when the price falls or the town runs short of beads.
Prices refresh about every five seconds while you read. Stock, storage space, opening hours
and a bargain struck at the counter can change what you actually trade.

**Cargo Quotes**

Choose **Economics** for a quote on the stack under your pointer. Press Space to cycle
between your stack, 64 and 256 items. Duplicate sizes are skipped. Use **↑** and **↓**
to change towns. Each row is a separate way to trade. **Qty** shows how many items you can trade for the **Total**.
**Rate** shows the price for one item or bundle. An arrow connects the first and last
unit prices. **Limit** explains why a trade would stop short.

- **Shop** shows the offer that fills the most whole items in one visit, with the better total
  breaking a tie. Buys use your current purse. Bring enough room to carry the purchase.
- **Counter** shows how much the town can take from one stack as the price falls. Physical storage
  can reduce the town's actual take. The travelling buyer takes ordinary surplus at their own rate.
  For local workshop orders the balance stays in your hands.
- **Tray** and **Stall** show the best standing stall prices for a single stack. Each unit
  changes the price of the next. Your purse gives a planning budget for the tray. At the
  stall the beads you set down are the actual budget.

Set beads on a stall and use a tray with empty hands for one item. For a stack, crouch
and use the tray to hear the quantity, cost and change. Stand, then crouch and use the
same tray within ten seconds to buy. A change to the pile or the quoted terms calls for a
fresh quote. The town keeps its reserve. To sell, use the stall with the goods in hand.

Point at a good on the Market Board for its current base price and the number of units
traded since dawn through shops, stalls, town counters and Export Posts. Shipments change
prices at both ends of the route and are counted separately from these trades.


No chat or actionbar text, and no flat menus (docs/feedback.md, the diegetic-menu rule).

- **Built:** the market counter's trays and the shop window show today's price. A need held in reserve shows as sold out.
- **The market board** (#2123, built, not yet seen in a world): Commons' `market_board` block at the market square.
  Use it and a chalked slate stands on it, a `WorldBoard` (`client/MarketSlate`, the tally board's look, #1737) that
  everyone near sees: each good the town deals in, as icon and the price it posted at dawn, with an arrow against
  yesterday's (`economy/PriceBook`, written by the daily step). Goods the town is short of (stock under 70% of what it
  wants) come first; glutted ones (over 1/0.7 of it) last and in shade; pointing at a good writes its price,
  yesterday's and the mark in plain words. A book and quill on the board copies a price slip, as at a stall.
  Icons before words.
- **Wants in talk** (#2124): a townsperson whose need went short says so once in plain words ("No fuel in town for two
  days."), from `TownWants.lastDay`. The days each good has gone short in a row are saved with the town. A town the
  database runs takes its last day from the database (#2862): each market hour tallies what its people asked and got
  of each good (`econ::life::Tally`, the `asked`/`got` columns of `econ_market`), dawn turns the day into `met`, and
  the game reads `met` back and counts the streak on the database's day.
- **Price Slips** (#2125). Use a Book and Quill on a market stall or board to copy the town’s prices.
  Commons `economy/PriceSlips` takes one blank sheet of parchment or paper from loose inventory first, then
  a worn pack. It skips named sheets and existing records. The slip keeps the sheet’s material and stores
  the town, day and prices in Core’s `exile_core:price_slip` component (`shop/PriceSlip`). Its tooltip gives its age. The Ledger's Craft > Plan page reads the slips you carry (and those in a
  backpack or box you carry) under "Prices on your slips" (`ledger/client/PriceNews`): each good with the town where
  it sold dearest and the one where it sold cheapest, and how many days old each figure is, widest gap first; a
  town's newest slip stands for it. The market board (#2123) copies through the same call. Prices
  travel by players, as they would.
- **Haggling** (#2126): a short haggle at the counter (Ian's call). Offer under the asking price; the keeper meets you
  within a band that Bartering widens and goodwill shifts. A bad offer sours them for the day; a blind offer is
  never worse than the asking price.
  Built under #2280 (2026-12-13, not compiled): the ask is a percent off, on the offer's card (right-click a tile,
  Ctrl-scroll to change it); the keeper takes it, counters once, refuses, or takes offence, by their temper, mood,
  goodwill, your Bartering and the tongue (`folk/Haggle`, Core `shop/Haggling`, Commons `world/TownHaggle`). Each
  people has a trade custom (open, gift first, fixed price, tea first, barter only, credit to kin).
- **Barter** (#2280): goods on the counter are credit at the town's own price for them (`MarketBuyer`: stock against
  target), so what a town is short of buys more there. Beads cover the difference.

## Seeing it outside the game

Ian, 2026-12-03: "it should follow the simulation live using SpacetimeDB". The economy lives in each server's own SpacetimeDB
database on Maincloud, **`exile-<uuid>`**, beside its worlds' history (one module, `libs/exile-sim/module`, with the
economy in `src/econ`; `libs/exile-sim/new-server.sh` makes it, docs/spacetime.md). The page takes it as `?db=exile-<uuid>`. The database runs it (§ What runs where); the page subscribes to its tables and
redraws as their rows change, every five seconds while the clock runs.

- **The tables** are public to read and written only by reducers:
  - `econ_world`: owner, price level (stepped at each dawn from the towns' rows and the game's `inflation` census,
    #2323), the simulation's time and day, and the game's last heartbeat;
  - `econ_good`, `econ_recipe` (each trade's work), `econ_town`, `econ_market`;
  - `econ_person`: trade, level, phase of the day, step at work, purse, wage, needs, wants, food;
  - `econ_driver`, `econ_road`, `econ_caravan` (on the road, and arrived today);
  - `econ_price`: 60 days of prices for the lines over time;
  - `econ_gone`: townsfolk the realm's season killed (#2321), until the game has buried them.
  - `econ_move`: townsfolk the dawn moved to a happier town (#2324), until the game has read the move and pushes
    them there; `econ_person` also carries each person's five needs as the dawn settled them.

  Only the identity that pushed a world shapes it; only the clock runs it. That identity is the world's one identity,
  the realm's history's too (#2320): Exile Core's `SimSetup.identity()` hands its token to the economy and the factory
  lines, so the realm reads its economy by owner.
- **Reducers.**
  - `econ_push(name, snapshot)`: the game's shape of its world.
  - `econ_beat(name, time)`: the game's clock.
  - `econ_sync(name, deltas)`: what players changed.
  - `econ_forget(name)`.
  - `econ_rekey(name, to)`: moves the caller's world, whole, to identity `to`; once, for an economy pushed under its
    own identity before #2320.
  - `econ_tick`: the scheduled clock.

The page is `libs/exile-sim/view/economy.html`. It needs no build: its link, `js/economy-live.js`, is built from
`libs/exile-sim/economy/web` and committed.

    libs/exile-sim/view/preview.sh
    # then open http://localhost:8774/view/economy.html

It connects to Maincloud and follows the newest pushed world. A menu picks another when there are several; `?world=<name>`
picks one by name, and `?db=` and `?host=` point it elsewhere (`libs/exile-sim/economy/local.sh` runs a throwaway local
database; open the page with `?host=ws://127.0.0.1:3199`).

If Maincloud can't be reached in twelve seconds, the page falls back to the world's save file (`EXILE_WORLD=<save
folder>` for preview.sh) under a banner saying it is the fallback. The server still writes that file each day, as
`<world>/exile/economy.json` and `economy-history.jsonl`. Made-up towns always show a "Sample data" banner: the
`sample` world, which runs on its own clock, or `economy-sample.json` when nothing else is there. "Open" takes any
`economy.json` or history file by hand.

The tabs:

- **Market**: the chosen town's goods, with each good's price over time.
- **People**: each person's trade and level, what they are doing now (asleep, at market, "Making wool, stroke 159 of
  198", waiting for an input), pieces made this shift, purse, last wage, needs and wants met, and mood.
- **Who wants what**: the traits behind the town's demand.
- **Prices across towns**: each good's price in every town, with where to buy and where to sell.

Towns and roads are tables; a row picks a town. Roads list the day's caravans and how long each has left on the road.
**Factory lines nobody is near** lists the lines the database runs for the game (docs/simulation-engine.md, #1757):
where each stands, each stage's share of the last step it ran, and what each store holds.

## What runs where

Ian, 2026-12-03: "When the chunks aren't loaded, the simulation should still continue; and when the chunks are loaded,
it syncs to what the player sees, but the point is the simulation should be high fidelity to 'reality'."

**The database is the economy's source of truth**, near a player or not. The rules are the rules crate's `econ::life`;
the module keeps the rows and the clock.

- **The clock is the game's.** The game sends its overworld day time every half minute (`econ_beat`). The clock runs on
  from it at 20 ticks a second, a hundred ticks every five seconds. A world not heard from for a minute is a game that
  is off, and it stands still. A night slept through is caught up, at most two days per run of the clock. A jump back
  (`/time set`) is followed, not simulated.
- **People** keep Commons' `DayPlan`:
  - **The day.** Wake, work, market, evening and sleep, each person off the bell by their own offset.
  - **Work.** They work their trade in the steps a station shows: load each input, strokes paced by their level and
    mood (none below mood 20), take the piece. A level-1 worker at an even mood fills a shift with their trade's daily
    output. They wait at the station when an input is out. A piece unfinished at the end of the shift is resumed the
    next day.
  - **Pay.** Clocking out, they are paid half the day's value (product less inputs, at today's prices) from the treasury,
    as far as it reaches.
  - **The market hour.** They eat from the stores, meals first, and buy their own needs and wants from their purse
    along the demand curve (§ Purses). Needs are covered by the town when the purse is short; wants are bought only as
    far as the purse goes.
- **Dawn.** Food spoils, the land's staples come in, and every open road sends caravans: the trade rules' orders, paid
  for when they leave. A caravan arrives after the road's length at its pace (trail 0.10, road 0.15, river 0.20, train
  0.60 blocks a tick), less the road's loss.
- **The game's half** (`world/EconomyLink`, `EconomySync`):
  - Every half minute it sends what its players changed in each town since its last read (stock, treasury, purses: a
    stall sale, a lesson, a gift).
  - It then sends the world's shape (`econ_push`: towns, people, levels, moods, appetites, trades, roads) when that
    changed, else the clock alone.
  - Last, it reads each town's stores, treasury and purses back. Changes made while those figures were on their way
    are kept for the next round.
  - A town read back is the database's to run (`Settlement.SIMULATED`): it no longer makes, buys, pays or trades on
    its own, and it still works out how fed its people are for their needs.
  - If the link fails, every town runs here again until it works.
  - A town or person new to the database comes in with the game's figures; one it knows keeps its own.

**Simplifications** in this first pass, each with an issue:

- Caravans travel at the road's pace on any terrain (#2206).
- Food spoils at its rate (slower in winter) and the land yields by the month ([seasons.md](seasons.md) § N1, N2), but
  a town's stores have no cap from its storage rooms, and an empty store only lowers how fed people are (famine is #2239).
- Levels and XP come from the game. Mood is the game's too, but a linked town's people take it from the database's
  day: `EconomyLink` reads each person's `needs_met`, `wants_met` and `fed` back, `TownWants.fromSim` moves their
  mood, and `Settlement.simFed` is the town's fed share (#2208).
- Room seats, hired hands and people away count as working their trade (#2210).
- Townsfolk entities don't yet stand at the step the database has them on (#2211, with #2155).
- Caravans near a player are carters on the road who can be met, traded with, escorted or robbed; losses go back
  with `econ_lose` (#2212, docs/townsfolk-and-merchants.md § Caravans).
- The market and wages are first come, first served, person by person, not shared out (closer to a real market than
  Commons' shared day, and the same in the long run).

| | Minecraft (Java, Commons) | SpacetimeDB (Rust, `libs/exile-sim`) |
| --- | --- | --- |
| Every town, loaded or not | Its shape: buildings, people, levels, moods, appetites, roads; players' trades as deltas | Its life: each person's day and work steps, wages, buying, eating, stores, treasury, purses, caravans |
| Far realm towns | Nothing | A season of trade along realm roads under the law (`econ::trade::season`, #1920) |
| Prices | `PriceCurve`, `DemandCurve` in `libs/exile-rules` | `econ::price_multiplier`, `econ::demand_share`: the same curves, one shared fixture (`libs/exile-rules/src/test/resources/economy/curves.txt`) |
| Tier, needs, mood, arrivals, migration | `Tier`, `Needs`, `Mood`, `Settlement.step`, `DailyTick.migrate` in Commons (the game steps them today) | `econ::town`, the same rules, one shared fixture (`economy/town.txt`), run on the dawn by `econ::dawn` for a game that sends each town's `census` and each person's `home` (#2324): the database owns the five needs, whose bedroom is their own and where a migrant lives; the game reads them back, walks the body, and still decides who arrives |
| Players see | Counters, boards, talk, slips, from figures read back each half minute | The web page, live |

## Ian's calls

Asked as question cards on 2026-12-03 and answered the same day:

1. **Purses: each their own.** Every townsperson has a purse, is paid a wage and buys for themself (§ Purses).
2. **Haggling: a short haggle** at the counter that Bartering widens (#2126).
3. **The web page: live from Maincloud** (#2127), with the save file as the fallback. The first pass read only the
   save file; Ian corrected it on 2026-12-03 ("follow the simulation live using SpacetimeDB"), and it now does.
4. **The simulation is the truth, at full fidelity** (2026-12-03): it runs whether or not chunks are loaded, and a
   loaded town syncs to it (§ What runs where).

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
- `libs/exile-sim/rules/src/econ/` (curves, `trade::season`, `life`: each person's day; `cargo test econ`).
- `libs/exile-sim/economy` (the database: `rows`, `seed`, `clock`, reducers in `lib.rs`; `local.sh`; `web/` builds
  the page's live link). Exile Commons `world/EconomyLink`, `world/EconomySync`, `Settlement.SIMULATED`.
- `libs/exile-sim/view/economy.html`, `js/economy.js`, `economy.css`, `economy-sample.json`.

## Open work

- #1459: call `RegionalStaples` so towns' land gives them cheap staples and price gaps.
- #1920: far famines as rumours (the trade itself runs, `econ::far`; `my_far_towns` holds each town's prices).
- #2123: the market board. #2124: wants in talk. #2125: price slips. #2126: the short haggle.
- #2127: the web page follows the economy's database on Maincloud (wired and run locally; publishing waits on Ian).
- #2206 terrain travel time, #2207 spoil rates, #2208 mood from the sim, #2210 seats and hired hands, #2211 townsfolk
  acting out the sim's steps, #2212 caravans on the road.
- #2131: see the loop in the world (a boot with townsfolk arriving, the price moving on the counter).
- #2128: species baskets for townsfolk, once `Townsperson.species` is on `main`.
- #26, #619, #1525, #1526, #1915, #1916, #1918, #1919, #1926 stay as filed; each now prices from this demand.

## Finance and the Eternal Hoard

Crouch and use the top of a Town Ledger or a market board. You can also crouch and show parchment or paper to an available adult resident, select **The Eternal Hoard** on the local Ledger town page, or use `/finance` in town. The drawer still handles withdrawals. An old line under the bank's name reads *Formerly Lehman Brother's*. Vellum prefers a liquid reserve. Tithe will underwrite a venture while the ink is still wet.

**The Counting House.** Select **Personal** to switch to a charter you direct. The selected account supplies cash and collateral. **Stocks** shows common and preferred issues, the latest sixteen prints and the best three price levels on each side. Choose a security, then **Buy** or **Sell**. Change quantities and limits with the step controls. An unmatched order stays in custody. **Portfolio** shows positions, resting orders, exposed contracts and the latest sixteen receipts. Use **Orders** to cancel. The cash totals cover recorded trades, dividends and option premiums since the account began keeping records.

**Personal Forwards.** At the same town, the buyer opens **Contracts → Receive Offer** and shares the visiting desk number. The seller chooses **New Contract or Charter → Personal Forward**, selects that number and reviews the goods, price and fee. The number accepts one offer and expires when the buyer closes the window. Select **Stop** to withdraw it sooner. Refresh **Contracts → Offers** to take, counter or refuse. A refusal returns the goods and any counter payment. The offer itself survives closing the window. Your name stays off the board.

**Private Forwards.** Pick **Private Forward**, choose a buyer charter and commit the goods. The invited firm can take the offered terms or select **Counter** and fund a different price and fee. The seller can agree, decline or close. A buyer can retract before agreement. A refusal refunds the counteroffer. Expiry also releases unsold goods. Once agreed, the fee goes to the seller and the price remains in custody until delivery. A secured borrower can use **Repay** to release a pledge early by paying all principal and interest.

**At the Counter.** Vellum holds six shares and Tithe holds four. They invest from their own dividends. Vellum considers deposits at solvent competitors. Tithe looks for expedition shares at half the branch’s estimate of ore or less. A shortage of capital, war or severe danger puts Vellum back in control. Recent Settlements shows up to five institutional receipts. Private forward negotiations stay between the parties.

**Working Stock.** A business pays the local asking price for each lot it buys. As stock changes, so does the next quote. The town bids for output from available funds. When the treasury cannot buy, the business keeps the unsold lots.

**Evening Workshops.** From a factory or workshop account open Contracts → New Contract or Charter → Hire Evening Crew. Set the total cost limit for one extra shift within seven days. Cancel Evening Hire releases the request without charge. An evening needs an active day shift, a free worker who has eaten, a surveyed workshop, available supplies and a local buyer willing and able to cover costs and leave a profit. The town gets a bead in rent. A resident director can make the same hire from uncommitted capital. A smithy already counts as a workshop. The clerk may invoice a room, but cannot rent it twice.

**Expansion.** From your personal account, choose **New Contract or Charter → Expand**. Factories need one lot of ingots, shops and workshops need timber, and traders and ventures need tools. The branch holds the current material quote plus four beads for labour and one for a permit. A lower price returns the difference. A higher price, a shortage, a closed market or a busy crew delays construction. Unused funds return after seven days. **Cancel Expansion** returns them sooner. A finished extension adds one lot per shift. The firm must still pay for the extra inputs, labour and tolls.

**Filing Desks.** On **Stocks**, the number after each price and quantity identifies the desk. Leave the ticket on **Best** to search all local desks by price and then filing time. Pick a desk number to trade only there. An unfilled balance stays with that desk. Best sends the balance to the most reliable desk, favouring lower fees. If the desk closes, its unfilled orders return to their owners.

Each secondary seller pays one bead per full twenty of each share’s sale price at The Eternal Hoard. Banks charge one per 25, brokers and cooperatives one per 40, and rival exchanges one per 50. The seller sees the fee before confirming a fill. New issues pay the issuer in full. Vellum calls the exemption a temporary misunderstanding of eternity.

**Options** puts calls on the left and puts on the right. Choose **Offers** to buy or **Mine** to exercise a right, review an obligation or withdraw an unsigned offer. Narrow the list by expiry. Match the share class, strike and lot before comparing premiums. Choose a premium to review a single quote or compare competing writers for the same terms. Use **+ Call** or **+ Put** to write your own. On the review page, choose **Payoff** to try different share prices. The horizontal line is zero gain. The marker shows the selected price and the signed result includes the whole premium. Compare that with the cash or shares the ticket requires on exercise. The chart assumes you exercise when it pays to do so. The bank will not exercise for you. The chart leaves out any gain or loss on shares you already own. The premium covers the entire lot. Write against available shares or cash, buy an open offer or exercise a right before its deadline. **Contracts** lists open deeds, bond sales, goods and your signed terms. Use **New Contract or Charter** for deposits, borrowing, shipments, insurance, public subscriptions, a new firm or an expedition. A charter director can file an expedition return from the personal account. A treasury can commission work or raise debt on its own.

**Review** asks the branch to calculate the actual trade. **Sign This Receipt** confirms it within thirty seconds. A changed book requires a fresh quote. Vellum calls this the grace period. Tithe charges interest on the word “grace”.

A producer can use deliveries when local supplies run out. A trader can finance a delivery from existing stores. A fund can buy protection and a broker can borrow shares to sell into a funded bid. A closing road, an empty vault or a missing buyer can prevent the deal entirely.

Put beads into your character's town account at the desk first. Use the following instructions after `/finance`. Use the page arrows or `page 2` to move through the register. Financial instructions preview the result. The signature expires after 30 seconds or when the account or register changes. Crouch-use refers to the usual default controls.

| Instruction | What Happens |
| --- | --- |
| `deposit 30`, `withdraw 10` | Move between this character's local Ledger and free vault. The vault earns nothing. |
| `found venture 2` | Buy two common shares at two beads each, pay one filing bead, and offer eight more common shares and four preferred. Other charter types include shop, workshop, factory, trader, corporation, bank, coop, insurer, broker, exchange, fund and index. |
| `found shop 2 5` | File through desk 5. An independent bank, cooperative, broker or exchange earns the filing bead. Without a number, The Eternal Hoard handles the papers. |
| `buy c2 2 3`, `sell p2 1 5`, `cancel 8` | Place a limit order against the local charter number. Common uses c, preferred uses p. Cash or stock stays locked until filled or cancelled. Personal orders expire after seven days. |
| `elect 2`, `elect 2 incumbent` | Vote common shares for yourself or the director. A majority controls the charter. |
| `retain 2`, `dividend 2`, `expand 2` | Keep profit for operations, pay available earnings with preferred holders first, or reserve the cost of extra capacity. Use `halt 2` to cancel unbuilt work. |
| `manage 2 buy c5 2 3`, `merge 2 5` | Trade as director. A corporation can absorb a firm after owning all outside shares and clearing its deeds. |
| `stock ore 3`, `deliver ore 3` | Buy actual stores into custody or sell them back at successive town prices. |
| `offer call c2 1 5 1 4` | Write one covered call at five beads, one bead total premium, four days. Every offer specifies kind, asset, quantity, unit price, total fee or interest, and days. |
| `forward 2 ore 1 4 1 7` | Invite only charter 2 to buy one ore at four beads with a one-bead fee in seven days. Its director uses `manage 2 take N` with the deed number. |
| `take 9`, `exercise 9`, `close 9` | Accept, exercise before dawn on the expiry date or withdraw an unsigned offer. A credit draw takes a beneficiary charter number after the deed. |
| `return 9`, `margin 9 2`, `assign 9 3` | Return borrowed shares, add margin, or give a loan claim to a charter. |
| `list 9 8`, `unlist 9`, `purchase 9` | Offer a held bond for eight beads, withdraw the offer or buy an available claim. Payment goes to the current lender. The borrower still owes the original sum at maturity. |
| `subscribe 10`, `unsubscribe now` | Authorise a single public works loan from the local vault up to ten beads or revoke the instruction before allocation. Cash stays spendable until a loan is made. |
| `trustee 2` / `revoke trustee` | Reserve one vault bead for bank #2 to cancel open instructions at succession, or reclaim the fee now. |
| `will Ada` | Name another created sleeper on your register. Debts pass with the estate. A serving trustee can cancel open orders. It passes at a finance dawn after the character leaves the register. |
| `relief 10`, `rumour 20` | Give to the treasury or circulate an ore price. Publication costs two beads. A false circular risks a fine of six more. |

**Short Sales.** Open a share loan under Contracts → Offers. Take borrows the shares. Borrow and Sell also sells the entire loan into one funded outside bid. You post the face value and pay a lending fee. The desk collects its commission on the sale. A higher last trade can bring a margin call. Before recall or maturity, return free shares or choose Buy to Cover. The branch first checks every missing share can be bought. It uses this loan’s margin first, then free cash. The review shows the cost and any margin left. A shortfall at recall costs the borrower the posted margin. The lender can lose the shares. “Tithe regrets that the last hero to sell you a share has already sold it.”

**Deeds.** Calls lock shares and puts lock the strike. A short borrows real shares, with margin measured at the last local trade. Forwards lock goods and the full purchase price. Futures lock goods and a quarter of the price, rounded up. Pay the balance from your free vault at expiry. Falling local prices can require more margin. An unmet call at the next dawn closes the future against its collateral or recalls a short. A commodity swap caps each side's loss at face. Use a local good for these contracts. A loan pledges shares and a mortgage pledges a shop or factory stake. Convertible debt can deliver pledged issuer shares. Use `beads` for bond, sovereign, savings, policy or credit. Only the town offers sovereign debt. A policy covers a venture loss after signing. Some supposed monsters are licensed toll collectors, so a premium below a quarter of cover can leave a claim unpaid.

**Salvage.** The company buys grain, hires a resident and pays clearing expenses. Crews may return with ore or lose the expedition. The miners' guild can recover a fifth before any sale. A town has to afford the recovered goods before the firm can count a sale as income.

**Market Ground.** Open **Contracts → Ground** at the local Ledger. When the middle of the largest commercial district is inside its painted boundary, the town can grant one lease for eight beads. It runs for 28 days. It conveys rent on the trading square. Homes, construction rights and chunk upkeep stay with their existing owners.

Each other firm owes one bead per ten of settled wholesale sales to this town. Fractions carry between sales. The register shows recent turnover and rent actually collected. Moving the square, erasing the parcel or shutting the market suspends rent. The expiry date stands. The Hoard regrets that the map was more liquid than the investment.

Use **List Ground Lease** or **Withdraw Sale** for a free title. **Mortgage Ground** locks the title and leaves the rent with the borrower. The debt must end before the lease. A short payment transfers the remaining term to the lender. A new buyer gets the time left on the original deed. No buyer, rent or recovery is guaranteed.

**Loan Payments.** Choose **Daily** for automatic principal payments from the vault or leave **Maturity** for a single payment. The register splits principal over the days from signing to maturity, rounding cumulative payments down to whole beads. Interest falls due at the end. On a daily schedule, missing a payment makes the entire balance due. Check the next amount and day before signing. The Hoard counts a funeral as a banking day.

A loan or mortgage borrower can choose **Instalment** from **Contracts → My Deeds** to reduce the outstanding principal. The interest is fixed. Use **Repay** to clear the remainder and release the whole pledge. A borrower who pays four beads against ten principal and two interest still owes eight. The Eternal Hoard regards a partly repaid loan as an especially personal introduction.

**Crop and Freight Reports.** The weighhouse compares consecutive reports for grain and produce separately. If output falls by at least half from two or more units, shops can buy produce futures and expedition crews can buy grain futures. The town tally records staffed shifts. District scales weigh the crop after replanting. An Annal return measures a completed day before the cook takes a share. It reaches the register one close later than the scales. Missing returns, a change of source and a switch to winter timber all break the comparison. The filing shows both measures and the days they cover. A delivery receipt that comes up a whole unit short can also prompt a buyer to secure that good. After a freight loss, lenders count half a trader’s usual capital toward unsecured loans for seven days. See **Portfolio → News** or **Economy Explorer → Finance → Risks and Claims**. The Hoard insures a warehouse exactly where it stands. A crate halfway up the road is an adventurous former tenant.

**The Daily Assay.** A public courier brings a dated ore price and word of any lost expedition. The price can travel one road farther in a paid newspaper. Read **Portfolio → News** for the original observation, printing and arrival days. The next town may already have a newer price. A printed quote conveys no right to buy goods or lend to the source.

The local quote counts three times. Only the newest observation from each other town counts, even if several papers repeat it. An expedition loss halves the value a reader gives that report. An unverified circular can sway a trusting reader for one day. The editor cannot print it as fact. “Yesterday’s ore, at tomorrow’s prices. Vellum regrets that our first edition occasionally contains news.”

**Sealed Dispatches.** Under Contracts → New Contract or Charter choose Sealed Dispatch. A solvent resident broker with little to show for the year may sell a copy of an ore report that has reached the spirits ahead of its courier. The broker keeps two beads. The guild locks six until the public copy is due. Sign to read the anonymous observation in Portfolio → News. Missing reports, public news and rumours cannot be sold this way.

If a new venture share order fills before publication, the town takes the six. The investigator checks who controlled the account when the order was placed, including managed charters. An older bid, a cancelled order without a fill or waiting for the public courier or an earlier printing of the same report leaves the deposit intact. The receipt survives the signer. “The witness was the envelope.”

**Corporate Control.** Open the account of a chartered corporation. In Stocks, buy common shares in a local business, select **Seek Control** and check the vote count before signing. A majority replaces the director. Return to your account picker to manage the business. The cash, stores and debts stay with the business. A new issue funds its operations. A resale pays the seller. A corporation cannot direct another holding company or The Eternal Hoard.

**Merchant Bids.** Resident boards look for profitable businesses that worked in the past week or banks whose borrowers paid them back. A bid must cover the whole majority at the first offer and fit within half the board’s uncommitted cash. A change of director cancels unused branch and workshop instructions. Economy Explorer links the elected board to the businesses it directs.

**House Equity.** A house leader or officer can open the account picker and choose House Equity → Open. Use House Capital and Charters under Contracts to deposit from that house’s town Ledger, withdraw to the same Ledger or found a commercial charter. Choose Stocks to buy shares, sell, vote and govern. Choose Manage a Charter to sign contracts from the controlled business. A traveling party has no house purse.

House Equity itself holds cash and shares. A bank it controls can accept deposits, make loans and fail independently. Losing office ends authority. On dissolution the next local close cancels outstanding house orders and gives the town the remaining trading vault and titles. The house’s original town Ledger stays separate. The bank still owes its depositors.

**Ticket Controls.** Choose a value between − and + to open the keypad or the list of available terms. Use number keys or select digits. Apply changes only the draft. Back returns to the previous value. The list shows issuer names and commodity holdings. Use the wheel, Previous and Next, Page Up and Page Down, or Home and End on long registers. Under Contracts → Goods, choose Buy or sell from a holding. Review checks the actual lot at the counter. Only Sign This Receipt submits it.

**Trading Hours.** Read the dated register during a checkpoint. A trade can be reviewed and signed only when the branch has settled the current market day. Refresh and review again after a change of day.

**Share Returns.** Open Portfolio → Returns for a private breakdown by share class. Details shows what you paid, what you actually received after commission, dividends and how much of your free stock current bids would buy. The last trade can estimate the value of open shares for two days. An empty book offers no proceeds even when a recent trade suggests a fortune. The Hoard calls this distinction “the difference between an estate and a eulogy.” A closed charter has no remaining equity. Unmatched holdings, including inherited stock without a purchase record, have no calculated return.

**Joint Foundations.** When an application goes unfunded, a merchant and spouse can start a family bank. Two respected workers in the same craft can back a mutual for private loans. Two clerics in a town with a place of worship can establish the Order of the Last Garnet, which lends to treasuries. The poor inherit the earth. The Order retains the mineral rights.

The lead pays seventeen beads for two voting shares and the filing fee. The second subscriber pays eight for one share. Both need enough to keep their households fed. The register records the charter, the shares and each loan separately. The shares can change hands and pass to heirs. Membership in a player house confers no title.

**Royal Bank of Last Resort.** In the district where a reigning monarch holds court, a well-funded town can start a bank for a profitable local employer left without credit. The town pays twenty beads for two common shares and one filing fee. It keeps at least a hundred beads and seven days of wages clear of the subscription. An idle smith, ore on the shelf and a buyer for the ingot can make a loan worthwhile. War, a food shortage or an existing lender can stop the charter.

The bank earns interest and competes for clearing fees. Find it under Financial Institutions in Economy Explorer, or trade its shares in Stocks. The town cannot charter a replacement after a failure. “His Majesty guarantees the seal. The seal guarantees nothing.”

**Working Capital.** Lenders compare applications before employers hire. An accepted loan can put a smith to work that day. An idle shop leaves the hand available for the next firm. A competing bank with fewer missed payments or more cash can win the loan. The producer sees the wage, supplies and clearing charge under **Portfolio → Receipts**. The public register reports which institution lent and which borrowed without naming the crew.

**Banking.** A desk lists its missed payments, cash available for operations and the share of longer debts it keeps in reserve. The whole of today’s and tomorrow’s payments comes first. Vellum keeps more cash than Tithe. The cooperative offers more interest for a week’s deposit and keeps a larger cushion than a private bank. Depositors can lose money. A bank assessing pledged shares considers the issuer’s available cash and outside bids. A splendid asking price has yet to repay a loan.

**Branch Lending.** A bank or cooperative director can authorise one external loan in **Contracts**. Set the cap in **Branch Lending** or withdraw unused authority with **Recall Mandate**. Changes of control revoke unused authority. A local courier or a funded spirit network must first deliver the terms. The borrower must still be offering the same bond on an open route. Half the lender’s working capital stays available. Deposits and bonds can both default. If the road closes after payment, the collection stays at the far branch. It can only be collected once.

**Runs and Recoveries.** A term depositor may try **Redeem** to withdraw principal early and forfeit interest. The first customer through the door can empty a bank. Later customers must wait if cash runs short. Hungry residents and frightened depositors can withdraw on their own. A failed firm’s unpaid depositors and bondholders can see their claims under **Portfolio → Risk**. Actual sales and later collections can produce another payment. Deposits rank ahead of bonds. A secured lender takes the pledge in final settlement. “We cannot tell you when the money will arrive,” says Vellum. “We can tell you precisely how late it is.”

**Public Works.** Towns can borrow for food, housing repairs, road supplies and missing tools. Residents can put spare wages to work. The Eternal Hoard and rival lenders compare the request with their reserves. A subscription promises five percent for seven days, rounded up to a whole bead. The town can default. “Our bridge bonds are backed by the full faith and credit of both riverbanks.” — Tithe

The buyer first checks local merchant stock. A courier or a funded branch must bring a price before the lender will send money down a road. Ordinary loads go first. Keep orders, embargoes, tolls and cargo losses apply. Materials reach the town stores, where builders and road gangs can use them. An unpaid public works loan closes new public borrowing for fourteen days.

**Quarantine Provisions.** For seven days after a local plague notice, a town can seek credit to keep two days of food on hand. Returning crews ask for two extra garnets a shift. The infirmary accepts fish. The underwriter wants to know when it died.

**Outfitting Commissions.** A new land grant can bring an order for tools. Subscribe at the local desk or leave the risk to a bank. If a survey confirms a mine and a crew can spare one whole tool before the loan matures, the crew gets one chance to bring back two extra ore. The town takes one and the crew keeps one. A failed trip costs the tool. “The bond survives the pick.” — Vellum

Check **Finance → Public Works** in the Economy Explorer for the delivery, the crew’s return and the amount still due. The commission identifies the borrowing town. The survey stays with the clerk.

**Moving House.** An adult resident with cash at an old branch can collect it in another town. Each stop on the fastest open round trip needs a funded branch. A courier takes the address out and the reply back. Between two funded branches of The Eternal Hoard, a letter takes just one day per leg. If the route changes the letter sets out again. The bank charges one bead on a completed transfer. Small balances wait until there are at least two beads. The old branch keeps the shares and any cash needed for outstanding commitments. When an heir takes over, the address must be checked again. Vellum charges the living for postage. The dead have already provided a forwarding address.

**Late Collections.** A branch loan can pay a smith in the next town. The bank cannot spend the repayment until it arrives. In Economy Explorer, open the lender and check **Branch Advance**. An overdue payment can mean the road is closed. **In Recovery** means the receiver has confirmed a shortfall. Late collections go to outstanding creditors even after the bank closes. Vellum calls this “a considerable improvement on burial with one’s valuables.”

**Bridge Bonds.** A bank can run out of beads just before its borrower pays. Check **Portfolio → Risk → Bridge** on the bank account. A qualified bank can seek two to ten beads to meet deposits falling due within three days. The bond costs one bead in interest and comes due two days after the expected collection. A blocked road changes neither date. Buyers can read **Branch Cash Flow** in the Economy Explorer. Depositors rank ahead of the bond.

**Letters Home.** Spouses living apart can request a contribution to food and dependents. The receiving office checks the household still needs help. A fed partner may send up to half the money left after reserves and debt, with a bead for postage. A bank without spare capital cannot relay the letter. Only the collecting bank reports the fee. “Your family has our sympathy. Kindly enclose it with the exact change.”

**Receiver Sales.** Open Contracts → Estates to buy unpledged inventory from a failed business. The number identifies the closed charter. Check the quantity, price and final transfer to your vault before signing. The reserve price is three quarters of the current local fixing, rounded up. The receiver offers no more units than the outstanding claims can absorb. The board rotates up to 64 lots a day. No bid means no proceeds.

A staffed workshop, shop or factory may buy an input if the shift can cover its costs. Recovery can reach a bank in time to pay its depositors. A late recovery still pays waiting creditors in order of priority. It cannot reopen a failed bank. The Explorer counts receiver sales once within reported revenue. The last trade and the closure of the order book are separate facts.

**Buying a Debt.** In **Contracts → Estates**, a receiver may also list a corporate bond, a treasury bond or a convertible. The price is three quarters of principal rounded up. Payment goes to waiting creditors in order. You take the entire claim, including the risk of collecting nothing. The borrower still owes the original amount. “We sold the promise. Fulfilment was never in stock.”

**Family Estates.** The family register passes a deceased resident’s financial holdings, signed debts, orders and directorships to a surviving spouse, then a living child, parent or sibling. Where nobody qualifies, the town takes the estate. A standing instruction to make new loans ends on death.

**Appoint Trustee.** Open Portfolio → Risk and choose Appoint. Name your heir separately. A bank holds one bead in custody and earns it only on succession. It cancels resting orders and unsigned offers, returns counteroffer payments and releases the remaining assets to the estate. Signed contracts and their collateral stay together. Revoke to recover the bead. If the bank cannot serve, the heir gets the bead and the open instructions. Married residents can make the same appointment and reclaim the fee when food runs short. “We regret your loss. Our fee is a matter of public record.”

**Receivership.** A charter short of cash cancels orders and unsigned offers and sells investments to actual bidders. If it still cannot pay, all its loans fall due. Secured lenders rank ahead of depositors, then bondholders. Claims at the same rank share the available cash proportionally. The spirits call this “everyone getting their fair share of very little.”

**Expedition Claims.** Open **Portfolio → Positions** and select **Claim** to read the first recorded loss and payout. File now or wait for automatic settlement at expiry. One company may hold one policy. A crew lost in the wilds or to a raiding beast qualifies. Armed tax collectors require the toll rider, priced at a quarter of the cap or more. Vellum accepts a tooth as proof of service. A tooth bearing the royal seal requires the supplementary form.

**Empty Tombs.** Sign cover before departing on a restless dead writ. File while both the writ and the policy are open. At a premium of at least a quarter of the cap, an empty tomb qualifies for the lost bounty less the wages saved. With a 24-bead bounty, clearing an empty site pays twelve. The officer earns three instead of six, so the venture can recover up to nine. A cheaper policy excludes the loss. As the insurer puts it, “Absence of treasure is not a species of monster.”

**Branch News.** Read **Portfolio → News** for reports received here. A beast raid raises expedition risk for seven days. A revolt or title split makes local bankers reluctant to lend to the treasury. A lean season can prompt a shop to secure produce before shelves empty. A mill lets the shop process another lot if it can pay for the stock, labour and toll. Residents can start a rival bank to finance a public issue or keep their savings when local prospects look poor.

**Sea Cargo.** Use Contracts → Insure Stores or Cargo → Sea Cargo. Choose the claim cap and premium. The full cap stays locked until settlement or expiry. The writer collects the premium only when a town buys. Towns compare protection per bead after observing seaborne purchases. An inbound convoy on a surveyed sea route has a one-in-twelve chance of sinking in thunder. The seller keeps the sale. The buyer loses its cargo and still owes its tab.

The first covered wreck from the next dawn pays the town up to the cash it spent. Unpaid credit and routine freight loss are excluded. The remainder returns to the writer. Under Risks and Claims the same wreck can appear as both a goods shortage in units and an invoice loss in beads. Only the invoice qualifies for marine cover. “The manifest floated. The merchandise declined.”

**Stores Insurance.** Use `offer calamity beads 1 12 2 7` to lock 12 beads for seven days and ask a two-bead premium. A solvent town with residents and food to spare can buy one policy. The town compares competing offers by protection per bead. The first recorded wildfire, flood or tornado that destroys whole units of stock pays one bead per unit lost, up to the cap. Unused collateral returns to the writer. The proceeds reach the treasury on its next local close. Tithe excludes invading armies. “Arson with a flag is foreign policy.”

**Losses and Claims.** The Explorer lists the last four local events with their sources. A contested title, war over the land or a sacking makes households and banks more cautious for seven days. Banks pause ordinary sovereign lending. Cooperatives can still fund local works. A venture has to pay hazard wages in the affected town. A town marked by plague owes hazard pay to working crews.

**Counter Agreements.** The town register lists open counters. A director can use `manage 2 sponsor smelter` if charter 2 runs a shop, workshop, factory, trading house or corporation. Four beads go to the treasury and two to the keeper. For seven days the shop has room for one more odd lot if there is spare stock, and the charter earns one bead per twenty of shop receipts. The merchant still has to make sales. Replacing the keeper suspends commissions. The full agreement and ownership totals appear under the issuer in the Explorer.

**Ore Writs.** In **Contracts → New Contract or Charter → Expedition Writ**, choose **Ore Delivery**. Lock a bounty for three fresh units from an independent venture’s next staffed trip. Switch to a venture account to take an offer. The venture pays the fee immediately. Prior guild rights come first. On delivery, the crew receives a quarter of the bounty as a bonus. The remaining proceeds must still cover wages, equipment and tolls. A lost trip or expired writ returns the bounty to the patron. The fee belongs to the patron either way.

A forge short of ore may commission a crew if the ingots would cover the cost. A resident director weighs the offer against local buyers and the danger of the trip. Unsold stock from an earlier trip never counts. The guild has an excellent memory for pick marks.

**Restless Dead Writs.** Choose **Contracts → New Contract or Charter → Expedition Writ**. Select **Restless Dead**, set the bounty, signing fee and duration, then review the amount locked. A town at risk may post one from surplus funds. Open the venture’s account and take the writ from Contracts. The venture pays the signing fee. The company suspends ordinary expeditions while its officer is away.

Resolve a restless dead quest while carrying the writ. Lay the dead to rest or clear the site. Bring proof back to the issuing town. From your personal account, choose **Portfolio → Positions → File** before expiry. The branch publishes the result after filing. A peaceful return earns the full bounty. Combat without a prize earns half. The officer takes a quarter of the award in wages. On a recovered prize with a prior family claim, the treasury takes a third for restitution. The unused balance returns to the patron. Miss the deadline and the patron recovers the whole bounty. The fee survives.

**Great Hunt Writs.** A town with a recent beast raid can post a Great Hunt from spare treasury beads. A private patron can use **Contracts → New Contract or Charter → Expedition Writ → Great Hunt**. The patron locks the bounty. An independent venture pays the signing fee. The director takes a fresh Great Hunt card at the issuing town's notice board. Read the writ payout on the card before taking it. The first new hunt at this board binds the writ. A hunt already underway cannot earn a second award.

Land the final blow on a quarry of Act IV or higher to recover the full bounty. A lesser beast or a kill credited elsewhere pays half. The rest returns to the patron. The hunter earns a quarter of the award. The reeve pays the usual purse separately. File at the issuing town under **Portfolio → Positions** before the writ expires. A missed deadline returns the bounty to the patron, who keeps the fee.

**The Nuisance Schedule.** “Three acts of terror are a pest problem. On the fourth we open the monster ledger.” A premium of at least a quarter of the limit covers the lost final blow on an Act IV or greater hunt. It pays the lost award less the wages saved, up to the limit. Lesser quarry never qualifies. Sign cover before taking the writ and file proof before the policy expires.

**Economy Explorer → Finance → Expeditions and Writs** shows the last filed return for each local venture and the outstanding public writs in discovered markets. The settlement table separates proceeds, premium and a linked payment or denial. The hunt card, hunter and quarry location stay private.

**Salvage Hearing.** Read the threshold and story rooms yourself before recovering the heirloom. If the family claims the prize, the returning director can choose **Salvage Hearing** alongside **File Expedition Proof**. The treasury takes a sixth for the family and the registrar charges a bead. On a 24-bead bounty with a two-bead signing fee, the venture keeps eleven. Ordinary filing leaves eight. Either signature settles the claim.

**Food Price Surge.** The market board adds up one unit each of grain, produce and prepared meals. If the same basket costs at least a quarter more than seven days ago, local banks set aside a quarter of their lending headroom for three days. Missing quotes end the comparison for that day. Existing loans keep their terms. Check Risks and Claims for the public notice.

**Household Savings.** Adults protect the largest of six beads, three days of wages and three units of the cheapest quoted staple. Each dependent child adds three more units. A saver below that floor can ask for principal back early and lose the interest. A bank short of cash may refuse. A fed adult can help a resident spouse from the surplus. Temperament, regard, work and dependents influence the risk they take. Employees consider their workplace first while avoiding investments their spouse already owns. A resident short of reserves can cancel bids and sell a share to a funded buyer. Private family relationships stay out of public filings.

**Seven-Day Returns.** Stocks and Compare Charters use actual trades seven days apart. Compare Charters shows common shares. Open the charter to see each class. A share bought at four and marked at three with two beads of dividends since the opening day returns 25% before fees. No trade at either end or an incomplete dividend history leaves a gap. Portfolio → Returns separates this benchmark from your own results.

Open **7d** in Stocks or **Basis** in Portfolio → Returns to see the two closes, dividends and local reports filed between the closes. In the Explorer, expand **Reports** beside the return. A warehouse clerk can swear to the missing barrels. The clerk cannot swear why someone sold the mill.

**Director Elections.** In **Stocks → Register**, read how many common and preferred shares are outstanding, how many other charters own, and your own total including pledged shares and open offers. Open **Details** for costs, reserves and debts. Unissued shares and preferred shares have no vote.

Common holders can back the incumbent, support another nominee or stand. **Retain Earnings** keeps the profits in the charter. **Resume Dividends** restores the five-day distribution of available surplus. Each account votes its whole common stake. Exactly half is a tie. A majority changes signing authority immediately. Review the effect before signing.

A nomination is known by its local number. Changing your platform releases its supporters. **Withdraw** ends your candidacy. **Abstain** withdraws your vote. Offering shares for sale leaves you on the register until a buyer takes them. After you sell your last common share you must vote again if you return.

Workers may favour reinvestment. A co-resident spouse may join a campaign. Banks and funds can back a paying charter if it can afford the distribution. The public **Ownership** report gives total votes and current policy. “The minutes are public. The minutes before the meeting cost extra.”

**Reading the Counter.** The ruby share, spyglass, writ and vault mark the same counters in the Ledger and the Economy Explorer. Look for bead marks beside money. Plain numbers count shares, goods or days. A dash means the clerk has no price to quote. Point to a bead in the Explorer or use the screen reader to hear its name. Price fields take garnets. The counter keeps the value you typed when you change brokers.

**Setting a Limit.** Buy starts at the best visible ask. Sell starts at the best bid. If the other side is empty or the best quote includes your own order, select **Set Limit**. A past trade has a date and can be stale. Choose a particular desk to see its quote or keep **Best** to search all open desks. Read the filled quantity, commission and any balance left in custody before signing.

**Finding a Contract.** In **Contracts**, filter offers or your own deeds by Debt, Trade, Shares or Cover. Choose **New Contract or Charter** for the other side of a trade. Office includes staff and succession. Use 1–6 to switch groups while drafting. A link to Stocks, Goods, Orders or Accounts shows which requirement is missing. A covered call needs the selected class in your free holdings.

**Trading History.** Choose **Last** in Stocks to inspect up to 16 closes per share class with volume and a seven-day comparison. The Explorer keeps up to 28 trading days. Gold dots show closing prices, blue bars show volume and New counts shares sold by the issuer. Days without a trade are skipped. A stale close can still set short collateral. In the Explorer, filter **Option Chains** by expiry and status. The two sides of a row refer to the same class, strike and lot. № opens the filing. Signed terms are off the market and a dash means there is no public quote. The options table records premiums actually paid to charter writers, even after expiry. A premium buys the right to exercise. “The right to regret the purchase remains free.”

**Customer Shares.** With **Investor**, crouch and use a gem bead on a shopkeeper. Review the bead’s value and your share of sales before signing. The town takes one bead of that denomination. Each right pays one percent of that keeper’s gross sales. It carries no vote or resale value. **Portfolio → Positions** shows your share, whole beads ready and amounts still due. The counter can sell ten rights in all. Crouch and use an empty hand to collect whole beads. A mediator may settle a quarrel first. Fractions stay with that customer and keeper. A trader who moves takes the book along.

If the keeper dies, paid but uncollected beads go to the customer's local Ledger at the next available local settlement. Future receipts stop. A named heir takes the retiring character's branch account and local shop rights. Combining two fractional claims can create a bead due. It can be collected when a sale funds it. Friendships, favours and grudges remain personal.

**At the Desk.** Crouch and show paper to an available resident. An on-duty employee opens the register at the hiring firm's listing. Read the clerk's account of the work in **Portfolio → News**. An introduction gives you no authority over the firm's cash.

**Desk Payroll.** Select a bank, fund or trading desk you direct and open **Portfolio → Risk**. Pick a role and set a total limit including the wage. A clerk can accept one assignment within seven days. Nobody draws a wage for waiting. Withdraw an unfilled request in **Portfolio → Orders**. A new director must give fresh instructions.

| Role | What the Clerk Can Do |
| --- | --- |
| Banker | Screen another borrower. Offered interest must exceed wages. A borrower can still default. |
| Underwriter | Buy up to two new shares to cover a local shift short of capital. The issuer gets the proceeds. Failed sales and expeditions can wipe out the investment. |
| Broker | Buy one share at one desk and immediately sell it at another when the standing bid covers the price, commission and wage with money left over. |
| Analyst | Buy an existing share when the last week’s work, free cash and retained earnings support a value above price and wage. This money goes to the seller. |
| Editor | Print a recent courier report for one bead plus wages. A bank, exchange or brokerage needs at least two open routes. Without a director’s request it needs exposure to ore or a venture and enough news to justify the cost. |

Town duties and construction take precedence. Paid desk work competes with the remaining employers for fed workers. **Portfolio → News** reports recent work by role. **Latest Notices** in the Economy Explorer shows the last paid assignment on the institution's filing. Vellum regrets the cost of employing the living. They regularly ask for lunch.

**Financing a Shift.** Open the charter account and choose **Contracts → New Contract → Debt → Corporate Bond**. Enter principal, interest and days. The offer raises nothing until someone accepts. The charter owes the whole amount by the due date, even if nobody shows up for work. Leave room for the reserve, upcoming debts, wages, inputs and clearing. An issuer under a ground lease may owe rent too.

**Shift Receipts.** In **Stocks → Register → Shift**, read the last paid ordinary shift. Look for the day, goods made, purchases, wages, clearing and net change in the till. A firm can use goods bought earlier or sell from storage. Its sale puts stock in the town. Open **Trade Routes** to follow the next leg. A cart may arrive light.

**Hiring Hall.** When funded shifts outnumber available hands, a charter can offer up to two extra beads per lot. It needs supplies, an affordable wage and a local customer. The worker keeps the premium. A worker already on duty cannot work the shift. An idle employer can lose access to cautious banks’ unsecured credit until it resumes work or three days pass. Find unfilled shifts under **Risks and Claims**.

**Outside Hires.** After a missed shift, check **Portfolio → Risk → Post** on the charter account. The posting desk takes one bead now. An ordinary letter must reach a worker in another town. A bed, a better life and an open route still matter. If the applicant moves, finds housing and works the shift within seven days, the employer pays the premium. The fee stands even if the applicant stays home. The Explorer reports the shift and wages without naming the worker.

**Daily Settlement.** A running world closes the books even when players are away. A local checkpoint can delay the next close. During a calendar jump Commons processes up to the last seven days in order. Older dates receive no extra labour or freight. A bond can still fall due across a skipped date. The current thunderstorm applies only to the current day.

**Read-Only Accounts.** On a hosted economy the register shows your last local positions and terms. Trading, transfers and new filings are suspended. A lost connection or a server restart without the hosted target leaves those restrictions in force. A local Annal world needs its own adapter before trading resumes. During a local checkpoint, the clerk holds death notices and measured insurance losses for settlement. Refresh the register after the checkpoint to review the current balances and request a new receipt.

**Public Reports.** Economy Explorer → Finance shows only visible markets. The register numbers are local to each market. A missing bid or last price appears as a dash. Market capitalisation requires a recorded trade in every issued class. Public Works shows the latest delivery, lender and repayment for a town. Bonds and Loans shows the return at the asking price if the borrower pays in full. Choose Option Chains, Bonds and Loans or All Contracts to compare terms across markets. The promised interest covers the whole term. Funds and Indices shows reported positions. The equity basket requires recent trades for all its shares. You keep your personal portfolio in game.
