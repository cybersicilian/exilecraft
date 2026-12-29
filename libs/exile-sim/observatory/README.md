# Economic Observatory

In the [live viewer](../view/README.md), open **Economy → Economic Observatory**. The viewer freezes its most recent frame. **Capture Latest** replaces that copy. The header identifies a sample or a save fallback. Check it before drawing conclusions. In the public Almanac open **Economy → Economic Observatory** for the published board and its price sensitivity. **Open Snapshot** takes a local version 1 `exile/economy.json` in either view. Nothing posts the file or the result to a server.

## What Runs

The web worker instantiates the Rust rules compiled to WebAssembly without host imports. Each comparison clones the same starting economy twice. The selected town receives stock, demand, production, mortality and policy changes. The money multiplier applies to every town treasury and NPC purse. The external inflation census stays fixed. A new road uses flat terrain, 32 units daily and the normal road pace and loss. Existing routes retain their terrain and capacity. Mortality removes an evenly spaced fraction of adults in resident order and assigns their purses to the town.

Both branches run the game clock's `econ::life::advance`, station work, food, markets and trade in 100-tick slices. They use the same inflation census and dawn adjustment when supplied. Day one ends at the next dawn and may cover a partial day. Live frames carry work in progress, outstanding dividends and caravans. Daily game exports lack these database-only fields and restart them at defaults. The forecast holds external events, weather, calendar month, autonomous migration, town upkeep, construction, factories outside the town economy, private financial positions and player actions fixed. It is a conditional economic projection. A replay of the entire server would also need those systems, the original tick batches and player inputs.

On the public board, enter stock in units to test a delivery even when the market is empty. Price effects use the rounded starting quote and are approximate. Demand follows the game rules. It receives no private town books. To compare the whole economy from live data use the database viewer with the paired module. A scenario never changes server configuration.

## Verifying Opening Prices

Town prices round to copper before applying the local price level and again afterward, as Commons does. New exports include the town’s ring factor. For earlier exports the loader uses a historical ring multiplier only when it uniquely fits all the town’s quotes. An ambiguous or inconsistent board defaults to the global level. The comparison counts opening mismatches before either replay advances. Check those counts before interpreting a forecast. A match based on inferred factors checks consistency. To verify independently, hold those factors fixed against a later save.

## Reading the Results

- Supply and demand are aggregate exportable and fundable quantities at hypothetical marginal prices, before freight. The crossing is a reference. The game dispatches individual lots over reachable routes. A town's displayed funded quantity uses its current unit price.
- Utility is a sum of diminishing benefits across purchases. Needs carry twice the weight of wants. Residents meet needs first and rank optional bundles by utility per coin. The demand graph tests one good against the closing purse in isolation. Food uses communal stores.
- GDP is recorded production less intermediate inputs, valued at closing prices or fixed base prices. Work in progress can give a negative day. CPI prices the starting basket. Retail velocity is spending divided by closing town coin. Dividend debt is municipal relief promised and unpaid. Purse Gini excludes other assets. Exports and imports count payments at dispatch. The route table describes links at capture.

## Game Integration and Verification

Server JVM properties `exile.economy.wageTax` (0–100), `exile.economy.dividend` (0–10,000 beads per person per day), `exile.economy.good` and `exile.economy.ceiling` (positive household unit ceiling) are optional. Default tax and dividend are zero with no ceiling. The linked simulation reads them on the game's next push. The cap affects household purchases, while player shops and caravan offers retain their prices. Existing debt survives a change. The Java offline fallback has no new fiscal simulation.

From `libs/exile-sim`, use the Rust toolchain with the wasm32-unknown-unknown target.

```sh
cargo test --manifest-path rules/Cargo.toml --lib econ::
cargo build --locked --manifest-path module/Cargo.toml --target wasm32-unknown-unknown --release
python3 observatory/bundle.py
node observatory/test.mjs
cargo build --locked --manifest-path observatory/Cargo.toml --example replay
node observatory/parity.mjs observatory/target/debug/examples/replay [economy.json] [downloaded.wasm]
(cd economy/web && bun run build)
```

Regenerate the browser engine after every rule change. The live adapter subscribes to the current public economy tables, including station processes. Keep the table bindings aligned with the compiled module. Release the additive town accounts column, viewer and game together. Before release exercise a paired world through dawn and reconnect, compare the ledger and the viewer, and confirm no scenario changes the stored game. The public Worker can serve the separate board experiment independently.
