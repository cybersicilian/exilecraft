"""A language's script: which kind it is, every character it has, and how text is spelled in it.

`build(spec, opts)` reads the spec's words, sounds and grammar and makes a `Script`:

1. the letters and their sound features (letters.py) and the shape of the words (phonotactics.py) pick the kind:
   alphabet, abjad, abugida, syllabary or syllable blocks;
2. the sounds pick the look unless `# script.style:` says: whichever of stops, hisses and flowing sounds (nasals,
   liquids, glides) stands furthest above its usual share sets it: stops are cut (angular), hisses brushed
   (round), flowing sounds stamped (square);
3. the grammar adds signs: each affix of two letters or more (a case ending, a tense prefix, a plural) gets one
   sign, framed by its kind, and is written as that sign;
4. the number base gives the figures.

Every glyph passes through one `Atlas`, which keeps every two glyphs apart and every glyph's strokes unfused; when
a cell is too small for that, the next size up is tried, to 16 px."""
from __future__ import annotations

import re
from collections import Counter
from dataclasses import dataclass, field

import forms
import logograms
from glyphs import (ACCENT_MARKS, Atlas, Design, Grid, PUNCT, STYLES, Skel, consonant, free_letter, hat_mark,
                    sign, vowel, vowel_hat, width)
from numerals import numeral
from letters import Inventory, Letter, inventory
from phonotactics import Shape, choose, measure, segments, syllabify

COMPOSED = 0xE400        # syllables, blocks and signs take private-use characters from here
FIGURE_CHARS = "0123456789↊↋"   # ten and eleven are Unicode's dozenal digits
FIGURE_PUA = 0xE3E0               # twelve to nineteen, which Unicode has no digits for, take private-use ones
MAX_BASE = 20
VOWEL_TURNS = [0, 2, 1, 3, 4, 6, 5, 7]
DEFAULT_CELL = {"alphabet": 8, "abjad": 8, "abugida": 8, "syllabary": 10, "block": 16, "logographic": 16,
                "logosyllabic": 16}
ROUND_CELL = 12    # curves need room: a round script starts at 12 px unless the cell is set
TYPICAL = {"stops": 0.30, "hisses": 0.25, "flowing sounds": 0.40}   # a consonant mix's usual shares
SIGN_KIND = {"plural": "number", "ordinal": "number", "past": "tense", "future": "tense", "imperative": "tense",
             "participle": "tense", "gerund": "tense", "comparative": "degree", "superlative": "degree",
             "adverb": "degree", "negative": "other"}


@dataclass
class Unit:
    key: str                 # what it writes: "k", "k|a", "k|a|n", "-ith", "7", "."
    char: str                # its character in the font
    group: str               # consonants | vowels | syllables | finals | blocks | signs | figures | marks
    label: str
    skel: Skel
    px: frozenset = frozenset()
    aliases: tuple[str, ...] = ()


