#!/usr/bin/env python3
"""Line files for the game's tongues (docs/languages.md § Line files).

Each spoken tongue has a grammar here (tongues/<tongue>.txt: word order, adpositions, particles). This tool reads the
lines its speakers say (the tongue's mutters and the barks of the entities that speak it, data/*/exile/barks), has the
tongue's compiled translator put each one into its own order with its own particles, and writes
mods/exile-core/src/main/resources/assets/exile_core/tongues/<tongue>.json: a lang key to the line in the tongue.

Every word is written in the game's glossed form with a ~ for its form (`~|bread`): the game coins the word itself
(Tongue.word), so a line read from a file has the same words as one heard said word for word, and a listener who knows
a word still reads it in plain letters, in the tongue's order. Particles stay as the grammar writes them. Names, figures
and the %s a line fills in come through as they are.

  python3 tools/conlang/tongue_lines.py            write the files
  python3 tools/conlang/tongue_lines.py --check    fail when a file is stale (CI)
"""
from __future__ import annotations

import argparse
import contextlib
import io
import json
import re
import shutil
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path[:0] = [str(HERE / "adapters"), str(HERE / "back"), str(HERE)]

OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/tongues"
ARG = re.compile(r"%(?:\d+\$)?s")
TOKEN = re.compile(r"\S+")
GLOSS = re.compile(r"^<?([a-z][a-z'’-]*)>?((?:-[A-Z0-9.]+)*)$")
PLACE = "Zqvarg"


def lang() -> dict[str, str]:
    out: dict[str, str] = {}
    for p in sorted(ROOT.glob("mods/*/src/main/resources/assets/*/lang/en_us.json")):
        out.update(json.loads(p.read_text(encoding="utf-8")))
    return out


def tongue_file(tid: str) -> dict:
    for p in ROOT.glob(f"mods/*/src/main/resources/data/*/exile/tongues/{tid}.json"):
        return json.loads(p.read_text(encoding="utf-8"))
    raise SystemExit(f"no tongue file for {tid}")


def barks() -> list[dict]:
    out = []
    for p in sorted(ROOT.glob("mods/*/src/main/resources/data/*/exile/barks/*.json")):
        out.append(json.loads(p.read_text(encoding="utf-8")))
    return out


def spoken(tid: str, t: dict, all_barks: list[dict]) -> list[str]:
    """The keys a speaker of this tongue says: its mutters, and the barks of the entities that speak it."""
    keys = list(t.get("mutters", []))
    speakers = set(t.get("speakers", []))
    for b in all_barks:
        if b.get("entity") in speakers:
            for lines in b.get("on", {}).values():
                keys += [k for k in lines if k not in keys]
    return keys


# Words written with a capital inside a sentence somewhere in the lang files, and never in small letters: names. A
# word the lang files also write small ("Dancing Blades" the perk, "blades" the things) is a plain word that some
# title capitalises, so a line that opens with it ("Blades, wake!") says the word, not a name (#3457).
NAMES: set[str] = set()
OPENER = re.compile(r"(^|[.!?…]\s+)([A-Z][a-z]+)")


def names(en: dict[str, str]) -> set[str]:
    out, small = set(), set()
    for v in en.values():
        for m in re.finditer(r"(?<=[a-z,;] )([A-Z][a-z]+)", v):
            out.add(m.group(1))
        small.update(re.findall(r"\b[a-z]+\b", v))
    return {n for n in out if n.lower() not in small}


def protect(text: str) -> tuple[str, list[str]]:
    """The %s a line fills in, as names the translator carries through whole; a sentence's first word in small
    letters unless it is a name, so the translator doesn't take it for one."""
    text = OPENER.sub(lambda m: m.group(1) + (m.group(2) if m.group(2) in NAMES else m.group(2).lower()), text)
    found = ARG.findall(text)
    for i, a in enumerate(found):
        text = text.replace(a, PLACE + chr(ord("a") + i), 1)
    return text, found


