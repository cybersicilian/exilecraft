"""Word order, written as weights: each said word gets a sort key, block F ranks the keys, and the decoder reads the
words out by rank. The language's order is entirely in how keys are numbered.

A key is one-hot over (zone, anchor, slot), numbered in sort order:
  zone    the clause's opening conjunction first, then S, X, O and V in the spec's `order`, then the end mark;
  anchor  the word's own position, or for a modifier its noun's, or for a word under "of" the owner's noun;
  slot    its place in the noun phrase, from the spec's `np` template (the of-phrase as a band holding a whole inner
          phrase, adjectives as four places so they keep their English order, the adposition at the front or back);
          in the V zone, the verb group's order (`verb_group`): verbs on their own positions, the copula marker and
          modal before every verb (anchor 0) or after them all (the last anchor).
Urun (order SXOV, np: of owner num N adj det, post) reads "the two old frames of the bells under the oak" as
bells-GEN two frames old, oak under."""
from __future__ import annotations

from functools import lru_cache

import numpy as np

from agree import agreement, article_roots, person
from nn import DT, Block, Head, HeadBuilder, Layout, Logic, MLP
from spec import PERSONS, Spec
from tokens import ASPECTS, DEFS, DERIVS, EVIDS, P, TENSES, Vocab

B = 2000.0
ADJ = ["adj4", "adj3", "adj2", "adj1"]  # farthest from the noun first: English order kept
Z_V = ("R_v", "bemark", "can", "must")


def np_slots(s: Spec) -> list[str]:
    g = s.g
    tpl = s.np_template()
    inner: list[str] = []
    for t in tpl:
        if t != "of":
            inner += ["in:" + a for a in ADJ] if t == "adj" else ["in:" + t]
    inner = (["in:adp"] + inner) if g["adposition"] == "pre" else (inner + ["in:adp"])
    out: list[str] = []
    for t in tpl:
        if t == "of":
            out += (["ofw"] + inner) if g["adposition"] == "pre" else (inner + ["ofw"])
        else:
            out += ADJ if t == "adj" else [t]
    return (["adp"] + out) if g["adposition"] == "pre" else (out + ["adp"])


def slots_of(s: Spec) -> list[str]:
    return np_slots(s) + ["V", "cop", "mod"]


def zones_of(s: Spec) -> list[str]:
    return ["conj"] + list(s.g["order"]) + ["end"]


@lru_cache(maxsize=8)
def _keys(order: str, np_: tuple, adp: str, vg: tuple) -> tuple[dict, int]:
    s = Spec("k", {"order": order, "np": list(np_), "adposition": adp, "verb_group": list(vg)}, {})
    sl = slots_of(s)
    npl = np_slots(s)
    idx: dict[tuple[str, int, str], int] = {}
    for z in zones_of(s):
        names = {"conj": ["N"], "end": ["N"], "V": list(vg)}.get(z, npl)
        anchors = [P - 1] if z == "end" else range(P)
        for a in anchors:
            for n in names:
                assert n in sl
                idx[(z, a, n)] = len(idx)
    return idx, len(idx)


def key_table(s: Spec) -> dict[tuple[str, int, str], int]:
    g = s.g
    return _keys(g["order"], tuple(s.np_template()), g["adposition"], tuple(g["verb_group"]))[0]


def key_size(s: Spec) -> int:
    return len(key_table(s))


