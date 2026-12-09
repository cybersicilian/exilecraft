"""The reverse network's last blocks: decide each English word and its place, then rank and read out.

  E  decide    heads: a member reads its noun's role, a word under "of" its owner's; the clause's subject (for
               agreement and questions) and whether the clause has a complement.  MLP (staged): a predicate
               adjective; each word's zone (English order S V O X: conjunction, subject, verb group, object,
               places, end); the word that opens its phrase in English, which takes the preposition a case
               stands for, "the", and a question's auxiliary; verb forms and auxiliaries ("did not cut", "will
               plant", "is cut"); the English lemma for the reading chosen; the sort key.
  F  rank      keys.block_f with English as the target spec (the same ranking the forward compiler uses).
  decoder      output position t reads the word ranked t: lemma, form, agreement, auxiliary, "not", preposition,
               article.

English is a spec like any other here (order SVOX, np det owner num adj N of, prepositions, verb group mod cop V),
so the keys come from keys.key_table(ENGLISH)."""
from __future__ import annotations

import numpy as np

from analyse import DERIVS, EVIDS, TENSES
from english_out import AGR, AUX, FORMS
from keys import block_f, key_table, slots_of
from net import HAS, Grammar, any_of
from nn import DT, Block, HeadBuilder, Layout, Logic
from program import B, BOSD
from spec import Spec

ENGLISH = Spec("English", {"order": "SVOX", "np": ["det", "owner", "num", "adj", "N", "of"], "adposition": "pre",
                           "verb_group": ["mod", "cop", "V"]}, {})
SLOTS_EN = slots_of(ENGLISH)
KEYS_EN = key_table(ENGLISH)
LEX_OF = {"R_det": "det", "R_own": "owner", "R_num": "num", "npand": "adp", "R_adp": "adp"}
ZONES = ("conj", "S", "V", "O", "X", "end")


def extend(L: Layout, V) -> None:
    P = L.n("pos_oh")
    for f in """zh_S zh_O zh_X h_iobj h_needcop zo_S zo_O zo_X o_needcop a_pl a_1s a_wh a_has c_comp pred pa q_inv inv
            gen d1 d2 d3 first o_comma o_not o_art o_indef o_negafter o_copafter emitted x_same x_prev rank_sc o_end
            o_two o_twoafter""".split():
        L.add(f)
    for z in ZONES:
        L.add("z_" + z)
    for name, n in (("o_lemma", len(V.english)), ("o_form", len(FORMS)), ("o_agr", len(AGR)), ("o_aux", len(AUX)),
                    ("o_prep", len(V.preps)), ("o_dslot", L.n("slot")), ("o_evid", len(EVIDS)), ("anchor", P), ("sub", len(SLOTS_EN)), ("key", len(KEYS_EN)),
                    ("rank_oh", P), ("rank_e", P), ("outpos", P), ("o_src", P)):
        L.add(name, n)


def block_e(L: Layout, V, G: Grammar) -> Block:
    P = L.n("pos_oh")
    eye = np.eye(P, dtype=DT) * B
    noun = HeadBuilder(L, "noun_role").bilinear("head_oh", "pos_oh", eye)
    for src, dst in (("hz_S", "zh_S"), ("hz_O", "zh_O"), ("hz_X", "zh_X"), ("needcop", "h_needcop"), ("lead", "h_lead"),
                     ("rcp_io", "h_iobj")):
        noun.route(src, dst)
    owner = HeadBuilder(L, "owner_role").bilinear("h_gown", "pos_oh", eye)
    for src, dst in (("hz_S", "zo_S"), ("hz_O", "zo_O"), ("hz_X", "zo_X"), ("needcop", "o_needcop"), ("lead", "zo_lead")):
        owner.route(src, dst)
    subj = HeadBuilder(L, "clause_subject").bilinear("clause_r", "clause_r", 2 * eye).const("hz_S", B) \
        .const("bos", HAS).route("s_pl", "a_pl").route("s_1s", "a_1s").route("k_wh", "a_wh").route("hz_S", "a_has")
    comp = HeadBuilder(L, "clause_complement").bilinear("clause_r", "clause_r", 2 * eye).const("comp", B) \
        .const("bos", HAS).route("comp", "c_comp")
    return Block("E", [noun.build(), owner.build(), subj.build(), comp.build()],
                 [_flags(L, G), _zones(L, G), _words(L, V, G), _place(L), _keys(L)])


