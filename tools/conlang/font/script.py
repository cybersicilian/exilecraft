#!/usr/bin/env python3
"""Pixel scripts for constructed languages: from a conlang spec, a whole writing system and its font.

  python3 tools/conlang/font/script.py SPEC                write the font, the TTF, script.json and a specimen
  python3 tools/conlang/font/script.py SPEC --show "text"  print text in the script as pixels
  python3 tools/conlang/font/script.py SPEC --set kind=syllabary --set style=round   try other choices
  python3 tools/conlang/font/script.py SPEC --gallery out.png  one line in every kind and style
  python3 tools/conlang/font/script.py SPEC --install mods/exile-core/src/main/resources   ship it to the game

SPEC is anything tools/conlang/conlang.py loads: a .txt vocabulary list, a .csv, a .json spec, or "urun".
The script's choices come from the language (see README.md) and can be set in the list's header:

  # script.kind: alphabet | abjad | abugida | syllabary | block | logographic | logosyllabic
  # script.style: angular | round | square
  # script.cell: 8 .. 16            # script.weight: 1 | 2        # script.slant: 0 .. 0.4
  # script.vowels: stem | ring | box   # script.design: featural | free
  # script.places: lab tip back       # script.marks: stop=tick nasal=pocket fric=hook sib=bar liquid=fall
  # script.digraphs: sh th | none     # script.signs: yes | no   # script.direction: ltr | rtl

Output goes to docs/art/scripts/<name>/ unless --out says: <Name>.ttf, specimen.png, script.json, and a Minecraft
resource tree under minecraft/ (font <namespace>:script/<name>)."""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path[:0] = [str(HERE), str(HERE.parent), str(HERE.parent / "adapters")]

from check import check  # noqa: E402
from structures import Script, build  # noqa: E402
from phonotactics import KINDS  # noqa: E402
from glyphs import STYLES  # noqa: E402
from write import bounds, describe, gallery, glyphs, minecraft, specimen, truetype  # noqa: E402

CORE = ["king", "god", "stone", "fire", "water", "house", "road", "star", "night", "word", "build", "see", "keep",
        "fall", "old", "dark", "great", "holy"]


def load(arg: str):
    from conlang import load as conlang_load
    return conlang_load(arg)


def options(spec, sets: list[str]) -> dict:
    opts = {k: str(v) for k, v in (spec.g.get("script") or {}).items()}
    for kv in sets:
        k, _, v = kv.partition("=")
        opts[k.strip()] = v.strip()
    return opts


def sample_lines(spec, n: int = 4) -> list[str]:
    lines = [e["out"] for e in spec.examples if e.get("out")][:n]
    if len(lines) < n:
        words = [sec.get(w) for w in CORE for sec in spec.lexicon.values() if sec.get(w, "").isalpha()]
        words = [w for w in dict.fromkeys(words) if w]
        for i in range(0, min(len(words), 6 * (n - len(lines))), 6):
            lines.append(" ".join(words[i:i + 6]).capitalize() + ".")
    return lines


def write_all(spec, s: Script, out: Path, namespace: str = "exile_core") -> str:
    font_id = minecraft(s, out / "minecraft", namespace)
    truetype(s, out / f"{s.name}.ttf")
    (out / "script.json").write_text(json.dumps(describe(s, font_id), ensure_ascii=False, indent=1) + "\n",
                                     encoding="utf-8")
    specimen(s, out / "specimen.png", sample_lines(spec))
    return font_id


def slim(s: Script, font_id: str) -> dict:
    """script.json without the bitmaps: what the game's speller (exile-rules Script.generated) reads."""
    d = describe(s, font_id)
    d["units"] = [{"key": u["key"], "char": u["char"]} for u in d["units"]]
    return d


