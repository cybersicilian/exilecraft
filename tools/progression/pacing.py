#!/usr/bin/env python3
"""The pacing overlay: how content spreads over the acts, and the moves that smooth it.

    python3 tools/progression/pacing.py report [--all]
    python3 tools/progression/pacing.py apply [--index DIR]
    python3 tools/progression/pacing.py check [--index DIR]

report  Per act: the ledger's live rows (cut, hide and merge left out; blocks and the decor and weathering families too,
        unless --all) and its verbs (distinct things to do: a row's "verb:" note, else its mod, kind and the last word
        of its id, so one family of more resources counts once, #2371), each per level of the act's skill span, and
        the acts whose verbs per level sit far below their neighbours' (valleys) or far above (crowds). Writes nothing.
apply   Applies docs/progression/pacing.json: every selected ledger row moves to its move's act (act, level and the
        "Act N" and "<Skill> L" in its gate; notes gain "paced: <id>"), the named matrix subsystems' first act moves,
        and each move's keys are written as a soft recipe-skill rule (Exile Core's ReachRules: below the level a craft
        may botch, never refuse) to exile_core/exile/recipe_skills/pacing/<id>.json. With --index the keys also take
        every grid recipe that makes a moved row (from the jars and our data packs). Idempotent: a moved row no
        longer matches its from-acts. regen.sh runs it before build.py, so family generators can't undo it.
check   Exits 1 when apply would change anything (a generator wrote rows back, or a key file is stale), and with
        --index when a row sits before its materials' act and is not a known finding (act_audit.py --check, #1652).

Keys taken "from_rows" need --index too: without it their key file is left as committed, neither checked nor
rewritten (an index-less run would otherwise compute an empty recipe list, #1294).

Two more kinds of move need --index (without it they are skipped):
  "audit": true      its rows (selected as usual; "from" may be left out) go to their *material act* from act_audit.py:
                     the act of their recipes' latest ingredient, when the ledger placed them earlier. Apply repeats
                     until nothing moves, since a moved row can hold back what is made from it.
  "recipe_edits"     [{"type": recipe type, "result": regex on result ids, "substitute": {item: item}}]: the matching
                     recipes (jars under our data packs) are written as data-pack overrides with those ingredients
                     swapped (results untouched, repeated entries merged). Idempotent: a substitute never maps again.

A move's "ring" (a ring name from exile_wilderness rings/overworld.json) holds its moved structure rows to that ring and
farther out: their ids are written to rings/structures.json (RingStructures), so the world places them where the
ledger now says they open. Glob rows (mod:*) can't be held and are left out.

A moved row's "level band N" (or "A-B") follows its act too (#1087). A move's keys may name "machines": recipe types
whose recipes making a moved row join its keys beside the grid's (Farm & Charm's pot and roaster, whose dishes Exile
Core gates as they leave the pot, #1085).

Only changed CSV lines and matrix "act" values are rewritten, so the files keep their formatting.
"""
import csv, glob, io, json, os, re, sys
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import act_audit, recipe_rules  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DOC = os.path.join(ROOT, "docs/progression")
LEDGER, MATRIX, MOVES = os.path.join(DOC, "ledger"), os.path.join(DOC, "matrix"), os.path.join(DOC, "pacing.json")
KEYS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/recipe_skills/pacing")
DATAPACKS = os.path.join(ROOT, "datapacks")
RING_FILE = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/structures.json")
# Exile Core's Scaling.ACT_BANDS; the fauna family writes single-number bands as act * 100 (to 999, #1835)
ACT_BANDS = [(1, 50), (50, 120), (120, 200), (200, 280), (280, 360), (360, 450), (450, 550), (550, 650), (650, 750), (750, 850), (850, 999)]
ACTS = range(11)
HIDDEN = {"cut", "hide", "merge"}
COSMETIC_FAMILIES = {"decor", "weathering"}
GRID = ("minecraft:crafting_shaped", "minecraft:crafting_shapeless", "exile_core:shaped", "exile_core:shaped_colour")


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
    if "from" in sel and int(row["act"]) not in sel["from"]:
        return False
    for col, key in (("mod", "mod"), ("kind", "kind"), ("item", "item"), ("gate", "gate"), ("station", "station")):
        if key in sel and not re.search(sel[key], row.get(col, "")):
            return False
    return not ("not_item" in sel and re.search(sel["not_item"], row.get("item", "")))


