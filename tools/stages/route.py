#!/usr/bin/env python3
"""Writes the core route into the act tabs as advancements (Ian, 2026-12-10: "codify and implement these achievements").

Reads tools/stages/spine.json (each act's core steps and their ways) and tools/stages/needs.txt (each step's natural
prerequisites), and for every core step puts one node `route_<step>` into its act's tab in tools/advancements/tabs/:

  - earned by one of its ways, or each way for an explicit `all` step. A single way supplies its own instructions.
    For multiple ways the spine gives a concise player-facing `description` covering all choices;
  - an explicit spine icon identifies the milestone separately from its ways. Without one, use the first way;
  - `required`, with `after` naming the route nodes of its prerequisites, so the act opens the next one only when its
    whole core route is done, in the order the materials allow; every other node of an act tab becomes optional;
  - a step with no way in the pack yet carries `exists` on a placeholder id, so it is dropped (and counts as met)
    until its content lands and spine.json names a real way (#3228).

It rewrites only `route_*` nodes and the `required` flags, so it can run again after any edit:

    python3 tools/stages/route.py            # write the tabs, then run tools/advancements/gen.py
    python3 tools/stages/route.py --check    # exit 1 if a tab is out of date
"""
import argparse
import glob
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
TABS = os.path.join(ROOT, "tools", "advancements", "tabs")
sys.path.insert(0, HERE)
import build  # noqa: E402  (read_needs: the same prerequisites the map and the locks use)

PREFIX = "route_"
PENDING_ICON = "minecraft:map"


def short(text, n):
    return text if len(text) <= n else text[: n - 1].rstrip() + "…"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    spine = json.load(open(os.path.join(HERE, "spine.json"), encoding="utf-8"))["acts"]
    build.read_needs(spine)
    paths = {}
    tabs = {}
    for f in sorted(glob.glob(os.path.join(TABS, "*.json"))):
        t = json.load(open(f, encoding="utf-8"))
        tabs[t["tab"]] = t
        paths[t["tab"]] = f
    act_tab = {t["act"]: t for t in tabs.values() if "act" in t}
    steps = {f"{a}/{st['id']}": (int(a), st) for a, sts in spine.items() for st in sts}

    def node_of(ref):
        tab, _, nid = ref.partition("/")
        t = tabs.get(tab)
        return (t, t["nodes"].get(nid)) if t else (None, None)

    def route_id(key):
        a, st = steps[key]
        t = act_tab.get(a)
        return f"{t['mod']}:{t['tab']}/{PREFIX}{st['id']}" if t else None

    changed = []
    for a, t in sorted(act_tab.items()):
        sts = spine.get(str(a), [])
        before = json.dumps(t, sort_keys=True)
        nodes = {k: v for k, v in t["nodes"].items() if not k.startswith(PREFIX)}
        sig = t.get("signature", {}).get("node")
        for k, n in nodes.items():
            n["required"] = k == sig   # the act's signature challenge stays required (signatures.py)
        local = {}
        for st in sts:
            ways = [(w["ref"],) + node_of(w["ref"]) for w in st["ways"] if w.get("ref") and node_of(w["ref"])[1]]
            ids = [f"{wt['mod']}:{wt['tab']}/{w.split('/', 1)[1]}" for w, wt, _ in ways]
            first = ways[0][2] if ways else None
            node = {"pillar": (first or {}).get("pillar", "make"), "required": True,
                    "icon": st.get("icon", (first or {}).get("icon", PENDING_ICON)),
                    "title": st["title"].replace(" (signature)", ""),
                    "frame": "challenge" if any(n.get("frame") == "challenge" for _, _, n in ways) else "goal"
                    if "signature" in st["title"] else "task"}
            if first and "icon" in st:
                # Changing the artwork must not leave a route waiting on an absent mod.
                owner = first["icon"].split(":")[0]
                # A single supplier must not hide a choice with other working solutions.
                shared = all(n["icon"].split(":")[0] == owner for _, _, n in ways)
                if (shared or st.get("all")) and owner not in ("minecraft", t["mod"], node["icon"].split(":")[0]):
                    node["requires"] = [owner]
            if ways:
                if len(ways) > 1 and not st.get("description"):
                    sys.exit(f"Act {a}/{st['id']}: explain how to complete the alternatives in description")
                node["description"] = st.get("description") or first["description"]
                if st.get("all"):
                    node["criteria"] = [{"kind": "advancement", "match": ident, "say": short(n["title"], 40)}
                                        for ident, (_, _, n) in zip(ids, ways)]
                else:
                    label = first["title"] if len(ways) == 1 else "Choose one: " + " / ".join(n["title"] for _, _, n in ways)
                    node["criteria"] = [{"kind": "advancement", "match": "|".join(ids), "say": short(label, 40)}]
                every = [set(n.get("exists", [])) for _, _, n in ways]
                if all(every):
                    node["exists"] = sorted(set.intersection(*every)) or sorted(every[0])
            else:
                pending = next(w["new"] for w in st["ways"] if w.get("new")) if any(w.get("new") for w in st["ways"]) else st["title"]
                node["description"] = short(pending, 220)
                root = f"{t['mod']}:{t['tab']}/root"   # never read: the node is dropped until its content exists
                node["criteria"] = [{"kind": "advancement", "match": root, "say": "Not in the pack yet"}]
                node["exists"] = [f"exile_core:{PREFIX}{a}_{st['id']}_pending"]
            after = [route_id(k) for k in st["needs"] if route_id(k)]
            after = [x.split("/", 1)[1] if x.startswith(f"{t['mod']}:{t['tab']}/") else x for x in after]
            # one parent (the tree's line), from this act and with the same `exists`, so a dropped node drops its children
            parent = next((x for x in after if ":" not in x and local.get(x, {}).get("exists") == node.get("exists")), None)
            if parent:
                node["parent"] = parent
                after = [x for x in after if x != parent]
            if after:
                node["after"] = after
            local[PREFIX + st["id"]] = node
        t["nodes"] = {**nodes, **local}
        req = sum(1 for n in t["nodes"].values() if n.get("required", True))
        if req >= 15 and "required" in t.get("gaps", {}):
            del t["gaps"]["required"]
            if not t["gaps"]:
                del t["gaps"]
        if json.dumps(t, sort_keys=True) != before:
            changed.append(paths[t["tab"]])
            if not args.check:
                with open(paths[t["tab"]], "w", encoding="utf-8") as f:
                    json.dump(t, f, indent=2, ensure_ascii=False)
                    f.write("\n")
    for c in changed:
        print(("stale: " if args.check else "wrote: ") + os.path.relpath(c, ROOT))
    if args.check and changed:
        sys.exit(1)


if __name__ == "__main__":
    main()
