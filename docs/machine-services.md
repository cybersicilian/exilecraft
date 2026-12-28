# Machine services

## Build a service port

Place an observer horizontally with its **eyes against a machine**. Put a brass, bronze or cobalt Machine Core on the red dot side. Point a pipe, cable or funnel at the outer face of the core. The core passes the same item, fluid and energy operations as that machine face. Use the machine's normal port role and direction. A closed face stays closed.

```
                            optional cap
                                 ↓
machine face ← observer eyes — machine core ← pipe or funnel
```

Use the core with an empty hand to highlight each watched face and preview matching caps. The preview shows compatible parts. Check the machine's upgrade slots for remaining space. A comparator beside the core reads the highest connected signal. It copies the machine's comparator value when available, otherwise the energy fill on that port, otherwise 1 for a recognized connection. With no connection it reads 0.

**Shutoff.** Place a lever on top in place of a cap. Switch it on to disconnect every service arm of that core, including the comparator. Switch it off to reopen the original ports. The underlying machine keeps running under its own controls.

One core can serve multiple sides. Each side repeats only the machine directly opposite. For example, put a mill north of the core and a wash plant west of it with one outward-looking observer on each arm. Connect the mill's output to the plant's input with a belt or pipe between the south and east faces. Each machine retains its inventory. A transfer still needs a transport system. Remove an eye to disconnect that side.

**Direct handoff.** Put a Create Chute on the core and aim two eyes outward on opposite sides. The machine on the north side feeds the south side, and west feeds east. Each pair transfers at most one item per second. Each attempt checks up to eight input and eight output slots, cycling through large inventories. A full receiver leaves the product at its source. The chute is the fitting and its own inventory is separate. Use belts and funnels for high throughput.

## Fit a cap

Place one of these blocks on top of the core. A single cap can serve compatible machines on multiple arms. A machine can also take a different assembly on another side. Use an exposed exterior face. On Oritech, place the eye against the controller for a rate change, or a configured port core to extend its connection.

| Assembly | Cap | Effect on compatible machines |
|---|---|---|
| Air handler | Create Encased Fan | 20% more work rate |
| Auxiliary chamber | Create Brass Casing | One additional job per cycle, subject to normal materials, output space and power |
| Heat exchanger | Copper Grate | 1.15 times the work per unit of fuel or charge |
| Recovery assembly | Create Millstone | 10 percentage points of recovery on the Fish Weir and Abattoir |
| Condenser | Create Fluid Tank | 20% more work rate on wet processes |
| Pressure vessel | Create Item Vault | 25% additional local capacity |

These are passive upgrades. Caps use existing upgrade effects. They do not create gas, simulate heat transfer or manufacture byproducts. A tank or vault used as a cap keeps its own contents separate. Disconnecting a port never copies stacks or moves them on its own.

## Compatibility and tests

- The reloadable catalog lives in `data/exile_core/exile/machine_services/main.json`. Groups list formed family IDs (group shared by all sizes), controller definitions and exact physical block IDs. Membership grants the meter and access to available sided ports. Only listed assembly groups receive the associated stat. Keep optional mod IDs in data.
- A cap block identifies exactly one assembly across packs. Invalid data retains the previous table. Override the file at the same location to change it. Support new effects by implementing the consumer first. Do not grant speed or extra output to machines with no matching operation.
- Exile uses the existing upgrade budget and kind filter. Oritech processors apply external speed and efficiency to their native rate once. Native slots, extenders, ownership and recipe choices remain with Oritech. Third-party machines without an upgrade reader retain the port and meter only.
- Run `python3 -B tools/multiblocks/check_services.py` and the standalone `ServiceBookTest` with the catalog path. On the combined game build run `ServiceGameTest` with Create and Oritech installed. Verify rotation, full outputs, multiple arms, cap removal, unload, reload and disconnected pipes on a real server.