def repace(row, move, levels, to=None):
    """The row moved to the move's act (or `to`), its level and gate text following."""
    old_act, to = int(row["act"]), move["to"] if to is None else to
    old_level = row.get("level") or str(levels[old_act])
    new = dict(row, act=str(to))
    if row.get("level"):
        new["level"] = str(levels[to])
    gate = re.sub(rf"\bAct {old_act}\b", f"Act {to}", row.get("gate", ""))
    skill = (row.get("skill") or move.get("keys", {}).get("skill", "")).capitalize()
    if skill:
        gate = re.sub(rf"\b{skill} {old_level}\b", f"{skill} {levels[to]}", gate)
    a, b = ACT_BANDS[old_act], ACT_BANDS[to]
    gate = re.sub(rf"\blevel band {a[0]}-{a[1]}\b", f"level band {b[0]}-{b[1]}", gate)
    gate = re.sub(rf"\blevel band {min(999, max(1, old_act * 100))}\b(?!-)", f"level band {min(999, max(1, to * 100))}", gate)
    new["gate"] = gate
    tag = f"paced: {move['id']}"
    if tag not in row.get("notes", ""):
        new["notes"] = (row.get("notes", "") + "; " if row.get("notes") else "") + tag
    return new


def grid_recipes(index, types=GRID):
    """item id -> {(recipe id, type)} of the grid recipes (or `types`) that make it, from the jars and our data packs."""
    makes = defaultdict(set)
    def take(rid, r):
        if not isinstance(r, dict) or r.get("type") not in types:
            return
        res = r.get("result")
        out = res.get("id") or res.get("item") if isinstance(res, dict) else res
        if isinstance(out, str):
            makes[out].add((rid, r["type"]))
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


RESULT_KEYS = {"result", "results", "output", "outputs", "salidas"}


def substituted(node, subs, key=None):
    """The recipe JSON with ingredient items swapped (results left alone) and repeated {item, count} entries merged."""
    if isinstance(node, dict):
        out = {k: v if k in RESULT_KEYS and key is None else substituted(v, subs, k) for k, v in node.items()}
        if isinstance(out.get("item"), str) and out["item"] in subs:
            out["item"] = subs[out["item"]]
        return out
    if isinstance(node, list):
        merged = []
        for x in (substituted(v, subs, key) for v in node):
            same = next((m for m in merged if isinstance(x, dict) and set(x) <= {"item", "count"} and isinstance(m, dict)
                         and set(m) <= {"item", "count"} and "item" in x and m.get("item") == x["item"]), None)
            if same is not None and "count" in x and "count" in same:  # counted entries only: pedestals stay apart
                same["count"] += x["count"]
            else:
                merged.append(x)
        return merged
    return node


def result_ids(r):
    """Every id under a recipe's result keys (CelesTech's `salidas` too, where recipe_rules looks only at the usual)."""
    found = set(recipe_rules.result_ids(r))
    def walk(n):
        if isinstance(n, dict):
            found.update(v for k, v in n.items() if k in ("id", "item") and isinstance(v, str))
            for v in n.values():
                walk(v)
        elif isinstance(n, list):
            for v in n:
                walk(v)
    walk([v for k, v in r.items() if k in RESULT_KEYS])
    return found