def _flags(L: Layout, G: Grammar):
    s = Logic(L)
    s.term([("R_adj",), ("modh",), ("!", "n_Radj"), ("zh_S",), ("copular",), ("!", "c_comp"), ("!", "h_gen")],
           ("pred", 0, 1))
    # "Vai dovar busori ath.": an adjective after the subject's owner, in a copular clause with nothing else said
    # of the subject, is the predicate ("The prince's hall was old"), not the owner's ("of the old prince")
    s.term([("R_adj",), ("modh",), ("!", "n_Radj"), ("zo_S",), ("copular",), ("!", "c_comp"), ("h_gen",)],
           ("pred", 0, 1))
    s.term([("zh_S",), ("copular",), ("!", "c_comp")], ("pa", 0, 1))
    s.term([("c_q",), ("!", "a_wh")], ("q_inv", 0, 1))
    any_of(s, [("R_n",), ("modh",), ("npand",)], "gen", [("h_gen",)])
    s.term([("!", "n_Radj")], ("d1", 0, 1))
    s.term([("n_Radj",), ("!", "n2_Radj")], ("d2", 0, 1))
    s.term([("n_Radj",), ("n2_Radj",)], ("d3", 0, 1))
    return s.build()


def _zones(L: Layout, G: Grammar):
    s = Logic(L)
    s.term([("k_close",)], ("z_end", 0, 1))
    s.term([("cl_conj",)], ("z_conj", 0, 1))
    for f in ("k_cop_past", "k_cop_present", "k_mod"):  # "Was the hall empty?", "Can we carry the stone?"
        s.term([(f,), ("q_inv",)], ("inv", 0, 1))
    s.term([("R_v",)], ("z_V", 0, 1))
    phrase = [("!", "pred"), ("!", "bos")]
    for member in ("R_n", "modh", "npand"):
        s.term([(member,), ("!", "h_gen"), ("h_lead",)] + phrase, ("z_S", 0, 1))  # ahead of the subject
        s.term([(member,), ("h_gen",), ("zo_lead",)] + phrase, ("z_S", 0, 1))
        for z in ("S", "O", "X"):
            s.term([(member,), ("!", "h_gen"), ("!", "h_lead"), (f"zh_{z}",)] + phrase, (f"z_{z}", 0, 1))
            s.term([(member,), ("h_gen",), ("!", "zo_lead"), (f"zo_{z}",)] + phrase, (f"z_{z}", 0, 1))
    s.term([("pred",)], ("z_O", 0, 1))
    s.term([("lone",)], ("z_O", 0, 1))
    s.term([("R_adv",)], ("z_X", 0, 1))
    # the word that opens its phrase in English: determiner, owner, count, first adjective, or the noun
    s.term([("R_det",), ("modh",)], ("first", 0, 1))
    s.term([("R_own",), ("modh",), ("!", "h_det")], ("first", 0, 1))
    s.term([("R_num",), ("modh",), ("!", "h_det"), ("!", "h_own")], ("first", 0, 1))
    none_before = [("!", "h_det"), ("!", "h_own"), ("!", "h_num")]
    s.term([("R_adj",), ("modh",), ("!", "p_Radj"), ("!", "pred")] + none_before, ("first", 0, 1))
    s.term([("R_n",), ("!", "h_adj")] + none_before, ("first", 0, 1))
    s.term([("R_n",), ("h_adj",), ("!", "h_adj2"), ("pa",)] + none_before, ("first", 0, 1))
    # the subject's owner whose one adjective went to the predicate opens its own phrase ("of the prince")
    s.term([("R_n",), ("h_adj",), ("!", "h_adj2"), ("h_gen",), ("zo_S",), ("copular",), ("!", "c_comp")]
           + none_before, ("first", 0, 1))
    return s.build()


