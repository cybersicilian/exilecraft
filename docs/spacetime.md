# The world simulation on SpacetimeDB

> **Replaced by Annal (2026-12-10, [annal.md](annal.md), #3163).** Ian's white paper removes SpacetimeDB: a local daemon per world runs the rules, and unattended time is caught up from the ledger and the clock. Everything below stays live until the cut-over (U4, #3168) passes its check; then the databases, reducers, HTTP client and shims are deleted.

Ian, 2026-12-02: "the lore and simulation server shouldn't be a separate server, it should be Spacetime!" Then, on
what goes there: "We can divvy it up with the core sandbox engine? I'm thinking for things like automation, politics,
etc." This replaces `exile-realm-sim`, the separate Java process of realms R4, which was never built.

Status: **the Rust rules, module and an HTTP game link exist on a local server; #1755 is closed; the link is HTTP calls and SQL reads, not the JSON WebSocket row transport it first asked for.** A new world asks for history when the link has an address (#1421), and the calendar passes each season to it (#1423). **One database per server** (Ian, 2026-12-04: "*each* server should have its own set of spacetime dbs, and actually ideally be in one spacetime db", "the dbs should have uuids accordingly"): `libs/exile-sim/new-server.sh GAME_DIR` publishes `exile-<uuid>` on Maincloud under Ian's **tpd-ian** account (identity `c200297534…`), holding that server's worlds' history and their economy ([economy.md](economy.md), #2127) in one module, and sets its gate with a key of the server's own (#1773, Ian's card: a key file per server, `GAME_DIR/exile-sim.key`, or `EXILE_SIM_KEY` in its environment). A launcher instance counts as a server. **From inside the game:** `/exile sim setup` (operators, the console, or the singleplayer host) does the script's work: it publishes the module carried in Exile Core's jar (built from `libs/exile-sim/module` by Core's `simModuleWasm` task, rustup's cargo) as the SpacetimeDB account the host machine is logged in as (`EXILE_SIM_OWNER_TOKEN`, else a sign-in made from the game, else `spacetime login`'s; Maincloud refuses databases to anonymous identities). A machine with none (a rented server) signs in from the command (#2234): the operator gets the clickable sign-in link `spacetime login` would open, good for ten minutes, and the account token comes back to the server alone, kept owner-only in `GAME_DIR/exile-sim.account` beside the key, never in chat or the log; a saved login the account later refuses is forgotten, so the next setup signs in again, sets the gate, writes the key file and config, and links the running server; `/exile sim` shows the link and which worlds' economies have reached the database. The economy's tables for unloaded factory lines (#1757) are in it; the game's hand-over (#2214-#2216, Manifold's `LineHandOff` and Compat's `ManifoldKeeper`) is on main, compiled but not yet played; their goods reaching a town is #2428. The shared `exilecraft-history`/`exilecraft-economy` of the morning of 2026-12-04 were deleted; Maincloud keeps a deleted database's name for its old owner. Epic [#1442](https://github.com/cybersicilian/exilecraft/issues/1442).

## Ian's calls (2026-12-02, question cards)

| Call | Answer |
| --- | --- |
| What lives there | **Divided with the sandbox engine**: automation, politics and the like in SpacetimeDB |
| How the Java rules get in | **Ported to Rust.** SpacetimeDB runs Rust, C#, TypeScript and C++ modules, never Java |
| Where it runs | **Maincloud** |
| Time while nobody plays (2026-12-05, in chat) | **It goes on**: "time should progress (as should seasons) even when players aren't around". Overrules default 1 |

Everything below that he did not say is a default, listed in § Defaults to overrule.

## The division

**One test:** does it need a loaded chunk, or an answer this tick? Then it is the sandbox's. Otherwise it is the
simulation's. It is the same line Manifold already draws between *live* and *measured*
([simulation-engine.md](simulation-engine.md)).

| System | Sandbox (Minecraft, Java) | Simulation (SpacetimeDB, Rust) |
| --- | --- | --- |
| Politics | Court days, petitions, banners, people you can talk to | Holdings, houses, opinion, succession, claims, plots, pacts, titles, the seasonal world turn (realms R1, R1b, R4) |
| War | Sieges near players, as invasions | Wars, and every siege nobody is near (R5) |
| Lore | Ruins, tombs, books and stones placed from the frozen sites | Deep history at world creation, the site ledger, the Chronicle (R7, [lore-generation.md](lore-generation.md)) |
| Stories | Talk, letters, the Journal, atlas pins; the AI calls (the keys stay in the game server's environment) | The director: hooks, casting, questlines, events and letters, ties, the pace ([exile-ai.md](exile-ai.md)) |
| Automation | Live machines: Create, lanes, power grids, anything with a loaded part | Whole factory lines nobody is near, at their measured rates |
| Economy | Markets, coins in hand, Commons' daily step for townsfolk | Trade between towns, caravans off-screen, prices along the roads, each town as one aggregate row (R3) |
| Not moved | Blocks, entities, players, combat, skills, inventories, weather, fluids, worldgen | |

**Who is the authority.** Each side owns its own rows. The simulation owns the off-screen ledger. The game owns the
loaded world and reports **deeds** (a siege fought, an heirloom recovered, a letter answered) that the rules may
accept. This changes R4, where the game server owned everything and the simulator only proposed.

**Automation's edge.** A connected factory line has one owner. The game owns it while any piece of it is in a loaded
chunk. When the last piece unloads, the game hands over its stocks, its measured rates and its power, and the line
becomes a few rows that replay as `LineReplay` does today: input-limited, whole items, no lane positions. Loading any
piece hands it back. Each hand-over carries a number, and a stale one is refused, so a line never runs twice.
Manifold's measured clock stays in the game for the moments the simulation can't be reached.

This is a move for reach, not for speed: 1,000 measured components cost 0.013 ms a tick, 300 years of history 2.0 s
and a live season 1.96 ms (`MeasuredClockTest`, `RealmPerfTest`). What it buys is one ledger in which a
factory's goods, a town's market and a kingdom's war are the same rows, and a game server that keeps less in its 8 GB.

## How it works

- **The module** is Rust in `libs/exile-sim`: a `rules` crate with no SpacetimeDB types (cargo tests, reusable), and a
  thin `module` crate with tables and reducers.
- **One database a server, many worlds in it.** Each server has its own `exile-<uuid>` (history and economy together).
  Every row carries its world's id, and a world belongs to the identity that created it. Reducers check the caller. Tables are private, and views show a caller only its own worlds, so plots stay secret.
  Reducers in one database run one at a time, so none may run long.
- **The game's link** is one service in Exile Core, `ExileServices.sim()`, off until `config/exile_core-sim.toml` names a
  server. There is no Java SDK, so it is `java.net.http`: reducer calls (`POST /v1/database/:name/call/:reducer`) and SQL
  reads of the caller's views (`POST …/sql`). This differs from #1755's requested JSON WebSocket row transport and remains
  to be changed and tested. Its own thread does the asking; a tick only takes in what came back (`SimEvents`).
- **A season is one row**, its events as JSON. The view shows the last season turned, or the ones last asked for
  (`look`, at most 400), so a long Chronicle costs a turn nothing.
- **Each world has its own identity**, made with it. Its token is kept in the world's save, so whoever has the save has
  the world. A copied save holds the same token, so it is not linked until an operator rules on it (#1774, not
  compiled): the save also keeps the folder it was last linked from, and a save opened from another folder while that
  one still holds its own simulation save is a copy. Its log, `/exile sim` and an operator's log-in say so, and
  `/exile sim copy own` starts the copy on a ledger of its own (the original's is never touched), or
  `/exile sim copy original` makes this folder the original. A save moved, renamed or restored over the original
  links as before; a copy taken to another machine can't be told apart.
- **Deeds and turns go through an outbox** saved with the world, each deed with its own id, and stay there until their
  season has come back. The module ignores an id or a turn it has had, so a call whose outcome is unknown is simply sent
  again. A deed it refuses is dropped with a line in the log.
- **The world's clock runs on its own** (Ian, 2026-12-05). The database keeps each world's time at the game's pace,
  20 ticks a real second, whether or not the server is up; the game's heartbeats only move it on (a night slept
  through). The economy runs this way, and so do the realm's seasons on it
  ([#2322](https://github.com/cybersicilian/exilecraft/issues/2322)): Legends sends its economy report and calendar
  once a day (`realm_clock`, the rules crate's `simcore::calendar` port of `Reckoning` and `Ages.turnOn`), the module
  turns a season each time the economy's time crosses one (`seasons.rs`, a reducer of its own per season, one per
  economy tick at most), and `SimClient` listens for the seasons and tells them. A clocked world never goes back: a
  save opened behind it reads its own turn's ledger (or the oldest kept) and takes in the seasons since. A game
  coming back catches up once when its link comes up (Commons `EconomyLink.onLink`, #2364): the overworld's day moves
  forward to the database's time, never back (`CatchUp.dayTime`, unit-tested), as one skip of the day ledger, and the
  round's read brings markets, treasuries and purses down before any day runs here. The season clock takes the same
  jump at once, players online or not (Core `WorldCalendar.skipped`; Serene Seasons' cycle in `compat/sereneseasons`),
  and the calendar counts the whole years in it as one step, so the season outside matches the database's.
- **One town economy** (2026-12-06, #2490 M1). While linked, the database is a town's only economy: Commons reads each
  person's `needs_met`, `wants_met` and `fed` back (`EconomySync.Met`, `TownWants.fromSim`, `Settlement.simFed`) and
  acts the day out. Commons' own spoilage, making and use of goods are the offline fallback and take no new rules;
  a new economy rule goes into `econ::` first.
- **Unreachable is a mode.** While the game can't reach the database, its off-screen world stands still, deeds wait in the outbox, lines near players and the
  measured clock run as they do now, and text falls back to templates. A new world needs the link once, for its history.
- **World creation** sends the lands and seed, and the history runs in short slices behind the progress bar (#1703).
  The sites come back once and are saved with the world, so worldgen never asks again.
- **Backups.** The save records the turn it is at. Opening an older save rewinds the ledger to that turn, kept for the
  last eight turns. An older backup than that is refused with the turn it can go back to.
- **What leaves the machine:** world rows, character ids and deeds. Never account names, chat, IPs or keys.

## The web view

Ian, 2026-12-02: "I would of course like a web view where I can see the simulation layer outside of the game".
[libs/exile-sim/view](../libs/exile-sim/view/README.md), [#1770](https://github.com/cybersicilian/exilecraft/issues/1770), in steps:

1. **Recorded histories**: done. A map and tables through time over the golden histories; no server.
2. **Any season exactly**: the rules crate in Wasm folds the events between snapshots, so the page has no copy of the rules.
3. **A live world**: the same rows the game reads, read-only.
4. **On the real map**: holdings on the world map export ([worldmap.md](worldmap.md)), once real worlds have lands (#1420, #1421).
5. **Factory lines** nobody is near, as one more table (#1757).

A live world is private, and its plots are secret, so reading one needs the owner's grant. The token is never in a URL.

## Cost

Maincloud meters bytes scanned and written, egress and table storage; its "calls" figure is an average over them. The
free plan's monthly credit is about 3 million calls, 12.5 GB out and 1 GB stored, and pauses a database after a week idle; Pro is $25 with about 40 times the credit. One
call every second for a whole month is 2.6 million, so the rule is: **nothing calls per tick**, deeds are batched, and a
line calls only when it changes hands. Since time runs while nobody plays, every world's economy writes a slice every
five seconds around the clock (one scheduled call, about 520,000 a month, whatever the number of worlds); what grows
with the worlds is the rows each slice writes. A database that is never idle is also never paused for idling.

## What the spike found

Measured 2026-12-02 on the dev Mac with SpacetimeDB 2.4.1, standalone on loopback, a Rust module and plain Java
([libs/exile-sim/spike](../libs/exile-sim/spike/README.md), [#1753](https://github.com/cybersicilian/exilecraft/issues/1753)). The
Mac was busy (load average about 30), so times are rough.

| Question | Answer |
| --- | --- |
| May an identity made a moment ago call reducers? | **Yes.** `POST /v1/identity` needs no credentials, and its token calls reducers and subscribes. Singleplayer worlds stand |
| Are worlds kept apart? | **Yes.** A second identity saw no rows and got no pushes; its call on the first one's world was refused (530 and the reducer's own message); a private table can't be subscribed to |
| Does plain Java do? | **Yes**, `java.net.http` plus Gson. A call answers 200, 400 (bad arguments), 404 (no such reducer) or 530 (the reducer refused) |
| What does a subscription send? | `{"Subscribe":{"query_strings":[…],"request_id":1}}` gets `InitialSubscription`, then `TransactionUpdateLight` with `deletes` and `inserts`. A row is a JSON **string**: an object for a table, an array for a view. `v1.json` is accepted; `v2.json` and `v3.json` are not |
| How long may a reducer run? | 27 s passed on standalone, so no limit was met. But **a long reducer holds up every other world**: a turn waited 1.5 s behind one. So history goes in short slices: 120 scheduled ones of about 16 ms each arrived in 2.6 s, the worst turn among them 169 ms |
| How fast is it? | The same Dice work took 27 s in the module and 29 s in the JVM, with the same bits. A turn over HTTP: median 1.8 ms |
| Does `exp` give the same bits? | **Yes**, all 20,000 inputs against `StrictMath.exp`, which is what the Java uses. But **JSON loses doubles**: 1,888 of 20,000 changed on the way in. Doubles travel as bits (`u64`, which JSON carried exactly). The realm records hold none |
| How big may a call be? | 2 MB over HTTP (413 above it); 30 MB passed over the WebSocket. A world is far under: for 300 regions the lands are 97 KB and the state after 300 years 502 KB |
| What does a long chronicle cost? | **A view over all of it slows every turn**: 1.5 ms empty, 11 ms at 6,200 events, 42 ms at 26,300, and 300 years write 13,000 to 51,000. A view of only what the game has not taken in (`fresh_events`, by an index on world and turn) read 2 to 8 ms with 26,000 old events behind it |
| Does a cut link lose anything? | **No.** Restarting the server under a live client: calls failed until it was back, the same token worked, and the deed sent again counted once |

**On Maincloud** (Ian's yes; the same toy, published as `exile-sim-spike`, measured and deleted 2026-12-02):

| Question | Answer |
| --- | --- |
| Does it take the protocol plain Java needs? | **Yes**, `v1.json` (not `v2.json` or `v3.json`). Fresh identities, kept-apart worlds and deeds that count once behave as on the local server |
| How far away is it? | A turn over HTTP: median 99 ms, p95 147 ms, worst 390 ms, and its rows are in hand by the time the call answers. `confirmed=false` is no quicker. So a line loading waits about a tenth of a second for its state, which is why it rests until then |
| How long may a reducer run? | 13 s passed; no limit was met. The same slices as above arrived in 2.7 s, the worst turn among them 345 ms |
| How big may a call be? | 2 MB over HTTP, as locally |
| What does it cost? | **Not known.** A turn's header reports about 3,700 units of energy and a second of work about 8 billion, but Maincloud charges for bytes scanned, written and sent, which the header leaves out, and the real charge shows only on a signed-in dashboard |

Still open: the charge for a played world, read from the dashboard once one is published.

**The module** (2026-12-02, local, [its README](../libs/exile-sim/module/README.md)): 1,200 seasons of history in 7.8 s,
the same events as the Java's golden history; a season 32 ms over HTTP; the ledger after it (224 KB, 298 sites) read in
29 ms. Through the game's own link: the history, a Starfall and a season on reported towns end in the Java's exact
records, a cut link loses nothing, an older save rewinds, and a second identity sees nothing (`SimLiveTest`).

## The sim core

Ian, 2026-12-05: "really improve simulation systems, move more to the sim core." The **sim core** is what every
system in the database shares, whatever its rules: `simcore` in the rules crate (pure, `cargo test`), and the
module's `contract.rs` and `towns.rs`. A new system joins by putting its rules in the crate as a `Stepper`, passing the
harness, and adding a row to the contract; the module only maps rows and schedules it.

| Foundation | What it is now |
| --- | --- |
| **Tick model** | One clock model, `simcore::clock`. A world's time runs at the game's pace, 20 ticks a real second, whether or not the game is there (`Pace::ECONOMY` is unattended, Ian 2026-12-05); a heartbeat only moves it on, never back (`Pace::beat`), so a game back from being off catches up to the world. Catch-up is capped (two days a run). `Pace::FOLLOWING` keeps the old behaviour (frozen a minute after the game goes quiet, a step back past 1,200 ticks jumps) for any system that must follow the game. Systems recur on a `Cadence` (`crossed(from, to)` gives every dawn or season in a stretch once, however it is cut). The economy's clock (`econ_tick`, every 5 s, slices of 100 ticks) runs on it, and the realm's seasons on that (`simcore::calendar::SeasonClock`, #2322) |
| **Determinism** | Rows are now exact: serde_json's `float_roundtrip` is on in both crates. Without it, **195,096 of 2,000,000** floats changed on a trip through a JSON column, so factory fractions, appetites and yields drifted on every 5-second run. A guard test fails on maths whose bits differ between the host and Wasm (`exp`, `ln`, `powf`, trigonometry outside `libm`) and on hidden state (`HashMap`, clocks, thread RNG) anywhere in the rules |
| **Persistence** | `simcore::harness::rows_agree`: a system run in memory and the same system written to rows and read back at every cut end the same, bit for bit. The economy, factory lines and 24 realm seasons pass it |
| **Test harness** | `splits_agree` (one call or many: the same end; the economy passes, factory lines are exact only within a step and are held to the next two), `rows_agree`, `repeatable`, all natively under `cargo test`, with a JSON-path diff on failure. The module's live checks stay in `check.py` (#2327) |
| **Performance** | `a_slice_of_a_big_economy_is_cheap`: 40 towns of 25 people, a day of slices, must stay under 25 ms a slice natively, because a long reducer holds up every other world |
| **The contract** | `simcore::contract`: version 3 (1 still served; 3 is the realm's season clock, #2322), and every system with its driver (game, clock or genesis), cadence, the reducers the game calls and the rows it reads. The module publishes it as the public `sim_contract` row and answers `speak(contract)`; the game's three links (`SimClient`, Commons `EconomyLink`, Compat `ManifoldKeeper`) say it once a link through `libs/exile-rules` `SimContract` and stand their system down with the database's reason when refused; a database without `speak` (HTTP 404, an older module) counts as contract 1 and is served (#2319). Bump `CONTRACT` only when an older game could not follow a change |

### Migration 1: the realm's seasons on the economy's towns (#1845)

A realm season used to turn on the history's stand-in towns, so nothing in a played town reached the realms, while the
same database already ran every Commons town person by person. Now, when the database runs a world's Commons towns,
Legends' `RealmSeasons` sends `{"economy": world name, "lands": {town id: land id}, "near": [town ids]}` instead of an
empty report: the game says only which land each town stands in (`RealmTrade.land`) and which a player is near. The
module reads each town's people, treasury, mood, how well its people were fed and the days its food stores last from
the economy's rows, lays them over each land's seat town (`simcore::realm_towns::overlay`: summed per land, by head
for shares; a land with a Commons town and no realm town gets one), and runs the season as the history does, so lands
without a Commons town keep growing by the history's rules. The economy is the caller's own world of that name (one identity per world, #2320). An economy not in the database
turns on the stand-ins, as before, rather than stall the realm. The other way (#2321; Ian, 2026-12-05: "yes, fully"): what the season did to a
seat falls on that land's economy towns (`realm_towns::losses`, `share`, `pick`; module `towns::bear`): the dead of a
siege fought off-screen or a beast raid, a flood's tenth of the people and quarter of treasury and stores, coin paid
or taken by tithes, loot and tribute, and a sack's whole treasury and stores (a played town stands). The dead come off
`econ_person` by the dice and wait in `econ_gone`, which a push never undoes, until Commons `EconomyLink` buries them
(`TownEvents.died`) and pushes without them. Plague kills realm figures, not townsfolk, in any town, so not here.

### Inventory and migration order

Every system that simulates the world, where it runs, and whether it moves. Moves go in this order: what gains most
(off-screen, world-wide, already pure) and unblocks the next first.

| System | Runs now | Clock | Needs loaded chunks? | Rust | Moves |
| --- | --- | --- | --- | --- | --- |
| Deep history, genesis, Starfall | module (`create_world`, slices) | once | no | yes | done |
| Realm turn (houses, wars, sieges, plots, plague, beasts) | module `turn`, posted by Legends `RealmSeasons` | season | no | yes, golden | **done: on the economy's towns** (#1845); orders from play #2310; losses back done (#2321); on the economy's clock (#2322) |
| Townsfolk work, wages, market, food, caravans | module `econ_tick` (`econ::life`) | slice | no | yes | done |
| Caravans on the road, met by players | rows read by Commons `world/Caravans`; carters near players by Legends `roads/CaravanRoads`; losses back by `econ_lose` | slice (rows), 100 ticks (carters) | the carters | `econ::life::lose` | done (#2212) |
| Unloaded factory lines | module (`factory_hand`/`take`) | slice | no | yes | done; game half on main, played check #2216; sales to towns #2428 |
| Season yield, spoilage | `econ::season` | month | no | yes | done |
| Price level, inflation | module `econ_tick` at each dawn (rules `econ::price_level`), census from Commons `EconomyExport.inflation` | day | no | yes, golden (30 days) | **done** (#2323): the game reads it back (`EconomyLink`), and steps it itself only while unlinked |
| Town tier, mood, needs, migration, arrivals, upkeep fees | Commons `Settlement.step` | day | yes, for a game that sends a census: needs, safety, a grown child's bedroom, migrants and a town's own-ground fee; arrivals stay the game's | `econ::dawn` runs `econ::town`'s day and moves migrants with no body loaded; `econ::keeping` twins the upkeep fees | #2324: on the dawn (module `econ/town_day.rs`, written but not compiled or published); the game reads needs and `econ_move` back and walks the body. Standing between towns (Legends' ties) does not reach the database yet, and outposts are paid in the game |
| Folk lives, family, reeve, relief, the dead, grapevine | Legends day hooks | day | no | no | #2325, after #2324 |
| Town links and trade planning | growth: module `econ_tick` at each dawn (rules `econ::links`, a port of `Transport`); opening: Commons `TownLinks.step` | day | no (paving does) | yes, golden (road and train) | **growth done** (#2326): kind, kind under way and blocks laid are the database's and `EconomyLink` reads them back; opening links (which pairs, length on the globe, realm feeds) stays in the game (#2326) |
| Calendar, season of a place | Core `WorldCalendar`, rules `Reckoning`, `LocalSeason` | day | no | yes, golden | **done for the realm's seasons** (`simcore::calendar`, #2322); `LocalSeason` stays in the game |
| Town pace and tension | Legends `PaceHooks` | 100 ticks | no | no | with #2324 |
| Story director, questlines | libs/exile-rules `story` (unused in play) | on demand | no | the director (`story::plan`), the pace (`story::pace`) and adapting (`story::adapt`), golden; events and letters, ties, delves not yet | #1756 |
| Faction standing, squad payday | Legends, Command | events, daily | no | no | not yet: small, player-facing |
| Via Romana travellers | Legends `RoadsManager` | daily plan, walkers near players | the walkers | no | not yet: the plan could ride with #2326 |
| Weather hazards, pollution emitters, raids, invasions, wanderers, vermin, toll posts, hamlet raising | Core, Legends | ticks | **yes**: they place blocks and entities near players | no | stay in the sandbox; at most their slow ledgers (pollution decay, herd pressure) move |

One identity per world (#2320): Exile Core's `SimSetup.identity()` hands every system of a world the realm's token
(made on first ask, kept in the overworld's save), so the economy and factory lines are owned by the same identity as
the history and the realm finds its economy by key, not by name; an economy pushed under its own identity before that
moves once with `econ_rekey`. Foundations still open: live module checks (#2327), the JSON WebSocket transport (#1755).

## Phases

Riskiest first. The rules crate must reproduce the Java: **the same seed gives the same events**, checked against
fixtures the Java prints, before any Java is deleted.

1. **Spike** (S): done 2026-12-02, § What the spike found. [#1753](https://github.com/cybersicilian/exilecraft/issues/1753)
2. **Realm rules in Rust** (L): done 2026-12-02, [libs/exile-sim/rules](../libs/exile-sim/rules/README.md), from
   6,644 lines of Java. Its README has the golden histories and how to change a rule while the Java is the truth.
   Left in Java on purpose: spelling names, which no event carries. [#1754](https://github.com/cybersicilian/exilecraft/issues/1754)
3. **The module and the link** (L): done (closed), [libs/exile-sim/module](../libs/exile-sim/module/README.md) and
   `rules.sim` in `libs/exile-rules`. #1421 and #1423 build on it. [#1755](https://github.com/cybersicilian/exilecraft/issues/1755)
   Who may make worlds: a server key, done 2026-12-04 ([#1773](https://github.com/cybersicilian/exilecraft/issues/1773)).
   A spec may be 512 KiB (was 64 KiB until 2026-12-06: a full globe's lands are about 159 KB, so every real world was
   refused its history); a database published before then still refuses, until `/exile sim setup` publishes the new module.
4. **Story rules in Rust** (L): about 7,900 lines of Java `story` (76 files, 2026-12-05), last because sessions are still extending it; then the
   Java of both packages goes. Skald ([quest-script.md](quest-script.md), #1722) compiles scripts to Java today: its IR
   JSON runs in the module, and whether it also needs a Rust target is settled here. [#1756](https://github.com/cybersicilian/exilecraft/issues/1756)
   **The director is ported (2026-12-06):** `story` in the rules crate plans as the Java does (leads, arcs, tellings,
   checks, variety, order lines), held to 50 golden plans the Java prints at the realm goldens' snapshots
   (`tests/story.rs`, `StoryGoldenTest`). **The pace too** (`story::pace`, 2026-12-06), held to 24 seeded years of
   calls the Java's `Pacing` printed (`tests/pace.rs`, `PaceGoldenTest`), and adapting open questlines (`story::adapt`,
   #2432), held to the Java's adaptations at the same cuts. **Ties and renown too** (`story::ties`, #2433,
   2026-12-09: `Bonds`, `Renown`, `Epithet`), held to the Java's ties at the same cuts (`tests/ties.rs`). **And they
   run in the module** (#2437, 2026-12-09): `story_plan` plans over a world's own seasons, `story_told`, `story_end`
   and `story_reply` keep each character's memory, ties and renown, `story_pace` keeps each place's tension, read
   back through `my_story_plans`, `my_story_ties`, `my_story_tensions` (the `story` system in the contract). Left, each
   its own issue: events and letters with the finders that read ties, `Rivalries`, `Passings`, `Echoes` (#2434, after
   #1698), delves and the facts' wording (#2435), Skald's IR interpreter (#2436), moving Legends, Wilderness and Core
   off the Java, which is where the game first calls these (#2438), and deleting it (#2439).
5. **Automation** (M): line hand-over, rates and stocks as rows, trade reading them. [#1757](https://github.com/cybersicilian/exilecraft/issues/1757)
   The database half is done (2026-12-04): the rules crate's `factory` (Manifold's `LineReplay` over a whole line) and
   `factory_hand` / `factory_take` in the economy module, run with each world's clock and shown on the economy page.
   The game half, Manifold measuring a line and handing it over, is on main (da367636, compiled, not booted); the
   played checks are on #2216, and the goods reaching a town's market are #2428.
6. **The sim core** (M): done 2026-12-05, § The sim core: one clock model, exact rows, the harness, the published
   contract, and the realm on the economy's towns (#1845). The rest move in the order of § Inventory and migration order.

Until phase 4, the Java rules are the truth, and work on them goes on as before.

## Defaults to overrule

1. ~~The game's clock drives the simulation.~~ **Overruled 2026-12-05:** time and seasons go on while nobody plays
   (§ Ian's calls). The economy runs unattended, and the realm's seasons turn on its clock (#2322).
2. Politics and lore move first, automation last, because the in-game measured clock works and costs almost nothing.
3. Commons' daily step for townsfolk stays in the game; only a town's aggregate goes up.
4. Singleplayer and dev worlds get their own identity in the same database. GameTests run without the link.
5. A new world that can't reach Maincloud waits and says so, rather than being made without a past.
6. Nothing is published to Maincloud until Ian says so, each time.
7. A world's token is kept in its save, not on the machine, so a world moved to another computer keeps its history.
8. The web view is Ian's: it shows everything, plots included, so players get no access to it.
