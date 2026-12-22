#!/usr/bin/env python3
"""Content census: hostile mobs and weapon content per act, against the targets the Terraria-shaped road needs.

Usage: python3 tools/progression/content_census.py [--check]
Writes docs/progression/balance/census.json and census.md (plan: docs/progression/balance.md § Content to fill the
road). Targets: docs/progression/balance/census-targets.json. --check exits 1 when the files on disk are stale.

Reads:
- bestiary pages (data/*/exile/bestiary/**.json in every mod): kind, act or an "acts" span, and role once pages carry
  one, else balance/mob_roles.json (#2250); a mob counts in every act it spans (Ian, 2026-12-06: enemies aren't single tier);
- Tinkers materials the role table opens by act, with head (weapon) and plating (armour) stats, via yardstick.py;
- Artefacts (one per server; the targets file names their folder) and prefab plans for the prefab weapons it lists;
- weapon forms by archetype and opening act (the targets file, plus the gun plans) and the ladder's trophy parts, to
  find the acts where an archetype gets nothing new to fight with (#2488).
"""
import collections, glob, json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import yardstick  # noqa: E402

ROOT, OUT, ACTS = yardstick.ROOT, yardstick.OUT, yardstick.ACTS
PREFABS = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data/exile_tinkers/exile_tinkers/prefab_plans")
ROSTER = os.path.join(OUT, "roster.json")
# A page's own role wins; else the role table mob_budgets.py --seed-roles keeps (#2250).
TABLE_ROLES = {e: r["role"] for e, r in json.load(open(os.path.join(OUT, "mob_roles.json"), encoding="utf-8"))["roles"].items()} \
    if os.path.exists(os.path.join(OUT, "mob_roles.json")) else {}


def bestiary():
    pages = {}
    for path in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data/*/exile/bestiary/**/*.json"), recursive=True):
        try:
            page = json.load(open(path, encoding="utf-8"))
        except (OSError, ValueError):
            continue
        if "entity" in page:
            pages[page["entity"]] = page
    return pages


def span(page):
    """The acts a page's creature is met in: its "acts" [first, last], else its "act" alone."""
    first, last = page.get("acts") or [page.get("act"), page.get("act")]
    return range(first, last + 1) if first is not None else range(0)


def planned(pages):
    """Roster forms (roster.json, #2487) with no bestiary page yet, by act: designed, not met."""
    by_act = collections.defaultdict(list)
    if not os.path.exists(ROSTER):
        return by_act
    for fam in json.load(open(ROSTER, encoding="utf-8"))["families"]:
        for form in fam["forms"]:
            if f"exile_frontier:{form['id']}" not in pages:
                for act in span(form):
                    by_act[act].append(form)
    return by_act


def mobs(pages, targets):
    plan = planned(pages)
    hostile, bosses, total = collections.defaultdict(list), collections.Counter(), 0
    for entity, page in sorted(pages.items()):
        if page.get("kind") in targets["hostile_kinds"]:
            total += 1
            for act in span(page):
                hostile[act].append(page)
        elif page.get("kind") == "boss" and page.get("act") is not None:
            bosses[page["act"]] += 1
    floors = {int(a): n for a, n in targets.get("hostile_presence_floor_by_act", {}).items()}
    held = {int(a): why for a, why in targets.get("hostile_presence_held_by_act", {}).items()}
    rows = []
    for act in ACTS:
        floor = floors.get(act, targets["hostile_presence_per_act"])  # an act's own floor (Act 0: 24, Ian 2026-12-15)
        here = hostile.get(act, [])
        roles = collections.Counter(p.get("role") or TABLE_ROLES.get(p["entity"], "unrecorded") for p in here)
        sources = collections.Counter(p["entity"].split(":")[0] for p in here)
        rows.append({"act": act, "hostile": len(here), "target": floor, "short": max(0, floor - len(here)),
                     "held": held.get(act) if len(here) < floor else None,
                     "spanning": sum(1 for p in here if len(span(p)) > 1), "bosses": bosses.get(act, 0),
                     "rares": sorted(entity for entity, page in pages.items()
                                     if page.get("rare") is True and act in span(page)),
                     "roles": dict(roles), "missing_roles": [r for r in targets["hostile_roles"] if r not in roles],
                     "native": sum(n for ns, n in sources.items() if ns.startswith("exile")),
                     "planned": len(plan.get(act, [])), "planned_roles": sorted({f["role"] for f in plan.get(act, [])}),
                     "sources": dict(sources.most_common(5))})
    return rows, total


