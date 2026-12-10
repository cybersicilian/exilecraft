"""The reverse network's first four blocks: read the conlang sentence's structure, with weights written from the
language's spec (no training). Which way a modifier looks for its noun, where a clause ends, which case marks an
object: all of it comes from the spec's grammar lines, so the same program reads any language the compiler writes.

  A  neighbours      heads: previous and next token.  MLP: readings (is "kur" the noun "fire" or the verb "burn"
                     here? "marut" great-ACC or chestnut-ACC?) from the word's dictionary entry, its endings and
                     its neighbours; the verb group.
  B  structure       heads: previous/next readings, a verb anywhere before or after, nearest noun on each side.
                     MLP: clause cuts (conjunctions with a verb on each side, the end of a verb group in a verb-last
                     language, its start in a verb-first one); each modifier's noun, looked for on the side the
                     spec's noun-phrase template puts it.
  C  phrases         heads: the clause opener; on each noun, what its phrase holds (the case on its bearer, an
                     adposition, a determiner, an owner, a count, adjectives).  MLP: the phrase's role from its case.
  D  roles           heads: members read their noun; whether a bare noun phrase came earlier in the clause; what
                     the clause holds (verb, copula, modal, question).  MLP: subject, object, place; agreement."""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from nn import DT, Block, HeadBuilder, Layout, Logic  # noqa: E402
from program import B, BOSD, nearest, table  # noqa: E402

from analyse import DEFS, DERIVS, EVIDS, TENSES  # noqa: E402

READINGS = ["noun", "verb", "adj", "adv", "pron", "poss", "det", "conj", "adp", "mod", "punct", "art"]
KIND = ["name", "num", "ord", "one", "slot", "nounslot", "close", "comma", "qmark", "qword", "cop", "cop_past",
        "cop_fut", "cop_present", "mod", "time", "plpron", "p1s", "wh", "adjable", "synth", "artdef", "artindef", "psubj"]
MODS = ("R_adj", "R_det", "R_own", "R_num", "R_adp", "R_art")
# "Has a member": a match on the group (noun, clause) scores 2B and on the member B, so the BOS at 2.5B wins over
# the group's other words and loses only to a member of the group itself.
HAS = 2.5 * B


def neg(lit: tuple) -> tuple:
    return lit[1:] if lit[0] == "!" else ("!",) + lit


def any_of(s: Logic, lits: list[tuple], out: str, extra: list[tuple] | None = None) -> None:
    """out = AND(extra) and OR(lits), as 1 - AND(negations) under the extra conditions."""
    extra = extra or []
    s.term(extra, (out, 0, 1))
    s.term(extra + [neg(x) for x in lits], (out, 0, -1))


class Grammar:
    """The spec's grammar as the directions the program needs."""

    def __init__(self, s):
        g = s.g
        np_ = s.np_template() if hasattr(s, "np_template") else g["np"]  # with an "art" place for an article word
        n = np_.index("N")
        self.after = {k: k in np_ and np_.index(k) > n for k in ("adj", "det", "num", "owner", "of", "art")}
        art = {k: s.article(k)[0] if hasattr(s, "article") else "" for k in ("definite", "indefinite")}
        self.has_def, self.has_indef = bool(art["definite"]), bool(art["indefinite"])
        self.adp_post = g["adposition"] == "post"
        self.phrase_end = g["case_on"] == "phrase_end"
        self.v_last, self.v_first = g["order"][-1] == "V", g["order"][0] == "V"
        self.obj, self.poss = s.role("object"), s.role("possessor")
        self.cpl = s.role("complement")  # "left the hall empty-ESS": an adjective in this case is no noun
        rcp = s.role("recipient")  # "gave her the gold": a recipient case English says bare, before the object
        self.rcp = rcp if rcp not in ("none", self.obj) else None
        self.s_first = self.obj != "none" or g["order"].index("S") < g["order"].index("O")
        self.q_end = g["question"].get("at", "end") == "end"
        self.x_after_s = g["order"].index("S") < g["order"].index("X")
        o = g["order"]  # a question word fronted with no object case to tell it (#2956): "what the king built?"
        self.wh_bare = g.get("wh", {}).get("at") == "front" and self.obj == "none" and \
            o.index("S") < o.index("V") < o.index("O")
        self.cases = s.cases()

    def side(self, kind: str) -> str:
        """Which nearest-noun field a modifier of this kind reads: the noun is behind it (nl) or ahead (nr)."""
        if kind == "adp":
            return "nl_oh" if self.adp_post else "nr_oh"
        return "nl_oh" if self.after[kind] else "nr_oh"


