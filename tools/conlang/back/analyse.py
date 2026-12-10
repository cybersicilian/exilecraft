"""Conlang text in, tokens out, for the reverse network (the language back into English).

Each word is read back into its root and endings by asking the language's own speller (`words.inflect`) which
root and endings spell it, so the analysis can never disagree with the forward direction. Particles (`+x`, `x+`)
fold onto the word they belong to, number words into figures, fixed names into slots, and a word the lexicon lacks
into a slot whose English is looked up among the coined words. Nothing here decides a reading: a root that is a
noun and a verb stays both, and the network picks."""
from __future__ import annotations

import itertools
import re
from dataclasses import dataclass, field
from functools import lru_cache

import words as W
from english import TIME
from spec import Spec

TENSES = ["none", "past", "fut", "imp"]
DERIVS = ["none", "ptcp", "adv", "cmp", "sup", "ger", "ord"]
DEFS = ["none", "def", "indef"]                        # an article said as an ending (words.inflect's definite=)
ASPECTS = ["none", "prog", "perf"]                     # words.inflect's aspect=
EVIDS = ["none", "direct", "inferred", "reported"]     # words.inflect's evidence=
ARTICLE = {"definite": ("def", "the"), "indefinite": ("indef", "a")}
# a subject a pro-drop language leaves out, read off the finite word's person ending
DROPPED = {"1sg": "i", "2sg": "you", "3sg": "he", "3sg.f": "she", "1pl": "we", "2pl": "you", "3pl": "they"}
SEC = {"nouns": "noun", "verbs": "verb", "adjectives": "adj", "adverbs": "adv", "pronouns": "pron",
       "determiners": "det", "conjunctions": "conj", "prepositions": "adp"}
# a pronoun root stands for several English words (Urun "ha": he, him, she, her): read it as the first of these
NOMINATIVE = ["i", "we", "you", "he", "she", "it", "they", "who", "what", "this", "that", "these", "those"]
POSSESSIVE = ["my", "our", "your", "his", "her", "its", "their", "whose", "mine", "ours", "yours", "hers", "theirs"]
DEMONSTRATIVE = {"this", "that", "these", "those"}
PLURAL_PRON = {"we", "you", "they", "these", "those"}
WH = {"who", "what"}
PERSONAL = {"i", "me", "my", "mine", "we", "us", "our", "ours", "you", "your", "yours", "he", "him", "his", "she", "her",
            "hers", "it", "its", "they", "them", "their", "theirs"}  # coined ones still read as pronouns
NUMBER_MAX = 2000
CLOSE = ".!?;:"
WORD = re.compile(r"\u0001\d+\u0001|[^\W\d_]+(?:'[^\W\d_]+)?|\d+|[^\s\w]", re.UNICODE)


@dataclass
class Src:
    text: str                                         # as written ("" for the BOS)
    root: str = ""
    lemmas: dict[str, str] = field(default_factory=dict)  # reading -> English lemma (noun, verb, adj, ...)
    neg: bool = False
    pl: bool = False
    deriv: str = "none"
    tense: str = "none"
    case: str = "none"
    definite: str = "none"
    person: str = "none"                              # the subject's person on a finite word (Varr dar-ek-im)
    cfirst: bool = False                              # first or last word of a complement clause: the language
    clast: bool = False                               # marks it (Sarn "+ke": "neta ke", slept-THAT)
    aspect: str = "none"                              # prog or perf on the main verb (Hesk mak-ir, mak-an)
    evid: str = "none"                                # how the speaker knows, on the finite word (Hesk -mos)
    dual: bool = False                                # the dual ending (Hesk tor-ad, two kings)
    rfirst: bool = False                              # first or last word of a relative clause, as relative.mark
    rlast: bool = False                               # marks it (Hesk "-ne": makta-ne, built-REL; Lirenna "ki")
    kind: set[str] = field(default_factory=set)       # bos close comma qmark qword cop cop_past cop_fut mod ...
    slot: int = -1
    english: str = ""                                 # a slot's English (a name, a figure, a coined word's lemma)
    value: int | None = None                          # a figure's value


