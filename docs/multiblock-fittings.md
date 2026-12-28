# Fittings and inspection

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
| Tuned note block | Ring for a recorded output or a transition into a fault, limited to one note per second. Compatible external recipe events use a note block above the controller. | Work continues quietly. |

The specialist blocks act as physical tools. Their presence changes the machine’s accepted inputs. They do
not transfer their own power or multiply the machine’s upgrades. A treatment uses its existing duration and
refuses a redundant dose. The Ritual Cairn keeps its own foundations, wells and animated rites.

For a configurable connection to another machine, see [Machine services](machine-services.md). An observer
reads the target face and an adjacent core repeats its capabilities. The service cap passes through the same
upgrade search as a local modifier. Hand processes accept a speed cap. A chute on the service core transfers
between opposed faces, while a chute directly on a marked fitting collects from that machine.

## Other structures

The hammer reads native Oritech core and socket positions and the next refinery module. The mod owns formation
and yields. Factory Hall and Storehouse use their own wall patterns. Ladder stations show built rank, connected
panel hosts show their readings and other modded block entities can expose a sided tank or energy reading.
A multivessel port cycles through up to eight tanks. Room cards show a nearby specialization when one or two
requirements remain. A sweep traces the floor outline. Generated station stamps prefer a clear working side
within the existing protection and replacement limits. Single-block fallbacks and existing builds stay intact.

## Data contract

Add a JSON object under `data/<namespace>/exile/fittings/`. The keys are namespaced definition or family IDs.
Exact definitions take precedence over the definition namespace plus `form.group`. Files load in resource ID
order with the last valid profile for a key winning. A resource pack supplies the existing model and texture
assets. The server supplies the mount coordinates and stroke samples through the formed body’s normal sync.

| Key | Meaning |
| --- | --- |
| `instrument`, optional `gauge` | Named part and zero-based gauge index on the plate. Analog readers get 0–15 for its value. Other cells report idle 1, working 5, starved 9, blocked 12 or hot 15. A watched controller reports 1 plus its fitted count up to 15 while formed. |
| `mounts` | Each entry names a unique `role`, a `part`, a local `face` and a full block ID. Roles are `laser`, `acid`, `deliver`, `patient`, `dispatch` and `chime`. Job logic owns the capability. |
| `accepts` | Optional list of ordinary upgrade kinds, filtered before slot accounting. Hand machines use speed and extender. An absent or empty list preserves the general search. |
| `stroke` | Optional 2–32 equally spaced integer samples in hundredths of a turn or of the declared swing. Start at zero. End spins on a whole turn and slides at zero. The hand operation’s recovery time sets duration. |

Use a south-facing plan. The first matching part on the requested outer plane supplies the base. Include kept
cells and interior space in the bounds. Rotate the position and face together. Blockage never moves the socket.
Leave the control face, moving volume and door clear. Use a clear space above a note block or chute for its
inlay. The lookup checks loaded fittings when used. Site geometry is cached per master and profile.
The five hand mechanisms are generated from their frame patterns using the existing four era sheets.

## Checks

Run from the root with Python and JDK 21.

```sh
python3 -B tools/multiblocks/check_fittings.py --motion
python3 -B tools/multiblocks/check_services.py
python3 -B tools/multiblocks/hand_models.py --check
python3 -B tools/multiblocks/look_check.py --check
python3 -B tools/structures/check_hearth_stamps.py
python3 -B tools/advancements/test_act_multiblocks.py
```

Use the coordinated game slot for the `service_fittings` GameTest batch with Create, Oritech, ChemLib and the
progression datapack. This exercises real mounts, removal, cached input simulations and synced coordinates.
Follow [#3756](https://github.com/cybersicilian/exilecraft/issues/3756) for loaded-stock tests,
[#3759](https://github.com/cybersicilian/exilecraft/issues/3759) for live acceptance and
[#3760](https://github.com/cybersicilian/exilecraft/issues/3760) for remaining individual designs.