def layout(V, P: int, SLOTS: int, K: int, n_slots: int) -> Layout:
    L = Layout()
    C = len(V.cases)
    for name, n in (("one", 1), ("bos", 1), ("pos_oh", P), ("pos_sc", 1), ("slot", SLOTS), ("lx", len(V.pairs)),
                    ("m_deriv", len(DERIVS)), ("m_tense", len(TENSES)), ("m_case", C), ("m_def", len(DEFS))):
        L.add(name, n)
    for r in READINGS:
        L.add("r_" + r)
    for k in KIND:
        L.add("k_" + k)
    flags = """m_neg m_pl m_hascase
        p_cn n_cn h_mpl h_lead lead date nl_time nr_time ph_date h_date p_time n_time zo_lead bare_later c_imp
        p_bos p_close p_comma p_conj p_qword p_cop p_mod p_hascase p_nom n_close n_comma n_cop n_mod n_qword n_conj
        n_nom n_hascase
        nounish edge verbmark has_other R_v R_ger R_adj R_n R_det R_own R_num R_adp R_adv R_conj vg adj_ctx det_ctx
        p_vg p_Radj n_Radj n2_Radj lv rv lvrv cl_conj npand open imp_open modh lone adjn
        ph_hascase ph_adp ph_det ph_own ph_num ph_one ph_adj ph_adj2 common is_gen bare x_head o_head o_later rcp_io
        h_hascase h_adp h_det h_own h_num h_one h_adj h_adj2 h_common h_gen h_bare h_x h_o ph_hasgen
        prior_bare c_v c_cop c_cop_past c_cop_fut c_cop_neg c_mod c_q c_vneg
        hz_S hz_O hz_X s_pl s_1s n_and needcop copular cnt_pl comp
        R_art is_def is_indef artish nl_isn nr_isn ph_and prior_left ph_def ph_indef h_def h_indef
        m_prog m_perf m_du prior_wh wh_pre""".split()
    for f in flags:
        L.add(f)
    for name, n in (("nl_oh", P), ("nr_oh", P), ("head_oh", P), ("clause_r", P), ("ph_case", C), ("ph_gown", P),
                    ("m_evid", len(EVIDS)),
                    ("h_case", C), ("h_gown", P), ("ph_dslot", SLOTS), ("c_vtense", len(TENSES))):
        L.add(name, n)
    return L


def embed(L: Layout, V, toks: list) -> np.ndarray:
    x = np.zeros((len(toks), L.d), DT)
    for i, t in enumerate(toks):
        x[i, L.i("one")] = 1
        x[i, L.i("pos_oh", i)] = 1
        x[i, L.i("pos_sc")] = i
        if "bos" in t.kind:
            x[i, L.i("bos")] = 1
            continue
        if t.slot >= 0:
            x[i, L.i("slot", t.slot)] = 1
        lemmas = dict(t.lemmas)
        if "close" in t.kind or "comma" in t.kind:
            lemmas["punct"] = t.text
        for reading, lemma in lemmas.items():
            r = "mod" if reading == "mod" else reading
            if r.startswith("cop_"):
                continue
            if (r, lemma) in V.pair_ix:
                x[i, L.i("lx", V.pair_ix[(r, lemma)])] = 1
            if r in READINGS and not (t.slot >= 0 and r == "noun"):
                x[i, L.i("r_" + r)] = 1
        for k in t.kind:
            if "k_" + k in L.slots:
                x[i, L.i("k_" + k)] = 1
        if "slot" in t.kind and not t.kind & {"num", "ord", "name"} and "adj" not in t.lemmas:
            x[i, L.i("k_nounslot")] = 1
        x[i, L.i("m_deriv", DERIVS.index(t.deriv))] = 1
        x[i, L.i("m_tense", TENSES.index(t.tense))] = 1
        x[i, L.i("m_case", V.cases.index(t.case))] = 1
        x[i, L.i("m_def", DEFS.index(t.definite))] = 1
        x[i, L.i("m_neg")], x[i, L.i("m_pl")] = t.neg, t.pl
        x[i, L.i("m_hascase")] = t.case != "none"
        x[i, L.i("m_prog")], x[i, L.i("m_perf")], x[i, L.i("m_du")] = t.aspect == "prog", t.aspect == "perf", t.dual
        x[i, L.i("m_evid", EVIDS.index(t.evid))] = 1
    return x


