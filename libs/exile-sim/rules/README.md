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
| `story` | The story director ([#1756](https://github.com/cybersicilian/exilecraft/issues/1756)): a history's ledger in (`StoryWorld`), a plan of questlines out (`story::plan`, `plan_for` with a player's ties and memory). Its leads, arcs, tellings, checks, variety and order lines are ported, the pace (`story::pace`, the Java's `Pacing`), adapting open questlines (`story::adapt`) and a player's ties and renown after an ending (`story::ties`, the Java's `Bonds`, `Renown`, `Epithet`); events and letters (with the event finders that read ties: `Rivalries`, `Passings`, `Echoes`), delves, the facts' wording and a core faction's authored order line (the Java's `Orders.line` and `OrderBeats`, #2111; a step's `choice` is in the model, the checks and `adapt`, and is empty in every plan the director makes) are not yet ([#2434](https://github.com/cybersicilian/exilecraft/issues/2434), [#2435](https://github.com/cybersicilian/exilecraft/issues/2435)) |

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

### The story director's goldens

`tests/fixtures/story` are the plans the Java director printed at the realm goldens' snapshot turns (50 cuts, each the
world's plan and one player's with three ties and a memory). `cargo test --test story` builds the story world from the
realm golden at each cut and plans again; `StoryGoldenTest` (`:exile-rules:test`) fails when the Java no longer does.
To write them again without Gradle, from libs/exile-rules:

    find src/main/java -name '*.java' > /tmp/srcs
    echo src/test/java/com/cybersicilian/exile/rules/story/StoryGolden.java >> /tmp/srcs
    javac -nowarn -d /tmp/rules @/tmp/srcs && java -cp /tmp/rules com.cybersicilian.exile.rules.story.StoryGolden

`tests/fixtures/story/adapt_*.jsonl.gz` are `Adapt`'s: at each of the same cuts, the plan the director made at the cut
before, adapted to the world now (stands, recast or closed, and why). `cargo test --test adapt` checks them,
`AdaptGoldenTest` holds the Java, and `AdaptGolden` (compiled as above) writes them.

`tests/fixtures/story/pace.jsonl.gz` is the pace's: 24 seeded years at one place, every call the Java's `Pacing` took
(days seen, missed and counted twice, blows, troubles going on under one id, hurts, relief) with the tension after it
and the pace's answers. `cargo test --test pace` replays them; `PaceGoldenTest` holds the Java. Compiled as above with
`PaceGolden.java` added to the sources, `java -cp /tmp/rules com.cybersicilian.exile.rules.story.PaceGolden` writes it.

`tests/fixtures/story/ties_*.jsonl.gz` are the ties' and renown's: over the same cuts, one player starts with the story
golden's three ties and walks each cut's plan, printing the ties every ending would leave (and the oaths it breaks),
then carrying the chosen ending's ties on and adding its deeds to the player's renown and epithet. `cargo test --test
ties` checks them, `TiesGoldenTest` holds the Java, and `TiesGolden` (compiled as above with `TiesGolden.java` added)
writes them.

The director's reasons for turning a telling down name refs as the Java's records print (`PersonRef[id=PersonId[v=5]]`),
so `Ref`'s `Display` keeps that form.

## The saga

`story/saga.rs` is the Java's `Saga` (#1664): the world's one central conflict and its beats over the act bands.
`Config::in_play()` keeps its tenor from the order lines (V5, #3456); `Config::default()` does not, since the golden
plans were printed without it. `cargo test --test saga` checks it on every cut of the story goldens. The Java side
(`StorySagaTest`) has the same checks; no fixture holds the two together yet.

## Not ported

- **Spelled names** (`SiteNames`, `BeastNames`, `Heirlooms`): no event or record carries one. Readers spell them from
  the world's seed, and the generators they use (Exile Core's Peoples, the artifact generator) stay in the game.
- **Migrating old records** (`RealmCodec.migrate`): no world has saved any. `RealmState::check` refuses another version.
- `TurnConfig::hash` is over the JSON, so it is not the Java's number. Nothing compares the two.
