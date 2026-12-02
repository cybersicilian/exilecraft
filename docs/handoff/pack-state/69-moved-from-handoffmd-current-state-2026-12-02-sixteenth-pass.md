Entries moved out of `HANDOFF.md` § Current state to keep the hand-off under its size limit. They were true when written.

2026-12-02: **Tinkers' material traits have icons** (Ian; 2f52470b, [#1733](https://github.com/cybersicilian/exilecraft/issues/1733)): 135 drawn by `tools/textures/modifier_icons.py`, 10 repeats share one, so tool tooltips (1b5c0a0c, `IconLine`) are icons for every trait they list. `:exile-core:build :exile-tinkers:build` passes; not seen in a client.

2026-12-02: **Fights shake and pale less; Bravery takes down the rest** (Ian; 2e393985, [#1740](https://github.com/cybersicilian/exilecraft/issues/1740); [skills-niche-8.md](docs/progression/skills-niche-8.md)): First Aid's adrenaline display at 30%, Perception's shake at half, `skills/Bravery` softens both. `:exile-core:build` passes; not booted, GameTests not run.
