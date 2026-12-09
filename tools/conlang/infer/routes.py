"""How each grammar switch is found when a seed doesn't state it: one or more Routes per family of
`spec.DEFAULT_GRAMMAR`.

A route names the switches of its family a spec has (`keys`), the values worth trying for one of them (`values`,
from the examples' votes or from the switch's own small domain) and, in words, where the evidence comes from.
`ending` marks switches spelled as -x / x- / +x / x+: the probe (infer/align.py) gives each a stand-in so the
network shows where it would go. The search tries each value with the compiler and keeps what makes the examples
come out better.

The rule (Ian, 2026-12-04): every linguistic feature of a language comes from its seed, stated as a line or
inferred from what the seed holds. So a new switch in DEFAULT_GRAMMAR needs a route here; `uncovered()` names any
that lacks one, and tests/test_infer.py fails on it."""
from __future__ import annotations

import itertools
from dataclasses import dataclass
from typing import Callable

from spec import AFFIXES, ARTICLES, DEFAULT_GRAMMAR, PERSONS, ROLES, VOWELS, Spec

from infer.switches import Votes, get

Move = str | dict[str, str]   # a value for the route's key, or several switches set together (a joint move)
Values = Callable[[Spec, Votes, str], list[Move]]


@dataclass(frozen=True)
class Route:
    family: str                       # the DEFAULT_GRAMMAR key it covers
    keys: Callable[[Spec], list[str]]
    values: Values
    source: str                       # where the evidence is, in words
    order_only: bool = False          # moves words, never spells them: skipped once the roots come in order
    ending: bool = False              # spelled -x, x-, +x or x+: probed with a stand-in


def voted(top: int = 3) -> Values:
    """The best-voted values for a key, and none (an empty value) as the fallback."""
    def values(s: Spec, v: Votes, key: str) -> list[str]:
        return [x for x, _ in sorted((v.get(key) or {}).items(), key=lambda kv: -kv[1])[:top]] + [""]
    return values


def forms(s: Spec, v: Votes, key: str) -> list[str]:
    """Voted values, plus the current sound as each of the four forms (-x, x-, +x, x+)."""
    cur = get(s.g, key).strip("+-")
    alt = [f.format(cur) for f in ("-{}", "{}-", "+{}", "{}+")] if cur else []
    return voted(4)(s, v, key) + alt


def placed(top: int = 4) -> Values:
    """Voted words; the best two also tried with every order of the slot they stand in: a copula or modal word with
    each verb-group order, an article word with `art` at each place in the noun phrase. A word in the wrong place
    reads worse than no word, so word and place are only ever right together."""
    def values(s: Spec, v: Votes, key: str) -> list[Move]:
        words = voted(top)(s, v, key)
        out: list[Move] = list(words)
        if key.count(".") > 1:   # a gendered form stands where its plain form does
            return out
        for w in words[:2]:
            if not w or w.startswith(("+", "-")) or w.endswith(("+", "-")):
                continue
            if key.startswith("article."):
                np_ = [p for p in s.g["np"] if p != "art"]
                out += [{key: w, "np": " ".join(np_[:i] + ["art"] + np_[i:])} for i in range(len(np_) + 1)]
            else:
                out += [{key: w, "verb_group": " ".join(p)} for p in itertools.permutations(["mod", "cop", "V"])]
        return out
    return values


def fixed(*vals: str) -> Values:
    return lambda s, v, key: list(vals)


def _np(s: Spec, v: Votes, key: str) -> list[str]:
    """One part of the noun phrase moved elsewhere; `art` placed anywhere when an article is a word of its own."""
    np_ = list(s.g["np"])
    out = [np_[:i] + ["art"] + np_[i:] for i in range(len(np_) + 1)] \
        if "art" not in np_ and any(s.article(k)[0] == "word" for k in ARTICLES) else []
    for i, j in itertools.permutations(range(len(np_)), 2):
        t = np_[:i] + np_[i + 1:]
        t.insert(j, np_[i])
        out.append(t)
    return list(dict.fromkeys(" ".join(t) for t in out))