@dataclass
class Script:
    name: str
    kind: str
    why: str
    style_why: str
    grid: Grid
    design: Design
    inv: Inventory
    shape: Shape
    units: list[Unit] = field(default_factory=list)
    affixes: dict[str, str] = field(default_factory=dict)    # "-ith" -> its sign's character
    inherent: str = ""
    direction: str = "ltr"
    signs: bool = True
    grammar: dict = field(default_factory=dict)   # the spec's grammar, for reading an abjad's endings
    points: bool = False                           # a pointed abjad: every vowel a point (# script.points, _points)
    logo: logograms.Logo | None = None             # a logographic kind's phonetic letters and word signs

    @property
    def phon(self) -> str:
        """The kind its letters spell sounds in: the kind itself, or a logographic script's phonetic kind."""
        return self.logo.phon if self.logo else self.kind

    @property
    def slug(self) -> str:
        return re.sub(r"[^a-z0-9_]+", "_", self.name.lower()).strip("_")

    def table(self) -> dict[str, str]:
        return {u.key: u.char for u in self.units}

    # --- spelling ------------------------------------------------------------------------------------------------
    def spell(self, text: str) -> str:
        """Text in the language's romanisation to the font's characters."""
        t = self.table()
        out = []
        for tok in re.findall(r"\d+|[^\W\d_]+|\s+|.", text.lower()):
            if tok.isdigit():
                out.append(self.figure(int(tok)))
            elif tok[0].isalpha():
                out.append(self._word(tok, t))
            else:
                out.append(tok)
        s = "".join(out)
        return "\n".join(line[::-1] for line in s.split("\n")) if self.direction == "rtl" else s

    def figure(self, n: int) -> str:
        b, digits, figs = self.inv.base, "", self.figure_chars()
        while True:
            n, d = divmod(n, b)
            digits = figs[d] + digits
            if not n:
                return digits

    def figure_chars(self) -> str:
        return figure_chars(self.inv.base)

    # --- reading -------------------------------------------------------------------------------------------------
    def read(self, glyphs: str) -> str:
        """The font's characters back to the language's romanisation: the inverse of spell (reader.py)."""
        return self.reader().read(glyphs)

    def readings(self, glyphs: str) -> list[list[str]]:
        """Each token with every reading it could have; more than one only for an abjad's homographs."""
        return self.reader().readings(glyphs)

    def reader(self, words=()):
        """A Reader for this script; `words` adds words an abjad may be read as (coined ones, say)."""
        from reader import Reader
        if words:
            return Reader(self, words)
        if getattr(self, "_reader", None) is None:
            self._reader = Reader(self)
        return self._reader

    def _cuts(self, w: str) -> set[int]:
        out, i = {0}, 0
        for seg in segments(w, self.inv.digraphs):
            i += len(seg)
            out.add(i)
        return out

    def _word(self, w: str, t: dict[str, str]) -> str:
        whole = t.get(f"+{w}") or t.get(f"{w}+")
        if whole:
            return whole
        return logograms.write(self, w, t) if self.logo else self._spelled(w, t)

    def _spelled(self, w: str, t: dict[str, str]) -> str:
        """A word by sound: its affixes' signs around its stem's letters."""
        pre, post = [], []
        for _ in range(3):
            hit = next((a for a in self.affixes if a.endswith("-") and w.startswith(a[:-1])
                        and len(w) - len(a) + 1 >= 2 and len(a) - 1 in self._cuts(w)), None)
            if not hit:
                break
            pre.append(self.affixes[hit])
            w = w[len(hit) - 1:]
        for _ in range(3):
            hit = next((a for a in self.affixes if a.startswith("-") and w.endswith(a[1:])
                        and len(w) - len(a) + 1 >= 2 and len(w) - len(a) + 1 in self._cuts(w)), None)
            if not hit:
                break
            post.insert(0, self.affixes[hit])
            w = w[:-(len(hit) - 1)]
        return "".join(pre) + self._stem(w, t) + "".join(post)

    def _stem(self, w: str, t: dict[str, str]) -> str:
        segs = segments(w, self.inv.digraphs)
        isv = self.vowels().__contains__
        letter = lambda s: t.get(s, s)   # noqa: E731
        out: list[str] = []
        i, kind = 0, self.phon
        if kind == "block":
            sylls, rest = syllabify(segs, isv)
            for sy in sylls:
                on, co = list(sy.onset), list(sy.coda)
                out += [letter(c) for c in on[:-1]]
                key = "|".join([on[-1] if on else "", sy.nucleus, co[0] if co else ""])
                if key in t:
                    out.append(t[key])
                    out += [letter(c) for c in co[1:]]
                else:
                    out += [letter(c) for c in on[-1:] + [sy.nucleus] + co]
            return "".join(out + [letter(c) for c in rest])
        while i < len(segs):
            s, nxt = segs[i], segs[i + 1] if i + 1 < len(segs) else ""
            if kind == "alphabet":
                out.append(letter(s))
            elif kind == "abjad" and self.points:   # a vowel's point on the consonant before it, else on a carrier
                if isv(s):
                    out.append(t.get(f"·|{s}", letter(s)))
                elif nxt and isv(nxt) and f"{s}|{nxt}" in t:
                    out.append(t[f"{s}|{nxt}"])
                    i += 1
                else:
                    out.append(letter(s))
            elif kind == "abjad":
                if isv(s):   # a vowel is unwritten, but a word's first and last stand on the carrier
                    out += [t["·"]] if i == 0 or i == len(segs) - 1 else []
                else:
                    out.append(letter(s))
            elif isv(s):
                out.append(t.get(f"|{s}") if kind == "syllabary" else letter(s))
            elif nxt and isv(nxt) and (s in t if kind == "abugida" else f"{s}|{nxt}" in t):
                out.append(letter(s) if nxt == self.inherent and kind == "abugida" else t[f"{s}|{nxt}"])
                i += 1
            else:
                out.append(t.get(f"{s}|", s))
            i += 1
        return "".join(out)

    def vowels(self) -> set[str]:
        return {l.grapheme for l in self.inv.letters if l.kind == "vowel"}


