#!/usr/bin/env python3
"""Check the industry weave: every declared hand-off between the tech mods exists in the pack's effective recipes.

    python3 tools/progression/check_weave.py --index DIR [--weave FILE] [--out FILE] [--check]   (--check: write nothing)

Reads docs/progression/weave.json (the declared spine) and the effective recipes (world.py: jar recipes, minus the data
pack's disabled ones, plus its own). Reports:
  part hand-offs  OK, MISSING (no enabled recipe makes `to` from `from`), ACT (the part arrives after the thing it
                  goes into) or UNINDEXED (an id no indexed jar registers, so it can't be checked)
  products        a machine of one mod makes another mod's part: OK or MISSING (no enabled recipe of type `by` makes `to`)
  seams           each declared pair of mods hands off both ways (a part, product or flow from each side to the other);
                  a direction with none is ONE-WAY
  matrix          which industry mod takes parts from which (an ingredient counts as a part when every item it can be
                  is one mod's: a specific item or a one-mod tag; shared #c: materials are not hand-offs)
  islands         industry mods, other than the roots, that take no part from any other industry mod
  magic seams     each magic mod in `magic`: the industry mods it takes parts from and gives parts to, its declared
                  hand-offs, and ISLAND when it has none of these either way (#558; reported, not failing)
Writes the report to docs/progression/weave.md (or --out) and exits 1 when a part or product hand-off is MISSING or ACT,
or a seam is ONE-WAY.
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json, os, sys
from collections import Counter, defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import world, split_report

WEAVE = os.path.join(world.ROOT, "docs/progression/weave.json")
REPORT = os.path.join(world.ROOT, "docs/progression/weave.md")


def act_of(w, item):
    r = w.last.get(item)
    return int(r["act"]) if r and r["act"].isdigit() else None


def scan(w, industry):
    """(makers: output -> [(recipe id, set of input ids)], edges: consumer -> Counter(supplier), examples)."""
    makers, edges, examples = defaultdict(list), defaultdict(Counter), defaultdict(set)
    # a cut or merged item is no supplier: a merged one (superbwarfare:silver_ingot) is the item it unifies into
    gone = set(w.cut) | {i for i, r in w.last.items() if r["change"] == "merge"}
    for rid, j in w.recipes.items():
        if not isinstance(j, dict) or not w.enabled(j):
            continue
        outs, ins = world.recipe_io(j, w)
        flat = set().union(*(ids for _, ids in ins)) if ins else set()
        for o in outs:
            makers[o].append((rid, flat))
            cm = o.split(":")[0]
            if cm not in industry or o in gone:
                continue
            suppliers = set()
            for label, ids in ins:
                nss = {i.split(":")[0] for i in ids if i not in gone}
                if len(nss) == 1 and (sm := nss.pop()) in industry and sm != cm:
                    suppliers.add(sm)
                    examples[(cm, sm)].add(label)
            for sm in suppliers:
                edges[cm][sm] += 1
    return makers, edges, examples


def check_part(w, makers, h):
    src, dst = h["from"], h["to"]
    if dst not in w.items or src not in w.items:
        return "UNINDEXED", ""
    hits = [rid for rid, ins in makers.get(dst, []) if src in ins]
    if not hits:
        return "MISSING", ", ".join(sorted(r for r, _ in makers.get(dst, []))[:3]) or "no recipe makes it"
    a, b = act_of(w, src), act_of(w, dst)
    if a is not None and b is not None and a > b:
        return "ACT", f"{src} is Act {a}, {dst} is Act {b}"
    return "OK", f"`{sorted(hits)[0]}`" + (f" (Act {a} into Act {b})" if a is not None and b is not None else "")


def check_product(w, h):
    """A machine recipe type of one mod (`by`) makes another mod's item (`to`)."""
    if h["to"] not in w.items:
        return "UNINDEXED", ""
    hits = sorted(rid for rid, j in w.recipes.items() if isinstance(j, dict) and j.get("type") == h["by"] and w.enabled(j)
                  and h["to"] in world.recipe_io(j, w)[0])
    return ("OK", f"`{hits[0]}`") if hits else ("MISSING", f"no enabled {h['by']} recipe makes it")


