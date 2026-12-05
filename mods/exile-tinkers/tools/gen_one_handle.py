"""One handle part in the pack: Tinkers' tough handle is merged into the tool handle (Ian, 29 Nov 2026).

Every tool definition and station layout that names tconstruct:tough_handle is overridden with tconstruct:tool_handle
in its place. Slot counts are kept: a tool that took two tough handles now takes two tool handles; a heavier grip is
always "takes 2 handles", never a separate part. Every way of making a tough handle or its casts is turned off, the
part leaves piglin bartering, and the cast collector advancement stops asking for its cast. The item itself is hidden
from the Catalogue by the ledger (gear.csv, change merge, replaced_by tconstruct:tool_handle).

Run from the repo root after a Tinkers update, against the jar's extracted data folder:
    python3 mods/exile-tinkers/tools/gen_one_handle.py <extracted jar>/data/tconstruct mods/exile-tinkers/src/main/resources
"""
import json, os, sys

TC, R = sys.argv[1], sys.argv[2]
OLD, NEW = "tconstruct:tough_handle", "tconstruct:tool_handle"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def w(path, obj):
    p = os.path.join(R, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def swap(o):
    if isinstance(o, str):
        return o.replace(OLD, NEW).replace("item.tconstruct.tough_handle", "item.tconstruct.tool_handle")
    if isinstance(o, list):
        return [swap(v) for v in o]
    if isinstance(o, dict):
        return {k: swap(v) for k, v in o.items()}
    return o


# ---- Tinkers' own tools and their station layouts
for sub in ("tinkering/tool_definitions", "tinkering/station_layouts"):
    for f in sorted(os.listdir(os.path.join(TC, sub))):
        src = open(os.path.join(TC, sub, f)).read()
        if OLD in src:
            w(f"data/tconstruct/{sub}/{f}", swap(json.loads(src)))
            print(f"override {sub}/{f}")

# ---- Ours (spear, warhammer) are edited in place
for sub in ("tinkering/tool_definitions", "tinkering/station_layouts"):
    d = os.path.join(R, "data/exile_tinkers", sub)
    for f in sorted(os.listdir(d)):
        src = open(os.path.join(d, f)).read()
        if OLD in src:
            w(f"data/exile_tinkers/{sub}/{f}", swap(json.loads(src)))
            print(f"edit exile_tinkers {sub}/{f}")

# ---- No way to make a tough handle or its casts: part builder, casting, cast creation
for root, _, files in os.walk(os.path.join(TC, "recipe")):
    for f in files:
        if f.startswith("tough_handle"):
            rel = os.path.relpath(os.path.join(root, f), TC)
            w(f"data/tconstruct/{rel}", OFF)
            print(f"off {rel}")

# ---- Not from piglin bartering (Tinkers injects a random #tconstruct:parts/bartered part)
w("data/tconstruct/tags/item/parts/bartered.json", {"replace": False, "values": [], "remove": [OLD]})

# ---- The cast collector advancement no longer asks for the tough handle cast
adv = json.load(open(os.path.join(TC, "advancement/smeltery/cast_collector.json")))
adv["criteria"].pop("tough_handle", None)
adv["requirements"] = [r for r in adv["requirements"] if r != ["tough_handle"]]
w("data/tconstruct/advancement/smeltery/cast_collector.json", adv)
