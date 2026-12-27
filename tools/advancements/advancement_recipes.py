"""Recipe outputs for the selected step. Keep IDs here and recipes in the pack.

The wiki reads its filtered recipe index. The Ledger uses live recipe providers.
An author can supply recipe_items (including [] to suppress suggestions) when
a tool named in the instructions differs from the thing the player earns.
"""
import re

ITEM = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+")


def targets(tabs):
    nodes = {f"{t['mod']}:{t['tab']}/{key}": n for t in tabs for key, n in t["nodes"].items()}

    def items(rid, seen):
        if rid in seen or rid not in nodes:
            return
        seen.add(rid)
        node = nodes[rid]
        explicit = node.get("recipe_items")
        if explicit is not None:
            if not isinstance(explicit, list) or not all(isinstance(v, str) and ITEM.fullmatch(v) for v in explicit):
                raise ValueError(f"{rid} recipe_items must be a list of item IDs")
            yield from explicit
            return
        for c in node.get("criteria", []):
            kind = c["kind"]
            matches = [v.strip() for v in c.get("match", "").split("|")]
            if kind == "advancement":
                for ref in matches:
                    yield from items(ref, seen)
            elif kind == "have" or kind == "hint" and c["trigger"] in ("craft", "place", "eat", "look"):
                yield from (v for v in matches if ITEM.fullmatch(v))
                # Tags and wildcards typically use a concrete example as the icon.
                if not any(ITEM.fullmatch(v) for v in matches):
                    yield node["icon"]
            elif kind == "raw" and c["trigger"] == "minecraft:inventory_changed":
                yield node["icon"]

    return {rid: choices for rid in sorted(nodes) if (choices := list(dict.fromkeys(items(rid, set()))))}
