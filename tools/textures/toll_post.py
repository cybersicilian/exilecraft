#!/usr/bin/env python3
"""The realms' toll post and its boom (Exile Legends, #1914): block models, item model and blockstates.

    python3 tools/textures/toll_post.py                  # write everything
    python3 tools/textures/toll_post.py --check          # exit 1 if a file is stale
    python3 tools/textures/toll_post.py --sheet <png>    # also draw a review sheet

Built from the works kit's boxes (works_kit.py) on the works textures Exile Core already has (timber, post, plate,
brass, red, linen, board, bar), so it adds no texture of its own. Drawn facing north: the boom runs north (z = 0) from
the post, the road runs east-west, and the board's east and west faces carry the arms and the toll, which
`realm/toll/client/TollPostRenderer` paints on the board (x 7.5..8.5, z 3..13, y 15..25).
"""
from __future__ import annotations

import argparse
import copy
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from work_surfaces import apply_surface  # noqa: E402
from working_blocks import written  # noqa: E402
from works_kit import Element, box, culled, model  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
ASSETS = ROOT / "mods/exile-legends/src/main/resources/assets/exile_legends"
TEXTURE = "exile_core:block/works/{}"
TURNS = {"north": 0, "east": 90, "south": 180, "west": 270}
STRIPE = 4  # texels of red, then of white, along the boom


def striped(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float, axis: str) -> list[Element]:
    """A painted pole, red and white in STRIPE-texel bands along `axis` ('y' or 'z'), so lengths line up end to end."""
    lo, hi = (y0, y1) if axis == "y" else (z0, z1)
    out, at = [], lo
    while at < hi:
        end = min(hi, (at // STRIPE + 1) * STRIPE)
        paint = "red" if int(at // STRIPE) % 2 == 0 else "linen"
        out.append(box(x0, at, z0, x1, end, z1, paint) if axis == "y" else box(x0, y0, at, x1, y1, end, paint))
        at = end
    return out


def post() -> list[Element]:
    """The post: an iron-shod shaft, coin boxes on both road sides, the boom's pivot, and the board on top."""
    return [
        box(5, 0, 5, 11, 2, 11, "plate"),                       # iron shoe
        box(6, 2, 6, 10, 15, 10, "post", up="end"),             # shaft
        box(5.5, 9, 5.5, 10.5, 10, 10.5, "plate"),              # band
        box(10, 6, 6.5, 12, 10, 9.5, "brass"),                  # coin box, east
        box(4, 6, 6.5, 6, 10, 9.5, "brass"),                    # coin box, west
        box(10.5, 9.5, 7.5, 12.5, 10, 8.5, "bar"),              # slots
        box(3.5, 9.5, 7.5, 5.5, 10, 8.5, "bar"),
        box(6.5, 10, 3, 9.5, 15, 6, "plate"),                   # pivot bracket
        box(5.5, 12, 4, 10.5, 13, 5, "brass"),                  # pivot pin
        box(7, 14, 5, 9, 17, 6, "plate"),                       # straps holding the board
        box(7, 14, 10, 9, 17, 11, "plate"),
        box(7.5, 15, 3, 8.5, 25, 13, "board"),                  # the board (painted by the renderer)
        box(7, 25, 2.5, 9, 26, 13.5, "timber"),                 # its cap
    ]


def arm_down() -> list[Element]:
    """The boom's root, down: it runs on into the first length of boom north of the post."""
    return striped(6.5, 11, 0, 9.5, 14, 3, "z")


def arm_up() -> list[Element]:
    """The boom raised: upright beside the board, as tall again as the post."""
    return striped(6.5, 12, 0, 9.5, 32, 3, "y")


def bar(shut: bool) -> list[Element]:
    """One length of boom along z; shut, chained round with crossed planks under it."""
    out = striped(6.5, 11, 0, 9.5, 14, 16, "z")
    if shut:
        out += [box(6, 10.5, 7, 10, 14.5, 9, "bar"),            # chain wrapped round
                box(7, 5, 1, 9, 7, 15, "timber", rot=("x", 45, (8, 6, 8))),
                box(7, 5, 1, 9, 7, 15, "timber", rot=("x", -45, (8, 6, 8)))]
    return out


def item(boxes: list[Element]) -> dict[str, object]:
    m = model(copy.deepcopy(boxes), TEXTURE, "timber")
    top = max(el["to"][1] for el in boxes)
    k = round(0.625 * 16 / max(top, 16) + 0.06, 3)
    m["display"] = {"gui": {"rotation": [30, 225, 0], "translation": [0, round((8 - top / 2) * k * 0.866, 2), 0],
                            "scale": [k] * 3},
                    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.4] * 3}}
    return m


def models() -> dict[str, list[Element]]:
    return {"toll_post": post() + arm_down(), "toll_post_open": post() + arm_up(),
            "toll_bar": bar(False), "toll_bar_shut": bar(True)}


def states() -> dict[str, dict[str, object]]:
    def at(name: str, turn: int) -> dict[str, object]:
        return {"model": f"exile_legends:block/{name}", **({"y": turn} if turn else {})}
    posts = {f"facing={f},law={law},open={str(o).lower()}": at("toll_post_open" if o else "toll_post", t)
             for f, t in TURNS.items() for law in ("free", "tolled", "shut") for o in (False, True)}
    bars = {f"axis={a},open={str(o).lower()},shut={str(s).lower()}": at("toll_bar_shut" if s else "toll_bar",
                                                                        0 if a == "z" else 90)
            for a in ("x", "z") for o in (False, True) for s in (False, True)}
    return {"toll_post": {"variants": posts}, "toll_bar": {"variants": bars}}


def files() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}
    for name, boxes in models().items():
        still = [culled(copy.deepcopy(el)) for el in boxes]
        out[ASSETS / f"models/block/{name}.json"] = written(apply_surface(name, model(still, TEXTURE, "timber"))).encode()
    out[ASSETS / "models/item/toll_post.json"] = written(apply_surface("toll_post", item(models()["toll_post"]))).encode()
    for name, data in states().items():
        out[ASSETS / f"blockstates/{name}.json"] = written(data).encode()
    return out


def sheet(path: Path) -> None:
    from PIL import Image

    from block_preview import view
    tex = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block/works"
    faces = {"#" + p.stem: Image.open(p).convert("RGBA") for p in tex.glob("*.png")}
    made = models()
    scenes = {"tolled (boom down)": made["toll_post"] + shift(made["toll_bar"], 5),
              "paid (boom up)": made["toll_post_open"],
              "shut by law": made["toll_post"] + shift(made["toll_bar_shut"], 5)}
    s = 360
    out = Image.new("RGB", (len(scenes) * s, s), (96, 98, 104))
    for i, boxes in enumerate(scenes.values()):
        im = view({"elements": boxes}, faces, yaw=-130, pitch=24, px=7, size=s)
        out.paste(im, (i * s, 0), im)
    out.save(path)


def shift(boxes: list[Element], lengths: int) -> list[Element]:
    """The boom's lengths laid north of the post, for the sheet."""
    out = []
    for k in range(1, lengths + 1):
        for el in copy.deepcopy(boxes):
            el["from"][2] -= 16 * k
            el["to"][2] -= 16 * k
            if "rotation" in el:
                el["rotation"]["origin"][2] -= 16 * k
            out.append(el)
    return out


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="exit 1 if a file differs from what would be written")
    ap.add_argument("--sheet", type=Path, help="write a review sheet here")
    args = ap.parse_args()
    if args.sheet:
        sheet(args.sheet)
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
