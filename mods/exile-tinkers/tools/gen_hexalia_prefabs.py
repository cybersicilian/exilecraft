"""Hexalia's gear as Tinkers prefabs (Ian, 1 Dec 2026, #1497: "all 20 pieces become Tinkers prefabs").

Each piece is a Tinkers tool or armour piece of one fixed design (prefab/Prefabs registers the items): the free tool it
is built on, fewer slots (tools: 2 upgrades and no ability; the bow 1 upgrade; armour 2 defense and 1 upgrade, as the
fur prefab), and born traits carrying Hexalia's gimmick. It is built on the assembly bench from a prefab plan: the
base tool's parts plus Hexalia's own inputs as fittings. Tools draw with Hexalia's item models; armour wears Hexalia's
GeckoLib models as looks (look/client/ItemModelLooks), and Tinkers' plate armour when Hexalia is absent.

Writes tool definitions, prefab plans, item models, armour models, tags (each piece joins its base tool's tags), the
data-only traits and exile_core:lengthens_brews. Lang lives in en_us.json by hand. Run from the repo root against an
extracted Neo Tinkers jar:
    python3 mods/exile-tinkers/tools/gen_hexalia_prefabs.py <extracted jar> mods/exile-tinkers/src/main/resources
"""
import copy, glob, json, os, sys

TC, R = sys.argv[1], sys.argv[2]
H = "hexalia"
SILK = {"item": "butterflies:silk"}


def hx(i):
    return {"item": f"{H}:{i}"}


# name -> (Tinkers base, born traits, act, fittings)
TOOLS = {
    "athame": ("dagger", ["exile_tinkers:ritual_edge", "tconstruct:offhand_attack"], 0, [{"tag": "hexalia:herbs"}]),
    "briar_sickle": ("kama", ["tconstruct:tilling", "tconstruct:shears", "tconstruct:harvest", "tconstruct:expanded"],
                     1, [hx("earth_node"), hx("rabbage")]),
    "kelpweave_blade": ("sword", ["exile_tinkers:tide_lunge"], 1, [hx("water_node"), hx("siren_paste"), hx("siren_kelp")]),
    "cinderhew": ("hand_axe", ["tconstruct:stripping", "tconstruct:fiery", "tconstruct:throwing"], 1,
                  [hx("fire_node"), hx("sunfire_tomato"), hx("tree_resin")]),
    "rootshaper": ("pickadze", ["tconstruct:pathing", "tconstruct:expanded"], 1,
                   [hx("earth_node"), hx("dream_paste"), hx("tree_resin")]),
    "thornbow": ("longbow", ["exile_tinkers:thornshot"], 1, [hx("earth_node"), hx("rabbage"), hx("witchweed")]),
}
# Better Combat swings: Tinkers tools carry their attributes on the stack, so its name-matching fallback skips them.
SWINGS = {"athame": "dagger", "briar_sickle": "sickle", "kelpweave_blade": "sword", "cinderhew": "axe"}
SLOT = {"helmet": "helmet", "chestplate": "chestplate", "leggings": "leggings", "boots": "boots"}
# set -> ({slot: piece}, born traits, act, fittings)
HOOD = {"helmet": "hood", "chestplate": "mantle", "leggings": "bindings", "boots": "footwraps"}
ARMOUR = {
    "bloomwrap": ({s: f"bloomwrap_{p}" for s, p in {"helmet": "hat", "chestplate": "robes", "leggings": "leggings",
                                                    "boots": "boots"}.items()},
                  ["tconstruct:thorns", "tconstruct:knockback_resistance"], 1,
                  [hx("earth_node"), {"item": "minecraft:moss_block"}, hx("rabbage"), SILK]),
    "silkweave": ({s: f"silkweave_{p}" for s, p in HOOD.items()}, ["tconstruct:magic_protection"], 1,
                  [SILK, SILK, {"tag": "minecraft:wool"}]),
    "moonweave": ({s: f"moonweave_{p}" for s, p in HOOD.items()},
                  ["tconstruct:magic_protection", "exile_tinkers:moonwoven"], 4,
                  [hx("celestial_crystal"), {"item": "minecraft:phantom_membrane"}, SILK]),
    "bogshade": ({"boots": "bogshade_boots"}, ["tconstruct:depth_strider", "tconstruct:soulspeed"], 1,
                 [hx("water_node"), {"item": "minecraft:kelp"}, SILK]),
    "ghostveil": ({"chestplate": "ghostveil"}, ["exile_tinkers:veiled"], 1, [hx("ghost_fern"), hx("ghost_fern"), SILK]),
}
TRAITS = {  # data-only traits; tide_lunge and ritual_edge are code
    "thornshot": [{"type": "tconstruct:infinity", "ammo": "minecraft:arrow", "check_standard_arrows": False,
                   "durability_usage": 1},
                  {"type": "tconstruct:weapon_mob_effect", "effect": "hexalia:bleeding",
                   "hooks": ["tconstruct:projectile_hit"], "level": {"flat": 1.0}, "time": {"flat": 120.0}}],
    "veiled": [], "moonwoven": [],
}


