"""Immersive Armors' sets as Tinkers prefabs (DESIGN-CALLS gear call 10, Ian 30 Nov 2026; #1007, #3018, #3019).

Same shape as the divine set and gen_iceandfire_prefabs.py's armour: each piece is Tinkers plate armour of one fixed
design (prefab/Prefabs.SETS registers the items, Set.full with the `immersive_armors:<set>` look), with 2 defense and
1 upgrade slot and one born trait carrying the set's verb. It is built on the assembly bench from a prefab plan:
helmet/chestplate/leggings/boots plating and maille, plus the set's own fittings, which carry its act. Pieces draw with
Immersive Armors' item models and wear its set as their look; Tinkers' plate armour model when the mod is absent.

Writes tool definitions, prefab plans, item models, armour models and tags; needs no jar (the divine set is the
template). Lang lines go into en_us.json with `--lang FILE` (only keys it lacks, added before the closing brace).
    python3 mods/exile-tinkers/tools/gen_immersive_armors_prefabs.py mods/exile-tinkers/src/main/resources
    python3 mods/exile-tinkers/tools/gen_immersive_armors_prefabs.py --lang <en_us.json>
The Java side is prefab/Prefabs.SETS; `--names` prints the sets this file makes.

Legendaries (#3021): `--legendaries <resources>` writes the loot that takes over Immersive Armors' own chest loot and
mob armour, which stay off in pack/config/immersive_armors.json because its pieces are hidden. Each chest table that
carried a set (LOOT, read from Immersive Armors 1.7.7's Items.lootLookup) adds one piece of its prefab set at
PIECE_CHANCE * 4 * the set's weight there, of rolled materials and graded (`exile_tinkers:legendary_grade`). Mobs that
spawn in vanilla armour (Tinkers' mob equipment) wear, per slot at MOB_CHANCE, the prefab piece of the set Immersive
Armors put on that armour tier (MOB_SETS), graded as they join the world (bridge/TinkersBuilds). Sets with no prefab yet
(LOOT and MOB_SETS name them) are skipped until they are added to prefab/Prefabs.SETS.
"""
import copy, glob, json, os, sys

SLOTS = ["helmet", "chestplate", "leggings", "boots"]

# set -> (born traits, act, skill, fittings, lang title, piece description)
SETS = {
    "wither": (["exile_tinkers:withering"], 7, "smithing",
               [{"item": "minecraft:wither_skeleton_skull"}, {"item": "minecraft:nether_brick"},
                {"item": "minecraft:nether_brick"}],
               "Wither", "Withers what strikes you, and Wither I can't touch you."),
    "warrior": (["tconstruct:raging"], 3, "smithing",
                [{"item": "minecraft:goat_horn"}, {"tag": "c:leathers"}, {"tag": "c:leathers"}],
                "Warrior", "Your blows land harder the more you're hurt."),
    "heavy": (["exile_tinkers:immovable"], 2, "smithing",
              [{"tag": "c:ingots/lead"}, {"tag": "c:ingots/lead"}, {"tag": "c:ingots/lead"}],
              "Heavy", "Takes the knockback out of blows and blasts, but you walk slower. A full set can't be shoved "
                       "or hooked."),
    "wooden": (["exile_tinkers:arrow_catching"], 0, "construction",
               [{"tag": "minecraft:planks"}, {"tag": "minecraft:planks"}],
               "Wooden", "Arrows can lodge in the boards and do you no harm."),
    # #3019: Prismarine (Tideborn), Robe (Spellward) and Bone (Skeleton guise)
    "prismarine": (["exile_tinkers:tideborn"], 3, "smithing",
                   [{"item": "minecraft:prismarine_shard"}, {"item": "minecraft:prismarine_shard"},
                    {"item": "minecraft:prismarine_shard"}],
                   "Prismarine", "You swim faster and hold your breath longer."),
    "robe": (["exile_tinkers:spellward"], 4, "arcana",
             [{"tag": "minecraft:wool"}, {"tag": "minecraft:wool"}, {"item": "minecraft:blaze_powder"}],
             "Robe", "Takes the edge off magic, and whoever strikes you catches fire."),
    "bone": (["exile_tinkers:skeleton_guise"], 1, "smithing",
             [{"tag": "c:bones"}, {"tag": "c:bones"}, {"tag": "c:bones"}],
             "Bone", "With the full set on, skeletons and strays take you for one of their own until you hit one."),
    # #3020: Steampunk, a gadget a piece (PIECE_TRAITS), each running on steam from a working Create boiler
    "steampunk": ([], 2, "engineering",
                  [{"tag": "c:ingots/brass"}, {"tag": "c:ingots/brass"}, {"item": "create:fluid_pipe"}],
                  "Steampunk", "Runs on steam: stand by a working boiler to fill it."),
}
# Sets whose pieces are each born with their own trait instead of one for the set.
PIECE_TRAITS = {
    "steampunk": {"helmet": ["exile_tinkers:steam_radar"], "chestplate": ["exile_tinkers:steam_clock"],
                  "leggings": ["exile_tinkers:steam_jump"], "boots": ["exile_tinkers:steam_jet"]},
}