def _agree(s: Spec, v: Votes, key: str) -> list[str]:
    cur = s.g["gender"]["agree"]
    return [" ".join(x for x in ("adj", "det", "art", "num") if (x in cur) != (x == flip))
            for flip in ("adj", "det", "art", "num")]


def _classes(s: Spec, v: Votes, key: str) -> list[str]:
    return list(s.g["gender"]["classes"]) + [""]


def _endings(s: Spec) -> list[str]:
    """Gender ending rules worth trying: the last one or two letters of each noun the list doesn't tag."""
    ends = {w[-n:].lower() for en, w in s.lex("nouns").items() if en not in s.genders for n in (1, 2) if len(w) > n}
    return [f"gender.ending.{e}" for e in sorted(ends)]


def _gendered(base: Callable[[Spec], list[str]]) -> Callable[[Spec], list[str]]:
    """Each key and its form per gender class (person.3sg, person.3sg.f)."""
    return lambda s: base(s) + [f"{k}.{c}" for k in base(s) for c in s.g["gender"]["classes"]]


def _of(family: str) -> Callable[[Spec], list[str]]:
    """The keys of a family whose parts DEFAULT_GRAMMAR lists (aspect.progressive, evidential.reported ...)."""
    return lambda s: [f"{family}.{p}" for p in DEFAULT_GRAMMAR.get(family) or {}]


def _cases(s: Spec) -> list[str]:
    """Every case the spec names, and every case a role points at (so a role's case can be found)."""
    return [f"case.{c}" for c in sorted(set(s.g["cases"]) | set(s.g["roles"].values()) - {""})]


def _has_gender(keys: Callable[[Spec], list[str]]) -> Callable[[Spec], list[str]]:
    return lambda s: keys(s) if s.g["gender"]["classes"] else []


