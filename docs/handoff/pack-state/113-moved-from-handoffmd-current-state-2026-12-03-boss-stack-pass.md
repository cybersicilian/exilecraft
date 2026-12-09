[← Pack state (index)](../pack-state.md)

## Moved from HANDOFF.md Current state (2026-12-03, boss stack pass)

2026-12-02: **Factory handover #1757 remains open.** `LineReplay` can snapshot and restore fractional input stock and output credit, with validation and a focused test; no line ownership or simulation integration is wired. The implementation plan and remaining acceptance checks are in [docs/spacetime-factory-1757.md](docs/spacetime-factory-1757.md). Java compilation and a direct smoke test passed; the queued Gradle test was blocked by sandbox access to `~/.cache/exile-build-slots/next`.
