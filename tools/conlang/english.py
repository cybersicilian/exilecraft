"""The English side, the same for every language: closed-class words, irregular forms, numbers, and a small
morphological analyser that reads a word into its lemma, its possible word classes and its marks (past, plural, 's).

Which classes a word can take is asked of `known(section, lemma)`: the caller answers from the language's own
vocabulary and, for the closed classes, from CLOSED, so the same English reads the same way whatever language it
is going into."""
from __future__ import annotations

import re
from dataclasses import dataclass, field
from typing import Callable

BE = {"am", "is", "are", "was", "were", "be", "been", "being"}
HAVE = {"has", "have", "had"}
DO = {"do", "does", "did"}
FUTURE = {"will", "shall", "would"}
MODAL = {"can": "can", "could": "can", "may": "can", "might": "can", "must": "must", "should": "must"}
NEG = {"not", "never"}
# adverbs that say how the speaker knows: a language with evidential.X says them as the finite word's ending instead
EVIDENCE = {"plainly": "direct", "visibly": "direct", "apparently": "inferred", "evidently": "inferred",
            "seemingly": "inferred", "reportedly": "reported", "allegedly": "reported", "supposedly": "reported"}
ARTICLES = {"the", "a", "an"}
AUX = BE | HAVE | DO | FUTURE | set(MODAL) | NEG
TIME = {"year", "day", "night", "spring", "summer", "autumn", "winter", "morning", "evening", "dawn", "dusk",
        "season", "month", "time", "week", "hour"}
PRONOUNS = ["i", "me", "my", "mine", "we", "us", "our", "ours", "you", "your", "yours", "he", "him", "his", "she",
            "her", "hers", "it", "its", "they", "them", "their", "theirs", "who", "whom", "whose", "what", "this",
            "these", "that", "those"]
PERSON = {"i": "1sg", "me": "1sg", "we": "1pl", "us": "1pl", "you": "2sg", "he": "3sg", "him": "3sg", "she": "3sg",
          "her": "3sg", "it": "3sg", "they": "3pl", "them": "3pl", "this": "3sg", "that": "3sg", "these": "3pl",
          "those": "3pl", "who": "3sg", "what": "3sg"}   # "you" is read as singular
POSSESSIVE = {"my", "his", "her", "their", "our", "your", "its", "whose"}
DEMONSTRATIVE = {"this", "that", "these", "those"}
DETERMINERS = ["all", "every", "each", "many", "much", "few", "some", "no", "none", "other", "another", "same",
               "both", "any"]
PLURAL_DET = {"these", "those", "many", "all", "few", "some", "both"}
CONJUNCTIONS = ["and", "but", "or", "if", "when", "while", "because", "so", "then", "until", "though", "although",
                "nor", "before", "after", "since", "where", "which", "who", "that"]
JOIN_EXCEPT = {"that", "who", "which", "where"}
REPORT = {"say", "tell", "know", "think", "hope", "fear", "remember", "forget", "hear", "learn", "write", "dream",
          "believe", "swear", "promise", "warn", "find", "feel"}  # verbs whose object may be a clause without "that"
PREPOSITIONS = ["of", "in", "at", "on", "into", "to", "toward", "towards", "onto", "from", "out", "with", "by",
                "under", "beneath", "below", "over", "above", "beside", "before", "after", "behind", "among",
                "between", "through", "around", "round", "across", "without", "about", "against", "until", "since",
                "near", "beyond", "outside", "for", "like", "along", "past", "upon", "inside", "within"]
ADVERBS = ["here", "there", "now", "then", "always", "ever", "never", "still", "yet", "again", "only", "very", "too",
           "also", "away", "down", "up", "back", "once", "together", "soon", "where", "when", "why", "how"]
CLOSED = {"pronouns": PRONOUNS, "determiners": DETERMINERS, "conjunctions": CONJUNCTIONS,
          "adpositions": PREPOSITIONS, "adverbs": ADVERBS}

