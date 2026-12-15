#!/usr/bin/env python3
"""The pack's third-party woods in the wood family manifest (#90, #1253): one variant per pack wood, listing what it has.

    python3 mods/exile-core/tools/gen_wood_family.py [--index CONTENT_INDEX] [--mods PACK_RUN/server/mods]

A pack wood is not a full family the way vanilla's are: its mod makes some of the wood family's members (often log to
boat, sometimes only a log and planks) and the pack adds Exile Core's stump and crate and Every Compat's drying rack.
So each variant carries its own `required` list (tools/pack-audit/check.py: a variant's `required` replaces the
family's), naming exactly the members found: its mod's blocks by the usual names in the content index, the crate and
stump the generators made (gen_crates.py, gen_crafting_stumps.py; open on #1468 until they exist) and, for a wood with a log block, the Every Compat
rack gen_drying_racks.py writes the recipe for (Blooming Nature's cactus has only planks and a log item: a crate only). A member it lacks is not a gap; one it lists and the game lacks is (FamilyGameTest checks loaded mods' members). Items the
ledger hides don't count; a Dynamic Trees wood without a sapling lists its seed.

Variants are the crates' ids (mod_wood where two mods share a name); Spawn's date fills the manifest's `date_palm`.
"""
from __future__ import annotations

import argparse
import glob
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gen_crafting_stumps import pack_stumps  # noqa: E402
from gen_crates import CONTENT_INDEX, D, PACK_RUN, Assets, crates, ledger_acts, write_json  # noqa: E402

MANIFEST = os.path.join(D, "exile/families/pack.json")
ALIAS = {"date": "date_palm"}
# family member -> the mod's item names for it, first found wins
FORMS = {
    "log": ("{w}_log", "{w}_stem"), "stripped_log": ("stripped_{w}_log", "stripped_{w}_stem"),
    "wood": ("{w}_wood", "{w}_hyphae"), "stripped_wood": ("stripped_{w}_wood", "stripped_{w}_hyphae"),
    "planks": ("{w}_planks",), "stairs": ("{w}_stairs",), "slab": ("{w}_slab",), "fence": ("{w}_fence",),
    "gate": ("{w}_fence_gate",), "door": ("{w}_door",), "trapdoor": ("{w}_trapdoor",), "sign": ("{w}_sign",),
    "hanging_sign": ("{w}_hanging_sign",), "button": ("{w}_button",), "pressure_plate": ("{w}_pressure_plate",),
    "boat": ("{w}_boat",), "chest_boat": ("{w}_chest_boat",), "leaves": ("{w}_leaves",), "sapling": ("{w}_sapling",),
}


HIDDEN = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(HERE))),
                      "datapacks/exile-progression/data/c/tags/item/hidden_from_recipe_viewers.json")


def index_items(index: str) -> set[str]:
    """The pack's items a player can see: the ledger's hidden ones don't fill a member (#90)."""
    items = set()
    for f in glob.glob(os.path.join(index, "*.json")):
        try:
            items |= set(json.load(open(f)).get("items", []))
        except ValueError:
            continue
    hidden = json.load(open(HIDDEN))["values"] if os.path.exists(HIDDEN) else []
    return items - {v if isinstance(v, str) else v["id"] for v in hidden}


# Exile Compat's train track in each pack wood Steam 'n' Rails lacks (#958; mods/exile-compat/tools/gen_train_parts.py).
TRAIN_PARTS = os.path.join(os.path.dirname(os.path.dirname(HERE)), "exile-compat/src/main/resources/exile_compat/train_parts.json")


def pack_tracks() -> set[str]:
    return {t["wood"] for t in json.load(open(TRAIN_PARTS))["tracks"]} if os.path.exists(TRAIN_PARTS) else set()


def variant(c: dict, items: set[str], stumps: set[str], order: list[str], tracks: set[str] = frozenset()) -> dict:
    members = {}
    for member, forms in FORMS.items():
        found = next((f"{c['ns']}:{f.format(w=c['wood'])}" for f in forms if f"{c['ns']}:{f.format(w=c['wood'])}" in items), None)
        if found:
            members[member] = {"item": found}
    if "sapling" not in members and f"exile_core:{c['id']}_seed" in items:  # a Dynamic Trees species: its seed
        members["sapling"] = {"item": f"exile_core:{c['id']}_seed"}
    # Exile Core's crate and stump, once gen_crates.py and gen_crafting_stumps.py have made them; until then the member
    # is open on #1468, so the family still asks for it.
    crate, stump = f"exile_core:{c['id']}_crate", f"exile_core:{c['id']}_crafting_stump"
    members["crate"] = {"item": crate} if crate in items else {"open": "#1468"}
    if c["id"] in stumps:  # a log block: a stump, and a wood type to Every Compat (Moonlight), so its rack
        members["crafting_stump"] = {"item": stump, "tags": ["exile_core:crafting_stumps"]} if stump in items else {"open": "#1468"}
        members["drying_rack"] = {"item": f"everycomp:tf/{c['ns']}/{c['wood']}_drying_rack"}
    if ALIAS.get(c["id"], c["id"]) in tracks:
        members["train_track"] = {"item": f"exile_compat:track_{ALIAS.get(c['id'], c['id'])}"}
    members = {m: members[m] for m in order if m in members}
    return {"required": list(members), "members": members}


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--index", default=CONTENT_INDEX)
    p.add_argument("--mods", default=os.path.join(PACK_RUN, "server/mods"))
    args = p.parse_args()
    acts = ledger_acts()
    cs = crates(args.index, acts)
    if not cs:
        print(f"no pack woods found: is the content index at {args.index}?", file=sys.stderr)
        return 1
    stumps = {s["id"] for s in pack_stumps(args.index, Assets(sorted(glob.glob(os.path.join(args.mods, "*.jar")))), acts)[0]}
    items = index_items(args.index)
    data = json.load(open(MANIFEST))
    wood = data["families"]["wood"]
    tracks = pack_tracks()
    for c in cs:
        wood["variants"][ALIAS.get(c["id"], c["id"])] = variant(c, items, stumps, wood["required"], tracks)
    write_json(MANIFEST, data)
    print(f"{len(cs)} pack woods in the wood family")
    return 0


if __name__ == "__main__":
    sys.exit(main())
