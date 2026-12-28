"""The artifact parts library (#1425, docs/realms.md R9): drafts, fit, coverage and a preview.

For the shipped pixel drawings see pixel_parts.py. The draft workflow below is optional.

The ordinary generator's parts are listed in library.txt (generated from ArtLibrary.required; ArtSpriteTest
keeps the two equal). Each form has two draft sheets in drafts/: `<form>_parts` (each part in each material, drawn in
that material, never recoloured) and `<form>_marks` (engravings and wear). A sheet is drawn by ChatGPT (codex exec,
image_gen) in the pack's sprite style (docs/sprite-style.md), then fitted by sprite_fit's rules into the part's box on
its form's layout (layouts.json), so every library PNG is a whole 16x16 square with the part already in place and the
game only stacks layers (ArtSprite).

  uv run --with pillow --with numpy tools/artifacts/artparts.py prompts [FORM...]   write the sheets' prompts
  uv run --with pillow --with numpy tools/artifacts/artparts.py draw [FORM...]      draft sheets that have none (codex)
  uv run --with pillow --with numpy tools/artifacts/artparts.py fit [FORM...]       fit drafts into the library (--into DIR to try)
  uv run --with pillow --with numpy tools/artifacts/artparts.py check               coverage by form; exit 1 for gaps, invalid or stray PNGs
  uv run --with pillow --with numpy tools/artifacts/artparts.py preview             assemble samples into preview.png

A redraw: delete the sheet's _raw.png and run `draw` and `fit` again. A sheet is redrawn whole, never in part.
"""
from __future__ import annotations

import argparse
import json
import math
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / "tools" / "textures"))
import sprite_fit as sf  # noqa: E402  (shared fitter: keying, cells, ramps, voting, rim)

DRAFTS = HERE / "drafts"
LIBRARY = ROOT / "mods/exile-legends/src/main/resources/assets/exile_legends/textures/artifact"
STYLE = ROOT / "docs/art/sprite-style-draft.png"
MODEL = "gpt-6.1-sol"
SIZE = 16
ENGRAVING_SHARE = 0.6  # an engraving takes the middle of its marks box, not all of it

HEAD = """Use your built-in image generation tool (image_gen) once to make ONE square 1024x1024 PNG, then copy the generated file to ./{raw} in the current directory and stop. Do not write code to draw it.

The attached image is the style guide: follow its drawing style. Draw Minecraft-style pixel-art item parts, as if each were part of a 16x16 item drawn by Mojang and enlarged with hard square pixels. Each cell holds ONE part by itself, exactly as described, face on; a one-pixel near-black outline; light from the top left; 4 to 6 clear shades per material in clean clusters; openings and insides a flat dark. No hands, bodies, faces, backgrounds, labels, text, letters, numbers or drop shadows. No gradients, dithering, noise or blur. Details few and at least two sprite pixels wide, so each still reads when reduced to 16x16. Draw every part in the material named for it, in that material's own colours; never pink or magenta.
Flat pure magenta #FF00FF background everywhere, no grid lines. {cols} columns by {rows} rows ({n} cells{empty}), every part centred in its own equal cell and filling about 85% of it, none touching a neighbour, in exactly the order listed.
These are the parts of {noun}s from an old kingdom's treasury: {mood}
Cells, left to right, top to bottom:
"""
MOODS = {
    "parts": "draw each like the best work of a master smith or carver, plain and strong.",
    "marks": "each is only a MARK, drawn alone on the magenta: an engraving is a thin gold-inlaid line in a dark groove, and wear is a scatter of small scuffs, nicks or tarnish; nothing else.",
}


def load(path: Path) -> dict:
    return json.loads(path.read_text())


def library() -> dict[str, list[str]]:
    """library.txt's ids, by form, in order."""
    out: dict[str, list[str]] = {}
    for line in (HERE / "library.txt").read_text().splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            out.setdefault(line.split("/")[0], []).append(line)
    return out


def sheets(form: str, ids: list[str]) -> dict[str, list[str]]:
    """A form's two sheets: its material parts, and its marks (engravings, then wear)."""
    return {"parts": [i for i in ids if i.split("/")[1] not in ("engraving", "wear")],
            "marks": [i for i in ids if i.split("/")[1] in ("engraving", "wear")]}


def grid(n: int) -> tuple[int, int]:
    cols = math.ceil(math.sqrt(n))
    return cols, math.ceil(n / cols)


def describe(pid: str, layouts: dict, mats: dict) -> str:
    """What one cell asks for."""
    form, part, rest = pid.split("/")
    if part == "engraving":
        motif, variant = rest.rsplit("_", 1)
        return f"{mats['_motifs'][motif]}, as {mats['_marks']['engraving']['words']} (drawing {int(variant) + 1} of 4, each drawn differently)"
    if part == "wear":
        return f"{rest} wear on a {form}: {mats['_marks'][rest]['words']}, as a loose patch with nothing under it"
    return layouts[form][part]["draw"].format(m=mats[rest]["words"])