IRREGULAR_PAST = {
    "went": "go", "came": "come", "took": "take", "gave": "give", "left": "leave", "kept": "keep", "made": "make",
    "built": "build", "found": "find", "lost": "lose", "saw": "see", "heard": "hear", "knew": "know", "said": "say",
    "told": "tell", "wrote": "write", "fell": "fall", "rose": "rise", "ate": "eat", "drank": "drink", "ran": "run",
    "stood": "stand", "sat": "sit", "slept": "sleep", "woke": "wake", "grew": "grow", "burnt": "burn", "dug": "dig",
    "rang": "ring", "sang": "sing", "taught": "teach", "learnt": "learn", "fought": "fight", "hid": "hide",
    "led": "lead", "held": "hold", "brought": "bring", "thought": "think", "felt": "feel", "began": "begin",
    "became": "become", "put": "put", "set": "set", "let": "let", "met": "meet", "sent": "send", "spoke": "speak",
    "lay": "lie", "laid": "lay", "had": "have", "did": "do", "cut": "cut", "cast": "cast", "read": "read",
    "sank": "sink", "hung": "hang", "hanged": "hang", "slew": "kill", "swore": "swear", "shut": "shut",
    "felled": "fell", "bore": "bear", "flew": "fly", "drew": "draw", "chose": "choose", "broke": "break",
    "threw": "throw", "won": "win", "struck": "strike", "sought": "seek",
    "bought": "buy", "caught": "catch", "dreamt": "dream", "fed": "feed", "meant": "mean",
    "rode": "ride", "shone": "shine", "shot": "shoot", "sold": "sell", "spent": "spend", "stole": "steal",
    "swam": "swim", "tore": "tear", "understood": "understand", "wore": "wear", "wove": "weave", "forgot": "forget",
    "froze": "freeze", "drove": "drive", "bit": "bite", "blew": "blow", "bled": "bleed", "fled": "flee",
}
IRREGULAR_PART = {
    "gone": "go", "taken": "take", "given": "give", "done": "do", "seen": "see", "known": "know", "written": "write",
    "fallen": "fall", "risen": "rise", "eaten": "eat", "drunk": "drink", "grown": "grow", "sung": "sing",
    "rung": "ring", "forgotten": "forget", "hidden": "hide", "spoken": "speak", "become": "become", "begun": "begin",
    "born": "bear", "borne": "bear", "sunk": "sink", "woken": "wake", "slain": "kill", "sworn": "swear", "flown": "fly",
    "drawn": "draw", "chosen": "choose", "broken": "break", "thrown": "throw", "stolen": "steal",
    "swum": "swim", "torn": "tear", "worn": "wear", "woven": "weave", "frozen": "freeze", "driven": "drive",
    "ridden": "ride", "bitten": "bite", "blown": "blow",
}
NUMBER_WORDS = {
    "zero": 0, "one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9,
    "ten": 10, "eleven": 11, "twelve": 12, "thirteen": 13, "fourteen": 14, "fifteen": 15, "sixteen": 16,
    "seventeen": 17, "eighteen": 18, "nineteen": 19, "twenty": 20, "thirty": 30, "forty": 40, "fifty": 50,
    "sixty": 60, "seventy": 70, "eighty": 80, "ninety": 90, "hundred": 100, "thousand": 1000, "dozen": 12,
    "score": 20,
}
ORDINAL_WORDS = {"second": 2, "third": 3, "fourth": 4, "fifth": 5, "sixth": 6, "seventh": 7, "eighth": 8,
                 "ninth": 9, "tenth": 10, "eleventh": 11, "twelfth": 12, "thirteenth": 13, "fourteenth": 14,
                 "fifteenth": 15, "sixteenth": 16, "seventeenth": 17, "eighteenth": 18, "nineteenth": 19,
                 "twentieth": 20, "thirtieth": 30, "fortieth": 40, "fiftieth": 50, "sixtieth": 60, "hundredth": 100}
TOKEN = re.compile(r"\u0001\d+\u0001|[A-Za-z]+(?:'[A-Za-z]+|(?<=s)'(?![A-Za-z]))?|\d+|[^\sA-Za-z\d]")  # kings'
# word forms that are no rule's: a plural, a comparative or superlative is its lemma plus a mark, never a new word
IRREGULAR_PLURAL = {"children": "child", "men": "man", "women": "woman", "mice": "mouse", "lice": "louse",
                    "feet": "foot", "teeth": "tooth", "geese": "goose", "oxen": "ox", "dice": "die",
                    "brethren": "brother", "kine": "cow"}
