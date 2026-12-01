#!/usr/bin/env python3
"""A crafting stump per wood: Exile Core's `<wood>_crafting_stump` for vanilla's woods, redwood and the pack's woods.

    python3 mods/exile-core/tools/gen_crafting_stumps.py [--index CONTENT_INDEX] [--mods PACK_RUN/server/mods] [--ledger]

The stump has no recipe: a crafting mat laid on top of a log turns it into that wood's stump (crafting/CraftingMatItem,
DESIGN-CALLS "The crafting stump comes from a mat"). Which logs are which wood's is the block tag
`exile_core:stump_logs/<id>`, written here: a vanilla wood's names its log tag, a pack wood's names each of its log,
wood and stripped blocks as optional entries, so a wood whose mod is absent has an empty tag and no stump source.

The pack woods are gen_crates.crates() (pack_woods() less redwood and the woods the ledger cuts or merges, with the same
ids: mod_wood where two mods share a name), less those with no placeable log block (Blooming Nature's cactus log is an
item only). Each stump's model is the shared 14x12x14 log section wearing that wood's own log side and end textures,
read from its log's model in the mod's jar, as the vanilla stumps wear vanilla's.

Writes, under mods/exile-core/src/main/resources: the blockstate, block and item models, loot table and stump_logs tag
of each stump, the crafting_stumps block and item tags, lang names in en_us.json; and the Java list
crafting/PackWoodStumps.java that CraftingRegistry registers from. Ledger rows: --ledger prints them (act = the log's).
A new vanilla-style wood: add it to CORE here and to CraftingRegistry.WOODS (Exile Wilderness's come from
tools/wood/gen_woods.py).
"""
from __future__ import annotations

import argparse
import glob
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gen_crates import (A, CONTENT_INDEX, D, PACK_RUN, ROOT, Assets, crates, lang_name, ledger_acts,  # noqa: E402
                        mod_name, state_models, write_json)

JAVA = os.path.join(ROOT, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/crafting/PackWoodStumps.java")

# Core woods: id -> (log block tag, side texture, end texture, display name). Their stumps register always.
V = "minecraft:block/"
W = "exile_wilderness:block/"
CORE = {
    "oak": ("minecraft:oak_logs", V + "oak_log", V + "oak_log_top", "Oak"),
    "spruce": ("minecraft:spruce_logs", V + "spruce_log", V + "spruce_log_top", "Spruce"),
    "birch": ("minecraft:birch_logs", V + "birch_log", V + "birch_log_top", "Birch"),
    "jungle": ("minecraft:jungle_logs", V + "jungle_log", V + "jungle_log_top", "Jungle"),
    "acacia": ("minecraft:acacia_logs", V + "acacia_log", V + "acacia_log_top", "Acacia"),
    "dark_oak": ("minecraft:dark_oak_logs", V + "dark_oak_log", V + "dark_oak_log_top", "Dark Oak"),
    "mangrove": ("minecraft:mangrove_logs", V + "mangrove_log", V + "mangrove_log_top", "Mangrove"),
    "cherry": ("minecraft:cherry_logs", V + "cherry_log", V + "cherry_log_top", "Cherry"),
    "crimson": ("minecraft:crimson_stems", V + "crimson_stem", V + "crimson_stem_top", "Crimson"),
    "warped": ("minecraft:warped_stems", V + "warped_stem", V + "warped_stem_top", "Warped"),
    "bamboo": ("minecraft:bamboo_blocks", V + "bamboo_block", V + "bamboo_block_top", "Bamboo"),
}
# Exile Wilderness's woods (WoodSet: the redwood and the fruit woods, #1458), from its one table.
sys.path.insert(0, os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(HERE))), "tools/wood"))
from gen_woods import WOODS as WILD  # noqa: E402
CORE.update({w: (f"exile_wilderness:{w}_logs", W + f"{w}_log", W + f"{w}_log_top", n) for w, n in WILD.items()})
LOG_FORMS = ("{w}_log", "{w}_stem", "{w}_wood", "{w}_hyphae",
             "stripped_{w}_log", "stripped_{w}_stem", "stripped_{w}_wood", "stripped_{w}_hyphae")


