# Design calls: laser power, the third grid

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget.

Ian, 2026-11-30: wiring stays, but late power travels as **laser power**, "kind of like high voltage": a different
grid, carried by beams, not immediately compatible with wire power. The pack's power theme is the ladder
**rotation → electricity → laser**, and each rung is its own grid with its own verb (rule 2), joined by a one-way
converter that loses something on the way up or down.

## Choosing a route

| From | To | Converter | First available | Rated output per 100 units |
| --- | --- | --- | --- | ---: |
| Rotation | Electricity | Alternator | Act 3 · Engineering 15 | ≈88 |
| Electricity | Rotation | Electric Motor | Act 3 · Engineering 15 | ≈85 |
| Electricity | Laser | Enderic Laser | Act 7 · Engineering 46 | 80 |
| Laser | Electricity | Laser Receiver | Act 8 · Engineering 55 | 75 |

Use electricity between shafts and beams. An alternator feeding an emitter carries about 70% of the shaft power into
the beam. A receiver feeding a motor puts about 64% of the beam power on a shaft. A switched mirror can route one
beam to either a laser machine or a receiver. Each bounce preserves the shot.

At 256 RPM, the motor draws 192 kW and supplies 163.84 kW of rotation. The alternator returns 144 kW from that
shaft. Their round trip keeps 75%. Lower speeds encounter whole-unit rounding and the motor's minimum draw.
A stock emitter draws 320 kW, sends 256 kW of light and yields 192 kW at a receiver, enough for one such motor
before transmission losses. The optical round trip keeps 60%. All four conversions together keep 45%.

The fork measures output first to preserve existing beam work rates. Charge the wire cost rounded up once per
pulse and round receiver output down. A full receiver draws nothing. A partial hit spends the pulse and discards
the excess. Tune `emitterPercent` and `receiverPercent` in `machineSettings.laserArmConfig`. The private fork supplies both converters [#267](https://github.com/cybersicilian/exilecraft/issues/267).

## The ladder

| Grid | Carrier | From | Its verb | Into the next grid |
| --- | --- | --- | --- | --- |
| Rotation | Create shafts, gears, belts | Act 0 | turns things where they stand; moves contraptions | Crafts & Additions alternator → FE, lossy, Act 3 |
| Electricity | the four energy-wire colours inside buildings, CA overhead wire between them (`docs/wiring-conduits.md`) | Act 3 | runs a machine anywhere a wire reaches; colours keep circuits apart | electric motor → rotation, Act 3 · Enderic Laser → beam, Act 7 |
| Laser | beams through open air, bent by mirrors | Act 7 | crosses distance with no wire, by line of sight; burns what crosses it | the Laser Receiver → FE, lossy, Act 8 (the step-down) |

The beam is measured in W like the other grids (README rule: energy in J and W). It is a separate network, not a
separate unit.

## Calls

1. **The Enderic Laser is the emitter.** Oritech's laser arm (`oritech:laser_arm_block`, Act 7, Engineering 46) is
   already in the pack. It takes FE from wires and fires a beam, and it keeps its mining job. No new emitter block.
2. **A beam powers only laser blocks.** Today the laser charges *any* FE block it targets
   (`LaserArmBlockEntity.isTargetingEnergyContainer` accepts anything `EnergyApi.BLOCK` finds), which makes it a
   wireless wire. Fork edit in `mods/oritech`: energy targets are only blocks in `#oritech:laser_powered`; anything
   else the beam hits, energy store or not, it cuts. The player's energy chestplate charge stays (it is gear, not
   grid).
3. **Laser-only machines (Ian, 2026-11-30).** These take a beam and nothing else:
   - Atomic Forge and Bedrock Extractor (Oritech, Act 8). Already laser-only in Oritech.
   - Schrödinger's Safe (Oritech, Act 8). Already laser-fed. It stays in the tag while its row is kept.
   - **Particle Accelerator** (Oritech, Act 8). Its controller drops its FE input and takes a beam.
   - **Stellar Cannon** (CelesTech, Act 9, already a fork hook). A beam charges the shot.
   - **AE2 quantum link and spatial IO** (Act 9). They draw their power from a beam aimed at the block, not from the
     ME network's FE.
4. **The Laser Mirror (new, in the Oritech fork, Act 7).** A beam that hits a mirror leaves through the mirror's face and
   powers the first block in that line, up to the laser's range per hop. This is the routing verb: getting a beam
   around a hill or into a sealed room. Made of silver (material roles: silver is optics) and clear glass. One
   block only. The Quantum Illuminator shares beams at a distance (call 12).