def direction(h):
    """(supplier mod, consumer mod) of a hand-off."""
    if h["kind"] == "part":
        return h["from"].split(":")[0], h["to"].split(":")[0]
    if h["kind"] == "product":
        return h["by"].split(":")[0], h["to"].split(":")[0]
    return h["from"], h["to"]


def magic_seams(w, spec, industry, magic, status_of):
    """Report lines for the magic mods: parts each takes from and gives to industry, and its declared hand-offs (#558)."""
    _, edges, examples = scan(w, {**industry, **magic})
    lines = ["", "## Magic seams (magic and industry, both ways)", "",
             "Recipes of the magic mod that take an industry part, recipes of an industry mod that take the magic mod's part,"
             " and the declared hand-offs (OK parts and products, and flows) between them. ISLAND: none of these either way.", "",
             "| | Magic mod | Takes from industry | Gives to industry | Declared |", "| --- | --- | --- | --- | --- |"]
    for m, name in magic.items():
        takes = {s: n for s, n in edges[m].items() if s in industry}
        gives = {c: edges[c][m] for c in industry if edges[c][m]}
        declared = [h for h in spec["handoffs"] if m in direction(h) and status_of.get(id(h), "OK") == "OK"
                    and set(direction(h)) & set(industry)]
        fmt = lambda d: ", ".join(f"{industry[k]} {v}" for k, v in sorted(d.items(), key=lambda kv: -kv[1])) or "none"
        status = "ISLAND" if not (takes or gives or declared) and w.idx and m in w.idx["ids"] else "OK"
        lines.append(f"| {status} | {name} | {fmt(takes)} | {fmt(gives)} | {len(declared)} |")
    for (cm, sm), labels in sorted(examples.items()):
        if (cm in magic) != (sm in magic):
            lines.append(f"- {({**industry, **magic})[cm]} ← {({**industry, **magic})[sm]}: " + ", ".join(f"`{l}`" for l in sorted(labels)[:6]))
    return lines


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    spec = json.load(open(argv[argv.index("--weave") + 1] if "--weave" in argv else WEAVE, encoding="utf-8"))
    out = argv[argv.index("--out") + 1] if "--out" in argv else REPORT
    industry, roots, magic = spec["industry"], set(spec.get("roots", [])), spec.get("magic", {})
    names = {**industry, **magic}
    w = world.load(idxdir)
    makers, edges, examples = scan(w, industry)

    lines = ["# The industry weave", "",
             "Generated by `tools/progression/check_weave.py` from `weave.json` and the effective recipes. Do not edit.", "",
             "## Part hand-offs", "", "| | From | Into | Recipe | Why |", "| --- | --- | --- | --- | --- |"]
    failed = 0
    for h in (h for h in spec["handoffs"] if h["kind"] == "part"):
        status, note = check_part(w, makers, h)
        failed += status in ("MISSING", "ACT")
        lines.append(f"| {status} | `{h['from']}` | `{h['to']}` | {note} | {h['why']} |")

    lines += ["", "## Products (one mod's machine makes another mod's part)", "", "| | Machine | Makes | Recipe | Why |", "| --- | --- | --- | --- | --- |"]
    status_of = {}
    for h in spec["handoffs"]:
        if h["kind"] == "part":
            status_of[id(h)] = check_part(w, makers, h)[0]
    for h in (h for h in spec["handoffs"] if h["kind"] == "product"):
        status, note = check_product(w, h)
        status_of[id(h)] = status
        failed += status == "MISSING"
        lines.append(f"| {status} | `{h['by']}` | `{h['to']}` | {note} | {h['why']} |")

    lines += ["", "## Flows (in the world, checked in game)", "", "| Carrier | From | Into | How | Check |", "| --- | --- | --- | --- | --- |"]
    for h in (h for h in spec["handoffs"] if h["kind"] == "flow"):
        lines.append(f"| {h['carrier']} | {names.get(h['from'], h['from'])} | {names.get(h['to'], h['to'])} | {h['how']} | {h.get('issue', '')} |")

    lines += ["", "## Seams (each pair hands off both ways)", "",
              "A direction counts a part or product hand-off that checks OK, or a declared flow.", "",
              "| | Seam | One way | The other way |", "| --- | --- | --- | --- |"]
    for a, b in spec.get("seams", []):
        ways = []
        for s_, c_ in ((a, b), (b, a)):
            hs = [h for h in spec["handoffs"] if direction(h) == (s_, c_) and status_of.get(id(h), "OK") == "OK"]
            ways.append(f"{industry.get(s_, s_)} → {industry.get(c_, c_)}: " + (
                f"{len(hs)} ({hs[0]['kind']}: {hs[0].get('why') or hs[0].get('how')})" if hs else "none"))
        one_way = any(x.endswith(": none") for x in ways)
        failed += one_way
        lines.append(f"| {'ONE-WAY' if one_way else 'OK'} | {industry.get(a, a)} ↔ {industry.get(b, b)} | {ways[0]} | {ways[1]} |")

    lines += ["", "## Who takes parts from whom", "",
              "Recipes whose output belongs to the row's mod and that take at least one part of the column's mod.", "",
              "| Takes from → | " + " | ".join(industry.values()) + " |", "|---" * (len(industry) + 1) + "|"]
    for cm, name in industry.items():
        lines.append(f"| {name} | " + " | ".join(str(edges[cm][sm] or "") if sm != cm else "·" for sm in industry) + " |")
    islands = [industry[m] for m in industry if m not in roots and not edges[m] and w.idx and m in w.idx["ids"]]
    unindexed = [industry[m] for m in industry if not (w.idx and m in w.idx["ids"])]
    lines += ["", "## Islands", "", ("None: every industry mod takes a part from another." if not islands else
              "These take no part from any other industry mod: " + ", ".join(islands) + ".")]
    if unindexed:
        lines.append(f"Not indexed, so not checked: {', '.join(unindexed)}.")
    lines += ["", "## Example parts per seam", ""]
    for (cm, sm), labels in sorted(examples.items()):
        lines.append(f"- {industry[cm]} ← {industry[sm]}: " + ", ".join(f"`{l}`" for l in sorted(labels)[:6]))
    if magic:
        lines += magic_seams(w, spec, industry, magic, status_of)
    if spec.get("shell_handoffs"):
        lines += ["", "## Shell hand-offs (#447)", "",
                  "What the shell rule (`libs/exile-rules` `Shell`, tests in `ShellTest`) and its room type (`CleanRoom`) give each act's multiblocks.", "",
                  "| Act | Multiblock | What it gets |", "| --- | --- | --- |"]
        lines += [f"| {h['act']} | {h['shell']} | {h['adds']} |" for h in spec["shell_handoffs"]]
    lines += ["", "## Open calls", ""] + [f"- {c}" for c in spec.get("open_calls", [])]
    text = "\n".join(lines) + "\n"
    # split into parts past the size limit, as the committed report is (split_report.py); --check writes nothing (#1069)
    stale = split_report.check(out, text) if "--check" in argv else split_report.write(out, text)
    print(f"{os.path.relpath(out, world.ROOT)}: " + ("up to date" if not stale else
          f"{len(stale)} file(s) " + ("would change (run without --check to rewrite)" if "--check" in argv else "rewritten")))
    print(f"{sum(1 for l in lines if l.startswith('| OK'))} OK, {failed} failing; islands: {', '.join(islands) or 'none'}; " + ("checked " if "--check" in argv else "wrote ") + os.path.relpath(out, world.ROOT))
    for l in lines:
        if l.startswith(("| MISSING", "| ACT", "| UNINDEXED", "| ONE-WAY")):
            print(l)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
