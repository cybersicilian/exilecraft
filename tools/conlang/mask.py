"""Partial readings: conlang text with parts of words masked, back into English.

`_` stands for one unknown letter and `*` for any number of them (`…` too): "th_sa zesh*" asks what a word could be
when only some of its letters are known (a worn inscription, a half-heard name, a word you are still deciding). Each
masked word is matched against every root and ending of the language, spelled by the language's own speller, so a
reading can never disagree with the forward direction. What every reading shares is pinned (the root, the case, the
tense...), the rest is listed; the likeliest few are run through the back network into English. A `*` may also hide
a root the lexicon lacks: it reads as `___`, with whatever endings the visible letters show ("*sha" is ___-LOC).

Reads the back package (analyse.py, reverse.py) without changing it."""
from __future__ import annotations

import dataclasses
import itertools
import re
import sys
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE / "back")]
from analyse import WORD, Reader, _combos, _cost, _misfit, _spell  # noqa: E402
from spec import Spec  # noqa: E402

ONE, ANY = "_", "*"
UNKNOWN = "___"            # how a root the mask hides (and the lexicon lacks) is shown
NONCE = "wug"              # its English inside the networks, a word no lexicon has, so English endings still show
PLACEHOLDER = "qxqz"       # the root that stands for it inside the language (never a real word: checked)
FEATURES = ("neg", "pl", "deriv", "tense", "case", "definite", "gender", "agree", "person")  # analyse.py's combo
MASKED = re.compile(r"[^\s.,;:!?]*[_*…][^\s.,;:!?]*")


def is_masked(word: str) -> bool:
    return any(c in word for c in "_*…")


def glob(word: str) -> str:
    """A masked word in the matcher's notation: `?` one letter, `*` any, lower case."""
    return word.lower().replace("…", ANY).replace(ONE, "?")


@lru_cache(maxsize=1 << 16)
def meet(a: str, b: str) -> bool:
    """Whether two globs (`?` one letter, `*` any run) can spell the same word."""
    if not a or not b:
        rest = a or b
        return all(c == "*" for c in rest)
    if a[0] == "*" and (meet(a[1:], b) or (b[0] != "*" and meet(a, b[1:]))):
        return True
    if b[0] == "*" and (meet(a, b[1:]) or (a[0] != "*" and meet(a[1:], b))):
        return True
    return a[0] != "*" and b[0] != "*" and (a[0] == b[0] or "?" in (a[0], b[0])) and meet(a[1:], b[1:])


@dataclass(frozen=True)
class Reading:
    root: str                     # a root of the language, or PLACEHOLDER
    combo: tuple                  # FEATURES, in analyse.py's order
    word: str                     # the word it spells (with no particles)
    english: str                  # the root's English ("king", "build/building"), or ___
    rank: tuple

    def gloss(self) -> str:
        f = dict(zip(FEATURES, self.combo))
        person = f.get("person", "none")
        tags = [t for on, t in ((f["neg"], "NEG"), (f["agree"], f["gender"].upper()), (f["pl"], "PL"),
                                (f["deriv"] != "none", f["deriv"].upper()), (f["tense"] != "none", f["tense"].upper()),
                                (person != "none", person.upper()), (f["definite"] != "none", f["definite"].upper()),
                                (f["case"] != "none", f["case"].upper())) if on]
        return "-".join([self.english] + tags)


def _frame(s: Spec, combo: tuple) -> list[tuple[str, str]]:
    """What a combo puts around a root, for consonant- and vowel-final roots: (before, after)."""
    out = []
    for stem in ("\u0002", "\u0002a"):
        w = _spell(s, stem, combo)
        pre, post = w.split(stem.lower(), 1) if stem.lower() in w else ("", "")
        out.append((pre, ("a" if stem.endswith("a") else "") + post))  # the vowel frame keeps the root's last letter
    return out


def readings(r: Reader, word: str, particles: tuple[str, ...] = ()) -> list[Reading]:
    """Every (root, endings) of the language that spells the masked word with exactly these particles, likeliest
    first: known roots by fewest endings, then roots the mask hides. A mask of fewer than two letters reads only as
    an unknown word (anything would fit)."""
    s, g = r.spec, glob(word)
    letters = sum(c.isalpha() for c in g)
    want = tuple(sorted(particles))
    combos = []
    for combo in _combos(s):
        if _spell(s, "\u0002", combo, True)[1] != want:
            continue
        frames = [f for f in _frame(s, combo) if meet(g, f[0] + "?*" + f[1])]
        if frames:
            combos.append((combo, frames))
    out: list[Reading] = []
    if letters >= 2:
        by_pre: dict[str, list[str]] = {}
        for combo, frames in combos:
            for pre, _ in frames:
                if pre not in by_pre:
                    by_pre[pre] = [root for root in r.roots if meet(g, pre + root + "*")]
        rx = re.compile("".join({"?": ".", "*": ".*"}.get(c, re.escape(c)) for c in g))
        for combo, frames in combos:
            for root in sorted({x for pre, _ in frames for x in by_pre[pre]}):
                if rx.fullmatch(_spell(s, root, combo)):
                    eng = "/".join(dict.fromkeys(r.roots[root].values()))
                    out.append(Reading(root, combo, _spell(s, root, combo), eng,
                                       (0, _cost(combo) + 2 * _misfit(r.roots[root], combo), -len(root), root)))
    if ANY in g:
        for combo, frames in combos:
            vowel = _frame(s, combo)[1]  # its "after" starts with the root's own last letter
            told = max(len(pre) + len(post) - ((pre, post) == vowel) for pre, post in frames)  # letters the endings spell
            over = told > letters  # endings the visible letters don't show
            out.append(Reading(PLACEHOLDER, combo, _spell(s, PLACEHOLDER, combo), UNKNOWN,
                               (1, over, -told if not over else told, _cost(combo), "")))
    out.sort(key=lambda x: x.rank)
    seen: set[tuple[str, str]] = set()  # an ending the language leaves unsaid spells nothing: keep the plainest
    return [x for x in out if (x.root, x.word) not in seen and not seen.add((x.root, x.word))]


