#!/usr/bin/env python3
"""Pack metal blocks and nuggets (#3364): textures, models, blockstates, loot, tags, recipes, and lang.

Covers the 8 pack metals so every metal has ingot + nugget + storage block cleanly wired across Create pressing
(9 ingots -> heated basin -> block), hand unpacking (block -> 9 ingots; ingot <-> 9 nuggets), #c: tags, and
Title Case lang entries. Enderite nugget PNG is drawn by wild_items.py; prometheum nugget PNG by oritech_items.py;
prometheum block design lives in oritech_blocks.py.

Usage:
  python3 tools/textures/pack_metals.py [--check]
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))

import oritech_blocks as ob  # noqa: E402
from item_drafts import drawn  # noqa: E402
import oritech_items as oi  # noqa: E402
from pixel_style import Canvas, clumps, streaks  # noqa: E402

MOD_DIRS = {
    "exile_core": ROOT / "mods/exile-core/src/main/resources",
    "exile_frontier": ROOT / "mods/exile-frontier/src/main/resources",
    "exile_tinkers": ROOT / "mods/exile-tinkers/src/main/resources",
    "exile_wilderness": ROOT / "mods/exile-wilderness/src/main/resources",
    "oritech": ROOT / "mods/oritech/common/src/main",
}

TAG_ROOT = ROOT / "datapacks/exile-tags/data/c/tags"
RECIPE_ROOT = ROOT / "datapacks/exile-progression/data/exile_core/recipe"


def bellbronze_block() -> Canvas:
    label, joint = ob.bands([5, 6, 5], [[11], [3, 12], [7]])
    c = ob.plate("bellbronze", label, joint, streaks(401, 1, [3, 4, 5], [2, 6, 2], run=(3, 7)))
    ob.glint(c, 5, 8, 2, 6)
    return c


def verdigris_alloy_block() -> Canvas:
    label, joint = ob.grid_cells(8)
    c = ob.plate("verdigris_alloy", label, joint, clumps(402, [3, 4, 5], [3, 5, 2], grain=2))
    ob.glint(c, 2, 5, 2, 6)
    ob.glint(c, 10, 13, 2, 5)
    return c


def scorchsteel_block() -> Canvas:
    # scorchsteel ramp has 6 shades (0..5)
    seams = [[15], [7]]
    label, joint = ob.bands([8, 8], seams)
    c = ob.plate("scorchsteel", label, joint, streaks(403, 1, [2, 3, 4], [2, 6, 2], run=(3, 8)))
    c.idx = np.clip(c.idx, 0, 5)
    for k, (x,) in enumerate(seams):
        for dx in (2, -4):
            for y in (8 * k + 2, 8 * k + 5):
                c.idx[y, (x + dx) % 16] = 5
                c.idx[(y + 1) % 16, (x + dx + 1) % 16] = 1
    return c


def cinderite_block() -> Canvas:
    label, joint = ob.diagonal_strakes(8)
    c = ob.plate("cinderite", label, joint, clumps(404, [3, 4, 5], [2, 6, 2], grain=2))
    ob.glint(c, 4, 6, 2, 6)
    return c


def starsteel_block() -> Canvas:
    label, joint = ob.inset_panel(3)
    c = ob.plate("starsteel", label, joint, clumps(405, [3, 4, 5], [2, 6, 2], grain=2), sink=label == 2)
    ob.glint(c, 5, 9, 3, 6)
    ob.glint(c, 10, 5, 2, 6)
    return c


def enderite_block() -> Canvas:
    label, joint = ob.diagonal_strakes(4)
    c = ob.plate("enderite", label, joint, streaks(406, 0, [3, 4, 5], [2, 6, 2], run=(3, 7)))
    ob.glint(c, 6, 10, 2, 6)
    return c


def prismium_block() -> Canvas:
    label, joint = ob.inset_panel(2)
    c = ob.plate("glimmer", label, joint, clumps(408, [3, 4, 5], [2, 5, 3], grain=2))
    ob.glint(c, 4, 10, 3, 6)
    ob.glint(c, 9, 5, 3, 6)
    return c


METALS: list[dict] = [
    {
        "name": "bellbronze",
        "title": "Bellbronze",
        "ramp": "bellbronze",
        "block": "exile_frontier:bellbronze_block",
        "ingot": "exile_frontier:bellbronze_ingot",
        "nugget": "exile_frontier:bellbronze_nugget",
        "block_fn": bellbronze_block,
        "nugget_seed": 301,
    },
    {
        "name": "verdigris_alloy",
        "title": "Verdigris Alloy",
        "ramp": "verdigris_alloy",
        "block": "exile_core:verdigris_alloy_block",
        "ingot": "exile_core:verdigris_alloy_ingot",
        "nugget": "exile_core:verdigris_alloy_nugget",
        "block_fn": verdigris_alloy_block,
        "nugget_seed": 302,
    },
    {
        "name": "scorchsteel",
        "title": "Scorchsteel",
        "ramp": "scorchsteel",
        "block": "exile_frontier:scorchsteel_block",
        "ingot": "exile_frontier:scorchsteel_ingot",
        "nugget": "exile_frontier:scorchsteel_nugget",
        "block_fn": scorchsteel_block,
        "nugget_seed": 303,
    },
    {
        "name": "cinderite",
        "title": "Cinderite",
        "ramp": "cinderite",
        "block": "exile_frontier:cinderite_block",
        "ingot": "exile_frontier:cinderite_ingot",
        "nugget": "exile_frontier:cinderite_nugget",
        "block_fn": cinderite_block,
        "nugget_seed": 304,
    },
    {
        "name": "starsteel",
        "title": "Starsteel",
        "ramp": "starsteel",
        "block": "exile_core:starsteel_block",
        "ingot": "exile_tinkers:starsteel_ingot",
        "nugget": "exile_tinkers:starsteel_nugget",
        "block_fn": starsteel_block,
        "nugget_seed": 305,
    },
    {
        "name": "enderite",
        "title": "Enderite",
        "ramp": "enderite",
        "block": "exile_wilderness:enderite_block",
        "ingot": "exile_wilderness:enderite_ingot",
        "nugget": "exile_wilderness:enderite_nugget",
        "block_fn": enderite_block,
        "nugget_seed": None,  # drawn by wild_items.py
    },
    {
        "name": "prometheum",
        "title": "Prometheum",
        "ramp": "prometheum",
        "block": "oritech:prometheum_block",
        "ingot": "oritech:prometheum_ingot",
        "nugget": "oritech:prometheum_nugget",
        "block_fn": ob.prometheum_block,
        "nugget_seed": None,  # drawn by oritech_items.py
    },
    {
        "name": "prismium",
        "title": "Prismium",
        "ramp": "glimmer",
        "block": "exile_frontier:prismium_block",
        "ingot": "exile_frontier:prismium_ingot",
        "nugget": "exile_frontier:prismium_nugget",
        "block_fn": prismium_block,
        "nugget_seed": 308,
    },
]


def asset_base(ns: str, kind: str) -> Path:
    root = MOD_DIRS[ns]
    if ns == "oritech":
        if kind == "textures":
            return root / "resources/assets/oritech"
        if kind == "lang":
            return root / "resources/assets/oritech/lang/en_us.json"
        if kind == "data":
            return root / "generated/data"
        return root / "generated/assets/oritech"
    if kind == "lang":
        return root / f"assets/{ns}/lang/en_us.json"
    if kind == "data":
        return root / "data"
    return root / f"assets/{ns}"


def write_png(path: Path, im: Image.Image, check: bool, stale: list[str]) -> None:
    if check:
        if not path.exists():
            stale.append(str(path.relative_to(ROOT)))
        else:
            existing = Image.open(path).convert("RGBA")
            if existing.tobytes() != im.convert("RGBA").tobytes():
                stale.append(str(path.relative_to(ROOT)))
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    im.save(path)


def write_json(path: Path, obj: dict, check: bool, stale: list[str], indent: int = 2) -> None:
    text = json.dumps(obj, indent=indent, ensure_ascii=False) + "\n"
    if check:
        if not path.exists() or path.read_text(encoding="utf-8") != text:
            stale.append(str(path.relative_to(ROOT)))
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


def merge_tag_values(path: Path, add_entries: list[str | dict], check: bool, stale: list[str], *, sort_dicts: bool = False) -> None:
    data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"replace": False, "values": []}
    vals = list(data.get("values", []))
    seen = {e["id"] if isinstance(e, dict) else e for e in vals}
    changed = False
    for entry in add_entries:
        eid = entry["id"] if isinstance(entry, dict) else entry
        if eid not in seen:
            vals.append(entry)
            seen.add(eid)
            changed = True
    if sort_dicts and changed:
        vals = sorted(vals, key=lambda e: e["id"] if isinstance(e, dict) else e)
    if changed or not path.exists():
        data["values"] = vals
        write_json(path, data, check, stale)


def update_lang(path: Path, updates: dict[str, str], check: bool, stale: list[str]) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    changed = False
    for k, v in updates.items():
        if data.get(k) != v:
            data[k] = v
            changed = True
    if changed:
        # Preserve trailing newline without disturbing unicode
        write_json(path, data, check, stale)


# The pack pins upstream Oritech until #267. Its ingot is present, but only our fork adds these forms.
FORK_ONLY = {"oritech:prometheum_nugget", "oritech:prometheum_block"}


def form_tag(form: str) -> dict:
    entry = {"id": form, "required": False} if form in FORK_ONLY else form
    return {"replace": False, "values": [entry]}


def mod_conditions(*ids: str) -> list[dict]:
    mods = sorted({i.split(":", 1)[0] for i in ids if not i.startswith("#")} - {"minecraft", "c"})
    conditions = [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]
    conditions.extend({"type": "neoforge:item_exists", "item": item} for item in ids if item in FORK_ONLY)
    return conditions


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    drafted = drawn()

    ramps = json.loads((HERE / "palette.json").read_text(encoding="utf-8"))["ramps"]
    stale: list[str] = []

    pickaxe_adds: dict[str, list[str]] = {}
    lang_adds: dict[str, dict[str, str]] = {}
    root_nuggets: list[dict] = []
    root_blocks: list[dict] = []

    for m in METALS:
        name = m["name"]
        title = m["title"]
        b_ns, b_path = m["block"].split(":", 1)
        i_ns, _ = m["ingot"].split(":", 1)
        n_ns, n_path = m["nugget"].split(":", 1)

        # 1. Block texture + assets
        block_fn: Callable[[], Canvas] = m["block_fn"]
        block_im = block_fn().render(ramps)
        write_png(asset_base(b_ns, "textures") / "textures/block" / f"{b_path}.png", block_im, args.check, stale)

        write_json(
            asset_base(b_ns, "assets") / "blockstates" / f"{b_path}.json",
            {"variants": {"": {"model": f"{b_ns}:block/{b_path}"}}},
            args.check,
            stale,
        )
        write_json(
            asset_base(b_ns, "assets") / "models/block" / f"{b_path}.json",
            {"parent": "minecraft:block/cube_all", "textures": {"all": f"{b_ns}:block/{b_path}"}},
            args.check,
            stale,
        )
        write_json(
            asset_base(b_ns, "assets") / "models/item" / f"{b_path}.json",
            {"parent": f"{b_ns}:block/{b_path}"},
            args.check,
            stale,
        )
        write_json(
            asset_base(b_ns, "data") / b_ns / "loot_table/blocks" / f"{b_path}.json",
            {
                "type": "minecraft:block",
                "pools": [
                    {
                        "bonus_rolls": 0.0,
                        "conditions": [{"condition": "minecraft:survives_explosion"}],
                        "entries": [{"type": "minecraft:item", "name": m["block"]}],
                        "rolls": 1.0,
                    }
                ],
            },
            args.check,
            stale,
        )
        pickaxe_adds.setdefault(b_ns, []).append(m["block"])
        lang_adds.setdefault(b_ns, {})[f"block.{b_ns}.{b_path}"] = f"Block of {title}"

        # 2. Nugget texture (if owned here) + item model + lang
        if m["nugget_seed"] is not None and f"{n_ns}:item/{n_path}" not in drafted:
            nugget_im = oi.draw("nugget", m["ramp"], m["nugget_seed"]).render(ramps)
            write_png(asset_base(n_ns, "textures") / "textures/item" / f"{n_path}.png", nugget_im, args.check, stale)

        write_json(
            asset_base(n_ns, "assets") / "models/item" / f"{n_path}.json",
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"{n_ns}:item/{n_path}"}},
            args.check,
            stale,
        )
        lang_adds.setdefault(n_ns, {})[f"item.{n_ns}.{n_path}"] = f"{title} Nugget"

        # 3. Common c: tags
        write_json(TAG_ROOT / "item/nuggets" / f"{name}.json", form_tag(m["nugget"]), args.check, stale)
        write_json(TAG_ROOT / "item/storage_blocks" / f"{name}.json", form_tag(m["block"]), args.check, stale)
        write_json(TAG_ROOT / "block/storage_blocks" / f"{name}.json", form_tag(m["block"]), args.check, stale)
        root_nuggets.append({"id": f"#c:nuggets/{name}", "required": False})
        root_blocks.append({"id": f"#c:storage_blocks/{name}", "required": False})

        # 4. Recipes: pressing (hot basin), unpacking block -> ingots, ingot <-> nuggets
        write_json(
            RECIPE_ROOT / "pressing" / b_ns / f"{b_path}.json",
            {
                "type": "create:compacting",
                "ingredients": [{"tag": f"c:ingots/{name}"} for _ in range(9)],
                "results": [{"id": m["block"]}],
                "heat_requirement": "heated",
                "neoforge:conditions": mod_conditions(m["block"], m["ingot"]),
            },
            args.check,
            stale,
        )
        write_json(
            RECIPE_ROOT / "unpacking" / b_ns / f"{name}_from_block.json",
            {
                "type": "minecraft:crafting_shapeless",
                "category": "misc",
                "ingredients": [{"tag": f"c:storage_blocks/{name}"}],
                "result": {"id": m["ingot"], "count": 9},
                "neoforge:conditions": mod_conditions(m["block"], m["ingot"]),
            },
            args.check,
            stale,
        )
        write_json(
            RECIPE_ROOT / "unpacking" / n_ns / f"{name}_nugget_from_ingot.json",
            {
                "type": "minecraft:crafting_shapeless",
                "category": "misc",
                "ingredients": [{"tag": f"c:ingots/{name}"}],
                "result": {"id": m["nugget"], "count": 9},
                "neoforge:conditions": mod_conditions(m["ingot"], m["nugget"]),
            },
            args.check,
            stale,
        )
        write_json(
            RECIPE_ROOT / "unpacking" / i_ns / f"{name}_ingot_from_nuggets.json",
            {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "pattern": ["###", "###", "###"],
                "key": {"#": {"tag": f"c:nuggets/{name}"}},
                "result": {"id": m["ingot"], "count": 1},
                "neoforge:conditions": mod_conditions(m["ingot"], m["nugget"]),
            },
            args.check,
            stale,
        )

    for ns, blocks in sorted(pickaxe_adds.items()):
        merge_tag_values(asset_base(ns, "data") / "minecraft/tags/block/mineable/pickaxe.json", blocks, args.check, stale)

    merge_tag_values(TAG_ROOT / "item/nuggets.json", root_nuggets, args.check, stale, sort_dicts=True)
    merge_tag_values(TAG_ROOT / "item/storage_blocks.json", root_blocks, args.check, stale, sort_dicts=True)
    merge_tag_values(TAG_ROOT / "block/storage_blocks.json", root_blocks, args.check, stale, sort_dicts=True)

    for ns, updates in sorted(lang_adds.items()):
        update_lang(asset_base(ns, "lang"), updates, args.check, stale)

    if args.check:
        if stale:
            for p in stale:
                print("stale:", p)
            return 1
        print(f"OK: {len(METALS)} pack metals up to date")
        return 0
    print(f"wrote assets, tags, recipes, and lang for {len(METALS)} pack metals")
    return 0


if __name__ == "__main__":
    sys.exit(main())
