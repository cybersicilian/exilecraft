"""Tokens in and words out for the hand-written transformer (program.py).

In: each English word becomes one token: a lemma (one-hot over every English word the tongue file knows) plus
subword marks (past, plural, 's ...) and the lexicon's word classes, which is what a token embedding holds. The
morphological analysis is the reference translator's own (grammar.Translator.classify), so both read words alike.
Names, figures and words the lexicon lacks go in slots whose text is fixed outside the network (a name is copied,
a figure is said in twelves, an unknown word is coined) - the network decides only where a slot goes and its ending.

Out: each output position is a root (one-hot over Urun roots, or a slot) and its endings, joined by Urun's rules
(lang.Urun.affix): the detokenizer does sound-joining only, never word order or choice of ending."""
from __future__ import annotations

import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from grammar import BE, DO, FUTURE, HAVE, MODAL, TIME, TOKEN, Translator, Word  # noqa: E402
from lang import Urun  # noqa: E402

P = 32       # positions per sentence, the BOS included
SLOTS = 12   # names, figures and unknown words per sentence
SECTIONS = ("nouns", "verbs", "adjectives", "adverbs", "pronouns", "determiners", "conjunctions", "postpositions")
CASES = ["none", "acc", "gen", "loc", "abl", "all", "ins"]
TENSES = ["none", "past", "fut", "imp"]
DERIVS = ["none", "ptcp", "adv", "cmp", "sup", "ger", "ord"]
POSSESSIVE = {"my", "his", "her", "their", "our", "your", "its", "whose"}
DEMONSTRATIVE = {"this", "that", "these", "those"}
PLURAL_DET = {"these", "those", "many", "all", "few", "some"}
NEG_WORDS = {"not", "never"}
JOIN_EXCEPT = {"that", "who", "which", "where"}
MORPH = ["past", "part", "3s", "pl", "gen", "ing", "cmp", "sup", "ly", "ord", "base"]
# Lexical bits of a token (its row of the embedding).
LEX = ["can_noun", "can_verb", "can_adj", "can_adv", "pron", "posspron", "det", "pldet", "demo", "conj", "joinconj",
       "casep", "postp", "of", "to", "art", "num", "name", "there", "time", "and", "comma", "close", "q", "be_pres",
       "be_past", "be_base", "have", "do", "fut", "can", "must", "neg", "aux_past", "slotword"]


@dataclass
class Vocab:
    u: Urun
    english: list[str]                      # lemma vocabulary
    roots: list[str]                        # Urun root vocabulary (index 0 = nothing)
    reading_root: dict[tuple[str, str], str] = field(default_factory=dict)  # (lemma, section) -> root

    @classmethod
    def build(cls, u: Urun) -> "Vocab":
        english: set[str] = set(BE | HAVE | DO | FUTURE | set(MODAL) | NEG_WORDS | {"the", "a", "an", ",", "."})
        rr: dict[tuple[str, str], str] = {}
        for sec in SECTIONS + ("cases",):
            english.update(u.lex(sec))
        for sec in SECTIONS:
            for lemma, root in u.lex(sec).items():
                rr[(lemma, sec)] = root
        # the reference falls back across sections when a lemma has no word in the one asked for
        for lemma in list(english):
            have = [s for s in ("nouns", "verbs", "adjectives", "adverbs") if (lemma, s) in rr]
            for s in ("nouns", "verbs", "adjectives", "adverbs"):
                if (lemma, s) not in rr and have:
                    rr[(lemma, s)] = rr[(lemma, have[0])]
        for lemma, root in u.lex("nouns").items():  # a word that is also a noun keeps its noun root (as the reference)
            if (lemma, "adjectives") in rr:
                rr[(lemma, "adjectives")] = root
        for p in ".!?;:":
            english.add(p)
            rr[(p, "punct")] = p
        roots = [""] + sorted(set(rr.values()) | {u.g["past_copula"], u.g["future_copula"], u.negate(u.g["past_copula"]),
                                                   u.negate(u.g["future_copula"]), "pa", "tel"})
        return cls(u, sorted(english), roots, rr)


@dataclass
class Token:
    word: Word | None          # None for BOS
    lemma: str = ""
    lex: set[str] = field(default_factory=set)
    morph: set[str] = field(default_factory=set)
    case_of: str = "none"      # the case a case-preposition gives
    slot: int = -1
    slot_text: str = ""


def sentences(tr: Translator, text: str) -> list[list[Token]]:
    """English text to token rows, a BOS first in each; names in the tongue file become slots, as the reference
    holds them."""
    names: list[str] = []

    def hold(m: re.Match) -> str:
        names.append(tr.u.data["names"][m.group(0)])
        return f"\u0001{len(names) - 1}\u0001"

    keys = sorted(tr.u.data.get("names", {}), key=len, reverse=True)
    if keys:
        text = re.sub("|".join(r"\b" + re.escape(k) + r"\b" for k in keys), hold, text)
    rows = []
    for s in re.split(r"(?<=[.!?;:])\s+|\n+", text.strip()):
        if s.strip():
            rows.append(_sentence(tr, s.strip(), names))
    return rows


