#!/usr/bin/env python3
"""The metal family's missing item forms (#1826): dust, rod, wire and gear for the pack's metals, from one table.

Logical completion (design rules 5 and 6) gives every metal the same forms. Where no mod in the pack has a form, Exile
Core registers it (`crafting/MetalFamily.java`, the same table) and this writes everything else it needs: the 16 px
icon, the item model, the name, its `#c:` tag, its recipe, its ledger row and its member of the family manifest.

  dust   milled from the ingot (Create millstone)
  rod    rolled from the ingot, two a roll (Create Crafts & Additions rolling mill, as its own rods are)
  wire   rolled from the sheet, two a roll (the same mill)
  gear   four sheets about a rod, at the workbench

The decor set (cut, bricks, tiles, pillar, grate, bars, chain, door, trapdoor, lantern) and the tin and silver ores
and raws are blocks and are not written here yet.

Usage:
  python3 tools/textures/metal_family.py [--check] [--sheet OUT.png]
"""
from __future__ import annotations

import argparse
import csv
import io
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))

import oritech_items as oi  # noqa: E402
from pixel_style import Canvas  # noqa: E402

NS = "exile_core"
RES = ROOT / "mods/exile-core/src/main/resources"
JAVA = ROOT / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/crafting/MetalFamily.java"
TAGS = RES / "data/c/tags/item"  # beside Exile Core's other #c: tags for its own items; check.py reads them here
RECIPES = ROOT / "datapacks/exile-progression/data/exile_core/recipe/metal_family"
LEDGER = ROOT / "docs/progression/ledger/materials.csv"
LEDGER_JSON = RES / "data/exile_core/exile/progression/materials.json"
MANIFEST = RES / "data/exile_core/exile/families/pack.json"
ISSUE = "#1826"

# name, title, ramp (palette.json), act of its ingot, forms no mod in the pack has
METALS = [
    ("copper", "Copper", "copper", 0, ["gear"]),
    ("tin", "Tin", "tin", 1, ["dust", "rod", "wire", "gear"]),
    ("zinc", "Zinc", "zinc", 1, ["dust", "rod", "wire", "gear"]),
    ("lead", "Lead", "lead", 2, ["rod", "wire", "gear"]),
    ("silver", "Silver", "silver", 2, ["rod", "wire", "gear"]),
    ("gold", "Gold", "gold", 2, ["gear"]),
    ("iron", "Iron", "iron", 1, ["gear"]),
    ("bronze", "Bronze", "bronze", 3, ["dust", "rod", "wire", "gear"]),
    ("brass", "Brass", "brass", 1, ["dust", "wire"]),
    ("steel", "Steel", "steel", 4, ["dust", "rod", "gear"]),
    ("cast_iron", "Cast Iron", "cast_iron", 1, ["dust", "rod", "wire", "gear"]),
]
FORMS = {  # form: (title, #c: tag folder, family member)
    "dust": ("Dust", "dusts", "dust"),
    "rod": ("Rod", "rods", "rod"),
    "wire": ("Wire", "wires", "wire"),
    "gear": ("Gear", "gears", "gear"),
}
ROLLING_ACT = 1  # the rolling mill and its rods are Act 1 (create-power.csv)
LEVEL = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22}  # the skill level the metal's own ingot asks at its act


def item(metal: str, form: str) -> str:
    return f"{NS}:{metal}_{form}"


# ---------------------------------------------------------------- icons

def rim(mask: np.ndarray) -> np.ndarray:
    """The cells of a shape that touch a clear cell (or the edge): its one-pixel outline."""
    p = np.pad(mask, 1)
    inner = p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]
    return mask & ~inner


def canvas(mat: str, mask: np.ndarray, shade: np.ndarray, edge: int = 1) -> Canvas:
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    c.alpha[mask] = 255
    c.idx[mask] = shade[mask]
    c.idx[rim(mask)] = edge  # the dark shade of the metal it bounds, never black
    return c


def rod(mat: str) -> Canvas:
    """A bar on the diagonal, lit along its upper edge."""
    y, x = np.mgrid[0:16, 0:16]
    across = (x + y - 15) / 2 ** 0.5  # distance from the bottom-left to top-right diagonal
    along = (x - y) / 2 ** 0.5
    mask = (np.abs(across) <= 1.8) & (np.abs(along) <= 9.2)
    shade = np.where(across < -0.6, 5, np.where(across > 0.6, 2, 3))
    c = canvas(mat, mask, shade)
    ends = mask & (np.abs(along) > 8.0)
    c.idx[ends & ~rim(mask)] = 4  # the cut faces
    return c


def wire(mat: str) -> Canvas:
    """A coil: a ring of windings with a loose end."""
    y, x = np.mgrid[0:16, 0:16]
    r = np.hypot(x - 7.5, (y - 8.0) * 1.15)
    ring = (r >= 2.6) & (r <= 6.4)
    tail = ((y == 13) | (y == 14)) & (x >= 10) & (x <= 14)
    mask = ring | tail
    band = np.floor((r - 2.6) / 1.3).astype(int) % 2  # windings, light and dark by turns
    lit = (x - 7.5) + (y - 8.0) < 0
    shade = np.where(band == 0, np.where(lit, 5, 3), np.where(lit, 3, 2))
    shade = np.where(tail & ~ring, 3, shade)
    return canvas(mat, mask, shade)


