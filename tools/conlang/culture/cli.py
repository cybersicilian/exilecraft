"""The culture lane's tool, until conlang.py's translate --register and back take the hook (docs/conlang-culture.md).

  python3 tools/conlang/culture/cli.py show FILE                       classes, levels, address, sayings
  python3 tools/conlang/culture/cli.py generate FILE [--write]         what the seeds make (--write: into the list)
  python3 tools/conlang/culture/cli.py translate FILE --register SPEAKER:LISTENER TEXT... [-g]   (--register all: every pair)
  python3 tools/conlang/culture/cli.py back FILE TEXT...               English, the level, and any saying's meaning
  python3 tools/conlang/culture/cli.py check FILE                      problems, levels, every saying both ways
"""
from __future__ import annotations

import argparse
import os
import sys
from pathlib import Path

os.environ.setdefault("CONLANG_QUIET", "1")
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from culture import Tongue, render, split  # noqa: E402


def show(t: Tongue) -> None:
    c = t.culture
    mark = lambda x: " *" if x.generated else ""  # noqa: E731
    print(f"{t.spec.name}: seeds " + "; ".join(f"{k} {', '.join(v)}" for k, v in c.seeds.items()) or "none")
    print("classes: " + ", ".join(f"{k.name} {k.rank}" for k in sorted(c.classes, key=lambda k: -k.rank)))
    for lv in c.levels:
        rules = [f"{k} {v}" for k, v in {**lv.pronouns, **lv.words}.items()]
        rules += [f"{r} {getattr(lv, r)}" for r in ("verb", "honorific", "humble", "particle") if getattr(lv, r)]
        print(f"  {lv.name:10s} {lv.when:9s} " + ", ".join(rules + (["vocative"] if lv.vocative else [])) + mark(lv))
    for a in c.address:
        print(f"  {a.key:18s} {a.native}  ({a.literal}{'; ' + a.meaning if a.meaning else ''}){mark(a)}")
    for s in c.sayings:
        print(f"  [{s.kind}] {s.native}\n      '{s.literal}': {s.meaning}  ({', '.join(s.classes)}){mark(s)}")
    print("(* generated)" if any(x.generated for x in [*c.levels, *c.address, *c.sayings]) else "")


def check(t: Tongue) -> int:
    from culture import lint
    c, bad = t.culture, lint(t.authored)
    bad += [p for p in lint(c) if p not in bad and "not listed" not in p]
    for s in c.sayings:
        out, _ = t.say(s.english[0] if s.english else s.literal)
        back = t.read(s.native)
        net = t.plain(s.literal)
        ok = out == s.native and back.get("meaning") == s.meaning
        print(f"{'ok ' if ok else 'BAD'} [{s.kind}] {s.native}  <-> '{s.literal}': {s.meaning}")
        if not ok:
            bad.append(f"{s.native!r} does not round-trip")
        if net != s.native:
            print(f"     (the network says '{net}' for the literal{'' if not s.generated else ': regenerate'})")
            if s.generated:
                bad.append(f"{s.native!r}: generated text differs from the network")
    for p in bad:
        print("problem:", p)
    print(f"{len(c.classes)} classes, {len(c.levels)} levels, {len(c.sayings)} sayings, {len(bad)} problems")
    return 1 if bad else 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=["show", "generate", "translate", "back", "check"])
    ap.add_argument("file")
    ap.add_argument("text", nargs="*")
    ap.add_argument("--register", default="", help="SPEAKER:LISTENER class names, or 'all'")
    ap.add_argument("-g", "--gloss", action="store_true")
    ap.add_argument("--write", action="store_true")
    a = ap.parse_args()
    t = Tongue.load(a.file)
    if a.cmd == "show":
        show(t)
    elif a.cmd == "check":
        return check(t)
    elif a.cmd == "generate":
        text = render(t.culture)
        if a.write:
            rest, _ = split(Path(a.file).read_text(encoding="utf-8"))
            Path(a.file).write_text(rest.rstrip("\n") + "\n" + text, encoding="utf-8")
            print(f"wrote {len(t.culture.sayings)} sayings into {a.file}")
        else:
            print(text, end="")
    elif a.cmd == "translate":
        pairs = [tuple(a.register.split(":", 1))] if ":" in a.register else [("", "")]
        if a.register == "all":
            ks = sorted(t.culture.classes, key=lambda k: -k.rank)
            pairs = [(x.name, y.name) for x in ks for y in ks]
        for line in a.text:
            for sp, li in pairs:
                out, lvl = t.say(line, sp, li)
                head = f"{sp} -> {li} ({lvl}): " if sp else ""
                print(head + out + (f"\n    {t.say(line, sp, li, True)[0]}" if a.gloss else ""))
    elif a.cmd == "back":
        for line in a.text:
            r = t.read(line)
            if "saying" in r:
                print(f"{line}\n    {r['saying']}: '{r['literal']}', meaning {r['meaning']} (said by "
                      f"{', '.join(r['classes'])})")
            else:
                print(f"{line}\n    {r['english']}" + (f"   [{r['level']}" + (f": {'; '.join(r['marks'])}" if r['marks'] else '') + ']'
                                                         if r["level"] else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