MODIFIER_LANG = {
    "modifier.exile_tinkers.immovable": "Immovable",
    "modifier.exile_tinkers.immovable.flavor": "Planted like a post",
    "modifier.exile_tinkers.immovable.description": ("Each piece takes a quarter off knockback from blows and blasts, "
                                                     "and slows your walk by 4%. With all four, nothing knocks you "
                                                     "back, shoves you or hooks you."),
    "modifier.exile_tinkers.arrow_catching": "Arrow-catching",
    "modifier.exile_tinkers.arrow_catching.flavor": "Stuck in the boards",
    "modifier.exile_tinkers.arrow_catching.description": ("Each piece gives an arrow that hits you a 20% chance to "
                                                          "lodge in the wood and do no harm; you keep the arrow."),
    "modifier.exile_tinkers.tideborn": "Tideborn",
    "modifier.exile_tinkers.tideborn.flavor": "At home in the swell",
    "modifier.exile_tinkers.tideborn.description": ("Each piece makes you swim 10% faster and adds a level of "
                                                    "breath, like Respiration."),
    "modifier.exile_tinkers.spellward": "Spellward",
    "modifier.exile_tinkers.spellward.flavor": "Warded cloth",
    "modifier.exile_tinkers.spellward.description": ("Each piece takes about a tenth off magic damage and sets a "
                                                     "creature that strikes you alight for 2 seconds."),
    "modifier.exile_tinkers.skeleton_guise": "Skeleton guise",
    "modifier.exile_tinkers.skeleton_guise.flavor": "One of their own",
    "modifier.exile_tinkers.skeleton_guise.description": ("With all four pieces, skeletons and strays won't take "
                                                          "aim at you. Hit one and they all see through it for 30 "
                                                          "seconds."),
    "modifier.exile_tinkers.steam_radar": "Steam radar",
    "modifier.exile_tinkers.steam_radar.flavor": "Something moves out there",
    "modifier.exile_tinkers.steam_radar.description": ("Every 3 seconds, hostile creatures within 24 blocks glow for "
                                                       "a moment. 3 mB of steam a sweep that finds one."),
    "modifier.exile_tinkers.steam_clock": "Steam clock",
    "modifier.exile_tinkers.steam_clock.flavor": "Keeps good time",
    "modifier.exile_tinkers.steam_clock.description": ("Chimes each hour of the day, higher as the day goes on. "
                                                       "1 mB of steam a chime."),
    "modifier.exile_tinkers.steam_jump": "Steam jump",
    "modifier.exile_tinkers.steam_jump.flavor": "A kick of steam",
    "modifier.exile_tinkers.steam_jump.description": "Jumps go higher. 10 mB of steam a jump.",
    "modifier.exile_tinkers.steam_jet": "Steam jet",
    "modifier.exile_tinkers.steam_jet.flavor": "Lands on a cushion of steam",
    "modifier.exile_tinkers.steam_jet.description": ("A fall that would hurt is caught: no fall damage, for 2 mB of "
                                                     "steam a block fallen."),
}


def read(path):
    with open(path) as f:
        return json.load(f)


