"""Suggestions for structure mock-ups (#2198): tags for a mock typed in plain words, and which switch to try first.

Both are a small decision model over the English line's parse (english.classify), with no network calls and no
compiling, so they answer as you type:

  read_line   each English word's reading: its role in the clause (S V O X, a modifier of a noun, an auxiliary),
              and what it carries: tense (did, will, -ed), negation (not, never), number (-s), person (the
              subject's), case (object, a case-preposition, 's). A word after an auxiliary is the verb even when
              the lexicon lacks it ("did not rule": <rule> is a verb, past and negated). Auxiliaries, articles the
              language doesn't say and case-prepositions are dropped: their meaning rides on a tag.
  suggest     a mock with the tags filled in, spelled as the gloss spells them (words.inflect, so -TAG, TAG- or
              a particle by the language's current ending); the network's own gloss wins for every word it
              knows. A tag the language has no ending for yet is listed as unmarked, not written.
  rank        every candidate switch scored by how many word pairs in the mock-ups it puts in the mock's order
              (subject before object, adjective after noun, prefix or suffix, ...) against the grammar now; the
              search (structure.search) compiles the best-scored first and stops at the first that matches all.
  likely      the best-scored switch for one mock-up, shown beside it in the Studio's Structure tab."""
from __future__ import annotations

import re
from dataclasses import dataclass

from english import AUX, BE, CLOSED, DO, FUTURE, HAVE, NEG, PERSON, POSSESSIVE, classify
from spec import Spec

CLAUSE_BREAK = {"that", "who", "which", "whom", "because", "when", "while", "if", "but", "so", ",", ";"}
ZONES = "SVOX"


@dataclass
class Reading:
    low: str
    lemma: str
    role: str = "other"     # S V O X adj det num art owner prep aux cop
    head: int = -1          # a modifier's or preposition's noun
    neg: bool = False
    pl: bool = False
    tense: str = "none"     # past fut
    case: str = "none"
    person: str = "none"
    drop: bool = False


def read_line(s: Spec, en: str) -> list[Reading]:
    """The decision list: each English word of the line, read for its role and its tags."""
    toks = re.findall(r"[A-Za-z]+(?:'[A-Za-z]+|s')?|\d+|[,;]", en)
    out: list[Reading] = []
    start = 0
    for i, t in enumerate(toks + [","]):
        if i == len(toks) or t.lower() in CLAUSE_BREAK:
            out += _clause(s, toks[start:i], start == 0)
            if i < len(toks):
                out.append(Reading(t.lower(), t.lower(), drop=t.lower() in {"that", "who", "which", "whom", ",", ";"}))
            start = i + 1
    return out


def _known(s: Spec):
    """The translator's answer (tokens.py): the language's own words, and English's closed classes."""
    return lambda sec, w: s.known(sec, w) or (sec in CLOSED and w in CLOSED[sec])


def _clause(s: Spec, toks: list[str], first: bool) -> list[Reading]:
    ws = [classify(t, first and i == 0, _known(s)) for i, t in enumerate(toks)]
    rs = [Reading(w.low, w.lemma) for w in ws]
    tense, neg, verb, aux = "none", False, -1, False
    for i, w in enumerate(ws):
        if verb >= 0:
            break
        if w.low in AUX:
            rs[i].role, aux = "aux", True  # aux: the next word but an adverb is the verb
            neg |= w.low in NEG
            tense = "fut" if w.low in FUTURE else ("past" if w.low in {"did", "was", "were", "had"} else tense)
            rs[i].drop = w.low in NEG | DO | FUTURE | HAVE
            continue
        closed = w.pos & {"art", "det", "pron", "prep", "num", "name", "conj"}
        after_det = i > 0 and ws[i - 1].pos & {"art", "det"} and "verb" not in ws[i - 1].pos
        if not closed and (("verb" in w.pos and not after_det) or (aux and "adv" not in w.pos)):
            verb = i
        elif "adv" not in w.pos:
            aux = False  # "did the king see": the verb comes later
    be = [i for i, r in enumerate(rs) if r.role == "aux" and r.low in BE]
    if verb < 0 and not be:  # "the king had a hall", "he did it": the auxiliary is the verb itself
        verb = next((i for i, r in enumerate(rs) if r.role == "aux" and r.low in HAVE | DO), -1)
        if verb >= 0:
            rs[verb].drop, tense = False, ("past" if rs[verb].low in {"had", "did"} else tense)
    if verb < 0 and be:  # "the hall was old": the copula is the verb group
        rs[be[0]].role, rs[be[0]].drop = "cop", False
    elif verb >= 0:
        for i in be:
            rs[i].drop = True  # "was building", "is built": the be is an aspect's or the passive's
        w, r = ws[verb], rs[verb]
        r.role, r.neg = "V", neg
        r.tense = "past" if "past" in w.feats and not any(rs[i].low in HAVE | BE for i in range(verb)) else tense
    _nouns(s, ws, rs, verb if verb >= 0 else (be[0] if be else len(ws)))
    return rs


