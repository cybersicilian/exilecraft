#!/usr/bin/env python3
"""Write the progression graph that LAWS.curve speaks about: curve/graph.curve.

Ian, 2026-12-11: "set up curve laws as well to make sure progression is all functional". The laws (LAWS.curve, at the
repository root) are stated over plain facts, and this script only gathers the facts; Curve does the reasoning
(curve/progression.curve) and `curve PROOF.curve` is the gate. The facts are:

* seeds: every item, block and tag the ledger gives an act (docs/progression/ledger/*.csv; a tag takes its earliest
  member). A seed is available from its act on.
* uses: what each GTNH-style recipe consumes, at its act (tools/progression/gtnh.json: the part rewrites and the new
  recipes; the lab's industrial chemistry). The act is the result's ledger act, else the one gtnh.json declares, else
  the lab ring.
* roads: every live recipe that makes something a use needs and the ledger leaves unplaced, or makes one of the parts,
  with the station it runs on (a press, a saw, the rolling mill, a deployer; the lab's retort) and whether it is a
  machine road (it can run unattended) or a hand one. A road makes its result and every tag the result is in.
* parts: plates, rods, wire, screws and the tier parts (precision mechanism, electron tube, capacitor).

Every id becomes a number; the table of names is printed in comments beside the data, so a failed law can be read back.
`--explain` runs the same checks in Python and names what fails, since the gate only says that a law fails.

Usage: python3 tools/progression/curve_graph.py [--index DIR] [--explain]
"""
import argparse, glob, json, os, re, sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from repo_paths import CONTENT_INDEX, REPO  # noqa: E402
import build, recipe_rules  # noqa: E402
import curve_ladders  # noqa: E402

OUT = os.path.join(REPO, "curve/graph.curve")
LAB = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/workshop_recipes/lab/industrial_chemistry.json")
PARTS = re.compile(r"^#c:(plates|rods|wires)/|^#c:screws$|^(create:precision_mechanism|create:electron_tube|createaddition:capacitor)$")
OUTK = ("result", "results", "output", "outputs")
# recipe type -> (stations, machine?)
STATIONS = {
    "create:pressing": (["create:mechanical_press"], True),
    "create:compacting": (["create:mechanical_press", "create:basin"], True),
    "create:mixing": (["create:mechanical_mixer", "create:basin"], True),
    "create:cutting": (["create:mechanical_saw"], True),
    "create:milling": (["create:millstone"], True),
    "create:crushing": (["create:crushing_wheel"], True),
    "create:sequenced_assembly": (["create:deployer", "create:mechanical_press"], True),
    "create:deploying": (["create:deployer"], True),
    "create:filling": (["create:spout"], True),
    "createaddition:rolling": (["createaddition:rolling_mill"], True),
    "tconstruct:casting_table": (["tconstruct:smeltery_controller"], True),
    "tconstruct:casting_basin": (["tconstruct:smeltery_controller"], True),
    "minecraft:crafting_shaped": ([], False),
    "minecraft:crafting_shapeless": ([], False),
    "exile_core:shaped": ([], False),
    "minecraft:stonecutting": ([], False),
}
# a tech mod's own recipe types run in its machines (stations not placed yet, so they count from Act 0)
MACHINE_MODS = {"oritech", "immersiveengineering", "tfmg", "createaddition", "satiscraftory", "minetorio", "ae2",
                "createdieselgenerators", "alloyed", "celestech", "nuclearscience"}
LAB_NEEDS = {"retort": "exile_core:retort", "cupel": "exile_core:cupel_hearth"}


def ids_in(x, keys=("item", "tag", "id")):
    """Every ingredient id in a recipe fragment, tags with '#'."""
    out = []
    if isinstance(x, dict):
        if "tag" in x and isinstance(x["tag"], str):
            out.append("#" + x["tag"])
        elif isinstance(x.get("item"), str):
            out.append(x["item"])
        for k, v in x.items():
            if k not in ("tag", "item", "id", "type", "neoforge:conditions", "fluid") or isinstance(v, (dict, list)):
                if k not in OUTK and k != "neoforge:conditions":
                    out += ids_in(v)
    elif isinstance(x, list):
        for v in x:
            out += ids_in(v)
    return out


