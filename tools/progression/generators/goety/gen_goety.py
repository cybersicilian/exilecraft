#!/usr/bin/env python3
"""The goety family: Goety - The Dark Arts 3.2.3, fitted as Summoning's necromancy (Acts 5-8).

    python3 tools/progression/generators/goety/gen_goety.py INDEX_DIR

INDEX_DIR holds index_jars.py output for the Goety jar (goety*.json). Writes docs/progression/ledger/goety.csv and,
under datapacks/exile-progression/data/goety/, the recipe removals, the loot rewrites, the structure placement by ring,
the jade biome tag and the switched-off natural spawns. The design is docs/progression/families/goety.md; the calls
that wait on Ian are in docs/progression/DESIGN-CALLS.md ("Goety"). Rerunning is safe: it rewrites the same files.

Goety's one verb here is necromancy: bind the dead (and a few beasts) as servants that persist, follow, guard and take
orders. Its other foci stay too (Ian, 2026-11-29: "Keep its spells too"): Goety is magic's fourth cast mode, a focus
in the Dark Wand, and each focus opens at its ritual's act. The lich form stays as a late reward with no bodily needs
(#669). Everything else belongs to another mod already and is cut: its gear (Tinkers), its accessories (Curios pool),
its brewing (Exile alchemy), its enchanting rituals (Apothic Enchanting), its locating rituals and teleport (maps and
the atlas), and its broom (flight waits for Act 9).
"""
import copy, csv, glob, json, os, re, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/goety.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
LEVEL = {3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55}
NS = "goety"
GOLD = "exile_commons:gold_coin"
SILVER = "exile_commons:silver_coin"
TINKERS = "Tinkers + Apotheosis (gear family)"
ACCESSORY = "Curios accessories (Artifacts and Exile Core's pool, docs/accessories.md)"
SPELLS = "Iron's named spells and Ars' glyphs (the Resonant Art, magic-roots.md)"
NECRO = "Necromancy opens with the blood school at Act 5: a dark altar ritual (Summoning)"
CRAFTED = "Goety's spells: a dark altar ritual"
ALTAR = "goety:dark_altar"

# --- the foci -------------------------------------------------------------------------------------------------
# Every focus stays (Ian's call, 2026-11-29). These raise, bind, call or command servants and train Summoning; the rest
# are Goety's spells and train Channeling. The list is read from the foci's names and the servant entities; what each
# one summons is checked at the #632 boot (#647).
SUMMON_FOCI = {
    "rotting": "zombie servants", "osseous": "skeleton servants", "spooky": "wraith servants", "vexing": "vex servants",
    "ghastly": "mini-ghast servants", "slimy": "slime servants", "hogging": "hoglin servants",
    "ministrous": "a stone ministrosity", "whispering": "whisperer servants", "watching": "watchling servants",
    "vanguard": "vanguard servants", "blackguard": "a blackguard", "troop": "a troop of servants",
    "sprightly": "sprites", "frostborn": "frost servants", "carrion": "carrion flies", "swarm": "an insect swarm",
    "hunting": "warg servants", "skull": "haunted skulls", "bouldering": "a stone servant", "guardian": "a guardian servant",
    "command": "orders your servants", "call": "calls your servants to you", "order": "sets your servants' stance",
    "empty": "the blank focus every focus is made from",
}
# Act per ritual craftType (where the altar must stand); necroturgy and the overworld types open at Act 5.
CRAFT_ACT = {"adept_nether": 5, "expert_nether": 7, "end": 8, "sky": 6, "storm": 6, "animation": 6, "sabbath": 7,
             "deep": 5, "frost": 5, "geoturgy": 5, "overgrown": 5, "necroturgy": 5, "magic": 5, "forge": 5,
             "divination": 5}

# --- what goes ------------------------------------------------------------------------------------------------
ARMOR = re.compile(r"_(helmet|chestplate|leggings|boots|helm|crown|robe|hat|turban|cape|sash)(_\w+)?$")
WEAPON = re.compile(r"(_sword|_axe|_pickaxe|_shovel|_hoe|scythe|_dagger|_blade|_hammer|_mace|_bow|_crossbow|_boline"
                    r"|_glove|^blade_of_ender|^stormlander|^magic_shield|^thrash_glove|^fell_blade|^frozen_blade)(_\w+)?$")
