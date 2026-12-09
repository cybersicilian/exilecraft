#!/usr/bin/env python3
"""Generate docs/progression/ledger/twilight.csv (Twilight Forest). Later rows win over earlier ones."""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import csv, json

OUT = _REPO + "/docs/progression/ledger/twilight.csv"
IDX = json.load(open(_IDX + "/twilightforest-1.21.1-4.8.3345-universal.json"))
LANG = IDX["lang"]
M = "twilightforest"
T = M + ":"

def name(i):
    if ":" not in i or "*" in i:
        return ""
    ns, p = i.split(":", 1)[0], i.split(":", 1)[1]
    if ns in ("mob", "structure"):
        ns, p = p.split(":", 1)
    for k in ("item", "block", "entity"):
        v = LANG.get(f"{k}.{ns}.{p}")
        if v:
            return v
    return ""

LV = {0: 1, 1: 5, 4: 22, 5: 30, 6: 38, 7: 46}
G4 = "Twilight Forest: portal opens once the Foundry Keeper is slain (Scorchsteel tossed into a flower-ringed pool)"
G5 = "TF Act 5 zones (swamp, fire swamp, dark forest): Lich slain (twilightforest:progress_lich)"
G6 = "TF Act 6 zones (dark forest centre, snowy forest, glacier): TF chain plus the Warden slain (twilightforest:exile/warden_slain)"
G7 = "TF Act 7 zones (highlands, thornlands, final plateau): Hydra, Ur-Ghast and Snow Queen plus the Wither slain (twilightforest:exile/wither_slain)"
GATE = {4: G4, 5: G5, 6: G6, 7: G7}
MECH = {"keep": "none", "cut": "datapack", "hide": "datapack", "merge": "datapack", "recipe": "datapack", "loot": "datapack",
        "config": "config", "hook": "core-hook", "gate": "datapack", "retag": "datapack", "worldgen": "datapack"}
rows = []

def R(item, act, change, gate=None, kind="", station="", skill="", level="", mech="", rep="", notes="", nm=None):
    if change == "cut":
        act = "-"
        gate = gate or "Not obtainable (cut)"
    if gate is None:
        gate = GATE.get(act, "")
    if skill and not level and isinstance(act, int):
        level = LV.get(act, "")
    rows.append({"mod": M, "item": item, "name": nm if nm is not None else name(item), "kind": kind, "act": str(act), "gate": gate,
                 "station": station, "skill": skill, "level": str(level), "change": change, "mechanism": mech or MECH[change],
                 "replaced_by": rep, "notes": notes})

# ------------------------------------------------------------ catch-all
R(T + "*", 4, "keep", kind="block", notes="Catch-all: TF natural and structure blocks found in the dimension; specific rows below override")

# ------------------------------------------------------------ woods
R(T + "*_drying_rack", 0, "keep", gate="Logs and string at the carpentry bench", kind="block", station="exile:carpentry_bench", skill="construction",
  notes="THE drying rack (design: Act 0 camp station); jerky, dried kelp, mud to clay. Asks create-core to switch off petrolpark's drying_rack feature (one rack)")
R(T + "*_banister", 0, "keep", gate="Planks at the carpentry bench", kind="block", station="exile:carpentry_bench", skill="construction", notes="Decor railing for every wood")
R(T + "hollow_*", 0, "keep", gate="Stonecutter on a log (vanilla woods from Act 0)", kind="block", station="minecraft:stonecutter", notes="Climbable hollow logs for every vanilla and TF wood")
WOODS = [("twilight_oak", 4, "Twilight oak"), ("canopy", 4, "Canopy"), ("mangrove", 4, "TF mangrove"), ("dark", 5, "Darkwood"),
         ("time", 4, "Timewood"), ("transformation", 4, "Transwood"), ("mining", 4, "Minewood"), ("sorting", 4, "Sortwood")]
for w, act, nm in WOODS:
    R(T + w + "_*", act, "keep", gate=("Felled in the Twilight Forest; pieces at the carpentry bench" if act == 4 else
                                      "Darkwood grows only in the dark forest (Act 5 zone); pieces at the carpentry bench"),
      kind="block", station="exile:carpentry_bench", skill="construction", nm=nm + " wood set",
      notes=f"{nm}: log, wood, stripped, planks, stairs, slab, fence, gate, door, trapdoor, plate, button, sign, hanging sign, chest, trapped chest, boat, chest boat, banister, drying rack, leaves, sapling. Every Compat fills the rest (family notes list gaps)")
    R(T + "stripped_" + w + "_*", act, "keep", gate="Strip the log", kind="block", nm=nm + " stripped log and wood")
    R(T + "hollow_" + w + "_log*", act, "keep", gate="Stonecutter on the log", kind="block", station="minecraft:stonecutter", nm=nm + " hollow log")
