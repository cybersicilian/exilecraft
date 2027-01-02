#!/usr/bin/env python3
"""The progression walkthrough, its stage functions and its flow chart, all from the advancement tabs.

    python3 tools/stages/build.py            write everything below
    python3 tools/stages/build.py --check    exit 1 when a written file is out of date

Reads `tools/advancements/tabs/*.json` (the act and trade tabs, the player's walkthrough) and `tools/stages/extras.json`
(what the tabs do not hold yet: side bosses, Act 10's planned pieces and the end goal). Writes:

  tools/stages/datapack/                  a test-only data pack: `/function exile_stage:<tab>/<node>` stages one step,
                                          `/function exile_stage:act/<n>` stands you at the start of act n
  tools/stages/out/graph.json             every step: act, route (core, alternate, side), edges, stage commands
  tools/stages/out/index.html             the interactive flow chart (flowchart.html with graph.json inlined)

A stage function sets the world and the player to the moment before a step: the flags of the bosses that fell before
its act (`/exile flag`, new with this tool), the advancements before it, every skill at its act's band, the items its
prerequisites hold, and the place or boss it needs. It uses only commands the pack has. Nothing here gates play.
"""
import argparse
import glob
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
TABS = os.path.join(ROOT, "tools", "advancements", "tabs")
PACK = os.path.join(HERE, "datapack")
OUT = os.path.join(HERE, "out")
NS = "exile_stage"

# The default skill level of each act (docs/progression/README.md § Acts).
BAND = [1, 5, 10, 15, 22, 30, 38, 46, 55, 65, 75]
# The bosses whose fall opens each act: staging act n sets every flag listed for acts 1..n.
OPENED_BY = {
    2: ["boss/tolling_ring"],
    3: ["boss/splinter_matriarch"],
    4: ["boss/mossback_engine"],
    5: ["boss/foundry_keeper"],
    6: ["boss/slag_regent", "boss/gale_orrery"],
    7: ["boss/warden"],
    8: [],  # the Wither: vanilla's kill, read from the Nether Star the stage gives
    9: [],  # the Ender Dragon: vanilla's End state, not a flag
    10: ["boss/sapper_leviathan", "boss/crane_foreman", "boss/iron_harrier", "boss/selenarch"],
}
# What a player holds when an act opens (the previous boss's drop), given by the act's stage.
OPENING_ITEMS = {8: ["minecraft:nether_star"], 9: ["minecraft:dragon_breath*4"]}
# Boss entities `/exile boss <id> trial` can call (exile_frontier BossCallTable).
CALLABLE = {"tolling_ring", "ooze_regent", "splinter_matriarch", "thrummother", "mossback_engine", "foundry_keeper",
            "slag_regent", "gale_orrery", "vohr_ym_terat", "selenarch", "gleam_consort", "escapement",
            "crucible_wyrm", "arc_tyrant", "anu", "dread_lich", "dread_queen", "sapper_leviathan", "crane_foreman",
            "iron_harrier", "kaplan"}
VANILLA_BOSS = {
    "minecraft:warden": ["execute in minecraft:overworld run locate structure minecraft:ancient_city",
                         "summon minecraft:warden ~6 ~ ~"],
    "minecraft:wither": ["execute in minecraft:the_nether run locate structure minecraft:fortress",
                         "give @s minecraft:wither_skeleton_skull 3", "give @s minecraft:soul_sand 4"],
    "minecraft:ender_dragon": ["execute in minecraft:the_end run tp @s 0 90 0",
                               "effect give @s minecraft:slow_falling 30"],
}
PLAIN_ID = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_./-]+$")


def load_tabs():
    tabs = []
    for p in sorted(glob.glob(os.path.join(TABS, "*.json"))):
        t = json.load(open(p, encoding="utf-8"))
        t["_file"] = os.path.relpath(p, ROOT)
        # route_* nodes are the core route itself (route.py writes them from spine.json): the map draws it from there
        t["nodes"] = {k: v for k, v in t["nodes"].items() if not k.startswith("route_")}
        tabs.append(t)
    return tabs


