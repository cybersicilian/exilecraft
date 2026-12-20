"""Ice and Fire's gear as Tinkers prefabs (Ian, 2026-12-06, "Prefab sets first"; #2496, ledger dragons.csv).

Same shape as gen_hexalia_prefabs.py: each piece is a Tinkers tool or armour piece of one fixed design (prefab/Prefabs
registers the items), with fewer slots (tools 2 upgrades; armour 2 defense and 1 upgrade) and born traits carrying the
set's verb. It is built on the assembly bench from a prefab plan: the base tool's parts plus Ice and Fire's own drops as
fittings. Tools draw with Ice and Fire's item models (`iceandfire:item/<id>`); armour wears Ice and Fire's models as
looks (Prefabs.Set.worn), and Tinkers' plate armour when the mod is absent. Every trait is a stock Tinkers one or one
of ours already in data/exile_tinkers/tinkering/modifiers.

Writes tool definitions, prefab plans, item models, armour models, tags, weapon attributes. Lang goes into en_us.json
(`--lang`). Run from the repo root against an extracted Neo Tinkers jar (data/tconstruct/tinkering and tags):
    python3 mods/exile-tinkers/tools/gen_iceandfire_prefabs.py <extracted jar> mods/exile-tinkers/src/main/resources
The Java side is the SETS and TOOLS tables in prefab/Prefabs.java; `--names` prints them from this file.
"""
import copy, glob, json, os, sys

I = "iceandfire"
SLOTS = ["helmet", "chestplate", "leggings", "boots"]
ELEMENTS = ["fire", "ice", "lightning"]


def ia(i):
    return {"item": f"{I}:{i}"}


def anyof(items):
    return [ia(i) for i in items]


# --- tools: name -> (Tinkers base, born traits, act, skill, fittings, lang name, description)
DRAGONSTEEL_BASE = {"sword": "sword", "axe": "hand_axe", "pickaxe": "pickaxe", "shovel": "pickadze", "hoe": "kama"}
WEAPON_TRAIT = {"fire": ["tconstruct:fiery"], "ice": ["tconstruct:freezing"], "lightning": ["tconstruct:shock"]}
ARMOUR_TRAIT = {"fire": ["tconstruct:fire_protection", "tconstruct:flame_barrier"],
                "ice": ["tconstruct:freezing", "tconstruct:snowdrift"],
                "lightning": ["exile_tinkers:lightning_rod", "tconstruct:magic_protection"]}
VERB = {"fire": "Sets what it strikes alight.", "ice": "Chills what it strikes.",
        "lightning": "Shocks what it strikes, wet things worst."}
ARMOUR_VERB = {"fire": "Turns fire aside and scorches what strikes it.", "ice": "Chills what strikes it and lays snow where it steps.",
               "lightning": "Draws lightning and turns magic aside."}

TOOLS = {}
for el in ELEMENTS:
    for kind, base in DRAGONSTEEL_BASE.items():
        TOOLS[f"dragonsteel_{el}_{kind}"] = (
            base, WEAPON_TRAIT[el], 8, "smithing",
            [ia(f"dragonsteel_{el}_ingot"), ia(f"dragonsteel_{el}_ingot"), ia(f"{el}_dragon_blood")],
            f"Dragonsteel {kind.capitalize()} ({el.capitalize()})", f"Quenched in dragon blood. {VERB[el]}")
