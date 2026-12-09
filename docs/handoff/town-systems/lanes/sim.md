# Lane: Simulation core, SpacetimeDB and Exile AI's story

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/sim.md](../inventory/sim.md) (generated).
Design docs: `docs/spacetime.md`, `docs/exile-ai.md`, `docs/lore-generation.md`,
`docs/handoff/open-issues-by-area/03-simulation-spacetimedb-lore-story-97.md`, `libs/exile-sim/rules/README.md`.
Brief written 2026-12-07; *unverified* marks inference.

## State today

**Built and `cargo test`ed (Rust):**

- `libs/exile-sim/rules`: the realm (`realm/`, golden histories), the economy (`econ/life.rs`, `season.rs`, `trade.rs`, `steps.rs`), the factory (`factory*.rs`), `simcore/` (`clock`, `contract`, `harness`, `realm_towns`).
- The story director is ported to `story/` (`plan`, `pace`, `adapt`) and held to the Java goldens in `tests/{story,pace,adapt}.rs`, fixtures in `tests/fixtures/story/`.

**The module:** `libs/exile-sim/module`, reducers `speak set_gate admit create_world run_slice open do_deed turn look
factory_hand factory_take econ_push econ_beat econ_sync econ_lose econ_forget econ_tick`, sources
`src/{lib,sim,rows,towns,contract}.rs`, `src/econ/{clock,factory,rows,seed,snap}.rs`. It ran on a local SpacetimeDB
(`check.py`, `SimLiveTest`). Each server publishes it to Maincloud as `exile-<uuid>`.

| Runs in the database | Runs in the game |
|---|---|
| Genesis and history; the realm turn (still posted by the game); the economy (`econ_tick` every 5 s, unattended); unloaded factory lines | The calendar and the realm season trigger (Legends `realm/RealmSeasons`); the price level (Commons `WorldEconomy` via `DailyTick.economyDay`); town tier, mood, migration (`Settlement.step`); town links (`TownLinks.step`); the Legends folk, family, reeve, relief and dead hooks; the Java `exile.rules.story` package (58 files plus `delve` and `facts`), the truth until Spacetime 4 is done |

**The link (Java):** `libs/exile-rules/.../sim/{SimClient,SpacetimeLink,SimService,SimWire,Prehistory,SpacetimeLogin}`,
Core `exile_core/sim/{SimSetup,SimCommand,SimData,SimEvents}`, Commons `world/EconomyLink`, `EconomySync`.

**Exile AI** (docs/exile-ai.md) is planned only: #1656, #1660 and the rest are unbuilt.

