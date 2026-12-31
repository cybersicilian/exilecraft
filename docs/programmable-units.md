# Programming Autonomous Units

Use **Lua** on a CC: Tweaked computer or turtle. Type `orders` for the target list,
or `orders logistics north` to inspect a roboport directly north of the computer.
Each target lists its commands and current readings. Existing turtle programs, train
schedules, construction plans, filters, and native controls continue to work.

## Program a Work Cycle

Workers start in `auto`. A program can take over one decision, inspect the result,
and release it. Run `help orders` for the in-game reference. For example, put a
computer south of a roboport. Give the closest pending repair ten seconds of
construction priority. In quiet periods let the port handle its whole queue.

```lua
local orders = require("exile.orders")
local crew = assert(orders.open("construction", "north"))
while true do
    local best, distance
    local port = assert(crew:status())
    for _, job in ipairs(assert(crew:run("scan")).jobs) do
        local d = (job.x-port.x)^2 + (job.y-port.y)^2 + (job.z-port.z)^2
        if job.job == "repair" and (not distance or d < distance) then
            best, distance = job, d
        end
    end
    if best then
        assert(crew:run("repair", {x=best.x, y=best.y, z=best.z, seconds=10}))
    else
        assert(crew:run("auto"))
    end
    sleep(10)
end
```

All worker commands accept a single options table unless noted. Positions use absolute
whole block coordinates. An order replaces the previous order on that worker or bay.
Set `seconds` from 1 to 60 (default 30). Renew an order for longer work. A completed
one-shot order, expiry or `unit:run("auto")` restores normal behavior. `hold` takes
seconds as a number and `resume` releases the order. Programs can read `mode`,
`remaining`, `held`, `x`, `y` and `z` from `status()`. A successful call accepts the
order. Check the world or scan again for completion.

## Construction and Logistics

Control each bay independently. Specify a job with a point `{x=12,y=65,z=-4}`
or omit the point to select that kind of work across the connected network.
Use `scan` for a 12-block window around the port, or pass a point to center the
window there. The scan reports up to 64 `jobs`, `truncated`, nearby `flying` robots
of that kind and the port's combined `charging` count. Allow at least two game ticks
between scans on one computer. A point must be loaded and within the port's own
horizontal coverage. A busy scan returns `nil, "busy"`.

| Command | How the Fleet Chooses Work |
| --- | --- |
| `build` | Fill existing blueprint and rail ghosts. |
| `repair` | Repair damaged structures or train cars using repair packs. |
| `dismantle` | Take down marked blocks. |
| `upgrade` | Apply marked replacements with the required parts. |
| `module` | Perform marked module swaps. |
| `deliver` | Fill real requests. Optional `item` selects an item ID, `x,y,z` the requesting end, `fromX,fromY,fromZ` the supplying end and `count` a target stock ceiling from 1 to 4096. Inbound deliveries count toward the ceiling. |
| `collect` | Sweep active providers and requester trash into storage. Choose a source with `x,y,z` and optionally filter the offered load by `item`. |
| `serve` | Prioritize the operator's personal requests and returns. The operator must be in coverage with personal logistics enabled. |

Construction commands accept `radius` from 0 to 55 around a point. The default is
that exact block. A construction order uses existing plans and marks. A logistics
scan shows current stock by role plus `deliver` rows with missing `count` and
`incoming` quantities. A request's actual item components and filter still apply.
A timed delivery ceiling lasts only while that order is active.

```lua
local couriers = assert(require("exile.orders").open("logistics", "north"))
assert(couriers:run("deliver", {item="minecraft:iron_ingot", count=16, seconds=40}))
```

## Golems and Clayfolk

Use `scan` for up to 32 nearby objects in sight within 12 blocks, nearest first.
Each row in `nearby` has `id`, `type`, `item`, `hostile` and coordinates. Use
`attack` only with an eligible hostile in sight. Clay Soldiers recognize opposing
colours and spare their owner's units. Combat uses native attack behavior.
Keep destinations and workers within 16 blocks of the terminal.

| Worker | Commands |
| --- | --- |
| All | `move` to `x,y,z`, `follow` the operator or return `home` to the cell post or soldier's terminal. |
| Carrier | `gather` loose stacks around the post, optionally choosing `item` and `radius` (1–8). `unload` finishes a cargo trip to the stockpile. Display items stay in hand. |
| Copper | `press` a button at `x,y,z` once or `pulse` each time it resets. The golem approaches the button and spends charge for each press. |
| Guard or Clay Soldier | `guard` a point, `patrol` between it and `fromX,fromY,fromZ`, `escort` the operator or `attack` a scanned `target` ID. Guard, patrol and escort take an optional `radius` (1–8). |
| Clay Soldier | `mount` a free doll horse, `dismount` or `equip` a nearby compatible upgrade. Pass `item` to choose which upgrade. |

