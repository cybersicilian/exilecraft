# Curve laws: the progression gate

Ian, 2026-12-11: "set up curve laws as well to make sure progression is all functional."

`LAWS.curve` (repository root) states what must hold; `PROOF.curve` proves it; `curve PROOF.curve` is the gate and
prints ALL PROOFS CHECK or SOME PROOFS FAIL. Ian owns `LAWS.curve`: agents propose laws and write proofs, they do not
edit or strike a law on their own. Run the gate before committing a change to recipes, the ledger or `gtnh.json`.

## How it fits together

1. `python3 tools/progression/curve_graph.py` gathers the facts into `curve/graph.curve`: ledger acts (seeds), what each
   GTNH-style recipe consumes at its act (uses), every live recipe that makes one of those things or one of the parts
   (roads, each with its stations and whether it is a machine), and the parts. `--explain` runs the same checks in
   Python and names what fails, since the gate only says that a law fails.
2. The script also searches out a certificate: when each thing is first in hand and by which road (or seed), in a rank
   order, and for each part its earliest machine road. Curve does not search; it checks the certificate against the
   facts (each road's needs certified no later and at a lower rank), so a wrong certificate fails a law and can never
   make a false one hold. Tables are bit tries keyed by id. The gate takes about 40 s; the first design, a closure
   computed inside Curve, took over an hour.
3. `curve/progression.curve` is the checker; `curve PROOF.curve` evaluates each law on the facts. A proof is `{==}`:
   the law holds when the checker computes True.

## The laws (drafted 2026-12-11, for Ian's read)

- `inputs_ready`: every GTNH-style recipe (parts batch, tier-part lines, the lab's industrial chemistry) can be made at
  its act: everything it consumes and every station it runs on is in hand by then.
- `parts_by_machine`: every part those recipes consume has a machine road by the act it is first needed (mass
  production, not only hand roads). Tinkers casting tables count: the smeltery casts plates, gears, wire and rods.
- `yields_rise`: along every yield ladder (`ladders` in `tools/progression/gtnh.json`), each more complex road comes no
  earlier than the one before and gives strictly more (GregTech's rule). Ladders today: lead, zinc, nickel and cobalt
  ingots a raw ore (smelting 1, the lab's chains 1.5 plus byproducts) and electron tubes, capacitors and precision
  mechanisms a craft (grid 1, Act 2-3 line about 2, Act 4-7 line about 4).

## What the first run caught (fixed 2026-12-11)

- `#c:screws` was an empty tag: every recipe asking for screws was uncraftable. `satiscraftory:screws` is now in it.
- The zinc retort used coke (not placed by Act 2): it uses charcoal.
- Nickel chloride sat at ring 3, four acts before nickel ore (Act 7): ring 7.
- Haber had no nitrogen: liquid air is fractionated at the lab (`exile_core:lab/fractionate_air`, Act 8).
- Fire control asked for the cut observer (now an electron tube); the AE2 molecular assembler for the cut crafting
  table (now a crafting stump).

## Limits

The graph covers the GTNH-style recipes and the roads behind them, not the whole pack yet. Fluids are not followed
(a filling step's fluid is assumed in hand). A tech mod's own machine types (Oritech, IE, TFMG and others) count as
machine roads without their station placed. Widening the uses to every recipe is the next law (#3235).
