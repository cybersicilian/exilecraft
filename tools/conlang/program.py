"""The weight-space program: every weight of an English-to-conlang transformer, written by hand from the language's
spec (spec.py). No training, no fitting: the same program compiles any spec, and the language's choices (word
order, noun-phrase order, where case goes, its copula and modal words, its roots) enter only as which weights are
written. Ported from the Urun translator (tools/urun/wsp), which it must still match given Urun's spec.

The network is an encoder of seven blocks and a one-head decoder (relative clauses: relative.py, which adds a few
heads and terms to A-D, block R between E and F, and two counts to F). What each block computes, in native units:

  A  read the neighbours   heads: previous token, next token.  MLP: word readings (is this "cut" a verb or a
                           noun? "near" an adjective or a preposition?), from the word's classes and its neighbours.
  B  find clause cuts      heads: nearest verb to the left, nearest verb to the right.  MLP: a comma or joining
                           conjunction with a verb on each side opens a clause; governors (verb, preposition, "of").
  C  place each word       heads: its clause, whether its clause's verb came before it, its outer governor (verb
                           or preposition: object or place zone), its inner governor (the case it takes), the noun
                           an "of" hangs on, the next token.
  D  find phrase heads     heads: the noun a modifier belongs to; the "of" a word sits under.
  E  decide each word      heads: the modifiers a noun has, the determiner its phrase has, and the clause's
                           negation, tense auxiliaries, copula, main verb, modal, subject and question mark.
                           MLP (staged): what the word becomes (root, plural, derivation, tense, case, negation),
                           whether it is said at all, and its sort key: zone (clause conjunction, then S, X, O
                           and V in the language's order, then the end mark), anchor (its own place, its noun's,
                           or its owner's) and slot (its place in the noun phrase, from the spec's template).
  F  rank                  heads: count the words said before it in its clause by key, and in earlier clauses.
                           MLP: the two counts, read off 1/(n+1), summed to a position.
  decoder                  output position t attends to the word ranked t and copies its root and endings.

Scores use B = 2000 for a condition met, a recency slope of 20 per position and -1e5 for a masked position, so
every softmax is saturated: attention picks exactly, and averages are exact fractions."""
from __future__ import annotations

import numpy as np

from nn import DT, Block, HeadBuilder, Layout, Logic, Model
from keys import build_order, key_size, slots_of
import relative as rel
from spec import PERSONS
from tokens import ASPECTS, DEFS, DERIVS, EVIDS, LEX, MORPH, P, SLOTS, TENSES, Token, Vocab

B, BOSD, BOSX, SLOPE, MASK = 2000.0, 1000.0, 3000.0, 20.0, -1e5


def table(kind: str, w: float = MASK, n: int = P) -> np.ndarray:
    """Position tables over (query a, key b)."""
    a, b = np.meshgrid(np.arange(n), np.arange(n), indexing="ij")
    cond = {"before": b >= a, "after": b <= a, "upto": b > a, "prev": b == a - 1, "next": b == a + 1,
            "eq": b == a, "lt": b < a}[kind]
    return np.where(cond, w, 0.0).astype(DT)


def layout(V: Vocab) -> Layout:
    L = Layout()
    for name, n in (("one", 1), ("bos", 1), ("pos_oh", P), ("pos_sc", 1), ("lemma", len(V.english)), ("slot", SLOTS),
                    ("case_of", len(V.cases)), ("synth", 1)):
        L.add(name, n)
    for f in LEX:
        L.add(f)
    for f in MORPH:
        L.add("m_" + f)
    flags = """p_inof p_time R_ger date after_n leadstop lone_adj ginn
        p_bos p_art p_det p_adj p_num p_gen p_poss p_pron p_name p_casep p_postp p_to
        n_be n_and n_noun n_adj n_slot n_name n_num n_close n_art n_det n_poss n_npstart iobj
        vfree vok ingstart auxany n_nn drop_there leadc R_v R_p demo_det demo_pron own R_adj R_n m_det m_num R_adv vg
        lv rv vmark open R_pf conjw postp_tok gin gout hf modany vgopen be_any gc_acc
        postv z_pp z_obj nx_open nx_and npand h_isn h_npand h_time inof
        hm_adj hm_det hm_num hm_pldet nd_det nd_adj nd_num m_art hm_def hm_indef hm_art nd_def nd_indef nd_art
        hmDEF hmINDEF hmART ndDEF ndINDEF ndART c_neg c_fut c_past c_be c_have c_do c_main c_can c_must c_subj c_q
        hmA hmD hmN hmPL ndD ndA ndN cNEG cFUT cPAST cBE cHAVE cDO cMAIN cCAN cMUST cSUBJ cQ d1 d2 d3 d4
        rd_noun rd_pron rd_verb rd_adj rd_adv rd_det rd_conj rd_postp rd_punct
        passive imp bemark copneg timehead bearer modh
        z_conj z_S z_X z_O z_V z_end plain ofb_word emitted o_neg o_pl x_same x_prev rank_sc o_end
        subjc c_bpast c_bpres c_bbase cBPAST cBPRES cBBASE cBM fin
        p_that p_conj p_comma n_pron n_aux n_verb n_past n_3s n_fin npish npst lrep nn_isn nn_fin copen cmpw iopen incomp hosts ovb hosts2
        late early x_next x_after cfirst clast o_cfirst o_clast
        p_be pp_pron n_two hm_two cadj hmTWO vprog c_prog cPROG c_evd c_evi c_evr cEVD cEVI cEVR o_du sdu
        n_np2 nn_np whobj whadv whf""".split()
    for f in flags:
        L.add(f)
    C = len(V.cases)
    for name, n in (("gcase", C), ("gc", C), ("clause_oh", P), ("clause_r", P), ("ofh_oh", P), ("root_oh", P),
                    ("root_r", P), ("root_q", P), ("root_late", P),
                    ("head_oh", P), ("ofb_oh", P), ("prevpos", P), ("p_ofb", P), ("hm_oh", P), ("hd_oh", P), ("hA_oh", P), ("hN_oh", P), ("hR_oh", P),
                    ("anchor", P),
                    ("sub", len(slots_of(V.spec))), ("root", len(V.roots)), ("o_deriv", len(DERIVS)),
                    ("o_tense", len(TENSES)), ("o_case", C), ("o_def", len(DEFS)),
                    ("o_asp", len(ASPECTS)), ("o_evid", len(EVIDS)),
                    ("gnd", len(V.spec.gender_classes())), ("mgnd", len(V.spec.gender_classes())),
                    ("sgnd", len(V.spec.gender_classes())), ("cgnd", len(V.spec.gender_classes())),
                    ("o_gen", len(V.spec.gender_classes())), ("o_agr", 1),
                    ("pn", len(PERSONS)), ("cpn", len(PERSONS)), ("spn", len(PERSONS)), ("o_pn", len(PERSONS)), ("key", key_size(V.spec)),
                    ("rank_oh", P), ("rank_e", P), ("outpos", P)):
        L.add(name, n)
    rel.add_layout(L, len(V.spec.gender_classes()))
    rel.add_key_layout(L, key_size(V.spec))
    return L


