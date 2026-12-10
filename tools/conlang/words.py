"""The language's surface: joining endings (with sandhi), numbers in the language's base, coined words for what
the lexicon lacks, and rendering words to text. The network decides which word and which endings; this only
spells them. Same for every language: all of it reads the Spec."""
from __future__ import annotations

import re

from spec import DEFAULT_SOUNDS, VOWELS, Spec


def attach(s: Spec, stem: str, affix: str) -> list[str]:
    """One ending on a stem, in the -x / x- / +x / x+ notation. A particle makes a second word."""
    if not affix:
        return [stem]
    if affix.startswith("+"):
        return [stem, affix[1:]]
    if affix.endswith("+"):
        return [affix[:-1], stem]
    if affix.endswith("-"):
        return [affix[:-1] + stem]
    return [suffix(s, stem, affix[1:] if affix.startswith("-") else affix)]


def suffix(s: Spec, stem: str, end: str) -> str:
    """A lone-consonant ending after a consonant takes the link vowel; a vowel ending after a vowel, the glide; a
    stem that already ends in the ending takes the link vowel before it, so the ending still shows (Urun danim,
    people, plural danimuim: Ian's card, 2026-12-04)."""
    if not end:
        return stem
    if not stem:
        return end
    sd = s.g["sandhi"]
    if sd.get("link") and len(stem) > len(end) and stem.lower().endswith(end.lower()):
        return stem + sd["link"] + end
    end_v, start_v = stem[-1].lower() in VOWELS - {"y"}, end[0] in VOWELS - {"y"}
    if sd.get("link") and len(end) == 1 and not start_v and not end_v:
        return stem + sd["link"] + end
    if sd.get("glide") and start_v and end_v:
        return stem + sd["glide"] + end
    return stem + end


DERIV_AFFIX = {"ptcp": "participle", "adv": "adverb", "cmp": "comparative", "sup": "superlative", "ger": "gerund",
               "ord": "ordinal"}
TENSE_AFFIX = {"past": "past", "fut": "future", "imp": "imperative"}
ASPECT_AFFIX = {"prog": "progressive", "perf": "perfect"}


def person_ending(s: Spec, person: str, gender: str = "none") -> str:
    """person.3sg.f, else person.3sg; a dual person with no ending of its own takes the plural's (3du: 3pl)."""
    pe = s.g["person"]
    for p in (person, person.replace("du", "pl")):
        if f"{p}.{gender}" in pe or p in pe:
            return pe.get(f"{p}.{gender}", pe.get(p, ""))
    return ""


def inflect(s: Spec, root: str, *, neg: bool, pl: bool, deriv: str, tense: str, case: str,
            gloss: str, definite: str = "none", gender: str = "none", agree: bool = False,
            person: str = "none", cfirst: bool = False, clast: bool = False, aspect: str = "none",
            evidence: str = "none", dual: bool = False, rfirst: bool = False,
            rlast: bool = False) -> list[tuple[str, str]]:
    """A root and its endings, in a fixed order: (not) stem, plural, derivation, tense, article, case. Particles
    become words of their own; the gloss rides on the stem's word. definite: none, def or indef (an article that is
    an ending; an article that is a word comes as its own root). gender: the phrase's gender class, which picks a
    gendered article ending; agree: also add that gender's mark (gender.f), right after the stem. person: the
    subject's person on the finite word (person.3sg, or person.3sg.f for a gendered form), right after the tense.
    cfirst, clast: the word is the first or last said in a complement clause, which takes the complementizer
    (complementizer: x+ or x- on the first, +x or -x on the last), outside every other ending. aspect: prog or
    perf (aspect.progressive, aspect.perfect), before the tense; evidence: direct, inferred or reported
    (evidential.X), after the person; dual: the dual ending in place of the plural (a dual person ending falls
    back to the plural's when the language has none of its own). rfirst, rlast: the first or last word said in a
    relative clause, which takes relative.mark the same way (spec.relative_mark)."""
    a = s.g["affixes"]
    before: list[tuple[str, str]] = []
    after: list[tuple[str, str]] = []
    text, gl = root, gloss
    marks = s.g["gender"]["marks"]
    art = s.article({"def": "definite", "indef": "indefinite"}.get(definite, "definite"), "" if gender == "none" else gender)
    steps = [(neg, a.get("negative", ""), "NEG"), (agree and gender in marks, marks.get(gender, ""), gender.upper()),
             (pl and not (dual and a.get("dual")), a.get("plural", ""), "PL"), (dual, a.get("dual", ""), "DU"),
             (deriv in DERIV_AFFIX, a.get(DERIV_AFFIX.get(deriv, ""), ""), deriv.upper()),
             (aspect in ASPECT_AFFIX, s.g["aspect"].get(ASPECT_AFFIX.get(aspect, ""), ""), aspect.upper()),
             (tense in TENSE_AFFIX, a.get(TENSE_AFFIX.get(tense, ""), ""), tense.upper()),
             (person != "none", person_ending(s, person, gender), person.upper()),
             (evidence != "none", s.g["evidential"].get(evidence, ""), evidence[:3].upper()),
             (definite != "none" and art[0] == "affix", art[1], definite.upper()),
             (case != "none", s.g["cases"].get(case, ""), case.upper())]
    cm = s.g["complement"]["mark"]
    if cm and ((clast and cm[0] in "+-") or (cfirst and cm[-1] in "+-" and cm[0] not in "+-")):
        steps.append((True, cm, "THAT"))
    rm = s.relative_mark()
    if rm and ((rlast and rm[0] in "+-") or (rfirst and rm[-1] in "+-" and rm[0] not in "+-")):
        steps.append((True, rm, "REL"))
    for on, affix, tag in steps:
        if not on or not affix:
            continue
        if affix.startswith("+"):
            after.append((affix[1:], tag))
        elif affix.endswith("+"):
            before.insert(0, (affix[:-1], tag))
        else:
            text = attach(s, text, affix)[0]
            gl = f"{tag}-{gl}" if affix.endswith("-") else f"{gl}-{tag}"
    return before + [(text, gl)] + after


