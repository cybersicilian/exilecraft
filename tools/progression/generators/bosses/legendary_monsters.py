#!/usr/bin/env python3
"""Bosses family: Legendary Monsters 2.2.4 (`legendary_monsters`) woven into the content spine.

    python3 tools/progression/generators/bosses/legendary_monsters.py

Writes every file under datapacks/exile-progression/data/legendary_monsters/ but the structures' chests, which are
structure_loot.py's (#726, #988), and removes files there it no longer writes: boss and mob loot, recipe removals and rewrites, the
structure biome tags that put each structure in its act ring, the Enderitium ore removal and the Warped Fungussus
spacing. Needs no content index: every table is written out here. Afterwards run
`tools/progression/recipe_rules.py fold --ns legendary_monsters` (its recipe removals become the rule file), tools/progression/fixup_datapack.py
and datapacks/tools/check_datapacks.py. Ledger rows: docs/progression/ledger/bosses.csv (edited directly). Notes:
docs/progression/families/bosses.md, section "Legendary Monsters". Config: pack/config/legendary_monsters-common.toml.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 73 files (2+/37- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/bosses/legendary_monsters.py")
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../../.."))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
from structure_tables import is_structure_table, report, skip  # noqa: E402  (chests are structure_loot.py's, #988)
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/legendary_monsters")
NS = "legendary_monsters:"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}

# ------------------------------------------------------------------------------------------------ coins and entries
COIN = {0: "garnet_bead", 1: "garnet_bead", 2: "topaz_bead", 3: "topaz_bead", 4: "topaz_bead",
        5: "sapphire_bead", 6: "sapphire_bead", 7: "sapphire_bead"}


def coin(act):
    return "exile_commons:" + COIN.get(act, "diamond_bead")


def count(lo, hi):
    if lo == hi:
        return {"function": "minecraft:set_count", "count": lo}
    return {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}


def entry(name, lo=1, hi=1, weight=None):
    """'#c:ingots/x' is a tag entry (one random member; Almost Unified folds it to the pack's item)."""
    e = {"type": "minecraft:tag", "name": name[1:], "expand": True} if name.startswith("#") else \
        {"type": "minecraft:item", "name": name}
    if (lo, hi) != (1, 1):
        e["functions"] = [count(lo, hi)]
    if weight is not None:
        e["weight"] = weight
    return e


def pool(entries, rolls=1, player=True):
    p = {"rolls": rolls, "entries": entries}
    if player:
        p["conditions"] = [{"condition": "minecraft:killed_by_player"}]
    return p


def table(kind, pools):
    return {"type": "minecraft:" + kind, "pools": pools}


# --------------------------------------------------------------------------------------------------- mob and boss loot
# entity -> (act, drops, coins). Each drop is (name, min, max) and gets its own pool; coins (min, max) of the act's former coin, paid by worth,
# or None. A boss's crafting drops whose only use was cut gear are replaced by its act's materials (rule 6).
DROPS = {
    # Act 2, Ancient Stronghold (Settling dark forests and taigas)
    "ancient_guardian": (2, [("#c:ingots/silver", 4, 8), ("#c:ingots/lead", 3, 6)], (6, 10)),
    "ambusher": (2, [("#c:ingots/lead", 0, 2)], None),
    "spiky_bug": (2, [("minecraft:pointed_dripstone", 0, 1)], None),
    # Act 3, Ruined Pyramid (Frontier deserts) and Cloudy Temple (Frontier peaks)
    "dune_sentinel": (3, [("#c:ingots/bronze", 4, 8)], (6, 10)),
    "cloud_golem": (3, [("#c:ingots/bronze", 6, 10), ("#c:gems/lapis", 4, 8), (NS + "air_rune", 1, 2),
                        (NS + "music_disc_advance", 1, 1)], (10, 16)),  # the rune: Thunderstrike (#765, #849)
    "hovering_hurricane": (3, [("minecraft:feather", 1, 3)], None),
    # Act 4, Mossy Temple (Frontier jungles); Lava Eater's nest and Warped Fungussus nest (Nether)
    "overgrown_colossus": (4, [("#c:ingots/steel", 4, 8), ("minecraft:moss_block", 4, 8)], (6, 10)),
    "lava_eater": (4, [("#c:rods/blaze", 2, 4), ("minecraft:magma_cream", 2, 4)], (6, 10)),
    "warped_fungussus": (4, [("minecraft:warped_wart_block", 2, 4), ("minecraft:shroomlight", 1, 2)], (1, 3)),
    # Act 5, Frostbitten Temple (Hardlands snow forests) and Skeletosaurus Nest (Nether)
    "frostbitten_golem": (5, [("#c:ingots/cobalt", 3, 6), ("minecraft:packed_ice", 4, 8)], (6, 10)),
    "skeletosaurus": (5, [(NS + "dinosaur_bone", 2, 2), ("#c:ingots/cobalt", 2, 4),
                          ("minecraft:netherite_scrap", 1, 2)], (6, 10)),
    # Act 6, Soul Fortress Remains (Nether)
    "withered_abomination": (6, [("#c:gems/diamond", 2, 4)], (6, 10)),
    # Act 7, the Collapsed Kingdom (under the Outlands ring)
    "posessed_paladin": (7, [("#c:ingots/nickel", 6, 10), ("#c:gems/certus_quartz", 4, 8),
                             (NS + "music_disc_possessed_paladin", 1, 1)], (10, 16)),
    "haunted_knight": (7, [("#c:ingots/nickel", 1, 3)], (2, 4)),
    "haunted_guard": (7, [("#c:ingots/nickel", 1, 3)], (2, 4)),
    "beheaded_knight": (7, [(NS + "somber_key_blade", 1, 1), ("#c:ingots/nickel", 2, 4)], (3, 6)),
    "resurrected_knight": (7, [(NS + "somber_key_ring", 1, 1), ("#c:ingots/nickel", 2, 4)], (3, 6)),
    # Act 8, the End: Ancient Tower Remains, Shulker Tower, Space Station
    "endersent": (8, [("#c:ingots/platinum", 3, 6), ("minecraft:chorus_fruit", 4, 8)], (4, 8)),
    "chorusling": (8, [(NS + "infected_chorus_fruit", 1, 3)], None),
    "shulker_mimic": (8, [("minecraft:shulker_shell", 3, 10), ("#c:ingots/platinum", 2, 4)], (4, 8)),
    "annihilation_pursuer": (8, [(NS + "eye_crystal", 1, 1), ("#c:ingots/platinum", 3, 6)], (4, 8)),
    "the_obliterator": (8, [("#c:ingots/platinum", 8, 14), (NS + "music_disc_obliterator", 1, 1)], (12, 20)),
    "flameborn_guard": (8, [("#c:ingots/platinum", 0, 2)], None),
    "flameborn_warrior": (8, [("#c:ingots/platinum", 0, 1)], None),
    "flame_drifter": (8, [("minecraft:blaze_powder", 1, 3), ("#c:ingots/platinum", 0, 1)], None),
    "wandering_eye": (8, [("minecraft:ender_pearl", 0, 1)], None),
}
# Unconditioned drops, as the mod has them (any death): gunpowder from the desert Bomber.
PLAIN = {"bomber": [pool([entry("minecraft:gunpowder", 1, 4)], player=False)]}
EMPTY = ["mossy_golem"]  # it dropped the Totem of Moss (cut with the pet); it spawns only from an egg now


def mob_tables():
    out = {}
    for mob, (act, drops, coins) in DROPS.items():
        pools = [pool([entry(n, lo, hi)]) for n, lo, hi in drops]
        if coins:
            pools.append(pool([entry(coin(act), *coins)]))
        out["loot_table/entities/%s.json" % mob] = table("entity", pools)
    for mob, pools in PLAIN.items():
        out["loot_table/entities/%s.json" % mob] = table("entity", pools)
    for mob in EMPTY:
        out["loot_table/entities/%s.json" % mob] = table("entity", [])
    return out


# --------------------------------------------------------------------------------------------------------- chest loot
# chest -> (act, (rolls min, max), entries (name, min, max, weight), coins (min, max)). Rewritten from the mod's tables
# by the family rule set: vanilla and mod gear, horse armour and smithing templates become the act's material; emeralds
# become coins at 100 copper each; experience bottles go; anything above the chest's act becomes the act's material; the boss
# discs move to their bosses. Enchanted golden apples are Act 7: they stay only in Act 7 chests.
CRYPT = [("minecraft:bone", 2, 4, 4), ("minecraft:string", 1, 2, 3), ("minecraft:iron_nugget", 1, 2, 3),
         ("minecraft:bone_block", 1, 1, 3), ("minecraft:bone_meal", 2, 4, 5), ("minecraft:iron_ingot", 1, 2, 3),
         ("#c:ingots/gold", 1, 2, 3), ("#c:ingots/nickel", 1, 2, 9), ("#c:gems/certus_quartz", 1, 3, 6),
         ("minecraft:golden_apple", 1, 1, 3)]
CHESTS = {
    "ancient_stronghold_loot_table": (2, (5, 7), [
        (NS + "ancient_dripstone_block", 1, 3, 4), ("minecraft:pointed_dripstone", 1, 3, 3), ("minecraft:bone", 1, 6, 4),
        ("minecraft:string", 1, 4, 4), ("minecraft:beetroot_seeds", 1, 3, 4), ("minecraft:pumpkin_seeds", 1, 3, 4),
        ("minecraft:golden_apple", 1, 1, 2), ("minecraft:saddle", 1, 1, 3), ("minecraft:name_tag", 1, 1, 3),
        ("#c:ingots/silver", 1, 2, 7), ("#c:ingots/lead", 1, 3, 4), ("#c:ingots/gold", 1, 2, 3)], (1, 3)),
    "ancient_stronghold_luxury_loot_table": (2, (5, 7), [
        (NS + "ancient_dripstone_bricks", 1, 3, 4), ("minecraft:bone", 1, 6, 4), ("#c:ingots/gold", 1, 4, 4),
        ("minecraft:beetroot_seeds", 1, 3, 4), ("minecraft:iron_ingot", 1, 3, 4), ("minecraft:golden_apple", 1, 2, 4),
        ("#c:ingots/silver", 1, 3, 3), ("#c:ingots/rose_gold", 1, 2, 4), ("minecraft:saddle", 1, 1, 3),
        ("minecraft:name_tag", 1, 1, 3)], (2, 4)),
    "cloudy_temple_loot_table": (3, (5, 15), [
        ("minecraft:amethyst_shard", 1, 3, 4), ("minecraft:iron_ingot", 1, 3, 3), ("minecraft:feather", 1, 3, 5),
        ("minecraft:string", 1, 4, 8), ("#c:ingots/gold", 1, 6, 4), ("minecraft:golden_apple", 1, 1, 2),
        ("minecraft:ender_pearl", 1, 1, 4), ("#c:ingots/bronze", 1, 3, 9), ("#c:gems/lapis", 2, 6, 4),
        ("minecraft:saddle", 1, 1, 3), ("minecraft:book", 1, 1, 10), ("minecraft:name_tag", 1, 1, 3)], (1, 3)),
    "collapsed_kingdom_basic_loot_table": (7, (5, 10), CRYPT, (1, 3)),
    "abandoned_crypt_loot_table": (7, (5, 10), CRYPT, (1, 3)),  # no structure uses it in 2.2.4; kept in line
    "collapsed_kingdom_luxury_loot_table": (7, (5, 10), [
        ("minecraft:bone", 2, 4, 4), ("minecraft:name_tag", 1, 1, 1), ("minecraft:bone_block", 1, 1, 3),
        ("minecraft:iron_ingot", 1, 2, 3), ("minecraft:bone_meal", 1, 4, 3), ("minecraft:golden_carrot", 1, 3, 3),
        ("#c:gems/diamond", 1, 3, 2), ("minecraft:golden_apple", 1, 1, 3), ("#c:ingots/nickel", 1, 3, 5),
        ("minecraft:book", 1, 1, 10), ("#c:gems/certus_quartz", 1, 3, 3),
        ("minecraft:enchanted_golden_apple", 1, 1, 1)], (2, 4)),
    "space_station_loot_table_basic": (8, (2, 6), [
        ("#c:ingots/platinum", 1, 3, 7), ("minecraft:chorus_fruit", 1, 7, 6), ("minecraft:iron_nugget", 1, 7, 6),
        ("minecraft:iron_ingot", 2, 8, 5), ("#c:ingots/gold", 2, 5, 3), ("minecraft:ender_pearl", 1, 3, 6),
        (NS + "cobbled_enderstone", 2, 6, 6), ("minecraft:ender_eye", 2, 4, 8), ("minecraft:saddle", 1, 1, 3),
        ("minecraft:shulker_shell", 1, 2, 3), ("#c:gems/diamond", 1, 2, 6), ("#c:ingots/nickel", 1, 3, 6)], (2, 4)),
    "space_station_loot_table_luxury": (8, (2, 6), [
        ("#c:ingots/platinum", 2, 4, 11), ("minecraft:iron_ingot", 2, 8, 5), ("#c:gems/diamond", 1, 5, 15),
        ("#c:ingots/gold", 2, 7, 5), ("minecraft:ender_pearl", 2, 4, 6), (NS + "annihilation_lantern", 1, 4, 6),
        (NS + "cobbled_enderstone", 2, 6, 6), ("minecraft:ender_eye", 2, 4, 8), ("minecraft:saddle", 1, 1, 3),
        ("minecraft:shulker_shell", 1, 2, 13)], (3, 6)),
}


def chest_tables():
    out = {}
    for name, (act, (lo, hi), entries, coins) in CHESTS.items():
        main = {"rolls": {"type": "minecraft:uniform", "min": lo, "max": hi},
                "entries": [entry(n, a, b, w) for n, a, b, w in entries]}
        pools = [main, pool([entry(coin(act), *coins)], player=False)]
        out["loot_table/chests/%s.json" % name] = table("chest", pools)
    # The Ender Anchor is cut (respawn in the End); the one placed in the Space Station breaks to stone.
    out["loot_table/blocks/ender_anchor.json"] = table("block", [
        {"rolls": 1, "entries": [entry(NS + "cobbled_enderstone")],
         "conditions": [{"condition": "minecraft:survives_explosion"}]}])
    return out


# ------------------------------------------------------------------------------------------------------------ recipes
# Removed: every weapon, armour piece, shield, tool and smithing template (rule 6: gear is Tinkers); the Enderitium
# chain (cut for platinum); the Guard and Knight summoners and the Totem of Moss (summoning is Iron's Spells'); the
# entity warpers, the Ender Anchor and the Tesseract (travel); the thrown Bottle of Annihilation; conversions of cut
# drops (blade half to iron, stick half to stick, anchor handle to molten metal); the shard route to vanilla chiseled
# sandstone (one recipe per output); and cobbled enderstone smelting into itself.
REMOVE = """annihilator_boots annihilator_chestplate annihilator_helmet annihilator_leggings annihilator_upgrade
atmospheric_boots atom_splitter axe_of_lightning blastproof_helmet bottle_of_annihilation buckler_of_annihilation
chiseled_sandstone chorus_blade chorus_cannon chorus_mask cobbled_enderstone dinosaur_bone_club dinosaur_bone_shield
ender_anchor enderitium_axe enderitium_block enderitium_gem enderitium_hoe enderitium_ingot enderitium_netherite_axe
enderitium_netherite_hoe enderitium_netherite_pickaxe enderitium_netherite_shovel enderitium_netherite_sword
enderitium_pickaxe enderitium_shovel enderitium_sword enderitium_upgrade_dupe entity_warper fiery_boots fiery_jaw
frostbitten_shield gem_enderitium_ingot golden_halbert guard_summoner guard_summoner_activate
iron_ingot_knights_sword_half knights_sword molten_metal_ingot monstrous_anchor mossy_chestplate mossy_hammer
resurrected_javelin sand_cannon shattered_greatsword shulker_helmet shulker_shield soul_summoner
soul_summoner_activate spiky_shield stick_long_stick the_great_frost the_tesseract totem_of_moss void_entity_warper
void_sword wand_of_clouds withered_ripcage withered_scythe""".split()
# Decor merge check (#642): the diorite pillar and chiseled diorite are blocks the pack already has (Create's palette
# pillar, Stoneworks' chiseled diorite), so their recipes go and the blocks are hidden; the ancient dripstone set and
# the Soul Candle have no twin and stay.
REMOVE += """chiseled_diorite diorite_polished_diorite_pillar_stonecutter polished_diorite_pillar
polished_diorite_pillar_stonecutter stonecutter_chiseled_diorite stonecutter_polished_diorite_chiseled_diorite""".split()

# Locator eyes keep their one verb (find the boss) and their themed item; each now also needs a material of the act
# before its boss's act, so the boss is fought with that act's gear. Iron (the compass metal) and nickel (the magnet
# metal) are picked by role; electrum, bronze, steel, Scorchsteel and cobalt are the act gate, as on the Cataclysm eyes.
# recipe file -> (result, themed item, act-before material, centre, boss act, structure)
EYES = {
    "eye_of_many_ribs": ("eye_of_many_ribs", "minecraft:dripstone_block", "#c:ingots/iron", "minecraft:ender_pearl", 2, "ancient_stronghold"),
    "eye_of_sandstorm": ("eye_of_sandstorm", "minecraft:sandstone", "#c:ingots/electrum", "minecraft:ender_pearl", 3, "ruined_pyramid"),
    "eye_of_air": ("eye_of_air", "minecraft:feather", "#c:ingots/electrum", "minecraft:ender_pearl", 3, "cloudy_temple"),
    "eye_of_moss": ("eye_of_moss", "minecraft:moss_block", "#c:ingots/bronze", "minecraft:ender_pearl", 4, "mossy_temple"),
    "eye_of_magma": ("eye_of_magma", "minecraft:magma_block", "#c:ingots/bronze", "minecraft:ender_pearl", 4, "lava_eater_spawn"),
    "eye_of_frost": ("eye_of_frost", "minecraft:snowball", "#c:ingots/steel", "minecraft:ender_pearl", 5, "frostbitten_temple"),
    "eye_of_bones": ("eye_of_bones", "minecraft:bone", "#c:ingots/scorchsteel", "minecraft:ender_pearl", 5, "skeletosaurus_nest"),
    "eye_of_soul": ("eye_of_soul", "minecraft:soul_sand", "#c:ingots/cobalt", "minecraft:ender_pearl", 6, "soul_fortress_remains"),
    "eye_of_ghost": ("eye_of_ghost", "minecraft:soul_torch", "minecraft:echo_shard", "minecraft:ender_pearl", 7, "collapsed_kingdom"),
    "eye_of_chorus": ("eye_of_chorus", "minecraft:chorus_fruit", "#c:ingots/nickel", "minecraft:ender_pearl", 8, "ancient_tower_remains"),
    "eye_of_shulker": ("eye_of_shulker", "minecraft:end_stone", "#c:ingots/nickel", "minecraft:ender_pearl", 8, "shulker_tower"),
    # its themed item was the Enderitium gem (cut): popped chorus fruit stands in; the centre stays an eye of ender
    "eye_of_anniilation": ("eye_of_annihilation", "minecraft:popped_chorus_fruit", "#c:ingots/nickel", "minecraft:ender_eye", 8, "space_station"),
}


def ing(name):
    return {"tag": name[1:]} if name.startswith("#") else {"item": name}


def shaped(pattern, key, result, n=1):
    return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
            "key": {k: ing(v) for k, v in key.items()}, "result": {"id": NS + result, "count": n}}