def embed(L: Layout, V: Vocab, toks: list[Token]) -> np.ndarray:
    x = np.zeros((len(toks), L.d), DT)
    eng = {w: i for i, w in enumerate(V.english)}
    for i, t in enumerate(toks):
        x[i, L.i("one")] = 1
        x[i, L.i("pos_oh", i)] = 1
        x[i, L.i("pos_sc")] = i
        if t.word is None:
            x[i, L.i("bos")] = 1
            continue
        if t.lemma in eng:
            x[i, L.i("lemma", eng[t.lemma])] = 1
        if t.slot >= 0:
            x[i, L.i("slot", t.slot)] = 1
        x[i, L.i("case_of", V.cases.index(t.case_of))] = 1 if "casep" in t.lex else 0
        for f in t.lex:
            x[i, L.i(f)] = 1
        for f in t.morph:
            x[i, L.i("m_" + f)] = 1
        if t.gender != "none":
            x[i, L.i("gnd", V.spec.gender_classes().index(t.gender))] = 1
        if t.person != "none":
            x[i, L.i("pn", PERSONS.index(t.person))] = 1
        if "synth" in t.lex:
            x[i, L.i("synth")] = 1
    return x


BOS_MEMBERS = {"open", "iopen", "vgopen", "gin", "gout", "hf", "ginn", "rev"}  # sets that hold BOS already (it opens the first clause)


def nearest(L: Layout, name: str, member: str, where: str) -> HeadBuilder:
    """The nearest token in `member` before (or after, or up to and including) this one; BOS when there is none."""
    h = HeadBuilder(L, name).bilinear("pos_oh", "pos_oh", table(where)).const(member, B)
    if member not in BOS_MEMBERS:
        h.const("bos", BOSD)
    return h.slope(-SLOPE if where == "after" else SLOPE)


def routes(h: HeadBuilder, pairs: str) -> HeadBuilder:
    for p in pairs.split():
        src, dst = p.split(">")
        h.route(src, dst)
    return h


