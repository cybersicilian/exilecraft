#!/usr/bin/env python3
"""Dialects: a language built on another, changed by a few lines and taught by samples.

A dialect is a vocabulary list whose header names its base:

  # name: Hill Tazhri
  # dialect_of: tazhri.conlang     a .conlang file, or any spec the compiler reads (a list, .json, "urun")
  # shift: ^r > l                  a sound change (regex) on every word it inherits; as many as you like, in order
  # order: SVOX                    any grammar line: replaces the base's
  [nouns]
  oak = tirrak                     its own words: replace or add to the base's, as written (never shifted)
  [structure]
  The king built the hall. => king built hall          mock-ups of word order (structure.py), searched from the
  [examples]                                           base's grammar
  The king built the hall. => Lhun ta mak dovren.      samples: what the dialect says

Resolving it, in this order, each step recorded in the provenance a .conlang bundle stores:

  1. base       the base's resolved spec (a dialect of a dialect works: the base resolves first)
  2. shifts     every inherited word respelled: lexicon, names, coined words
  3. header     the dialect's grammar lines replace the base's
  4. words      the dialect's own word lists replace or add to the base's
  5. structure  its [structure] mock-ups move the grammar switches (structure.py's search)
  6. samples    where an [examples] line still differs from the network's output word by word, the root that spells
                the sample's word with the same endings replaces the inherited or coined one ("hall = dovren, was
                dovar"). A word the dialect's own list gives is never replaced: the clash is reported.

What no step explains is reported, not guessed.

  python3 tools/conlang/dialect.py examples/hill-tazhri.txt          what each step did
  python3 tools/conlang/bundle.py pack examples/hill-tazhri.txt hill-tazhri.conlang
"""
from __future__ import annotations

import copy
import hashlib
import json
import re
import sys
from dataclasses import asdict, dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent
for _p in (HERE / "adapters", HERE / "back", HERE):
    if str(_p) not in sys.path:
        sys.path.insert(0, str(_p))
from spec import Spec, _header  # noqa: E402
from translator import compile_spec, run  # noqa: E402

WORDISH = re.compile(r"[^\W\d_]+(?:['-][^\W\d_]+)*", re.UNICODE)
OWN_KEYS = ("dialect_of", "shift")  # read here, not by spec.py ("# base:" is the number base)


@dataclass
class Source:
    path: Path
    text: str                                                 # what Spec.from_list reads
    base: str = ""
    shifts: list[tuple[str, str]] = field(default_factory=list)
    header: list[tuple[str, str]] = field(default_factory=list)
    structure: list[tuple[str, str]] = field(default_factory=list)


def read(path: Path) -> Source:
    src, keep, section = Source(path, ""), [], ""
    for line in path.read_text(encoding="utf-8").splitlines():
        s = line.strip()
        sec = re.match(r"\[(\w+)\]$", s)
        m = re.match(r"#\s*([\w.]+)\s*:\s*(.*)$", s)
        if sec:
            section = sec.group(1).lower()
        if section == "structure":
            if "=>" in s and not s.startswith("#"):
                en, mock = s.split("=>", 1)
                src.structure.append((en.strip(), mock.strip()))
            continue
        if m and m.group(1).lower() in OWN_KEYS:
            if m.group(1).lower() == "dialect_of":
                src.base = m.group(2).strip()
            else:
                a, _, b = m.group(2).partition(">")
                src.shifts.append((a.strip(), b.strip()))
            continue
        if m and m.group(1).lower() != "name":
            src.header.append((m.group(1).lower(), m.group(2).split("(")[0].strip()))
        keep.append(line)
    src.text = "\n".join(keep) + "\n"
    return src


def base_path(ref: str, near: Path) -> str:
    """A base named in a list: beside the list, else in tools/conlang or its examples, else as given."""
    if ref == "urun":
        return ref
    for cand in (near.parent / ref, HERE / ref, HERE / "examples" / ref, Path(ref)):
        if cand.exists():
            return str(cand)
    raise FileNotFoundError(f"dialect_of: {ref} not found beside {near.name} or in tools/conlang")