STAFF = re.compile(r"_staff$")
MOUNT_ARMOR = re.compile(r"_(ravager|trampler|wolf|warg|beast)_armor$|^(warg|black_beast)_\w+_armor$")
ACCESSORIES = re.compile(r"^(ring_of_\w+|\w+_amulet|\w+_necklace|\w+_charm(_\w+)?|\w+_belt|pendant_of_\w+"
                         r"|targeting_monocle|focus_pack)$")
BREWING = re.compile(r"(^|_)brew(_bag)?$|^(lingering|splash|gas)_brew$|^witches_brew$|_ladle$|^eternal_cauldron"
                     r"|^witch_cauldron$|^void_cauldron$|^end_mud_cauldron$|^end_mineral_cauldron$")
RENDER_ONLY = re.compile(r"_(inventory|model|pulling_\d|active|inactive|close|open)$|^jei_dummy/|^arca_compass/"
                         r"|^(empty|full|mid)_totem$|^(nameless_(cape|crown)|ominous_charm|flame_capture|esoteric_tesseract"
                         r"|transfer_scroll|taglock_jar|waystone|eternal_cauldron|soul_jar)_\w+$|^pedestal_dummy$")
OTHER_CUTS = {
    "haunted_broom": ("Flight waits for Act 9 (the Flügel Tiara; Exile Tinkers' wings)", "Flight"),
    "flying_ointment": ("Flight waits for Act 9 (the Flügel Tiara; Exile Tinkers' wings)", "Flight"),
    "arca_compass": ("Exile Wilderness maps and the atlas (#485, #520)", "Locates structures"),
    "dark_anvil": ("Tinkers repair at the forge", "Second repair route"),
    "chipped_dark_anvil": ("Tinkers repair at the forge", "Second repair route"),
    "damaged_dark_anvil": ("Tinkers repair at the forge", "Second repair route"),
    "soul_mender": ("Tinkers repair at the forge", "Repairs gear with soul energy: a second repair route"),
    "repair_putty": ("Tinkers repair at the forge", "Second repair route"),
    "treasure_pouch": ("loot tables and Lootr", "Random loot from nothing"),
    "void_spawner": ("Act 7 infinite sources (Mystical Agriculture, the Drygmy)", "A spawner block: hidden, structure only"),
    "black_book": ("the Ledger (Exile Core)", "Guide books are hidden (rule 4)"),
    "stash_urn": ("none: structure decor", "Its recipe packs nine emeralds into an urn (rule 8); kept in structures"),
    "aging_cream": ("none: the guardian conversion it fed is kept with a prismarine crystal", "Consumable for one conversion"),
}
HIDE_ONLY = {"void_spawner", "black_book", "stash_urn"}
VILLAGER_TAGS = ("goety:villagers", "goety:non_trader_villagers", "goety:wandering_traders")
CUT_RITUALS = {"goety:enchant": ("Apothic Enchanting (gear family)", "Enchanting rituals cost vanilla XP levels (rule 8)"),
               "goety:locate": ("Exile Wilderness maps and the atlas (#485, #520)", "Locates a structure"),
               "goety:teleport": ("Immersive Portals and the maps (#485)", "Teleport to a waystone")}
CUT_TYPES = {"goety:brewing": "Exile Core alchemy and the brewing family", "goety:cauldron": "Exile Core alchemy and the brewing family",
             "goety:cauldron_sus": "Exile Core alchemy and the brewing family"}
# Goety 3.2.3 still names 1.20 `forge:` tags, which NeoForge 21.1 leaves empty: every kept recipe is rewritten to
# the pack's `#c:` tags (rule 7). Paths not listed keep their name under `c:`.
FORGE_TO_C = {"cobblestone": "cobblestones", "cobblestone/mossy": "cobblestones/mossy", "glass": "glass_blocks",
              "gunpowder": "gunpowders", "ingots/brick": "bricks/normal", "leather": "leathers", "netherrack": "netherracks",
              "obsidian": "obsidians", "raw_meat": "foods/raw_meat", "sand": "sands", "sandstone": "sandstone/blocks",
              "slimeballs": "slime_balls", "stone": "stones", "string": "strings", "tools/bows": "tools/bow",
              "tools/fishing_rods": "tools/fishing_rod", "tools/tridents": "tools/trident",
              "storage_blocks/emerald": "storage_blocks/jade", "glass/magenta": "dyed/magenta"}
