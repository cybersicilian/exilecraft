#!/usr/bin/env python3
"""Fantasy languages, one command for everything: a vocabulary list and a few grammar lines become a spec, and the
spec is compiled into transformers whose every weight is written by hand (weight-space programming, no training).

Make and change a language
  conlang.py new brennic.txt [--order SOVX] [--adposition post]   a starter list to fill in
  conlang.py ask brennic.txt [--text "..."]                        the words and grammar it still lacks
  conlang.py edit brennic.txt "oak = dru (noun)" "# order: SOVX"   set words, switches, examples [--drop oak]
  conlang.py learn brennic.txt "text"                              write the words a text coins into the list
  conlang.py structure brennic.txt [--apply]                       the grammar from [structure] mock-ups
  conlang.py dialect hill.txt [--json]                             how a dialect resolves against its base
  conlang.py unpack brennic.conlang brennic.txt                    a bundle (or any spec) back to a list
  conlang.py studio [--port 8765]                                  all of the above in a page (studio/)

Use it
  conlang.py translate brennic.txt "The king built the hall."      [-g gloss, --explain]
  conlang.py back brennic.txt "Rex struo hall."                    back into English (masked: _ a letter, * any)
  conlang.py check brennic.txt                                     the list's [examples] against the network

Ship it
  conlang.py pack brennic.txt brennic.conlang [--check LINES]      the language in one file (bundle.py)
  conlang.py verify brennic.conlang                                hashes, rebuilt sections, checks
  conlang.py info brennic.conlang                                  what is in it
  conlang.py save brennic.txt out.npz                              the forward weights alone, with their sha256
  conlang.py spec brennic.txt                                      the spec as JSON
  conlang.py urun [FILE ...]                                       parity with the Urun rule translator

A spec may be a .txt vocabulary list, a .csv (english,word,pos), a .json spec or a .conlang bundle (whose stored
weights translate, back and check then run); "urun" names Urun's tongue file."""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
for _p in (HERE / "adapters", HERE / "back", HERE):
    if str(_p) not in sys.path:
        sys.path.insert(0, str(_p))
from spec import Spec, needs  # noqa: E402
from progress import Bar  # noqa: E402
from translator import compile_spec, explain, translate, weight_arrays, weights_hash  # noqa: E402
import sections  # noqa: E402

STARTER = """# name: {name}
# order: SVOX          (S subject, V verb, O object, X places/adverbs, in the order your language says them)
# np: det owner num adj N of      (where each part of a noun phrase goes: all six, once each)
# adposition: pre      (pre, as English "in the hall", or post, "the hall in")
# case_on: phrase_end  (case ending on the phrase's last word, or head: on the noun)
# verb_group: mod cop V    (modal, copula marker and verb, in order)
# plural: -en          (-x suffix, x- prefix, +x particle after, x+ particle before; leave a line out for none)
# past: -ed
# future: -or
# negative: na-
# case.acc: -t         (add a case per line; then point roles and prepositions at them)
# role.object: acc
# copula.past: was
# copula.future: wil
# modal.can: mag
# modal.must: mos
# question: ka end
# base: 10
# digits: _ un do tre kar pen sez sep ok nov
[nouns]
king = rex
hall = hal
[verbs]
build = struo
[adjectives]
old = vet
[prepositions]
in = ina
[examples]
The king built the hall. => Rex struoed halt.
"""


def load(arg: str) -> Spec:
    """Any spec: a list (a dialect resolved against its base), .csv, .json, .conlang bundle, or "urun"."""
    from bundle import load_spec
    return load_spec(arg)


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
    from sections.translator import network
    return network(s, which)


