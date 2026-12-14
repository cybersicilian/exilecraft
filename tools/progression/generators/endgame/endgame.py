#!/usr/bin/env python3
"""Endgame family generator: Re:Avaritia's singularities and the Starseed fusion (docs/progression/design-calls-endgame-1211.md).

Writes into datapacks/exile-progression:
  data/avaritia/singularities/<metal>.json     one singularity per pack metal (#1114 call 3), 4,096 ingots each
  data/avaritia/singularities/<default>.json   the jar's own defaults that are not pack metals, turned off
  data/exile_core/recipe/endgame/starseed.json the Starseed (avaritia:infinity_catalyst), fused at a chaotic core
                                               from one singularity of every metal (replaces #1114's cradle)
  data/exile_core/recipe/endgame/neutron_compressor.json  the compressor, fused at a wyvern core with the Hollow Star's Nullium (post-game)

The metal list (#1114 call 3): every material with an ingot tag that also has a Mystical Agriculture resource crop
the pack keeps, MA's own (nature.csv rows) or the pack's (CROPS in generators/nature/mystical_crops.py). It is read,
never typed out, so a metal that gains a crop joins on the next run. Ingot tags are read from the ledgers' text; a
metal whose tag the content index lacks is dropped by the condition each file carries (`neoforge:tag_empty`).

    python3 tools/progression/generators/endgame/endgame.py          # write
    python3 tools/progression/generators/endgame/endgame.py --check  # exit 1 if a file would change
"""
from __future__ import annotations

import argparse
import colorsys
import csv
import glob
import hashlib
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression", "generators", "nature"))
import mystical_crops  # noqa: E402

DP = os.path.join(ROOT, "datapacks", "exile-progression", "data")
LEDGER = os.path.join(ROOT, "docs", "progression", "ledger")
COUNT = 4096          # #1114 call 6: 4,096 ingots' worth, every metal
TIME = 240            # compressor ticks per singularity once full (Re:Avaritia's default)
VANILLA_INGOTS = {"copper", "iron", "gold", "netherite", "brass", "zinc"}
NOT_METALS = {"rubber", "graphite", "andesite_alloy", "rogdorium", "refined_radiance", "shadow_steel"}
# The jar's own singularity files (Re:Avaritia 1.4.5, data/avaritia/singularities/).
JAR_DEFAULTS = ("aluminum amethyst_shard blue_ice bronze coal copper diamond electrum emerald glowstone gold invar iron "
                "lapis_lazuli lead netherite nickel obsidian osmium platinum quartz redstone refined_obsidian silver "
                "steel tin uranium").split()


def ingot_tags() -> set[str]:
    tags = set(VANILLA_INGOTS)
    for f in glob.glob(os.path.join(LEDGER, "*.csv")):
        with open(f, encoding="utf-8") as fh:
            tags.update(re.findall(r"c:ingots/([a-z0-9_]+)", fh.read()))
    return tags


def ma_crops() -> set[str]:
    with open(os.path.join(LEDGER, "nature.csv"), encoding="utf-8") as fh:
        rows = list(csv.DictReader(fh))
    return {r["item"].split(":")[1][:-len("_seeds")] for r in rows
            if r["item"].startswith("mysticalagriculture:") and r["item"].endswith("_seeds")
            and r["change"] in ("keep", "gate", "recipe", "retag", "config") and r["act"] != "-"}


def metals() -> list[str]:
    crops = ma_crops() | {c.name for c in mystical_crops.CROPS if c.material.startswith("#c:ingots/")}
    return sorted((crops & ingot_tags()) - NOT_METALS)


def colours(metal: str) -> tuple[int, int]:
    pack = {c.name: c.color for c in mystical_crops.CROPS}
    if metal in pack:
        rgb = int(pack[metal][1:], 16)
    else:  # stable tint from the name until the materials table gives one
        h = int(hashlib.sha1(metal.encode()).hexdigest()[:4], 16) / 0xFFFF
        r, g, b = colorsys.hls_to_rgb(h, 0.6, 0.45)
        rgb = (int(r * 255) << 16) | (int(g * 255) << 8) | int(b * 255)
    r, g, b = rgb >> 16, (rgb >> 8) & 255, rgb & 255
    dark = (int(r * 0.7) << 16) | (int(g * 0.7) << 8) | int(b * 0.7)
    return rgb, dark


def files() -> dict[str, dict]:
    out: dict[str, dict] = {}
    ms = metals()
    for m in ms:
        over, under = colours(m)
        out[f"avaritia/singularities/{m}.json"] = {
            "neoforge:conditions": [{"type": "neoforge:not", "value": {"type": "neoforge:tag_empty", "tag": f"c:ingots/{m}"}}],
            "displayName": f"singularity.avaritia.{m}",
            "ingredient": {"tag": f"c:ingots/{m}"},
            "name": f"avaritia:{m}",
            "count": COUNT,
            "timeCost": TIME,
            "overlayColor": over,
            "underlayColor": under,
        }
    for d in JAR_DEFAULTS:
        if d not in ms:
            out[f"avaritia/singularities/{d}.json"] = {
                "_comment": "Not a pack metal (design-calls-endgame-1211.md, #1114 call 3): off.",
                "displayName": f"singularity.avaritia.{d}", "ingredient": {"item": "minecraft:barrier"},
                "name": f"avaritia:{d}", "enabled": False, "recipeEnabled": False}
    out["exile_core/recipe/endgame/starseed.json"] = {
        "type": "draconicevolution:fusion_crafting",
        "catalyst": {"item": "draconicevolution:chaotic_core"},
        "ingredients": [{"consume": True, "ingredient": {
            "type": "neoforge:components", "items": "avaritia:singularity",
            "components": {"avaritia:singularity_id": f"avaritia:{m}"}}} for m in ms],
        "result": {"count": 1, "id": "avaritia:infinity_catalyst"},
        "techLevel": "chaotic",
        "totalEnergy": 2000000000,
    }
    out["exile_core/recipe/endgame/neutron_compressor.json"] = {
        "type": "draconicevolution:fusion_crafting",
        "catalyst": {"item": "draconicevolution:wyvern_core"},
        # Nullium, the Hollow Star's drop: all of Avaritia is post-game (Ian, 2026-12-14)
        "ingredients": [{"consume": True, "ingredient": {"tag": t}} for t in
                        ["c:plates/steel"] * 4 + ["c:ingots/draconium"] * 4 + ["c:dusts/nullium"] * 4],
        "result": {"count": 1, "id": "avaritia:neutron_compressor"},
        "techLevel": "wyvern",
        "totalEnergy": 8000000,
    }
    return out


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    stale = []
    for rel, obj in files().items():
        path = os.path.join(DP, rel)
        text = json.dumps(obj, indent=2) + "\n"
        old = open(path, encoding="utf-8").read() if os.path.exists(path) else None
        if old != text:
            stale.append(rel)
            if not a.check:
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "w", encoding="utf-8") as f:
                    f.write(text)
    if a.check and stale:
        print("stale:", *stale, sep="\n  ")
        return 1
    print(f"endgame: {len(metals())} singularities; {len(stale)} file(s) {'stale' if a.check else 'written'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
