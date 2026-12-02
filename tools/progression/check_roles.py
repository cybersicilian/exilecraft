#!/usr/bin/env python3
"""Check the ingredient roles (Exile Core's IngredientRoles; docs/progression/design-calls-ingredient-roles.md).

    python3 tools/progression/check_roles.py [--index DIR] [--check]

A role file, data/<ns>/exile/ingredient_roles/<role>.json, names a role tag, what it stands for (items and #tags) and
the recipes (ids or globs, minus `except`) whose matching slots Core points at the role tag. This prints, per role, the
tag's members and how many slots each recipe pattern re-points, matching slots the way Core does: a slot that asks only
for a stands_for item, or is exactly a stands_for tag. A glob (or "*") takes whatever it finds; a recipe named by its
exact id must have such a slot. With --check it exits 1 when a pattern re-points no live recipe, a named recipe has no
such slot (stale after a mod update) or a single ingredient (its `getIngredients()` is a copy, #1624; under a glob that
is only a note), a covered recipe would turn a stand-in back into the original (add it to `except`), or the role tag
lacks what it stands for.
"""
import glob, json, os, sys
import recipe_rules
import world

DEFAULT_INDEX = os.path.join(world.ROOT, "pack-run/content-index")


def role_files():
    for base in recipe_rules.data_roots():
        yield from sorted(glob.glob(os.path.join(base, "*", "exile/ingredient_roles/*.json")))


def stands_for_slot(label, ids, items, tags):
    """Core's match: exactly a stands_for tag, or a slot whose options are one stands_for item."""
    return (label.startswith("#") and label[1:] in tags) or (len(ids) == 1 and next(iter(ids)) in items)


def check_role(path, w):
    role = json.load(open(path, encoding="utf-8"))
    name = os.path.relpath(path, world.ROOT)
    tag = role["role"].lstrip("#")
    items = {s for s in role["stands_for"] if not s.startswith("#")}
    tags = {s[1:] for s in role["stands_for"] if s.startswith("#")}
    members = w.resolve(world.tag_key(tag))
    originals = items | {m for t in tags for m in w.resolve(world.tag_key(t))}
    problems, notes = [], []
    for i in originals:
        if i not in members:
            problems.append(f"{name}: #{tag} lacks {i}, which it stands for")
    pats = role["recipes"]
    except_ = recipe_rules.IdPatterns(role.get("except", []))
    exact = {p for p in pats if "*" not in p}
    per_pattern = {p: [0, 0] for p in pats}  # recipes it re-points, slots
    for rid, j in sorted(w.recipes.items()):
        if not isinstance(j, dict) or not w.possible(j) or except_.matches(rid):
            continue
        hit = [p for p in pats if recipe_rules.IdPatterns([p]).matches(rid)]
        if not hit:
            continue
        outs, ins = world.recipe_io(j, w)
        slots = sum(1 for label, ids in ins if stands_for_slot(label, ids, items, tags))
        named = rid in exact
        if slots == 0:
            if named:
                problems.append(f"{name}: {rid} is named but asks for none of {sorted(role['stands_for'])}")
            continue
        if "ingredient" in j and not any(k in j for k in ("ingredients", "key", "pattern")):
            # one-ingredient recipes hand Core a copy of their list (#1624): a glob may cover them, a name may not
            (problems.append if named else notes.append)(f"{name}: {rid} has one ingredient; Core can't re-point it yet (#1624)")
            continue
        if set(outs) & originals:
            problems.append(f"{name}: {rid} would turn a stand-in into {sorted(set(outs) & originals)}: add it to except")
        for p in hit:
            per_pattern[p][0] += 1
            per_pattern[p][1] += slots
    for p, (n, _) in per_pattern.items():
        if n == 0:
            problems.append(f"{name}: pattern {p} re-points no live recipe")
    print(f"#{tag} ({len(members)} members: {', '.join(sorted(members))})")
    for p, (n, s) in per_pattern.items():
        print(f"  {p:60s} {n:3d} recipes, {s:3d} slots")
    for n in notes:
        print(f"  note: {n}")
    return problems


def main(argv):
    idx = argv[argv.index("--index") + 1] if "--index" in argv else DEFAULT_INDEX
    w = world.load(idx)
    problems = [p for f in role_files() for p in check_role(f, w)]
    for p in problems:
        print("problem:", p, file=sys.stderr)
    return 1 if problems and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