FORGE_TO_ITEM = {"gems/emerald": "goety:jade"}  # no emeralds (rule 8): jade is the soul gem
# Kept recipes that named a cut item: what they take instead.
SUBSTITUTE = {"goety:black_iron_helmet": "#c:ingots/iron", "goety:black_iron_chestplate": "#c:ingots/iron",
              "goety:black_iron_boots": "#c:ingots/iron", "goety:black_iron_leggings": "#c:ingots/iron",
              "minecraft:shield": "#c:ingots/iron", "minecraft:leather_helmet": "#c:leathers",
              "minecraft:redstone_lamp": "minecraft:glowstone", "goety:alarming_charm": "minecraft:echo_shard"}
LOOT_DROP = {"minecraft:experience_bottle", "minecraft:enchanted_book", "minecraft:potion", "minecraft:splash_potion",
             "minecraft:lingering_potion", "minecraft:totem_of_undying"}
VANILLA_GEAR = re.compile(r"^minecraft:(\w+_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots|horse_armor)"
                          r"|bow|crossbow|shield|trident|mace|fishing_rod|wolf_armor)$")

# --- bosses and their acts (side bosses beside the ladder; first-kill drops are the bosses family's #566) ---------
BOSSES = {
    "vizier": (5, "Illager raids and the Sorcerous Keep (Hardlands ring); level band 36-45", "boss"),
    "skull_lord": (5, "the Crypt's boss wing, Hardlands ring; level band 36-45", "boss"),
    "crone": (5, "the Blighted Shack's witch, Frontier taigas and swamps; level band 36-45", "boss"),
    "heresiarch": (6, "the Black Assembly, Hardlands ring; level band 45-55", "boss"),
    "apostle": (7, "the sabbath ritual at a dark altar in the Nether, lit with a Nether Star (after the Wither); level band 55-65", "boss"),
    "ender_keeper": (8, "the Final Terminal, outer End islands; level band 60-70", "boss"),
    "brood_mother": (3, "the Spider Den, Frontier ring (mini)", "boss"),
    "hostile_redstone_monstrosity": (6, "the Ominous Blacksmith, Hardlands mountains (mini)", "boss"),
    "obsidian_monolith": (5, "raised by the Vizier's waves (mini)", "boss"),
    "hurricane": (6, "the Wind Shrine, Hardlands and Outlands mountains (mini)", "boss"),
    "malghast": (5, "Nether wastes (mini)", "boss"),
    "wither_necromancer": (7, "Nether fortresses, after the Wither (elite)", "mob"),
}

# --- structures by ring (rings/overworld.json: frontier 3-4, hardlands 5-6, outlands 7-9) -------------------------
H_FOREST = ["minecraft:snowy_taiga", "terralith:siberian_taiga", "terralith:wintry_forest", "terralith:snowy_maple_forest",
            "terralith:siberian_grove", "minecraft:grove", "terralith:snowy_cherry_grove"]
H_PLAINS = ["minecraft:snowy_plains", "terralith:wintry_lowlands", "terralith:snowy_shield"]
H_SAVANNA = ["minecraft:windswept_savanna", "terralith:ashen_savanna", "terralith:fractured_savanna", "terralith:savanna_badlands",
             "terralith:savanna_slopes"]
H_DESERT = ["terralith:ancient_sands", "terralith:desert_spires", "terralith:desert_canyon", "terralith:gravel_desert",
            "terralith:sandstone_valley", "terralith:white_mesa", "terralith:bryce_canyon", "minecraft:eroded_badlands",
            "minecraft:wooded_badlands", "terralith:snowy_badlands"]
H_MOUNT = ["minecraft:frozen_peaks", "minecraft:snowy_slopes", "terralith:emerald_peaks", "terralith:painted_mountains",
           "terralith:scarlet_mountains", "terralith:windswept_spires", "terralith:frozen_cliffs", "terralith:basalt_cliffs"]
