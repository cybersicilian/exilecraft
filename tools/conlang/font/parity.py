#!/usr/bin/env python3
"""Fixtures that hold the game's speller (libs/exile-rules names/GeneratedScript.java) to this one.

  python3 tools/conlang/font/parity.py           write libs/exile-rules/src/test/resources/names/scripts/
  python3 tools/conlang/font/parity.py --check   exit 1 if they are out of date

Each fixture is a slim script.json (script.slim: as the game ships it, bitmaps left out) and "cases": text and what
structures.Script.spell makes of it, over the language's words, its words with each affix, its example lines (as
written, capitals and all), numbers, and punctuation; a logographic script's also over its names and its words with
the grammar's unsigned endings. Every example language in its own script, Tazhri in every kind, Urun and Osvtest in
both logographic kinds, and Osvtest right to left, at base twenty and as a pointed abjad, so every branch of the speller is covered."""
from __future__ import annotations

import json
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent), str(HERE.parent / "adapters")]
from phonotactics import KINDS  # noqa: E402
from script import load, options, slim  # noqa: E402
from structures import build  # noqa: E402
from tongue_scripts import spec_text  # noqa: E402

ROOT = HERE.parents[2]
OUT = ROOT / "libs/exile-rules/src/test/resources/names/scripts"
EXAMPLES = HERE.parent / "examples"
# Beyond Tazhri's two (which have no names, prefixes or determinatives): Urun's names in a cartouche or with the
# name mark, its prefix and determinatives, letters as blocks; Osvtest's three prefixes, letters as an abugida.
LOGO = [("urun", "logographic", {}), ("urun", "logosyllabic", {}),
        (str(EXAMPLES / "osv-test.txt"), "logographic", {}),
        (str(EXAMPLES / "osv-test.txt"), "logosyllabic", {"logograms": "2"})]


def cases(spec, s) -> list[list[str]]:
    texts = list(s.inv.words)
    texts += [a[:-1] + w if a.endswith("-") else w + a[1:] if a.startswith("-") else a.strip("+")
              for w in s.inv.words[:30] for a in s.affixes]
    texts += [e["out"] for e in spec.examples if e.get("out")]
    if s.logo:   # names, and words with the grammar's unsigned endings: runs spelled beside a logogram
        lg = s.logo
        texts += sorted(lg.names)
        texts += [p + w for w in s.inv.words[:30] for p in lg.prefixes]
        texts += [w + a + b for w in s.inv.words[:30] for a in lg.suffixes for b in ("",) + lg.suffixes[-2:]]
        texts += [p + w + a for w in s.inv.words[:10] for p in lg.prefixes for a in lg.suffixes[:2]]
    texts += ["0", "7", "12", "19", "20", "144", "399", "2026", "Year 59, the 3rd!", "(q x) - 'zz'"]
    return [[t, s.spell(t)] for t in dict.fromkeys(texts)]


def fixture(spec, s) -> dict:
    return {"script": slim(s, f"exile_core:script/{s.slug}"), "cases": cases(spec, s)}


def all_fixtures() -> dict[str, dict]:
    out = {}
    # Use the same sound-derived specification and options as the installed tongue scripts.
    for tongue in ("deepsong", "between"):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / f"{tongue}.txt"
            path.write_text(spec_text(tongue), encoding="utf-8")
            spec = load(str(path))
            out[tongue] = fixture(spec, build(spec, options(spec, [])))
    for arg in ["urun"] + sorted(str(p) for p in EXAMPLES.glob("*.txt")):
        spec = load(arg)
        s = build(spec, options(spec, []))
        out[s.slug] = fixture(spec, s)
    for kind in KINDS:
        spec = load(str(EXAMPLES / "tazhri.txt"))
        out[f"tazhri_{kind}"] = fixture(spec, build(spec, {**options(spec, []), "kind": kind}))
    spec = load(str(EXAMPLES / "osv-test.txt"))
    out["osvtest_rtl"] = fixture(spec, build(spec, {**options(spec, []), "direction": "rtl"}))
    for arg, kind, extra in LOGO:
        spec = load(arg)
        s = build(spec, {**options(spec, []), "kind": kind, **extra})
        out[f"{s.slug}_{kind}" + "".join(f"_{k}{v}" for k, v in extra.items())] = fixture(spec, s)
    spec = load(str(EXAMPLES / "osv-test.txt"))   # a pointed abjad (#2205): vowel points, and carriers
    out["osvtest_abjad_pointed"] = fixture(spec, build(spec, {**options(spec, []), "kind": "abjad", "points": "yes"}))
    spec = load(str(EXAMPLES / "osv-test.txt"))
    spec.g["numbers"]["base"] = 20
    out["osvtest_base20"] = fixture(spec, build(spec, options(spec, [])))
    return out


def main() -> int:
    want = {f"{k}.json": json.dumps(v, ensure_ascii=False, indent=1) + "\n" for k, v in all_fixtures().items()}
    want["index.txt"] = "".join(f"{k}\n" for k in sorted(want) if k.endswith(".json"))
    if "--check" in sys.argv:
        stale = [k for k, v in want.items() if not (OUT / k).exists() or (OUT / k).read_text(encoding="utf-8") != v]
        print("parity fixtures " + ("out of date: " + ", ".join(stale) if stale else "up to date"))
        return 1 if stale else 0
    OUT.mkdir(parents=True, exist_ok=True)
    for k, v in want.items():
        (OUT / k).write_text(v, encoding="utf-8")
    print(f"wrote {len(want) - 1} fixtures to {OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
