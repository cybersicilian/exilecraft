"""Block texture coverage (#297): who draws each block texture in our mods.

    python3 tools/textures/coverage.py            # one line per owner; exit 1 if any texture has none

Every block texture (not its _n/_s/_glow maps or connected-texture cuts) must be one of:
- a member of a family in families.json (a design, or a recolour with its reason in the member);
- matched by an `elsewhere` entry in families.json: a glob and who draws it (a generator script or a note);
- bound to a cell of a ChatGPT draft sheet (block_drafts/faces.json or item_drafts/sheets.json);
- named in a generator script under tools/ or mods/*/tools (found by its file name).
Anything else is unowned: art nobody can rebuild or restyle in one place.
"""
from __future__ import annotations

import collections
import fnmatch
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
MAPS = re.compile(r"_(n|s|glow|glow_n|glow_s)\.png$")


def drafted_textures() -> dict[str, str]:
    """Textures bound to a cell of a ChatGPT draft sheet: block_drafts/faces.json (block_faces.py) and
    item_drafts/sheets.json (item_drafts.py, which also draws block sprites such as flower stages)."""
    out = {}
    for table, by in (("tools/textures/block_drafts/faces.json", "tools/textures/block_faces.py (ChatGPT drafts)"),
                      ("tools/textures/item_drafts/sheets.json", "tools/textures/item_drafts.py (ChatGPT drafts)")):
        for sheet in json.load(open(table)).values():
            for cell in sheet["cells"]:
                for tex in cell:
                    ns, _, path = tex.partition(":")
                    for p in glob.glob(f"mods/*/src/main/resources/assets/{ns}/textures/{path}.png"):
                        out[p] = by
    return out


def owners() -> tuple[dict[str, str], list[str]]:
    os.chdir(ROOT)
    spec = json.load(open("tools/textures/families.json"))
    members = {f"{f['root']}/assets/{f['namespace']}/textures/{m['out']}.png": "families.json:" + f["name"]
               for f in spec["families"] for m in f["members"]}
    drafted = drafted_textures()
    scripts = {p: open(p).read() for p in glob.glob("tools/**/*.py", recursive=True)
               + glob.glob("mods/*/tools/**/*.py", recursive=True)}
    found, unowned = {}, []
    for p in sorted(glob.glob("mods/exile-*/src/main/resources/assets/*/textures/block/**/*.png", recursive=True)):
        if MAPS.search(p) or "_ctm/" in p:
            continue
        name = os.path.basename(p)[:-4]
        by = members.get(p) or drafted.get(p) or next((e["by"] for e in spec.get("elsewhere", []) if fnmatch.fnmatch(p, e["glob"])), None)
        if not by:
            hits = [s for s, text in scripts.items() if re.search(r"\b" + re.escape(name) + r"\b", text)]
            by = min(hits, key=len) if hits else None
        if by:
            found[p] = by
        else:
            unowned.append(p)
    return found, unowned


def main() -> int:
    found, unowned = owners()
    for by, n in sorted(collections.Counter(found.values()).items()):
        print(f"{n:4d}  {by}")
    for p in unowned:
        print("unowned:", p)
    print(f"{len(found)} owned, {len(unowned)} unowned")
    return 1 if unowned else 0


if __name__ == "__main__":
    sys.exit(main())