R(T + "darkwood_sapling", 5, "keep", kind="block", notes="Dark forest")
R(T + "hardened_dark_leaves", 5, "keep", kind="block", notes="Dark forest canopy roof")
R(T + "dark_oak_banister", 0, "keep", gate="Planks at the carpentry bench", kind="block", station="exile:carpentry_bench", skill="construction", notes="Vanilla dark oak")
R(T + "dark_oak_drying_rack", 0, "keep", gate="Logs and string at the carpentry bench", kind="block", station="exile:carpentry_bench", skill="construction", notes="Vanilla dark oak")
R(T + "canopy_bookshelf", 4, "keep", kind="block", station="exile:carpentry_bench", skill="construction", notes="Only canopy has bookshelves and windows in TF")
R(T + "rainbow_oak_*", 4, "keep", kind="block", notes="Rainbow oak leaves and sapling (no own wood)")
R(T + "hollow_oak_sapling", 4, "keep", kind="block", notes="Grows a hollow giant tree")
R(T + "potted_*", 4, "keep", kind="block", notes="Potted TF plants")

# magic trees: machines in tree form
R(T + "time_log_core", 4, "config", kind="block", gate="Grown in a magic tree (saplings from TF tree caches)",
  notes="Timewood Clock ticked every block in 16 r faster for free (crops, furnaces, Create machines): free speed, rule 5. timeCoreRange=0: an inert log. Speed comes from Create RPM")
R(T + "transformation_log_core", 4, "config", kind="block", gate="Grown in a magic tree (saplings from TF tree caches)",
  notes="Heart of Transformation rewrote nearby biomes to Enchanted Forest; breaks the climate layer and the Dissonance/Harmonizer biome system. transformationCoreRange=0")
R(T + "mining_log_core", 4, "config", kind="block", gate="Grown in a magic tree (saplings from TF tree caches)",
  notes="Minewood core pulled every ore in 16 r into itself, unpowered: finite but effortless mining, a second way beside Create drills and Ore Excavation. miningCoreRange=0")
R(T + "sorting_log_core", 4, "config", kind="block", gate="Grown in a magic tree (saplings from TF tree caches)",
  notes="Sortingwood engine sorted items between chests in 16 r: duplicates stockpiles, Create logistics (Act 4-5) and AE2 (Act 7). sortingCoreRange=0")

# ------------------------------------------------------------ stone and structure sets
for g in ("nagastone*", "cracked_nagastone*", "mossy_nagastone*", "etched_nagastone", "cracked_etched_nagastone", "mossy_etched_nagastone", "spiral_bricks"):
    R(T + g, 4, "keep", kind="block", station="minecraft:stonecutter", nm="Nagastone set", notes="Naga Courtyard")
for g in ("bold_stone_pillar", "terrorcotta_*", "twisted_stone*"):
    R(T + g, 0, "keep", gate="Stonecutter on stone", kind="block", station="minecraft:stonecutter", nm="TF stone decor", notes="Cut from vanilla stone")
for g in ("*mazestone*", "maze_slime*", "gelatinous_maze_slime_drop", "maze_wafer"):
    R(T + g, 5, "keep", kind="block", station="minecraft:stonecutter", nm="Labyrinth blocks and drops")
for g in ("underbrick*", "cracked_underbrick", "mossy_underbrick", "stronghold_shield", "trophy_pedestal", "armor_shard*"):
    R(T + g, 5, "keep", kind="block", nm="Knight stronghold")
for g in ("towerwood*", "*_towerwood", "carminite*", "reactor_debris", "fake_diamond", "fake_gold", "built_block", "antibuilt_block",
          "vanishing_block", "reappearing_block", "*vanishing_block", "ghast_trap", "tower_key", "borer_essence", "experiment_115",
          "antibuilder", "encased_smoker", "encased_fire_jet"):
    R(T + g, 6, "keep", kind="block", nm="Dark Tower")
R(T + "fire_jet", 5, "keep", kind="block", notes="Fire swamp vents")
R(T + "smoker", 4, "keep", kind="block", notes="Swamp smoker vent")
for g in ("aurora_*", "auroralized_glass"):
    R(T + g, 6, "keep", kind="block", nm="Aurora Palace")
for g in ("*castle_brick*", "castle_roof_tile", "*_castle_door", "*_castle_rune_brick", "*_force_field", "*deadrock*", "cinder_*", "*thorns", "thorn_leaves",
          "trollsteinn*", "trollvidr", "trollber", "unripe_trollber", "uberous_soil", "magic_beans", "beanstalk_*", "huge_stalk",
          "fluffy_cloud", "rainy_cloud", "snowy_cloud", "wispy_cloud", "giant_*", "brazier", "candelabra", "wrought_iron_*", "slider"):
    R(T + g, 7, "keep", kind="block", nm="Highlands, troll caves, giants and the final castle")
