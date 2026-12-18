#!/usr/bin/env python3
"""Writes the rod kinds' data (docs/progression/families/fishing.md § Rods; fishing/RodKinds.java).

Run from the repo root: python3 -I mods/exile-tinkers/tools/gen_rods.py [--check] [--preview out.png]

Four rod kinds beside Tinkers' own fishing rod, each built from Tinkers' own parts and told apart by one born trait:
the cane pole keeps its bait, the jig rod brings the bite sooner, the surf rod casts far, the tandem rod lands two
fish. All five rods are born `angling` (the first part's material sets Fishing power), so Tinkers' rod definition is
written here too, as Tinkers ships it plus that trait. Writes, under mods/exile-tinkers/src/main/resources:
  tool definitions, station layouts, tool-building recipes, item models (held, cast, broken), the four data traits,
  Tinkers' modifiable tags, `#tide:casts_tide_hook`, `#c:tools/fishing_rod`, bridge categories and en_us names.

Art: the rods are drawn on Tinkers' own rod, string and hook sprites, which Tinkers ships recoloured for every
material. What tells a kind apart is one small layer of its own, written here as a pixel map in Tinkers' part greys
(a layer with a part index is tinted by that part's material; the jig is a fixed colour). Own drawn art is owed.
"""
from __future__ import annotations

import json
import os
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../.."))
RES = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources")
NS = "exile_tinkers"
T = "tconstruct:"
ROD = "tconstruct:item/tool/fishing_rod/"

# name: parts [(tinkers part, slot x, slot y)], the hook's part index, durability factor, the kind's trait, layers.
# A layer is (texture name, part index or None, texture for held / cast / broken; None leaves the layer out).
KINDS: dict[str, dict] = {
    "cane_pole": {
        "parts": [("tool_handle", 28, 38), ("bowstring", 50, 38), ("arrow_head", 50, 58)],
        "hook": 2, "durability": 1.0, "trait": "thrifty", "act": 0,
        "layers": [("pole", 0, ("own:pole", "own:pole", "own:pole")),
                   ("string", 1, (ROD + "string", ROD + "string_cast", ROD + "string_broken")),
                   ("hook", 2, ("own:hook", None, None))],
        "name": "Cane Pole",
        "desc": "A pole, a line and a hook. A fish leaves the bait on half the time. Casts short.",
    },
    "jig_rod": {
        "parts": [("bow_grip", 28, 38), ("bowstring", 50, 38), ("arrow_head", 50, 58)],
        "hook": 2, "durability": 1.5, "trait": "jigging", "act": 2,
        "layers": [("rod", 0, (ROD + "rod", ROD + "rod", ROD + "rod")),
                   ("string", 1, (ROD + "string", ROD + "string_cast", ROD + "string_broken")),
                   ("hook", 2, (ROD + "hook", ROD + "hook_cast", ROD + "hook_broken")),
                   ("jig", None, ("own:jig", None, None))],
        "name": "Jig Rod",
        "desc": "A short stiff rod worked by hand. Fish bite much sooner.",
    },
    "surf_rod": {
        "parts": [("bow_limb", 10, 20), ("bow_limb", 28, 38), ("bowstring", 50, 38), ("arrow_head", 50, 58)],
        "hook": 3, "durability": 2.0, "trait": "long_cast", "act": 3,
        "layers": [("rod", 0, (ROD + "rod", ROD + "rod", ROD + "rod")),
                   ("butt", 1, ("own:butt", "own:butt", "own:butt")),
                   ("string", 2, (ROD + "string", ROD + "string_cast", ROD + "string_broken")),
                   ("hook", 3, (ROD + "hook", ROD + "hook_cast", ROD + "hook_broken"))],
        "name": "Surf Rod",
        "desc": "Two limbs long. Casts far, to reach deep water from the bank.",
    },
    "tandem_rod": {
        "parts": [("bow_limb", 28, 38), ("bowstring", 50, 38), ("arrow_head", 50, 58), ("arrow_head", 28, 58)],
        "hook": 2, "durability": 1.5, "trait": "tandem", "act": 5,
        "layers": [("rod", 0, (ROD + "rod", ROD + "rod", ROD + "rod")),
                   ("string", 1, (ROD + "string", ROD + "string_cast", ROD + "string_broken")),
                   ("hook", 2, (ROD + "hook", ROD + "hook_cast", ROD + "hook_broken")),
                   ("dropper", 3, ("own:dropper", None, None))],
        "name": "Tandem Rod",
        "desc": "Two hooks on one line. A fish on one brings a second, if bait is left for it.",
    },
}
TRAITS = {
    "angling": ("Angling", "Better rod, better fish",
                "The rod's first part sets Fishing power: 4 for each material tier past the first."),
    "thrifty": ("Thrifty", "No reel to tear it off", "A fish leaves the bait on the hook half the time. Casts short."),
    "jigging": ("Jigging", "Work the lure", "Fish bite sooner, as two levels of lure."),
    "long_cast": ("Long Cast", "Out past the breakers", "Casts over half again as far."),
    "tandem": ("Tandem", "Two hooks, one line",
               "A fish on the line brings a second catch from the same water. It uses the bait again and wears the rod once more."),
}

