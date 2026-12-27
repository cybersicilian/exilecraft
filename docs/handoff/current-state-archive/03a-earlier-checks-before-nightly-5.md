[← Current state detail (index)](../current-state-archive.md)

## Earlier checks before Nightly 5

**2026-12-23 · [#3698](https://github.com/cybersicilian/exilecraft/issues/3698)**. Installer binds rollbacks to name, file identity and SHA-256. Retain changed, failed, pinned and ambiguous archives. Nine temporary-profile tests. No live install or build.

**Weapon and mob play-check [#3515](https://github.com/cybersicilian/exilecraft/issues/3515) (12/20):** 12/22 · Seeded the common role for five sea creatures by behaviour and regenerated budgets. `python3 tools/progression/mob_budgets.py --check` passes (472 roles). Sandbox still denies shared build queue state creation and game-slot process inspection, so no build, GameTests, client checks, balance dump or timed fights ran. Boss health constants match 1500/2300/3450; silver, bronze, steel and manyullyn head data read 2.5/3.0/3.5/4.0. Resume #3515 with shared queue access.

**Kitchen pot [#3132](https://github.com/cybersicilian/exilecraft/issues/3132):** Separate ingredient slots, correct output detection and cold clock; expanded GameTest unrun. Verify with and without FD; multi-serving containers and collection remain open.

**Person opinion [#2314](https://github.com/cybersicilian/exilecraft/issues/2314):** Not implemented; [plan](../../plans/ck3-layer.md) records attribution constraints and build queue denial.

**Third-party Fathom spawns [#3681](https://github.com/cybersicilian/exilecraft/issues/3681):** Inventoried all 11 configured creatures and inspected several native predicate methods in `docs/fathom.md` using SHA-512 verified pinned jars. Placement registration, inherited checks and natural spawning remain unverified; the game-slot guard cannot inspect processes. Complete inspection and collect client evidence per creature.
**Landmark ledger [#3696](https://github.com/cybersicilian/exilecraft/issues/3696):** Reconciled; [details and remaining play checks](../../handoff/notes-2026-12-11.md).

**Boss health [#3517](https://github.com/cybersicilian/exilecraft/issues/3517):** Raised 20 Frontier entity health values and included 11 previously omitted bosses; all 28 yardstick entries are in their act windows. Yardstick includes a modeled summoner estimate, not a playtest. The Ender Dragon uses a vanilla entity and the three Echoes override entity health by variant; add their actual fight health paths to the budget and bring them onto the road. Java was not compiled and fights were not tested. Keep #3517 open.

**Hold shell and lamp polyps [#3674](https://github.com/cybersicilian/exilecraft/issues/3674):** Living shell, wet frame growth, renewable age-lit polyps, landmarks, assets and survival resources are implemented; offline truth-table and resource checks pass. Compilation, GameTests and client verification of growth, frame loss, fluid containment, lighting, drops and appearance remain open. See `docs/fathom.md` and handoff h-fa6e0e.

**Tread roads and caravans [#3678](https://github.com/cybersicilian/exilecraft/issues/3678):** Inspected waystations, road and caravan integrations, and the existing pack crab; recorded implementation constraints and verification steps in `docs/fathom.md`. No Tread routes or caravans were implemented. The game-slot guard refused process inspection, so in-game verification remains open.

- #3680: New Fathom towns select Deepsong; Tidetongue-born characters understand at least half. Mutual kin and a town GameTest are added. Code is uncompiled; run the GameTest and verify speech and comprehension in a Fathom town before closing the issue.

## Field trials and routes

**2026-12-27 · [Field trials](http://exo/office/o-dc77257d808e) · [#3705](https://github.com/cybersicilian/exilecraft/issues/3705).** c594a2d367 adds a priced half load, faded tracks and private Delve recall. It protects a single fork return and the opening shelf allowance. A receipt plus an unseen move can still look alike until a full count. e0956b7ac6 updates 27,093 entries in 531 systems. Maps matched d23d29704. Checked 17 Java files, two language files and bounded models. No build or play. [Prior trials](../current-state-archive.md) · [Shelf rules](../../economy.md).

**2026-12-27 · [#3700](https://github.com/cybersicilian/exilecraft/issues/3700) · [route guide](http://exo/office/o-fe5ba64ffd76).** d3ead1f20 adds sail and bearing crafts, corrects route dependencies and replaces step counters with instructions. The wiki shows wool-based sail crafting and labels iron and copper nugget alternatives for alloy. Check with `python3 -B tools/wiki/test_step_recipes.py`. Verified all 1,179 map entries across 11 acts and 21 trades using installed art. Run `python3 -B tools/wiki/test_advancement_art.py` too. Local only. Ledger and wiki share main, choice and side marks. Run `python3 -B -m unittest discover -s tools/advancements` and `python3 -B tools/wiki/test_map_roles.py`. Offline walk reached Act 10. Java parsed only. Check Ledger in the next build. [#3337](https://github.com/cybersicilian/exilecraft/issues/3337) still needs two players from Wake to rejoin. Previous alpha 44f91ba79 passed 467 omission checks.