def qual(t, ref):
    return ref if ":" in ref else f"{t['mod']}:{t['tab']}/{ref}"


def gives_of(c):
    """Plain item ids (with counts) a criterion names, for the kits of the steps after it."""
    if c.get("kind") not in ("have",) and not (c.get("kind") == "hint" and c.get("trigger") in ("place", "craft")):
        return []
    first = (c.get("match") or "").split("|")[0].strip()
    if not PLAIN_ID.match(first) or "*" in first:
        return []
    return [f"{first}*{int(c.get('count', 1))}"]


def act_of_steps(tabs):
    """Each step's act: its tab's, or for a trade tab the latest act among what it hangs from."""
    acts, roots = {}, {}
    for t in tabs:
        rid = f"{t['mod']}:{t['tab']}/root"
        if "act" in t:
            roots[rid] = t["act"]
            for nid in t["nodes"]:
                acts[qual(t, nid)] = t["act"]
    acts.update(roots)
    for _ in range(12):
        for t in tabs:
            if "act" in t:
                continue
            rid = f"{t['mod']}:{t['tab']}/root"
            opens = [o["match"].split("|", 1)[0] for o in t.get("opens", []) if o.get("kind") == "advancement"]
            acts[rid] = max([acts.get(o, 0) for o in opens] or [0])
            for nid, n in t["nodes"].items():
                deps = [qual(t, n["parent"])] if n.get("parent") else [rid]
                deps += [qual(t, a) for a in n.get("after", [])]
                acts[qual(t, nid)] = max(acts.get(d, 0) for d in deps)
    return acts


def boss_of(c):
    m = c.get("match") or ""
    if c.get("kind") != "kill":
        return None
    ns, _, path = m.partition(":")
    if ns == "exile_frontier" and path in CALLABLE:
        return path
    return m if m in VANILLA_BOSS else None


def step_commands(t, nid, n, act, steps, acts_tabs):
    """The stage function's lines for one step."""
    sid = qual(t, nid)
    lines = [f"# {n.get('title', nid)} ({sid}), act {act}", "gamemode survival @s"]
    for a in range(2, act + 1):
        lines += [f"exile flag set {f}" for f in OPENED_BY.get(a, [])]
    for a in range(0, act):
        prev = acts_tabs.get(a)
        if prev:
            lines.append(f"advancement grant @s from {prev['mod']}:{prev['tab']}/root")
    if "act" in t:
        lines.append(f"advancement grant @s only {t['mod']}:{t['tab']}/root")
    else:
        for o in t.get("opens", []):
            if o.get("kind") == "advancement":
                # An OR criterion needs just one id for the vanilla grant command.
                first = o["match"].split("|", 1)[0]
                lines.append(f"advancement grant @s until {first}")
    deps = ([qual(t, n["parent"])] if n.get("parent") else []) + [qual(t, a) for a in n.get("after", [])]
    # A displayed parent is often also an explicit prerequisite. Grant its path once.
    deps = list(dict.fromkeys(deps))
    for d in deps:
        lines.append(f"advancement grant @s until {d}")
    lines.append(f"exile trial skill all {BAND[min(act, 10)]}")
    for c in n.get("criteria", []):
        if c.get("kind") == "skill":
            lines.append(f"exile trial skill {c['skill']} {max(1, int(c['level']) - 1)}")
    kit = []
    for item in OPENING_ITEMS.get(act, []):
        kit.append(item)
    for d in deps:
        kit += steps.get(d, {}).get("gives", [])
    for item in dict.fromkeys(kit):
        iid, _, cnt = item.partition("*")
        lines.append(f"give @s {iid} {cnt or 1}")
    for c in n.get("criteria", []):
        kind, m = c.get("kind"), c.get("match") or ""
        boss = boss_of(c)
        if boss in CALLABLE:
            lines.append(f"exile boss {boss} trial")
        elif boss:
            lines += VANILLA_BOSS[boss]
        elif kind == "kill":
            # Keep the example creature when the same hunt admits a family by tag.
            concrete = [v.strip() for v in m.split("|") if not v.strip().startswith("#")]
            if len(concrete) == 1 and PLAIN_ID.fullmatch(concrete[0]):
                lines.append(f"summon {concrete[0]} ~4 ~ ~")
        elif kind == "biome" and "*" not in m:
            lines.append(f"locate biome {m}")
        elif kind == "dimension":
            lines += [f"execute in {m} run tp @s ~ 200 ~", "effect give @s minecraft:slow_falling 60"]
        elif kind == "hint" and c.get("trigger") == "night":
            lines.append("time set 12800")
    lines.append('tellraw @s [{"text":"Staged: ","color":"gold"},{"text":%s}]' % json.dumps(n.get("title", nid)))
    return lines


