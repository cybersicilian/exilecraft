#!/usr/bin/env python3
"""The working blocks, modelled as what they are (#1838): textures, block models, moving parts, items and blockstates.

    python3 tools/textures/working_blocks.py                 # write everything
    python3 tools/textures/working_blocks.py --check         # exit 1 if a file is stale
    python3 tools/textures/working_blocks.py --sheet <png> [block ...]   # also draw a review sheet

Boxes are in works_models.py, works_models_arms.py and works_foundry.py, faces in works_faces.py (fitted from ChatGPT drafts in
block_drafts/) and works_stamps.py (drawn by hand). A block's still boxes are its block model; each moving part is a
model of its own at models/block/works/<block>_<part>.json, moved by Exile Core's part/client package; the item shows
every box. Every model shares the textures in exile_core's textures/block/works/.

Blocks drawn here: charter, town_ledger, market_stall, cellar_counter, shop_counter, emporium_counter, trade_post (Exile Commons); cooks_table, work_crate,
storehouse_controller, arrow_turret, coin_turret, fire_control, arrow_rack, ammo_crate, munitions_rack, breaker,
electric_heater, vent_cap, barbed_coping, listening_drum, bound_chest, and the clay moulds (pick_head_mould,
axe_head_mould, blade_mould, ingot_mould; their items keep their sprites), the hand stations (works_hand.py), the workshops' furniture (works_room.py) (Exile Core); bell_mould, casting_ladle, bell_spout, bell_jack (Exile Frontier, the Sunken Foundry).
"""
from __future__ import annotations

import argparse
import copy
import io
import json
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from work_surfaces import apply_surface  # noqa: E402
import works_defence  # noqa: E402
import works_faces  # noqa: E402
import works_foundry  # noqa: E402
import works_hand  # noqa: E402
import works_lab  # noqa: E402
import works_pit  # noqa: E402
import works_room  # noqa: E402
import works_models  # noqa: E402
import works_models_arms  # noqa: E402
import works_pottery  # noqa: E402
from works_kit import Element, Works, cooled, culled, model, used  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
TEXTURE = "exile_core:block/works/{}"
COMMONS = ("charter", "town_ledger", "market_stall", "trade_post", "cellar_counter", "shop_counter", "emporium_counter")
FRONTIER = ("bell_mould", "casting_ladle", "bell_spout", "bell_jack")
STILL = ("work_crate", "electric_heater", "vent_cap", "bell_mould", "listening_drum", "scrubber", "storehouse_rack", "charcoal_pit",
         "landfill", "lined_landfill", "nullium_bin", *works_pottery.SHAPES)  # no facing
TURNS = {"north": 0, "east": 90, "south": 180, "west": 270}
# an item's face where the block's own is tinted by its renderer
ITEM_FACE = {"electric_heater": {"coil": "coil_cold"}}


def works() -> dict[str, Works]:
    return {**works_models.models(), **works_models_arms.models(), **works_foundry.models(), **works_defence.models(),
            **works_pottery.models(), **works_hand.models(), **works_room.models(),
            **works_pit.models(), **works_lab.models()}


def assets(namespace: str) -> Path:
    return ROOT / f"mods/{namespace.replace('_', '-')}/src/main/resources/assets/{namespace}"


def space(block: str) -> str:
    return "exile_commons" if block in COMMONS else "exile_frontier" if block in FRONTIER else "exile_core"


# blocks whose blockstate is kept by hand: it adds more than facing (the bound chest's fittings by grade)
# the crock (open, sealed), the rod holder (has_rod) and the pit kiln (stage)
OWN_STATES = {"bound_chest", "pickling_crock", "rod_holder", "pit_kiln"}


def states(block: str, w: Works) -> dict[str, object]:
    def at(name: str, turn: int) -> dict[str, object]:
        return {"model": f"{space(block)}:block/{name}", **({"y": turn} if turn else {})}
    if block in STILL and w.cold:
        return {"variants": {f"cold={str(cold).lower()}": at(block + ("_cold" if cold else ""), 0) for cold in (False, True)}}
    if block in STILL:
        return {"variants": {"": at(block, 0)}}
    if w.cold:
        return {"variants": {f"cold={str(cold).lower()},facing={f}": at(block + ("_cold" if cold else ""), t)
                             for cold in (False, True) for f, t in TURNS.items()}}
    if "formed" in w.variants:
        return {"variants": {f"facing={f},formed={str(formed).lower()}": at(block + ("_formed" if formed else ""), t)
                             for formed in (False, True) for f, t in TURNS.items()}}
    return {"variants": {f"facing={f}": at(block, t) for f, t in TURNS.items()}}


def item(block: str, w: Works) -> dict[str, object]:
    boxes = copy.deepcopy([*w.still, *(el for name, part in w.parts.items() if name not in w.unshown for el in part)])
    for el in boxes:
        for face in el["faces"].values():
            face["texture"] = "#" + ITEM_FACE.get(block, {}).get(face["texture"][1:], face["texture"][1:])
    m = model(boxes, TEXTURE, w.particle)
    top = max(el["to"][1] for el in boxes)
    if top > 18:  # taller than a block: smaller in the slot and the hand, its middle where a block's is
        k = round(0.625 * 16 / max(top, 16) + 0.06, 3)
        drop = round((8 - top / 2) * k * math.cos(math.radians(30)), 2)
        m["display"] = {"gui": {"rotation": [30, 225, 0], "translation": [0, drop, 0], "scale": [k] * 3},
                        "fixed": {"rotation": [0, 0, 0], "translation": [0, drop, 0], "scale": [0.4] * 3}}
    return m


