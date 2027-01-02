#!/usr/bin/env python3
"""Generates the progression advancements from tools/advancements/tabs/*.json (guide: docs/progression/advancements.md).

For each tab it writes, into the tab's mod's resources:
  data/<mod>/advancement/<tab>/root.json and <tab>/<node>.json   vanilla 1.21.1 advancements
  data/<mod>/function/adv/<tab>/<node>.mcfunction                 a node's `give` reward
  data/<mod>/exile/tabs/<tab>.json                                the sidecar ProgressTabs reads
  assets/<mod>/lang/en_us.json                                    every <mod>.adv.* key, and each criterion's
                                                                  checklist line (labels.py; others kept as they are)
and, once for all tabs, mods/exile-core/.../assets/exile_core/progress/tabs.json: every tab's root in order (acts
0-10, then the trades) with its act, which the Ledger's Advancements page reads (ProgressIndex).
The public planning index in progress/routes.json uses the same final criteria and resource conditions.
The generator removes generated files the sources no longer produce. Never edit the generated files.

    python3 tools/advancements/gen.py           # write
    python3 tools/advancements/gen.py --check   # write nothing; exit 1 listing what would change, or on a problem

Either way it stops on a problem in the sources, and one of those is pillar coverage (#1410): every node of an act tab
names its `pillar`, an act tab has a node in every pillar whose ladder cell (docs/progression/ladder/<pillar>.json) is
built or wired at that act, and it has 15 required nodes. Each act tab also names its signature technological
challenge, a new kind of problem per act (signatures.py). A tab that falls short says why in `gaps`
({"<pillar>" or "required": "why"}); a gap that no longer holds is a problem too. Both fields stay in the sources.
"""
import argparse
import glob
import json
import os
import re
import sys

import journey
import advancement_recipes
import advancement_plans
import advancement_operations
import labels
import signatures

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TABS = os.path.join(ROOT, "tools", "advancements", "tabs")
MODULES = {"exile_core": "mods/exile-core", "exile_frontier": "mods/exile-frontier",
           "exile_commons": "mods/exile-commons"}
LADDER = os.path.join(ROOT, "docs", "progression", "ladder")
FRAMES = ("task", "goal", "challenge")
PILLARS = ("survive", "settle", "build", "make", "power", "store", "move", "magic", "fight", "explore")
REQUIRED_PER_ACT = 15   # Ian, 2026-12-01 (docs/progression/acts/granular-plan.md)
OPEN_NAMESPACES = {"minecraft", "c"}
NODE_ID = re.compile(r"[a-z0-9_.-]+")
# kind -> (trigger written, fields a source criterion must carry)
KINDS = {"have": ("exile_core:holding", ("match",)), "hint": ("exile_core:hint", ("trigger",)),
         "kill": ("exile_core:slain", ("match",)), "skill": ("exile_core:skill", ("skill",)),
         "biome": ("exile_core:where", ("match",)), "dimension": ("exile_core:where", ("match",)),
         "advancement": ("exile_core:earned", ("match",)), "raw": (None, ("trigger",))}
# kinds whose `match` names ids of other mods (hint triggers may be another mod's too)
ID_KINDS = {"have", "hint", "kill", "biome", "dimension", "advancement"}


def dump(obj):
    return json.dumps(obj, indent=2, ensure_ascii=False) + "\n"


def res(mod):
    return f"{MODULES[mod]}/src/main/resources"


def strict_pairs(pairs):
    """object_pairs_hook that keeps order and refuses duplicate keys (a duplicate node id would vanish silently)."""
    out = {}
    for k, v in pairs:
        if k in out:
            raise ValueError(f"duplicate key {k!r}")
        out[k] = v
    return out


def load_sources(problems):
    tabs = []
    for p in sorted(glob.glob(os.path.join(TABS, "*.json"))):
        name = os.path.relpath(p, ROOT)
        try:
            t = json.load(open(p, encoding="utf-8"), object_pairs_hook=strict_pairs)
        except ValueError as e:
            problems.append(f"{name}: {e}")
            continue
        t["_file"] = name
        tabs.append(t)
    journey.sequence(tabs, problems, namespaces)
    return tabs