**Not compiled:** 41c9e5ec (`TownWants.fromSim`, `Settlement.simFed`, `EconomyLink.onLink` catch-up; #2208, #2364)
and 2e33fa20 (real work blanks the trade in `seed.rs`).

## Open issues in order

**Sim-core foundations** (the migration chain #2319-#2327 and #2364):

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #2319 | The game calls `speak(2)` when it links (`SimClient`, `EconomyLink`, `ManifoldKeeper`); FakeLedger case | S | none | code |
| 2 | #2320 | One identity per world, Core owns the token; drop the name fallback in `towns::held` | M | none | code |
| 3 | #2327 | `check.py` checks `speak`, `sim_contract` and an economy-backed turn | S | #2319 | code/verify |
| 4 | #2364 | Calendar catch-up on link (code landed, uncompiled) | S | Ian's build | verify |
| 5 | #2322 | Season clock in the database (port `Reckoning`/`turnOn` to `simcore`), contract 3 | M | #2320 | code |
| 6 | #2321 | Realm losses reach the economy's rows. Ian answered "yes, fully" (2026-12-05); the inventory's "ian" kind is stale | M | none (#1845 closed) | code |
| 7 | #2323 | Price level into `econ` dawn | M | — | code |
| 8 | #2324 | Town day (tier, mood, needs, migration) in the database. Coordinate with the settlements and folk lanes | L | #2323 | code |
| 9 | #2325 | Folk, family, reeve, relief and dead as `Stepper`s, one issue per hook | L | #2324 | code |
| 10 | #2326 | Link planning in the database. Coordinate with the travel lane (#1462) | M | — | code |
| 11 | #2428 | Factory output sells to the town's market (`sells` in the `factory_hand` JSON is a design default). #2216 is closed, so it is unblocked | M | none | code |

**Spacetime 4 (#1756), in this order:** #2433 4b ties and renown (M) → #2435 4d delves and facts wording (L; first
settle whether the module needs the wording) → #2436 4e Skald IR interpreter (M-L, pairs with #1970) → #2434 4c
events and letters (M-L, **waits on #1698**) → #2437 4f module reducer, tables and view (M) → #2438 4g move Legends,
Wilderness and Core off the Java packages (L, split by mod) → #2439 4h delete the Java packages (S, last).

**The rest:** #1774 copied save (M); #2234 in-game login (S-M); #1770 live web view (M); #2242 harvests and famines with
Java and Rust goldens (M). Exile AI: #1656, then #1660 (it says it waits on #1655; check its state), #1698, #1699,
#1721, #1662, #1664, #1716, #1732, #1847, #2111, #2121, #2683. Delves: #2329, #2346, #2328, #2391, #2344 (waits on
#1572); #1634 waits on #1633. Epics: #175, #1442, #1649. Ian's: #1665, #1722.

## Sub-lanes

| Sub-lane | Owns | Issues |
|---|---|---|
| **M-A Rust story port** | `libs/exile-sim/rules/src/story/`, `rules/tests/*.rs`, `rules/tests/fixtures/story/`, the Java golden printers under `libs/exile-rules/src/test/java/.../story/` | #2433, #2435, #2436, then #2434 |
| **M-B Link and contract plumbing** | `libs/exile-rules/.../sim/*`, Core `exile_core/sim/*`, `module/src/{lib,contract,towns,sim}.rs`, `rules/src/simcore/{contract,clock}.rs`, `check.py` | #2319, #2320, #2327, #2322, #2364, #1774, #2234 |
| **M-C Economy-side migrations** | `rules/src/econ/*`, `rules/src/simcore/realm_towns.rs`, `module/src/econ/*`, Commons `economy/WorldEconomy` | #2323, #2321, #2428, then #2324-#2326 |
| **M-D Exile AI** (after M-B's contract settles) | new code per docs/exile-ai.md | #1656, #1660, … |

Contracts not to change alone: `simcore::contract` (`CONTRACT` = 2, `OLDEST` = 1, `SYSTEMS`); the snapshot and delta
JSON between `EconomySync`/`EconomyView` and `module/src/econ/{snap,seed}.rs`; the `econ_*` and `factory_*` table
schemas (regenerate `libs/exile-sim/economy/web/src/module_bindings/` and the committed `view/js/economy-live.js`
together); the curve fixture `libs/exile-rules/src/test/resources/economy/curves.txt`; `EconomyLink.java` (#2319,
#2320, #2323 and #2364 all touch it, so take them in order).

## Seams

- **Town day**: Commons `world/DailyTick.runDay` → `town/Settlement.step`; `TownEvents.dayStepped` → Legends `folk/FolkHooks`, `family/FamilyHooks`, `reeve/ReeveHooks`, `relief/ReliefHooks`, `dead/DeadHooks`; `Settlement.SIMULATED`; `TownWants.fromSim`; `Settlement.simFed`.
- **Settlement data**: `SettlementData.Town` (`marketHall`, …); `SettlementData.stepLinks` → `TownLinks.step`/`TownTrade`.
- **Generated settlements (7914b780)**: Command `role/growth/SettlementFounding` founds a Commons town on the **first load of its start chunk**, at most 2 a tick, via `CommonsTowns.townFor`/`settle`. *Unverified*: such a town reaches the economy database on the next `EconomyLink` round, and gets realm land only once `RealmTrade.land` maps it. Check both in #2697.
- **Realms**: Legends `realm/RealmSeasons` (it filters SIMULATED overworld towns), `realm/RealmTrade.land(server, town)`; module `towns.rs`; rules `simcore::realm_towns::overlay`. #2438 lists the Legends realm users (RealmData, RealmHistory, RealmHamlets, toll/*), Wilderness `geo/*`, Core `api/LandSurveyor`.
- **Defence**: `raids/RaidDirector`, `RaidManager`, `InvasionManager` and `pace/TownPace` read the Java realm and story packages synchronously. They must keep working offline (#2438), and #2321's losses will reach them.
- **Real work (districts)**: `role/work/TradeStations` and `RealWork` → `realWork` in the snapshot → `seed.rs` blanks that person's trade.
- **Factory**: Manifold `LineHandOff`, compat `ManifoldKeeper`; #2428 proposes `tradingpost.MarketHallPost`.

## Ian's open calls

- #1665: the DF yardstick. #1722 and #1971: Skald and its laws review.
- **Every Maincloud publish needs his yes** (default 6).
- #2428: whether the sale default (selling set at hand-over) is his call.
- #2435: whether the wording stays in the game.
- The cost on a played world, once read from the dashboard.
- Whether the HTTP transport replaces the JSON WebSocket #1755 asked for.

## Gotchas

- **Databases**: one `exile-<uuid>` per server, under the tpd-ian identity. `libs/exile-sim/new-server.sh GAME_DIR` publishes it and sets a key gate (`GAME_DIR/exile-sim.key`, `config/exile_core-sim.toml`); re-running updates in place. **Do not publish without Ian's yes.** Deleted database names stay reserved for their old owner.
- **Spec cap** 512 KiB since 2026-12-06: a database published before then refuses real worlds' history until republished. HTTP calls are capped at 2 MB.
- **Reducers**: a long one stalls every world. Keep slices under about 25 ms (a test guards it); nothing may be called per tick.
- **Determinism**: `float_roundtrip` is on; no `HashMap` or host-dependent maths (a guard test checks); doubles travel as bits.
- **Story ports**: goldens come from Java compiled with plain `javac`, not Gradle (rules README). Rust files stay under 600 lines.
- **Stale paths**: #2206 and #2208 say `libs/exile-sim/economy` is the module. It is not: the economy is `module/src/econ`; `economy/` holds the README, `local.sh` and the web link.
