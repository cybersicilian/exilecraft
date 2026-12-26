"""Icons for exile_tinkers' Tinkers modifiers, and for Tinkers' own material traits that came without one (#1733,
docs/feedback.md § Icons before words): one 16x16 sprite each, so no two modifiers share a picture. Tinkers shows them
wherever it lists a modifier (station, recipe pages, books), and a tool's tooltip draws them in place of the names.

    python3 tools/textures/modifier_icons.py                  # write the sprites and modifier_icons.json
    python3 tools/textures/modifier_icons.py --check          # exit 1 if any is stale, missing or drawn twice
    python3 tools/textures/modifier_icons.py --sheet out.png  # every icon at 6x, named

A modifier may instead be drawn whole on a ChatGPT item sheet (item_drafts, cells exile_tinkers:gui/modifiers/<name>):
item_drafts.py writes that sprite and this script only lists it in the table. The art is in modifier_icons_art.py and, for the traits, modifier_icons_traits*.py (one letter per material, ramps from
palette.json); an icon with a ChatGPT draft (icon_drafts.py) takes its form and light from that. Shading is done here, by vanilla's rules: light from the top-left, and a 1 px outline in the darkest
shade of the material it bounds. Every modifier named in our lang file must have art (--check fails until it does; a plain run writes the rest and
lists it, and Tinkers shows its name meanwhile), and every drawing a modifier. A
trait that is another modifier under a second id takes that modifier's icon (SAME).
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from icon_drafts import Grid as Painted, redrawn  # noqa: E402
from modifier_icons_art import ICONS, LETTERS  # noqa: E402
from modifier_icons_traits import SAME, TRAITS  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
NS = "exile_tinkers"
ASSETS = ROOT / "mods/exile-tinkers/src/main/resources/assets" / NS
SPRITES = ASSETS / "textures/gui/modifiers"
TABLE = ASSETS / "tinkering/modifier_icons.json"
# Use the related modifier's sprite until the dedicated artwork lands (#1733).
FALLBACK = {"grounding_band": "lead_lined", "hushcall": "hush", "drag_under": "undertow",
            "tensium_soles": "anchor", "pyrrhium_lining": "heatsink"}
RAMPS: dict[str, list[str]] = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
INK = "140c07"
N = 16
Grid = dict[tuple[int, int], str]


def read(art: str) -> Grid:
    """The art's letters by pixel."""
    rows = art.strip("\n").split("\n")
    w, h = max(map(len, rows)), len(rows)
    assert w <= 14 and h <= 14, f"art is {w}x{h}, at most 14x14 so the outline fits"
    return {(x, y): ch for y, row in enumerate(rows) for x, ch in enumerate(row) if ch != "."}