R(T + "cinder_furnace", 7, "keep", kind="block", notes="Logs burned by the Lamp of Cinders; a furnace on the fuel table")
R(T + "beanstalk_grower", 7, "hide", kind="block", notes="Technical: magic beans growing")
R(T + "lamp_of_cinders", 7, "keep", kind="item", notes="Troll vault; burns thorns; the key to the final plateau (progress_troll)")
R(T + "wrought_iron_bar", 7, "keep", kind="item", notes="c:ingots/wrought_iron; nothing in TF makes it. Ask materials: is wrought iron a pack alloy (candelabra and fence need it)")
R(T + "uberous_soil", 7, "keep", kind="block", notes="Troll garden soil; bone meal grows plants instantly. Ask nature/food: soil-model row")
R(T + "giant_cobblestone", 7, "keep", kind="block", notes="Giant miner drop and giant houses; crafts to 64 cobblestone")
R(T + "giant_obsidian", 7, "keep", kind="block", notes="Crafts to 64 obsidian (Act 4 material, finite)")
R(T + "giant_log", 7, "keep", kind="block", notes="Giant log to oak planks is disabled in TF's own uncrafting config")

# ------------------------------------------------------------ plants and food
for g in ("raspberry*", "blueberry*", "blackberry*", "maloberry*", "duskberry*", "blightberry*", "skyberry*", "stingberry*", "torchberr*",
          "berry_medley", "mushgloom", "huge_mushgloom*", "fiddlehead", "mayapple", "clover_patch", "four_leaf_clover", "moss_patch", "fallen_leaves",
          "liveroot*", "root", "root_strand", "huge_lily_pad", "huge_water_lily", "moss_soup", "thorn_rose", "*_thorn"):
    R(T + g, 4, "keep", kind="item", skill="farming", nm="TF wild plants and berries",
      notes="Foraged in TF; foods in exile/foods/twilightforest.json; bushes harvest by right click (RightClickHarvest)")
for g in ("raw_venison", "cooked_venison", "boarkchop", "shika_senbei", "stale_bread"):
    R(T + g, 4, "keep", kind="item", station="exile:kitchen", skill="cooking", nm="TF meats and meals")
R(T + "*_jerky", 0, "keep", gate="Raw meat or fish on a drying rack", kind="item", station="twilightforest:oak_drying_rack", skill="cooking",
  notes="Jerky (design 'jerky or salted'); drying recipes kept. Food family: add salt if jerky must use NaCl")
for g, n in (("raw_meef", "Minotaur drop (Labyrinth)"), ("cooked_meef", "Minotaur meat"), ("meef_jerky", "Minotaur jerky"),
             ("meef_stroganoff", "Minoshroom drop; eating it is progress_labyrinth (opens the fire swamp)"), ("hydra_chop", "Hydra drop")):
    R(T + g, 5, "keep", kind="item", station="exile:kitchen", skill="cooking", notes=n)
R(T + "gelatinous_slime_drop", 0, "keep", gate="Slime ball on a drying rack", kind="item")
R(T + "tannin", 4, "keep", kind="item", station="exile:loom", skill="tailoring", notes="Tanning agent from TF oak")
R(T + "treated_leather", 4, "keep", kind="item", station="exile:loom", skill="tailoring", notes="Leather plus tannin")
R(T + "tanned_leather", 4, "keep", kind="item", station="twilightforest:oak_drying_rack", skill="tailoring", notes="Treated leather dried; feeds only the traveller's gear (hook)")

# oreberries: an infinite ore source
R(T + "*oreberry", "-", "cut", kind="block", rep="datapacks/exile-ores (the one ore table)",
  notes="Iron, gold, copper and essence oreberry bushes regrow ore forever (rule 5). Removed from TF biomes by the same biome modifier; smelting recipes removed")
for b in ("iron_berry", "gold_berry", "copper_berry", "essence_berry"):
    R(T + b, "-", "cut", kind="item", rep="datapacks/exile-ores (the one ore table)", notes="Oreberry fruit; no source left")
R(T + "copper_nugget", 0, "merge", gate="Merged", kind="item", rep="#c:nuggets/copper",
  notes="TF copy of the copper nugget; Almost Unified picks the one (materials family). TF's ingot/nugget recipes removed")

