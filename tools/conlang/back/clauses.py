"""Complement clauses ("the king said that the queen slept"): where each one starts and ends in the language.

The language marks one end of a complement clause (the complementizer: Sarn "+ke" on its last word, Lirenna "ke+"
on its first) and the spec says where the clause sits in its main clause (`complement: V` just before the main
verb, `end` after the main clause). The other end follows from the clause's own grammar:

- marked at its end: the clause starts at its subject, the last bare noun phrase before the mark (a phrase with no
  case and no adposition), with the modifiers the noun phrase puts in front; a clause that says no subject starts at
  its verb group. Clauses already found inside are skipped, so "king [queen [he slept ke] knew ke] said" nests.
- marked at its start: the clause runs to the end of the sentence (or the next comma, or a conjunction after its
  verb); where it sits before part of a verb-last main clause, to the end of its own verb group.

Each clause is then read by the network on its own, and English says it after its main clause's words, with
"that" in front (reverse.py)."""
from __future__ import annotations

from analyse import Src

MODIFIERS = {"adj", "det", "poss", "art"}
HARD = {"bos", "comma", "close"}


def _verbish(t: Src) -> bool:
    if t.kind & {"cop", "mod"}:
        return True
    return "verb" in t.lemmas and (t.tense != "none" or t.person != "none" or not t.lemmas.keys() - {"verb"})


def _bare_head(toks: list[Src], i: int, post: bool) -> bool:
    t = toks[i]
    if t.case != "none" or t.kind & (HARD | {"qword", "num", "ord"}) or _verbish(t):
        return False
    if not (t.lemmas.keys() & {"noun", "pron"} or t.kind & {"name", "slot"}):
        return False
    side = i + 1 if post else i - 1
    return not (0 <= side < len(toks) and "adp" in toks[side].lemmas and not toks[side].lemmas.keys() - {"adp"})


def spans(spec, toks: list[Src]) -> list[tuple[int, int]]:
    """(first, last) token index of every complement clause in a sentence row, inner ones too."""
    cm = spec.g.get("complement", {})
    at = cm.get("at", "end")
    post = spec.g["adposition"] == "post"
    np_ = spec.np_template() if hasattr(spec, "np_template") else spec.g["np"]
    mods_before = any(np_.index(k) < np_.index("N") for k in ("adj", "det", "owner", "art") if k in np_)
    v_last = spec.g["order"][-1] == "V"
    found: list[tuple[int, int]] = []

    def inside(i: int) -> bool:
        return any(a <= i <= b for a, b in found)
    for e, t in enumerate(toks):
        if not t.clast:
            continue
        lo = max((j for j in range(e) if toks[j].kind & HARD), default=0) + 1
        head = next((j for j in range(e - 1, lo - 1, -1) if not inside(j) and _bare_head(toks, j, post)), None)
        if head is None:
            s = e
            while s - 1 >= lo and _verbish(toks[s - 1]) and not inside(s - 1):
                s -= 1
        else:
            s = head
            while mods_before and s - 1 >= lo and not inside(s - 1) and toks[s - 1].case == "none" and \
                    toks[s - 1].lemmas and not toks[s - 1].lemmas.keys() - MODIFIERS:
                s -= 1
        found.append((s, e))
    for s in range(len(toks) - 1, -1, -1):
        if not toks[s].cfirst:
            continue
        e, seen = s, False
        for j in range(s, len(toks)):
            u = toks[j]
            if u.kind & HARD or ("conj" in u.lemmas and seen and j > s):
                break
            e = j
            seen |= _verbish(u)
            if at != "end" and v_last and seen and not (j + 1 < len(toks) and _verbish(toks[j + 1])):
                break
        found.append((s, e))
    return sorted(found)


def top(found: list[tuple[int, int]]) -> list[tuple[int, int]]:
    """The clauses no other clause holds."""
    return [x for x in found if not any(o != x and o[0] <= x[0] and x[1] <= o[1] for o in found)]