def _step(L: Layout, name: str, kind: str, routes: list[tuple[str, str]]) -> HeadBuilder:
    h = HeadBuilder(L, name).bilinear("pos_oh", "pos_oh", table(kind, B)).const("bos", BOSD)
    for src, dst in routes:
        h.route(src, dst)
    return h


def block_a(L: Layout, G: Grammar) -> Block:
    prev = _step(L, "prev", "prev", [("bos", "p_bos"), ("k_close", "p_close"), ("k_comma", "p_comma"),
                                     ("r_conj", "p_conj"), ("k_qword", "p_qword"), ("k_cop", "p_cop"),
                                     ("k_mod", "p_mod"), ("m_hascase", "p_hascase"), ("k_time", "p_time"), ("r_noun", "p_cn"),
                                     ("k_nounslot", "p_cn"), ("r_adj", "p_cn"), ("k_name", "p_cn"), ("r_noun", "p_nom"),
                                     ("r_pron", "p_nom"), ("k_name", "p_nom"), ("k_nounslot", "p_nom"),
                                     ("r_adj", "p_nom")])
    nxt = _step(L, "next", "next", [("k_close", "n_close"), ("k_comma", "n_comma"), ("k_cop", "n_cop"),
                                    ("k_mod", "n_mod"), ("k_qword", "n_qword"), ("r_conj", "n_conj"),
                                    ("r_noun", "n_nom"), ("r_pron", "n_nom"), ("k_name", "n_nom"),
                                    ("k_nounslot", "n_nom"), ("m_hascase", "n_hascase"), ("r_noun", "n_cn"),
                                    ("k_nounslot", "n_cn"), ("k_name", "n_cn"), ("k_time", "n_time")])
    s1 = Logic(L)
    any_of(s1, [("r_noun",), ("r_pron",), ("k_name",), ("k_nounslot",)], "nounish")
    edges = ([("n_close",), ("n_comma",), ("n_cop",), ("n_mod",), ("n_qword",), ("n_conj",)] if G.v_last else
             [("p_bos",), ("p_comma",), ("p_conj",), ("p_qword",), ("p_cop",), ("p_mod",)] if G.v_first else [])
    if edges:
        any_of(s1, edges, "edge")
    any_of(s1, [("m_tense", TENSES.index(t)) for t in ("past", "fut", "imp")] + [("m_deriv", DERIVS.index("ptcp"))],
           "verbmark")
    # "the" or "a": an article word, or an article ending on the phrase's bearer
    any_of(s1, [("k_artdef",), ("m_def", DEFS.index("def"))], "is_def")
    any_of(s1, [("k_artindef",), ("m_def", DEFS.index("indef"))], "is_indef")
    any_of(s1, [("k_artdef",), ("k_artindef",), ("m_def", DEFS.index("def")), ("m_def", DEFS.index("indef"))],
           "artish")
    any_of(s1, [("r_noun",), ("r_pron",), ("k_name",), ("k_nounslot",), ("r_adj",), ("r_adv",), ("r_det",),
                ("r_adp",), ("r_conj",)], "has_other")
    ctx = "p_cn" if G.after["adj"] else "n_cn"
    open_case = [("!", "p_hascase")] if (G.after["adj"] and G.phrase_end) else []
    s1.term([(ctx,)] + open_case, ("adj_ctx", 0, 1))
    dctx = "p_nom" if G.after["det"] else "n_nom"
    s1.term([(dctx,)] + ([("!", "p_hascase")] if (G.after["det"] and G.phrase_end) else []), ("det_ctx", 0, 1))
    s2 = Logic(L)
    base = [("r_verb",), ("!", "m_hascase"), ("!", "m_deriv", DERIVS.index("ger"))]
    s2.term(base, ("R_v", 0, 1))
    s2.term(base + [("!", "verbmark"), ("has_other",)] + ([("!", "edge")] if edges else []), ("R_v", 0, -1))
    s2.term([("r_verb",), ("m_deriv", DERIVS.index("ger"))], ("R_ger", 0, 1))
    s3 = Logic(L)
    na = [("!", "R_v"), ("!", "m_deriv", DERIVS.index("adv"))]
    s3.term([("r_adj",), ("!", "nounish"), ("adj_ctx",)] + na, ("R_adj", 0, 1))
    s3.term([("r_adj",), ("!", "nounish"), ("!", "adj_ctx"), ("!", "m_hascase")] + na, ("R_adj", 0, 1))
    cpl = [] if G.cpl == "none" else [("!", "m_case", G.cases.index(G.cpl))]
    if cpl:
        s3.term([("r_adj",), ("!", "nounish"), ("!", "adj_ctx"), ("m_case", G.cases.index(G.cpl))] + na, ("R_adj", 0, 1))
    s3.term([("r_adj",), ("nounish",), ("adj_ctx",)] + na, ("R_adj", 0, 1))
    s3.term([("!", "r_adj"), ("k_adjable",), ("adj_ctx",)] + na, ("R_adj", 0, 1))
    s3.term([("r_det",), ("det_ctx",), ("!", "R_v")], ("R_det", 0, 1))
    s3.term([("r_det",), ("!", "det_ctx"), ("!", "nounish"), ("!", "R_v")], ("R_det", 0, 1))
    s3.term([("r_poss",), ("!", "nounish")], ("R_own", 0, 1))
    s3.term([("r_art",), ("!", "R_v")], ("R_art", 0, 1))
    s3.term([("k_num",)], ("R_num", 0, 1))
    s3.term([("r_adp",), ("!", "R_v"), ("!", "nounish")], ("R_adp", 0, 1))
    s3.term([("r_conj",), ("!", "R_v")], ("R_conj", 0, 1))
    s3.term([("r_adv",), ("!", "R_v"), ("!", "nounish"), ("!", "r_adp"), ("!", "r_adj")], ("R_adv", 0, 1))
    s3.term([("r_adj",), ("m_deriv", DERIVS.index("adv"))], ("R_adv", 0, 1))
    for f in ("R_v", "k_cop", "k_mod") + (("k_qword",) if G.q_end else ()):
        s3.term([(f,)], ("vg", 0, 1))
    s4 = Logic(L)
    s4.term([("nounish",), ("!", "R_v"), ("!", "R_adj"), ("!", "R_det"), ("!", "R_ger")], ("R_n", 0, 1))
    s4.term([("R_ger",)], ("R_n", 0, 1))
    s4.term([("r_adj",), ("!", "nounish"), ("!", "adj_ctx"), ("m_hascase",)] + na + cpl, ("R_n", 0, 1))  # "in the deep"
    return Block("A", [prev.build(), nxt.build()], [_clip(L, ["p_nom", "n_nom", "p_cn", "n_cn"]), s1.build(), s2.build(),
                                                    s3.build(), s4.build()])