def number(s: Spec, n: int) -> str:
    """A count in the language's base: place words from the largest down (Urun: 59 = kav+gur lom). A count of one
    of a place is the place word alone."""
    nb = s.g["numbers"]
    base, digits, places, join = nb.get("base", 10), nb.get("digits") or [], nb.get("places") or [], nb.get("join", " ")
    if not digits:
        return str(n)
    if n == 0:
        return nb.get("zero") or "0"
    out = []
    m = len(places)
    if m and n >= base ** (2 * m):
        big, n = divmod(n, base ** (2 * m))
        out.append(number(s, big) + join + places[-1] + join + places[-1] if join else
                   number(s, big) + places[-1] + places[-1])
    for k in range(m, 0, -1):
        c, n = divmod(n, base ** k)
        if c:
            out.append(("" if c == 1 else number(s, c) + ("" if not join else join)) + places[k - 1])
    if not m and n >= base:  # no place words: a digit string in the base
        return join.join(digits[int(d, base)] for d in _in_base(n, base))
    if n:
        out.append(digits[n])
    return join.join(out) if join else "".join(out)


def _in_base(n: int, base: int) -> str:
    chars = "0123456789abcdefghijklmnopqrstuvwxyz"
    out = ""
    while n:
        n, r = divmod(n, base)
        out = chars[r] + out
    return out or "0"


def ordinal(s: Spec, n: int) -> str:
    return attach(s, number(s, n), s.g["affixes"].get("ordinal", ""))[0] if s.g["affixes"].get("ordinal", "").startswith("-") \
        else " ".join(attach(s, number(s, n), s.g["affixes"].get("ordinal", "")))


def learned_sounds(s: Spec) -> dict:
    """Onsets, vowels and codas, counted from the lexicon's words: a coined word sounds like the rest. Coined words
    are left out, so a word's coinage does not depend on what was coined before it."""
    lexicon = {v for sec in s.lexicon.values() for v in sec.values() if not v.startswith("@")}
    # sorted: the tables' order decides the picks, so a set's order (the hash seed) must not
    words = sorted(w.lower() for w in lexicon if re.fullmatch(r"[a-z]+", w.lower()))  # not the coined: order-free
    if len(words) < 8:
        return DEFAULT_SOUNDS
    on: dict[str, float] = {}
    nu: dict[str, float] = {}
    co: dict[str, float] = {}
    starts_c = ends_c = inner_c = inner_n = 0
    for w in words:
        parts = re.findall(r"[^aeiou]+|[aeiou]+", w)
        for i, p in enumerate(parts):
            if p[0] in "aeiou":
                nu[p] = nu.get(p, 0) + 1
            elif i == 0:
                on[p] = on.get(p, 0) + 1
                starts_c += 1
            elif i == len(parts) - 1:
                co[p] = co.get(p, 0) + 1
                ends_c += 1
            else:  # between vowels: the end of one syllable and the start of the next
                inner_n += 1
                if len(p) > 1:
                    co[p[0]] = co.get(p[0], 0) + 1
                    on[p[1:]] = on.get(p[1:], 0) + 1
                    inner_c += 1
                else:
                    on[p] = on.get(p, 0) + 1
    return {"onsets": on or DEFAULT_SOUNDS["onsets"], "nuclei": nu or DEFAULT_SOUNDS["nuclei"],
            "codas": co or DEFAULT_SOUNDS["codas"], "onset_chance": starts_c / len(words),
            "coda_chance": inner_c / max(inner_n, 1), "final_coda_chance": ends_c / len(words)}


