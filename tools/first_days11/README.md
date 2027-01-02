# First Days .11 Offline Check

Run `python3 -B tools/first_days11/check.py` and `python3 -B -m unittest discover -s tools/first_days11 -p 'test_*.py'`. The check reads the working tree only, creates no game state and checks selected guidance concepts and the presence of existing Java GameTest methods. A pass does not execute those methods or establish their assertions still work. Text checks deliberately allow rewording while retaining the named concepts.

## Gaps and Runtime Checks

- On matched integrated and dedicated .11 installations, follow food and advancement guidance unaided, perform a metal test, put stock on an anvil, place a crucible, and fire pottery while melting copper over the same Pit Kiln. Verify cooling, remelting and the later Kiln and Blast Furnace lining route. Check the Smeltery's construction, casting and role. Existing GameTests require an authorized game run.
- The alloy advancement `exile_core.adv.smithing.alloys.desc` tells players to melt two metals in the Smeltery without mentioning the Keeper's Crucible required by the progression ledger. Confirm the actual gate and correct the guidance in its owning gameplay/content task; this check does not assert the misleading text.
- These checks do not load saves or validate persisted IDs, defaults, migration, world state, inventories or mod data. Release remains blocked until populated disposable copies from .10.2 and each later prior build are tested on integrated and dedicated servers, including direct skips, chained upgrades, save/restart and rejoin. Preserve originals; see AGENTS.md and #3896.
- The assay kit guidance is a proxy for metal testing, not proof that every intended metal-test interaction or discovery route works. Verify the actual player path in game.