def index_blocks(index: str) -> set[str]:
    blocks = set()
    for f in glob.glob(os.path.join(index, "*.json")):
        try:
            blocks |= set(json.load(open(f)).get("blocks", []))
        except ValueError:
            continue
    return blocks


def log_textures(assets: Assets, log: str) -> tuple[str, str] | None:
    """(side, end) of a log block's model: cube_column's side and end, else the texture named like the log and one
    named *_top (Alex's Caves' thornwood numbers its textures; Spawn's date log is a multipart of single faces)."""
    name = log.split(":", 1)[1]
    for model in state_models(assets.blockstate(log) or {}):
        tex = {k: v for k, v in assets.resolved_textures(model).items() if not v.startswith("#")}
        if "side" in tex and "end" in tex:
            return tex["side"], tex["end"]
        refs = list(dict.fromkeys(tex.values()))
        sides = sorted((r for r in refs if not r.endswith("_top") and assets.texture(r) is not None),
                       key=lambda r: not r.endswith("/" + name))
        ends = [r for r in refs if r.endswith("_top")] or [r + "_top" for r in sides if assets.texture(r + "_top")]
        if sides and ends:
            return sides[0], ends[0]
    return None


def pack_stumps(index: str, assets: Assets, acts: dict) -> tuple[list[dict], list[str]]:
    """The pack woods with a log block, each with its log blocks, textures and act; and the woods skipped, with why."""
    blocks = index_blocks(index)
    out, skipped = [], []
    for c in crates(index, acts):
        logs = [b for b in (f"{c['ns']}:{f.format(w=c['wood'])}" for f in LOG_FORMS) if b in blocks]
        if not logs:
            skipped.append(f"{c['planks']}: no log block")
            continue
        tex = log_textures(assets, logs[0])
        if tex is None:
            skipped.append(f"{logs[0]}: no log textures found")
            continue
        act = acts.get(logs[0], (None, "keep"))[0]
        out.append(c | {"logs": logs, "side": tex[0], "end": tex[1], "act": c["act"] if act is None else act})
    return out, skipped