def prompt(form: str, kind: str, ids: list[str], layouts: dict, mats: dict) -> str:
    cols, rows = grid(len(ids))
    empty = cols * rows - len(ids)
    noun = {"instrument": "horn"}.get(form, form)
    text = HEAD.format(raw=f"{form}_{kind}_raw.png", cols=cols, rows=rows, n=len(ids), noun=noun, mood=MOODS[kind],
                       empty=f", the last {empty} cells empty" if empty else "")
    return text + "; ".join(f"{k + 1} {describe(i, layouts, mats)}" for k, i in enumerate(ids)) + "\n"


def cmd_prompts(forms: list[str]) -> int:
    layouts, mats, lib = load(HERE / "layouts.json"), load(HERE / "materials.json"), library()
    DRAFTS.mkdir(exist_ok=True)
    for form in forms or lib:
        for kind, ids in sheets(form, lib[form]).items():
            (DRAFTS / f"{form}_{kind}_prompt.txt").write_text(prompt(form, kind, ids, layouts, mats))
            print(f"{form}_{kind}: {len(ids)} cells")
    return 0


def draw_one(sheet: str) -> str:
    raw, log = DRAFTS / f"{sheet}_raw.png", DRAFTS / f".{sheet}.log"
    with (DRAFTS / f"{sheet}_prompt.txt").open() as stdin, log.open("w") as out:
        subprocess.run(["codex", "exec", "-m", MODEL, f"--image={STYLE}"], stdin=stdin, stdout=out,
                       stderr=subprocess.STDOUT, cwd=DRAFTS)
    if raw.exists():
        log.unlink(missing_ok=True)
        return f"{sheet}: drawn"
    return f"{sheet}: no draft (see {log.relative_to(ROOT)})"


def cmd_draw(forms: list[str], jobs: int) -> int:
    todo = [f"{form}_{kind}" for form in (forms or library()) for kind in ("parts", "marks")]
    todo = [s for s in todo if (DRAFTS / f"{s}_prompt.txt").exists() and not (DRAFTS / f"{s}_raw.png").exists()]
    with ThreadPoolExecutor(max_workers=jobs) as pool:
        for line in pool.map(draw_one, todo):
            print(line, flush=True)
    return 0


def box_of(pid: str, layouts: dict) -> list[int]:
    form, part, _ = pid.split("/")
    if part not in ("engraving", "wear"):
        return layouts[form][part]["box"]
    x0, y0, x1, y1 = layouts[form]["marks"]
    if part == "wear":
        return [x0, y0, x1, y1]
    w, h = (x1 - x0) * ENGRAVING_SHARE, (y1 - y0) * ENGRAVING_SHARE
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    return [round(cx - w / 2), round(cy - h / 2), round(cx + w / 2), round(cy + h / 2)]


def ramps_of(pid: str, mats: dict) -> list[np.ndarray]:
    form, part, rest = pid.split("/")
    names = mats["_marks"]["engraving" if part == "engraving" else rest]["ramps"] if part in ("engraving", "wear") \
        else mats[rest]["ramps"]
    palette = load(ROOT / "tools/textures/palette.json")["ramps"]
    return [sf.ramp(palette[n]) for n in names]


