# Windmills: tower mills, not glued sails

Ian, 2026-12-07, of a windmill bearing with a cross of wool glued to it on a stick: "ahem, actual windmills?" By card
the same day: **a formed mill**. Wind power is a tower mill you build and form, with real sails that turn on it, and
Create's windmill bearing no longer turns anything with blocks glued to it.

## The mill

`exile/multiblocks/windmill.json`, formed with any hammer, front to the south as written:

| Layer | Cells | What |
| --- | --- | --- |
| 0 to 4 | walls (W) 3 by 3, hollow | the tower: cobblestone, bricks, mud bricks or quarried stone |
| 0 to 1 | door (D) in the front wall, kept | a real door: the tower is a room you walk into |
| 2 | plate (P) over the door | the control part: plate and panel |
| 5 | cap (C, K the controller) | planks with a Primitive Machine Frame at K |
| 5 | windshaft (B), front middle, kept | Create's windmill bearing, facing out of the front |
| 6 | ridge (R) | wooden stairs, slabs or planks |

The inside is free for the gearing (#2700). Rotation leaves the bearing's back into the cap and is taken down the tower
by shafts, to a millstone at its foot or a shaft under the floor.

## What it does (its verb: set the cloth to the wind)

- **Sails.** The mill's own model (`models/formed/windmill_sails.json`): four common sails, lattice and cloth, 4.5
  blocks each, drawn on the windshaft and turning only while the mill works. They need **open sky** at the windshaft
  and a **clear disc** 4.5 blocks round it in front of the cap. Air, grass and the like are clear; anything solid
  stops the mill, and the panel points at it.
- **Cloth** (panel setting): reefed 4 rpm (the default), full 8 rpm, furled stops it. Rain blows 1.5 times as hard and
  a thunderstorm twice as hard (16 rpm at most). **A storm in full cloth tears it back to reefed.**
- **Brake.** The panel's Run/Hold and redstone rule.
- **Upgrades.** Like every multiblock (docs/plans/multiblock-upgrades.md), the tower takes upgrades against its
  outside. Speed upgrades turn the sails faster, the 16 rpm ceiling with them: +100% speed doubles both. The other
  stats have nothing to act on in a mill (no fuel, no store, one windshaft).
- **Progression.** Forming fires the hint trigger `exile_core:formed` with the machine's id (any formed machine
  does); Landfall's Windmill node counts `exile_core:windmill`.
- **Power.** The bearing turns at the mill's speed, and Create counts its stress capacity as it does for any windmill
  bearing (its stress config times the speed). A bearing outside a formed mill gives 0. A windmill bearing never
  assembles glued blocks as sails.

## Where it lives

- `power/wind/WindMill` (behaviour, panel, plate tell), `power/wind/WindShafts` (each mill's speed for its windshaft).
- `mixin/compat/create/WindshaftSpeedMixin` (a windmill bearing's speed is its mill's), `WindshaftAssembleMixin` (no
  glued sails).
- `FormLook` signature `"scale"`: a model authored about its own centre and drawn on the pivot at a scale, so a moving
  part can reach past the -16 to 32 pixel limit of a block model. General: any formed machine can use it.

## Open

Tracked in [#2700](https://github.com/cybersicilian/exilecraft/issues/2700): the mill's own working sound
(`exile_core:machine.windmill`, never a vanilla stand-in); worldgen mills in towns (Millenaire/LTAB `big_windmill`).
Implemented, awaiting compilation and runtime verification: the Landfall node fires on forming and speed upgrades apply.
`power/wind/WindMillGameTest` builds from the definition and checks the speed registry and sweep, but it skips with a
success when Create is unavailable and does not check the bearing's actual generated speed or goggles. Run with Create
loaded, assert the bearing itself generates and stops, and verify the client rendering and goggles in game. The existing
LTAB plains structure set includes `big_windmill`, but its appearance and association with towns are unverified; it
does not establish that a formed mill generates there. The working sound and town integration remain to be implemented.
