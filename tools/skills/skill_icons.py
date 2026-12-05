#!/usr/bin/env python3
"""One icon for every skill, and for everything a skill gives: each perk, level unlock and passive bonus, and for every
boon, flaw, background and origin of the creation sheet, and each species' gift and price (#740, #1733; docs/feedback.md § Icons before words). Every one has a picture of its own.

    python3 tools/skills/skill_icons.py                  # write the sprites
    python3 tools/skills/skill_icons.py --check          # exit 1 if one is missing, shared, unknown or stale
    python3 tools/skills/skill_icons.py --sheet out.png [mining cooking ...]   # every icon (or these skills') at 4x

The pictures are in tools/skills/icons: shapes/*.txt draws the things (one letter per material, ramps from
tools/textures/palette.json, shaded by modifier_icons.paint), tables/*.txt says which entry wears which. A shape with a
ChatGPT draft (tools/textures/icon_drafts.py) takes its form and light from that; its letters give materials and size. An entry's
icon is a shape, and up to two corner marks that say what is done to it:

    [mining] ore_pick                       the skill's own picture
    tap_test=stone+ear                      a perk, by its node id
    20=ore+eye                              an unlock, by its level
    dig_speed=pick+haste                    a bonus, by its stat
    vein_map=map~x:gold+pin.tl              ~letter:ramp repaints a material; .tl .tr .bl .br .mid moves a mark
    haste=@momentum+up                      @name is a Tinkers modifier's drawing (tools/textures/modifier_icons_*.py)

Written into Exile Core's GUI sprites: ledger/skill/<skill>, perk/<skill>/<node>, perk/<boon>,
unlock/<skill>/<level>, bonus/<skill>/<stat>, flaw/<flaw>, background/<background>, origin/<origin> (drawn whole only) and species/<species>/verb and /price. The client finds each by its id (ledger/client/LedgerInk).
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
from icon_drafts import Grid, redrawn  # noqa: E402
from modifier_icons import N, RAMPS, paint, png  # noqa: E402
from modifier_icons_art import ICONS, LETTERS  # noqa: E402
from modifier_icons_traits import TRAITS  # noqa: E402

HERE = Path(__file__).resolve().parent / "icons"
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
SPRITES = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites"
# Pictures drawn whole, by sprite path: they replace the composed one (a boon's or flaw's own drawing, no shared shape).
WHOLE = Path(__file__).resolve().parent / "icons" / "whole"
KINDS = ("ledger/skill", "perk", "unlock", "bonus", "flaw", "background", "origin", "species")
BOONS = "boons"

class Shapes:
    """The shapes drawn in shapes/*.txt (a mark's name starts with +), and what each is painted with."""

    def __init__(self) -> None:
        self.art: dict[str, list[str]] = {}
        self.ramps: dict[str, dict[str, str]] = {}
        self.file: dict[str, str] = {}
        self.grids: dict[str, Grid] = {}
        for path in sorted((HERE / "shapes").glob("*.txt")):
            name = None
            for line in path.read_text(encoding="utf-8").splitlines():
                if line.startswith("== "):
                    name, *swaps = line[3:].split()
                    name = "+" * (path.stem == "marks") + name
                    if name in self.art:
                        raise SystemExit(f"{path.name}: {name} is drawn twice")
                    self.art[name], self.file[name] = [], path.stem
                    self.ramps[name] = {"p": "parchment"} | dict(s.split("=") for s in swaps)
                elif line and not line.startswith("# ") and name:
                    self.art[name].append(line)

        for name, icon in (ICONS | TRAITS).items():   # the Tinkers modifiers' drawings, as @name
            art, swaps = icon if isinstance(icon, tuple) else (icon, {})
            name = "@" + name
            self.art[name], self.ramps[name] = art.strip("\n").split("\n"), swaps

    def plain(self, name: str) -> Grid:
        """A shape in its own materials: its ChatGPT draft if it has one, else its letters."""
        if name not in self.grids:
            ramps = self.ramps[name]
            self.grids[name] = redrawn(name, {
                (x, y): (ch.lower(), "#" if ch == "#" else ramps.get(ch.lower()) or LETTERS[ch.lower()], ch.isupper())
                for y, row in enumerate(self.art[name]) for x, ch in enumerate(row) if ch != "."})
        return dict(self.grids[name])

    def grid(self, spec: str) -> Grid:
        """A shape's pixels from (0, 0), by name and repaints (``map~x:gold``)."""
        name, *swaps = spec.split("~")
        if name not in self.art:
            raise KeyError(f"no shape {name!r}")
        paints = self.ramps[name] | dict(s.split(":") for s in swaps)
        out = self.plain(name)
        for p, (letter, ramp, light) in out.items():
            ramp = ramp if ramp == "#" else paints.get(letter, ramp)
            if ramp != "#" and ramp not in RAMPS:
                raise KeyError(f"no ramp {ramp!r} ({spec})")
            out[p] = (letter, ramp, light)
        w, h = size(out)
        if w > 14 or h > 14:
            raise ValueError(f"{name} is {w}x{h}, at most 14x14 so the outline fits")
        return out


def size(grid: Grid) -> tuple[int, int]:
    return max(x for x, _ in grid) + 1, max(y for _, y in grid) + 1


def centred(grid: Grid) -> Image.Image:
    w, h = size(grid)
    return paint({(x + (N - w) // 2, y + (N - h) // 2): v for (x, y), v in grid.items()})


def compose(shapes: Shapes, spec: str) -> Image.Image:
    """A shape centred, or pushed to the corner opposite its marks, with a pixel cleared round each mark (a mark in the
    middle is laid straight on the shape)."""
    base, *marks = spec.split("+")
    grid = shapes.grid(base)
    w, h = size(grid)
    placed = []
    for mark in marks:
        mark, _, corner = mark.partition(".")
        placed.append((shapes.grid("+" + mark), corner or ("br", "tl", "tr")[len(placed)]))
    first = placed[0][1].replace("mid", "") if placed else ""
    ox = 1 if "r" in first else N - 1 - w if "l" in first else (N - w) // 2
    oy = 1 if "b" in first else N - 1 - h if "t" in first else (N - h) // 2
    out = {(x + ox, y + oy): v for (x, y), v in grid.items()}
    for mark, corner in placed:
        mw, mh = size(mark)
        mid = corner == "mid"
        mx = (N - mw) // 2 if mid else N - 1 - mw if "r" in corner else 1
        my = (N - mh) // 2 if mid else N - 1 - mh if "b" in corner else 1
        at = {(x + mx, y + my): v for (x, y), v in mark.items()}
        for x, y in () if mid else at:
            for p in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                out.pop(p, None)
        out |= at
    return paint(out)


# ---- What needs an icon, and what the tables give it ---------------------------------------------------------------

def wanted() -> dict[str, str]:
    """Every entry the game has, by its table key ("mining", "mining tap_test", "boons diver") -> its sprite."""
    out: dict[str, str] = {}

    def need(key: str, sprite: str) -> None:
        if key in out:
            raise SystemExit(f"{key} names two things ({out[key]} and {sprite}); rename one")
        out[key] = sprite

    for path in sorted((DATA / "skills").glob("*.json")):
        d = json.loads(path.read_text(encoding="utf-8"))
        s = d["skill"]
        need(s, f"ledger/skill/{s}")
        for b in d["bonuses"]:
            stat = b["stat"].split(".", 1)[1]
            need(f"{s} b:{stat}", f"bonus/{s}/{stat}")
        for u in d["unlocks"]:
            need(f"{s} {u['level']}", f"unlock/{s}/{u['level']}")
        for branch in d["branches"]:
            for n in branch["nodes"]:
                need(f"{s} {n['id']}", f"perk/{s}/{n['id']}")
    for name in ("feats", "knacks"):   # knacks fill a level-up's empty slots and sit in the same Feats row
        for f in json.loads((DATA / f"feats/{name}.json").read_text(encoding="utf-8"))["feats"]:
            need(f"{BOONS} {f['id']}", f"perk/{f['id']}")
    for f in json.loads((DATA / "characters/flaws.json").read_text(encoding="utf-8"))["flaws"]:
        need(f"flaws {f['id']}", f"flaw/{f['id']}")
    for b in json.loads((DATA / "backgrounds/landfall.json").read_text(encoding="utf-8"))["backgrounds"]:
        need(f"backgrounds {b['id']}", f"background/{b['id']}")
    for o in json.loads((DATA / "characters/origins.json").read_text(encoding="utf-8"))["origins"]:
        need(f"origins {o['id']}", f"origin/{o['id']}")
    for sp in json.loads((DATA / "characters/species.json").read_text(encoding="utf-8"))["species"]:
        for side in ("verb", "price"):
            if sp.get(side):
                need(f"species {sp['id']}.{side}", f"species/{sp['id']}/{side}")
    return out


def tables() -> tuple[dict[str, str], list[str]]:
    """Table key -> icon spec, and what is wrong with the tables themselves."""
    out: dict[str, str] = {}
    wrong: list[str] = []

    def give(key: str, spec: str, path: Path) -> None:
        if key in out:
            wrong.append(f"{path.name}: {key} is listed twice")
        out[key] = spec

    for path in sorted((HERE / "tables").glob("*.txt")):
        section = None
        for line in path.read_text(encoding="utf-8").splitlines():
            if line.startswith("["):
                section, _, own = line[1:].partition("]")
                if own.strip():
                    give(section, own.strip(), path)
            elif line.strip() and not line.startswith("#"):
                for pair in line.split():
                    key, _, spec = pair.partition("=")
                    give(f"{section} {key}", spec, path)
    return out, wrong


def draw_all() -> tuple[dict[str, Image.Image], list[str]]:
    """Every wanted sprite that could be drawn, and every problem."""
    want, (table, wrong) = wanted(), tables()
    shapes = Shapes()
    # a picture drawn whole needs no table entry (an origin has only that)
    wrong += [f"{k}: no icon" for k, s in want.items() if k not in table and not (WHOLE / f"{s}.png").exists()]
    wrong += [f"{k}: an icon for nothing in the game" for k in table if k not in want]
    out: dict[str, Image.Image] = {}
    seen: dict[bytes, str] = {}
    for key, sprite in want.items():
        whole = WHOLE / f"{sprite}.png"   # drawn whole from a ChatGPT draft (tools/textures/whole_icons.py)
        if key not in table and not whole.exists():
            continue
        try:
            im = Image.open(whole).convert("RGBA") if whole.exists() else compose(shapes, table[key])
        except (KeyError, ValueError) as ex:
            wrong.append(f"{key}: {ex.args[0]} in {table[key]!r}")
            continue
        pixels = im.tobytes()
        if pixels in seen:
            wrong.append(f"{key}: the same picture as {seen[pixels]} ({table.get(key, 'drawn whole')})")
        seen[pixels] = key
        out[sprite] = im
    used = {"+" * (i > 0) + part.split("~")[0].split(".")[0] for spec in table.values() for i, part in enumerate(spec.split("+"))}
    wrong += [f"{n}: drawn in {shapes.file[n]}.txt, but nothing wears it" for n in shapes.file if n not in used]
    return out, wrong


def sheet(path: Path, icons: dict[str, Image.Image], scale: int = 4, cols: int = 16) -> None:
    cw, ch = N * scale + 8, N * scale + 14
    im = Image.new("RGBA", (cols * cw, -(-len(icons) // cols) * ch), (46, 40, 34, 255))
    d = ImageDraw.Draw(im)
    for i, (name, one) in enumerate(icons.items()):
        x, y = (i % cols) * cw + 4, (i // cols) * ch + 2
        d.rectangle((x, y, x + N * scale - 1, y + N * scale - 1), fill=(234, 220, 184, 255))
        im.alpha_composite(one.resize((N * scale, N * scale), Image.NEAREST), (x, y))
        d.text((x, y + N * scale), name.rsplit("/", 1)[-1][:11], fill=(230, 220, 200, 255))
    im.save(path)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("skills", nargs="*", help="with --sheet: only these skills (or 'boons', 'flaws', 'backgrounds', 'origins', 'skill', 'shapes')")
    args = ap.parse_args()
    if args.sheet and args.skills == ["shapes"]:
        shapes = Shapes()
        sheet(args.sheet, {n: centred(shapes.grid(n)) for n in shapes.art})
        return 0
    icons, wrong = draw_all()
    if args.sheet:
        pick = {"boons": lambda p: p.startswith("perk/") and p.count("/") == 1,
                "skill": lambda p: p.startswith("ledger/skill/"),
                "flaws": lambda p: p.startswith("flaw/"),
                "backgrounds": lambda p: p.startswith("background/"),
                "origins": lambda p: p.startswith("origin/")}
        keep = [pick.get(s, lambda p, s=s: p.split("/")[-2:][0] == s or p == f"ledger/skill/{s}") for s in args.skills]
        sheet(args.sheet, {k: v for k, v in icons.items() if not keep or any(f(k) for f in keep)})
        return 0
    files = {SPRITES / f"{k}.png": png(v) for k, v in icons.items()}
    if args.check:
        wrong += [f"{p.relative_to(ROOT)}: stale" for p, b in files.items() if not p.exists() or p.read_bytes() != b]
        wrong += [f"{p.relative_to(ROOT)}: nothing draws it" for k in KINDS for p in sorted((SPRITES / k).rglob("*.png"))
                  if p not in files]
    elif not wrong:
        for p, b in files.items():
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(b)
        for k in KINDS:
            for p in (SPRITES / k).rglob("*.png"):
                if p not in files:
                    p.unlink()
    print("\n".join(wrong) or f"{len(icons)} icons, one each")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