def qual(tab, ref):
    """A bare node id is this tab's; a qualified one (`ns:tab/node`) is used as written."""
    return ref if ":" in ref else f"{tab['mod']}:{tab['tab']}/{ref}"


def alternatives(match):
    return [a.strip() for a in (match or "").split("|") if a.strip()]


def item_of(give):
    item, _, count = give.partition("*")
    return item.strip(), int(count) if count.strip() else 1


def validate(tabs, problems):
    """Structural checks across every source; returns the set of advancement ids the sources define."""
    known, names, tallies = set(), set(), {}
    for t in list(tabs):
        f = t["_file"]
        for key in ("tab", "mod", "title", "icon"):
            if not t.get(key):
                problems.append(f"{f}: missing {key}")
        if t.get("mod") not in MODULES or not t.get("tab"):
            problems.append(f"{f}: mod {t.get('mod')!r} is not one of {sorted(MODULES)}")
            tabs.remove(t)
            continue
        if (t.get("mod"), t.get("tab")) in names:
            problems.append(f"{f}: tab {t['mod']}:{t['tab']} defined twice")
        names.add((t.get("mod"), t.get("tab")))
        if "act" in t and not (isinstance(t["act"], int) and 0 <= t["act"] <= 10):
            problems.append(f"{f}: act must be 0-10")
        if "act" not in t and not t.get("opens"):
            problems.append(f"{f}: a trade tab needs `opens`")
        known.add(f"{t['mod']}:{t.get('tab')}/root")
        for nid in t.get("nodes", {}):
            if nid == "root" or not NODE_ID.fullmatch(nid):
                problems.append(f"{f}: bad node id {nid!r}")
            known.add(qual(t, nid))
    acts = [t["act"] for t in tabs if "act" in t]
    for a in sorted(set(x for x in acts if acts.count(x) > 1)):
        problems.append(f"act {a} has more than one tab")
    for t in tabs:
        f, nodes = t["_file"], t.get("nodes", {})
        for c in t.get("opens", []):
            check_criterion(f"{f} opens", c, problems)
        icons = {t.get("icon"): "root"}
        for nid, n in nodes.items():
            where = f"{f} {nid}"
            icon = n.get("icon")
            if icon and (other := icons.setdefault(icon, nid)) != nid:
                problems.append(f"{where}: shares icon {icon} with {other}. Choose a distinct item in this tab"
                                + (" (set icon in tools/stages/spine.json)" if nid.startswith("route_") else ""))
            for key in ("icon", "title"):
                if not n.get(key):
                    problems.append(f"{where}: missing {key}")
            if n.get("frame", "task") not in FRAMES:
                problems.append(f"{where}: frame {n['frame']!r}")
            if n.get("pillar") not in PILLARS and ("act" in t or "pillar" in n):
                problems.append(f"{where}: pillar {n.get('pillar')!r} is not one of {', '.join(PILLARS)}")
            if "parent" in n and n["parent"] not in nodes:
                problems.append(f"{where}: unknown parent {n['parent']}")
            elif set(nodes.get(n.get("parent"), {}).get("exists", [])) - set(n.get("exists", [])):
                # a parent that may not load takes its children with it: hang them by `after` instead
                problems.append(f"{where}: parent {n['parent']} has `exists` this node lacks")
            for a in n.get("after", []):
                if qual(t, a) not in known:
                    problems.append(f"{where}: unknown after {qual(t, a)}")
            if not n.get("criteria") and not n.get("after"):
                problems.append(f"{where}: no criteria")
            ids = set()
            for i, c in enumerate(n.get("criteria", [])):
                name = c.get("key", f"c{i}")
                if not isinstance(name, str) or not re.fullmatch(r"[a-z][a-z0-9_]*", name) or name.startswith("after"):
                    problems.append(f"{where}: invalid criterion key {name!r}")
                elif name in ids:
                    problems.append(f"{where}: repeated criterion key {name!r}")
                else:
                    ids.add(name)
                check_criterion(where, c, problems)
                check_tally(where, c, tallies, problems)
            for e in n.get("exists", []):
                if not re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", e):
                    problems.append(f"{where}: bad exists {e!r}")
            for g in n.get("give", []):
                if not re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+(\*\d+)?", g.replace(" ", "")):
                    problems.append(f"{where}: bad give {g!r}")
        for nid in nodes:  # parent cycles
            seen, cur = set(), nid
            while cur in nodes and "parent" in nodes[cur]:
                if cur in seen:
                    problems.append(f"{f} {nid}: parent cycle")
                    break
                seen.add(cur)
                cur = nodes[cur]["parent"]
    return known