IRREGULAR_DEGREE = {"better": ("good", "cmp"), "best": ("good", "sup"), "worse": ("bad", "cmp"),
                    "worst": ("bad", "sup"), "farther": ("far", "cmp"), "farthest": ("far", "sup"),
                    "further": ("far", "cmp"), "furthest": ("far", "sup"), "elder": ("old", "cmp"),
                    "eldest": ("old", "sup"), "lesser": ("little", "cmp"), "least": ("little", "sup")}
_LEXEMES: set[str] | None = None


def lexeme(word: str) -> bool:
    """Is this an English word (the embedding's vocabulary, embed/nano.npz)? Says which stem an unknown form has:
    "mightier" is not a word of its own but "mighty" is, while "tower" is one ("tow" + -er is no reading of it)."""
    global _LEXEMES
    if _LEXEMES is None:
        from pathlib import Path
        f = Path(__file__).resolve().parent / "embed" / "nano.npz"
        try:
            import numpy as np
            _LEXEMES = set(np.load(f)["words"].tolist())
        except (OSError, KeyError):
            _LEXEMES = set()
    return word in _LEXEMES


@dataclass
class Word:
    text: str
    low: str
    lemma: str
    pos: set[str]                                   # noun verb adj adv pron det num name prep conj aux art punct
    feats: set[str] = field(default_factory=set)    # past part ing pl gen cmp sup 3s ly ord
    value: int | None = None
    name: str | None = None                         # a fixed name in the language standing for this phrase


Known = Callable[[str, str], bool]


def classify(text: str, first: bool, known: Known) -> Word:
    """One English word: lemma, possible classes, marks. `first`: it opens a sentence (so a capital is no name)."""
    low = text.lower()
    w = Word(text, low, low, set())
    if low.isdigit():
        w.pos, w.value = {"num"}, int(low)
        return w
    if low in NUMBER_WORDS:
        w.pos, w.value = {"num"}, NUMBER_WORDS[low]
    if low in ORDINAL_WORDS:
        w.pos.add("adj"); w.feats.add("ord"); w.value = ORDINAL_WORDS[low]
    if low in ARTICLES:
        w.pos.add("art")
    for sec, tag in (("pronouns", "pron"), ("determiners", "det"), ("conjunctions", "conj"),
                     ("adpositions", "prep"), ("adverbs", "adv")):
        if known(sec, low):
            w.pos.add(tag)
    if low in AUX:
        w.pos.add("aux")
    if low in IRREGULAR_PAST:
        w.pos.add("verb"); w.lemma = IRREGULAR_PAST[low]; w.feats |= {"past", "part"}
    if low in IRREGULAR_PART:
        w.pos.add("verb"); w.lemma = IRREGULAR_PART[low]; w.feats.add("part")
    base = low[:-2] if low.endswith(("'s", "s'")) else low  # the children's, the men's
    if base in IRREGULAR_PLURAL:
        w.pos.add("noun"); w.lemma = IRREGULAR_PLURAL[base]; w.feats |= {"pl"} | ({"gen"} if base != low else set())
        return w
    if low in IRREGULAR_DEGREE:
        w.pos.add("adj"); w.lemma, deg = IRREGULAR_DEGREE[low]; w.feats.add(deg)
        return w
    for sec, tag in (("nouns", "noun"), ("verbs", "verb"), ("adjectives", "adj")):
        if known(sec, low):
            w.pos.add(tag)
    if not (w.pos - {"aux"}) or (w.pos <= {"noun", "verb", "adj"} and "verb" not in w.pos):
        _inflected(w, known)
    if not w.pos:
        if text[0].isupper() and not (first and lexeme(low)):  # a capitalised word nobody knows is a name, even
            # first, unless it opens the sentence and is an English word ("Nothing was old.")
            w.pos.add("name")
            if low.endswith(("'s", "s'")):  # "Einhar's oak": a name owns in the genitive too (Urun Einharun ruk)
                w.feats.add("gen")
            return w
        _unknown(w)
    if text[0].isupper() and not first and "name" not in w.pos and "pron" not in w.pos and low != "i":
        if not any(known(s, low) for s in ("nouns", "verbs", "adjectives")) and w.lemma == low:
            w.pos, w.feats = {"name"}, set()
    return w


def _near(a: str, b: str) -> float:
    """How close two English words are in the embedding (embed/semantics.py), 0 when it is missing."""
    try:
        import sys
        from pathlib import Path
        sys.path.insert(0, str(Path(__file__).resolve().parent / "embed"))
        import semantics
        return semantics.similarity(a, b) if semantics.available() else 0.0
    except ImportError:
        return 0.0


