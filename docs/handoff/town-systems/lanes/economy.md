# Lane: Economy, trade, shops and merchants

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/economy.md](../inventory/economy.md) (generated).
Design docs: `docs/economy.md`, `docs/townsfolk-and-merchants.md` (Shopkeepers, Travelling merchants, Caravans),
`docs/plans/town-npc-life.md`. Brief written 2026-12-07; *unverified* marks inference.

## State today

Built and unit-tested, mostly unseen in a world (#2131 is the world check):

| Piece | Where |
|---|---|
| Demand and prices | `libs/exile-rules` `economy/` (Appetites, DemandCurve, PriceCurve, Households) |
| Town economy | Commons `economy/` (TownWants, ShopLots, Market, PriceLevel, WorldEconomy, `trade/TownTrade`, `trade/RegionalStaples`, which nothing calls yet: #1459) |
| Town trade surfaces | Commons `world/` (TownShop, MarketStallBlock, TradePost the Export Post, Caravans, TownLinks, EconomyLink/EconomySync, EconomyExport) |
| Merchants | Legends `roads/` (Merchant, MerchantRules, MerchantCircuits up to 64 merchants, CaravanRoads carters with `econ_lose`); Legends `emporium/` (Rhev Boul, `EmporiumRulesTest`); Core `shop/MerchantCoins` and the merchant mixins |
| Millénaire trade and errands (#2508, #2514 closed) | `TownShop.CounterParty` (donations), Core `ask/Asks`, Commons `TownErrands`, `CounterTrade` |
| Bead money | `garnet_bead` registered in `CommonsRegistries`: #1523 partly landed (*unverified* how far) |

**While linked, the database is the truth**: people's work, wages, market, food and caravans run in `econ::life`
(Rust). Commons only acts them out: `SIMULATED` towns stop making and buying locally, and Commons' own spoilage, making
and use run only as the offline fallback. So a new economy rule goes into Rust `econ::` first.

## Open issues in order

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #2208 | Mood from the sim (code landed in 41c9e5ec, uncompiled) | S | Ian's build | verify/close |
| 2 | #1801 | Mood not moving shop prices. **Fixed in code** (checked 2026-12-07): `TownShop` applies mood or regard to every offer's markup (around line 124). Left: `TownShopGameTest` | S | Ian's build | verify |
| 3 | #2124 | Wants in talk | S | none | code |
| 4 | #2128 | Species baskets | S | `Townsperson.species` on main (check) | code |
| 5 | #2123 | Market board | M | none | code |
| 6 | #2125 | Price slips | M | #2123 | code |
| 7 | #1523 | Gem beads (partly done): verify the rest | M | — | verify/code |
| 8 | #26 | Counter trading and Ledger refusals | M | — | code |
| 9 | #619 | Coins for structure traders, and wine | S-M | — | code |
| 10 | #549, #1823 | Scribe | S each | — | code |
| 11 | #2206 | Terrain travel time; changes `econ_road` (a contract) | M | #1462 | code |
| 12 | #2280 | Barter and haggling (the haggle #2126 folded in; *unverified*) | L | #2277, #2278 | code |
| 13 | #2281 | Shops by place, imports, moving stock, keepers with character | L | #1459, #2277 | code |
| 14 | #2274, #2276 | Emporium art | S | — | art |

## Sub-lanes

| Sub-lane | Owns | Issues |
|---|---|---|
| **E-A Market surfaces** | Commons `world/TownShop`, `MarketStallBlock`, `TownTalk`, `economy/ShopLots`, a new board block, the Core Ledger Plan page | #1801, #2123, #2125, #2124, #26 |
| **E-B Demand and data** | `economy/TownWants` traits, `CommonsRegistries`/`Coins`, data JSON, `tools/textures/coins.py` | #2128, #1523, #619, #549, #1823 |
| **E-C Merchants and character** | Legends `roads/Merchant*`, `emporium/*` (must not touch `TownShop` without E-A) | #2280, #2281, #2274, #2276 |

Shared contracts: the `ShopLots` pricing path (price × mood × goodwill × hygiene); the appetites JSON schema; the
snapshot shape to `econ/snap.rs` (coordinate with the sim lane's M-C); `curves.txt`.

## Seams

- **Towns**: `Settlement.target`, `useGoods`; `SettlementData.Town.marketHall`, `MarketHalls`; `DayPlan.Phase.MARKET`, `FolkDay`.
- **Travel**: `TownLinks` and `TownTrade` (planning moves to the database with #2326).
- **Realms**: tolls through `exile.rules.realm.trade.TradeLaw`/`TollPost`; `MerchantRules` uses the realm package, so #2438 affects it.
- **Generated settlements (7914b780)**: a generated town's first settlers take the trades in its buildings' `trades()` (`SettlementFounding`), and it prices like any Commons town once founded.
- **Folk**: #2280 and #2281 are steps 3 of the folk lane's #2282 order (tongues → voices → trades and shops → requests).

## Ian's open calls (from docs/plans/town-npc-life.md)

- Should some remote towns speak no common at all?
- May locals refuse service to a player who speaks only common, or only charge more?

## Gotchas

- No chat text and no flat menus (the diegetic rule): boards and slips stand in the world.
- GameTests run without the link (offline fallback paths).
- Several recent commits say "Not compiled".