def cmd_check(s: Spec, net=None) -> int:
    from reverse import english
    from sections.translator import network, same_english
    model, V = net or compile_spec(s)
    rev, RV = network(s, "back")
    same = back = 0
    bar = Bar("checking", len(s.examples))
    for ex in s.examples:
        got = translate(model, V, ex["en"])
        bar.step(ex["en"][:40])
        same += got == ex["out"]
        said = english(rev, RV, got)
        back += same_english(said, ex["en"])
        bar.say(("ok   " if got == ex["out"] else "DIFF ") + ex["en"] + ("" if got == ex["out"] else
              f"\n     want: {ex['out']}\n     net:  {got}\n     gloss: {translate(model, V, ex['en'], True)}")
                + ("" if same_english(said, ex["en"]) else f"\n     back: {said}"))
    bar.close()
    print(f"{same}/{len(s.examples)} examples")
    print(f"{back}/{len(s.examples)} back to English")
    return 0 if same == len(s.examples) else 1  # the back count is reported, not (yet) required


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


VERBS = ["new", "ask", "edit", "learn", "structure", "dialect", "unpack", "studio", "translate", "back", "check",
         "pack", "verify", "info", "save", "spec", "urun"]


def cmd_new(p: Path, a) -> int:
    if p.exists():
        raise SystemExit(f"{p} exists")
    text = STARTER.format(name=p.stem.capitalize())
    sets = [f"# {k}: {v}" for k, v in (("order", a.order), ("adposition", a.adposition)) if v]
    p.write_text(text, encoding="utf-8")
    if sets:
        from edit import apply
        apply(p, sets)
    print(f"wrote {p}; fill it in, then: conlang.py ask {p}")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=VERBS)
    ap.add_argument("args", nargs="*")
    ap.add_argument("-g", "--gloss", action="store_true")
    ap.add_argument("--explain", action="store_true")
    ap.add_argument("--dry", action="store_true", help="for learn: show the words, write nothing")
    ap.add_argument("--text", default="", help="for ask and learn: the text")
    ap.add_argument("--apply", action="store_true", help="for structure: write the switches found into the list")
    ap.add_argument("--drop", action="append", default=[], help="for edit: a word or '# key' to remove (repeatable)")
    ap.add_argument("--in", dest="section", default="", help="for edit: the class (nouns, ...) or structure")
    ap.add_argument("--order", default="", help="for new: word order, e.g. SOVX")
    ap.add_argument("--adposition", default="", help="for new: pre or post")
    ap.add_argument("--check", type=Path, action="append", default=[],
                    help="for pack: more English lines to round-trip (text, or a fixtures .json; repeatable)")
    ap.add_argument("--no-check", action="store_true", help="for pack: skip scoring the examples")
    ap.add_argument("--json", action="store_true", help="for dialect: the whole record")
    ap.add_argument("--port", type=int, default=8765, help="for studio")
    ap.add_argument("--script", action="store_true",
                    help="translate: also print the line in the language's script; back: the text is in the script")
    ap.add_argument("--png", type=Path, default=None, help="for translate: draw the line in the script to this PNG")
    ap.add_argument("--speaker", default="", help="for translate: who speaks (a class in the culture), for the register")
    ap.add_argument("--listener", default="", help="for translate: who is spoken to")
    a = ap.parse_intermixed_args()
    if a.cmd == "urun":
        return cmd_urun(a.args)
    if a.cmd == "studio":
        from studio.server import serve
        return serve(a.port, [Path(x) for x in a.args])
    if not a.args:
        ap.error("name a spec file")
    if a.cmd == "new":
        return cmd_new(Path(a.args[0]), a)
    if a.cmd == "edit":
        from edit import apply
        s = apply(Path(a.args[0]), a.args[1:], a.drop, a.section)
        print(f"{a.args[0]}: {s.name}, {sum(len(v) for v in s.lexicon.values())} words")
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
    if a.cmd == "dialect":
        import dialect
        for arg in a.args:
            s, record = dialect.resolve(Path(arg))
            print(f"{s.name}\n  " + "\n  ".join(dialect.describe(record)))
            if a.json:
                print(json.dumps(record, indent=1, ensure_ascii=False))
        return 0
    if a.cmd in ("verify", "info"):
        import bundle
        b = bundle.Bundle.open(Path(a.args[0]))
        if a.cmd == "info":
            print(bundle.info(b))
            return 0
        report = b.verify()
        print("\n".join(report))
        return 1 if b.failures(report) else 0
    s = load(a.args[0])
    if a.cmd == "ask":
        cmd_ask(s, a.text or " ".join(a.args[1:]))
    elif a.cmd == "check":
        return cmd_check(s, built(a.args[0], "forward", s))
    elif a.cmd == "pack":  # the language in one .conlang file, its sections (bundle.py)
        import bundle
        out = Path(a.args[1]) if len(a.args) > 1 else Path(a.args[0]).with_suffix(".conlang")
        out = out if out.suffix == ".conlang" else out.with_suffix(".conlang")
        m = bundle.pack(s, out, bundle.read_lines(a.check), not a.no_check)
        print(f"wrote {out} ({out.stat().st_size:,} bytes): {', '.join(m['sections'])}")
        for kind, sc in m["scores"].items():
            print(f"  {kind}: " + ", ".join(f"{k} {v}" for k, v in sc.items()))
    elif a.cmd == "unpack":
        out = Path(a.args[1]) if len(a.args) > 1 else Path(a.args[0]).with_suffix(".txt")
        if out.exists() and out.resolve() != Path(a.args[0]).resolve():
            ap.error(f"{out} exists")
        out.write_text(s.to_list(), encoding="utf-8")
        print(f"wrote {out}")
    elif a.cmd == "spec":
        print(json.dumps(s.to_json(), indent=1, ensure_ascii=False))
    elif a.cmd == "save":
        model, _ = compile_spec(s)
        arrays = weight_arrays(model)
        np.savez_compressed(a.args[1], **arrays)
        print(f"saved {a.args[1]} ({sum(x.size for x in arrays.values()):,} weights, d_model {model.L.d}); "
              f"sha256 {weights_hash(model)}")
    elif a.cmd == "back":  # the other direction, written by the back/ package (imported here: it imports load)
        from reverse import english
        import mask
        masked = any(mask.is_masked(w) for t in a.args[1:] for w in t.split())
        if masked:  # the unknown root joins the language so a hidden root still reads, and the forward net checks
            s = mask.with_placeholder(s)
            s.extra = {k: v for k, v in s.extra.items() if k != "translator"}  # the stored weights lack the root
            fwd, FV = compile_spec(s)
        model, V = built(a.args[0], "back", s)
        written = sections.get("script")
        for t in a.args[1:]:
            if written and (a.script or written.module.looks_written(s, t)):  # glyphs read back to letters first
                t = written.module.read(s, t)
            if any(mask.is_masked(w) for w in t.split()):
                print(mask.report(mask.partial(english, model, V, t, lambda e: translate(fwd, FV, e))))
            elif "culture" in s.extra:  # the culture reads sayings and says which register the line is in
                import speak
                en, level = speak.read(s, t)
                print(en + (f"   (register: {level})" if level else ""))
            else:
                print(english(model, V, t))
    elif a.cmd == "translate":
        model, V = built(a.args[0], "forward", s)
        for t in a.args[1:]:
            if a.explain:
                print("\n".join(explain(model, V, t)))
            if a.speaker or a.listener:  # the register the culture picks for this pair (speak.py)
                import speak
                out, level = speak.say(s, t, a.speaker, a.listener)
                print(out + (f"   (register: {level})" if level else ""))
                if a.gloss:
                    print(speak.say(s, t, a.speaker, a.listener, True)[0])
            else:
                out = translate(model, V, t)
                print(out)
                if a.gloss:
                    print(translate(model, V, t, True))
            written = sections.get("script") if a.script or a.png else None
            if written:
                print(written.module.spell(s, out))
                if a.png:
                    print(f"wrote {written.module.png(s, out, a.png)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