def write_stump(sid: str, side: str, end: str, logs: list) -> None:
    block = f"{sid}_crafting_stump"
    write_json(os.path.join(A, f"blockstates/{block}.json"), {"variants": {
        f"facing={f}": ({"model": f"exile_core:block/{block}"} | ({"y": y} if y else {}))
        for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    write_json(os.path.join(A, f"models/block/{block}.json"),
               {"parent": "exile_core:block/crafting_stump", "textures": {"side": side, "end": end}})
    write_json(os.path.join(A, f"models/item/{block}.json"), {"parent": f"exile_core:block/{block}"})
    write_json(os.path.join(D, f"loot_table/blocks/{block}.json"), {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1, "bonus_rolls": 0,
            "entries": [{"type": "minecraft:item", "name": f"exile_core:{block}", "functions": [{
                "function": "minecraft:copy_components", "source": "block_entity", "include": ["exile_core:craft_cells"]}]}],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
        "random_sequence": f"exile_core:blocks/{block}",
    })
    write_json(os.path.join(D, f"tags/block/stump_logs/{sid}.json"), {"replace": False, "values": logs})


def write_shared_model() -> None:
    """The shared model: a 14x12x14 log section; the grid is drawn on top by the block entity renderer."""
    def side() -> dict:
        return {"uv": [1, 4, 15, 16], "texture": "#side"}
    write_json(os.path.join(A, "models/block/crafting_stump.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": "#side"},
        "elements": [{
            "from": [1, 0, 1], "to": [15, 12, 15],
            "faces": {
                "down": {"uv": [1, 1, 15, 15], "texture": "#end", "cullface": "down"},
                "up": {"uv": [1, 1, 15, 15], "texture": "#end"},
                "north": side(), "south": side(), "west": side(), "east": side(),
            },
        }],
    })


def write_java(ids: list[str]) -> None:
    lines = ",\n".join("            " + ", ".join(f'"{i}"' for i in ids[k:k + 6]) for k in range(0, len(ids), 6))
    src = f"""package com.cybersicilian.exile_core.crafting;

import java.util.List;

/**
 * Generated by mods/exile-core/tools/gen_crafting_stumps.py (#1024); do not edit. The pack's third-party woods that get
 * a {{@code <id>_crafting_stump}} beside {{@link CraftingRegistry#WOODS}}: an id is the wood, or mod_wood where two mods
 * share the name (the crates' ids). The block registers without its mod; its source, a crafting mat laid on one of
 * the wood's logs, is the block tag {{@code exile_core:stump_logs/<id>}}, whose entries are optional.
 */
final class PackWoodStumps {{
    private PackWoodStumps() {{}}

    static final List<String> IDS = List.of(
{lines});
}}
"""
    with open(JAVA, "w") as f:
        f.write(src)


def write_lang(entries: dict[str, str]) -> None:
    path = os.path.join(A, "lang/en_us.json")
    lang = json.load(open(path))
    out, done = {}, False
    for k, v in lang.items():
        if k in entries:
            continue
        if k == "tag.item.exile_core.crafting_stumps":
            out.update(entries)
            done = True
        out[k] = v
    if not done:
        out.update(entries)
    write_json(path, out)


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--index", default=CONTENT_INDEX)
    p.add_argument("--mods", default=os.path.join(PACK_RUN, "server/mods"))
    p.add_argument("--ledger", action="store_true", help="print the pack stumps' ledger rows for gear.csv and stop")
    args = p.parse_args()
    assets = Assets(sorted(glob.glob(os.path.join(args.mods, "*.jar"))))
    pack, skipped = pack_stumps(args.index, assets, ledger_acts())
    if not pack:
        print(f"no pack woods found: is the content index at {args.index}?", file=sys.stderr)
        return 1
    names = {}
    for c in pack:
        base = lang_name(assets, c["ns"], c["wood"])
        names[c["id"]] = f"{base} Crafting Stump ({mod_name(assets, c['ns'])})" if c["shared"] else f"{base} Crafting Stump"
    if args.ledger:
        for c in pack:
            print(f'exile_core,exile_core:{c["id"]}_crafting_stump,{names[c["id"]]},block,{c["act"]},"A crafting mat laid '
                  f'on a log of its wood",,,,keep,core-hook,,#1024 a stump per pack wood (logical completion); act of {c["logs"][0]}')
        return 0
    write_shared_model()
    for wood, (tag, side, end, _) in CORE.items():
        write_stump(wood, side, end, [{"id": "#" + tag, "required": False} if wood in WILD else "#" + tag])
    for c in pack:
        write_stump(c["id"], c["side"], c["end"], [{"id": b, "required": False} for b in c["logs"]])
    ids = [f"exile_core:{w}_crafting_stump" for w in [*CORE, *(c["id"] for c in pack)]]
    write_json(os.path.join(D, "tags/block/crafting_stumps.json"), {"replace": False, "values": ids})
    write_json(os.path.join(D, "tags/item/crafting_stumps.json"), {"replace": False, "values": ids})
    write_java([c["id"] for c in pack])
    lang = {f"block.exile_core.{w}_crafting_stump": f"{n} Crafting Stump" for w, (*_, n) in CORE.items()}
    write_lang(lang | {f"block.exile_core.{c['id']}_crafting_stump": names[c["id"]] for c in pack})
    for s in skipped:
        print("skipped " + s)
    print(f"{len(CORE)} core and {len(pack)} pack wood stumps written")
    return 0


if __name__ == "__main__":
    sys.exit(main())