# ------------------------------------------------------------ TF materials and odds
R(T + "raven_feather", 4, "keep", kind="item", notes="c:feathers; magic map focus")
R(T + "exanimate_essence", 4, "keep", kind="item", notes="Lich drop; asks Core alchemy for an Arcana ingredient row")
R(T + "transformation_powder", 4, "keep", kind="item", notes="Turns some mobs into their TF cousins; loot only")
R(T + "crown_splinter", 4, "keep", kind="item", notes="Lich tower loot; makes the Mystic Crown")
R(T + "mystic_crown", 4, "keep", kind="item", station="exile:workbench", notes="Cosmetic crown (unverified: if it gives armor, the gear family converts it)")
R(T + "emperors_cloth", 4, "keep", kind="item", notes="Hedge maze loot; hides worn armor visually (smithing). No pack twin")
R(T + "moonworm*", 4, "keep", kind="item", notes="Moonworm lights and the queen that places them (Lich tower loot); a light placer, not gear")
R(T + "peacock_feather_fan", 4, "keep", kind="item", notes="Gust and short glide. Ask magic: fold into magic accessories later")
R(T + "*crumble_horn", 4, "keep", kind="item", notes="Questing Ram reward; crumbles stone and brick (decor weathering)")
R(T + "pocket_watch", 4, "keep", kind="item", notes="Hollow hill loot (function unverified)")
R(T + "moon_dial*", 4, "keep", kind="block", notes="Moon-phase clock; graveyard loot")
R(T + "magic_painting", 4, "keep", kind="item")
R(T + "firefly*", 4, "keep", kind="block", notes="Bugs: light; jars")
R(T + "cicada*", 4, "keep", kind="block")
R(T + "mason_jar", 4, "recipe", kind="block", station="exile:workbench", skill="construction", notes="Glass input moved to #c:glass_blocks/colorless")
R(T + "iron_ladder", 1, "keep", gate="Iron bars and nuggets at the workbench", kind="block", station="exile:workbench", skill="construction",
  notes="Quark also has an iron ladder: quark family decides which stays")
R(T + "rope", "-", "cut", kind="block", rep="supplementaries:rope", notes="Second rope; Supplementaries' rope is the pack's. Recipe removed")
R(T + "carminite_builder", 6, "keep", kind="block", station="exile:engineering_bench", skill="engineering", notes="Builds temporary bridge blocks; no pack twin")
R(T + "vanishing_block", 6, "keep", kind="block", station="exile:engineering_bench", skill="engineering", notes="Redstone-triggered vanishing door blocks")
R(T + "reappearing_block", 6, "keep", kind="block", station="exile:engineering_bench", skill="engineering")
R(T + "carminite_reactor", "-", "cut", kind="block", rep="minecraft:tnt", notes="Turns nearby blocks to fake ores then explodes: no job in the pack. Recipe removed; stays in the Dark Tower as a hazard")
R(T + "carminite", 6, "keep", gate="Borer essence, redstone and a ghast tear (Dark Tower), or the Ur-Ghast", kind="item", station="exile:engineering_bench",
  skill="engineering", notes="Runs the Dark Tower's builder and vanishing blocks. Ask materials/magic for a Resonance or redstone-tier role")
R(T + "ice_bomb", 6, "keep", kind="item", notes="Thrown freezing bomb (a consumable, not gear); Alpha Yeti drop")
R(T + "*_skull_candle", 4, "keep", kind="block", notes="Skull candles (Lich tower decor)")
R(T + "ominous_*", 4, "keep", kind="block", notes="Ominous candles and fire (Lich tower)")
R(T + "music_disc_*", 4, "keep", kind="item", notes="TF loot discs")
R(T + "*keepsake_casket", "-", "cut", kind="block", rep="gravestone:gravestone", notes="Death casket of the Charm of Keeping; the gravestone mod is the one death-items system")
R(T + "skull_chest", 4, "hide", kind="block", notes="Casket internals")
R(T + "sinister_spawner", 4, "hide", kind="block", notes="Structure spawner")
for c in ("charm_of_keeping_1", "charm_of_keeping_2", "charm_of_keeping_3"):
    R(T + c, "-", "cut", kind="item", rep="gravestone:gravestone", notes="Keeps items through death: the gravestone mod's job. Removed from all TF loot; upgrade recipes removed")
for c in ("charm_of_life_1", "charm_of_life_2"):
    R(T + c, "-", "cut", kind="item", rep="minecraft:totem_of_undying", notes="A second totem of undying; removed from loot. Design call: if vanilla cuts the totem, restore these")
R(T + "brittle_*", "-", "cut", kind="item", rep="exile_core:flask", notes="TF potion flask; Exile Core's flask is the one flask")
R(T + "greater_*", "-", "cut", kind="item", rep="exile_core:flask", notes="TF potion flask; Exile Core's flask is the one flask")
R(T + "uncrafting_table", "-", "cut", kind="block", rep="create:crushing_wheel",
  notes="Menu recycler paid in vanilla XP (rules 4, 8); recycling is Create crushing and Tinkers part recycling. disableUncraftingTable=true; out of loot")
