"""Mechanic and enchantment rows for the structure mods (appended after gen_structs.py's rows)."""
import csv
R = [
 ["nova_structures", "mechanic:nova_structures:tavern_quest_trader", "Tavern quest trader", "mechanic", "1", "D&T taverns, from Wake", "", "", "", "hook", "core-hook", "", "trades emeralds and compasses through D&T functions; emeralds are cut: needs the Commons trades hook (#25, shop counters #26)"],
 ["nova_structures", "mechanic:nova_structures:remnant_traders", "Remnant villagers' trades", "mechanic", "0", "D&T remnants, from Wake", "", "", "", "hook", "core-hook", "", "zombie and plain villagers placed with emerald Offers in the templates; Commons townsperson hook (#25)"],
 ["trek", "mechanic:trek:trader_camps", "Trek trader camps and trading posts", "mechanic", "0", "wandering-trader camps and *_trade posts, from Wake", "", "", "", "hook", "core-hook", "", "wandering traders and villagers with emerald trades; Commons caravan merchant hook (#29)"],
 ["trek", "mechanic:trek:monster_room_features", "Trek zeroes vanilla monster rooms", "mechanic", "1", "minecraft:monster_room(_deep) placed features, count 0", "", "", "", "keep", "none", "", "vanilla dungeons off; YUNG's Better Dungeons are the pack's dungeons, so no change"],
 ["nova_structures", "mechanic:nova_structures:load_functions", "D&T tick functions (allay to vex, withering)", "mechanic", "1", "#minecraft:load and its tick", "", "", "", "keep", "none", "", "merges with exile-world's load tag; both run"],
 ["nova_structures", "enchantment:nova_structures:*", "D&T enchantments (ghasted, gravity, outreach, photosynthesis, wax wings, antidote, traveler and mob-only ones)", "enchantment", "3", "only from D&T loot and mobs", "", "", "", "hide", "datapack", "", "their loot books are now plain books and the pack's replace:true enchantment tags drop them; mob-only ones (boss_behaviour, shulker_boss, wither_coated) still work; gear family asked for Tinkers modifiers"],
 ["nova_structures", "mechanic:structure_placed_blocks", "Cut blocks and fixed gear placed by structure templates", "mechanic", "0", "all four structure mods", "", "", "", "hook", "core-hook", "", "templates place crafting tables, furnaces, brewing stands, enchanting tables, emerald blocks and armour stands or item frames holding vanilla gear; needs a structure-template pass (Core) or processor lists"],
]
with open(__import__("os").path.join(__import__("os").path.dirname(__import__("os").path.abspath(__file__)), "rows.csv"), "a", newline="") as f:
    csv.writer(f).writerows(R)
print(len(R))