# How coin widens its search when a word is stuck (a small palette, many short words), 16 tries a band: the
# syllables added to the word's own count, whether it keeps its family's opening syllable, and whether every
# syllable takes an onset and a coda (the closed shape, CVC: the most words of that length a palette can make).
# Short words stay short as long as the palette allows (#2197); only then does a word grow.
COIN_BANDS = ((0, True, False), (0, False, False), (0, False, True), (1, True, False), (1, False, True),
              (2, True, False), (2, False, True), (3, True, False))


def coin(s: Spec, lemma: str) -> str:
    """A word for one the lexicon lacks, from the language's sounds: the same on every machine, never one already
    taken. Kept in s.coined (conlang.py learn writes them back)."""
    lemma = lemma.lower()
    if lemma in s.coined:
        return s.coined[lemma]
    taken = s.all_words()
    snd = s.sounds or learned_sounds(s)
    syll = 1 if len(lemma) <= 3 else 2 if len(lemma) <= 7 else 3
    family_root = family(s, lemma)  # words alike in meaning start alike: "fire = yehes" gives "ember" yeh-...
    for attempt in range(16 * len(COIN_BANDS)):
        more, kin, closed = COIN_BANDS[attempt // 16]
        rng = Rng(f"{s.seed}/{lemma}/{attempt}")
        n = syll + more
        root = family_root if kin else ""
        w = root
        if root and n == 1 and rng.chance(snd["final_coda_chance"]):
            w += rng.pick(snd["codas"])
        for i in range(1 if root else 0, n):
            last = i == n - 1
            if closed or (i == 0 and rng.chance(snd["onset_chance"])) or \
                    (i > 0 and (not w or w[-1] in "aeiou" or rng.chance(snd["onset_chance"]))):
                w += rng.pick(snd["onsets"])
            w += rng.pick(snd["nuclei"])
            if closed or rng.chance(snd["final_coda_chance"] if last else snd["coda_chance"]):
                w += rng.pick(snd["codas"])
        w = re.sub(r"(.)\1\1+", r"\1\1", w)
        if len(w) >= 2 and w not in taken:
            s.coined[lemma] = w
            return w
    raise ValueError(f"could not coin a word for {lemma!r}")


def family(s: Spec, lemma: str) -> str:
    """The opening syllable shared by the language's words nearest in meaning to `lemma` (embed/semantics.py, a
    nano embedding distilled from nomic-embed-text), or "" when none is near, the model is missing, or the spec
    turns families off."""
    if not s.g.get("families", True):
        return ""
    import sys
    from pathlib import Path
    sys.path.insert(0, str(Path(__file__).resolve().parent / "embed"))
    import semantics
    pool = {e: w for sec in s.lexicon.values() for e, w in sec.items() if not w.startswith("@")}
    pool.update(s.coined)
    return semantics.family_root(pool, lemma)[0]


class Rng:
    """A small seeded generator (FNV-1a then xorshift), so a coined word is the same on every machine."""

    def __init__(self, seed: str):
        h = 0xcbf29ce484222325
        for c in seed.encode():
            h = ((h ^ c) * 0x100000001b3) & 0xFFFFFFFFFFFFFFFF
        self.s = h or 1

    def next(self) -> float:
        x = self.s
        x ^= (x << 13) & 0xFFFFFFFFFFFFFFFF
        x ^= x >> 7
        x ^= (x << 17) & 0xFFFFFFFFFFFFFFFF
        self.s = x
        return (x >> 11) / float(1 << 53)

    def chance(self, p: float) -> bool:
        return self.next() < p

    def pick(self, weights: dict[str, float]) -> str:
        total = sum(weights.values())
        r = self.next() * total
        for k, v in weights.items():
            r -= v
            if r < 0:
                return k
        return next(reversed(weights))


def render(words: list[str]) -> str:
    """Words to a line: spaces between, none before closing punctuation."""
    out = ""
    for w in words:
        if not w:
            continue
        if out and not re.fullmatch(r"[.,;:!?)”']", w):
            out += " "
        out += w
    return out
