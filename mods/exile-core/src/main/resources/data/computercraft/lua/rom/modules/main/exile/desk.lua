-- A CraftOS program runs inside its own environment, with this terminal's ordinary event stream.
local desk = {}

function desk.path(file)
    if not file then return end
    local path = shell.resolve(file)
    if not fs.exists(path) then path = path .. ".lua" end
    if not fs.exists(path) or fs.isDir(path) or path:match("^rom/") then return end
    return path
end

local function lineAt(path, number)
    local f = fs.open(path, "r")
    if not f then return end
    local line
    for i = 1, number do
        line = f.readLine()
        if not line then break end
    end
    f.close()
    return line
end

function desk.annotate(file, number, text)
    local path = desk.path(file)
    number = tonumber(number)
    if not path or not number or number ~= math.floor(number) or number < 1 or number > 65535
            or not text:find("%S") or (text ~= "-" and not lineAt(path, number)) then
        return printError("Usage: note FILE LINE WORDS (use - to erase)")
    end
    if not exilePrograms.annotate(path, number, text) then
        return printError("Use Comment at your own program. Limit 16 lines, 120 characters each.")
    end
    print(tostring(number) .. "  " .. (text == "-" and "Note erased." or text))
end

-- The editor clears the screen immediately. Keep the annotated lines visible until the reader is ready.
function desk.preview(path)
    if not path then return end
    local notes = exilePrograms.notes(path)
    if notes == "" then return end
    print(path)
    for entry in notes:gmatch("[^\n]+") do
        local line, words = entry:match("^(%d+) (.+)$")
        if line then
            print(line .. "  " .. (lineAt(path, tonumber(line)) or "[line removed]"))
            print("    -- " .. words)
        end
    end
    print("Press a key to edit.")
    os.pullEvent("key")
end

-- Observe termination before forwarding the same event to the native shell. A deliberate stop,
-- bad source, missing file or different owner is never a reason to restart the program.
function desk.watch(execute, path, args)
    local cancelled, outcome = false, false
    parallel.waitForAny(function()
        while true do
            if os.pullEventRaw() == "terminate" then cancelled = true end
        end
    end, function()
        outcome = execute(table.unpack(args, 1, args.n))
    end)
    if outcome ~= false or cancelled or not fs.exists(path) or fs.isDir(path)
            or not exilePrograms.watch(path) or not loadfile(path) then return outcome end
    print("Watchdog: restarting " .. path .. " once.")
    return execute(table.unpack(args, 1, args.n))
end

local function compile(path, args)
    local current = setmetatable({ getRunningProgram = function() return path end }, { __index = shell })
    local env = setmetatable({ shell = current, multishell = multishell, arg = args }, { __index = _G })
    env.require, env.package = require("cc.require").make(env, fs.getDir(path))
    return loadfile(path, "t", env)
end

local function point(actor, path, err, last)
    local msg = tostring(err)
    -- A nested file may report its own line. Point at this program's call site.
    local line = last or tonumber(msg:match(":(%d+):"))
    if actor and line and line > 0 and line <= 65535 then
        actor.setFace("question")
        actor.setHeadRot(0, 20, 0)
        actor.setRightArmRot(-85, 0, 20)
        actor.push()
        printError("Line " .. line .. "  " .. (lineAt(path, line) or "[end of file]"))
    end
    printError(msg)
end

function desk.run(mode, file, ...)
    local path = desk.path(file)
    if not path then return printError("Name a local Lua program.") end
    local actor
    if mode == "step" then
        if not exilePrograms.step(path) then return printError("Step Through is required at this terminal.") end
    else
        local side = exilePrograms.stage(path, mode)
        actor = side and peripheral.wrap(side)
        if not actor then return printError("Use your own program beside a connected Animatronic with this perk.") end
    end
    local args = table.pack(...)
    args[0] = file
    local main, err = compile(path, args)
    if not main then return point(actor, path, err) end
    local worker = coroutine.create(main)
    local stop, last, source = {}, nil, "@/" .. fs.combine(path)
    if mode == "step" then
        local input, lines = fs.open(path, "r"), {}
        if not input then return printError("Program not found.") end
        while true do
            local line = input.readLine()
            if not line then break end
            lines[#lines + 1] = line
        end
        input.close()
        print("Enter: step    Q: stop")
        debug.sethook(worker, function(_, line)
            if debug.getinfo(2, "S").source == source then
                coroutine.yield(stop, line)
            end
        end, "l")
        last = lines
    elseif mode == "duck" then
        actor.setFace("question")
        debug.sethook(worker, function(_, line)
            if debug.getinfo(2, "S").source == source then last = line end
        end, "l")
    end
    local event = args
    while true do
        local ok, result, line = coroutine.resume(worker, table.unpack(event, 1, event.n))
        if not ok then
            if tostring(result) == "Terminated" then return end
            return point(actor, path, result, mode == "duck" and last or nil)
        end
        if coroutine.status(worker) == "dead" then break end
        if result == stop then
            print(line .. "  " .. (last[line] or ""))
            while true do
                local _, key, held = os.pullEvent("key")
                if key == keys.q then return end
                if not held and key == keys.enter then break end
            end
            event = { n = 0 }
        else
            event = table.pack(os.pullEventRaw(result))
        end
    end
    if mode == "duck" then
        actor.setFace("happy")
        print("No error on this run.")
    elseif mode == "puppet" then
        if not exilePrograms.curtain(path) then
            printError("Finish the program in a new pose with townsfolk in sight.")
        end
    end
end

return desk