O_MOUNT = ["terralith:volcanic_peaks", "terralith:haze_mountain", "goety:windswept_peaks"]
F_TAIGA = ["minecraft:old_growth_spruce_taiga", "minecraft:old_growth_pine_taiga", "exile_wilderness:redwood_grove"]
F_SWAMP = ["minecraft:mangrove_swamp", "terralith:orchid_swamp"]
F_FOREST = F_TAIGA + ["terralith:sakura_grove", "terralith:amethyst_rainforest", "terralith:shield"]
STRUCTURES = {  # has_structure tag -> (act, biomes, where in words)
    "spider_den": (3, F_FOREST, "Frontier forests"),
    "mangrove_tower": (3, F_SWAMP, "Frontier swamps"),
    "blighted_shack": (3, F_TAIGA + F_SWAMP, "Frontier taigas and swamps"),
    "crypt": (5, H_FOREST + H_PLAINS, "Hardlands snowy forests and plains"),
    "graveyard": (5, H_FOREST + H_PLAINS + H_SAVANNA, "Hardlands forests, plains and savannas"),
    "dark_manor": (5, H_FOREST + H_PLAINS, "Hardlands snowy forests"),
    "sorcerous_keep": (5, H_FOREST + H_MOUNT, "Hardlands forests and mountains"),
    "royal_tribute": (5, H_FOREST + H_PLAINS + H_SAVANNA, "Hardlands forests, plains and savannas"),
    "buried_ritual": (5, H_DESERT, "Hardlands deserts and badlands"),
    "ominous_blacksmith": (6, H_MOUNT, "Hardlands mountains"),
    "black_assembly": (6, H_FOREST + H_PLAINS + H_SAVANNA + H_DESERT, "Hardlands, away from the snow line"),
    "wind_shrine": (6, H_MOUNT + O_MOUNT, "Hardlands and Outlands mountains"),
}
JADE_BIOMES = H_MOUNT + O_MOUNT  # jade is mined where necromancy opens


def load(index_dir):
    for p in glob.glob(os.path.join(index_dir, "*.json")):
        d = json.load(open(p, encoding="utf-8"))
        if any(m["id"] == NS for m in d.get("mods", [])):
            return d
    sys.exit("no goety index in " + index_dir)


def name_of(d, i):
    ns, p = i.split(":")
    return d["lang"].get(f"item.{ns}.{p}") or d["lang"].get(f"block.{ns}.{p}") or d["lang"].get(f"entity.{ns}.{p}") or ""


def row(item, name="", kind="item", act="5", gate=NECRO, station="", skill="", level="", change="keep", mech="none",
        rep="", notes=""):
    return {"mod": NS, "item": item, "name": name, "kind": kind, "act": str(act), "gate": gate, "station": station,
            "skill": skill, "level": str(level), "change": change, "mechanism": mech, "replaced_by": rep, "notes": notes}


def cut(item, name, kind, rep, notes, mech="datapack"):
    return row(item, name, kind, "-", "removed", change="cut", mech=mech, rep=rep, notes=notes)


def result_id(r):
    res = r.get("result") or {}
    if isinstance(res, str):
        return res
    return res.get("id") or res.get("item") or ""


def classify(d):
    """item path -> (change, replaced_by, notes) for every cut or hidden item; the rest stays."""
    out = {}
    for i in sorted(set(d["items"]) | set(d["blocks"])):
        p = i.split(":", 1)[1]
        if p.endswith("_spawn_egg"):
            continue
        if p.endswith("_focus"):
            continue
        if RENDER_ONLY.search(p):
            out[p] = ("hide", "", "Model or state variant, never an item in hand")
        elif p in OTHER_CUTS:
            rep, why = OTHER_CUTS[p]
            out[p] = ("hide" if p in HIDE_ONLY else "cut", rep, why)
        elif BREWING.search(p):
            out[p] = ("cut", "Exile Core alchemy and the brewing family", "Goety's witch brewing (one mod per job)")
        elif STAFF.search(p):
            out[p] = ("cut", "the Dark Wand (Goety's one caster) and Tinkers foci", "Staffs only discount soul costs and boost schools (rule 2)")
        elif MOUNT_ARMOR.search(p):
            out[p] = ("cut", "none: servants keep their own hide", "Tiered mount armour for servants: numbers only (rule 2)")
        elif ACCESSORIES.search(p):
            out[p] = ("cut", ACCESSORY, "Accessories are ours")
        elif ARMOR.search(p) or WEAPON.search(p) or p in ("graverobber_shovel", "eerie_pickaxe", "wicked_boline",
                                                           "hungry_dagger", "fanged_dagger", "great_hammer", "scythe",
                                                           "dark_metal_scythe", "death_scythe", "rampaging_axe",
                                                           "philosophers_mace", "hunters_bow", "revolver_crossbow",
                                                           "bonehead_hammer"):
            out[p] = ("cut", TINKERS, "All gear is Tinkers (rule 6); its metal goes to the gear family's material list")
    return out


