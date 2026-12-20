# exile-sim-module

The world simulation's database ([docs/spacetime.md](../../../docs/spacetime.md), [#1755](https://github.com/cybersicilian/exilecraft/issues/1755)):
tables, reducers and views over [rules](../rules/README.md). Not part of the Gradle build.

    ./local.sh python3 check.py        # every promise below, on a fresh local server that never touches your login
    ./local.sh ../../../gradlew -p ../../.. :exile-rules:test --rerun --tests '*SimLiveTest'   # through the game's own link
    ./local.sh                         # leaves it running: put the address in config/exile_core-sim.toml

| Reducer | What it does |
| --- | --- |
| `set_gate(key)` | Sets the server key (16 characters or more). The first caller keeps the gate; only it may change the key. Until a gate is set, anyone may make worlds (a local server) |
| `admit(key)` | Lets the caller make worlds if the key is the gate's ([#1773](https://github.com/cybersicilian/exilecraft/issues/1773)) |
| `create_world(name, spec)` | Only for an admitted caller once a gate is set; at most 8 worlds an identity and a 64 KB spec. A world of the caller's, its lands and founders; its history then runs in slices of 8 seasons (`run_slice`, which only the scheduler can call). The same name again changes nothing |
| `open(world, turn)` | Puts the ledger back to a turn a save is at, up to 8 seasons back. Older than that is refused |
| `do_deed(world, id, act)` | What a player did, for the next season. An id counts once |
| `turn(world, turn, report)` | Turns the next season, on the towns reported or on the rules' own. A report `{"economy": name, "lands": {town: land}, "near": [town]}` turns it on the economy's own towns in those lands (#1845, `towns.rs`). A turn already taken counts once |
| `look(world, from, to)` | Puts up to 400 past seasons in the caller's `my_seasons` |
| `story_plan(world, player)` | Plans questlines over the world's own history (`story::plan_for`, seeded): the world's plan when `player` is empty, else that character's, with their ties and memory. Replaces that plan's row ([#2437](https://github.com/cybersicilian/exilecraft/issues/2437), `story.rs`) |
| `story_told(world, player, questline)` | A questline of the character's plan (or the world's) was told to them: it joins their memory and the world's, so later plans vary |
| `story_end(world, player, questline, ending)` | The character ended a planned questline by that ending's key: ties after it (`story::ties`) and its deeds, with any oath broken, in their renown and epithet |
| `story_reply(world, player, story, chosen, deeds, rewards)` | An event's reply (still the Java's, #2434) lands as an ending does: its deeds and rewards as JSON lists |
| `story_pace(world, steps)` | What the game heard at its places, in order: `[{"place", "heard": {"@type": "Seen", "day"} / "Blow" (blow, id) / "Hurt" (amount) / "Relieved"}]`, at most 512 |
| `speak(contract)` | Refused, with what to update, when this module does not serve the game's contract. The public `sim_contract` row holds the contract and every system (`contract.rs`, the rules crate's `simcore::contract`) |

Tables are private. The views `my_worlds`, `my_ledgers` and `my_seasons` show an identity its own worlds and nothing of
anyone else's; `my_story_plans`, `my_story_ties` (ties, renown and memory per character) and `my_story_tensions` (each
place's tension, whether its rest is over, and its hurt) do the same for the story. A season is one row, its events as JSON. Every refusal is a reducer error (HTTP 530 and the reason).

The game's half is `rules.sim` in `libs/exile-rules` (`SimClient`, `SpacetimeLink`) and Exile Core's `sim` package
(`ExileServices.sim()`, `SimEvents`). An identity is made for each world and its token kept in the world's save
(`data/exile_core_sim.dat`): whoever has the save can read and turn its ledger.

Measured 2026-12-02 on the dev Mac, a local server: 1,200 seasons of history 7.8 s, the same events as the Java's golden
history; a season 32 ms over HTTP; the ledger after it, 224 KB and 298 sites, read in 29 ms.

The economy's tables and reducers are in the same crate (`src/econ`, [../economy/README.md](../economy/README.md)), so
one database holds a server's history and its economy, and `econ_push` of a new world passes the same gate.

**On Maincloud, one database a server** (Ian, 2026-12-04): `exile-<uuid>`, made by `../new-server.sh GAME_DIR` under the
**tpd-ian** account (identity `c200297534…`; log the CLI in as it first), behind a gate of its own
([#1773](https://github.com/cybersicilian/exilecraft/issues/1773)). The script writes the key to `GAME_DIR/exile-sim.key`
(owner-only, never printed; Ian's card: a key file per server) and the address and database into
`GAME_DIR/config/exile_core-sim.toml`. The game shows the key with `admit` before `create_world` and before a new
world's `econ_push`, from `EXILE_SIM_KEY` in its environment if set, else that file. Running the script again updates a
server's module in place; publishing is Ian's word each time.

## Updating an existing world simulation (#3634)

When a game needs a newer contract, record the database and URL in the existing instance's
`config/exile_core-sim.toml`. Keep the database, gate and save identities together. Use a disposable server for
`check.py`. It creates worlds, rewinds ledgers and sets a gate. Its closing check waits for the economy scheduler
to advance a season with no player driving the realm.

1. Check the existing database's identity and owner, current `sim_contract`, world and ledger counts, and
   `SELECT id, time FROM econ_world`. A CLI login that lists databases can still fail an owner SQL request.
   If that happens, sign in again as the owner before continuing.
2. Extract `exile_core/sim/exile_sim_module.wasm` from the installed Core jar. Rehearse the upgrade on a disposable
   database with the old table definitions and populated ledgers. Check a turn on an existing world after the update.
3. With Ian's approval for that publish, use the existing database name and the tested binary. For Maincloud use
   `spacetime publish --no-config --server maincloud --delete-data=never --bin-path "$wasm" "$db"`.
   Read the migration plan before answering. Contract 2 to 3 rebuilds the `my_worlds` view and disconnects clients.
   The CLI can allow that disconnection while still refusing data deletion. Do not run server setup to change a contract.
4. Check `speak 3` and read `SELECT contract, oldest FROM sim_contract` again. Compare the database identity,
   world and ledger counts and economy IDs. Read the time counters again after a scheduler tick.
5. Reconnect using the latest matching save. Opening a save behind its ledger can rewind newer turns.
   Verify history, a season, and the town economy in the game log before marking gameplay checked.
