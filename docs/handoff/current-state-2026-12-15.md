# Current state, 2026-12-15: closed work moved out of HANDOFF.md

Moved from HANDOFF.md's Current state on 2026-12-15 to keep it under its size limit; each issue named here is closed.

**Apothic invaders 12/15** — #3410 closed: nine pack dimensions (Welkin, Core, Delves, Reaches x4, the Quiet, biter dimension) have Apotheosis invader spawn rules and 24 invaders (`exile_core/apothic_invaders/<dim>/`, `data/apotheosis/data_maps/dimension_type/invader_spawn_rules.json`). Verified from the 13 Dec pack boot: 45 to 69 invaders registered, no invader errors. In-play spawns not yet seen.

**Glass chain done 12/15** — #984 closed: flask bodies also cast in the smeltery (molten glass over a glass bottle, `exile_core/recipe/casting/flask_body.json`), data only, not booted. Gotcha: `curve_graph.py` now writes the pack scope and `curve PROOF.curve` overflows its stack on it (the committed gtnh graph proves); noted on #3235, so don't commit a regenerated `curve/graph.curve`.

**12/15 GameTest watchdog** ([#3092](https://github.com/cybersicilian/exilecraft/issues/3092) closed): a test stuck on its structure chunks logs `#3092` at 15 s, re-forces them and fails at 120 s (`GameTestWatchdog`); core (929) and frontier (410) suites ran to the end. Stall cause: [#3539](https://github.com/cybersicilian/exilecraft/issues/3539).