def shift(word: str, shifts: list[tuple[str, str]]) -> str:
    for a, b in shifts:
        word = re.sub(a, b, word)
    return word


def resolve(path: Path | str) -> tuple[Spec, dict]:
    """A dialect list to its resolved spec and the record of how (bundle.py stores it as provenance.json)."""
    path = Path(path)
    src = read(path)
    own = Spec.from_list(src.text, path.stem)
    prov: dict = {"kind": "dialect", "source": path.name, "shifts": [list(x) for x in src.shifts],
                  "header": [list(x) for x in src.header], "own_words": {k: dict(v) for k, v in own.lexicon.items() if v}}
    if not src.base:
        raise ValueError(f"{path.name} has no '# dialect_of:' line")
    bp = base_path(src.base, path)
    base, base_prov = _load_base(bp)
    prov["base"] = {"name": base.name, "path": src.base, "provenance": base_prov}
    if bp.endswith(".conlang"):
        prov["base"]["sha256"] = hashlib.sha256(Path(bp).read_bytes()).hexdigest()
    g = copy.deepcopy(base.g)
    for key, val in src.header:
        _header(g, key, val)
    lex = {sec: {en: shift(w, src.shifts) for en, w in ws.items()} for sec, ws in base.lexicon.items()}
    for sec, ws in own.lexicon.items():
        lex.setdefault(sec, {}).update(ws)
    names = {en: shift(w, src.shifts) for en, w in base.names.items()} | own.names
    coined = {en: shift(w, src.shifts) for en, w in base.coined.items()}
    s = Spec(own.name, g, lex, base.sounds, names, coined, own.examples, base.seed, base.genders | own.genders)
    if src.structure:
        s = _structure(s, src.structure, prov)
    if s.examples:
        s = learn(s, own, prov)
    return s, prov


def _load_base(bp: str) -> tuple[Spec, dict | None]:
    """The base's resolved spec and, when it has one, its own provenance (so a chain of dialects stays readable)."""
    import bundle
    if bp.endswith(".conlang"):
        b = bundle.Bundle.open(Path(bp))
        prov = b.spec.extra.get("dialect")
        return b.spec, prov if isinstance(prov, dict) else None
    if bp.endswith(".txt") and read(Path(bp)).base:
        return resolve(bp)
    return bundle.load_spec(bp), None


def _structure(s: Spec, rows: list[tuple[str, str]], prov: dict) -> Spec:
    try:
        import structure
    except ImportError:
        prov["structure"] = {"skipped": "structure.py is not here"}
        return s
    best, res, said = structure.search(s, [structure.Mock(en, mk) for en, mk in rows])
    prov["structure"] = {"matched": res.exact, "of": len(rows), "lines": structure.header_lines(best, said),
                         "odd": [r for r in structure.report(res) if r.startswith("ODD")]}
    return best


@dataclass
class Learned:
    lemma: str
    section: str                       # a lexicon section, or "coined"
    old: str
    new: str
    sample: str


