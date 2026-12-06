# Design calls: signature challenges (2026-12-05)

Ian asked for a pacing pass so the ten acts tell the progression's story, then: "Each act should have a signature
technological challenge", and "Each act in the pacing should require a new type of challenge as well, not just 'get
more resources'." The result is [signatures.md](signatures.md): one required, challenge-framed node per act tab, each
a kind of problem no earlier act posed. These are the calls made on the way, each with the default applied and the
alternative named. **Ian kept the defaults** (2026-12-05: "Keep the defaults"), so they are settled.

| # | Call | Default applied | Alternative |
|---|---|---|---|
| S1 | What makes a challenge "new" | Each act names a *kind* of problem (siting, combining, balancing, transmission, routing, coordination, prospecting, purity, recursion, life support, synthesis); `signatures.py` fails two acts of one kind | Judge it per act in prose (unchecked) |
| S2 | Act 4, the Steel Age | **Routing** (`frogport`: a packager labels a box, a frogport down the chain catches it). Steel stays the act's required material, but making it is a bigger furnace (a repeat of Act 1's heat), and routing by address is a new question | Steel in the blast furnace as the signature (kind: containment of heat) |
| S3 | Act 5, the Alloy Age | **Coordination** (`timetable`: scheduled trains, and signals so two share a line). The scorched foundry repeats the smeltery; trains sharing track is new | The alloy foundry (`foundry`) |
| S4 | Act 8, the Void Age | **Recursion** (`autocraft`: patterns, and the network makes the parts of the parts). Built and required already | Fission (`reactor`, kind: containment; optional, ladder cell still wired, #938's lead lining has no item) |
| S5 | Act 10, the Starfire Age | **Synthesis**: the Starlit Lens for the Stellar Cannon's crown (Prismium at Starfire heat from Pyrrhium coils, ground in a clean room). New node `hollow_star/lens`, required, keyed on `exile_frontier:starlit_lens`, so it loads once the item exists ([#2284](https://github.com/cybersicilian/exilecraft/issues/2284)) | Charging the Cannon's four chargers with the Reach keys (already the Star's summoning) |
| S6 | Keystone acts | A signature's keystone items open in its act or the one before (a step the previous boss opens sits in the next tab), never earlier or later | Exactly its act |
| S7 | Act 2's balance | The steam node asks for **2 steam engines on one boiler**, which needs size, water and heat matched (two of each) | One engine (no balancing asked) |
| S8 | Act 3's magnets | `first_spark/magnet` is **required**: the alternator's poles are Magnetic Caves neodymium | A magnet-free alternator recipe |

Pacing fixes found by checking the keystones:

- **The alternator and electric motor were at Act 5** (ledger), so Act 3's "First Spark" had no generator. Cause:
  `act_audit.py` read overlapping glob rows first-match-wins while `build.py` reads last-match-wins, so graphite
  (`pantographsandwires:graphite_*`, Act 1, below the mod's `pantographsandwires:*` at Act 5) read as Act 5 and the
  `material-acts` move raised both. The audit now matches `build.py`; both are Act 3, Engineering 15 again.
- **The train schedule** sat at Act 4, a tab ahead of the trains it drives: pacing move `train-schedule` puts it at 5.
- **Goety's Sonic Boom Focus** (the Warden's own attack) sat at Act 5, before the Warden: it joins
  `frost-and-deep-foci` at Act 6.

What the volume curve still shows (`python3 tools/progression/pacing.py report`): Acts 0-3 hold most ledger rows and
Act 6 is a trough of real content, not misplaced rows. That is [#2285](https://github.com/cybersicilian/exilecraft/issues/2285).
