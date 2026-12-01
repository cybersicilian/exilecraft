#!/usr/bin/env python3
"""Writes the class tool types' data (#542, docs/progression/combat-classes.md).

Run from the repo root: python3 -I mods/exile-tinkers/tools/gen_class_tools.py [--check]

Each tool is built from Tinkers' own parts (no new part items or casts) and carries its verb as a born trait:
the sling slings (classtools/SlingingModifier), the mace dents, the whip marks, the Brass horn calls, the Lute holds a
song; the throwing knife and the chakram are thrown by Tinkers' `throwing` trait (Exile Core's techniques time the
release) and the chakram comes back (`loyal`). Writes, under mods/exile-tinkers/src/main/resources:
  tool definitions, station layouts and tool-building recipes (also the spear's and warhammer's, which had none),
  item models, Better Combat weapon attributes, Tinkers' modifiable tags, Apotheosis bridge categories and en_us
  names. Sprites are part_art.py's (class_tool_art.py); gen_part_sprites.py recolours them.
Exile Core's skill tags (weapons/blunt, blades, whips) are written too, under mods/exile-core.
"""
from __future__ import annotations

import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../.."))
RES = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources")
NS = "exile_tinkers"

T = "tconstruct:"
# name: (parts [(tinkers part, model texture name)], base stats, traits, layout slots, extra)
TOOLS: dict[str, dict] = {
    "sling": {
        "parts": [("bowstring", "cord"), ("bow_grip", "pouch")],
        "stats": {"projectile_damage": 2.0, "velocity": 1.0, "accuracy": 0.75, "draw_speed": 1.0},
        "traits": ["exile_tinkers:slinging"], "act": 0, "skill": "archery", "melee": False, "ranged": True,
        "name": "Sling", "desc": "A cord and pouch. Hold use to whirl it and let go to loose a stone (a loose rock or cobblestone) "
        "from your ammo slot or bag; the longer the whirl, the harder it flies. Stones that hit a block can be "
        "picked up again. Trains Archery.",
    },
    "quarterstaff": {
        "parts": [("tool_binding", "top"), ("tool_binding", "bottom"), ("tool_handle", "haft")],
        "stats": {"attack_damage": 2.0, "attack_speed": 1.6, "block_amount": 10.0},
        "traits": ["tconstruct:blocking"], "act": 0, "skill": "warrior", "melee": True, "kind": "blunt",
        "bettercombat": {"parent": "bettercombat:battlestaff"},
        "name": "Quarterstaff", "desc": "A shod haft for both hands. Quick strikes from either end, and hold use "
        "to parry. Trains Warrior (blunt).",
    },
    "mace": {
        "parts": [("hammer_head", "head"), ("tool_handle", "handle")],
        "stats": {"attack_damage": 4.0, "attack_speed": 0.9},
        "traits": ["exile_tinkers:denting"], "act": 1, "skill": "warrior", "melee": True, "kind": "blunt",
        "bettercombat": {"parent": "bettercombat:mace"},
        "name": "Mace", "desc": "A flanged head on a short haft, one-handed. A full hit dents the foe's armour, so "
        "the next blows land harder. Trains Warrior (blunt).",
    },
    "throwing_knife": {
        "parts": [("small_blade", "blade"), ("bow_grip", "grip")],
        "stats": {"attack_damage": 2.0, "attack_speed": 1.8},
        "traits": ["tconstruct:throwing"], "act": 1, "skill": "throwing", "melee": True, "kind": "blades",
        "bettercombat": {"parent": "bettercombat:dagger"},
        "name": "Throwing Knife", "desc": "A balanced blade with no guard. Hold use and let go to throw it; pick it "
        "up where it lands. Trains Throwing.",
    },
    "chakram": {
        "parts": [("small_blade", "front"), ("small_blade", "back"), ("bow_grip", "grip")],
        "stats": {"attack_damage": 2.5, "attack_speed": 1.4},
        "traits": ["tconstruct:throwing", "tconstruct:loyal"], "act": 2, "skill": "throwing", "melee": True,
        "kind": "blades", "bettercombat": {"parent": "bettercombat:sickle"},
        "name": "Chakram", "desc": "A sharpened ring. Thrown, it flies out and comes back to your hand. Trains "
        "Throwing.",
    },
    "whip": {
        "parts": [("bowstring", "lash"), ("tool_handle", "handle"), ("tool_binding", "binding")],
        "stats": {"attack_damage": 2.0, "attack_speed": 1.3},
        "traits": ["tconstruct:reach", "exile_tinkers:marking"], "act": 1, "skill": "summoning", "melee": True,
        "kind": "whips", "bettercombat": {"parent": "bettercombat:rapier", "attributes": {"attack_range": 4.5}},
        "name": "Whip", "desc": "A lash on a stiff handle that reaches further than a blade. Its crack marks a foe: "
        "everything you own nearby (constructs, tamed beasts) turns on it, and it glows a while. Trains Summoning.",
    },
    "brass_horn": {
        "parts": [("round_plate", "bell"), ("tool_binding", "reed")],
        "stats": {}, "traits": ["exile_tinkers:call"], "act": 1, "skill": "performance", "melee": False,
        "name": "Brass Horn", "desc": "A call. One blast rallies everyone in earshot (Strength for ten seconds), then "
        "the horn rests. Trains Performance, more for a bigger audience.",
    },
    "lute": {
        "parts": [("large_plate", "body"), ("bowstring", "strings")],
        "stats": {}, "traits": ["exile_tinkers:song"], "act": 4, "skill": "performance", "melee": False,
        "name": "Lute", "desc": "A held song. While you keep playing, everyone in earshot mends; stop and it fades. "
        "Trains Performance, more for a bigger audience.",
    },
}
MODIFIERS = {
    "slinging": ("Slinging", "Whirl and let fly", "Hold use to whirl a stone from the ammo slot or bag, let go to loose it."),
    "denting": ("Denting", "Flanges bite", "A full hit dents the foe's armour (less armour per dent, up to four) for ten seconds."),
    "marking": ("Marking", "Crack and point", "A hit marks the foe: mobs you own nearby turn on it, and it glows a while."),
    "call": ("Call", "One blast", "Use to rally everyone in earshot with Strength; then the horn rests for thirty seconds."),
    "song": ("Song", "Keep playing", "Hold use to play: everyone in earshot regenerates while the song lasts."),
}
# Station slot positions by part count, as Tinkers' own two- and three-part layouts.
SLOTS = {2: [(44, 29), (21, 52)], 3: [(48, 26), (31, 44), (14, 62)]}

