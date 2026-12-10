"""Tokens in for the compiled translator, and the vocabularies its one-hots run over.

Each English word is one token: a lemma (one-hot over every English word the language knows), subword marks (past,
plural, 's ...) and lexical bits (the word's classes, which is what a token embedding holds). Names, figures and
words the language lacks go in slots whose text is fixed outside the network (a name is kept or swapped for the
language's own, a figure is said in the language's base, an unknown word is coined): the network decides only
where a slot goes and which endings it takes."""
from __future__ import annotations

import re
from dataclasses import dataclass, field

import words as W
from english import (BE, CLOSED, DEMONSTRATIVE, DO, EVIDENCE, FUTURE, HAVE, JOIN_EXCEPT, MODAL, NEG, PERSON, PLURAL_DET,
                     POSSESSIVE, REPORT, TIME, TOKEN, Word, classify, join_degree, join_numbers)
from spec import SECTIONS, Spec

P = 32       # positions per sentence, the BOS included
SLOTS = 12   # names, figures and unknown words per sentence
TENSES = ["none", "past", "fut", "imp"]
DERIVS = ["none", "ptcp", "adv", "cmp", "sup", "ger", "ord"]
DEFS = ["none", "def", "indef"]   # an article said as an ending
ASPECTS = ["none", "prog", "perf"]
EVIDS = ["none", "direct", "inferred", "reported"]
MORPH = ["past", "part", "3s", "pl", "gen", "ing", "cmp", "sup", "ly", "ord", "base"]
LEX = ["can_noun", "can_verb", "can_adj", "can_adv", "pron", "posspron", "det", "pldet", "demo", "conj", "joinconj",
       "casep", "postp", "of", "ofword", "to", "art", "art_def", "art_indef", "num", "name", "there", "time", "and", "comma", "close", "q",
       "be_pres", "be_past", "be_base", "have", "do", "fut", "can", "must", "neg", "aux_past", "slotword", "that_w",
       "report", "two", "both", "evid_direct", "evid_inferred", "evid_reported", "wh", "relw"]
WH = {"who", "whom", "what", "where", "when", "why", "how"}   # question words: where each goes is wh.at
ASKS = {"do", "aux_past", "be_pres", "be_past", "fut", "can", "must", "have"}  # what follows a question adverb
RELW = {"who", "whom", "which"}  # relative pronouns after a noun ("that" too, unless a verb of saying precedes it)
OPEN = ("nouns", "verbs", "adjectives", "adverbs")


@dataclass
class Vocab:
    spec: Spec
    english: list[str]                      # lemma vocabulary
    roots: list[str]                        # output roots (index 0 = nothing)
    reading_root: dict[tuple[str, str], str] = field(default_factory=dict)  # (lemma, section) -> root
    cases: list[str] = field(default_factory=list)

    @classmethod
    def build(cls, s: Spec) -> "Vocab":
        english: set[str] = set(BE | HAVE | DO | FUTURE | set(MODAL) | NEG | {"the", "a", "an", ",", "."})
        rr: dict[tuple[str, str], str] = {}
        for sec in SECTIONS:
            english.update(s.lex(sec))
            for lemma, root in s.lex(sec).items():
                if not root.startswith("@"):
                    rr[(lemma, sec)] = root
        for lemma in sorted(english):  # (sorted: the same weights under every hash seed) a lemma with no word in the class asked for borrows its other class's word
            have = [x for x in OPEN if (lemma, x) in rr]
            for x in OPEN:
                if (lemma, x) not in rr and have:
                    rr[(lemma, x)] = rr[(lemma, have[0])]
        for p in ".!?;:":
            english.add(p)
            rr[(p, "punct")] = p
        g = s.g
        extra = {g["copula"].get(k, "") for k in ("present", "past", "future")} | set(g["modals"].values())
        extra |= {s.article(k, c)[1] for k in ("definite", "indefinite") for c in [""] + s.g["gender"]["classes"]
                  if s.article(k, c)[0] == "word"}
        roots = [""] + sorted((set(rr.values()) | extra) - {""})
        return cls(s, sorted(english), roots, rr, s.cases())