def _sentence(tr: Translator, s: str, names: list[str]) -> list[Token]:
    raw = TOKEN.findall(s)
    words: list[Word] = []
    for i, t in enumerate(raw):
        if t.startswith("\u0001"):
            words.append(Word(t, t, t, {"name"}, name=names[int(t.strip("\u0001"))]))
        elif re.match(r"[A-Za-z\d]", t):
            prev = raw[i - 1] if i else ""
            words.append(tr.classify(t, i == 0 or prev in '"“(—-'))
        else:
            words.append(Word(t, t, "", {"punct"}))
    words = tr._join_numbers(words)
    toks = [Token(None, lex=set())]
    L = tr.u.lex
    for w in words:
        t = Token(w, w.lemma or w.low)
        low, pos = w.low, w.pos
        t.morph = {f for f in w.feats if f in MORPH}
        if low == w.lemma:
            t.morph.add("base")
        lx = t.lex
        lx |= {name for tag, name in (("noun", "can_noun"), ("verb", "can_verb"), ("adj", "can_adj"),
                                      ("adv", "can_adv"), ("det", "det"), ("art", "art"), ("num", "num"))
               if tag in pos}
        if "pron" in pos:
            lx.add("posspron" if low in POSSESSIVE else "pron")
            if low == "her":
                lx.add("pron")
        if low in DEMONSTRATIVE:
            lx |= {"demo", "det"}
        if low in PLURAL_DET:
            lx.add("pldet")
        if "conj" in pos:
            lx.add("conj")
            if low not in JOIN_EXCEPT:
                lx.add("joinconj")
        if low in L("cases"):
            lx.add("casep"); t.case_of = L("cases")[low]
        if low in L("postpositions"):
            lx.add("postp")
        lx |= {f for f, ok in (("of", low == "of"), ("to", low == "to"), ("there", low == "there"),
                                ("time", w.lemma in TIME), ("and", low == "and"), ("comma", low == ","),
                                ("close", low in ".!?;:"), ("q", low == "?"), ("be_pres", low in {"am", "is", "are"}),
                                ("be_past", low in {"was", "were"}), ("be_base", low in {"be", "been", "being"}),
                                ("have", low in HAVE), ("do", low in DO), ("fut", low in FUTURE),
                                ("can", MODAL.get(low) == "pa"), ("must", MODAL.get(low) == "tel"),
                                ("neg", low in NEG_WORDS), ("aux_past", low in {"was", "were", "had", "did"})) if ok}
        if lx & {"be_pres", "be_past", "be_base", "have", "do", "fut", "can", "must", "neg"}:
            lx -= {"can_noun", "can_verb", "can_adj", "can_adv"}
        if "name" in pos or w.name or "num" in pos or (w.lemma not in tr_english(tr) and not lx & {"comma", "close"}):
            t.slot = sum(1 for x in toks if x.slot >= 0)
            lx.add("slotword")
            if "name" in pos or w.name:
                lx.add("name")
                t.slot_text = w.name or w.text.removesuffix("'s")
            elif "num" in pos and w.value is not None:
                t.slot_text = tr.u.number(w.value)
            elif "ord" in w.feats and w.value is not None:
                t.slot_text = tr.u.ordinal(w.value)
            else:
                t.slot_text = tr.u.coin(w.lemma)
        toks.append(t)
    if not toks[-1].lex & {"close"}:  # an unmarked end still closes the clause, but says nothing
        toks.append(Token(Word(".", ".", ".", {"punct"}), ".", {"close", "synth"}))
    if len(toks) > P:
        raise ValueError(f"sentence longer than {P - 1} tokens: {s!r}")
    if sum(1 for x in toks if x.slot >= 0) > SLOTS:
        raise ValueError(f"more than {SLOTS} names, figures and unknown words: {s!r}")
    return toks


_ENGLISH: dict[int, set[str]] = {}


def tr_english(tr: Translator) -> set[str]:
    key = id(tr.u)
    if key not in _ENGLISH:
        _ENGLISH[key] = set(Vocab.build(tr.u).english)
    return _ENGLISH[key]


def join(u: Urun, root: str, *, neg: bool, pl: bool, deriv: str, tense: str, case: str, gloss: str) -> tuple[str, str]:
    """One output word from its root and endings, in the reference's order: (not) stem, plural, derivation, tense,
    case."""
    g = u.g
    text = u.negate(root) if neg else root
    gl = ("NEG-" if neg else "") + gloss
    for on, end, tag in ((pl, g["plural"], "PL"), (deriv == "ptcp", g["participle"], "PTCP"),
                         (deriv == "adv", g["adverb"], "ADV"), (deriv == "cmp", g["comparative"], "CMP"),
                         (deriv == "sup", g["superlative"], "SUP"), (deriv == "ger", g["gerund"], "GER"),
                         (deriv == "ord", g.get("ordinal", "ta"), "ORD"), (tense == "past", g["past"], "PAST"),
                         (tense == "fut", g["future"], "FUT"), (tense == "imp", g["imperative"], "IMP")):
        if on:
            text, gl = u.affix(text, end), gl + "-" + tag
    if case != "none":
        text, gl = u.affix(text, g["cases"][case]), gl + "-" + case.upper()
    return text, gl
