"""A script's files: the Minecraft bitmap font (an atlas PNG and its provider JSON), a TrueType copy, the script's
own description (script.json: every character, what it writes, how to spell) and a specimen sheet."""
from __future__ import annotations

import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from structures import Script, Unit

INK, FAINT, PAPER, SLOT = (60, 46, 30, 255), (110, 90, 60), (236, 226, 200, 255), (139, 139, 139, 255)
KIND_NAMES = {"alphabet": "an alphabet", "abjad": "an abjad (consonants; a first or last vowel on a carrier)",
              "abugida": "an abugida (consonants carry a vowel; others as marks)",
              "syllabary": "a syllabary (a figure per consonant, turned per vowel)",
              "block": "syllable blocks (each syllable one square)",
              "logographic": "logographic (a character per word, from pictures; names spelled in a cartouche)",
              "logosyllabic": "logosyllabic (pictured words as characters, the rest spelled, with determinatives)"}
GROUPS = [("consonants", "Consonants"), ("vowels", "Vowels"), ("syllables", "Syllables"), ("finals", "Finals"),
          ("blocks", "Blocks (commonest first)"), ("logograms", "Logograms (first of the list)"),
          ("determinatives", "Determinatives (unspoken)"), ("cartouche", "Name marks (unspoken)"),
          ("signs", "Grammar signs"), ("figures", "Figures"), ("marks", "Marks")]


def glyphs(s: Script) -> dict[str, frozenset]:
    """Every character of the font and its pixels, upper-case aliases included."""
    out = {}
    for u in s.units:
        out[u.char] = u.px
        for a in u.aliases:
            out[a] = u.px
    return out


def bounds(s: Script) -> tuple[int, int, int, int]:
    """(top row, baseline row, cell width, cell height) over every glyph."""
    ys = [y for u in s.units for _, y in u.px]
    top = min(0, min(ys))
    base = s.grid.body - 1
    wmax = max(x for u in s.units for x, _ in u.px) + 1
    return top, base, wmax, max(max(ys), base) - top + 2


def advance(px: frozenset) -> int:
    return max(x for x, _ in px) + 2


# ---------------------------------------------------------------- Minecraft
LINE_SCALED = 14   # a font this tall or taller also gets a half-size "_line" font for chat and books