def build_order(L: Layout, V: Vocab) -> list[MLP]:
    s, g = V.spec, V.spec.g
    rix = {r: i for i, r in enumerate(V.roots)}
    C = V.cases.index
    s3 = Logic(L)  # zones, what is said, tense, case, the copula's and modals' words
    notv = [("!", f) for f in Z_V + ("close",)]
    for f in Z_V:
        s3.term([(f,)], ("z_V", 0, 1))
    s3.term([("close",)], ("z_end", 0, 1))
    s3.term([("iopen",)] + notv, ("z_conj", 0, 1))
    s3.term([("copen",)] + notv, ("z_S", 0, 1))  # a complement's first word ("told him the hall"): its subject
    front = g["wh"]["at"] == "front"  # a question word English fronts (program.question_words, #2203)
    wh = [("!", "whf")] if front else [("!", "whobj"), ("!", "whadv")]
    s3.term([("!", "open"), ("!", "postv")] + wh + notv, ("z_S", 0, 1))
    if front:  # first in its clause, before the subject
        s3.term([("whf",), ("!", "open")] + notv, ("z_conj", 0, 1))
    else:      # where its answer would go: "what" the object's place, "where" a place's
        s3.term([("whobj",), ("!", "open")] + notv, ("z_O", 0, 1))
        s3.term([("whadv",), ("!", "open")] + notv, ("z_X", 0, 1))
    late = [("!", "open"), ("postv",)] + notv
    s3.term(late + [("z_pp",), ("!", "R_adv"), ("!", "R_ger")], ("z_X", 0, 1))
    s3.term(late + [("R_adv",)], ("z_X", 0, 1))
    s3.term(late + [("R_ger",)], ("z_X", 0, 1))
    s3.term(late + [("postp_tok",), ("!", "z_pp"), ("!", "R_adv"), ("!", "R_ger")], ("z_X", 0, 1))
    s3.term(late + [("!", "z_pp"), ("!", "R_adv"), ("!", "postp_tok"), ("!", "R_ger")], ("z_O", 0, 1))
    s3.term([("!", "modh"), ("!", "inof"), ("!", "date"), ("!", "ofword")] + notv, ("plain", 0, 1))
    s3.term([("!", "modh"), ("inof",), ("!", "R_n"), ("!", "date"), ("!", "ofword")] + notv, ("plain", 0, 1))
    said = ["R_n", "R_ger", "date", "R_adj", "m_det", "m_num", "own", "R_v", "postp_tok", "conjw", "R_adv", "bemark",
            "rd_punct", "ofword", "m_art"] + [m for m in ("can", "must") if g["modals"].get(m)]
    s3.term([("!", "ropen")], ("emitted", 0, 1))  # a relative pronoun goes unsaid (relative.py)
    s3.term([("!", f) for f in said] + [("!", "ropen")], ("emitted", 0, -1))
    for ev in EVIDS[1:]:  # "reportedly": said as the finite word's ending
        s3.term([("evid_" + ev,)], ("emitted", 0, -1))
    if g["affixes"].get("dual"):  # "we two": the pronoun's dual says it
        s3.term([("two",), ("p_pron",)], ("emitted", 0, -1))
    T = TENSES.index
    base = [("R_v",), ("!", "passive"), ("!", "imp")]
    s3.term([("imp",)], ("o_tense", T("imp"), 1))
    s3.term(base + [("cPAST",)], ("o_tense", T("past"), 1))
    s3.term(base + [("!", "cPAST"), ("m_past",), ("!", "cBE"), ("!", "cHAVE"), ("!", "cFUT")], ("o_tense", T("past"), 1))
    perf, prog = g["aspect"].get("perfect"), g["aspect"].get("progressive")
    if perf:  # "has built": the perfect, present; "had built" past, "will have built" future (below)
        s3.term(base + [("cHAVE",), ("m_part",)], ("o_asp", ASPECTS.index("perf"), 1))
        s3.term(base + [("!", "cPAST"), ("cFUT",), ("cHAVE",), ("m_part",)], ("o_tense", T("fut"), 1))
    else:
        s3.term(base + [("!", "cPAST"), ("cHAVE",), ("m_part",)], ("o_tense", T("past"), 1))
    if prog:  # "is building", "was building", "will be building"
        s3.term(base + [("m_ing",)], ("o_asp", ASPECTS.index("prog"), 1))
    s3.term(base + [("!", "cPAST"), ("cFUT",), ("!", "cHAVE")], ("o_tense", T("fut"), 1))
    s3.term(base + [("!", "cPAST"), ("cFUT",), ("cHAVE",), ("!", "m_part")], ("o_tense", T("fut"), 1))
    s3.term([("passive",)], ("o_deriv", DERIVS.index("ptcp"), 1))
    bear = [("bearer",), ("!", "leadstop"), ("!", "copen")]  # a complement's first word: no case from before it
    obj, time, rcp, poss = s.role("object"), s.role("time"), s.role("recipient"), s.role("possessor")
    for c in V.cases[1:]:
        if c != obj:
            s3.term(bear + [("gcase", C(c))], ("o_case", C(c), 1))
    if obj != "none":  # objects take the object case, but a time its own, a receiver before a second object its
        # own, a passive's none, and a bare adjective ("went cold") none
        for voice in ([("!", "cBE")], [("cBE",), ("cPROG",)]):  # "was building the hall" is no passive
            s3.term(bear + [("gcase", C(obj)), ("!", "timehead"), ("!", "iobj"), ("!", "lone_adj")] + voice,
                    ("o_case", C(obj), 1))
        s3.term(bear + [("whobj",)], ("o_case", C(obj), 1))  # "what did the king build": what-ACC
        if rcp != "none":
            s3.term(bear + [("gcase", C(obj)), ("!", "timehead"), ("iobj",)], ("o_case", C(rcp), 1))
        if time != "none":
            s3.term(bear + [("gcase", C(obj)), ("timehead",)], ("o_case", C(time), 1))
    if poss != "none":
        s3.term([("own",), ("m_gen",)], ("o_case", C(poss), 1))
    if s.role("complement") != "none":  # "made the hall great-TRANS": an object complement's own case
        s3.term(bear + [("cadj",), ("!", "h_isn")], ("o_case", C(s.role("complement")), 1))
    cop = g["copula"]
    s3.term([("bemark",), ("copneg",)], ("o_neg", 0, 1))  # "was not": the copula word takes the negation
    for flag, extra, word in (("be_past", [], cop.get("past")), ("be_base", [("cFUT",)], cop.get("future")),
                              ("be_pres", [], cop.get("present"))):
        if word:
            s3.term([(flag,)] + extra, ("root", rix[word], 1))
    article_roots(s3, V, rix)
    agreement(s3, V)
    for kind, flag, out in (("definite", "art_def", "def"), ("indefinite", "art_indef", "indef")):
        how, val = s.article(kind)
        if how == "affix":  # an ending: on the word that bears the phrase's case, from its phrase's article
            s3.term([("bearer",), ("R_n",), (f"hm{out.upper()}",)], ("o_def", DEFS.index(out), 1))
            s3.term([("bearer",), ("!", "R_n"), (f"nd{out.upper()}",)], ("o_def", DEFS.index(out), 1))
    for m in ("can", "must"):
        if g["modals"].get(m):
            s3.term([(m,)], ("root", rix[g["modals"][m]], 1))

    slots = slots_of(s)
    S = slots.index
    vg = g["verb_group"]
    s4 = Logic(L)  # anchor and slot; the finite word's person
    person(s3, s4, V)
    for a in range(P):
        s4.term([("plain",), ("pos_oh", a)], ("anchor", a, 1))
        s4.term([("modh",), ("!", "inof"), ("head_oh", a)], ("anchor", a, 1))
        s4.term([("inof",), ("R_n",), ("ofb_oh", a)], ("anchor", a, 1))
        s4.term([("inof",), ("modh",), ("ofb_oh", a)], ("anchor", a, 1))
        s4.term([("ofword",), ("ofh_oh", a)], ("anchor", a, 1))
        s4.term([("R_v",), ("pos_oh", a)], ("anchor", a, 1))
        s4.term([("date",), ("!", "p_inof"), ("prevpos", a)], ("anchor", a, 1))  # "year 59": the ordinal stands
        s4.term([("date",), ("p_inof",), ("p_ofb", a)], ("anchor", a, 1))         # before its noun, wherever it went
    after_v = vg.index("cop") > vg.index("V"), vg.index("mod") > vg.index("V")
    s4.term([("bemark",)], ("anchor", P - 1 if after_v[0] else 0, 1))
    for f in ("can", "must"):
        s4.term([(f,)], ("anchor", P - 1 if after_v[1] else 0, 1))
    s4.term([("close",)], ("anchor", P - 1, 1))
    at = g["complement"]["at"]
    if at != "end":  # a clause a complement follows: its words from the complement's place on go after it
        for z in g["order"][g["order"].index(at):]:
            s4.term([("hosts",), ("!", "inrel"), (f"z_{z}",), ("!", "close")], ("late", 0, 1))
            s4.term([("hosts2",), ("inrel",), (f"z_{z}",), ("!", "close")], ("late", 0, 1))

    def sub(name: str) -> tuple:
        return ("sub", S(name), 1)

    s4.term([("plain",)], sub("N"))
    s4.term([("close",)], sub("N"))
    s4.term([("ofword",)], sub("ofw"))
    s4.term([("date",), ("!", "p_inof")], sub("num"))
    s4.term([("date",), ("p_inof",)], sub("in:num"))
    for pre, ofl in (("", ("!", "inof")), ("in:", ("inof",))):
        mod = [("h_isn",), ofl]
        for d in range(1, 5):
            s4.term([("R_adj",), (f"d{d}",)] + mod, sub(pre + f"adj{d}"))
        s4.term([("R_adj",), ("!", "d1"), ("!", "d2"), ("!", "d3"), ("!", "d4")] + mod, sub(pre + "adj4"))
        for flag, name in (("m_det", "det"), ("m_num", "num"), ("own", "owner"), ("postp_tok", "adp"), ("m_art", "art")):
            if name not in [x.removeprefix("in:") for x in slots]:
                continue
            s4.term([(flag,)] + mod, sub(pre + name))
    s4.term([("inof",), ("R_n",)], sub("in:N"))
    s4.term([("R_v",)], sub("V"))
    s4.term([("bemark",)], sub("cop"))
    s4.term([("can",)], sub("mod"))
    s4.term([("must",)], sub("mod"))

    s5 = Logic(L)  # the key: zone x anchor x slot
    for (z, a, name), k in key_table(s).items():
        s5.term([(f"z_{z}",), ("anchor", a), ("sub", S(name)), ("!", "bos")], ("key", k, 1))
    if at != "end":
        for a in range(P):
            s5.term([("root_r", a), ("late",)], ("root_late", a, 1))
            s5.term([("root_r", a), ("!", "close")], ("root_q", a, 1))
        s5.term([("!", "late")], ("early", 0, 1))
    return [s3.build(), s4.build(), s5.build()]


