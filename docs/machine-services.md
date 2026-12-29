# Machine services

## Build a service port

Make a **Smart Observer** by placing an Electron Tube over a Brass Casing with Cinnabar Dust below.
Set it on a vertical machine wall at port height, with the sensor looking horizontally into the machine.
Put a brass, bronze or cobalt Machine Core on the opposite side of the sensor. A floor or ceiling target
cannot serve this connection. Existing horizontal Observers also work. Point a pipe, cable or funnel at the outer face of the core. The core passes the same item, fluid and energy operations as that machine face. Use the machine's normal port role and direction. A closed face stays closed.

```
                            optional cap
                                 ↓
machine face ← Smart Observer — machine core ← pipe or funnel
```

Use the core with an empty hand to highlight each watched face and preview matching caps. The preview shows compatible parts. Check the machine's upgrade slots for remaining space. A comparator beside the core reads the highest connected signal. It copies the machine's comparator value when available, otherwise the energy fill on that port, otherwise 1 for a recognized connection. With no connection it reads 0.

**Shutoff.** Place a lever on top in place of a cap. Switch it on to disconnect every service arm of that core, including the comparator. Switch it off to reopen the original ports. The underlying machine keeps running under its own controls.

One core can serve multiple sides. Each side repeats only the machine directly opposite. For example, put a mill north of the core and a wash plant west of it with one outward-looking observer on each arm. Connect the mill's output to the plant's input with a belt or pipe between the south and east faces. Each machine retains its inventory. A transfer still needs a transport system. Remove an eye to disconnect that side.

**Direct handoff.** Put a Create Chute on the core and aim two eyes outward on opposite sides. The machine on the north side feeds the south side, and west feeds east. Each pair transfers up to one, two or three items per second according to core grade. Each item attempt checks up to eight input and eight output slots, cycling through large inventories. A full receiver leaves the product at its source. The chute is the fitting and its own inventory is separate. Use belts and funnels for high throughput.

## Fit a cap

Place one of these blocks on top of the core. The table gives brass values. A single cap can serve compatible machines on multiple arms. A machine can also take a different assembly on another side. Use an exposed exterior face. On Oritech, place the eye against the controller for a rate change, or a configured port core to extend its connection.

| Assembly | Cap | Effect on compatible machines |
|---|---|---|
| Air handler | Create Encased Fan | 20% more work rate |
| Auxiliary chamber | Create Brass Casing | One additional job per cycle, subject to normal materials, output space and power |
| Heat exchanger | Copper Grate | 1.15 times the work per unit of fuel or charge |
| Recovery assembly | Create Millstone | 10 percentage points of recovery on the Fish Weir and Abattoir, or improved reactor recovery |
| Condenser | Create Fluid Tank | 20% more work rate on wet processes |
| Pressure vessel | Create Item Vault | 25% additional local capacity |

These are passive upgrades. Caps use existing upgrade effects. They do not create gas, simulate heat transfer or manufacture byproducts. A tank or vault used as a cap keeps its own contents separate. Disconnecting a port never copies stacks or moves them on its own.

## Grade and connections

Replace only the Machine Core to change grade. Use an empty hand on it to see the grade and trace each connection. The short sparks above the observers show direction during a chute transfer. A shared cap pulses toward its compatible faces every four seconds. The number of sparks matches the grade. A connection shows physical compatibility. Each machine still decides which upgrades fit its budget.

| Core | Fan or condenser | Exchanger work per unit | Vault | Recovery | Chamber jobs or chute items per second per axis |
|---|---:|---:|---:|---:|---:|
| Brass I | +20% | +15% | +25% | +10 points | 1 |
| Bronze II | +30% | +22.5% | +37.5% | +15 points | 2 |
| Cobalt III | +40% | +30% | +50% | +20 points | 3 |

One air handler between the Factory Hall controller and a Curing Chamber wall serves both. Set their faces four blocks apart with the core halfway between them. The two observers face away from each other. Add the fan above the core and leave the two other sides open for piping or inspection.

## Specialist uses

