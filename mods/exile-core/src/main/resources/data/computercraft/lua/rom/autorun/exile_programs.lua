-- Keep the native shell, editor and the program itself intact.
if not exilePrograms then return end
local desk = require("exile.desk")
local native, busy = shell.execute, {}

function shell.execute(name, ...)
    if type(name) ~= "string" then return native(name, ...) end
    local target = shell.resolveProgram(name)
    if not target then return native(name, ...) end
    local path = fs.combine(target)
    if path == "rom/programs/edit.lua" and type((...)) == "string" then desk.preview(desk.path((...))) end
    if path:match("^rom/") or busy[path] or not exilePrograms.watch(path) then return native(name, ...) end
    busy[path] = true
    local ok, result = pcall(desk.watch, native, path, table.pack(name, ...))
    busy[path] = nil
    if not ok then error(result, 0) end
    return result
end
