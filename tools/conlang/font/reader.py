"""Reading a script back: glyph text to the language's words, the inverse of `Script.spell`.

Every character the font has writes one key (structures.Unit), so most of reading is the table turned round:

- a letter writes its grapheme, a digraph's character its two letters;
- an abugida's bare consonant carries the inherent vowel, `k|i` writes ki, `k|` (the vowel-killer) k alone;
- a syllabary's `k|a` writes ka, `|a` a bare vowel, `k|` a final;
- a syllable block `k|a|n` writes kan, and letters around it write themselves;
- an affix sign writes its affix (`-ith`, `shi-`), a clitic sign (`ta+`) its whole word;
- a run of figures is a number in the language's base, read back in tens;
- anything the font doesn't know (punctuation, spaces, letters outside the language) stands for itself.

An abjad leaves vowels out, so it is read the way abjads are: by knowing the words (a pointed abjad, `script.points`,
writes each vowel as a point, `k|a` or `·|a` on its carrier, and reads back letter by letter). Each written stem is looked up
among the language's words; failing that, as a known word plus endings (the grammar's suffixes, written as their
consonants). `readings()` gives every word a written form could be, for a caller that can choose by context; `read()`
takes the first (shortest, then alphabetical). A stem no word fits reads as its bare consonants.

Spelling lower-cases, so reading gives lower case; and figures come back without leading zeros."""
from __future__ import annotations

import unicodedata

from phonotactics import segments

PUA = range(0xE000, 0xF900)
MAX_ENDINGS = 3