def fit_into(cell: np.ndarray, ramps: list[np.ndarray], box: list[int], rim: bool) -> np.ndarray:
    """The drawn part fitted into its box on a 16x16 square (sprite_fit's vote, rim and cap), RGBA."""
    x0, y0, x1, y1 = box
    bw, bh = x1 - x0, y1 - y0
    h, w = cell.shape[:2]
    side = max(bw, bh)
    # pad the draft to the box's shape, so the square vote lands the ink on exactly the box
    ph, pw = max(h, round(w * bh / bw)), max(w, round(h * bw / bh))
    padded = np.zeros((ph, pw, 4))
    padded[(ph - h) // 2:(ph - h) // 2 + h, (pw - w) // 2:(pw - w) // 2 + w] = cell
    mat, idx = sf.vote(padded, ramps, side)
    oy, ox = (side - bh) // 2, (side - bw) // 2
    mat, idx = mat[oy:oy + bh, ox:ox + bw], idx[oy:oy + bh, ox:ox + bw]
    if rim:
        sf.rimmed(mat, idx)
    sf.capped(mat, idx)
    out = np.zeros((SIZE, SIZE, 4), np.uint8)
    for k, r in enumerate(ramps):
        sel = mat == k
        out[y0:y1, x0:x1][sel] = np.hstack([r[idx[sel]], np.full((sel.sum(), 1), 255)]).astype(np.uint8)
    return out


def single(path: Path) -> np.ndarray | None:
    """A one-part draft on a clear background (PixelLab's no_background), as RGBA floats trimmed to its ink."""
    a = np.array(Image.open(path).convert("RGBA")).astype(float)
    a[..., 3] = np.where(a[..., 3] >= 128, 255.0, 0.0)
    ys, xs = np.flatnonzero(a[..., 3].any(1)), np.flatnonzero(a[..., 3].any(0))
    return a[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1] if len(ys) else None


def drafted(form: str, kind: str, ids: list[str]) -> dict[str, np.ndarray]:
    """Each part's draft: its cell of the form's sheet, or a one-part file drafts/<form>/<part>_<rest>.png over it."""
    out: dict[str, np.ndarray] = {}
    raw = DRAFTS / f"{form}_{kind}_raw.png"
    if raw.exists():
        cols, rows = grid(len(ids))
        out.update({pid: c for pid, c in zip(ids, sf.cells(sf.keyed(raw), cols, rows)) if c is not None})
    for pid in ids:
        one = DRAFTS / form / ("_".join(pid.split("/")[1:]) + ".png")
        if one.exists() and (cell := single(one)) is not None:
            out[pid] = cell
    return out


def cmd_fit(forms: list[str], into: Path) -> int:
    layouts, mats, lib = load(HERE / "layouts.json"), load(HERE / "materials.json"), library()
    for form in forms or lib:
        for kind, ids in sheets(form, lib[form]).items():
            cells = drafted(form, kind, ids)
            for pid, cell in cells.items():
                out = into / f"{pid}.png"
                out.parent.mkdir(parents=True, exist_ok=True)
                rgba = fit_into(cell, ramps_of(pid, mats), box_of(pid, layouts), rim=kind == "parts")
                Image.fromarray(rgba, "RGBA").save(out)
            if cells:
                print(f"{form}_{kind}: {len(cells)}/{len(ids)} fitted into {into}")
    return 0


def drawing_library() -> dict[str, list[str]]:
    """The regular recipe ids plus each culture's commissioned primary parts."""
    out = library()
    # Making takes the culture's material even if it is only a gem in the
    # generic table. Heirlooms.main adds that form's primary slot at runtime.
    # Keep these extra drawings out of the ordinary generator's roll table.
    people = ROOT / "mods/exile-legends/src/main/resources/data/exile_legends/legends/realm/peoples"
    materials = set()
    for path in sorted(people.glob("*.json")):
        for tag in load(path)["culture"]["materials"] or ["#c:ingots/iron"]:
            materials.add(tag.split(":")[-1].split("/")[-1].lower())
    for form in ("blade", "banner", "crown", "ring", "chalice"):
        ids = out[form]
        prefix = ids[0].rsplit("/", 1)[0]
        for material in sorted(materials):
            pid = f"{prefix}/{material}"
            if pid not in ids:
                ids.append(pid)
    return out


def check_marks(ids: list[str], pixels: dict[str, bytes]) -> None:
    """Test the marks on every base, including empty sockets and cultural commissions."""
    layers = {}
    for pid in ids:
        layers.setdefault(pid.split("/")[1], []).append(np.frombuffer(pixels[pid], dtype=np.uint32))
    engravings = layers.pop("engraving")
    damage = layers.pop("wear")
    if "gem" in layers:
        socket = np.any(layers["gem"], axis=0)
        if any(np.any(socket & (mark != 0)) for mark in engravings + damage):
            raise ValueError(f"{ids[0]}: mark covers a gem")
        layers["gem"].append(np.zeros(SIZE * SIZE, np.uint32))
    # Library order is the recipe order. Stack the Cartesian product one part at a time.
    bases = np.zeros((1, SIZE * SIZE), np.uint32)
    for choices in layers.values():
        bases = np.vstack([np.where(layer, layer, bases) for layer in choices])
    ink = bases != 0
    for wear in damage:
        if any(np.any((wear != 0) & (mark != 0)) for mark in engravings):
            raise ValueError(f"{ids[0]}: wear covers an engraving")
        changed = ink & (wear != 0) & (bases != wear)
        if np.any(changed.sum(axis=1) < 5):
            raise ValueError(f"{ids[0]}: wear changes fewer than five pixels")
    for shape in np.unique(ink, axis=0):
        cuts = {mark[shape].tobytes() for mark in engravings}
        if len(cuts) != len(engravings):
            raise ValueError(f"{ids[0]}: engravings coincide after clipping")


def cmd_check() -> int:
    lib = drawing_library()
    want = {i for ids in lib.values() for i in ids}
    have = {str(p.relative_to(LIBRARY))[:-4] for p in LIBRARY.rglob("*.png")} if LIBRARY.exists() else set()
    for form, ids in lib.items():
        n = sum(i in have for i in ids)
        print(f"{form:11} {n:3}/{len(ids)}")
    stray = sorted(have - want)
    for s in stray:
        print("stray (outside the drawing library):", s)
    print(f"{len(want & have)}/{len(want)} parts drawn")
    seen = {}
    pixels = {}
    invalid = False
    for pid in sorted(want & have):
        with Image.open(LIBRARY / f"{pid}.png") as image:
            rgba = image.convert("RGBA")
            if (image.format != "PNG" or image.size != (SIZE, SIZE)
                    or set(rgba.getchannel("A").tobytes()) != {0, 255}):
                print("expected a nonempty 16px cutout:", pid)
                invalid = True
            pixels[pid] = rgba.tobytes()
            other = seen.setdefault(pixels[pid], pid)
            if other != pid:
                print("duplicate artwork:", pid, other)
                invalid = True
    if invalid or want != have:
        return 1
    for ids in lib.values():
        check_marks(ids, pixels)
    return 0


def part(pid: str) -> np.ndarray | None:
    p = LIBRARY / f"{pid}.png"
    return np.array(Image.open(p).convert("RGBA")) if p.exists() else None


def compose(ids: list[str]) -> np.ndarray:
    """ArtSprite.compose's rule for opaque-or-clear parts: stack in order; marks only where there is ink beneath."""
    out = np.zeros((SIZE, SIZE, 4), np.uint8)
    for pid in ids:
        px = part(pid)
        if px is None and "/engraving/" in pid:
            px = part(pid.rsplit("_", 1)[0] + "_0")
        if px is None:
            continue
        on = px[..., 3] > 0
        if pid.split("/")[1] in ("engraving", "wear"):
            on &= out[..., 3] > 0
        out[on] = px[on]
    return out


SLOTS = {"plate": 0, "setting": 0, "cloth": 0, "frame": 0, "head": 1, "handle": 2, "binding": 2, "gem": 3}


def samples(form: str, ids: list[str], n: int, rng: np.random.Generator) -> list[list[str]]:
    """n recipes of drawn parts: one material per part, maybe a gem, an engraving, maybe wear; bottom layer first."""
    parts: dict[str, list[str]] = {}
    for i in ids:
        if i.split("/")[1] not in ("engraving", "wear") and part(i) is not None:
            parts.setdefault(i.split("/")[1], []).append(i)
    marks = [i for i in ids if "/engraving/" in i and part(i) is not None]
    wear = [i for i in ids if "/wear/" in i and part(i) is not None]
    out = []
    for _ in range(n):
        r = [str(rng.choice(v)) for k, v in parts.items() if k != "gem" or rng.random() < 0.6]
        r.sort(key=lambda i: SLOTS[i.split("/")[1]])
        r += [str(rng.choice(marks))] if marks else []
        r += [str(rng.choice(wear))] if wear and rng.random() < 0.6 else []
        out.append(r)
    return out


def cmd_preview(out: Path, per: int, scale: int) -> int:
    rng = np.random.default_rng(1425)
    rows = [(f, samples(f, ids, per, rng)) for f, ids in drawing_library().items()]
    rows = [(f, s) for f, s in rows if any(len(r) > 1 for r in s)]
    if not rows:
        print("nothing drawn yet")
        return 0
    cell = SIZE * scale + 8
    sheet = Image.new("RGBA", (cell * per + 8, cell * len(rows) + 8), (0x2b, 0x2b, 0x2b, 255))
    for y, (form, recipes) in enumerate(rows):
        for x, r in enumerate(recipes):
            img = Image.fromarray(compose(r), "RGBA").resize((SIZE * scale, SIZE * scale), Image.NEAREST)
            sheet.alpha_composite(img, (8 + x * cell, 8 + y * cell))
    sheet.save(out)
    print(f"{out.relative_to(ROOT)}: {', '.join(f for f, _ in rows)}")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=["prompts", "draw", "fit", "check", "preview"])
    ap.add_argument("forms", nargs="*")
    ap.add_argument("--jobs", type=int, default=2)
    ap.add_argument("--out", type=Path, default=HERE / "preview.png")
    ap.add_argument("--per", type=int, default=8)
    ap.add_argument("--scale", type=int, default=6)
    ap.add_argument("--into", type=Path, default=LIBRARY, help="where fit writes (default: the mod's library)")
    a = ap.parse_args()
    if a.cmd == "prompts":
        return cmd_prompts(a.forms)
    if a.cmd == "draw":
        return cmd_draw(a.forms, a.jobs)
    if a.cmd == "fit":
        return cmd_fit(a.forms, a.into.resolve())
    if a.cmd == "check":
        return cmd_check()
    return cmd_preview(a.out.resolve(), a.per, a.scale)


if __name__ == "__main__":
    sys.exit(main())
