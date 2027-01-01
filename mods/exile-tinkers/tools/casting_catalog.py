"""Single source for .10 casting and forging extensions. Run gen_workshop_casts.py after edits."""
from dataclasses import dataclass


@dataclass(frozen=True)
class Shape:
    name: str
    metal: str
    units: int
    icon: str
    tier: str = "ordinary"
    output: str = ""
    count: int = 1
    # Remaining bill for fitted components. Uppercase letters are existing ingredients.
    assembly: tuple[str, str, int] | None = None


# Each part replaces only the metal in its bill. Keep the original fasteners, casing, drive and fittings.
FITTINGS = {
    "A": "create:andesite_alloy", "B": "create:andesite_casing", "C": "create:cogwheel",
    "F": "create:fluid_pipe", "S": "create:shaft", "W": "#minecraft:wool",
    "R": "#c:screws", "T": "#c:barrels/wooden", "L": "#minecraft:wooden_slabs",
    "I": "#c:ingots/cast_iron", "P": "create:piston_extension_pole", "H": "tconstruct:small_blade",
    "D": "#c:rods/iron", "G": "#c:plates/brass", "K": "minecraft:campfire",
    "E": "create:mechanical_bearing", "J": "exile_core:steel_gear", "M": "#c:plates/steel",
    "O": "oritech:carbon_fibre_strands", "U": "exile_core:steel_rod",
    "Q": "#c:plates/gold", "N": "#minecraft:planks", "V": "#c:storage_blocks/copper",
    "Y": "#c:ingots/copper", "Z": "#c:ingots/lead",
}
# X in a bill is the newly machined fitting.
SHAPES = (
    Shape("billet", "iron", 3, "bar", assembly=("S/B/X", "create:mechanical_press", 1)),
    Shape("wire_blank", "copper", 1, "coil", output="createaddition:copper_wire", count=2),
    Shape("shaft", "iron", 1, "rod", output="createaddition:iron_rod", count=2),
    Shape("bearing_race", "steel", 2, "ring", "precision", assembly=("J J/ X / E ", "exile_core:jaw_bearing", 1)),
    Shape("pulley", "iron", 1, "wheel", assembly=("B/W/X", "create:rope_pulley", 1)),
    Shape("flywheel_weight", "lead", 1, "weight", assembly=("U   U/ OXO / M M ", "exile_core:flywheel_counterweight", 1)),
    Shape("piston_shoe", "iron", 1, "shoe", "precision", assembly=("L/B/P/X", "create:mechanical_piston", 1)),
    Shape("bracket", "iron", 2, "angle", assembly=("RRR/ AX", "create:metal_bracket", 4)),
    Shape("hinge", "iron", 1, "hinge", assembly=("XX/XX", "minecraft:iron_trapdoor", 1)),
    Shape("rivet", "iron", 1, "pin", output="satiscraftory:screws", count=4),
    Shape("frame", "iron", 3, "frame", assembly=(" X /AAA", "create:metal_girder", 8)),
    Shape("blade_guard", "iron", 2, "guard", assembly=(" H / XD/ B ", "create:mechanical_saw", 1)),
    Shape("pipe", "copper", 3, "pipe", output="create:fluid_pipe", count=4),
    Shape("valve_seat", "iron", 1, "ring", "precision", assembly=("X/F", "create:fluid_valve", 1)),
    Shape("cylinder", "copper", 2, "drum", assembly=("X/T", "create:fluid_tank", 1)),
    Shape("housing", "iron", 1, "box", assembly=("X/T/R", "create:item_vault", 1)),
    Shape("burner_cage", "iron", 4, "cage", "refractory", assembly=("K/X", "create:empty_blaze_burner", 1)),
    Shape("engine_casing", "copper", 9, "case", "oversize",
          assembly=(" ZZ /FAAS/XXXX", "create:steam_engine", 1)),
    Shape("breech", "steel", 3, "lock", "refractory",
          assembly=("CXC", "createbigcannons:steel_sliding_breechblock", 1)),
    Shape("shot_body", "steel", 3, "round", "refractory",
          assembly=("I/X/L", "createbigcannons:ap_shot", 1)),
    Shape("llama_statue", "copper", 6, "statue", "oversize", output="fossilslegacy:copper_llama_statue"),
    Shape("finial", "copper", 3, "spire", output="minecraft:lightning_rod"),
    Shape("whistle_body", "copper", 1, "horn", "precision", assembly=("Q/X", "create:steam_whistle", 1)),
    Shape("valve_wheel", "copper", 3, "wheel", assembly=("X/A", "create:copper_valve_handle", 1)),
)
GEARS = ("iron", "bronze", "steel", "copper", "silver", "lead")
CAST_ONLY = ("tin", "gold", "zinc", "cast_iron")
# Orders follow existing rows so old wheel choices do not move.
EQUIPMENT = {"tool_handle": (1, 6, 12), "tough_binding": (3, 5, 6), "bow_grip": (2, 8, 8),
             "bow_limb": (2, 1, 13), "boots_plating": (2, 5, 8)}
EXISTING = {"gun_lock": "precision", "jewel_band": "ordinary", "jewel_setting": "precision",
            "jewel_chain": "precision", "wand_binding": "ordinary", "wand_shaft": "ordinary",
            "arrow_head": "ordinary"}
# Thin sprue connects both halves of a matched pair for the single-root DrawGrid.
ICONS = {
    "bar": "....###/...####/..#####/.#####./#####../####.../###....",
    "coil": ".#####./##...##/#####.#/#...#.#/#.###.#/#....##/.#####.",
    "rod": ".....##/....###/...###./..###../.###.../###..../##.....",
    "ring": "..###../.#####./##...##/##...##/##...##/.#####./..###..",
    "wheel": "..###../.#####./##.#.##/#######/##.#.##/.#####./..###..",
    "weight": "..###../..###../.#####./##...##/#######/#######/.#####.",
    "shoe": "#######/#######/..###../...#.../...#.../..###../..###..",
    "angle": "##...../##...../##...../###..../####.../#######/#######",
    "hinge": "...#.../#######/#.###.#/#######/#.###.#/#######/...#...",
    "pin": "....##./...####/....###/...##.#/..##.../.##..../##.....",
    "frame": "#######/##...##/###.###/#.###.#/###.###/##...##/#######",
    "guard": "....#../....##./.....##/..#####/.####../###..../.#.....",
    "pipe": "....###/...##.#/..#####/.#####./#####../#.##.../###....",
    "drum": ".#####./##...##/#######/.#####./.#####./#######/.#####.",
    "box": "..###../#######/##...##/####.##/##...##/#######/##...##",
    "cage": ".#####./#.#.#.#/#.#.#.#/#.#.#.#/#.#.#.#/#######/.#####.",
    "case": "##...##/#######/###.###/##...##/###.###/#######/##...##",
    "lock": ".#####./#######/###..##/###..##/#######/..###../..###..",
    "round": "...#.../..###../.#####./.#####./.#####./.#####./#######",
    "spire": "...#.../..###../.#####./..###../...#.../..###../.#####.",
    "horn": "..###../..###../..###../.####../.#####./##...##/.#####.",
    "gear": "..##.../#.##.##/#######/.##.##./#######/##.##.#/...##..",
    "statue": ".....##/....###/....##./######./.#####./.#..#../#######",
}