def block_a(L: Layout) -> Block:
    prev = routes(HeadBuilder(L, "prev").bilinear("pos_oh", "pos_oh", table("prev", B)),
                  "bos>p_bos art>p_art det>p_det can_adj>p_adj num>p_num m_gen>p_gen posspron>p_poss pron>p_pron "
                  "name>p_name casep>p_casep postp>p_postp to>p_to time>p_time pos_oh>prevpos that_w>p_that conj>p_conj "
                  "comma>p_comma be_pres>p_be be_past>p_be be_base>p_be " + rel.A_PREV)
    nxt = routes(HeadBuilder(L, "next").bilinear("pos_oh", "pos_oh", table("next", B)),
                 "be_pres>n_be be_past>n_be be_base>n_be and>n_and can_noun>n_noun can_adj>n_adj slotword>n_slot "
                 "name>n_name num>n_num close>n_close art>n_art det>n_det posspron>n_poss pron>n_pron "
                 "have>n_aux do>n_aux fut>n_aux can>n_aux must>n_aux can_verb>n_verb m_past>n_past m_3s>n_3s two>n_two")
    prev2 = HeadBuilder(L, "prev2").bilinear("pos_oh", "pos_oh", np.where(
        np.arange(P)[None, :] == np.arange(P)[:, None] - 2, B, 0).astype(DT)).const("bos", BOSD) \
        .route("pron", "pp_pron").route("be_pres", "pp_be").route("be_past", "pp_be").route("be_base", "pp_be")
    s1 = Logic(L)
    blockers = [("!", f) for f in ("p_art", "p_det", "p_adj", "p_num", "p_gen", "p_poss")]
    s1.term(blockers + [("!", "p_casep"), ("!", "p_postp")], ("vfree", 0, 1))
    # "we two saw": a count after a pronoun is the pronoun's, so the word after it may still be the verb
    s1.term([b for b in blockers if b[1] != "p_num"] + [("p_num",), ("pp_pron",), ("!", "p_casep"), ("!", "p_postp")],
            ("vfree", 0, 1))
    s1.term(blockers + [("p_to",)], ("vfree", 0, 1))  # "to" + verb
    s1.term([], ("vok", 0, 1))
    s1.term([("!", f) for f in ("m_past", "m_3s", "p_bos", "p_pron", "p_name")], ("vok", 0, -1))
    s1.term([("m_ing",), ("p_bos",)], ("ingstart", 0, 1))
    for f in ("be_pres", "be_past", "be_base", "have", "do", "fut", "can", "must", "neg"):
        s1.term([(f,)], ("auxany", 0, 1))
    s1.term([], ("n_nn", 0, 1))
    s1.term([("!", f) for f in ("n_noun", "n_adj", "n_slot", "n_name", "n_num")], ("n_nn", 0, -1))
    s1.term([("there",), ("n_be",)], ("drop_there", 0, 1))
    np2 = [("!", f) for f in ("n_art", "n_det", "n_poss", "n_pron", "n_name", "n_num")]  # a phrase starts next
    s1.term([], ("n_np2", 0, 1))                                                       # ("did the king", "did he")
    s1.term(np2, ("n_np2", 0, -1))
    s1.term(np2 + [("n_noun",), ("!", "n_verb")], ("n_np2", 0, 1))
    s1.term([], ("n_npstart", 0, 1))
    s1.term([("!", f) for f in ("n_art", "n_det", "n_poss", "n_noun", "n_adj", "n_num", "n_name", "n_slot")],
            ("n_npstart", 0, -1))
    s1.term([("conj",), ("p_bos",)], ("leadc", 0, 1))
    # a finite verb next ("the hall would open", "he slept"): what makes a noun the subject of a clause of its own
    s1.term([("n_be",)], ("n_fin", 0, 1))
    s1.term([("n_aux",), ("!", "n_be")], ("n_fin", 0, 1))
    s1.term([("n_verb",), ("n_past",), ("!", "n_be"), ("!", "n_aux")], ("n_fin", 0, 1))
    s1.term([("n_verb",), ("n_3s",), ("!", "n_past"), ("!", "n_be"), ("!", "n_aux")], ("n_fin", 0, 1))
    starts = ("art", "det", "posspron", "pron", "name", "can_noun", "num", "can_adj", "slotword")
    s1.term([], ("npish", 0, 1))
    s1.term([("!", f) for f in starts], ("npish", 0, -1))
    s2 = Logic(L)
    s2.term([("npish",)] + blockers, ("npst", 0, 1))  # the first word of a noun phrase
    for ing, out in (((("!", "m_ing"),), "R_v"), ((("m_ing",), ("!", "p_be")), "R_ger")):  # an -ing form after the
        s2.term([("can_verb",), ("vfree",), ("!", "can_noun"), ("!", "ingstart"), *ing], (out, 0, 1))  # verb: a gerund
        s2.term([("can_verb",), ("vfree",), ("can_noun",), ("vok",), ("!", "ingstart"), *ing], (out, 0, 1))
    s2.term([("can_verb",), ("m_ing",), ("p_be",)], ("R_v", 0, 1))  # "was building": the verb, in its progressive
    no_art = [("!", "p_art"), ("!", "p_det"), ("!", "n_close")]
    s2.term([("casep",), ("!", "of")] + no_art, ("R_p", 0, 1))
    s2.term([("postp",), ("!", "casep")] + no_art, ("R_p", 0, 1))
    s2.term([("demo",), ("n_nn",)], ("demo_det", 0, 1))
    s2.term([("demo",), ("!", "n_nn")], ("demo_pron", 0, 1))
    s2.term([("posspron",), ("!", "pron")], ("own", 0, 1))
    s2.term([("posspron",), ("pron",), ("n_nn",)], ("own", 0, 1))  # "her" before a noun
    s2.term([("m_gen",), ("!", "posspron")], ("own", 0, 1))
    s3 = Logic(L)
    free = [("!", "R_v"), ("!", "R_p"), ("!", "m_gen"), ("!", "R_ger")]
    s3.term([("can_adj",), ("!", "can_noun"), ("!", "demo")] + free, ("R_adj", 0, 1))
    s3.term([("can_adj",), ("can_noun",), ("n_nn",)] + free, ("R_adj", 0, 1))
    s3.term([("can_noun",), ("!", "can_adj"), ("!", "det")] + free, ("R_n", 0, 1))
    s3.term([("can_noun",), ("can_adj",), ("!", "n_nn")] + free, ("R_n", 0, 1))
    s3.term([("pron",), ("!", "posspron"), ("!", "demo")], ("R_n", 0, 1))
    s3.term([("pron",), ("posspron",), ("!", "n_nn")], ("R_n", 0, 1))
    s3.term([("demo_pron",)], ("R_n", 0, 1))
    s3.term([("name",), ("!", "m_gen")], ("R_n", 0, 1))
    s3.term([("det",), ("!", "demo")], ("m_det", 0, 1))
    s3.term([("demo_det",)], ("m_det", 0, 1))
    s3.term([("num",), ("!", "p_time")], ("m_num", 0, 1))
    s3.term([("num",), ("p_time",)], ("date", 0, 1))  # "year 59": an ordinal, before its noun
    s3.term([("can_adv",), ("!", "conj"), ("!", "R_v"), ("!", "R_p"), ("!", "can_noun"), ("!", "can_adj"),
             ("!", "drop_there"), ("!", "demo")], ("R_adv", 0, 1))
    s3.term([("R_v",)], ("vg", 0, 1))
    s3.term([("auxany",)], ("vg", 0, 1))
    rel.a_terms(s1, s3)
    return Block("A", [prev.build(), nxt.build(), prev2.build()], [s1.build(), s2.build(), s3.build()])


