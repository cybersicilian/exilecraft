"""Relative clauses (#2204): "the king who built the hall slept", "the hall that the king built was old", written as
weights for program.py and keys.py. relative.place puts the clause after its noun or before it; relative.mark marks
it on its edge word (spec.relative_mark, spelled by words.inflect); the relative pronoun itself is never said.

  A  rcand: "who", "whom", "which" or "that" right after a noun or name. vgs: the first word of a verb group. A
     finite verb right after "was old" is free to be a verb ("the queen who was old slept").
  B  ropen: a candidate is a relative pronoun ("that" only when the verb on its left is not one of saying or knowing:
     "told the king that the hall would open" stays a complement). It opens a clause of its own, but not one the
     clause head counts (C). relverb: the first verb group after it, its own; the next verb group is where the host
     clause resumes ("slept").
  C  the span: a word whose latest event (an opener or a verb group's start) is a relative pronoun or its own verb
     group is in the relative clause (inrel). Its clause_r is the pronoun's position; rel_r is its host's clause and
     rel_h the host noun (the word before the pronoun). The host clause's words on both sides keep the host's clause.
  D  the pronoun is the relative clause's subject unless a phrase follows it ("that the king built": ropo), with the
     host noun's number and gender.
  R  each relative word copies its host noun's sort key (hkey).
  F  a relative word counts, besides its own clause, the host clause's words placed before the clause (x_hb); a host
     word placed after it counts the relative clause's words (x_rl). Placed before: words whose (zone, anchor)
     comes before the host noun's; after: those up to and including the host phrase. Another relative clause of the
     same host clause counts when its noun is placed earlier (x_sib), whatever the English order.

  K  a complement clause inside a relative one (#3028): "the king who said that the queen slept built the hall".
     The chain: the relative's verb group, then a complement opener right after it (rcopen, block C), then that
     clause's own first verb group (fvg), then the host resumes at the next verb group. Block D reads, for each
     word, its clause opener (is it an rcopen?) and its latest event (the opener or its first verb group: rcomp;
     anything later: rresume). An rcomp word keeps its complement clause and takes the relative's host clause and
     noun (rel_r, rel_h, so it ranks with the relative); an rresume word goes back to the host clause (clause_r,
     incomp), read off the nearest relative verb group. root_r is left alone: the complement shares its relative's
     root, so a nesting complement (complement: S/X/O/V) waits inside the relative as it would in a main clause.
     With the complement at the end, a mark on the relative's last word goes on the complement's last word.

Commas around the clause (", who built the hall,") are dropped as the sentence is read (tokens.comma_relatives).
Read back into English by back/clauses.py (relatives, gap) and back/reverse.py (#2957); a complement inside a
relative is not read back yet."""
from __future__ import annotations

import numpy as np

from keys import key_table, zones_of
from nn import DT, Block, HeadBuilder, Layout, Logic
from spec import PERSONS, Spec
from tokens import P

B = 2000.0
FLAGS = """p_noun p_aux pp_be adjv rv_adj rcand rcw vgs rev0 pv_rc pv_rcw ropen ropo relverb rev sp_ro sp_rv inrel
    h_pl x_hb x_rl x_sib o_rfirst o_rlast pv_relv rcopen fvg cl_rc lr_open lr_fvg rcomp rresume rv_incomp
    r_hascomp""".split()
A_PREV = "can_noun>p_noun have>p_aux do>p_aux fut>p_aux can>p_aux must>p_aux neg>p_aux"


def add_layout(L: Layout, genders: int) -> None:
    for f in FLAGS:
        L.add(f)
    for name in ("pv_pos", "relo", "relo_c", "rel_r", "rel_h", "rv_relr", "rv_relh"):
        L.add(name, P)
    L.add("hgnd", genders)


def add_key_layout(L: Layout, K: int) -> None:
    L.add("hkey", K)