R(T + "ore_magnet*", "-", "cut", kind="item", rep="create:mechanical_drill", notes="Pulls ore veins to the player from range: effortless mining. Out of hollow hill loot")
HOOKMAP = "Ledger drawn map (Exile Core #19)"
R(T + "magic_map", 4, "hook", kind="item", rep=HOOKMAP, notes="Maps are one system, the Ledger's drawn map. Stays until it lands; then cut, and the focus becomes a map ingredient")
R(T + "filled_magic_map", 4, "hook", kind="item", rep=HOOKMAP)
R(T + "magic_map_focus", 4, "hook", kind="item", station="exile:survey_desk", skill="exploration", rep=HOOKMAP, notes="Raven feather, torchberries, glowstone")
R(T + "maze_map", 5, "hook", kind="item", rep=HOOKMAP, notes="Shows the Labyrinth; becomes a Ledger map layer")
R(T + "filled_maze_map", 5, "hook", kind="item", rep=HOOKMAP)
R(T + "maze_map_focus", 5, "hook", kind="item", rep=HOOKMAP, notes="Minotaur drop")
R(T + "ore_map", 5, "hook", kind="item", rep="Ledger map with the Resonance theodolite (Exploration 50)", notes="Maze map plus diamond, gold and iron blocks")
R(T + "filled_ore_map", 5, "hook", kind="item", rep="Ledger map with the Resonance theodolite (Exploration 50)")
R(T + "ore_meter*", 4, "hook", kind="item", rep="Resonance theodolite (Exploration 50, Exile Core #19)", notes="Counts ores around you; the survey tools take the job. Hollow hill loot")
for t in ("travellers_belt", "travellers_boots", "travellers_gloves", "travellers_goggles", "travellers_vest", "travellers_wings"):
    R(T + t, 5, "hook", gate="Tanned leather at the loom", kind="item", station="exile:loom", skill="tailoring", level=30,
      rep="magic accessories (magic.md), draughts and Tailoring perks",
      notes="Curios accessories with TF modifiers (double jump, glide, step-up, water walk, night vision...). Overlap draughts, Tailoring perks and magic accessories: design call. XP-bottle auto-repair modifiers removed")

# ------------------------------------------------------------ gear (rule 6)
for mat, rep in (("ironwood", "tconstruct:ironwood material"), ("steeleaf", "tconstruct:steeleaf material"), ("knightmetal", "tconstruct:knightmetal material"),
                 ("fiery", "tconstruct:fiery material"), ("arctic", "Tinkers armor with a fur lining modifier"), ("yeti", "Tinkers armor with a fur lining modifier"),
                 ("phantom", "Tinkers armor"), ("naga", "Tinkers armor (naga scale modifier asked of gear)")):
    R(T + mat + "_*", "-", "cut", kind="item", rep=rep, nm=f"{mat.title()} gear", notes="Rule 6: TF gear cut (recipes and loot); the metal lives on as a Tinkers material. Covers armor-trim model ids")
for g, rep in (("ice_bow*", "Tinkers longbow"), ("ender_bow*", "Tinkers longbow"), ("triple_bow*", "Tinkers longbow (multishot modifier)"),
               ("seeker_bow*", "Tinkers longbow"), ("ice_sword", "Tinkers sword"), ("glass_sword", "Tinkers sword"), ("giant_sword*", "Tinkers cleaver"),
               ("giant_pickaxe*", "Tinkers sledge hammer"), ("mazebreaker_pickaxe", "Tinkers pickaxe"), ("*minotaur_axe", "Tinkers broad axe"),
               ("block_and_chain*", "Tinkers hammer"), ("cube_of_annihilation*", "Tinkers tools"), ("shield", "Tinkers plate shield"),
               ("special_handheld", "Tinkers tools")):
    R(T + g, "-", "cut", kind="item", rep=rep, notes="Rule 6: TF weapons and tools cut (recipes and loot)")
for g, spell in (("twilight_scepter", "Magic Missile"), ("lifedrain_scepter", "Blood Siphon"), ("zombie_scepter", "Raise Dead"), ("fortification_scepter", "Fortify")):
    R(T + g, "-", "cut", kind="item", rep=f"irons_spellbooks ({spell} spell)", notes="Lich scepter cut (rule 6, one magic system). Asks magic: the Lich drops the matching Iron's Spells scroll or focus")

# metals and drops re-asserted after the gear globs
R(T + "ironwood_ingot", 4, "keep", gate="Raw ironwood smelted (liveroot, raw iron, gold nugget) or TF loot", kind="item", station="minecraft:blast_furnace", skill="smithing",
  notes="Tinkers material tconstruct:ironwood (self-repairing)")
R(T + "ironwood_block", 4, "keep", kind="block")
R(T + "raw_ironwood", 4, "recipe", gate="Liveroot, raw iron and a gold nugget at the forge", kind="item", station="exile:forge", skill="smithing",
  notes="Raw iron input moved to #c:raw_materials/iron")
R(T + "steeleaf_ingot", 4, "keep", gate="TF loot only (hollow hills, labyrinth, stronghold, dark tower)", kind="item", skill="smithing", notes="Tinkers material tconstruct:steeleaf")
R(T + "steeleaf_block", 4, "keep", kind="block")
R(T + "knightmetal_ingot", 5, "keep", gate="Armor shard cluster smelted (shards from goblin knights in the stronghold)", kind="item", station="minecraft:blast_furnace",
  skill="smithing", notes="Tinkers material tconstruct:knightmetal. tconstruct:knightmetal_ingot is a second copy and Tinkers' ender geode a second (Act 8) source: materials and gear settle")