def block_b(L: Layout, V: Vocab) -> Block:
    left = nearest(L, "verb_left", "vg", "before").const("bos", B - BOSD).route("vg", "lv").route("report", "lrep")
    right = nearest(L, "verb_right", "vg", "after").const("close", B).route("vg", "rv").route("adjv", "rv_adj")
    nxt = HeadBuilder(L, "next_np").bilinear("pos_oh", "pos_oh", table("next", B)).route("n_np2", "nn_np")
    # the phrase's noun: the first noun, verb, conjunction, preposition or end at or after this word; is it a noun,
    # and does a finite verb follow it
    ahead = HeadBuilder(L, "noun_ahead").bilinear("pos_oh", "pos_oh", table("lt"))
    for f in ("R_n", "vg", "conj", "close", "R_p"):
        ahead.const(f, B)
    ahead.slope(-SLOPE).route("R_n", "nn_isn").route("n_fin", "nn_fin")
    s1 = Logic(L)
    s1.term([("bos",)], ("open", 0, 1))
    s1.term([("joinconj",), ("lv",), ("rv",)], ("open", 0, 1))
    s1.term([("comma",), ("lv",), ("rv",)], ("open", 0, 1))
    complement_cuts(s1)
    rel.b_open(s1)
    s2 = Logic(L)
    s2.term([("R_p",), ("!", "open"), ("!", "leadc")], ("R_pf", 0, 1))
    s2.term([("conj",), ("!", "R_p"), ("!", "demo"), ("!", "pron")], ("conjw", 0, 1))
    s2.term([("conj",), ("R_p",), ("open",), ("!", "demo"), ("!", "pron")], ("conjw", 0, 1))
    s2.term([("conj",), ("R_p",), ("leadc",), ("!", "open"), ("!", "demo"), ("!", "pron")], ("conjw", 0, 1))
    s2.term([("R_p",), ("postp",), ("!", "casep"), ("!", "open"), ("!", "leadc")], ("postp_tok", 0, 1))
    for f in ("be_pres", "be_past", "be_base"):
        s2.term([(f,)], ("be_any", 0, 1))
    s2.term([("R_v",)], ("gc_acc", 0, 1))
    # the verb that ends a verb group: a main verb, or an auxiliary with no verb after it ("was" in "was in the
    # hall"). Only it puts what follows after the verb: in "Did the king see", "the king" is still the subject.
    s2.term([("R_v",)], ("vmark", 0, 1))
    s2.term([("R_v",), ("m_ing",)], ("vprog", 0, 1))
    s2.term([("vg",), ("!", "R_v"), ("!", "rv")], ("vmark", 0, 1))  # only a main verb takes an object; "did he" leaves "he" alone
    s2.term([("R_adj",)], ("modany", 0, 1))
    s2.term([("m_det",)], ("modany", 0, 1))
    s2.term([("m_num",)], ("modany", 0, 1))
    s2.term([("art",)], ("modany", 0, 1))  # every article points at its noun, said or not (an ending needs it too)
    for kind, flag in (("definite", "art_def"), ("indefinite", "art_indef")):
        if V.spec.article(kind)[0] == "word":  # an article said as its own word
            s2.term([(flag,)], ("m_art", 0, 1))
    s3 = Logic(L)
    for out, members in (("gin", ("vg", "R_pf", "of", "open")), ("gout", ("vg", "R_pf", "open")),
                         ("vgopen", ("vmark", "open")), ("ginn", ("vg", "R_pf", "of", "open", "R_n")),
                         ("hf", ("R_n", "vg", "open", "close", "R_pf", "of", "conjw"))):
        s3.term([], (out, 0, 1))
        s3.term([("!", m) for m in members], (out, 0, -1))
    C, obj = V.cases.index, V.spec.role("object")
    if obj != "none":
        s3.term([("gc_acc",)], ("gc", C(obj), 1))
    for c in V.cases[1:]:  # "of" gives its case (the possessor's) like any case-preposition
        s3.term([("of",), ("case_of", C(c))], ("gc", C(c), 1))
        s3.term([("R_pf",), ("case_of", C(c))], ("gc", C(c), 1))
    s2.term([("open",), ("!", "copen"), ("!", "ropen")], ("iopen", 0, 1))  # a clause of its own, not one said,
    question_words(s2)                                                        # known or relative
    rel.b_terms(s2, s3)
    heads = [left.build(), right.build(), ahead.build(), nxt.build(), rel.b_head(L, nearest).build()]
    return Block("B", heads, [s1.build(), s2.build(), s3.build()])


