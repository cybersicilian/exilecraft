"""Agreement, written as weights: which output words carry a gender, and which add the gender's mark.

Every noun and pronoun carries its gender from the embedding (spec.gender_of: the list, an ending rule or the
default). Block E copies it to its phrase's modifiers (phrase_gender: each modifier reads the noun its phrase head
points at) and to the clause (subject_gender: the earliest noun in the clause). Here:
  - a noun's output gender is its own (it shows only through a gendered article ending, or `gender_on_noun`);
  - an adjective, determiner, numeral or article word in a phrase takes its noun's gender, and the mark too if
    `agree` names its kind (an article with gendered forms of its own, article.definite.f, needs no mark);
  - an adjective with no noun of its own ("the queen is old", "she went cold") takes the subject's."""
from __future__ import annotations

from nn import Logic
from tokens import Vocab

MODS = {"adj": "R_adj", "det": "m_det", "num": "m_num", "art": "m_art"}


def agreement(s3: Logic, V: Vocab) -> None:
    s = V.spec
    gd = s.g["gender"]
    classes = s.gender_classes()
    if len(classes) < 2:
        return
    agree = set(gd["agree"])
    own_forms = {kind: any(f"{kind}.{c}" in s.g["article"] for c in classes[1:]) for kind in ("definite", "indefinite")}
    for k in range(1, len(classes)):
        s3.term([("R_n",), ("gnd", k)], ("o_gen", k, 1))
        if gd["on_noun"]:
            s3.term([("R_n",), ("gnd", k)], ("o_agr", 0, 1))
        for kind, flag in MODS.items():
            s3.term([(flag,), ("h_isn",), ("mgnd", k)], ("o_gen", k, 1))
            if kind not in agree:
                continue
            if kind == "art":
                for art_kind, art_flag in (("definite", "art_def"), ("indefinite", "art_indef")):
                    if not own_forms[art_kind]:
                        s3.term([(flag,), (art_flag,), ("h_isn",), ("mgnd", k)], ("o_agr", 0, 1))
            else:
                s3.term([(flag,), ("h_isn",), ("mgnd", k)], ("o_agr", 0, 1))
        s3.term([("R_adj",), ("!", "h_isn"), ("sgnd", k)], ("o_gen", k, 1))
        if "adj" in agree:
            s3.term([("R_adj",), ("!", "h_isn"), ("sgnd", k)], ("o_agr", 0, 1))


def article_roots(s3: Logic, V: Vocab, rix: dict[str, int]) -> None:
    """An article word's root: its gender's own form where the spec gives one, else the plain word."""
    s = V.spec
    classes = s.gender_classes()
    for kind, flag in (("definite", "art_def"), ("indefinite", "art_indef")):
        how, base = s.article(kind)
        if how != "word":
            continue
        special = [k for k in range(1, len(classes)) if f"{kind}.{classes[k]}" in s.g["article"]]
        for k in special:
            s3.term([("m_art",), (flag,), ("mgnd", k)], ("root", rix[s.article(kind, classes[k])[1]], 1))
        s3.term([("m_art",), (flag,)] + [("!", "mgnd", k) for k in special], ("root", rix[base], 1))