def figure_chars(base: int) -> str:
    """The characters of a base's figures: 0-9, then ↊ ↋, then private-use ones to nineteen."""
    return (FIGURE_CHARS + "".join(chr(FIGURE_PUA + n) for n in range(12, MAX_BASE)))[:base]


# ---------------------------------------------------------------- the look, from the sounds

def pick_style(inv: Inventory, said: str) -> tuple[str, str]:
    if said:
        if said not in STYLES:
            raise ValueError(f"script.style: {said!r} is not one of {', '.join(STYLES)}")
        return said, "set by # script.style"
    c: Counter[str] = Counter()
    for l in inv.letters:
        if l.kind == "consonant":
            c[l.features[1]] += l.count
    n = max(1, sum(c.values()))
    shares = {"stops": c["stop"] / n, "hisses": (c["fric"] + c["sib"]) / n,
              "flowing sounds": (c["nasal"] + c["liquid"] + c["glide"]) / n}
    lead = max(shares, key=lambda k: shares[k] / TYPICAL[k])
    style = {"stops": "angular", "hisses": "round", "flowing sounds": "square"}[lead]
    verb = {"angular": "cut", "round": "brushed", "square": "stamped"}[style]
    return style, f"{round(100 * shares[lead])}% of consonants are {lead} (typical {round(100 * TYPICAL[lead])}%): {verb}"


# ---------------------------------------------------------------- building

def letter_skel(l: Letter, d: Design) -> Skel:
    if l.grapheme in d.acro:      # acrophonic: the picture of a word that begins with it
        return d.acro[l.grapheme]
    if d.free or l.kind == "other":
        return free_letter(l.grapheme, l.kind != "vowel", d.seed)
    sk = consonant(*l.features, d) if l.kind == "consonant" else vowel(*l.features[:2], d)
    for acc in filter(None, l.accent.split("+")):
        sk = sk + hat_mark(*ACCENT_MARKS[acc], width(sk))
    return sk


class _Chars:
    def __init__(self, start: int):
        self.n = start

    def next(self) -> str:
        c, self.n = chr(self.n), self.n + 1
        return c


