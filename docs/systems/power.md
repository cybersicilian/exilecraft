# Power, factories, Create, wiring and research

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). The roadmap rows are
`docs/progression/plan-100.csv` (Kind=System, Item "Power, factories, Create, wiring and research"). Design lives in
[progression/design-calls-power-tiers.md](../progression/design-calls-power-tiers.md),
[design-calls-laser-power.md](../progression/design-calls-laser-power.md),
[design-calls-belt-power.md](../progression/design-calls-belt-power.md), [plans/belt-power.md](../plans/belt-power.md),
[plans/one-belt.md](../plans/one-belt.md) and [plans/hbm-port.md](../plans/hbm-port.md).

## What the system is

How a player powers and automates: Create's kinetics first (Acts 0-2), then wire (Immersive Engineering's coils on the
HV pylons, the Electric Heater, the drive pulley; Acts 3-6), then the laser grid (the Oritech fork's emitter, mirror,
switched mirror, receiver, the beam pulley; Act 7-8), and the Lumen, a hard-light conveyor (Act 9). Create's belt is
the one item belt at every tier; Oritech, CelesTech and AE2 machines replace Create machines in place and keep Create's
logistics. Manifold, the factory engine, runs lines unattended (belts, power, pollution) and carries research: labs fed
by Create-made kits finish MineTorio-format technologies that unlock patterns. Wiring (Terraria-style) is to replace
redstone parts. HBM's Nuclear Tech port is the Act 6-9 nuclear branch.

Pieces: `mods/exile-core/.../compat/belt` (drive and beam pulleys, belt bodies), `.../power/lumen` (the Lumen),
`.../compat/ae2/BeamCharge` (beam sinks), `mods/oritech` (fork, change 13: laser grid), `mods/manifold` (engine,
research), `mods/exile-compat/.../manifold` (Create belts and labs into the engine), `libs/exile-sim/rules/src/factory*.rs`
(the unattended engine), `mods/hbm-ntm` (nuclear), ledgers `docs/progression/ledger/create-*.csv`, `late-tech.csv`,
`factory-sim.csv`.

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | The power ladder is built in code and data: Create kinetics, IE wire on the HV pylons, Electric Heater, drive pulley (Mk1), laser grid with mirror, switched mirror and receiver, beam pulley (Mk2), the Lumen (Mk3) | Landed, uncompiled. The Oritech fork is not built or shipped: #267 (Ian's build) |
| 2 | One belt (#2369): Create's belt is the only item belt; lane belts, splitters and mergers cut; a Lumen goes with a Manifold line and runs unattended | Belt grades and the engine done; the Lumen goes with a line unattended (ad66704f4b, #3178 closed, uncompiled; fluids and gases #3366). Satiscraftory ports and MineTorio roboports at Create depots remain under #2369 |
| 3 | One role per wire and pylon (#1399): CelesTech machines read Oritech's addons; the HV pylon arm takes IE's HV connector | Ian's calls made 2026-12-01; code open in #1399 (a mixin in CelesTech's machines; the pylon arm's connector) |
| 4 | Research on the engine (#1145): lab, eight kits, 78 technologies, unlocks as world patterns, a Ledger research page | Landed uncompiled (b3631033, 9d1f7732, 5d9c400e). Open: #3257 unload stop and #3256 page (Antigravity), #3255 sprites (art), #3258 big batch (Ian's call) |
| 5 | Wiring replaces redstone (#2498): each `hook` row built, cut or merged | Open, epic. The switched mirror (#1346) is built and waits on its GameTest |
| 6 | The engine's tests pass so jars build with tests: `buildMods` without `-x test` | #3213 (Antigravity row) |
| 7 | Nuclear: HBM slices 1-4 landed; slices 5-8 decided and built or cut; Nuclear Science wired as radiochemistry | Slices 1-4 landed. #2527-#2530 wait on Ian's call; #2889 (Antigravity row) |
| 8 | Seen in game: Oritech fork in the pack, `ManifoldResearchGameTest`, `LaserGridGameTest`, Steam 'n' Rails and pantographs | Ian's build: #267, #1145, #1346, #3219 |
| 9 | Art: formed models, Oritech retexture and role marks, coal burner look, kit sprites | Art after Dec 15: #3210, #268, #2971, #917, #3255 |
| 10 | Docs current: this page, the design calls and plans above | This page 2026-12-11 |

## Status

2026-12-11: about 48% before this lane, about 50% after (the Lumen unattended landed, uncompiled; nothing of the laser
grid or the Lumen seen in game). Agent work left: #3366 (Lumen fluids), #1399 (CelesTech reads Oritech addons; pylon arm
takes IE's HV connector), #2369's Satiscraftory and MineTorio ports, #2498 (wiring hooks). The rest waits on Ian's calls,
his build, art, or the Antigravity rows.

## Ian's open calls in this system

- **#2369, belt and pylon roles across CelesTech, Oritech and IE.** The roles are already set by his own calls
  (belts: Create's belt with drive, beam pulley and Lumen grades, 2026-12-05; pylons: IE's wire on the HV pylons,
  utility pole cut to IE's LV connector, 2026-12-01). What is left to call: MineTorio's five logistic chests, cut in
  favour of Create depots (agents' default in plans/one-belt.md) or kept.
- **#2527, HBM slices 5-8 (nukes, missiles, silo structures, lasers and Act 9).** Build them, or cut the branch at slice 4.
