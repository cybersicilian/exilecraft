# Current state from main, 2026-12-13

**2026-12-13 · questline hooks through the writer ([#3466](https://github.com/cybersicilian/exilecraft/issues/3466), Legends not Gradle-built):** `ai/WrittenQuestlines` (exile-rules) makes a hook's sheet and keeps a checked text beside its template; `StoryData` saves the written hooks, `StoryText.hook` shows them, `StoryWriting` asks after each season's pass and once a minute, home region first. `WrittenQuestlinesTest` (6) passes under javac and JUnit. Stage lines stay templates (DESIGN-CALLS § The writer service). Left: Ian's build and the live run with both keys (triage, with #1656).

**2026-12-13 · mob spans and roles ([#2487](https://github.com/cybersicilian/exilecraft/issues/2487), data only):** every monster page carries `"acts"` from its places (`tools/progression/mob_spans.py`, in `regen.sh`), and every monster has a role. The census now reads the real floor: Acts 1-9 meet 40 with all four roles; Act 0 (13, no swarm) and Act 10 (22) are short ([#3468](https://github.com/cybersicilian/exilecraft/issues/3468), Ian's call). The content index lacks four new mods ([#3470](https://github.com/cybersicilian/exilecraft/issues/3470)).

**2026-12-13 · recipe clashes settled ([#2231](https://github.com/cybersicilian/exilecraft/issues/2231) closed; data only, not boot-tested):** `python3 -I tools/progression/check_duplicate_recipes.py --check` reports no conflict and `duplicates.json`'s `known_conflicts` is empty. The last 42 same-input pairs were reshaped as `exile_core:dedupe/<ns>/<path>` (or cut); every change is in DESIGN-CALLS § Duplicate and clashing grid recipes, point 7. A new clash now fails `regen.sh --check`. Two pairs that do one job twice are on [#3467](https://github.com/cybersicilian/exilecraft/issues/3467). Already failing and not from this work: `check_roles.py --check` (the `supplementaries:notice_board` pattern in `ingredient_roles/writing_surfaces.json` names a recipe the ledger cut), and `recipe_rules.py check` (an unfolded `apotheosis:gem_cutting_table` removal file).

**2026-12-13 · the writer's Claude adapter ([#1656](https://github.com/cybersicilian/exilecraft/issues/1656), not Gradle-built):** `ai/ClaudeWriter` on `anthropic-java` jar-in-jar; on with `ANTHROPIC_API_KEY`. Detail, checks and follow-ups (#3463-#3466): [docs/handoff/current-state-2026-12-12-13.md](docs/handoff/current-state-2026-12-12-13.md).

**2026-12-13 · issue sweep (unbuilt)** Open issues 562 to 259 in three ten-agent waves from a cloud checkout; about 250 commits of Java landed without a compiler, so the next authorized build is the first compile of all of it. Play checks on [#3450](https://github.com/cybersicilian/exilecraft/issues/3450); leftovers on #3453-#3457; label `claude` marks Claude-held issues (Antigravity sweeps the rest oldest first). Compile risks, jar-blocked issues, work that exists only on Ian's Mac and the per-lane notes: [docs/handoff/issue-sweep-2026-12-13.md](docs/handoff/issue-sweep-2026-12-13.md).

**2026-12-12 entries** (Local Annal, Wayworks living worlds #3445, the pack's chest in every wood #3437, content cohesion waves, the Welkin's first wave #3393): [docs/handoff/current-state-2026-12-12-13.md](docs/handoff/current-state-2026-12-12-13.md).

**2026-12-11 entries** (exile/ambient, Larvikite Caverns and Marble Galleries #3411, Distant Horizons chunks, towns growing while away #3336, finds replacing structure chests #3322, starting tongues #3320, MineTorio bosses #1529, gem critters, pockets and finds #1512-#1514): [docs/handoff/current-state-2026-12-11.md](docs/handoff/current-state-2026-12-11.md).

**2026-12-10 entries** (endgame mods DE and Re:Avaritia, Ponder everywhere, research kits #1145, the pack's scenes #1257, atlas continuity #520, boss slice 2s, realms on the atlas and more): [docs/handoff/current-state-2026-12-10.md](docs/handoff/current-state-2026-12-10.md).

**8 and 9 December:** [docs/handoff/current-state-2026-12-08-09.md](docs/handoff/current-state-2026-12-08-09.md).

**1 to 7 December:** passes and summaries in [docs/handoff/history-2026-12.md](docs/handoff/history-2026-12.md) (its last section keeps the pointers to the per-pass files).

**Systems built earlier, waiting on a client look:** skills, meals, coins and shops, townsfolk, invasions, the Resonant Art, turrets, weather, irrigation, wires and the aesthetic pass; the list with its issues is in [docs/handoff/systems-awaiting-client-look.md](docs/handoff/systems-awaiting-client-look.md).

**Waiting on Ian:** the perk-tree draft ([#547](https://github.com/cybersicilian/exilecraft/issues/547)); the sickness cures ([#80](https://github.com/cybersicilian/exilecraft/issues/80) item 2, board card c-ac62c3). The rest of #80 is on main: First Aid's config, its wounds key unbound, sprint blocking inside vanilla's check (`client/SprintGate`), hit location left to First Aid (DESIGN-CALLS § Body follow-ups, #80); its medicines go to Core draughts in [#1796](https://github.com/cybersicilian/exilecraft/issues/1796).

## Additional triage

- Agents (pure Java, no game): [#3288](https://github.com/cybersicilian/exilecraft/issues/3288) small-medium: build the artifact material table from the pack's materials data; done when a new material reaches generated artifacts and `tools/artifacts/library.txt`. After 2026-12-15 (codex credits) or with PixelLab inpainting: [#3285](https://github.com/cybersicilian/exilecraft/issues/3285) large: draw the 357 artifact parts; done when `artparts.py check` is 357/357 and the preview reads at 1x.