def _clip(L: Layout, fields: list[str]) -> object:
    """Sums of class bits (a word may be a noun and an adjective) become 0/1."""
    s = Logic(L)
    for f in fields:
        w = np.zeros(L.d, DT)
        w[L.i(f)] = 1
        s.raw(w.copy(), -1.0, [(L.i(f), -1.0)])  # f -= relu(f - 1)
    return s.build()


def block_b(L: Layout, G: Grammar) -> Block:
    prev = _step(L, "prev_reading", "prev", [("vg", "p_vg"), ("R_adj", "p_Radj")])
    nxt = _step(L, "next_reading", "next", [("R_adj", "n_Radj")])
    nxt2 = HeadBuilder(L, "next2").bilinear("pos_oh", "pos_oh", np.where(
        np.arange(L.n("pos_oh"))[None, :] == np.arange(L.n("pos_oh"))[:, None] + 2, B, 0).astype(DT)) \
        .const("bos", BOSD).route("R_adj", "n2_Radj")
    lv = nearest(L, "verb_before", "vg", "before").route("vg", "lv")
    rv = nearest(L, "verb_after", "vg", "after").route("vg", "rv")
    # each also says whether it found a noun: looking ahead, the BOS is masked, so with no noun ahead the head
    # lands on whatever is nearest (the full stop), which is no noun
    nl = nearest(L, "noun_before", "R_n", "before").route("pos_oh", "nl_oh").route("k_time", "nl_time") \
        .route("R_n", "nl_isn")
    nr = nearest(L, "noun_after", "R_n", "after").route("pos_oh", "nr_oh").route("k_time", "nr_time") \
        .route("R_n", "nr_isn")
    s1 = Logic(L)
    # an ordinal on a time noun, on the side a count stands, is its date ("year 59"); any other is an adjective
    beside = "n_time" if G.side("num") == "nr_oh" else "p_time"  # right beside it, where a count would stand
    s1.term([("k_ord",), (beside,)], ("date", 0, 1))
    s1.term([("k_ord",), ("!", beside)], ("R_adj", 0, 1))
    s1.term([("lv",), ("rv",)], ("lvrv", 0, 1))
    s1.term([("R_adj",), ("n_Radj",)], ("adjn", 0, 1))
    if G.v_last:
        s1.term([("p_vg",), ("!", "vg"), ("!", "k_close"), ("!", "R_conj"), ("!", "k_comma"), ("!", "k_qword"),
                 ("!", "k_qmark"), ("!", "bos")], ("imp_open", 0, 1))
    elif G.v_first:
        s1.term([("vg",), ("!", "p_vg"), ("!", "p_bos"), ("!", "p_conj"), ("!", "p_comma"), ("!", "p_qword"),
                 ("!", "bos")], ("imp_open", 0, 1))
    s2 = Logic(L)
    any_of(s2, [("p_bos",), ("p_comma",), ("lvrv",)], "cl_conj", [("R_conj",)])
    s3 = Logic(L)
    s3.term([("R_conj",), ("!", "cl_conj")], ("npand", 0, 1))
    for f in ("bos", "cl_conj", "k_comma", "imp_open"):
        s3.term([(f,)], ("open", 0, 1))
    P = L.n("pos_oh")
    for a in range(P):
        s3.term([("R_n",), ("pos_oh", a)], ("head_oh", a, 1))
    for flag, kind in zip(MODS + ("date",), ("adj", "det", "owner", "num", "adp", "art", "num")):
        side = G.side(kind)
        isn = side.replace("_oh", "_isn")
        for a in range(1, P):
            s3.term([(flag,), (side, a), (isn,)], ("head_oh", a, 1))
        s3.term([(flag,), (isn,)], ("modh", 0, 1))
        s3.term([(flag,), ("!", isn)], ("lone", 0, 1))
    for a in range(1, P):  # "and" between two noun phrases stands at the front of the second
        s3.term([("R_conj",), ("!", "cl_conj"), ("nr_oh", a)], ("head_oh", a, 1))
    return Block("B", [prev.build(), nxt.build(), nxt2.build(), lv.build(), rv.build(), nl.build(), nr.build()],
                 [s1.build(), s2.build(), s3.build()])


