"""Block data for a stone (or any block) family, from the "blocks" section of a family in families.json.

Writes, for every member that is a block and every shape (stairs, slab, wall) of the family's shape bases:
blockstates, block and item models (cube, column, and glow variants with an emissive overlay element), loot tables,
English names, block and item tags, crafting and smelting recipes, the Chipped group, and the family's row in
Exile Core's families manifest. General: everything pack-specific comes from the spec.

Spec ("blocks" in a family):
  loot        "breaker:<item tag>" (drops only with that tool, as Foundry stone) or "plain"
  tags        block tags every block of the family joins (e.g. the Foundry's unbreakable set, mineable/pickaxe)
  shapes      {base block id: shape prefix}: <prefix>_stairs, <prefix>_slab, <prefix>_wall, textured like the base
  drops       {block id: other id}: drops the other unless mined with Silk Touch (stone -> cobbled); or {block id:
              {"item": any id, "min", "max", "fortune"}} for a block that breaks into an item (crystals into raw ore)
  silk        {block id: other id}: what Silk Touch gives instead of the block itself (a find that must not be re-placed)
  smelting    {input id: output id} (an id with a namespace is another mod's: create:cut_asurine_bricks)
  mossy       {mossy id: base id}: base + moss block, shapeless (the base may be another mod's)
  crafting_2x2 {out id: input id}: four inputs in a square make four (stone -> polished, as vanilla)
  stonecutting {input id: [out ids]}: one stonecutter recipe each, two of a slab
  shape_cuts  true: the stonecutter also cuts each shape base into its stairs, slab (two) and wall
  java        a Java source that must register every generated id (checked, never written)
  manifest    {"file": path, "family": "stone", "variant": name, "stairs_of": shape prefix,
               "chisel_variants": block id}: members come from each member's "role"
Members: "block" (registry id), "role" (manifest member), "kind" ("cube" default, "pillar" with "end" texture, or "cluster": a cross
of crystals on any face, as vanilla's amethyst cluster, with a flat item),
"chipped": false to leave a block out of the Chipped group.
"""
from __future__ import annotations

import json
import os

import ctm

