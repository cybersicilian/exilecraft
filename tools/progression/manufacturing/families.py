"""Family membership is a property of the result, never the recipe ID or the provider."""
from __future__ import annotations

from dataclasses import dataclass
from functools import lru_cache
import re


@dataclass(frozen=True)
class Family:
    name: str
    products: re.Pattern
    orders: tuple[str, ...]
    # A hand route and a powered counterpart must survive on the same output.
    sample: str
    # At least one ingredient from each group is required for this hand route.
    parts: tuple[frozenset[str], ...]


def family(name, products, orders, sample, *parts):
    return Family(name, re.compile(r"(?:^|[./_])(?:" + products + r")$"), tuple(orders.split()), sample,
                  tuple(frozenset(p.split()) for p in parts))


PEG = "exile_core:wooden_peg"
FRAME = "exile_core:wooden_frame"
HINGE = "exile_core:rope_hinge"
TWINE = "#exile_core:cordage exile_tinkers:cordage"
ROD = "#c:rods/iron createaddition:iron_rod"
SHEET = "#c:plates/iron create:iron_sheet"
WIRE = "#c:wires/copper createaddition:copper_wire"
NAIL = "#c:nuggets/iron minecraft:iron_nugget"


FAMILIES = {
    "metal": family("Metal Goods and Fabrication",
        "bucket|cauldron|hopper|bars|chains?|links?|handles?|rivets?|rods?|wires?|plates?|sheets?|"
        "springs?|foils?|nails?|screws?|bolts?|pins?|nuggets?|ingots?|hull|chute|anvil|grate|trapdoor|clamp|metal_bracket|ingot_mold",
        "ore ingots raw_copper copper raw_gold gold iron_rods copper_rods iron_sheet copper_sheet "
        "iron_wire copper_wire nails chain grilles buckets hoppers screws chutes brass brass_rods "
        "brass_sheet zinc_ore zinc brass_wire copper_springs iron_springs brass_springs copper_foil iron_foil brass_foil copper_gears iron_gears",
        "minecraft:bucket", ROD, "#c:ingots/iron minecraft:iron_ingot"),
    "boats": family("Boats and Watercraft",
        "boat|raft|boats?|sail|rudder|paddle|oar|oar_of_boat|ship|dinghy|sailboat|canoe|kayak|"
        "barge|anchor|pitch|mast|propeller|rigging",
        "resin pitch paddles boats sails", "minecraft:oak_boat", FRAME, TWINE),
    "rails": family("Rails and Minecarts",
        "rail|minecart|wheel|axle|tracks?|sleeper|bogey|carriage|coupler|train_casing|cart|handcar|"
        "locomotive|railway_casing|train_door|train_controls|railway_signal|train_station",
        "wheels rails minecarts", "minecraft:rail", PEG, "#minecraft:wooden_slabs"),
    "glazing": family("Glass and Glazing",
        "glass|glass_pane|pane|windows?[0-9]*|window_.*|blinds|casement|glass_trapdoor|glass_door|"
        "skylight|shutter|shutters|glazing|stained_glass|glass_bottle|seal|panes",
        "sand glass panes casements", "minecraft:glass_pane", "#exile_core:tools/chisels"),
    "rope": family("Rope and Rigging",
        "ladder|scaffolding|scaffold|rope|lasso|lead|noose|harness|cord|cordage|twine|tether|"
        "pulley|rope_bridge|climbing_rope|rope_knot|safety_net|fishing_net|leash",
        "fibre cordage thread rope ladders scaffolds bamboo", "minecraft:ladder", TWINE),
    "textiles": family("Textiles and Furnishings",
        "cloth|fabric|wool|canvas|linen|curtain|upholstery|banners?|carpet|rug|painting|cushion|"
        "pillow|bed|bedroll|hammock|chair|armchair|sofa|couch|stool|bench|tapestry|blanket|seat|"
        "sleeping_bag|sleeping_bag_.*|awning|tablecloth",
        "straw cloth carpets banners paintings chairs", "minecraft:white_carpet", TWINE),
    "books": family("Books and Stationery",
        "paper|pulp|page|parchment|quill|ink|ink_sac|ink_bottle|inkwell|bindings?|books?|tome|"
        "bookshel(?:f|ves)|lectern|writing_desk|press|printer|printing_press|typewriter|cardboard|"
        "envelope|journal|notebook|scroll|codex|manuscript",
        "reeds ink pulp paper books shelves feathers journals", "minecraft:paper", FRAME),
    "lighting": family("Lighting",
        "candle|candelabra|candlestick|torch|lamp|lantern|lights?|streetlight|chandelier|"
        "sconce|brazier|wick|lightbulb|bulb|lamp_post|lamppost|chandeliers?|oil_lamp|wax|headlight",
        "wax torches candles lanterns copper_lights", "minecraft:lantern", "#c:glass_panes minecraft:glass_pane"),
    "pottery": family("Pottery and Tableware",
        "clay|brick|bowl|pot|jug|mug|vase|cups?|plate|plates|saucer|jar|crock|earthenware|pottery|"
        "teapot|terracotta|flowerpot|kettle|tableware|pottery_sherd|porcelain|spoon|fork|unfired_.*",
        "clay bricks pots bowls", "minecraft:flower_pot", "#exile_core:pottery/clay"),
    "signs": family("Signs and Displays",
        "sign|signpost|sign_post|notice_board|item_frame|display|display_board|display_case|display_link|"
        "billboard|chalkboard|blackboard|hanging_board|hanging_sign|placard|label|way_sign_.*|canvas_board",
        "signs displays", "minecraft:oak_sign", PEG),
    "signals": family("Redstone Components",
        "lever|button|pressure_plate|redstone_.*|repeater|comparator|observer|daylight_detector|"
        "contact|switch|circuit|circuit_board|tripwire_hook|signal|signal_wire|conduit|"
        "conductor|electron_tube|capacitor|insulator|connector|piston|dispenser|dropper|pulse_.*|"
        "logic_gate|transmitter|receiver|relay|cable|conduit_binder|transistor|resistor|diode",
        "redstone switches contacts binder signal_wire tubes redstone_contacts",
        "minecraft:redstone_torch", NAIL),
    "mechanics": family("Mechanical Components",
        "shaft|shaft_half|cogwheel|cog|gear|gearbox|bearing|belt_connector|belt|mechanism|assembly|crank|"
        "water_wheel|flywheel|windmill|clutch|gearshift|piston_extension_pole|funnel|"
        "mechanical_.*|deployer|andesite_alloy|.*_casing|machine_frame|precision_mechanism",
        "alloy kelp shafts cogs large_cogs casings create_parts bearings belts funnels drive_wheels",
        "create:shaft", PEG),
    "farm": family("Agricultural Equipment",
        "basket|trough|composter|compost_bin|irrigation|sprinkler|seed_drill|watering_can|feed_bag|pump|"
        "fluid_pipe|water_pipe|valve_handle|millstone|plough|plow|harvester|planter|cultivator|"
        "grindstone|seed_bag|sickle|scythe|hoe|pitchfork|rake|bridle|yoke|saddle|hay_fork",
        "baskets troughs composters leads pipes pumps", "minecraft:composter", PEG, FRAME),
    "music": family("Musical Instruments",
        "note_block|jukebox|flute|drum|handpan|lute|vielle|trumpet|didgeridoo|triangle|violin|"
        "viola|harp|guitar|banjo|bell|horn|whistle|keyboard|piano|tuning_fork|harmonica|"
        "accordion|saxophone|bagpipe|tambourine|chimes?|maracas|lyre|resonator|instrument",
        "bone flutes drums vielles resonators handpans", "minecraft:note_block", FRAME, TWINE),
    "joinery": family("Construction and Joinery",
        "planks|boards?|chip_wood_block|wood_chip|chip_wood_slab|peg|hinge|frame|door|trapdoor|fence|"
        "fence_gate|chest|barrel|shelf|shelves|wall|bricks|hedge|shingles|planks_path|wooden_bracket|stairs_left|stairs_right|"
        "drawers?_[124]|chiseled_marlstone|chiseled_slate|chiseled_travertin|"
        "cabinet|drawers?|wardrobe|nightstand|crate|roof|banister|stairs?|slab|table|desk|counter|dresser|cupboard|railing|"
        "balustrade|post|beam|support|panel|trellis|pergola|shutter|staircase|bridge|gate|partition",
        "timber boards pegs frames hinges chests raw_hide straps withies panels", "minecraft:oak_door", HINGE),
}

