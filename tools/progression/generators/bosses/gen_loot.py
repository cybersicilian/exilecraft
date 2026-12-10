#!/usr/bin/env python3
# NOTE (2026-11-29): L_Ender's Cataclysm left the pack. This generator still emits its rows; do not rerun it
# until the boss-ladder rework replaces them. bosses.csv is now edited directly.
# Its rules (rewrite_table, Ctx, SIG, CUSTOM) are shared: tools/progression/structure_loot.py rebuilds every
# structure's chest loot with them, by ring and dimension, and is the one writer of those tables.
"""Bosses family: write act-appropriate loot table overrides, recipe removals and rewrites, and biome tags into
datapacks/exile-progression. Run from anywhere; writes into the repo. Re-runnable (overwrites its own files)."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. Cataclysm left the pack; it no longer runs.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/bosses/gen_loot.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, os, re, fnmatch, copy, sys
import coin_worth  # noqa: E402  (money by worth; an emerald is 100 copper)
import part_loot  # noqa: E402  (casts roll parts of the act's materials, #2947)

REPO = _REPO
DP = os.path.join(REPO, "datapacks/exile-progression/data")
IDX = _IDX
JARS = {
    "cataclysm": "L_Ender_s_Cataclysm_1.21.1-3.33.json",
    "mowziesmobs": "mowziesmobs-1.21.1-1.8.2.json",
    "incendium": "Incendium_1.21.x_v5.4.4.json",
    "betterdungeons": "YungsBetterDungeons-1.21.1-NeoForge-5.1.4.json",
    "betterdeserttemples": "YungsBetterDesertTemples-1.21.1-NeoForge-4.1.5.json",
    "betterjungletemples": "YungsBetterJungleTemples-1.21.1-NeoForge-3.1.2.json",
    "betterfortresses": "YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.json",
    "betteroceanmonuments": "YungsBetterOceanMonuments-1.21.1-NeoForge-4.1.2.json",
    "betterstrongholds": "YungsBetterStrongholds-1.21.1-NeoForge-5.1.3.json",
    "betterwitchhuts": "YungsBetterWitchHuts-1.21.1-NeoForge-4.1.1.json",
    "yungsextras": "YungsExtras-1.21.1-NeoForge-5.1.1.json",
    "create_ltab": "create_ltab-4.1.1.json",
    "lootr": "lootr-neoforge-1.21.1-1.11.38.127.json",
}
written = {"loot": [], "recipe_off": [], "recipe_new": [], "tags": []}
report = {}

def W(path, obj):
    full = os.path.join(DP, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")

# ---------------------------------------------------------------- acts of things
COIN = {0: "copper", 1: "copper", 2: "silver", 3: "silver", 4: "silver", 5: "gold", 6: "gold", 7: "gold"}
def coin(act):
    return "exile_commons:%s_coin" % COIN[act] if act in COIN else "exile_commons:diamond_bead"

def T(tag): return ("tag", tag)
def I(item): return ("item", item)
# the act's signature materials: what replaces cut gear and out-of-act materials in a table of that act
SIG = {
    0: [T("c:ingots/copper"), I("create:andesite_alloy"), T("c:nuggets/copper")],
    1: [T("c:ingots/iron"), T("c:ingots/zinc"), T("c:ingots/tin"), T("c:ingots/brass")],
    2: [T("c:ingots/gold"), T("c:ingots/lead"), T("c:ingots/silver"), T("c:ingots/rose_gold")],
    3: [T("c:ingots/bronze"), T("c:ingots/electrum"), T("c:gems/lapis"), T("c:ingots/amethyst_bronze")],
    4: [T("c:ingots/steel"), I("minecraft:obsidian"), T("c:rods/blaze"), T("c:nuggets/steel")],
    5: [T("c:ingots/cobalt"), I("minecraft:netherite_scrap"), T("c:ingots/steel"), T("c:nuggets/cobalt")],
    6: [T("c:gems/diamond"), I("minecraft:echo_shard"), T("c:ingots/cobalt"), T("c:ingots/manyullyn")],
    7: [T("c:ingots/nickel"), T("c:gems/certus_quartz"), T("c:gems/diamond"), T("c:ingots/hepatizon")],
    8: [T("c:ingots/platinum"), I("minecraft:shulker_shell"), I("minecraft:ender_pearl"), I("minecraft:chorus_fruit")],
}

ACT = {}
def setact(a, *ids):
    for i in ids: ACT[i] = a
setact(1, *"iron_ingot iron_nugget raw_iron iron_block raw_iron_block iron_ore deepslate_iron_ore redstone redstone_block redstone_torch repeater comparator redstone_lamp chain iron_bars lantern soul_lantern rail powered_rail detector_rail activator_rail minecart chest_minecart saddle name_tag lead compass clock map filled_map glass_bottle slime_ball slime_block bucket water_bucket cauldron tripwire_hook anvil chipped_anvil damaged_anvil bell light_weighted_pressure_plate heavy_weighted_pressure_plate observer piston dispenser dropper jukebox note_block hopper".split())
setact(2, *"gold_ingot gold_nugget raw_gold gold_block raw_gold_block gold_ore deepslate_gold_ore nether_gold_ore golden_apple golden_carrot glistering_melon_slice amethyst_shard amethyst_cluster amethyst_block spyglass ender_pearl".split())
setact(3, *"lapis_lazuli lapis_block deepslate_lapis_ore lapis_ore prismarine_shard prismarine_crystals prismarine prismarine_bricks dark_prismarine sea_lantern nautilus_shell heart_of_the_sea turtle_scute sponge wet_sponge".split())
setact(4, *"obsidian crying_obsidian quartz quartz_block smooth_quartz chiseled_quartz_block nether_quartz_ore blaze_rod blaze_powder magma_cream ghast_tear glowstone glowstone_dust nether_wart nether_brick nether_bricks red_nether_bricks soul_sand soul_soil gilded_blackstone fire_charge lava_bucket magma_block ender_eye experience_bottle".split())
setact(5, *"ancient_debris netherite_scrap netherite_ingot netherite_block wither_skeleton_skull".split())
setact(6, *"diamond diamond_block diamond_ore deepslate_diamond_ore echo_shard sculk sculk_catalyst".split())
setact(7, *"nether_star enchanted_golden_apple wither_rose".split())
setact(8, *"shulker_shell chorus_fruit end_stone end_crystal dragon_breath elytra purpur_block".split())
CUT_ITEMS = set("experience_bottle".split())  # no vanilla XP (rule 8)
# Guide books are hidden and kept out of loot (rule 4: the Ledger replaces them; ledger rows say "hide").
GUIDE_BOOKS = set("""alexscaves:cave_book alexscaves:cave_codex aether:book_of_lore legendary_monsters:guide_book
mobs_of_mythology:mythical_guide_book tconstruct:encyclopedia tconstruct:materials_and_you tconstruct:puny_smelting
tconstruct:mighty_smelting tconstruct:fantastic_foundry tconstruct:tinkers_gadgetry apotheosis:book
parcool:parcool_guide ae2:guide""".split())
EMERALD = {"emerald", "emerald_block", "emerald_ore", "deepslate_emerald_ore"}  # coins at 100 copper an emerald (coin_worth)

VANILLA_GEAR_RE = re.compile(r"^(wooden|stone|iron|golden|diamond|netherite|leather|chainmail|turtle)_(sword|axe|pickaxe|shovel|hoe|helmet|chestplate|leggings|boots|horse_armor)$")
VANILLA_GEAR = {"fishing_rod", "bow", "crossbow", "trident", "shield", "mace", "elytra", "netherite_upgrade_smithing_template", "turtle_helmet", "wolf_armor",
                "arrow", "spectral_arrow", "tipped_arrow"}  # vanilla arrows are hidden: Tinkers arrows replace them (vanilla ledger)
CATA_GEAR = set("""ancient_spear astrape athame azure_sea_shield black_steel_axe black_steel_hoe black_steel_pickaxe black_steel_shovel
black_steel_sword black_steel_targe bloom_stone_pauldrons bone_reptile_chestplate bone_reptile_helmet brontes bulwark_of_the_flame ceraunus
coral_bardiche coral_spear cursed_bow cursium_boots cursium_chestplate cursium_helmet cursium_leggings cursium_upgrade_smithing_template
emp final_fractal gauntlet_of_bulwark gauntlet_of_guard gauntlet_of_maelstrom ignitium_boots ignitium_chestplate ignitium_elytra_chestplate
ignitium_helmet ignitium_leggings ignitium_upgrade_smithing_template infernal_forge khopesh laser_gatling meat_shredder monstrous_helm
soul_render sturdy_boots the_annihilator the_immolator the_incinerator tidal_claws void_assault_shoulder_weapon void_core void_forge
wither_assault_shoulder_weapon wrath_of_the_desert zweiender""".split())
MOWZIE_GEAR = set("""blowgun dart earthrend_gauntlet geomancer_beads geomancer_belt geomancer_robe geomancer_sandals ice_crystal naga_fang_dagger
sand_rake sculptor_staff sol_visage spear umvuthana_mask umvuthana_mask_bliss umvuthana_mask_faith umvuthana_mask_fear umvuthana_mask_fury
umvuthana_mask_misery umvuthana_mask_rage wrought_axe wrought_helmet""".split())
MERGE = {  # cut-mod materials folded into the one pack material (materials family tags them for Almost Unified)
    "cataclysm:black_steel_ingot": T("c:ingots/steel"), "cataclysm:black_steel_nugget": T("c:nuggets/steel"),
    "cataclysm:black_steel_block": T("c:storage_blocks/steel"),
    "cataclysm:ancient_metal_ingot": T("c:ingots/bronze"), "cataclysm:ancient_metal_nugget": T("c:nuggets/bronze"),
    "cataclysm:ancient_metal_block": T("c:storage_blocks/bronze"),
}
GEAR_TAGS = {"incendium:tools", "incendium:tools_armor", "incendium:armor", "incendium:gold_unstackable",
             "terralith:spire/common_tools", "terralith:spire/junk_tools", "terralith:spire/rare_tools", "terralith:spire/leather_armor"}
TAG_ACT = {"incendium:gold_stackable": 2, "incendium:iron_stackable": 2, "incendium:brewing_ingredients": 4,
           "incendium:blackstone_blocks": 4, "minecraft:non_flammable_wood": 4, "minecraft:creeper_drop_music_discs": 0,
           "minecraft:candles": 0, "terralith:spire/diamond": 6}

def norm(n):
    return n if ":" in n else "minecraft:" + n

def is_gear(i):
    ns, p = i.split(":", 1)
    if ns == "minecraft":
        return bool(VANILLA_GEAR_RE.match(p)) or p in VANILLA_GEAR or p.endswith("_armor_trim_smithing_template")
    if ns == "cataclysm": return p in CATA_GEAR
    if ns == "mowziesmobs": return p in MOWZIE_GEAR
    return False

# The progression ledger as Exile Core ships it (item id -> (act, change)); empty unless a tool calls load_ledger().
# When loaded it decides an item's act and whether it is cut, ahead of the hand lists above.
LEDGER = {}

def load_ledger(progression_dir):
    import glob as _glob
    for f in sorted(_glob.glob(os.path.join(progression_dir, "*.json"))):
        for e in json.load(open(f)).get("entries", []):
            if isinstance(e.get("act"), int):
                LEDGER[e["id"]] = (e["act"], e.get("change", "keep"))
    load_merges(os.path.join(REPO, "docs", "progression", "ledger"))
    return LEDGER

# Ledger merges a table rolls the owner for (item id -> owner id), read from the ledger CSVs by load_merges(). Only the
# mods in LOOT_MERGE_MODS: a merge into a different grade (Sophisticated Backpacks' gold backpack into the diamond one)
# would change a chest's worth, so a mod joins the list once its merges are checked as loot. The owner then meets the
# same rules as any item (cut, later act). Terra Curio's duplicates of Artifacts and Tide (#1298). Checked as loot
# (#1304): Kaleidoscope Cookery's and Wok and Bowl's crops go to the Farmer's Delight / Expanded Delight / Farm and
# Charm crop of the same act (0); Eternal Nether's warped ender pearl (Act 5) to the ender pearl (Act 1). Minecraft's
# one item merge, the cauldron, goes to exile_core:cauldron, Act 1 like it (its ledger row, #1309). Fish of Thieves'
# mango goes to Fruits Delight's, Act 0 like it (#1314).
# Left off: sophisticatedbackpacks (copper -> iron backpack, Act 4; gold -> diamond, Act 7: a grade up in the outer
# rings); immersiveengineering, neovitae, superbwarfare (their owners are c: tags, which
# Almost Unified's loot_unification already applies, and a tag owner would skip the later-act rule).
# Goety (#1626): its pine goes to Meadow's (Act 5 to Act 0, the same wood), its cut end stones to Stoneworks' and its
# steels to the cursed ingot at their own acts, cobbled dirt and the gold trapdoor to an earlier act: no grade up.
LOOT_MERGE_MODS = {"terra_curio", "kaleidoscope_cookery", "wok_and_bowl", "eternalnether", "minecraft", "fishofthieves",
                   "goety"}
LEDGER_MERGE = {}
ITEM_ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+")

def load_merges(ledger_dir):
    import csv, glob as _glob
    for f in sorted(_glob.glob(os.path.join(ledger_dir, "*.csv"))):
        for r in csv.DictReader(open(f, newline="", encoding="utf-8")):
            owner = (r.get("replaced_by") or "").strip()
            if r.get("change") == "merge" and r.get("mod") in LOOT_MERGE_MODS and ITEM_ID.fullmatch(owner):
                LEDGER_MERGE[r["item"]] = owner
    return LEDGER_MERGE

def is_cut(i):
    return LEDGER.get(i, (0, ""))[1] == "cut"

def act_of(i):
    if i in LEDGER:
        return LEDGER[i][0]
    ns, p = i.split(":", 1)
    if ns == "minecraft":
        return ACT.get(p, 0)
    return MOD_ACT.get(i, 0)

MOD_ACT = {}
for p in "ignitium_ingot ignitium_block blazing_grips dying_ember burning_ashes".split(): MOD_ACT["cataclysm:" + p] = 6
for p in "witherite_ingot witherite_block lava_power_cell".split(): MOD_ACT["cataclysm:" + p] = 7
MOD_ACT["cataclysm:lava_power_cell"] = 5
for p in "cursium_ingot cursium_block monstrous_horn sandstorm_in_a_bottle remnant_skull strange_key necklace_of_the_desert unbreakable_skull vitality_ankh ring_of_grudged berserker_soul_amulet chain_of_soul_binding netherite_effigy".split(): MOD_ACT["cataclysm:" + p] = 5
for p in "lacrima essence_of_the_storm crystallized_coral crystallized_coral_fragments coral_chunk chitin_claw".split(): MOD_ACT["cataclysm:" + p] = 6
for p in "enderite_ingot enderite_block void_shard void_jaw abyssal_egg".split(): MOD_ACT["cataclysm:" + p] = 8
for p in "amethyst_crab_meat amethyst_crab_shell".split(): MOD_ACT["cataclysm:" + p] = 2
for p in "zinc_ingot zinc_nugget brass_ingot brass_nugget brass_block iron_sheet empty_blaze_burner".split(): MOD_ACT["create:" + p] = 1
for p in "rose_quartz polished_rose_quartz golden_sheet".split(): MOD_ACT["create:" + p] = 2

# ---------------------------------------------------------------- entry rewriting
def sig_entry(act, weight, k, count=None, src=None):
    kind, val = SIG[min(act, 8)][k % len(SIG[min(act, 8)])]
    return mk(kind, val, weight, count)

def mk(kind, val, weight=None, count=None):
    if kind == "tag":
        e = {"type": "minecraft:tag", "name": val, "expand": True}
    else:
        e = {"type": "minecraft:item", "name": val}
    if weight is not None: e["weight"] = weight
    if count:
        lo, hi = count
        e["functions"] = [{"function": "minecraft:set_count", "count": lo if lo == hi else {"type": "minecraft:uniform", "min": lo, "max": hi}}]
    return e

def count_of(e):
    for f in e.get("functions", []):
        if f.get("function", "").endswith("set_count"):
            c = f.get("count")
            if isinstance(c, (int, float)): return (int(c), int(c))
            if isinstance(c, dict) and "min" in c:
                try: return (int(c["min"]), int(c["max"]))
                except Exception: return (1, 2)
    return None

class Ctx:
    def __init__(s, act, table): s.act, s.table, s.k, s.changes = act, table, 0, []

def rewrite_entry(e, ctx):
    t = e.get("type", "").replace("minecraft:", "")
    w = e.get("weight")
    if t in ("alternatives", "group", "sequence"):
        e["children"] = [rewrite_entry(c, ctx) for c in e.get("children", [])]
        return e
    if t == "loot_table":
        v = e.get("value")
        if isinstance(v, dict):
            e["value"] = rewrite_table(v, ctx)
        return e
    if t == "tag":
        name = e["name"].lstrip("#")
        if name in GEAR_TAGS:
            ctx.k += 1; ctx.changes.append("gear tag " + name)
            return sig_entry(ctx.act, w, ctx.k, (1, 2))
        ta = TAG_ACT.get(name, 0)
        if ta > ctx.act:
            ctx.k += 1; ctx.changes.append("late tag " + name)
            return sig_entry(ctx.act, w, ctx.k, count_of(e))
        return e
    if t != "item":
        return e
    for f in e.get("functions", []):  # a container's contents (set_contents: bundles, shulker boxes) follow the rules too
        if isinstance(f.get("entries"), list):
            f["entries"] = [rewrite_entry(x, ctx) for x in f["entries"]]
    i = norm(e["name"]); e["name"] = i
    ns, p = i.split(":", 1)
    c = count_of(e)
    if i in MERGE:
        kind, val = MERGE[i]; ctx.changes.append("merge " + i)
        return mk(kind, val, w, c)
    if i in LEDGER_MERGE:  # the owner takes the slot, then meets the rules below like any item
        ctx.changes.append("merge " + i)
        i = e["name"] = LEDGER_MERGE[i]
        ns, p = i.split(":", 1)
    if is_gear(i):
        ctx.k += 1; ctx.changes.append("gear " + i)
        return sig_entry(ctx.act, w, ctx.k, (1, 2))
    made = part_loot.with_part(e, ctx.act)  # a part cast rolls that part in one of the act's materials (#2947)
    if made is not e and act_of(made["name"]) <= ctx.act:
        ctx.changes.append("cast->part " + i)
        return made
    if ns == "minecraft" and p in EMERALD:
        ctx.changes.append("emerald->coin")  # what a merchant pays, at every act (Ian, 2026-12-01)
        lo, hi = c or (1, 1)
        return coin_worth.money(lo * coin_worth.EMERALDS[i], hi * coin_worth.EMERALDS[i], w)
    if (ns == "minecraft" and p in CUT_ITEMS) or i in GUIDE_BOOKS:
        ctx.changes.append("cut " + i)
        return {"type": "minecraft:empty", **({"weight": w} if w is not None else {})}
    if p.endswith("_spawn_egg") or i in ("minecraft:jigsaw", "minecraft:command_block", "minecraft:structure_block"):
        ctx.changes.append("technical " + i)
        return {"type": "minecraft:empty", **({"weight": w} if w is not None else {})}
    if is_cut(i):  # cut from play (ledger): the act's materials take its slot, so the chest keeps its odds
        ctx.k += 1; ctx.changes.append("cut " + i)
        return sig_entry(ctx.act, w, ctx.k, c)
    if i == "minecraft:enchanted_book":
        ctx.changes.append("enchanted book->book")
        return mk("item", "minecraft:book", w, c)
    if i in POTIONS and any(f.get("function", "").endswith("set_potion") and f.get("id") != "minecraft:water"
                            for f in e.get("functions", [])):
        ctx.changes.append("brewed potion cut")  # no vanilla brewed potions (vanilla family); water bottles stay
        return {"type": "minecraft:empty", **({"weight": w} if w is not None else {})}
    if i in POTIONS and not any(f.get("function", "").endswith("set_potion") for f in e.get("functions", [])):
        ctx.changes.append("bare potion->water")  # no contents reads "Uncraftable Potion" (#1466)
        e["functions"] = [*e.get("functions", []), {"function": "minecraft:set_potion", "id": "minecraft:water"}]
    if act_of(i) > ctx.act:
        ctx.k += 1; ctx.changes.append("late " + i)
        return sig_entry(ctx.act, w, ctx.k, c)
    fs = e.get("functions", [])
    keep = [f for f in fs if f.get("function", "").replace("minecraft:", "") not in ENCHANT_FNS]
    if len(keep) != len(fs):
        ctx.changes.append("enchant stripped " + i)
        e["functions"] = keep
        if not keep: e.pop("functions")
    return e
ENCHANT_FNS = {"enchant_randomly", "enchant_with_levels", "set_enchantments"}
POTIONS = {"minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion"}

def rewrite_table(tbl, ctx):
    tbl = copy.deepcopy(tbl)
    for pool in tbl.get("pools", []):
        pool["entries"] = [rewrite_entry(e, ctx) for e in pool.get("entries", []) if not purposeless(e, ctx)]
    tbl["pools"] = [p for p in tbl.get("pools", []) if p.get("entries")]
    return tbl

# Loot with no purpose goes (Ian, 2026-12-01): items the purpose audit flags and no ledger row keeps
# (tools/progression/purpose_flags.json, written by check_purpose.py; scrub_purposeless_loot.py does the other tables).
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
import scrub_purposeless_loot as _spl  # noqa: E402
NO_PURPOSE = _spl.purposeless()
FILLER = _spl.filler()  # found-loot filler goes from container tables only (loot_filler.json)

def purposeless(e, ctx):
    t = e.get("type", "").replace("minecraft:", "")
    if t in ("alternatives", "group", "sequence"):
        e["children"] = [c for c in e.get("children", []) if not purposeless(c, ctx)]
        return not e["children"]
    if t == "item" and norm(e.get("name", "")) in NO_PURPOSE:
        ctx.changes.append("no purpose " + norm(e["name"]))
        return True
    if t == "item" and norm(e.get("name", "")) in FILLER and "entities/" not in ctx.table:
        ctx.changes.append("filler " + norm(e["name"]))
        return True
    return False

# ---------------------------------------------------------------- which act each table sits at
RULES = [  # (glob, act) first match wins
    ("cataclysm:chests/amethyst_nest_chest", 2), ("cataclysm:chests/acropolis_treasure", 6), ("cataclysm:chests/*", 5),
    ("cataclysm:archaeology/*", 5),
    ("cataclysm:entities/amethyst_crab", 2), ("cataclysm:entities/deepling*", 3), ("cataclysm:entities/lionfish", 3),
    ("cataclysm:entities/koboleton", 1),
    ("cataclysm:entities/cindaria", 6), ("cataclysm:entities/clawdian", 6), ("cataclysm:entities/coral*", 6),
    ("cataclysm:entities/hippocamtus", 6), ("cataclysm:entities/symbiocto", 6), ("cataclysm:entities/urchinkin", 6),
    ("cataclysm:entities/drowned_host", 6), ("cataclysm:entities/the_prowler", 7), ("cataclysm:entities/the_watcher", 7),
    ("cataclysm:entities/endermaptera*", 8), ("cataclysm:entities/the_baby_leviathan", 8),
    ("cataclysm:entities/*", 5),
    ("mowziesmobs:chests/*", 5), ("mowziesmobs:entities/naga", 3), ("mowziesmobs:entities/foliaath", 3),
    ("mowziesmobs:entities/elokosa", 3), ("mowziesmobs:entities/lantern", 1), ("mowziesmobs:entities/*", 5),
    ("incendium:hovering_inferno*", 6), ("incendium:castle/*", 5), ("incendium:artifact/*", 5), ("incendium:lab/*", 5),
    ("incendium:reactor/*", 5), ("incendium:sanctum/*", 5), ("incendium:*treasure*", 5), ("incendium:*", 4),
    ("betterdungeons:small_nether_dungeon/*", 4), ("betterdungeons:*", 1),
    ("betterdeserttemples:*", 3), ("betterjungletemples:*", 3), ("betterwitchhuts:*", 1), ("betteroceanmonuments:*", 3),
    ("betterfortresses:*", 4), ("betterstrongholds:*", 4), ("yungsextras:*", 3),
    ("create_ltab:core/basic_loot", 0), ("create_ltab:core/rare_loot", 1), ("create_ltab:core/legend_loot", 2),
    ("create_ltab:normal/legend_loot", 2), ("create_ltab:normal/rare_loot", 1), ("create_ltab:normal/*", 0),
    ("create_ltab:desert/*", 3), ("create_ltab:snow/*", 1), ("create_ltab:water/*", 1), ("create_ltab:nether/*", 4),
    ("create_ltab:evoker_*", 2),
    # Abridged (2026-11-29) is not in the index: its two chests were rewritten with tools/progression/rewrite_loot.py
    ("abridged:chests/pillager_bridge", 1), ("abridged:chests/badlands_mining", 3),
]
def table_act(tid):
    for g, a in RULES:
        if fnmatch.fnmatchcase(tid, g): return a
    return None

# ---------------------------------------------------------------- hand-written boss and special tables
KP = [{"condition": "minecraft:killed_by_player"}]
def pool(entries, rolls=1, cond=True, name=None):
    p = {"rolls": rolls, "entries": entries}
    if cond: p["conditions"] = KP
    if name: p["name"] = name
    return p
def it(i, lo=1, hi=None, w=None):
    return mk("item", i, w, (lo, hi if hi is not None else lo) if (lo, hi) != (1, None) else None)
def tg(t, lo=1, hi=None, w=None):
    return mk("tag", t, w, (lo, hi if hi is not None else lo))
def coins(act, lo, hi):
    return pool([it(coin(act), lo, hi)], name="coins")
def gem_hook():
    return []  # Apotheosis gem roll: added by the gear family's bridge (#6); nothing here yet

def boss(entries_core, act, coin_lo, coin_hi, extra=()):
    pools = [pool([e]) for e in entries_core] + [coins(act, coin_lo, coin_hi)] + list(extra)
    return {"type": "minecraft:entity", "pools": pools}

CUSTOM = {
    # Cataclysm bosses: the core (their signature material) + coins (paid by worth); weapons and armor gone (rule 6)
    "cataclysm:entities/netherite_monstrosity": boss([it("cataclysm:monstrous_horn"), it("cataclysm:lava_power_cell", 1, 2),
        it("minecraft:netherite_scrap", 2, 4), it("cataclysm:music_disc_netherite_monstrosity")], 5, 8, 14),
    "cataclysm:entities/ancient_remnant": boss([it("cataclysm:sandstorm_in_a_bottle"), it("cataclysm:remnant_skull"),
        tg("c:ingots/cobalt", 3, 6), it("cataclysm:music_disc_ancient_remnant")], 5, 8, 14),
    "cataclysm:entities/maledictus": boss([it("cataclysm:cursium_ingot", 4, 8), it("cataclysm:music_disc_maledictus")], 5, 8, 14),
    "cataclysm:entities/ignis": boss([it("cataclysm:ignitium_ingot", 4, 8), tg("c:rods/blaze", 4, 8), it("cataclysm:music_disc_ignis")], 6, 10, 18),
    "cataclysm:entities/scylla": boss([it("cataclysm:essence_of_the_storm"), it("cataclysm:lacrima", 4, 8), it("cataclysm:music_disc_scylla")], 6, 10, 18),
    "cataclysm:entities/the_harbinger": boss([it("cataclysm:witherite_block"), it("cataclysm:music_disc_the_harbinger")], 7, 12, 20),
    "cataclysm:entities/the_leviathan": boss([it("cataclysm:abyssal_egg"), it("cataclysm:lacrima", 8, 12), it("cataclysm:music_disc_the_leviathan")], 8, 3, 6),
    "cataclysm:entities/ender_guardian": boss([it("cataclysm:enderite_ingot", 4, 8), it("cataclysm:void_shard", 2, 4), it("cataclysm:music_disc_ender_guardian")], 8, 3, 6),
    "cataclysm:entities/ender_golem": {"type": "minecraft:entity", "pools": [pool([it("cataclysm:void_shard", 1, 3)]), coins(8, 1, 2)]},
    "cataclysm:entities/deepling_priest": {"type": "minecraft:entity", "pools": [pool([it("cataclysm:lacrima", 1, 2)]), pool([it("minecraft:nautilus_shell")], cond=False)]},
    "cataclysm:entities/deepling_warlock": {"type": "minecraft:entity", "pools": [pool([it("cataclysm:lacrima", 1, 2)]), pool([it("minecraft:nautilus_shell")], cond=False)]},
    "cataclysm:entities/koboleton": {"type": "minecraft:entity", "pools": [pool([it("cataclysm:koboleton_bone", 0, 2)], cond=False),
        pool([it(coin(1), 1, 2)], name="coins")]},
    # Mowzie's bosses: their own items are all gear (cut); act materials + coins until their cores exist (hook)
    "mowziesmobs:entities/ferrous_wroughtnaut": boss([tg("c:ingots/steel", 6, 10), tg("c:storage_blocks/iron", 1, 2)], 4, 6, 10),
    "mowziesmobs:entities/frostmaw": boss([tg("c:ingots/cobalt", 3, 6), it("minecraft:blue_ice", 4, 8), it("mowziesmobs:music_disc_petiole")], 5, 8, 14),
    "mowziesmobs:entities/umvuthi": boss([tg("c:ingots/gold", 6, 10), tg("c:ingots/cobalt", 2, 4), it("minecraft:feather", 2, 4)], 5, 8, 14),
    "mowziesmobs:entities/sculptor": boss([tg("c:ingots/cobalt", 3, 6), it("minecraft:amethyst_shard", 4, 8)], 5, 8, 14),
    "mowziesmobs:entities/sculptor_test": {"type": "minecraft:entity", "pools": []},
    "mowziesmobs:entities/grottol": {"type": "minecraft:entity", "pools": [pool([{"type": "minecraft:item", "name": "minecraft:raw_iron",
        "functions": [{"function": "mowziesmobs:grottol_death_type"}]}], name="grottol_pickaxe")]},
    # Lootr: the End-ship elytra frame, a chest by Lootr's config (pack/config/lootr-common.toml). The elytra is cut
    # (rule 6): its place goes to Exile Tinkers' wing membrane (#936), the wings' ingredient, with Act 8 loot beside it
    "lootr:chests/elytra": {"type": "minecraft:chest", "pools": [pool([it("exile_tinkers:wing_membrane")], cond=False),
        pool([tg("c:ingots/platinum", 2, 4)], cond=False),
        pool([it("minecraft:shulker_shell", 1, 2), it("minecraft:phantom_membrane", 2, 4)], cond=False), pool([it(coin(8), 1, 3)], cond=False)]},
}
for m in "bliss faith fear fury misery rage".split():
    CUSTOM["mowziesmobs:entities/umvuthana_" + m] = {"type": "minecraft:entity", "pools": [
        pool([it("minecraft:feather", 0, 2)], cond=False), pool([it(coin(5), 1, 2)], name="coins")]}

# Wave 3: Cataclysm decor that copies a fuller family elsewhere (lone pillars into Chipped's pillar sets, stone tiles into Supplementaries')
DECOR_MERGE = {"cataclysm:blackstone_pillar": "chipped:blackstone_pillar", "cataclysm:end_stone_pillar": "chipped:end_stone_pillar",
               "cataclysm:obsidian_pillar": "chipped:obsidian_pillar", "cataclysm:stone_pillar": "chipped:stone_pillar",
               "cataclysm:polished_sandstone": "chipped:polished_sandstone", "cataclysm:stone_tiles": "supplementaries:stone_tile",
               "cataclysm:stone_tile_slab": "supplementaries:stone_tile_slab", "cataclysm:stone_tile_stairs": "supplementaries:stone_tile_stairs",
               "cataclysm:stone_tile_wall": "supplementaries:stone_tile_wall"}

def main():
    total = 0
    for ns, jar in JARS.items():
        d = json.load(open(os.path.join(IDX, jar)))
        for tid, tbl in sorted(d.get("loot_tables", {}).items()):
            tns, path = tid.split(":", 1)
            if tns != ns or path.startswith("blocks/"):
                continue  # minecraft:* overrides belong to the vanilla family; block drops stay
            if ns == "incendium" and (path.startswith("castle/stand/") or path.startswith("castle/blacksmith/")):
                out = {"pools": []}; act = 5; report[tid] = (act, ["armor-stand gear emptied"])
            elif tid in CUSTOM:
                out = CUSTOM[tid]; act = table_act(tid); report[tid] = (act, ["custom"])
            else:
                act = table_act(tid)
                if act is None:
                    if ns == "lootr": continue
                    print("no act for", tid); continue
                ctx = Ctx(act, tid)
                out = rewrite_table(tbl, ctx)
                if not ctx.changes:
                    report[tid] = (act, []); continue  # already fits: no override
                report[tid] = (act, sorted(set(ctx.changes)))
            W(f"{tns}/loot_table/{path}.json", out)
            written["loot"].append(tid); total += 1
    # Mowzie's thatch merges into Quark's (one thatch): the grove's thatch blocks drop Quark's
    W("mowziesmobs/loot_table/blocks/thatch_block.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "quark:thatch"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    written["loot"].append("mowziesmobs:blocks/thatch_block"); total += 1
    # Wave 3 consolidation: merged Cataclysm decor drops the survivor where structures still hold the old block
    for loser, survivor in DECOR_MERGE.items():
        e = {"type": "minecraft:item", "name": survivor}
        if loser.endswith("_slab"):
            e["functions"] = [{"function": "minecraft:set_count", "count": 2, "add": False,
                               "conditions": [{"condition": "minecraft:block_state_property", "block": loser, "properties": {"type": "double"}}]},
                              {"function": "minecraft:explosion_decay"}]
        W(f"cataclysm/loot_table/blocks/{loser.split(':')[1]}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [e],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
        written["loot"].append(loser.replace("cataclysm:", "cataclysm:blocks/")); total += 1
    # Coral fold: the Coral Golem's four-fragment route to the Leviathan's summon becomes a 1-in-4 Coral Chunk (Coralssus's drop)
    W("cataclysm/loot_table/entities/coral_golem.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "cataclysm:coral_chunk"}],
        "conditions": [{"condition": "minecraft:random_chance_with_enchanted_bonus", "enchantment": "minecraft:looting", "unenchanted_chance": 0.25,
                        "enchanted_chance": {"type": "minecraft:linear", "base": 0.35, "per_level_above_first": 0.1}}]}]})
    written["loot"].append("cataclysm:entities/coral_golem"); total += 1
    print("loot overrides:", total)

if __name__ == "__main__":
    main()
    json.dump({k: v for k, v in report.items()}, open(os.path.join(os.path.dirname(__file__), "loot_report.json"), "w"), indent=1)