def question_words(s2: Logic) -> None:
    """A question word English fronts (#2203). whobj: "what" in "what did the king build", an object (an auxiliary
    and then a phrase follow it; in "who will build" it is the subject). whadv: "where" in "where did he sleep",
    "where is the king". whf: either, or a subject ("who built the hall"); not "when" opening a clause. keys.py
    places them by wh.at: where the answer would go (in situ) or first in the clause (front)."""
    at = [("wh",), ("p_bos",)]
    s2.term(at + [("pron",), ("n_aux",), ("nn_np",)], ("whobj", 0, 1))
    s2.term(at + [("!", "pron"), ("n_aux",)], ("whadv", 0, 1))
    s2.term(at + [("!", "pron"), ("!", "n_aux"), ("n_be",)], ("whadv", 0, 1))
    s2.term(at + [("pron",)], ("whf", 0, 1))
    s2.term(at + [("!", "pron"), ("n_aux",)], ("whf", 0, 1))
    s2.term(at + [("!", "pron"), ("!", "n_aux"), ("n_be",)], ("whf", 0, 1))


def complement_cuts(s1: Logic) -> None:
    """Where a complement clause (what was said, known, told) starts. After "that" with a verb on each side and a
    new phrase next: "said that the queen slept" ("that" then stands for nothing: the language's complementizer is
    added to the clause's first or last word). Or with no "that", after a verb of saying or knowing, at a phrase
    whose noun has a finite verb next: "told him the hall would open", "knew he slept"."""
    nxt = ["n_art", "n_det", "n_poss", "n_pron", "n_name"]
    for i, f in enumerate(nxt):  # one term per next word's kind, each excluding those before it
        lits = [("that_w",), ("lv",), ("rv",), (f,)] + [("!", g) for g in nxt[:i]]
        outs = [("open", 0, 1), ("copen", 0, 1), ("cmpw", 0, 1)]
        # "that" read as a pronoun ("that the") or a determiner ("that John") is neither
        outs += [("m_det", 0, -1)] if f == "n_name" else [("R_n", 0, -1)]
        for not_rel in ([("!", "rcand")], [("rcand",), ("lrep",)]):  # "the hall that the king built" is relative
            s1.term(lits + not_rel, outs)
    s1.term([("npst",), ("lrep",), ("nn_isn",), ("nn_fin",), ("!", "p_that"), ("!", "p_conj"), ("!", "p_comma"),
             ("!", "bos"), ("!", "rcand")],
            [("open", 0, 1), ("copen", 0, 1)])


def block_c(L: Layout) -> Block:
    clause = nearest(L, "clause", "open", "upto").const("ropen", -B).route("pos_oh", "clause_oh") \
        .route("copen", "incomp")  # a relative clause's words are moved to theirs below (relative.c_terms)
    root = nearest(L, "root_clause", "iopen", "upto").route("pos_oh", "root_oh")  # the clause a complement is in
    hosts = nearest(L, "next_clause", "open", "after").const("ropen", -B).route("copen", "hosts")  # a complement follows
    postv = nearest(L, "verb_seen", "vgopen", "before").route("vmark", "postv")
    outer = routes(nearest(L, "outer_governor", "gout", "before"), "R_pf>z_pp vg>z_obj")
    inner = nearest(L, "inner_governor", "gin", "before").route("gc", "gcase")
    ofh = nearest(L, "of_noun", "R_n", "before").route("pos_oh", "ofh_oh")
    after_n = nearest(L, "noun_or_governor", "ginn", "before").route("R_n", "after_n")
    nxt = routes(HeadBuilder(L, "next2").bilinear("pos_oh", "pos_oh", table("next", B)), "open>nx_open and>nx_and")
    s1 = Logic(L)
    s1.term([("nx_and",), ("!", "nx_open")], ("npand", 0, 1))
    for a in range(P):
        s1.term([("root_oh", a), ("!", "bos")], ("root_r", a, 1))
    rel.c_terms(s1)
    heads = (clause, postv, outer, inner, ofh, after_n, nxt, root, hosts, rel.c_head(L, nearest),
             rel.c_prev_head(L, nearest))
    return Block("C", [h.build() for h in heads], [s1.build()])


def block_d(L: Layout, V: Vocab) -> Block:
    head = routes(nearest(L, "phrase_head", "hf", "after"), "pos_oh>head_oh R_n>h_isn npand>h_npand time>h_time")
    # under "of" only up to the owner's noun: "of year 59 the order" ends at "year"
    inof = routes(nearest(L, "under_of", "ginn", "before"), "of>inof ofh_oh>ofb_oh")
    s0 = object_complement(L, V)
    s1 = Logic(L)  # what each modifier points at, kept only on modifiers, so BOS can never seem to point
    for a in range(P):
        s1.term([("head_oh", a), ("modany",), ("!", "bos")], ("hm_oh", a, 1))
        s1.term([("head_oh", a), ("m_det",), ("!", "bos")], ("hd_oh", a, 1))
        s1.term([("head_oh", a), ("R_adj",), ("!", "bos"), ("!", "cadj")], ("hA_oh", a, 1))  # attributive only
        s1.term([("head_oh", a), ("m_num",), ("!", "bos")], ("hN_oh", a, 1))
        s1.term([("head_oh", a), ("art",), ("!", "bos")], ("hR_oh", a, 1))
    # who could be the clause's subject: a noun or pronoun outside a place phrase and an of-phrase. A pronoun has
    # its person from the embedding; a noun is third person, plural when it is or when "and" joins it to another.
    s1.term([("R_n",), ("!", "z_pp"), ("!", "inof"), ("!", "whobj"), ("!", "ropo")], ("subjc", 0, 1))
    s1.term([("R_n",), ("z_pp",), ("after_n",), ("!", "postv"), ("!", "inof")], ("subjc", 0, 1))  # "in the hall the queen"
    third = [("R_n",), ("!", "pron"), ("!", "demo")]
    s1.term(third + [("m_pl",), ("!", "npand")], ("pn", PERSONS.index("3pl"), 1))
    s1.term(third + [("!", "m_pl"), ("!", "npand")], ("pn", PERSONS.index("3sg"), 1))
    coordinated_person(s1)
    if V.spec.g["affixes"].get("dual"):  # "we two", "you two": the dual person
        for k, du in (("1sg", "1du"), ("1pl", "1du"), ("2sg", "2du"), ("2pl", "2du"), ("3sg", "3du"), ("3pl", "3du")):
            s1.term([("pron",), ("n_two",), ("pn", PERSONS.index(k))], [("pn", PERSONS.index(k), -1),
                                                                         ("pn", PERSONS.index(du), 1)])
    conj = nearest(L, "conjunct", "R_n", "after").route("pn", "cpn")  # the noun or pronoun after "and"
    rel.d_terms(s1, len(V.spec.gender_classes()))
    s1.term([("vgs",), ("!", "inrel")], ("ovb", 0, 1))  # a verb group of a clause the relative isn't (#3139)
    heads = [head, inof, conj, rel.d_head(L)] + rel.d_resume_heads(L, nearest)
    return Block("D", [h.build() for h in heads], [s0.build(), s1.build()] + [m.build() for m in rel.d_resume(L)])


