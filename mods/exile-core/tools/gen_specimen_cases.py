#!/usr/bin/env python3
"""A specimen case for every crate wood (#2148): `<wood>_specimen_case` beside the oak `specimen_case`.

    python3 mods/exile-core/tools/gen_specimen_cases.py [--mods PACK_RUN/server/mods] [--ledger] [--lang FILE]

The woods are the crates' (StorageRegistry.WOODS, then PackWoodCrates.IDS, which gen_crates.py writes), so the case
family is whole for every wood the pack builds with (rule 3, logical completion; consistency is mandatory). Oak keeps
the id `specimen_case` it was registered with; SpecimenCase registers the rest from StorageRegistry.CRATES.

Each wood's planks come from its crate's recipe (the item and its neoforge conditions), so a case's recipe sits behind
the same mod_loaded or item_exists test as its crate. The model is the oak case's with its frame re-textured: the
planks' own texture, read from the planks' blockstate and model in the pack's jars (--mods), from Exile Wilderness's
source for its woods, or vanilla's path for vanilla's; a wood whose planks can't be read falls back to its crate's
top, which gen_crates.py draws in that wood's own colours.

Writes, under mods/exile-core/src/main/resources: the blockstate, block and item models, loot table and recipe of
each wood's case, and the block and item tags exile_core:specimen_cases (furniture, the process card and its hint
match the tag). --ledger prints the nature.csv rows (act = the wood's crate's act), --lang FILE inserts the names
after the oak case's in that lang file. Names drop a crate's "(Mod)" note: mod names are never shown (2026-12-04).
"""
from __future__ import annotations

import argparse
import csv
import glob
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
sys.path.insert(0, os.path.join(ROOT, "tools/extinguish"))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
from assets import Assets, state_models  # noqa: E402
from repo_paths import PACK_RUN  # noqa: E402