def install(s: Script, resources: Path, namespace: str = "exile_core") -> list[Path]:
    """Put a script into a mod's resources: its Minecraft fonts and atlas under assets/<ns>/, and the slim
    script.json under data/<ns>/scripts/<name>.json for the speller. Returns the files written."""
    font_id = minecraft(s, resources, namespace)
    out = resources / f"data/{namespace}/scripts/{s.slug}.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(slim(s, font_id), ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    return [out, *sorted((resources / f"assets/{namespace}/font/script").glob(f"{s.slug}*.json")),
            resources / f"assets/{namespace}/textures/font/script/{s.slug}.png"]


def make_font(spec, opts: dict | None = None, namespace: str = "exile_core") -> dict[str, bytes]:
    """The script's files for a Spec, as {relative path: bytes}: script.json, <Name>.ttf, specimen.png and the
    Minecraft tree under minecraft/. The same spec gives the same bytes. Raises ValueError when the script fails
    its checks. For the .conlang bundle (tools/conlang/bundle), which puts these under font/."""
    import tempfile
    s = build(spec, {**options(spec, []), **(opts or {})})
    bad, _ = check(s)
    if bad:
        raise ValueError(f"{s.name}: " + "; ".join(bad))
    with tempfile.TemporaryDirectory() as d:
        root = Path(d)
        write_all(spec, s, root, namespace)
        return {p.relative_to(root).as_posix(): p.read_bytes() for p in sorted(root.rglob("*")) if p.is_file()}


def show(s: Script, text: str) -> None:
    top, base, cw, ch = bounds(s)
    table = glyphs(s)
    chars = s.spell(text)
    for row in range(top, base + 1):
        line = ""
        for c in chars:
            if c not in table:
                line += "  "
                continue
            w = max(x for x, _ in table[c]) + 1
            line += "".join("#" if (x, row) in table[c] else "." for x in range(w)) + " "
        print(line)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("spec")
    ap.add_argument("--set", action="append", default=[], help="a script.* choice, as key=value")
    ap.add_argument("--out", type=Path)
    ap.add_argument("--namespace", default="exile_core")
    ap.add_argument("--show")
    ap.add_argument("--check", action="store_true", help="check only; write nothing")
    ap.add_argument("--gallery", type=Path, help="write a PNG of one line in every kind and style instead")
    ap.add_argument("--install", type=Path, metavar="RESOURCES",
                    help="also put the fonts and the speller's script.json into a mod's resources folder")
    a = ap.parse_args()
    spec = load(a.spec)
    if a.gallery:
        rows = []
        for kind in KINDS:
            for style in STYLES:
                try:
                    rows.append((f"{kind}, {style}", build(spec, {**options(spec, a.set), "kind": kind,
                                                                   "style": style})))
                except ValueError as e:
                    print(f"  {kind}/{style}: {e}")
        gallery(rows, sample_lines(spec, 1)[0], a.gallery)
        print(f"  wrote {a.gallery}")
        return 0
    s = build(spec, options(spec, a.set))
    if a.show:
        show(s, a.show)
        return 0
    bad, stats = check(s)
    print(f"{s.name}: {s.kind} ({s.why}); {s.grid.style} ({s.style_why}); "
          + ", ".join(f"{k} {v}" for k, v in stats.items()))
    if bad:
        print("\n".join(f"  ! {b}" for b in bad))
        return 1
    if a.check:
        return 0
    out = a.out or ROOT / "docs/art/scripts" / s.slug
    font_id = write_all(spec, s, out, a.namespace)
    if a.install and s.logo:
        print("  ! not installed: the game's speller (exile-rules GeneratedScript) writes phonetic kinds only, "
              "not logograms yet (#2217)")
        return 1
    if a.install:
        for p in install(s, a.install, a.namespace):
            print(f"  installed {p.relative_to(ROOT) if p.is_relative_to(ROOT) else p}")
    print(f"  wrote {out.relative_to(ROOT) if out.is_relative_to(ROOT) else out}: {s.name}.ttf, specimen.png, "
          f"script.json, minecraft font {font_id}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