def coverage(tabs, problems):
    """Act tabs against the ladder (#1410): a node in every pillar the act builds, and enough required nodes."""
    try:
        ladder = {p: json.load(open(os.path.join(LADDER, p + ".json"), encoding="utf-8"))["acts"] for p in PILLARS}
    except (OSError, ValueError, KeyError) as e:
        problems.append(f"the ladder ({LADDER}): {e}")
        return
    for t in tabs:
        if "act" not in t:
            continue
        f, act, gaps = t["_file"], str(t["act"]), t.get("gaps", {})
        has = {n.get("pillar") for n in t.get("nodes", {}).values()}
        short = {p: f"no node for {p} (its ladder cell is {ladder[p][act]['status']} at Act {act})" for p in PILLARS
                 if ladder[p].get(act, {}).get("status") in ("built", "wired") and p not in has}
        if len(required(t)) < REQUIRED_PER_ACT:
            short["required"] = f"{len(required(t))} required nodes, fewer than {REQUIRED_PER_ACT}"
        for g, why in gaps.items():
            if g not in short:
                problems.append(f"{f}: gap {g!r} no longer holds; remove it")
            elif not (isinstance(why, str) and why.strip()):
                problems.append(f"{f}: gap {g!r} must say why")
        for g in short:
            if g not in gaps:
                problems.append(f"{f}: {short[g]}; add one or say why in `gaps`")


def check_criterion(where, c, problems):
    kind = c.get("kind")
    if kind not in KINDS:
        problems.append(f"{where}: unknown kind {kind!r}")
        return
    for field in KINDS[kind][1]:
        if not c.get(field):
            problems.append(f"{where}: {kind} needs {field}")


def check_tally(where, c, tallies, problems):
    """Keep partial event counts when adding alternatives. A shared counter must mean the same thing everywhere."""
    match = c.get("match", "")
    if c.get("kind") not in ("hint", "kill") or c.get("count", 1) <= 1:
        if "tally" in c:
            problems.append(f"{where}: only counted events use a tally")
        return
    tally = c.get("tally", match)
    if "tally" in c and (not tally or not match.startswith(tally + "|")):
        problems.append(f"{where}: tally must be the original match followed by new alternatives")
    key = c["kind"], c.get("trigger", ""), tally
    if tallies.setdefault(key, match) != match:
        problems.append(f"{where}: different events share tally {key}")


def criterion(c):
    kind = c["kind"]
    if kind == "raw":
        out = {"trigger": c["trigger"]}
        if "conditions" in c:
            out["conditions"] = c["conditions"]
        return out
    if kind in ("have", "kill"):
        cond = {"match": c["match"], "count": c.get("count", 1)}
    elif kind == "hint":
        cond = {"trigger": c["trigger"]}
        if c.get("match"):
            cond["match"] = c["match"]
        cond["count"] = c.get("count", 1)
    elif kind == "skill":
        cond = {"skill": c["skill"], "level": c.get("level", 1)}
    elif kind in ("biome", "dimension"):
        cond = {kind: c["match"]}
    else:  # advancement: every one named, or any one of alternatives
        alts = alternatives(c["match"])
        cond = {"advancements": alts, "any": len(alts) > 1}
    if "tally" in c:
        cond["tally"] = c["tally"]
    return {"trigger": KINDS[kind][0], "conditions": cond}