def learn(s: Spec, own: Spec, prov: dict, rounds: int = 3) -> Spec:
    """Step 6: words from the samples the network still gets wrong."""
    from analyse import Reader
    learned = prov.setdefault("learned", [])
    for _ in range(rounds):
        model, V = compile_spec(s)
        reader = Reader.build(s)
        found: dict[tuple[str, str], Learned] = {}
        prov["unexplained"] = []
        for ex in s.examples:
            pairs = [(w, gl) for w, gl in run(model, V, ex["en"]) if WORDISH.fullmatch(w)]
            want = WORDISH.findall(ex["out"])
            if [w.lower() for w, _ in pairs] == [w.lower() for w in want]:
                continue
            if len(pairs) != len(want):
                prov["unexplained"].append({"en": ex["en"], "sample": ex["out"], "why": "a different number of words",
                                            "net": " ".join(w for w, _ in pairs)})
                continue
            for (got, gloss), new in zip(pairs, want):
                if got.lower() != new.lower():
                    r = _one(s, own, reader, got.lower(), gloss, new.lower(), ex["out"])
                    if isinstance(r, Learned):
                        found.setdefault((r.section, r.lemma), r)
                    else:
                        prov["unexplained"].append({"en": ex["en"], "sample": ex["out"], "word": new, "why": r})
        if not found:
            break
        lex, coined = copy.deepcopy(s.lexicon), dict(s.coined)
        for r in found.values():
            (coined if r.section == "coined" else lex[r.section])[r.lemma] = r.new
            learned.append(asdict(r))
        s = Spec(s.name, s.grammar, lex, s.sounds, s.names, coined, s.examples, s.seed, s.genders)
    return s


def _one(s: Spec, own: Spec, reader, got: str, gloss: str, new: str, sample: str) -> Learned | str:
    from analyse import _spell
    lemma = next((p.strip("<>").lower() for p in gloss.split("-") if p and not p.isupper()), "")
    if not lemma:
        return f"'{got}' is a particle ({gloss}): say the affix in a grammar line"
    a = reader.analyse(got)
    if not a:
        return f"'{got}' doesn't read back into a root"
    combo, old = tuple(a[1:]), a[0][0]
    section = next((sec for sec, ws in s.lexicon.items() if ws.get(lemma, "").lower().split()[:1] == [old]),
                   "coined" if s.coined.get(lemma, "").lower() == old else "")
    if not section:
        return f"'{got}' ({lemma}) is no single word in the list"
    if section != "coined" and own.lexicon.get(section, {}).get(lemma):
        return f"the list gives {lemma} = {own.lexicon[section][lemma]}, but the sample says '{new}'"
    roots = {new[i:j] for i in range(len(new)) for j in range(i + 1, len(new) + 1)}
    fits = [r for r in roots if _spell(s, r, combo) == new]
    if not fits:
        return f"no root spells '{new}' with the endings '{got}' has ({gloss})"
    return Learned(lemma, section, old, min(fits, key=lambda r: (_distance(r, old), -len(r), r)), sample)


def _distance(a: str, b: str) -> int:
    row = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        prev, row[0] = row[0], i
        for j, y in enumerate(b, 1):
            prev, row[j] = row[j], min(row[j] + 1, row[j - 1] + 1, prev + (x != y))
    return row[-1]


def describe(prov: dict) -> list[str]:
    b = prov["base"]
    out = [f"dialect of {b['name']} ({b['path']}" + (f", sha256 {b['sha256'][:12]}…)" if b.get("sha256") else ")")]
    out += [f"shift: {a} > {z}" for a, z in prov["shifts"]]
    out += [f"# {k}: {v}" for k, v in prov["header"]]
    out += [f"own word: {en} = {w}" for ws in prov["own_words"].values() for en, w in ws.items()]
    st = prov.get("structure")
    if st and "matched" in st:
        out.append(f"structure: {st['matched']}/{st['of']} mock-ups match" +
                   "".join(f"\n  # {k}: {v}" for k, v in st["lines"].items()))
        out += [f"  {x}" for x in st["odd"]]
    out += [f"learned from a sample: {x['lemma']} = {x['new']} (was {x['old']})" for x in prov.get("learned", [])]
    out += [f"unexplained: {x['sample']}: {x['why']}" for x in prov.get("unexplained", [])]
    return out


if __name__ == "__main__":
    for arg in [x for x in sys.argv[1:] if not x.startswith("--")]:
        spec, record = resolve(Path(arg))
        print(f"{spec.name}\n  " + "\n  ".join(describe(record)))
        if "--json" in sys.argv:
            print(json.dumps(record, indent=1, ensure_ascii=False))
