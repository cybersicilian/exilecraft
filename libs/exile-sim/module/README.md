# exile-sim-module

The world simulation's database ([docs/spacetime.md](../../../docs/spacetime.md), [#1755](https://github.com/cybersicilian/exilecraft/issues/1755)):
tables, reducers and views over [rules](../rules/README.md). Not part of the Gradle build.

    ./local.sh python3 check.py        # every promise below, on a fresh local server that never touches your login
    ./local.sh ../../../gradlew -p ../../.. :exile-rules:test --rerun --tests '*SimLiveTest'   # through the game's own link
    ./local.sh                         # leaves it running: put the address in config/exile_core-sim.toml

| Reducer | What it does |
| --- | --- |
| `create_world(name, spec)` | A world of the caller's, its lands and founders; its history then runs in slices of 8 seasons (`run_slice`, which only the scheduler can call). The same name again changes nothing |
| `open(world, turn)` | Puts the ledger back to a turn a save is at, up to 8 seasons back. Older than that is refused |
| `do_deed(world, id, act)` | What a player did, for the next season. An id counts once |
| `turn(world, turn, report)` | Turns the next season, on the towns reported or on the rules' own. A turn already taken counts once |
| `look(world, from, to)` | Puts up to 400 past seasons in the caller's `my_seasons` |

Tables are private. The views `my_worlds`, `my_ledgers` and `my_seasons` show an identity its own worlds and nothing of
anyone else's. A season is one row, its events as JSON. Every refusal is a reducer error (HTTP 530 and the reason).

The game's half is `rules.sim` in `libs/exile-rules` (`SimClient`, `SpacetimeLink`) and Exile Core's `sim` package
(`ExileServices.sim()`, `SimEvents`). An identity is made for each world and its token kept in the world's save
(`data/exile_core_sim.dat`): whoever has the save can read and turn its ledger.

Measured 2026-12-02 on the dev Mac, a local server: 1,200 seasons of history 7.8 s, the same events as the Java's golden
history; a season 32 ms over HTTP; the ledger after it, 224 KB and 298 sites, read in 29 ms.

**Publishing to Maincloud is Ian's word each time**, after [#1773](https://github.com/cybersicilian/exilecraft/issues/1773).