def _stem(low: str, n: int, *extra: str) -> str:
    """The English word a form most likely comes from, among its possible stems (-n letters, a doubled consonant
    undone, an e put back, the extras): the one nearest the form in the embedding ("latest": late, not lat)."""
    base = low[:-n]
    cands = [c for c in dict.fromkeys((base, base[:-1] if len(base) > 2 and base[-1] == base[-2] else "",
                                       base + "e", *extra)) if c and lexeme(c)]
    return max(cands, key=lambda c: _near(low, c)) if len(cands) > 1 else (cands[0] if cands else "")


def _unknown(w: Word) -> None:
    """A word the language lacks: its lemma and marks from English alone, so it is coined once per lemma
    ("prince's" is the prince's, "mightier" is mighty's comparative, "nothing" stays a word). A form that is a
    word of its own ("hunter", "water") is a comparative only when its stem is no verb ("hunting") and the
    embedding puts the two close ("greater", "older")."""
    low = w.low
    if low.endswith("'s") or low.endswith("s'"):
        w.pos.add("noun"); w.lemma = low[:-2]
        w.feats |= {"gen"} | ({"pl"} if low.endswith("s'") else set())
        return
    if low.endswith("ly") and len(low) > 4:
        w.pos.add("adv"); w.lemma = _stem(low, 2, low[:-3] + "y") or low[:-2]
        return
    for end, feats, tag in (("ied", {"past", "part"}, "verb"), ("ed", {"past", "part"}, "verb"), ("ing", {"ing"}, "verb"),
                            ("ier", {"cmp"}, "adj"), ("er", {"cmp"}, "adj"), ("iest", {"sup"}, "adj"),
                            ("est", {"sup"}, "adj")):
        if not low.endswith(end) or len(low) <= len(end) + 1:
            continue
        y = low[:-len(end)] + "y"  # mightier: mighty, before "might"
        stem = (y if lexeme(y) else _stem(low, len(end))) if end.startswith("i") else _stem(low, len(end))
        if stem and tag == "adj" and (lexeme(stem + "ing") or (lexeme(low) and _near(low, stem) < 0.5)):
            continue
        if stem:
            w.pos.add(tag); w.lemma = stem; w.feats |= feats
            return
    w.pos.add("noun")
    if low.endswith("s") and not low.endswith("ss") and len(low) > 3:
        stem = _stem(low, 1) if not low.endswith("es") else (_stem(low, 2) or _stem(low, 1))
        if stem or not lexeme(low):
            w.lemma = stem or low[:-1]; w.feats.add("pl")


def _inflected(w: Word, known: Known) -> None:
    low = w.low
    tries: list[tuple[str, set[str], str]] = []
    if low.endswith("'s"):
        tries.append((low[:-2], {"gen"}, "noun"))
    if low.endswith("s'"):
        tries.append((low[:-2], {"pl", "gen"}, "noun"))
    if low.endswith("ies"):
        tries += [(low[:-3] + "y", {"pl"}, "noun"), (low[:-3] + "y", {"3s"}, "verb")]
    if low.endswith("es"):
        tries += [(low[:-2], {"pl"}, "noun"), (low[:-2], {"3s"}, "verb")]
    if low.endswith("s") and not low.endswith("ss"):
        tries += [(low[:-1], {"pl"}, "noun"), (low[:-1], {"3s"}, "verb")]
    if low.endswith("ied"):
        tries.append((low[:-3] + "y", {"past", "part"}, "verb"))
    if low.endswith("ed"):
        for base in (low[:-2], low[:-1], low[:-3]):
            tries.append((base, {"past", "part"}, "verb"))
        tries.append((low[:-1], {"part"}, "adj"))
    if low.endswith("ing"):
        for base in (low[:-3], low[:-3] + "e", low[:-4]):
            tries.append((base, {"ing"}, "verb"))
    if low.endswith("er"):
        tries += [(low[:-2], {"cmp"}, "adj"), (low[:-1], {"cmp"}, "adj"), (low[:-3], {"cmp"}, "adj")]
    if low.endswith("est"):
        tries += [(low[:-3], {"sup"}, "adj"), (low[:-2], {"sup"}, "adj"), (low[:-4], {"sup"}, "adj")]
    if low.endswith("ly"):
        tries += [(low[:-2], {"ly"}, "adj"), (low[:-3] + "y", {"ly"}, "adj")]
    sec = {"noun": "nouns", "verb": "verbs", "adj": "adjectives"}
    for base, feats, tag in tries:
        if known(sec[tag], base) or (tag == "verb" and base in IRREGULAR_PAST.values()):
            w.pos.add("adv" if tag == "adj" and "ly" in feats else tag)
            w.lemma, w.feats = base, w.feats | feats
            if tag == "noun" and "pl" in feats and known("verbs", base):
                w.pos.add("verb"); w.feats.add("3s")
            return