def namespaces(t, icon, criteria, gives, requires=()):
    """Other mods a file names (items, mobs, places, hint triggers): each becomes a mod_loaded condition."""
    ids = [icon] + [item_of(g)[0] for g in gives]
    for c in criteria:
        if c.get("kind") in ID_KINDS:
            ids += alternatives(c.get("match"))
        if c.get("kind") == "hint" and ":" in c.get("trigger", ""):
            ids.append(c["trigger"])
    out = set(requires)
    for i in ids:
        if i.startswith("#") or ":" not in i:
            continue
        ns = i.split(":", 1)[0]
        if ns and "*" not in ns and ns not in OPEN_NAMESPACES and ns != t["mod"]:
            out.add(ns)
    return sorted(out)


def display(icon, key, frame, *, background=None, toast=True, announce=False, hidden=False):
    d = {"icon": {"id": icon}, "title": {"translate": key}, "description": {"translate": key + ".desc"},
         "frame": frame}
    if background:
        d["background"] = background
    d.update({"show_toast": toast, "announce_to_chat": announce, "hidden": hidden})
    return d


def advancement(conds, parent, disp, criteria, requirements, reward=None, exists=()):
    """conds: mods that must be loaded; exists: items that must be registered (content not built yet)."""
    out = {}
    if conds or exists:
        out["neoforge:conditions"] = ([{"type": "neoforge:mod_loaded", "modid": ns} for ns in conds]
                                      + [{"type": "neoforge:item_exists", "item": i} for i in exists])
    if parent:
        out["parent"] = parent
    out.update({"display": disp, "criteria": criteria, "requirements": requirements})
    if reward:
        out["rewards"] = {"function": reward}
    return out


def earned(ids):
    return {"trigger": "exile_core:earned", "conditions": {"advancements": ids, "any": False}}


def build_criteria(sources, after, any_of, titles):
    """The criteria, their requirements, and each criterion's checklist line (labels.py)."""
    # Criterion names are saved. A replacement objective must not inherit credit for the old one.
    keyed = {c.get("key", f"c{i}"): c for i, c in enumerate(sources)}
    crit = {key: criterion(c) for key, c in keyed.items()}
    says = {key: labels.label(c) for key, c in keyed.items()}
    names = list(crit)
    reqs = ([names] if names else []) if any_of else [[n] for n in names]
    if len(after) > labels.SPLIT_AFTER:  # one line per step, so the player sees which are missing
        for a in after:
            crit[f"after:{a}"], says[f"after:{a}"] = earned([a]), labels.after([titles.get(a, a)])
            reqs.append([f"after:{a}"])
    elif after:
        crit["after"], says["after"] = earned(after), labels.after([titles.get(a, a) for a in after])
        reqs.append(["after"])
    return crit, reqs, says


SHARED_NOTE = {"town": " (Shared: the whole town closes this together.)"}


def required(t):
    return [qual(t, nid) for nid, n in t.get("nodes", {}).items() if n.get("required", True)]


def route_record(adv):
    """Only the display and dependency data needed to plan a future goal. Keep AND groups and OR alternatives."""
    display = adv["display"]
    entry = {"icon": display["icon"]["id"], "title": display["title"]["translate"],
             "frame": display["frame"], "groups": adv["requirements"]}
    if adv.get("parent"):
        entry["parent"] = adv["parent"]
    for condition in adv.get("neoforge:conditions", []):
        if "modid" in condition:
            entry.setdefault("mods", []).append(condition["modid"])
        if "item" in condition:
            entry.setdefault("items", []).append(condition["item"])
    for key, rule in adv["criteria"].items():
        if rule["trigger"] == "exile_core:earned":
            cond = rule["conditions"]
            entry.setdefault("links", {})[key] = cond["advancements"]
            if cond.get("any"):
                entry.setdefault("any", []).append(key)
    return entry