def needs_of(r, extra=()):
    """What a recipe consumes plus its stations, less its results and its half-built transitional item."""
    trans = (r.get("transitional_item") or {}).get("id")
    got = ids_in({k: v for k, v in r.items() if k not in OUTK and k != "transitional_item"})
    return sorted(set(got + list(extra)) - set(results(r)) - {trans})


def results(r):
    out = []
    for k in OUTK:
        v = r.get(k)
        for e in v if isinstance(v, list) else [v]:
            if isinstance(e, dict) and isinstance(e.get("id") or e.get("item"), str):
                out.append(e.get("id") or e.get("item"))
            elif isinstance(e, str):
                out.append(e)
    return out


def load_recipes(idx_dir):
    recs = {}
    def walk(d):
        recs.update(d.get("recipes") or {})
        for s in (d.get("jarjar") or {}).values():
            walk(s)
    for f in glob.glob(os.path.join(idx_dir, "*.json")):
        try:
            walk(json.load(open(f)))
        except (OSError, ValueError):
            pass
    for pat in ("datapacks/*/data", "mods/*/src/main/resources/data"):
        for root in glob.glob(os.path.join(REPO, pat)):
            for p in glob.glob(os.path.join(root, "*/recipe/**/*.json"), recursive=True):
                rel = os.path.relpath(p, root).split(os.sep)
                try:
                    o = json.load(open(p))
                except ValueError:
                    continue
                rid = rel[0] + ":" + "/".join(rel[2:])[:-5]
                if any(isinstance(c, dict) and c.get("type") == "neoforge:false" for c in o.get("neoforge:conditions", [])):
                    recs.pop(rid, None)
                else:
                    recs[rid] = o
    recipe_rules.load().drop(recs)
    return {k: v for k, v in recs.items() if isinstance(v, dict)}


