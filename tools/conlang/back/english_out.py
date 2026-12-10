"""English spelling for the reverse network: the network decides each word's lemma, form, agreement and the small
words in front of it (auxiliary, "not", preposition, "the"); this only spells them, the same for every language.
English's irregular forms come from english.py, read backwards."""
from __future__ import annotations

from dataclasses import dataclass

from english import IRREGULAR_PART, IRREGULAR_PAST

FORMS = ["base", "pl", "past", "part", "pres", "ing", "cmp", "sup", "ly", "obj", "dpl"]
AGR = ["", "1s", "3s", "pl"]
AUX = ["", "do", "did", "will", "be", "was", "have", "had", "will be", "will have"]
EVID_WORD = {"direct": "plainly", "inferred": "apparently", "reported": "reportedly"}  # how the speaker knows
OBJ = {"i": "me", "we": "us", "he": "him", "she": "her", "they": "them", "who": "whom"}
PLURAL = {"man": "men", "woman": "women", "child": "children", "foot": "feet", "tooth": "teeth", "mouse": "mice",
          "goose": "geese", "person": "people", "ox": "oxen", "sheep": "sheep", "deer": "deer", "fish": "fish",
          "people": "peoples", "wolf": "wolves", "knife": "knives", "leaf": "leaves", "life": "lives",
          "wife": "wives", "half": "halves", "loaf": "loaves", "thief": "thieves", "shelf": "shelves"}
PAST = {}
for _form, _lemma in IRREGULAR_PAST.items():
    PAST.setdefault(_lemma, _form)
PART = dict(PAST)
for _form, _lemma in IRREGULAR_PART.items():
    PART[_lemma] = _form
PAST.update({"burn": "burned", "learn": "learned", "dream": "dreamed", "hang": "hung", "lie": "lay", "kill": "killed",
             "bear": "bore"})
PART.update({"burn": "burned", "learn": "learned", "dream": "dreamed", "hang": "hung", "lie": "lain",
             "kill": "killed", "bear": "borne"})
VOWELS = "aeiou"


@dataclass
class Out:
    lemma: str
    form: str = "base"
    agr: str = ""
    aux: str = ""
    neg: bool = False         # "not" after the auxiliary
    prep: str = ""
    art: bool = False
    neg_after: bool = False   # "was not", "can not"
    cop_after: bool = False   # "is" / "are" after the word (a clause whose copula the language leaves out)
    comma: bool = False       # a comma before the word (a clause after a subordinate one)
    after: str = ""           # a word said after it (a time noun's date: "year 59")
    indef: bool = False       # "a" or "an" in front
    evid: str = ""            # "reportedly" and the like, in front of the verb group (an evidential ending)
    two: str = ""             # a dual with no count of its own: "two" before a noun, after a pronoun ("we two")
    poss: bool = False        # the owner said in front: "the prince's", "the kings'"


def spell(o: Out) -> list[str]:
    out: list[str] = [","] if o.comma else []
    if o.evid:
        out.append(o.evid)
    if o.aux:
        out.append(_aux(o.aux, o.agr))
    if o.neg:
        out.append("not")
    if o.prep:
        out.append(o.prep)
    w = word(o.lemma, o.form, o.agr)
    if o.art:
        out.append("the")
    elif o.indef:
        out.append("an" if w[:1].lower() in "aeiou" else "a")
    if o.poss:
        w += "'" if o.form == "pl" and w.endswith("s") else "'s"
    out += ["two", w] if o.two == "before" else [w, "two"] if o.two == "after" else [w]
    if o.after:
        out.append(o.after)
    if o.neg_after:
        out.append("not")
    if o.cop_after:
        out.append(_aux("be", o.agr))
    return out


def possessives(words: list[tuple[Out, bool, bool]]) -> list[Out]:
    """English says a lone owner in front (#2195): "the hall of the prince" -> "the prince's hall". Each entry is
    (word, is_noun, is_owner), an owner being a noun the language marks as the possessor. Only a one-word owner
    ("the prince", "Einhar") straight after its noun moves, and an owner with an owner of its own keeps its "of"
    ("the hall of the north's king"); the noun's phrase gives up its "the" and its preposition to the owner, which opens it."""
    out = [w for w, _, _ in words]
    for k in range(len(words) - 1, 0, -1):
        o, _, owner = words[k]
        nested = k + 1 < len(words) and words[k + 1][2]
        if not owner or nested or o.prep != "of" or o.indef or o.two or o.after or o.aux or o.neg:
            continue
        head, head_noun, _ = words[k - 1]
        if not head_noun or head.poss or o.cop_after:
            continue
        if not (o.art or o.lemma[:1].isupper()):  # "the prince", or a name ("Einhar")
            continue
        j = k - 1  # the head phrase opens with "the": on the noun, or on up to two words just in front of it
        while not out[j].art and j > max(k - 3, 0) and not out[j].prep and not words[j - 1][1]:
            j -= 1
        first = out[j]
        if not first.art or first.aux or first.neg or first.evid or any(x.prep or x.aux for x in out[j + 1:k]):
            continue
        o.poss, o.prep, o.comma = True, first.prep, first.comma
        first.art, first.prep, first.comma = False, "", False
        out.insert(j, out.pop(k))
        words.insert(j, words.pop(k))
    return out