DIRS = ("north", "south", "east", "west", "up", "down")
SILK = {"condition": "minecraft:match_tool",
        "predicate": {"predicates": {"minecraft:enchantments": [
            {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}


def title(block_id: str) -> str:
    return " ".join(w.capitalize() for w in block_id.split("_"))


# ---------------------------------------------------------------- models

def cube_model(ns, tex, glow):
    if not glow:
        return {"parent": "minecraft:block/cube_all", "textures": {"all": f"{ns}:{tex}"}}
    return _glow_model(ns, {d: "#all" for d in DIRS}, {"particle": f"{ns}:{tex}", "all": f"{ns}:{tex}",
                                                       "glow": f"{ns}:{tex}_glow"}, {d: "#glow" for d in DIRS})


def column_model(ns, side, end, glow):
    parent = "minecraft:block/cube_column"
    if not glow:
        return {"parent": parent, "textures": {"side": f"{ns}:{side}", "end": f"{ns}:{end}"}}
    faces = {d: ("#end" if d in ("up", "down") else "#side") for d in DIRS}
    glow_faces = {d: "#glow" for d in DIRS if d not in ("up", "down")}
    m = _glow_model(ns, faces, {"particle": f"{ns}:{side}", "side": f"{ns}:{side}", "end": f"{ns}:{end}",
                                "glow": f"{ns}:{side}_glow"}, glow_faces)
    return m


def _glow_model(ns, faces, textures, glow_faces):
    face = lambda key, d: {"texture": key, "cullface": d}  # noqa: E731
    return {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:cutout",
        "textures": textures,
        "elements": [
            {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {d: face(k, d) for d, k in faces.items()}},
            {"from": [0, 0, 0], "to": [16, 16, 16], "shade": False,
             "neoforge_data": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False},
             "faces": {d: face(k, d) for d, k in glow_faces.items()}},
        ],
    }


def tex3(ns, tex):
    t = f"{ns}:{tex}"
    return {"bottom": t, "top": t, "side": t}


# ---------------------------------------------------------------- blockstates

def simple_state(ns, bid):
    return {"variants": {"": {"model": f"{ns}:block/{bid}"}}}


def pillar_state(ns, bid):
    m = f"{ns}:block/{bid}"
    return {"variants": {"axis=y": {"model": m}, "axis=z": {"model": m, "x": 90},
                         "axis=x": {"model": m, "x": 90, "y": 90}}}


def slab_state(ns, bid, full):
    return {"variants": {"type=bottom": {"model": f"{ns}:block/{bid}"},
                         "type=top": {"model": f"{ns}:block/{bid}_top"},
                         "type=double": {"model": f"{ns}:block/{full}"}}}


def stairs_state(ns, bid):
    """Vanilla's stairs table: base turn per facing; bottom left shapes turn 270 more, top right shapes 90 more."""
    m = {"straight": f"{ns}:block/{bid}", "inner": f"{ns}:block/{bid}_inner", "outer": f"{ns}:block/{bid}_outer"}
    base = {"east": 0, "south": 90, "west": 180, "north": 270}
    v = {}
    for facing, y0 in base.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                kind, side = (shape.split("_") + [""])[:2]
                y = y0 + (270 if half == "bottom" and side == "left" else 90 if half == "top" and side == "right" else 0)
                e = {"model": m[kind]}
                if half == "top":
                    e["x"] = 180
                if y % 360:
                    e["y"] = y % 360
                if "x" in e or "y" in e:
                    e["uvlock"] = True
                v[f"facing={facing},half={half},shape={shape}"] = e
    return {"variants": v}


def cluster_state(ns, bid):
    """Vanilla's amethyst cluster table: the crystals stand out from the face they grow on."""
    turns = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
             "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}
    return {"variants": {f"facing={f}": {"model": f"{ns}:block/{bid}", **t} for f, t in turns.items()}}


def wall_state(ns, bid):
    post, side, tall = (f"{ns}:block/{bid}_{s}" for s in ("post", "side", "side_tall"))
    parts = [{"when": {"up": "true"}, "apply": {"model": post}}]
    for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for h, m in (("low", side), ("tall", tall)):
            a = {"model": m, "uvlock": True}
            if y:
                a["y"] = y
            parts.append({"when": {d: h}, "apply": a})
    return {"multipart": parts}


# ---------------------------------------------------------------- loot

def drop_entry(ns, drop):
    """What a block drops without Silk Touch: a block id of this family, or {"item": any id, "min", "max",
    "fortune"} for a find that breaks into something else (a geode's crystals into raw ore)."""
    if isinstance(drop, str):
        return {"type": "minecraft:item", "name": f"{ns}:{drop}"}
    fns = [{"function": "minecraft:set_count", "add": False,
            "count": {"type": "minecraft:uniform", "min": drop.get("min", 1), "max": drop.get("max", 1)}}]
    if drop.get("fortune"):
        fns.append({"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune",
                    "formula": "minecraft:ore_drops"})
    fns.append({"function": "minecraft:explosion_decay"})
    return {"type": "minecraft:item", "name": drop["item"], "functions": fns}


def loot(ns, bid, rule, drop=None, slab=False, silk=None):
    entry = {"type": "minecraft:item", "name": f"{ns}:{silk or bid}"}
    if slab:
        entry["functions"] = [{"function": "minecraft:set_count", "add": False, "count": 2.0, "conditions": [
            {"condition": "minecraft:block_state_property", "block": f"{ns}:{bid}",
             "properties": {"type": "double"}}]}]
    entries = [entry]
    if drop:
        entries = [{"type": "minecraft:alternatives", "children": [dict(entry, conditions=[SILK]), drop_entry(ns, drop)]}]
    conditions = [{"condition": "minecraft:survives_explosion"}]
    if rule.startswith("breaker:"):
        breaker = rule[len("breaker:"):]
        conditions.append({"condition": "minecraft:match_tool", "predicate": {"items": breaker}}
                          if breaker.startswith("#") else {"condition": breaker})
    return {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": entries, "conditions": conditions}]}


# ---------------------------------------------------------------- recipes

def shaped(ns, pattern, key_item, out, count):
    return {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pattern,
            "key": {"#": {"item": f"{ns}:{key_item}"}}, "result": {"id": f"{ns}:{out}", "count": count}}


def stonecut(ns, src, out):
    return {"type": "minecraft:stonecutting", "ingredient": {"item": f"{ns}:{src}"},
            "result": {"id": f"{ns}:{out}", "count": 2 if out.endswith("_slab") else 1}}


def qid(ns, x):
    """An id as written in the spec: another mod's when it names its namespace, else the family's own."""
    return x if ":" in x else f"{ns}:{x}"


def recipes(ns, spec):
    r = {}
    for out, src in spec.get("crafting_2x2", {}).items():
        r[out] = shaped(ns, ["##", "##"], src, out, 4)
    cuts = [(src, out) for src, outs in spec.get("stonecutting", {}).items() for out in outs]
    if spec.get("shape_cuts"):
        cuts += [(base, f"{prefix}_{shape}") for base, prefix in spec.get("shapes", {}).items()
                 for shape in ("stairs", "slab", "wall")]
    for src, out in cuts:
        r[f"{out}_from_{src}_stonecutting"] = stonecut(ns, src, out)
    for base, prefix in spec.get("shapes", {}).items():
        r[f"{prefix}_stairs"] = shaped(ns, ["#  ", "## ", "###"], base, f"{prefix}_stairs", 4)
        r[f"{prefix}_slab"] = shaped(ns, ["###"], base, f"{prefix}_slab", 6)
        r[f"{prefix}_wall"] = shaped(ns, ["###", "###"], base, f"{prefix}_wall", 6)
    for mossy, base in spec.get("mossy", {}).items():
        r[mossy] = {"type": "minecraft:crafting_shapeless", "category": "building",
                    "ingredients": [{"item": qid(ns, base)}, {"item": "minecraft:moss_block"}],
                    "result": {"id": f"{ns}:{mossy}", "count": 1}}
    for src, out in spec.get("smelting", {}).items():
        r[f"{out.split(':')[-1]}_from_smelting"] = {"type": "minecraft:smelting", "category": "blocks",
                                                    "ingredient": {"item": qid(ns, src)},
                                                    "result": {"id": qid(ns, out)}, "experience": 0.1, "cookingtime": 200}
    return r


# ---------------------------------------------------------------- the family

def blocks_of(fam):
    """[(block id, kind, side texture, end texture)] for members, then shapes as (id, shape, base texture, prefix)."""
    out = []
    for m in fam["members"]:
        if "block" in m:
            out.append((m["block"], m.get("kind", "cube"), m["out"], m.get("end", m["out"])))
    for base, prefix in fam["blocks"].get("shapes", {}).items():
        for shape in ("stairs", "slab", "wall"):
            out.append((f"{prefix}_{shape}", shape, f"block/{base}", base))
    return out


def merge_tag(out, path, values):
    """Add values to a tag file, keeping what is there (and its "replace" flag; other namespaces' tags we only
    ever extend, so they get "replace": false)."""
    old = json.load(open(path)) if os.path.exists(path) else {}
    merged = old.get("values", []) + [v for v in values if v not in old.get("values", [])]
    body = {"values": merged}
    if "replace" in old or "/data/minecraft/" in path.replace(os.sep, "/"):
        body = {"replace": old.get("replace", False), "values": merged}
    out.json(path, body)


def merge_lang(out, path, names: dict):
    text = open(path, encoding="utf-8").read()
    existing = json.loads(text)
    missing = {k: v for k, v in names.items() if k not in existing}
    if not missing:
        return
    body = text.rstrip()
    assert body.endswith("}")
    add = ",\n".join(f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in missing.items())
    out.write(path, (body[:-1].rstrip() + ",\n" + add + "\n}\n").encode("utf-8"))


def build(fam: dict, out, tex_dir: str):
    ns, root, spec = fam["namespace"], fam["root"], fam["blocks"]
    assets, data = os.path.join(root, "assets", ns), os.path.join(root, "data", ns)
    glow = lambda tex: os.path.exists(os.path.join(tex_dir, tex + "_glow.png"))  # noqa: E731
    ids, names = [], {}
    connected = {m["out"] for m in fam["members"] if m.get("ctm")}  # Athena connected textures (ctm.py)
    for bid, kind, side, end in blocks_of(fam):
        ids.append(bid)
        names[f"block.{ns}.{bid}"] = title(bid)
        st, md = os.path.join(assets, "blockstates", bid + ".json"), os.path.join(assets, "models", "block")
        if kind == "cube":
            out.json(st, ctm.blockstate(ns, side, simple_state(ns, bid)) if side in connected
                     else simple_state(ns, bid))
            out.json(os.path.join(md, bid + ".json"), cube_model(ns, side, glow(side)))
        elif kind == "pillar":
            out.json(st, pillar_state(ns, bid))
            out.json(os.path.join(md, bid + ".json"), column_model(ns, side, end, glow(side)))
        elif kind == "stairs":
            out.json(st, stairs_state(ns, bid))
            for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
                out.json(os.path.join(md, bid + suffix + ".json"),
                         {"parent": f"minecraft:block/{parent}", "textures": tex3(ns, side)})
        elif kind == "slab":
            out.json(st, slab_state(ns, bid, end))
            out.json(os.path.join(md, bid + ".json"), {"parent": "minecraft:block/slab", "textures": tex3(ns, side)})
            out.json(os.path.join(md, bid + "_top.json"),
                     {"parent": "minecraft:block/slab_top", "textures": tex3(ns, side)})
        elif kind == "cluster":
            out.json(st, cluster_state(ns, bid))
            out.json(os.path.join(md, bid + ".json"), {"parent": "minecraft:block/cross",
                                                       "render_type": "minecraft:cutout",
                                                       "textures": {"cross": f"{ns}:{side}"}})
        elif kind == "wall":
            out.json(st, wall_state(ns, bid))
            for suffix in ("post", "side", "side_tall", "inventory"):
                out.json(os.path.join(md, f"{bid}_{suffix}.json"),
                         {"parent": f"minecraft:block/template_wall_{suffix}" if suffix != "inventory"
                          else "minecraft:block/wall_inventory", "textures": {"wall": f"{ns}:{side}"}})
        item_parent = f"{ns}:block/{bid}_inventory" if kind == "wall" else f"{ns}:block/{bid}"
        out.json(os.path.join(assets, "models", "item", bid + ".json"),
                 {"parent": "minecraft:item/generated", "textures": {"layer0": f"{ns}:{side}"}} if kind == "cluster"
                 else {"parent": item_parent})
        out.json(os.path.join(data, "loot_table", "blocks", bid + ".json"),
                 loot(ns, bid, spec.get("loot", "plain"), spec.get("drops", {}).get(bid), slab=kind == "slab",
                      silk=spec.get("silk", {}).get(bid)))
    for tag in spec.get("tags", []):
        tns, tpath = tag.split(":")
        merge_tag(out, os.path.join(root, "data", tns, "tags", "block", tpath + ".json"), [f"{ns}:{b}" for b in ids])
    for kind, tag in (("stairs", "stairs"), ("slab", "slabs"), ("wall", "walls")):
        members = [f"{ns}:{b}" for b, k, _, _ in blocks_of(fam) if k == kind]
        for reg in ("block", "item"):
            if members:
                merge_tag(out, os.path.join(root, "data", "minecraft", "tags", reg, tag + ".json"), members)
    for name, recipe in recipes(ns, spec).items():
        out.json(os.path.join(data, "recipe", name + ".json"), recipe)
    merge_lang(out, os.path.join(assets, "lang", "en_us.json"), names)
    if "manifest" in spec:
        write_manifest(fam, out)
    if "java" in spec:
        check_java(spec["java"], ids)
    return ids


def check_java(path, ids):
    """Block ids are registered in Java; fail if any generated id has no registration there (a literal id, or a
    shapes call whose prefix makes it)."""
    import re
    java = open(path).read()
    prefixes = set(re.findall(r'Shapes\("([a-z0-9_]+)"', java))
    missing = [i for i in ids if f'"{i}"' not in java
               and not any(i == f"{p}_{s}" for p in prefixes for s in ("stairs", "slab", "wall"))]
    if missing:
        raise SystemExit(f"{path}: no registration for {missing}")


ROLE_TAGS = {"stairs": ["minecraft:stairs"], "slab": ["minecraft:slabs"], "wall": ["minecraft:walls"]}


def write_manifest(fam, out):
    ns, man = fam["namespace"], fam["blocks"]["manifest"]
    members = {m["role"]: {"item": f"{ns}:{m['block']}"} for m in fam["members"] if "role" in m}
    for shape in ("stairs", "slab", "wall"):
        members[shape] = {"item": f"{ns}:{man['stairs_of']}_{shape}", "tags": ROLE_TAGS[shape]}
    if fam.get("chipped") and "chisel_variants" in man:
        members["chisel_variants"] = {"item": f"{ns}:{man['chisel_variants']}",
                                      "tags": [f"{ns}:chipped/{fam['chipped']}"]}
    path = man["file"]
    doc = json.load(open(path))
    fam_doc = doc["families"][man["family"]]
    required = fam_doc["required"]
    fam_doc["variants"][man["variant"]] = {"members": {k: members[k] for k in required if k in members}}
    missing = [k for k in required if k not in members]
    if missing:
        raise SystemExit(f"{man['variant']}: manifest members missing {missing}")
    out.json(path, doc)
