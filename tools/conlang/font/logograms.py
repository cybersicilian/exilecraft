"""Logographic and partly pictographic scripts: a character for a word, built from pictures of what it means.

Two kinds join the phonetic ones (structures.py), and one letter design:

- **logographic** (as Chinese is written): every word of the language is one character. A word that is the plainest
  name for a pictured thing (pictograms.py) is the bare picture: *king* is a crown. Every other word is a compound of
  two pictures in one 16 px square: its meaning (the radical, where that picture sits: left, top, under or around)
  and a second picture, which is either a sound (rebus: the picture of a pictured word that begins like it, as the
  phonetic half of a Chinese character is) or, when no word sounds like it, a second meaning (an ideograph).
  Endings with a sign are written as signs; the rest, and what is not a word of the language (names, borrowings),
  is spelled with the script's phonetic letters, and a word spelled whole by sound stands in a cartouche.
- **logosyllabic** (as Maya, cuneiform or Egyptian are written; the partial kind): pictured words (`pictured`, the
  default: content words near a picture), or the words `# script.logograms:` names, are characters; every other word
  is spelled by sound, and a content word spelled by sound is followed by its determinative, the small unspoken
  picture of its meaning. A name is followed by the name mark.
- the **acrophonic** design (`# script.design: acrophonic`, any phonetic kind; as the alphabet was born): each letter
  is the picture of a word of the language that begins with it.

The phonetic letters are the kind the sounds would choose (`# script.phonetic:` sets it; an abjad becomes an
alphabet, since a script that mixes in pictures must spell every sound it writes). Reading back (reader.py) is
exact: a logogram reads as its word, a determinative and a cartouche as nothing."""
from __future__ import annotations

import math
import sys
from dataclasses import dataclass, field
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "embed"))

from glyphs import Grid, Skel, _r                     # noqa: E402
from pictograms import (BARE, BY_NAME, CATALOGUE, NAME_CLOSE, NAME_MARK, NAME_OPEN, PICTURED, best,  # noqa: E402
                        meanings)
from phonotactics import segments                     # noqa: E402

LOGO_KINDS = ("logographic", "logosyllabic")
CONTENT = ("nouns", "verbs", "adjectives", "adverbs")
MODES = ("all", "content", "pictured")
GRAMMAR_GLOSS = {("copula", "present"): "is", ("copula", "past"): "was", ("copula", "future"): "will",
                 ("question", "word"): "what", ("article", "definite"): "the", ("article", "indefinite"): "a",
                 ("complement", "mark"): "that", ("numbers", "zero"): "zero"}
NUMBERS = ("zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen "
           "sixteen seventeen eighteen nineteen").split()
PLACES = ("ten", "hundred", "thousand", "myriad")


@dataclass(frozen=True)
class Box(Grid):
    """A grid that draws the lattice into a box of w x h pixels: the pieces of a compound, each at its own size."""
    w: int = 5
    h: int = 7

    @property
    def sx(self) -> float:
        return (self.w - 1) / 4

    @property
    def sy(self) -> float:
        return (self.h - 1) / 6

    def _stroke(self, s):
        if len(s) == 1:                      # a dot is one pixel, at any size
            x, y = self.at(*s[0])
            return {(_r(x), _r(y))}
        return super()._stroke(s)


def box(style: str, w: int, h: int) -> Box:
    return Box(16, 1, style if style != "round" or min(w, h) >= 11 else "angular", 0.0, w, h)


def draw(sk: Skel, style: str, w: int, h: int, dx: int = 0, dy: int = 0) -> set:
    return {(x + dx, y + dy) for x, y in box(style, w, h).draw(sk)}


@dataclass
class Entry:
    word: str
    gloss: str
    pos: str


@dataclass
class Logo:
    """What a logographic script adds to its Script: its phonetic kind and how a word is written."""
    phon: str
    mode: str
    determinatives: bool
    names: frozenset = frozenset()
    suffixes: tuple = ()
    prefixes: tuple = ()
    det: dict = field(default_factory=dict)        # a word spelled by sound -> its determinative's character
    marks: dict = field(default_factory=dict)      # open, close, name -> character
    how: dict = field(default_factory=dict)        # a logogram's word -> how it is built, for the record


# ---------------------------------------------------------------- the words

def entries(spec) -> list[Entry]:
    """Every word of the language with an English gloss: the list's, the coined ones, the grammar's own words."""
    out: dict[str, Entry] = {}
    for pos, sec in spec.lexicon.items():
        for eng, w in sec.items():
            for one in str(w).lower().split():
                if one.isalpha() and one not in out:
                    out[one] = Entry(one, eng.lower().split()[-1], pos)
    for eng, w in getattr(spec, "coined", {}).items():
        if str(w).isalpha() and w.lower() not in out:
            out[w.lower()] = Entry(w.lower(), eng.lower().split()[-1], "coined")
    for gloss, w in grammar_words(spec.g):
        if w not in out:
            out[w] = Entry(w, gloss, "grammar")
    return list(out.values())