def gear(mat: str) -> Canvas:
    """A cog of eight teeth with a dark bore."""
    y, x = np.mgrid[0:16, 0:16]
    dx, dy = x - 7.5, y - 7.5
    r = np.hypot(dx, dy)
    a = np.arctan2(dy, dx)
    tooth = np.abs(((a / (np.pi / 4)) + 0.5) % 1.0 - 0.5) < 0.27
    body = r <= 5.4
    mask = (body | (tooth & (r <= 7.6))) & (r >= 1.6)
    lit = -(dx + dy)
    shade = np.where(lit > 3.5, 5, np.where(lit > 0, 4, np.where(lit > -3.5, 3, 2)))
    c = canvas(mat, mask, shade, edge=2)  # teeth are all edge: a shade lighter keeps them the metal's colour
    hub = (r >= 1.6) & (r < 2.7)
    c.idx[hub] = 1  # the bore's rim
    web = (r >= 2.7) & (r < 3.6)
    c.idx[web & (lit <= 0)] = 4  # the dished face catches light on the far side
    c.idx[web & (lit > 0)] = 2
    return c


def draw(metal: str, form: str, ramp: str, seed: int) -> Canvas:
    if form == "dust":
        return oi.draw("dust", ramp, seed)
    return {"rod": rod, "wire": wire, "gear": gear}[form](ramp)


# ---------------------------------------------------------------- data

def recipe(metal: str, form: str) -> dict:
    ingot, plate, rods = f"c:ingots/{metal}", f"c:plates/{metal}", f"c:rods/{metal}"
    if form == "dust":
        return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}],
                "type": "create:milling", "ingredients": [{"tag": ingot}], "processing_time": 100,
                "results": [{"id": item(metal, form), "count": 1}]}
    if form in ("rod", "wire"):
        return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "createaddition"}],
                "type": "createaddition:rolling", "ingredients": [{"tag": ingot if form == "rod" else plate}],
                "results": [{"count": 2, "id": item(metal, form)}]}
    return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": [" # ", "#/#", " # "],
            "key": {"#": {"tag": plate}, "/": {"tag": rods}}, "result": {"id": item(metal, form), "count": 1}}


def ledger_row(metal: str, title: str, act: int, form: str) -> list[str]:
    name = f"{title} {FORMS[form][0]}"
    low = title.lower()
    if form == "dust":
        gate, station, skill, level = f"Milled from a {low} ingot", "", "", ""
    elif form == "rod":
        act = max(act, ROLLING_ACT)
        gate, station, skill, level = f"Rolled from a {low} ingot", "createaddition:rolling_mill", "engineering", LEVEL[act]
    elif form == "wire":
        act = max(act, ROLLING_ACT)
        gate, station, skill, level = f"Rolled from a {low} sheet", "createaddition:rolling_mill", "engineering", LEVEL[act]
    else:
        act = max(act, ROLLING_ACT)
        gate, station, skill, level = f"Four {low} sheets about a {low} rod", "exile:workbench", "engineering", LEVEL[act]
    return [NS, item(metal, form), name, "item", str(act), gate, station, skill, str(level), "keep", "none", "",
            f"Metal family form ({ISSUE}): tools/textures/metal_family.py"]


def csv_line(row: list[str]) -> str:
    out = io.StringIO()
    csv.writer(out, lineterminator="\n").writerow(row)
    return out.getvalue()


class Out:
    def __init__(self, check: bool):
        self.check = check
        self.stale: list[str] = []

    def text(self, path: Path, text: str) -> None:
        if path.exists() and path.read_text(encoding="utf-8") == text:
            return
        if self.check:
            self.stale.append(str(path.relative_to(ROOT)))
            return
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def json(self, path: Path, obj) -> None:
        self.text(path, json.dumps(obj, indent=2, ensure_ascii=False) + "\n")

    def png(self, path: Path, im: Image.Image) -> None:
        if path.exists() and Image.open(path).convert("RGBA").tobytes() == im.convert("RGBA").tobytes():
            return
        if self.check:
            self.stale.append(str(path.relative_to(ROOT)))
            return
        path.parent.mkdir(parents=True, exist_ok=True)
        im.save(path)

    def tag(self, path: Path, entries: list) -> None:
        data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"replace": False, "values": []}
        seen = {e["id"] if isinstance(e, dict) else e for e in data["values"]}
        add = [e for e in entries if (e["id"] if isinstance(e, dict) else e) not in seen]
        if add or not path.exists():
            data["values"] = data["values"] + add
            self.json(path, data)