def generate(tabs, problems):
    """Every output file (path relative to ROOT -> text) and every mod's generated lang keys."""
    files, lang = {}, {m: {} for m in MODULES}
    routes = {}
    by_act = {t["act"]: t for t in tabs if "act" in t}
    titles = {f"{t['mod']}:{t['tab']}/root": t.get("title", "") for t in tabs}
    titles.update({qual(t, nid): n.get("title", "") for t in tabs for nid, n in t.get("nodes", {}).items()})
    flags_seen = {}
    for t in tabs:
        mod, tab, base = t["mod"], t["tab"], res(t["mod"])
        adv_dir, act = f"{base}/data/{mod}/advancement/{tab}", t.get("act")
        root_id, root_key = f"{mod}:{tab}/root", f"{mod}.adv.{tab}.root"
        # the root: the tab's opening
        opens = t.get("opens")
        says = {}
        if opens:
            crit, reqs, says = build_criteria(opens, [], t.get("any", False), titles)
        elif act == 0:
            crit, reqs = {"c0": {"trigger": "minecraft:tick"}}, [["c0"]]
        else:
            prev = by_act.get(act - 1)
            if prev is None:
                problems.append(f"{t['_file']}: act {act} has no `opens` and no act {act - 1} tab to open from")
                prev_req = []
            else:
                # the previous act's root first: acts open in order, even where a missing mod dropped every required node
                prev_req = [f"{prev['mod']}:{prev['tab']}/root"] + required(prev)
            crit = {"c0": {"trigger": "exile_core:earned", "conditions": {"advancements": prev_req, "any": False}}}
            reqs = [["c0"]]
        frame = t.get("frame", "task")
        is_act = act is not None
        disp = display(t["icon"], root_key, frame, background=t.get("background"),
                       # act roots: the act card is the feedback (act 0 opens on a new player's first tick, silently)
                       toast=not is_act, announce=(is_act and act >= 1) or frame == "challenge")
        if is_act:
            # an act root always loads (no mod conditions), so the chain of acts never loses a link
            ns = t["icon"].split(":", 1)[0]
            if ns not in ("minecraft", "exile_core", t["mod"]):
                problems.append(f"{t['_file']}: act root icon {t['icon']} must be vanilla's or {t['mod']}'s (act roots load whatever mods are missing)")
        files[f"{adv_dir}/root.json"] = dump(advancement([] if is_act else namespaces(t, t["icon"], opens or [], []), None, disp,
                                                         crit, reqs))
        routes[root_id] = route_record(json.loads(files[f"{adv_dir}/root.json"]))
        lang[mod][root_key] = t.get("title", "")
        lang[mod][root_key + ".desc"] = t.get("description", "")
        lang[mod].update({labels.key(root_id, name): say for name, say in says.items()})
        # the nodes
        side = {"root": root_id}
        if is_act:
            side["act"] = act
        side.update({"nodes": [], "required": required(t), "notes": {}, "flags": {}, "shared": {}})
        for nid, n in t.get("nodes", {}).items():
            node_id, key = qual(t, nid), f"{mod}.adv.{tab}.{nid}"
            frame = n.get("frame", "task")
            parent = qual(t, n["parent"]) if n.get("parent") else root_id
            after = [qual(t, a) for a in n.get("after", [])]
            if journey.follows_parent(t, n) and parent not in after:
                after.insert(0, parent)  # a sequence tab: nothing completes before its parent
            original = [qual(t, a) for a in n["_previous"]] if "_previous" in n else after
            crit, reqs, says = build_criteria(n.get("criteria", []), original, n.get("any", False), titles)
            for dep in after:
                if dep not in original:
                    name = f"after:{dep}"
                    crit[name] = earned([dep])
                    says[name] = labels.after([titles.get(dep, dep)])
                    reqs.append([name])
            gives = n.get("give", [])
            reward = None
            if gives:
                reward = f"{mod}:adv/{tab}/{nid}"
                files[f"{base}/data/{mod}/function/adv/{tab}/{nid}.mcfunction"] = "".join(
                    f"give @s {i} {c}\n" for i, c in map(item_of, gives))
            disp = display(n["icon"], key, frame, announce=frame == "challenge", hidden=n.get("hidden", False))
            files[f"{adv_dir}/{nid}.json"] = dump(advancement(
                namespaces(t, n["icon"], n.get("criteria", []), gives, n.get("requires", [])), parent, disp, crit, reqs, reward,
                n.get("exists", [])))
            if not disp["hidden"]:
                routes[node_id] = route_record(json.loads(files[f"{adv_dir}/{nid}.json"]))
            lang[mod][key] = n.get("title", "")
            kind = n.get("shared", t.get("shared"))   # a group closes it for all its members (#262)
            lang[mod][key + ".desc"] = n.get("description", "") + (SHARED_NOTE.get(kind, "") if kind else "")
            if kind:
                side["shared"][node_id] = kind
            lang[mod].update({labels.key(node_id, name): say for name, say in says.items()})
            side["nodes"].append(node_id)
            if n.get("notes"):
                side["notes"][node_id] = list(n["notes"])
            for fl in n.get("flags", []):
                if fl in flags_seen:
                    problems.append(f"{t['_file']} {nid}: flag {fl} already set by {flags_seen[fl]}")
                flags_seen[fl] = node_id
                side["flags"][fl] = node_id
        if is_act:
            # Wayfinder breaks ties in this order. Let route prerequisites lead it to the
            # right action before the separately required signature can jump the queue.
            side["nodes"].sort(key=lambda ref: "/route_" not in ref)
        files[f"{base}/data/{mod}/exile/tabs/{tab}.json"] = dump(side)
    advancement_plans.attach(ROOT, tabs, routes, problems)
    advancement_operations.attach(ROOT, tabs, routes, lang, problems)
    path = f"{res('exile_core')}/assets/exile_core/progress/routes.json"
    files[path] = "{\n" + ",\n".join(f"  {json.dumps(k)}: {json.dumps(v, separators=(',', ':'))}"
                                      for k, v in routes.items()) + "\n}\n"
    return files, lang