out: dict[str, object] = {}


def put(path: str, data: object) -> None:
    out[path] = data


def tag_add(path: str, ids: list[str]) -> None:
    full = os.path.join(path)
    data = json.load(open(full)) if os.path.exists(full) else {"values": []}
    if full in out:
        data = out[full]
    for i in ids:
        if i not in data["values"]:
            data["values"].append(i)
    put(full, data)


def definition(spec: dict) -> dict:
    parts = [T + p for p, _ in spec["parts"]]
    mods: list[dict] = [
        {"type": "tconstruct:part_stats", "parts": parts, "primary_part": 0},
        {"type": "tconstruct:default_materials", "materials": [{"type": "tconstruct:random", "tier": 1} for _ in parts]},
    ]
    if spec["stats"]:
        mods.append({"type": "tconstruct:base_stats", "stats": {T + k: v for k, v in spec["stats"].items()}})
    mods.append({"type": "tconstruct:modifier_slots", "slots": {"abilities": 1, "upgrades": 2 if not spec["melee"] else 3}})
    mods.append({"type": "tconstruct:traits", "traits": [{"level": 1, "name": t} for t in spec["traits"]]})
    mods.append({"type": "tconstruct:fixed_material_name", "index": 0})
    return {"modules": mods}


def layout(name: str, spec: dict, index: int) -> dict:
    slots = [{"filter": {"item": T + p}, "icon": T + p, "translation_key": f"item.tconstruct.{p}", "x": x, "y": y}
             for (p, _), (x, y) in zip(spec["parts"], SLOTS[len(spec["parts"])])]
    return {"icon": {"item": f"{NS}:{name}"}, "input_slots": slots, "sortIndex": 41 + index,
            "translation_key": f"item.{NS}.{name}"}


