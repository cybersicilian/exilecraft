#!/usr/bin/env python3
"""The scripts of tongues that have sounds and no word list (Ian, 2026-12-17: "numbers on these should maybe be foreign
sometimes, and consider for some languages having eclectic fonts (though not every language needs to, of course)").

The game coins such a tongue's words from its `sounds` (exile-rules `Tongue.word`), so its script is built from a
sample of words that holds every onset, nucleus and coda those sounds can give: every word the game coins can be
written. TABLE says which tongues have one, how it looks and what base its people count in. A tongue's file then names
it: `script` (its unread words are in these letters) or `numerals` (our letters, its own figures).

    python3 tools/conlang/font/tongue_scripts.py           # build and install them all
    python3 tools/conlang/font/tongue_scripts.py --check   # exit 1 if any installed file is stale
    python3 tools/conlang/font/tongue_scripts.py --sheet OUT.png   # every script's letters and figures, enlarged
"""
from __future__ import annotations

import argparse
import itertools
import json
import sys
import tempfile
from pathlib import Path

from script import ROOT, build, check, install, load, options
from write import glyphs

RESOURCES = ROOT / "mods/exile-core/src/main/resources"
TONGUES = RESOURCES / "data/exile_core/exile/tongues"

# tongue: (name, base, script options). Base: what they count on.
TABLE: dict[str, tuple[str, int, dict[str, str]]] = {
    # their own letters and figures
    "deepsong": ("Deepsong", 8, {"kind": "block", "style": "round", "digraphs": "lh ph th ng gl bl", "figures": "arms"}),   # eight arms
    "cinder": ("Cinder", 10, {"kind": "alphabet", "style": "angular", "figures": "staff", "cell": "10"}),   # cut with a chisel
    "between": ("Between", 12, {"kind": "abjad", "style": "square", "points": "no"}),     # half of it left out
    "gloam": ("Gloam", 10, {"kind": "abugida", "style": "round", "figures": "claws"}),   # marks felt in the dark
    # our letters, their own figures
    "umvuthi": ("Umvuthi", 10, {"kind": "alphabet", "style": "square", "figures": "dots", "cell": "10"}),
    "warren": ("Warren", 8, {"kind": "alphabet", "style": "angular", "figures": "claws"}),    # four claws to a paw
    "fen": ("Fen", 6, {"kind": "alphabet", "style": "round", "figures": "reed"}),
}


def words(sounds: dict) -> list[str]:
    """Every onset before every nucleus, the codas dealt round after them, then bare nuclei with each coda,
    then each vowel letter."""
    codas = itertools.cycle(["", *sounds["codas"]])
    out = [o + n + next(codas) for o in sounds["onsets"] for n in sounds["nuclei"]]
    out += [n + c for n in sounds["nuclei"] for c in ["", *sounds["codas"]]]
    out += sorted({v for n in sounds["nuclei"] for v in n})   # "e" + "ia" reads as "ei" + "a": each vowel letter alone
    return list(dict.fromkeys(out))


def spec_text(tongue: str) -> str:
    name, base, opts = TABLE[tongue]
    sounds = json.loads((TONGUES / f"{tongue}.json").read_text())["sounds"]
    head = [f"# name: {name}", f"# base: {base}",
            "# sounds: " + json.dumps({k: v for k, v in sounds.items() if k != "kind"}),
            *(f"# script.{k}: {v}" for k, v in opts.items())]
    return "\n".join([*head, "[nouns]", *(f"w{i} = {w}" for i, w in enumerate(words(sounds)))]) + "\n"


def script(tongue: str):
    with tempfile.TemporaryDirectory() as d:
        p = Path(d) / f"{tongue}.txt"
        p.write_text(spec_text(tongue), encoding="utf-8")
        spec = load(str(p))
        s = build(spec, options(spec, []))
    bad, _ = check(s)
    if bad:
        raise SystemExit(f"{tongue}: " + "; ".join(bad))
    return s


def sheet(scripts: dict, out: Path, scale: int = 4) -> None:
    from PIL import Image
    im = Image.new("RGB", (330 * scale, 22 * scale * len(scripts)), "#d6c49a")
    for row, (tongue, s) in enumerate(scripts.items()):
        table, x0 = glyphs(s), 4
        sample = " ".join(words(json.loads((TONGUES / f"{tongue}.json").read_text())["sounds"])[3:60:9])
        for c in s.spell(sample) + "   " + "".join(s.figure(n) + " " for n in (1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 24, 160)):
            ink = table.get(c)
            if not ink:
                x0 += 4
                continue
            for x, y in ink:
                im.paste("#2b1c12", ((x0 + x) * scale, (row * 22 + 4 + y) * scale, (x0 + x + 1) * scale, (row * 22 + 5 + y) * scale))
            x0 += max(x for x, _ in ink) + 2
    im.save(out)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    a = ap.parse_args()
    scripts = {t: script(t) for t in TABLE}
    if a.sheet:
        sheet(scripts, a.sheet)
        return 0
    stale = []
    for t, s in scripts.items():
        with tempfile.TemporaryDirectory() as d:
            for p in install(s, Path(d)):
                to, data = RESOURCES / p.relative_to(d), p.read_bytes()
                if a.check:
                    if not to.exists() or to.read_bytes() != data:
                        stale.append(to)
                    continue
                to.parent.mkdir(parents=True, exist_ok=True)
                to.write_bytes(data)
                print(f"wrote {to.relative_to(ROOT)}")
    for p in stale:
        print(f"stale: {p.relative_to(ROOT)} (run tools/conlang/font/tongue_scripts.py)")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
