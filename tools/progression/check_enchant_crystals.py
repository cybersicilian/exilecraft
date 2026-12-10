#!/usr/bin/env python3
"""Every enchantment in the pack makes a Tinkers modifier crystal at the vise, or has its own ledger row (#2613).

Enchanting writes Tinkers modifiers (ledger gear.csv, mechanic:apothic_enchanting:bridge): a book turned at the vise
becomes the crystal that Tinkers' enchantments_to_modifiers.json names. An enchantment the map doesn't name makes
nothing, so each one must be mapped or carry an `enchantment:<id>` row (cut, hide, or keep for one that rides its own
non-Tinkers item). The maps read are Tinkers' own (from the snapshot), Exile Tinkers' and the progression datapack's.

    check_enchant_crystals.py            list what is neither mapped nor rowed; exit 1 if any
    check_enchant_crystals.py --refresh  rebuild enchantments.json from the pack's jars (pack-run/client/mods)

enchantments.json holds every enchantment id in the pack and the keys of Tinkers' shipped map, so the check runs
without the jars. Stdlib only.
"""
from __future__ import annotations

import csv
import fnmatch
import glob
import json
import os
import re
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
from repo_paths import PACK_RUN  # noqa: E402

SNAPSHOT = os.path.join(HERE, "enchantments.json")
LEDGER = os.path.join(ROOT, "docs", "progression", "ledger")
MAPS = [
    os.path.join(ROOT, "mods", "exile-tinkers", "src", "main", "resources", "data", "tconstruct", "tinkering",
                 "enchantments_to_modifiers.json"),
    os.path.join(ROOT, "datapacks", "exile-progression", "data", "tconstruct", "tinkering",
                 "enchantments_to_modifiers.json"),
]
TINKERS_MAP = "data/tconstruct/tinkering/enchantments_to_modifiers.json"
ENCHANTMENT = re.compile(r"^data/([^/]+)/enchantment/(.+)\.json$")
# Minecraft 1.21.1's own, which no mod jar carries.
VANILLA = """protection fire_protection feather_falling blast_protection projectile_protection respiration aqua_affinity
thorns depth_strider frost_walker binding_curse soul_speed swift_sneak sharpness smite bane_of_arthropods knockback
fire_aspect looting sweeping_edge efficiency silk_touch unbreaking fortune power punch flame infinity luck_of_the_sea
lure loyalty impaling riptide channeling multishot quick_charge piercing mending vanishing_curse density breach
wind_burst""".split()


def refresh() -> int:
    mods = os.path.join(PACK_RUN, "client", "mods")
    jars = sorted(glob.glob(os.path.join(mods, "*.jar")))
    if not jars:
        print(f"no jars in {mods}; install the pack first (pack/tools/boot-test.sh)")
        return 1
    ids, tinkers = {f"minecraft:{v}" for v in VANILLA}, []
    for jar in jars:
        try:
            z = zipfile.ZipFile(jar)
        except zipfile.BadZipFile:
            continue
        names = z.namelist()
        for n in names:
            m = ENCHANTMENT.match(n)
            if m:
                ids.add(f"{m.group(1)}:{m.group(2)}")
        if TINKERS_MAP in names and "tinkers" in os.path.basename(jar).lower():   # Tinkers' own jar, not a pack's
            tinkers = sorted(json.loads(z.read(TINKERS_MAP)))
    with open(SNAPSHOT, "w", encoding="utf-8") as f:
        json.dump({"_comment": "Every enchantment id in the pack and the keys of Tinkers' own enchantment map; "
                               "check_enchant_crystals.py --refresh rebuilds it from the pack's jars (#2613).",
                   "enchantments": sorted(ids), "tinkers_map": tinkers}, f, indent=2)
        f.write("\n")
    print(f"{len(ids)} enchantments, {len(tinkers)} keys in Tinkers' map")
    return 0


def mapped(snapshot: dict) -> set[str]:
    keys = set(snapshot["tinkers_map"])
    for path in MAPS:
        if os.path.exists(path):
            keys |= set(json.load(open(path, encoding="utf-8")))
    return {k for k in keys if not k.startswith("#")}


def rowed() -> list[str]:
    out = []
    for path in glob.glob(os.path.join(LEDGER, "*.csv")):
        with open(path, newline="", encoding="utf-8") as f:
            for r in csv.DictReader(f):
                item = (r.get("item") or "").strip()
                if item.startswith("enchantment:") and (r.get("change") or "").strip():
                    out.append(item[len("enchantment:"):])
    return out


def main() -> int:
    if "--refresh" in sys.argv:
        return refresh()
    snapshot = json.load(open(SNAPSHOT, encoding="utf-8"))
    crystals, rows = mapped(snapshot), rowed()
    left = [e for e in snapshot["enchantments"]
            if e not in crystals and not any(fnmatch.fnmatchcase(e, p) for p in rows)]
    for e in left:
        print(f"{e}: no Tinkers crystal and no ledger row; map it in Exile Tinkers' enchantments_to_modifiers.json "
              f"or give it an enchantment:{e} row")
    if not left:
        print(f"{len(snapshot['enchantments'])} enchantments: each makes a crystal or has its row")
    return 1 if left else 0


if __name__ == "__main__":
    sys.exit(main())