def act_of_block(p):
    if p.startswith(("chorus", "corrupt", "end_", "void", "purpur", "grassy_purpur", "soiled_purpur", "dirty_end",
                     "soiled_end", "grown_end", "grassy_end", "mixed_end", "muddy_smooth_end", "top_", "bottom_",
                     "trapped_chorus", "trapped_corrupt", "tall_end", "dirty_cobbled_end", "soiled_cobbled_end",
                     "grassy_cobbled_end", "cobbled_end", "grassy_smooth_end", "soiled_chorus")) or "end_" in p:
        return 8
    if p.startswith(("sculk_", "shriek_")):
        return 6
    if "nether" in p or p.startswith(("blackstone_", "blazing_")):
        return 4
    if p.startswith(("spider_", "marsh_", "trapped_marsh", "mangrove")):
        return 3
    return 5


def ledger_rows(d, cuts):
    rows = [row(f"{NS}:*", "Goety blocks and items (anything not listed)", "block", 5,
                "Hardlands structures and the dark altar (Acts 5-6); masonry and carpentry pieces at their benches",
                notes="catch-all")]
    rows.append(row(f"{NS}:*_spawn_egg", "Spawn eggs", "item", 5, "Creative only", change="hide"))
    for p in ("chorus_*", "corrupt_*", "end_*", "void_*", "*_end_*"):
        rows.append(row(f"{NS}:{p}", "End palettes and growths", "block", 8, "The End (Act 8): the Final Terminal and outer islands",
                        "exile:masonry_table", "construction", 55, notes="decor"))
    for wood in ("haunted", "rotten", "marsh", "pine", "windswept", "steep"):
        act = 3 if wood == "marsh" else 5
        rows.append(row(f"{NS}:*{wood}_*", f"{wood.title()} wood set", "block", act,
                        "Goety's trees in their structures and the Windswept Peaks; pieces at the carpentry bench",
                        "exile:carpentry_bench", "construction", LEVEL[act], notes="Wood rule: Every Compat completes the set"))
    for stone in ("ominous_stone", "crypt_stone", "shade_", "siltstone", "highrock", "marble", "crag"):
        rows.append(row(f"{NS}:*{stone}*", f"{stone.strip('_').replace('_', ' ').title()} palette", "block", 5,
                        "Hardlands structures; pieces at the masonry table", "exile:masonry_table", "construction", 30,
                        notes="Building stone only (material-roles)"))
    rows.append(row(f"{NS}:sculk_*", "Sculk converter, devourer, grower and relay", "block", 6,
                    "Echo-bearing: after the Warden (Act 6)", ALTAR, "summoning", 38, change="gate", mech="none",
                    notes="Spread and feed sculk for the necromancer; check against Deeper Darker at #632"))
    rows.append(row(f"{NS}:jade_ore", "Jade Ore", "block", 5, "Hardlands and Outlands mountains, y 64 and up",
                    change="worldgen", mech="datapack", notes="#goety:has_jade replaced with the ring's mountains"))
    rows.append(row(f"{NS}:jade", "Jade", "item", 5, "Mined in the Hardlands mountains", change="recipe", mech="datapack",
                    notes="Material role: the soul gem. It takes emerald's place in Goety's recipes (rule 8, material-roles)"))
    rows.append(row(f"{NS}:dark_altar*", "Dark Altar", "block", 5, NECRO, ALTAR, "summoning", 30, change="hook", mech="none",
                    rep="#646", notes="Goety's ritual station: summon, bind and convert rituals stay; its crafting rituals move to Ars' apparatus (hook)"))
    rows.append(row(f"{NS}:pedestal*", "Ritual pedestals", "block", 5, NECRO, ALTAR, "summoning", 30))
    rows.append(row(f"{NS}:totem_of_souls", "Totem of Souls", "item", 5, NECRO, ALTAR, "summoning", 30, change="hook",
                    rep="#645", notes="Soul energy becomes Resonance through the bridge; until then the totem is its stand-in"))
    rows.append(row(f"{NS}:soul_absorber", "Soul Absorber", "block", 5, NECRO, change="hook", rep="#645",
                    notes="Fills soul energy from ectoplasm: after the bridge it is cut (Draw has three sources)"))
    rows.append(row(f"{NS}:dark_wand", "Dark Wand", "item", 5, NECRO, ALTAR, "summoning", 30,
                    notes="The necromancer's one caster: holds a focus (Iron's foci fight, Ars' wands compose, this binds)"))
    rows.append(row(f"{NS}:focus_bag", "Focus Bag", "item", 5, NECRO, notes="Carries foci"))
    makers = {result_id(r): r.get("craftType") for r in d["recipes"].values() if isinstance(r, dict)}
    for i in sorted(x for x in d["items"] if x.endswith("_focus")):
        f = i.split(":", 1)[1][:-6]
        act = CRAFT_ACT.get(makers.get(i), 5)
        if f in SUMMON_FOCI:
            rows.append(row(i, name_of(d, i), "item", act, NECRO, ALTAR, "summoning", LEVEL[act],
                            notes=f"Necromancy: {SUMMON_FOCI[f]}. Trains Summoning (hook #99)"))
        elif f == "flying":
            rows.append(row(i, name_of(d, i), "item", 9, "Flight waits for Act 9; its ritual takes an elytra", ALTAR,
                            "channeling", 65, change="gate", mech="datapack", notes="Goety spell; its ritual takes a prometheum ingot (Act 9) in place of one shulker shell"))
        else:
            rows.append(row(i, name_of(d, i), "item", act, f"A dark altar ritual ({makers.get(i) or 'crafted'})", ALTAR,
                            "channeling", LEVEL[act], notes="Goety spell: the fourth cast mode, a focus in the Dark Wand. Trains Channeling (hook #99)"))
    rows.append(row(f"{NS}:undeath_potion", "Potion of Transformation (the lich form)", "item", 8,
                    "A necroturgy ritual: End Crystal, Totem of Undying, enchanted golden apple, echo shard", ALTAR,
                    "summoning", 55, change="hook", rep="#669",
                    notes="A lich has no bodily needs and its multiplier comes from the home alone (Ian, 2026-11-29)"))
    for p, (change, rep, why) in sorted(cuts.items()):
        i = f"{NS}:{p}"
        kind = "block" if i in d["blocks"] else "item"
        if change == "hide":
            rows.append(row(i, name_of(d, i), kind, 5, "not offered", change="hide", rep=rep, notes=why))
        else:
            rows.append(cut(i, name_of(d, i), kind, rep, why))
    for m, (act, gate, kind) in sorted(BOSSES.items()):
        rows.append(row(f"mob:{NS}:{m}", name_of(d, f"{NS}:{m}"), kind, act, gate, change="loot", mech="datapack",
                        notes="drops: no gear; coins by act; first-kill core is the bosses family's (#566)"))
    rows.append(row(f"mob:{NS}:*_servant", "Servants", "mob", 5, NECRO, ALTAR, "summoning", 30, change="retag", mech="datapack",
                    notes="#exile_command:commandable, so the Command Post orders them too"))
    rows.append(row(f"mob:{NS}:*", "Goety's hostile mobs", "mob", 5, "In their structures only: natural spawns off",
                    change="worldgen", mech="datapack", notes="neoforge:none on goety:mob_spawns (the Necromancer precedent)"))
    for s, (act, _, where) in sorted(STRUCTURES.items()):
        rows.append(row(f"structure:{NS}:{s}", s.replace("_", " ").title(), "structure", act, where,
                        change="worldgen", mech="datapack", notes="has_structure tag replaced with the ring's biomes; #569 tour"))
    rows.append(row(f"structure:{NS}:final_terminal", "Final Terminal", "structure", 8, "End highlands", change="keep"))
    for t, (rep, why) in CUT_RITUALS.items():
        rows.append(row(f"recipe:{NS}:*", f"{t} rituals", "recipe", "-", "removed", change="cut", mech="datapack",
                        rep=rep, notes=why))
    for t, rep in CUT_TYPES.items():
        rows.append(row(f"recipe:{NS}:*", f"{t} recipes", "recipe", "-", "removed", change="cut", mech="datapack", rep=rep,
                        notes="Recipe type cut"))
    rows.append(row(f"recipe:{NS}:convert_villager*", "Villager and trader conversions", "recipe", "-", "removed",
                    change="cut", mech="datapack", rep="none: villagers are townsfolk (Exile Commons)",
                    notes="A ritual must never turn a townsperson into a servant"))
    rows.append(row(f"recipe:{NS}:summon_apostle*", "The sabbath (summon the Apostle)", "recipe", 7, BOSSES["apostle"][1],
                    ALTAR, change="recipe", mech="datapack", notes="Lit with a Nether Star instead of a netherite ingot"))
    rows.append(row(f"recipe:{NS}:summon_storm", "Storm ritual", "recipe", "-", "removed", change="cut", mech="datapack",
                    rep="the weather mod (Weather, Storms & Tornadoes)", notes="Weather has one owner"))
    return rows


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def recipes(d, cuts):
    """Removes every recipe that makes a cut item or is of a cut ritual or type; rewrites the emerald and Apostle ones."""
    cut_ids = {f"{NS}:{p}" for p, (c, _, _) in cuts.items()}
    removed, rewritten = [], []
    for rid, r in sorted(d["recipes"].items()):
        if not rid.startswith(NS + ":") or not isinstance(r, dict):
            continue
        path = os.path.join(DP, NS, "recipe", rid.split(":", 1)[1] + ".json")
        t, rt = r.get("type"), r.get("ritual_type")
        conv = r.get("entity_to_convert") or {}
        drop = (result_id(r) in cut_ids or result_id(r) in ("patchouli:guide_book", "minecraft:emerald", "goety:big_end_basalt_bricks") or t in CUT_TYPES or rt in CUT_RITUALS
                or conv.get("tag") in VILLAGER_TAGS or rid in ("goety:summon_storm", "goety:convert_cow_to_mooshroom",
                                                                 "goety:convert_pig_to_hoglin"))
        if drop:
            write(path, OFF)
            removed.append(rid)
            continue
        new = retag(r, cut_ids)
        if rid.startswith("goety:summon_apostle"):
            new = copy.deepcopy(new or r)
            new["activation_item"] = {"item": "minecraft:nether_star"}
        if rid == "goety:focus/flying_focus":  # flight waits for Act 9: one shulker shell becomes prometheum
            new = copy.deepcopy(new or r)
            ings = new["ingredients"]
            k = next(n for n, x in enumerate(ings) if x.get("item") == "minecraft:shulker_shell")
            ings[k] = {"tag": "c:ingots/prometheum"}
        if rid == "goety:convert_guardian_to_elder_guardian":
            new = copy.deepcopy(new or r)
            new["activation_item"] = {"item": "minecraft:prismarine_crystals"}
        if new is not None:
            write(path, new)
            rewritten.append(rid)
    return removed, rewritten