# Own layers, in Tinkers' part greys (. clear). 16 rows of 16.
G = {".": None, "1": 0x3F, "2": 0x66, "3": 0x8C, "4": 0xB2, "5": 0xD8}
ART = {
    # The cane pole: thinner than a rod, with two joints, and no reel.
    "cane_pole/pole": [
        "................", "................", ".............41.", "............41..", "...........41...", "..........21....",
        ".........41.....", "........41......", ".......41.......", "......21........", ".....41.........", "....41..........",
        "...241..........", "..241...........", "..11............", "................"],
    "cane_pole/hook": [
        "................", "................", "................", "................", "................", "................",
        "................", "................", "................", "................", "................", "................",
        "................", "..........5.5...", "..........45....", "................"],
    # The surf rod's second limb: a long thick butt under the first.
    "surf_rod/butt": [
        "................", "................", "................", "................", "................", "................",
        "................", "................", "........2.......", ".......254......", "......2541......", ".....2541.......",
        "....2441........", "...2441.........", "..2411..........", "..11............"],
    # The tandem rod's second hook, on a dropper off the hanging line.
    "tandem_rod/dropper": [
        "................", "................", "................", "................", "................", "................",
        ".............3..", "..........5.53..", "..........45....", "................", "................", "................",
        "................", "................", "................", "................"],
}
# The jig rod's jig: a painted lead head at the hook, a fixed colour (pack ramps `blood` and `tint_pearl`).
JIG = {"R": (0xB5, 0x2B, 0x2B, 255), "r": (0x7A, 0x1A, 0x1F, 255), "W": (0xF4, 0xF1, 0xE6, 255)}
JIG_ART = [
    "................", "................", "................", "................", "................", "................",
    "................", "................", "................", "................", "................", ".............r..",
    "...........RWr..", "...........rR...", "................", "................"]

out: dict[str, object] = {}
raw: dict[str, str] = {}  # files written as given text
images: dict[str, Image.Image] = {}


def put(path: str, data: object) -> None:
    out[path] = data


def tag_add(path: str, ids: list) -> None:
    data = out[path] if path in out else json.load(open(path)) if os.path.exists(path) else {"replace": False, "values": []}
    have = {v["id"] if isinstance(v, dict) else v for v in data["values"]}
    for i in ids:
        if (i["id"] if isinstance(i, dict) else i) not in have:
            data["values"].append(i)
    put(path, data)


def definition(spec: dict) -> dict:
    parts = [T + p for p, _, _ in spec["parts"]]
    mods: list[dict] = [
        {"type": "tconstruct:part_stats", "parts": parts, "primary_part": 0},
        {"type": "tconstruct:volatile_int", "flag": "tconstruct:hook_material", "value": spec["hook"]},
        {"type": "tconstruct:default_materials", "materials": [{"type": "tconstruct:random", "tier": 1} for _ in parts]},
        {"type": "tconstruct:base_stats", "stats": {"tconstruct:attack_speed": 2.0}},
    ]
    if spec["durability"] != 1.0:
        mods.append({"type": "tconstruct:multiply_stats", "multipliers": {"tconstruct:durability": spec["durability"]}})
    mods += [
        {"type": "tconstruct:modifier_slots", "slots": {"abilities": 1, "upgrades": 3}},
        {"type": "tconstruct:traits", "traits": [{"level": 1, "name": n} for n in
                                                  ("tconstruct:fishing", f"{NS}:angling", f"{NS}:{spec['trait']}")]},
        {"type": "tconstruct:toggleable_set_interaction",
         "interact_modifiers": {"type": "tconstruct:single", "modifier": "tconstruct:fishing"}},
        {"type": "tconstruct:fixed_material_name", "index": 0},
    ]
    return {"modules": mods}


