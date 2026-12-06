# Moved from HANDOFF.md Current state, 2026-12-02, twenty-third pass

2026-12-02: **Twelve superskills hold the skills in groups** (Ian; ee55f626, 3c763aea, [#1761](https://github.com/cybersicilian/exilecraft/issues/1761); [superskills.md](docs/progression/superskills.md)): XP, learning, head starts and three perks each; one Skills page in the Ledger. Its 11 GameTests pass; no client look yet.

2026-12-02: **Waiting for a build slot is cheap** (c5c385a1, [#1706](https://github.com/cybersicilian/exilecraft/issues/1706)): eight waiting builds start 5 processes a second, not 100. Same rules and messages; `python3 tools/game-slot/test_build_slot.py` passes.

2026-12-02: **Every skill, perk, level unlock, bonus and boon has its own drawn icon** (Ian: "Each skill should have an individual icon of course"; 6cbd0728, 2ac14812, 4edeb6ec, [#740](https://github.com/cybersicilian/exilecraft/issues/740)): 2,070 sprites from `tools/skills/skill_icons.py` (`--check` passes: none missing, shared or stale); the stand-in items are gone. Builds; **not seen in a client yet**.
