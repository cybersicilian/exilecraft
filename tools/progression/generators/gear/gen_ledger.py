#!/usr/bin/env python3
"""Write docs/progression/ledger/gear.csv. Order matters: later rows win over earlier ones for the same id."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/gear.csv is kept by hand now. A run dropped about 280 rows and undid later edits.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
_retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/gear.csv"), "generators/gear/gen_ledger.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import csv, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
OUT = _REPO + "/docs/progression/ledger/gear.csv"
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
rows = []

def R(mod, item, name, kind, act, gate, change, station="", skill="", level=None, mechanism="", replaced_by="", notes=""):
    if change == "cut":
        a = "-"
    else:
        a = str(act)
    if level is None and skill and change != "cut":
        level = LV[act]
    rows.append({"mod": mod, "item": item, "name": name, "kind": kind, "act": a, "gate": gate, "station": station,
                 "skill": skill, "level": "" if level is None or change == "cut" else str(level), "change": change,
                 "mechanism": mechanism, "replaced_by": replaced_by, "notes": notes})

T = "tconstruct"
FORGE = "exile:forge"
SMELT = "tconstruct:smeltery_controller"
FOUNDRY = "tconstruct:foundry_controller"
TS = "tconstruct:tinker_station"
PB = "tconstruct:part_builder"

# ============================================================== Tinkers: broad rows first
R(T, "tconstruct:*", "Neo Tinkers' (default)", "item", 1, "Tinkers content not placed by a later row: Act 1", "keep", notes="catch-all; every Tinkers id below has its own row or glob")
R(T, "tconstruct:tool/*", "Tool model variants", "item", 0, "Display models of tools (broken, blocking, charging); not separate items", "keep")
R(T, "tconstruct:armor/*", "Armor model variants", "item", 0, "Display models of armor; not separate items", "keep")
R(T, "tconstruct:base/*", "Base model variants", "item", 0, "Display models; not separate items", "keep")
R(T, "tconstruct:*_plating_dummy", "Plating display dummies", "item", 1, "Display only", "keep")

# --- slime islands (materials.md: earth 0, sky 1, blood 4, ender 8)
for s, a, w in [("earth", 0, "greenheart"), ("sky", 1, "skyroot"), ("ichor", 4, "bloodshroom"), ("blood", 4, "bloodshroom"), ("ender", 8, "enderbark")]:
    R(T, f"tconstruct:{s}_*", f"{s.title()} slime set", "item", a, f"The {s} slime island (Act {a})", "keep", notes="islands placed by world generation")
    R(T, f"tconstruct:*{s}_slime*", f"{s.title()} slime blocks", "block", a, f"The {s} slime island", "keep")
    R(T, f"tconstruct:budding_{s}_slime_crystal", f"Budding {s} slime crystal", "block", a, "Geode", "keep")
for w, a in [("greenheart", 0), ("skyroot", 1), ("bloodshroom", 4), ("enderbark", 8)]:
    R(T, f"tconstruct:{w}_*", f"{w.title()} wood set", "block", a, f"Slime island wood (Act {a})", "keep", skill="logging", level=LV[a])
    R(T, f"tconstruct:stripped_{w}_*", f"Stripped {w}", "block", a, "Slime island wood", "keep")
R(T, "tconstruct:slimy_mud_green", "Earth slimy mud", "block", 0, "Earth island", "keep")
R(T, "tconstruct:slimy_mud_blue", "Sky slimy mud", "block", 1, "Sky island", "keep")
R(T, "tconstruct:slimy_mud_magma", "Magma slimy mud", "block", 4, "Nether", "keep")
R(T, "tconstruct:magma_*", "Magma slime items", "item", 4, "Magma cream (Nether)", "keep")
R(T, "tconstruct:sky_slime_vine", "Sky slime vine", "block", 1, "Sky island", "keep")
R(T, "tconstruct:ender_slime_vine", "Ender slime vine", "block", 8, "Ender island", "keep")
R(T, "tconstruct:venom_*", "Venom", "item", 1, "Spiders", "keep")
R(T, "mob:tconstruct:earth_slime", "Earth Slime", "mob", 0, "Earth slime island", "keep")
R(T, "mob:tconstruct:sky_slime", "Sky Slime", "mob", 1, "Sky slime island", "keep")
R(T, "mob:tconstruct:ender_slime", "Ender Slime", "mob", 8, "Ender slime island", "keep")
R(T, "mob:tconstruct:terracube", "Terracube", "mob", 0, "Clay cube in caves", "keep")
R(T, "tconstruct:*_spawn_egg", "Spawn eggs", "item", 0, "Creative only", "keep")
R(T, "structure:tconstruct:earth_slime_island", "Earth slime island", "structure", 0, "Overworld sea and surface", "keep")
R(T, "structure:tconstruct:sky_slime_island", "Sky slime island", "structure", 1, "Overworld, floating", "keep")
R(T, "structure:tconstruct:ocean_skyslime_island", "Ocean sky slime island", "structure", 1, "Overworld ocean", "keep")
R(T, "structure:tconstruct:clay_island", "Clay island", "structure", 0, "Overworld ocean", "keep")
R(T, "structure:tconstruct:blood_island", "Blood slime island", "structure", 4, "The Nether ceiling (the Nether rework places it)", "keep")
R(T, "structure:tconstruct:end_slime_island", "Ender slime island", "structure", 8, "The outer End", "keep")

R(T, "tconstruct:*frame", "Item frames", "item", 1, "By metal", "keep", "exile:workbench", "construction", 5)
R(T, "tconstruct:*_platform", "Platforms", "block", 1, "By metal", "keep", "exile:workbench", "construction", 5)
# --- stations and tables
R(T, "tconstruct:pattern", "Pattern", "item", 0, "Sticks at the workbench", "keep", "exile:workbench", "smithing", 1)
R(T, "tconstruct:crafting_station", "Crafting Station", "block", 0, "A pattern on a workbench or log", "keep", "exile:workbench", "construction", 1)
R(T, "tconstruct:part_builder", "Part Builder", "block", 0, "Patterns and planks; the early game starts here with flint and stone", "keep", "exile:workbench", "smithing", 1)
R(T, "tconstruct:tinker_station", "Tinker Station", "block", 0, "Patterns and planks; assembles every tool", "keep", "exile:workbench", "smithing", 1)
R(T, "tconstruct:tinkers_chest", "Tinkers' Chest", "block", 0, "Wood", "keep", "exile:workbench", "construction", 1)
R(T, "tconstruct:part_chest", "Part Chest", "block", 0, "Wood", "keep", "exile:workbench", "construction", 1)
R(T, "tconstruct:cast_chest", "Cast Chest", "block", 1, "Seared bricks", "keep", "exile:workbench", "construction", 5)
R(T, "tconstruct:modifier_worktable", "Modifier Worktable", "block", 1, "Seared blocks; the one place modifiers are combined (anvil combining moves here)", "keep", FORGE, "smithing", 5)
R(T, "tconstruct:tinkers_anvil", "Tinker's Anvil", "block", 3, "Three metal blocks on seared stone; bronze is the first Act 3 metal that fits", "gate", FORGE, "smithing", 15)
R(T, "tconstruct:scorched_anvil", "Scorched Anvil", "block", 4, "Metal blocks on scorched stone", "gate", FORGE, "smithing", 22)
R(T, "tconstruct:creative_slot", "Creative Modifier", "item", 0, "Creative only", "cut", replaced_by="modifier slots from the Exile Tinkers bridge (#6)")

# --- smeltery (Act 1) and foundry (Act 4)
R(T, "tconstruct:seared_*", "Seared smeltery blocks", "block", 1, "Grout (clay, sand, gravel) fired to seared bricks", "keep", SMELT, "smithing", 5, notes="smeltery, melter, heater, casting table and basin, tanks, drains, faucets, channels")
R(T, "tconstruct:grout", "Grout", "item", 1, "Clay, sand and gravel", "keep", "exile:workbench", "smithing", 5)
R(T, "tconstruct:smeltery_controller", "Smeltery Controller", "block", 1, "Seared bricks with 360 mB molten copper; the smeltery is Act 1. Alloying in it waits for the Keeper's Crucible (hook)", "hook", SMELT, "smithing", 5, mechanism="core-hook", notes="hook: lock the alloy tank until the Keeper's Crucible (Act 4); materials.md Smelting step 3")
R(T, "tconstruct:copper_can", "Copper Can", "item", 1, "Copper, cast", "keep", SMELT, "smithing", 5)
R(T, "tconstruct:scorched_*", "Scorched foundry blocks", "block", 4, "Nether grout (soul sand, magma, gravel): the Nether opens at Act 4", "keep", FOUNDRY, "smithing", 22)
R(T, "tconstruct:*scorched*", "Scorched stone family", "block", 4, "Nether grout", "keep", FOUNDRY, "smithing", 22)
R(T, "tconstruct:nether_grout", "Nether Grout", "item", 4, "Soul sand, magma cream, gravel", "keep", "exile:workbench", "smithing", 22)
R(T, "tconstruct:foundry_controller", "Foundry Controller", "block", 4, "Scorched bricks with obsidian; the foundry and quench are Act 4", "keep", FOUNDRY, "smithing", 22)
R(T, "tconstruct:mud_bricks", "Mud Bricks", "block", 0, "Mud", "keep", "exile:masonry_table", "construction", 1)
R(T, "tconstruct:flint_and_brick", "Flint and Brick", "item", 1, "Flint with a seared brick; replaces flint and steel", "keep", "exile:workbench", "smithing", 5)

# --- casts
R(T, "tconstruct:*_cast", "Gold casts", "item", 2, "Reusable casts need molten gold (Act 2)", "gate", SMELT, "smithing", 10)
R(T, "tconstruct:*_sand_cast", "Sand casts", "item", 1, "Sand on the casting table: single-use casts for the Act 1 smeltery", "keep", SMELT, "smithing", 5)
R(T, "tconstruct:*_red_sand_cast", "Red sand casts", "item", 1, "Red sand: single-use casts", "keep", SMELT, "smithing", 5)
R(T, "tconstruct:tool/fishing_rod/*", "Fishing rod model variants", "item", 0, "Display only", "keep")
R(T, "tconstruct:blank_*cast", "Blank casts", "item", 1, "Sand blanks; carved in the part builder", "keep", PB, "smithing", 5)

# --- parts
for p, a, g in [("pick_head", 0, ""), ("small_axe_head", 0, ""), ("small_blade", 0, ""), ("adze_head", 0, ""), ("tool_handle", 0, ""),
                ("tool_binding", 0, ""), ("arrow_head", 0, ""), ("arrow_shaft", 0, ""), ("fletching", 0, ""), ("repair_kit", 0, ""),
                ("bowstring", 1, ""), ("bow_limb", 1, ""), ("bow_grip", 1, ""), ("hammer_head", 1, "heavy part"), ("broad_blade", 1, "heavy part"),
                ("broad_axe_head", 1, "heavy part"), ("large_plate", 1, "heavy part"), ("tough_binding", 1, "heavy part"),
                ("helmet_plating", 1, "cast metal"), ("chestplate_plating", 1, "cast metal"), ("leggings_plating", 1, "cast metal"),
                ("boots_plating", 1, "cast metal"), ("maille", 1, "cast metal"), ("shield_core", 1, "cast metal"),
                ("laces", 4, "slimesuit"), ("ribcage", 4, "slimesuit"), ("shell", 4, "slimesuit")]:
    R(T, f"tconstruct:{p}", p.replace("_", " ").title(), "item", a,
      f"Part builder from a Tinkers material of the act (stone, flint, wood at Act 0), or cast in the smeltery from Act 1{'; ' + g if g else ''}",
      "keep", PB if a == 0 else SMELT, "smithing", LV[a])
# One handle part (Ian, 29 Nov 2026): the tough handle is merged into the tool handle; heavy tools take 2 handles.
R(T, "tconstruct:tough_handle", "Tough Handle", "item", 1, "Not offered: see replaced_by", "merge", mechanism="datapack",
  replaced_by="tconstruct:tool_handle", notes="One handle part (Ian, 29 Nov 2026): every tool that took a tough handle takes a tool handle in that slot; heavy tools take 2 handles. Recipes off, out of piglin bartering (exile-tinkers tools/gen_one_handle.py)")
for c, nm, a in [("cast", "Gold Cast", 2), ("sand_cast", "Sand Cast", 1), ("red_sand_cast", "Red Sand Cast", 1)]:
    R(T, f"tconstruct:tough_handle_{c}", f"Tough Handle {nm}", "item", a, "Not offered: see replaced_by", "merge",
      mechanism="datapack", replaced_by=f"tconstruct:tool_handle_{c}", notes="cast creation off with the tough handle")
R(T, "tconstruct:fake_ingot", "Material ingot placeholder", "item", 0, "Recipe placeholder for travelers' gear", "keep")
R(T, "tconstruct:fake_storage_block", "Material block placeholder", "block", 0, "Recipe placeholder for the anvils", "keep")

# --- tools (acts by the parts they need; Tinkers is the only gear)
TOOLS = [("pickaxe", 0, "Pick head, handle, binding"), ("hand_axe", 0, "Small axe head; trains Blades (axes are blades)"), ("mattock", 0, "Axe and adze; the shovel"),
         ("pickadze", 0, "Pick and adze"), ("kama", 0, "Small blade; the hoe and the shears"), ("dagger", 0, "Small blade; Blades"),
         ("sword", 0, "Small blade, handle, binding; Blades"), ("fishing_rod", 0, "Replaces the vanilla rod; Fishing adds fishing power"),
         ("javelin", 0, "The thrown spear that replaces the trident; Polearms (Exile Tinkers adds Loyalty, Riptide, Channeling)"),
         ("shuriken", 0, "Flint throwing star"), ("arrow", 0, "Tinkers arrows replace vanilla arrows"),
         ("longbow", 1, "Bow limbs and string; Archery"), ("crossbow", 2, "Bow parts and a tough binding; Archery"),
         ("sledge_hammer", 1, "Hammer head, tool handle; Blunt; interim mace until Exile Tinkers' hammer (#6)"),
         ("excavator", 1, "Large plate; takes 2 tool handles; 3x3 digging"), ("broad_axe", 1, "Broad axe head; Blades"), ("scythe", 1, "Broad blade and tough binding; takes 2 tool handles; Farming"),
         ("cleaver", 1, "Broad blade; takes 2 tool handles; Blades"), ("battlesign", 1, "Large plate; Blunt"), ("throwing_axe", 1, "Small axe head; Polearms (thrown)"),
         ("war_pick", 3, "Pick and crossbow; Archery"), ("swasher", 3, "Blade and launcher; Blades"),
         ("melting_pan", 4, "Melts drops; needs the foundry's heat"), ("minotaur_axe", 5, "Twilight Forest compat axe; Blades")]
for tl, a, g in TOOLS:
    R(T, f"tconstruct:{tl}", tl.replace("_", " ").title(), "item", a, g, "keep", TS, "smithing", LV[a])
R(T, "tconstruct:vein_hammer", "Vein Hammer", "item", 4, "Veining duplicates FTB Ultimine (Mining sets the one range)", "cut", replaced_by="ftbultimine (range from Mining level) with tconstruct:sledge_hammer", mechanism="datapack", notes="recipe tools/building/vein_hammer removed")
R(T, "tconstruct:flint_shuriken", "Flint Shuriken", "item", 0, "Flint", "keep", "exile:workbench", "polearms", 1)
R(T, "tconstruct:quartz_shuriken", "Quartz Shuriken", "item", 4, "Nether quartz", "keep", "exile:workbench", "polearms", 22)
R(T, "tconstruct:crystalshot", "Crystalshot", "item", 5, "Crystalshot ability (manyullyn)", "keep")
R(T, "tconstruct:sky_staff", "Sky Staff", "item", 2, "Rose gold, skyroot, sky slime crystal; a Tinkers-built focus", "keep", TS, "smithing", 10, notes="magic family: candidate focus for Iron's Spells")
R(T, "tconstruct:earth_staff", "Earth Staff", "item", 5, "Cobalt, greenheart, earth slime crystal", "keep", TS, "smithing", 30)
R(T, "tconstruct:ichor_staff", "Ichor Staff", "item", 5, "Queen's slime, bloodshroom, ichor crystal", "keep", TS, "smithing", 30)
R(T, "tconstruct:ender_staff", "Ender Staff", "item", 8, "Netherite, enderbark, ender slime crystal", "keep", TS, "smithing", 55)
# armor
for p in ("helmet", "chestplate", "leggings", "boots", "shield"):
    R(T, f"tconstruct:travelers_{p}", f"Travelers' {p.title()}", "item", 0, "Copper or leather and string; replaces leather and chain armor", "keep", "exile:workbench", "tailoring", 1)
for p in ("helmet", "chestplate", "leggings", "boots", "shield"):
    R(T, f"tconstruct:plate_{p}", f"Plate {p.title()}", "item", 1, "Cast plating and maille; replaces iron to netherite armor", "keep", TS, "smithing", 5)
R(T, "tconstruct:slime_helmet", "Slime Skull", "item", 4, "Basin-cast over a mob head with ichor; slimesuit", "keep", FOUNDRY, "smithing", 22)
R(T, "tconstruct:slimy_chestplate", "Slime Chestplate", "item", 4, "Slimesuit", "keep", FOUNDRY, "smithing", 22)
R(T, "tconstruct:slime_leggings", "Slime Leggings", "item", 4, "Slimesuit", "keep", FOUNDRY, "smithing", 22)
R(T, "tconstruct:slime_boots", "Slime Boots", "item", 4, "Slimesuit", "keep", FOUNDRY, "smithing", 22)
R(T, "tconstruct:slime_wings", "Slime Wings", "item", 8, "Basin-cast over an elytra from the End ships: the Tinkers wings that replace the elytra", "keep", FOUNDRY, "smithing", 55)

# --- materials (items)
R(T, "tconstruct:copper_nugget", "Copper Nugget", "item", 0, "Copper", "keep", notes="Almost Unified picks the one copper nugget (materials family)")
for m, a in [("rose_gold", 2), ("amethyst_bronze", 3), ("slimesteel", 1), ("steel", 4), ("cobalt", 5), ("manyullyn", 5), ("hepatizon", 5),
             ("queens_slime", 5), ("cinderslime", 5)]:
    R(T, f"tconstruct:{m}_*", m.replace("_", " ").title() + " storage", "item", a, f"{m.replace('_', ' ')}: Act {a} on the Materials tab", "keep", SMELT if a < 4 else FOUNDRY, "smithing", LV[a])
R(T, "tconstruct:steel_shard", "Steel Shard", "item", 4, "Steel", "keep")
R(T, "tconstruct:cobalt_ore", "Cobalt Ore", "block", 5, "Tinkers' own cobalt ore generation is off; the Nether rework places cobalt", "worldgen", mechanism="datapack", notes="neoforge/biome_modifier/cobalt_ore -> neoforge:none")
R(T, "tconstruct:raw_cobalt*", "Raw Cobalt", "item", 5, "From cobalt ore in the reworked Nether", "keep", skill="mining", level=30)
R(T, "tconstruct:cobalt_shard", "Cobalt Shard", "item", 5, "Cobalt", "keep")
R(T, "tconstruct:netherite_nugget", "Netherite Nugget", "item", 5, "Netherite: 4 scrap with 4 gold in the foundry (one recipe; the cheap alloy is off)", "keep", FOUNDRY, "smithing", 30)
R(T, "tconstruct:debris_nugget", "Debris Nugget", "item", 5, "Ancient debris", "keep", FOUNDRY, "smithing", 30)
R(T, "tconstruct:pig_iron_*", "Pig Iron storage", "item", 1, "Pig iron is replaced by cast iron (iron with coal)", "merge", mechanism="datapack", replaced_by="#c:ingots/cast_iron", notes="pig iron material now reads #c:ingots/cast_iron and c:molten_cast_iron; cast iron is cast in the smeltery over coal")
R(T, "tconstruct:knightmetal_*", "Knightmetal storage (Tinkers copy)", "item", 5, "Twilight Forest metal", "merge", mechanism="datapack", replaced_by="#c:ingots/knightmetal (Almost Unified)")
R(T, "tconstruct:knightmetal_shard", "Knightmetal Shard", "item", 5, "Twilight Forest", "keep")
R(T, "tconstruct:knightslime_*", "Knightslime storage", "item", 5, "Knightslime is not on the Materials tab", "cut", mechanism="datapack", replaced_by="tconstruct:queens_slime_ingot")
R(T, "tconstruct:soulsteel_*", "Soulsteel storage", "item", 5, "Not on the Materials tab", "cut", mechanism="datapack", replaced_by="tconstruct:steel_ingot")
R(T, "tconstruct:cheese_*", "Cheese ingot and block", "item", 1, "Cheese material is cut", "cut", mechanism="datapack", replaced_by="food family's cheese")
R(T, "tconstruct:nahuatl*", "Nahuatl", "block", 4, "Nahuatl is cut (materials.md)", "cut", mechanism="datapack", replaced_by="#c:obsidians")
R(T, "tconstruct:venombone", "Venombone", "item", 2, "Venombone material is cut", "cut", replaced_by="minecraft:bone")
R(T, "tconstruct:necrotic_bone", "Necrotic Bone", "item", 4, "Wither skeleton drop; kept for the necrotic and severing modifiers (material cut)", "keep")
R(T, "tconstruct:necronium_bone", "Necronium Bone", "item", 4, "Compat material, cut", "cut", replaced_by="tconstruct:necrotic_bone")
R(T, "tconstruct:blazing_bone", "Blazing Bone", "item", 4, "Blaze drop; kept for the drill attack modifier (material cut)", "keep")
R(T, "tconstruct:blazewood*", "Blazewood", "block", 4, "Decorative; the blazewood material is cut", "keep", FOUNDRY)
R(T, "tconstruct:dragon_scale", "Dragon Scale", "item", 8, "Ender Dragon drop; dragonborn and draconic modifiers (material cut)", "keep")
R(T, "tconstruct:jeweled_apple", "Jeweled Apple", "item", 6, "Apple cast in molten diamond (Act 6)", "keep", SMELT, "smithing", 38)
R(T, "tconstruct:silky_cloth", "Silky Cloth", "item", 2, "Cobweb with molten rose gold", "keep", SMELT, "smithing", 10)
R(T, "tconstruct:modifier_crystal", "Modifier Crystal", "item", 2, "Extracted at the worktable, or converted from an enchanted book (Tinkers' own enchantment converting)", "keep", "tconstruct:modifier_worktable", "arcana", 10)
for r, a in [("iron", 1), ("seared", 1), ("slimesteel", 1), ("gold", 2), ("obsidian", 4), ("cobalt", 5)]:
    R(T, f"tconstruct:{r}_reinforcement", f"{r.title()} Reinforcement", "item", a, f"Cast from {r}", "keep", SMELT, "smithing", LV[a])
R(T, "tconstruct:emerald_reinforcement", "Emerald Reinforcement", "item", 4, "Cast from molten emerald on an obsidian pane", "recipe", FOUNDRY, "smithing", 22, mechanism="datapack", notes="Emerald's Tinkers role")

# --- fluids (acts by metal); fluids of metals that aren't in the pack are hidden
for f, a in [("molten_copper", 1), ("molten_iron", 1), ("molten_zinc", 1), ("molten_tin", 1), ("molten_brass", 1), ("molten_pig_iron", 1),
             ("molten_gold", 2), ("molten_lead", 2), ("molten_silver", 2), ("molten_rose_gold", 2), ("molten_electrum", 2), ("molten_amethyst", 2),
             ("molten_bronze", 3), ("molten_amethyst_bronze", 3), ("molten_slimesteel", 1), ("molten_clay", 1), ("molten_glass", 1),
             ("molten_steel", 4), ("molten_obsidian", 4), ("molten_quartz", 4), ("blazing_blood", 4), ("molten_cobalt", 5), ("molten_debris", 5),
             ("molten_netherite", 5), ("molten_manyullyn", 5), ("molten_hepatizon", 5), ("molten_queens_slime", 5), ("molten_cinderslime", 5),
             ("molten_knightmetal", 5), ("molten_steeleaf", 5), ("fiery_liquid", 5), ("molten_diamond", 6), ("liquid_soul", 4),
             ("molten_nickel", 7), ("molten_platinum", 8), ("molten_uranium", 8), ("molten_ender", 8), ("molten_emerald", 2),
             ("seared_stone", 1), ("scorched_stone", 4), ("meat_soup", 0), ("beetroot_soup", 0), ("mushroom_stew", 0), ("rabbit_stew", 0),
             ("honey", 0), ("earth_slime", 0), ("sky_slime", 1), ("ichor", 4), ("ender_slime", 8), ("magma", 4), ("venom", 1), ("molten_porcelain", 1)]:
    R(T, f"tconstruct:{f}_[bf]*", f.replace("_", " ").title(), "fluid", a, "Melted in the smeltery" if a < 4 else "Melted in the foundry", "keep")
R(T, "tconstruct:molten_steeleaf", "Molten Steeleaf", "fluid", 5, "Twilight", "keep")
R(T, "tconstruct:molten_pig_iron_*", "Molten Pig Iron", "fluid", 1, "Cast iron's melt is c:molten_cast_iron now", "hide", replaced_by="c:molten_cast_iron")
for f, a in (("aluminum", 9), ("osmium", 8), ("tungsten", 9)):  # pack metals: their fluids melt and cast (#1494)
    R(T, f"tconstruct:molten_{f}_*", f"Molten {f.title()}", "fluid", a, "Melted in the foundry", "keep")
for f in ("bendalloy", "cadmium", "chromium", "constantan", "duralumin", "enderium", "invar", "knightslime", "lumium",
          "nicrosil", "pewter", "refined_glowstone", "refined_obsidian", "signalum", "soulsteel"):
    R(T, f"tconstruct:molten_{f}_*", f"Molten {f.replace('_', ' ').title()}", "fluid", 9, "A metal the pack doesn't have", "hide", notes="no alloy or ore makes it")
R(T, "tconstruct:potion_bucket", "Potion Bucket", "fluid", 3, "Potion fluids are mixed in Create basins (alchemy)", "keep")

# --- books and gadgets
for b in ("encyclopedia", "materials_and_you", "puny_smelting", "mighty_smelting", "fantastic_foundry", "tinkers_gadgetry"):
    R(T, f"tconstruct:{b}", b.replace("_", " ").title(), "item", 0, "Guide books are hidden; the Ledger replaces them", "hide", mechanism="datapack", notes="recipe removed; shouldSpawnWithTinkersBook=false")
for h, a in [("blaze", 4), ("cave_spider", 1), ("drowned", 0), ("enderman", 1), ("husk", 0), ("piglin_brute", 4), ("spider", 0), ("stray", 0), ("zombified_piglin", 4)]:
    R(T, f"tconstruct:{h}_head", f"{h.replace('_', ' ').title()} Head", "item", a, "Mob drop; slime skull casting", "keep")
    R(T, f"tconstruct:{h}_wall_head", f"{h.replace('_', ' ').title()} Head (wall)", "block", a, "Mob drop", "keep")
R(T, "tconstruct:*armor_stand", "Armor stands", "item", 0, "Wood, bone, bamboo, glass", "keep", "exile:workbench", "construction", 1)
R(T, "tconstruct:gold_bars", "Gold Bars", "block", 2, "Gold", "keep")
R(T, "tconstruct:punji", "Punji Sticks", "block", 0, "Sugar cane", "keep")
R(T, "tconstruct:piggy_backpack", "Piggy Backpack", "item", 0, "Saddle", "keep")
R(T, "tconstruct:efln_ball", "EFLN", "item", 1, "Gunpowder and flint", "keep")
R(T, "tconstruct:glow*", "Glow ball", "item", 1, "Glowstone", "keep")
R(T, "tconstruct:*cake", "Slime cakes", "block", 0, "By slime type", "keep", "exile:kitchen", "cooking")
R(T, "tconstruct:bacon", "Bacon", "item", 0, "Pigs; the tasty modifier", "keep")
R(T, "tconstruct:*spaghetti", "Spaghetti", "item", 0, "Tinkers food joke items", "keep")
R(T, "tconstruct:meat_soup", "Meat Soup", "item", 0, "Meat melted", "keep")
R(T, "tconstruct:*bottle", "Slime bottles", "item", 1, "Filled at a tank", "keep")
R(T, "tconstruct:skull", "Skull", "item", 0, "Model", "keep")

# --- mechanics
R(T, "mechanic:tconstruct:materials", "The Tinkers material table", "mechanic", 0, "Only the materials on the Materials tab (with act and heat): wood, rock, flint, bone, leather, string, feather, copper (0); iron, cast iron, sky slime, slimesteel (1); rose gold, electrum, lead, silver (2); bronze, amethyst bronze (3); steel, obsidian, ichor (4); cobalt, manyullyn, hepatizon, queen's slime, cinderslime, Twilight metals (5); platinum, ender slime (8)", "recipe", mechanism="datapack", notes="167 material recipes of 59 cut materials removed; new materials (brass, bellbronze, verdigris, scorchsteel, starsteel, adamant, duratium) are a hook")
R(T, "mechanic:tconstruct:new_materials", "Pack materials Tinkers lacks", "mechanic", 1, "Brass (1), bellbronze (1 drop, 3 made), verdigris alloy (3), scorchsteel (4), starsteel (7), adamant (7), duratium (8), engine bronze/gunmetal/drill carbide (9) need Tinkers definitions with textures", "hook", mechanism="fork", replaced_by="Exile Tinkers materials (#6)")
R(T, "mechanic:tconstruct:forging", "Heat, shape, quench", "mechanic", 1, "Exile Tinkers' forging step between cast and station; hand forging copper at Act 0, quench at Act 4", "hook", FORGE, "smithing", 5, mechanism="fork", replaced_by="Exile Tinkers forging (#6)")
R(T, "mechanic:tconstruct:alloying", "Smeltery alloying", "mechanic", 4, "Tinkers alloys follow the Materials tab: brass 2:1, netherite 4 scrap + 4 gold (cheap alloy off), pig iron alloy off, every alloy of a metal the pack lacks off", "recipe", FOUNDRY, "smithing", 22, mechanism="datapack")
R(T, "mechanic:tconstruct:cast_iron", "Cast iron in the smeltery", "mechanic", 1, "90 mB molten iron poured over coal on the casting table gives a cast iron ingot", "recipe", SMELT, "smithing", 5, mechanism="datapack")
R(T, "recipe:tconstruct:tools/modifiers/*", "Tinkers modifiers", "recipe", 1, "At the modifier worktable or tinker station; each modifier's act is its rarest input (redstone, lapis 1-3; quartz, blaze, obsidian 4; cobalt, netherite 5; diamond, echo 6; ender, dragon 8)", "gate", TS, "smithing", 5)
R(T, "recipe:tconstruct:tools/modifiers/upgrade/experienced", "Experienced", "recipe", 0, "Vanilla XP is gone", "cut", mechanism="datapack", replaced_by="Resonance (no XP)")
R(T, "recipe:tconstruct:tools/modifiers/upgrade/emerald", "Emerald modifier", "recipe", 2, "An emerald at the tinker station", "gate", "tconstruct:tinker_station", "smithing", 15, notes="Emerald's signature verb (material-roles.md)")
R(T, "recipe:tconstruct:tools/modifiers/upgrade/netherite", "Netherite modifier", "recipe", 5, "Netherite ingot with the netherite upgrade template from bastions; this is the only netherite upgrade (no smithing table)", "gate", TS, "smithing", 30)
R(T, "recipe:tconstruct:tools/modifiers/ability/wings", "Wings", "recipe", 8, "An elytra from the End ships on a Tinkers chestplate", "gate", TS, "smithing", 55)
R(T, "recipe:tconstruct:tools/modifiers/worktable/enchantment_converting/*", "Enchantment converting", "recipe", 3, "Tinkers turns enchanted books into modifiers at the worktable: the book path of the Apotheosis bridge already exists here", "keep", "tconstruct:modifier_worktable", "arcana", 15)
R(T, "recipe:tconstruct:smeltery/casting/diamond/smithing_template", "Template duplication by casting", "recipe", 0, "Second way to copy templates", "cut", mechanism="datapack", replaced_by="minecraft smithing template duplication")
R(T, "config:tconstruct-common", "Tinkers common config", "config", 0, "No starting book, no cheap netherite, no wandering-trader ancient tools, no gravel-to-flint crafting, no ingotless compat alloys", "config", mechanism="config")

# ============================================================== Mantle
R("mantle", "mechanic:mantle:library", "Neo Mantle", "mechanic", 0, "Library for Neo Tinkers'; no content", "keep")

# ============================================================== Apotheosis
A = "apotheosis"
R(A, "apotheosis:*", "Apotheosis (default)", "item", 2, "Apotheosis content not placed below", "keep")
R(A, "apotheosis:gem", "Gem", "item", 1, "Drops from mobs and bosses by world tier; socketed at the smithing table, cut at the gem cutting table", "keep", notes="world tier follows the act (hook)")
R(A, "apotheosis:gems/core/*", "Core gems", "item", 1, "Any mob, by world tier: Haven acts 0-1, Frontier 2-3, Ascent 4-5, Summit 6-8, Pinnacle 9-11", "keep")
R(A, "apotheosis:gems/overworld/*", "Overworld gems", "item", 1, "Overworld mobs and bosses", "keep")
R(A, "apotheosis:gems/the_nether/*", "Nether gems", "item", 4, "The Nether (Act 4)", "keep")
R(A, "apotheosis:gems/the_end/*", "End gems", "item", 8, "The End (Act 8)", "keep")
R(A, "apotheosis:gems/twilight/*", "Twilight gems", "item", 5, "Twilight Forest", "keep")
for g in ("blood", "cast_time", "cooldown", "evocation", "fire", "holy", "ice", "intelligent", "lightning", "nature", "spell_resist", "summoning", "ender"):
    R(A, f"apotheosis:gems/{g}", f"{g.replace('_', ' ').title()} gem (Iron's Spells)", "item", 3, "Spell gems: magic opens with Resonium at Act 3", "keep")
R(A, "apotheosis:gem_dust", "Gem Dust", "item", 1, "Salvaged gems", "keep", "apotheosis:salvaging_table")
R(A, "apotheosis:gem_fused_slate", "Gem-Fused Slate", "item", 2, "Gem dust on deepslate", "keep")
R(A, "apotheosis:god_fused_pearl", "God-Fused Pearl", "item", 8, "Ender pearl with gem dust", "keep")
R(A, "apotheosis:mysterious_scrap_metal", "Mysterious Scrap Metal (common)", "item", 0, "Common rarity material: Haven band", "keep")
R(A, "apotheosis:timeworn_fabric", "Timeworn Fabric (uncommon)", "item", 2, "Uncommon rarity material: Frontier band", "keep")
R(A, "apotheosis:luminous_crystal_shard", "Luminous Crystal Shard (rare)", "item", 4, "Rare rarity material: Ascent band", "keep")
R(A, "apotheosis:arcane_sands", "Arcane Sands (epic)", "item", 6, "Epic rarity material: Summit band", "keep")
R(A, "apotheosis:godforged_pearl", "Godforged Pearl (mythic)", "item", 9, "Mythic rarity material: Pinnacle band", "keep")
R(A, "apotheosis:ancient_material", "Manifestation of Infinity", "item", 11, "No rarity uses it in this build", "keep")
R(A, "apotheosis:gem_cutting_table", "Gem Cutting Table", "block", 1, "Upgrades gems", "keep", "exile:arcana_bench", "arcana", 5)
R(A, "apotheosis:salvaging_table", "Salvaging Table", "block", 1, "Breaks affixed gear into rarity materials", "keep", FORGE, "smithing", 5)
R(A, "apotheosis:simple_reforging_table", "Simple Reforging Table", "block", 1, "Rerolls affixes up to rare; level cost paid in Resonance (bridge)", "hook", FORGE, "smithing", 5, mechanism="core-hook", replaced_by="Resonance cost via XpBridge (#81)")
R(A, "apotheosis:reforging_table", "Reforging Table", "block", 4, "Rerolls affixes up to mythic; Resonance cost", "hook", FORGE, "smithing", 22, mechanism="core-hook", replaced_by="Resonance cost via XpBridge (#81)")
R(A, "apotheosis:augmenting_table", "Augmenting Table", "block", 5, "Upgrades and rerolls one affix; 225 and 175 levels become Resonance", "hook", "exile:arcana_bench", "arcana", 30, mechanism="core-hook", replaced_by="Resonance cost via XpBridge (#81)")
R(A, "apotheosis:gem_case", "Gem Case", "block", 2, "Gem storage", "keep", "exile:workbench", "construction", 10)
R(A, "apotheosis:ender_gem_case", "Ender Gem Case", "block", 8, "Shared gem storage", "keep", "exile:workbench", "construction", 55)
for s, a in [("socketing", 2), ("withdrawal", 3), ("unnaming", 1), ("rebirth", 5), ("enhancement", 5), ("malice", 4), ("supremacy", 8)]:
    R(A, f"apotheosis:sigil_of_{s}", f"Sigil of {s.title()}", "item", a, f"Sigil; Act {a}", "keep")
R(A, "apotheosis:vial_of_extraction", "Vial of Arcane Extraction", "item", 3, "Prying at the vise lifts gems out (#685)", "cut", mechanism="none", replaced_by="prying at exile_tinkers:gunsmith_vise", notes="Not an item in Apotheosis 8.9 (1.21.1); the Sigil of Withdrawal is the paid route")
R(A, "apotheosis:vial_of_expulsion", "Vial of Searing Expulsion", "item", 3, "Prying at the vise lifts gems out (#685)", "cut", mechanism="none", replaced_by="prying at exile_tinkers:gunsmith_vise", notes="Not an item in Apotheosis 8.9 (1.21.1); Gemcutting decides whether a pried gem survives")
R(A, "apotheosis:vial_of_unnaming", "Vial of Unnaming", "item", 3, "Unnaming", "keep", "exile:alchemy_bench", "alchemy", 15)
R(A, "apotheosis:lucky_foot", "Lucky Rabbit's Foot", "item", 1, "Loot", "keep")
R(A, "apotheosis:star_cube", "Star Cube", "item", 7, "Loot", "keep")
R(A, "apotheosis:ender_lead", "Ender Lead", "item", 8, "Carries a mob", "keep")
R(A, "apotheosis:music_disc_*", "Apotheosis music discs", "item", 4, "Boss loot", "keep")
R(A, "apotheosis:potion_charm*", "Potion Charm", "item", 0, "Potion charms are cut (decision)", "cut", mechanism="datapack", replaced_by="exile_core:flask")
R(A, "apotheosis:*spawner_rune", "Spawner runes", "item", 0, "The spawner module is cut (decision)", "cut", mechanism="datapack", replaced_by="fixed spawners (no spawner modification)")
R(A, "apotheosis:*spawner_upgrade_rune", "Spawner upgrade runes", "item", 0, "The spawner module is cut", "cut", mechanism="datapack", replaced_by="fixed spawners (no spawner modification)")
R(A, "apotheosis:spawner_chain", "Spawner Chain", "item", 0, "The spawner module is cut", "cut", replaced_by="fixed spawners (no spawner modification)")
R(A, "apotheosis:*_upgrade_smithing_template", "Vanilla gear upgrade templates", "item", 0, "Upgrade vanilla gear, which is gone", "cut", mechanism="datapack", replaced_by="Tinkers part swapping at the tinker station")
R(A, "apotheosis:book", "Apotheosis Chronicle", "item", 0, "Guide books are hidden", "hide", mechanism="datapack", notes="recipe removed")
R(A, "apotheosis:boss_summoner", "Apothic Invader Summoner", "item", 0, "Creative only", "hide")
R(A, "apotheosis:boss_spawner", "Boss Spawner", "block", 1, "Placed by boss dungeons", "hide")
R(A, "apotheosis:hammer", "Hammer", "item", 1, "Internal", "hide")
R(A, "loot:apotheosis:chests/chest_valuable", "Boss dungeon chest", "loot", 1, "No vanilla gear, diamonds, emeralds or enchanted golden apples; coins, iron, gold, rarity materials", "loot", mechanism="datapack")
R(A, "loot:apotheosis:chests/spawner_brutal", "Brutal rogue spawner chest", "loot", 0, "No emeralds, diamonds, enchanting tables or anvils; copper coins", "loot", mechanism="datapack")
R(A, "loot:apotheosis:chests/spawner_swarm", "Swarm rogue spawner chest", "loot", 0, "Same as brutal", "loot", mechanism="datapack")
R(A, "loot:apotheosis:chests/tome_tower", "Tome tower chest", "loot", 2, "Enchanted books (the bridge turns them into modifiers), silver coins, no diamonds or emeralds", "loot", mechanism="datapack")
R(A, "loot:apotheosis:entity/*", "Boss drops", "loot", 1, "Sigil of malice, music discs, treasure goblin: fine", "keep")
R(A, "mechanic:apotheosis:affix_loot", "Affixed loot", "mechanic", 0, "Every vanilla and Twilight gear affix loot entry is off; the bridge rolls Tinkers builds instead", "hook", mechanism="core-hook", replaced_by="Exile Tinkers bridge: affix loot as Tinkers builds (#6)", notes="96 affix_loot_entries disabled by condition; Placebo condition support unverified")
R(A, "mechanic:apotheosis:mob_gear", "Invaders' and elites' gear", "mechanic", 0, "Gear sets name vanilla gear; mobs must spawn with Tinkers builds", "hook", mechanism="core-hook", replaced_by="Exile Tinkers: swap vanilla gear on spawn for Tinkers builds (#6)")
R(A, "mechanic:apotheosis:world_tiers", "World tiers", "mechanic", 0, "Haven acts 0-1, Frontier 2-3, Ascent 4-5, Summit 6-8, Pinnacle 9-11; manual tier changes off", "hook", mechanism="core-hook", replaced_by="Exile Core sets each player's world tier from their act", notes="config: Enable Manual World Tier Changes=false")
R(A, "mechanic:apotheosis:wanderer_trades", "Wandering trader trades", "mechanic", 0, "Emerald trades and vanilla gear: all Apotheosis trades are off", "cut", mechanism="datapack", replaced_by="Exile Commons coin trades")
R(A, "mechanic:apotheosis:salvaging_vanilla", "Salvaging vanilla gear", "mechanic", 0, "Vanilla gear is gone", "cut", mechanism="datapack", replaced_by="salvaging affixed Tinkers gear")
R(A, "mechanic:apotheosis:potion_charms", "Potion charms", "mechanic", 0, "Cut (decision)", "cut", mechanism="datapack", replaced_by="exile_core:flask")
R(A, "mechanic:apotheosis:smithing_socketing", "Socketing at the smithing table", "mechanic", 0, "Gems are set and pried, and sigils struck, at the vise (#685)", "cut", mechanism="core-hook", replaced_by="exile_tinkers:gunsmith_vise", notes="exile_tinkers recipe rules remove socketing, widthdrawal and sigil_add_sockets")
R(A, "structure:apotheosis:tower_*", "Tome towers", "structure", 2, "Overworld; loot rewritten to the Frontier band", "loot", mechanism="datapack")
R(A, "structure:apotheosis:boss_dungeon*", "Boss dungeons", "structure", 1, "Overworld underground; loot rewritten", "loot", mechanism="datapack")
R(A, "structure:apotheosis:rogue_spawner*", "Rogue spawners", "structure", 0, "Overworld caves; spawners can't be harvested", "loot", mechanism="datapack")
R(A, "mob:apotheosis:invaders", "Apothic invaders and elites", "boss", 1, "Spawn by world tier (act band)", "keep")
R(A, "mob:apotheosis:treasure_goblin", "Treasure goblin", "mob", 1, "World tier loot", "keep")
R(A, "config:apotheosis", "Apotheosis config", "config", 0, "World tiers set by act only", "config", mechanism="config")

# ============================================================== Apothic Enchanting
E = "apothic_enchanting"
R(E, "apothic_enchanting:*", "Apothic Enchanting (default)", "item", 3, "Enchanting opens with Resonium (Act 3)", "keep", "exile:arcana_bench", "arcana", 15)
R(E, "apothic_enchanting:apothic_enchanting_table", "Enchanting Table", "block", 3, "Book, amethyst and bronze (was diamond and obsidian); level cost becomes Resonance; results become Tinkers modifiers", "recipe", "exile:arcana_bench", "arcana", 15, mechanism="datapack", notes="Resonium ingredient when the materials family adds one")
R(E, "apothic_enchanting:raven_enchanting_table", "Raven Enchanting Table", "block", 3, "Cosmetic variant", "keep", "exile:arcana_bench", "arcana", 15)
R(E, "apothic_enchanting:stoneshelf", "Stoneshelf", "block", 0, "Andesite and a book; lowers Eterna", "keep", "exile:carpentry_bench", "arcana", 1)
R(E, "apothic_enchanting:beeshelf", "Beeshelf", "block", 1, "Hives and honey", "keep", "exile:carpentry_bench", "arcana", 5)
R(E, "apothic_enchanting:melonshelf", "Melonshelf", "block", 2, "Glistering melon (gold)", "keep", "exile:carpentry_bench", "arcana", 10)
R(E, "apothic_enchanting:geode_shelf", "Geode Shelf", "block", 2, "Budding amethyst (silk-touched from a geode)", "keep", "exile:carpentry_bench", "arcana", 10)
R(E, "apothic_enchanting:*seashelf", "Seashelves", "block", 3, "Prismarine and pufferfish from ocean monuments", "keep", "exile:carpentry_bench", "arcana", 15)
R(E, "apothic_enchanting:filtering_shelf", "Filtering Shelf", "block", 3, "Infused seashelf", "keep", "exile:carpentry_bench", "arcana", 15)
R(E, "apothic_enchanting:prismatic_web", "Prismatic Web", "item", 3, "Cobweb and prismarine", "keep")
R(E, "apothic_enchanting:*hellshelf", "Hellshelves", "block", 4, "Nether bricks and blaze rods", "keep", "exile:carpentry_bench", "arcana", 22)
R(E, "apothic_enchanting:sightshelf", "Sightshelf", "block", 4, "Eye of ender, gold, spyglass", "keep", "exile:carpentry_bench", "arcana", 22)
R(E, "apothic_enchanting:sightshelf_t2", "Sightshelf II", "block", 5, "Netherite and silver blocks (emerald blocks are gone)", "recipe", "exile:carpentry_bench", "arcana", 30, mechanism="datapack")
R(E, "apothic_enchanting:*_tome", "Tomes", "item", 4, "Book and blaze rod", "keep", "exile:arcana_bench", "arcana", 22)
R(E, "apothic_enchanting:scrap_tome", "Scrap Tome", "item", 3, "Books around an anvil", "keep", "exile:arcana_bench", "arcana", 15)
R(E, "apothic_enchanting:basic_bookshelf", "Basic Bookshelf", "block", 4, "Planks and tomes", "keep", "exile:carpentry_bench", "arcana", 22)
R(E, "apothic_enchanting:library", "Library", "block", 4, "Enchanting table, ender chests, infused shelves", "keep", "exile:arcana_bench", "arcana", 22)
R(E, "apothic_enchanting:*deepshelf", "Deepshelves", "block", 6, "Deepslate, sculk and echo shards: echo resonators open the higher enchanting tiers (Act 6)", "keep", "exile:carpentry_bench", "arcana", 45)
R(E, "apothic_enchanting:*sculkshelf", "Sculkshelves", "block", 6, "Warden tendril", "keep", "exile:carpentry_bench", "arcana", 45)
R(E, "apothic_enchanting:warden_tendril", "Warden Tendril", "item", 6, "The Warden", "keep")
R(E, "apothic_enchanting:treasure_shelf", "Treasure Shelf", "block", 6, "Deepshelves, diamonds, gold and silver blocks (emerald blocks are gone)", "recipe", "exile:carpentry_bench", "arcana", 45, mechanism="datapack")
R(E, "apothic_enchanting:*endshelf", "Endshelves", "block", 8, "End stone, dragon's breath, ender pearls", "keep", "exile:carpentry_bench", "arcana", 55)
R(E, "apothic_enchanting:infused_breath", "Infused Breath", "item", 8, "Dragon's breath", "keep")
R(E, "apothic_enchanting:ender_library", "Ender Library", "block", 8, "Infused library", "keep", "exile:arcana_bench", "arcana", 55)
R(E, "apothic_enchanting:*ender_lead", "Ender leads", "item", 8, "Ender pearls", "keep")
R(E, "apothic_enchanting:music_disc_*", "Enchanting music discs", "item", 3, "Infused discs", "keep")
R(E, "apothic_enchanting:inert_trident", "Inert Trident", "item", 3, "Makes a vanilla trident", "cut", mechanism="datapack", replaced_by="tconstruct:javelin")
R(E, "apothic_enchanting:reforging_table", "Reforging Table (Apothic Enchanting id)", "block", 4, "Duplicate id of Apotheosis' table", "hide", replaced_by="apotheosis:reforging_table")
R(E, "apothic_enchanting:salvaging_table", "Salvaging Table (Apothic Enchanting id)", "block", 1, "Duplicate id of Apotheosis' table", "hide", replaced_by="apotheosis:salvaging_table")
R(E, "mechanic:apothic_enchanting:bridge", "Enchanting writes Tinkers modifiers", "mechanic", 3, "Enchantment and level become a Tinkers modifier and level; Eterna sets tier, Quanta a bonus slot or curse; XP cost becomes Resonance; Mending and Life-Mending map to nothing", "hook", "exile:arcana_bench", "arcana", 15, mechanism="fork", replaced_by="Exile Tinkers bridge (#6) and XpBridge (#81)")
R(E, "mechanic:apothic_enchanting:xp_infusions", "XP and duplication infusions", "mechanic", 0, "Bottles o' enchanting, budding amethyst and echo shard infusions: no vanilla XP, nothing infinite before Act 7", "cut", mechanism="datapack", replaced_by="Resonance; amethyst and echo shards from the world")
R(E, "mechanic:apothic_enchanting:trident", "Trident infusion", "mechanic", 0, "Vanilla trident", "cut", mechanism="datapack", replaced_by="tconstruct:javelin")
R(E, "enchantment:minecraft:mending", "Mending", "enchantment", 0, "Leaves the pool (decision)", "cut", replaced_by="Tinkers repair and Smithing perks", notes="bridge maps it to nothing; vanilla family removes it from the enchanting tags")
R(E, "enchantment:apothic_enchanting:life_mending", "Life-Mending", "enchantment", 0, "Mending by another name", "cut", replaced_by="Tinkers repair and Smithing perks", notes="bridge maps it to nothing")

# ============================================================== Apothic Attributes
R("apothic_attributes", "mechanic:apothic_attributes:attributes", "Apothic Attributes", "mechanic", 0, "Attribute library (crit, life steal, armor pierce) that affixes and gems use; Exile Core stats read them", "keep")
R("apothic_attributes", "effect:apothic_attributes:*", "Apothic potion effects", "effect", 3, "Effects for flasks (alchemy)", "keep")

# ============================================================== Apothic Spawners
R("apothic_spawners", "apothic_spawners:spawner", "Spawner (Apothic)", "block", 0, "Spawners can't be harvested (silk level -1) or modified", "cut", mechanism="config", replaced_by="fixed world spawners", notes="spawner module cut (decision); ask the pack manifest owner to drop the jar")
R("apothic_spawners", "mechanic:apothic_spawners:modifiers", "Spawner modifiers", "mechanic", 0, "All 32 spawner modifier recipes removed", "cut", mechanism="datapack", replaced_by="fixed world spawners")
R("apothic_spawners", "enchantment:apothic_spawners:capturing", "Capturing", "enchantment", 0, "Spawn-egg drops feed spawner farms", "cut", replaced_by="none (no mob farms in a box before Act 7)", notes="bridge maps it to nothing")

# ============================================================== Create Stuff 'N Additions
S = "create_sa"
for m in ("copper", "zinc", "brass", "rose_quartz", "blazing", "experience"):
    R(S, f"create_sa:{m}_*", f"{m.replace('_', ' ').title()} tools and armor", "item", 1, "Non-Tinkers gear", "cut", mechanism="datapack", replaced_by="Tinkers tools and armor of the same material")
R(S, "create_sa:blazing_cleaver", "Blazing Cleaver", "item", 4, "Non-Tinkers weapon", "cut", mechanism="datapack", replaced_by="tconstruct:cleaver with the fiery modifier")
R(S, "create_sa:slime_*", "Slime helmet and boots", "item", 1, "Non-Tinkers armor", "cut", mechanism="datapack", replaced_by="tconstruct:slime_boots")
R(S, "create_sa:*_jetpack_chestplate", "Jetpacks", "item", 1, "Jetpacks are vehicles, not gear", "cut", mechanism="datapack", replaced_by="create_jetpack:jetpack (vehicles family)")
R(S, "create_sa:*_exoskeleton_chestplate", "Exoskeletons", "item", 1, "Non-Tinkers armor", "cut", mechanism="datapack", replaced_by="tconstruct:plate_chestplate (exoskeleton modifier: hook #6)")
R(S, "create_sa:portable_drill", "Portable Drill", "item", 3, "Becomes a Tinkers modifier", "cut", mechanism="datapack", replaced_by="tconstruct:sledge_hammer; a pneumatic drill modifier is a hook (#6)")
R(S, "create_sa:brass_drill_head", "Brass Drill Head", "item", 3, "Drill part", "cut", replaced_by="tconstruct:hammer_head")
R(S, "create_sa:flamethrower*", "Flamethrower", "item", 4, "Non-Tinkers weapon", "cut", mechanism="datapack", replaced_by="tconstruct fiery modifier; createbigcannons for contraption weapons")
R(S, "create_sa:grapplin_whisk", "Grapplin' Whisk", "item", 3, "Second grappling hook", "cut", mechanism="datapack", replaced_by="parcool:grappling_hook")
R(S, "create_sa:copper_magnet", "Copper Magnet", "item", 3, "Becomes a Tinkers modifier", "cut", mechanism="datapack", replaced_by="tconstruct magnetic modifier")
R(S, "create_sa:block_picker", "Block Picker", "item", 3, "Gravity-gun gadget", "cut", mechanism="datapack", replaced_by="create:wrench and Create contraptions")
R(S, "create_sa:brass_drone_item", "Brass Drone", "item", 4, "A second remote miner and item mover", "cut", mechanism="datapack", replaced_by="Create contraptions (create:mechanical_drill) and logistics")
R(S, "create_sa:drone_controller", "Drone Controller", "item", 4, "Drones are cut", "cut", mechanism="datapack", replaced_by="Create contraptions")
R(S, "create_sa:*_tank", "Filling and fueling tanks", "item", 1, "Fed the cut gadgets", "cut", mechanism="datapack", replaced_by="create:copper_backtank")
R(S, "create_sa:creative_filling_tank", "Creative Filling Tank", "item", 0, "Creative only", "cut", replaced_by="create:copper_backtank")
R(S, "create_sa:*engine", "Steam, heat and hydraulic engines", "item", 1, "Gadget components; every gadget is cut", "cut", mechanism="none", replaced_by="none (jar dropped, #1106)")
R(S, "create_sa:incomplete_*", "Assembly intermediates", "item", 1, "Their sequenced assemblies are cut", "cut", mechanism="none", replaced_by="none (jar dropped, #1106)")
R(S, "create_sa:zinc_handle", "Zinc Handle", "item", 1, "Tool part", "cut", replaced_by="tconstruct:tool_handle")
R(S, "create_sa:fan_component", "Fan Component", "item", 1, "Gadget part", "cut", mechanism="none", replaced_by="none (jar dropped, #1106)")
R(S, "create_sa:vault_component", "Vault Component", "item", 1, "A second recipe for the item vault", "cut", mechanism="datapack", replaced_by="create:item_vault (its own recipe)")
R(S, "create_sa:chains", "Chains", "item", 1, "Gadget part", "cut", mechanism="none", replaced_by="minecraft:chain")
R(S, "create_sa:brass_cube", "Brass Cube", "block", 1, "A second plain brass block", "merge", mechanism="none", replaced_by="create:brass_block", notes="merged so the jar can go (#1106)")
R(S, "create_sa:propeller_render_prop", "Propeller prop", "block", 1, "Render helper for the cut jetpacks", "cut", mechanism="none", replaced_by="none (jar dropped, #1106)")
R(S, "create_sa:heap_of_experience", "Heap of Experience", "item", 0, "Vanilla XP is gone", "cut", mechanism="datapack", replaced_by="Resonance")
R(S, "create_sa:block_picker", "Block Picker", "item", 3, "Gravity-gun gadget", "cut", mechanism="datapack", replaced_by="create:wrench and Create contraptions")
R(S, "mechanic:create_sa:enchantments", "Digging, Impact, Gravity Gun, Hellfire, Chunk Eater, Above the Clouds", "mechanic", 0, "Enchantments for the cut gadgets", "cut", mechanism="none", replaced_by="Tinkers modifiers")
R(S, "recipe:create_sa:*", "Create SA conversions", "recipe", 1, "Cut: netherrack and deepslate from nothing, slime to magma cream, quartz to XP, books and cobwebs by assembly, vanilla armor haunting, vault component", "cut", mechanism="datapack", replaced_by="each output's own recipe (books, Apothic cobweb, Nether netherrack)")
R(S, "recipe:create_sa:*_coral_revive", "Coral revival", "recipe", 3, "Filling dead coral with healing potion; kept", "keep", "create:spout", "alchemy", 15, mechanism="datapack", notes="served by datapacks/exile-progression/data/create_sa/recipe; works without the jar (#1106)")
R(S, "recipe:create_sa:sponge_*", "Sponge filling and pressing", "recipe", 1, "Kept", "keep", "create:spout", mechanism="datapack", notes="served by datapacks/exile-progression/data/create_sa/recipe; works without the jar (#1106)")
R(S, "recipe:create_sa:obsidian_haunting", "Crying obsidian by haunting", "recipe", 4, "Kept: the one way to make crying obsidian", "keep", "create:encased_fan", mechanism="datapack", notes="served by datapacks/exile-progression/data/create_sa/recipe; works without the jar (#1106)")
R(S, "recipe:create_sa:book_and_quill_haunting", "Name tag by haunting", "recipe", 4, "Kept: the one way to make name tags", "keep", "create:encased_fan", mechanism="datapack", notes="served by datapacks/exile-progression/data/create_sa/recipe; works without the jar (#1106)")
R(S, "config:create-stuff-additions", "Create SA config", "config", 0, "Jar dropped (#1106): its kept recipes are ours", "cut", mechanism="none", replaced_by="datapacks/exile-progression/data/create_sa/recipe")

# ============================================================== Create Goggles
G = "creategoggles"
R(G, "creategoggles:*", "Goggle helmets and backtanks", "item", 1, "Vanilla helmets and chestplates with goggles or a backtank", "cut", mechanism="datapack", replaced_by="goggles trimmed onto a Tinkers helmet (smithing), then the Exile Tinkers goggles modifier (#6)")
R(G, "creategoggles:goggle_armor_trim_smithing_template", "Goggle trim template", "item", 1, "Goggles, brass sheets, cobblestone (was diamonds); smiths goggles onto any helmet, Tinkers helmets included", "recipe", "exile:engineering_bench", "engineering", 5, mechanism="datapack", notes="duplication recipe cut; interim until the Tinkers goggles modifier")
R(G, "creategoggles:modifier_remover", "Modifier Remover", "item", 1, "Takes the goggles back off a helmet", "keep", "exile:engineering_bench", "engineering", 5)
R(G, "creategoggles:goggle", "Goggle (model)", "item", 1, "Model", "hide")
R(G, "mechanic:creategoggles:tinkers_goggles", "Goggles as a Tinkers helmet modifier", "mechanic", 1, "A slotless Tinkers modifier that registers Create's goggle predicate", "hook", mechanism="fork", replaced_by="Exile Tinkers goggles modifier (#6)")

# ============================================================== Better Combat
R("bettercombat", "mechanic:bettercombat:weapon_attributes", "Weapon attributes for Tinkers", "mechanic", 0, "Sword, dagger, cleaver (claymore), broad axe and minotaur axe (double axe), hand axe and mattock (axe), sledge hammer (hammer), kama (sickle), scythe, javelin (spear), war pick and battlesign (mace), swasher (sword), throwing axe (axe), melting pan (mace), slime staffs (wand)", "retag", mechanism="datapack", notes="data/tconstruct/weapon_attributes; vein hammer cut")
R("bettercombat", "mechanic:bettercombat:combat", "Directional swings and combos", "mechanic", 0, "Kept as the melee feel; Blades, Blunt and Polearms train on hits", "keep")

# ============================================================== First Aid
F = "firstaid"
R(F, "mechanic:firstaid:body", "Body parts (First Aid New)", "mechanic", 0, "The body system (#80): only the torso is fatal, max health uncapped and unscaled, no sleep healing, Core applies the injury penalties", "config", mechanism="config")
R(F, "firstaid:bandage", "Bandage (First Aid)", "item", 0, "Second bandage", "cut", mechanism="datapack", replaced_by="exile_core:bandage")
R(F, "firstaid:plaster", "Plaster", "item", 0, "Second bandage", "cut", mechanism="datapack", replaced_by="exile_core:bandage")
R(F, "firstaid:painkillers", "Painkillers", "item", 1, "Poppy, sugar, paper; until Core's draughts treat pain", "hook", "exile:alchemy_bench", "alchemy", 5, mechanism="core-hook", replaced_by="exile_core:draught (restorative) once ExileBody.treat reads flasks (#80)")
R(F, "firstaid:morphine", "Morphine", "item", 2, "Fermented spider eyes", "hook", "exile:alchemy_bench", "alchemy", 10, mechanism="core-hook", replaced_by="exile_core:draught (#80)")
R(F, "firstaid:morphine_injector", "Morphine Injector", "item", 2, "Iron and morphine", "hook", "exile:alchemy_bench", "alchemy", 10, mechanism="core-hook", replaced_by="exile_core:draught (#80)")
R(F, "firstaid:adrenaline_injector", "Adrenaline Injector", "item", 2, "Golden apple and iron", "hook", "exile:alchemy_bench", "alchemy", 10, mechanism="core-hook", replaced_by="exile_core:flask (stimulant) (#80)")
R(F, "firstaid:defibrillator", "Defibrillator", "item", 3, "Bronze, electrum, redstone block: electricity opens at Act 3", "recipe", "exile:engineering_bench", "engineering", 15, mechanism="datapack")

# ============================================================== ParCool
P = "parcool"
R(P, "mechanic:parcool:moves", "Parkour moves", "mechanic", 0, "The base of Agility. Agility 1 rolls (breakfall, dodge) and ledge climbs (hang on, climb up); 20 wall run; 30 slide; 40 wall jump; 45 dash (fast run, long jump); 60 swing (grapple, zipline); the rest at Agility 10", "hook", skill="agility", level=1, mechanism="core-hook", replaced_by="Exile Core grants ParCool actions by Agility level, then ParCool's own skill tree UI is turned off", notes="config can't gate per player; ParCool's learning stays until the hook")
R(P, "parcool:traceur_gloves", "Traceur's Gloves", "item", 1, "Leather and iron nuggets; a Curios accessory that saves wall-slide damage", "keep", "exile:loom", "tailoring", 5)
R(P, "parcool:traceur_boots", "Traceur's Boots", "item", 1, "Leather and iron nuggets; a Curios accessory", "keep", "exile:loom", "tailoring", 5)
R(P, "parcool:grappling_hook*", "Grappling Hook", "item", 1, "Iron and string; Agility 60 to swing", "gate", "exile:workbench", "agility", 60)
R(P, "parcool:hook", "Hook", "item", 1, "Iron", "keep", "exile:workbench", "agility", 5)
R(P, "parcool:*zipline*", "Ziplines", "item", 1, "Iron, chain, string", "gate", "exile:workbench", "agility", 60)
R(P, "parcool:parcool_guide", "ParCool Guide", "item", 0, "Guide books are hidden", "hide", mechanism="datapack", notes="recipe and join grant removed")

# ============================================================== GraveStone
R("gravestone", "gravestone:gravestone", "Grave", "block", 0, "Placed on death and holds your items", "keep", "exile:masonry_table", "construction", 1)
R("gravestone", "gravestone:obituary", "Obituary", "item", 0, "Given on death", "keep")
R("gravestone", "mob:gravestone:player_ghost", "Ghost of Player", "mob", 0, "Off (spawn_ghost=false)", "keep")

# ============================================================== FTB Ultimine
R("ftbultimine", "ftbultimine:ultiminer", "Ultiminer", "item", 0, "Internal", "hide")
R("ftbultimine", "mechanic:ftbultimine:range", "Ultimine", "mechanic", 1, "Block cap from Mining: 10 = 3, 30 = 8, 45 = 16, 60 = 24, 70 = 32, 85 = 48, 99 = 64; never logs (Logging) or Foundry stone; costs calories", "keep", skill="mining", level=10, mechanism="core-hook", notes="Exile Core sets ftbultimine:max_blocks_modifier from Mining level (#932, rules UltimineRange); config max_blocks=3 is the floor")

# ============================================================== vanilla gear (owned by gear)
V = "minecraft"
for m, a in (("wooden", 0), ("stone", 0), ("iron", 1), ("golden", 2), ("diamond", 6), ("netherite", 5)):
    for t, rb in (("sword", "tconstruct:sword"), ("pickaxe", "tconstruct:pickaxe"), ("axe", "tconstruct:hand_axe"), ("shovel", "tconstruct:mattock"), ("hoe", "tconstruct:kama")):
        R(V, f"minecraft:{m}_{t}", f"{m.title()} {t.title()}", "item", a, "No vanilla gear (rule 6)", "cut", mechanism="datapack", replaced_by=rb)
for m in ("leather", "chainmail", "iron", "golden", "diamond", "netherite"):
    for t in ("helmet", "chestplate", "leggings", "boots"):
        rb = f"tconstruct:travelers_{t}" if m in ("leather", "chainmail") else f"tconstruct:plate_{t}"
        R(V, f"minecraft:{m}_{t}", f"{m.title()} {t.title()}", "item", 0, "No vanilla gear (rule 6)", "cut", mechanism="datapack", replaced_by=rb)
for i, rb, n in (("turtle_helmet", "tconstruct:plate_helmet with the respiration modifier", "Turtle Shell"), ("bow", "tconstruct:longbow", "Bow"),
                 ("crossbow", "tconstruct:crossbow", "Crossbow"), ("shield", "tconstruct:travelers_shield", "Shield"), ("trident", "tconstruct:javelin", "Trident"),
                 ("mace", "tconstruct:sledge_hammer (Exile Tinkers hammer, #6)", "Mace"), ("fishing_rod", "tconstruct:fishing_rod", "Fishing Rod"),
                 ("shears", "tconstruct:kama", "Shears"), ("flint_and_steel", "tconstruct:flint_and_brick", "Flint and Steel")):
    R(V, f"minecraft:{i}", n, "item", 0, "No vanilla gear (rule 6)", "cut", mechanism="datapack", replaced_by=rb)
R(V, "minecraft:elytra", "Elytra", "item", 8, "End ships only; becomes Tinkers wings (slime wings, or the wings modifier on a chestplate)", "hook", mechanism="fork", replaced_by="tconstruct:slime_wings; Exile Tinkers wing membrane replaces End-ship elytra (#6)", notes="stays as the casting ingredient until the hook")
R(V, "minecraft:arrow", "Arrow", "item", 0, "Recipe removed: Tinkers arrows; skeleton drops still fire from Tinkers bows", "hide", mechanism="datapack", replaced_by="tconstruct:arrow")
R(V, "minecraft:spectral_arrow", "Spectral Arrow", "item", 4, "Recipe removed", "hide", mechanism="datapack", replaced_by="tconstruct:arrow with the glowing modifier")
R(V, "minecraft:tipped_arrow", "Tipped Arrow", "item", 3, "Recipe removed; Tinkers ammo tipping does it", "hide", mechanism="datapack", replaced_by="tconstruct:arrow with ammo tipping")
R(V, "minecraft:netherite_upgrade_smithing_template", "Netherite Upgrade Template", "item", 5, "Bastion loot; the ingredient of the Tinkers netherite modifier, no smithing-table upgrade", "gate", notes="smithing transforms removed; duplication kept")
R(V, "minecraft:leather_horse_armor", "Leather Horse Armor", "item", 0, "Mount armor, not player gear; Tinkers has none", "keep", notes="iron, gold, diamond horse armor and wolf armor are loot or armadillo scutes; kept")
R(V, "minecraft:wolf_armor", "Wolf Armor", "item", 0, "Pet armor, not player gear", "keep")
R(V, "recipe:minecraft:shield_decoration", "Shield banner decoration", "recipe", 0, "Vanilla shield is gone", "cut", mechanism="datapack", replaced_by="Tinkers embellishment")

with open(OUT, "w", newline="") as f:
    w = csv.DictWriter(f, fieldnames=COLS)
    w.writeheader()
    for r in rows:
        w.writerow(r)
print(len(rows), "rows")