@dataclass
class Reader:
    spec: Spec
    roots: dict[str, dict[str, str]]                  # root -> reading -> English lemma
    particles: dict[str, str]                         # particle word -> "before" | "after"
    numbers: dict[str, tuple[int, bool]]              # number text -> (value, ordinal)
    names: dict[str, str]                             # the language's name -> English
    coined: dict[str, str]                            # coined word -> English lemma

    @classmethod
    def build(cls, s: Spec) -> "Reader":
        roots: dict[str, dict[str, str]] = {}
        for sec, reading in SEC.items():
            entries = list(s.lex(sec).items())
            if sec == "pronouns":  # nominatives first, then possessives, then the rest
                rank = {w: i for i, w in enumerate(NOMINATIVE + POSSESSIVE)}
                entries.sort(key=lambda e: rank.get(e[0], len(rank)))
            for eng, word in entries:
                if word.startswith("@"):
                    continue
                for w in word.lower().split():
                    r = "poss" if sec == "pronouns" and eng in POSSESSIVE else reading
                    roots.setdefault(w, {}).setdefault(r, eng)
                    if sec == "pronouns" and eng in DEMONSTRATIVE:  # "these oaks": a demonstrative is a determiner too
                        roots[w].setdefault("det", eng)
        g = s.g
        genders = s.gender_classes() if hasattr(s, "gender_classes") else ["none"]
        for kind, (_, lemma) in ARTICLE.items():  # an article said as its own word reads as "the" or "a", in any
            for gd in genders:                     # gender's form (Lirenna lo, sa)
                how, w = s.article(kind, "" if gd == "none" else gd) if hasattr(s, "article") else ("", "")
                if how == "word":
                    for x in w.lower().split():
                        roots.setdefault(x, {})["art"] = lemma
        if g.get("pro_drop"):
            for p, lemma in DROPPED.items():
                roots["\u0002" + p] = {"pron": lemma}
        for k, w in g["copula"].items():  # the network's names: cop_present, cop_past, cop_fut
            if w:
                roots.setdefault(w.lower(), {})["cop_" + {"future": "fut"}.get(k, k)] = "be"
        for k, w in g["modals"].items():
            if w:
                roots.setdefault(w.lower(), {})["mod"] = k
        particles = {}
        for a in list(g["affixes"].values()) + list(g["cases"].values()):
            if a.startswith("+"):
                particles[a[1:].lower()] = "after"
            elif a.endswith("+"):
                particles[a[:-1].lower()] = "before"
        numbers: dict[str, tuple[int, bool]] = {}
        if g["numbers"].get("digits"):
            for n in range(NUMBER_MAX, -1, -1):
                numbers[W.number(s, n).lower()] = (n, False)
                if g["affixes"].get("ordinal"):
                    numbers[W.ordinal(s, n).lower()] = (n, True)
        names = {}
        for eng, word in sorted(s.names.items(), key=lambda e: (len(e[0]), e[0])):
            names.setdefault(word, eng)
        return cls(s, roots, particles, numbers, names, {v.lower(): k for k, v in s.coined.items()})

    # --- one word ------------------------------------------------------------------------------------------------
    def analyse(self, low: str, folded: tuple[str, ...] = ()) -> tuple | None:
        """(root, neg, pl, deriv, tense, case) spelling `low` with exactly the particles in `folded`, fewest
        endings first, then the longest root; None when no root of the language spells it."""
        return _analyse(self, low, folded)

    def ending_on_name(self, word: str) -> tuple[str, tuple] | None:
        """A name the lexicon lacks may still take endings ("Einharut"): strip them only where the sandhi shows a
        join (the link vowel) or the bare stem is a known name."""
        best = None
        for k in range(len(word) - 1, 2, -1):
            stem = word[:k]
            for combo in _combos(self.spec):
                if combo[0] or combo[3] != "none" or combo[5] != "none" or combo[7] or combo[8] != "none" or \
                        combo[9] != "none" or combo[10] != "none":
                    continue
                if _spell(self.spec, stem, combo) == word.lower() and _cost(combo):
                    link = self.spec.g["sandhi"].get("link", "")
                    joined = bool(link) and word.lower()[k:].startswith(link) and stem[-1].lower() not in "aeiouy"
                    if joined or stem in self.names or stem in self._known_names:
                        best = best or (stem, combo)
        return best

    _known_names: set[str] = field(default_factory=set)


