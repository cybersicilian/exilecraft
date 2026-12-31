# Machine Frames and Physical Interfaces

[Project #3845](https://github.com/cybersicilian/exilecraft/issues/3845) · [Implementation Plan](http://exo/office/o-8c37e57a1983) · [Coverage Sheet](http://exo/office/o-f6c8ee59c050) · [Architecture Board](http://exo/office/o-29e8ff1e69d2)

## Construction Contract

The original patterns and controller IDs remain available. The alternate patterns in `exile/interface_frames.json` require **all** their F positions to be paid Machine Frames. The controller, size, layers, clearance, working parts and dedicated control cells stay fixed. A frame part label alone confers no rights. In the Fusion Reactor, several different keys have that label. Only the specified F positions participate. Positions in `required` remain structural.

| Alternate Pattern | Eligible | Fixed Frames | Additional Roles |
|---|---:|---:|---|
| Machine Shop | 4 | 0 | Input, output, receiver |
| Lumber Factory | 4 | 0 | Input, output, receiver |
| Sintering Furnace | 20 | 4 | Input, output, receiver, gas inlet |
| Fusion Reactor | 2 | 1 | Generator |

Layers increase upwards. Coordinates use zero-based x, y, z from the array origin. Rotate controller-relative offsets clockwise in quarter turns. Each eligible exposed horizontal face accepts one façade. Two accessible sides of one corner frame can hold two independently rated parts. Required positions, buried faces, dedicated parts and cells outside the selected pattern reject mounting. A missing or incompatible profile disables fitting.

After formation, hold a Machine Frame against a cell to inspect its roles. Use the actual part on a clear outward face to install or exchange it. Use the forming hammer to recover it. Sneak with a fitting for a preview. Empty hand reads the rating or operates the panel. A refit keeps the supporting block and inventory in place, invalidates the affected capability and returns the old part in Survival. Older fitted block states still load. An explicitly empty saved face stays empty.

## Structural Grades

| Act | Grade | Joinery | Grid | Frames | Pattern |
|---:|---|---|---|---:|---|
| 0 | Primitive | Workbench | 3×2 | 2 | `WSW/LWL` |
| 1 | Brass | Workbench | 3×3 | 4 | `RPR/S.S/RPR` |
| 3 | Bronze | Fine Workbench | 4×3 | 4 | `SRRS/P..P/SRRS` |
| 4 | Steel | Fine Workbench | 4×4 | 6 | `SRRS/RP.R/R.PR/SRRS` |
| 5 | Cobalt | Engineering Bench | 5×5 | 8 | `SRPRS/RR.RR/P...P/RR.RR/SRPRS` |
| 8 | Duratium | Grand Assembly Table | 6×6 | 12 | `SRPPRS/RSRRSR/PR..RP/PR..RP/RSRRSR/SRPPRS` |

In the first row W means planks, S stone and L leather. Metal grades use matching rods R, plates P and screws S. Dots mark empty places. File two rods for eight matching screws. A file can make rods from ingots before a rolling mill is available. A soft mallet also forms a Duratium plate. The Fine Workbench needs the joinery workroom and Carpenter's Table at Construction 20. The Engineering Bench requires Engineering 45 and the formed Grand Assembly requires Engineering 70. The joinery ladder and each recipe's Act both apply.

## Physical and Logical Ownership

The part retains the original block. The master owns the paid palette, supplies and process state. Each module reopens the existing native provider at its dedicated part. Missing owners, stale references, invalid positions, incompatible roles and closed faces deny access. The governor and the machine's own charge and process limits remain authoritative. The item, fluid and FE lanes count actual movement, including across repeat lookups within a tick. Successful transfers trigger directional particles. Model occlusion, actual animation and reach require client inspection.

| Interface Material | Act | Engineering | Items per Tick | Inlet mB per Tick | FE per Tick |
|---|---:|---:|---:|---:|---:|
| Brass | 1 | 5 | 1 | 250 | 2500 |
| Bronze | 3 | 15 | 2 | 500 | 5000 |
| Cobalt | 5 | 30 | 3 | 750 | 7500 |

Each of the three interface ratings has its own limits. A Cobalt receiver on a Brass frame can request 7,500 FE per tick. The controller and network can still accept less. The interface recipe pays for a matching Machine Core, specific working part, plates and fasteners. Structural frames use no cores. Electrical units remain 100 J per FE and 2,000 W per FE per tick at 20 TPS.

## Controls and Signals

Panel tiles connect along cardinal edges on one face and one master. A component starts with the existing operator plate. Subsequent tiles expand individual gauges. The server recomputes hit targets and uses the same Dusk operator handler. The client caches geometry for four ticks. Large surfaces still need instrument assignment, persistent preferences and full client tests.

A Charge Meter reports the actual controller buffer. A Charge Relay reads one receiving signal-wire color on its outward face, with wire side modes controlling flow. Distinct controllers sum joules and capacity. Multiple views of one controller count once. Ambiguous receiving colors and no valid reading give no request. Every five ticks the relay requests at or below 20%, stays latched until 80% and releases on missing data. The request feeds the host's existing redstone setting and a comparator. Hold takes precedence. Ordinary wire triggers still work. Break and rejoin, save and unload, safety and permission checks require server evidence.

## Reproduction and Evidence

Run from the repository root with Java 21, NeoForge 21.1.267 development artifacts and the Rust cache. Use the existing machine budget and testing queues.

```sh
python3 -B tools/multiblocks/industry.py
python3 -B tools/multiblocks/industry.py --csv > /tmp/exile-industry.csv
python3 -B tools/multiblocks/machine_frames.py --check
~/.local/bin/agent-check -- bash tools/multiblocks/check_interface_parity.sh /tmp/frame-trace.csv
```

Review additions, removals, altered definitions and missing evidence before refreshing `industry.lock` with `--snapshot`. Profiles and source references are partial. Candidates include cut recipes, overrides, XP rules, kits and repeated views of one machine. Neither raw row counts nor title-based guide joins confer playtest status.

The retained [transfer trace](interface-parity.csv) is a **component test**. Each line contains initial left and right FE, room in a 100 FE sink, the two limits, zero-based tick, request bit, remaining left and right FE and stored FE. Sweep 324 cases for six ticks, consume up to 13 FE before tick 2, serialize and restore on the Rust side, then compare every tick in order. Demand samples on ticks 0 and 5. The paired Java path uses NeoForge EnergyStorage, PowerTransfer and Manifold FactoryLine. Rust uses exile-sim Line with the same event sequence. Compare bytes exactly. SHA-256 is `4ce4a22ada673f2fc89332dcbbdee610d024907926a00f8df78cabbaf16c134f`.

Private NeoForge 21.1.267 GameTests exercised mounted hatches, blocked installation, material selection, tools, room tiers, stored state, panel exchange, two independent energy sources and actual machine output. Paired traces cover the Machine Shop, two Lumber Factory configurations, an Oritech powered furnace and a CelesTech resonant pulverizer. The native tests exercise their original controllers and required parts. A Survival route through every unlock, restart, multi-client and full client evidence remain separate checks. Preserve failures and keep predicted and observed traces separate.

## Remaining Work

- [#3846](https://github.com/cybersicilian/exilecraft/issues/3846) expands the source inventory to active recipes, tags, complete host dispositions and Survival routes.
- [#3847](https://github.com/cybersicilian/exilecraft/issues/3847) owns further patterns, Power Coupler, shafts, hand drive, laser paths, filters, independent animations, actual handoff and simulation parity. Preserve Oritech and CelesTech IDs and inventories. Verify add-ons, retained blocks and recipes on copied saves before considering a per-machine replacement.
- [#3848](https://github.com/cybersicilian/exilecraft/issues/3848) expands panel controls, numerical channels, combinators, mod adapters and performance measurements.
- [#3849](https://github.com/cybersicilian/exilecraft/issues/3849) retains client, migration, multiplayer and rollback evidence, then updates the wiki, illustrated Field Guide and PDF. This is private QA. No package or release is implied.
