# Signal Wire, Energy Wire and Facades

Signal Wire carries levels from 0 to 15. Energy Wire carries FE. Each uses its own bundle with separate red, blue, green and yellow networks. Both support facades and a wrench for side control. The player walkthrough is in [Signals and Energy](../tools/wiki/player/guide-signal-wiring.md).

## What a Player Gets

| Thing | Act | Made | Notes |
| --- | --- | --- | --- |
| Red, Blue, Green, Yellow Energy Wire | 3 | 5 conduit binder, 2 copper wire, 1 dye, 1 lead plate → 8 (workbench, Engineering 15) | Each colour is its own FE network. All four share one tile and never join. 10,000 FE/t per connection (20 MW) |
| Conduit Binder | 3 | gravel, sand and clay (the composite), fired in a furnace | Only wires and facades use it |
| Conduit Facade, Transparent Conduit Facade | 3 | 8 binder (and clear glass) | Hide wires inside a wall |
| Hardened facades | 4 | add obsidian dust | Blast-proof (obsidian's resistance and hardness) |
| Painting a facade | 3 | one facade and any block at the bench; the block comes back | `exile_core:paint_facade` |
| Seeing wires behind facades | 0 | hold a wrench (`#c:tools/wrench`), or wear goggles (anything Create counts: its goggles on the head or as an accessory, #918, or a helmet with goggles smithed on) | The facade goes and the strands show, so the wrench can aim at them |

**Placing.** A wire item placed against a tile that lacks its colour joins that tile; otherwise it places a new tile.
Wires connect to a neighbouring tile's same colour and to any block that holds FE (Crafts & Additions, the Oritech
fork, AE2's energy acceptor, Exile Core's power cells). They replace Oritech's energy pipe, which is cut (#407): its
charger, alt charger and reactor energy port take any colour (`#exile_core:energy_wires`). Past Act 7 power travels as a laser
beam, its own grid (`docs/progression/design-calls-laser-power.md`, #1104); a Laser Receiver gives it back to wires.

**The wrench** (any `#c:tools/wrench`, right-click):

- on an arm to a block: cycles that colour's side **both → insert → extract → off**; a click tells which (high in, low out,
  middling both, dull off) with sparks drawn into the block, thrown off it, both ways, or a wisp of smoke (#1300);
- on an arm to another wire, or on the core toward a side: turns that join **on or off**;
- sneaking: takes the facade off.

**The wire cutters** (`#exile_core:tools/wire_cutters`, #2690) cut the strand aimed at out of the tile and hand its wire back,
wearing by one; the last strand breaks the tile. A facade keeps the strands out of reach until the wrench lifts it.

**Flow.** Wires hold nothing. Each tick a wire pulls from blocks on its *extract* sides and takes what is pushed into
it, and hands it round-robin to every *insert* end of that colour's network, at most 10,000 FE per connection per
tick. A **signal into the tile stops it taking energy in**. A powered lever can cut the feed.

**Facades.** A painted facade on a tile makes it a full block in that paint's look (and tint), with full collision.
Wires show through a plain facade only when its paint lets light through (glass); a transparent facade hides them even
then. A wrench or goggles show them anyway. Breaking the tile drops every wire and the facade with its paint.

Energy text reads in J and W (`libs/exile-rules` `units/EnergyUnits`, 1 FE = 100 J, 1 FE/t = 2000 W).

## How it is built

`mods/exile-core/src/main/java/com/cybersicilian/exile_core/wiring/`:

- **One block, `exile_core:wire_bundle`** (`WireBundleBlock`, `WireBundleBlockEntity`): a colour bitmask, a mode per
  colour per side (`WireMode`), packed links (per colour, six wire links and six block links, `WireLook`) and an
  optional facade (`BlockState` + `FacadeKind`). The four wire items are `BlockItem`s of that block (`WireItem`).
- **Geometry** (`WireGeometry`): the four cores sit on a tetrahedron around the centre, so seen down any axis the four
  strands never touch. Shapes, the wrench's aim and the client model all use it.
- **Network** (`WireGrid`, `WireEnergy`): a breadth-first walk of one colour's tiles, cached per tile and invalidated
  by a version counter bumped on any wire change. Energy moves through NeoForge's `Capabilities.EnergyStorage.BLOCK`;
  a side answers as an `IEnergyStorage` only where some colour extracts there, so one colour never shadows another.
- **Wrench and reveal** (`WireWrench`, `WireReveal`, `WornReveal`): the wrench is a `RightClickBlock` handler, so it
  works sneaking. `WornReveal` reaches Create's `GogglesItem.isWearingGoggles` by reflection.
- **Client** (`client/WireBundleModel`, `client/WiringClient`): a baked-model wrapper draws the strands (baked once per
  colours-and-links key) and the facade as its paint's own model; facades redraw when the reveal flips.
- **Data**: recipes in `data/exile_core/recipe/wiring/`, `#exile_core:energy_wires`, Engineering build XP in
  `exile/machine_xp/exile_core_wiring.json`; textures drawn by `tools/textures/wire_conduits.py`; ledger rows by
  `tools/progression/generators/wiring/wiring_gen.py`.

## Checked

- `libs/exile-rules` `WiringRulesTest` (colours, J/W) passes.
- `runGameTestServer`: `WireGameTest` passes (2026-11-30, 319 required tests): four colours share a tile, a second red
  does not fit, colours never join and an *off* side unjoins; FE runs on each colour alone between test batteries
  (25,000 FE on red at no more than 10,000 a tick, and each other colour's own amount) and lands only in its own sink;
  a stone-brick facade is a full block and hides the wires, glass shows them through a plain facade but not a
  transparent one, hardened takes obsidian's blast resistance, the tile drops its wires and the painted facade; the
  bench paints a facade and returns the block. `MachineXpGameTest` sees `exile_core:wire_bundle`.

## Not yet checked (needs a client)

The look in a world: strands, sockets and textures, a facade in a wall and its tint, the wrench and goggles reveal,
the wrench's mode clicks and sparks, tooltips. [#1252](https://github.com/cybersicilian/exilecraft/issues/1252).

## Extension points

- More colours: add a `WireColour` (libs/exile-rules) and a `CORNER` in `WireGeometry`; the link packing has room for
  five colours in a `long`.
- A later tier would be a new verb, not a faster wire (rule 2); the power ladder's next step is lasers (#1104).
- The signal wiring reuses the bundle whole: see Signal wires below.
- `TestBatteries` gives a GameTest an FE battery on a lodestone or barrel outside production.

## Signal Wire (#3382, #2498)

Four signal wires (`exile_core:red_signal_wire`, blue,
green, yellow; red at Act 1, all four at Act 3) place `exile_core:signal_bundle`, the same tile class as the energy
wires (`WireBundleBlockEntity`, flagged `isSignal()`) in a block of its own, so the two kinds never share a tile or
join. Laying, the wrench, the cutters, facades and the reveal work as for energy wires.

- Each colour shares a `WireGrid.signal` walk. `WireSignals` reads ordinary sources and powered solids through
  Both or Extract. Every strand carries the strongest input from 0 to 15, regardless of distance. If an input
  falls, the next strongest wins. Each Insert or Both face gives the highest eligible colour as a weak signal.
  Any positive level can open a door, move an actuator or cut an Energy Wire input.
- Set the socket facing a public dial to **Extract**. The level travels away from that socket. Both keeps the
  ordinary control path so existing machine commands work. Info Panels expose the sides and back. The
  `#exile_core:signal_dials` block tag opts in other instruments with a safe analog output. Keep private
  inventories and loot containers out of it. A display or charge data connection alone supplies no signal.
- Ordinary changes settle on neighbour updates. The server checks active dial and powered-switch inputs
  every four ticks to catch quiet changes, including an FE store crossing zero. Unchanged samples reuse
  the walk. One nibble per colour is saved in `signal_levels`. Old `lit` bits load as 15 or 0.
- `SignalWireGameTest` covers a 20-tile run, stronger and weaker inputs, a split, a passive dial, supply
  changes, colour and face isolation, a door and separate Energy Wire.
- Art: the signal wires have their own item icons, and a signal tile's strands are drawn a pixel thinner than an
  energy tile's (2 px square, `WireBundleModel`; #3387).
- The [Signal Wiring](progression/families/vanilla.md#signal-wiring-405-2498-3427) section covers switch power, local readings and component substitutions.
  Keep the wiring in generated structures intact (#1878). Recipe substitutions do not preserve a directional delay or a graded output.

## Actuators and Timers (#3388)

- **Actuator** (`exile_core:actuator`, Act 3, 5 from an iron ingot and a red signal wire): used on any plain block
  (no block entity, breakable, not a wire tile) it sets into that block; the level keeps the positions (`Actuators`,
  saved data), so the block stays its own vanilla self while solid. While a signal tile beside it gives a lit signal
  toward it, the block becomes `exile_core:actuated_block` (`ActuatedBlock`, holding the state in
  `ActuatedBlockEntity`): no collision, no occlusion, drawn only for a player who reveals wires (`ActuatedRenderer`).
  When the wire goes dark it turns back. An actuator requires an adjacent Signal Wire. `WireSignals.refresh`
  settles the actuated blocks beside every tile that flipped; the ghost's `neighborChanged` settles on a cut wire.
  The wire cutters take an actuator out (and put a ghost back); breaking the block drops it.
- **Timers** (`exile_core:timer_1s`, `timer_3s`, `timer_5s`, Act 3; the 1 s from a smooth stone slab, two Cinnabar Dust
  and a red signal wire, then crafted round 1 s to 3 s to 5 s to 1 s): used by hand they switch on or off; while on they
  give a half-second signal pulse every period, which a signal wire beside them carries as any trigger.
- `ActuatorGameTest`: a lever, a 4-tile run and an actuated andesite block that turns passable and back; a 1 s timer
  pulsing a test light at the far end of a wire. Each timer has separate stopped, running and pulse faces.

## Logic Gates and Gate Lamps (#3408)

- **Gates** (`exile_core:and_gate`, `or_gate`, `nand_gate`, `nor_gate`, `xor_gate`, `xnor_gate`, Act 4; the AND from a
  smooth stone slab, Cinnabar Dust, a Signal Torch and a Red Signal Wire, then crafted round AND to OR to NAND to NOR to
  XOR to XNOR to AND): a gate reads the lamps stacked straight up on it (up to 8) and, while its rule holds, is a
  signal source on every side, so a signal wire beside it carries its output as any trigger. XOR is "exactly one lit",
  as in Terraria (`GateLogic`).
- **Logic gate lamps** (`exile_core:logic_gate_lamp`, two from glass, Cinnabar Dust and a Red Signal Wire): lit while a
  signal tile beside it gives a lit signal toward it (`Actuators.litToward`: wires only, so the gate under it never
  lights it back). A lamp stays lit as long as the wire is on. It tells the gate under its stack only when it flips.
- **Faulty lamp** (`exile_core:faulty_logic_gate_lamp`, a lamp and gunpowder): never lit, not an input; in a stack it
  makes the gate give out at random each time an input flips, the chance being its lit lamps over all its lamps.
- `LogicGateGameTest` checks both inputs on an AND gate and the six gate rules. The output light is a test fixture.
  Generate timer faces, gate symbols, the cracked lamp and the Frontier beacon with `tools/textures/signal_tiles.py`.
  An open circle at the output marks an inverted gate. Run the script with `--check` to compare the PNGs.
