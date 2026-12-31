-- Quick discovery from the shell. Issuing orders stays in the player's own Lua program.
local kind, address = ...
if not kind then
    print("orders turtle")
    print("orders vehicle (hold the linked remote)")
    print("orders train <peripheral>")
    print("orders construction|logistics <direction>")
    print("orders golem|clayfolk [name]")
    print("Lua: require('exile.orders')")
    print("Worker Programs: help orders")
    return
end
local hints = {
    denied = "Use the terminal alone and check ownership and access.",
    missing = "Check range, name, cell or connection.",
    ambiguous = "Give the intended unit a unique name.",
    invalid = "Check the address. Use compass directions, up or down for a roboport.",
    unsupported = "Run orders for the list of targets.",
}
local unit, code = require("exile.orders").open(kind, address)
if not unit then return printError(hints[code] or code) end
print(table.concat(unit:commands(), "  "))
local state, reason, detail = unit:status()
if not state then return printError(detail or hints[reason] or reason) end
local keys = {}
for key in pairs(state) do keys[#keys+1] = key end
table.sort(keys)
for _, key in ipairs(keys) do print(key .. "  " .. tostring(state[key])) end