R(T + "knightmetal_block", 5, "keep", kind="block")
R(T + "knightmetal_ring", "-", "cut", kind="item", rep="tconstruct:knightmetal material", notes="Only fed the cut shield and block and chain")
R(T + "knightmetal_shield*", "-", "cut", kind="item", rep="Tinkers plate shield", notes="Rule 6")
R(T + "fiery_ingot", 5, "gate", gate="Fiery liquid cast over an iron ingot in the Tinkers casting table (Blazing heat); fiery blood from the Hydra", kind="item",
  station="tconstruct:casting_table", skill="smithing", notes="Crafting-grid recipe removed (one way: the Tinkers cast). Tinkers material tconstruct:fiery")
R(T + "fiery_block", 5, "keep", kind="block")
R(T + "fiery_blood", 5, "keep", kind="item", notes="Hydra drop; fiery vial (tconstruct fluid transfer)")
R(T + "fiery_tears", 6, "keep", kind="item", notes="Ur-Ghast drop; fiery vial")
R(T + "arctic_fur", 6, "keep", kind="item", notes="Yetis and winter wolves. Asks gear for the fur lining modifier (design: cold protection is a Tinkers armor modifier)")
R(T + "arctic_fur_block", 6, "keep", kind="block")
R(T + "alpha_yeti_fur", 6, "keep", kind="item", notes="Alpha Yeti drop. Asks gear for a stronger fur lining")
R(T + "naga_scale", 4, "keep", kind="item", notes="Naga drop. Asks gear for a scale armor modifier or plating")

# ------------------------------------------------------------ boss blocks, eggs, technical ids (after the gear globs)
R(T + "*_trophy", 4, "keep", kind="block", notes="Boss trophies: furniture (exile/furniture/twilightforest.json); activate the stronghold trophy pedestal")
R(T + "*_wall_trophy", 4, "keep", kind="block")
for b, a in (("naga", 4), ("lich", 4), ("minoshroom", 5), ("hydra", 5), ("knight_phantom", 5), ("ur_ghast", 6), ("alpha_yeti", 6), ("snow_queen", 6), ("quest_ram", 4)):
    R(T + b + "_*trophy", a, "keep", kind="block", nm=name(T + b + "_trophy"))
    R(T + b + "_banner_pattern", a, "keep", kind="item", station="exile:loom", skill="tailoring", notes="Boss banner pattern (needs the trophy)")
R(T + "*_boss_spawner", 4, "hide", kind="block", notes="Boss spawner blocks in structures")
R(T + "*_spawn_egg", 4, "hide", kind="item", notes="Creative only")
R(T + "*_miniature_structure", 4, "hide", kind="item", notes="Locked-biome toast icons; creative only")
R(T + "twilight_portal", 4, "keep", kind="block", notes="Made by the portal ritual")
for g in ("banister_item", "template_trophy", "template_skull_candle", "trophy", "trophy_minor", "trophy_quest", "think115", "moon_dial_template",
          "giant_*_base", "giant_*_gui", "giant_block_base", "giant_block_gui", "giant_tool_base"):
    R(T + g, 4, "hide", kind="item", nm="Model-only or technical id", notes="Render and model ids, not real items")

# ------------------------------------------------------------ dimension, structures, mechanics
R("dimension:twilightforest:twilight_forest", 4, "config", kind="dimension",
  gate="Portal ritual: a water pool ringed with flowers, a Scorchsteel ingot tossed in, by a player who has slain the Foundry Keeper",
  notes="portalUnlockedByAdvancement=twilightforest:exile/keeper_slain; portal activator tag is exile_frontier:scorchsteel_ingot (was diamond, Act 6). Overworld only; TF reaches no Nether or End", nm="The Twilight Forest")
R("mechanic:twilightforest:portal_ritual", 4, "config", kind="mechanic", notes="The in-world ritual stays; diamond swapped for Scorchsteel (Foundry Keeper drop) so the door sits at Act 4", nm="Portal ritual")
R("mechanic:twilightforest:progression_locks", 4, "config", kind="mechanic", gate="TF biome restrictions (data twilight/restrictions)",
  notes="TF chain kept (Naga > Lich > Minoshroom > Hydra; Lich > Knights > Ur-Ghast; Lich > Yeti > Snow Queen; all three > highlands > final plateau). Act 6 zones also need the Warden, Act 7 zones the Wither (composite advancements twilightforest:exile/*). tfEnforcedProgression stays on", nm="Progression locks")
