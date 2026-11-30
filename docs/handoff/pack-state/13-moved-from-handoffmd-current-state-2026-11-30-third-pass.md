# Moved from HANDOFF.md Current state (2026-11-30, third pass)

Moved verbatim to keep HANDOFF.md under its 60 KB limit.

**30 Nov mod waves and merges** (the Friendsgiving title screen, the Distant Horizons cut, the TxniLib removal (#1088), ship and rail mods, the Create addons, Propulsion and Clay Soldiers, Exile Genomics, Mystical Agriculture materials, pollution, SCP, spellcraft and Modular Golems merges) moved to [pack-state/12](docs/handoff/pack-state/12-moved-from-handoffmd-current-state-2026-11-30-second-pass.md).

2026-11-29 late evening: the consolidated server boot ([#632](https://github.com/cybersicilian/friendsgiving-mc-27/issues/632), runs 632-1 to 632-5 in `pack/BOOT-TEST.md`) reaches Done only with More Mob Variants set aside (#631) and the tick watchdog off (#833); the client boot and in-world checks are still to run, so most of what is below is **not yet seen in a world**. Detail: [pack-state/12](docs/handoff/pack-state/12-moved-from-handoffmd-current-state-2026-11-30-second-pass.md).

**Progression.** The ledger is 10,941 rows in 28 families ([#517](https://github.com/cybersicilian/friendsgiving-mc-27/issues/517)); rerun `tools/progression/regen.sh` against a complete installed pack when the manifest changes, and without a full index merge only your family's rows (Known issues). Recipe removals are Exile Core recipe rules, about 125 files instead of 11,500 `neoforge:false` files ([docs/recipe-rules.md](docs/recipe-rules.md), #607). Shared-tag gaps are filled by the generated `datapacks/exile-tags/` (`tools/tags/audit_tags.py`, [#697](https://github.com/cybersicilian/friendsgiving-mc-27/issues/697)). Calls made while fitting mods are in `docs/progression/DESIGN-CALLS.md`.
