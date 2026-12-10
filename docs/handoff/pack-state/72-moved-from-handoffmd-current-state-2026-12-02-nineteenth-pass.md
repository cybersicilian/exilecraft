# Moved from HANDOFF.md Current state, 2 Dec 2026 (nineteenth pass)

Entries moved out of `HANDOFF.md` § Current state to keep the hand-off under its size limit. They were true when written.

2026-12-02: **Main is installed for Ian's playtest** ([#1354](https://github.com/cybersicilian/exilecraft/issues/1354); 07:18, from 1bd0b7fe plus the bestiary and Wilderness edits uncommitted then; full `buildMods`, 435 jars, ours compared equal; **no client boot**). `install-instance.sh` never carried `datapacks/*`, so the instance ran 30 Nov's; it mirrors them now (`export.sh` still does not: [#1731](https://github.com/cybersicilian/exilecraft/issues/1731)). The local sky broke entity ticks on a dedicated server under Async ([#896](https://github.com/cybersicilian/exilecraft/issues/896)); fixed in 90660387, unbooted: done when a server log has no "Error in async entity tick". CI's Checks steps pass locally.