R("mechanic:twilightforest:boss_multiplayer", 4, "config", kind="mechanic", notes="multiplayerFightAdjuster=MORE_LOOT_AND_HEALTH: four friends fight one boss, loot scales so each gets materials", nm="Boss scaling for the group")
R("mechanic:twilightforest:magic_tree_cores", 4, "config", kind="mechanic", gate="Magic tree saplings from TF tree caches",
  notes="All four cores off ([Magic Trees] *CoreRange=0). Design call: restore one at Act 7 via a Core hook", nm="Magic tree cores")
R("mechanic:twilightforest:uncrafting", "-", "cut", kind="mechanic", rep="create:crushing_wheel", notes="disableUncraftingTable=true", nm="Uncrafting table")
R("mechanic:twilightforest:drying", 0, "keep", gate="Drying rack (any wood)", kind="mechanic", station="twilightforest:oak_drying_rack", skill="cooking",
  notes="twilightforest:drying recipes: jerky, dried kelp, sponge, mud to clay, sapling to dead bush, dead coral", nm="Drying")
R("mechanic:twilightforest:legacy_ores", 4, "worldgen", kind="mechanic", gate="World generation",
  notes="TF's own vanilla-style ore placement (coal to diamond in every TF biome) removed from every TF biome by a biome modifier (neoforge:remove_features): the one ore table (datapacks/exile-ores) decides TF ores", nm="TF ore generation")
R("mechanic:twilightforest:hollow_hill_ores", 4, "worldgen", kind="mechanic",
  notes="Ore stalactites in hollow hills kept (finite structure treasure, ores of Acts 0-4); diamond and emerald stalactites removed from large hills", nm="Hollow hill stalactites")
R("mechanic:twilightforest:oreberries", "-", "cut", kind="mechanic", rep="datapacks/exile-ores", notes="Oreberry placed features removed by biome modifier remove_tf_ores", nm="Oreberry bushes")
R("mechanic:twilightforest:traveller_modifiers", 5, "hook", kind="mechanic", rep="magic accessories (magic.md)", notes="travellers_gear_modifier recipes kept except auto_repair (XP bottle, rule 8)", nm="Traveller's gear modifiers")
R("mechanic:twilightforest:enchantments", 4, "keep", kind="mechanic", notes="fire_react, chill_aura, renewal, destruction: lived on the cut TF gear; gear family decides them with Apothic Enchanting", nm="TF enchantments")

STRUCT = [("naga_courtyard", 4, "keep", "Naga; drops naga scale"), ("lich_tower", 4, "loot", "Lich; tower chests lose gear, XP bottles, potions"),
          ("hollow_tree", 4, "keep", ""), ("swamp_hollow_tree", 5, "keep", ""), ("small_hollow_hill", 4, "keep", "Redcaps, ore stalactites"),
          ("medium_hollow_hill", 4, "keep", ""), ("large_hollow_hill", 4, "worldgen", "Diamond and emerald stalactites removed"),
          ("hedge_maze", 4, "loot", ""), ("quest_grove", 4, "loot", "Questing Ram"), ("mushroom_tower", 4, "keep", ""), ("camp", 4, "loot", "Vanilla armor removed"),
          ("fallen_trunk", 4, "loot", ""), ("labyrinth", 5, "loot", "Minoshroom; swamp (Lich lock)"), ("hydra_lair", 5, "keep", "Hydra; fire swamp (labyrinth lock)"),
          ("knight_stronghold", 5, "loot", "Knight Phantoms; dark forest (Lich lock)"), ("dark_tower", 6, "loot", "Ur-Ghast; dark forest centre (Knights + Warden)"),
          ("yeti_cave", 6, "keep", "Alpha Yeti; snowy forest (Lich + Warden)"), ("aurora_palace", 6, "loot", "Snow Queen; glacier (Yeti + Warden)"),
          ("troll_cave", 7, "loot", "Trolls, Lamp of Cinders; highlands (all three + Wither)"), ("giant_house", 7, "keep", "Giants above the clouds"),
          ("final_castle", 7, "keep", "Final plateau; TF 4.8 has no final boss")]
for s, act, ch, n in STRUCT:
    R("structure:twilightforest:" + s, act, ch, kind="structure", notes=n, nm=s.replace("_", " ").title())

# ------------------------------------------------------------ mobs (bestiary entries are a Core hook)
MOBS = {
 4: ["bighorn_sheep", "boar", "deer", "dwarf_rabbit", "squirrel", "tiny_bird", "raven", "hostile_wolf", "skeleton_druid", "redcap", "redcap_sapper",
     "kobold", "swarm_spider", "hedge_spider", "king_spider", "wraith", "rising_zombie", "quest_ram", "helmet_crab", "death_tome", "adherent", "lich_minion"],
 5: ["mist_wolf", "mosquito_swarm", "minotaur", "maze_slime", "fire_beetle", "pinch_beetle", "slime_beetle", "blockchain_goblin", "lower_goblin_knight", "upper_goblin_knight"],
 6: ["towerwood_borer", "carminite_golem", "carminite_ghastguard", "carminite_ghastling", "carminite_broodling", "yeti", "winter_wolf", "penguin",
     "snow_guardian", "ice_crystal", "stable_ice_core", "unstable_ice_core"],
 7: ["troll", "giant_miner", "armored_giant", "harbinger_cube", "roving_cube"],
}
SPECIAL = {"helmet_crab": "Armor shard drop removed (knightmetal stays a stronghold material).", "giant_miner": "Giant pickaxe drop now a giant cobblestone.",
           "armored_giant": "Giant sword drop now giant obsidian.", "quest_ram": "Reward emerald and diamond blocks now silver coins.",
           "maze_slime": "Charm drop removed."}
