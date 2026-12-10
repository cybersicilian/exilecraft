"""What a seed's word list says about its grammar before any sentence is read.

A seed may leave out a declaration its words already imply: a preposition written `of = @gen` names a case, a word
tagged `queen = reine (f)` names a gender, `the = lo` is the definite article, `was = vai` the past copula and
`one = un` ... `nine = nov`, `ten = dek` the digits and the first place word. Each is filled in here, never over a
line the seed states, and every one is reported with the words it came from."""
from __future__ import annotations

import re

from spec import POS_SECTION, SECTIONS, Spec

from infer.switches import stated, with_switches

# an English word in the list, and the switch whose word it gives
FUNCTION_WORDS = {"is": "copula.present", "are": "copula.present", "am": "copula.present", "be": "copula.present",
                  "was": "copula.past", "were": "copula.past", "can": "modal.can", "could": "modal.can",
                  "must": "modal.must", "should": "modal.must", "the": "article.definite",
                  "a": "article.indefinite", "an": "article.indefinite"}
NUMBER_WORDS = {w: i for i, w in enumerate("zero one two three four five six seven eight nine ten eleven twelve "
                                           "thirteen fourteen fifteen sixteen".split())}
NUMBER_WORDS |= {"nought": 0, "naught": 0, "nil": 0, "dozen": 12, "score": 20, "hundred": 100, "gross": 144,
                 "thousand": 1000}
Found = dict[str, tuple[str, str]]   # switch -> (value, where it came from)
SOFT = {"gender.default"}            # a starting value the examples may still overrule, not a settled one


def read(text: str, name: str) -> tuple[Spec, dict[str, str], Found]:
    """The seed as a spec with what its words imply filled in: (spec, the switches it states, what was found)."""
    st = stated(text)
    found: Found = {}
    for case in dict.fromkeys(re.findall(r"=\s*@(\w+)", text)):
        if f"case.{case}" not in st:
            found[f"case.{case}"] = ("", f"named by a preposition (= @{case}); its ending is looked for in the examples")
    tags = _gender_tags(text)
    if tags and "genders" not in st:
        found["genders"] = (" ".join(tags), "tagged on words: " + ", ".join(f"({t})" for t in tags))
    head = "".join(f"# {k}: {v}\n" for k, (v, _) in found.items())
    s = Spec.from_list(head + text, name)
    if "gender.default" not in st and len(s.g["gender"]["classes"]) > 1:
        found |= _default_gender(s)
    more = _function_words(s, st) | _numbers(s, st) | {k: v for k, v in found.items() if k == "gender.default"}
    if more:
        s = with_switches(s, {k: v for k, (v, _) in more.items()})
    return s, st, found | more


def _gender_tags(text: str) -> list[str]:
    """Gender classes the list tags words with, in the order first seen: `queen = reine (f)` (word lists only:
    a culture block's `(f)` is its own business)."""
    out: list[str] = []
    head = ""
    for raw in text.splitlines():
        line = raw.strip()
        m = re.match(r"\[(\w+)\]$", line)
        if m:
            head = m.group(1).lower()
            continue
        if (head and head not in SECTIONS) or line.startswith("#") or "=>" in line or "=" not in line:
            continue
        m = re.search(r"\(([\w ,]+)\)\s*$", line.split("=", 1)[1])
        for t in re.split(r"[ ,]+", m.group(1)) if m else []:
            if t and t.lower() not in POS_SECTION and t.lower() not in SECTIONS and t not in out:
                out.append(t)
    return out


def _default_gender(s: Spec) -> Found:
    """A list tags the exceptions: when some nouns go untagged, they are most likely the class it tags least on
    nouns (Lirenna tags hall and tower (f), so king and sword are m). Soft: the examples may overrule it."""
    nouns = s.lex("nouns")
    if all(en in s.genders for en in nouns):
        return {}
    tally = {c: sum(1 for en in nouns if s.genders.get(en) == c) for c in s.g["gender"]["classes"]}
    least = min(tally, key=lambda c: (tally[c], s.g["gender"]["classes"].index(c)))
    return {"gender.default": (least, f"the nouns left untagged; the list tags {least} least on nouns")}


def _function_words(s: Spec, st: dict[str, str]) -> Found:
    out: Found = {}
    for sec in SECTIONS:
        for en, word in s.lex(sec).items():
            key = FUNCTION_WORDS.get(en)
            if key and key not in st and key not in out and word and not word.startswith("@"):
                out[key] = (word, f"the list's word for \"{en}\"")
    return out


def _numbers(s: Spec, st: dict[str, str]) -> Found:
    """Digits, base, place words and zero from number words in the list: one..k are the digits, so the base is
    k + 1, and the words for base, base^2 ... are the place words."""
    if "digits" in st:
        return {}
    words: dict[int, str] = {}
    for sec in SECTIONS:
        for en, w in s.lex(sec).items():
            if en in NUMBER_WORDS and w and not w.startswith("@"):
                words.setdefault(NUMBER_WORDS[en], w)
    k = 0
    while k + 1 in words:
        k += 1
    base = int(st["base"]) if "base" in st else k + 1
    if k < 1 or base < 2:
        return {}
    why = "the list's number words"
    out: Found = {"digits": (" ".join([words.get(0, "_")] + [words.get(i, "_") for i in range(1, base)]), why)}
    if "base" not in st:
        out["base"] = (str(base), f"one..{k} are words, so it counts in {base}s")
    places = []
    while base ** (len(places) + 1) in words:
        places.append(words[base ** (len(places) + 1)])
    if places and "places" not in st:
        out["places"] = (" ".join(places), why)
    if 0 in words and "zero" not in st:
        out["zero"] = (words[0], why)
    return out