def java_ids() -> set[str]:
    """The ids MetalFamily.java registers: its table's `"metal", "form", ...` rows."""
    ids = set()
    for metal, forms in re.findall(r'row\("(\w+)"((?:,\s*"\w+")+)\)', JAVA.read_text(encoding="utf-8")):
        for form in re.findall(r'"(\w+)"', forms):
            ids.add(item(metal, form))
    return ids


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", help="write every icon at 8x on a dark slot to this PNG, for review")
    args = ap.parse_args()
    ramps = json.loads((HERE / "palette.json").read_text(encoding="utf-8"))["ramps"]
    out = Out(args.check)

    lang: dict[str, str] = {}
    roots: dict[str, list] = {}
    rows: list[list[str]] = []
    members: dict[tuple[str, str], dict] = {}
    icons: list[Image.Image] = []
    for n, (metal, title, ramp, act, forms) in enumerate(METALS):
        for form in forms:
            word, folder, member = FORMS[form]
            path = f"{metal}_{form}"
            im = draw(metal, form, ramp, 1826 + 7 * n).render(ramps)
            icons.append(im)
            out.png(RES / f"assets/{NS}/textures/item/{path}.png", im)
            out.json(RES / f"assets/{NS}/models/item/{path}.json",
                     {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{path}"}})
            lang[f"item.{NS}.{path}"] = f"{title} {word}"
            out.tag(TAGS / folder / f"{metal}.json", [item(metal, form)])
            roots.setdefault(folder, []).append({"id": f"#c:{folder}/{metal}", "required": False})
            out.json(RECIPES / form / f"{metal}.json", recipe(metal, form))
            rows.append(ledger_row(metal, title, act, form))
            members[(metal, member)] = {"item": item(metal, form), "tags": [f"c:{folder}/{metal}"]}
    for folder, entries in sorted(roots.items()):
        out.tag(TAGS / f"{folder}.json", entries)

    lang_path = RES / f"assets/{NS}/lang/en_us.json"
    names = json.loads(lang_path.read_text(encoding="utf-8"))
    new = {k: v for k, v in lang.items() if k not in names}
    if new:  # added at the end as text: the file is not kept in json.dumps' form, and the other lines are not ours
        text = lang_path.read_text(encoding="utf-8").rstrip()
        assert text.endswith("}")
        pad = " " * json_indent(lang_path)
        lines = "".join(f",\n{pad}{json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in new.items())
        out.text(lang_path, text[:-1].rstrip() + lines + "\n}\n")

    ledger = LEDGER.read_text(encoding="utf-8")
    have = {line.split(",")[1] for line in ledger.splitlines()[1:] if line.count(",") >= 1}
    add = "".join(csv_line(r) for r in rows if r[1] not in have)
    if add:
        out.text(LEDGER, ledger + ("" if ledger.endswith("\n") else "\n") + add)

    # The ledger's game data is build.py's (--write, with a content index). The rows are also put in here in build.py's
    # own form, so the items have their act and gate where no index is at hand; a later build.py --write gives the same.
    built = json.loads(LEDGER_JSON.read_text(encoding="utf-8"))
    known = {e["id"] for e in built["entries"]}
    fresh = []
    for r in rows:
        if r[1] in known:
            continue
        e = {"id": r[1], "act": int(r[4]), "change": r[9]}
        if r[7]:
            e["skill"], e["level"] = r[7], int(r[8])
        if r[6]:
            e["station"] = r[6]
        fresh.append(e)
    if fresh:
        built["entries"] = sorted(built["entries"] + fresh, key=lambda e: e["id"])
        out.json(LEDGER_JSON, built)

    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    variants = manifest["families"]["metal"]["variants"]
    changed = False
    for (metal, member), filled in members.items():
        now = variants[metal]["members"].get(member)
        if now != filled and (now is None or "open" in now):
            variants[metal]["members"][member] = filled
            changed = True
    if changed:
        out.text(MANIFEST, json.dumps(manifest, indent=json_indent(MANIFEST), ensure_ascii=False) + "\n")

    missing = sorted({r[1] for r in rows} - java_ids()) if JAVA.exists() else sorted(r[1] for r in rows)
    extra = sorted(java_ids() - {r[1] for r in rows}) if JAVA.exists() else []

    if args.sheet:
        cols = 8
        sheet = Image.new("RGBA", (cols * 144, -(-len(icons) // cols) * 144), (40, 40, 44, 255))
        for i, im in enumerate(icons):
            big = im.resize((128, 128), Image.NEAREST)
            sheet.paste(big, ((i % cols) * 144 + 8, (i // cols) * 144 + 8), big)
            sheet.paste(im, ((i % cols) * 144 + 124, (i // cols) * 144 + 124), im)
        sheet.save(args.sheet)

    for i in missing:
        print("not registered in MetalFamily.java:", i)
    for i in extra:
        print("registered in MetalFamily.java but not in the table:", i)
    if args.check:
        for p in out.stale:
            print("stale:", p)
        if out.stale or missing or extra:
            return 1
        print(f"OK: {len(rows)} metal family items up to date")
        return 0
    print(f"wrote {len(rows)} metal family items")
    return 1 if missing or extra else 0


def json_indent(path: Path) -> int:
    """The indent a JSON file is kept at, read from its second line."""
    lines = path.read_text(encoding="utf-8").splitlines()
    return len(lines[1]) - len(lines[1].lstrip()) if len(lines) > 1 else 2


if __name__ == "__main__":
    sys.exit(main())