def _words(L: Layout, V, G: Grammar):
    s = Logic(L)
    s.term([("inv",)], ("z_conj", 0, 1))  # the copula and modal: in the verb group, or ahead of an asked subject
    s.term([("k_cop",), ("!", "inv")], ("z_V", 0, 1))
    s.term([("k_mod",), ("!", "inv")], ("z_V", 0, 1))
    F, A, X = FORMS.index, AUX.index, V.preps.index
    T = TENSES.index
    dv = DERIVS.index
    # --- small words in front of a phrase's first English word ---
    for c in G.cases[1:]:
        p = V.case_prep.get(c)
        if p and c != G.obj:
            s.term([("first",), ("h_case", G.cases.index(c)), ("!", "h_adp"), ("!", "h_iobj")], ("o_prep", X(p), 1))
    # "the" or "a": as the source phrase says, where the language has the article; a language without one says
    # nothing, so a bare phrase takes the article the language lacks ("the" where it has neither)
    bare_np = [("first",), ("h_common",), ("!", "h_det"), ("!", "h_own"), ("!", "h_num"), ("!", "h_date")]
    if G.has_def:
        s.term(bare_np + [("h_def",)], ("o_art", 0, 1))
    else:
        s.term(bare_np + ([("!", "h_indef")] if G.has_indef else []), ("o_art", 0, 1))
    if G.has_indef:
        s.term(bare_np + [("h_indef",)], ("o_indef", 0, 1))
    elif G.has_def:
        s.term(bare_np + [("!", "h_def"), ("!", "h_mpl")], ("o_indef", 0, 1))
    for k in range(L.n("slot")):  # the noun says its date after itself
        s.term([("R_n",), ("ph_date",), ("ph_dslot", k)], ("o_dslot", k, 1))
    # a question asks with its auxiliary in front of the subject ("Did the order plant ...?")
    q = [("first",), ("zh_S",), ("!", "h_gen"), ("q_inv",), ("c_v",), ("!", "c_mod")]
    s.term(q + [("c_vtense", T("past"))], ("o_aux", A("did"), 1))
    s.term(q + [("c_vtense", T("fut"))], ("o_aux", A("will"), 1))
    s.term(q + [("c_vtense", T("none")), ("!", "c_cop")], ("o_aux", A("do"), 1))
    s.term([("first",), ("zh_S",), ("!", "h_gen"), ("q_inv",), ("c_cop_fut",)], ("o_aux", A("will"), 1))
    # --- verbs ---
    v = [("R_v",)]
    ptcp, nptcp = ("m_deriv", dv("ptcp")), ("!", "m_deriv", dv("ptcp"))
    s.term(v + [ptcp], ("o_form", F("part"), 1))
    plain = v + [nptcp, ("!", "m_prog"), ("!", "m_perf")]
    # aspect: "is building", "was building", "will be building"; "has built", "had built", "will have built"
    for asp, auxes, form in (("m_prog", ("be", "was", "will be"), "ing"), ("m_perf", ("have", "had", "will have"), "part")):
        base = v + [nptcp, (asp,), ("!", "c_mod")]
        s.term(base, ("o_form", F(form), 1))
        for tense, a in zip(("none", "past", "fut"), auxes):
            s.term(base + [("m_tense", T(tense))], ("o_aux", A(a), 1))
        s.term(base + [("m_neg",)], ("o_not", 0, 1))
    for k in range(1, len(EVIDS)):  # an evidential ending: "reportedly" before the verb group
        s.term([("m_evid", k)], ("o_evid", k, 1))
    s.term(plain + [("c_mod",)], ("o_form", F("base"), 1))
    s.term(plain + [("!", "c_mod"), ("m_tense", T("imp"))], ("o_form", F("base"), 1))
    s.term(plain + [("!", "c_mod"), ("m_tense", T("fut"))], ("o_form", F("base"), 1))
    for t, f in (("past", "past"), ("none", "pres")):
        tt = plain + [("!", "c_mod"), ("m_tense", T(t))]
        s.term(tt + [("!", "m_neg"), ("!", "q_inv")], ("o_form", F(f), 1))
        s.term(tt + [("m_neg",)], ("o_form", F("base"), 1))
        s.term(tt + [("!", "m_neg"), ("q_inv",)], ("o_form", F("base"), 1))
    s.term(plain + [("m_tense", T("imp")), ("m_neg",)], ("o_aux", A("do"), 1))
    aux = plain + [("!", "c_mod"), ("!", "q_inv")]
    s.term(aux + [("m_tense", T("fut"))], ("o_aux", A("will"), 1))
    s.term(aux + [("m_tense", T("past")), ("m_neg",)], ("o_aux", A("did"), 1))
    s.term(aux + [("m_tense", T("none")), ("m_neg",)], ("o_aux", A("do"), 1))
    s.term(v + [ptcp, ("!", "c_cop"), ("!", "c_mod")], ("o_aux", A("be"), 1))  # "is cut": the copula left out
    s.term(plain + [("m_neg",), ("!", "c_mod")], ("o_not", 0, 1))
    # --- the copula's and modals' own words ---
    s.term([("k_cop_past",)], ("o_form", F("past"), 1))
    s.term([("k_cop_present",)], ("o_form", F("pres"), 1))
    s.term([("k_cop_fut",)], ("o_form", F("base"), 1))
    s.term([("k_cop_fut",), ("!", "q_inv")], ("o_aux", A("will"), 1))
    s.term([("k_cop_fut",), ("m_neg",)], ("o_not", 0, 1))
    s.term([("k_cop",), ("!", "k_cop_fut"), ("m_neg",)], ("o_negafter", 0, 1))
    s.term([("k_mod",), ("c_vneg",)], ("o_negafter", 0, 1))
    s.term([("k_mod",)], ("o_form", F("base"), 1))
    s.term([("k_cop",)], ("o_lemma", V.english.index("be"), 1))
    # --- a copula the language leaves out: "is" after the subject ---
    s.term([("R_n",), ("needcop",), ("!", "ph_hasgen")], ("o_copafter", 0, 1))
    s.term([("R_n",), ("h_gen",), ("zo_S",), ("o_needcop",)], ("o_copafter", 0, 1))
    # --- agreement with the subject ---
    s.term([("a_has",), ("a_1s",)], ("o_agr", AGR.index("1s"), 1))
    s.term([("a_has",), ("!", "a_1s"), ("a_pl",)], ("o_agr", AGR.index("pl"), 1))
    s.term([("a_has",), ("!", "a_1s"), ("!", "a_pl")], ("o_agr", AGR.index("3s"), 1))
    # --- nouns, pronouns, adjectives, adverbs ---
    s.term([("R_n",), ("r_pron",), ("!", "z_S")], ("o_form", F("obj"), 1))
    pl = [("R_n",), ("!", "r_pron"), ("!", "k_name"), ("!", "R_ger")]
    s.term(pl + [("m_pl",)], ("o_form", F("pl"), 1))
    s.term(pl + [("!", "m_pl"), ("h_num",), ("!", "h_one")], ("o_form", F("pl"), 1))
    s.term(pl + [("!", "m_pl"), ("m_du",), ("!", "h_num"), ("!", "h_det")], ("o_two", 0, 1))  # two kings, both kings
    s.term(pl + [("!", "m_pl"), ("m_du",), ("!", "h_num")], ("o_form", F("pl"), 1))
    s.term([("R_n",), ("r_pron",), ("m_du",)], ("o_twoafter", 0, 1))  # "we two"
    s.term([("R_ger",)], ("o_form", F("ing"), 1))
    s.term([("R_det",), ("h_mpl",)], ("o_form", F("dpl"), 1))  # "these oaks"
    s.term([("R_det",), ("!", "h_mpl"), ("h_num",), ("!", "h_one")], ("o_form", F("dpl"), 1))
    s.term([("first",), ("zh_S",), ("!", "h_gen"), ("c_imp",)], ("o_comma", 0, 1))  # "When ..., the colliers left"
    for d, f in (("cmp", "cmp"), ("sup", "sup")):
        s.term([("R_adj",), ("m_deriv", dv(d))], ("o_form", F(f), 1))
    s.term([("R_adv",), ("m_deriv", dv("adv"))], ("o_form", F("ly"), 1))
    s.term([("pred",), ("m_deriv", dv("sup"))], ("o_art", 0, 1))  # "The king was the mightiest."
    # --- the English word: the dictionary entry for the reading the network chose ---
    picks = [([("R_n",), ("r_pron",)], "pron"), ([("R_n",), ("!", "r_pron"), ("!", "R_ger")], "noun"),
             ([("R_n",), ("!", "r_pron"), ("!", "R_ger"), ("!", "r_noun")], "adj"),
             ([("R_ger",)], "verb"), ([("R_adj",), ("r_adj",)], "adj"), ([("R_adj",), ("!", "r_adj")], "noun"),
             ([("R_v",)], "verb"), ([("R_adv",), ("r_adv",)], "adv"), ([("R_adv",), ("!", "r_adv")], "adj"),
             ([("R_det",)], "det"), ([("R_own",)], "poss"), ([("R_adp",)], "adp"), ([("R_conj",)], "conj"),
             ([("k_mod",)], "mod"), ([("k_close",)], "punct")]
    for cond, reading in picks:
        for (r, lemma), i in V.pair_ix.items():
            if r == reading and lemma in V.eng_ix:
                s.term(cond + [("lx", i)], ("o_lemma", V.eng_ix[lemma], 1))
    s.term([], ("emitted", 0, 1))
    for f in ("bos", "k_qword", "k_comma", "k_synth", "date", "R_art"):
        s.term([(f,)], ("emitted", 0, -1))
    s.term([("k_psubj",), ("bare_later",)], ("emitted", 0, -1))
    return s.build()