def pinned(rs: list[Reading]) -> dict[str, str]:
    """What every reading agrees on: the root's English and each ending; '?' where they differ."""
    if not rs:
        return {}
    first = rs[0]
    out = {"root": first.english if all(x.english == first.english for x in rs) else "?"}
    for i, f in enumerate(FEATURES):
        vals = {x.combo[i] for x in rs}
        out[f] = str(next(iter(vals))) if len(vals) == 1 else "?"
    return out


def with_placeholder(s: Spec) -> Spec:
    """The spec with the unknown root added as a noun, verb and adjective, so the back network can read it."""
    if PLACEHOLDER in s.all_words() or any(NONCE in sec for sec in s.lexicon.values()):
        raise ValueError(f"{PLACEHOLDER!r} or {NONCE!r} is already a word of {s.name}")
    lex = {k: dict(v) for k, v in s.lexicon.items()}
    for sec in ("nouns", "verbs", "adjectives"):
        lex.setdefault(sec, {})[NONCE] = PLACEHOLDER
    return dataclasses.replace(s, lexicon=lex, coined=dict(s.coined))


@dataclass
class Option:
    word: str           # what stands in the line for the masked word
    label: str          # what it was read as: "king", "___-PAST (build, keep, see ...)"
    rank: tuple


def usage(r: Reader) -> dict[tuple, int]:
    """How often each set of endings appears in the language's own example lines: the likeliest endings of a masked
    word are the ones the language uses most (Varr puts a person on every verb; Osvtest marks most objects)."""
    out: dict[tuple, int] = {}
    for ex in r.spec.examples:
        for w in WORD.findall(ex.get("out", "")):
            a = r.analyse(w.lower(), ())
            if a:
                out[tuple(a[1:])] = out.get(tuple(a[1:]), 0) + 1
    return out


def options(s: Spec, rs: list[Reading], few: int = 3, used: dict[tuple, int] | None = None) -> list[Option]:
    """What to put in the English lines for one masked word: one option per set of endings, the ones the language
    uses most first, then the fewest endings. A set with a few roots gives each its own line; with more (or a root
    the lexicon lacks) the root stays ___ and the roots are listed."""
    used = used or {}
    groups: dict[tuple, list[Reading]] = {}
    for x in rs:
        groups.setdefault(x.combo, []).append(x)
    out = []
    for combo, xs in groups.items():
        known = [x for x in xs if x.root != PLACEHOLDER]
        fit = min((x.rank[1] for x in known), default=0)
        known = [x for x in known if x.rank[1] == fit]  # roots that can't carry these endings drop out
        tags = Reading(PLACEHOLDER, combo, "", UNKNOWN, ()).gloss()
        if known and len(known) <= few:
            same: dict[str, list[Reading]] = {}  # roots that spell the same word (Urun marut: great or chestnut)
            for x in known:
                same.setdefault(x.word, []).append(x)
            for w, xs_ in same.items():
                label = xs_[0].gloss().replace(xs_[0].english, " or ".join(x.english for x in xs_), 1)
                out.append(Option(w, label, (-used.get(combo, 0),) + xs_[0].rank))
        else:
            names = ", ".join(x.english for x in known[:6]) + (" ..." if len(known) > 6 else "")
            label = tags + (f" (one of {len(known)}: {names})" if known else "")
            out.append(Option(_spell(s, PLACEHOLDER, combo), label, (-used.get(combo, 0),) + min(x.rank for x in xs)))
    out.sort(key=lambda o: o.rank)
    return out


@dataclass
class Partial:
    words: list[tuple[str, list[Reading]]]     # each masked word and its readings
    lines: list[tuple[str, list[str]]]         # English, with the reading chosen for each masked word

    def merged(self) -> str:
        """The English lines as one, the words they disagree on as {a|b}: only when they line up word for word."""
        toks = [line[2:].split() for line, _ in self.lines if line.startswith("=")] or \
            [line[2:].split() for line, _ in self.lines]
        if len(toks) < 2 or len({len(t) for t in toks}) != 1:
            return ""
        return " ".join(c[0] if len(set(c)) == 1 else "{" + "|".join(dict.fromkeys(c)) + "}" for c in zip(*toks))