def object_complement(L: Layout, V: Vocab) -> Logic:
    """"Left the hazel long", "found the hall empty": an adjective after the verb with no noun of its own, right
    after a noun (cadj), says what the object became or was left as. It agrees with the object, not the subject
    (agree.py), and takes role.complement's case when the language has one (keys.py). object.complement: phrase
    makes it a member of the object's phrase instead, placed and cased as an adjective of that noun (Urun)."""
    s0 = Logic(L)
    cond = [("R_adj",), ("!", "h_isn"), ("postv",), ("after_n",)]
    s0.term(cond, ("cadj", 0, 1))
    if V.spec.g["object"]["complement"] == "phrase":
        s0.term(cond, ("h_isn", 0, 1))
        for a in range(P):
            s0.term(cond + [("head_oh", a)], ("head_oh", a, -1))
            s0.term(cond + [("ofh_oh", a)], ("head_oh", a, 1))
    return s0


def coordinated_person(s1: Logic) -> None:
    """"He and I", "the king and I": a phrase joined by "and" takes the plural of the first person either side
    has, else of the second, else the third (he and I: 1pl; you and he: 2pl; the king and the queen: 3pl). A
    pronoun's own person (from the embedding) gives way to it."""
    P = PERSONS.index
    both = [("R_n",), ("npand",)]
    for k in range(1, len(PERSONS)):
        s1.term(both + [("pn", k)], ("pn", k, -1))
    first = [("pn", P("1sg")), ("pn", P("1pl")), ("cpn", P("1sg")), ("cpn", P("1pl"))]
    second = [("pn", P("2sg")), ("pn", P("2pl")), ("cpn", P("2sg")), ("cpn", P("2pl"))]
    no = lambda lits: [("!",) + x for x in lits]  # noqa: E731
    s1.term(both, ("pn", P("1pl"), 1))
    s1.term(both + no(first), ("pn", P("1pl"), -1))
    s1.term(both + no(first), ("pn", P("2pl"), 1))
    s1.term(both + no(first) + no(second), ("pn", P("2pl"), -1))
    s1.term(both + no(first) + no(second), ("pn", P("3pl"), 1))


def block_e(L: Layout, V: Vocab) -> Block:
    mods = routes(HeadBuilder(L, "modifiers").bilinear("pos_oh", "hm_oh", np.eye(P) * B).const("bos", 0.5 * B), "R_adj>hm_adj m_det>hm_det m_num>hm_num pldet>hm_pldet "
                  "art_def>hm_def art_indef>hm_indef m_art>hm_art two>hm_two both>hm_two")
    dets = [HeadBuilder(L, "phrase_" + t).bilinear("head_oh", key, np.eye(P) * B).const("bos", 0.5 * B)
            .route(flag, dst).build()
            for t, key, flag, dst in (("det", "hd_oh", "m_det", "nd_det"), ("adj", "hA_oh", "R_adj", "nd_adj"),
                                      ("num", "hN_oh", "m_num", "nd_num"))]
    dets.append(routes(HeadBuilder(L, "phrase_art").bilinear("head_oh", "hR_oh", np.eye(P) * B).const("bos", 0.5 * B),
                       "art_def>nd_def art_indef>nd_indef m_art>nd_art").build())
    prev_of = routes(HeadBuilder(L, "prev_of").bilinear("pos_oh", "pos_oh", table("prev", B)),
                     "inof>p_inof ofb_oh>p_ofb")  # a date follows its noun into an of-phrase
    heads = [mods.build(), *dets, prev_of.build()]
    for flag, dst in (("neg", "c_neg"), ("fut", "c_fut"), ("aux_past", "c_past"), ("be_any", "c_be"),
                      ("have", "c_have"), ("do", "c_do"), ("R_v", "c_main"), ("can", "c_can"), ("must", "c_must"),
                      ("be_past", "c_bpast"), ("be_pres", "c_bpres"), ("be_base", "c_bbase"), ("vprog", "c_prog"),
                      ("evid_direct", "c_evd"), ("evid_inferred", "c_evi"), ("evid_reported", "c_evr")):
        heads.append(HeadBuilder(L, "clause_" + flag).bilinear("clause_r", "clause_r", np.eye(P) * B)
                     .const(flag, B).const("bos", 1.5 * B).route(flag, dst).build())
    heads.append(HeadBuilder(L, "clause_subject").bilinear("clause_r", "clause_r", np.eye(P) * B)
                 .bilinear("pos_oh", "pos_oh", table("before")).const("R_n", B).const("bos", 1.5 * B)
                 .route("R_n", "c_subj").build())
    heads.append(HeadBuilder(L, "phrase_gender").bilinear("head_oh", "pos_oh", np.eye(P) * B)
                 .const("bos", 0.5 * B).route("gnd", "mgnd").build())  # each modifier reads its noun's gender
    heads.append(HeadBuilder(L, "subject").bilinear("clause_r", "clause_r", np.eye(P) * B)
                 .const("subjc", B).const("bos", 1.5 * B).slope(-SLOPE)
                 .route("gnd", "sgnd").route("pn", "spn").build())  # the clause's earliest possible subject
    # A relative clause's words see a complement after them only before the host clause's verb comes back (#3139:
    # Sarn "king [who slept] said that ...": "that" is the main clause's, so "slept" stays in its own clause).
    heads.append(nearest(L, "next_clause_in_rel", "open", "after").const("ropen", -B).const("ovb", B)
                 .route("copen", "hosts2").build())
    heads.append(HeadBuilder(L, "question").const("q", B).const("bos", 0.5 * B).route("q", "c_q").build())
    heads.append(HeadBuilder(L, "complement_gender").bilinear("ofh_oh", "pos_oh", np.eye(P) * B)
                 .const("bos", 0.5 * B).route("gnd", "cgnd").build())  # an object complement reads its noun's
    return Block("E", heads, decide(L, V))