| Family | Assembly | What changes |
|---|---|---|
| Factory Hall | Air handler on the controller | Vents the interior more frequently. The full pollution still moves outside. |
| Curing Chamber | Air handler | Cool days cure and age food faster, up to twice the normal rate. Warm days and spoilage use the normal calendar. |
| Spring House | Condenser | Collects more seep water, up to twice the local rate. Climate and overflow still apply. |
| Greenhouse | Heat exchanger | More wettings per cistern level and less water per hydroponic dose. The seal and fertiliser requirements stay in force. |
| Fusion Reactor | Heat exchanger | Reduces ignition charge. A burner still needs tritium. |
| Rift Stabilizer | Heat exchanger | Reduces charge per successful crossing. Window and landing checks still apply. |
| Great Cauldron | Auxiliary chamber | Adds one to three extra batches when bottling starts, up to three extra in total. Each vial still needs a container. |
| Grand Assembly | Pressure vessel | Draws ingredients from containers two, three or four blocks beyond normal reach along the four straight horizontal lines through the table. Multiple vessels reach up to eight extra blocks. |
| Heartblood Circle | Pressure vessel | The strongest vessel extends timed potion effects by up to 50%. Costs, offering, channel time and zero ordinary slots stay the same. |
| Observatory | Auxiliary chamber | The core glows and outputs redstone strength 5, 10 or 15 on clear lines of sight to the local night sky. Run dust to another machine's redstone input for a night shift. It checks once a second. |
| RBMK | Air handler, exchanger, chamber or recovery assembly | Uses the reactor's existing rod speed, burnup, grid size and recovery rules. One chamber already reaches the grid limit of 19. |

The exchanger can at most halve water and beam costs on these specialist machines. A cobalt exchanger, for example, takes a 250 mB hydroponic dose down to 192 mB. The tank on a condenser and the vault on a pressure vessel retain their own storage.

## Building a service upgrade

Start with a wall-mounted Smart Observer, one core and its cap. Inspect the core with an empty hand to see the
matching structure and its next missing block. Stand at the core facing away from the machine. Place the
middle of the first row against the core at the same height. Build outward, then up. The open spaces are
free. A completed top course carries a moving particle when the entire structure is present and loaded.

A complete structure adds half a grade multiplier and one throughput unit to that arm, up to four of each.
The cap determines which number applies. For example, the Great Cauldron’s Bottling Bench with a brass
core and brass casing gives two extra batches instead of one. The usual machine limits and available
upgrade slots still apply. Remove any required block to return to the ordinary cap effect. The parts
stay in the world and unloaded sections never force chunks to load.

The core face shows one, two or three marks for brass, bronze or cobalt. With space above the observer,
a chute shows a feed drive and rollers, an encased fan has a finned motor, a fluid tank has a jacket
and a brass casing has a sight glass. These covers show the installed hardware. Check the panel for
the effect accepted by the machine.

## Construction data and previews

Run `python3 -B tools/multiblocks/build_book.py /tmp/exile-builds.html` and open the resulting local page.
Select a frame or its named addition, then use Slice to build one layer at a time. Each bill uses one
available choice per symbol. The key lists the alternatives. The equipment for the service connection
appears below the upgrade materials. Dimensions use width × depth × height.

- `data/exile_core/exile/service_yards/structures.json` maps a host to an assembly, block IDs and layers.
  Layers start at the ground. Rows run outward from the core, left to right as you look away from the
  machine. Use an odd width up to 49, 49 rows at most, up to 48 layers and at most 2,048 occupied cells.
- `tools/multiblocks/architecture.json` describes the formed geometry in blocks. Reuse a role with
  `properties.plan.shape_keys` when a bearing or window has its own ingredient. A drive specifies
  part, pivot, axis, motion and swing. The companion slide `$cycle` takes its travel in sixteenths.
- Run `hand_models.py` for stock textures and hand frames, `formed_models.py` for machine parts and
  `service_models.py` for core housings from `tools/multiblocks/`. Each accepts `--check`.
  `check_build_book.py` checks material availability, orientation, counts and the matching Ponder frames.
- A changed ingredient applies when assembling a frame. Check the current build list before dismantling
  an older machine. Rebuilding can require replacement blocks.

## Compatibility and tests

- The reloadable catalog lives in `data/exile_core/exile/machine_services/main.json`. Groups list formed family IDs (group shared by all sizes), controller definitions and exact physical block IDs. Membership grants the meter and access to available sided ports. Only listed assembly groups receive the associated stat. Keep optional mod IDs in data. Each tier defines a fractional effect multiplier (scale) and a whole throughput count (units). The base tier defaults to one of each.
- A cap block identifies exactly one assembly across packs. Invalid data retains the previous table. Override the file at the same location to change it. Support new effects by implementing the consumer first. Do not grant speed or extra output to machines with no matching operation.
- Exile uses the existing upgrade budget and kind filter. Oritech processors apply external speed and efficiency to their native rate once. Native slots, extenders, ownership and recipe choices remain with Oritech. Third-party machines without an upgrade reader retain the port and meter only.
- Run `python3 -B tools/multiblocks/check_services.py` and the standalone `ServiceBookTest` with the catalog path. On the combined game build run `ServiceGameTest` with Create and Oritech installed. Verify rotation, full outputs, multiple arms, cap removal, unload, reload and disconnected pipes on a real server.