def model(name: str, spec: dict) -> dict:
    textures = {tex: f"{NS}:item/tool/{name}/{tex}" for _, tex in spec["parts"]}
    return {"loader": "tconstruct:tool", "parent": "minecraft:item/handheld", "textures": textures,
            "parts": [{"name": tex, "index": i} for i, (_, tex) in enumerate(spec["parts"])]}


def build() -> None:
    lang: dict[str, str] = {}
    for i, (name, spec) in enumerate(TOOLS.items()):
        tid = f"{NS}:{name}"
        put(f"{RES}/data/{NS}/tinkering/tool_definitions/{name}.json", definition(spec))
        put(f"{RES}/data/{NS}/tinkering/station_layouts/{name}.json", layout(name, spec, i))
        put(f"{RES}/data/{NS}/recipe/tools/building/{name}.json", {"type": "tconstruct:tool_building", "result": tid})
        put(f"{RES}/assets/{NS}/models/item/{name}.json", model(name, spec))
        if "bettercombat" in spec:
            put(f"{RES}/data/{NS}/weapon_attributes/{name}.json", spec["bettercombat"])
        lang[f"item.{NS}.{name}"] = spec["name"]
        lang[f"item.{NS}.{name}.description"] = spec["desc"]
        tags = ["durability", "multipart", "bonus_slots", "interactable/right"]
        tags += ["melee/primary"] if spec["melee"] else []
        tags += ["ranged"] if spec.get("ranged") else []
        for t in tags:
            tag_add(f"{RES}/data/tconstruct/tags/item/modifiable/{t}.json", [tid])
        if "kind" in spec:
            tag_add(f"{CORE}/data/exile_core/tags/item/weapons/{spec['kind']}.json", [tid])
    for tool in ("spear", "warhammer"):  # built nowhere until now: neither had a tool-building recipe
        put(f"{RES}/data/{NS}/recipe/tools/building/{tool}.json", {"type": "tconstruct:tool_building", "result": f"{NS}:{tool}"})
    tag_add(f"{RES}/data/tconstruct/tags/item/modifiable/melee/parry.json", [f"{NS}:quarterstaff"])
    tag_add(f"{RES}/data/{NS}/tags/item/sling_stones.json", [f"#{NS}:loose_rocks", "#c:cobblestones/normal"])
    tag_add(f"{RES}/data/curios/tags/item/ammo.json", [f"#{NS}:sling_stones"])
    cats_path = f"{RES}/data/{NS}/{NS}/bridge/categories.json"
    cats = json.load(open(cats_path))
    for name, spec in TOOLS.items():
        if spec["melee"]:  # the sling and the instruments take no Apotheosis category: no affix pool fits them
            cats[f"{NS}:{name}"] = "apotheosis:melee_weapon"
    put(cats_path, cats)
    for mod, (title, flavor, desc) in MODIFIERS.items():
        lang[f"modifier.{NS}.{mod}"] = title
        lang[f"modifier.{NS}.{mod}.flavor"] = flavor
        lang[f"modifier.{NS}.{mod}.description"] = desc
    lang[f"effect.{NS}.dented"] = "Dented"
    lang[f"entity.{NS}.sling_stone"] = "Sling Stone"
    lang_path = f"{RES}/assets/{NS}/lang/en_us.json"
    current = json.load(open(lang_path))
    current.update(lang)
    put(lang_path, current)


def main(argv: list[str]) -> int:
    build()
    stale = []
    for path, data in out.items():
        text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
        if "--check" in argv:
            if not os.path.exists(path) or open(path).read() != text:
                stale.append(os.path.relpath(path, ROOT))
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as f:
            f.write(text)
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