LANG_LINE = re.compile(r'^  ("(?:[^"\\]|\\.)*"): (.*?)(,?)$')


def lang_files(lang):
    """Each mod's en_us.json with its generated keys (<mod>.adv.*, its criteria's checklist lines) brought up to date
    and every other line left as it stands, in its place (#3457). The file is edited as text, one key a line: a
    generated key whose value changed has its line rewritten, one the sources no longer produce loses its line, and a
    new one goes in after the last generated line (at the end when there is none). So lines other work appended after
    the generated block stay where they are, and a rerun changes only what the sources changed."""
    out = {}
    for mod, keys in lang.items():
        path = f"{res(mod)}/assets/{mod}/lang/en_us.json"
        full = os.path.join(ROOT, path)
        if not os.path.exists(full):
            if keys:
                out[path] = dump(keys)
            continue
        text = open(full, encoding="utf-8").read()
        prefixes = (f"{mod}.adv.", labels.PREFIX + f"{mod}:")
        lines = text.split("\n")
        close = max(i for i, line in enumerate(lines) if line.strip() == "}")
        body, seen, last = [], set(), None
        for line in lines[1:close]:
            m = LANG_LINE.match(line)
            key = json.loads(m.group(1)) if m else None
            if key is not None and key.startswith(prefixes):
                if key not in keys or key in seen:
                    continue   # no longer produced, or a second copy of one
                seen.add(key)
                value = json.dumps(keys[key], ensure_ascii=False)
                if json.loads(m.group(2)) != keys[key]:
                    line = f"  {m.group(1)}: {value}"
                else:
                    line = line.rstrip(",")
                last = len(body)
            elif m:
                line = line.rstrip(",")
            body.append(line)
        fresh = [f"  {json.dumps(k, ensure_ascii=False)}: {json.dumps(v, ensure_ascii=False)}"
                 for k, v in keys.items() if k not in seen]
        at = len(body) if last is None else last + 1
        body[at:at] = fresh
        entries = [i for i, line in enumerate(body) if LANG_LINE.match(line)]
        for i in entries[:-1]:
            body[i] += ","
        merged = "\n".join([lines[0], *body, *lines[close:]])
        json.loads(merged)   # still one JSON object
        out[path] = merged
    return out


