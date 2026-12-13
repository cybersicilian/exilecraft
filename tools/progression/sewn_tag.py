#!/usr/bin/env python3
"""Write the sewing table's item tag from the ledger's `station` column (#1809).

    python3 -I tools/progression/sewn_tag.py [--check]

A ledger row names where its item is made. The rows whose station is `exile:loom` are Tailoring's sewn goods: cushions,
curtains, awnings, backpacks, tents, sails, carpets and banners. Exile Core's sewing table (`exile_core:sewing_table`)
owns every crafting recipe whose result is in `#exile_core:sewn` (exile/stations/sewing_table.json, `output_tags`), so
this writes that tag from the built ledger (exile/progression/*.json, where globs are already expanded): every row made
at `exile:loom` that is not cut, hidden or merged. Entries are optional, so a mod that leaves the pack leaves no error.

Left on the stump (never leave a hole): beds and plain wool, which the first night needs before any textile room
stands. Block-only ids with no item (wall banners, the ledger's `template_*` stand-ins) are skipped.

--check exits 1 when the committed tag differs from a regeneration.
"""
import glob
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import REPO  # noqa: E402

PROGRESSION = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/progression")
TAG = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/tags/item/sewn.json")
STATION = "exile:loom"
# The first night's pieces stay on the stump; ids that are no item are no recipe result.
STUMP = re.compile(r"minecraft:(\w+_bed|\w+_wool)$")
NO_ITEM = re.compile(r"minecraft:(\w+_wall_banner|template_\w+)$")


def sewn():
    ids = set()
    for path in sorted(glob.glob(os.path.join(PROGRESSION, "*.json"))):
        with open(path, encoding="utf-8") as f:
            for e in json.load(f).get("entries", []):
                i = e["id"]
                if e.get("station") != STATION or e.get("change") in ("cut", "hide", "merge"):
                    continue
                if "*" in i or STUMP.match(i) or NO_ITEM.match(i):
                    continue
                ids.add(i)
    return sorted(ids)


def render(ids):
    return json.dumps({"replace": False, "values": [{"id": i, "required": False} for i in ids]}, indent=2) + "\n"


def main():
    text = render(sewn())
    if "--check" in sys.argv[1:]:
        old = open(TAG, encoding="utf-8").read() if os.path.exists(TAG) else ""
        if old != text:
            print("sewn_tag: %s is stale; run tools/progression/sewn_tag.py" % os.path.relpath(TAG, REPO))
            return 1
        print("sewn_tag: up to date")
        return 0
    os.makedirs(os.path.dirname(TAG), exist_ok=True)
    with open(TAG, "w", encoding="utf-8") as f:
        f.write(text)
    print("sewn_tag: %d items" % text.count('"id"'))
    return 0


if __name__ == "__main__":
    sys.exit(main())
