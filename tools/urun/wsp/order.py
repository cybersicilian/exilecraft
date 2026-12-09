"""Word order, written as weights: each said word gets a sort key, block F ranks the keys, and the decoder reads the
words out by rank.

A key is one-hot over zone x anchor x offset: zone 0 subject and lead (with a clause's opening conjunction), 1
places (preposition phrases and adverbs after the verb), 2 objects, 3 the verb group (verb, copula marker, modal,
end mark; verbs anchor on their own place, the rest on the last). The anchor is the word's own position, or for a modifier the position of its noun, or for a word under
"of" the position of the noun the "of" hangs on. The offset orders words sharing an anchor:

  of-phrase -16..-6 (its own offsets less 12) < owner -4 < count -3 < noun 0 < adjectives 1..4 (farthest first)
  < determiner 6 < postposition 7;   in zone 3: verb 1 < copula marker 2 < modal 3 < end mark 15

so "the two old frames of the bells under the oak" reads bells-GEN two frames old, oak under."""
from __future__ import annotations

import numpy as np

from nn import DT, Block, Head, HeadBuilder, Layout, Logic, MLP
from vocab import CASES, DERIVS, P, SLOTS, TENSES, Vocab

B = 2000.0
ZONE = 16 * P
OFFSETS = [-16, -15, -12, -11, -10, -9, -8, -6, -5, -4, -3, 0, 1, 2, 3, 4, 6, 7, 15]  # the ones in use


def key_size() -> int:
    return 4 * ZONE + 32


def key_index(zone: int, anchor: int, offset: int) -> int:
    return zone * ZONE + 16 * anchor + offset + 16


Z3 = ("R_v", "bemark", "can", "must", "close")


