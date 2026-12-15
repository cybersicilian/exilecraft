# Vehicles (carts, gliders, built vehicles, trains, airships)

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design lives in
[progression/families/vehicles.md](../progression/families/vehicles.md) (the 15 vehicle mods, the act ladder, carts
like Eco, Paragliders, town yards), the ledger `docs/progression/ledger/vehicles.csv`, and DESIGN-CALLS.md
"vehicles". Roadmap rows: `docs/progression/plan-100.csv` (Kind=System, Item "Vehicles").

## What the system is

How you move yourself and your goods, one rung per act. Act 0: the wheelbarrow and hand cart (Exile Core on
AstikorCarts' physics; weighed holds, visible loads, tip onto stockpiles) and the Paraglider on the one stamina wheel,
riding updrafts. Act 1: supply cart, animal cart, plow and seed drill behind a draft animal. Act 3: built vehicles on
Create Aeronautics/Simulated/Offroad over Sable (physics assembler, wheels, tires, engines on the one fuel table).
Act 4: the borehead skid steer and excavator (the driver earns Mining), hot-air balloons, the jetpack hover pack (no
armour). Act 5: Steam 'n' Rails trains that burn fuel. Act 7: electric trains on pantographs. Act 8: levitite
airships. Towns park barrows and carts in a yard and their workers wheel barrows to work. Artillery (Create Big
Cannons) and turrets ride the same family from Act 3.

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | Built and landed: the act ladder's recipes and configs (gen_dp.py), carts like Eco (CartControls, Loads, HoldMenu, LoadPile), the wheelbarrow and town yards (TownVehicles), Paragliders' stamina wheel, updrafts and gusts, the jetpack's hover cap and `#exile_core:no_armor`, machine XP, the fuel table and goggle readout, the borehead's Mining (#30, #335, #544, #654, #912, #956, #970, #1858, #1860, #1861, #2246, #2502, #2607, #2608 closed) | Done in code |
| 2 | Wired into the Ledger, one node per rung: paraglider and barrow/cart (Act 0), supply cart (1), On Wheels (3), digging machine, hot air and hover pack (4), running a line, handcar, fuel tank, smart propeller (5), under the wire (7), airship (8) | Done 2026-12-11 (2aae80a8, 47d7e9e3): the `landfall/barrow` and `foundry_keeper/excavator` nodes added, and `landfall/ride` no longer asks for the Act 3 Copper Horn in an Act 0 tab; the rest were already there. Uncompiled data |
| 3 | Work heads for the industrial vehicles: skid steer and excavator bucket, dump-truck bed, garbage truck (Exile Core) | Built uncompiled by Antigravity in 76ed06af (`exile_core:loader_bucket`, `excavator_bucket`, `dump_bed`, `VehicleWorkHeadsGameTest`); #3071 open for their compile and close. The garbage truck waits on #16's bins (epic #381) |
| 4 | Towns draw hand carts and supply carts from the yard, not only barrows | Built uncompiled by Antigravity in 6eecf953; #1859 open for their check |
| 5 | Sealed hulls and underwater travel: trial Create Deep Seas or cut it | Antigravity lane, #2367 |
| 6 | Steam 'n' Rails' unofficial 1.21.1 port runs a train; CBC casts take Tinkers' molten metal; wires move no FE without a tensioner | Ian's build and play, #3219 |
| 7 | One flying airship's tick cost measured with the one-substep Sable config before keeping airships | Ian's build, #381 (the measuring steps are in the issue's 2026-12-11 comment) |
| 8 | Vehicle parts in every pack wood and metal: Steam 'n' Rails tracks in 55 pack woods, Bells & Whistles pilots, steps and grab bars in 9 metals (Exile Compat `trains/`, `tools/gen_train_parts.py`) | Written 2026-12-15, unbuilt: compile and TrainPartsGameTest owed, #958 (the jetpack half landed 0a8ddbc7) |
| 9 | Hooks that wait on other systems: cut Simulated's redstone accumulator and inductor when signal wiring lands; cut CBC's gas mask when the respirator modifier lands | Half done: the accumulator and inductor are `cut` rows (wiring S4, df386d19; #2498 closed). The Tinkers respirator modifier is written, not compiled (`exile_tinkers:respirator`, #935, 2026-12-13); the gas mask stays in `#exile_core:respirators` until the modifier is seen to keep out CBC's own gas, then it is cut |
| 10 | Ian's calls settled: airships across the Welkin cloud deck; the EntityCulling vehicle tick whitelist | Done 2026-12-11: ships fly through (#1607, b0895ae9, uncompiled: exile-compat `sable/ShipCrossing`; every Sable call it makes checked against the 2.0.6 jar with javap on 2026-12-12; needs a client flight check). EntityCulling ships its defaults plus 40 vehicle ids in `tickCullingWhitelist` (6ff67d7e, #1397 closed) |
| 11 | Docs current: this page, families/vehicles.md, the ledger | Done 2026-12-11 |

## Ian's calls (open)

- **#1607 Welkin airships.** Ian 2026-12-11 chose (1): move the Sable sub-level whole so ships fly through. Built
  uncompiled (exile-compat `sable/ShipCrossing`, `PlotShift`, `ShipCrossingGameTest`); docs/welkin.md (Gotchas).
- **#1397 EntityCulling whitelist.** Settled and applied: `pack/config/entityculling.json` ships the mod's defaults
  plus 40 vehicle ids (6ff67d7e). An F3 look in a client can confirm the ids.
- **#655 Paraglider at the loom.** Not a vehicles call: it waits on #1809 (whether the loom crafts at all), which
  decides 169 `exile:loom` rows. The paraglider stays on the stump until then.

## Percent

40% on 2026-12-12: the work heads (3) and yard carts (4) built by Antigravity, the wiring half of the
hooks (9) and both calls applied (10). Left: compiles and client checks for 1, 3, 4 and 10; #3219 and #381 (Ian's
build); #958 (build and GameTest); the gas mask's cut (#935, gear lane); #2367 (Antigravity).


30% before 2026-12-11 (plan-100.csv). 32% after the lane: the two missing Ledger rungs and this page. The agent work
in this system is done; what is left is three Antigravity rows (outcomes 3-5), Ian's build and play (6, 7, and
seeing outcome 1 in a client: about 20%), art (8), other systems' hooks (9) and two calls (10).