def block_f(L: Layout, s: Spec) -> Block:
    """Each word's place: the words said before it in its clause, plus those of earlier clauses. A complement
    clause sits inside the clause it follows (complement: S/X/O/V): there an earlier clause's words from the
    complement's place on ("late") wait for it, and a late word also counts the complements after it."""
    K = key_size(s)
    less_k = np.tril(np.full((K, K), B, DT), -1)   # key b < key a
    less_p = np.tril(np.full((P, P), B, DT), -1)
    more_p = np.triu(np.full((P, P), B, DT), 1)
    import relative
    rel = "hkey" in L.slots  # the forward translator's layout (relative.py), not back/'s English one
    nest = s.g["complement"]["at"] != "end"
    mark = bool(s.g["complement"]["mark"]) or (rel and bool(s.relative_mark()))
    same = HeadBuilder(L, "rank_in_clause").bilinear("clause_r", "clause_r", np.eye(P) * B) \
        .bilinear("key", "key", less_k).const("emitted", B).const("bos", 3 * B).route("bos", "x_same")
    prev = HeadBuilder(L, "rank_before_clause").bilinear("clause_r", "clause_r", less_p).const("emitted", B) \
        .const("bos", 2 * B).route("bos", "x_prev")
    heads = [same, prev]
    if rel:  # a relative clause's words skip its host clause, then count the host's words before the clause
        prev.bilinear("rel_r", "clause_r", -np.eye(P, dtype=DT) * B)
        prev.bilinear("rel_r", "rel_r", -np.eye(P, dtype=DT) * B)  # nor another relative of that host: x_sib
        relative.prev_same_relative(prev, K)
        heads += relative.f_heads(L, s)
    dual = bool(s.g["affixes"].get("dual"))
    if dual:  # "two kings slept": the finite word reads its subject's "two" (known only once E gathered it)
        heads.append(HeadBuilder(L, "subject_two").bilinear("clause_r", "clause_r", np.eye(P) * B)
                     .const("subjc", B).const("bos", 1.5 * B).const("pos_sc", -20.0).route("hmTWO", "sdu"))
    if nest:  # not the late words of a clause this one sits inside (the end mark waits for nothing)
        prev.bilinear("root_q", "root_late", -np.eye(P) * B)
        heads.append(HeadBuilder(L, "rank_after_clause").bilinear("clause_r", "clause_r", more_p)
                     .bilinear("root_r", "root_r", np.eye(P) * B).const("emitted", B).const("close", -B)
                     .const("bos", 3 * B).const("bos", 10 * B, qs="early").route("bos", "x_next"))
        if rel:  # not a relative clause of its own: those come in by x_rl
            heads[-1].bilinear("clause_r", "rel_r", -np.eye(P, dtype=DT) * B)
    if mark:  # the words after it in its clause, to find a complement's last word
        heads.append(HeadBuilder(L, "after_in_clause").bilinear("clause_r", "clause_r", np.eye(P) * B)
                     .bilinear("key", "key", np.triu(np.full((K, K), B, DT), 1)).const("emitted", B)
                     .const("close", -B).const("bos", 3 * B).route("bos", "x_after"))
    # 1/(n+1) to n: a step below each midpoint between 1/(k+1) and 1/(k+2), summed
    s1, G = Logic(L), 1e4
    for flag, src in (("cfirst", "x_same"), ("clast", "x_after")) if mark else ():
        w = np.zeros(L.d, DT)  # none before (after) it: 1/(0+1) = 1, against 1/2 for one
        w[L.i(src)] = G
        s1.raw(w, -0.7 * G, [(L.i(flag), 1.0)])
        s1.raw(w.copy(), -0.7 * G - 1, [(L.i(flag), -1.0)])
    for src in ("x_same", "x_prev") + (("x_next",) if nest else ()) + (("x_hb", "x_rl", "x_sib") if rel else ()):
        for k in range(P - 1):
            m = (1 / (k + 1) + 1 / (k + 2)) / 2
            w = np.zeros(L.d, DT)
            w[L.i(src)] = -G
            s1.raw(w, G * m, [(L.i("rank_sc"), 1.0)])
            s1.raw(w.copy(), G * m - 1, [(L.i("rank_sc"), -1.0)])
    s2 = Logic(L)  # the count to one-hot: a hat on each integer
    for k in range(P):
        w = np.zeros(L.d, DT)
        w[L.i("rank_sc")] = 1
        for b, v in ((1 - k, 1.0), (-k, -2.0), (-1 - k, 1.0)):
            s2.raw(w.copy(), b, [(L.i("rank_oh", k), v)])
    s3 = Logic(L)
    for k in range(P):
        s3.term([("rank_oh", k), ("emitted",)], ("rank_e", k, 1))
    if mark:
        not_rel = [("!", "inrel")] if rel else []
        s3.term([("cfirst",), ("incomp",), ("emitted",), ("!", "close")] + not_rel, ("o_cfirst", 0, 1))
        s3.term([("clast",), ("incomp",), ("emitted",), ("!", "close")] + not_rel, ("o_clast", 0, 1))
        if rel:
            relative.f_marks(s3, s.g["complement"]["at"] == "end")
    mlps = [s1.build(), s2.build(), s3.build()]
    if dual:
        s4 = Logic(L)
        for pl, du in (("3pl", "3du"),):
            s4.term([("fin",), ("sdu",), ("o_pn", PERSONS.index(pl))], [("o_pn", PERSONS.index(pl), -1),
                                                                       ("o_pn", PERSONS.index(du), 1)])
        mlps.append(s4.build())
    return Block("F", [h.build() for h in heads], mlps)


def decoder(L: Layout) -> Head:
    h = HeadBuilder(L, "read_out").bilinear("outpos", "rank_e", np.eye(P) * B).const("emitted", B).const("bos", 1.5 * B)
    for f in ("root", "slot", "o_neg", "o_pl", "o_deriv", "o_tense", "o_case", "o_def", "o_gen", "o_agr", "o_pn",
              "o_cfirst", "o_clast", "lemma", "o_asp", "o_evid", "o_du", "o_rfirst", "o_rlast"):
        h.route(f, f)
    h.route("bos", "o_end")
    return h.build()


FIELDS = {"root": "root", "slot": "slot", "neg": "o_neg", "pl": "o_pl", "deriv": "o_deriv", "tense": "o_tense",
          "case": "o_case", "def": "o_def", "gen": "o_gen", "agr": "o_agr", "pn": "o_pn", "cfirst": "o_cfirst",
          "clast": "o_clast", "lemma": "lemma", "asp": "o_asp", "evid": "o_evid", "du": "o_du",
          "rfirst": "o_rfirst", "rlast": "o_rlast", "end": "o_end"}