# Disambiguate functional names before matching generic material suffixes.
OVERRIDES = (
    ("signals", r"(?:and_gate|xor_gate|or_gate|not_gate|signal_wire|pressure_plate|redstone_(?:torch|lamp)|mechanical_switch)$"),
    ("glazing", r"(?:glass_pane|glass_trapdoor|glass_door)$"),
    ("signs", r"(?:item_frame|hanging_sign)$"),
    ("mechanics", r"(?:water_wheel|crushing_wheel|flywheel|train_gearbox|mechanical_bearing|mechanical_press)$"),
    ("joinery", r"(?:^|_)(?!(?:iron|copper|steel|brass)_)[a-z]+_trapdoor$"),
    ("textiles", r"(?:bed_sheet|sheets|canvas_sheet|upholstery|cloth|fabric)$"),
    ("farm", r"(?:mechanical_pump|fluid_pipe|water_trough)$"),
    ("joinery", r"(?:wooden_trapdoor|rope_hinge|wooden_frame)$"),
    ("pottery", r"(?:dinner_plate|ceramic_plate|porcelain_plate|wooden_plate)$"),
)


@lru_cache(None)
def family_of(item):
    ns, _, path = item.partition(":")
    if path.endswith(("cheese_wheel", "pie_slice", "_bucket_hat", "_music_disc")):
        return None
    if path.endswith(("waste_drum", "cosmetic_unicorn_horn")):
        return None
    if ns == "kaleidoscope_cookery" and re.search(r"(?:^|/)(?:chair|cook_stool|table)_", path):
        return "textiles"
    if ns == "aeronautics" and path.endswith("_envelope"):
        return "textiles"
    # Mirror ConstructionRecipes.role before testing the common suffixes.
    if ns == "neovitae" and path.startswith("dungeon_") and re.search(r"_(stairs|slab|wall|gate)_(c|d|st|v)$", path):
        return "joinery"
    if item == "nuclearscience:radiationshieldingtrapdoor":
        return "metal"
    if ns == "immersiveengineering" and path.startswith(("stairs_", "slab_")):
        return "joinery"
    if ns == "immersiveengineering" and path.startswith("wirecoil_"):
        return "signals"
    if ns == "immersive_melodies":
        return "music"
    if ns == "create_high_seas":
        return "boats"
    for kind, pattern in OVERRIDES:
        if re.search(pattern, path):
            return kind
    return next((k for k, f in FAMILIES.items() if f.products.search(path)), None)