def retag(r, cut_ids):
    """The recipe with forge: tags, emeralds and cut ingredients replaced, or None when nothing changed."""
    changed = False

    def ing(v):
        nonlocal changed
        if isinstance(v, list):
            return [ing(x) for x in v]
        if not isinstance(v, dict):
            return v
        v = {k: ing(x) for k, x in v.items()}
        t, i = v.get("tag"), v.get("item") or v.get("id")
        if isinstance(t, str) and t.startswith("forge:"):
            path = t[6:]
            changed = True
            if path in FORGE_TO_ITEM:
                return {"item": FORGE_TO_ITEM[path]}
            v["tag"] = "c:" + FORGE_TO_C.get(path, path)
        if isinstance(i, str):
            sub = SUBSTITUTE.get(i) or ("goety:empty_focus" if i.endswith("_focus") and i in cut_ids else None)
            if i in ("minecraft:emerald", "minecraft:emerald_block"):
                sub = "goety:jade" if i == "minecraft:emerald" else "goety:jade_block"
            if sub:
                changed = True
                key = "item" if "item" in v else "id"
                v.pop(key)
                v.update({"tag": sub[1:]} if sub.startswith("#") else {key: sub})
        return v

    new = {k: (x if k in ("result", "type", "ritual_type") else ing(x)) for k, x in r.items()}
    for key in ("entity_to_convert", "entity_to_sacrifice"):  # entity tags: forge:cows -> c:cows
        e = new.get(key)
        if isinstance(e, dict) and isinstance(e.get("tag"), str) and e["tag"].startswith("forge:"):
            e["tag"] = "c:" + e["tag"][6:]
            changed = True
    if "conditions" in new:  # 1.20's key, ignored by 1.21: carried over as neoforge:conditions
        new["neoforge:conditions"] = json.loads(json.dumps(new.pop("conditions")).replace('"forge:', '"neoforge:'))
        changed = True
    return new if changed else None