ROUTES: tuple[Route, ...] = (
    Route("order", lambda s: ["order"], fixed(*("".join(p) for p in itertools.permutations("SVOX"))),
          "examples: the order the known roots come in", order_only=True),
    Route("np", lambda s: ["np"], _np, "examples: the order of a noun phrase's words", order_only=True),
    Route("adposition", lambda s: ["adposition"], fixed("pre", "post"),
          "examples: a preposition's word before or after its noun", order_only=True),
    Route("verb_group", lambda s: ["verb_group"], fixed(*(" ".join(p) for p in itertools.permutations(
          ["mod", "cop", "V"]))), "examples: modal, copula and verb in order", order_only=True),
    Route("case_on", lambda s: ["case_on"], fixed("phrase_end", "head"),
          "examples: which word of a phrase carries its case"),
    Route("affixes", lambda s: list(AFFIXES), forms, "examples: what is left on known roots (endings, prefixes) "
          "and lone words beside them (particles)", ending=True),
    Route("cases", _cases, forms, "word list (= @case prepositions) names a case; examples give its ending",
          ending=True),
    Route("person", _gendered(lambda s: [f"person.{p}" for p in PERSONS[1:]]), forms,
          "examples: what is left on the finite word by the subject's person", ending=True),
    Route("aspect", _of("aspect"), forms, "examples: what is left on the main verb ('was building')", ending=True),
    Route("evidential", _of("evidential"), forms, "examples: what is left on the finite word when an adverb says "
          "how it is known", ending=True),
    Route("article", _gendered(lambda s: [f"article.{k}" for k in ARTICLES]), placed(),
          "word list (the, a) or examples: a lone word or an ending where English has the or a", ending=True),
    Route("gender", _has_gender(lambda s: [f"gender.{c}" for c in s.g["gender"]["classes"]]), forms,
          "examples: the mark an agreeing word takes", ending=True),
    Route("complement", lambda s: ["complementizer"], forms, "examples: a lone word or ending closing a clause "
          "of saying or knowing", ending=True),
    Route("complement", lambda s: ["complement"], fixed("S", "X", "O", "V", "end"),
          "examples: where a clause of saying or knowing goes"),
    Route("copula", _of("copula"), placed(), "word list (be, was) or examples: a lone word where English has is "
          "or was"),
    Route("modals", lambda s: ["modal.can", "modal.must"], placed(),
          "word list (can, must) or examples: a lone word where English has can or must"),
    Route("question", lambda s: ["question"], voted(3), "examples: a lone word at the start or end of a question"),
    Route("roles", lambda s: [f"role.{r}" for r in ROLES], lambda s, v, k: sorted(s.g["cases"]) + [""],
          "examples: which case an object, owner, time or recipient takes"),
    Route("object", _of("object"), fixed("after", "phrase"), "examples: an object's adjective ('left the hazel "
          "long') said as its own word after the object, or inside the object's phrase"),
    Route("wh", _of("wh"), fixed("in_situ", "front"), "examples: a question word ('what did the king build?') "
          "said where its answer would go, or first in its clause", order_only=True),
    Route("relative", lambda s: ["relative.place"], fixed("after", "before"), "examples: a relative clause ('the "
          "king who built the hall') said after its noun or before it", order_only=True),
    Route("relative", lambda s: ["relative.mark"], forms, "examples: a lone word or ending on the edge of a relative "
          "clause, beside its noun", ending=True),
    Route("plural_with_count", lambda s: ["plural_with_count"], fixed("yes", "no"),
          "examples: a plural ending after a number, or not"),
    Route("pro_drop", lambda s: ["pro_drop"], fixed("yes", "no"), "examples: subject pronouns left out"),
    Route("gender", _has_gender(lambda s: ["gender.default", "agree", "gender_on_noun"] + _endings(s)),
          lambda s, v, k: _agree(s, v, k) if k == "agree" else ["yes", "no"] if k == "gender_on_noun" else
          _classes(s, v, k), "word list (tags) gives the classes; examples the default, the agreeing words and "
          "rules by a noun's ending"),
    Route("sandhi", lambda s: ["link", "glide"], lambda s, v, k: sorted(VOWELS - {"y"}) + [""] if k == "link"
          else list("hywnrvj") + [""], "examples: a vowel or glide between a root and its ending"),
    Route("numbers", lambda s: ["join"] if s.g["numbers"].get("digits") else [], fixed(" ", "_", "-"),
          "word list (one, two ... ten, hundred) gives digits, base and places; examples give the join"),
    Route("families", lambda s: [], fixed(), "stated only: how unknown words are coined (no example shows it)"),
)

# the parts of the fixed-shape families the routes above know; a new part needs its route taught to find it
KNOWN_PARTS = {"gender": {"classes", "default", "marks", "endings", "agree", "on_noun"},
               "complement": {"at", "mark"}, "sandhi": {"link", "glide"}, "question": {"word", "at"},
               "numbers": {"base", "digits", "places", "zero", "join"}, "object": {"complement"},
               "wh": {"at"}, "relative": {"place", "mark"}}


def ending_keys(s: Spec) -> list[str]:
    """Every ending switch the probe should stand in for (plain forms: the gendered ones follow from the word)."""
    classes = set(s.g["gender"]["classes"])
    return [k for r in ROUTES if r.ending for k in r.keys(s)
            if not (k.count(".") >= 2 and k.rsplit(".", 1)[1] in classes)]


def uncovered() -> list[str]:
    """Switches in DEFAULT_GRAMMAR no route finds: each could only ever be stated, which breaks the rule above."""
    have = {r.family for r in ROUTES}
    out = [k for k in DEFAULT_GRAMMAR if k not in have]
    for fam, parts in KNOWN_PARTS.items():
        out += [f"{fam}.{p}" for p in DEFAULT_GRAMMAR.get(fam, {}) if p not in parts]
    return out
