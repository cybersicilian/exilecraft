# Lane: Realms, the CK3 layer and factions

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/realms.md](../inventory/realms.md) (generated).
Design docs: `docs/plans/ck3-layer.md`, `docs/plans/realm-politics-deepening.md`, `docs/realms.md`, `docs/factions.md`,
`docs/progression/design-calls-realms.md`, `docs/spacetime.md` (the Rust port). Brief written 2026-12-07 from the code
and issues; anything marked *unverified* is inferred.

## Read this first: the Spacetime move

#2438 (Spacetime 4g) moves every Legends `realm/*` file onto `ExileServices.sim()`: `toll/*`, `RealmCourts` and
`RealmTrade`, plus `delve`, `raids`, `pace` and `roads/MerchantRules`, all off `exile.rules.realm` and `.story`.
#2439 (4h) then **deletes the Java `realm` and `story` packages**. So:

- A new turn rule is written in **Java and Rust together**, with the goldens rewritten (`EXILE_GOLDEN=write` per `GoldenHistoryTest`, then `cargo test` in `libs/exile-sim/rules`).
- Legends glue stays thin and goes through `SimService`.
- `rules/realm/trade/TradeLaw` and `TollPost` exist only in Java (there is no Rust `realm/trade`). They need a Rust home or a move to a package that survives before 4h. **Nobody has planned this yet**: it is open question Q-R4 in the master plan.
- The faction order lines (#2113-#2119) live in `story/Orders`, which is going to Rust. They wait on #2111 (OrderBeats).

## State today

| Piece | Where | State |
|---|---|---|
| Pure rules (the truth until #1756) | `libs/exile-rules/.../rules/realm/**`, about 100 files: `WorldTurn`, `step/*` (17 steps, `Court` last), `model/*` (`House`, `Person`, `Seat`, `CompanyHouse`, `Claim`, `Plot`, `Pact`, `War`, `PendingSiege`), `world/*` (`WorldView`, `CompanyView`, `PlayerOrder`, `SiegeOutcome`), `trade/TradeLaw`, `trade/TollPost`, `codec/RealmCodec`, `RealmVersion` | Compiled, JUnit (`RealmPlayersTest`, `RealmTradeTest`, `TollPostTest`, `GoldenHistoryTest`, `Invariants`, …) |
| Rust port | `libs/exile-sim/rules/src/realm/**` | Matches Java event by event through the golden fixtures (incl. `court_40`); no `realm/trade` |
| Game glue | Legends `realm/`: `RealmSeasons` (posts each season, tells events to the Chronicle), `RealmCompanies` (#2309, bd14206a: **not compiled, never booted**), `RealmCourts` (`Courts.Provider`), `RealmTrade`, `RealmRoads`, `RealmBorders`, `RealmRumours`, `RealmHamlets`, `RealmCommand` (`/legends realm`, `/legends realm turn`); `realm/toll/*` | Toll posts compiled, not booted; `TollGameTest` not clean (#1995) |
| Commons seam | Commons `world/TownRealms` (a 22-line hook; `RealmRoads` installs it) | — |
| Factions | Legends `factions/`: `Faction`, `Factions`, `FactionStandings` (per town), `Envoys`, `Delvers`, `Enlistment`, `CommandUnits`; data `legends/factions/*.json` (peoples plus `hollowed.json`) | **No Crown, Starwatch or Vigil files, no per-character standing** (#2112 unbuilt). Legends GameTests: 19 of 53 fail (#1995), because the factions' member mods are not on the dev run's classpath |
| Not wired | No caller of `SimService.deed(PlayerOrder)` or `deed(SiegeOutcome)` in any mod | Orders from play (#2310) and siege results going back to the sim are unbuilt |
| Parked | Court docket and council (#1927) | A patch in the issue's comments only; never compiled |

## Open issues in order

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #2309 | Boot check: companies reach the turn (needs build, module republish, a two-character boot) | M | Ian's build and publish | verify |
| 2 | #1995 | Legends GameTests: put the faction mods on the classpath or make those tests optional; fix `InvasionLeader`'s static bar | M | none | verify/code |
| 3 | #2310 | Orders from play: a map table or letters send DECLARE, FABRICATE, SCHEME, STEAL, MARRY, GRANT, REFUSE through `sim().deed` | L | #2309, #1698 letters | code |
| 4 | #2312 | NPC houses forge claims | S | turn rule + goldens | code |
| 5 | #2317 | A player house's succession law and heir; deleted characters retire | S | turn | code |
| 6 | #2311 | Titles by grant and fealty (a SWEAR order) | M | turn | code |
| 7 | #2313 | NPC houses court players | M | turn + sandbox | code |
| 8 | #2314 | Opinion between people. Ian's 2026-12-05 card says "build it"; its pieces are `Regard` and `Forecast` in #1927's patch | L | turn | code |
| 9 | #2315, #2316 | More schemes; plot strikes played in the world (after #2310) | M each | #2310 for #2316 | code |
| 10 | #1915, #1916, #1917, #1918, #1920 | Coin into power, trade pacts, tributaries, gifts and envoys, off-screen trade. Flatten any two that are ready at once | M-L each | turn | code |
| 11 | #1919 | Player house deals with NPC houses (#1849 and #1845 are closed, so only #2310 and #2311 remain) | L | #2310, #2311 | code |
| 12 | #2240 | Campaign seasons | M | turn | code |
| 13 | #2318 | The Ledger's Realm pages | M | #2309 | code (client check) |
| 14 | #1420, #1428, #1848, #1562 | Irregular regions, banners, borders; the Archive; house banner on cloaks and nameplates; history tuning | L, L, M, S | — | code |
| 15 | #2112 → #2113, #2115, #2117, #2119 → #2266 | Core factions as data (the base), then order lines (wait on #2111 and the story move), then the Grand Aester (waits on the terraced layout #2264 and template sites) | M-L | see text | code |
| 16 | #1927 | Council and court days | L | Ian's five court questions | Ian |
| 17 | #1418 | The epic; close it last | — | all | — |

## Sub-lanes that can run at once

| Sub-lane | Owns | Issues | Note |
|---|---|---|---|
| **R-A Turn rules** | `libs/exile-rules/.../realm/{step,model,calc,world}`, `libs/exile-sim/rules/src/realm/**`, goldens, `RealmVersion` | #2312, #2317, #2311, #2313, #2314, #1915-#1920, #2240 | **One session at a time**: every slice rewrites the goldens |
| **R-B Game glue and UI** | Legends `realm/RealmSeasons`, `RealmCompanies`, `RealmCommand`, a new map table, Ledger Realm pages | #2309, #2310, #2318, #1848 | — |
| **R-C Factions** | Legends `factions/**`, `legends/factions/*.json` | #2112, #1995's faction half | — |

Contracts not to change alone: `SimService` (Report, EconomyReport, deed), `WorldView`, `CompanyView`,
`PlayerOrder.Kind`, `RealmCodec`, the module's `sim.rs` `Report`, `Courts.Provider`, `TownRealms`, `TownTrade.Law`.

## Seams

- **Towns and Commons**: `SettlementData.Town.charteredBy`, `Settlement.SIMULATED`, `world/TownRealms`, `world/TownLinks` (realm roads join a realm's towns whatever the distance), `economy/trade/TownTrade` (`setLaw`; also used by `CoachFares` and `Coaches`), `law/Courts`.
- **Generated settlements (7914b780)**: a town founded at worldgen-load time is an ordinary Commons town. *Unverified*: whether `RealmTrade.land`/`RealmHamlets` give it to a realm after the history has run. Check it during #2697.
- **Sim**: `libs/exile-rules/.../sim/SimService`, `SimClient`; `libs/exile-sim/module/src/sim.rs` (`Act::SiegeOutcome`, `on_economy`). Related sim issues: #2321 (realm losses reach towns), #2322 (season clock).
- **Defence**: `RealmSeasons.NEAR` marks towns near a player so their sieges can be fought on screen (#1910). No mod sends `SiegeOutcome` back (*unverified* whether raids do it under another name).
- **Economy**: Legends `roads/MerchantRules`, `MerchantCircuits`, `RealmTrade.land`.

## Ian's open calls

- #1927's five court questions: who answers at court; does the turn wait for the players; what NPC plots may hit; leverage both ways; a fifth office.
- #2309's stand-in: should character creation ask for sex instead of reading build as sex?
- #2314: still wait for Ian, or go on his card's "build it"? Default: build it.
- Where `TradeLaw` and `TollPost` go before #2439.

## Gotchas

- A change to state, events, `Tuning` or order kinds breaks the Java and the Rust at once. Rewrite the goldens, then run `cargo test`.
- Keep trade constants out of `Tuning`, because `Tuning` is in every golden.
- A season run on stand-in towns reports **no** companies.
- "Compiled" in the docs often means written. Expect compile breaks from concurrent commits (see f2920533).
