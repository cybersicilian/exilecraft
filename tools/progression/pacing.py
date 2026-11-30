#!/usr/bin/env python3
"""The pacing overlay: how content spreads over the acts, and the moves that smooth it.

    python3 tools/progression/pacing.py report [--all]
    python3 tools/progression/pacing.py apply [--index DIR]
    python3 tools/progression/pacing.py check [--index DIR]

report  Per act: the ledger's live rows (cut, hide and merge left out; blocks and the decor and weathering families too,
        unless --all), per level of the act's skill span, and the acts that sit far below their neighbours (valleys)
        or far above (crowds). Also writes nothing.
apply   Applies docs/progression/pacing.json: every selected ledger row moves to its move's act (act, level and the
        "Act N" and "<Skill> L" in its gate; notes gain "paced: <id>"), the named matrix subsystems' first act moves,
        and each move's keys are written as a soft recipe-skill rule (Exile Core's ReachRules: below the level a craft
        may botch, never refuse) to exile_core/exile/recipe_skills/pacing/<id>.json. With --index the keys also take
        every grid recipe that makes a moved row (from the jars and our data packs). Idempotent: a moved row no
        longer matches its from-acts. regen.sh runs it before build.py, so family generators can't undo it.
check   Exits 1 when apply would change anything (a generator wrote rows back, or a key file is stale).

Only changed CSV lines and matrix "act" values are rewritten, so the files keep their formatting.
"""
import csv, glob, io, json, os, re, sys
from collections import Counter, defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DOC = os.path.join(ROOT, "docs/progression")
LEDGER, MATRIX, MOVES = os.path.join(DOC, "ledger"), os.path.join(DOC, "matrix"), os.path.join(DOC, "pacing.json")
KEYS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/recipe_skills/pacing")
DATAPACKS = os.path.join(ROOT, "datapacks")
ACTS = range(11)
HIDDEN = {"cut", "hide", "merge"}
COSMETIC_FAMILIES = {"decor", "weathering"}
GRID = ("minecraft:crafting_shaped", "minecraft:crafting_shapeless", "exile_core:shaped")


def act_levels():
    """Act -> default skill level, from README.md § Acts."""
    text = open(os.path.join(DOC, "README.md"), encoding="utf-8").read().split("## Acts", 1)[1].split("\n## ", 1)[0]
    out = {}
    for line in text.splitlines():
        m = re.match(r"\|\s*(\d+)\s*\|.*\|\s*(\d+)\s*\|\s*$", line)
        if m:
            out[int(m.group(1))] = int(m.group(2))
    return out


def ledger_lines():
    """family -> (header, [raw lines]); every ledger row is one line (checked)."""
    out = {}
    for f in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        lines = open(f, newline="", encoding="utf-8").read().split("\n")
        out[os.path.basename(f)[:-4]] = (next(csv.reader([lines[0]])), lines)
    return out


def parse(header, line):
    return dict(zip(header, next(csv.reader([line])))) if line.strip() else None


def unparse(header, row):
    buf = io.StringIO()
    csv.writer(buf, lineterminator="").writerow([row.get(c, "") for c in header])
    return buf.getvalue()


def selects(sel, fam, row):
    if sel["family"] != fam or row.get("change") in HIDDEN or not row.get("act", "").isdigit():
        return False
    if int(row["act"]) not in sel["from"]:
        return False
    for col, key in (("mod", "mod"), ("kind", "kind"), ("item", "item"), ("gate", "gate")):
        if key in sel and not re.search(sel[key], row.get(col, "")):
            return False
    return not ("not_item" in sel and re.search(sel["not_item"], row.get("item", "")))


def repace(row, move, levels):
    """The row moved to the move's act, its level and gate text following."""
    old_act, to = int(row["act"]), move["to"]
    old_level = row.get("level") or str(levels[old_act])
    new = dict(row, act=str(to))
    if row.get("level"):
        new["level"] = str(levels[to])
    gate = re.sub(rf"\bAct {old_act}\b", f"Act {to}", row.get("gate", ""))
    skill = (row.get("skill") or move.get("keys", {}).get("skill", "")).capitalize()
    if skill:
        gate = re.sub(rf"\b{skill} {old_level}\b", f"{skill} {levels[to]}", gate)
    new["gate"] = gate
    tag = f"paced: {move['id']}"
    if tag not in row.get("notes", ""):
        new["notes"] = (row.get("notes", "") + "; " if row.get("notes") else "") + tag
    return new


def grid_recipes(index):
    """item id -> grid recipe ids that make it, from the index's jars and our data packs."""
    makes = defaultdict(set)
    def take(rid, r):
        if not isinstance(r, dict) or r.get("type") not in GRID:
            return
        res = r.get("result")
        out = res.get("id") or res.get("item") if isinstance(res, dict) else res
        if isinstance(out, str):
            makes[out].add(rid)
    if index:
        for f in glob.glob(os.path.join(index, "*.json")):
            for rid, r in (json.load(open(f, encoding="utf-8")).get("recipes") or {}).items():
                take(rid, r)
    for f in glob.glob(os.path.join(DATAPACKS, "*/data/*/recipe/**/*.json"), recursive=True):
        ns, rel = re.search(r"/data/([^/]+)/recipe/(.+)\.json$", f).groups()
        try:
            take(f"{ns}:{rel}", json.load(open(f, encoding="utf-8")))
        except (json.JSONDecodeError, UnicodeDecodeError):
            pass
    return makes


