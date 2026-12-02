# The world simulation on SpacetimeDB

Ian, 2026-12-02: "the lore and simulation server shouldn't be a separate server, it should be Spacetime!" Then, on
what goes there: "We can divvy it up with the core sandbox engine? I'm thinking for things like automation, politics,
etc." This replaces `exile-realm-sim`, the separate Java process of realms R4, which was never built.

Status: **planned; nothing built.** Epic [#1442](https://github.com/cybersicilian/exilecraft/issues/1442).

## Ian's calls (2026-12-02, question cards)

| Call | Answer |
| --- | --- |
| What lives there | **Divided with the sandbox engine**: automation, politics and the like in SpacetimeDB |
| How the Java rules get in | **Ported to Rust.** SpacetimeDB runs Rust, C#, TypeScript and C++ modules, never Java |
| Where it runs | **Maincloud** |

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
- **One database, many worlds.** Every row carries its world's id, and a world belongs to the identity that created it.
  Reducers check the caller. Tables are private, and views show a caller only its own worlds, so plots stay secret.
- **The game's link** is one service in Exile Core, `ExileServices.sim()`. There is no Java SDK, so it is
  `java.net.http`: reducer calls over HTTP (`POST /v1/database/:name/call/:reducer`), rows over the `v1.json` WebSocket.
  It never runs on a tick, and waits on nothing.
- **Deeds go through an outbox** saved with the world, each with its own id. The module ignores an id it has seen, so a
  call whose outcome is unknown is simply sent again.
- **The game's calendar is the clock.** The module advances a world only to the day the game reports. Nothing happens
  while the server is off, and nothing ticks, which is also what keeps Maincloud cheap.
- **Unreachable is a mode.** The off-screen world stands still, deeds wait in the outbox, lines near players and the
  measured clock run as they do now, and text falls back to templates. A new world needs the link once, for its history.
- **World creation** sends the lands and seed, and the history runs in slices of years behind the progress bar (#1703).
  The sites come back once and are saved with the world, so worldgen never asks again.
- **Backups.** The save records the turn it is at. Opening an older save rewinds the ledger to that turn, kept for the
  last eight turns. An older backup than that is refused with the turn it can go back to.
- **What leaves the machine:** world rows, character ids and deeds. Never account names, chat, IPs or keys.

## Cost

Maincloud meters reducer calls, egress and table storage. The free plan's monthly credit is about 3 million calls,
12.5 GB out and 1 GB stored, and pauses a database after a week idle; Pro is $25 with about 40 times the credit. One
call every second for a whole month is 2.6 million, so the rule is: **nothing calls per tick**, deeds are batched, and a
line calls only when it changes hands.

## Checked, and not

Checked 2026-12-02: module languages (CLI 2.4.1 and the docs); HTTP reducer calls; the JSON WebSocket protocol's name;
`POST /v1/identity` gives a new identity and token; private tables and views; scheduled reducers; no network, files or
shared state in a reducer; Maincloud's prices.

Not checked, so the spike does: whether a fresh identity's token may call reducers (singleplayer worlds rest on it); the
JSON messages a subscription sends; the longest a reducer may run (a history slice rests on it); the round trip to
Maincloud; `Math.exp` giving the same bits in Rust (used twice).

## Phases

Riskiest first. The rules crate must reproduce the Java: **the same seed gives the same events**, checked against
fixtures the Java prints, before any Java is deleted.

1. **Spike** (S): a toy module on a local `spacetime start`, called and subscribed to from plain Java; answers § Checked,
   and not. Needs rustup for the `wasm32-unknown-unknown` target (Homebrew's Rust has no Wasm). [#1753](https://github.com/cybersicilian/exilecraft/issues/1753)
2. **Realm rules in Rust** (L): 6,644 lines of Java `realm`, with golden fixtures. [#1754](https://github.com/cybersicilian/exilecraft/issues/1754)
3. **The module and the link** (L): tables, worlds, the turn, history in slices, `ExileServices.sim()`, outbox, rewind.
   #1421 and #1423 build on this. [#1755](https://github.com/cybersicilian/exilecraft/issues/1755)
4. **Story rules in Rust** (L): 3,833 lines of Java `story`, last because sessions are still extending it; then the
   Java of both packages goes. Skald ([quest-script.md](quest-script.md), #1722) compiles scripts to Java today: its IR
   JSON runs in the module, and whether it also needs a Rust target is settled here. [#1756](https://github.com/cybersicilian/exilecraft/issues/1756)
5. **Automation** (M): line hand-over, rates and stocks as rows, trade reading them. [#1757](https://github.com/cybersicilian/exilecraft/issues/1757)

Until phase 4, the Java rules are the truth, and work on them goes on as before.

## Defaults to overrule

1. The game's clock drives the simulation. The other way is real time: kingdoms and factories go on while the server
   is off, at more cost and with more to catch up on.
2. Politics and lore move first, automation last, because the in-game measured clock works and costs almost nothing.
3. Commons' daily step for townsfolk stays in the game; only a town's aggregate goes up.
4. Singleplayer and dev worlds get their own identity in the same database. GameTests run without the link.
5. A new world that can't reach Maincloud waits and says so, rather than being made without a past.
6. Nothing is published to Maincloud until Ian says so; the spike runs locally.