def grammar_words(g: dict) -> list[tuple[str, str]]:
    out = []
    for (k, sub), gloss in GRAMMAR_GLOSS.items():
        v = (g.get(k) or {}).get(sub) if isinstance(g.get(k), dict) else None
        out += [(gloss, w) for w in _words(v)]
    for k, v in (g.get("modals") or {}).items():
        out += [(k, w) for w in _words(v)]
    nums = g.get("numbers") or {}
    for i, v in enumerate(nums.get("digits") or []):
        out += [(NUMBERS[i] if i < len(NUMBERS) else "number", w) for w in _words(v)]
    for i, v in enumerate(nums.get("places") or []):
        out += [(PLACES[min(i, len(PLACES) - 1)], w) for w in _words(v)]
    return out


def _words(v) -> list[str]:
    if isinstance(v, dict):
        return [w for x in v.values() for w in _words(x)]
    if isinstance(v, (list, tuple)):
        return [w for x in v for w in _words(x)]
    return [w.lower() for w in str(v or "").split() if w.isalpha()]


def affix_bodies(g: dict) -> tuple[tuple[str, ...], tuple[str, ...]]:
    """Every suffix and prefix the grammar writes, with its link and glide vowels: what may stand beside a root."""
    from reader import _strings
    suf, pre = set(), set()
    for a in _strings(g):
        if a.startswith("-") and a[1:].isalpha():
            suf.add(a[1:].lower())
        elif a.endswith("-") and a[:-1].isalpha():
            pre.add(a[:-1].lower())
    sd = g.get("sandhi") or {}
    suf |= {v.lower() for v in (sd.get("link"), sd.get("glide")) if v}
    return tuple(sorted(suf, key=lambda a: (-len(a), a))), tuple(sorted(pre, key=lambda a: (-len(a), a)))


def chosen(es: list[Entry], mode: str) -> list[Entry]:
    if mode == "all":
        return es
    content = [e for e in es if e.pos in CONTENT]
    if mode == "content":
        return content
    if mode == "pictured":
        return [e for e in content if best(e.gloss)[1] >= PICTURED]
    return content[:int(mode)]


# ---------------------------------------------------------------- drawing compounds

def compound(radical: str, component: str, style: str) -> frozenset:
    """Two pictures in one 16 px square (rows 0..14), placed by the radical's place."""
    r, c = BY_NAME[radical], BY_NAME[component].strokes
    if r.place == "left":
        px = draw(r.strokes, style, 5, 15) | draw(c, style, 8, 15, 7)
    elif r.place == "top":
        px = draw(r.strokes, style, 11, 7) | draw(c, style, 11, 7, 0, 8)
    elif r.place == "under":
        px = draw(c, style, 11, 7) | draw(r.strokes, style, 11, 7, 0, 8)
    else:   # around: the frame, and the other picture in its room
        x0, y0, x1, y1 = r.inner
        fx, fy = 12 / 4, 14 / 6
        w, h = int((x1 - x0) * fx) - 1, int((y1 - y0) * fy) - 1
        px = draw(r.strokes, style, 13, 15) | draw(c, style, w, h, math.ceil(x0 * fx) + 1, math.ceil(y0 * fy) + 1)
    return frozenset(px)


def picture(name: str, style: str) -> frozenset:
    return frozenset(draw(BY_NAME[name].strokes, style, 11, 15))


# ---------------------------------------------------------------- building

def add(s, spec, atlas, chars, opts: dict) -> None:
    """The logograms, determinatives and name marks of a logographic Script `s`, into its units."""
    from structures import Unit
    lg, style = s.logo, s.grid.style
    lg.det, lg.marks, lg.how = {}, {}, {}
    es = entries(spec)
    gloss = {e.word: e for e in es}
    picked = chosen(es, lg.mode)
    rank = {e.word: i for i, e in enumerate(picked)}
    bare: dict[str, str] = {}                     # pictogram -> the word written by it alone
    for e in sorted(picked, key=lambda e: (-best(e.gloss)[1], rank[e.word])):
        name, sim = best(e.gloss)
        if sim >= BARE and name not in bare:
            bare[name] = e.word
    bare_of = {w: n for n, w in bare.items()}

    def accept(e: Entry, px: frozenset, how: str) -> bool:
        try:
            px = atlas.accept_px("=" + e.word, px)
        except ValueError:
            return False
        s.units.append(Unit("=" + e.word, chars.next(), "logograms", f"{e.word} '{e.gloss}': {how}", [], px))
        lg.how[e.word] = how
        return True

    for e in picked:
        name = bare_of.get(e.word)
        if name and accept(e, picture(name, style), name):
            continue
        radical = best(e.gloss)[0]
        sound = [(w, n) for n, w in bare.items() if w != e.word and n != radical and _opening(w) == _opening(e.word)]
        tries = [(n, f"{radical} + {n} (sounds like {w})") for w, n in sorted(sound, key=lambda t: (-_shared(t[0], e.word), t[0]))]
        tries += [(n, f"{radical} + {n} (means {n})") for n, _ in meanings(e.gloss) if n != radical]
        if not any(accept(e, compound(radical, n, style), how) for n, how in tries):
            raise ValueError(f"no distinct logogram for {e.word!r} at cell {s.grid.cell}")
    _marks(s, atlas, chars, Unit)
    if lg.determinatives:
        written = {u.key[1:] for u in s.units if u.group == "logograms"}
        made: dict[str, str] = {}
        for e in es:
            if e.word in written or e.pos not in CONTENT:
                continue
            name = best(e.gloss)[0]
            if name not in made:
                px = atlas.accept_px("^" + name, frozenset(draw(BY_NAME[name].strokes, style, 5, 7)))
                made[name] = chars.next()
                s.units.append(Unit("^" + name, made[name], "determinatives", f"{name} (unspoken)", [], px))
            lg.det[e.word] = made[name]