def recipes():
    out = {"recipe/%s.json" % r: OFF for r in REMOVE}
    for f, (res, themed, mat, centre, _act, _structure) in EYES.items():
        out["recipe/%s.json" % f] = shaped([" # ", "MEM", " # "], {"#": themed, "M": mat, "E": centre}, res)
    # End light: enderstone and an eye of ender (the thrown bottle it took is cut)
    out["recipe/annihilation_lantern.json"] = shaped(["#i", "i#"], {"#": NS + "enderstone", "i": "minecraft:ender_eye"},
                                                     "annihilation_lantern", 4)
    return out


# ------------------------------------------------------------------------------------------------------ world placing
def opt(i):
    return i if i.startswith("minecraft:") else {"id": i, "required": False}


# Overworld structures move to the biomes their ring introduces (rings/overworld.json; a ring allows its own and every
# inner ring's biomes, so a vanilla plains or forest tag would put a structure in the Wake). replace: true drops the
# mod's own list (vanilla plus Biomes O' Plenty and BWG ids). Nether and End structures keep their dimension's biomes;
# the Lava Eater's nest also takes Incendium's volcanic deltas.
BIOMES = {
    # Settling (Acts 1-2): dark forests and taigas
    "ancient_stronghold_biomes": (True, ["minecraft:dark_forest", "minecraft:taiga", "terralith:birch_taiga"]),
    # Frontier (Acts 3-4): deserts, peaks, jungles
    "ruined_pyramid_biomes": (True, ["minecraft:desert", "terralith:lush_desert"]),
    "cloudy_temple_biomes": (True, ["minecraft:stony_peaks", "minecraft:jagged_peaks", "minecraft:cherry_grove",
                                    "terralith:rocky_mountains"]),
    "mossy_temple_biomes": (True, ["minecraft:jungle", "minecraft:sparse_jungle", "terralith:tropical_jungle",
                                   "terralith:rocky_jungle"]),
    # Hardlands (Acts 5-6): the snow forests (Frostmaw keeps the open snow: snowy plains, ice spikes, wintry lowlands)
    "frostbitten_temple_biomes": (True, ["minecraft:snowy_taiga", "terralith:siberian_taiga", "terralith:wintry_forest"]),
    # Outlands (Acts 7-9): the Collapsed Kingdom takes the Harbinger's old Act 7 slot under the outer ring; the Obsidian
    # Flows are its Act 7 place (docs/biomes.md "One place per act", #1663)
    "collapsed_kingdom_biomes": (True, ["terralith:amethyst_canyon", "terralith:yellowstone", "terralith:caldera",
                                        "terralith:volcanic_crater", "terralith:volcanic_peaks", "terralith:haze_mountain",
                                        "terralith:glacial_chasm", "terralith:cloud_forest",
                                        "exile_wilderness:obsidian_flows"]),
    "lava_eater_spawn_biomes": (False, ["minecraft:nether_wastes", "incendium:volcanic_deltas"]),
}