def build(spec, opts: dict | None = None) -> Script:
    opts = dict(opts or {})
    inv = inventory(spec, opts)
    vowels = {l.grapheme for l in inv.letters if l.kind == "vowel"}
    shape, sylls = measure(inv.words, inv.digraphs, vowels)
    choose(shape, opts.get("kind", ""))
    logo = _logo(spec, shape, opts) if shape.kind in logograms.LOGO_KINDS else None
    style, style_why = pick_style(inv, opts.get("style", ""))
    design = Design.make(spec.seed or spec.name, style, opts)
    if opts.get("design") == "acrophonic":
        design.acro = logograms.acrophony(spec, inv)
        shape.why += f"; {len(design.acro)} letters are pictures of words they begin (acrophonic)"
    if not 2 <= inv.base <= MAX_BASE:
        raise ValueError(f"base {inv.base}: figures are drawn for bases 2 to {MAX_BASE}")
    points = str(opts.get("points", "auto")).lower()
    if points not in POINTS:
        raise ValueError(f"script.points: {points!r} is not yes, no or auto")
    cell = int(opts.get("cell") or max(DEFAULT_CELL[shape.kind], ROUND_CELL if style == "round" else 0))
    last: Exception | None = None
    for c in range(cell, 17, 2 if cell % 2 == 0 else 1):
        grid = Grid(c, int(opts.get("weight", 1)), style, float(opts.get("slant", 0)))
        s = Script(spec.name, shape.kind, shape.why, style_why, grid, design, inv, shape,
                   direction=opts.get("direction", "ltr"), grammar=spec.g,
                   signs=str(opts.get("signs", "yes")).lower() not in ("no", "false", "0"), logo=logo)
        try:
            _fill(s, spec, sylls, points, opts.get("figures", ""))
            return s
        except ValueError as e:
            last = e
    raise ValueError(f"{spec.name}: no legible {shape.kind} up to 16 px: {last}")


def _logo(spec, shape: Shape, opts: dict) -> logograms.Logo:
    """A logographic kind's phonetic letters (as the sounds would choose, an abjad as an alphabet) and its options."""
    said = opts.get("phonetic", "")
    if said in logograms.LOGO_KINDS or said == "abjad":
        raise ValueError(f"script.phonetic: {said!r} cannot spell every sound; use alphabet, abugida, syllabary "
                         "or block")
    phon = said or choose(Shape(*[getattr(shape, f) for f in
                                  ("syllables", "open", "clusters", "cv_pairs", "vowels", "vowel_share")])).kind
    phon = "alphabet" if phon == "abjad" else phon
    mode = str(opts.get("logograms") or ("all" if shape.kind == "logographic" else "pictured"))
    if mode not in logograms.MODES and not mode.isdigit():
        raise ValueError(f"script.logograms: {mode!r} is not all, content, pictured or a number")
    dets = str(opts.get("determinatives", "yes" if shape.kind == "logosyllabic" else "no")).lower()
    suf, pre = logograms.affix_bodies(spec.g)
    names = frozenset(w.lower() for n in getattr(spec, "names", {}).values() for w in str(n).split() if w.isalpha())
    shape.why += f"; sounds spelled as a{'n' if phon[0] in 'aeiou' else ''} {phon}"
    return logograms.Logo(phon, mode, dets not in ("no", "false", "0"), names, suf, pre)


