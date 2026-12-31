-- Standalone Lua checks against simulated CC APIs. Run from the repository root.
local rom = "mods/exile-core/src/main/resources/data/computercraft/lua/rom/"
package.path = rom .. "modules/main/?.lua;" .. package.path
local orders = require("exile.orders")
local function fails(code, value, reason)
    assert(value == nil and reason == code, tostring(reason) .. " expected " .. code)
end
assert(orders.version == 1)
fails("missing", orders.open("turtle"))
fails("unsupported", orders.open("bogus"))
fails("invalid", orders.wrap("noStatus", {}))

local moves = 0
turtle = {
    getFuelLevel = function() return 37 end,
    getSelectedSlot = function() return 2 end,
    getItemCount = function() return 7 end,
    forward = function() moves = moves + 1 return true end,
    back = function() return false, "No fuel" end,
}
local bot = assert(orders.open("turtle"))
assert(bot:status().fuel == 37 and bot:can("forward"))
assert(bot:run("forward") and moves == 1)
local _, code, detail = bot:run("back")
assert(code == "blocked" and detail == "No fuel")
fails("unsupported", bot:run("dispatch", {}))
assert(moves == 1)
local present, sent = false, nil
local route = { entries = { { instruction = { id = "create:destination" } } } }
local station = {
    getStationName = function() return "Harbor" end,
    isTrainPresent = function() return present end,
    getTrainName = function() return "Southbound" end,
    hasSchedule = function() return true end,
    getSchedule = function() return route end,
    setSchedule = function(order) sent = order end,
}
peripheral = { wrap = function(side) if side == "left" then return station end end }
fails("missing", orders.open("train", "right"))
local wrap = peripheral.wrap
peripheral.wrap = function() error("disconnect during discovery") end
fails("failed", orders.open("train", "left"))
peripheral.wrap = wrap
local train = assert(orders.open("train", "left"))
assert(not train:status().present)
fails("missing", train:run("dispatch", route))
present = true
assert(train:status().name == "Southbound")
fails("invalid", train:run("dispatch", { entries = {} }))
assert(sent == nil)
assert(train:run("dispatch", assert(train:run("schedule"))) and sent == route)
station.setSchedule = function() error("station detached") end
fails("failed", train:run("dispatch", route))

local held, calls = {}, 0
exileUnits = {
    bind = function(kind, selector)
        if selector == "twin" then return { error = "ambiguous" } end
        return { key = kind .. "/" .. selector }
    end,
    order = function(key, verb, seconds)
        calls = calls + 1
        if key:match("/other$") then return { error = "denied" } end
        if verb == "hold" then held[key] = seconds
        elseif verb == "resume" then held[key] = nil
        else assert(verb == "status") end
        return { held = held[key] ~= nil, remaining = held[key] or 0 }
    end,
}
fails("ambiguous", orders.open("golem", "twin"))
fails("denied", assert(orders.open("clayfolk", "other")):run("hold", 10))
local builder = assert(orders.open("construction", "north"))
local courier = assert(orders.open("logistics", "north"))
local golem = assert(orders.open("golem", "Mill"))
local soldier = assert(orders.open("clayfolk", "Pip"))
for _, unit in ipairs({ builder, courier, golem, soldier }) do
    assert(table.concat(unit:commands(), " ") == "hold resume status")
    local before = calls
    for _, bad in ipairs({ 0, -1, 1.5, 61, math.huge, 0/0, "10" }) do
        fails("invalid", unit:run("hold", bad))
    end
    fails("unsupported", unit:run("dig"))
    assert(calls == before)
    assert(not unit:status().held and unit:run("hold", 60).held)
    assert(unit:status().remaining == 60)
    if unit == builder then assert(not courier:status().held) end
    assert(not unit:run("resume").held)
end
local linked, points = "rover", 0
exileUnits.route = function(key, action, x, z)
    if action == "bind" then return { key = linked } end
    if linked ~= key then return { error = "denied" } end
    if action == "move" then points = 1 end
    if action == "waypoint" then points = points + 1 end
    return { waypoints = points, x = x, z = z }
end
local rover = assert(orders.open("vehicle"))
fails("invalid", rover:run("move", 3.2, 0))
assert(rover:run("move", 12, 27).waypoints == 1)
assert(rover:run("waypoint", -41, 26).waypoints == 2)
linked = "other"
fails("denied", rover:run("move", 0, 0))
assert(points == 2)
linked = "rover"
local custom = assert(orders.wrap("cart", { status = function() return { ready = true } end,
    returnHome = function() return true end }))
for _, unit in ipairs({ bot, train, builder, courier, golem, soldier, rover, custom }) do
    assert(unit:can("status") and type(unit:status()) == "table")
    assert(unit:commands()[1] ~= nil and not unit:can("unknown"))
end
assert(custom:run("returnHome"))
local display = assert(loadfile(rom .. "programs/orders.lua"))
display("construction", "north")
print("PASS: turtle, train, construction, logistics, golem, clayfolk, vehicle, custom adapter and shell")