def read(path):
    with open(path) as f:
        return json.load(f)


def w(path, obj):
    p = os.path.join(R, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def define(base, traits, slots):
    d = copy.deepcopy(base)
    mods = [m for m in d["modules"] if m["type"] not in ("tconstruct:traits", "tconstruct:max_tier")]
    for m in mods:
        if m["type"] == "tconstruct:modifier_slots":
            m["slots"] = slots
    mods.append({"type": "tconstruct:traits", "traits": [{"name": t, "level": 1} for t in traits]})
    d["modules"] = mods
    return d


def parts(definition):
    ps = next(m for m in definition["modules"] if m["type"] == "tconstruct:part_stats")["parts"]
    return [p if isinstance(p, str) else p["item"] for p in ps]


def plan(name, definition, act, skill, fittings):
    w(f"data/exile_tinkers/exile_tinkers/prefab_plans/{name}.json",
      {"output": f"exile_tinkers:{name}", "act": act, "skill": skill, "parts": parts(definition), "fittings": fittings})


def tags_holding(root, item):
    """Every item tag file under root (a data folder) whose values hold item, as paths relative to root."""
    out = []
    for p in glob.glob(os.path.join(root, "*/tags/item/**/*.json"), recursive=True):
        if item in [v if isinstance(v, str) else v.get("id") for v in read(p).get("values", [])]:
            out.append(os.path.relpath(p, root))
    return out


def join_tags(item, template_root, template):
    for rel in tags_holding(template_root, template):
        path = os.path.join(R, "data", rel)
        d = read(path) if os.path.exists(path) else {"values": []}
        if item not in d["values"]:
            d["values"].append(item)
        w(os.path.join("data", rel), d)


def main():
    tc_defs = os.path.join(TC, "data/tconstruct/tinkering/tool_definitions")
    for name, (base, traits, act, fit) in TOOLS.items():
        d = read(os.path.join(tc_defs, base + ".json"))
        slots = {"upgrades": 1} if base == "longbow" else {"upgrades": 2}
        d = define(d, traits, slots)
        if name == "cinderhew":  # thrown: the javelin's ranged stats, which its parts don't give
            next(m for m in d["modules"] if m["type"] == "tconstruct:base_stats")["stats"].update(
                {"tconstruct:velocity": 1.0, "tconstruct:accuracy": 0.75})
        w(f"data/exile_tinkers/tinkering/tool_definitions/{name}.json", d)
        plan(name, d, act, "smithing", fit)
        w(f"assets/exile_tinkers/models/item/{name}.json", {"parent": f"{H}:item/{name}"})
        join_tags(f"exile_tinkers:{name}", os.path.join(TC, "data"), f"tconstruct:{base}")
        if name in SWINGS:
            w(f"data/exile_tinkers/weapon_attributes/{name}.json", {"parent": f"bettercombat:{SWINGS[name]}"})
    own = os.path.join(R, "data")
    fur_model = read(os.path.join(R, "assets/exile_tinkers/tinkering/armor_models/fur.json"))
    lengthens = []
    for set_name, (pieces, traits, act, fit) in ARMOUR.items():
        w(f"assets/exile_tinkers/tinkering/armor_models/{set_name}.json", fur_model)
        for slot, piece in pieces.items():
            d = define(read(os.path.join(R, f"data/exile_tinkers/tinkering/tool_definitions/fur_{slot}.json")),
                       traits, {"defense": 2, "upgrades": 1})
            w(f"data/exile_tinkers/tinkering/tool_definitions/{piece}.json", d)
            plan(piece, d, act, "tailoring", fit)
            w(f"assets/exile_tinkers/models/item/{piece}.json", {"parent": f"{H}:item/{piece}"})
            join_tags(f"exile_tinkers:{piece}", own, f"exile_tinkers:fur_{slot}")
            if set_name == "moonweave":
                lengthens.append(f"exile_tinkers:{piece}")
    w("data/exile_core/tags/item/lengthens_brews.json", {"values": lengthens})
    for t, modules in TRAITS.items():
        w(f"data/exile_tinkers/tinkering/modifiers/{t}.json",
          {"level_display": "tconstruct:single_level", "modules": modules})


if __name__ == "__main__":
    main()