```lua
local orders = require("exile.orders")
local porter = assert(orders.open("golem", "Mill"))
local scout = assert(orders.open("clayfolk", "Pip"))
assert(porter:run("gather", {item="minecraft:oak_log", radius=6}))
local at = assert(scout:status())
assert(scout:run("patrol", {fromX=at.x, fromY=at.y, fromZ=at.z,
                            x=at.x+4, y=at.y, z=at.z, radius=3}))
```

A sleeping, glued, oxidized or depleted golem cannot start an order. Check
`awake`, `charge`, `duty`, `carrying`, `moving`, `target`, `mounted` and `health`
where applicable. Command Post movement orders keep priority.

## Targets and Commands

Every unit offers `unit:status()`, `unit:commands()`, `unit:can(verb)` and
`unit:run(verb, ...)`. Commands return a value on success. Check for `nil, code, detail`
on failure. The optional detail explains a native error. `unsupported` means a command
doesn't exist here. `invalid` means bad arguments. Check access for `denied`, the target
for `missing` or `ambiguous`, another operator or rider for `busy`, and the native reason for
`blocked` or `failed`.

| Target in `orders.open` | What It Controls | Commands Beyond Status |
| --- | --- | --- |
| `"turtle"` | The local turtle. Reads fuel, selected slot and count. | `forward`, `back`, `up`, `down`, `turnLeft`, `turnRight`, `dig`, `place`, `drop`, `suck`, `select`, `refuel` take normal turtle arguments. |
| `"train", "left"` | The train currently at a Create station by peripheral name or side. Reads station, presence, name and schedule status. | `schedule` reads the current Create schedule. `dispatch` assigns a schedule table to the train now present. |
| `"construction", "north"` | Construction robots docked at the adjacent roboport. The direction is north, south, east, west, up or down. | `build`, `repair`, `dismantle`, `upgrade`, `module` |
| `"logistics", "north"` | Logistics robots at the same port, independently. | `deliver`, `collect`, `serve` |
| `"golem", "Mill"` | A cell you slotted. Reads charge, duty and health. Reinsert an older cell once to establish the operator. | Movement and duty commands by body |
| `"clayfolk", "Pip"` | Your Clay Soldier. Reads health. | Movement, combat, riding and equipment |
| `"vehicle"` | The Spidertron linked to the remote in hand. Reads its location, patrol, follow and waypoint state. | `move` replaces the destination. `waypoint` appends a point. Both take absolute integer block X and Z. |

A work order controls future work. Drones in flight can finish, and another roboport can still
supply the network. The `docked` count is local. The other shared readings are `held` and
`remaining` in seconds. Work still needs its usual charge, supplies, blueprints and filters.

## Access and Recovery

Open a worker from a placed terminal as its sole viewer. Keep the port adjacent and the
worker within 16 blocks of the computer. Omit a worker name only if exactly one eligible
worker matches. A binding follows that specific worker while the operator stays online
in the same dimension with access. Reopen after loss of access, removal, unload or reboot.
For steering, stay at the terminal with the linked remote. The destination must be loaded
and accessible. The remote's route rules still apply. Read back vehicle state to check
progress. Dispatching an order does not guarantee arrival.

## Adding a Unit

Use `orders.wrap(kind, actions)` in a Lua module. Supply a `status` function returning a table
and functions for supported verbs. Reuse existing verb names, units and return conventions.
Keep permission checks and world changes in the native server implementation. The ROM
exports `version = 1`. Add a second language only through an explicit design decision.

## Inventory Boundary

Fleet programs select jobs before native dispatch. For a block ghost, both autonomous
and selected jobs use the same MineTorio `LogisticRobotEntity.pickUp` call to
`chest(source).menuItems().extractItem`. A Create depot resolves through
[DepotEndRobotMixin](../mods/exile-compat/src/main/java/com/cybersicilian/exile/compat/mixin/minetorio/DepotEndRobotMixin.java)
to [HeldStack](../mods/exile-compat/src/main/java/com/cybersicilian/exile/compat/minetorio/HeldStack.java)
slot 0. This is the depot's physical stack. The town's
[fixed stores](../mods/exile-core/src/main/java/com/cybersicilian/exile_core/storage/StockpileService.java)
use public yards and eligible item containers. The standard depot is outside that set.
[Repair crews](../mods/exile-compat/src/main/java/com/cybersicilian/exile/compat/minetorio/RobotRepairs.java)
share a ghost position. A promise, fleet order or hold reserves no materials.
If a provider shares a town inventory, its available quantity must be rechecked
at physical extraction, including flights launched before a hold.

## Verification

Run `lua tools/tests/test_unit_orders.lua` and
`python3 -B tools/tests/check_unit_bindings.py CC_JAR CREATE_JAR MINETORIO_JAR` from the root.
The first uses simulated APIs. The second checks the pinned jars. Run
`programFiltersCargoAndYieldsToNativeWork` and `jobHoldsExpireAndKeepTheirChannelsSeparate`. Verify the actual pack against
[#3858](https://github.com/cybersicilian/exilecraft/issues/3858) on an authorized build.