def _combos(s: Spec) -> list[tuple]:
    """(neg, pl, deriv, tense, case, definite, gender, agree, person, aspect, evidence, dual), fewest endings first.
    An article joins the search only when the language says one as an ending; a gender only when it has a mark
    (agree) or picks an article or person ending of its own; a person, aspect, evidential or dual only when the
    language marks it."""
    art = (lambda k, g="": s.article(k, g)) if hasattr(s, "article") else (lambda k, g="": ("", ""))
    kind_of = {v[0]: k for k, v in ARTICLE.items()}
    defs = tuple(d for d in DEFS if d == "none" or art(kind_of[d])[0] == "affix")
    classes = s.gender_classes()[1:] if hasattr(s, "gender_classes") else []
    marks = s.g.get("gender", {}).get("marks", {})
    genders = [("none", False)] + [(c, True) for c in classes if marks.get(c)] + \
        [(c, False) for c in classes if any(art(k, c) != art(k) and art(k, c)[0] == "affix" for k in ARTICLE)
         or any(k.endswith("." + c) for k in s.g.get("person", {}))]
    pe = s.g.get("person", {})
    persons = {k.split(".")[0] for k in pe}
    if s.g["affixes"].get("dual"):  # a dual person the language has no ending for is spelled as its plural
        persons |= {p.replace("pl", "du") for p in persons if p.endswith("pl")}
    aspects = tuple(a for a in ASPECTS if a == "none" or s.g.get("aspect", {}).get({"prog": "progressive",
                                                                                     "perf": "perfect"}[a]))
    evids = tuple(e for e in EVIDS if e == "none" or s.g.get("evidential", {}).get(e))
    return _combos_cached(tuple(s.cases()), defs, tuple(genders), ("none",) + tuple(sorted(persons)), aspects, evids,
                          bool(s.g["affixes"].get("dual")))


@lru_cache(maxsize=8)
def _combos_cached(cases: tuple[str, ...], defs: tuple[str, ...], genders: tuple, persons: tuple, aspects: tuple,
                   evids: tuple, dual: bool) -> list[tuple]:
    out = [c[:6] + c[6] + c[7:] for c in itertools.product((False, True), (False, True), DERIVS, TENSES, cases, defs,
                                                            genders, persons, aspects, evids, (False, True)[:1 + dual])
           if not (c[1] and c[-1])]  # plural or dual, never both
    out.sort(key=_cost)
    return out


def _spell(s: Spec, root: str, combo: tuple, particles: bool = False):
    neg, pl, deriv, tense, case, definite, gender, agree, person, aspect, evid, dual = combo
    extra = {"definite": definite} if definite != "none" else {}
    extra |= {k: v for k, v in (("aspect", aspect), ("evidence", evid)) if v != "none"} | ({"dual": True} if dual else {})
    if gender != "none":
        extra |= {"gender": gender, "agree": agree}
    if person != "none":
        extra["person"] = person
    out = W.inflect(s, root, neg=neg, pl=pl, deriv=deriv, tense=tense, case=case, gloss="\0", **extra)
    stem = next(i for i, (_, gl) in enumerate(out) if "\0" in gl)
    word = out[stem][0].lower()
    if particles:
        return word, tuple(sorted(w.lower() for i, (w, _) in enumerate(out) if i != stem))
    return word


def _analyse(r: Reader, low: str, folded: tuple[str, ...]) -> tuple | None:
    s = r.spec
    prefixes = [a[:-1].lower() for a in s.g["affixes"].values() if a.endswith("-") and not a.endswith("+")]
    stems, todo = {low}, [low]
    while todo:  # prefixes stack ("shi-zu-sassaish": future, then negative): strip them in any number
        w = todo.pop()
        for p in prefixes:
            if p and w.startswith(p) and len(w) > len(p) and w[len(p):] not in stems:
                stems.add(w[len(p):])
                todo.append(w[len(p):])
    cands = {stem[:k] for stem in stems for k in range(1, len(stem) + 1) if stem[:k] in r.roots}
    want = tuple(sorted(folded))
    found: list[tuple] = []
    for root in sorted(cands, key=lambda c: (-len(c), c)):
        for combo in _combos(s):
            if _spell(s, root, combo, True) == (low, want):
                found.append((root, *combo))
                break
    if not found:
        return None
    cost = {f: _cost(f[1:]) + 2 * _misfit(r.roots[f[0]], f[1:]) for f in found}
    least = min(cost.values())
    found = [f for f in found if cost[f] == least]
    # equally cheap readings with the same endings are kept together (Urun "marut": great-ACC or chestnut-ACC)
    return tuple([[f[0] for f in found if f[1:] == found[0][1:]]] + list(found[0][1:]))


