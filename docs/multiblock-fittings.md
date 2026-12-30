# Fittings and Inspection

Crouch and look at a formed machine with a forming hammer. Its fitting ghosts show the part and position. A mark
identifies an installed part. An obstruction gets a placement warning. Hold the specific fitting instead to
show just its sockets. The panel’s ghost action also shows available general upgrade positions. The hammer
still strikes and dismantles in the usual way.

| Fitting | Job | When it is removed |
| --- | --- | --- |
| Enderic Laser above the Machine Shop lathe | Cut plates into wire and rods into screws using the shop’s existing recipes and charge | Special stock waits on the rack. Take it back or refit the head. |
| Oritech pump against the outer end of the Gas Wash Plant manifold | Accept hydrochloric acid for four metal per ore. Oxygen yields three. Read gas, power and yield on the drum. | Acid waits in the tank. Drain through the manifold before changing gas or refit the pump. |
| Create chute on a hand machine | The paid stroke goes directly to the chute. A full chute prevents spending the input. | The operator gets the product. |
| Stone pressure plate beside a treatment station | Exactly one living player must crouch on the plate. Only a successful dose costs a reagent. | The operator receives the dose. |
| Create chute on a supported machine outlet | Dispatch one item a second through the machine’s registered extraction face when running and room exists. | Collect by hand or existing automation. |
| Lever on the windmill tower’s local west face | Power the lever to brake the shaft. | The wind and existing running controls govern the shaft again. |
| Oak fence gate on the weir stakes | Open to release fish before collection. | Normal fishing resumes. |
| Fillable Exile cauldron on greenhouse glazing | Draw water from the roof before drawing from the cistern. | The cistern supplies the greenhouse. |
| Brick wall above the kiln flue | Route smoke and the full pollution load through the clear top. | A missing or obstructed stack vents locally. |
| Storehouse rack directly above the controller | Use a partial stack on the desk to order up to 16 matching items from accessible, unowned fixed stock. | The desk returns to normal access. |
| Tuned note block | Ring for a recorded output or a transition into a fault, limited to one note per second. Compatible external recipe events use a note block above the controller. | Work continues quietly. |

The specialist blocks act as physical tools. Their presence changes the machine’s accepted inputs. They do
not transfer their own power or multiply the machine’s upgrades. A treatment uses its existing duration and
refuses a redundant dose. The Ritual Cairn keeps its own foundations, wells and animated rites.

For a configurable connection to another machine, see [Machine services](machine-services.md). A Smart Observer
reads the target face and an adjacent core repeats its capabilities. The service cap passes through the same
upgrade search as a local modifier. Hand processes accept a speed cap. A chute on the service core transfers
between opposed faces, while a chute directly on a marked fitting collects from that machine.

## Connecting a Machine

Open **Ports** and select a connection to see its position on the machine for ten seconds. Coordinates
are block offsets from the controller in world axes after rotation. Sort by the coordinates for the
nearest connections first. A direct port marks a working part. An open socket marks the adjacent space
where a fitting belongs. A fitted socket has the required block. A blocked socket needs clearing. These
marks describe the machine and its fittings. The attached transport controls its own route and filters.

| Destination | Supply | Collect |
| --- | --- | --- |
| Hand machine with a product | Feed the plate from a hopper, funnel, item pipe or storage bus | Pull from the bed, or fit a Create chute for direct delivery |
| Treatment station | Feed its reagent and fit a stone pressure plate | One living player must crouch alone on the plate. An active dose prevents another charge |
| Kiln and bloomery | Use the hatch or taphole inventory | The station’s own item rules apply |
| Power Loom | Insert yarn at the warp and drive the shaft | Extract cloth |
| Sintering Furnace | Feed powder to the press, argon to Gas and FE to Power | Take ingots from Output |
| Curing Chamber and Fish Weir | Hang cuts at the beam or let the weir trap a catch | Extract cured cuts at the wall or fish from the basket |
| Great Cauldron and Heartblood Circle | Fill the water supply at the firebox or pipe blood into the chalices | Use the vat or altar for the final operation |
| Fusion Reactor | Couple the breeder to Fuel and aim the ignition beam at the laser port. Automatic ignition starts disabled | Take FE from Power |
| Grand Assembly | Put supplies on the bench shelf | The grid and press still do the assembly |
| Storehouse | Fit a rack above an unowned fixed stockpile desk | The counter accepts and supplies up to 16 items per operation. Private stock stays closed |
| Factory Hall | Connect to a paired wall or roof port of the matching type | The opposite side of that pair reaches the room. Crouch with an empty hand to inspect the controller while keeping the doorway usable |

On **Work**, **Feed** controls external item insertion. **Eject** controls external item extraction
and fitted delivery chutes on hand machines. Their lamps light when open. Both start open, including
on existing machines. Closing one keeps the other direction and manual access available. A closed
outlet keeps automatic hand products on the bed. A successful manual stroke delivers to the operator
if there is no active chute. Fluid, energy, shafts and specialist connections have their own rules.
**Ports** shows which connection is closed. A [Machine Core](machine-services.md) can extend a
compatible face and respects its direction, filtering and capacity.

