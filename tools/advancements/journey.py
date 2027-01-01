"""Advancement pacing only. Machine locks still use the material dependencies in stages/needs.txt."""
import json
from pathlib import Path


def follows_parent(tab: dict, node: dict) -> bool:
    """A display branch need not require a second player to repeat the builder's work."""
    return bool(node.get("parent") and node.get("sequence", tab.get("sequence")))


def sequence(tabs, problems, namespaces):
    """Add record prerequisites, leaving the actions (including alternate solutions) sticky."""
    paths = json.loads(Path(__file__).with_name("journeys.json").read_text(encoding="utf-8"))
    for tab in tabs:
        if "act" not in tab:
            continue
        nodes = tab.get("nodes", {})
        # Preserve existing criterion IDs on saves, even if a new predecessor
        # pushes a combined checklist line over the normal split threshold.
        for node in nodes.values():
            original = list(node.get("after", []))
            if follows_parent(tab, node) and node["parent"] not in original:
                original.insert(0, node["parent"])
            if original:
                node["_previous"] = original
        routes = {k for k in nodes if k.startswith("route_")}
        # route.py takes one material dependency out of 'after' to be the display parent.
        # Vanilla parents alone don't enforce order. Anchor each independent start in its act.
        def conditions(key):
            n = nodes[key]
            return set(n.get("exists", [])) | set(namespaces(
                tab, n["icon"], n.get("criteria", []), n.get("give", []), n.get("requires", [])))

        for key in routes:
            n = nodes[key]
            parent = n.get("parent", "root")
            if parent not in n.get("after", []):
                n.setdefault("after", []).insert(0, parent)
        spec = paths.pop(tab["tab"], {})
        for kind, chains in spec.items():
            for chain in chains:
                ids = [("route_" if kind == "route" else "") + k for k in chain]
                for parent, child in zip(ids, ids[1:]):
                    if child not in nodes or parent not in nodes or kind not in ("route", "side"):
                        problems.append(f"{tab['tab']}: unknown {kind} link {parent} -> {child}")
                        continue
                    n = nodes[child]
                    if kind == "side" and n.get("required", True):
                        problems.append(f"{tab['tab']}: side path cannot gate {child}")
                    if parent not in n.get("after", []):
                        n.setdefault("after", []).append(parent)
                    if kind == "side" and conditions(parent) <= conditions(child):
                        n["parent"] = parent
        # Fail before writing a circular chain, even if its display parents are acyclic.
        seen, active = set(), set()
        ancestors, depth = {}, {}

        def visit(key):
            if key in active:
                problems.append(f"{tab['tab']}: circular advancement order at {key}")
            elif key in nodes and key not in seen:
                active.add(key)
                for dep in nodes[key].get("after", []):
                    visit(dep)
                active.remove(key)
                seen.add(key)
                if key not in routes or problems:
                    return
                # Follow the deepest compatible branch. A missing display parent discards
                # its entire subtree, so look past conditional predecessors when necessary.
                n = nodes[key]
                deps = [a for a in n["after"] if a in routes]
                ancestors[key] = list(dict.fromkeys(deps + [x for a in deps for x in ancestors[a]]))
                candidates = [a for a in ancestors[key] if conditions(a) <= conditions(key)]
                n.pop("parent", None)
                depth[key] = 1
                if candidates:
                    n["parent"] = max(candidates, key=depth.get)
                    depth[key] += depth[n["parent"]]
        for key in nodes:
            visit(key)
    if paths:
        problems.append(f"Unknown journey tabs: {sorted(paths)}")


def roles(tabs):
    """Distinguish sole solutions and alternate ways across tabs, including trade steps."""
    main, choices = set(), set()
    for t in tabs:
        if "act" not in t:
            continue
        base = f"{t['mod']}:{t['tab']}/"
        main.add(base + "root")
        for key, node in t["nodes"].items():
            if not node.get("required", True):
                continue
            main.add(base + key)
            for c in node.get("criteria", []):
                if c.get("kind") == "advancement":
                    ways = [ref.strip() for ref in c["match"].split("|")]
                    (main if len(ways) == 1 else choices).update(ways)
    # A required action can itself need a non-route step, e.g. charging
    # the Cannon before firing. These are prerequisites, never side quests.
    dependencies = {}
    for t in tabs:
        base = f"{t['mod']}:{t['tab']}/"
        for key, n in t["nodes"].items():
            deps = list(n.get("after", []))
            if follows_parent(t, n):
                deps.append(n["parent"])
            dependencies[base + key] = {a if ":" in a else base + a for a in deps}
    todo = list(main)
    while todo:
        for dep in dependencies.get(todo.pop(), ()):
            if dep not in main:
                main.add(dep)
                todo.append(dep)
    return main, choices - main
