#!/usr/bin/env python3
"""Merge one item into another across every recipe of the pack (rule 1: one item per job).

    python3 tools/progression/merge_item.py --index DIR FROM TO [--tag TAG] [--check]

Every indexed recipe that makes FROM is overridden in datapacks/exile-progression to make TO instead, and every recipe
that takes FROM takes TAG (or TO when no tag is given). Recipes already overridden in the data pack are edited in place
(a disabled one stays disabled); otherwise the jar's recipe is copied and edited. Only recipes of mods the ledger knows
(the pack's mods) are written, so a jar in the index that the pack does not ship adds nothing. Idempotent; --check
writes nothing and exits 1 when a file would change. The ledger row (change=merge, replaced_by=TO) is written by hand.
"""
import glob, json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build

PACK = os.path.join(build.ROOT, "datapacks", "exile-progression", "data")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
OUT_KEYS = ("result", "results", "output", "outputs")


def path(rid):
    ns, p = rid.split(":", 1)
    return os.path.join(PACK, ns, "recipe", p + ".json")


def recipes(index_dir):
    out = {}
    for jf in glob.glob(os.path.join(index_dir, "*.json")):
        stack = [json.load(open(jf, encoding="utf-8"))]
        while stack:  # jar-in-jar entries carry their own recipes
            d = stack.pop()
            out.update({k: v for k, v in (d.get("recipes") or {}).items() if isinstance(v, dict)})
            stack += list((d.get("jarjar") or {}).values())
    return out


def rewrite(node, old, new, as_input):
    """Swap old for new in a recipe subtree; an input {"item": old} becomes {"tag": ...} when new is a tag."""
    if isinstance(node, list):
        return [rewrite(v, old, new, as_input) for v in node]
    if not isinstance(node, dict):
        return node
    if as_input and new.startswith("#") and node.get("item") == old:
        return {k: v for k, v in node.items() if k != "item"} | {"tag": new[1:]}
    return {k: (new.lstrip("#") if k in ("item", "id") and v == old else rewrite(v, old, new, as_input))
            for k, v in node.items()}


def merge(recipe, old, to, take):
    return {k: rewrite(v, old, to if k in OUT_KEYS else take, k not in OUT_KEYS) for k, v in recipe.items()}


def plan(index, old, to, take, mods):
    want = {}
    for rid, r in sorted(index.items()):
        if rid.split(":")[0] not in mods:
            continue
        p = path(rid)
        base = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else r
        if base == OFF or f'"{old}"' not in json.dumps(base):
            continue
        want[rid] = merge(base, old, to, take)
    return want


def main(argv):
    args = [a for a in argv[1:] if not a.startswith("--")]
    if "--index" not in argv or len(args) < 3:
        sys.exit(__doc__)
    index_dir, old, to = args[0], args[1], args[2]
    take = ("#" + argv[argv.index("--tag") + 1].lstrip("#")) if "--tag" in argv else to
    rows, _ = build.read_rows()
    mods = {r["mod"] for r in rows} | {"minecraft"}
    stale = []
    for rid, body in plan(recipes(index_dir), old, to, take, mods).items():
        p, text = path(rid), json.dumps(body, indent=2) + "\n"
        if os.path.exists(p) and open(p, encoding="utf-8").read() == text:
            continue
        stale.append(rid)
        if "--check" not in argv:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            open(p, "w", encoding="utf-8").write(text)
    for rid in stale:
        print(("stale " if "--check" in argv else "wrote ") + rid)
    print(f"{old} -> {to}: {len(stale)} recipes {'stale' if '--check' in argv else 'written'}")
    return 1 if stale and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