def _gather(L: Layout, name: str, member: str, routes: list[tuple[str, str]]) -> HeadBuilder:
    """On a noun: the member of its phrase that is `member` (BOS when none)."""
    P = L.n("pos_oh")
    h = HeadBuilder(L, name).bilinear("pos_oh", "head_oh", np.eye(P, dtype=DT) * 2 * B).const(member, B) \
        .const("bos", HAS)
    for src, dst in routes:
        h.route(src, dst)
    return h


def block_c(L: Layout, G: Grammar) -> Block:
    clause = nearest(L, "clause", "open", "upto").route("pos_oh", "clause_r")
    own_side = ("nr_oh" if not G.after["of"] else "nl_oh")
    heads = [clause,
             _gather(L, "phrase_case", "m_hascase", [("m_case", "ph_case"), ("m_hascase", "ph_hascase"),
                                                     (own_side, "ph_gown")]),
             _gather(L, "phrase_adp", "R_adp", [("R_adp", "ph_adp")]),
             _gather(L, "phrase_det", "R_det", [("R_det", "ph_det")]),
             _gather(L, "phrase_owner", "R_own", [("R_own", "ph_own")]),
             _gather(L, "phrase_count", "R_num", [("R_num", "ph_num"), ("k_one", "ph_one")]),
             _gather(L, "phrase_adj", "R_adj", [("R_adj", "ph_adj")]),
             _gather(L, "phrase_adj2", "adjn", [("adjn", "ph_adj2")]),
             _gather(L, "phrase_date", "date", [("date", "ph_date"), ("slot", "ph_dslot")]),
             _gather(L, "phrase_article", "artish", [("is_def", "ph_def"), ("is_indef", "ph_indef")]),
             _gather(L, "phrase_and", "npand", [("npand", "ph_and")])]
    s = Logic(L)
    s.term([("bos",)], ("clause_r", 0, -1))  # the BOS opens the first clause but is no word of it
    s.term([("R_n",), ("!", "r_pron"), ("!", "k_name")], ("common", 0, 1))
    C = G.cases.index
    if G.poss != "none":
        s.term([("R_n",), ("ph_case", C(G.poss))], ("is_gen", 0, 1))
    s.term([("R_n",), ("!", "ph_hascase"), ("!", "ph_adp"), ("!", "k_psubj")], ("bare", 0, 1))
    s.term([("R_n",), ("ph_adp",)], ("x_head", 0, 1))
    for c in G.cases[1:]:
        if c not in (G.obj, G.poss):
            s.term([("R_n",), ("!", "ph_adp"), ("ph_case", C(c))], ("x_head", 0, 1))
    if G.obj != "none":
        s.term([("R_n",), ("!", "ph_adp"), ("ph_case", C(G.obj))], ("o_head", 0, 1))
    return Block("C", [h.build() for h in heads], [s.build()])


