# Curve laws: the progression gate

Ian, 2026-12-11: "set up curve laws as well to make sure progression is all functional."

`LAWS.curve` (repository root) states what must hold; `PROOF.curve` proves it; `curve PROOF.curve` is the gate and
prints ALL PROOFS CHECK or SOME PROOFS FAIL. Ian owns `LAWS.curve`: agents propose laws and write proofs, they do not
edit or strike a law on their own. Run the gate before committing a change to recipes, the ledger or `gtnh.json`.

## How it fits together

1. `python3 tools/progression/curve_graph.py` gathers the facts into `curve/graph.curve`: ledger acts (seeds, including
   ambient fluids and bucket/block-derived fluid seeds), what each checked recipe consumes at its act (uses: inputs,
   fluids and stations), every live recipe making items, fluids or tags (roads, each with its ledger-placed station and
   whether it is a machine), and the parts. By default (`--scope pack`, #3235) uses cover every GTNH-style recipe plus
   every ledger-placed craftable item's earliest live recipe; `--scope gtnh` narrows uses to GTNH-style recipes only.
   `--explain` runs the same checks in Python and names what fails, since the gate only says that a law fails.
2. The script also searches out a certificate: when each thing is first in hand and by which road (or seed), in a rank
   order, and for each part its earliest machine road. Only roads and nodes transitively cited by `uses`, `certs`,
   `mcerts` and `parts` are emitted into `curve/graph.curve`, keeping the Curve proof compact without weakening checks.
   Curve does not search; it checks the certificate against the facts (each road's needs certified no later and at a
   lower rank), so a wrong certificate fails a law and can never make a false one hold. Tables are 15-bit tries keyed
   by id (up to 32,768 ids), and `inputs_ready` / `parts_by_machine` build `cert_tab` once per law.
3. `curve/progression.curve` is the checker; `curve PROOF.curve` evaluates each law on the facts. A proof is `{==}`:
   the law holds when the checker computes True.

## The laws (drafted 2026-12-11, for Ian's read)

- `inputs_ready`: every checked recipe (GTNH-style recipes and, in `--scope pack`, each ledger-placed craftable item's
  earliest live recipe) can be made at its act: everything it consumes — items, fluids and stations — is in hand by then.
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

## Whole-pack widening (#3235) and limits

- **Fluids as nodes:** `fluid:<id>` and `#fluid:<tag>` are extracted across Create (`filling`, `mixing`, `compacting`,
  `emptying`, `sequenced_assembly`), Oritech (`refinery`, `centrifuge_fluid`), Tinkers (`casting_table`, `casting_basin`,
  `melting`, `alloy`) and Celestech (`pem_electrolyzer`, `condensador`). Ambient fluids (`water`, `lava`, `milk`) seed at
  Act 0; bucketed and fluid-block items seed their corresponding fluids at their ledger acts.
- **Tech-mod stations placed:** Oritech, Immersive Engineering, TFMG, AE2, Celestech, Nuclear Science, Create addons,
  Tinkers, Farmer's Delight, Brewin' and Chewin', Ars Nouveau and Botania recipe types carry their ledger-verified
  station blocks instead of counting from Act 0.
- **Re-running the Curve gate:** regenerating `curve/graph.curve` and running `curve PROOF.curve` requires the full
  `pack-run/content-index` (from mod jars) and the `curve` binary on the main Mac; running `curve_graph.py` without the
  content index performs a dry-run Python check so the committed `curve/graph.curve` is never clobbered. Any new law
  still goes to Ian before entering `LAWS.curve`.
