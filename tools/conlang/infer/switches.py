"""A grammar switch by its header key (`# past: -ka`, `# case.gen: -i`, `# np: det N adj`): read it, write it, list
every switch a spec has, and find the ones a seed states itself. The header key is the one name a switch has across
the seed, the search and the report, so an inferred value can be written back into the seed as the line that says it."""
from __future__ import annotations

import copy
import re

from collections import Counter

from spec import AFFIXES, Spec, _header

HEADER = re.compile(r"#\s*([\w.]+)\s*:\s*(.*)$")
NOT_GRAMMAR = {"name", "seed", "sounds", "dialect_of"}   # header keys that are not grammar switches
FLAGS = ("plural_with_count", "pro_drop", "families")
NUMBER_KEYS = ("base", "digits", "places", "zero", "join")
ENDING = re.compile(r"-\S+|\S+-|\+\S+|\S+\+")   # -x suffix, x- prefix, +x particle after, x+ particle before
Votes = dict[str, Counter]   # switch -> candidate value -> weight of the evidence for it


def stated(text: str) -> dict[str, str]:
    """The grammar switches a seed's header lines state, key -> value as written (lower-case keys)."""
    import sections
    out: dict[str, str] = {}
    for raw in text.splitlines():
        m = HEADER.match(raw.strip())
        if not m:
            continue
        key = m.group(1).lower()
        if key in NOT_GRAMMAR or sections.owner_of_key(key):
            continue
        out[key] = m.group(2).split("(")[0].strip()
    return out


def get(g: dict, key: str) -> str:
    """A switch's value as its header line writes it ("" for none)."""
    gd, nb = g["gender"], g["numbers"]
    if key in ("order", "adposition", "case_on"):
        return g[key]
    if key in ("np", "verb_group"):
        return " ".join(g[key])
    if key in FLAGS:
        return "yes" if g[key] else "no"
    if key in AFFIXES:
        return g["affixes"].get(key, "")
    if key == "question":
        q = g["question"]
        return f"{q['word']} {q.get('at', 'end')}" if q.get("word") else ""
    if key in ("complement", "complementizer"):
        return g["complement"]["at" if key == "complement" else "mark"]
    if key == "genders":
        return " ".join(gd["classes"])
    if key == "agree":
        return " ".join(gd["agree"])
    if key == "gender_on_noun":
        return "yes" if gd["on_noun"] else "no"
    if key == "gender.default":
        return gd["default"]
    if key.startswith("gender.ending."):
        return gd["endings"].get(key.split(".", 2)[2], "")
    if key.startswith("gender."):
        return gd["marks"].get(key.split(".", 1)[1], "")
    if key in ("link", "glide"):
        return g["sandhi"].get(key, "")
    if key in ("digits", "places"):
        return " ".join(x or "_" for x in nb.get(key) or [])
    if key == "base":
        return str(nb.get("base", 10))
    if key in ("zero", "join"):
        v = nb.get(key, "" if key == "zero" else " ")
        return "_" if v == "" else v
    group, _, sub = key.partition(".")
    group = {"case": "cases", "role": "roles", "modal": "modals"}.get(group, group)
    return (g.get(group) or {}).get(sub, "")


def put(g: dict, key: str, val: str) -> None:
    """Set a switch from its header value, in place (the seed parser's own rules, so a written line reads back)."""
    if key == "question" and not val:
        g["question"] = {"word": "", "at": "end"}
    elif key == "join":
        g["numbers"]["join"] = "" if val == "_" else val
    elif key.startswith("gender.ending.") and not val:
        g["gender"]["endings"].pop(key.split(".", 2)[2], None)
    else:
        _header(g, key, val)


def with_switches(s: Spec, values: dict[str, str]) -> Spec:
    """A new spec with these switches set (raises ValueError when the result is not a valid language)."""
    d = s.to_json()
    g = copy.deepcopy(d["grammar"])
    for k, v in values.items():
        put(g, k, v)
    d["grammar"] = g
    out = Spec.from_json(d)
    out.extra = dict(getattr(s, "extra", {}) or {})
    return out


def is_ending(v: str) -> bool:
    return bool(v) and bool(ENDING.fullmatch(v))

