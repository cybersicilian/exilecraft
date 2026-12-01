# Design calls: upgrading automation through the power tiers

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget. Companion to
[design-calls-laser-power.md](design-calls-laser-power.md) (the three grids) and the create-core and create-power
family docs.

Ian, 2026-11-30: "Many of the tools and automations Create provides (rotational energy) should have analogues or
solutions to the same problems at electrical energy and at laser energy, with some modification, of course, and
flavored properly, and with attention given to balancing." Then: "not everything needs a counterpart, and the flavor
of each system should remain, but as a rule of thumb; you should be able to update your automations through the
tiers."

## The rule of thumb

**You don't rebuild a line to move up a grid; you upgrade it in place.** A Create line built at Act 1 should still be
worth keeping at Act 9. Moving it up takes one of three steps. We prefer the first, then the second, then the third:

1. **Re-power it.** Change where its energy comes from and leave the machines alone. The electric motor runs any
   rotation line from wires (Act 3, 85%). The Laser Receiver runs any wired line from a beam (Act 8, 75%). Both
   already exist, so no automation is ever stranded on an old grid.
2. **Re-feed one part.** Swap the block that feeds the machine and leave the machine and its logistics alone: a heater
   in place of a burner under the same basin, or a beam aimed at a block that is already there.
3. **Replace one machine.** Swap the machine and keep the belts, funnels, pipes, patterns and signals around it. The
   new machine takes items and fluids on the faces Create's logistics reach, runs the recipe the old one ran (rule 1
   allows "a second machine may run the same recipe faster"), and answers the same wiring signals.

If moving up a grid means tearing the line down, treat that as a smell. It may still be the right call, but it needs a
reason.

## Not every job gets a counterpart

A job gets an electric or laser counterpart only when that grid's verb changes how the job is done. Otherwise the
Create machine stays and is re-powered (step 1). Each grid keeps its own flavour:

| Grid | What it is good at (its verb) | What it never does |
| --- | --- | --- |
| Rotation | Motion. Things turn where they stand, blocks move as contraptions, and a whole shaft line shares one stress budget. Bulk, physical and visible. | Cross a gap with nothing in it; work in a sealed room with no shaft. |
| Electricity | Placement and control. A machine runs anywhere a wire reaches; it can be switched, fused, metered and scheduled by circuits and computers; batteries hold a charge, so work can come in bursts. | Move blocks itself (it drives a motor or a contraption for that). |
| Laser | Distance and intensity. Work is done at range by line of sight, with nothing touching the work: cutting, heat beyond any fuel, and power across open air. A beam burns whatever crosses it. | Be stored (light can't be kept: store FE in front of the emitter), be split (call 4 of the laser calls), or carry items. |

**No counterpart, by design.** These stay Create's and are re-powered:

- Belts, chutes, funnels, tunnels, arms and the weighted ejector
- The deployer and schematicannon (CC turtles are a separate road at Act 4, not an upgrade)
- The spout and item drain
- The saw on contraptions (the laser arm's tree feller is a separate road)
- The millstone
- Clutches and gearshifts (wiring switches the motor instead)

None of these get a laser form: a beam doesn't hold, place or carry things.

## Upgrade paths, line by line

| Line | Rotation (Create) | Electricity | Laser | Status |
| --- | --- | --- | --- | --- |
| **Heat a basin** (mixing, alloying) | Burner: coal for Heated (Act 1), blaze cake for Superheated (Act 4) | **Electric Heater** under the same basin: Heated from a wire, no fuel (Act 3; step 2) | **Beam on the heater**: Superheated with no cake (Act 7; step 2) | new (calls 1, 2) |
| **Bulk-cook items in passing** | Fan through fire or lava: smoking, blasting (Act 1) | The Electric Heater in the fan's path counts as a blasting source (Act 3; step 2) | none: the fan stays the bulk cooker | new (call 1) |
| **Cut and engrave precisely** | the press shapes, the saw cuts planks | none | **Beam processing**: an item on a depot or belt in a beam's path is cut or engraved (Act 7) | new (call 3) |
| **Crush and refine ore** | Crushing wheels and fan washing, about 1.75 per ore (Act 1) | Oritech's pulverizer, centrifuge and foundry, 2.5 per ore plus a side metal on the acid leach; they slot into the same belt line (Act 7; step 3) | The Atomic Forge's laser-only recipes (Act 8) | built; audit the faces (call 6) |
| **Autocraft** | Mechanical crafters run patterns the player has learned (Act 1) | AE2's molecular assembler runs the same learned patterns (one pattern system, Act 7; step 3), then the Assembler Matrix (Act 8) | none | built |
| **Mine** | Drill contraptions (Act 1) | The same contraption carrying a portable energy interface (Act 3; step 1); IE's excavator on veins and Satiscraftory's miners on nodes (Act 6) | The laser arm's quarry at range (Act 7); the Bedrock Extractor, laser-only (Act 8) | built |
| **Move goods far** | Packages and frogports (Act 4), trains (Act 5) | A pantograph on the same train runs it from catenary (Act 7; step 2) | AE2's quantum link, beam-charged (Act 9) | built |
| **Move fluids** | Mechanical pump | Electric pump (Act 3; step 1) | The quantum link (Act 9) | built |
| **Move blocks** | Bearings, pistons, gantries, pulleys | The servo motor turns a set angle (Act 5); the portable energy interface powers contraptions | Spatial IO moves a whole volume (Act 9) | built |
| **Switch and route power** | Clutch, gearshift, sequenced gearshift | Fuses, breakers, switches, wiring gates, computers | **Switched mirror**: a wiring signal flips a mirror between two faces (Act 7) | new (call 4) |
| **Store energy** | Kinetic battery (Act 2) | Accumulator (3), HV battery (4), Oritech large storage (8) | none by design: store FE before the emitter | built |
| **Defend** | Big Cannons | Electric fence (Act 3) | A beam across a doorway burns whatever crosses (laser call 5) | built |

## Calls

1. **The Electric Heater (Exile Core, Act 3; #1343).** It goes where a burner goes. It draws 25 FE/t (50 kW, the same as a
   burning furnace, `EnergyUnits.BURNER_WATTS`) while something above it uses the heat, and gives **Heated**. It can't
   reach Superheated on wire power alone. It carries Create's `HEAT_LEVEL` block-state property, so Create's basin and
   fan read it with no mixin (check this against Create 6's `BlazeBurnerBlock.getHeatLevelOf`). Parts: a copper coil
   (copper carries power) in a fireclay lining (fireclay holds heat). Engineering build XP. The heater's verb is to take
   the fuel logistics out of a heat line and let the heat be switched by a wire.
   - **It never heats a steam boiler.** 50 kW in would raise a boiler level worth about 164 kW of rotation: free power
     before Act 7 (rule 5), and a loop with the alternator. The heater stays out of Create's boiler-heater registry, and
     the motor stays the one way to turn FE into rotation.
2. **A beam on the heater gives Superheated (Act 7; #1344).** The heater joins `#oritech:laser_powered`. While a beam feeds
   it at least 100 FE/t (200 kW, inside one 256 kW emitter), it gives Superheated. This is the beam's heat-at-a-point
   verb, and it ends the blaze-cake logistics for players who have reached lasers. Blaze cakes stay the Act 4 road.
   It doesn't heat boilers either.
3. **Beam processing (Oritech fork, Act 7; #1345).** An item on a depot, on a belt, or lying in the world inside a beam's
   path is processed by recipe type `exile_core:beam`. That covers cutting and engraving (the precision verbs only a
   beam has), and blasting falls back to smelting recipes. It costs 5,000 FE (500 kJ, a furnace's share of a lump of
   coal) per item, so one emitter does an item about every 2 s. That is slower than a fan for bulk cooking on purpose:
   the fan keeps bulk cooking, and the beam keeps precision and range (it works through glass and into a sealed room by
   mirror). Items don't stop a beam. A short first recipe list (gem facets for gemcutting, silicon wafers,
   engraved circuit blanks) comes in its issue. No washing and no haunting.
4. **The switched mirror (Oritech fork, Act 7; #1346).** This is the Laser Mirror with a second face set by the wrench. A
   wiring signal flips it between the two faces. It is the beam's clutch and gearshift, and with it a circuit can
   route one emitter between two machines. It is not a splitter: one beam goes to one target at a time.
5. **IE's cut multiblocks stay cut (Ian, 2026-11-30: "Keep them cut").** The Electric Age (Acts 3-6) adds no new processing machines. Create
   keeps processing there and runs from wires through the motor (step 1). The new electric pieces are the heater and
   the controls (wiring, fuses, computers). IE's crusher, press and arc furnace were the alternative. They are big fixed
   multiblocks that don't fit into an existing Create line, so taking them would mean a rebuild, not an upgrade, and
   they repeat Create's verbs (rule 1).
6. **Every replacement takes Create's logistics (#1347).** An Oritech or AE2 machine that replaces a Create machine (step 3)
   must accept Create funnels, chutes and pipes on its open faces, and a wiring signal must stop it as a redstone
   signal stops Create's machines. Oritech machines expose item and fluid handlers, but their per-side settings and
   their redstone behaviour need an audit.

## Balancing

Defaults applied (rule 10). Tune them in play. Rates live next to `units/EnergyUnits` in exile-rules, with tests.

- **B1. A recipe's yield doesn't change with the grid.** A later grid doesn't multiply the output of a recipe the
  earlier grid already runs. What it adds is placement, control, footprint, labour, or a byproduct no earlier grid
  makes. The one deliberate ladder is ore refining (about 1.75 at Act 1, 2.5 plus a side metal at Act 7, DESIGN-CALLS
  late-tech call 13), and it stays as it is.
- **B2. Energy per operation matches across grids.** Counted in J after the conversions (alternator 88%, motor 85%,
  receiver 75%), the same operation costs within ±25% on every grid. An electric counterpart's edge is skipping the
  motor's 15% loss and the shaft line. A beam's edge is range and working without contact, and its cost is the
  emitter's FE, plus 25% when that FE came from a receiver.
- **B3. Each grid scales its own way.** Rotation scales with RPM and its stress budget, electricity with FE/t and
  Oritech's addons (speed costs efficiency), and a laser does one job per beam, so more work means more emitters and
  mirrors. No beam splitter.
- **B4. Materials by role** ([material-roles.md](material-roles.md)): copper coils for whatever carries power, fireclay
  for whatever holds heat, silver for optics, silicon for anything photovoltaic.
- **B5. Throughput anchor.** At its act, a counterpart's items per minute per block roughly matches the Create
  machine's at 128 RPM. Beam processing is the exception (call 3).
- **B6. No energy loops.** No chain of conversions may return more than it takes, and the heater-boiler exclusion
  (call 1) is the known case. A pack test asserts motor→alternator, heater and receiver chains all lose energy.

## Extension points

- More beam recipes, and a beam heat that can't be bought any other way (the Starfire heat at Act 10 stays its own).
- Grow lights (lamps counted as sky light for crops underground) are an electric verb that farming may ask for. They
  are not part of this pass.