def draw(icon, name: str = "") -> Image.Image:
    """A letter drawing, or its ChatGPT draft if it has one by that name, centred on the 16x16 sprite."""
    art, swaps = icon if isinstance(icon, tuple) else (icon, {})

    def cell(ch: str) -> tuple[str, str, bool]:
        letter = ch.lower()
        return letter, "#" if ch == "#" else swaps.get(letter, LETTERS[letter]), ch.isupper()

    letters = {p: cell(ch) for p, ch in read(art).items()}
    grid = redrawn(f"@{name}", letters)
    rows = art.strip("\n").split("\n")
    w, h = (max(map(len, rows)), len(rows)) if grid is letters else (max(p[i] for p in grid) + 1 for i in (0, 1))
    return paint({(x + (N - w) // 2, y + (N - h) // 2): v for (x, y), v in grid.items()})


def paint(grid: Painted) -> Image.Image:
    """Shades a picture given as pixel -> (letter, ramp or "#" for ink, light), and outlines it."""
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))

    def same(x: int, y: int, letter: str) -> bool:
        return grid.get((x, y), (".", "", False))[0] == letter

    def put(x: int, y: int, colour: str) -> None:
        im.putpixel((x, y), tuple(int(colour[i:i + 2], 16) for i in (0, 2, 4)) + (255,))

    for (x, y), (letter, ramp, bright) in grid.items():
        if ramp == "#":
            put(x, y, INK)
            continue
        r = RAMPS[ramp]
        mid = len(r) // 2
        if isinstance(bright, float):  # a draft's own shade
            put(x, y, r[0] if bright < 0 else r[1 + round(bright * (len(r) - 2))])
            continue
        if bright:
            put(x, y, r[-2])
            continue
        lit = not same(x, y - 1, letter) or not same(x - 1, y, letter)
        dim = not same(x, y + 1, letter) or not same(x + 1, y, letter)
        put(x, y, r[mid + (1 if lit and not dim else -1 if dim and not lit else 0)])
    for y in range(N):
        for x in range(N):
            if (x, y) in grid:
                continue
            near = [grid[p] for p in ((x, y - 1), (x - 1, y), (x + 1, y), (x, y + 1)) if p in grid]
            if near:
                put(x, y, INK if near[0][1] == "#" else RAMPS[near[0][1]][0])
    return im


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def modifiers() -> set[str]:
    lang = json.loads((ASSETS / "lang/en_us.json").read_text())
    return {k.split(".")[2] for k in lang if k.startswith(f"modifier.{NS}.")}


def drafted() -> set[str]:
    """Modifiers drawn whole from a ChatGPT item sheet (item_drafts/sheets.json, cells exile_tinkers:gui/modifiers/<name>):
    item_drafts.py writes their sprites, so here they only join the table. A letter drawing in ICONS still wins."""
    sheets = json.loads((ROOT / "tools/textures/item_drafts/sheets.json").read_text())
    prefix = f"{NS}:gui/modifiers/"
    return {n[len(prefix):] for s in sheets.values() for c in s["cells"] for n in c
            if n.startswith(prefix) and "/" not in n[len(prefix):]} - set(ICONS)


def outputs() -> dict[Path, bytes]:
    out = {SPRITES / f"{k}.png": png(draw(v, k)) for k, v in ICONS.items()}
    out |= {SPRITES / f"trait/{k}.png": png(draw(v, k)) for k, v in TRAITS.items()}
    table = {f"{NS}:{k}": f"{NS}:gui/modifiers/{k}" for k in [*ICONS, *sorted(drafted())]}
    table |= {f"tconstruct:{k}": f"{NS}:gui/modifiers/trait/{k}" for k in TRAITS}
    table |= {f"tconstruct:{k}": v for k, v in SAME.items()}
    for alias, source in FALLBACK.items():
        table.setdefault(f"{NS}:{alias}", table[f"{NS}:{source}"])
    out[TABLE] = (json.dumps(table, indent=2) + "\n").encode()
    return out


def problems() -> list[str]:
    named, found = modifiers(), []
    whole = drafted()
    # An explicitly shared sprite is usable only if the target has real art.
    direct = set(ICONS) | whole
    shared = {key for key, source in FALLBACK.items() if source in direct}
    found += [f"{k}: no icon" for k in sorted(named - direct - shared)]
    found += [f"{k}: drawn, but no modifier has that name" for k in sorted((set(ICONS) | whole) - named)]
    seen: dict[bytes, str] = {}
    for k, v in (ICONS | TRAITS).items():
        pixels = draw(v, k).tobytes()
        if pixels in seen:
            found.append(f"{k}: the same picture as {seen[pixels]}")
        seen[pixels] = k
    return found


def sheet(path: Path, icons: dict) -> None:
    s, cols = 6, 10
    cw, ch = N * s + 14, N * s + 26
    names = list(icons)
    im = Image.new("RGBA", (cols * cw, -(-len(names) // cols) * ch), (46, 40, 34, 255))
    d = ImageDraw.Draw(im)
    for i, k in enumerate(names):
        x, y = (i % cols) * cw + 7, (i // cols) * ch + 4
        d.rectangle((x, y, x + N * s, y + N * s), fill=(139, 139, 139, 255))
        one = draw(icons[k], k)
        im.alpha_composite(one.resize((N * s, N * s), Image.NEAREST), (x, y))
        im.alpha_composite(one, (x + N * s - 14, y + N * s + 4))
        d.text((x, y + N * s + 6), k[:13], fill=(230, 220, 200, 255))
    im.save(path)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--only", choices=["ours", "traits"], help="which icons the sheet shows")
    args = ap.parse_args()
    bad = problems()
    out = outputs()
    if args.sheet:
        sheet(args.sheet, {"ours": ICONS, "traits": TRAITS}[args.only] if args.only else ICONS | TRAITS)
        return 0
    if args.check:
        bad += [f"{p.relative_to(ROOT)}: stale" for p, b in out.items() if not p.exists() or p.read_bytes() != b]
        whole = {SPRITES / f"{k}.png" for k in drafted()}
        bad += [f"{p.relative_to(ROOT)}: not drawn yet (item_drafts.py)" for p in sorted(whole) if not p.exists()]
        bad += [f"{p.relative_to(ROOT)}: nothing draws it" for p in sorted(SPRITES.rglob("*.png")) if p not in out and p not in whole]
    elif not [b for b in bad if not b.endswith(": no icon")]:   # a modifier with no art yet shows as its name
        for p, b in out.items():
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(b)
    print("\n".join(bad) or f"{len(ICONS)} modifier icons and {len(TRAITS)} trait icons, one each")
    return 1 if [b for b in bad if args.check or not b.endswith(": no icon")] else 0


if __name__ == "__main__":
    sys.exit(main())