def a_terms(s1: Logic, s3: Logic) -> None:
    """Candidates (s1, from the previous word) and verb-group starts (s3, from the word's reading)."""
    for w in ("relw", "that_w"):
        for p in ([("p_noun",)], [("!", "p_noun"), ("p_name",)]):
            s1.term([(w,)] + p, [("rcand", 0, 1)] + ([("rcw", 0, 1)] if w == "relw" else []))
    first = [("!", "p_aux"), ("!", "p_be")]  # "will build", "is building": only the first word starts the group
    for lits in ([("R_v",)] + first, [("auxany",), ("!", "R_v")] + first):
        s3.term(lits, ("vgs", 0, 1))
        s3.term(lits + [("!", "rcand")], ("rev0", 0, 1))
    s3.term([("rcand",)], ("rev0", 0, 1))
    # "the queen who was old slept": a finite verb right after a predicate adjective ("was old") is still a verb
    blockers = [("!", f) for f in ("p_art", "p_det", "p_num", "p_gen", "p_poss", "p_casep", "p_postp")]
    for fin in ([("m_past",)], [("!", "m_past"), ("m_3s",)]):
        s1.term(blockers + [("p_adj",), ("pp_be",)] + fin, [("vfree", 0, 1), ("adjv", 0, 1)])


def b_head(L: Layout, nearest) -> HeadBuilder:
    return nearest(L, "rel_prev", "rev0", "before").route("rcand", "pv_rc").route("rcw", "pv_rcw") \
        .route("pos_oh", "pv_pos")


def b_open(s1: Logic) -> None:
    """A relative pronoun opens a clause (so what follows it has no verb before it, no governor from the host)."""
    for lits in ([("rcand",), ("rcw",)], [("rcand",), ("!", "rcw"), ("!", "lrep")]):
        s1.term(lits, [("open", 0, 1), ("ropen", 0, 1)])


def b_terms(s2: Logic, s3: Logic) -> None:
    # "that the king built": the pronoun is the object; not before a word that can be a verb ("who said", where the
    # language has no word for "say" yet and the coined one could be a noun too: #3139)
    s2.term([("ropen",), ("n_npstart",), ("!", "n_verb")], ("ropo", 0, 1))
    s2.term([("ropen",), ("!", "n_npstart"), ("n_pron",)], ("ropo", 0, 1))
    s2.term([("vgs",), ("pv_rc",), ("pv_rcw",)], ("relverb", 0, 1))
    s2.term([("vgs",), ("pv_rc",), ("!", "pv_rcw"), ("!", "lrep")], ("relverb", 0, 1))
    s2.term([("vg",), ("!", "R_v"), ("rv_adj",)], ("vmark", 0, 1))  # "was" in "was old slept" ends its own group
    s2.term([("open",)], ("rev", 0, 1))
    s2.term([("!", "open"), ("vgs",)], ("rev", 0, 1))
    for a in range(P):
        s3.term([("ropen",), ("pos_oh", a)], ("relo", a, 1))
        s3.term([("relverb",), ("pv_pos", a)], ("relo", a, 1))


def c_head(L: Layout, nearest) -> HeadBuilder:
    return nearest(L, "rel_span", "rev", "upto").route("ropen", "sp_ro").route("relverb", "sp_rv") \
        .route("relo", "relo_c")


def c_prev_head(L: Layout, nearest) -> HeadBuilder:
    """K: the event before this one; a complement opener right after a relative's verb group is inside it."""
    return nearest(L, "rel_event_before", "rev", "before").route("relverb", "pv_relv")


