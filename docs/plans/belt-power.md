# Belt power: one belt up the power ladder, and the Lumen (2026-12-05)

Ian, 2026-12-05: "I of course would like to be able to upgrade from requiring mechanical gear driven power to electrical and eventually laser power - could we do 'hard light conveyances' like from portal as a top tier transport option?"

This builds on three things that already exist:
- **The one belt** ([strategy.md](strategy.md) § 3, #2369): Create's belt carries items at every act, and its grades are fitted in place.
- **The power ladder** ([design-calls-laser-power.md](../progression/design-calls-laser-power.md)): rotation, then electricity, then laser. Each is its own grid, joined by lossy one-way converters.
- **Upgrade in place** ([design-calls-power-tiers.md](../progression/design-calls-power-tiers.md)): a line is re-powered or re-fed, never rebuilt.

Ian's calls on it are in [design-calls-belt-power.md](../progression/design-calls-belt-power.md).

## Two axes: the body and the drive

Ian, 2026-12-05, in a sibling fork: "there should perhaps be a few tiers of create belts to really orchestrate that as the primary mechanism of item transport." By card he picked four belt bodies (#2392), "but I'd also like the hardlight 'fiber optic' conveyances I also suggested" (the Lumen, below). So a belt is fitted in place along two independent axes:

- **The body** (#2392) sets the belt's speed cap and what it carries.
- **The drive** (this page) sets where its power comes from and how its speed is set. A drive runs the belt up to its body's cap and never past it.

| Body (#2392) | Act | Speed cap | What it carries |
|---|---|---|---|
| kelp | 0 | 64 RPM | one item at a time |
| brass-laced | 2 | 128 RPM | even splits along tunnels |
| steel mesh | 4 | 256 RPM | full stacks and packages, and hot ingots straight from the forge |
| sealed | 7 | 256 RPM | cargo that stays clean; it feeds a clean room |

| Drive (this page) | Act | Power |
|---|---|---|
| shaft | 0 | rotation |
| Mk1 drive pulley | 3 | electricity, with speed control |
| Mk2 beam pulley | 7 | laser, with speed control |

Any body takes any drive: a kelp belt can run from a drive pulley, and a steel-mesh belt from a shaft. The Lumen (Act 9) replaces the body and has its own drive, the beam into its lens. Item pipes are not the pack's item transport (Ian), and AE2's item movers stay at Act 7 and cost more (#2394).

## The ladder

A belt is never rebuilt. Each grade is a part fitted to a belt that already exists. The belt keeps its length, its items, and the funnels, tunnels and arms along it.

| Grade | Act | What is fitted | Power | New verb |
|---|---|---|---|---|
| plain | 0 | nothing: Create's belt on a shaft | rotation, from the shaft's RPM and stress budget | carry in a line |
| **Mk1 drive pulley** | 3 | a drive pulley in place of the end pulley | electricity, from a wire; no shaft | **speed control**: a wiring signal sets the belt's speed, from stopped to full, without touching the shaft line |
| **Mk2 beam pulley** | 7 | a beam face fitted to the drive pulley | laser, from a beam aimed at it; no wire | **distance**: a belt runs where no wire reaches (an outpost, across a void, into a sealed room through glass), and keeps its speed control |
| **Mk3 the Lumen** | 9 | a Lumen Lens, which replaces the belt's body with a channel of hard light | laser, from a beam into the lens | **carry anything through open space**: items, creatures, fluids and gases, gravity-free, across air or vacuum, through glass, bent by mirrors |

This matches the existing upgrade steps. Mk1 and Mk2 are step 2 (re-feed one part: only the pulley changes). The Lumen is step 3 (replace one part, keep the logistics): the lens takes items from the same funnels, chutes and pipes, and its far end feeds the same inventories.

The plain belt keeps working at every act. Re-powering it by the electric motor on its shaft (Act 3) or by a Laser Receiver feeding that motor (Act 8) stays as it is today. A grade adds a verb; it is never the only way to move up a grid.

## Mk1: the drive pulley (Act 3)

- **What it is:** a belt end pulley with a motor inside. Fitted with a wrench in place of either end pulley, it drives the belt from a wire. The shaft and gearbox that fed that pulley can be taken away.
- **Speed control:** a wiring or redstone signal into the pulley sets the speed, from 0 (stopped, items held where they are) to 15 (the body's cap: 64, 128 or 256 RPM). Its direction is set with the wrench. This is the electric grid's verb, control: a belt can be slowed to match a slow machine, sped up in a rush, or stopped by a sensor, per belt and without a speed controller on the shaft line.
- **Cost:** it draws what the electric motor would draw for the same RPM, without the motor's 15% loss (B2 in the power-tiers calls), and only while it runs.
- **Parts:** a copper coil (copper carries power) and brass (precision) in Create's pulley casing.
- **Not its job:** it never drives a shaft out of the belt. The motor stays the one way to turn electricity into rotation.
- **Built (#2383, #2680, unplayed):** Exile Core `compat/belt/BeltDrives` with `BeltDriveMixin`; rules in exile-rules `belt.BeltDrive`. With no signal source beside it the pulley runs at the cap. Brass motor drums sit on the axle's ends with a copper fan that turns at the drive speed (`client/DrivePulleyRenderer`); a small plate on the near drum reads speed, FE held and signal, and opens the panel with Run/Hold and the direction (`BeltDrivePanel`), the same direction the wrench flips. A driven belt handed to the factory engine goes as its `wire` drive: setpoint `round(15 x rpm / 256)`, 81.6 FE/t at full speed, from the line's energy store at the pulley; with no store there it stays as it stood.

## Mk2: the beam pulley (Act 7)

- **What it is:** a beam face fitted to a drive pulley. It joins `#oritech:laser_powered`, so an Enderic Laser or a Laser Mirror aimed at it runs the belt with no wire. It keeps the drive pulley's speed control.
- **Its verb is distance, the laser grid's verb:**
  - a belt line at an outpost, fed from home across open air;
  - a belt inside a sealed or clean room, fed through its glass, so no cable breaks the seal (Act 7 purity);
  - a belt hanging over a void with nothing under it.
- **Cost:** about 100 FE/t of beam (200 kW) at full speed, scaled by its set speed. That is inside one 256 kW emitter, and no light is stored.
- **Parts:** silver (optics, per material roles) and silicon (the photovoltaic face), on a drive pulley.
- **Not its job:** it doesn't split or pass the beam on (one beam, one target), and the beam doesn't carry items.
- **Built (#2386, unplayed):** the Beam Face item (`exile_core:beam_face`; two silver plates, two silicon, a block of lead glass for its lens (#984; Ian, 2026-12-13); Engineering 46 at the engineering bench) is wrenched onto a fitted drive pulley with the face in the off hand. Create's belt is in `#oritech:laser_powered` and its beam goes to `BeltDrives.beam` through the fork's `BeamSinks`; the face covers the wire terminals, so the pulley then runs only on the shot landing now (`BeltDrive.beamRuns`: 100 FE/t at 256 RPM, scaled by the set speed). The panel becomes the Beam Pulley (Act 7 era), its power gauge the shot against the need. The fork's `BeamSinks.source()` names the emitter, which the pulley remembers, and `ManifoldBelts` hands the belt as the engine's `beam` drive on the line's store at that emitter. The face has no model on the pulley yet and borrows the optic lens sprite (needs art).

## Mk3: the Lumen (Act 9)

The Lumen is our own design, a hard-light conveyance. A **Lumen Lens** takes a laser beam in its back and projects a **lumen** out of its front: a straight, one-block-wide channel of solid light that carries whatever enters it along its length, with no gravity.

**How it works:**
- **What it carries** (Ian):
  - items, carried as stacks along the channel (like a belt's, not as dropped items);
  - creatures: players and mobs float along it, so it is also a way across a gap or into a sealed room;
  - fluids, as floating globes;
  - gases, as drifting puffs.

  A lumen can carry all four at once.
- **Getting things in:**
  - Create funnels, chutes and arms, and pipes for fluids and gases, feed the lens on its sides.
  - Anything that enters the channel along its length is picked up as well: an item thrown into it, or a player who steps in.
- **Getting things out:**
  - Where the lumen ends at a block with an inventory or tank, it puts what it carries into it, as a funnel would.
  - Where it ends in the open, items drop, fluids and gases are lost, and creatures step out.
- **Shape and reach:**
  - Straight, up to 32 blocks from the lens (default; tune in play).
  - A Laser Mirror in its path turns it 90° by the mirror's face, and each turn costs a quarter of the remaining reach. This is the laser grid's routing verb, reused.
  - It passes through glass and stops at the first other solid block. That is how it enters a sealed room without breaking the seal (Act 9's life-support signature).
  - It works in air or vacuum.
- **Direction:** a wiring signal into the lens reverses the lumen, so things flow back toward the lens and out of its sides.
- **Speed:** a sprint, about 5.6 blocks/s for everything it carries. Item throughput matches a steel-mesh belt at 256 RPM (B5).
- **Power:**
  - 200 kW of beam per lens, at any length. Light is never stored, so the lens holds no buffer.
  - The beam behind the lens burns as every beam does. The lumen itself is solid light: it is harmless and carries rather than cuts.
- **Collapse (a fair warning, never a trap):** if the beam stops, the lumen flickers and hums for 2 seconds, then goes out. Items drop, fluids and gases in transit are lost, and creatures fall. A player always gets those 2 seconds to step off.
- **Parts:** a silver lens (optics), Act 9 parts, and Oritech's superconductor (already a part only). Engineering build XP, like the other laser blocks.

**What it is not (rule 1):**
- **Create's encased fan** pushes items and creatures a short way through air and drops them under gravity. The Lumen is long, gravity-free, works in vacuum and through glass, turns at mirrors, carries fluids and gases, and runs both ways.
- **AE2's quantum link** (Act 9) moves goods any distance, unseen, through the ME network, and never moves creatures. The Lumen is line of sight, visible, local, and carries anything. These are two roads at Act 9 (rule 13).
- **Pipes** stay the way to move fluids in bulk. The Lumen carries fluids and gases where a pipe can't go: through a seal, across vacuum, or together with items and passengers in one line.
- The beam rule still holds: a beam never carries anything. The beam powers the lens, and the lens makes the solid light that carries.

**Heap and performance (8 GB cap):**
- One block entity per lens. A lumen is not a column of blocks.
- Carried items are tracked stacks, as on a Create belt, and are never item entities.
- Creatures are moved by one bounding-box sweep along the channel, only while loaded.
- It renders as one quad strip, with instanced sprites for globes and puffs. Memory cost is about that of a Create belt of the same length.

## The factory engine (unloaded)

For the belt-spike session (#2369), which models the belt in `factory::Line`:
- **Each belt has a body and a drive.** The body (kelp, brass-laced, steel mesh, sealed; #2392) gives the speed cap and the cargo rule: one item at a time, even splits, full stacks and packages, or clean. The drive is a shaft (RPM, from the stress network), a wire (FE, plus a speed setpoint 0-15) or a beam (W, plus the setpoint). The shaft drive has no setpoint: its speed is its shaft's, clamped to the body's cap.
- **The drive decides the speed.** With no power the belt stops and holds its items. The setpoint scales speed (up to the body's cap) and draw linearly.
- **A Lumen is a span segment with no belt body.** It has a length, the mirror hops, a direction, and a beam input. Its cargo is of four kinds: items, fluids and gases are simulated, and creatures are only ever handled while loaded.
- **When the beam is lost while unloaded,** the span's cargo is lost as in the collapse. The rule is the same loaded or not (cut-invariance).
- **Power comes from the grid it names.** The engine never converts between grids except through the existing converters (motor 85%, receiver 75%).

The game side of the hand-over (#2400) works like this:
- Manifold's `LineBelts` hook lets a gauge add belts to a line as it is handed over, and restore them when the line comes back. The gauge is Exile Compat's `ManifoldBelts`.
- Each Create belt is frozen as its chunk unloads, with its length, body, shaft RPM, direction and stacks.
- It goes with a line when it carries one good and both its ends touch that line: its head touches a store that gives the good, its tail one that takes it. An empty belt goes with the good its head store gives (#2626).
- A belt is a link between the places at its two ends, loaded or not, so the lines it joins are one line, handed and taken back together (#2626) A link learnt while a line is away changes its id: the hand-off keeps each held line's places, takes a regrouped line back at once by them, and hands no line that shares a piece with a held one until that settles (#2638).
- A handed belt holds still if its chunk loads on its own while its line is away: it neither moves nor takes items in (Core's `BeltHolds`, `BeltHoldMixin`). A refused or lost hand-over releases it as it stood (#2626).
- Frozen belts, their ends and the handed ones are kept with the world (`ManifoldBeltsData`), so a restart hands and takes back what it froze (#2626).
- At take-back, the stacks the engine left are put back where they stand.
- A belt that does not qualify stays where it is, as it stood.
- The pulleys and the Lumen add their own drive kinds when their blocks land: the drive pulley `wire`, the beam pulley `beam`, the Lumen `lens`. The data shape is already in `FactoryBelt.Drive`.

## Ledger

Satiscraftory's `belt_mk1`-`belt_mk3` (Acts 7-9) are cut and replaced by the drive pulley (Act 3), the beam pulley (Act 7) and the Lumen Lens (Act 9). The belt-spike session writes that ledger plan in #2369. The rows move when the blocks land.

The Lumen Lens landed on 2026-12-10 (#2419): Exile Core's `power/lumen` (block, block entity, path tracer, cargo, renderer) with its rules in exile-rules `belt/Lumen`; ledger row `exile_core:lumen_lens` in create-core, and the Act 9 Above the Sky node "A road of light". Its calls are in [design-calls-belt-power.md](../progression/design-calls-belt-power.md). Not yet: the engine's `lens` drive in `ManifoldBelts` (unloaded spans) and the lens's own art.

## Issues

| Piece | Issue |
|---|---|
| The four belt bodies | #2392 |
| Mk1 drive pulley | #2383 |
| Mk2 beam pulley | #2386 |
| Mk3 the Lumen | #2419 |
| The engine's drives and the Lumen span | #2369 (the belt spike) |
| Belts handed over with their line and taken back | #2400 |
| Belts between lines, empty belts, held belts, kept through a restart | #2626 |