5. **The beam is a physical thing.** Solid blocks stop it, sapphire glass lets it through (ordinary glass it cuts,
   #1516), and a living thing crossing it
   burns (reuse Oritech's laser damage). That danger is why a beam is not a wire: you route it, guard it and keep
   people out of its path.
6. **The Laser Receiver (new, in the Oritech fork, Act 8; Ian, 2026-11-30).** Beam in, FE out to wires at about 75%, like a
   high-voltage transformer. It lets a distant base be fed by laser and wired locally. It arrives one act after the
   laser, so the two grids are not compatible at first. Parts: silicon (photovoltaic face), silver, and Oritech's
   superconductor (call 7). One-way: FE into a receiver does nothing.
7. **Oritech's superconductor becomes a part only (Ian, 2026-11-30; settles late-tech call 9, #407).** The framed
   superconductor cable is cut. The superconductor item stays as a part of the receiver, the accelerator ring and the
   other recipes that already ask for it. The late long-distance carrier is the beam, a new verb, not a faster wire.
   The fork registers `oritech:superconductor` as a plain item, so it no longer places; its framed form and duct are
   cut.
8. **Skills.** Placing an emitter, mirror or receiver pays Engineering build XP (`exile/machine_xp`). There is no
   new skill.

9. **Where it lives.** The beam, mirror and receiver are fork change 13 (`mods/oritech/FORK.md`): they share the
   laser's code, renderer and energy API, and the fork still builds alone. Exile Core gives other mods' blocks a
   *beam charge* (`compat/ae2/BeamCharge`, a block-entity attachment the beam fills through the fork's
   `api/laser/BeamSinks`, reached by reflection) and gates AE2 with three mixins: a quantum link forms only while both
   chambers hold charge and draws 44 FE/t from it (AE2's 22 AE/t idle draw, now 0 on the grid); a spatial transfer is
   paid from the port's charge, never the grid's AE.
10. **Spatial transfers at a beam rate.** At AE2's own 2 FE per AE the largest spatial transfer (a 128-block cell)
    would take one laser some 60 in-game days, a hole. Default applied (don't block on balance): the beam pays at a
    rate that makes the largest transfer one in-game day of one fully fed laser (24,576,000 FE), and smaller cells
    scale down with AE2's own cost (`LaserPower.spatialBeamFe`). A thin pylon frame raises AE2's cost past the port's
    charge on purpose: build the pylons out.
11. **The Stellar Cannon** is in `#oritech:laser_powered` now; its fork (the cannon's Act 10 firing) draws on the same
    beam charge when it is built.

12. **Quantum Illuminator (Act 9, Engineering 65, #3876).** At each end, build a 7-wide, 4-high, 9-long triangular prism.
    The Ledger blueprint takes one controller, 51 Cut Steel, 27 Blocks of Starsteel, 57 Sapphire Glass and 8 Lead Glass.
    The controller faces out from the middle of the second row on the triangular end.

    Use a sheet of paper named on an anvil to set the Quantum Address. Reuse the same sheet on every prism in the link.
    Matching is case-sensitive. Ordinary paper clears the address. New prisms accept light. Sneak-use a formed controller
    empty-handed to switch between insertion and output. Use it empty-handed to read the address, the opposite end count
    and the last pulse in watts. Aim an Enderic Laser at each insertion. The beam leaves each output through its front.

    A server pools all paid shots at an address for one tick. Every formed, loaded output gets an equal share, with
    leftover units rotating between them. Two insertions giving 600 kW and 300 kW feed three outputs at 300 kW each.
    A fourth output brings each share to 225 kW. The link crosses dimensions without range loss or chunk loading.
    No live output means the insertion declines the pulse. A blocked outlet still gets its share. Local beams follow
    mirrors, burn crossings and work items or power laser targets. Light expires each tick. The link has no wire or
    shaft connection. The existing Laser Receiver can convert the light at the far end. Requires the private fork (#267).

## Nightly .11 Optics

Silver foil on crystal glass makes Silvered Glass at the Workbench. It carries the reflecting surface of a Laser Mirror, the Enderic Lens and the other optical parts. Lead Glass supplies the dense core of Runeglass, with Resonium for its inscriptions.

The Act 7 optics use Engineering 46. Set two or three output faces on a Laser Refractor. Its input divides evenly and whole-unit remainders go to the first faces in block direction order. A Laser Combiner gathers the inputs and sends their power through the marked output. Sneak-use an input to choose its spell. With that input dark the output carries plain light.

Feed Liquid Resonance into the Resonance Injector. Use the Arcana Bench with a Thaumatic Lens in the main hand and a known spell in the off hand. Sneak-use cycles the selected face. Use copies that spell to the face. The author must be present to supply the spell. Blank faces pass the current spell. Each engraved entry replaces it. The injector rate divides across branches, and a full spell cost accumulates before firing.

A Laser Pulser starts at 10 clear ticks and 10 opaque ticks. The top and bottom adjust by one tick, the sides by ten. Sneak to decrease. A rising signal restarts the clear phase. A Laser Receiver reports each tick of arrival on the following tick, independently of stored electricity.

## Extension points

- How Create lines move up to wires and beams (the Electric Heater, beam heat, beam processing, the switched mirror):
  [design-calls-power-tiers.md](design-calls-power-tiers.md).

- Coloured beams (filters, like the wire colours), or beam weapons and turrets, each only once play
  asks for it.
- The rates (receiver loss, mirror range, beam damage) are numbers to tune in play. They live in exile-rules units
  next to `units/EnergyUnits`, with tests.