def c_terms(s1: Logic) -> None:
    """clause_r: the relative pronoun's position in its span, the clause head's otherwise; rel_r and rel_h in it."""
    s1.term([("copen",), ("pv_relv",)], ("rcopen", 0, 1))  # K: "who said that ...", "who said the queen ..."
    s1.term([("vgs",), ("!", "postv")], ("fvg", 0, 1))      # a clause's first verb group: no verb since its opener
    spans = ([("sp_ro",), ("!", "close")], [("!", "sp_ro"), ("sp_rv",), ("!", "close")])  # the end mark: the host's
    for sp in spans:
        s1.term(sp, ("inrel", 0, 1))
    for a in range(P):
        s1.term([("clause_oh", a), ("!", "bos"), ("!", "sp_ro"), ("!", "sp_rv")], ("clause_r", a, 1))
        s1.term([("clause_oh", a), ("!", "bos"), ("close",), ("!", "sp_ro"), ("sp_rv",)], ("clause_r", a, 1))
        s1.term([("clause_oh", a), ("!", "bos"), ("close",), ("sp_ro",)], ("clause_r", a, 1))
        for sp in spans:
            s1.term(sp + [("relo_c", a), ("!", "bos")], ("clause_r", a, 1))
            s1.term(sp + [("clause_oh", a), ("!", "bos")], ("rel_r", a, 1))
            if a + 1 < P:
                s1.term(sp + [("relo_c", a + 1), ("!", "bos")], ("rel_h", a, 1))


def d_head(L: Layout) -> HeadBuilder:
    return HeadBuilder(L, "rel_host").bilinear("rel_h", "pos_oh", np.eye(P, dtype=DT) * B).const("bos", 0.5 * B) \
        .route("m_pl", "h_pl").route("gnd", "hgnd")


def d_terms(s1: Logic, genders: int) -> None:
    """The pronoun as the relative clause's subject, in its host noun's number and gender."""
    subj = [("ropen",), ("!", "ropo")]
    s1.term(subj + [("!", "R_n"), ("!", "z_pp")], ("subjc", 0, 1))  # "which" is no pronoun to English
    for k in range(1, len(PERSONS)):
        s1.term(subj + [("pn", k)], ("pn", k, -1))
    s1.term(subj + [("h_pl",)], ("pn", PERSONS.index("3pl"), 1))
    s1.term(subj + [("!", "h_pl")], ("pn", PERSONS.index("3sg"), 1))
    for k in range(1, genders):
        s1.term([("ropen",), ("gnd", k)], ("gnd", k, -1))
        s1.term([("ropen",), ("hgnd", k)], ("gnd", k, 1))


def d_resume_heads(L: Layout, nearest) -> list[HeadBuilder]:
    """K: each word's clause opener (an rcopen?), its latest event (an opener or a first verb group?) and the
    nearest relative verb group before it (its host clause, host noun and whether the host is a complement)."""
    opener = HeadBuilder(L, "rel_clause_opener").bilinear("clause_oh", "pos_oh", np.eye(P, dtype=DT) * B) \
        .const("bos", 0.5 * B).route("rcopen", "cl_rc")
    latest = nearest(L, "rel_latest_event", "rev", "upto").route("open", "lr_open").route("fvg", "lr_fvg")
    link = nearest(L, "rel_verb_link", "relverb", "before").route("rel_r", "rv_relr").route("rel_h", "rv_relh") \
        .route("incomp", "rv_incomp")
    return [opener, latest, link]


def d_resume(L: Layout) -> list[Logic]:
    """K: rcomp words join the relative (rel_r, rel_h); rresume words (the end mark too) return to the host clause."""
    s1, s2 = Logic(L), Logic(L)
    at = [("cl_rc",), ("!", "bos")]
    s1.term(at + [("lr_open",), ("!", "close")], ("rcomp", 0, 1))
    s1.term(at + [("!", "lr_open"), ("lr_fvg",), ("!", "close")], ("rcomp", 0, 1))
    s1.term(at + [("!", "lr_open"), ("!", "lr_fvg")], ("rresume", 0, 1))
    for a in range(P):
        s2.term([("rresume",), ("clause_r", a)], ("clause_r", a, -1))
        s2.term([("rresume",), ("rv_relr", a)], ("clause_r", a, 1))
        s2.term([("rcomp",), ("rv_relr", a)], ("rel_r", a, 1))
        s2.term([("rcomp",), ("rv_relh", a)], ("rel_h", a, 1))
    s2.term([("rresume",), ("incomp",)], ("incomp", 0, -1))
    s2.term([("rresume",), ("rv_incomp",)], ("incomp", 0, 1))
    return [s1, s2]


