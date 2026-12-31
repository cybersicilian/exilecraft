# Computers family

CC: Tweaked 1.122.0 (`computercraft`), added 2026-11-29 at Ian's request ("Can we fit ComputerCraft into the
progression as well, please", #534). Ledger: `docs/progression/ledger/computers.csv` (29 rows; 31 ids, 0 uncovered).
Generator: `tools/progression/generators/computers/computers_gen.py [INDEX_DIR]` writes the ledger and the data pack
files below. With an index it also fails on any CC recipe it neither rewrites, switches off nor keeps on purpose.
Matrix: `docs/progression/matrix/computers.json`.

## What it is for here

[Programming Autonomous Units](../../programmable-units.md) covers the shared Lua interface and the `orders` shell command.

The programmable control layer. Create already moves, processes and stores. A computer reads and drives those
blocks and shows their state on monitors: a wall of monitors is the in-world screen (#38), and the terminal is an
allowed menu, like the AE2 terminals, because programming needs a keyboard. No other mod in the pack does this.

## Act ladder

| Act | What opens | Gate |
| --- | --- | --- |
| 3 | Computer, monitor, networking cable, wired and wireless modems, disk drive and floppies, printer and printouts, speaker, redstone relay, pocket computer; the Crafts & Additions Digital Adapter | Engineering 15 at the engineering bench; electron tube, tin and copper wire |
| 4 | Turtle, the colour tier (advanced computer, monitor, pocket computer, turtle), the ender modem | Engineering 22; steel, a precision mechanism, an eye of ender |

Act 3 is when the pack's electricity arrives (Crafts & Additions, the four wires), and a computer's redstone runs on
that electricity. Turtles wait for steel at Act 4, after Create's contraptions.

## Recipes by material role

Following `../material-roles.md`: iron plate for the housing, a Create electron tube for the logic, tin plate as the
solder (this gives tin the circuit step asked for in C10g), copper wire for anything that carries signal (cables,
modems, speakers), and brass plate for the mechanisms (disk drive, printer). Turtles get a steel plate body, steel
being the metal for parts under load. The colour tier is made only by upgrading the plain item with red, green and
blue dyes and a precision mechanism (`transform_shaped`, so the computer id, label, fuel and upgrades carry over). CC's
gold recipes for that tier are off: gold's role is gilding, not electronics.

## What the data pack and Core data change

- `datapacks/exile-progression/data/computercraft/recipe/`: 17 rewritten recipes, each with a `mod_loaded` condition,
  and 17 switched off: the command computer, the two player-head easter eggs, the from-scratch gold advanced
  computer and pocket computer, and the twelve display recipes for CC's diamond tool and crafting table upgrades.
- `datapacks/exile-progression/data/exile_core/computercraft/turtle_upgrade/tinkers_*.json`: the five Tinkers tool
  upgrades (below), each loaded only with Tinkers, and their job tags `data/exile_core/tags/item/turtle_tools[/<job>].json`
  beside them. The tags must ship with the upgrades: CC builds a creative-tab turtle from each upgrade's first item
  when the server starts, and an empty tag crashes it.
- `mods/exile-core/.../mixin/compat/computercraft/TurtleToolDamageMixin.java` (with `compat/computercraft/
  TurtleToolStats`): a tool turtle hits with its tool's attack damage. CC's fake player never ticks, so it never
  picks up the held tool's attribute modifiers and every turtle would hit for the same 1 times CC's multiplier.
- `mods/exile-core/.../tags/block/needs_power.json`: computers, advanced computers, turtles and the redstone relay.
  Like a lever, they emit redstone only with a charged cell, wire or FE block beside them (`PowerCells`). No code was
  needed, because the mixin covers every block.
- `mods/exile-core/.../exile/machine_xp/computercraft.json`: Engineering for building computers, turtles, modems,
  relays, printers, drives and speakers. Monitors and cables pay nothing, because they are placed by the dozen.
- `createaddition:digital_adapter` (create-power ledger) moves from hidden to kept at Act 3. Its own recipe (wired
  modem, brass plate, redstone torch) was waiting for CC.

## Compatibility

- **Create 6** ships CC peripherals for the speed controller, sequenced gearshift, speed and stress gauges, display
  link, nixie tube, creative motor, sticker, station, signal, track observer, stock ticker, redstone requester,
  packager, repackager, frogport, postbox and table cloth shop. Nothing to add.
- **Crafts & Additions** and **Create: New Age** ship their own CC integration (the Digital Adapter and New Age's
  peripherals).
- **Oritech** (our fork) has no CC code. Its machines expose NeoForge energy, item and fluid capabilities, which CC
  reads through its generic `energy_storage`, `inventory` and `fluid_storage` peripherals on a wired modem. That
  covers what a program needs: fill levels, power and moving items. Dedicated Oritech peripherals are not planned.
- **AE2** has no CC integration in the pack. Advanced Peripherals' ME bridge is not added: it would be a second way
  to read the network.
- Networking cable carries data only. FE stays on the four wires.

## Design calls

1. **Tool turtles take Tinkers tools.** **Decided (Ian, 29 Nov 2026): "work turtles; but genericized to tinkers
   tools".** CC's own tool upgrades are vanilla diamond tools, which are cut (rule 6). The pack adds one upgrade per
   job, each taking any Tinkers tool of that kind, whatever its materials and modifiers:

   | Turtle | Tinkers tools (`exile_core:turtle_tools/<job>`) | Breaks |
   | --- | --- | --- |
   | Mining | pickaxe, sledge hammer, pickadze, war pick | anything |
   | Felling | hand axe, broad axe, mattock, minotaur axe | anything |
   | Digging | excavator | CC's shovel blocks |
   | Farming | kama, scythe | CC's hoe blocks |
   | Fighting | dagger, sword, cleaver, swasher | CC's sword blocks |

   The tags are disjoint, because Tinkers' own pickaxe, axe and shovel tags overlap (the mattock and pickadze are in
   two), so a tool always makes one kind of turtle. The vein hammer is cut (gear ledger), and so it is left out.
   The upgrade goes on with CC's upgrade recipe (the tool beside the turtle in a crafting grid) or `turtle.equipLeft()`.

   CC stores the whole stack and writes it back after each dig or attack (`consumeDurability: always`). The tool
   keeps its materials, modifiers and wear inside the turtle, and comes back the same when unequipped. The turtle's
   fake player breaks blocks holding the real tool, so Tinkers' own harvest logic decides speed, drops and modifiers
   such as autosmelt and luck. A turtle hits with the tool's attack damage (the mixin above), times 1.

   Still to check in game (#534): area tools (sledge hammer, excavator, broad axe) take their face from the player's
   last click side, which a turtle never sets, so a hammer turtle may clear the wrong plane; on-hit modifiers don't
   fire, because CC calls `hurt` directly; a broken tool stays on the turtle and digs nothing.

   The crafting turtle stays cut: it is made from the crafting table (#170). Mechanical crafters do that job.
2. **The terminal is an allowed menu** (#38), like the AE2 terminals and the Chipped bench. Monitors are the
   in-world surface. **Default applied.**
3. **Rules pass (29 Nov 2026).** Every kept piece names its one verb in the ledger ("Verb: ..."). The calls the rules
   raised: tool turtles kept beside Create's machines for selective programmed work (rule 1); the fighting turtle
   kept at Act 4 because a turtle kills but makes no mobs (rule 5); CC's HTTP API on; turtle fuel on, read from
   burn time like the fuel table; and the disk drive's music, the printed book and the relay kept as small overlaps.
   Each is in `../DESIGN-CALLS.md` with its option.