def _sizes(s: Script) -> list[tuple[str, int, int]]:
    """(font name, height, ascent) of each Minecraft font the script gets. The main font draws its pixels 1:1, for
    signs, banners and inscriptions. One 14 px tall or more (syllable blocks, rounded scripts with marks) runs to
    two lines of vanilla text, so it also gets `<name>_line` at half the height, which sits in a line of chat or a
    book (each pixel half a GUI pixel: sharp at GUI scale 2 and up). Between 9 and 13 px a script stays 1:1 alone,
    at most a line and a half; halving it would lose its strokes."""
    top, base, cw, ch = bounds(s)
    out = [(s.slug, ch, base - top + 1)]
    if ch >= LINE_SCALED:
        h = (ch + 1) // 2
        out.append((f"{s.slug}_line", h, min(h, (base - top + 2) // 2)))
    return out

def minecraft(s: Script, root: Path, namespace: str) -> str:
    top, base, cw, ch = bounds(s)
    table = glyphs(s)
    chars = list(table)
    cols = 16
    rows = [chars[i:i + cols] for i in range(0, len(chars), cols)]
    img = Image.new("RGBA", (cols * cw, len(rows) * ch), (0, 0, 0, 0))
    for r, row in enumerate(rows):
        for c, k in enumerate(row):
            for x, y in table[k]:
                img.putpixel((c * cw + x, r * ch + y - top), (255, 255, 255, 255))
    tex = root / f"assets/{namespace}/textures/font/script/{s.slug}.png"
    tex.parent.mkdir(parents=True, exist_ok=True)
    img.save(tex)
    for name, height, ascent in _sizes(s):
        font = {"providers": [
            {"type": "space", "advances": {" ": max(3, cw // 2) * height // ch}},
            {"type": "bitmap", "file": f"{namespace}:font/script/{s.slug}.png", "ascent": ascent, "height": height,
             "chars": ["".join(row).ljust(cols, "\u0000") for row in rows]},
            {"type": "reference", "id": "minecraft:default"},
        ]}
        out = root / f"assets/{namespace}/font/script/{name}.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(font, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    return f"{namespace}:script/{s.slug}"


# ---------------------------------------------------------------- TrueType

def truetype(s: Script, path: Path) -> None:
    from fontTools.fontBuilder import FontBuilder
    from fontTools.pens.ttGlyphPen import TTGlyphPen

    top, base, cw, ch = bounds(s)
    u = max(40, round(1000 / ch))
    table = glyphs(s)
    names = {k: f"uni{ord(k):04X}" for k in table}
    glyf, metrics = {".notdef": TTGlyphPen(None).glyph(), "space": TTGlyphPen(None).glyph()}, \
        {".notdef": (cw * u, 0), "space": (max(3, cw // 2) * u, 0)}
    for k, name in names.items():
        p = TTGlyphPen(None)
        for x, y in sorted(table[k]):
            x0, y0 = x * u, (base - y) * u
            p.moveTo((x0, y0)); p.lineTo((x0, y0 + u)); p.lineTo((x0 + u, y0 + u)); p.lineTo((x0 + u, y0))
            p.closePath()
        glyf[name], metrics[name] = p.glyph(), (advance(table[k]) * u, 0)
    fb = FontBuilder(ch * u, isTTF=True)
    fb.setupGlyphOrder([".notdef", "space"] + list(names.values()))
    cmap = {ord(k): n for k, n in names.items()}
    cmap[ord(" ")] = "space"
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyf)
    fb.setupHorizontalMetrics(metrics)
    asc = (base - top + 1) * u
    fb.setupHorizontalHeader(ascent=asc, descent=-u)
    fb.setupNameTable({"familyName": f"{s.name} Script", "styleName": "Regular"})
    fb.setupOS2(sTypoAscender=asc, sTypoDescender=-u, usWinAscent=asc, usWinDescent=u)
    fb.setupPost()
    fb.font["head"].created = fb.font["head"].modified = 0   # no clock: the same spec gives the same bytes
    fb.font.recalcTimestamp = False
    path.parent.mkdir(parents=True, exist_ok=True)
    fb.save(str(path))


# ---------------------------------------------------------------- the script's own file

def describe(s: Script, font_id: str) -> dict:
    top, base, cw, ch = bounds(s)
    return {
        "name": s.name, "kind": s.kind, "kind_why": s.why, "style": s.grid.style, "style_why": s.style_why,
        "cell": s.grid.cell, "weight": s.grid.weight, "base": s.inv.base, "direction": s.direction,
        "font": font_id, "digraphs": s.inv.digraphs, "inherent_vowel": s.inherent,
        "vowels": sorted(s.vowels()), "signs": s.signs,
        "figures": [f"U+{ord(c):04X}" for c in s.figure_chars()],
        "minecraft": [{"font": f"{font_id.split(':')[0]}:script/{n}", "height": h, "ascent": a,
                       "use": "lines of text: chat, books, tooltips" if n.endswith("_line") else
                       "inscriptions: signs, banners, stones (1:1 pixels)"} for n, h, a in _sizes(s)],
        "affixes": {a: f"U+{ord(c):04X}" for a, c in s.affixes.items()},
        "bands": s.design.bands, "marks": s.design.marks, "vowel_form": s.design.vowel,
        "glyph": {"cell": [cw, ch], "top": top, "baseline": base - top, "ascent": base - top + 1,
                  "space": max(3, cw // 2), "advance": "rightmost ink column + 2",
                  "bitmap": "rows from the cell's top, '#' ink, '.' none"},
        "units": [{"key": u.key, "char": f"U+{ord(u.char):04X}", "group": u.group, "label": u.label,
                   "aliases": [f"U+{ord(a):04X}" for a in u.aliases], "advance": advance(u.px),
                   "bitmap": _rows(u.px, top, cw, ch)} for u in s.units],
        **({"logo": logo(s)} if s.logo else {}),
        **({"points": True} if s.points else {}),   # a pointed abjad (structures._points); left out when unpointed
    }


def logo(s: Script) -> dict:
    """What spelling a logographic kind needs beyond its units (logograms "=word", determinatives "^picture", name
    marks "~open", "~close", "~name"): the kind its letters spell sounds in, the names (spelled, in a cartouche or
    with the name mark), the grammar's affix bodies in the order they are tried, and each word spelled by sound that
    is followed by a determinative, with that determinative's character (logograms.write)."""
    lg = s.logo
    return {"phonetic": lg.phon, "logograms": lg.mode, "names": sorted(lg.names), "prefixes": list(lg.prefixes),
            "suffixes": list(lg.suffixes), "determined": {w: f"U+{ord(c):04X}" for w, c in sorted(lg.det.items())}}


def _rows(px: frozenset, top: int, cw: int, ch: int) -> list[str]:
    return ["".join("#" if (x, y + top) in px else "." for x in range(cw)) for y in range(ch)]


# ---------------------------------------------------------------- the specimen

def render(s: Script, text: str, scale: int, colour=INK, spelled: bool = False) -> Image.Image:
    top, base, cw, ch = bounds(s)
    table = glyphs(s)
    chars = text if spelled else s.spell(text)
    gap = max(3, cw // 2)
    w = sum(advance(table[c]) if c in table else gap for c in chars) + 2
    img = Image.new("RGBA", (max(1, w * scale), ch * scale), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    x = 1
    for c in chars:
        if c not in table:
            x += gap
            continue
        for gx, gy in table[c]:
            yy = gy - top
            d.rectangle([(x + gx) * scale, yy * scale, (x + gx + 1) * scale - 1, (yy + 1) * scale - 1], fill=colour)
        x += advance(table[c])
    return img


def _font(size: int):
    for f in ("/System/Library/Fonts/Supplemental/Georgia.ttf", "/System/Library/Fonts/Supplemental/Arial Unicode.ttf"):
        try:
            return ImageFont.truetype(f, size)
        except OSError:
            pass
    return ImageFont.load_default()


def specimen(s: Script, path: Path, lines: list[str]) -> None:
    top, base, cw, ch = bounds(s)
    sc = max(2, round(48 / ch))
    tile_w, tile_h = max(cw * sc + 18, 62), ch * sc + 30
    label, small = _font(16), _font(12)
    per_row = max(8, 1100 // tile_w)
    groups = [(g, t, [u for u in s.units if u.group == g]) for g, t in GROUPS]
    groups = [(g, t, us[:per_row * 3] if g in ("blocks", "logograms") else us) for g, t, us in groups if us]
    height = 140 + sum(34 + -(-len(us) // per_row) * tile_h for _, _, us in groups) + len(lines) * (ch * 3 + 44) + 80
    img = Image.new("RGBA", (max(1180, per_row * tile_w + 60), height), PAPER)
    d = ImageDraw.Draw(img)
    d.text((24, 18), f"{s.name}: {KIND_NAMES[s.kind]}", fill=INK[:3], font=_font(24))
    d.text((24, 52), f"Kind: {s.why}.   Look: {s.grid.style} ({s.style_why}).", fill=FAINT, font=label)
    d.text((24, 74), f"Cell {s.grid.cell} px, stroke {s.grid.weight}, base {s.inv.base}"
                     + (f", inherent vowel {s.inherent}" if s.kind == "abugida" else "")
                     + f", {len(s.units)} glyphs.", fill=FAINT, font=label)
    y = 110
    for _, title, us in groups:
        d.text((24, y), title, fill=INK[:3], font=label)
        y += 26
        for i, u in enumerate(us):
            x0, y0 = 24 + (i % per_row) * tile_w, y + (i // per_row) * tile_h
            img.alpha_composite(render(s, u.char, sc, spelled=True), (x0, y0))
            text = u.label
            while d.textlength(text, font=small) > tile_w - 6 and len(text) > 1:
                text = text[:-1]
            d.text((x0 + 2, y0 + ch * sc + 2), text, fill=FAINT, font=small)
        y += -(-len(us) // per_row) * tile_h + 8
    y += 10
    for line in lines:
        img.alpha_composite(render(s, line, 3), (24, y))
        d.text((24, y + ch * 3 + 2), line, fill=FAINT, font=small)
        slot = render(s, line, 1, (255, 255, 255, 255))
        sx = img.width - slot.width - 40
        d.rectangle([sx - 6, y - 4, sx + slot.width + 6, y + slot.height + 4], fill=SLOT)
        img.alpha_composite(slot, (sx, y))
        y += ch * 3 + 44
    d.text((24, y), "Right: each line at 1x on a grey slot, as in game.", fill=FAINT, font=small)
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def gallery(rows: list[tuple[str, Script]], line: str, path: Path) -> None:
    """One line of one language written in many scripts: every kind and look the generator makes."""
    label = _font(15)
    parts = []
    for title, s in rows:
        ch = bounds(s)[3]
        parts.append((title, render(s, line, max(2, round(36 / ch)))))
    width = max(1100, max(p.width for _, p in parts) + 300)
    img = Image.new("RGBA", (width, 70 + sum(p.height + 24 for _, p in parts)), PAPER)
    d = ImageDraw.Draw(img)
    d.text((24, 18), f"“{line}” in every kind and look", fill=INK[:3], font=_font(22))
    y = 64
    for title, p in parts:
        d.text((24, y + p.height // 2 - 9), title, fill=FAINT, font=label)
        img.alpha_composite(p, (280, y))
        y += p.height + 24
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
