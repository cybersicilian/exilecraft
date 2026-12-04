#!/usr/bin/env python3
"""Fantasy-language translators from a vocabulary list: the list and a few grammar lines become a spec, and the
spec is compiled into a transformer whose every weight is written by hand (weight-space programming, no training).

  python3 tools/conlang/conlang.py new brennic.txt                       a starter list to fill in
  python3 tools/conlang/conlang.py ask brennic.txt [--text "..."]        the words and grammar it still lacks
  python3 tools/conlang/conlang.py translate brennic.txt "The king built the hall."   [-g gloss, --explain]
  python3 tools/conlang/conlang.py check brennic.txt                     the list's [examples] against the network
  python3 tools/conlang/conlang.py save brennic.txt out.npz              the weights, with their sha256
  python3 tools/conlang/conlang.py back brennic.txt "Rex struo hall."    back into English (back/reverse.py)
  python3 tools/conlang/conlang.py back brennic.txt "Rex str* h_ll."     masked: _ one letter, * any (mask.py)
  python3 tools/conlang/conlang.py structure brennic.txt [--apply]      the grammar from [structure] mock-ups
  python3 tools/conlang/conlang.py urun [FILE ...]                       parity with the Urun rule translator
  python3 tools/conlang/conlang.py pack brennic.txt brennic.conlang [--font F]   the language in one file (bundle.py)
A spec may be a .txt vocabulary list, a .csv (english,word,pos), a .json spec or a .conlang bundle (whose stored
weights translate, back and check then run); "urun" names Urun's tongue file."""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE / "adapters"))
from spec import Spec, needs  # noqa: E402
from progress import Bar  # noqa: E402
from translator import compile_spec, explain, translate, weight_arrays, weights_hash  # noqa: E402

STARTER = """# name: {name}
# order: SVOX          S subject, V verb, O object, X places/adverbs, in the order your language says them
# np: det owner num adj N of      where each part of a noun phrase goes (all six, once each)
# adposition: pre      pre (English "in the hall") or post ("the hall in")
# case_on: phrase_end  case ending on the phrase's last word, or head (on the noun)
# verb_group: mod cop V    modal, copula marker and verb, in order
# plural: -en          -x suffix, x- prefix, +x particle after, x+ particle before; leave a line out for none
# past: -ed
# future: -or
# negative: na-
# case.acc: -t         add a case per line; then point roles and prepositions at them
# role.object: acc
# copula.past: was
# copula.future: wil
# modal.can: mag
# modal.must: mos
# question: ka end
# base: 10
# digits: _ un do tre
[nouns]
king = rex
[verbs]
build = struo
[adjectives]
old = vet
[prepositions]
in = ina
[examples]
The king built the hall. => Rex struo-ed hall.
"""


def load(arg: str) -> Spec:
    if arg.endswith(".conlang") or (arg.endswith(".txt") and "# dialect_of:" in Path(arg).read_text(encoding="utf-8")):
        from bundle import load_spec  # a bundle's spec, or a dialect resolved against its base bundle
        return load_spec(arg)
    if arg == "urun":
        from urun_adapter import urun_spec
        return urun_spec()
    return Spec.load(Path(arg))


def cmd_ask(s: Spec, text: str) -> None:
    items = needs(s, text)
    if not items:
        print(f"{s.name} has everything this needs.")
        return
    for group, ws in items:
        print(f"{group}: " + ", ".join(ws))
    print("\nAnswer as list lines (english = word, or # key: value for grammar) and add them to the list.")


def built(arg: str, which: str, s: Spec):
    """A .conlang bundle runs its stored weights; anything else is compiled from its spec."""
    if arg.endswith(".conlang"):
        from bundle import Bundle
        b = Bundle.open(Path(arg))
        return b.forward() if which == "forward" else b.back()
    if which == "forward":
        return compile_spec(s)
    from reverse import compile_reverse
    return compile_reverse(s)


def cmd_check(s: Spec, net=None) -> int:
    model, V = net or compile_spec(s)
    same, bar = 0, Bar("checking", len(s.examples))
    for ex in s.examples:
        got = translate(model, V, ex["en"])
        bar.step(ex["en"][:40])
        same += got == ex["out"]
        bar.say(("ok   " if got == ex["out"] else "DIFF ") + ex["en"] + ("" if got == ex["out"] else
              f"\n     want: {ex['out']}\n     net:  {got}\n     gloss: {translate(model, V, ex['en'], True)}"))
    bar.close()
    print(f"{same}/{len(s.examples)} examples")
    return 0 if same == len(s.examples) else 1