NOMINAL = {"noun", "pron", "poss", "adj", "det", "art"}


def _misfit(readings: dict[str, str], combo: tuple) -> int:
    """Endings the root's readings can't carry: a case on a root that is only a verb, a tense on one that is never a
    verb (Osvtest "hezesha" is he-zesha, planted, not hezes-ha, build-LOC)."""
    _, _, _, tense, case, definite, _, agree, person, aspect, evid, dual = combo
    verbal = any(k == "verb" or k.startswith("cop_") or k == "mod" for k in readings)
    nominal_only = case != "none" or definite != "none" or agree or dual
    return (nominal_only and not readings.keys() & NOMINAL) + \
        ((tense != "none" or person != "none" or aspect != "none" or evid != "none") and not verbal)


def _cost(combo: tuple) -> int:
    neg, pl, deriv, tense, case, definite, gender, agree, person, aspect, evid, dual = combo
    return (neg + pl + (deriv != "none") + (tense != "none") + (case != "none") + (definite != "none") + agree
            + (person != "none") + (gender != "none" and not agree) * 0.5 + (aspect != "none") + (evid != "none")
            + dual)


# --- sentences -----------------------------------------------------------------------------------------------------
def sentences(r: Reader, text: str, P: int = 32, slots: int = 12) -> list[list[Src]]:
    """Conlang text to token rows, a BOS first in each."""
    s = r.spec
    held: list[str] = []

    def hold(m: re.Match) -> str:
        held.append(m.group(0))
        return f"\u0001{len(held) - 1}\u0001"

    keys = sorted(r.names, key=len, reverse=True)
    if keys:
        text = re.sub("|".join(r"\b" + re.escape(k) + r"(?=\b|[a-z])" for k in keys), hold, text)
    r._known_names = {w for w in re.findall(r"\b[A-Z][a-z]+\b", text)}
    out = []
    for sent in re.split(r"(?<=[.!?;:])\s+|\n+", text.strip()):
        if sent.strip():
            out.append(_sentence(r, sent.strip(), held, P, slots))
    return out