def route_of(t, n, boss):
    if "act" not in t:
        return "side"
    if n.get("hidden"):
        return "side"
    if boss and not n.get("required", True):
        return "side"
    return "core" if n.get("required", True) else "alternate"


LOCKS = os.path.join(ROOT, "mods", "exile-core", "src", "main", "resources", "data", "exile_core", "exile", "step_locks",
                     "core_route.json")


TECH = {"make", "power"}


def read_needs(spine):
    """needs.txt: each core step's natural prerequisites, merged into the spine as "needs" ("<act>/<id>")."""
    ids = {f"{a}/{st['id']}" for a, sts in spine.items() for st in sts}
    needs, act, bad = {}, None, []
    for line in open(os.path.join(HERE, "needs.txt"), encoding="utf-8"):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("["):
            act = line.strip("[]")
            continue
        step, _, rest = line.partition(":")
        key = f"{act}/{step.strip()}"
        got = []
        for n in rest.split():
            a, _, sid = n.rpartition(":")
            got.append(f"{a or act}/{sid}")
        for k in [key] + got:
            if k not in ids:
                bad.append(f"{key}: {k}")
        needs[key] = got
    if bad:
        sys.exit("needs.txt names core steps that don't exist:\n  " + "\n  ".join(bad))
    for a, sts in spine.items():
        for st in sts:
            st["needs"] = needs.get(f"{a}/{st['id']}", [])
    return needs


def core_route_locks(tabs, spine):
    """One lock per core step: the blocks its ways have you place stay held until each of its natural prerequisites
    (needs.txt) is done, any one way of each.

    Only tech steps lock (a make or power way): food, home and travel steps stay advice, so the survival basics never
    wall. A block an earlier core step already asks for is never held, a prerequisite that is all new content passes
    on its own prerequisites, and "lock": false on a spine step opts out."""
    nodes = {f"{t['tab']}/{nid}": (t, n) for t in tabs for nid, n in t["nodes"].items()}
    steps = {f"{a}/{st['id']}": st for a, sts in spine.items() for st in sts}

    def advs(key, seen_keys=()):
        st = steps[key]
        own = [qual(t, w["ref"].split("/", 1)[1]) for w in st["ways"] if w.get("ref") in nodes
               for t, _ in [nodes[w["ref"]]]]
        if own:
            return [own]
        if key in seen_keys:
            return []
        return [g for n in st["needs"] for g in advs(n, seen_keys + (key,))]

    seen, out = set(), []
    for a in sorted(spine, key=int):
        for i, st in enumerate(spine[a]):
            refs = [nodes[w["ref"]] for w in st["ways"] if w.get("ref") in nodes]
            tech = st.get("lock", True) and any(n.get("pillar") in TECH for t, n in refs)
            # A working machine can be required without making each witness place its parts.
            placed = list(st.get("lock_items", [])) if tech else []
            for t, n in refs:
                for c in n.get("criteria", []):
                    m = c.get("match")
                    if tech and isinstance(m, str) and not m.startswith("#") and c.get("trigger") == "place" \
                            and m not in seen and m not in placed:
                        placed.append(m)
            groups = []
            for n in st["needs"]:
                for g in advs(n):
                    if g not in groups:
                        groups.append(g)
            if placed and groups:
                out.append({"key": f"{a}/{st['id']}", "step": f"Act {a}, core step {i + 1}: {st['title']}" if int(a) < 11
                            else f"The end: {st['title']}", "needs": groups, "items": placed})
            for t, n in refs:
                for c in n.get("criteria", []):
                    if isinstance(c.get("match"), str):
                        seen.add(c["match"])
    return out