class Reader:
    def __init__(self, s, words=()):
        self.s = s
        self.unit = {}
        for u in s.units:
            self.unit[u.char] = u
            for a in u.aliases:
                self.unit[a] = u
        self.figures = {c: i for i, c in enumerate(s.figure_chars())}
        self.stems: dict[str, list[str]] = {}    # an abjad's written stem -> the words it can be
        self.inner: dict[str, list[str]] = {}    # the same, written before an ending
        self.whole: dict[str, list[str]] = {}
        self.endings: list[tuple[str, str, str]] = []   # (written last, written inside a word, the ending)
        if s.kind == "abjad" and not s.points:   # a pointed abjad writes its vowels: read letter by letter
            extra = {unicodedata.normalize("NFC", w.lower()) for w in [*words, *_grammar_words(s.grammar)]}
            self._index(set(s.inv.words) | {w for w in extra if w.isalpha()})

    # --- the abjad's word list ---------------------------------------------------------------------------------
    def _index(self, words: set[str]) -> None:
        t = self.s.table()
        carrier = t["·"]
        for w in sorted(words, key=lambda w: (len(w), w)):
            self.whole.setdefault(self.s._word(w, t), []).append(w)
            stem = self.s._stem(w, t)
            self.stems.setdefault(stem, []).append(w)
            # before an ending a word's last vowel is no longer last, so its carrier goes
            self.inner.setdefault(stem[:-1] if len(stem) > 1 and stem.endswith(carrier) else stem, []).append(w)
        vowels = self.s.vowels()
        found = set()
        for a in _strings(self.s.grammar):
            if a.startswith("-") and a[1:].isalpha():
                body = a[1:].lower()
                segs = segments(body, self.s.inv.digraphs)
                inner = "".join(t.get(c, c) for c in segs if c not in vowels)
                found.add((inner + (carrier if segs[-1] in vowels else ""), inner, body))
        # longest written ending first; an ending of vowels alone is unwritten inside a word
        self.endings = sorted(found, key=lambda e: (-len(e[0]), e[2]))

    def _abjad(self, g: str) -> list[str]:
        if g in self.stems:
            return self.stems[g]
        for cut in range(len(g) - 1, 0, -1):     # the longest known word, then its endings
            root, rest = g[:cut], g[cut:]
            if root in self.inner:
                tail = self._endings(rest, MAX_ENDINGS)
                if tail is not None:
                    return [w + tail for w in self.inner[root]]
        return [self._unknown(g)]

    def _unknown(self, g: str) -> str:
        """A stem no word fits: its consonants with the commonest vowel between them, as a reader would voice it.
        The vowel keeps two consonants from running into a digraph, and is unwritten again when spelled."""
        out = ""
        for c in g:
            piece = self._text(c)
            if out and piece and self.unit.get(c) and self.unit[c].key != "·" and out[-1] not in self.s.vowels():
                out += self.s.inherent
            out += piece
        return out

    def _endings(self, g: str, depth: int) -> str | None:
        if not g:
            return ""
        if depth == 0:
            return None
        for last, inner, body in self.endings:
            if g == last:
                return body
            if inner and g.startswith(inner):
                rest = self._endings(g[len(inner):], depth - 1)
                if rest:
                    return body + rest
        return None

    # --- reading -----------------------------------------------------------------------------------------------
    def read(self, text: str) -> str:
        return "".join(r[0] for r in self.tokens(text))

    def readings(self, text: str) -> list[list[str]]:
        """Each token of the text with every reading it could have (more than one only for an abjad's word)."""
        return self.tokens(text)

    def tokens(self, text: str) -> list[list[str]]:
        if self.s.direction == "rtl":
            text = "\n".join(line[::-1] for line in text.split("\n"))
        out: list[list[str]] = []
        run, kind = "", ""
        for c in text + "\0":
            k = self._class(c)
            if run and (k != kind or kind == "other"):
                out.append(self._token(run, kind))
                run = ""
            run, kind = run + c, k
        return out

    def _class(self, c: str) -> str:
        if c in self.figures:
            return "figure"
        u = self.unit.get(c)
        if u and u.group not in ("figures", "marks"):
            return "word"
        return "word" if c.isalpha() or ord(c) in PUA else "other"

    def _token(self, run: str, kind: str) -> list[str]:
        if kind == "figure":
            n = 0
            for c in run:
                n = n * len(self.figures) + self.figures[c]
            return [str(n)]
        if kind == "word":
            return self._word(run)
        return [run]

    def _word(self, g: str) -> list[str]:
        u = self.unit.get(g) if len(g) == 1 else None
        if u and u.group == "signs" and (u.key.startswith("+") or u.key.endswith("+")):
            return [u.key.strip("+")]
        if self.whole and g in self.whole:
            return self.whole[g]
        whole, pre, post = g, "", ""
        while g and self._sign(g[0], prefix=True):
            pre, g = pre + self.unit[g[0]].key[:-1], g[1:]
        while g and self._sign(g[-1], prefix=False):
            post, g = self.unit[g[-1]].key[1:] + post, g[:-1]
        if not self.whole:
            return [pre + "".join(self._text(c) for c in g) + post]
        got = [pre + st + post for st in self._abjad(g)]
        t = self.s.table()
        # a reading must spell back to what was written; if none does, the bare consonants are what can be said
        return [w for w in got if self.s._word(w, t) == whole] or [pre + self._unknown(g) + post]

    def _sign(self, c: str, prefix: bool) -> bool:
        u = self.unit.get(c)
        return bool(u and u.group == "signs" and (u.key.endswith("-") if prefix else u.key.startswith("-")))

    def _text(self, c: str) -> str:
        u = self.unit.get(c)
        if not u:
            return c
        if u.key == "·":        # an abjad's carrier: a vowel, which one unwritten; read as the commonest
            return self.s.inherent
        if u.key.startswith("·|"):  # a pointed abjad's carrier: its point says the vowel
            return u.key[2:]
        if u.group == "logograms":          # a word's own character
            return u.key[1:]
        if u.group in ("determinatives", "cartouche"):   # unspoken: they say what a spelled word is about
            return ""
        if u.group == "signs":              # a sign inside a word (a logogram's ending before a spelled one)
            return u.key.strip("-+")
        if u.group == "consonants" and self.s.phon == "abugida":
            return u.key + self.s.inherent
        return u.key.replace("|", "")


GRAMMAR_WORDS = ("article", "copula", "modals", "question.word", "complement.mark", "numbers.digits",
                 "numbers.places", "numbers.zero")


def _grammar_words(g: dict) -> list[str]:
    """The words a grammar adds that the word list doesn't hold: articles, copulas, modals, number words."""
    out = []
    for path in GRAMMAR_WORDS:
        v = g
        for k in path.split("."):
            v = v.get(k, {}) if isinstance(v, dict) else {}
        out += [w for w in _strings(v) if w and not w.startswith("-") and not w.endswith("-")]
    return out


def _strings(g) -> list[str]:
    """Every string in a grammar, however deep."""
    if isinstance(g, str):
        return [g]
    if isinstance(g, dict):
        return [x for v in g.values() for x in _strings(v)]
    if isinstance(g, (list, tuple)):
        return [x for v in g for x in _strings(v)]
    return []