@dataclass
class Token:
    word: Word | None          # None for BOS
    lemma: str = ""
    lex: set[str] = field(default_factory=set)
    morph: set[str] = field(default_factory=set)
    case_of: str = "none"      # the case a case-preposition gives
    slot: int = -1
    slot_text: str = ""
    gender: str = "none"       # a noun's or pronoun's gender class
    person: str = "none"       # a pronoun's person and number (1sg ... 3pl); nouns get theirs in the network


def sentences(V: Vocab, text: str) -> list[list[Token]]:
    """English text to token rows, a BOS first in each; the language's fixed names become slots."""
    s = V.spec
    names: list[str] = []
    owners: set[int] = set()  # "the Order's hall": a fixed name with 's owns, in the genitive

    def hold(m: re.Match) -> str:
        names.append(s.names[m.group(1)])
        if m.group(2):
            owners.add(len(names) - 1)
        return f"\u0001{len(names) - 1}\u0001"

    keys = sorted(s.names, key=len, reverse=True)
    if keys:
        alts = "|".join(r"\b" + re.escape(k) + r"\b" for k in keys)
        text = re.sub(f"({alts})('s\\b|(?<=s)'(?![A-Za-z]))?", hold, text)
    return [_sentence(V, x.strip(), names, owners) for x in re.split(r"(?<=[.!?;:])\s+|\n+", text.strip())
            if x.strip()]


def comma_relatives(ws: list[Word]) -> list[Word]:
    """"The king, who built the hall, slept": a relative clause set off by commas reads as one without them (the
    commas are never said). The comma between a noun or name and who, whom or which goes, and so does the next comma
    before the sentence ends, which closes the clause (#2964)."""
    out, i = list(ws), 1
    while i < len(out) - 1:
        before, after = out[i - 1], out[i + 1]
        if out[i].low == "," and after.low in RELW and (before.pos & {"noun", "name"} or before.name):
            del out[i]
            j = next((k for k in range(i + 1, len(out)) if out[k].low in ".,!?;:"), None)
            if j is not None and out[j].low == ",":
                del out[j]
        i += 1
    return out