def weapons(targets):
    cfg = json.load(open(os.path.join(OUT, "budgets.json"), encoding="utf-8"))
    stats, _ = yardstick.material_stats(yardstick.yardstick_owed.tinkers_source(cfg["owed"])[0])
    opened = yardstick.role_table_acts(cfg, stats)
    by_act_w, by_act_a = collections.defaultdict(list), collections.defaultdict(list)
    for mid, act in sorted(opened.items()):
        s = stats[mid]
        if s.get("head", {}).get("melee_attack") is not None or "limb" in s:
            by_act_w[act].append(mid)
        if all(s.get(f"plating_{slot}") for slot in yardstick.ARMOUR_SLOTS):
            by_act_a[act].append(mid)
    artefacts, prefabs = collections.defaultdict(collections.Counter), collections.Counter()
    for path in glob.glob(os.path.join(ROOT, targets["artefacts_glob"]), recursive=True):
        art = json.load(open(path, encoding="utf-8"))
        artefacts[art["act"]][art["archetype"]] += 1
    for path in glob.glob(os.path.join(PREFABS, "*.json")):
        plan = json.load(open(path, encoding="utf-8"))
        if plan.get("output") in targets["prefab_weapons"] and plan.get("act") is not None:
            prefabs[plan["act"]] += 1
    want = targets["artefacts_per_archetype_per_act"]
    rows = []
    for act in ACTS:
        a = artefacts.get(act, collections.Counter())
        rows.append({"act": act, "weapon_materials": by_act_w.get(act, []), "armour_materials": by_act_a.get(act, []),
                     "artefacts": {k: a.get(k, 0) for k in targets["archetypes"]}, "prefab_weapons": prefabs.get(act, 0),
                     "artefacts_short": sum(max(0, want - a.get(k, 0)) for k in targets["archetypes"])})
    return rows


def droughts(acts_new):
    """Runs of acts in a row with nothing new, as [first, last] pairs."""
    runs, start = [], None
    for act in ACTS:
        if act in acts_new:
            if start is not None:
                runs.append([start, act - 1])
            start = None
        elif start is None:
            start = act
    if start is not None:
        runs.append([start, ACTS[-1]])
    return runs


def forms(targets, weapon_rows):
    """Each act's new forms and trophy parts per archetype, and each archetype's droughts with and without Artefacts."""
    new = {k: collections.defaultdict(list) for k in targets["archetypes"]}
    for fid, (arch, act, kind) in targets["forms"].items():
        new[arch][act].append(fid.split(":")[-1])
    for path in sorted(glob.glob(os.path.join(ROOT, targets["gun_plans_glob"]))):
        plan = json.load(open(path, encoding="utf-8"))
        new["ranged"][plan["act"]].append(plan["output"].split(":")[-1])
    trophies = {k: collections.defaultdict(list) for k in targets["archetypes"]}
    for part, (arch, act) in targets["trophy_parts"].items():
        trophies[arch][act].append(part)
    rows, gaps, most = [], {}, targets["form_gap_max"]
    for act in ACTS:
        rows.append({"act": act, **{k: {"forms": sorted(new[k].get(act, [])), "trophies": trophies[k].get(act, [])}
                                    for k in targets["archetypes"]}})
    for k in targets["archetypes"]:
        plain = {a for a in ACTS if new[k].get(a) or trophies[k].get(a)}
        with_art = plain | {r["act"] for r in weapon_rows if r["artefacts"].get(k)}
        runs = droughts(plain)
        gaps[k] = {"droughts": runs, "too_long": [r for r in runs if r[1] - r[0] + 1 > most],
                   "too_long_with_artefacts": [r for r in droughts(with_art) if r[1] - r[0] + 1 > most]}
    return rows, gaps


def build():
    targets = json.load(open(os.path.join(OUT, "census-targets.json"), encoding="utf-8"))
    (m, total), w = mobs(bestiary(), targets), weapons(targets)
    f, gaps = forms(targets, w)
    return {"_note": "Generated by tools/progression/content_census.py; do not edit. Targets: census-targets.json.",
            "targets": {k: v for k, v in targets.items()
                        if not k.startswith("_") and k not in ("prefab_weapons", "forms", "trophy_parts")},
            "mobs": m, "weapons": w, "forms": f, "form_droughts": gaps,
            "totals": {"hostile": total, "hostile_short_of_total": max(0, targets["hostile_total"] - total),
                       "presence_short": sum(r["short"] for r in m),
                       "presence_short_held": sum(r["short"] for r in m if r["held"]), "artefacts_short": sum(r["artefacts_short"] for r in w),
                       "acts_without_weapon_material": [r["act"] for r in w if not r["weapon_materials"]],
                       "acts_without_armour_material": [r["act"] for r in w if not r["armour_materials"]],
                       "form_droughts_too_long": {k: g["too_long"] for k, g in gaps.items() if g["too_long"]}}}


