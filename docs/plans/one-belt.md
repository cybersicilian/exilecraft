# One belt: the engine spike and the ledger plan (#2369)

Ian, 2026-12-05: "I'd also like create's belts to underpin satiscraftory / minetorio / item logistics in general."
The frame is in [strategy.md § 3](strategy.md), and the default calls are in
[design-calls-strategy-1205.md](../progression/design-calls-strategy-1205.md). How the belt climbs the power ladder,
and the Lumen at the top, is in [belt-power.md](belt-power.md), with Ian's calls in
[design-calls-belt-power.md](../progression/design-calls-belt-power.md). This page holds the spike's result and the
plan for the ledger rows. **The rows have not moved yet.**

## The spike: graded belts run unloaded (done 2026-12-05)

The factory engine's rules (`libs/exile-sim/rules/src/factory.rs` and `factory_belt.rs`) now carry belts in a
`factory::Line`. A belt is never rebuilt. It has two axes, and each is fitted in place, so a re-fit keeps the belt's
cargo.

The **body** is what the belt carries (Ian by card, #2392). The drive runs the belt up to its body's cap.

| Body | Act | Cap | Items in a slot |
|---|---|---|---|
| kelp | 0 | 64 RPM | one |
| brass-laced | 2 | 128 RPM (even tunnel splits are the game's job) | one |
| steel mesh | 4 | 256 RPM | the funnel's full stack |
| sealed | 7 | 256 RPM (clean cargo is the game's job) | the funnel's full stack |

The **drive** is the grade, the part that runs the belt:

| Grade | Act | `Drive` | Speed | Draw |
|---|---|---|---|---|
| plain | 0 | `shaft {rpm}` | Create's rule: RPM / 480 blocks a tick, up to the body's cap | the stress network's, not the line's |
| Mk1, the drive pulley | 3 | `wire {power, draw, setpoint}` | a 256 RPM belt × setpoint / 15, up to the body's cap | its measured draw × the share of full speed it runs, from the electric grid's store |
| Mk2, the beam pulley | 7 | `beam {power, draw, setpoint}` | the same | the same, from the laser grid's store |
| Mk3, the Lumen | 9 | `lens {power, draw, hops, reversed}` | a sprint of 5.6 blocks a second | the beam's full measure at any length |

The Lumen has no body: its light replaces the body.

- **A belt** has its body (none for a lumen), its length (Create's limit of 20 blocks for a belt body; for a lumen, 32 blocks less a quarter of
  what remains at each mirror), its drive, its lanes, and how long a lumen's beam has been out.
- **A lane** carries one good from the store at its head (a funnel, depot, port or pipe) to the store at its tail.
  It loads whole stacks and keeps them in transit with their positions, each a gap behind the one ahead (a block on a
  belt; closer on a lumen, so its items move as fast as a full-speed belt's). A full tail backs the lane up. A Create
  belt has one lane of items. A lumen has one lane per good, so it carries items, fluids and gases at once (in mB for
  the last two). Creatures ride a lumen only while it is loaded, so the engine never holds them.
- **Power comes only from the grid the drive names.** The engine converts nothing; the motor and the receiver stay the
  only converters. A pulley short of power runs only the ticks it was paid for. With no power, or a setpoint of 0, the
  belt stops and holds what it carries. A reversed lens flows back toward the lens.
- **The Lumen's collapse** follows the same rule unloaded as loaded: once its beam has been out for the 2-second
  flicker (40 ticks), what it carries is lost, and a dark lens takes nothing on.
- **The harness**: the sim core checks a line with a Mk1 belt (on the wire at setpoint 11) and a Lumen whose beam
  runs out on the second day. It is checked over any cut on the clock's slices, through rows at any cut, run twice,
  and as the module runs it: two real hours with nobody playing on the unattended clock (`Pace::ECONOMY`), written to
  rows and read back after every run. The test is
  `simcore::tests::graded_belts_run_unattended_over_any_slice_cut_and_through_rows`. A second harness test re-fits
  the trunk from brass-laced to steel mesh, and its pulley to full, on the second day, in memory and on a line read
  back from rows. The cargo stays, and the line is exact over cuts and through rows after the re-fit:
  `a_refit_belt_keeps_its_cargo_over_a_cut_and_through_rows`. The belt's own tests are in
  `factory_belt_tests.rs`. A run is exact over any cut at whole steps, which every slice of the clock is.
- **The module**: a new `factory_belt` table holds each belt (length; body, drive and lanes as JSON; the dark
  ticks). A
  hand-over's line takes an optional `belts` list. A new table and an optional field need no contract bump
  (`simcore::contract`), and the factory system lists `factory_belt` among the rows the game reads.

Still to build in the game: Manifold measures each belt at hand-over and puts its stacks back at take-back (#2400),
plus the blocks themselves: the drive pulley (#2383), the beam pulley (#2386) and the Lumen Lens.

## The ledger plan

Each row below says what changes and why. The generated views (`cuts.md`, `map/ledger.json` and `map/map-data.json`)
are rebuilt from the CSVs afterwards. The new rows land when their blocks do.

**Moved 2026-12-06 (#2388):** every row below is in `ledger/factory-sim.csv` as planned, the matrix's
`satiscraftory:lanes` node is retired (the constructor and container trade on Create belts; the three grades are
Exile Core's `belt_pulleys` node, owned by #2383), and the views are rebuilt. The `exile_core` pulley and lens rows
still land with their blocks.

### Satiscraftory's lane belts are cut; the three grades take their place

| Row (`ledger/factory-sim.csv`) | Now | Plan |
|---|---|---|
| `satiscraftory:belt_mk1` Lane belt, Act 7 | recipe, Engineering 46 at the engineering bench | **cut** as a block, `replaced_by` "the drive pulley fitted to a Create belt, Act 3 (#2383)" |
| `satiscraftory:belt_mk2` Lane belt Mk2, Act 8 | recipe, Engineering 55 at the grand assembly table | **cut**, `replaced_by` "the beam pulley fitted to a drive pulley, Act 7 (#2386)" |
| `satiscraftory:belt_mk3` Lane belt Mk3, Act 9 | recipe, Engineering 65 at the grand assembly table | **cut**, `replaced_by` "the Lumen Lens, Act 9" |
| new `exile_core:drive_pulley`, Act 3 | — | **keep** (core block). Copper coil and brass in Create's pulley casing. Verb: **speed control**, Ian's pick: fitted in place of an end pulley, it drives the belt from a wire, and a signal sets its speed from stopped to full. |
| new `exile_core:beam_pulley`, Act 7 | — | **keep**. Silver and silicon on a drive pulley. Verb: **distance**: it runs the belt from a laser beam where no wire reaches, and keeps the speed control. |
| new `exile_core:lumen_lens`, Act 9 | — | **keep**. A silver lens, Act 9 parts and Oritech's superconductor. Verb: **carries anything through open space** (items, creatures, fluids, gases), bent by mirrors, through glass, reversible by a signal. |

The lane belts' throughput figures (60, 120 and 270 items a minute) and their recipes (plastic, steel, rubber
rollers, titanium) retire with them. Placed lane belts in old worlds stay registered but hidden, as the resource
nodes did.

### Routing on the one belt

| Row | Now | Plan |
|---|---|---|
| `manifold:splitter`, Act 7 | recipe, "lane belts are Act 7" | **cut**, `replaced_by` "Create's brass tunnel and smart chute (#2369)". The lanes are gone, and Create splits on its own belts. |
| `manifold:merger`, Act 7 | recipe | **cut**, `replaced_by` "Create belts merge at a funnel or a tunnel (#2369)". |
| `satiscraftory:build_gun`, Act 2 | verb: places buildings, lays lane belts, demolishes for a refund | **keep**. Drop "lays lane belts in a line" from its verb, since Create's belt connector lays belts. |

### Satiscraftory's machines meet Create belts

The miner, the biomass burner and every engine building (`satiscraftory:miner_mk1` and the rest) get this added to
their notes: "takes from and gives to Create belts, funnels and arms at its ports; no second item network (#2369)".
Mechanism: **fork**. A port exposes its item handler, and a Create funnel or belt end inserts into it or extracts from
it. On the engine, a port is a store at a lane's head or tail.

Changes to `matrix/factory-sim.json`:
- Retire the `satiscraftory:lanes` node ("Lane belts Mk1-3, splitters and mergers").
- The lab's link "inputs and outputs on lane belts" becomes "inputs and outputs on Create belts".
- Drop the lane belts' material links (Alloyed steel, TFMG rubber, Oritech plastic, ChemLib titanium).
- Add a belt node with the three grades and their links: Create's casing and brass, copper (Act 3), silver and
  silicon (Act 7), Oritech's laser grid and superconductor (Acts 7-9).

### MineTorio's bots meet the belt at depots

| Row | Plan |
|---|---|
| The 16 cut belt and inserter rows (`minetorio:transport_belt`, `inserter` and the rest) | Their `replaced_by` becomes "Create belts and arms, graded up the power ladder (#2369)". The lane-belt half of the old text goes. |
| `minetorio:roboport`, `logistic_robot`, `construction_robot` (Act 6) | **keep**. Add "loads from and unloads onto Create depots and belts (#2369)". Flying delivery and repair stay (#1335). |
| `minetorio:logistic_chest_*` (5 rows, Act 6) | **Default call: cut**, `replaced_by` "a Create depot as the bots' end: a filtered depot requests and an unfiltered one provides (#2369)". Strategy § 3 says no MineTorio chest network sits beside the belts. Mechanism: core-hook, so that a depot counts as a logistic end. Instead, the chests could be kept, since Create funnels already reach them. Record whichever stands in `design-calls-strategy-1205.md`. |

### What does not move

Create's packages, frogports and trains (Acts 4-5) and AE2 (Acts 7-8) keep their rows. Belts are Create's job, and
storage and recursion are AE2's. Pipes stay the way to move fluids in bulk.

## Next steps

1. Move the rows above in one pass, and rebuild the generated views (#2388).
2. Build the game seam: Manifold hands belts to the engine and takes them back (#2400).
3. Build the blocks: drive pulley (#2383), beam pulley (#2386), Lumen Lens (its issue is being filed by the
   belt-power session), and the four bodies (#2392).