def tinkers_rod() -> dict:
    """Tinkers' own rod as its jar defines it (neotinkers 9674115), born angling too."""
    return {"modules": [
        {"type": "tconstruct:part_stats", "parts": [T + "bow_limb", T + "bowstring", T + "arrow_head"], "primary_part": 0},
        {"type": "tconstruct:volatile_int", "flag": "tconstruct:hook_material", "value": 2},
        {"type": "tconstruct:default_materials", "materials": [{"type": "tconstruct:random", "tier": 1}] * 3},
        {"type": "tconstruct:base_stats", "stats": {"tconstruct:attack_speed": 2.0}},
        {"type": "tconstruct:multiply_stats", "multipliers": {"tconstruct:durability": 1.5}},
        {"type": "tconstruct:modifier_slots", "slots": {"abilities": 1, "upgrades": 3}},
        {"type": "tconstruct:traits", "traits": [{"level": 1, "name": "tconstruct:fishing"},
                                                  {"level": 1, "name": f"{NS}:angling"}]},
        {"type": "tconstruct:toggleable_set_interaction",
         "interact_modifiers": {"type": "tconstruct:single", "modifier": "tconstruct:fishing"}},
        {"type": "tconstruct:fixed_material_name", "index": 0},
    ]}


def layout(name: str, spec: dict, index: int) -> dict:
    slots = [{"filter": {"item": T + p}, "icon": T + p, "translation_key": f"item.tconstruct.{p}", "x": x, "y": y}
             for p, x, y in spec["parts"]]
    return {"icon": {"item": f"{NS}:{name}"}, "input_slots": slots, "sortIndex": 60 + index,
            "translation_key": f"item.{NS}.{name}"}


def model(name: str, spec: dict, state: int, overrides: bool) -> dict:
    layers = [(tex, part, files[state]) for tex, part, files in spec["layers"] if files[state]]
    data: dict = {
        "loader": "tconstruct:tool", "parent": "tconstruct:item/base/rod",
        "textures": {tex: f"{NS}:item/tool/{name}/{file[4:]}" if file.startswith("own:") else file for tex, _, file in layers},
        "parts": [{"name": tex} if part is None else {"name": tex, "index": part} for tex, part, _ in layers],
    }
    if overrides:
        data["overrides"] = [
            {"predicate": {"tconstruct:cast": 1}, "model": f"{NS}:item/tool/{name}/cast"},
            {"predicate": {"tconstruct:broken": 1}, "model": f"{NS}:item/tool/{name}/broken"},
        ]
    return data


def draw() -> None:
    for name, rows in ART.items():
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if G[c] is not None:
                    im.putpixel((x, y), (G[c], G[c], G[c], 255))
        images[f"{RES}/assets/{NS}/textures/item/tool/{name}.png"] = im
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(JIG_ART):
        for x, c in enumerate(row):
            if c in JIG:
                im.putpixel((x, y), JIG[c])
    images[f"{RES}/assets/{NS}/textures/item/tool/jig_rod/jig.png"] = im


