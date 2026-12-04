# exile-economy-module

The economy's SpacetimeDB database on Maincloud, `exilecraft-economy` ([docs/economy.md](../../../docs/economy.md)
§ Seeing it outside the game, [#2127](https://github.com/cybersicilian/exilecraft/issues/2127)): tables and reducers
over the rules crate's `econ` module. Apart from the world-history module (`../module`), which stays off Maincloud
until [#1773](https://github.com/cybersicilian/exilecraft/issues/1773). Not part of the Gradle build.

The economy's source of truth: every townsperson's day and work steps, wages, buying, eating, stores, treasuries,
purses and caravans, run by the rules crate's `econ::life` on the game's clock (docs/economy.md § What runs where).

| Reducer | What it does |
| --- | --- |
| `econ_push(name, snapshot)` | The game's world (Exile Commons `EconomyView` JSON, version 1): its shape. New towns and people come in with the game's figures; known ones keep the database's |
| `econ_beat(name, time)` | The game's overworld day time; the clock runs on from it for a minute |
| `econ_sync(name, deltas)` | What players changed in each town since the game last read it: `{town: {stock: {good: units}, treasury, purses: {person: coin}}}` |
| `econ_forget(name)` | Takes the caller's world off |
| `econ_tick` | Scheduled every 5 s: each running world up to the game's time (100 ticks), then its factory lines; a `sample` world runs on its own clock |
| `factory_hand(name, seq, hand)` | A Manifold line with no piece loaded (#1757): `{line: {id, stages, stores}, name, dimension, x, z}`, the rules crate's `factory::Line`. The clock replays it with the world (`LineReplay` rules). `seq` must be newer than the line's last hand-over, so a stale one is refused |
| `factory_take(name, line, seq)` | A piece of the line loaded: the clock stops running it, and the game reads its `factory_store` rows back. `seq` must be the line's current hand-over |

Every table is public to read; only reducers write. A world belongs to the identity that first pushed it.

    export PATH=/opt/homebrew/opt/rustup/bin:$HOME/.local/bin:$PATH
    cargo build --release --target wasm32-unknown-unknown
    spacetime publish --server maincloud --bin-path target/wasm32-unknown-unknown/release/exile_economy_module.wasm exilecraft-economy

To try it without Maincloud, `./local.sh` runs it on a throwaway local SpacetimeDB on port 3199 and pushes the sample
world, handing it the made-up iron line in `../view/factory-sample.json`; open the page with `?host=ws://127.0.0.1:3199`.

The page's live link is built from `web/` (the client SDK and bindings generated from this module) into
`libs/exile-sim/view/js/economy-live.js`, which is committed so the page needs no build:

    cd web && npm install && npm run generate && npm run build

Rebuild it whenever a table changes. The sample world (`Sample world (made up)`) is `view/economy-sample.json`
pushed with `econ_push`; the page always marks it as sample data.
