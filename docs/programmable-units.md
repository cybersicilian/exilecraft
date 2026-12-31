# Programming Autonomous Units

Use **Lua** on a CC: Tweaked computer or turtle. Type `orders` for the target list,
or `orders logistics north` to inspect a roboport directly north of the computer.
Each target lists its commands and current readings. Existing turtle programs, train
schedules, construction plans, filters, and native controls continue to work.

## One Program for Different Workers

Put a computer south of a roboport. Start this program alone at the terminal.
Power the back of the computer to hold new construction launches. Logistics keeps running.

```lua
local orders = require("exile.orders")
local unit = assert(orders.open("construction", "north"))
while true do
    if redstone.getInput("back") then
        assert(unit:run("hold", 5))
    elseif assert(unit:status()).held then
        assert(unit:run("resume"))
    end
    sleep(1)
end
```

Change the opening line for the unit to `local unit = assert(orders.open("golem", "Mill"))`
to put a named golem on the same switch. Use `"clayfolk", "Pip"` to keep a soldier in place.
Holds last 1–60 whole seconds of game time. Refresh them to continue. Ending the program
lets the last hold expire. A server restart clears holds.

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
| `"construction", "north"` | Construction robots docked at the adjacent roboport. The direction is north, south, east, west, up or down. | `hold` and `resume` gate new withdrawals from this bay. |
| `"logistics", "north"` | Logistics robots at the same port, independently. | `hold` and `resume` gate new withdrawals from this bay. |
| `"golem", "Mill"` | A cell you slotted. Reads charge, duty and health. Reinsert an older cell once to establish the operator. | `hold` and `resume` switch the powered duty and its drain. Native behavior, including self-defense, remains. |
| `"clayfolk", "Pip"` | Your Clay Soldier. Reads health. | `hold` and `resume` control walking. A mount retains its own movement. |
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

## Verification

Run `lua tools/tests/test_unit_orders.lua` and
`python3 -B tools/tests/check_unit_bindings.py CC_JAR CREATE_JAR MINETORIO_JAR` from the root.
The first uses simulated APIs. The second checks the pinned jars. Run
`jobHoldsExpireAndKeepTheirChannelsSeparate` and verify the actual pack against
[#3858](https://github.com/cybersicilian/exilecraft/issues/3858) on an authorized build.
