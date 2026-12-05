#!/usr/bin/env python3
"""Translate English into Urun, the precursor tongue (docs/urun.md).

  python3 tools/urun/urun.py "Einhar planted the oak."          Urun
  python3 tools/urun/urun.py -g "Einhar planted the oak."       Urun, then the gloss under it
  python3 tools/urun/urun.py --json "..."                       aligned words, as lore files hold them
  python3 tools/urun/urun.py --learn "..."                      keep any coined words in the tongue file
  python3 tools/urun/urun.py --word oak                         one word, every form it takes
  python3 tools/urun/urun.py --number 59                        a figure in twelves
  python3 tools/urun/urun.py --write                            the Urun lore books and Grove inscriptions
  python3 tools/urun/urun.py --check                            lexicon and fixtures (tests/fixtures.json)
  echo "..." | python3 tools/urun/urun.py -                     from standard input
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from grammar import Tok, Translator  # noqa: E402
from lang import TONGUE, Urun  # noqa: E402

FIXTURES = Path(__file__).resolve().parent / "tests" / "fixtures.json"
NO_SPACE_BEFORE = set(".,;:!?)”'")


def render(toks: list[Tok], field: str = "urun") -> str:
    out = ""
    for t in toks:
        text = getattr(t, field) or t.urun
        if out and text and not (len(text) == 1 and text in NO_SPACE_BEFORE):
            out += " "
        out += text
    return out


def inline(toks: list[Tok]) -> str:
    """The form lore pages hold: each word with the word of ours it stands for (rukut|oak), names bare, spaces
    inside one word as underscores. The game's Tongue shows a reader the words they know (docs/urun.md)."""
    out = ""
    for t in toks:
        text = t.urun.replace(" ", "_") + ("|" + t.lemma.replace(" ", "_") if t.lemma else "")
        if out and not (len(t.urun) == 1 and t.urun in NO_SPACE_BEFORE):
            out += " "
        out += text
    return out


def aligned(toks: list[Tok]) -> list[list[str]]:
    """[urun, english lemma, gloss] per word: the form lore files keep, so the game can show the words a reader
    knows (docs/urun.md § In the game)."""
    return [[t.urun, t.lemma, t.gloss] for t in toks]


def check(u: Urun) -> list[str]:
    """Every authored root is spelled in Urun's sounds; no two meanings share a root by accident; fixtures hold."""
    problems: list[str] = []
    letters = set("abdeghiklmnoprstuvwy")
    seen: dict[str, tuple[str, str]] = {}
    shared_ok = set(u.data.get("shared", []))
    for sec, words in u.data["lexicon"].items():
        if sec == "cases":
            continue
        for eng, ur in words.items():
            for part in ur.lower().split():
                if set(part) - letters:
                    problems.append(f"{sec}.{eng}: '{ur}' uses letters outside Urun's")
            prev = seen.get(ur)
            if prev and prev[1] != eng and ur not in shared_ok and not _same_sense(u, prev[1], eng):
                problems.append(f"'{ur}' means both {prev[0]}.{prev[1]} and {sec}.{eng} (add it to \"shared\" if meant)")
            seen.setdefault(ur, (sec, eng))
    import grove
    for path, text in grove.generated(Translator(u)).items():
        if not path.exists() or path.read_text(encoding="utf-8") != text:
            problems.append(f"{path.relative_to(grove.ROOT)} is out of date: run urun.py --write")
    if FIXTURES.exists():
        t = Translator(u)
        for case in json.loads(FIXTURES.read_text(encoding="utf-8")):
            got = render(t.translate(case["en"]))
            if got != case["urun"]:
                problems.append(f"fixture: {case['en']!r}\n    want {case['urun']}\n    got  {got}")
    return problems


def _same_sense(u: Urun, a: str, b: str) -> bool:
    """Words the lexicon deliberately files under one root (cut/fell, wood/grove): both English words map to it in
    the same section somewhere."""
    for words in u.data["lexicon"].values():
        if a in words and b in words and words[a] == words[b]:
            return True
    return any(a in words and b in other and words[a] == other[b]
               for words in u.data["lexicon"].values() for other in u.data["lexicon"].values())


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("text", nargs="*")
    ap.add_argument("-g", "--gloss", action="store_true")
    ap.add_argument("--json", action="store_true")
    ap.add_argument("--inline", action="store_true", help="the glossed form lore pages hold")
    ap.add_argument("--write", action="store_true", help="rewrite the Urun lore books and Grove inscriptions")
    ap.add_argument("--learn", action="store_true")
    ap.add_argument("--word")
    ap.add_argument("--number", type=int)
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    u = Urun.load()
    if a.check:
        problems = check(u)
        for p in problems:
            print(p)
        print(f"urun: {'ok' if not problems else str(len(problems)) + ' problem(s)'}")
        return 1 if problems else 0
    if a.write:
        import grove
        for path, text in grove.generated(Translator(u)).items():
            path.parent.mkdir(parents=True, exist_ok=True)
            if not path.exists() or path.read_text(encoding="utf-8") != text:
                path.write_text(text, encoding="utf-8")
                print("wrote", path.relative_to(grove.ROOT))
        return 0
    if a.number is not None:
        print(u.number(a.number), "/", u.ordinal(a.number))
        return 0
    if a.word:
        t = Translator(u)
        w = a.word.lower()
        for sec, words in u.data["lexicon"].items():
            if w in words and sec != "cases":
                print(f"{sec}: {words[w]}")
        root = t.root(t.classify(w, False), "noun")
        g = u.g
        print("noun:", ", ".join(f"{c} {u.affix(root, e)}" for c, e in g["cases"].items()), "| plural", u.affix(root, g["plural"]))
        print("verb:", ", ".join(f"{n} {u.affix(root, g[n])}" for n in ("past", "future", "imperative", "participle", "gerund")),
              "| not", u.negate(root))
        return 0
    text = " ".join(a.text)
    if text == "-" or not text:
        text = sys.stdin.read()
    t = Translator(u)
    toks = t.translate(text)
    if a.json:
        print(json.dumps(aligned(toks), ensure_ascii=False))
    elif a.inline:
        print(inline(toks))
    else:
        print(render(toks))
        if a.gloss:
            print(render(toks, "gloss"))
    coined = sorted(w for w in t.unknown if w in u.coined)
    if coined:
        print("coined: " + ", ".join(f"{w}={u.coined[w]}" for w in coined), file=sys.stderr)
    if a.learn and coined:
        data = json.loads(TONGUE.read_text(encoding="utf-8"))
        data["coined"] = dict(sorted({**data.get("coined", {}), **{w: u.coined[w] for w in coined}}.items()))
        TONGUE.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(f"kept {len(coined)} coined word(s) in {TONGUE.relative_to(TONGUE.parents[7])}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
