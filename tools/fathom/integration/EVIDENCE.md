# Offline acceptance, 2026-12-27

At main `06b0f3131` after the five named Exo runs ended, the integration suite reports two failures; it is not an acceptance pass. All inspected production and child-check paths were clean in the shared working tree. The suite itself was updated after this snapshot.

- #3674: commits through `6fe4416c1` are on main. Growth truth table and five asset checks pass. Gameplay remains untested.
- #3675: commits `0153ad709` and `cc9f1c7c6` are on main. Site model and four sea-Hold source/data checks pass. The bounded capital survey can return no site; a guaranteed capital and runtime settlement behavior remain open.
- #3678: commits through `8deaed167` are on main. `TreadRoutes.putBetween` redeclares parameters `a` and `b` as local variables, a Java compile error detected by the integration gate. The owner's handoff `h-35d2c8` also identifies paving player-placed blocks matching natural materials as an unresolved existing-world risk. Route movement, trade and persistence have not been run.
- #3686: commits through `ec22c056f` are on main. Deep-line and exact-zone checks pass, including wrong dimension, fluid, nearby biome, unloaded, obstruction and single-roll models. The line calls `Fishing.recordCatch` directly rather than posting `ItemFishedEvent`; the effect on other event-based fishing perks remains to be verified.
- #3689: Exo reports automatic merge refused for branch `ej/20261227-083221-ca0b01`; `e9511b5e6` is not an ancestor of main. Its pressure sources and tests are therefore absent from main. The owner also recorded that submarine leak state is not wired (`h-614fe4`); its branch passes literal `false` to the leak predicate, which this gate rejects.

No JVM, Gradle, game, install or push was used. On a requested build, first resolve the compile error and pressure/leak integration, then run the affected modules' tests and GameTests and exercise the old-save, multiplayer and in-world scenarios in README. The existing issues own these remaining items; this evidence does not imply a runtime pass.