def w(root, path, obj):
    p = os.path.join(root, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def define(base, traits):
    d = copy.deepcopy(base)
    mods = [m for m in d["modules"] if m["type"] != "tconstruct:traits"]
    for m in mods:
        if m["type"] == "tconstruct:modifier_slots":
            m["slots"] = {"defense": 2, "upgrades": 1}
    mods.append({"type": "tconstruct:traits", "traits": [{"name": t, "level": 1} for t in traits]})
    d["modules"] = mods
    return d


def parts(definition):
    ps = next(m for m in definition["modules"] if m["type"] == "tconstruct:part_stats")["parts"]
    return [p if isinstance(p, str) else p["item"] for p in ps]


def join_tags(root, item, template):
    """Put `item` in every tag of this mod's data that holds `template`, once."""
    for p in glob.glob(os.path.join(root, "data/*/tags/item/**/*.json"), recursive=True):
        d = read(p)
        values = d.get("values", [])
        if template in [v if isinstance(v, str) else v.get("id") for v in values] and item not in values:
            values.append(item)
            with open(p, "w") as f:
                json.dump(d, f, indent=2)
                f.write("\n")


def lang():
    out = {}
    for name, (_, _, _, _, title, desc) in SETS.items():
        for slot in SLOTS:
            out[f"item.exile_tinkers.{name}_{slot}"] = f"{title} {slot.capitalize()}"
            out[f"item.exile_tinkers.{name}_{slot}.description"] = desc
    out.update(MODIFIER_LANG)
    return out


def merge_lang(path):
    """Add the keys `path` lacks before its closing brace, leaving every other line as it is."""
    with open(path) as f:
        text = f.read()
    have = json.loads(text)
    new = [f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in lang().items() if k not in have]
    if not new:
        return
    body = text.rstrip()
    assert body.endswith("}")
    body = body[:-1].rstrip()
    with open(path, "w") as f:
        f.write(body + ",\n" + ",\n".join(new) + "\n}\n")


def main(root):
    armour_model = read(os.path.join(root, "assets/exile_tinkers/tinkering/armor_models/divine.json"))
    for name, (traits, act, skill, fittings, _, _) in SETS.items():
        w(root, f"assets/exile_tinkers/tinkering/armor_models/{name}.json", armour_model)
        for slot in SLOTS:
            piece = f"{name}_{slot}"
            d = define(read(os.path.join(root, f"data/exile_tinkers/tinkering/tool_definitions/divine_{slot}.json")),
                       PIECE_TRAITS.get(name, {}).get(slot, traits))
            w(root, f"data/exile_tinkers/tinkering/tool_definitions/{piece}.json", d)
            w(root, f"data/exile_tinkers/exile_tinkers/prefab_plans/{piece}.json",
              {"output": f"exile_tinkers:{piece}", "act": act, "skill": skill, "parts": parts(d), "fittings": fittings})
            w(root, f"assets/exile_tinkers/models/item/{piece}.json", {"parent": f"immersive_armors:item/{piece}"})
            join_tags(root, f"exile_tinkers:{piece}", f"exile_tinkers:divine_{slot}")


# Immersive Armors' chest loot by set: (chest table, weight); each piece rolled lootChance * weight there.
LOOT = {
    "bone": [("village/village_weaponsmith", 1.0), ("jungle_temple", 1.0)],
    "wither": [("jungle_temple", 0.5), ("ruined_portal", 1.0), ("bastion_other", 1.0)],
    "warrior": [("village/village_armorer", 1.0), ("shipwreck_supply", 1.0)],
    "heavy": [("village/village_armorer", 1.0), ("stronghold_crossing", 1.0)],
    "robe": [("village/village_shepherd", 0.25), ("woodland_mansion", 1.0), ("igloo_chest", 1.0)],
    "divine": [("village/village_temple", 0.4), ("bastion_treasure", 0.25), ("woodland_mansion", 0.25),
               ("desert_pyramid", 1.0)],
    "prismarine": [("underwater_ruin_big", 1.0), ("underwater_ruin_small", 0.5)],
    "wooden": [("village/village_fletcher", 0.25)],
    "steampunk": [("village/village_toolsmith", 0.25), ("shipwreck_treasure", 1.0)],
}
# Immersive Armors' mob armour: the vanilla tier a mob was dressed in -> the set it wore instead.
MOB_SETS = {"leather": "wooden", "golden": "warrior", "chainmail": "heavy", "iron": "divine", "diamond": "prismarine"}
PIECE_CHANCE = 0.025   # a piece's chance per unit of weight, as Immersive Armors' upstream lootChance
MOB_CHANCE = 0.025     # a slot's chance, as its upstream mobEntityUseImmersiveArmorChance
# Rolled material tiers by set (plating and maille), after the act the set is made at; the wooden set is always wood
# plating and cordage maille, the Act 0 armour it is.
TIERS = {"heavy": (1, 2), "warrior": (1, 2), "divine": (1, 2), "wither": (2, 3), "bone": (1, 2), "prismarine": (2, 3),
         "robe": (2, 3), "steampunk": (1, 2)}
FIXED = {"wooden": ["tconstruct:wood", "exile_tinkers:cordage"]}
MOB_SLOTS = {"helmet": "head", "chestplate": "chest", "leggings": "legs", "boots": "feet"}


def prefab_sets():
    """Sets that are prefabs today: this file's own and divine (Prefabs.SETS)."""
    return set(SETS) | {"divine"}


def materials(set_name):
    if set_name in FIXED:
        return [{"type": "tconstruct:fixed", "material": m} for m in FIXED[set_name]]
    lo, hi = TIERS.get(set_name, (1, 2))
    return [{"type": "tconstruct:random", "tier": {"min": lo, "max": hi}}] * 2


def legendaries(root):
    made = prefab_sets()
    entries = []
    for name, chests in LOOT.items():
        if name not in made:
            continue
        table = f"legendary/immersive_armors/{name}"
        w(root, f"data/exile_tinkers/loot_table/{table}.json", {
            "neoforge:conditions": [{"type": "neoforge:item_exists", "item": f"exile_tinkers:{name}_helmet"}],
            "pools": [{"rolls": 1, "entries": [{
                "type": "minecraft:item", "name": f"exile_tinkers:{name}_{slot}",
                "functions": [{"function": "tconstruct:add_tool_data", "materials": materials(name)},
                              {"function": "exile_tinkers:legendary_grade"}]} for slot in SLOTS]}]})
        for chest, weight in chests:
            mod = f"{table}/{chest.replace('/', '__')}"
            w(root, f"data/exile_tinkers/loot_modifiers/{mod}.json", {
                "type": "neoforge:add_table", "table": f"exile_tinkers:{table}",
                "conditions": [{"condition": "neoforge:loot_table_id", "loot_table_id": f"minecraft:chests/{chest}"},
                               {"condition": "minecraft:random_chance",
                                "chance": round(PIECE_CHANCE * len(SLOTS) * weight, 4)}]})
            entries.append(f"exile_tinkers:{mod}")
    glm = os.path.join(root, "data/neoforge/loot_modifiers/global_loot_modifiers.json")
    d = read(glm)
    d["entries"] = [e for e in d["entries"] if not e.startswith("exile_tinkers:legendary/immersive_armors/")] + entries
    with open(glm, "w") as f:
        json.dump(d, f, indent=2)
        f.write("\n")
    equip = []
    for tier, name in MOB_SETS.items():
        if name not in made:
            continue
        for slot, mob_slot in MOB_SLOTS.items():
            equip.append({"chance": MOB_CHANCE, "slot": mob_slot, "priority": 60, "tool": f"exile_tinkers:{name}_{slot}",
                          "match": {"type": "mantle:set", "items": [f"minecraft:{tier}_{slot}"]},
                          "materials": materials(name)})
    w(root, "data/exile_tinkers/tinkering/mob_equipment/legendary_armor.json", {
        "_comment": "Generated by mods/exile-tinkers/tools/gen_immersive_armors_prefabs.py --legendaries: Immersive "
                    "Armors' mob armour as prefab legendaries (#3021); priority 60 rolls before vanilla_armor.json's 50",
        "entity": "#exile_tinkers:spawns_with/vanilla_armor", "equip": equip})


if __name__ == "__main__":
    if sys.argv[1] == "--names":
        print(list(SETS))
    elif sys.argv[1] == "--legendaries":
        legendaries(sys.argv[2])
    elif sys.argv[1] == "--lang":
        merge_lang(sys.argv[2])
    else:
        main(sys.argv[1])
