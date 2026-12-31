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

-- Exercise live capability negotiation independently of the older three-command bindings.
local capabilities = {
    construction = { "build", "repair", "upgrade", "dismantle", "module" },
    logistics = { "deliver", "collect", "serve" },
    carrier = { "move", "home", "follow", "gather", "unload" },
    copper = { "move", "home", "follow", "press", "pulse" },
    guard = { "move", "home", "follow", "patrol", "guard", "attack", "escort" },
    clayfolk = { "move", "home", "follow", "patrol", "guard", "attack", "escort", "mount", "dismount", "equip" },
}
local records = {}
local bind = function(kind, selector)
    local role = kind == "golem" and selector or kind
    return { key = role, commands = assert(capabilities[role]) }
end
exileUnits.bind = bind
exileUnits.program = function(key, verb, args)
    if key == "guard" and args.target == -1 then return { error = "denied" } end
    if verb == "scan" then
        return { jobs = { { job = "repair", x = 6, y = 64, z = -4 } }, nearby = { { id = 7, hostile = true } } }
    end
    records[key] = { mode = verb, options = args }
    return records[key]
end
exileUnits.order = function(key, verb)
    if verb == "resume" then records[key] = nil end
    return records[key] or { mode = "auto" }
end
local n = 0
for role, verbs in pairs(capabilities) do
    local kind = (role == "carrier" or role == "guard" or role == "copper") and "golem" or role
    local unit = assert(orders.open(kind, role))
    assert(unit:status().mode == "auto")
    assert(unit:can("scan") and unit:can("auto") and #unit:commands() == #verbs + 5)
    for _, verb in ipairs(verbs) do
        local params = { seconds = 17 }
        assert(unit:run(verb, params).mode == verb)
        assert(unit:status().options == params)
        fails("invalid", unit:run(verb, 1, 2))
        assert(unit:run("auto").mode == "auto")
        n = n + 1
    end
end
local guard = assert(orders.open("golem", "guard"))
local carrier = assert(orders.open("golem", "carrier"))
fails("unsupported", carrier:run("attack", { target = 7 }))
fails("unsupported", guard:run("press"))
fails("denied", guard:run("attack", { target = -1 }))
for _, target in ipairs(guard:run("scan").nearby) do
    if target.hostile then assert(guard:run("attack", { target = target.id })) end
end
assert(guard:status().options.target == 7)
local help = assert(io.open(rom .. "help/orders.txt"))
local example = assert(help:read("*a"):match("(local o = require.-\nend)"))
help:close()
assert(load(example))()
assert(records.construction.mode == "repair" and records.construction.options.z == -4)
assert(records.guard.mode == "attack" and records.logistics == nil)
print("PASS: " .. n .. " role/verb pairs, isolation, unsupported actions, denial and help example")
local o = require("exile.orders")
local records, scans, steps = {}, 0, 0
exileUnits = {
    bind = function(kind, name)
        return {key=kind,commands={"repair","deliver","gather","patrol"}}
    end,
    program = function(k,v,args)
        if v == "scan" then
            scans = scans + 1
            return {jobs=scans==1 and {{job="build",x=0,y=0,z=0},{job="repair",x=9,y=0,z=0},{job="repair",x=2,y=0,z=0}} or {}}
        end
        records[k] = {v,args}
        return {mode=v}
    end,
    order = function(k,v)
        if v=="resume" then records[k]=nil end
        return {x=0,y=0,z=0}
    end,
}
sleep = function(t)
    steps = steps + 1
    assert(t==10)
    if steps==1 then assert(records.construction[2].x==2)
    else assert(steps==2 and not records.construction) coroutine.yield() end
end
local count=0
for code in assert(io.open("docs/programmable-units.md")):read("*a"):gmatch("```lua\n(.-)\n```") do
    assert(coroutine.resume(coroutine.create(assert(load(code)))))
    count=count+1
end
assert(count==3 and steps==2)
assert(records.logistics[1]=="deliver" and records.logistics[2].count==16)
assert(records.golem[1]=="gather" and records.clayfolk[1]=="patrol")
print("PASS: all three documented programs, nearest repair, automatic fallback, delivery and patrol")