def _marks(s, atlas, chars, Unit) -> None:
    lg, style = s.logo, s.grid.style
    want = ([("open", NAME_OPEN, 7, 15, "cartouche opens: spelled by sound"),
             ("close", NAME_CLOSE, 7, 15, "cartouche closes")] if s.kind == "logographic" else
            [("name", NAME_MARK, 5, 7, "a name (unspoken)")])
    for key, sk, w, h, label in want:
        px = atlas.accept_px("~" + key, frozenset(draw(sk, style, w, h)))
        lg.marks[key] = chars.next()
        s.units.append(Unit("~" + key, lg.marks[key], "cartouche", label, [], px))


def _opening(w: str) -> str:
    from semantics import opening
    return opening(w)


def _shared(a: str, b: str) -> int:
    n = 0
    while n < min(len(a), len(b)) and a[n] == b[n]:
        n += 1
    return n


# ---------------------------------------------------------------- spelling

def write(s, w: str, t: dict) -> str:
    """One word in a logographic script: its logogram, a logogram with its endings, or spelled by sound."""
    lg = s.logo
    if w in lg.names:
        return _named(s, s._spelled(w, t))
    if "=" + w in t:
        return t["=" + w]
    split = _split(s, w, lambda r: "=" + r in t)
    if split:
        pre, root, post = split
        return _affixes(s, pre, t, prefix=True) + t["=" + root] + _affixes(s, post, t, prefix=False)
    out = s._spelled(w, t)
    if s.kind == "logographic":
        return lg.marks["open"] + out + lg.marks["close"]
    root = w if w in lg.det else (_split(s, w, lg.det.__contains__) or ("", "", ""))[1]
    return out + lg.det.get(root, "")


def _named(s, out: str) -> str:
    m = s.logo.marks
    return m["open"] + out + m["close"] if s.kind == "logographic" else out + m["name"]


def _split(s, w: str, has):
    """w as grammar prefixes + a word with a logogram + grammar suffixes, the longest such word first."""
    lg = s.logo
    cuts = sorted(s._cuts(w))
    best_split = None
    for i in cuts:
        pre = _cover(w[:i], lg.prefixes)
        if pre is None:
            continue
        for j in reversed(cuts):
            if j <= i or (best_split and j - i <= len(best_split[1])):
                continue
            if has(w[i:j]):
                post = _cover(w[j:], lg.suffixes)
                if post is not None:
                    best_split = (pre, w[i:j], post)
    return best_split


def _cover(rest: str, bodies: tuple) -> list | None:
    """rest as a run of affix bodies, longest first; None if it is not one."""
    if not rest:
        return []
    for b in bodies:
        if rest.startswith(b):
            tail = _cover(rest[len(b):], bodies)
            if tail is not None:
                return [b] + tail
    return None


def _affixes(s, parts: list, t: dict, prefix: bool) -> str:
    out, run = [], ""
    for p in parts:
        sign = s.affixes.get(p + "-" if prefix else "-" + p)
        if sign:
            out.append(s._stem(run, t) if run else "")
            out.append(sign)
            run = ""
        else:
            run += p
    out.append(s._stem(run, t) if run else "")
    return "".join(out)


# ---------------------------------------------------------------- acrophony

def acrophony(spec, inv) -> dict[str, Skel]:
    """Each letter as the picture of a word of the language that begins with it, the most picturable word first;
    two letters never share a picture. A letter no word begins with keeps its featural shape."""
    es = [e for e in entries(spec) if e.pos != "grammar"]
    out: dict[str, Skel] = {}
    used: set[str] = set()
    for l in sorted(inv.letters, key=lambda l: (-l.count, l.grapheme)):
        firsts = [e for e in es if segments(e.word, inv.digraphs)[:1] == [l.grapheme]]
        options = sorted(((sim, name, e.word) for e in firsts for name, sim in meanings(e.gloss)[:3]),
                         key=lambda t: (-t[0], t[2], t[1]))
        for _, name, _ in options:
            if name not in used:
                used.add(name)
                out[l.grapheme] = BY_NAME[name].strokes
                break
    return out


def catalogue_size() -> int:
    return len(CATALOGUE)
