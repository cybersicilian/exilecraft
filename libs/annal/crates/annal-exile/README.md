# Local realm and town simulation

This opt-in adapter is for new test worlds on the way to [#3168](https://github.com/cybersicilian/exilecraft/issues/3168). Keep the executable path set each time you open one. Leave existing hosted worlds on their existing launcher. No account, key, database publish or network listener is needed.

## Run

For a combined private build, include `verifyLocalAnnal` in the same queue request as `buildMods` and `:exile-rules:test`. It runs the adapter check in step 1 with the lockfile enforced. Use the executable from that request for both the initial session and the restart.

1. Follow the [checkout and build rules](../../../../AGENTS.md). From `libs/annal`, the release integration check `cargo test --offline --release -p annal-exile` builds `target/release/annal-exile` and tests a mid-shift restart. The pure rules dependency lives in `libs/exile-sim/rules`. The adapter imports the existing database-independent contract definitions in `module/src/sim.rs` and `module/src/econ/snap.rs` directly. It does not build or run the hosted module.
2. Use matching Core (including the rules) and Commons jars. The launcher's JVM option is `-Dexile.annal=/absolute/path/to/annal-exile`. In this mode the game ignores hosted endpoints, disables hosted setup and reports the local state through `/exile sim`. Use an empty instance simulation config for isolated tests.
3. For the optional Command settlement hints, generate the matching seed's file **before** opening the world. For example, from `libs/annal` run the existing release example `target/release/examples/seats 27 1000` and save its completed output in the disposable instance at `config/exile_command/annal-seats-27.txt`. These region hints are independent of Legends' survey and Chronicle. They never supply terrain or place structures.
4. Use the normal game slot, with at most 8 GiB heap. A fresh world should report the land count, seasons, Chronicle lines and sites. Check a populated town across a work shift, save and exit, then reopen that same world. Confirm the logged saved turn, the retained site count and further changes to stock or wages. Keep the entire save together, including `annal/record`. Run `annal-audit` on that folder after shutdown.

## Ownership and recovery

Core owns one child per server. Its inherited pipes carry a length-prefixed request and response in the existing game contract. This temporary transport supports the operations needed by SimClient, plus a single exchange for the economy. The game calendar requests realm turns. The clock moves with overworld day time and follows forward skips. Reported settlements overlay the historic seats when their land is known. The Annal store owns the append-only record and the daemon's writer lock prevents a second writer.

Legends uses its usual land survey, peoples, Starfall and Chronicle renderer. Pages of 32 seasons precede the ledger that references them. A ledger is visible only after its final commit row. Saved town balances and the sequence of their last completed simulation round share one SavedData record. Each round takes exact current game balances, resumes work phases, partial tasks, market tallies and caravans from that sequence, then applies the response on the server thread with concurrent player changes preserved. A newer unacknowledged economy round cannot overwrite that save.

## Town growth away

The `building` operation (`[checkpoint, dimension, report]`) keeps one dimension's towns as places of
[`annal-std-building`](../annal-std-building/src/lib.rs) ([#3353](https://github.com/cybersicilian/exilecraft/issues/3353)).
Command's `AnnalGrowth` sends it once a game minute. A town in sight hands its stores and works to the book; a town
out of sight lays the steps the time pays for and plans from the candidates given. On the first round of a process the
wall-clock gap counts as well, so time with the server off builds too. The pack's events (kinds 2600-2604) go into
this log, and the book is a checkpoint document (kind 5) like the economy's. `cargo test --offline -p annal-exile`
covers it in `src/building.rs` and `tests/building.rs` (a restart, the time off, a plan).

## Limits before default use

- This is a compatibility adapter. It keeps legacy numeric representations inside compressed contract documents in canonical byte rows. Native fixed-point packs, the authenticated socket protocol and the JVM fallback remain separate work.
- The ledger rejects a realm turn mismatch. It does not branch older saves. Apart from town growth (above), there is no wall-clock catch-up while the game is closed, seven-day aggregation, compaction of repeated market checkpoints or hosted data import.
- Economy routes carry goods. Factory handoff, road construction, in-world caravan interaction and writing seasonal losses back to town ledgers are outside this adapter. Do not use it for a shared campaign.
- [#3166](https://github.com/cybersicilian/exilecraft/issues/3166) tracks dual-run qualification. [#3168](https://github.com/cybersicilian/exilecraft/issues/3168) tracks catch-up and cutover. Neither a local run nor a seat file qualifies the existing hosted service.

## Seed 27 verification, 2026-12-12

A disposable copy of the Wayworks Flight pack from `74c9dcf1` ran twice with an 8 GiB cap through the game slot. Only the compiled Java 21 adapter classes and a temporary test subscriber were overlaid on the copied Core and Commons jars. The subscriber founded a test settlement with a farmer, moved day time forward after the first completed round and saved and stopped after the next. The second launch used the existing save. Both clients exited normally.

| Observation | Created | First save | Rejoined | Second save |
| --- | ---: | ---: | ---: | ---: |
| Grain | 12 | 13 | 13 | 12.97075 |
| Meals | 10 | 8 | 8 | 5.4 |
| Worker purse | 100 | 101 | 101 | 105 |
| Treasury | 1,000 | 999 | 999 | 995 |
| Annal checkpoint | 0 | 81 | 83 | 87 |

The early reconnect round took checkpoint 81 to 83 before the player joined. Both saved settlement records contained three towns. The game loaded 403 seat regions and 903 roads. The Overworld generator stayed `wayworks:flight`. Legends surveyed 124 lands, generated 1,200 seasons, 575 sites and 845 realm lines. With stories, the saved Chronicle contained 1,339 dated pre-game lines. The realm document and ordered (day, kind, text) tuples had identical SHA-256 digests across saves. The second log passed `annal-audit` with 88 rows and three sealed segments. This check did not qualify the normal new-world preset or the hosted contract.

The Rust integration test uses a separate small fixture. Run `AnnalLiveTest` with the executable property set on the JUnit JVM to verify the SimClient round trip on seeds 27, 11 and 2027. See [#3444](https://github.com/cybersicilian/exilecraft/issues/3444) for older saves and seasonal loss settlement.