def gather(idx_dir):
    idx = build.load_index(idx_dir)
    rows, _ = build.read_rows()
    seed = {}
    for r in rows:
        a = r.get("act", "")
        if not a.isdigit() or r.get("change") in ("cut", "merge", "hide"):
            continue
        for x in build.expand(r["item"], idx):
            seed[x] = min(seed.get(x, 99), int(a))
    tags = defaultdict(set, {k: set(v) for k, v in (idx["tags"] if idx else {}).items()})
    for pat in ("datapacks/*/data", "mods/*/src/main/resources/data"):  # our tag files, newer than the index
        for root in glob.glob(os.path.join(REPO, pat)):
            for p in glob.glob(os.path.join(root, "*/tags/item/**/*.json"), recursive=True):
                rel = os.path.relpath(p, root).split(os.sep)
                try:
                    o = json.load(open(p))
                except ValueError:
                    continue
                key = rel[0] + ":item/" + "/".join(rel[3:])[:-5]
                vals = {v if isinstance(v, str) else v.get("id") for v in o.get("values", [])}
                tags[key] = vals if o.get("replace") else tags[key] | vals
    member_of = defaultdict(set)
    def members(t, seen=None):
        seen = seen if seen is not None else set()
        ns, p = t.split(":", 1)
        out = set()
        for v in tags.get(f"{ns}:item/{p}", ()):
            if v.startswith("#"):
                if v[1:] not in seen:
                    seen.add(v[1:]); out |= members(v[1:], seen)
            else:
                out.add(v)
        return out

    recs = load_recipes(idx_dir)
    conf = json.load(open(os.path.join(HERE, "gtnh.json")))
    uses = []  # (name, act, needs)
    for rid, spec in conf["parts"].items():
        r = recs.get(rid)
        if r:
            res = results(r)
            act = seed.get(res[0], spec["act"]) if res else spec["act"]
            uses.append((rid, max(act, spec["act"]), needs_of(r)))
    for rid, r in conf.get("recipes", {}).items():
        r = recs.get("exile_core:gtnh/" + rid, r)
        typ = r.get("type")
        res = results(r)
        st = STATIONS.get(typ, ([], False))[0]
        act = conf["recipes"][rid].get("_act", seed.get(res[0], 0) if res else 0)
        uses.append(("exile_core:gtnh/" + rid, act, needs_of(r, st)))
    lab = {k: v for k, v in json.load(open(LAB)).items() if isinstance(v, dict)}
    roads = []  # (name, out, machine, needs)
    for rid, r in lab.items():
        needs = ["#" + g["tag"] if "tag" in g else g["item"] for g in r["ingredients"]]
        needs += [LAB_NEEDS[n] for n in r.get("needs", []) if n in LAB_NEEDS]
        act = max(seed.get(r["result"]["item"], 0), r.get("ring", 0)) if r["result"]["item"] in seed else r.get("ring", 0)
        uses.append((rid, act, sorted(set(needs) - {"minecraft:bucket"})))
        for o in [r["result"]] + r.get("byproducts", []):
            roads.append((rid, o["item"], False, sorted(set(needs))))

    wanted = {n for _, _, ns in uses for n in ns}
    parts = sorted(n for n in wanted if PARTS.search(n))
    tag_of = {n: members(n[1:]) for n in wanted if n.startswith("#")}
    for t, ms in tag_of.items():
        for m in ms:
            member_of[m].add(t)
        acts = [seed[m] for m in ms if m in seed]
        if acts and t not in seed:
            seed[t] = min(acts)
    # roads: recipes that make a part (any act) or an unplaced need, then one more ring of unplaced inputs
    frontier = {n for n in wanted if n not in seed} | set(parts)
    for _ in range(3):
        targets = set()
        for n in frontier:
            targets |= tag_of.get(n, set()) | ({n} if not n.startswith("#") else set())
            if n.startswith("#") and n not in tag_of:
                tag_of[n] = members(n[1:])
                for m in tag_of[n]:
                    member_of[m].add(n)
                targets |= tag_of[n]
        nxt = set()
        for rid, r in recs.items():
            typ = r.get("type")
            if typ not in STATIONS and (not isinstance(typ, str) or typ.split(":")[0] not in MACHINE_MODS):
                continue
            res = [x for x in results(r) if x in targets]
            cast = (r.get("result") or {}).get("tag") if isinstance(r.get("result"), dict) else None
            if cast and "#" + cast in frontier | set(parts):  # Tinkers casts into a tag (#c:plates/iron)
                res.append("#" + cast)
            if not res:
                continue
            st, machine = STATIONS.get(typ, ([], True))
            needs = needs_of(r, st)
            for x in res:
                for o in [x] + sorted(member_of.get(x, ())):
                    roads.append((rid, o, machine, needs))
            nxt |= {n for n in needs if n not in seed}
        frontier = nxt - wanted
        wanted |= nxt
    roads = sorted(set((a, b, c, tuple(d)) for a, b, c, d in roads))
    return seed, uses, roads, parts, (recs, lab, members)


def certify(seed, roads, names):
    """Search: when each node is first in hand, and how (its seed, or the road index that makes it), in rank order."""
    cert, rank = {}, 0
    for a in range(11):
        for n in names:
            if n not in cert and seed.get(n, 99) <= a:
                cert[n] = (a, rank, None); rank += 1
        grew = True
        while grew:
            grew = False
            for k, (_, o, _, ns) in enumerate(roads):
                if o not in cert and all(n in cert for n in ns):
                    cert[o] = (a, rank, k); rank += 1; grew = True
    mcert = {}
    for k, (_, o, m, ns) in enumerate(roads):
        if m and all(n in cert for n in ns):
            a = max([cert[n][0] for n in ns] + [0])
            if a < mcert.get(o, (99,))[0]:
                mcert[o] = (a, k)
    return cert, mcert