TOOLS.update({
    "dragonbone_sword": ("sword", ["tconstruct:sturdy"], 5, "smithing", [ia("dragonbone"), ia("dragonbone"), {"tag": "iceandfire:scales/dragon"}],
                         "Dragonbone Sword", "Bone that does not break against dragon hide."),
    "stymphalian_bird_dagger": ("dagger", ["tconstruct:swiftstrike"], 3, "smithing",
                                [ia("stymphalian_bird_feather"), ia("stymphalian_bird_feather")], "Stymphalian Dagger",
                                "A metal feather's edge; quick."),
    "hippogryph_sword": ("sword", ["tconstruct:sweeping_edge"], 3, "smithing", [ia("hippogryph_talon"), ia("hippogryph_talon")],
                         "Hippogryph Sword", "Cuts a wide arc."),
    "amphithere_macuahuitl": ("sword", ["tconstruct:severing"], 3, "smithing",
                              [ia("amphithere_feather"), ia("amphithere_feather")], "Amphithere Macuahuitl",
                              "Obsidian teeth that sever."),
    "ghost_sword": ("sword", ["tconstruct:smite"], 3, "smithing", [ia("ghost_ingot"), ia("ectoplasm")], "Ghost Sword",
                    "Hurts the dead."),
    "tide_trident": ("javelin", ["tconstruct:impaling"], 5, "smithing", [ia("sea_serpent_fang"), ia("sea_serpent_fang")],
                     "Tide Trident", "Thrown; deadliest in water."),
    "dread_sword": ("sword", ["tconstruct:necrotic"], 6, "smithing", [ia("dread_shard"), ia("dread_shard")], "Dread Sword",
                    "Drinks life from what it cuts."),
    "dread_knight_sword": ("sword", ["tconstruct:necrotic"], 6, "smithing", [ia("dread_shard"), ia("dread_shard")],
                           "Dread Knight's Sword", "Drinks life from what it cuts."),
    "dread_queen_sword": ("sword", ["tconstruct:withered"], 6, "smithing", [ia("dread_shard"), ia("dread_shard")],
                          "Dread Queen's Sword", "Withers what it cuts."),
    "troll_weapon_axe": ("broad_axe", ["tconstruct:jagged"], 3, "smithing", [ia("troll_tusk"), ia("troll_tusk")],
                         "Troll Axe", "Rough and heavy."),
    "troll_weapon_hammer": ("sledge_hammer", ["tconstruct:knockback"], 3, "smithing", [ia("troll_tusk"), ia("troll_tusk")],
                            "Troll Hammer", "Throws what it hits."),
    "troll_weapon_column": ("cleaver", ["tconstruct:knockback"], 3, "smithing", [ia("troll_tusk"), ia("troll_tusk")],
                            "Troll Column", "A stone column for a club."),
    "troll_weapon_trunk": ("cleaver", ["tconstruct:jagged"], 3, "smithing", [ia("troll_tusk"), ia("troll_tusk")],
                           "Troll Trunk", "A whole trunk for a club."),
    # the rest of the pieces (#2496, every piece per #1497): dragonbone's tools and bow, the blooded swords
    "dragonbone_bow": ("longbow", ["tconstruct:power"], 5, "smithing", [ia("dragonbone"), ia("dragonbone"), {"tag": "iceandfire:scales/dragon"}],
                       "Dragonbone Bow", "Bone that bends and does not break; its arrows strike harder."),
})
DRAGONBONE_BASE = {"pickaxe": "pickaxe", "axe": "hand_axe", "shovel": "pickadze", "hoe": "kama"}
for kind, base in DRAGONBONE_BASE.items():
    TOOLS[f"dragonbone_{kind}"] = (base, ["tconstruct:sturdy"], 5, "smithing", [ia("dragonbone"), ia("dragonbone")],
                                   f"Dragonbone {kind.capitalize()}", "Bone that does not break against stone or hide.")
for el in ELEMENTS:
    TOOLS[f"dragonbone_sword_{el}"] = (
        "sword", ["tconstruct:sturdy"] + WEAPON_TRAIT[el], 5, "smithing",
        [ia("dragonbone"), ia("dragonbone"), ia(f"{el}_dragon_blood")],
        f"Dragonbone Sword ({el.capitalize()})", f"Bone blooded in {'an' if el[0] in 'aeiou' else 'a'} {el} dragon's blood. {VERB[el]}")
# Death worm gauntlets (#2496): the worm's tongue on a fishing rod's frame; it hooks a creature and drags it in
for c in ("red", "white", "yellow"):
    TOOLS[f"deathworm_gauntlet_{c}"] = (
        "fishing_rod", ["tconstruct:fishing"], 2, "smithing",
        [ia("deathworm_tounge"), ia(f"deathworm_chitin_{c}"), ia(f"deathworm_chitin_{c}")],
        f"Death Worm Gauntlet ({c.capitalize()})", "Lashes out a worm's tongue that hooks a creature and drags it in.")

