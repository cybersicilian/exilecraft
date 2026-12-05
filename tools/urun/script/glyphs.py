#!/usr/bin/env python3
"""The Urun script: carved runes built from features, written as a Minecraft bitmap font, a TrueType font and a
specimen sheet.

Ian, 2026-12-03: "I'd like you to generate a glyph font for Urun". docs/urun-script.md describes the script.

Every glyph is drawn from what its sound is, so the script can be worked out like the tongue:

- A consonant is a full-height stem. Where its mark sits says where the sound is made (top: lips, middle: tongue
  tip, foot: back of the mouth). What the mark is says how: a tick a stop, a pocket a nasal, a bar a hiss. A voiced
  sound mirrors its mark onto the other side of the stem.
- A vowel is a short stem. A mark at its head is a close vowel, at its middle a mid one, on the left a front one,
  on the right a back one; "a", the open vowel, spreads at the foot.
- A figure is a tally in twelves on a ground line: a bar over it for each four, a stroke rising from it for each
  one. Zero is the bare line.

  python3 tools/urun/script/glyphs.py            write the font into exile_core and the TTF and specimen
  python3 tools/urun/script/glyphs.py --show oak print glyphs as text
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
ART = ROOT / "docs/art/urun"
W, H = 5, 7          # the drawing box; the font cell is 8 x 8 with the ascent at 7
CELL = 8

Px = tuple[int, int]

# where a consonant's mark sits (the top row of its three-row band) and on which side marks go
PLACE = {"lips": 0, "tip": 2, "back": 4}
RIGHT, LEFT = (3, 4), (1, 0)  # columns next to the stem, then farther out


def stem(top: int = 0) -> set[Px]:
    return {(2, y) for y in range(top, H)}


def mark(manner: str, band: int, side: tuple[int, int]) -> set[Px]:
    near, far = side
    a = band
    return {
        "stop": {(near, a + 1), (far, a)},                    # a rising tick
        "nasal": {(near, a), (far, a + 1), (near, a + 2)},     # a pocket closed by the stem
        "hiss": {(near, a + 1), (far, a + 1)},                 # a flat bar
        "hush": {(near, a), (far, a), (near, a + 2), (far, a + 2)},  # two bars: sh
    }[manner]


def consonant(place: str, manner: str, voiced: bool) -> set[Px]:
    band = PLACE[place]
    px = stem() | mark(manner, band, RIGHT)
    if voiced:
        px |= mark(manner, band, LEFT)
    return px


# The letters. Urun's own come from the tongue file's sounds (k r n m t d g b h s sh v l y p; u a o e i); f z and
# the back nasal fall out of the features, so foreign names can be spelled.
LETTERS: dict[str, set[Px]] = {
    "p": consonant("lips", "stop", False),
    "b": consonant("lips", "stop", True),
    "m": consonant("lips", "nasal", False),
    "f": consonant("lips", "hiss", False),
    "v": consonant("lips", "hiss", True),
    "t": consonant("tip", "stop", False),
    "d": consonant("tip", "stop", True),
    "n": consonant("tip", "nasal", False),
    "s": consonant("tip", "hiss", False),
    "z": consonant("tip", "hiss", True),
    "ʃ": consonant("tip", "hush", False),   # sh
    "k": consonant("back", "stop", False),
    "g": consonant("back", "stop", True),
    "ŋ": consonant("back", "nasal", False),
    "h": consonant("back", "hiss", False),
    # the flowing sounds: a falling tick (a stop's rises), r at the head, l at the middle; y a fork
    "r": stem() | {(3, 1), (4, 2)},
    "l": stem() | {(3, 3), (4, 4)},
    "y": {(2, y) for y in range(2, H)} | {(1, 1), (0, 0), (3, 1), (4, 0)},
}
VOWELS = {"i": ("close", "front"), "u": ("close", "back"), "e": ("mid", "front"), "o": ("mid", "back"),
          "a": ("open", None)}


def _vowel(h: str, side: str | None) -> set[Px]:
    px = {(1, y) for y in range(2, H)}
    if h == "open":
        return px | {(0, 6), (2, 6)}
    row = 2 if h == "close" else 4
    return px | {(0 if side == "front" else 2, row)}


for _v, (_h, _s) in VOWELS.items():
    LETTERS[_v] = _vowel(_h, _s)

# foreign letters fold onto Urun's (names only)
FOLD = {"c": "k", "q": "k", "w": "v", "j": "y", "x": "ks"}
DOZENAL = "0123456789↊↋"  # ↊ ten, ↋ eleven: Unicode's own dozenal digits

# Bound syllables: a consonant and the vowel after it share one character, the vowel cut as a mark over the
# consonant (row -2, a free row between). The mark says the vowel by the same features as its own rune: a front
# vowel's sits at the left, a back one's at the right, a close vowel's is a dot and a mid one's a short bar; "a",
# the open vowel, is a bar over the whole rune. Syllables live in the Private Use Area from BOUND_BASE, in BINDS
# order, each consonant's run in BOUND_VOWELS order (Script.URUN in exile-rules counts them the same way).
BINDS = "pbmfvtdnszʃkgŋhrly"
BOUND_VOWELS = "aeiou"
BOUND_BASE = 0xE100
HAT = -2  # the row a vowel mark sits in


def hat(vowel: str, w: int) -> set[Px]:
    cols = {"i": [0], "e": [0, 1], "u": [w - 1], "o": [w - 2, w - 1], "a": list(range(w))}[vowel]
    return {(x, HAT) for x in cols}


def bound(consonant: str, vowel: str) -> str:
    return chr(BOUND_BASE + BINDS.index(consonant) * len(BOUND_VOWELS) + BOUND_VOWELS.index(vowel))


def figure(n: int) -> set[Px]:
    px = {(x, 6) for x in range(W)}
    fours, ones = divmod(n, 4)
    for i in range(fours):
        px |= {(x, 2 * i) for x in range(W)}
    for i in range(ones):
        px |= {(2 * i, y) for y in (3, 4, 5)}
    return px


PUNCT: dict[str, set[Px]] = {
    ".": {(0, 2), (0, 5)},                 # a sentence ends: two cuts
    ",": {(0, 5)},
    ";": {(0, 2), (0, 5), (0, 6)},
    ":": {(0, 2), (0, 5)},
    "?": {(0, 5), (2, 5), (1, 3)},
    "!": {(0, 1), (0, 2), (0, 3), (0, 5)},
    "-": {(0, 4), (1, 4)},
    "'": {(0, 0), (0, 1)},
}


def flush(px: set[Px]) -> set[Px]:
    """Moved to the left edge: Minecraft spaces a glyph by its rightmost pixel only."""
    m = min(x for x, _ in px)
    return {(x - m, y) for x, y in px}


def glyph_table() -> dict[str, set[Px]]:
    t = {ch: flush(px) for ch, px in LETTERS.items()}
    for ch in [c for c in LETTERS if c.isascii()]:
        t[ch.upper()] = t[ch]
    for d, ch in enumerate(DOZENAL):
        t[ch] = figure(d)
    t.update(PUNCT)
    for c in BINDS:
        for v in BOUND_VOWELS:
            t[bound(c, v)] = t[c] | hat(v, width(t[c]))
    return t


def width(px: set[Px]) -> int:
    return max(x for x, _ in px) + 1


# ---------------------------------------------------------------- outputs

def sheet(table: dict[str, set[Px]], chars: list[str], name: str, top: int, cell_h: int) -> dict:
    """One bitmap provider: chars in rows of 16 cells, row `top` of a glyph at the top of its cell."""
    cols = 16
    rows = [chars[i:i + cols] for i in range(0, len(chars), cols)]
    img = Image.new("RGBA", (cols * CELL, len(rows) * cell_h), (0, 0, 0, 0))
    for r, row in enumerate(rows):
        for c, ch in enumerate(row):
            for x, y in table[ch]:
                img.putpixel((c * CELL + x, r * cell_h + y - top), (255, 255, 255, 255))
    tex = ASSETS / f"textures/font/{name}.png"
    tex.parent.mkdir(parents=True, exist_ok=True)
    img.save(tex)
    return {"type": "bitmap", "file": f"exile_core:font/{name}.png", "ascent": 7 - top, "height": cell_h,
            "chars": ["".join(row).ljust(cols, "\u0000") for row in rows]}


def minecraft(table: dict[str, set[Px]]) -> None:
    tall = [ch for ch, px in table.items() if min(y for _, y in px) < 0]
    plain = [ch for ch in table if ch not in tall]
    font = {"providers": [
        {"type": "space", "advances": {" ": 4}},
        sheet(table, plain, "urun", 0, CELL),
        sheet(table, tall, "urun_bound", HAT, CELL - HAT),  # nine rows: the mark, a free row, the rune
        {"type": "reference", "id": "minecraft:default"},
    ]}
    out = ASSETS / "font/urun.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(font, ensure_ascii=False, indent=2) + "\n")


def truetype(table: dict[str, set[Px]], path: Path) -> None:
    from fontTools.fontBuilder import FontBuilder
    from fontTools.pens.ttGlyphPen import TTGlyphPen

    u = 125  # units per pixel; the em is 8 pixels
    names = {ch: f"uni{ord(ch):04X}" for ch in table}
    order = [".notdef", "space"] + list(names.values())
    glyphs, metrics = {}, {}
    pen = TTGlyphPen(None)
    glyphs[".notdef"], metrics[".notdef"] = pen.glyph(), (6 * u, 0)
    glyphs["space"], metrics["space"] = TTGlyphPen(None).glyph(), (4 * u, 0)
    for ch, name in names.items():
        p = TTGlyphPen(None)
        for x, y in sorted(table[ch]):
            x0, y0 = x * u, (6 - y) * u  # row 6 sits on the baseline
            p.moveTo((x0, y0)); p.lineTo((x0, y0 + u)); p.lineTo((x0 + u, y0 + u)); p.lineTo((x0 + u, y0))
            p.closePath()
        glyphs[name] = p.glyph()
        metrics[name] = ((width(table[ch]) + 1) * u, 0)
    fb = FontBuilder(8 * u, isTTF=True)
    fb.setupGlyphOrder(order)
    cmap = {ord(ch): n for ch, n in names.items()}
    cmap[ord(" ")] = "space"
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyphs)
    fb.setupHorizontalMetrics(metrics)
    fb.setupHorizontalHeader(ascent=(7 - HAT) * u, descent=-u)
    fb.setupNameTable({"familyName": "Urun", "styleName": "Regular"})
    fb.setupOS2(sTypoAscender=(7 - HAT) * u, sTypoDescender=-u, usWinAscent=(7 - HAT) * u, usWinDescent=u)
    fb.setupPost()
    path.parent.mkdir(parents=True, exist_ok=True)
    fb.save(str(path))


def spell(text: str, bind: bool = True) -> str:
    """Latin Urun to the font's characters, as Script.spell: lower case, sh as one letter, foreign letters folded,
    and each consonant with the vowel after it bound into one character."""
    s = "".join(FOLD.get(c, c) for c in text.lower().replace("sh", "ʃ"))
    if not bind:
        return s
    out, i = [], 0
    while i < len(s):
        if s[i] in BINDS and i + 1 < len(s) and s[i + 1] in BOUND_VOWELS:
            out.append(bound(s[i], s[i + 1]))
            i += 2
        else:
            out.append(s[i])
            i += 1
    return "".join(out)


def render(text: str, scale: int = 4, colour=(60, 46, 30, 255), bind: bool = True) -> Image.Image:
    table = glyph_table()
    s = spell(text, bind)
    w = sum((width(table[c]) + 1) if c in table else 4 for c in s) + 2
    img = Image.new("RGBA", (w * scale, (CELL + 2 - HAT) * scale), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    x = 1
    for c in s:
        if c not in table:
            x += 4
            continue
        for gx, gy in table[c]:
            top = 1 - HAT + gy
            d.rectangle([(x + gx) * scale, top * scale, (x + gx + 1) * scale - 1, (top + 1) * scale - 1], fill=colour)
        x += width(table[c]) + 1
    return img


def specimen(path: Path) -> None:
    from PIL import ImageFont

    s, pad, ink, faint = 6, 24, (60, 46, 30, 255), (110, 90, 60)
    try:
        label = ImageFont.truetype("/System/Library/Fonts/Supplemental/Georgia.ttf", 16)
    except OSError:
        label = ImageFont.load_default()
    named = {"ʃ": "sh", "ŋ": "ng", "↊": "10", "↋": "11"}
    groups = [
        ("Lips", "p b m f v"), ("Tongue tip", "t d n s z ʃ"), ("Back", "k g ŋ h"), ("Flowing", "l r y"),
        ("Vowels", "i e a o u"), ("Figures (twelves)", " ".join(DOZENAL)),
    ]
    lines = ["Einharun Hun", "Einhar Tamun hunur dunim ve rukimut piraka.", "Rukimut makeso.",
             "Dalo unta kavgurnevta yenul kesash eka."]
    img = Image.new("RGBA", (1100, 164 + len(groups) * 96 + 6 * 52 + 60 + len(lines) * 80), (236, 226, 200, 255))
    d = ImageDraw.Draw(img)
    d.text((pad, pad), "Urun: the order's carved letters", fill=ink[:3], font=label)
    y = 64
    for title, chars in groups:
        d.text((pad, y + 18), title, fill=faint, font=label)
        x = 220
        for ch in chars.split():
            img.alpha_composite(render(ch, s, ink, bind=False), (x, y))
            d.text((x + 6, y + 70), named.get(ch, ch), fill=faint, font=label)
            x += 68
        y += 96
    # the bound syllables: consonants across, vowels down
    y += 24
    d.text((pad, y), "Bound: a consonant and its vowel in one rune", fill=ink[:3], font=label)
    y += 30
    x0, cw = 70, 56
    for i, c in enumerate(BINDS):
        d.text((x0 + i * cw + 8, y), named.get(c, c), fill=faint, font=label)
    y += 22
    for v in BOUND_VOWELS:
        d.text((pad + 12, y + 14), v, fill=faint, font=label)
        for i, c in enumerate(BINDS):
            img.alpha_composite(render(c + v, 4, ink), (x0 + i * cw, y))
        y += 52
    y += 30
    table = glyph_table()
    for line in lines:
        img.alpha_composite(render(line, 4, ink), (pad, y))
        loose = sum(1 for ch in spell(line, bind=False) if ch in table)
        tight = sum(1 for ch in spell(line) if ch in table)
        d.text((pad, y + 52), f"{line}   ({tight} runes; {loose} unbound)", fill=faint, font=label)
        y += 80
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def show(text: str) -> None:
    table = glyph_table()
    s = spell(text)
    for row in range(HAT, H):
        line = ""
        for c in s:
            if c not in table:
                line += "    "
                continue
            line += "".join("#" if (x, row) in table[c] else "." for x in range(width(table[c]))) + " "
        print(line)


def check(table: dict[str, set[Px]]) -> list[str]:
    """No two glyphs alike, every pixel in the box, every sound of the tongue file has a letter."""
    bad = []
    seen: dict[frozenset, str] = {}
    for ch, px in table.items():
        if ch.isupper():
            continue
        if any(not (0 <= x < W and HAT <= y < H) for x, y in px):
            bad.append(f"{ch!r} leaves the box")
        k = frozenset(px)
        if k in seen and seen[k] not in (".", ":") and ch not in (".", ":"):
            bad.append(f"{ch!r} looks like {seen[k]!r}")
        seen.setdefault(k, ch)
    tongue = json.loads((ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json")
                        .read_text())
    snd = tongue["sounds"]
    for s in set(snd["onsets"]) | set(snd["nuclei"]) | set(snd["codas"]):
        if spell(s, bind=False) not in table:
            bad.append(f"no letter for the sound {s!r}")
    return bad


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--show", nargs="*")
    a = ap.parse_args()
    if a.show is not None:
        for t in a.show or ["p b m f v t d n s z sh k g h l r y i e a o u"]:
            show(t)
            print()
        return 0
    table = glyph_table()
    bad = check(table)
    if bad:
        print("\n".join(bad))
        return 1
    minecraft(table)
    truetype(table, ART / "Urun.ttf")
    specimen(ART / "specimen.png")
    print(f"{len(table)} glyphs: {ASSETS / 'font/urun.json'}, {ART / 'Urun.ttf'}, {ART / 'specimen.png'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