def recipe_edits(mv, recipes):
    """path -> text for a move's recipe_edits, over {id: (json, existing override path or None)}."""
    out = {}
    for ed in mv.get("recipe_edits", []):
        subs = ed["substitute"]
        if set(subs) & set(subs.values()):
            sys.exit(f"pacing: move {mv['id']}: a substitute maps again ({set(subs) & set(subs.values())})")
        hits = 0
        for rid, (r, path) in sorted(recipes.items()):
            if r.get("type") != ed["type"] or not any(re.search(ed["result"], x) for x in result_ids(r)):
                continue
            hits += 1
            new = substituted(r, subs)
            ns, rel = rid.split(":", 1)
            path = path or os.path.join(DATAPACKS, "exile-progression/data", ns, "recipe", rel + ".json")
            text = json.dumps(new, indent=2) + "\n"
            if not os.path.exists(path) or open(path, encoding="utf-8").read() != text:
                out[path] = text
        if not hits:
            sys.exit(f"pacing: move {mv['id']}: no {ed['type']} recipe makes {ed['result']}")
    return out


def ring_holds(moves, moved_items):
    """New rings/structures.json text when a move with a "ring" holds structures it doesn't yet; None when current."""
    data = json.load(open(RING_FILE, encoding="utf-8"))
    held = data.setdefault("structures", {})
    before = dict(held)
    for mv in moves:
        if not mv.get("ring"):
            continue
        for item in sorted(moved_items[mv["id"]]):
            if item.startswith("structure:") and "*" not in item:
                held[item[len("structure:"):]] = mv["ring"]
    if held == before:
        return None
    data["structures"] = dict(sorted(held.items()))
    return json.dumps(data, indent=2) + "\n"


def all_recipes(index):
    """id -> (recipe JSON, its data-pack override path or None): the jars' recipes under ours, removals dropped."""
    recipes = {}
    for f in glob.glob(os.path.join(index, "*.json")):
        recipes.update({k: (v, None) for k, v in (json.load(open(f, encoding="utf-8")).get("recipes") or {}).items()
                        if isinstance(v, dict)})
    for f in glob.glob(os.path.join(DATAPACKS, "*/data/*/recipe/**/*.json"), recursive=True):
        ns, rel = re.search(r"/data/([^/]+)/recipe/(.+)\.json$", f).groups()
        try:
            recipes[f"{ns}:{rel}"] = (json.load(open(f, encoding="utf-8")), f)
        except (json.JSONDecodeError, UnicodeDecodeError):
            pass
    plain = {k: v for k, (v, _) in recipes.items()}
    recipe_rules.load().drop(plain)
    return {k: v for k, v in recipes.items() if k in plain and not recipe_rules.is_removal(v[0])}


def plan(index=None):
    """path -> new text for everything apply would change, and a summary per move."""
    moves = json.load(open(MOVES, encoding="utf-8"))["moves"]
    levels = act_levels()
    out, summary, ledger = {}, [], ledger_lines()
    machines = {t for m in moves for t in m.get("keys", {}).get("machines", [])}
    makes = grid_recipes(index, set(GRID) | machines) if any(m.get("keys", {}).get("from_rows") for m in moves) else {}
    audited = {}
    if index and any(m.get("audit") for m in moves):
        audited = {(f, it): need for f, _, it, _, need, _ in act_audit.audit(index)}
    moved_items = defaultdict(set)
    for fam, (header, lines) in ledger.items():
        changed = False
        for i, line in enumerate(lines[1:], start=1):
            row = parse(header, line)
            if not row:
                continue
            for mv in moves:
                sel = next((sel for sel in mv["rows"] if selects(sel, fam, row)), None)
                if sel is not None:
                    if mv.get("audit"):
                        if (fam, row["item"]) not in audited:
                            continue
                        row = repace(row, mv, levels, audited[(fam, row["item"])])
                    else:
                        row = repace(row, mv, levels)
                    row.update(sel.get("set", {}))  # a selector's "set" rewrites columns its moved rows outgrew
                    if f"paced: {mv['id']}" not in row.get("notes", ""):
                        row["notes"] = (row["notes"] + "; " if row.get("notes") else "") + f"paced: {mv['id']}"
                    # a CRLF ledger (the folded generators write some) keeps its line ending (#2512)
                    lines[i], changed = unparse(header, row) + ("\r" if line.endswith("\r") else ""), True
                    break
            for mv in moves:  # rows already at the move's act and tagged count as moved (for keys)
                if (mv.get("audit") or row.get("act") == str(mv["to"])) and f"paced: {mv['id']}" in row.get("notes", ""):
                    moved_items[mv["id"]].add(row["item"])
        if changed:
            out[os.path.join(LEDGER, fam + ".csv")] = "\n".join(lines)
    ring_text = ring_holds(moves, moved_items)
    if ring_text is not None:
        out[RING_FILE] = ring_text
    pool = all_recipes(index) if index and any(m.get("recipe_edits") for m in moves) else {}
    for mv in moves:
        if pool:
            out.update(recipe_edits(mv, pool))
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
        if keys and keys.get("from_rows") and not index:  # its recipes come from the index: left as committed (#1294)
            summary.append((mv["id"], mv.get("to", "own"), len(moved_items[mv["id"]]), "(needs --index)"))
        elif keys:
            recipes = set(keys.get("recipes", []))
            if keys.get("from_rows"):
                kinds = set(GRID) | set(keys.get("machines", []))
                for item in moved_items[mv["id"]]:
                    recipes |= {rid for rid, t in makes.get(item, ()) if t in kinds}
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
            summary.append((mv["id"], mv.get("to", "own"), len(moved_items[mv["id"]]), len(recipes)))
        else:
            summary.append((mv["id"], mv.get("to", "own"), len(moved_items[mv["id"]]), 0))
    return out, summary