For a single hand operation, take the payment in your main hand and use **Crank**. Using the part in
the world works the same way. For automatic cycles, put material in the inlet. All three paths share
cost, clearance and recovery. A full bed or fitted delivery chute leaves the automatic payment in
the inlet. **Hold** stops new work. A stroke already paid for keeps its recovery time. The redstone
selector chooses when work can run. At a station with **Automatic Transfers**, it gates transport.

For mod integrations, query the matching NeoForge item, fluid or energy capability on the named part.
Simulate before committing and keep any remainder. Reacquire a connection on invalidation. The machine can
unform, lose a fitting, change ownership or unload between calls. Shaft, beam and treatment connections
use their own physical rules.

## Other Structures

The hammer reads native Oritech core and socket positions and the next refinery module. The mod owns formation
and yields. Factory Hall and Storehouse use their own wall patterns. Ladder stations show built rank, connected
panel hosts show their readings and other modded block entities can expose a sided tank or energy reading.
A multivessel port cycles through up to eight tanks. Room cards show a nearby specialization when one or two
requirements remain. A sweep traces the floor outline. Generated station stamps prefer a clear working side
within the existing protection and replacement limits. Single-block fallbacks and existing builds stay intact.

Crouch and use an empty hand on an RBMK lid to inspect the column below. The reading follows the column
type, including fuel and hull temperature, control targets, boiler water or processed material. Watch the
Factory Hall ports for a flash on a successful transfer. Inspection also covers bee climate, disconnected or
overloaded kinetic networks, refinery module outputs and the turret target when the native integration is present.

## Industrial layouts

Build the full frame from the ledger. Face the central desk on the long or short front edge as shown in the
plan and strike the controller with a forming hammer. Load the entire footprint and leave the marked air
channels open. Check the same channels if a paid stroke fails. Each of these four Act 10 machines requires the entire
structure. Complete one operation to earn its advancement.

| Machine | Width × depth × height | Placed blocks | Controller | One stroke | Recovery |
| --- | --- | ---: | --- | --- | ---: |
| Storm Ground Works | 43 × 23 × 39 | 1,952 | Earthing Bar | 48 Fulgurium Wire → 8 Fulgurium Dust | 9 s |
| Starfire Temper Works | 27 × 47 × 26 | 4,319 | Tempering Tuyere | 4 Blaze Powder → 5 minutes of Strength | 8 s |
| Prism Veil Works | 35 × 35 × 34 | 1,406 | Veil Prism | 1 Prismium Dust → 8 minutes of Invisibility | 9 s |
| Escapement Mill Works | 49 × 19 × 32 | 2,540 | Index Wheel | 16 Raw Tensium → 8 Tensium Dust | 8 s |

The controller is part of the structure. Make each controller at the Engineering Bench and match the
symbol on its lid to the one on the formed desk. Each works has eight base slots. Speed shortens recovery. The numbers above include the controller and
exclude empty cells and upgrades. The frame defines block collision. Ladders and railings on the formed
model are visual details. The controller and physical attachments handle interaction.

## Data contract

Add a JSON object under `data/<namespace>/exile/fittings/`. The keys are namespaced definition or family IDs.
Exact definitions take precedence over the definition namespace plus `form.group`. Files load in resource ID
order with the last valid profile for a key winning. A resource pack supplies the existing model and texture
assets. The server supplies the mount coordinates and stroke samples through the formed body’s normal sync.

| Key | Meaning |
| --- | --- |
| `ports` | Named part to connection kinds. Use `item_in`, `item_out`, `items`, `fluid_in`, `fluid_out`, `fluid`, `power_in`, `power_out` or a specialist role in `MachinePanel.Link`. Listings describe existing handlers. They grant no transfer rights. `StockMachine` derives its item connections from its actual `StockPort`. |
| `instrument`, optional `gauge` | Named part and zero-based gauge index on the plate. Analog readers get 0–15 for its value. Other cells report idle 1, working 5, starved 9, blocked 12 or hot 15. A watched controller reports 1 plus its fitted count up to 15 while formed. |
| `mounts` | Each entry names a unique `role`, a `part`, a local `face` and a full block ID. Roles are `laser`, `acid`, `deliver`, `patient`, `dispatch`, `chime`, `brake`, `release`, `gutter` and `exhaust`. Job logic owns the capability. |
| `accepts` | Optional list of ordinary upgrade kinds, filtered before slot accounting. Hand machines use speed and extender. An absent or empty list preserves the general search. |
| `stroke` | Optional 2–32 equally spaced integer samples in hundredths of a turn or of the declared swing. Start at zero. End spins on a whole turn and slides at zero. The hand operation’s recovery time sets duration. |

Use a south-facing plan. The first matching part on the requested outer plane supplies the base. Include kept
cells and interior space in the bounds. Rotate the position and face together. Blockage never moves the socket.
Leave the control face, moving volume and door clear. Use a clear space above a note block or chute for its
inlay. The lookup checks loaded fittings when used. Site geometry is cached per master and profile.