def _fill(s: Script, spec, sylls, points: str = "no", figures: str = "") -> None:
    g = s.grid
    if s.logo and (g.cell < 16 or g.weight > 1):
        raise ValueError("logograms are drawn in a 16 px cell at stroke 1: their pictures keep their own sizes")
    if s.phon == "block" and (g.cell < 16 or g.weight > 1):
        raise ValueError("blocks are drawn in a 16 px cell at stroke 1: their letters keep their own 8 px size")
    if s.phon == "syllabary" and min(g.sx, g.sy) * 0.75 < 1:
        raise ValueError(f"cell {g.cell} draws finals under a pixel a stroke step")
    atlas = Atlas(s.grid)
    chars = _Chars(COMPOSED)
    d, kind = s.design, s.phon
    cons = [l for l in s.inv.letters if l.kind != "vowel"]
    vows = sorted((l for l in s.inv.letters if l.kind == "vowel"),
                  key=lambda l: ({"front": 0, "central": 1, "back": 2}[l.features[1]],
                                 {"close": 0, "mid": 1, "open": 2}[l.features[0]], l.grapheme))
    s.inherent = max(vows, key=lambda l: l.count).grapheme if vows else ""
    letters_wanted = [l for l in s.inv.letters if not (kind == "abjad" and l.kind == "vowel")]
    if kind != "syllabary":
        for l in letters_wanted:
            sk, px = atlas.accept(l.grapheme, letter_skel(l, d))
            up = (l.char.upper(),) if l.char.upper() != l.char and len(l.char.upper()) == 1 else ()
            s.units.append(Unit(l.grapheme, l.char, "vowels" if l.kind == "vowel" else "consonants", l.grapheme,
                                sk, px, up))
    if kind == "abjad":
        sk, px = atlas.accept("·", [[(2, 0), (2, 6)], [(1, 0), (3, 0)]])   # the carrier of a first or last vowel
        s.units.append(Unit("·", chars.next(), "vowels", "first or last vowel", sk, px))
    for n, ch in enumerate(s.figure_chars()):
        sk, px = atlas.accept(str(n), numeral(n, s.inv.base, figures))
        s.units.append(Unit(ch, ch, "figures", str(n), sk, px))
    for p, psk in PUNCT.items():
        sk, px = atlas.accept(p, psk)
        s.units.append(Unit(p, p, "marks", p, sk, px))
    if kind == "abugida":
        _abugida(s, atlas, chars, cons, vows)
    elif kind == "syllabary":
        _syllabary(s, atlas, chars, cons, vows)
    elif kind == "block":
        _blocks(s, atlas, chars, cons, vows, sylls)
    _signs(s, spec, atlas, chars)
    if kind == "abjad" and not s.logo and (points == "yes" or points == "auto" and _homographs(s)):
        _points(s, atlas, chars, cons, vows)
    if s.logo:
        logograms.add(s, spec, atlas, chars, {})


def _abugida(s, atlas, chars, cons, vows) -> None:
    """A consonant carries the commonest vowel; any other vowel is a mark over it; a bare consonant has two dots."""
    base = {u.key: u.skel for u in s.units}
    for c in cons:
        sk0 = [st for st in base[c.grapheme] if all(y >= 0 for _, y in st)]
        w = width(sk0)
        for v in vows:
            if v.grapheme != s.inherent:
                sk, px = atlas.accept(f"{c.grapheme}|{v.grapheme}", sk0 + vowel_hat(*v.features[:2], w))
                s.units.append(Unit(f"{c.grapheme}|{v.grapheme}", chars.next(), "syllables",
                                    c.grapheme + v.grapheme, sk, px))
        sk, px = atlas.accept(f"{c.grapheme}|", sk0 + hat_mark("ends", 1, w))
        s.units.append(Unit(f"{c.grapheme}|", chars.next(), "finals", c.grapheme, sk, px))


POINTS = ("yes", "no", "auto")


def _homographs(s: Script) -> bool:
    """Whether two of the language's words are written alike unpointed (Tazhri's kul and kel)."""
    t, seen = s.table(), set()
    for w in dict.fromkeys(w.lower() for w in s.inv.words if w.isalpha()):
        g = s._word(w, t)
        if g in seen:
            return True
        seen.add(g)
    return False


def _points(s, atlas, chars, cons, vows) -> None:
    """A pointed abjad (# script.points, like niqqud): every vowel a point over the consonant before it, drawn as the
    abugida's vowel marks are (vowel_hat), or over the carrier when no consonant comes before it. A consonant with no
    point has no vowel after it, so the script reads back exactly with no word list (#2205)."""
    base = {u.key: u.skel for u in s.units}
    for c in [*(c.grapheme for c in cons), "·"]:
        sk0 = [st for st in base[c] if all(y >= 0 for _, y in st)]
        w = width(sk0)
        for v in vows:
            key = f"{c}|{v.grapheme}"
            sk, px = atlas.accept(key, sk0 + vowel_hat(*v.features[:2], w))
            s.units.append(Unit(key, chars.next(), "vowels" if c == "·" else "syllables",
                                c.replace("·", "") + v.grapheme, sk, px))
    s.points = True