def set_subsystem_act(text, ref, act):
    """The matrix text with one subsystem's "act" set; None when the subsystem isn't in this file."""
    mod, sub = ref.split(":", 1)
    m = re.search(rf'"{re.escape(mod)}"\s*:\s*\{{', text)
    s = m and re.compile(rf'"{re.escape(sub)}"\s*:\s*\{{').search(text, m.end())
    a = s and re.compile(r'"act"\s*:\s*(\d+)').search(text, s.end())
    if not a:
        return None
    new = text[:a.start(1)] + str(act) + text[a.end(1):]
    got = json.loads(new)["mods"].get(mod, {}).get("subsystems", {}).get(sub, {}).get("act")
    return new if got == act else None


def plan(index=None):
    """path -> new text for everything apply would change, and a summary per move."""
    moves = json.load(open(MOVES, encoding="utf-8"))["moves"]
    levels = act_levels()
    out, summary, ledger = {}, [], ledger_lines()
    makes = grid_recipes(index) if any(m.get("keys", {}).get("from_rows") for m in moves) else {}
    moved_items = defaultdict(set)
    for fam, (header, lines) in ledger.items():
        changed = False
        for i, line in enumerate(lines[1:], start=1):
            row = parse(header, line)
            if not row:
                continue
            for mv in moves:
                if any(selects(sel, fam, row) for sel in mv["rows"]):
                    row = repace(row, mv, levels)
                    lines[i], changed = unparse(header, row), True
                    break
            for mv in moves:  # rows already at the move's act and tagged count as moved (for keys)
                if row.get("act") == str(mv["to"]) and f"paced: {mv['id']}" in row.get("notes", ""):
                    moved_items[mv["id"]].add(row["item"])
        if changed:
            out[os.path.join(LEDGER, fam + ".csv")] = "\n".join(lines)
    for mv in moves:
        for ref in mv.get("subsystems", []):
            for f in sorted(glob.glob(os.path.join(MATRIX, "*.json"))):
                text = out.get(f) or open(f, encoding="utf-8").read()
                new = set_subsystem_act(text, ref, mv["to"])
                if new is not None:
                    if new != open(f, encoding="utf-8").read():
                        out[f] = new
                    break
            else:
                sys.exit(f"pacing: move {mv['id']}: no matrix subsystem {ref}")
        keys = mv.get("keys")
        if keys:
            recipes = set(keys.get("recipes", []))
            if keys.get("from_rows"):
                for item in moved_items[mv["id"]]:
                    recipes |= makes.get(item, set())
            body = {"_comment": f"Generated by tools/progression/pacing.py from docs/progression/pacing.json (move "
                                f"{mv['id']}). Soft: below the level a craft may botch, never refuse. Do not edit.",
                    "skill": keys["skill"], "level": keys.get("level", levels[mv["to"]]),
                    "recipes": sorted(recipes)}
            if "xp" in keys:
                body["xp"] = keys["xp"]
            path = os.path.join(KEYS, mv["id"] + ".json")
            text = json.dumps(body, indent=2) + "\n"
            if not os.path.exists(path) or open(path, encoding="utf-8").read() != text:
                out[path] = text
            summary.append((mv["id"], mv["to"], len(moved_items[mv["id"]]), len(recipes)))
        else:
            summary.append((mv["id"], mv["to"], len(moved_items[mv["id"]]), 0))
    return out, summary


def report(include_all):
    levels = act_levels()
    per, fams = Counter(), defaultdict(Counter)
    for fam, (header, lines) in ledger_lines().items():
        if not include_all and fam in COSMETIC_FAMILIES:
            continue
        for line in lines[1:]:
            r = parse(header, line)
            if not r or r.get("change") in HIDDEN or not r.get("act", "").isdigit():
                continue
            if not include_all and (r.get("kind") or "item") == "block":
                continue
            per[int(r["act"])] += 1
            fams[int(r["act"])][fam] += 1
    print("act  rows  levels  rows/level  shape   biggest families")
    for a in ACTS:
        span = (levels.get(a + 1, 100) - levels[a]) or 1
        near = [per[b] for b in (a - 1, a + 1) if b in ACTS]
        mean = sum(near) / len(near)
        shape = "valley" if per[a] < 0.5 * mean else "crowd" if per[a] > 2 * mean else ""
        top = ", ".join(f"{f} {n}" for f, n in fams[a].most_common(3))
        print(f"{a:>3} {per[a]:>5} {span:>7} {per[a] / span:>11.0f}  {shape:<7} {top}")


def main(argv):
    cmd = argv[1] if len(argv) > 1 else "report"
    index = argv[argv.index("--index") + 1] if "--index" in argv else None
    if cmd == "report":
        return report("--all" in argv)
    out, summary = plan(index)
    for mid, to, rows, keys in summary:
        print(f"  {mid:<24} -> Act {to}: {rows} rows, {keys} soft keys")
    if cmd == "check":
        for path in sorted(out):
            print(f"stale: {os.path.relpath(path, ROOT)}")
        return 1 if out else 0
    if cmd != "apply":
        sys.exit(__doc__)
    for path, text in out.items():
        os.makedirs(os.path.dirname(path), exist_ok=True)
        open(path, "w", encoding="utf-8", newline="").write(text)
        print(f"wrote {os.path.relpath(path, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
