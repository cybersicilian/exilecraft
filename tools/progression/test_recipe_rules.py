#!/usr/bin/env python3
"""recipe_rules.py against the cases Exile Core's matcher is tested with, and fold's prefix collapse.

    python3 tools/progression/test_recipe_rules.py
"""
import os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import recipe_rules as rr  # noqa: E402

CASES = os.path.join(rr.ROOT, "libs/exile-rules/src/test/resources/recipe_rules_cases.txt")


def shared_cases():
    spec, cases = {k: [] for k in rr.LISTS}, []
    for line in open(CASES, encoding="utf-8"):
        f = line.split()
        if not f or f[0].startswith("#"):
            continue
        if f[0] == "case":
            cases.append([None if x == "-" else x for x in f[1:4]] + [f[4]])
        else:
            spec[f[0]].append(f[1])
    rules = rr.Rules([spec])
    assert cases
    for rid, t, o, want in cases:
        got = "id" if rules.removes_by_id(rid) else "parsed" if rules.removes_parsed(rid, t, o) else "kept"
        assert got == want, (rid, t, o, want, got)
    return len(cases)


def collapse_cases():
    removed = {"m:a/1", "m:a/2", "m:b/1", "m:b/2", "n:x", "n:y", "o:only"}
    known = removed | {"m:b/3", "m:c"}
    out = rr.collapse(removed, known, live={"n:mine"})
    # m:a/ is all removed; m:b/ has a live jar recipe; n: has one of ours; o: has a single recipe (kept exact)
    assert out == {"m:a/*", "m:b/1", "m:b/2", "n:x", "n:y", "o:only"}, out
    assert rr.collapse({"p:1", "p:2"}, {"p:1", "p:2"}, set()) == {"p:*"}
    # a namespace the index doesn't know (its jar missing) stays exact
    assert rr.collapse({"q:1", "q:2"}, set(), set()) == {"q:1", "q:2"}


if __name__ == "__main__":
    n = shared_cases()
    collapse_cases()
    print(f"ok: {n} shared cases, collapse")
