"""Immersive Armors' sets as Tinkers prefabs (DESIGN-CALLS gear call 10, Ian 30 Nov 2026; #1007, #3018).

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
                       traits)
            w(root, f"data/exile_tinkers/tinkering/tool_definitions/{piece}.json", d)
            w(root, f"data/exile_tinkers/exile_tinkers/prefab_plans/{piece}.json",
              {"output": f"exile_tinkers:{piece}", "act": act, "skill": skill, "parts": parts(d), "fittings": fittings})
            w(root, f"assets/exile_tinkers/models/item/{piece}.json", {"parent": f"immersive_armors:item/{piece}"})
            join_tags(root, f"exile_tinkers:{piece}", f"exile_tinkers:divine_{slot}")


if __name__ == "__main__":
    if sys.argv[1] == "--names":
        print(list(SETS))
    elif sys.argv[1] == "--lang":
        merge_lang(sys.argv[2])
    else:
        main(sys.argv[1])
