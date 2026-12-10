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
    if not cm.get("mark") and at == "end" and v_last:
        found += _unmarked(spec, toks, post)
    return sorted(found)


def _unmarked(spec, toks: list[Src], post: bool) -> list[tuple[int, int]]:
    """A complement with no complementizer (#3139: Hesk) in a verb-last language that puts it at the end: a verb group
    followed, in the same clause, by a bare subject and a verb group of its own. The main clause's verb can't stand
    before a subject of its own there, so what follows it is the clause it says."""
    out: list[tuple[int, int]] = []
    bounds = [j for j, t in enumerate(toks) if t.kind & HARD] + [len(toks)]
    for lo, hi in zip(bounds, bounds[1:]):
        a, b = lo + 1, hi - 1
        if b <= a:
            continue
        vg = groups(toks, a, b, spec.g["verb_group"])
        if len(vg) < 2:
            continue
        start, end = vg[0][1] + 1, vg[-1][1]
        if any("conj" in toks[j].lemmas for j in range(start, end + 1)):
            continue
        if any(_bare_head(toks, j, post) for j in range(start, vg[1][0])):
            out.append((start, b))
    return out


def top(found: list[tuple[int, int]]) -> list[tuple[int, int]]:
    """The clauses no other clause holds."""
    return [x for x in found if not any(o != x and o[0] <= x[0] and x[1] <= o[1] for o in found)]


# --- relative clauses (#2957) ----------------------------------------------------------------------------------------
def _nounish(t: Src) -> bool:
    return bool(t.lemmas.keys() & {"noun", "pron"} or t.kind & {"name", "slot"}) and not _verbish(t)


def _vslot(t: Src) -> str:
    return "mod" if "mod" in t.kind else "cop" if "cop" in t.kind else "V"


def groups(toks: list[Src], a: int, b: int, vg: list[str] | None = None) -> list[tuple[int, int]]:
    """The verb groups (runs of verbish words) between a and b; with the spec's verb_group order, a word that can't
    follow the one before it in a group starts a new one (Lirenna "facit era": built, then was)."""
    out: list[tuple[int, int]] = []
    for j in range(a, b + 1):
        if _verbish(toks[j]):
            fits = not vg or vg.index(_vslot(toks[j - 1])) < vg.index(_vslot(toks[j]))
            if out and out[-1][1] == j - 1 and fits:
                out[-1] = (out[-1][0], j)
            else:
                out.append((j, j))
    return out


def relatives(spec, toks: list[Src]) -> list[tuple[int, int, int]]:
    """(first, last, host) token index of every relative clause relative.mark shows, its host noun's index too.

    The mark is on the clause's first word (x+, x-; a bare word with place: after) or its last (+x, -x; a bare word
    with place: before). From the first word the clause runs through its own verb group and up to the next one,
    where the host clause resumes; from the last word it runs back through its verb group and the phrases before
    it, taking a bare phrase (its subject: "the hall [that the queen built]") only when it has no object of its own
    and the host clause keeps a bare subject without it ("[Sav nentane] toro hulta" is the queen who saw the king
    who slept, since the host needs "sav")."""
    rm = spec.relative_mark() if hasattr(spec, "relative_mark") else ""
    if not rm:
        return []
    after = spec.g.get("relative", {}).get("place", "after") == "after"
    post = spec.g["adposition"] == "post"
    obj = spec.role("object")
    np_ = spec.np_template() if hasattr(spec, "np_template") else spec.g["np"]
    mods_before = any(np_.index(k) < np_.index("N") for k in ("adj", "det", "owner", "art") if k in np_)
    found: list[tuple[int, int, int]] = []
    for s, t in enumerate(toks):
        if not t.rfirst:
            continue
        stop = next((j for j in range(s + 1, len(toks)) if toks[j].kind & HARD or
                     ("conj" in toks[j].lemmas and groups(toks, s, j))), len(toks)) - 1
        vg = groups(toks, s, stop, spec.g["verb_group"])
        k = 1  # a complement the clause opens ("ki dicit ke sa reine dormit") keeps its own verb group (#3139)
        while k < len(vg) and any(toks[j].cfirst for j in range(vg[0][1] + 1, vg[k][0])) and \
                sum(toks[j].cfirst for j in range(vg[0][1] + 1, vg[k][0])) >= k:
            k += 1
        e = vg[k][0] - 1 if len(vg) > k else stop
        if not after and vg:  # a clause before its noun ends with its verb group
            e = vg[0][1]
        found.append((s, e, _host(toks, s, e, after)))
    for e, t in enumerate(toks):
        if not t.rlast:
            continue
        lo = max((j for j in range(e) if toks[j].kind & HARD), default=0) + 1
        s = e
        while s - 1 >= lo and _verbish(toks[s - 1]):
            s -= 1
        host = _host(toks, s, e, after)
        has_obj = False
        while s - 1 >= lo and not _verbish(toks[s - 1]) and not (after and s - 1 <= host):
            j = s - 1
            if _bare_head(toks, j, post):
                rest = [k for k in range(lo, j) if _bare_head(toks, k, post)]
                if has_obj or not (rest or (0 <= host < len(toks) and _bare_head(toks, host, post))):
                    break
                s = j
                while mods_before and s - 1 >= lo and toks[s - 1].case == "none" and toks[s - 1].lemmas and \
                        not toks[s - 1].lemmas.keys() - MODIFIERS:
                    s -= 1
                break
            has_obj |= obj != "none" and toks[j].case == obj
            s = j
        cm = spec.g.get("complement", {})
        if not after and not cm.get("mark") and cm.get("at", "end") == "end" and spec.g["order"][-1] == "V":
            while s - 1 >= lo and _verbish(toks[s - 1]):  # "[fotta [sav nenta]]-ne tor": who said (that) ...
                s -= 1
        found.append((s, e, host))
    return sorted(found)


def _host(toks: list[Src], s: int, e: int, after: bool) -> int:
    """The noun a relative clause belongs to: the nearest before it (place: after) or after it (before)."""
    if after:
        return next((j for j in range(s - 1, 0, -1) if _nounish(toks[j])), -1)
    return next((j for j in range(e + 1, len(toks)) if _nounish(toks[j])), -1)


def gap(spec, toks: list[Src], s: int, e: int) -> str:
    """Which role the unsaid relative pronoun plays in toks[s..e]: "S" or "O". An object of its own, or no bare
    phrase, leaves the subject; a bare phrase is the subject when the language has an object case, else it is
    whichever role the spec's order puts on its side of the verb (the subject when that can't tell)."""
    obj = spec.role("object")
    post = spec.g["adposition"] == "post"
    inner = {j for a, b in spans(spec, [Src("", kind={"bos"})] + toks[s:e + 1]) for j in range(a + s - 1, b + s)}
    idx = [j for j in range(s, e + 1) if j not in inner]
    if obj != "none" and any(toks[j].case == obj and _nounish(toks[j]) for j in idx):
        return "S"
    bare = [j for j in idx if _bare_head(toks, j, post)]
    if not bare:
        return "S"
    if obj != "none":
        return "O"
    vg = groups(toks, s, e, spec.g["verb_group"])
    if not vg:
        return "O"
    o = spec.g["order"]
    before = bare[0] < vg[0][0]
    side = {r for r in "SO" if (o.index(r) < o.index("V")) == before}
    return "S" if side == {"O"} else "O"