# --- staffs: vessels (exile_tinkers:staff's parts), two-handed, casting the deck laid in them; born Blighted
STAFFS = {
    "lich_staff": (["exile_tinkers:blighted"], 6, "arcana", [ia("dread_shard"), ia("dread_shard"), ia("dread_shard")],
                   "Lich Staff", "A staff: casts the deck laid in it. Blood spells wither what they hit."),
    "dread_queen_staff": ([("exile_tinkers:blighted", 2)], 6, "arcana",
                          [ia("dread_shard"), ia("dread_shard"), ia("dread_key")], "Dread Queen's Staff",
                          "A staff: casts the deck laid in it. Blood spells wither what they hit, hard."),
}
SWINGS = {"sword": "sword", "fishing_rod": None, "dagger": "dagger", "hand_axe": "axe", "broad_axe": "axe", "sledge_hammer": "hammer",
          "cleaver": "claymore", "javelin": "spear"}  # as Tinkers' own cleaver and javelin swing (#1813)

# --- armour sets: set -> (piece names by slot, born traits, act, skill, fittings, lang name, description)
ARMOUR = {}
for el in ELEMENTS:
    ARMOUR[f"dragonsteel_{el}"] = (
        {s: f"dragonsteel_{el}_{s}" for s in SLOTS}, ARMOUR_TRAIT[el], 8, "smithing",
        [ia(f"dragonsteel_{el}_ingot"), ia(f"dragonsteel_{el}_ingot"), ia(f"{el}_dragon_blood")],
        f"Dragonsteel ({el.capitalize()})", ARMOUR_VERB[el])
ARMOUR["dragonscale"] = ({s: f"dragon_{s}" for s in SLOTS}, ["tconstruct:fire_protection", "tconstruct:magic_protection"],
                         5, "smithing", [{"tag": "iceandfire:scales/dragon"}, {"tag": "iceandfire:scales/dragon"}, {"tag": "iceandfire:scales/dragon"}], "Dragon Scale",
                         "Turns fire and magic aside.")
ARMOUR["sea_serpent"] = ({s: f"sea_serpent_{s}" for s in SLOTS}, ["tconstruct:respiration", "tconstruct:depth_strider"], 5,
                         "smithing", [anyof([f"sea_serpent_scales_{c}" for c in
                                             ("blue", "bronze", "deepblue", "green", "purple", "red", "teal")])] * 3,
                         "Sea Serpent", "Breathe and swim deep. Any colour of scale.")
for c in ("red", "white", "yellow"):
    ARMOUR[f"deathworm_{c}"] = ({s: f"deathworm_{c}_{s}" for s in SLOTS},
                                ["tconstruct:swift_sneak", "tconstruct:melee_protection"], 2, "smithing",
                                [ia(f"deathworm_chitin_{c}")] * 3, f"Death Worm ({c.capitalize()})",
                                "Quiet on sand; turns blows aside.")
for c in ("forest", "frost", "mountain"):
    ARMOUR[f"troll_leather_{c}"] = ({s: f"{c}_troll_leather_{s}" for s in SLOTS},
                                    ["tconstruct:revitalizing", "tconstruct:knockback_resistance"], 3, "tailoring",
                                    [ia(f"troll_leather_{c}")] * 3, f"Troll Leather ({c.capitalize()})",
                                    "Mends slowly; hard to knock back.")
# The Ice and Fire item each piece draws as (item model, and its look in prefab/Prefabs.java), where its name isn't one:
# the scale sets take any colour of scale and wear one colour's pieces, red dragon and blue sea serpent (#2566)
LOOK = {**{f"dragon_{s}": f"armor_red_{s}" for s in SLOTS}, **{f"sea_serpent_{s}": f"tide_blue_{s}" for s in SLOTS}}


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
    mods.append({"type": "tconstruct:traits", "traits": [
        {"name": t, "level": 1} if isinstance(t, str) else {"name": t[0], "level": t[1]} for t in traits]})
    d["modules"] = mods
    return d


def parts(definition):
    ps = next(m for m in definition["modules"] if m["type"] == "tconstruct:part_stats")["parts"]
    return [p if isinstance(p, str) else p["item"] for p in ps]


def plan(name, definition, act, skill, fittings):
    w(f"data/exile_tinkers/exile_tinkers/prefab_plans/{name}.json",
      {"output": f"exile_tinkers:{name}", "act": act, "skill": skill, "parts": parts(definition), "fittings": fittings})