def decide(L: Layout, V: Vocab) -> list:
    s1 = Logic(L)  # soft averages to bits; distances to the phrase's noun; readings
    for src, dst in (("hm_adj", "hmA"), ("hm_det", "hmD"), ("hm_num", "hmN"), ("hm_pldet", "hmPL"), ("nd_det", "ndD"),
                     ("nd_adj", "ndA"), ("nd_num", "ndN"), ("hm_def", "hmDEF"), ("hm_indef", "hmINDEF"),
                     ("hm_art", "hmART"), ("nd_def", "ndDEF"), ("nd_indef", "ndINDEF"), ("nd_art", "ndART"),
                     ("c_neg", "cNEG"), ("c_fut", "cFUT"), ("c_past", "cPAST"), ("c_be", "cBE"), ("c_have", "cHAVE"),
                     ("c_do", "cDO"), ("c_main", "cMAIN"), ("c_can", "cCAN"), ("c_must", "cMUST"),
                     ("c_subj", "cSUBJ"), ("c_q", "cQ"), ("c_bpast", "cBPAST"), ("c_bpres", "cBPRES"),
                     ("c_bbase", "cBBASE"), ("hm_two", "hmTWO"), ("c_prog", "cPROG"), ("c_evd", "cEVD"),
                     ("c_evi", "cEVI"), ("c_evr", "cEVR")):
        s1.ramp((src, 0), (dst, 0), 40.0)
    for d in range(1, 5):
        for a in range(P - d):
            s1.term([("pos_oh", a), ("head_oh", a + d)], (f"d{d}", 0, 1))
    s1.term([("R_n",), ("!", "pron"), ("!", "demo"), ("!", "slotword")], ("rd_noun", 0, 1))
    s1.term([("R_n",), ("pron",)], ("rd_pron", 0, 1))
    s1.term([("R_n",), ("demo",), ("!", "pron")], ("rd_pron", 0, 1))
    s1.term([("own",), ("posspron",)], ("rd_pron", 0, 1))
    s1.term([("own",), ("m_gen",), ("!", "posspron"), ("!", "slotword")], ("rd_noun", 0, 1))  # "the king's hall"
    s1.term([("m_det",), ("demo",)], ("rd_pron", 0, 1))
    for f, dst in (("R_v", "rd_verb"), ("R_ger", "rd_verb"), ("R_adj", "rd_adj"), ("R_adv", "rd_adv")):
        s1.term([(f,), ("!", "slotword")], (dst, 0, 1))
    s1.term([("m_det",), ("!", "demo")], ("rd_det", 0, 1))
    s1.term([("conjw",)], ("rd_conj", 0, 1))
    s1.term([("postp_tok",), ("h_isn",)], ("rd_postp", 0, 1))
    s1.term([("ofword",)], ("rd_postp", 0, 1))
    s1.term([("postp_tok",), ("!", "h_isn")], ("rd_adv", 0, 1))  # "went below and": no noun follows, an adverb
    s1.term([("close",), ("!", "synth")], ("rd_punct", 0, 1))

    s2 = Logic(L)  # roots; voice and mood; which word carries the phrase's case
    eng = {w: i for i, w in enumerate(V.english)}
    rix = {r: i for i, r in enumerate(V.roots)}
    sec_reading = {"nouns": "rd_noun", "pronouns": "rd_pron", "verbs": "rd_verb", "adjectives": "rd_adj",
                   "adverbs": "rd_adv", "determiners": "rd_det", "conjunctions": "rd_conj",
                   "prepositions": "rd_postp", "punct": "rd_punct"}
    for (lemma, sec), root in sorted(V.reading_root.items()):  # sorted: the same columns under every hash seed
        if lemma in eng and sec in sec_reading:
            s2.term([("lemma", eng[lemma]), (sec_reading[sec],)], ("root", rix[root], 1))
    s2.term([("R_v",), ("cBE",), ("m_part",), ("!", "m_ing")], ("passive", 0, 1))
    s2.term([("R_v",)] + [("!", f) for f in ("cSUBJ", "cFUT", "cPAST", "cBE", "cHAVE", "cCAN", "cMUST",
                                              "m_3s", "m_ing", "cQ")] + [("m_base",)], ("imp", 0, 1))
    g = V.spec.g
    cop = g["copula"]
    aux = [("!", "cPROG")]  # "was building": the be is the progressive's, no copula
    if cop.get("past"):
        s2.term([("be_past",)] + aux, ("bemark", 0, 1))
    if cop.get("future"):
        s2.term([("be_base",), ("cFUT",)] + aux, ("bemark", 0, 1))
    if cop.get("present"):
        s2.term([("be_pres",)] + aux, ("bemark", 0, 1))
    for word, need in (("past", [("cBPAST",)]), ("future", [("cBBASE",), ("cFUT",)]), ("present", [("cBPRES",)])):
        if cop.get(word):  # the clause says a copula word (which then carries the person, not the verb)
            s2.term(need + aux, ("cBM", 0, 1))
    s2.term([("cNEG",), ("!", "cMAIN")], ("copneg", 0, 1))
    count = [] if g["plural_with_count"] else [("!", "hmN")]  # Urun: no plural after a count
    dual = g["affixes"].get("dual")
    if dual:  # "two kings", "both kings": the dual instead of the plural; "we two": the pronoun's dual, "two" unsaid
        count.append(("!", "hmTWO"))
        s2.term([("R_n",), ("hmTWO",)], ("o_du", 0, 1))
        s2.term([("R_n",), ("pron",), ("n_two",)], ("o_du", 0, 1))
    s2.term([("R_n",), ("m_pl",)] + count, ("o_pl", 0, 1))
    s2.term([("R_n",), ("hmPL",), ("!", "m_pl")] + count, ("o_pl", 0, 1))
    s2.term([("own",), ("m_gen",), ("m_pl",), ("!", "posspron")], ("o_pl", 0, 1))  # "the kings' hall"
    s2.term([("R_n",), ("time",)], ("timehead", 0, 1))
    for f in ("R_adj", "m_det"):
        s2.term([(f,), ("h_isn",), ("h_time",)], ("timehead", 0, 1))
    bearers(s2, V)
    s2.term([("R_adj",), ("!", "h_isn")], ("lone_adj", 0, 1))  # "went cold": no case as an object
    s2.term([("after_n",), ("!", "postv")], ("leadstop", 0, 1))  # "in the spring the woodward": a new phrase
    for f in ("pron", "name"):  # "told him the tale": a pronoun or name before a second object is the one it goes to
        s2.term([("R_n",), (f,), ("n_npstart",), ("!", "nx_open")], ("iobj", 0, 1))  # not before a clause
    for f in ("R_adj", "m_det", "m_num", "own", "postp_tok", "m_art"):
        s2.term([(f,), ("h_isn",)], ("modh", 0, 1))
    s2.term([("R_v",), ("cNEG",)], ("o_neg", 0, 1))
    s2.term([("R_adv",), ("m_ly",)], ("o_deriv", DERIVS.index("adv"), 1))
    s2.term([("R_adj",), ("m_cmp",)], ("o_deriv", DERIVS.index("cmp"), 1))
    s2.term([("R_adj",), ("m_sup",)], ("o_deriv", DERIVS.index("sup"), 1))
    s2.term([("R_ger",)], ("o_deriv", DERIVS.index("ger"), 1))
    s2.term([("date",)], ("o_deriv", DERIVS.index("ord"), 1))
    return [s1.build(), s2.build()] + build_order(L, V)


