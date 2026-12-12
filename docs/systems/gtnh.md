# System: GTNH-style recipes and Curve laws

Owner lane: gtnh (2026-12-11). Plan rows: `docs/progression/plan-100.csv`, Kind=System, Item "GTNH-style recipes and
Curve laws".

## What it is

Ian, 2026-12-10: "emulate a bit of GTNH in terms of recipes". Machines are built from parts (plates, rods, wire, screws,
each age's tier part), not raw ingots; better pieces and more steps give more output; byproducts feed the next chain.
The recipes are data: `tools/progression/gtnh.json` (`parts` rewrites, `recipes` new Create recipes under
`exile_core:gtnh/`, `ladders` yield ladders), written by `python3 tools/progression/gtnh.py` (table:
[gtnh.md](../progression/gtnh.md); calls: [design-calls-gtnh.md](../progression/design-calls-gtnh.md)). The lab's
industrial chemistry is `exile_core` `workshop_recipes/lab/industrial_chemistry.json`; the half-built assembly items are
`crafting/AssemblyKits.java`.

Curve laws check that this holds: `LAWS.curve` (Ian owns it), `PROOF.curve`, the checker `curve/progression.curve`
and the facts `curve/graph.curve` written by `tools/progression/curve_graph.py` ([curve-laws.md](../progression/curve-laws.md)).
`curve PROOF.curve` is the gate before landing recipe, ledger or `gtnh.json` changes.

Status 2026-12-11: about 50% at the start of this lane (everything written, nothing compiled or booted; #3234's
chemistry not written; the laws unconfirmed). After this lane: about 60%.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Parts batch: 105 machine recipes ask for parts; `gtnh.py --check` clean | Landed 2026-12-10 (d3c4dcec), not compiled. Boot check: **Ian's build** #3233 |
| 2 | Tier parts on lines: electron tube, capacitor, precision mechanism lines (grid 1, line 2, better line 4) and the half-built items | Landed, not compiled. **Ian's build** #3233 (JEI screenshot of the tube line) |
| 3 | Industrial chemistry: 16 lab recipes, byproducts feeding the next chain | Landed, not compiled. **Ian's build** #3233 |
| 4 | Follow-on chemistry (#3234): naphtha cracking to ethylene to plastic, creosote-bound graphite, Ostwald nitric acid into CBC's nitro acidifiers | Done 37dbe6c5 (#3234 closed), ids checked against the jars. Loading confirmed by the boot check, #3233 |
| 5 | Every yield ladder rises (`yields_rise`): ores, tier parts, graphite | Graphite ladder added 2026-12-11 (press 0.25 a coke dust, creosote 0.5) |
| 6 | The gate passes: `curve PROOF.curve` prints ALL PROOFS CHECK on the current graph | Passes 2026-12-11 on the gtnh-scope graph (37dbe6c5). The whole-pack scope has 1221 problems to file: #3235 (Antigravity) |
| 7 | Laws widened from the GTNH recipes to the whole pack | Antigravity's row, #3235 (curve_graph.py `--scope pack` landed in 970d6892) |
| 8 | Ian confirms the three drafted laws in `LAWS.curve` | **Ian's call** (plan row, #3235): keep or strike inputs_ready, parts_by_machine, yields_rise |
| 9 | Docs current: gtnh.md regenerated, design-calls-gtnh.md, curve-laws.md, this page | Current 2026-12-11 |
| 10 | Compiled and seen in game: boot log clean of these ids, tube line in JEI | **Ian's build** #3233 |

## Questions for Ian

- `LAWS.curve`: keep all three drafted laws (inputs ready by their act; parts machine-made by the act they are first
  needed; yields rise along a ladder)? Agents do not edit that file.

## Log

- 2026-12-11: system page written. #3234 written into `gtnh.json`: `mixing/cracking_ethylene` (250 mB `#c:naphtha` +
  250 mB water, superheated, to 250 mB `chemlib:ethylene_fluid`, Act 7), `compacting/polyethylene_sheet` (500 mB
  `#c:ethylene`, heated, to `oritech:plastic_sheet`, Act 7), `mixing/creosote_graphite` (2 `#c:dusts/coal_coke` + 100
  mB `#c:creosote`, superheated, to `pantographsandwires:graphite_ingot`, Act 4); `chemlib:nitric_acid_bucket` joined
  `#createbigcannons:nitro_acidifiers`. Ids checked in the jars: `c:naphtha` = `oritech:still_naphtha` (Oritech's tag),
  `c:creosote` = `immersiveengineering:creosote` (IE's tag), ChemLib fluids are `<name>_fluid` (FluidRegistry, and the
  pack's `c:ethylene` tag), the graphite and nitric acid bucket ids from the mods' lang files.
- 2026-12-11 (37dbe6c5): the widened checker's gtnh scope reported 7 failures (the capacitor line's sulphuric acid,
  placed by the ledger at Act 7). They were false: the item drain pours the scrubber's Act 1 acid into that fluid.
  `curve_graph.py` now also searches for a road for a need the ledger places later than its first use. Gate: ALL
  PROOFS CHECK on `--scope gtnh` (0 problems). The default `--scope pack` finds 1221 problems; filing them is #3235's
  work, so the committed graph stays gtnh-scoped.