def table(data):
    t, tot = data["targets"], data["totals"]
    lines = ["# Content census", "",
             "Generated by `tools/progression/content_census.py` from the bestiary, Tinkers' materials by act and the prefab",
             "plans, against `census-targets.json`. Do not edit: change the data. Plan: [../balance.md](../balance.md).", "",
             f"**{tot['hostile']} hostile mobs** in the bestiary, {tot['hostile_short_of_total']} short of {t['hostile_total']}; "
             f"acts short of their floor by {tot['presence_short']} in all ({tot['presence_short_held']} of it held on purpose); **{tot['artefacts_short']} Artefacts** to make; "
             f"no new weapon material in acts {', '.join(map(str, tot['acts_without_weapon_material'])) or 'none'}, "
             f"no new armour material in acts {', '.join(map(str, tot['acts_without_armour_material'])) or 'none'}; "
             f"archetypes more than {t['form_gap_max']} acts without a new form or trophy part: "
             f"{', '.join(tot['form_droughts_too_long']) or 'none'}.", "",
             f"## Hostile mobs met in each act (floor {t['hostile_presence_per_act']}{''.join(f', Act {a}: {n}' for a, n in t.get('hostile_presence_floor_by_act', {}).items())}; every role)", "",
             "A mob counts in every act it spans (\"acts\": [first, last]). `tools/progression/mob_spans.py` writes the span",
             "from the places a mob lives, whose levels set it (#2474): first its page's act, last as far as its biomes,",
             "structures or dimension reach (an overworld biome runs out to the Outlands, Act 9). Planned counts our",
             "roster forms not built yet ([roster.json](roster.json), #2487); they are not met and do not cut Short. A",
             "Short marked held is a shortfall kept on purpose (`hostile_presence_held_by_act`); the reason is below the table.", "",
             "| Act | Met here | Short | Spanning | Ours | Planned | Bosses | Roles missing | Biggest sources |",
             "|---|---|---|---|---|---|---|---|---|"]
    for r in data["mobs"]:
        missing = ", ".join(r["missing_roles"]) if "unrecorded" not in r["roles"] else "not recorded yet"
        src = ", ".join(f"{k} {v}" for k, v in r["sources"].items()) or "none"
        lines.append(f"| {r['act']} | {r['hostile']} | {r['short']}{' (held)' if r['held'] else ''} | {r['spanning']} | {r['native']} | {r['planned']} | {r['bosses']} | {missing} | {src} |")
    lines += ["", "### Rare creatures by act", ""]
    lines += [f"- Act {r['act']}: {', '.join(r['rares']) or 'none'}" for r in data["mobs"]]
    held = [r for r in data["mobs"] if r["held"]]
    if held:
        lines += [""] + [f"Held: Act {r['act']}, {r['short']} short: {r['held']}." for r in held]
    want = t["artefacts_per_archetype_per_act"]
    lines += ["", f"## Weapons and armour (target: {t['weapon_materials_per_act']} new weapon and "
              f"{t['armour_materials_per_act']} new armour material an act on the road; {want} Artefacts per archetype)", "",
              "| Act | New weapon materials | New armour materials | Artefacts: " + " / ".join(t["archetypes"]) +
              " | Artefacts short | Prefab weapons |", "|---|---|---|---|---|---|"]
    for r in data["weapons"]:
        a = " / ".join(str(r["artefacts"][k]) for k in t["archetypes"])
        lines.append(f"| {r['act']} | {', '.join(r['weapon_materials']) or '**none**'} | "
                     f"{', '.join(r['armour_materials']) or '**none**'} | {a} | {r['artefacts_short']} | {r['prefab_weapons']} |")
    lines += ["", "A material counts in the act the role table opens it; whether its numbers reach the act's target row is",
              "the yardstick's gap ([yardstick.md](yardstick.md)). Artefacts are one per server (Ian, 2026-12-06); prefab",
              "weapons anyone may build are counted for information."]
    arch, most = t["archetypes"], t["form_gap_max"]
    lines += ["", f"## New forms and trophy parts by archetype (no more than {most} acts in a row without one)", "",
              "A form is a new way to fight: a tool type, a gun, a magic school, a construct or sentry (census-targets.json,",
              "the gun plans). Trophy parts are in brackets. **none** marks an act with nothing new for that archetype.", "",
              "| Act | " + " | ".join(a.capitalize() for a in arch) + " |", "|---|" + "---|" * len(arch)]
    for r in data["forms"]:
        cells = []
        for a in arch:
            items = r[a]["forms"] + [f"[{p}]" for p in r[a]["trophies"]]
            cells.append(", ".join(items) or "**none**")
        lines.append(f"| {r['act']} | " + " | ".join(cells) + " |")
    lines += ["", "| Archetype | Acts with nothing new | Too long | Too long counting Artefacts |", "|---|---|---|---|"]
    fmt = lambda runs: ", ".join(str(a) if a == b else f"{a}-{b}" for a, b in runs) or "none"
    for a, g in data["form_droughts"].items():
        lines.append(f"| {a} | {fmt(g['droughts'])} | {fmt(g['too_long'])} | {fmt(g['too_long_with_artefacts'])} |")
    return "\n".join(lines) + "\n"


def main():
    data = build()
    paths = {os.path.join(OUT, "census.json"): json.dumps(data, indent=2) + "\n", os.path.join(OUT, "census.md"): table(data)}
    if "--check" in sys.argv:
        stale = [p for p, text in paths.items() if not os.path.exists(p) or open(p, encoding="utf-8").read() != text]
        for p in stale:
            print(f"stale: {os.path.relpath(p, ROOT)} (run tools/progression/content_census.py)")
        sys.exit(1 if stale else 0)
    for p, text in paths.items():
        with open(p, "w", encoding="utf-8") as f:
            f.write(text)
    print(paths[os.path.join(OUT, "census.md")])


if __name__ == "__main__":
    main()
