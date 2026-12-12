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
| 3 | Work heads for the industrial vehicles: skid steer and excavator bucket, dump-truck bed, garbage truck (Exile Core) | Antigravity lane, #3071 (epic #381; the garbage truck waits on #16's bins) |
| 4 | Towns draw hand carts and supply carts from the yard, not only barrows | Antigravity lane, #1859 |
| 5 | Sealed hulls and underwater travel: trial Create Deep Seas or cut it | Antigravity lane, #2367 |
| 6 | Steam 'n' Rails' unofficial 1.21.1 port runs a train; CBC casts take Tinkers' molten metal; wires move no FE without a tensioner | Ian's build and play, #3219 |
| 7 | One flying airship's tick cost measured with the one-substep Sable config before keeping airships | Ian's build, #381 (the measuring steps are in the issue's 2026-12-11 comment) |
| 8 | Vehicle parts in every pack wood and metal (Steam 'n' Rails tracks for redwood, rubber, date palm, mango; Bells & Whistles parts in tin, zinc, bronze, steel and the act metals) | Art after Dec 15, #958 (the jetpack half landed 0a8ddbc7) |
| 9 | Hooks that wait on other systems: cut Simulated's redstone accumulator and inductor when signal wiring lands; cut CBC's gas mask when the respirator modifier lands | #2498 (wiring), #935 (Tinkers respirator) |
| 10 | Ian's calls settled: airships across the Welkin cloud deck; the EntityCulling vehicle tick whitelist | Settled 2026-12-11: ships fly through (#1607, built uncompiled: exile-compat `sable/ShipCrossing`; needs a client check); EntityCulling ids in, F3 check on #1397 |
| 11 | Docs current: this page, families/vehicles.md, the ledger | Done 2026-12-11 |

## Ian's calls (open)

- **#1607 Welkin airships.** Ian 2026-12-11 chose (1): move the Sable sub-level whole so ships fly through. Built
  uncompiled (exile-compat `sable/ShipCrossing`, `PlotShift`, `ShipCrossingGameTest`); docs/welkin.md (Gotchas).
- **#1397 EntityCulling whitelist.** Add the pack's vehicles to `tickCullingWhitelist` so off-screen vehicles keep
  ticking on the client (the sweep leans yes). Not applied: the pack ships no `entityculling.json`, and writing one
  from scratch without the jar's defaults could drop the mod's own whitelist; the entity ids need F3 in a client.

## Percent

30% before 2026-12-11 (plan-100.csv). 32% after the lane: the two missing Ledger rungs and this page. The agent work
in this system is done; what is left is three Antigravity rows (outcomes 3-5), Ian's build and play (6, 7, and
seeing outcome 1 in a client: about 20%), art (8), other systems' hooks (9) and two calls (10).