def _syllabary(s, atlas, chars, cons, vows) -> None:
    """Each consonant a figure, each vowel a turn of it; finals small and raised."""
    used: set[tuple[str, int]] = set()
    for c in [None] + cons:
        place = (c.features[0] if c.kind == "consonant" else "glot") if c else ""
        key = c.grapheme if c else ""
        others = [p for p in forms.FIGURES if p not in ("", place)] if c else []
        tries = [(p, i) for p in [place] + others for i in range(len(forms.INNER)) if (p, i) not in used]
        for fig_place, inner in tries:   # its own place's figure first; a free figure if those run out
            fig = forms.figure(fig_place, inner)
            want = [(f"{key}|{v.grapheme}", key + v.grapheme, forms.turn(fig, VOWEL_TURNS[i % 8]))
                    for i, v in enumerate(vows)]
            if c:
                want.append((f"{key}|", key, forms.final(fig)))
            got = _all_or_none(atlas, want)
            if got is not None:
                used.add((fig_place, inner))
                for (k, label, _), (sk, px) in zip(want, got):
                    s.units.append(Unit(k, chars.next(), "finals" if k.endswith("|") else "syllables", label, sk, px))
                break
        else:
            raise ValueError(f"no figure for {key or 'the bare vowel'} at cell {s.grid.cell}: {atlas.why}")


def _all_or_none(atlas, want) -> list | None:
    added, got = [], []
    for key, _, sk in want:
        try:
            sk2, px = atlas.accept(key, sk, ladder=False)
        except ValueError as e:
            atlas.why = str(e)
            for px0 in added:
                del atlas.seen[px0]
            return None
        added.append(px)
        got.append((sk2, px))
    return got


def _blocks(s, atlas, chars, cons, vows, sylls) -> None:
    """Every syllable the words use, and every consonant-vowel pair, as one square character."""
    feats = {l.grapheme: l for l in cons + vows}
    keys: Counter[str] = Counter()
    for sy in sylls:
        keys["|".join([sy.onset[-1] if sy.onset else "", sy.nucleus, sy.coda[0] if sy.coda else ""])] += 1
    for c in [""] + [c.grapheme for c in cons]:
        for v in vows:
            keys.setdefault(f"{c}|{v.grapheme}|", 0)
    small = Atlas(Grid(8, 1, s.grid.style))
    pieces = {l.grapheme: small.accept(l.grapheme, letter_skel(l, s.design))[1] for l in cons + vows}
    pieces[""] = small.accept("", forms.ONSETLESS, ladder=False)[1]
    for key in sorted(keys, key=lambda k: (-keys[k], k)):
        on, v, co = key.split("|")
        if any(p not in pieces for p in (on, v, co)):
            continue
        px = forms.block(pieces[on], pieces[v], pieces[co] if co else None)
        s.units.append(Unit(key, chars.next(), "blocks", on + v + co, [], atlas.accept_px(key, px)))


def _signs(s, spec, atlas, chars) -> None:
    """One sign per affix of two letters or more, framed by its kind: case, tense, number, degree, person."""
    if not s.signs:
        return
    g = spec.g
    found: list[tuple[str, str, str]] = []   # (affix, kind, name)
    for name, a in g.get("cases", {}).items():
        found.append((a, "case", name))
    for name, a in g.get("affixes", {}).items():
        found.append((a, SIGN_KIND.get(name, "other"), name))
    for name, a in g.get("person", {}).items():
        found.append((a, "person", name))
    seen: set[str] = set()
    index: Counter[str] = Counter()
    for a, k, name in found:
        body = a.strip("-+")
        if len(body) < 2 or a in seen or not re.fullmatch(r"[^\W\d_]+", body):
            continue
        seen.add(a)
        sk, px = atlas.accept(a, sign(k, index[k]))
        index[k] += 1
        ch = chars.next()
        s.units.append(Unit(a, ch, "signs", f"{a} {name}", sk, px))
        s.affixes[a] = ch
    s.affixes = dict(sorted(s.affixes.items(), key=lambda kv: -len(kv[0])))