def _sentence(V: Vocab, sent: str, names: list[str], owners: set[int] | frozenset[int] = frozenset()) -> list[Token]:
    s = V.spec
    known = lambda sec, w: s.known(sec, w) or (sec in CLOSED and w in CLOSED[sec] and sec != "adverbs")  # noqa: E731
    raw = TOKEN.findall(sent)
    ws: list[Word] = []
    for i, t in enumerate(raw):
        if t.startswith("\u0001"):
            k = int(t.strip("\u0001"))
            ws.append(Word(t, t, t, {"name"}, {"gen"} if k in owners else set(), name=names[k]))
        elif re.match(r"[A-Za-z\d]", t):
            prev = raw[i - 1] if i else ""
            ws.append(classify(t, i == 0 or prev in '"“(—-', known))
        else:
            ws.append(Word(t, t, "", {"punct"}))
    ws = comma_relatives(join_degree(join_numbers(ws)))
    english = set(V.english)
    toks = [Token(None)]
    for w in ws:
        if w.pos == {"punct"} and w.low not in ".,!?;:":  # quotes, brackets, "<word>" marks: nothing to say
            continue
        t = Token(w, w.lemma or w.low)
        low, pos, lx = w.low, w.pos, set()
        t.morph = {f for f in w.feats if f in MORPH} | ({"base"} if low == w.lemma else set())
        lx |= {name for tag, name in (("noun", "can_noun"), ("verb", "can_verb"), ("adj", "can_adj"),
                                      ("adv", "can_adv"), ("det", "det"), ("art", "art"), ("num", "num")) if tag in pos}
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
        if low == "of":
            lx |= {"casep", "of"}
            t.case_of = s.prep_case("of") or s.role("possessor")
            if s.prep_word("of") or t.case_of == "none":
                lx.add("ofword")
        elif "prep" in pos:
            case = s.prep_case(low)
            if case:
                lx.add("casep"); t.case_of = case
            else:
                lx.add("postp")
        lx |= {f for f, ok in (("to", low == "to"), ("art_def", low == "the"), ("art_indef", low in ("a", "an")), ("there", low == "there"), ("time", w.lemma in TIME),
                                ("and", low == "and"), ("comma", low == ","), ("close", low in ".!?;:"),
                                ("q", low == "?"), ("be_pres", low in {"am", "is", "are"}),
                                ("be_past", low in {"was", "were"}), ("be_base", low in {"be", "been", "being"}),
                                ("have", low in HAVE), ("do", low in DO), ("fut", low in FUTURE),
                                ("can", MODAL.get(low) == "can"), ("must", MODAL.get(low) == "must"),
                                ("neg", low in NEG), ("aux_past", low in {"was", "were", "had", "did"}),
                                ("that_w", low == "that"), ("wh", low in WH), ("relw", low in RELW), ("report", w.lemma in REPORT and "verb" in pos)) if ok}
        if "num" in pos and w.value == 2:  # "two kings", "we two": a dual where the language has one
            lx.add("two")
        if low == "both":
            lx.add("both")
        if s.g["evidential"].get(EVIDENCE.get(low, "")):  # "reportedly": said as the finite word's ending instead
            lx.add("evid_" + EVIDENCE[low])
        if lx & {"be_pres", "be_past", "be_base", "have", "do", "fut", "can", "must", "neg"}:
            lx -= {"can_noun", "can_verb", "can_adj", "can_adv"}
        t.lex = lx
        ofw = "ofword" in lx and not s.prep_word("of")
        if "name" in pos or w.name or "num" in pos or ofw or \
                (t.lemma not in english and not lx & {"comma", "close", "casep", "evid_direct", "evid_inferred",
                                                      "evid_reported"}):
            t.slot = sum(1 for x in toks if x.slot >= 0)
            lx.add("slotword")
            if "name" in pos or w.name:
                lx.add("name")
                t.slot_text = w.name or w.text.removesuffix("'s").removesuffix("'")
            elif "num" in pos and w.value is not None:
                t.slot_text = W.number(s, w.value)
            elif "ord" in w.feats and w.value is not None:
                t.slot_text = W.ordinal(s, w.value)
            else:
                t.slot_text = W.coin(s, w.lemma or w.low)
        toks.append(t)
        if lx & {"can_noun", "pron", "name", "slotword"}:  # what could head a phrase carries its gender
            word = t.slot_text or s.lex("nouns").get(t.lemma, "") or s.lex("pronouns").get(low, "")
            t.gender = s.gender_of(t.lemma if "pron" not in lx else low, word)
        if lx & {"pron", "demo"} and low in PERSON:
            t.person = PERSON[low]
    for a, b in zip(toks[1:], toks[2:]):  # "where did he sleep?": a question adverb, not "where" opening a clause
        if "wh" in a.lex and "can_adv" in a.lex and b.lex & ASKS:
            a.lex -= {"conj", "joinconj"}
    if not toks[-1].lex & {"close"}:  # an unmarked end still closes the clause, but says nothing
        toks.append(Token(Word(".", ".", ".", {"punct"}), ".", {"close", "synth"}))
    if len(toks) > P:
        raise ValueError(f"sentence longer than {P - 1} tokens: {sent!r}")
    if sum(1 for x in toks if x.slot >= 0) > SLOTS:
        raise ValueError(f"more than {SLOTS} names, figures and unknown words: {sent!r}")
    return toks