def fix_entries(entries, cut_ids, log):
    out = []
    for e in entries:
        if not isinstance(e, dict):
            out.append(e)
            continue
        e = dict(e)
        if "children" in e:
            e["children"] = fix_entries(e["children"], cut_ids, log)
            if not e["children"]:
                continue
        n = e.get("name")
        if e.get("type") == "minecraft:item" and isinstance(n, str):
            if n in cut_ids or VANILLA_GEAR.match(n) or n in LOOT_DROP:
                log.append("-" + n)
                continue
            if n in ("minecraft:emerald", "minecraft:diamond"):
                log.append(f"{n}>{SILVER}")
                e["name"] = SILVER
            if n == "minecraft:emerald_block":
                log.append(f"{n}>{GOLD}")
                e["name"] = GOLD
        fns = [f for f in e.get("functions", []) if not (isinstance(f, dict) and f.get("function") in
                                                          ("minecraft:enchant_randomly", "minecraft:enchant_with_levels"))]
        if len(fns) != len(e.get("functions", [])):
            e["functions"] = fns
            log.append("-enchant")
        out.append(e)
    return out


def loot(d, cuts):
    cut_ids = {f"{NS}:{p}" for p, (c, _, _) in cuts.items()}
    changed = {}
    for tid, t in sorted(d["loot_tables"].items()):
        if not tid.startswith(NS + ":") or not isinstance(t, dict) or tid.split(":", 1)[1].startswith("blocks/"):
            continue
        log, new = [], copy.deepcopy(t)
        pools = []
        for p in new.get("pools", []):
            p = dict(p)
            p["entries"] = fix_entries(p.get("entries", []), cut_ids, log)
            if p["entries"]:
                pools.append(p)
        new["pools"] = pools
        if log:
            write(os.path.join(DP, NS, "loot_table", tid.split(":", 1)[1] + ".json"), new)
            changed[tid] = sorted(set(log))
    return changed