def _place(L: Layout):
    """Anchor and English slot: a word keyed on its own place, its noun's, or (under "of") its owner's."""
    P = L.n("pos_oh")
    S = SLOTS_EN.index
    s = Logic(L)
    own = [("R_n",), ("!", "h_gen")]
    plain = [own, [("R_adv",)], [("cl_conj",)], [("pred",)], [("lone",)], [("R_v",)], [("k_close",)]]
    for a in range(P):
        for cond in plain[:6]:
            s.term(cond + [("pos_oh", a)], ("anchor", a, 1))
        s.term([("R_n",), ("h_gen",), ("h_gown", a)], ("anchor", a, 1))
        for f in ("modh", "npand"):
            s.term([(f,), ("!", "h_gen"), ("!", "pred"), ("head_oh", a)], ("anchor", a, 1))
            s.term([(f,), ("h_gen",), ("!", "pred"), ("h_gown", a)], ("anchor", a, 1))
    s.term([("k_close",)], ("anchor", P - 1, 1))
    s.term([("inv",)], ("anchor", P - 1, 1))
    for f in ("k_cop", "k_mod"):
        s.term([(f,), ("!", "inv")], ("anchor", 0, 1))
    for cond in plain[:5] + [[("k_close",)], [("inv",)]]:
        s.term(cond, ("sub", S("N"), 1))
    s.term([("R_n",), ("h_gen",)], ("sub", S("in:N"), 1))
    s.term([("R_v",)], ("sub", S("V"), 1))
    s.term([("k_cop",), ("!", "inv")], ("sub", S("cop"), 1))
    s.term([("k_mod",), ("!", "inv")], ("sub", S("mod"), 1))
    for pre, g in (("", ("!", "h_gen")), ("in:", ("h_gen",))):
        for flag, slot in LEX_OF.items():
            base = [(flag,), g] if flag == "npand" else [(flag,), ("modh",), g]
            s.term(base, ("sub", S(pre + slot), 1))
        for d in (1, 2, 3):
            s.term([("R_adj",), ("modh",), ("!", "pred"), g, (f"d{d}",)], ("sub", S(f"{pre}adj{d}"), 1))
    return s.build()


def _keys(L: Layout):
    S = SLOTS_EN.index
    s = Logic(L)
    for (z, a, name), k in KEYS_EN.items():
        s.term([(f"z_{z}",), ("anchor", a), ("sub", S(name)), ("!", "bos")], ("key", k, 1))
    return s.build()


def rank(L: Layout) -> Block:
    return block_f(L, ENGLISH)


FIELDS = ("slot", "o_comma", "o_lemma", "o_form", "o_agr", "o_aux", "o_not", "o_prep", "o_art", "o_indef", "o_negafter",
          "o_copafter", "o_dslot", "o_evid", "o_two", "o_twoafter")


def decoder(L: Layout):
    h = HeadBuilder(L, "read_out").bilinear("outpos", "rank_e", np.eye(L.n("pos_oh"), dtype=DT) * B) \
        .const("emitted", B).const("bos", 1.5 * B)
    for f in FIELDS:
        h.route(f, f)
    h.route("bos", "o_end")
    h.route("pos_oh", "o_src")  # which source word it says: a complement clause goes in after its main clause's
    return h.build()