def emit(seed, uses, roads, parts, ladders):
    names = sorted({n for _, _, ns in uses for n in ns} | {o for _, o, _, _ in roads}
                   | {n for *_, ns in roads for n in ns} | set(parts))
    assert len(names) < 4096 and len(roads) < 4096, "ids pass 12 bits: raise depth() in curve/progression.curve"
    num = {n: i for i, n in enumerate(names)}
    cert, mcert = certify(seed, roads, names)
    L = ["# Generated by tools/progression/curve_graph.py from the ledger, gtnh.json, the lab's industrial chemistry",
         "# and the live recipes. Do not edit: rerun the script. Ids are numbers; the table below names them.", "",
         "import Base", "import ./progression.curve as P", ""]
    L += [f"# {num[n]:4d} {n}" + (f"  (Act {seed[n]})" if n in seed else "") for n in names]
    lst = lambda xs: "[" + ", ".join(str(num[x]) for x in xs) + "]"
    L += ["", "def seeds() -> +List<P.Seed>:", "  [" + ", ".join(f"P.Seed{{{num[n]}, {seed[n]}}}" for n in names if n in seed) + "]", ""]
    L += ["def uses() -> +List<P.Use>:", "  [" + ",\n   ".join(f"P.Use{{{a}, {lst(ns)}}}" for n, a, ns in uses) + "]", ""]
    L += ["def roads() -> +List<P.Road>:", "  [" + ",\n   ".join(
        f"P.Road{{{num[o]}, {'True' if m else 'False'}{{}}, {lst(ns)}}}" for _, o, m, ns in roads) + "]", ""]
    L += ["def parts() -> +List<U32>:", "  " + lst(parts), ""]
    how = lambda k: "P.Seeded{}" if k is None else f"P.ByRoad{{{k}}}"
    L += ["def certs() -> +List<P.Cert>:", "  [" + ",\n   ".join(
        f"P.Cert{{{num[n]}, {a}, {r}, {how(k)}}}" for n, (a, r, k) in sorted(cert.items(), key=lambda x: x[1][1])) + "]", ""]
    L += ["def mcerts() -> +List<P.MCert>:", "  [" + ",\n   ".join(
        f"P.MCert{{{num[n]}, {a}, {k}}}" for n, (a, k) in sorted(mcert.items())) + "]", ""]
    L += ["def ladders() -> +List<P.Ladder>:", "  [" + ",\n   ".join(
        "P.Ladder{[" + ", ".join(f"P.Rung{{{a}, {y}}}" for a, y in rungs) + "]}" for _, rungs in ladders) + "]", ""]
    L += ["# The ladders, in order: " + "; ".join(f"{n} {r}" for n, r in ladders)]
    L += ["# The uses, in order: " + "; ".join(n for n, _, _ in uses)]
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    open(OUT, "w").write("\n".join(L) + "\n")
    return cert, mcert


def explain(seed, uses, roads, parts, cert, mcert):
    """The laws, in Python, naming what fails (the gate only says that a law fails)."""
    bad = 0
    for name, a, ns in uses:
        miss = [n for n in ns if cert.get(n, (99,))[0] > a]
        if miss:
            bad += 1; print(f"inputs_ready: {name} (Act {a}) lacks {miss}")
        for p in [n for n in ns if n in parts and mcert.get(n, (99,))[0] > a]:
            bad += 1; print(f"parts_by_machine: {p} has no machine road by Act {a} (needed by {name})")
    print(f"{len(uses)} uses, {len(roads)} roads, {len(parts)} parts: {bad} problem(s)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", default=CONTENT_INDEX)
    ap.add_argument("--explain", action="store_true")
    a = ap.parse_args()
    seed, uses, roads, parts, (recs, lab, members) = gather(a.index)
    conf = json.load(open(os.path.join(HERE, "gtnh.json")))
    declared = {"exile_core:gtnh/" + k: v["_act"] for k, v in conf["recipes"].items() if "_act" in v}
    declared.update({k: v.get("ring", 0) for k, v in lab.items()})
    ladders = curve_ladders.ladders(conf.get("ladders", {}), recs, lab, members, seed, declared)
    cert, mcert = emit(seed, uses, roads, parts, ladders)
    print(f"curve/graph.curve: {len(uses)} uses, {len(roads)} roads, {len(parts)} parts, {len(seed)} seeds known")
    if a.explain:
        explain(seed, uses, roads, parts, cert, mcert)
        for n, rungs in ladders:
            ok = all(a1 <= a2 and y1 < y2 for (a1, y1), (a2, y2) in zip(rungs, rungs[1:]))
            print(("ok  " if ok else "FAIL") + f" yields_rise: {n}: " + ", ".join(f"Act {a} {y / 1000:g}" for a, y in rungs))


if __name__ == "__main__":
    main()