def world():
    out = {}
    for tag, (replace, ids) in BIOMES.items():
        out["tags/worldgen/biome/has_structure/%s.json" % tag] = {"replace": replace, "values": [opt(i) for i in ids]}
    # Enderitium is cut (the End's metal is platinum, Act 8): its ore no longer generates. The enderstone deposit stays.
    out["neoforge/biome_modifier/add_enderitium_ore.json"] = {"type": "neoforge:none"}
    # A 100-health mini-boss every 7 chunks is a coin farm: spread the nests like the other Nether mini-boss sites.
    out["worldgen/structure_set/warped_fungussus_nest.json"] = {
        "structures": [{"structure": NS + "warped_fungussus_nest", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 24, "separation": 12, "salt": 5546645}}
    return out


# ---------------------------------------------------------------------------------------------------------------- run
def main():
    files = {}
    for part in (mob_tables(), chest_tables(), recipes(), world()):
        files.update(part)
    # structure_loot.py grades the structures' chests by ring (#726): CHESTS stays as the family's notes, unwritten (#988)
    for rel in [r for r in files if r.startswith("loot_table/") and skip(NS + r[len("loot_table/"):-len(".json")], files[r])]:
        del files[rel]
    wrote = 0
    for rel, obj in sorted(files.items()):
        path = os.path.join(OUT, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        text = json.dumps(obj, indent=2) + "\n"
        old = open(path).read() if os.path.exists(path) else None
        if old != text:
            with open(path, "w") as f:
                f.write(text)
            wrote += 1
    stale = []
    for d, _, fs in os.walk(OUT):
        for f in fs:
            rel = os.path.relpath(os.path.join(d, f), OUT)
            owned_elsewhere = rel.startswith("loot_table/") and is_structure_table(rel[len("loot_table/"):], {})
            if rel not in files and not owned_elsewhere:
                os.remove(os.path.join(d, f))
                stale.append(rel)
    print("legendary_monsters: %d files (%d written, %d stale removed): %d loot tables, %d recipes off, %d rewritten, "
          "%d biome tags" % (len(files), wrote, len(stale), sum(k.startswith("loot_table/") for k in files),
                             len(REMOVE), len(EYES) + 1, len(BIOMES)))
    report("legendary_monsters")


if __name__ == "__main__":
    main()