def _sentence(r: Reader, sent: str, held: list[str], P: int, slots: int) -> list[Src]:
    s, g = r.spec, r.spec.g
    raw = WORD.findall(sent)
    q = g["question"]
    # numbers first (they may be several words), then particles fold onto their host
    items: list[tuple[str, str, int]] = []  # (text, kind, value)
    i = 0
    while i < len(raw):
        for n in range(min(9, len(raw) - i), 0, -1):
            # a number is several words ("thi sath") or one with joins the tokens split ("sau-sath-fis")
            hit = next(((c, sep) for sep in (" ", "") for c in [sep.join(raw[i:i + n]).lower()] if c in r.numbers
                        and not (n == 1 and c in r.roots)), None)
            if hit:
                v, ordn = r.numbers[hit[0]]
                items.append((hit[1].join(raw[i:i + n]), "ord" if ordn else "num", v))
                i += n
                break
        else:
            items.append((raw[i], "", 0))
            i += 1
    words_: list[tuple[str, str, int, list[str], set[str]]] = []
    pending: list[str] = []
    cm = g.get("complement", {}).get("mark", "")
    cword = cm.strip("+").lower() if cm.startswith("+") or cm.endswith("+") else ""
    cpending: set[str] = set()
    rm = s.relative_mark() if hasattr(s, "relative_mark") else ""
    rword = rm.strip("+").lower() if rm.startswith("+") or rm.endswith("+") else ""
    for text, kind, v in items:
        low = text.lower()
        if not kind and cword and low == cword and (low not in r.roots or (cm.startswith("+") and words_ and
                                                     _after_verb(r, words_[-1][0].lower(), words_[-1][3]))):
            # the complementizer as a word of its own; where the lexicon has the word too (Urun "ya"), only right
            # after a verb, where a clause that ends in its verb ends
            if cm.endswith("+"):
                cpending.add("cfirst")
            elif words_:
                words_[-1][4].add("clast")
            continue
        if not kind and rword and low == rword and low not in r.roots:  # the relative mark as a word (#2957)
            if rm.endswith("+"):
                cpending.add("rfirst")
            elif words_:
                words_[-1][4].add("rlast")
            continue
        if not kind and low in r.particles and low not in r.roots and low != q.get("word"):
            if r.particles[low] == "before":
                pending.append(low)
            elif words_:
                words_[-1][3].append(low)
            continue
        words_.append((text, kind, v, pending, cpending))
        pending, cpending = [], set()
    toks = [Src("", kind={"bos"})]
    nslot = 0
    for k, (text, kind, v, parts, cflags) in enumerate(words_):
        t = Src(text, cfirst="cfirst" in cflags, clast="clast" in cflags, rfirst="rfirst" in cflags,
                rlast="rlast" in cflags)
        low = text.lower()
        if kind:
            t.kind |= {kind, "slot"} | ({"one"} if v == 1 else set())
            t.value = v
            t.english = english_number(v, kind == "ord")
        elif text.startswith("\u0001"):
            name = held[int(text.strip("\u0001"))]
            t.kind |= {"name", "slot"}
            t.english = r.names.get(name, name)
        elif text in CLOSE or text in ",?":
            t.kind.add("close" if text in CLOSE or text == "?" else "comma")
            if text == "?":
                t.kind.add("qmark")
            t.root = text
        elif q.get("word") and low == q["word"].lower():
            t.kind.add("qword")
        else:
            a = r.analyse(low, tuple(parts))
            low, a = _complement_affix(r, t, low, parts, a)
            low, a = _edge_affix(r, t, low, parts, a, r.spec.relative_mark() if hasattr(r.spec, "relative_mark")
                                 else "", "r")
            if a:
                t.root = a[0][0]
                t.neg, t.pl, t.deriv, t.tense, t.case, t.definite = a[1:7]
                t.person = a[9] if a[9] == "none" or a[9] != "3sg" or a[7] == "none" else "3sg." + a[7]
                t.aspect, t.evid, t.dual = a[10], a[11], a[12]
                for root in a[0]:
                    for reading, lemma in r.roots[root].items():
                        t.lemmas.setdefault(reading, lemma)
                if "poss" in t.lemmas and "pron" in t.lemmas and t.lemmas["poss"] == "her":
                    del t.lemmas["poss"]  # "her" is an object first; a possessive root of its own reads as one
                for reading in list(t.lemmas):
                    if reading.startswith("cop_"):
                        t.kind |= {"cop", reading}
                    elif reading == "mod":
                        t.kind |= {"mod", "mod_" + t.lemmas["mod"]}
                if any(t.lemmas.get(x) in TIME for x in ("noun",)):
                    t.kind.add("time")
                _pronoun_kinds(t)
                if "art" in t.lemmas:
                    t.kind.add("artdef" if t.lemmas["art"] == "the" else "artindef")
                if t.lemmas.get("noun") and r.spec.known("adjectives", t.lemmas["noun"]):
                    t.kind.add("adjable")
            elif text[0].isupper() and not (len(toks) == 1 and text not in r.names and
                                             (low in r.coined or _strip_unknown(r, low))):
                # a capital that only opens the sentence (OSV "Ziatsahiz thusa hessa.") is no name
                strip = r.ending_on_name(text)
                stem = strip[0] if strip else text
                if strip:
                    t.neg, t.pl, t.deriv, t.tense, t.case, t.definite = strip[1][:6]
                t.kind |= {"name", "slot"}
                t.english = r.names.get(stem, stem)
            elif r.coined.get(low) in PERSONAL:  # a pronoun the lexicon lacks was coined: it still reads as one
                lemma = r.coined[low]
                t.lemmas = {"poss" if lemma in POSSESSIVE else "pron": lemma}
                _pronoun_kinds(t)
            elif strip := _strip_unknown(r, low):  # a coined word with endings, or "<kurhol>" + comparative
                stem, combo = strip
                t.neg, t.pl, t.deriv, t.tense, t.case, t.definite = combo[:6]
                t.kind.add("slot")
                t.english = r.coined.get(stem, f"<{stem}>")
                t.lemmas = {"adj" if t.deriv in DEGREE else "noun": t.english}
            else:
                t.kind.add("slot")
                t.english = r.coined.get(low, f"<{text}>")
                t.lemmas = {"noun": t.english}
        if "slot" in t.kind:
            t.slot = nslot
            nslot += 1
        toks.append(t)
    if not toks[-1].kind & {"close"}:
        toks.append(Src(".", root=".", kind={"close", "synth"}))
    if len(toks) > P:
        raise ValueError(f"sentence longer than {P - 1} words: {sent!r}")
    if nslot > slots:
        raise ValueError(f"more than {slots} names, figures and unknown words: {sent!r}")
    return toks