def build_order(L: Layout, V: Vocab) -> list[MLP]:
    rix = {r: i for i, r in enumerate(V.roots)}
    g = V.u.g
    s3 = Logic(L)  # zones, what is said, tense, case, the copula's and modals' words
    not3 = [("!", f) for f in Z3]
    for f in Z3:
        s3.term([(f,)], ("z3", 0, 1))
    s3.term([("open",)] + not3, ("z0", 0, 1))
    s3.term([("!", "open"), ("!", "postv")] + not3, ("z0", 0, 1))
    late = [("!", "open"), ("postv",)] + not3
    s3.term(late + [("z_pp",), ("!", "R_adv"), ("!", "R_ger")], ("z1", 0, 1))
    s3.term(late + [("R_adv",)], ("z1", 0, 1))
    s3.term(late + [("R_ger",)], ("z1", 0, 1))
    s3.term(late + [("postp_tok",), ("!", "z_pp"), ("!", "R_adv"), ("!", "R_ger")], ("z1", 0, 1))
    s3.term(late + [("!", "z_pp"), ("!", "R_adv"), ("!", "postp_tok"), ("!", "R_ger")], ("z2", 0, 1))
    s3.term([("!", "modh"), ("!", "inof"), ("!", "date")] + not3, ("plain", 0, 1))
    s3.term([("!", "modh"), ("inof",), ("!", "R_n"), ("!", "date")] + not3, ("plain", 0, 1))
    said = ("R_n", "R_ger", "date", "R_adj", "m_det", "m_num", "own", "R_v", "postp_tok", "conjw", "R_adv", "bemark", "can", "must",
            "rd_punct")
    s3.term([], ("emitted", 0, 1))
    s3.term([("!", f) for f in said], ("emitted", 0, -1))
    T = TENSES.index
    base = [("R_v",), ("!", "passive"), ("!", "imp")]
    s3.term([("imp",)], ("o_tense", T("imp"), 1))
    s3.term(base + [("cPAST",)], ("o_tense", T("past"), 1))
    s3.term(base + [("!", "cPAST"), ("m_past",), ("!", "cBE"), ("!", "cHAVE"), ("!", "cFUT")], ("o_tense", T("past"), 1))
    s3.term(base + [("!", "cPAST"), ("cHAVE",), ("m_part",)], ("o_tense", T("past"), 1))
    s3.term(base + [("!", "cPAST"), ("cFUT",), ("!", "cHAVE")], ("o_tense", T("fut"), 1))
    s3.term(base + [("!", "cPAST"), ("cFUT",), ("cHAVE",), ("!", "m_part")], ("o_tense", T("fut"), 1))
    s3.term([("passive",)], ("o_deriv", DERIVS.index("ptcp"), 1))
    C = CASES.index
    bear = [("bearer",), ("!", "leadstop")]
    for c in ("gen", "loc", "abl", "all", "ins"):
        s3.term(bear + [("gcase", C(c))], ("o_case", C(c), 1))
    # objects: accusative, but a time is a place in time, a second object's receiver takes "to", a passive none,
    # and a bare adjective ("went cold") none
    s3.term(bear + [("gcase", C("acc")), ("!", "timehead"), ("!", "cBE"), ("!", "iobj"), ("!", "lone_adj")],
            ("o_case", C("acc"), 1))
    s3.term(bear + [("gcase", C("acc")), ("!", "timehead"), ("iobj",)], ("o_case", C("all"), 1))
    s3.term(bear + [("gcase", C("acc")), ("timehead",)], ("o_case", C("loc"), 1))
    s3.term([("own",), ("m_gen",)], ("o_case", C("gen"), 1))
    pc, fc = g["past_copula"], g["future_copula"]
    s3.term([("be_past",), ("!", "copneg")], ("root", rix[pc], 1))
    s3.term([("be_past",), ("copneg",)], ("root", rix[V.u.negate(pc)], 1))
    s3.term([("be_base",), ("cFUT",), ("!", "copneg")], ("root", rix[fc], 1))
    s3.term([("be_base",), ("cFUT",), ("copneg",)], ("root", rix[V.u.negate(fc)], 1))
    s3.term([("can",)], ("root", rix["pa"], 1))
    s3.term([("must",)], ("root", rix["tel"], 1))

    s4 = Logic(L)  # anchor and offset
    for a in range(P):
        s4.term([("plain",), ("pos_oh", a)], ("anchor", a, 1))
        s4.term([("modh",), ("!", "inof"), ("head_oh", a)], ("anchor", a, 1))
        s4.term([("inof",), ("R_n",), ("ofb_oh", a)], ("anchor", a, 1))
        s4.term([("inof",), ("modh",), ("ofb_oh", a)], ("anchor", a, 1))
        s4.term([("R_v",), ("pos_oh", a)], ("anchor", a, 1))  # verbs keep their order; what closes a clause
    for f in ("bemark", "can", "must", "close"):                # comes after all of them
        s4.term([(f,)], ("anchor", P - 1, 1))

    def sub(off: int) -> tuple:
        return ("sub", off + 16, 1)

    s4.term([("plain",)], sub(0))
    for a in range(P):  # "year 59": the ordinal stands before its noun, wherever the noun went
        s4.term([("date",), ("!", "p_inof"), ("prevpos", a)], ("anchor", a, 1))
        s4.term([("date",), ("p_inof",), ("p_ofb", a)], ("anchor", a, 1))
    s4.term([("date",), ("!", "p_inof")], sub(-3))
    s4.term([("date",), ("p_inof",)], sub(-15))
    for shift, ofl in ((0, ("!", "inof")), (-12, ("inof",))):
        mod = [("h_isn",), ofl]
        for d in range(1, 5):
            s4.term([("R_adj",), (f"d{d}",)] + mod, sub(shift + 5 - d))
        s4.term([("R_adj",), ("!", "d1"), ("!", "d2"), ("!", "d3"), ("!", "d4")] + mod, sub(shift + 1))
        s4.term([("m_det",)] + mod, sub(shift + 6))
        s4.term([("m_num",)] + mod, sub(shift - 3))
        s4.term([("own",)] + mod, sub(shift - 4))
        s4.term([("postp_tok",)] + mod, sub(shift + 7))
    s4.term([("inof",), ("R_n",)], sub(-12))
    s4.term([("R_v",)], sub(1))
    s4.term([("bemark",)], sub(2))
    s4.term([("can",)], sub(3))
    s4.term([("must",)], sub(3))
    s4.term([("close",)], sub(15))

    s5 = Logic(L)  # the key: zone x anchor x offset
    for z in range(4):
        for a in range(P):
            for off in OFFSETS:
                s5.term([(f"z{z}",), ("anchor", a), ("sub", off + 16), ("!", "bos")], ("key", key_index(z, a, off), 1))
    return [s3.build(), s4.build(), s5.build()]


def block_f(L: Layout) -> Block:
    K = key_size()
    less_k = np.tril(np.full((K, K), B, DT), -1)   # key b < key a
    less_p = np.tril(np.full((P, P), B, DT), -1)
    same = HeadBuilder(L, "rank_in_clause").bilinear("clause_r", "clause_r", np.eye(P) * B) \
        .bilinear("key", "key", less_k).const("emitted", B).const("bos", 3 * B).route("bos", "x_same")
    prev = HeadBuilder(L, "rank_before_clause").bilinear("clause_r", "clause_r", less_p).const("emitted", B) \
        .const("bos", 2 * B).route("bos", "x_prev")
    # 1/(n+1) to n: a step below each midpoint between 1/(k+1) and 1/(k+2), summed
    s1, G = Logic(L), 1e4
    for src in ("x_same", "x_prev"):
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
    return Block("F", [same.build(), prev.build()], [s1.build(), s2.build(), s3.build()])


def decoder(L: Layout) -> Head:
    h = HeadBuilder(L, "read_out").bilinear("outpos", "rank_e", np.eye(P) * B).const("emitted", B).const("bos", 1.5 * B)
    for f in ("root", "slot", "o_neg", "o_pl", "o_deriv", "o_tense", "o_case", "lemma"):
        h.route(f, f)
    h.route("bos", "o_end")
    return h.build()


FIELDS = {"root": "root", "slot": "slot", "neg": "o_neg", "pl": "o_pl", "deriv": "o_deriv", "tense": "o_tense",
          "case": "o_case", "lemma": "lemma", "end": "o_end"}
assert SLOTS and CASES