def _nouns(s: Spec, ws, rs: list[Reading], v: int) -> None:
    """Subject, objects and places; modifiers point at the noun after them."""
    prep, at, mods, subj = "", -1, [], -1
    for i, (w, r) in enumerate(zip(ws, rs)):
        if r.role in ("aux", "V", "cop"):
            continue
        if w.low in POSSESSIVE:
            r.role = "owner"
            mods.append(i)
        elif "art" in w.pos:
            r.role, r.drop = "art", s.article("indefinite" if w.low in ("a", "an") else "definite")[0] != "word"
            mods.append(i)
        elif w.pos & {"det", "num"} or "adj" in w.pos and not w.pos & {"noun", "name"} or _attributive(s, ws, i):
            r.role = "num" if "num" in w.pos else ("det" if "det" in w.pos else "adj")
            mods.append(i)
        elif "prep" in w.pos:
            r.role, prep, at = "prep", w.lemma, i
            r.drop = bool(s.prep_case(w.lemma))
        elif w.pos & {"noun", "pron", "name"}:
            bare = not mods and "pl" not in w.feats and w.pos == {"noun"} and not s.known("nouns", w.lemma)
            if i > v and not prep and bare:  # "ruled well": a bare unknown word after the verb is an adverb
                r.role = "X"
                continue
            r.pl = "pl" in w.feats
            if "gen" in w.feats:
                r.role, r.case = "owner", s.role("possessor")
            elif prep:
                r.role, r.case = "X", s.prep_case(prep) or "none"
            elif i < v:
                r.role, subj = "S", i
            else:
                r.role, r.case = "O", s.role("object")
            for m in mods + ([at] if prep else []):
                rs[m].head = i
            prep, mods = "", []
        elif "adv" in w.pos:
            r.role = "X"
    if subj >= 0:
        verb = next((r for r in rs if r.role == "V"), None)
        if verb is not None:
            w = ws[subj]
            verb.person = PERSON.get(w.low, "3sg") if "pron" in w.pos else ("3pl" if "pl" in w.feats else "3sg")


def _attributive(s: Spec, ws, i: int) -> bool:
    """A word the lexicon lacks right before a noun ("great hall"): an adjective, not a noun of its own."""
    w = ws[i]
    return (w.pos == {"noun"} and "pl" not in w.feats and not s.known("nouns", w.lemma) and i + 1 < len(ws)
            and bool(ws[i + 1].pos & {"noun", "name"}))


def render(s: Spec, r: Reading, stem: str = "") -> str:
    """A reading as the gloss writes it ("" when dropped): the lemma with its tags, particles beside it. `stem`:
    the word as the gloss already spells it, keeping only the particles from here."""
    if r.drop:
        return ""
    from words import inflect
    person = r.person if r.role == "V" and s.g["person"] else "none"
    parts = [g for _, g in inflect(s, r.lemma, neg=r.neg, pl=r.pl, deriv="none", tense=r.tense, case=r.case,
                                   gloss=r.lemma, person=person)]
    if stem:
        parts = [stem if _token(g)[0] == r.lemma else g for g in parts]
    return " ".join(parts)


def unmarked(s: Spec, reads: list[Reading]) -> list[str]:
    """Tags the line carries that the language has no ending for yet (add a `# negative:` line, ...)."""
    a, out = s.g["affixes"], set()
    for r in reads:
        if r.drop:
            continue
        for on, key, tag in ((r.neg, "negative", "NEG"), (r.pl, "plural", "PL"), (r.tense == "past", "past", "PAST"),
                             (r.tense == "fut", "future", "FUT")):
            if on and not a.get(key):
                out.add(tag)
    return sorted(out)


def _token(tok: str) -> tuple[str, bool, bool]:
    """A gloss or mock token: its word (lower case, <> stripped), whether it carries tags, whether it was unknown."""
    parts = [p for p in tok.split("-") if p]
    word = next((p for p in parts if not p.isupper()), "")
    return word.strip("<>").lower(), len(parts) > 1 or not word, word.startswith("<")