RES = os.path.join(ROOT, "mods/exile-core/src/main/resources")
A = os.path.join(RES, "assets/exile_core")
D = os.path.join(RES, "data/exile_core")
REGISTRY = os.path.join(ROOT, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/storage/StorageRegistry.java")
PACK_CRATES = os.path.join(ROOT, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/storage/PackWoodCrates.java")
WILD_TEX = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/block")
LEDGER = os.path.join(ROOT, "docs/progression/ledger")
OAK = "oak"
TAG = "specimen_cases"
FACINGS = {"north": 0, "east": 90, "south": 180, "west": 270}


def listed(path: str, pattern: str) -> list[str]:
    m = re.search(pattern, open(path).read(), re.S)
    return re.findall(r'"([a-z0-9_]+)"', m.group(1)) if m else []


def woods() -> list[str]:
    """Every crate wood, in the registry's order: StorageRegistry.WOODS, then PackWoodCrates.IDS."""
    return listed(REGISTRY, r"List<String> WOODS = List\.of\((.*?)\);") + listed(PACK_CRATES, r"List\.of\((.*?)\);")


def case_id(wood: str) -> str:
    return "specimen_case" if wood == OAK else f"{wood}_specimen_case"


def crate_recipe(wood: str) -> dict:
    return json.load(open(os.path.join(D, "recipe", f"{wood}_crate.json")))


def planks_texture(assets: Assets, wood: str, planks: str) -> str:
    """The texture a wood's planks show, as a resource id; the wood's crate top when it can't be read."""
    ns, path = planks.split(":", 1)
    if ns == "minecraft":
        return f"minecraft:block/{path}"
    if ns == "exile_wilderness" and os.path.exists(os.path.join(WILD_TEX, path + ".png")):
        return f"exile_wilderness:block/{path}"
    for model in state_models(assets.blockstate(planks) or {}):
        if model.endswith("_lit"):
            continue   # a smouldering state (Immersive Weathering's charred planks): the plain one is the wood
        tex = assets.resolved_textures(model)
        for key in ("all", "side", "particle", *tex):
            ref = tex.get(key)
            if ref and not ref.startswith("#") and assets.texture(ref) is not None:
                return ref if ":" in ref else "minecraft:" + ref
    return f"exile_core:block/crate/{wood}_top"


def write_json(path: str, obj) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        f.write(json.dumps(obj, indent=2, ensure_ascii=False) + "\n")


def recipe(wood: str) -> dict:
    """Three glass panes over the wood's planks either side of wool, behind its crate's conditions."""
    crate = crate_recipe(wood)
    planks = crate["key"]["P"]["item"]
    out = {"neoforge:conditions": crate["neoforge:conditions"]} if "neoforge:conditions" in crate else {}
    out.update({"type": "minecraft:crafting_shaped", "category": "misc", "group": "exile_core:specimen_case",
                "pattern": ["GGG", "PWP"],
                "key": {"G": {"item": "minecraft:glass_pane"}, "P": {"item": planks}, "W": {"tag": "minecraft:wool"}},
                "result": {"id": f"exile_core:{case_id(wood)}", "count": 1}})
    return out


def write_case(wood: str, texture: str) -> None:
    cid = case_id(wood)
    model = f"exile_core:block/{cid}"
    write_json(os.path.join(D, "recipe", cid + ".json"), recipe(wood))
    if wood == OAK:
        return   # oak's model, blockstate and loot are the family's base, hand-written
    write_json(os.path.join(A, "blockstates", cid + ".json"), {"variants": {
        f"facing={f}": ({"model": model, "y": y} if y else {"model": model}) for f, y in FACINGS.items()}})
    write_json(os.path.join(A, "models/block", cid + ".json"), {"parent": "exile_core:block/specimen_case",
               "render_type": "minecraft:cutout", "textures": {"particle": texture, "frame": texture}})
    write_json(os.path.join(A, "models/item", cid + ".json"), {"parent": model})
    write_json(os.path.join(D, "loot_table/blocks", cid + ".json"), {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"exile_core:{cid}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def lang_names(lang_text: str, ws: list[str]) -> dict[str, str]:
    """Each wood's case name from its crate's: "Skyroot Crate (The Aether)" -> "Skyroot Specimen Case"."""
    lang = json.loads(lang_text)
    out = {}
    for w in ws:
        if w == OAK:
            continue
        crate = lang.get(f"block.exile_core.{w}_crate", w.replace("_", " ").title() + " Crate")
        base = re.sub(r"\s*\([^)]*\)$", "", crate)
        base = re.sub(r"\s+Crate$", "", base)
        out[f"block.exile_core.{case_id(w)}"] = f"{base} Specimen Case"
    return out


def insert_lang(path: str) -> None:
    """Puts every wood's case name after the oak case's line, replacing any written before (idempotent)."""
    text = open(path).read()
    names = lang_names(text, woods())
    lines = [ln for ln in text.split("\n") if not re.match(r'\s*"block\.exile_core\.[a-z0-9_]+_specimen_case":', ln)]
    at = next(i for i, ln in enumerate(lines) if ln.lstrip().startswith('"block.exile_core.specimen_case":'))
    new = [f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}," for k, v in names.items()]
    lines[at + 1:at + 1] = new
    with open(path, "w") as f:
        f.write("\n".join(lines))


def crate_acts() -> dict[str, str]:
    acts = {}
    for f in glob.glob(os.path.join(LEDGER, "*.csv")):
        for row in csv.DictReader(open(f)):
            m = re.fullmatch(r"exile_core:([a-z0-9_]+)_crate", row.get("item") or "")
            if m:
                acts[m.group(1)] = row.get("act") or "0"
    return acts


def ledger_rows(ws: list[str]) -> list[list[str]]:
    lang = open(os.path.join(A, "lang/en_us.json")).read()
    names, acts = lang_names(lang, ws), crate_acts()
    rows = []
    for w in ws:
        if w == OAK:
            continue
        cid = case_id(w)
        planks = crate_recipe(w)["key"]["P"]["item"]
        rows.append(["exile_core", f"exile_core:{cid}", names[f"block.exile_core.{cid}"], "block", acts.get(w, "0"),
                     f"Crafted: three glass panes over {planks} and wool", "", "curating", "1", "keep", "core-hook", "",
                     f"#2148 the specimen case in its wood (logical completion, the crate woods); act of {w}_crate"])
    return rows


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--mods", default=os.path.join(PACK_RUN, "server/mods"))
    p.add_argument("--ledger", action="store_true", help="print the nature.csv rows and stop")
    p.add_argument("--lang", help="insert the case names into this lang file and stop")
    args = p.parse_args()
    ws = woods()
    if args.ledger:
        w = csv.writer(sys.stdout, lineterminator="\n")
        for row in ledger_rows(ws):
            w.writerow(row)
        return 0
    if args.lang:
        insert_lang(args.lang)
        return 0
    assets = Assets(sorted(glob.glob(os.path.join(args.mods, "*.jar"))))
    fallback = []
    for w in ws:
        planks = crate_recipe(w)["key"]["P"]["item"]
        tex = planks_texture(assets, w, planks)
        if tex.startswith("exile_core:block/crate/"):
            fallback.append(w)
        write_case(w, tex)
    ids = [f"exile_core:{case_id(w)}" for w in ws]
    for kind in ("block", "item"):
        write_json(os.path.join(D, "tags", kind, TAG + ".json"), {"replace": False, "values": ids})
    if fallback:
        print("frame from the crate top (planks texture not read):", ", ".join(fallback), file=sys.stderr)
    print(f"{len(ws)} specimen cases written")
    return 0


if __name__ == "__main__":
    sys.exit(main())