def particles_near(r: Reader, raw: list[str], k: int) -> tuple[str, ...]:
    """The particles that fold onto word k, as analyse.py folds them: `x+` words just before, `+x` words after."""
    q = (r.spec.g["question"].get("word") or "").lower()
    part = lambda w: w.lower() in r.particles and w.lower() not in r.roots and w.lower() != q  # noqa: E731
    out = []
    j = k - 1
    while j >= 0 and part(raw[j]) and r.particles[raw[j].lower()] == "before":
        out.append(raw[j].lower())
        j -= 1
    j = k + 1
    while j < len(raw) and part(raw[j]) and r.particles[raw[j].lower()] == "after":
        out.append(raw[j].lower())
        j += 1
    return tuple(out)


def partial(english, model, V, text: str, forward=None, top: int = 8, lines: int = 6, tries: int = 12) -> Partial:
    """Reads a masked line: each masked word's readings, and English for the likeliest few. `english`, `model`, `V`
    are the back network (reverse.english, and compile_reverse on with_placeholder(spec)). `forward` (English to
    the language, the forward network on the same spec) checks each line: one that translates back to the very
    words it was read from is a reading the language would say, and comes first, marked."""
    r: Reader = V.reader
    toks = re.findall(r"\S+", text)
    masked: list[tuple[int, str, str, list[Reading]]] = []   # (token index, word, trailing punctuation, readings)
    for i, tok in enumerate(toks):
        m = re.fullmatch(r"([^.,;:!?]*[_*…][^.,;:!?]*)([.,;:!?]*)", tok)
        if not m or m.group(1).lower() in r.roots or m.group(1).lower() in r.numbers:
            continue
        raw: list[str] = []
        k = 0
        for j, t in enumerate(toks):
            if j == i:
                k = len(raw)
            raw += ["\0"] if j == i else WORD.findall(t)
        masked.append((i, m.group(1), m.group(2), readings(r, m.group(1), particles_near(r, raw, k))))
    used = usage(r)
    opts = [options(r.spec, rs, used=used)[:top] for _, _, _, rs in masked]
    picks = [list(range(len(o))) or [-1] for o in opts]
    found: dict[str, tuple[bool, list[str]]] = {}   # English -> (said back, readings); a said-back reading wins
    for choice in sorted(itertools.product(*picks), key=lambda c: (sum(c), c))[:tries]:
        line, chosen = list(toks), []
        for (i, word, punct, _), o, c in zip(masked, opts, choice):
            if c < 0:
                chosen.append(f"{word}: no reading")
                continue
            w = o[c].word
            line[i] = (w[0].upper() + w[1:] if word[:1].isupper() else w) + punct
            chosen.append(f"{word} = {o[c].label}")
        said = " ".join(line)
        raw_en = english(model, V, said)
        en = shown(raw_en)
        if not en.strip(" .?!") or found.get(en, (False,))[0]:
            continue
        ok = forward is not None and _same(forward(raw_en), said)
        if ok or en not in found:
            found[en] = (ok, chosen)
    out = sorted(((("= " if ok else "  ") + en, chosen) for en, (ok, chosen) in found.items()),
                 key=lambda x: not x[0].startswith("="))
    return Partial([(w, rs) for _, w, _, rs in masked], out[:lines])


def _same(a: str, b: str) -> bool:
    norm = lambda x: re.sub(r"\s+([.,;:!?])", r"\1", x.strip().lower())  # noqa: E731
    return norm(a) == norm(b)


def shown(english: str) -> str:
    """The nonce word as a blank, its English ending kept: "wugged" -> "___-ed", "wugs" -> "___-s"."""
    return re.sub(rf"\b{NONCE}(?:{NONCE[-1]}(?=[aeiou]))?(\w*)", lambda m: UNKNOWN + ("-" + m.group(1) if m.group(1) else ""),
                  english, flags=re.I)


def report(p: Partial, shown: int = 5) -> str:
    """The partial translation as text: each masked word (what every reading shares, its likeliest readings), then
    the English lines, likeliest first, with what each masked word was read as."""
    lines = []
    for word, rs in p.words:
        if not rs:
            lines.append(f"{word}: nothing in the language spells it")
            continue
        pin = pinned(rs)
        known = [f"{k} {v}" for k, v in pin.items() if v not in ("?", "none", "False") and k != "root"]
        lines.append(f"{word}: {len(rs)} reading{'s' * (len(rs) != 1)}"
                     + (f"; always {pin['root']}" if pin["root"] not in ("?", UNKNOWN) else "")
                     + (f"; always {', '.join(known)}" if known else ""))
        lines += [f"  {x.word:16s} {x.gloss()}" for x in rs[:shown]]
        if len(rs) > shown:
            lines.append(f"  ... {len(rs) - shown} more")
    m = p.merged()
    if m:
        lines.append("English: " + m)
    for en, chosen in p.lines:
        lines.append(f"{en}    [{'; '.join(chosen)}]")
    if any(en.startswith("=") for en, _ in p.lines):
        lines.append("(= translates back to the same words: a reading the language would say)")
    return "\n".join(lines)