def tab_index(tabs):
    """The tabs in the order the Ledger lists them: acts by number, then trades by file name."""
    acts = sorted((t for t in tabs if "act" in t), key=lambda t: t["act"])
    trades = [t for t in tabs if "act" not in t]
    main, choices = journey.roles(tabs)
    index = []
    for t in acts + trades:
        ids = [qual(t, key) for key in ["root", *t["nodes"]]]
        row = {"root": ids[0]}
        if "act" in t:
            row.update(act=t["act"], route=[rid for rid in ids if "/route_" in rid])
        row["main"] = [rid for rid in ids if rid in main]
        row["choices"] = [rid for rid in ids if rid in choices]
        index.append(row)
    return index


def stale(tabs, files):
    """Generated files on disk that the sources no longer produce (only inside the generated directories)."""
    out = []
    for mod in MODULES:
        data = f"{res(mod)}/data/{mod}"
        names = {t["tab"] for t in tabs if t["mod"] == mod}
        names |= {os.path.basename(p)[:-5] for p in glob.glob(os.path.join(ROOT, data, "exile/tabs/*.json"))}
        dirs = [f"{data}/advancement/{n}" for n in sorted(names)] + [f"{data}/function/adv", f"{data}/exile/tabs"]
        for d in dirs:
            for p in sorted(glob.glob(os.path.join(ROOT, d, "**", "*"), recursive=True)):
                rel = os.path.relpath(p, ROOT)
                if os.path.isfile(p) and rel not in files:
                    out.append(rel)
    return out


def prune_empty(path):
    d = os.path.dirname(os.path.join(ROOT, path))
    while d.startswith(os.path.join(ROOT, "mods")) and os.path.isdir(d) and not os.listdir(d):
        os.rmdir(d)
        d = os.path.dirname(d)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true", help="write nothing; exit 1 when output would change")
    args = ap.parse_args()
    problems = []
    tabs = load_sources(problems)
    validate(tabs, problems)
    coverage(tabs, problems)
    problems.extend(signatures.problems(tabs))  # one signature challenge per act, each a new kind
    labels.check(tabs, problems)
    files, lang = generate(tabs, problems) if not problems else ({}, {})
    for p in problems:
        print("problem:", p)
    if problems:
        print(f"{len(problems)} problems; nothing written")
        return 1
    files.update(lang_files(lang))
    files[f"{res('exile_core')}/assets/exile_core/progress/recipes.json"] = dump(advancement_recipes.targets(tabs))
    files[f"{res('exile_core')}/assets/exile_core/progress/tabs.json"] = dump(tab_index(tabs))
    changed = [p for p, text in files.items() if not os.path.exists(os.path.join(ROOT, p))
               or open(os.path.join(ROOT, p), encoding="utf-8").read() != text]
    removed = stale(tabs, files)
    nodes = sum(len(t.get("nodes", {})) for t in tabs)
    if args.check:
        for p in changed:
            print("stale:", p)
        for p in removed:
            print("not produced:", p)
        print(f"{len(tabs)} tabs, {nodes} nodes; {len(changed)} files out of date, {len(removed)} to remove")
        return 1 if changed or removed else 0
    for p in changed:
        full = os.path.join(ROOT, p)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w", encoding="utf-8") as fh:
            fh.write(files[p])
    for p in removed:
        os.remove(os.path.join(ROOT, p))
        prune_empty(p)
    print(f"{len(tabs)} tabs, {nodes} nodes; wrote {len(changed)} files, removed {len(removed)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
