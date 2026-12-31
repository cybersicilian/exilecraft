#!/usr/bin/env python3
"""recipe_rules.py against the cases Exile Core's matcher is tested with, and fold's prefix collapse.

    python3 tools/progression/test_recipe_rules.py
"""
import os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ingredient_rewrite as ir  # noqa: E402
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


def provider_cases():
    shared = {"remove": ["example:other"], "keep": ["example:kept"]}
    optional = {"requires_mod": "provider", "remove": ["example:copy", "example:kept"]}
    for mods, enabled in [(None, True), (set(), False), ({"unrelated"}, False), ({"provider"}, True)]:
        rules = rr.Rules([shared, optional], loaded_mods=mods)
        assert rules.removes_by_id("example:copy") == enabled
        assert rules.removes_by_id("example:other")
        assert not rules.removes_by_id("example:kept")


def collapse_cases():
    removed = {"m:a/1", "m:a/2", "m:b/1", "m:b/2", "n:x", "n:y", "o:only"}
    known = removed | {"m:b/3", "m:c"}
    out = rr.collapse(removed, known, live={"n:mine"})
    # m:a/ is all removed; m:b/ has a live jar recipe; n: has one of ours; o: has a single recipe (kept exact)
    assert out == {"m:a/*", "m:b/1", "m:b/2", "n:x", "n:y", "o:only"}, out
    assert rr.collapse({"p:1", "p:2"}, {"p:1", "p:2"}, set()) == {"p:*"}
    # a namespace the index doesn't know (its jar missing) stays exact
    assert rr.collapse({"q:1", "q:2"}, set(), set()) == {"q:1", "q:2"}


def conversion_cases():
    old, new = "m:old", "m:new"
    swap = ir.Rewriter({old, new}, lambda tag: (), ["result"], ["ingredients"], roots=[os.devnull])
    swap.swaps = {old: new}
    recipe = {"type": "minecraft:crafting_shapeless", "ingredients": [{"item": old}], "result": {"id": new}}
    assert swap.recipe("m:exchange", recipe) == (recipe, [])
    for patch in ({"result": {"id": "m:other"}}, {"result": {"id": new, "count": 2}},
                  {"result": {"id": new, "components": {"m:mark": True}}},
                  {"ingredients": [{"item": old}, {"item": "m:second"}]}):
        after, hits = swap.recipe("m:ordinary", recipe | patch)
        assert after["ingredients"][0]["item"] == new and len(hits) == 1
    assert not ir.converts(recipe, "#m:new")
    assert not ir.converts(recipe | {"type": "m:custom"}, new)


if __name__ == "__main__":
    n = shared_cases()
    provider_cases()
    collapse_cases()
    conversion_cases()
    print(f"ok: {n} shared cases, collapse, conversions")
