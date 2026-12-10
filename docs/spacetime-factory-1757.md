# Unloaded factory handover (#1757): implementation plan

> **2026-12-10:** the hand-over's other side moves from SpacetimeDB to `manifold-core`, the Rust factory crate of Annal (U3, #3167; [annal.md](annal.md) § What changes). The state machine and its tests carry over.

Done means an unloaded connected line matches its measured clock within one step, any loaded member keeps the whole line game-owned, and link failures at either handover preserve items without a second owner. Trade must use the same stocks.

1. Define connected components including lanes, adapters, stores and power edges; invalidate ownership on topology and chunk changes. Test a line straddling loaded and unloaded chunks and topology changes.
2. Define durable per-line identity, generation, stocks, rates, capacity, power and replay remainders. Implement an idempotent, persisted handover protocol with acknowledged ownership and recovery after lost responses and restarts. A pending transfer must be fenced from both clocks until ownership is known. Test lost request and response at each boundary, stale generations and save rollback.
3. Port `LineReplay` to the Rust rules and compare shared examples, including fractional inputs/outputs, finite stocks, capacity and power. Expose owned rows and advance them on a simulation clock; use those same stocks for trade. Test parity within one step and atomic trade.
4. Wire the async link into Manifold, restore returned stocks and replay fractions before resuming game ownership, and keep the measured clock when the link is down and ownership is safely local. Run Manifold and simulation tests and an actual unload/reload with interrupted link.

The existing `AdaptedLine` measures only foreign edges; native Manifold components have their own stores and clock entries, so transferring only adapted edges would not meet the connected-line requirement. `LineReplay.remainders()` / `restore()` now provide a snapshot of matter already consumed or earned between whole-item steps; the caller must persist it together with the corresponding rates and stores. These methods do not themselves transfer ownership or persist state.