WORLDS_DOC = os.path.join(ROOT, "docs", "progression", "worlds.md")


def worlds_doc(worlds, spine):
    """docs/progression/worlds.md: why each other world is in the pack, from extras.json's worlds."""
    titles = {f"{a}/{st['id']}": st["title"] for a, sts in spine.items() for st in sts}
    out = ["# The other worlds, and why each is here", "",
           "Written by `tools/stages/build.py` from `tools/stages/extras.json` (`worlds`); edit that, not this page. "
           "Each world has a job no other part of the pack does, gives materials with one job each, and feeds "
           "something outside itself (Ian, 2026-12-10: weave their content in and justify it).", ""]
    for w in worlds:
        out += [f"## {w['name']} (Act {w['acts']})", "", f"**Way in.** {w['gate']}", "", f"**Why.** {w['why']}", "",
                "**Gives**", ""] + [f"- {g}" for g in w["gives"]] + ["", "**Feeds**", ""] + [f"- {g}" for g in w["feeds"]]
        out += ["", "**On the core route:** " + ", ".join(f"Act {k.split('/')[0]} {titles.get(k, k)}" for k in w["core"]), ""]
    return "\n".join(out)


def build():
    tabs = load_tabs()
    extras = json.load(open(os.path.join(HERE, "extras.json"), encoding="utf-8"))
    acts = act_of_steps(tabs)
    acts_tabs = {t["act"]: t for t in tabs if "act" in t}
    steps = {}
    for t in tabs:
        for nid, n in t["nodes"].items():
            gives = []
            for c in n.get("criteria", []):
                gives += gives_of(c)
            steps[qual(t, nid)] = {"gives": gives}
    files, graph = {}, {"acts": [], "steps": [], "extras": extras}
    for a in range(0, 11):
        t = acts_tabs.get(a)
        if t:
            graph["acts"].append({"act": a, "tab": t["tab"], "title": t["title"], "description": t.get("description", ""),
                                  "signature": t.get("signature", {}), "band": BAND[a]})
    for t in tabs:
        for nid, n in t["nodes"].items():
            sid, act = qual(t, nid), acts.get(qual(t, nid), 0)
            boss = next((boss_of(c) for c in n.get("criteria", []) if boss_of(c)), None)
            lines = step_commands(t, nid, n, act, steps, acts_tabs)
            fn = f"{t['tab']}/{nid}"
            files[os.path.join(PACK, "data", NS, "function", t["tab"], f"{nid}.mcfunction")] = "\n".join(lines) + "\n"
            graph["steps"].append({
                "id": sid, "tab": t["tab"], "tabTitle": t["title"], "node": nid, "act": act,
                "route": route_of(t, n, boss), "boss": bool(boss), "challenge": n.get("frame") == "challenge",
                "exists": bool(n.get("exists")), "hidden": bool(n.get("hidden")),
                "title": n.get("title", nid), "description": n.get("description", ""), "pillar": n.get("pillar", ""),
                "criteria": [c.get("say", c.get("match", "")) for c in n.get("criteria", [])],
                "parent": qual(t, n["parent"]) if n.get("parent") else f"{t['mod']}:{t['tab']}/root",
                "after": [qual(t, x) for x in n.get("after", [])],
                "stage": f"/function {NS}:{fn}", "commands": lines,
            })
    for a in range(0, 11):
        t = acts_tabs.get(a)
        if not t:
            continue
        lines = [f"# Stand at the start of act {a}: {t['title']}", "gamemode survival @s"]
        for b in range(2, a + 1):
            lines += [f"exile flag set {f}" for f in OPENED_BY.get(b, [])]
        lines += [f"advancement grant @s from {acts_tabs[b]['mod']}:{acts_tabs[b]['tab']}/root" for b in range(0, a)]
        lines += [f"advancement grant @s only {t['mod']}:{t['tab']}/root", f"exile trial skill all {BAND[a]}"]
        lines += [f"give @s {i.partition('*')[0]} {i.partition('*')[2] or 1}" for i in OPENING_ITEMS.get(a, [])]
        lines.append('tellraw @s [{"text":"Staged: the start of act %d, %s","color":"gold"}]' % (a, t["title"]))
        files[os.path.join(PACK, "data", NS, "function", "act", f"{a}.mcfunction")] = "\n".join(lines) + "\n"
    for x in extras["steps"]:
        files[os.path.join(PACK, "data", NS, "function", "extra", f"{x['node']}.mcfunction")] = \
            "\n".join([f"# {x['title']} (extra, act {x['act']})"] + x["commands"]) + "\n"
    files[os.path.join(PACK, "pack.mcmeta")] = json.dumps(
        {"pack": {"pack_format": 48, "description": "Exilecraft test stages (tools/stages; test worlds only)"}}, indent=2) + "\n"
    # the core route: one linear spine per act, each step with the ways to do it (spine.json)
    spine = json.load(open(os.path.join(HERE, "spine.json"), encoding="utf-8"))
    known = {f"{s['tab']}/{s['node']}" for s in graph["steps"]} | {"extra/" + x["node"] for x in extras["steps"]}
    bad = [f"act {a} {st['id']}: {w['ref']}" for a, sts in spine["acts"].items() for st in sts
           for w in st["ways"] if "ref" in w and w["ref"] not in known]
    if bad:
        sys.exit("spine.json names steps that don't exist:\n  " + "\n  ".join(bad))
    graph["spine"] = spine["acts"]
    read_needs(spine["acts"])
    locks = core_route_locks(tabs, spine["acts"])
    files[LOCKS] = json.dumps({"_comment": "Written by tools/stages/build.py from tools/stages/spine.json; never edit. "
                               "Exile Core StepLocks: an item here can't be placed, used or taken from a grid until "
                               "the player has, for every group in needs, any one advancement of it.", "locks": locks}, indent=1, ensure_ascii=False) + "\n"
    by_step = {l["key"]: l for l in locks}
    for a_, sts in spine["acts"].items():
        for st in sts:
            l = by_step.get(f"{a_}/{st['id']}")
            if l:
                st["locks"] = l["items"]
    for l in locks:
        del l["key"]
    files[WORLDS_DOC] = worlds_doc(extras.get("worlds", []), spine["acts"])
    graph_text = json.dumps(graph, indent=1, ensure_ascii=False)
    files[os.path.join(OUT, "graph.json")] = graph_text + "\n"
    page = open(os.path.join(HERE, "flowchart.html"), encoding="utf-8").read()
    files[os.path.join(OUT, "index.html")] = page.replace("/*GRAPH*/null", json.dumps(graph, ensure_ascii=False))
    return files


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    files = build()
    stale = [p for p, text in files.items() if not os.path.exists(p) or open(p, encoding="utf-8").read() != text]
    if args.check:
        for p in stale:
            print("out of date:", os.path.relpath(p, ROOT))
        return 1 if stale else 0
    for p in stale:
        os.makedirs(os.path.dirname(p), exist_ok=True)
        open(p, "w", encoding="utf-8").write(files[p])
    steps = [f for f in files if f.endswith(".mcfunction")]
    print(f"{len(steps)} stage functions, {len(stale)} files written")
    return 0


if __name__ == "__main__":
    sys.exit(main())