def given(w: Works, m: dict[str, object]) -> dict[str, object]:
    """The model with the textures it is given."""
    return {**m, "textures": {k: w.given.get(v.rsplit("/", 1)[-1], v) for k, v in m["textures"].items()}}


def dressed(w: Works, m: dict[str, object]) -> dict[str, object]:
    """The model with its render type, and the textures it is given."""
    return {**({"render_type": w.layer} if w.layer else {}), **given(w, m)}


def written(data: dict[str, object]) -> str:
    """The JSON with one line for each box or variant."""
    rows = []
    for key, value in data.items():
        if isinstance(value, list):
            body = "[\n" + ",\n".join("    " + json.dumps(v) for v in value) + "\n  ]"
        elif isinstance(value, dict) and key == "variants":
            body = "{\n" + ",\n".join(f"    {json.dumps(k)}: {json.dumps(v)}" for k, v in value.items()) + "\n  }"
        else:
            body = json.dumps(value)
        rows.append(f"  {json.dumps(key)}: {body}")
    return "{\n" + ",\n".join(rows) + "\n}\n"


def files() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}

    def put(path: Path, data: dict[str, object]) -> None:
        if path.parent.name in ("block", "item") and "elements" in data:
            data = apply_surface(path.stem, data)
        out[path] = written(data).encode()

    tiles = works_faces.faces()
    wanted: set[str] = set()
    for block, w in works().items():
        base = assets(space(block))
        still = [culled(copy.deepcopy(el)) for el in w.still]
        if still:  # a block with only variants (the crock, open or shut) has no plain model
            put(base / f"models/block/{block}.json", dressed(w, model(still, TEXTURE, w.particle)))
        for name, extra in w.variants.items():
            put(base / f"models/block/{block}_{name}.json", model(still + extra, TEXTURE, w.particle))
            wanted |= used(extra)
        for name, boxes in w.parts.items():
            put(base / f"models/block/works/{block}_{name}.json", given(w, model(boxes, TEXTURE, w.particle)))
        if w.cold:  # its cold state: the still boxes and every part the cold state shows, gone cold
            put(base / f"models/block/{block}_cold.json", model(cooled(still, w.cold), TEXTURE, w.particle))
            wanted |= set(w.cold.values())
            for name, boxes in w.parts.items():
                if name not in w.unshown and used(boxes) & set(w.cold):
                    put(base / f"models/block/works/{block}_{name}_cold.json",
                        model(cooled(boxes, w.cold), TEXTURE, w.particle))
        shown = item(block, w) if still or w.parts else {"elements": []}
        if not w.sprite:
            put(base / f"models/item/{block}.json", dressed(w, shown))
        if block not in OWN_STATES:
            put(base / f"blockstates/{block}.json", states(block, w))
        wanted |= used(shown["elements"]) | {w.particle} | {t for part in w.parts.values() for t in used(part)}
        wanted -= set(w.given)
    for name in sorted(wanted):
        buf = io.BytesIO()
        tiles[name].save(buf, "PNG")
        out[assets("exile_core") / f"textures/block/works/{name}.png"] = buf.getvalue()
    unused = set(tiles) - wanted
    if unused:
        raise SystemExit(f"faces no model uses: {', '.join(sorted(unused))}")
    return out


def sheet(path: Path, only: list[str]) -> None:
    from block_preview import view
    faces = {"#" + k: v for k, v in works_faces.faces().items()}
    made = works()
    for w in made.values():
        for k, at in w.given.items():  # the game's own textures aren't in the repository: plain boards stand in
            own = assets("exile_core") / f"textures/{at.split(':')[1]}.png"
            faces["#" + k] = Image.open(own).convert("RGBA") if at.startswith("exile_core") else faces["#board"]
    names = only or list(made)
    cols, s = min(4, len(names)), 300
    out = Image.new("RGB", (cols * s, -(-len(names) // cols) * s), (96, 98, 104))
    for i, name in enumerate(names):
        w = made[name]
        boxes: list[Element] = [*w.still, *(el for part in [*w.parts.values(), *w.variants.values()] for el in part)]
        im = view({"elements": boxes}, faces, yaw=-155, pitch=28, px=11, size=s)
        out.paste(im, (i % cols * s, i // cols * s), im)
    out.save(path)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="exit 1 if a file differs from what would be written")
    ap.add_argument("--sheet", type=Path, help="write a review sheet here")
    ap.add_argument("blocks", nargs="*", help="the sheet's blocks (default all)")
    args = ap.parse_args()
    if args.sheet:
        sheet(args.sheet, args.blocks)
        return 0
    made = files()
    stale = [p for p, data in made.items() if not p.exists() or p.read_bytes() != data]
    if not args.check:
        for p in stale:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(made[p])
    print(f"{len(made)} files, {len(stale)} {'stale' if args.check else 'written'}")
    for p in stale if args.check else []:
        print("stale:", p.relative_to(ROOT))
    return 1 if args.check and stale else 0


if __name__ == "__main__":
    sys.exit(main())
