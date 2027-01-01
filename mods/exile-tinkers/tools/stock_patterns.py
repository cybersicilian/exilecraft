"""Forge-only outlines and shared GTNH-style stock. Outputs are the pack's existing recipe inputs."""
from dataclasses import dataclass


@dataclass(frozen=True)
class Pattern:
    name: str
    units: int
    pixels: str
    cuts: dict[str, tuple[str, int]]
    # For a new fitting, replace only the specified metal in an existing assembly.
    assembly: tuple[str, dict[str, str], str, int] | None = None
    hand: bool = True


def family(output: str, metals: str, count=1):
    return {m: (output.format(m), count) for m in metals.split()}


# Use the rolling mill and press products verbatim. A Tinkers large plate is a four-ingot tool
# part, whereas a GTNH machine's sheet is one ingot. They must never share the same outline.
STOCK = {
    "shaft": {**family("createaddition:{}_rod", "iron copper electrum", 2),
              **family("exile_core:{}_rod", "steel bronze lead silver cobalt", 2)},
    "wire_blank": {**family("createaddition:{}_wire", "iron copper electrum", 2),
                   **family("exile_core:{}_wire", "bronze lead silver nickel", 2),
                   "steel": ("immersiveengineering:wire_steel", 2)},
}
SHEETS = {**family("create:{}_sheet", "iron copper"), **family("alloyed:{}_sheet", "steel bronze"),
          **family("createaddition:{}_sheet", "electrum"), **family("chemlib:{}_plate", "cobalt silver"),
          **family("tfmg:{}_sheet", "nickel lead")}
HAND = {"shaft", "wire_blank", "rivet", "gear", "billet", "pulley", "bracket", "hinge",
        "frame", "blade_guard", "pipe", "cylinder", "housing", "valve_wheel", "finial"}

# One pin, draw or cut per unit. The vise and shop use the same material-specific cut.
# A fitting stays a separate input wherever the original bill also calls for other stock.
PATTERNS = (
    Pattern("sheet", 1, "...#.../..###../.#####./#######/.#####./..###../...#...", SHEETS),
    Pattern("spring", 1, ".#####./.#...##/.#####./##...#./.#####./.#...##/.#####.",
            family("exile_core:{}_spring", "iron copper bronze steel electrum nickel")),
    Pattern("axle", 1, "....##./....###/...####/..###../####.../###..../.##....",
            {"steel": ("exile_tinkers:fitted_axle", 2)},
            ("SWS/CXR/P P", {"S": "#c:rods/wooden", "W": "#minecraft:wooden_slabs",
                             "C": "#exile_core:cordage", "R": "createaddition:spool",
                             "P": "#minecraft:planks"}, "exile_core:spinning_wheel", 1)),
    Pattern("connecting_rod", 1, "....###/....#.#/...####/..###../####.../#.#..../###....",
            {"iron": ("exile_tinkers:fitted_connecting_rod", 2)},
            ("P  / X /  Z", {"P": "#c:plates/steel", "Z": "#c:nuggets/zinc"}, "createdieselgenerators:engine_piston", 2),
            hand=False),
    Pattern("crankshaft", 1, ".....##/...####/...##../.####../.#..#../##..###/#....##",
            {"iron": ("exile_tinkers:fitted_crankshaft", 1)},
            (" PP /FAAX/CCCC", {"P": "#c:ingots/lead", "F": "create:fluid_pipe", "A": "create:andesite_alloy",
                                 "C": "#c:storage_blocks/copper"}, "create:steam_engine", 1)),
    Pattern("hook", 1, "....###/....#.#/.....##/##...#./#....#./##..##./.####..",
            {"iron": ("exile_tinkers:fitted_hook", 4)},
            ("X/C", {"C": "#c:cobblestones"}, "tide:fishing_hook", 1)),
    Pattern("buckle", 1, "......./#######/##...##/#####.#/##...##/#######/.......",
            {"electrum": ("exile_tinkers:fitted_buckle", 1)},
            ("  L/ L /LX ", {"L": "#c:leathers"}, "exile_core:knife_bandolier", 1)),
    Pattern("shield_boss", 3, "..###../.#####./#######/#######/#######/.#####./..###..",
            {"iron": ("exile_tinkers:fitted_shield_boss", 1)}),
    Pattern("crossguard", 1, "##...../.##..../..##.../..###../...##../....##./.....##",
            family("tconstruct:tool_handle", "iron bronze copper steel")),
    Pattern("pommel", 2, "..###../..#.#../.#####./#######/#######/.#####./..###..",
            {"lead": ("exile_tinkers:fitted_pommel", 1)},
            ("S/X", {"S": "#c:strings"}, "exile_core:weighted_pommel", 1)),
    Pattern("chain_link", 1, "...###./..##.##/.##..##/##..##./#..##../####.../.##....",
            {"iron": ("exile_tinkers:fitted_chain_link", 1)},
            ("N/X/N", {"N": "#c:nuggets/iron"}, "minecraft:chain", 1)),
    Pattern("spearhead", 2, "....###/...####/..#####/..####./.####../###..../##.....",
            family("tconstruct:small_blade", "iron bronze copper steel")),
    Pattern("barrel_section", 9, "....###/...##.#/..#####/.#####./#####../#.#..../###....",
            {"steel": ("createbigcannons:unbored_steel_autocannon_barrel", 1)}, hand=False),
)


def plate_shield():
    # A three-ingot iron boss supplies the second material. The core determines the first.
    core = {"type": "tconstruct:material", "match": {"item": "tconstruct:shield_core"}}
    return {"type": "tconstruct:crafting_shaped_materials", "category": "equipment",
            "pattern": ["B", "C"], "key": {"B": {"item": "exile_tinkers:fitted_shield_boss"}, "C": core},
            "parts": [core], "extra_materials": ["tconstruct:iron"],
            "result": {"id": "tconstruct:plate_shield", "count": 1, "components": {"tconstruct:tool_data": {}}}}
