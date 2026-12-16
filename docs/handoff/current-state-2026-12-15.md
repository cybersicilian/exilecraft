# Current state, 2026-12-15: closed work moved out of HANDOFF.md

Moved from HANDOFF.md's Current state on 2026-12-15 to keep it under its size limit; each issue named here is closed.

**Apothic invaders 12/15** — #3410 closed: nine pack dimensions (Welkin, Core, Delves, Reaches x4, the Quiet, biter dimension) have Apotheosis invader spawn rules and 24 invaders (`exile_core/apothic_invaders/<dim>/`, `data/apotheosis/data_maps/dimension_type/invader_spawn_rules.json`). Verified from the 13 Dec pack boot: 45 to 69 invaders registered, no invader errors. In-play spawns not yet seen.

**Glass chain done 12/15** — #984 closed: flask bodies also cast in the smeltery (molten glass over a glass bottle, `exile_core/recipe/casting/flask_body.json`), data only, not booted. Gotcha: `curve_graph.py` now writes the pack scope and `curve PROOF.curve` overflows its stack on it (the committed gtnh graph proves); noted on #3235, so don't commit a regenerated `curve/graph.curve`.

**12/15 GameTest watchdog** ([#3092](https://github.com/cybersicilian/exilecraft/issues/3092) closed): a test stuck on its structure chunks logs `#3092` at 15 s, re-forces them and fails at 120 s (`GameTestWatchdog`); core (929) and frontier (410) suites ran to the end. Stall cause: [#3539](https://github.com/cybersicilian/exilecraft/issues/3539).

**Gem finds 12/15** (#3260 done): Core/Commons/Frontier compile; `EXILE_GAMETEST_BATCHES=rockhound` GameTests pass 6/6; citrine fires in a kiln (vanilla furnace retired, #2409). In-pack Gemcutter check: #3542.

**Terramity S6 12/15** (#3261 closed): Super and Ultra Sniffer, beams, Spirit Bomb ported (`entity/sniffer/`); compiles, `check_port` 0 problems; unbooted ([#3545](https://github.com/cybersicilian/exilecraft/issues/3545)), wiring [#3544](https://github.com/cybersicilian/exilecraft/issues/3544). See FORK.md § The sniffers (S6).

**Boss leftovers 12/15** ([#3459](https://github.com/cybersicilian/exilecraft/issues/3459), all lines built or ruled out; nothing compiled): the Escapement's tooth rain and summon reposed (303 to 247 pairs; the rest is [#3547](https://github.com/cybersicilian/exilecraft/issues/3547)); Fed to the Worm plays the crane's and worm's own `shared_*` clips through a new lend hook (`FrontierBoss.finisherPartners`, `BossFinisher.SHARED_*`); `boss_checks --parts` already passed; `check_ladder.py` now splits `ladder.md` as it writes (its `--check` passes). Play check owed: whether the crane's hook meets `ConcordFinisher`'s grip point.

**Vanilla structures rebuilt 12/15** — #157 is done on main for the Overworld: every vanilla set (and YUNG's jungle temples, mineshafts, monuments) is at frequency 0, each has a landmark rebuild on the landmarks Lens tour, and the ledger's structure rows point at their rebuilds. Hooks keyed on the old ids now follow the rebuilds (docs/worldgen.md "What pointed at a vanilla structure follows its rebuild"): the Delver is seated in the Hushed City (he could not be found before), Tide's monument catches bite in the Drowned Resonator, bestiary homes and mob-level bands name the rebuilds. Not compiled or booted. Left: #3527 (Windbass, trial treasure, modded mobs), Sealed Gate guardian (Ian's call, #2849), YUNG's jungle temple/mineshaft/monument jars to retire once the tour passes.

**Formed machines in Blender 12/15** ([#2550](https://github.com/cybersicilian/exilecraft/issues/2550) closed; the rest [#3548](https://github.com/cybersicilian/exilecraft/issues/3548), client look [#3549](https://github.com/cybersicilian/exilecraft/issues/3549)): the trip-hammer forge, kiln, bloomery, greenhouse and curing chamber (18 definitions) are sculpted. `blender -b --factory-startup --python tools/multiblocks/sculpts/run.py -- [machine ...]`; `look_check.py --check` and `sculpts/run.py --check` (no Blender) run in CI. Not compiled or seen in a client.

2026-12-15: landforms skip structures (#3446, `StructureCover`; javac only).

**Capitals 12/15** ([#3449](https://github.com/cybersicilian/exilecraft/issues/3449), closed): verified live on seeds 27 and 314, results on the issue; follow-ups #3550 and #3551.

**Capitals 12/15** ([#3449](https://github.com/cybersicilian/exilecraft/issues/3449), closed): verified live on seeds 27 and 314, results on the issue; follow-ups #3550 and #3551.