AFTER_N = {"adj": ("R_adj", "hmA", "ndA"), "det": ("m_det", "hmD", "ndD"), "num": ("m_num", "hmN", "ndN"),
           "art": ("m_art", "hmART", "ndART")}


def bearers(s2: Logic, V: Vocab) -> None:
    """Which word of a phrase carries its case. On the head: the noun. At the phrase's end: the last word said,
    which is the noun unless the template puts modifiers after it (Urun: N adj det, so "oak-ACC" but "oak great-ACC"
    and "oak great that-ACC"). A lone adjective ("went cold") is its own phrase. Coordinated nouns take one case,
    on the last ("hazel and chestnut-ACC")."""
    s2.term([("R_adj",), ("!", "h_isn")], ("bearer", 0, 1))
    g = V.spec.g
    if g["object"]["complement"] == "phrase":  # "kola sorut", but "dalo makesash nesat": an attributive bears it
        s2.term([("cadj",), ("!", "ndA")], ("bearer", 0, 1))
    if g["case_on"] == "head":
        s2.term([("R_n",), ("!", "npand")], ("bearer", 0, 1))
        return
    np_ = V.spec.np_template()
    after = [t for t in np_[np_.index("N") + 1:] if t in AFTER_N]
    s2.term([("R_n",), ("!", "npand")] + [("!", AFTER_N[t][1]) for t in after], ("bearer", 0, 1))
    for i, t in enumerate(after):
        flag = AFTER_N[t][0]
        later = [("!", AFTER_N[u][2]) for u in after[i + 1:]]
        near = [("d1",)] if t == "adj" else []  # of several adjectives, the one by the noun is said last
        s2.term([(flag,), ("h_isn",), ("!", "h_npand")] + near + later, ("bearer", 0, 1))