def biome_list(ids):
    return [i if i.startswith("minecraft:") else {"id": i, "required": False} for i in ids]


def world():
    for s, (_, biomes, _) in STRUCTURES.items():
        write(os.path.join(DP, NS, "tags/worldgen/biome/has_structure", s + ".json"),
              {"replace": True, "values": biome_list(biomes)})
    write(os.path.join(DP, NS, "tags/worldgen/biome/has_jade.json"), {"replace": True, "values": biome_list(JADE_BIOMES)})
    for loader in ("neoforge", "forge"):
        write(os.path.join(DP, NS, loader, "biome_modifier/mob_spawns.json"), {"type": "neoforge:none"})
    write(os.path.join(DP, "exile_command/tags/entity_type/commandable.json"), {"replace": False, "values": [
        {"id": "#goety:servants", "required": False}]})


def main(argv):
    d = load(argv[0])
    cuts = classify(d)
    rows = ledger_rows(d, cuts)
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=COLS)
        w.writeheader()
        w.writerows(rows)
    removed, rewritten = recipes(d, cuts)
    changed = loot(d, cuts)
    world()
    print(f"{len(rows)} ledger rows, {len(cuts)} items cut or hidden, {len(removed)} recipes removed, "
          f"{len(rewritten)} rewritten, {len(changed)} loot tables cleaned")


if __name__ == "__main__":
    main(sys.argv[1:])