def _strip(low: str, n: int) -> str:
    base = low[:-n]
    return base[:-1] if len(base) > 2 and base[-1] == base[-2] else base


MULTIPLIERS = {"hundred", "thousand", "dozen", "score"}


def english_number(words: list[str]) -> int | None:
    """'two hundred', 'fifty nine', 'two dozen', '59' to a figure; None if they aren't a number."""
    if len(words) == 1 and words[0].isdigit():
        return int(words[0])
    total, cur = 0, 0
    for w in words:
        w = w.lower()
        if w in ("and", "a", "-"):
            continue
        if w not in NUMBER_WORDS:
            return None
        v = NUMBER_WORDS[w]
        if w in MULTIPLIERS:
            cur = max(cur, 1) * v
            if w == "thousand":
                total, cur = total + cur, 0
        else:
            cur += v
    return total + cur


def _continues(prev: str, w: str) -> bool:
    """Does number word `w` carry on the number `prev` ended, as English says them? 'forty' then 'four', 'four'
    then 'hundred', 'hundred' then anything, 'hundred' then 'thousand'; never 'two' then 'three'."""
    pv, v = NUMBER_WORDS[prev], NUMBER_WORDS[w]
    if w in MULTIPLIERS:
        return prev not in MULTIPLIERS or (prev == "hundred" and w == "thousand")
    if prev in MULTIPLIERS:
        return True
    return 20 <= pv <= 90 and pv % 10 == 0 and 1 <= v <= 9


def join_degree(words: list[Word]) -> list[Word]:
    """"more mighty", "most mighty": the adjective's comparative or superlative; "more" itself is not said."""
    out: list[Word] = []
    for i, w in enumerate(words):
        nxt = words[i + 1] if i + 1 < len(words) else None
        if w.low in ("more", "most") and nxt and "adj" in nxt.pos and not nxt.feats & {"cmp", "sup"}:
            nxt.feats.add("cmp" if w.low == "more" else "sup")
            continue
        out.append(w)
    return out


def join_numbers(words: list[Word]) -> list[Word]:
    """A run of number words into one figure: 'one hundred and forty-four' is 144, as '144' is."""
    out: list[Word] = []
    i = 0
    while i < len(words):
        w = words[i]
        if "num" not in w.pos or w.low.isdigit() or w.low not in NUMBER_WORDS:
            out.append(w)
            i += 1
            continue
        run, last, j = [w.low], w.low, i + 1
        while j < len(words):
            nxt = words[j]
            if nxt.low in ("and", "-") and j + 1 < len(words) and words[j + 1].low in NUMBER_WORDS \
                    and _continues(last, words[j + 1].low) and (nxt.low == "-" or last in MULTIPLIERS):
                j += 1
                continue
            if nxt.low in NUMBER_WORDS and "num" in nxt.pos and _continues(last, nxt.low):
                run.append(nxt.low)
                last = nxt.low
                j += 1
                continue
            break
        w.value = english_number(run)
        w.low = " ".join(run)
        out.append(w)
        i = j
    return out


def guess_pos(lemma: str) -> str:
    """A best guess at an open-class word's class, for a vocabulary list that doesn't say."""
    if lemma in IRREGULAR_PAST.values() or lemma in IRREGULAR_PART.values():
        return "verb"
    if lemma.endswith(("ous", "ful", "less", "ive", "ic", "ish", "able", "ible", "al", "en")) and len(lemma) > 4:
        return "adj"
    if lemma.endswith("ly"):
        return "adv"
    if lemma.endswith(("ize", "ise", "ify", "ate")):
        return "verb"
    return "noun"