def join_tags(item, root, template):
    for p in glob.glob(os.path.join(root, "*/tags/item/**/*.json"), recursive=True):
        if template in [v if isinstance(v, str) else v.get("id") for v in read(p).get("values", [])]:
            rel = os.path.join("data", os.path.relpath(p, root))
            path = os.path.join(R, rel)
            d = read(path) if os.path.exists(path) else {"values": []}
            if item not in d["values"]:
                d["values"].append(item)
            w(rel, d)


def main():
    tc_defs = os.path.join(TC, "data/tconstruct/tinkering/tool_definitions")
    lang = {}
    for name, (base, traits, act, skill, fit, title, desc) in TOOLS.items():
        d = define(read(os.path.join(tc_defs, base + ".json")), traits,
                   {"upgrades": 1} if base == "longbow" else {"upgrades": 2})
        w(f"data/exile_tinkers/tinkering/tool_definitions/{name}.json", d)
        plan(name, d, act, skill, fit)
        w(f"assets/exile_tinkers/models/item/{name}.json", {"parent": f"{I}:item/{name}"})
        join_tags(f"exile_tinkers:{name}", os.path.join(TC, "data"), f"tconstruct:{base}")
        if SWINGS.get(base):
            w(f"data/exile_tinkers/weapon_attributes/{name}.json", {"parent": f"bettercombat:{SWINGS[base]}"})
        lang[f"item.exile_tinkers.{name}"] = title
        lang[f"item.exile_tinkers.{name}.description"] = desc
    own = os.path.join(R, "data")
    for name, (traits, act, skill, fit, title, desc) in STAFFS.items():
        d = define(read(os.path.join(own, "exile_tinkers/tinkering/tool_definitions/staff.json")), traits, {"upgrades": 2})
        w(f"data/exile_tinkers/tinkering/tool_definitions/{name}.json", d)
        plan(name, d, act, skill, fit)
        w(f"assets/exile_tinkers/models/item/{name}.json", {"parent": f"{I}:item/{name}"})
        join_tags(f"exile_tinkers:{name}", own, "exile_tinkers:staff")
        lang[f"item.exile_tinkers.{name}"] = title
        lang[f"item.exile_tinkers.{name}.description"] = desc
    lang["modifier.exile_tinkers.blighted"] = "Blighted"
    lang["modifier.exile_tinkers.blighted.flavor"] = "The dead's own rot"
    lang["modifier.exile_tinkers.blighted.description"] = ("On a wand or staff: blood spells wither what they hit for 4 "
                                                           "seconds, one level of wither for each level.")
    divine_model = read(os.path.join(R, "assets/exile_tinkers/tinkering/armor_models/divine.json"))
    for set_name, (pieces, traits, act, skill, fit, title, desc) in ARMOUR.items():
        w(f"assets/exile_tinkers/tinkering/armor_models/{set_name}.json", divine_model)
        for slot, piece in pieces.items():
            d = define(read(os.path.join(R, f"data/exile_tinkers/tinkering/tool_definitions/divine_{slot}.json")),
                       traits, {"defense": 2, "upgrades": 1})
            w(f"data/exile_tinkers/tinkering/tool_definitions/{piece}.json", d)
            plan(piece, d, act, skill, fit)
            w(f"assets/exile_tinkers/models/item/{piece}.json", {"parent": f"{I}:item/{LOOK.get(piece, piece)}"})
            join_tags(f"exile_tinkers:{piece}", own, f"exile_tinkers:divine_{slot}")
            lang[f"item.exile_tinkers.{piece}"] = f"{title} {slot.capitalize()}"
            lang[f"exile_tinkers.look.{I}.{LOOK.get(piece, piece)}"] = f"{title} {slot.capitalize()}"   # tooltip (#2566)
            lang[f"item.exile_tinkers.{piece}.description"] = desc
    path = os.path.join(R, "assets/exile_tinkers/lang/en_us.json")
    d = read(path)
    d.update({k: v for k, v in lang.items() if k not in d})
    with open(path, "w") as f:
        json.dump(d, f, indent=2, ensure_ascii=False)
        f.write("\n")


if __name__ == "__main__":
    if sys.argv[1] == "--names":
        print("TOOLS", list(TOOLS))
        print("STAFFS", list(STAFFS))
        print("SETS", {k: list(v[0].values()) for k, v in ARMOUR.items()})
        sys.exit(0)
    TC, R = sys.argv[1], sys.argv[2]
    main()