def _aux(aux: str, agr: str) -> str:
    if aux == "do":
        return "does" if agr == "3s" else "do"
    if aux == "be":
        return {"1s": "am", "pl": "are"}.get(agr, "is")
    if aux == "was":
        return "were" if agr == "pl" else "was"
    if aux == "have":
        return "has" if agr in ("3s", "") else "have"
    return aux


def word(lemma: str, form: str, agr: str = "") -> str:
    if lemma.startswith("<") and form in ("cmp", "sup"):  # a coined adjective nobody has read: "more <kurhol>"
        return ("more " if form == "cmp" else "most ") + lemma
    if not lemma or not lemma[0].isalpha() or lemma.startswith("<"):
        return lemma
    if lemma == "be":
        return {"past": "were" if agr == "pl" else "was", "part": "been", "ing": "being",
                "pres": {"1s": "am", "pl": "are"}.get(agr, "is")}.get(form, "be")
    if form == "dpl":  # a determiner before a plural: only the demonstratives change
        return {"this": "these", "that": "those"}.get(lemma, lemma)
    if form == "pl":
        return PLURAL.get(lemma) or _s(lemma)
    if form == "pres":
        return _s(lemma) if agr in ("3s", "") else lemma
    if form == "past":
        return PAST.get(lemma) or _ed(lemma)
    if form == "part":
        return PART.get(lemma) or _ed(lemma)
    if form == "ing":
        return _ing(lemma)
    if form in ("cmp", "sup"):
        end = "er" if form == "cmp" else "est"
        if len(lemma) > 6:
            return ("more " if form == "cmp" else "most ") + lemma
        if lemma.endswith("e"):
            return lemma + end[1:]
        if lemma.endswith("y") and lemma[-2:-1] not in VOWELS:
            return lemma[:-1] + "i" + end
        return (lemma + lemma[-1] if _cvc(lemma) else lemma) + end
    if form == "ly":
        if lemma.endswith("y"):
            return lemma[:-1] + "ily"
        if lemma.endswith("le"):
            return lemma[:-1] + "y"
        return lemma + "ly"
    if form == "obj":
        return OBJ.get(lemma, lemma)
    return "I" if lemma == "i" else lemma


def _s(w: str) -> str:
    if w.endswith(("s", "sh", "ch", "x", "z", "o")):
        return w + "es"
    if w.endswith("y") and w[-2:-1] not in VOWELS:
        return w[:-1] + "ies"
    return w + "s"


def _ed(w: str) -> str:
    if w.endswith("e"):
        return w + "d"
    if w.endswith("y") and w[-2:-1] not in VOWELS:
        return w[:-1] + "ied"
    return (w + w[-1] if _cvc(w) else w) + "ed"


def _ing(w: str) -> str:
    if w.endswith("ie"):
        return w[:-2] + "ying"
    if w.endswith("e") and not w.endswith("ee"):
        return w[:-1] + "ing"
    return (w + w[-1] if _cvc(w) else w) + "ing"


def _cvc(w: str) -> bool:
    """One short syllable ending consonant-vowel-consonant doubles its last letter (dig, digging; plan, planned)."""
    groups = sum(1 for i, c in enumerate(w) if c in VOWELS and (i == 0 or w[i - 1] not in VOWELS))
    return groups == 1 and len(w) >= 3 and w[-1] not in VOWELS + "wxy" and w[-2] in VOWELS and w[-3] not in VOWELS


WH = {"what", "whom", "who", "where", "when", "why", "how"}
AUX_FIRST = {"do", "does", "did", "will", "can", "must", "is", "are", "am", "was", "were", "has", "have", "had"}


def front_wh(words: list[str]) -> list[str]:
    """English fronts a question word (#2203), whatever the language does (wh.at): "did the king build what?" ->
    "what did the king build?". Only a question that opens with its auxiliary, and only a bare question word."""
    if len(words) < 3 or words[-1] != "?" or words[0].split()[0].lower() not in AUX_FIRST:
        return words
    k = next((i for i in range(1, len(words) - 1) if words[i].lower() in WH), None)
    return words if k is None else [words[k]] + words[:k] + words[k + 1:]


def render(words: list[str]) -> str:
    out = ""
    for w in words:
        if not w:
            continue
        if out and w not in ".,;:!?":
            out += " "
        out += w
    return out[:1].upper() + out[1:]