BAND = {4: "220-300", 5: "300-380", 6: "380-460", 7: "460-550"}
for act, ms in MOBS.items():
    for m in ms:
        R("mob:twilightforest:" + m, act, "hook", kind="mob", rep="Bestiary entry (Exile Core #19)",
          notes=f"Level band {BAND[act]}. Needs a bestiary entry. " + SPECIAL.get(m, ""))
BOSSES = [("naga", 4, 26, "Naga scale, trophy. Opens the Lich tower (progress_naga)"),
          ("lich", 4, 30, "Exanimate essence, ender pearls, trophy (scepters and gold gear removed). Opens swamp, dark forest, snowy forest"),
          ("minoshroom", 5, 32, "Meef stroganoff, trophy (minotaur axe removed). The stroganoff opens the fire swamp"),
          ("hydra", 5, 36, "Fiery blood (Tinkers fiery), hydra chop, trophy"),
          ("knight_phantom", 5, 36, "Six phantoms, each drops 1-2 armor shard clusters (knightmetal) instead of gear; trophy. Opens the dark tower"),
          ("ur_ghast", 6, 42, "Carminite, fiery tears, trophy"),
          ("alpha_yeti", 6, 40, "Alpha yeti fur (fur lining), ice bombs, trophy. Opens the glacier"),
          ("snow_queen", 6, 46, "Packed ice, trophy (triple and seeker bows removed); with Hydra and Ur-Ghast opens the highlands")]
for b, act, lv, n in BOSSES:
    R("mob:twilightforest:" + b, act, "hook", kind="boss", level=lv, rep="Bestiary entry and boss arena (Exile Core #19)",
      notes=f"Boss, level {lv}. {n}")
R("mob:twilightforest:plateau_boss", 7, "keep", kind="boss", notes="Placeholder entity: TF 4.8 has no final boss; the final castle ends TF's ladder")

# ------------------------------------------------------------ recipes and loot
R("recipe:twilightforest:equipment/*", "-", "cut", kind="recipe", rep="Tinkers tools and armor", notes="All TF gear recipes removed, including fiery_ingot_crafting (the Tinkers cast is the one way); equipment/travellers_* kept (hook)")
R("recipe:twilightforest:uncrafting_table", "-", "cut", kind="recipe", rep="create:crushing_wheel")
R("recipe:twilightforest:charm_of_*", "-", "cut", kind="recipe", rep="gravestone:gravestone")
R("recipe:twilightforest:copper_*", "-", "cut", kind="recipe", rep="#c:nuggets/copper (Create's nugget recipes)")
R("recipe:twilightforest:material/*_nugget", "-", "cut", kind="recipe", rep="datapacks/exile-ores", notes="Oreberry smelting and blasting (6 recipes)")
R("recipe:twilightforest:rope", "-", "cut", kind="recipe", rep="supplementaries:rope")
R("recipe:twilightforest:carminite_reactor", "-", "cut", kind="recipe", rep="minecraft:tnt")
R("recipe:twilightforest:add_modifier_to_travellers_gear/*/auto_repair_modifier*", "-", "cut", kind="recipe", rep="Repair at the forge", notes="Needed an experience bottle (rule 8)")
R("recipe:twilightforest:material/raw_ironwood", 4, "recipe", kind="recipe", station="exile:forge", skill="smithing", notes="#c:raw_materials/iron")
R("recipe:twilightforest:mason_jar", 4, "recipe", kind="recipe", station="exile:workbench", notes="#c:glass_blocks/colorless")
LN = "Gear (vanilla and TF), XP bottles, potions, brewing stands, charms, uncrafting tables, ore magnets and ender chests removed; emeralds to coins; diamonds below Act 6 to coins"
for path, act in json.load(open("/tmp/claude-0/-home-user/8e631c1a-66c1-558e-bfdc-5ddcc23f8b21/scratchpad/tf/loot_changed.json")).items():
    R("loot:twilightforest:" + path, act, "loot", kind="loot", nm="", notes=LN)

with open(OUT, "w", newline="", encoding="utf-8") as f:
    w = csv.DictWriter(f, fieldnames=["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"])
    w.writeheader()
    w.writerows(rows)
print(len(rows), "rows")