def block_r(L: Layout) -> Block:
    """Each relative word reads its host noun's sort key, now that block E has written it."""
    h = HeadBuilder(L, "host_key").bilinear("rel_h", "pos_oh", np.eye(P, dtype=DT) * B).const("bos", 0.5 * B) \
        .route("key", "hkey")
    return Block("R", [h.build()], [])


def before_host(s: Spec) -> np.ndarray:
    """M[h, w]: a word keyed w goes before a relative clause whose host noun is keyed h."""
    zones = zones_of(s)
    za = np.zeros(len(key_table(s)), np.int64)
    for (z, a, _), k in key_table(s).items():
        za[k] = zones.index(z) * P + a
    h, w = za[:, None], za[None, :]
    return (w < h) if s.g["relative"]["place"] == "before" else (w <= h)


def f_heads(L: Layout, s: Spec) -> list[HeadBuilder]:
    """x_hb: host words before the clause, for a relative word; x_rl: relative words, for a host word after it;
    x_sib: the words of another relative clause in the same host clause whose noun is placed earlier (block F's
    x_prev skips those, so two relatives follow their nouns' order, not English's)."""
    eye = np.eye(P, dtype=DT) * B
    M = before_host(s)
    hb = HeadBuilder(L, "rank_host_before").bilinear("rel_r", "clause_r", eye) \
        .bilinear("hkey", "key", np.where(M, B, 0).astype(DT)).const("emitted", B).const("bos", 3 * B) \
        .route("bos", "x_hb")
    rl = HeadBuilder(L, "rank_relative_late").bilinear("clause_r", "rel_r", eye) \
        .bilinear("key", "hkey", np.where(M.T, 0, B).astype(DT)).const("emitted", B).const("bos", 3 * B) \
        .route("bos", "x_rl")
    less_k = np.tril(np.full((len(M), len(M)), B, DT), -1)  # host key b < host key a
    sib = HeadBuilder(L, "rank_sibling_relative").bilinear("rel_r", "rel_r", eye).bilinear("hkey", "hkey", less_k) \
        .const("emitted", B).const("bos", 3 * B).route("bos", "x_sib")
    heads = [hb, rl, sib]
    if s.g["complement"]["at"] == "end":  # K: does a complement close this relative clause (its last word)?
        heads.append(HeadBuilder(L, "relative_complement").bilinear("rel_r", "rel_r", eye)
                     .bilinear("hkey", "hkey", np.eye(len(M), dtype=DT) * B).const("rcomp", B).const("bos", 2.5 * B)
                     .route("rcomp", "r_hascomp"))
    return heads


def prev_same_relative(prev: HeadBuilder, K: int) -> None:
    """K: block F's x_prev skips another relative of the same host (rel_r), but a complement inside a relative
    counts the relative's own words (same host noun: hkey), like any complement counts the clause it is in."""
    prev.bilinear("hkey", "hkey", np.eye(K, dtype=DT) * B)


def f_marks(s3: Logic, at_end: bool) -> None:
    s3.term([("cfirst",), ("inrel",), ("emitted",), ("!", "close")], ("o_rfirst", 0, 1))
    s3.term([("clast",), ("inrel",), ("emitted",), ("!", "close"), ("!", "r_hascomp")], ("o_rlast", 0, 1))
    if at_end:  # K: the complement ends the relative clause, so its last word carries the mark
        s3.term([("clast",), ("rcomp",), ("emitted",), ("!", "close")], ("o_rlast", 0, 1))
