# Design calls: laser power, the third grid

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget.

Ian, 2026-11-30: wiring stays, but late power travels as **laser power**, "kind of like high voltage": a different
grid, carried by beams, not immediately compatible with wire power. The pack's power theme is the ladder
**rotation → electricity → laser**, and each rung is its own grid with its own verb (rule 2), joined by a one-way
converter that loses something on the way up or down.

## The ladder

| Grid | Carrier | From | Its verb | Into the next grid |
| --- | --- | --- | --- | --- |
| Rotation | Create shafts, gears, belts | Act 0 | turns things where they stand; moves contraptions | Crafts & Additions alternator → FE, lossy, Act 3 |
| Electricity | the four energy-wire colours inside buildings, CA overhead wire between them (`docs/wiring-conduits.md`) | Act 3 | runs a machine anywhere a wire reaches; colours keep circuits apart | the Enderic Laser → beam, Act 7 |
| Laser | beams through open air, bent by mirrors | Act 7 | crosses distance with no wire, by line of sight; burns what crosses it | the Laser Receiver → FE, lossy, Act 8 (the step-down) |

The beam is measured in W like the other grids (README rule: energy in J and W). It is a separate network, not a
separate unit.

## Calls

1. **The Enderic Laser is the emitter.** Oritech's laser arm (`oritech:laser_arm_block`, Act 7, Engineering 46) is
   already in the pack. It takes FE from wires and fires a beam, and it keeps its mining job. No new emitter block.
2. **A beam powers only laser blocks.** Today the laser charges *any* FE block it targets
   (`LaserArmBlockEntity.isTargetingEnergyContainer` accepts anything `EnergyApi.BLOCK` finds), which makes it a
   wireless wire. Fork edit in `mods/oritech`: energy targets are only blocks in `#exile_core:laser_powered`. The
   player's energy chestplate charge stays (it is gear, not grid).
3. **Laser-only machines (Ian, 2026-11-30).** These take a beam and nothing else:
   - Atomic Forge and Bedrock Extractor (Oritech, Act 8). Already laser-only in Oritech.
   - Schrödinger's Safe (Oritech, Act 8). Already laser-fed. It stays in the tag while its row is kept.
   - **Particle Accelerator** (Oritech, Act 8). Its controller drops its FE input and takes a beam.
   - **Stellar Cannon** (CelesTech, Act 9, already a fork hook). A beam charges the shot.
   - **AE2 quantum link and spatial IO** (Act 9). They draw their power from a beam aimed at the block, not from the
     ME network's FE.
4. **The Laser Mirror (new, Exile Core, Act 7).** A beam that hits a mirror leaves through the mirror's face and
   powers the first block in that line, up to the laser's range per hop. This is the routing verb: getting a beam
   around a hill or into a sealed room. Made of silver (material roles: silver is optics) and clear glass. One
   block only; a splitter waits until play shows it is needed.
5. **The beam is a physical thing.** Opaque blocks stop it, glass lets it through, and a living thing crossing it
   burns (reuse Oritech's laser damage). That danger is why a beam is not a wire: you route it, guard it and keep
   people out of its path.
6. **The Laser Receiver (new, Exile Core, Act 8; Ian, 2026-11-30).** Beam in, FE out to wires at about 75%, like a
   high-voltage transformer. It lets a distant base be fed by laser and wired locally. It arrives one act after the
   laser, so the two grids are not compatible at first. Parts: silicon (photovoltaic face), silver, and Oritech's
   superconductor (call 7). One-way: FE into a receiver does nothing.
7. **Oritech's superconductor becomes a part only (Ian, 2026-11-30; settles late-tech call 9, #407).** The framed
   superconductor cable is cut. The superconductor item stays as a part of the receiver, the accelerator ring and the
   other recipes that already ask for it. The late long-distance carrier is the beam, a new verb, not a faster wire.
8. **Skills.** Placing an emitter, mirror or receiver pays Engineering build XP (`exile/machine_xp`). There is no
   new skill.

## Extension points

- A beam splitter, coloured beams (filters, like the wire colours), or beam weapons and turrets, each only once play
  asks for it.
- The rates (receiver loss, mirror range, beam damage) are numbers to tune in play. They live in exile-rules units
  next to `units/EnergyUnits`, with tests.