### Drawing a mechanism

Edit the source in `tools/multiblocks/workshop/` for compact machines (sixteenths of a block) or
`tools/multiblocks/works/` for industrial machines (blocks). The origin is the rear left floor corner.
Use half-open boxes, drums, rings and repeats as described in `hand_models.py`. A drawing declares
its materials, finish, stationary body, drive with pivot, moving members and secondary layers.
Use `$stroke` for a linked slide, `$pulse` for an out-and-back action and `$turn` for a second wheel
on the drive axis. Its step is degrees per sampled turn. A lit layer with `until:stroke_ready` marks
recovery even when the moving part is partly hidden.

The industrial compiler takes `frame`, `desk` and `clear` from that same drawing. It writes structural
keys B/S, controller C and checked air X. Spaces are unconstrained. Each `_works` drawing specifies its structural
materials, upgrades and full process, including the recovery in ticks. Its group identifies the family
for fittings and services.
Run `python3 -B tools/multiblocks/hand_models.py` to regenerate plans, meshes and swatches. Use
`formed_models.py` for the other generated bodies. Reload resources and server data together.
Re-form existing machines to pick up changes to saved model keys or geometry.

### Construction materials

A formed machine keeps the block states used to build it. The grain silo takes its wall
texture from each wall block, its footing from the foundation and its roof from the roof
course. Changing spruce to birch, logs or bricks changes the corresponding surface. Two
controller buildings already show the placed blocks directly.

A working part has a material edge around a stamped face. The first culled side quad
supplies its structural material so the machine can carry that material across a rail
without repeating the stamp. The separate working face and the raised control retain
the stamp. See [materials and working faces](../tools/multiblocks/README.md).

In `tools/multiblocks/construction.json`, each family maps a surface to one or more
pattern letters. A capital letter names a stock texture channel. A full tile name
selects one sculpted surface. Keep the moving parts, lights, labels and small fittings
on their own art. Run `python3 -B tools/multiblocks/construction.py` after changing the
geometry, keys or bindings. It writes local cell offsets to
`assets/exile_core/formed_materials.json`. Resource packs can replace that file.

The client rotates the pattern with the machine and cuts each mapped face along
block boundaries. Each piece takes the texture of the corresponding block, including
its orientation on full cube faces. A partial face uses the corresponding portion
of the texture. Stripes, checkerboards and individual accents can cross a wide panel.
For a sculpted overhang outside the mapped cells, the nearest eligible block supplies
the texture. A block without a culled face supplies its particle sprite. Unavailable
sources retain the authored surface. The client reuses the synced construction data
and caches the result. Block entities, connected textures and biome tints are not replayed.

`fittings.json` places reusable small details in block coordinates. Insert dimensions
are in sixteenths. `material_patterns.json` holds the original 16-pixel relief and grain
maps for the remaining surfaces. Each digit indexes a seven-shade material ramp.
Regenerate the hand models, formed models, service models and Heartblood tiles
before running the checks below.

### Check the wall materials in game

Build two 5 × 5 × 5 grain silos with the same foundation, roof, chute and control
plate. Use 34 spruce planks for the first wall. For the second, stand at the chute
and use 15 birch planks to the left of the centre line, 15 dark oak planks to the
right and four stripped oak logs on the line. Form both with the hammer. Check
both faces of the second silo and compare the roof, footing and moving parts.
Turn the pattern a quarter turn and repeat. After a resource reload and a remote
rejoin, verify the same arrangement from a second client. Dismantle and check
that the logs keep their original axes.

## Checks

Run from the root with Python and JDK 21. Use `check_fittings.py --catalogue` to compare dimensions,
drives, additional model layers, mount roles and service choices for each layout. A dash in the drive
column means the definition has no signature part. Some machines use a dedicated renderer.

```sh
python3 -B tools/multiblocks/check_fittings.py --motion
python3 -B tools/multiblocks/check_services.py
python3 -B tools/multiblocks/hand_models.py --check
python3 -B tools/multiblocks/check_workshop.py
python3 -B tools/multiblocks/formed_models.py --check
python3 -B tools/multiblocks/construction.py --check
python3 -B tools/multiblocks/check_face_grid.py
python3 -B tools/multiblocks/heartblood.py --check
python3 -B tools/multiblocks/look_check.py --check
python3 -B tools/structures/check_hearth_stamps.py
python3 -B tools/advancements/test_act_multiblocks.py
```

Use the coordinated game slot for the `service_fittings` and `hand_process` GameTest batches with Create, Oritech, ChemLib and the
progression datapack. This exercises real mounts, removal, cached input simulations and synced coordinates.
Follow [#3756](https://github.com/cybersicilian/exilecraft/issues/3756) for loaded-stock tests,
[#3759](https://github.com/cybersicilian/exilecraft/issues/3759) for live acceptance and
[#3760](https://github.com/cybersicilian/exilecraft/issues/3760) for remaining individual designs.