def cmd_urun(files: list[str]) -> int:
    """Every line through the general compiler (given Urun's spec) and the Urun rule translator; they must agree."""
    sys.path.insert(0, str(HERE.parent / "urun"))
    from grammar import Translator
    from urun import render
    model, V = compile_spec(load("urun"))
    tr = Translator()
    lines: list[str] = []
    for f in files or [str(HERE.parent / "urun/wsp/cases/practice.txt"), str(HERE.parent / "urun/wsp/cases/practice2.txt")]:
        if f.endswith(".json"):
            lines += [c["en"] for c in json.loads(Path(f).read_text())]
        else:
            lines += [x.strip() for x in Path(f).read_text().splitlines() if x.strip()]
    same, bar = 0, Bar("comparing", len(lines))
    for line in lines:
        ref, got = render(tr.translate(line)), translate(model, V, line)
        bar.step(line[:40])
        same += ref == got
        bar.say(("ok   " if ref == got else "DIFF ") + line + ("" if ref == got else f"\n     rule: {ref}\n     net:  {got}"))
    bar.close()
    print(f"{same}/{len(lines)} identical to the Urun rule translator")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=["new", "ask", "translate", "back", "check", "save", "urun", "spec", "pack", "structure", "learn"])
    ap.add_argument("args", nargs="*")
    ap.add_argument("-g", "--gloss", action="store_true")
    ap.add_argument("--explain", action="store_true")
    ap.add_argument("--dry", action="store_true", help="for learn: show the words, write nothing")
    ap.add_argument("--text", default="", help="for ask: list the words this text needs")
    ap.add_argument("--font", type=Path, action="append", default=[], help="for pack: a font file or folder")
    ap.add_argument("--apply", action="store_true", help="for structure: write the switches found into the list")
    a = ap.parse_intermixed_args()
    if a.cmd == "urun":
        return cmd_urun(a.args)
    if not a.args:
        ap.error("name a spec file")
    if a.cmd == "new":
        p = Path(a.args[0])
        if p.exists():
            ap.error(f"{p} exists")
        p.write_text(STARTER.format(name=p.stem.capitalize()), encoding="utf-8")
        print(f"wrote {p}; fill it in, then: conlang.py ask {p}")
        return 0
    if a.cmd == "structure":  # the grammar from the list's [structure] mock-ups (structure.py)
        import structure
        sys.argv = ["structure.py", *a.args] + (["--apply"] if a.apply else [])
        return structure.main()
    if a.cmd == "learn":  # the words a text coins, written into the list under their class
        from learn import learn
        found = learn(Path(a.args[0]), a.text or " ".join(a.args[1:]), a.dry)
        for en, w, sec in found:
            print(f"[{sec}] {en} = {w}")
        print(f"{len(found)} word(s) {'would be ' if a.dry else ''}added to {a.args[0]}" if found else "nothing to coin")
        return 0
    if a.cmd == "structure":  # the grammar from the list's [structure] mock-ups (structure.py)
        import structure
        sys.argv = ["structure.py", *a.args] + (["--apply"] if a.apply else [])
        return structure.main()
    s = load(a.args[0])
    if a.cmd == "ask":
        cmd_ask(s, a.text or " ".join(a.args[1:]))
    elif a.cmd == "check":
        return cmd_check(s, built(a.args[0], "forward", s))
    elif a.cmd == "pack":  # the language in one .conlang file: spec, both translators' weights, font (bundle.py)
        from bundle import load_with_provenance, pack
        s, prov = load_with_provenance(a.args[0])
        out = Path(a.args[1]).with_suffix(".conlang")
        m = pack(s, out, a.font, True, None, prov)
        c = m["checks"]
        print(f"wrote {out} ({out.stat().st_size:,} bytes): examples {c['forward_exact']}/{c['examples']} exact, "
              f"{c['round_trips']}/{c['examples']} round trips")
    elif a.cmd == "spec":
        print(json.dumps(s.to_json(), indent=1, ensure_ascii=False))
    elif a.cmd == "save":
        model, _ = compile_spec(s)
        arrays = weight_arrays(model)
        np.savez_compressed(a.args[1], **arrays)
        print(f"saved {a.args[1]} ({sum(x.size for x in arrays.values()):,} weights, d_model {model.L.d}); "
              f"sha256 {weights_hash(model)}")
    elif a.cmd == "back":  # the other direction, written by the back/ package (imported here: it imports load)
        sys.path.insert(0, str(HERE / "back"))
        from reverse import english
        import mask
        masked = any(mask.is_masked(w) for t in a.args[1:] for w in t.split())
        if masked:  # the unknown root joins the language so a hidden root still reads, and the forward net checks
            s = mask.with_placeholder(s)
            fwd, FV = compile_spec(s)
        model, V = built("" if masked else a.args[0], "back", s)
        for t in a.args[1:]:
            if any(mask.is_masked(w) for w in t.split()):
                print(mask.report(mask.partial(english, model, V, t, lambda e: translate(fwd, FV, e))))
            else:
                print(english(model, V, t))
    elif a.cmd == "translate":
        model, V = built(a.args[0], "forward", s)
        for t in a.args[1:]:
            if a.explain:
                print("\n".join(explain(model, V, t)))
            print(translate(model, V, t))
            if a.gloss:
                print(translate(model, V, t, True))
    return 0


if __name__ == "__main__":
    sys.exit(main())