DEGREE = ("cmp", "sup")


def _strip_unknown(r: Reader, low: str) -> tuple[str, tuple] | None:
    """A word no root spells: endings come off a coined stem (busori -> busor + genitive), or, on a stem nobody
    knows, only the comparative and superlative ("kurholul" -> <kurhol> + -ul), whose endings can't be mistaken."""
    s = r.spec
    for k in range(len(low) - 1, 1, -1):
        stem = low[:k]
        for combo in _combos(s):
            if not _cost(combo) or _spell(s, stem, combo) != low:
                continue
            degree_only = combo[2] in DEGREE and _cost(combo) == 1
            if stem in r.coined or degree_only:
                return stem, combo
    return None


def _pronoun_kinds(t: Src) -> None:
    pron = t.lemmas.get("pron", "")
    if pron in PLURAL_PRON:
        t.kind.add("plpron")
    if pron in ("i", "me"):
        t.kind.add("p1s")
    if pron in WH:
        t.kind.add("wh")


def _after_verb(r: Reader, low: str, parts: list[str]) -> bool:
    a = r.analyse(low, tuple(parts))
    if not a:
        return False
    readings = {k for root in a[0] for k in r.roots[root]}
    return a[4] != "none" or a[9] != "none" or any(k == "verb" or k.startswith("cop_") or k == "mod" for k in readings)


def _complement_affix(r: Reader, t: Src, low: str, parts: list[str], a: tuple | None) -> tuple[str, tuple | None]:
    """A complementizer said as an ending (-x on a clause's last word, x- on its first): strip it when the rest
    reads as a word and the language's speller, given the mark, spells it back."""
    return _edge_affix(r, t, low, parts, a, r.spec.g.get("complement", {}).get("mark", ""), "c")


def _edge_affix(r: Reader, t: Src, low: str, parts: list[str], a: tuple | None, cm: str,
                edge: str) -> tuple[str, tuple | None]:
    """A clause's edge mark said as an ending: the complementizer (edge "c") or relative.mark (edge "r", #2957)."""
    if not cm or cm.startswith("+") or cm.endswith("+"):
        return low, a
    last, m = cm.startswith("-"), cm.strip("-").lower()
    rest = low[:-len(m)] if last and low.endswith(m) else low[len(m):] if not last and low.startswith(m) else ""
    b = r.analyse(rest, tuple(parts)) if rest else None
    if not b:
        return low, a
    neg, pl, deriv, tense, case, definite, gender, agree, person, aspect, evid, dual = b[1:]
    kw = {k: v for k, v in (("definite", definite), ("gender", gender), ("person", person), ("aspect", aspect),
                            ("evidence", evid)) if v != "none"} | ({"dual": True} if dual else {})
    spelt = W.inflect(r.spec, b[0][0], neg=neg, pl=pl, deriv=deriv, tense=tense, case=case, gloss="", agree=agree,
                      **kw, **({edge + "last": True} if last else {edge + "first": True}))
    if any(w.lower() == low for w, _ in spelt) and (a is None or _cost(b[1:]) < _cost(a[1:])):
        setattr(t, edge + "last", last)
        setattr(t, edge + "first", not last)
        return rest, b
    return low, a


def add_dropped(r: Reader, toks: list[Src]) -> list[Src]:
    """In a pro-drop language, a silent subject holding the pronoun the clause's finite word names; the network
    says it only when the clause says no subject of its own."""
    finite = next((x for x in toks if x.person != "none"), None)
    if not r.spec.g.get("pro_drop") or not finite:
        return toks
    lemma = DROPPED.get(finite.person, DROPPED.get(finite.person.split(".")[0], "they"))
    drop = Src("\u2205", root="\u0002" + finite.person, lemmas={"pron": lemma}, kind={"psubj"})
    drop.kind |= {"plpron"} if lemma in PLURAL_PRON else {"p1s"} if lemma == "i" else set()
    at = 2 if len(toks) > 1 and "qword" in toks[1].kind else 1
    return toks[:at] + [drop] + toks[at:]


SMALL = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
         "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty"]
SMALL_ORD = ["zeroth", "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth",
             "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth", "seventeenth",
             "eighteenth", "nineteenth", "twentieth"]


def english_number(n: int, ordinal: bool) -> str:
    if n < len(SMALL):
        return SMALL_ORD[n] if ordinal else SMALL[n]
    return str(n)
