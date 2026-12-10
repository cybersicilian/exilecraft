#!/usr/bin/env python3
"""Check the ingredient roles (Exile Core's IngredientRoles; docs/progression/design-calls-ingredient-roles.md).

    python3 tools/progression/check_roles.py [--index DIR] [--check]

A role file, data/<ns>/exile/ingredient_roles/<role>.json, names a role tag, what it stands for (items and #tags) and
the recipes (ids or globs, minus `except`) whose matching slots Core points at the role tag. This prints, per role, the
tag's members and how many slots each recipe pattern re-points, as world.load's rewrite (ingredient_rewrite.py) matched
them the way Core does: a slot that asks only for a stands_for item, or is exactly a stands_for tag. A glob (or "*") takes whatever it finds; a recipe named by its
exact id must have such a slot. With --check it exits 1 when a pattern re-points no live recipe, a named recipe has no
such slot (stale after a mod update) or a single ingredient of another mod's type (its `getIngredients()` is a copy
Core can't set, #1624; vanilla's stonecutting and cooking recipes are set on their field; under a glob it is only a note), a covered recipe would turn a stand-in back into the original (add it to `except`), the role tag
lacks what it stands for, or two roles match one slot (Core's order between them is undefined).
"""
import os, sys
from collections import defaultdict
import recipe_rules
import world

DEFAULT_INDEX = os.path.join(world.ROOT, "pack-run/content-index")


def check_role(role, w, entries):
    """Problems for one role (an ingredient_rewrite.Role); prints its members and per-pattern counts. entries: the
    rewrite's slots for this role (world.load's rewrites), so this reports what the tooling and Core both do."""
    name, tag = role.file, role.to
    members = w.resolve(world.tag_key(tag))
    originals = set(role.items) | {m for t in role.tags for m in w.resolve(world.tag_key(t))}
    problems, notes = [], []
    for i in sorted(originals - members):
        problems.append(f"{name}: #{tag} lacks {i}, which it stands for")
    exact = {p for p in role.patterns if "*" not in p}
    per_pattern = {p: [0, 0] for p in role.patterns}  # recipes it re-points, slots
    by_recipe = defaultdict(list)
    for e in entries:
        by_recipe[e.recipe].append(e)
    for rid, es in sorted(by_recipe.items()):
        j = w.original.get(rid, w.recipes.get(rid))
        if not isinstance(j, dict) or not w.possible(j):
            continue
        named = rid in exact
        for e in es:
            if e.also:
                problems.append(f"{name}: {rid} slot {e.before} also matches {', '.join(e.also)}: Core's order is undefined")
        if not es[0].landed:
            # another mod's one-ingredient recipe hands Core a copy of its list (#1624): a glob may cover it, a name may not
            (problems.append if named else notes.append)(f"{name}: {rid} has one ingredient in a copied list; Core can't re-point it (#1624)")
            continue
        outs, _ = world.recipe_io(j, w)
        if set(outs) & originals:
            problems.append(f"{name}: {rid} would turn a stand-in into {sorted(set(outs) & originals)}: add it to except")
        for p in role.patterns:
            if recipe_rules.IdPatterns([p]).matches(rid):
                per_pattern[p][0] += 1
                per_pattern[p][1] += len(es)
    for rid in sorted(exact - set(by_recipe)):
        j = w.recipes.get(rid)
        if isinstance(j, dict) and w.possible(j) and role.covers(rid):
            problems.append(f"{name}: {rid} is named but asks for none of {sorted(role.items | {'#' + t for t in role.tags})}")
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
    by_role = defaultdict(list)
    for e in w.rewrites:
        if e.kind == "role":
            by_role[e.source].append(e)
    problems = [p for role in sorted(w.roles, key=lambda r: r.file) for p in check_role(role, w, by_role[role.file])]
    for p in problems:
        print("problem:", p, file=sys.stderr)
    return 1 if problems and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
