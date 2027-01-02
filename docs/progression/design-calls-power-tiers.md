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
| Laser | Distance and intensity. Work is done at range by line of sight, with nothing touching the work: cutting, heat beyond any fuel, and power across open air. A beam burns whatever crosses it. | Be stored (light can't be kept: store FE in front of the emitter), carry items, or divide a local beam with a mirror. The Act 9 Quantum Illuminator shares power among outputs at one address (laser call 12). |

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
| **Heat a basin** (mixing, alloying) | Burner: coal for Heated (Act 1), blaze cake for Superheated (Act 4) | **Electric Heater** under the same basin: Heated from a wire, no fuel (Act 3; step 2) | **Beam on the heater**: Superheated with no cake (Act 7; step 2) | built (calls 1, 2; #1343, #1344) |
| **Bulk-cook items in passing** | Fan through fire or lava: smoking, blasting (Act 1) | The Electric Heater in the fan's path counts as a blasting source (Act 3; step 2) | none: the fan stays the bulk cooker | built (call 1; #1343) |
| **Cut and engrave precisely** | the press shapes, the saw cuts planks | none | **Beam processing**: an item on a depot or belt in a beam's path is cut or engraved (Act 7) | built (call 3; #1345) |
| **Crush and refine ore** | Crushing wheels and fan washing, about 1.75 per ore (Act 1) | Oritech's pulverizer, centrifuge and foundry, 2.5 per ore plus a side metal on the acid leach; they slot into the same belt line (Act 7; step 3) | The Atomic Forge's laser-only recipes (Act 8) | built; audit the faces (call 6) |
| **Autocraft** | Mechanical crafters run patterns the player has learned (Act 1) | AE2's molecular assembler runs the same learned patterns (one pattern system, Act 7; step 3), then the Assembler Matrix (Act 8) | none | built |
| **Mine** | Drill contraptions (Act 1) | The same contraption carrying a portable energy interface (Act 3; step 1); IE's excavator on veins and Satiscraftory's miners on nodes (Act 6) | The laser arm's quarry at range (Act 7); the Bedrock Extractor, laser-only (Act 8) | built |
| **Move goods far** | Packages and frogports (Act 4), trains (Act 5) | A pantograph on the same train runs it from catenary (Act 7; step 2) | AE2's quantum link, beam-charged (Act 9) | built |
| **Move fluids** | Mechanical pump | Electric pump (Act 3; step 1) | The quantum link (Act 9) | built |
| **Move blocks** | Bearings, pistons, gantries, pulleys | The servo motor turns a set angle (Act 5); the portable energy interface powers contraptions | Spatial IO moves a whole volume (Act 9) | built |
| **Switch and route power** | Clutch, gearshift, sequenced gearshift | Fuses, breakers, switches, wiring gates, computers | **Switched mirror**: a wiring signal flips a mirror between two faces (Act 7) | built (call 4; #1346) |
| **Store energy** | Flywheel Bank (2) | Accumulator Bank (3) | Optical Reservoir (7) | Build up to six flywheel, seven electrical or nine optical banks |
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
   **As built (#1345).** Oritech fork change 15 (`api/laser/BeamWork`) offers each firing tick's beam path and FE to
   Exile Core's `power/beam/BeamWork`. Defaults taken:
   - **Items take the FE first.** The first item in the path that the beam can work takes that tick's whole FE, and
     the target gets none that tick; the beam still shines, burns and goes on to its target, which gets the FE again
     once nothing in the path is worked. So no energy is counted twice (B6), and a laser does one job at a time (B3).
   - **Cells, not boxes.** An item counts when it lies in a cell the beam passes through. Create's depot and belt join
     `#oritech:laser_passthrough`, so a beam crosses them (and a laser never cuts them); their items are reached
     through Create's own `TransportedItemStackHandlerBehaviour`, so outputs land where a press's do.
   - **Blasting** uses the item's blasting recipe, else its smelting recipe, and leaves food alone (the campfire and the
     kitchen cook it), as the kiln does.
   - **Work in progress is not saved**: a reload loses at most one item's 2 s.
   - **First recipe list: one.** AE2 silicon is cut into two Oritech silicon wafers, so every wafer is made by a beam
     (here, or in the beam-fed atomic forge), and the wafer moves to Act 7. Gem facets and engraved circuit blanks
     need parts that don't exist yet (#2903); engraving AE2's printed silicon was rejected because it would bypass the
     silicon press, AE2's Starfall gate.
   - **Recipe viewer:** the Ledger's Beam Work pages (the Ledger is the pack's recipe viewer, #1758, so the issue's EMI category is a Ledger page kind).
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
   their redstone behaviour need an audit. Done below (#1347).

## Audit: replacements take Create's logistics (#1347)

Read from the code, 30 Nov 2026: the Oritech fork's block entities (`mods/oritech`, capabilities registered in
`init/BlockEntitiesContent` through `neoforge/Neoforge{Item,Fluid}ApiImpl`) and AE2 19.2.20's
`MolecularAssemblerBlockEntity` (pack-run jar). Create's funnels, chutes, arms and pumps all go through NeoForge's
`IItemHandler` and `IFluidHandler` block capabilities, and a belt reaches a machine through a funnel, so a face that
offers the capability takes all of them.

**How Oritech's faces work, whatever the machine.** The default input mode (Fill left to right) hands every face the
whole inventory: insertion lands only in input slots and extraction comes only from output slots
(`InOutInventoryStorage`), so a funnel on any face can both feed and empty it. The Sided mode (the screen's mode
button) makes the top face input-only, the bottom output-only and each side feed one input slot, which suits a
multi-input machine fed one ingredient per side. On a multiblock only the controller block passes items, fluids and
power on its open faces; a machine core passes nothing until a wrench steps it to a port role (#449, FORK.md change 7),
and an item-in port takes only what the machine's recipes use. **The stop:** a machine with the Redstone Addon (Act 7,
same gate as the machines) in an addon slot stops the tick it gets a signal (the addon's default mode). Without the
addon, a signal into the energy wire tile is the breaker (docs/wiring-conduits.md): the line stops when the machine's
buffer runs dry. Powering the Create funnel or arm that feeds it works on every machine here, as in a Create line.

| Replacement (Act) | Replaces | Item faces | Fluid faces | Stop signal | Result |
| --- | --- | --- | --- | --- | --- |
| Oritech pulverizer (7) | crushing wheels, millstone | all six (one block): in 1 slot, out 2 | none | Redstone Addon in its one addon slot (it costs the speed or efficiency addon), or the breaker | ok |
| Oritech fragment forge (7) | crushing wheels (the grit step) | controller faces; cores by port role. In 1, out 3 | none | Redstone Addon (5 slots), or the breaker | ok |
| Oritech centrifuge (7) | fan washing | controller faces; cores by port role. In 1, out 2 | only with the fluid addon (which the wash and the leach need anyway): fill goes to the input tank, drain comes from the output tank | Redstone Addon (2 slots, one taken by the fluid addon), or the breaker | ok |
| Oritech foundry (7) | mixer alloying (brass), basin heating | controller faces; cores by port role. In 2, out 1; use Sided to feed one metal per side | none | Redstone Addon (2 slots), or the breaker | ok |
| Oritech powered furnace (7) | fan smelting, furnaces | controller faces; cores by port role. In 1, out 1 | none | Redstone Addon (1 slot, below), or the breaker | **fixed**: it ignored the addon's signal (its own tick skipped the check), and its item-in ports took only assembler ingredients; both fixed in the fork (FORK.md change 14) |
| Oritech assembler (7) | mechanical crafters | controller faces; cores by port role. In 4, out 1; matching ignores slot order, so Sided or Fill evenly keeps one ingredient from filling every slot | none | Redstone Addon (3 slots), or the breaker | ok |
| AE2 molecular assembler (7) | mechanical crafters | all six: inserts only into a grid slot its held pattern accepts (no pattern, nothing goes in), extracts only the result; it also pushes results into any neighbouring inventory | none | a redstone signal on any face (Exile Core's `AssemblerStopSignalMixin`: no progress, no push-out while powered, resumes the next tick), or the breaker; AE2 itself gives it speed cards only | **fixed, #1355** (GameTest `assemblerStopsOnASignal`, runs with -PwithAe2) |

Not gaps, by design: a plain core passes nothing (#449), the centrifuge's fluids wait for the fluid addon, and a
controller takes any item into its input slots (only port cores filter), so a mixed belt needs a filtered funnel,
as Create's basins do. Not checked in game (no boots, 30 Nov); the in-game pass is #632's.

## Balancing

Defaults applied (rule 10). Tune them in play. Rates live next to `units/EnergyUnits` in exile-rules, with tests.

- **B1. A recipe's yield doesn't change with the grid.** A later grid doesn't multiply the output of a recipe the
  earlier grid already runs. What it adds is placement, control, footprint, labour, or a byproduct no earlier grid
  makes. The one deliberate ladder is ore refining (about 1.75 at Act 1, 2.5 plus a side metal at Act 7, DESIGN-CALLS
  late-tech call 13), and it stays as it is.
- **B2. Energy per operation matches across grids.** Counted in J after the conversions (alternator 88%, motor 85%,
  emitter 80%, receiver 75%), aim for the same operation to cost within ±25% on every grid. An electric counterpart
  skips the motor's 15% loss and the shaft line. A beam buys range and contactless work. Every 100 J of light
  costs 125 J on the wire. A receiver recovers 75 J from that light.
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