VERB_NOTE = re.compile(r"\bverb:\s*([^;:]+)")


def verb_key(r):
    """What one row adds as a thing to do (#2371): its "verb:" note when it has one, else its mod, kind and the last
    word of its id, so a family of more resources (Mystical Agriculture's 100-odd essences, seeds and crops; a wood's
    planks) counts once per act instead of once per row."""
    m = VERB_NOTE.search(r.get("notes", ""))
    if m:
        return ("verb", m.group(1).strip().lower())
    path = r.get("item", "").split(":")[-1]
    return (r.get("mod", ""), r.get("kind") or "item", path.rsplit("_", 1)[-1])


def report(include_all):
    levels = act_levels()
    per, fams, verbs = Counter(), defaultdict(Counter), defaultdict(set)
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
            verbs[int(r["act"])].add(verb_key(r))
    print("act  rows  verbs  levels  rows/level  verbs/level  shape   biggest families")
    print("(shape reads verbs per level: a family of more resources counts once; see verb_key)")
    for a in ACTS:
        span = (levels.get(a + 1, 100) - levels[a]) or 1
        nv = len(verbs[a])
        near = [len(verbs[b]) / ((levels.get(b + 1, 100) - levels[b]) or 1) for b in (a - 1, a + 1) if b in ACTS]
        mean = sum(near) / len(near)
        shape = "valley" if nv / span < 0.5 * mean else "crowd" if nv / span > 2 * mean else ""
        top = ", ".join(f"{f} {n}" for f, n in fams[a].most_common(3))
        print(f"{a:>3} {per[a]:>5} {nv:>6} {span:>7} {per[a] / span:>11.0f} {nv / span:>12.1f}  {shape:<7} {top}")


def main(argv):
    cmd = argv[1] if len(argv) > 1 else "report"
    index = argv[argv.index("--index") + 1] if "--index" in argv else None
    if cmd == "report":
        return report("--all" in argv)
    if cmd not in ("check", "apply"):
        sys.exit(__doc__)
    for _ in range(8):  # apply repeats: an audit move can hold back what is made from the rows it moved
        out, summary = plan(index)
        if cmd == "check" or not out:
            break
        for path, text in out.items():
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "w", encoding="utf-8", newline="").write(text)
            print(f"wrote {os.path.relpath(path, ROOT)}")
    for mid, to, rows, keys in summary:
        print(f"  {mid:<24} -> Act {to}: {rows} rows, {keys} soft keys")
    if cmd == "check":
        for path in sorted(out):
            print(f"stale: {os.path.relpath(path, ROOT)}")
        # no row ledgered before its materials' act beyond the known list (#1652); needs the index
        early = act_audit.check_early(index) if index else 0
        return 1 if out or early else 0
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