def _clause_has(L: Layout, name: str, member: str, routes: list[tuple[str, str]]) -> HeadBuilder:
    P = L.n("pos_oh")
    h = HeadBuilder(L, name).bilinear("clause_r", "clause_r", np.eye(P, dtype=DT) * 2 * B).const(member, B) \
        .const("bos", HAS)
    for src, dst in routes:
        h.route(src, dst)
    return h


def block_d(L: Layout, G: Grammar) -> Block:
    P = L.n("pos_oh")
    read = HeadBuilder(L, "read_noun").bilinear("head_oh", "pos_oh", np.eye(P, dtype=DT) * B)
    for src, dst in (("ph_case", "h_case"), ("ph_hascase", "h_hascase"), ("ph_adp", "h_adp"), ("ph_det", "h_det"),
                     ("ph_own", "h_own"), ("ph_num", "h_num"), ("ph_one", "h_one"), ("ph_adj", "h_adj"),
                     ("ph_adj2", "h_adj2"), ("common", "h_common"), ("is_gen", "h_gen"), ("ph_gown", "h_gown"),
                     ("bare", "h_bare"), ("x_head", "h_x"), ("o_head", "h_o"), ("m_pl", "h_mpl"), ("ph_date", "h_date"),
                     ("ph_def", "h_def"), ("ph_indef", "h_indef")):
        read.route(src, dst)
    prior = HeadBuilder(L, "bare_before").bilinear("clause_r", "clause_r", np.eye(P, dtype=DT) * 2 * B) \
        .bilinear("pos_oh", "pos_oh", table("before")).const("bare", B).const("bos", HAS).route("bare", "prior_bare") \
        .route("k_wh", "prior_wh")
    hasgen = HeadBuilder(L, "has_of").bilinear("pos_oh", "ph_gown", np.eye(P, dtype=DT) * 2 * B) \
        .const("is_gen", B).const("bos", HAS).route("is_gen", "ph_hasgen")
    later = HeadBuilder(L, "bare_after").bilinear("clause_r", "clause_r", np.eye(P, dtype=DT) * 2 * B) \
        .bilinear("pos_oh", "pos_oh", table("after")).const("bare", B).const("bos", HAS).route("bare", "bare_later")
    obj_later = HeadBuilder(L, "object_after").bilinear("clause_r", "clause_r", np.eye(P, dtype=DT) * 2 * B) \
        .bilinear("pos_oh", "pos_oh", table("after")).const("o_head", B).const("bos", HAS).route("o_head", "o_later")
    # "the king and the queen": a noun joined by "and" counts bare phrases only before the noun ahead of its "and"
    left = HeadBuilder(L, "bare_before_left").bilinear("clause_r", "clause_r", np.eye(P, dtype=DT) * 2 * B) \
        .bilinear("nl_oh", "pos_oh", table("before")).const("bare", B).const("bos", HAS).route("bare", "prior_left")
    opener = HeadBuilder(L, "clause_opener").bilinear("clause_r", "pos_oh", np.eye(P, dtype=DT) * B) \
        .route("imp_open", "c_imp")
    and_next = _step(L, "next_and", "next", [("npand", "n_and")])  # "the king and ...": the first of two joined
    # a bare phrase later in the clause with no verb ahead of it: what a fronted question object leaves (#2956)
    pre = HeadBuilder(L, "bare_before_verb").bilinear("clause_r", "clause_r", np.eye(P, dtype=DT) * 2 * B) \
        .bilinear("pos_oh", "pos_oh", table("after")).const("bare", B).const("lv", -2 * B) \
        .route("bare", "wh_pre")
    heads = [read, prior, hasgen, later, obj_later, left, opener, and_next, pre,
             _clause_has(L, "clause_verb", "R_v", [("R_v", "c_v"), ("m_tense", "c_vtense"), ("m_neg", "c_vneg")]),
             _clause_has(L, "clause_copula", "k_cop", [("k_cop", "c_cop"), ("k_cop_past", "c_cop_past"),
                                                       ("k_cop_fut", "c_cop_fut"), ("m_neg", "c_cop_neg")]),
             _clause_has(L, "clause_modal", "k_mod", [("k_mod", "c_mod")]),
             HeadBuilder(L, "question").const("k_qmark", B).const("bos", BOSD).route("k_qmark", "c_q")]
    s1 = Logic(L)  # roles, on nouns: by case first; bare phrases in the order the spec says S and O come
    first, second = ("hz_S", "hz_O") if G.s_first else ("hz_O", "hz_S")
    base = [("R_n",), ("!", "is_gen")]
    lone, after = base + [("bare",), ("!", "ph_and"), ("!", "prior_bare")], base + [("bare",), ("!", "ph_and"), ("prior_bare",)]
    if G.wh_bare:  # "Elav lo rev facit?": a question word with another bare phrase before the verb is the object
        s1.term(lone + [("!", "k_wh")], (first, 0, 1))
        s1.term(lone + [("k_wh",), ("!", "wh_pre")], (first, 0, 1))
        s1.term(lone + [("k_wh",), ("wh_pre",)], (second, 0, 1))
        s1.term(after + [("!", "prior_wh")], (second, 0, 1))
        s1.term(after + [("prior_wh",), ("lv",)], (second, 0, 1))
        s1.term(after + [("prior_wh",), ("!", "lv")], (first, 0, 1))
    else:
        s1.term(lone, (first, 0, 1))
        s1.term(after, (second, 0, 1))
    s1.term(base + [("bare",), ("ph_and",), ("!", "prior_left")], (first, 0, 1))  # the same role as the noun before
    s1.term(base + [("bare",), ("ph_and",), ("prior_left",)], (second, 0, 1))
    s1.term(base + [("o_head",)], ("hz_O", 0, 1))
    s1.term([("k_psubj",), ("!", "bare_later")], ("hz_S", 0, 1))  # a dropped subject, when no subject is said
    # a pronoun or name in the recipient case ahead of an object is English's bare indirect object ("gave her the
    # gold"), the reading the forward compiler gives such a word; any other case phrase is a place (X)
    x_ways = [[("x_head",)]]
    if G.rcp:
        rc = ("ph_case", G.cases.index(G.rcp))
        x_ways = [[("x_head",), ("!",) + rc], [("x_head",), rc, ("ph_adp",)],
                  [("x_head",), rc, ("!", "ph_adp"), ("!", "o_later")],
                  [("x_head",), rc, ("!", "ph_adp"), ("o_later",), ("!", "r_pron"), ("!", "k_name")]]
        io = base + [("x_head",), rc, ("!", "ph_adp"), ("o_later",)]
        for who in ([("r_pron",)], [("k_name",), ("!", "r_pron")]):
            s1.term(io + who, [("rcp_io", 0, 1), ("hz_O", 0, 1)])
    for way in x_ways:
        s1.term(base + way, ("hz_X", 0, 1))
        if G.x_after_s:  # a place said before the subject was put first on purpose ("In the spring, the woodward")
            s1.term(base + way + [("bare_later",)], ("lead", 0, 1))
    s1.term([("!", "c_v"), ("!", "c_mod")], ("copular", 0, 1))  # no main verb: a copula clause, said or not
    s1.term([("ph_num",), ("!", "ph_one")], ("cnt_pl", 0, 1))
    s2 = Logic(L)
    # a subject joined by "and" is plural ("the king and the queen sleep", "he and I are")
    any_of(s2, [("m_pl",), ("cnt_pl",), ("k_plpron",), ("ph_and",), ("n_and",), ("m_du",)], "s_pl", [("hz_S",)])
    s2.term([("hz_S",), ("k_p1s",), ("!", "ph_and"), ("!", "n_and")], ("s_1s", 0, 1))
    any_of(s2, [("hz_O",), ("hz_X",), ("lone",)], "comp")
    s2.term([("hz_S",), ("copular",), ("!", "c_cop"), ("!", "c_mod")], ("needcop", 0, 1))
    return Block("D", [h.build() for h in heads], [s1.build(), s2.build()])
