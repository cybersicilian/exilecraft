# Reach Works

[#3867](https://github.com/cybersicilian/exilecraft/issues/3867) · Act 10 · [Reach Rules](act-10-reaches.md)

## Acceptance

- A Strikefields bolt fills one reserve once. A paid line supplies a distant receiver. A full or sleeping receiver leaves the balance in the bank.
- Each Works runs a useful independent operation and expands by installing materials. Existing hand operations still run.
- A single linked order makes a Starlit Lens through the actual inscriber. Missing stock, a sleeping station or a full destination stops the next transfer before payment.

## Implementation Order

1. Trace the existing storm, formed controller and inventory paths. Check the recipe IDs against the pack.
2. Implement Storm Ground first. Verify strike accounting, persistence, priority and receiver backpressure.
3. Wire the other three stations and their paid upgrades. Verify individual batches, route validation and repeatable orders.
4. Check the actual game entry points, verify source and arithmetic offline, and track the combined-pack run under #3867.

## Commissioning

Form the machine as usual, set it to Run and obey its signal controls. At the controller, fit one tuned component with eight of its Reach's dust in your off hand. Each additional module costs the same. Use a compass on the controller for the readings. Use shears to cut the newest link. Unforming returns the modules, vents stored power and releases the links. The dust and link materials pay for installation.

| Works | Module | Capacity per Module | Limit |
| --- | --- | --- | --- |
| Storm Ground | Tuned Surge Arrester + 8 Fulgurium Dust | 10,000,000 FE, 4 outlets, 20,000 FE/t, 1 collector | 4 |
| Escapement Mill | Tuned Governor Axle + 8 Tensium Dust | 256,000 RPM-ticks, 16 governed frames, 16 grinding batches per second | 4 |
| Starfire Temper | Tuned Quench Cam + 8 Pyrrhium Dust | 1,000,000 FE, 64 molds | 4 |
| Prism Veil | Tuned Prism Socket + 8 Prismium Dust | 400,000 FE, 1 aperture | 8 |

Use a barrel on a Mill, Temper or Veil controller, then on a barrel within 16 blocks to link its stock. A survey takes no materials until the last click. Repeat the first click to cancel. All controllers and destinations must be loaded and ticking. No route forces a chunk to load.

## Storm Ground

Form the Works in the Strikefields. Place lightning rods on top of formed cells under open sky. The storm selects the tallest reachable rod. When it belongs to the Works, the storm can also strike other rods on that same frame up to the number of installed arresters. Each struck rod can charge the reserve once per six-second interval. The bank takes up to 50,000 FE from the strike. Any remainder goes to ordinary adjacent storage. A copper spire can still crystallize Raw Fulgurium.

Select the controller with Fulgurium Wire, then select a powered machine's receiving face in the Strikefields or another commissioned Works controller. Each line costs 16 wire. The Works links span dimensions. The Mill converts 1 FE into 1 RPM-tick, the Temper banks FE and the Veil supplies a freight connection powered by sunlight.

Hold a redstone torch in the off hand when finishing a line to make it a priority circuit. Priority loads draw first. Ordinary outlets share the remaining rate and stop at 20% of capacity. A full, removed or unloaded receiver draws nothing. The bank retains all FE that a receiver declines.

## Escapement Mill

Fit a shaft facing a turning Create shaft to wind the flywheel. The shaft pays for a stored turn or a hand-process stroke once. A revolution costs 1,200 RPM-ticks. Connect a crank-driven production frame by using a Tensium Ingot on the Mill controller and then on the frame. Each connection costs one ingot. The Mill checks its governed line once a second and turns ready frames together, respecting their stock, output room, recovery and signals.

The Mill grinds 16 Raw Tensium into 8 Tensium Dust for 8,000 RPM-ticks per batch. A clock switches the Mill between grinding and Lens orders. Governed shafts keep running in either mode.

## Starfire Temper

The Works casts from its linked barrel once per second when powered. A single water bucket cools a whole run and returns an empty bucket. Mix stock in the same barrel. The quench cams allocate molds to Prismium first, then iron, copper and gold. The barrel must fit the products and the empty bucket before the Works spends any stock.

| Input per Mold | Output | Power |
| --- | --- | --- |
| 4 Raw Prismium + 1 Pyrrhium Dust | 1 Prismium Ingot | 2,000 FE |
| 1 Raw Iron | 1 Iron Ingot | 500 FE |
| 1 Raw Copper | 1 Copper Ingot | 500 FE |
| 1 Raw Gold | 1 Gold Ingot | 500 FE |

## Prism Veil

Build in the Long Noon. Aim sunlit mirrors at the formed frame. A mirror supplies up to 40,000 FE every two seconds. Use a Prismium Ingot on the controller, then select the source and destination barrels or tank faces with the ingot. Each route costs one ingot. For a crossing between the Overworld and a Reach, select the charged Overworld Rift Stabilizer before the two endpoints. For a Reach-to-Reach crossing, select both Overworld stabilizers before the endpoints. Each window must remain open and charged.

An aperture sends one complete stack or up to 4,000 mB per second for 10,000 FE. When the destination cannot take the entire shipment, it waits. If a fluid handler changes its answer between simulation and delivery, the Works returns the remainder to the source or keeps it for the next delivery. Recommissioning the same Veil recovers held fluid.

## Starlit Lens Orders

Connect the Mill, Temper and Veil to one Storm Ground. Link separate stock barrels at the Mill and Veil. Use a clock on the Mill to switch to Lens orders. The smallest order produces eight sets. The Mill and Veil scale the order together up to 32 sets.

| Stage | Stock per Eight Sets | Output | Cost |
| --- | --- | --- | --- |
| Mill | 16 Raw Tensium | 8 Tensium Dust | 8,000 RPM-ticks |
| Storm Ground | 48 Fulgurium Wire | 8 Fulgurium Dust | 10,000 FE |
| Temper | 32 Raw Prismium + 8 Pyrrhium Dust | 8 Prismium Ingots | 16,000 FE |
| Veil | Three finished ingredients | One shipment to the Veil barrel | 10,000 FE |

Load all the materials in the Mill barrel with one water bucket per order. The Mill checks all four controllers, the input stock, the empty bucket's return space and the receiving barrel before committing the order. An inscriber beside the Veil barrel can receive one complete set at a time. Use a clock on the Veil to toggle this feed. The inscriber still requires its normal power, clean room and output space. Remove the finished Lenses to keep the line running.
