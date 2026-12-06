# exile-sim-rules

The world simulation's rules in Rust ([docs/spacetime.md](../../../docs/spacetime.md), [#1754](https://github.com/cybersicilian/exilecraft/issues/1754)):
the realms, ported from `libs/exile-rules`' `realm` package, the economy and factory lines, and the sim core they share. A snapshot and a world in, events out. It knows
nothing of SpacetimeDB, Minecraft, files or clocks, so it builds for wasm32 and any host can use it.

Not part of the Gradle build. Homebrew's own Rust has no Wasm target:

    export PATH=/opt/homebrew/opt/rustup/bin:$PATH
    cargo test
    cargo build --target wasm32-unknown-unknown

| Where | What |
| --- | --- |
| `realm::turn` | One season: `run` from a snapshot, `advance` in place |
| `realm::history` | Deep history, its stand-in towns, genesis and shocks |
| `realm::step` | The season's sixteen steps, in order |
| `realm::event`, `realm::model` | What changes, and the records it changes. `RealmState::fold` is the only way a record changes |
| `realm::index`, `realm::calc` | Lookups over one frozen state |
| `realm::config`, `realm::people`, `realm::world` | What the rules read: tuning, peoples and beasts as data, the lands and towns |
| `dice` | Every roll, a counter hash |
| `simcore` | What every system shares ([docs/spacetime.md § The sim core](../../../docs/spacetime.md)): one clock model, the determinism harness (any cut of time, a trip through rows, a second run), the contract with the game, and the realm's towns from the economy's |
| `econ`, `factory` | The economy's townsfolk and caravans, and factory lines nobody is near |

A new system goes in as a `simcore::harness::Stepper`, passes the harness in `simcore/tests.rs`, and gets a row in
`simcore::contract::SYSTEMS`. Rows are JSON text, so serde_json's `float_roundtrip` stays on; maths goes through
`libm` (a test fails otherwise).

## The Java is the truth until #1756

`tests/fixtures` are golden histories the Java printed: 6 worlds, 57,024 events, all 46 kinds of event, some with players'
orders and sieges fought on-screen. `cargo test` reproduces every event, state and town in them; `GoldenHistoryTest`
(`:exile-rules:test`) fails when the Java no longer does. To change a rule:

1. Change the Java, then write the goldens again: `EXILE_GOLDEN=write ./gradlew :exile-rules:test --tests '*GoldenHistoryTest'`.
2. Change the Rust until `cargo test` passes. Commit both together.

JSON is the Java's `RealmCodec` form, so either side reads the other's. Exponentials use `libm`, so native and Wasm give
the same bits. Ids, rolls and lists keep the Java's order: the order of `new_id` calls is part of the rules.

## Not ported

- **Spelled names** (`SiteNames`, `BeastNames`, `Heirlooms`): no event or record carries one. Readers spell them from
  the world's seed, and the generators they use (Exile Core's Peoples, the artifact generator) stay in the game.
- **Migrating old records** (`RealmCodec.migrate`): no world has saved any. `RealmState::check` refuses another version.
- `TurnConfig::hash` is over the JSON, so it is not the Java's number. Nothing compares the two.
