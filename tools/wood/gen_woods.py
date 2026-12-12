#!/usr/bin/env python3
"""Exile Wilderness's wood families (WoodSet, #1458): every wood's data, from the redwood's as the template.

    python3 tools/wood/gen_woods.py [--check]

The redwood's family files are the one hand-kept pattern (blockstates, block and item models, loot tables, recipes,
its <wood>_logs tags and lang names). Every other wood in WOODS gets the same files with the name swapped, and its
members join the shared vanilla tags (planks, wooden_*, signs, boats, mineable/axe ...) beside the redwood's. The
redwood's own extras (heartwood, leaves, sapling, the grove's worldgen) are not part of the family and are not copied.
Also writes META-INF/enumextensions.json (a Boat.Type per wood, each the WildBoats field of its name in capitals) and
each wood's variant in Exile Core's wood family manifest (exile/families/pack.json, #90): the redwood's members with
the name swapped, less the leaves and sapling (a fruit wood grows under its fruit's own leaves, from a Dynamic Trees
seed), its `required` naming exactly those. Exile Core's crate and stump generators read WOODS too.

A new wood: add it to WOODS here, a WoodSet in WildBlocks, a field in WildBoats, and its art (tools/textures).
--check exits 1 when a written file would change.
"""
from __future__ import annotations

import argparse
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
RES = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources")
MANIFEST = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/families/pack.json")
NS = "exile_wilderness"
TEMPLATE = "redwood"
# wood -> its English name. Order is the boat enum's order (append only: a saved boat stores its type by name).
WOODS = {"redwood": "Redwood", "pear": "Pear", "peach": "Peach", "hawthorn": "Hawthorn", "lychee": "Lychee",
         "mango": "Mango", "mangosteen": "Mangosteen", "durian": "Durian", "bayberry": "Bayberry", "fig": "Fig",
         # HarvestCraft 2's fruit trees' woods (#2521; harvestcraft_table.NEW_WOODS)
         "olive": "Olive", "pawpaw": "Pawpaw", "guava": "Guava", "starfruit": "Star Fruit",
         # The Welkin's own tree (#3393): the rigging wood, above the cloud sea
         "windspar": "Windspar"}
NOT_FAMILY = ("heartwood", "leaves", "sapling")   # the redwood's own, not a wood family's members
MEMBER = re.compile(rf"^(stripped_)?{TEMPLATE}_[a-z_]+$|^{TEMPLATE}_logs$")
SHARED_TAGS = ("data/minecraft/tags/block", "data/minecraft/tags/item")   # not worldgen: the grove is no family member


def family_file(path: str) -> bool:
    stem = os.path.splitext(os.path.basename(path))[0]
    return bool(MEMBER.match(stem)) and not any(n in stem for n in NOT_FAMILY) and "/textures/" not in path \
        and ("/assets/" in path or f"/data/{NS}/" in path) and "/worldgen/" not in path and "/lang/" not in path


def swap(text: str, wood: str) -> str:
    return text.replace(TEMPLATE, wood).replace(WOODS[TEMPLATE], WOODS[wood])


def build() -> dict[str, str]:
    out: dict[str, str] = {}
    templates = [p for p in glob.glob(os.path.join(RES, "**", f"*{TEMPLATE}*.json"), recursive=True) if family_file(p)]
    for path in templates:
        text = open(path).read()
        if "heartwood" in text:   # the redwood_logs tag lists its heartwood; a family's logs tag doesn't
            data = json.loads(text)
            data["values"] = [v for v in data["values"] if "heartwood" not in v]
            text = json.dumps(data, indent=2) + "\n"
        rel = os.path.relpath(path, RES)
        for wood in WOODS:
            if wood != TEMPLATE:
                out[swap(rel, wood)] = swap(text, wood)
    for path in (p for d in SHARED_TAGS for p in glob.glob(os.path.join(RES, d, "**", "*.json"), recursive=True)):
        data = json.load(open(path))
        mine = [v for v in data["values"] if isinstance(v, str) and f"{NS}:" in v and TEMPLATE in v
                and not any(n in v for n in NOT_FAMILY)]
        if not mine:
            continue
        values = [v for v in data["values"] if not (isinstance(v, str) and any(
            f"{NS}:" in v and w in v for w in WOODS if w != TEMPLATE))]
        at = max(values.index(v) for v in mine) + 1
        values[at:at] = [swap(v, w) for w in WOODS if w != TEMPLATE for v in mine]
        out[os.path.relpath(path, RES)] = json.dumps({**data, "values": values}, indent=2) + "\n"
    lang_path = os.path.join(RES, f"assets/{NS}/lang/en_us.json")
    lang = json.load(open(lang_path))
    names = {k: v for k, v in lang.items() if re.match(rf"(block|item)\.{NS}\.", k)
             and MEMBER.match(k.split(".")[2]) and not any(n in k for n in NOT_FAMILY)}
    for wood in WOODS:
        if wood != TEMPLATE:
            lang.update({swap(k, wood): swap(v, wood) for k, v in names.items()})
    out[os.path.relpath(lang_path, RES)] = json.dumps(lang, indent=2) + "\n"
    out["META-INF/enumextensions.json"] = json.dumps({"entries": [{
        "enum": "net/minecraft/world/entity/vehicle/Boat$Type",
        "name": f"EXILE_WILDERNESS_{w.upper()}",
        "constructor": "(Ljava/util/function/Supplier;Ljava/lang/String;Ljava/util/function/Supplier;"
                       "Ljava/util/function/Supplier;Ljava/util/function/Supplier;Z)V",
        "parameters": {"class": "com/cybersicilian/exile_wilderness/block/WildBoats", "field": w.upper()}}
        for w in WOODS]}, indent=2) + "\n"
    manifest = json.load(open(MANIFEST))
    variants = manifest["families"]["wood"]["variants"]
    members = {k: v for k, v in variants[TEMPLATE]["members"].items() if k not in NOT_FAMILY}
    stumps_tag = json.load(open(os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/tags/item/crafting_stumps.json")))["values"]
    for wood in WOODS:
        if wood != TEMPLATE:
            m = json.loads(swap(json.dumps(members), wood))
            src = m.get("dynamic_tree", {}).get("source")
            if src and not os.path.exists(os.path.join(ROOT, src)):   # a wood with only its wild stock's species (hawthorn)
                m["dynamic_tree"]["source"] = src.replace("/species/", "/species/wild_")
            if f"exile_core:{wood}_crafting_stump" not in stumps_tag:
                m["crafting_stump"] = {"open": "#3393"}
            variants[wood] = {"required": list(m), "members": m}
    out[os.path.relpath(MANIFEST, RES)] = json.dumps(manifest, indent=2, ensure_ascii=False) + "\n"
    return out


def same(old: str, new: str, rel: str) -> bool:
    """Equal text, or for JSON equal data: another tool may write the shared lang file's escapes differently."""
    if old == new:
        return True
    return rel.endswith(".json") and json.loads(old) == json.loads(new)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    stale = []
    for rel, text in sorted(build().items()):
        full = os.path.join(RES, rel)
        if os.path.exists(full) and same(open(full).read(), text, rel):
            continue
        stale.append(rel)
        if not a.check:
            os.makedirs(os.path.dirname(full), exist_ok=True)
            open(full, "w").write(text)
    print(f"{len(WOODS)} woods, {len(stale)} {'stale' if a.check else 'written'}")
    sys.exit(1 if a.check and stale else 0)


if __name__ == "__main__":
    main()
