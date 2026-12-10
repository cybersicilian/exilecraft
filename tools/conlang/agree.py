"""Agreement, written as weights: which output words carry a gender, and which add the gender's mark.

Every noun and pronoun carries its gender from the embedding (spec.gender_of: the list, an ending rule or the
default). Block E copies it to its phrase's modifiers (phrase_gender: each modifier reads the noun its phrase head
points at) and to the clause (subject: its earliest noun or pronoun outside a place or of-phrase). Here:
  - a noun's output gender is its own (it shows only through a gendered article ending, or `gender_on_noun`);
  - an adjective, determiner, numeral or article word in a phrase takes its noun's gender, and the mark too if
    `agree` names its kind (an article with gendered forms of its own, article.definite.f, needs no mark);
  - an adjective with no noun of its own ("the queen is old", "she went cold") takes the subject's.

Verbs agree with the subject in person and number (person): block E's subject head copies the person (spn) and
gender (sgnd) of the clause's earliest noun or pronoun outside a place or of-phrase. The finite word takes them:
the modal word if the clause says one, else the copula word, else the main verb (not an infinitive, imperative or
participle)."""
from __future__ import annotations

from nn import Logic
from spec import PERSONS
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
        for who, g in ((("!", "cadj"), "sgnd"), (("cadj",), "cgnd")):  # "left the hall old": the object's gender
            s3.term([("R_adj",), ("!", "h_isn"), who, (g, k)], ("o_gen", k, 1))
            if "adj" in agree:
                s3.term([("R_adj",), ("!", "h_isn"), who, (g, k)], ("o_agr", 0, 1))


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


def person(s3: Logic, s4: Logic, V: Vocab) -> None:
    """The finite word (s3), its person and gender (s4, which reads s3's flag), and a dropped subject pronoun."""
    g = V.spec.g
    evid = [e for e in ("direct", "inferred", "reported") if g["evidential"].get(e)]
    if not g["person"] and not g["pro_drop"] and not evid:
        return
    modal = [m for m in ("can", "must") if g["modals"].get(m)]
    no_modal = [("!", "c" + m.upper()) for m in modal]
    s3.term([("R_v",), ("!", "cBM"), ("!", "imp"), ("!", "p_to"), ("!", "passive")] + no_modal, ("fin", 0, 1))
    s3.term([("bemark",)] + no_modal, ("fin", 0, 1))
    for m in modal:
        s3.term([(m,)], ("fin", 0, 1))
    if g["pro_drop"]:  # the ending says who: a subject pronoun before its verb goes unsaid, if a word agrees
        subj = [("pron",), ("subjc",), ("!", "postv"), ("!", "posspron"), ("!", "npand"), ("!", "p_conj"),
                ("!", "wh"), ("!", "ropen")]  # never one of "he and I", nor "who", nor a relative "that" (unsaid)
        has = [[("cMAIN",)], [("!", "cMAIN"), ("cBM",)]] + \
              [[("!", "cMAIN"), ("!", "cBM")] + [("!", "c" + x.upper()) for x in modal[:i]] + [("c" + m.upper(),)]
               for i, m in enumerate(modal)]
        for h in has:
            s3.term(subj + h, ("emitted", 0, -1))
    for e in evid:  # the clause's evidential, cued by "reportedly" and the like, on the finite word
        s4.term([("fin",), ("cEV" + e[0].upper(),)], ("o_evid", ["none", "direct", "inferred", "reported"].index(e), 1))
    if not g["person"] and not g["pro_drop"]:
        return
    for k in range(1, len(PERSONS)):
        s4.term([("fin",), ("spn", k)], ("o_pn", k, 1))
    for k in range(1, len(V.spec.gender_classes())):
        s4.term([("fin",), ("sgnd", k)], ("o_gen", k, 1))