def restore(text: str, found: list[str]) -> str:
    for i, a in enumerate(found):
        text = text.replace(PLACE + chr(ord("a") + i), a)
    return text


def surface(lemma: str, source: list[str], used: set[int]) -> str:
    """The word of the line the translator's lemma came from (hates, not hat), so the game ranks and coins the word
    as it is heard said; the lemma when none matches."""
    for exact in (True, False):
        for i, w in enumerate(source):
            lw = w.lower()
            if i in used:
                continue
            if lw == lemma if exact else (lw.startswith(lemma[:max(3, len(lemma) - 1)]) or lemma.startswith(lw)):
                used.add(i)
                return lw
    return lemma


def glossed(form: str, gloss: str, source: list[str], used: set[int]) -> str:
    """One word of the translator's output with its gloss, in the game's glossed form."""
    lead = re.match(r"^[\"'“(]*", form).group(0)
    trail = re.search(r"[.,!?;:…\"'”)]*$", form).group(0)
    g = gloss.strip("\"'“”().,!?;:…")
    m = GLOSS.match(g)
    core = form[len(lead):len(form) - len(trail) if trail else None]
    if not m or g[:1].isupper() or core.lower() == m.group(1):
        return form   # a particle, a name, a figure: as written
    return f"{lead}~|{surface(m.group(1), source, used)}{trail}"


def pieces(lines) -> list[str]:
    """The lines cut at clause breaks and every ten words, small enough for the translator to coin from."""
    out = []
    for line in lines:
        for clause in re.split(r"[,;:.!?]\s*|\s+(?:and|but|or|as if)\s+", line):
            words = clause.split()
            out += [" ".join(words[i:i + 10]) + "." for i in range(0, len(words), 10)]
    return [p for p in out if p != "."]


def line_in(model, V, translate, text: str) -> str:
    plain, found = protect(text)
    with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
        said = translate(model, V, plain)
        gloss = translate(model, V, plain, True)
    forms, glosses = TOKEN.findall(said), TOKEN.findall(gloss)
    if len(forms) != len(glosses):
        raise ValueError(f"the gloss does not line up: {said!r} / {gloss!r}")
    source, used = re.findall(r"[A-Za-z]+(?:['’][A-Za-z]+)*", plain), set()
    return restore(" ".join(glossed(f, g, source, used) for f, g in zip(forms, glosses)), found)


def build() -> dict[str, dict[str, str]]:
    from bundle import load_spec
    from learn import learn
    from translator import compile_spec, translate
    en = lang()
    NAMES.update(names(en))
    all_barks = barks()
    out: dict[str, dict[str, str]] = {}
    for spec_path in sorted((HERE / "tongues").glob("*.txt")):
        tid = spec_path.stem
        t = tongue_file(tid)
        keys = [k for k in spoken(tid, t, all_barks) if k in en]
        if not keys:
            continue
        with tempfile.TemporaryDirectory() as tmp, contextlib.redirect_stdout(io.StringIO()), \
                contextlib.redirect_stderr(io.StringIO()):
            # the translator holds few unknown words a sentence: coin every word of the lines into a copy first
            # (its forms are thrown away: the game coins its own)
            work = Path(tmp) / spec_path.name
            shutil.copy(spec_path, work)
            for piece in pieces(protect(en[k])[0] for k in keys):
                learn(work, piece)
            model, V = compile_spec(load_spec(str(work)))
        out[tid] = {k: line_in(model, V, translate, en[k]) for k in keys}
    return out


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    files = build()
    stale = []
    for tid, lines in files.items():
        p = OUT / f"{tid}.json"
        text = json.dumps(dict(sorted(lines.items())), indent=2, ensure_ascii=False) + "\n"
        if a.check:
            if not p.exists() or p.read_text(encoding="utf-8") != text:
                stale.append(p.name)
        else:
            OUT.mkdir(parents=True, exist_ok=True)
            p.write_text(text, encoding="utf-8")
            print(f"{p.relative_to(ROOT)}: {len(lines)} lines")
    if stale:
        print("stale line files (run tools/conlang/tongue_lines.py):", ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
