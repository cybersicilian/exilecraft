# System: towns, townsfolk, economy and realms

Lane doc for the 2026-12-11 "every system to 100%" push. Plan rows: `docs/progression/plan-100.csv`, Kind=System,
Item "Towns, townsfolk, economy and realms" (45% when the push began).

## What the system is

- **Towns** (Exile Commons): vanilla villages and founded hamlets are Commons settlements with tiers, a market, beds,
  rooms, a watch, links and roads to other towns, and travelling merchants and caravans
  ([townsfolk-and-merchants.md](../townsfolk-and-merchants.md)).
- **Townsfolk** (Commons residents, Legends `folk/`): a day, traits, memories, gossip, families, funerals.
- **Economy** ([economy.md](../economy.md)): needs, demand curves, prices, purses and trade, run for the player's
  towns in the economy database (`libs/exile-sim/economy`, rules crate `econ::`), loaded or not.
- **Realms** ([realms.md](../realms.md), epic #1418): holdings on world regions, the world turn, rumours, off-screen
  trade between far towns (`econ::far`), and the CK3 layer (plans/ck3-layer.md).

Not this lane: townsfolk talk and shops (#3290), home towns, Annal (libs/annal, epic #3163), languages and voices
(#2277, #2278), cutscenes, bosses.

## 100% means

| # | Outcome | Status |
|---|---------|--------|
| 1 | Towns, townsfolk day, market, beds and the merchant circuit are in code and seen working in a boot | Code on main, uncompiled pieces from #1181. Waits on Ian's build: #3280 (GameTests and by-eye checks), #3091 (Lens tour) |
| 2 | One authority for town, economy and realm state; the Java realm rules retired | Annal decision 17 already leans: the Rust rules and the economy database are the authority. Code work is the Annal thread's (#3182, epic #3163); module golden drift #3140 is the sim thread's. Ian's call row kept open until #3182 lands |
| 3 | Townsfolk age, become elders, die of age and leave an heir (Ian decided 2026-12-02 on #1898) | Code landed 2026-12-11, uncompiled (see commit for #1898); the seeded 300-day town test is #3329; seen in play waits on Ian's build |
| 4 | Far towns trade off-screen and a far famine reaches the player as a rumour | Trade landed (003cff3b, #1920). Far-famine rumour waits on the Annal cut-over (U4, #3168): the SpacetimeDB views it would read are deleted then; plan in a #1920 comment |
| 5 | A player trades with a town while away (Salepoint) | Antigravity's (#3283) |
| 5b | The Deep Trader sells a canary cage the mine air hears (#3279) | Done in code, add352de (closed); GameTest and look in #3280 |
| 6 | Realm layer cut line: what of the CK3 layer (schemes, diplomacy, court: #2311-#2316, #1915-#1919, #1927) ships for 1.0 | Ian's call (row #1418). No lean in DESIGN-CALLS.md; left for Ian |
| 7 | Ledger settlement sites name their Commons town (#3123) | Blocked on #3182: it edits `realm/model/Site.java`, one of the Java realm rules being retired; do it in the Rust ledger after the cut-over |
| 8 | Art: Rhev Boul's own model (#2274) | Art, after Dec 15 |
| 9 | Docs current: economy.md, realms.md, this file | Kept current by this lane |

The last 20% of every coded outcome is Ian's build: compiled and seen in a game.

## Status, 2026-12-11 (end of the lane's first pass)

About 48% (from 45%): ageing and the canary cage are written, nothing new compiled or seen. Left, by who:
Ian's build (#3280, #3091, #3329), Ian's calls (rows #1418 cut line; #3182 leans to Annal already),
the Annal thread (#3182, #3168, then #1920's rumour and #3123), Antigravity (#3283, #2310, #1880), art (#2274).
Not this lane: #3339 and #3340 (village growth thread), #3290 (townsfolk talk and shops).
