#!/usr/bin/env python3
"""Find recipes that need an item from one kind of biome, by name, with no tag to swap in an equivalent.

    python3 tools/progression/check_biome_locks.py [--index DIR] [--strict] [--list] [--top N]

A biome-locked item is a kept, non-glob ledger row (item or block) whose gate says where it is found by biome (BIOME
words in the gate: "Arid biomes", "by Terralith biome", "desert", "jungle"...). A lock is a recipe that takes that item
by id (not through a #tag), so a player in another biome has no equivalent to put in. The fix is one of: the recipe takes
a tag (`#c:...`) that the biome mod's lookalikes join (README rule 7, tags_audit), an ingredient role
(design-calls-ingredient-roles.md), or a second road to the same result (README rule 13).

Only recipes of another mod's output count (a mod's own crates and cuts stay inside its biome), items whose gate
says they can be planted, and boss-chain gates (BOSSED) are skipped. A recipe is also no lock when it belongs to a variant family: swap the item's species word (spruce_planks -> spruce)
for a placeholder and the recipe reads the same as at least FAMILY-1 others for other items (one recipe per wood or
per fruit tree, each its own style or graft). A recipe is no lock when one of its outputs has another enabled recipe that takes no biome-locked item (a wood-species
variant beside the generic #planks recipe; a dye with a second source). A lock is excused when its item is listed in biome_lock_ok.json (item id -> reason). Many roads is a principle
(Ian, 2026-11-30), so this prints a report and exits 0; --strict exits 1 on any unexcused lock. --list prints every
biome-locked item with its tags and the recipes that take it. Needs the content index (world.load).

Findings are ranked by how much rides on the result: the number of enabled recipes that take the recipe's output
(directly or through a tag) divided by the enabled recipes that make that output, so an output with many other roads
(a dye) falls below a one-road material, then the output's ledger act. A dye nothing else needs sits at the bottom; a material that
feeds many recipes sits at the top. --top N (default 25) prints that many; the rest are counted.
"""
import json, os, re, sys
from collections import defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402
import world

OK_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "biome_lock_ok.json")
BIOME = re.compile(r"\bbiomes?\b|desert|jungle|badlands|mesa|taiga|swamp|tundra|savanna|mushroom (island|field)|"
                   r"\barid\b|\bsnowy\b|\bfrozen\b", re.I)
KINDS = {"item", "block"}
FAMILY = 3  # recipes that read alike once the species word is blanked: a variant family, not a lock
# a gate that says the item can be planted or farmed: it grows anywhere, so its biome is no lock
# a gate that is a boss chain (Twilight Forest drops name their zones, but the kill is the lock): no biome lock
BOSSED = re.compile(r"slain|progress_|\bTF Act\b", re.I)
GROWN = re.compile(r"plant it|planted|\bcrop|\bseed|\bfarm|\bgrown\b|sapling", re.I)


def locked_items(w):
    """id -> gate for every kept, non-glob item or block whose gate places it by biome."""
    out = {}
    for i, r in w.last.items():
        if r.get("kind") not in KINDS or r.get("change") in ("cut", "hide", "merge") or "*" in i:
            continue
        g = r.get("gate") or ""
        if BIOME.search(g) and not GROWN.search(g) and not BOSSED.search(g):
            out[i] = r["gate"]
    return out


def canon(j, item):
    """The recipe as text with the item's species word (its name less the last word) blanked."""
    path = item.split(":", 1)[1]
    species = path.rsplit("_", 1)[0] if "_" in path else path
    return json.dumps(j, sort_keys=True).replace(species, "@")


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    strict, listing = "--strict" in argv, "--list" in argv
    ok = json.load(open(OK_FILE)) if os.path.exists(OK_FILE) else {}
    w = world.load(idxdir)
    locked = locked_items(w)
    tags_of = defaultdict(list)
    for t, members in w.tags.items():
        if "/item/" in t or t.split(":", 1)[-1].startswith("item/"):
            for m in members:
                if m in locked:
                    tags_of[m].append(t)
    free_makers = defaultdict(set)  # item -> recipes making it that take no biome-locked item
    makes = defaultdict(int)  # item -> enabled recipes making it (its roads)
    needs = defaultdict(int)  # item -> enabled recipes taking it (the weight of what a recipe makes)
    fam = defaultdict(set)  # recipe with the species blanked -> recipes reading alike
    users = defaultdict(list)  # locked item -> [(recipe id, outputs, via_tag)]
    for rid, j in w.recipes.items():
        if not w.enabled(j):
            continue
        outs, ins = world.recipe_io(j, w)
        for o in set(outs):
            makes[o] += 1
        if not any(ids & locked.keys() for _, ids in ins):
            for o in set(outs):
                free_makers[o].add(rid)
        for label, ids in ins:
            for i in ids:
                needs[i] += 1
            for i in ids & locked.keys():
                ns = i.split(":")[0]
                if any(o.split(":")[0] != ns for o in outs):  # a recipe of another mod: the cross-mod need
                    users[i].append((rid, outs, label.startswith("#")))
                    fam[canon(j, i)].add(rid)
    direct = {i: [(r, o) for r, o, t in u if not t and not any(free_makers[x] - {r} for x in o)
               and len(fam[canon(w.recipes[r], i)]) < FAMILY]
              for i, u in users.items()}
    found = {i: u for i, u in direct.items() if u and i not in ok}
    print(f"{len(locked)} biome-locked items; {len(found)} named directly by recipes ({len(ok)} excused).")
    def act_of(o):
        a = (w.last.get(o) or {}).get("act", "-")
        return int(a) if str(a).isdigit() else -1

    def weight(i):
        outs = {o for _, os_ in found[i] for o in os_}
        return (round(max((needs[o] / max(makes[o], 1) for o in outs), default=0), 1), max((act_of(o) for o in outs), default=-1))

    ranked = sorted(found, key=lambda i: weight(i), reverse=True)
    top = int(argv[argv.index("--top") + 1]) if "--top" in argv else 25
    print(f"{'item':44} {'weight':>6} {'act':>3}  gate / first recipe")
    for i in ranked[:top]:
        n, a = weight(i)
        r, o = found[i][0]
        print(f"{i:44} {n:6} {a if a >= 0 else '-':>3}  [{locked[i]}] {r} -> {', '.join(o)}")
    rest = ranked[top:]
    if rest:
        print(f"... and {len(rest)} more, each feeding {weight(rest[0])[0]} recipes or fewer (--top {len(ranked)} for all)")
    if listing:
        print("\nAll biome-locked items:")
        for i in sorted(locked):
            print(f"  {i}  tags={sorted(tags_of[i])}  recipes={len(users[i])}")
    return 1 if strict and found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
