-- One Lua contract for onboard programs, attached peripherals and server-bound workers.
-- An order returns a value on success, or nil, code, optional detail on failure.
local orders = { version = 1 }

local function name(s)
    return type(s) == "string" and s:match("^[a-z][a-zA-Z0-9_]*$") ~= nil
end

-- Extend from a local module without installing a second interpreter or changing this ROM.
function orders.wrap(kind, actions)
    if not name(kind) or type(actions) ~= "table" or type(actions.status) ~= "function" then
        return nil, "invalid"
    end
    local dispatch, names = {}, {}
    for verb, fn in pairs(actions) do
        if not name(verb) or type(fn) ~= "function" then return nil, "invalid" end
        dispatch[verb], names[#names+1] = fn, verb
    end
    table.sort(names)
    local unit = { kind = kind }
    function unit:can(verb) return dispatch[verb] ~= nil end
    function unit:commands() return { table.unpack(names) } end
    function unit:run(verb, ...)
        local fn = dispatch[verb]
        if not fn then return nil, "unsupported" end
        local ok, value, code, detail = pcall(fn, ...)
        if not ok then return nil, "failed", tostring(value) end
        if value == nil then return nil, code or "failed", detail end
        return value
    end
    function unit:status() return self:run("status") end
    return unit
end

local function onboard()
    if not turtle then return nil, "missing" end
    local function action(fn)
        return function(...)
            local ok, why = fn(...)
            if not ok then return nil, "blocked", why end
            return true
        end
    end
    local actions = {
        status = function()
            return { fuel = turtle.getFuelLevel(), slot = turtle.getSelectedSlot(),
                     count = turtle.getItemCount() }
        end,
    }
    for _, verb in ipairs({ "forward", "back", "up", "down", "turnLeft", "turnRight",
                            "dig", "place", "drop", "suck", "select", "refuel" }) do
        actions[verb] = action(turtle[verb])
    end
    return orders.wrap("turtle", actions)
end

local function station(address)
    if not peripheral or address == "" then return nil, "invalid" end
    local port = peripheral.wrap(address)
    if not port or type(port.isTrainPresent) ~= "function" or type(port.getStationName) ~= "function"
            or type(port.getSchedule) ~= "function" or type(port.setSchedule) ~= "function" then
        return nil, "missing"
    end
    -- The station is the address. Its current train can change between calls.
    return orders.wrap("train", {
        status = function()
            local s = { station = port.getStationName(), present = port.isTrainPresent() }
            if s.present then s.name, s.scheduled = port.getTrainName(), port.hasSchedule() end
            return s
        end,
        schedule = function()
            if not port.isTrainPresent() or not port.hasSchedule() then return nil, "missing" end
            return port.getSchedule()
        end,
        dispatch = function(schedule)
            if type(schedule) ~= "table" or type(schedule.entries) ~= "table"
                    or not next(schedule.entries) then return nil, "invalid" end
            if not port.isTrainPresent() then return nil, "missing" end
            port.setSchedule(schedule)
            return true
        end,
    })
end

local function vehicle()
    if not exileUnits then return nil, "missing" end
    local binding = exileUnits.route("", "bind", 0, 0)
    if binding.error then return nil, binding.error end
    local function send(action, x, z)
        if type(x) ~= "number" or type(z) ~= "number" or x % 1 ~= 0 or z % 1 ~= 0
                or math.abs(x) >= 30000000 or math.abs(z) >= 30000000 then return nil, "invalid" end
        local result = exileUnits.route(binding.key, action, x, z)
        if result.error then return nil, result.error end
        return result
    end
    return orders.wrap("vehicle", {
        status = function() return send("status", 0, 0) end,
        move = function(x, z) return send("move", x, z) end,
        waypoint = function(x, z) return send("waypoint", x, z) end,
    })
end

local function worker(kind, address)
    if not exileUnits then return nil, "missing" end
    local binding = exileUnits.bind(kind, address)
    if binding.error then return nil, binding.error end
    local function send(verb, seconds)
        local result = exileUnits.order(binding.key, verb, seconds or 0)
        if result.error then return nil, result.error end
        return result
    end
    local actions = {
        status = function() return send("status") end,
        hold = function(seconds)
            if type(seconds) ~= "number" or seconds % 1 ~= 0 or seconds < 1 or seconds > 60 then
                return nil, "invalid"
            end
            return send("hold", seconds)
        end,
        resume = function() return send("resume") end,
    }
    if binding.commands then
        actions.auto = actions.resume
        local function command(verb)
            return function(options, ...)
                if options == nil then options = {} end
                if type(options) ~= "table" or select("#", ...) ~= 0 then return nil, "invalid" end
                local result = exileUnits.program(binding.key, verb, options)
                if result.error then return nil, result.error end
                return result
            end
        end
        actions.scan = command("scan")
        for _, verb in ipairs(binding.commands) do actions[verb] = command(verb) end
    end
    return orders.wrap(kind, actions)
end

local function open(kind, address)
    if address == nil then address = "" end
    if type(address) ~= "string" then return nil, "invalid" end
    if kind == "turtle" then
        if address ~= "" then return nil, "invalid" end
        return onboard()
    end
    if kind == "vehicle" then
        if address ~= "" then return nil, "invalid" end
        return vehicle()
    end
    if kind == "train" then return station(address) end
    if kind == "golem" or kind == "clayfolk" or kind == "construction" or kind == "logistics" then
        return worker(kind, address)
    end
    return nil, "unsupported"
end

function orders.open(kind, address)
    local ok, unit, code = pcall(open, kind, address)
    if not ok then return nil, "failed", tostring(unit) end
    return unit, code
end

return orders