def suggest(s: Spec, en: str, gloss: str, mock: str = "") -> dict:
    """The mock with its tags filled in. No mock: the gloss, its unknown words (<rule>) read by the decision list.
    A mock typed in plain words: each untagged word as the gloss says it, or as the decision list reads it."""
    from structure import lemmatizer
    lemma = lemmatizer(s)
    reads = read_line(s, en)
    gl = [_token(t) + (t,) for t in re.sub(r"[.,;:!?]+", " ", gloss).split()]
    base = mock.split() if mock.strip() else [t for *_, t in gl]
    used_r: set[int] = set()
    used_g: set[int] = set()
    out, changes = [], []
    hand = bool(mock.strip())
    for i, tok in enumerate(base):
        word, tagged, unknown = _token(tok)
        new = tok if hand else tok.strip("<>")
        if word and (unknown or (hand and not tagged)):
            lem = lemma(word)
            g = next((k for k, (w, _, u, _) in enumerate(gl) if k not in used_g and w and not u and lemma(w) == lem),
                     -1)
            r = next((k for k, x in enumerate(reads) if k not in used_r and lem in (x.lemma, x.low)), -1)
            if r >= 0:
                used_r.add(r)
            if hand and g >= 0:  # the gloss knows it: its form, with any particles the reading puts beside it
                used_g.add(g)
                new = render(s, reads[r], gl[g][3]) if r >= 0 and not reads[r].drop else gl[g][3]
            elif r >= 0:
                new = render(s, reads[r])
        if new != tok:
            changes.append({"at": i, "from": tok, "to": new})
        if new:
            out.append(new)
    return {"mock": " ".join(out), "changes": changes, "unmarked": unmarked(s, reads)}


# --- ranking the switches ----------------------------------------------------------------------------------------
def _pairs(s: Spec, en: str, mock_units: list[str]) -> list[tuple[str, str, bool]]:
    """What the mock shows, as (a, b, a before b) between roles: S/V/O/X in the clause, a modifier kind and N in
    its phrase, prep and N; and per tag, its form ("tag:-", "tag:pre", "tag:+")."""
    from structure import lemmatizer
    lemma = lemmatizer(s)
    reads = read_line(s, en)
    pos: dict[int, int] = {}
    words = [(k, u) for k, u in enumerate(mock_units) if not (u.isupper() or u.startswith("-") or u.endswith("-"))]
    for k, u in words:
        r = next((j for j, x in enumerate(reads) if j not in pos and lemma(u) in (x.lemma, x.low)), -1)
        if r >= 0:
            pos[r] = k
    zone = [(pos[j], reads[j].role) for j in pos if reads[j].role in ZONES]
    out = [(a, b, True) for p, a in zone for q, b in zone if p < q and a != b]
    for j, r in enumerate(reads):
        if j in pos and r.head in pos and r.role in ("adj", "det", "num", "owner", "prep"):
            out.append((r.role, "N", pos[j] < pos[r.head]))
    for u in mock_units:  # a tag's form: (tag, "form", True) a suffix, False a prefix
        if u.startswith("-"):
            out.append((u[1:], "form", True))
        elif u.endswith("-"):
            out.append((u[:-1], "form", False))
    return out


def _score(g: dict, pairs: list[tuple[str, str, bool]]) -> int:
    """How many of the mock's pairs a grammar puts the mock's way, minus those it puts the other way."""
    np_ = {"adj": "adj", "det": "det", "num": "num", "owner": "owner"}
    n = 0
    for a, b, before in pairs:
        if a in ZONES and b in ZONES:
            n += 1 if (g["order"].index(a) < g["order"].index(b)) == before else -1
        elif b == "N" and a == "prep":
            n += 1 if (g["adposition"] == "pre") == before else -1
        elif b == "N" and a in np_ and np_[a] in g["np"]:
            n += 1 if (g["np"].index(np_[a]) < g["np"].index("N")) == before else -1
        elif b == "form":
            form = _form(g, a)
            if form:
                n += 1 if (form.startswith("-") if before else form.endswith("-")) else -1
    return n


def _form(g: dict, tag: str) -> str:
    from structure import TAG_AFFIX
    low = tag.lower()
    if tag in TAG_AFFIX:
        return g["affixes"].get(TAG_AFFIX[tag], "")
    if low in g["cases"]:
        return g["cases"][low]
    return g["person"].get(low, "")


def rank(s: Spec, mocks, moves: list) -> list:
    """The moves (labels, patch) best-scored first; a stable sort, so ties keep the search's own order."""
    pairs = [p for m in mocks for p in _pairs(s, m.en, _units(s, m.mock))]
    if not pairs:
        return moves
    now = _score(s.g, pairs)
    return sorted(moves, key=lambda mv: -(_score({**s.g, **mv[1]}, pairs) - now))


def likely(s: Spec, mock, moves: list[tuple[str, dict]]) -> str:
    """The one switch most likely to say this mock-up, or "" when none puts more of it in order than now."""
    pairs = _pairs(s, mock.en, _units(s, mock.mock))
    now = _score(s.g, pairs)
    best = max(moves, key=lambda mv: _score({**s.g, **mv[1]}, pairs), default=None)
    return best[0] if best and _score({**s.g, **best[1]}, pairs) > now else ""


def _units(s: Spec, mock: str) -> list[str]:
    from structure import lemmatizer, units
    return units(mock, lemmatizer(s))
