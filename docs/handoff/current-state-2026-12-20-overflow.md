# Current state overflow, 20 December 2026

**Rock flour [#3271](https://github.com/cybersicilian/exilecraft/issues/3271) (12/20):** Existing find and polish integration inspected; gameplay verification remains open.

**Tar pits [#3273](https://github.com/cybersicilian/exilecraft/issues/3273) (12/20):** Implementation and verification remain open; see [current state detail](docs/handoff/current-state-archive.md).

**Room verbs [#3305](https://github.com/cybersicilian/exilecraft/issues/3305) (12/20):** Database rules and snapshot updated; Rust checks pass, Java and live database verification remain. Worker eligibility needs reconciliation for unread deaths and moves. See [current state detail](docs/handoff/current-state-archive.md).

**Tepui endemics [#3275](https://github.com/cybersicilian/exilecraft/issues/3275) (12/20):** Implementation and verification remain open; see [current state detail](docs/handoff/current-state-archive.md).

**Realm trade [#1920](https://github.com/cybersicilian/exilecraft/issues/1920) (12/20):** Live trade and tests pass; history parity remains open. See [current state detail](docs/handoff/current-state-archive.md).

**Set pieces [#3241](https://github.com/cybersicilian/exilecraft/issues/3241) (12/20):** Role anchoring improved; focused Java check passed. Game verification and remaining semantics are open; see [current state detail](docs/handoff/current-state-archive.md).

- [#2310](https://github.com/cybersicilian/exilecraft/issues/2310): Realm letter delivery fixed; compile and verify in game. See [current state detail](docs/handoff/current-state-archive.md).

**Hollowed oath [#3308](https://github.com/cybersicilian/exilecraft/issues/3308):** Distance guard added; generated hall bounds and in-game verification remain. See [current state detail](docs/handoff/current-state-archive.md).

**Regional animals [#3341](https://github.com/cybersicilian/exilecraft/issues/3341) (12/20):** Livestock exclusion added; compilation, GameTests and older livestock remain open. See [current state detail](docs/handoff/current-state-archive.md).

**Mob variants [#2182](https://github.com/cybersicilian/exilecraft/issues/2182) (12/20):** See [current state detail](docs/handoff/current-state-archive.md); implementation and verification remain open.

**Art audit #3629 (12/20):** See [current state detail](docs/handoff/current-state-archive.md); implementation remains at [#3629](https://github.com/cybersicilian/exilecraft/issues/3629).

**Realm trade [#1919](https://github.com/cybersicilian/exilecraft/issues/1919) (12/20):** See [current state detail](docs/handoff/current-state-archive.md).

**War engines [#1913](https://github.com/cybersicilian/exilecraft/issues/1913) (12/20):** See [current state detail](docs/handoff/current-state-archive.md).
**Realm siege [#1910](https://github.com/cybersicilian/exilecraft/issues/1910)** (12/20): Implementation and verification remain open; see [current state detail](docs/handoff/current-state-archive.md).

**Hollowing [#3244](https://github.com/cybersicilian/exilecraft/issues/3244) (12/20):** Heart placement added; compilation, gameplay and missing guarantees remain open. See [current state detail](docs/handoff/current-state-archive.md).

**Valkyrie Queen [#731](https://github.com/cybersicilian/exilecraft/issues/731) (12/20):** Challenge-order wrap fixed and focused Java check passed. Slice uncompiled and unbooted; complete the [Queen plan](docs/bosses/aether-side-bosses.md), ParryWindow GameTest and four-player check at #632.

**Long Noon [#3300](https://github.com/cybersicilian/exilecraft/issues/3300) (12/20):** Implementation and gameplay verification remain; see [current state detail](docs/handoff/current-state-archive.md).

**Stillwork [#3302](https://github.com/cybersicilian/exilecraft/issues/3302) (12/20):** Implementation and gameplay verification remain; see [current state detail](docs/handoff/current-state-archive.md).

**Sand-swimmer #2183 (12/20):** Reload test passed; remaining runtime and model work is in [current state detail](docs/handoff/current-state-archive.md).

**Sintering furnace #3294 (12/19):** Existing 6c7e4f02a adds the formed Act 9 furnace and marks the age built; its carbide cycle has not been compiled or run in-game. Explicitly remove the old CelesTech arc-furnace recipe ID alongside Superb Warfare blasting so another data source cannot restore it. `python3 tools/progression/ages.py --check` passes; #3294 remains open for runtime verification.

**Act 10 Reaches (12/19):** See [current state detail](docs/handoff/current-state-archive.md) for open verification and art issues.
