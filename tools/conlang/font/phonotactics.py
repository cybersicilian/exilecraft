"""How the language's words are built, and so which kind of script suits it.

Words are split into syllables (onset, vowel, coda) and measured: how many syllables are open, how many have
clusters, how many distinct consonant-vowel pairs there are, how big the vowel set is. The kind follows, the way
real scripts grew to fit their tongues:

| kind      | chosen when                                               | what a character writes            |
|-----------|-----------------------------------------------------------|------------------------------------|
| abjad     | three vowels or fewer, or words that are mostly consonant | a consonant; vowels go unwritten  |
| syllabary | nearly every syllable open, few clusters, few CV pairs    | a whole syllable (CV), finals small|
| abugida   | most syllables open but too many pairs for a syllabary    | a consonant with its vowel as a mark|
| block     | closed syllables common, clusters rare                    | a CVC syllable, parts in a square  |
| alphabet  | anything else (clusters, long codas)                      | one sound                          |

`# script.kind:` overrides the choice."""
from __future__ import annotations

from dataclasses import dataclass

KINDS = ("alphabet", "abjad", "abugida", "syllabary", "block", "logographic", "logosyllabic")
PHONETIC = KINDS[:5]   # the kinds the sounds choose among; the logographic ones are stated (script.kind)


@dataclass(frozen=True)
class Syllable:
    onset: tuple[str, ...]
    nucleus: str
    coda: tuple[str, ...]

    def text(self) -> str:
        return "".join(self.onset) + self.nucleus + "".join(self.coda)


@dataclass
class Shape:
    syllables: int
    open: float              # share of syllables with no coda
    clusters: float          # share with two or more consonants at either edge
    cv_pairs: int            # distinct (last onset consonant, vowel) pairs
    vowels: int              # vowel letters the words use
    vowel_share: float       # vowel letters among all letters
    kind: str = ""
    why: str = ""


def segments(word: str, digraphs: list[str]) -> list[str]:
    out, i = [], 0
    while i < len(word):
        dg = next((d for d in digraphs if word.startswith(d, i)), None)
        out.append(dg or word[i])
        i += len(dg) if dg else 1
    return out


def syllabify(segs: list[str], is_vowel) -> tuple[list[Syllable], tuple[str, ...]]:
    """Syllables by the one-consonant onset rule (a consonant between vowels starts the next syllable, the rest of a
    cluster closes the one before), and any consonants left over when the word has no vowel."""
    nuclei = [i for i, s in enumerate(segs) if is_vowel(s)]
    if not nuclei:
        return [], tuple(segs)
    sylls = []
    start = 0
    for k, n in enumerate(nuclei):
        onset = tuple(segs[start:n])
        nxt = nuclei[k + 1] if k + 1 < len(nuclei) else len(segs)
        between = segs[n + 1:nxt]
        if k + 1 == len(nuclei):
            coda, start = tuple(between), nxt
        else:
            coda = tuple(between[:-1]) if between else ()
            start = nxt - (1 if between else 0)
        sylls.append(Syllable(onset, segs[n], coda))
    return sylls, ()


def measure(words: list[str], digraphs: list[str], vowels: set[str]) -> tuple[Shape, list[Syllable]]:
    is_v = vowels.__contains__
    allsyl: list[Syllable] = []
    letters = vowel_letters = 0
    for w in words:
        segs = segments(w, digraphs)
        letters += len(segs)
        vowel_letters += sum(1 for s in segs if is_v(s))
        allsyl += syllabify(segs, is_v)[0]
    n = max(1, len(allsyl))
    shape = Shape(
        len(allsyl),
        sum(1 for s in allsyl if not s.coda) / n,
        sum(1 for s in allsyl if len(s.onset) > 1 or len(s.coda) > 1) / n,
        len({(s.onset[-1] if s.onset else "", s.nucleus) for s in allsyl}),
        len({s.nucleus for s in allsyl}),
        vowel_letters / max(1, letters),
    )
    return shape, allsyl


def choose(shape: Shape, said: str = "") -> Shape:
    if said:
        if said not in KINDS:
            raise ValueError(f"script.kind: {said!r} is not one of {', '.join(KINDS)}")
        shape.kind, shape.why = said, "set by # script.kind"
        return shape
    pct = lambda v: f"{round(100 * v)}%"   # noqa: E731
    if shape.vowels <= 3 or shape.vowel_share < 0.34:
        shape.kind, shape.why = "abjad", f"{shape.vowels} vowels, {pct(shape.vowel_share)} of letters vowels"
    elif shape.open >= 0.85 and shape.clusters < 0.05 and shape.cv_pairs <= 120:
        shape.kind, shape.why = "syllabary", f"{pct(shape.open)} open syllables, {shape.cv_pairs} CV pairs"
    elif shape.clusters < 0.10 and shape.open < 0.6:
        shape.kind, shape.why = "block", f"{pct(1 - shape.open)} closed syllables, {pct(shape.clusters)} clusters"
    elif shape.open >= 0.6:
        shape.kind, shape.why = "abugida", f"{pct(shape.open)} open syllables, {shape.cv_pairs} CV pairs"
    else:
        shape.kind, shape.why = "alphabet", f"{pct(shape.clusters)} of syllables have clusters"
    return shape
