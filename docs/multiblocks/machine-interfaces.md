# Machine Frames and Physical Interfaces

[Project #3845](https://github.com/cybersicilian/exilecraft/issues/3845) · [Implementation Plan](http://exo/office/o-8c37e57a1983) · [Coverage Sheet](http://exo/office/o-f6c8ee59c050) · [Architecture Board](http://exo/office/o-29e8ff1e69d2)

## Construction Contract

The [layout inventory](frame_layouts.csv) lists 105 fixed designs. 90 have formed controllers. Thirteen defense structures and two workrooms use separate, unformed logic. Each row includes the selected size, minimum structural grade, number of frame blocks, fixed braces, exposed horizontal faces, mapped connections, upgrade and an alternative layout. Each example places the operator and all required transports together. An extra route can feed the same store or add a second control tile. A +2 suffix marks a second fitting. The Control Panel reads charge on powered machines, leaving the former meter face clear for expansion. Other drawings can use a Signal Interface. The compact riddle reserves its chime and shows both an extra inlet and a signal route in separate examples. Each route needs two clear cells. Controls need a two-deep aisle from the floor to eye height. Raw spares count eligible faces beyond required fittings. Remaining routes use the smaller count after the two sample installations. These are geometric checks. Particular pumps, powered connectors, player reach and recipe paths still need in-world verification.

Original structures and IDs remain loadable. Select the modular drawing before construction. A drawing can use existing uprights or footings. Where those cannot carry all the fittings it specifies a fixed lower course. Two vertical supports keep the hopper column open for washing and dissolving. A partial course prevents the upper structure from forming on its own. The well, anvil, drives, doors and retained workstations keep their functions. Changes of size or orientation require rebuilding.

Each interface is a paid panel on a real frame. The frame stays in place when the face changes. A corner can carry separate panels facing different directions. Greater structural strength leaves the rating of a mounted hatch unchanged. Digits in the inventory are absolute drawing coordinates in x, y, z order, beginning at zero. Layers build upwards from the bottom and increase towards the south in z. Each connection uses an outward horizontal face named N, E, S or W. The shared game and simulation file uses controller-relative offsets. Rotate a whole arrangement by quarter turns.

Right-click a clear exposed face with a fitting to install it. A complete structure can hold paid parts before formation. They become active on a successful hammer strike. Sneak with the fitting to preview. Use the forming hammer on a fitting to recover it. A second input or receiver shares the same controller stock or charge. A distinct drain routes to a native fluid output. Cables cannot continue to use an old handler after the part changes. The server retains per-face rate spending across a save within the same tick.

## Structural Grades

Each drawing sets a minimum Machine Frame grade. You can mix grades in the same build. For example, a Machine Shop accepts Steel, Cobalt and Duratium in any combination. A single Bronze frame prevents formation, even if every other frame is Duratium. The mounted panel sets its own transfer rate.

The `minimum_grade` field sets the first permitted grade. Older drawings name it first in `grades`. The rest of the list is generated for older readers. Both the game and Exile Sim accept every grade from the minimum upwards.

| Act | Grade | Joinery | Grid | Frames | Pattern |
|---:|---|---|---|---:|---|
| 0 | Primitive | Workbench | 3×2 | 2 | `WSW/LFL` |
| 1 | Brass | Workbench | 3×3 | 4 | `RPR/SFS/RPR` |
| 3 | Bronze | Fine Workbench | 4×3 | 4 | `SRRS/PF.P/SRRS` |
| 4 | Steel | Fine Workbench | 4×4 | 6 | `SRRS/RPFR/R.PR/SRRS` |
| 5 | Cobalt | Engineering Bench | 5×5 | 8 | `SRPRS/RR.RR/P.F.P/RR.RR/SRPRS` |
| 8 | Duratium | Grand Assembly Table | 6×6 | 12 | `SRPPRS/RSRRSR/PRF.RP/PR..RP/RSRRSR/SRPPRS` |

F is one Wooden Frame for the Primitive batch. Each metal batch takes one Machine Frame from the preceding row. In the first row W means planks, S stone and L leather. Metal grades use matching rods R, plates P and screws S. Dots mark empty places. File two rods for eight matching screws. A file can make rods from ingots before a rolling mill is available. A soft mallet also forms a Duratium plate. The Fine Workbench needs the joinery workroom and Carpenter's Table. Fit a 5×5 pattern at the Engineering Bench and a 6×6 pattern at a formed Grand Assembly Table. The joinery ladder and each recipe's Act both apply.

## Physical and Logical Ownership

The part retains the original block. The master owns the paid palette, supplies and process state. Each module reopens the existing native provider at its dedicated part. Missing owners, stale references, invalid positions, incompatible roles and closed faces deny access. The governor and the machine's own charge and process limits remain authoritative. The item, fluid and FE lanes count actual movement, including across repeat lookups within a tick. Successful transfers trigger directional particles. Model occlusion, actual animation and reach require client inspection.

## Panel Assembly and Transfer Limits

All eleven fittings follow the structural grades and grids above. Craft one fitting per assembly.
An Input Hatch draws stock down through its throat. An Output Hatch has its drive above the
discharge belt. The Fluid Hatch seats a valve or pump between seals. The Power Receiver and
Generator Module put their contacts on opposite ends. A Control Panel operates the machine,
reads charge and switches on charge thresholds. The Drain Hatch exports
liquid or gas. The Signal Interface processes numerical channels. The Hand Crank and Mechanical
Power Receiver drive the mechanism directly. The Alternator Module converts shaft work to charge.
Each tier has its own trim and one to six marks.

| Grade | Base | Items/t | mB/t | FE/t |
|---|---|---:|---:|---:|
| Primitive | Wooden Frame | 1 | 125 | 625 |
| Brass | Brass Machine Core | 2 | 250 | 2,500 |
| Bronze | Bronze Machine Core | 4 | 500 | 5,000 |
| Steel | Bronze Machine Core | 8 | 1,000 | 8,192 |
| Cobalt | Cobalt Machine Core | 16 | 2,000 | 16,384 |
| Duratium | Cobalt Machine Core | 32 | 4,000 | 24,576 |

The mounted part sets the face limit. You can retrofit a higher grade on an existing structure.
Each step halves the time to move a 64-item stack or fill the Sintering Furnace's 8,000 mB tank
under ideal conditions. The last three power ratings cover one, two and three Fusion Reactor
rings at full output. One standard wire connection carries at most 10,000 FE/t. To draw full
power over those wires, use independent connections and enough compatible faces. A machine
can still limit individual transfers and shared storage. Energy units are 100 J per FE and
2,000 W per FE/t at 20 TPS.

The [direct construction bills](frame-prices.csv) count the whole crafts needed for each structural
drawing, including surplus frames. They exclude machine-specific parts and paid interfaces. Wooden
Input and Output Hatches move at most one item every eight ticks. The basic Wooden Operator Panel
stays mounted on its frame. The six graded Control Panels also work as detached information displays.

## Controls and Signals

Panel tiles connect along cardinal edges on one face and one master. A component starts with the existing operator plate. Subsequent tiles expand individual gauges. The server recomputes hit targets and uses the same Dusk operator handler. The client caches geometry for four ticks. Large surfaces still need instrument assignment, persistent preferences and full client tests.

The highest fitted Control Panel sets the controls for the whole machine. Extra panels extend
the display. A loose Info Panel reads the machine remotely and grants no upgrades.

| Grade | New Control | Maximum Batches With Chambers |
|---|---|---:|
| Primitive | Local charge in joules and a 20–80% switch | 1 |
| Brass | Choose 10–40%, 20–80%, 35–65% or 60–90% | 1 |
| Bronze | Select red, blue, green or yellow Signal Wire | 1 |
| Steel | Require low charge for 1, 5 or 10 seconds before starting | 2 |
| Cobalt | Require both wired and local requests, or accept either | 4 |
| Duratium | Request work 15, 30 or 60 seconds before projected low charge | 8 |

Enable **Charge Request** and choose **On Signal** to start at the bottom of the band and
stop at the top, or **No Signal** for the opposite behaviour. **Hold** always wins.
The request also drives a comparator on the highest panel. External redstone still counts.
A charge source needs a readable buffer. Missing readings cancel that source's request.
The controller samples every five ticks. Early starts use the last second of net drain.
The upper cutoff always releases the request.

Connect Signal Wire to the outward face of a fitted panel. The selected colour reads the first
connected panel with valid remote readings, subject to the wire's side modes. Each distinct
remote controller contributes its stored joules and capacity once. The reader excludes its
own store. Existing Charge Meters and Charge Relays keep working until recovered. Recovering
one or fitting one from inventory gives a Control Panel of the same grade.

## Parallel Batches

A modular machine starts with one batch. Place a **Processing Upgrade** against the machine
to add a chamber. Brass, Bronze and Cobalt each add one, with different energy costs.
A compatible **Auxiliary Chamber** assembly can supply several chambers through its core.

**Parallel Batches** shows the usable batch count over the control limit. Automatic uses
the lowest of installed capacity, panel grade and machine limit. Select a lower count to
conserve stock. In Manual mode all batches share a plan. In Queue mode each active lane
can run its own order on the same cycle. Every pass needs inputs, power and output space.
Conventional builds keep their original upgrade rules.

| Multiblock | What Runs Together |
|---|---|
| Machine Shop | Up to eight pieces per pass, with a separate metal and parts plan per lane |
| Lumber Factory | Log batches, paid one log at a time |
| Sintering Furnace | Separate charges of feedstock, argon and power |
| Latex Works | More sheets drying together on the racks, each paid for before pressing |
| Deep Bore | Up to two separately powered cuts, limited by the beam buffer |

A Cobalt Control Panel on a Machine Shop reads 1/4 with no upgrades, 2/4 with one extra
chamber and 4/4 with three extra chambers. With power for 11 pieces and two passes available,
the shop cuts 11. With room for just one full pass it cuts eight. Removing an upgrade leaves
sheets already drying in place. Manual operations, cloning and fusion keep their existing limits.

## Production Orders

Open **Process** or **Setup** on a modular machine. Select **Hold** while arranging work
if the machine already has supplies. Hold a sample and choose **+ Lane 1** to append
an order using the current plan. The sample stays in your hand. Select the input to
cycle loaded materials with an empty hand, or right-click it for **Any**. Change
the plan, mode and quantity directly on that row. Right-click to cycle backwards.
Changing the recipe, input, mode or quantity restarts that order's count. Use ↑ to
move an order up one place and × to remove it. Select **Run** to resume.

| Control Panel | Orders |
|---|---|
| Primitive | Manual operation |
| Brass | One counted order |
| Bronze | Four orders in sequence. Repeat sends a completed order to the back |
| Steel | Two independent lanes of four orders each |
| Cobalt | Four lanes. Choose Normal, High or Urgent priority and Maintain a stock target |
| Duratium | Eight lanes. Set Always, On Signal or No Signal per order. Auto Assign lets ready orders use idle chambers |

The strongest fitted panel sets the limit. A lane marked **Needs Chamber** keeps its
orders until capacity returns. The Deep Bore supports two lanes at most. Removing a
panel parks unsupported orders. Choose **Manual** to use the ordinary plan while
keeping the lists. An empty queue stops starting work. Sheets already hung still dry
and press.

For example, load oak and spruce on the same Lumber Factory deck. Set lane 1 to make
boards from eight oak logs and lane 2 to make slabs from four spruce logs. With a Steel
panel and one Processing Upgrade, the saw can work both orders each cycle. If the oak
runs out, the spruce continues. Stock, power and output space are shared. A blocked
order waits at the front of its own lane. Equal priorities take turns going first.

**Make** and **Repeat** count metal pieces, logs, powder batches, sheets hung or bore
cuts. **Maintain** checks the first product in local output storage. A satisfied target
lets later orders run until the stock falls. A single recipe can yield several items.
Latex Works counts sheets drying towards its target. Each batch keeps its own drying
deadline. A Deep Bore requires a matching installed lens on its linked line for a
pinned order. A fluid target counts full cuts of the selected fluid.

Loaded batch machines wake on their scheduled tick. After a missed deadline they use the next staggered poll and schedule forward once. The mill, signal line, restart, wet process and vessel comparisons use the same rule in Exile Sim. Historical client recordings retain their original polling rule. The reference files below predate the new timing and grade limits.

## Reproduction and Evidence

Run from the repository root with Java 21, NeoForge 21.1.267 development artifacts and the Rust cache. Use the existing machine budget and testing queues.

```sh
python3 -B tools/multiblocks/frame_designs.py
python3 -B tools/multiblocks/industry.py
python3 -B tools/multiblocks/industry.py --csv > /tmp/exile-industry.csv
python3 -B tools/multiblocks/machine_frames.py --check
python3 -B tools/multiblocks/check_panel_recipes.py
~/.local/bin/agent-check -- bash tools/multiblocks/check_interface_parity.sh /tmp/frame-trace.csv
```

Review additions, removals, altered definitions and missing evidence before refreshing `industry.lock` with `--snapshot`. Profiles and source references are partial. Candidates include cut recipes, overrides, XP rules, kits and repeated views of one machine. Neither raw row counts nor title-based guide joins confer playtest status.

The retained [transfer trace](interface-parity.csv) is a **component test**. Each line contains initial left and right FE, room in a 100 FE sink, the two limits, zero-based tick, request bit, remaining left and right FE and stored FE. Sweep 324 cases for six ticks, consume up to 13 FE before tick 2, serialize and restore on the Rust side, then compare every tick in order. Demand samples on ticks 0 and 5. The paired Java path uses NeoForge EnergyStorage, PowerTransfer and Manifold FactoryLine. Rust uses exile-sim Line with the same event sequence. Compare bytes exactly. SHA-256 is `4ce4a22ada673f2fc89332dcbbdee610d024907926a00f8df78cabbaf16c134f`.

[Server checks and repeat instructions](../../tools/multiblocks/gametest/README.md) cover placement, tags, tools, powered recipes, machine output and failures. T16 passed 20 required tests. The compact set loaded 70 Core designs. It omits the two processes requiring Frontier materials and the 18 companion definitions. The geometry checks include every design and four rotations. A passing geometry check cannot establish loaded block behavior.

The [reboot observations](evidence/restart/restart-server.csv) and [predictions](evidence/restart/restart-simulation.csv) record 262 tick steps and two initial samples. They matched through a pause, save, shutdown, verified copy, reload and restart. A separate unloaded part was refunded exactly once. Each GameTest server starts fresh level metadata. The two launch clocks are independent inputs. The test covers chunk and dimension storage. A normal dedicated world clock requires its own check.

## Native World Upgrade

In a private NeoForge 21.1.267 GameTest world, the Oritech furnace and the CelesTech Resonant Pulverizer ran together for 25 ticks. A second JVM loaded a checksum-verified copy of all 29 world files. The only jar change was the Oritech fork from 1.2.14 to a private 1.2.15 candidate. CelesTech reported 0.601.2 in both processes. GameTest starts a fresh world clock. The comparison uses working ticks and records the load interval separately.

| Controller | Live Ticks | Completed At | FE Spent | Differences |
| --- | ---: | ---: | ---: | ---: |
| Powered Furnace | 400 | 67 | 3,886 | 0 |
| Resonant Pulverizer | 750 | 400 | 12,000 | 0 |

[Server](evidence/migration/native-server.csv) · [Independent Simulation](evidence/migration/native-simulation.csv) · [World And Load Boundary](evidence/migration/inputs.json) · [Comparison](evidence/migration/native-comparison.json)

The initial 1.2.15 check found that the new plain-core policy disconnected previously working 1.2.14 cores. The compatibility reader checks the saved section palette before the loader adds a default port property. A legacy core keeps its existing access only when the controller still lists it. Explicit roles, the new plain state and ambiguous palettes receive no exception. A wrench change closes all cached old handlers. The test checks the controller, core, upper part, all six sides, fresh sealed core, all six wrench positions, inventory and energy.

On read, the pulverizer retained its recipe ID and exactly 25 work units. Its normalized display temporarily read zero and its upper member was unavailable before the mod's load callback. One startup sample had no change. By the first processing tick both parts exposed all expected faces and progress agreed with the uninterrupted run. No player save was opened or rewritten. This exercise covers these two native constructions in a controlled world. Full-pack behavior and older saves with different mod histories remain separate checks.

## Numerical Control

[Signal Reference](evidence/controls/inputs.json) · [In Game](evidence/controls/signal-server.csv) · [Exile Sim](evidence/controls/signal-simulation.csv) · [Comparison](evidence/controls/signal-comparison.json)

All 21 tests in the controlled run passed. Each of the two faces reported the same shared output table. One interlock stopped work at high stock, failed closed on loss of its signal and obeyed Hold despite demand. The wired Lumber Factory produced 72 oak planks from 12 stripped oak logs using 4,800 FE. A reserve left one on the table and 71 in the destination. Across 550 recorded ticks, the independently configured Rust factory simulation matched all 14 fields per tick. The reference machine and native tests added 1,815 matching observations in the same run. Fifteen edited copies of the logs were rejected. This test used two server-side fake players and a live wire network.

## Manual Operation

[In Game](evidence/manual/hand-server.csv) · [Exile Sim](evidence/manual/hand-simulation.csv) · [Comparison](evidence/manual/hand-comparison.json) · [Fixture](evidence/manual/inputs.json)

The first operator fixture moved gravel but produced no flint. After selecting the empty slot and passing the held stack, the survival server player paid for four turns. The controller stayed still through Hold, refused an out-of-reach attempt and recovered after the crank was taken off and refitted. The initial 40-tick recovery fell to 36 with steady timing. Engineering 50 and steady timing together reduced it to 32. All 196 states, amounts and costs matched the Rust simulation. This used an embedded test connection.

## Create Power

| Rig | Minecraft | Exile Sim | Comparison |
| --- | --- | --- | --- |
| Gravel Riddle | [Shaft](evidence/rotation/rotor-server.csv) | [Work](evidence/rotation/rotor-simulation.csv) | [242 ticks](evidence/rotation/rotor-comparison.json) |
| Shared receiver | [Alternators](evidence/rotation/dynamo-server.csv) | [Charge](evidence/rotation/dynamo-simulation.csv) | [242 ticks](evidence/rotation/dynamo-comparison.json) |

The [fixtures](evidence/rotation/inputs.json) matched at every observed tick. The direct shaft used 2,432 J for two pieces of flint, including 32 J lost at disengagement. Two alternators supplied 16,000 FE from 1,836,544 J of shaft work, accounting for 236,544 J of heat. Both unloaded when the shared battery filled. The sources were Creative Motors used as controlled test equipment.

## Remaining Work

- [#3846](https://github.com/cybersicilian/exilecraft/issues/3846) expands the source inventory to active recipes, tags, complete host dispositions and Survival routes.
- [#3847](https://github.com/cybersicilian/exilecraft/issues/3847) owns further patterns, Power Coupler, shafts, hand drive, laser paths, filters, independent animations, actual handoff and simulation parity. Preserve Oritech and CelesTech IDs and inventories. Verify add-ons, retained blocks and recipes on copied saves before considering a per-machine replacement.
- [#3848](https://github.com/cybersicilian/exilecraft/issues/3848) expands panel controls, numerical channels, combinators, mod adapters and performance measurements.
- [#3849](https://github.com/cybersicilian/exilecraft/issues/3849) retains client, migration, multiplayer and rollback evidence, then updates the wiki, illustrated Field Guide and PDF. This is private QA. No package or release is implied.