def build() -> None:
    lang: dict[str, str] = {}
    ids = [f"{NS}:{name}" for name in KINDS]
    put(f"{RES}/data/tconstruct/tinkering/tool_definitions/fishing_rod.json", tinkers_rod())
    for i, (name, spec) in enumerate(KINDS.items()):
        put(f"{RES}/data/{NS}/tinkering/tool_definitions/{name}.json", definition(spec))
        put(f"{RES}/data/{NS}/tinkering/station_layouts/{name}.json", layout(name, spec, i))
        put(f"{RES}/data/{NS}/recipe/tools/building/{name}.json", {"type": "tconstruct:tool_building", "result": f"{NS}:{name}"})
        put(f"{RES}/assets/{NS}/models/item/{name}.json", model(name, spec, 0, True))
        put(f"{RES}/assets/{NS}/models/item/tool/{name}/cast.json", model(name, spec, 1, False))
        put(f"{RES}/assets/{NS}/models/item/tool/{name}/broken.json", model(name, spec, 2, False))
        lang[f"item.{NS}.{name}"] = spec["name"]
        lang[f"item.{NS}.{name}.description"] = spec["desc"]
    for trait in ("thrifty", "jigging", "long_cast", "tandem"):  # acted on by fishing/RodKinds through Tide's gates
        put(f"{RES}/data/{NS}/tinkering/modifiers/{trait}.json", {"level_display": "tconstruct:no_levels", "modules": []})
    for trait, (title, flavor, desc) in TRAITS.items():
        lang[f"modifier.{NS}.{trait}"] = title
        lang[f"modifier.{NS}.{trait}.flavor"] = flavor
        lang[f"modifier.{NS}.{trait}.description"] = desc
    for t in ("durability", "multipart", "bonus_slots", "fishing_rods", "interactable/dual", "melee/weapon", "ranged/small"):
        tag_add(f"{RES}/data/tconstruct/tags/item/modifiable/{t}.json", ids)
    tag_add(f"{RES}/data/c/tags/item/tools/fishing_rod.json", ids)
    hooks = ["tconstruct:fishing_rod"] + ids  # kept in its own layout: one entry a line, under its comment
    raw[f"{RES}/data/tide/tags/item/casts_tide_hook.json"] = (
        '{\n  "_comment": "Exile Tinkers (#349): the Tinkers rod casts Tide\'s hook (the Tide fork, FORK.md change 5), so it '
        'gets Tide\'s fish tables, minigame and catch gates. The rod kinds (fishing/RodKinds) cast it too.",\n'
        '  "replace": false,\n  "values": [\n'
        + ",\n".join(f'    {{"id": "{i}", "required": false}}' for i in hooks) + "\n  ]\n}\n")
    cats_path = f"{RES}/data/{NS}/{NS}/bridge/categories.json"
    cats = json.load(open(cats_path))
    for i in ids:  # as Tinkers' rod: a tool, so it takes the tool affixes
        cats[i] = "apotheosis:breaker"
    put(cats_path, cats)
    lang_path = f"{RES}/assets/{NS}/lang/en_us.json"
    current = json.load(open(lang_path))
    current.update(lang)
    put(lang_path, current)
    draw()


def preview(path: str) -> None:
    """Each kind's held icon in grey, 1x and 8x on the slot colour, beside Tinkers' own rod."""
    import glob
    jars = sorted(glob.glob(os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/curse.maven/neotinkers-*/*/*/*.jar")))
    import io
    import zipfile
    z = zipfile.ZipFile(jars[-1])

    def tex(file: str, name: str) -> Image.Image:
        if file.startswith("own:"):
            return images[f"{RES}/assets/{NS}/textures/item/tool/{name}/{file[4:]}.png"]
        return Image.open(io.BytesIO(z.read("assets/tconstruct/textures/" + file.split(":")[1] + ".png"))).convert("RGBA")

    kinds = [("fishing_rod", [("rod", 0, (ROD + "rod",)), ("string", 1, (ROD + "string",)), ("hook", 2, (ROD + "hook",))])]
    kinds += [(n, s["layers"]) for n, s in KINDS.items()]
    sheet = Image.new("RGBA", (len(kinds) * 136 + 8, 168), (40, 40, 44, 255))
    for i, (name, layers) in enumerate(kinds):
        icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for _, _, files in layers:
            if files[0]:
                icon.alpha_composite(tex(files[0], name))
        big = icon.resize((128, 128), Image.NEAREST)
        sheet.paste(big, (8 + i * 136, 8), big)
        sheet.paste(icon, (8 + i * 136, 144), icon)
    sheet.save(path)


def main(argv: list[str]) -> int:
    build()
    if "--preview" in argv:
        preview(argv[argv.index("--preview") + 1])
        return 0
    stale = []
    texts = {path: json.dumps(data, indent=2, ensure_ascii=False) + "\n" for path, data in out.items()} | raw
    for path, text in texts.items():
        if "--check" in argv:
            if not os.path.exists(path) or open(path).read() != text:
                stale.append(os.path.relpath(path, ROOT))
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as f:
            f.write(text)
    for path, im in images.items():
        if "--check" in argv:
            if not os.path.exists(path) or list(Image.open(path).convert("RGBA").getdata()) != list(im.getdata()):
                stale.append(os.path.relpath(path, ROOT))
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        im.save(path)
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
