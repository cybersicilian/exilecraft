"""Judge every room of the three capitals with Jev and refine the room templates from what it says.

Each round plans every capital (tools/capitals/plan.sh), describes every room by what is in it, and asks Jev, in one
request per room: which room this is (purpose, from its furnishings alone), how fully it is furnished for its purpose,
how well it fits its culture, whether it is too crowded to use, what one thing it most lacks, and which thing least
belongs. Code then changes each room template by majority over its rooms: add what it lacks, drop what does not
belong, thin what crowds. Items Jev added say so ("by": "jev rN"). Rounds stop when nothing changes; a holdout seed is
then judged once, unchanged, as the audit.

Every call is metered: tokens, cost and running cost go to tools/capitals/out/ledger.jsonl (raw) and
docs/capitals/jev-ledger-<pass>.csv, the round report to docs/capitals/jev-report-<pass>.md (the committed
docs/capitals/jev-ledger.csv is every pass's ledger joined, with a pass column).

Usage: TYPESAFE_API_KEY=... python3 tools/capitals/jev_rooms.py [--rounds 4] [--seed 2027] [--holdout 4049]
"""
from __future__ import annotations

import argparse
import collections
import csv
import json
import re
import statistics
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from typing import Any

sys.path.insert(0, str(Path(__file__).parent))
import jev  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness/exile"
STYLES = DATA / "capitals"
PALETTES = DATA / "decor_palettes"
OUT = ROOT / "tools/capitals/out"
DOCS = ROOT / "docs/capitals"

# Where a role goes when Jev asks for it, by what it is.
SPOT = {**{r: "floor" for r in ("rug", "runner", "bones")},
        **{r: "center" for r in ("table", "long_table", "desk", "anvil", "orrery", "pit", "map_table", "war_table", "chart_table")},
        **{r: "row" for r in ("bed", "cot", "bedroll", "coffin")},
        **{r: "wall_high" for r in ("banner", "lamp_wall", "sigil", "clock", "chain", "trophy")},
        **{r: "corner" for r in ("chest", "crate", "barrel", "sack", "store", "plant", "statue", "crystal", "skull", "hay", "basin",
                                 "pot", "instrument", "target", "bell", "brazier", "hearth", "safe", "keg", "lamp_table", "candle")},
        "lamp_hanging": "ceiling"}
SEATS = ("chair", "stool", "bench")
TOPS = ("books", "tableware")
SURFACES = ("table", "long_table", "desk", "counter", "nightstand", "chart_table")
NOTHING = "nothing"
# Refining knobs, set per pass in main(): add while furnished is under ADD_BELOW, up to ADDS_PER_ROUND roles of p >= ADD_MIN_P.
ADD_BELOW, ADDS_PER_ROUND, ADD_MIN_P, BY = 3.0, 1, 0.4, "jev"
NONE = "none"


NOUNS = {"lamp_table": "table lamp", "lamp_hanging": "hanging lamp", "lamp_wall": "wall lamp", "lamp_post": "lamp post",
         "flask_shelf": "shelf of flasks", "lens_bench": "lens-grinding bench", "runner": "runner carpet", "sigil": "sigil of the Hollow Star",
         "pit": "cooking pit", "fletching": "fletching table", "bars": "iron bars", "store": "storage barrel", "instrument": "musical instrument",
         "books": "pile of books", "hay": "hay bale", "trough": "water trough", "basin": "wash basin", "pot": "cooking pot", "stove": "oven",
         "hearth": "hearth fire", "chart_table": "star-chart table", "crystal": "crystal cluster", "lens": "great lens", "chain": "hanging chain"}


def words(role: str) -> str:
    return NOUNS.get(role, role.replace("_", " "))


# ---- planning ------------------------------------------------------------------------------------------------------

def plan(seed: int, scratch: Path) -> list[dict[str, Any]]:
    out = subprocess.run([str(ROOT / "tools/capitals/plan.sh"), str(seed)], capture_output=True, text=True, check=True,
                         env={**__import__("os").environ, "TMPDIR": str(scratch)})
    return json.loads(out.stdout)


def where(fit: dict[str, Any], area: list[int], air: int) -> str:
    x, y, z = fit["at"]
    if y >= air - 1 and air >= 3:
        return "hanging from the ceiling"
    if y >= 2:
        return "high on a wall"
    if y == 1:
        return "standing on other furniture"
    edge_x = x in (area[0], area[2])
    edge_z = z in (area[1], area[3])
    if edge_x and edge_z:
        return "in a corner"
    return "against a wall" if edge_x or edge_z else "out in the room"


def describe(city: dict[str, Any], building: dict[str, Any], room: dict[str, Any]) -> dict[str, Any]:
    """What Jev sees: the city, the building, the room's size and what is in it, never the room's intended purpose."""
    area, air = room["area"], room["air"]
    groups: dict[str, list[str]] = collections.defaultdict(list)
    for f in room["fits"]:
        if f.get("part") != "foot":
            groups[f["role"]].append(where(f, area, air))
    things = [f"{len(spots)} x {words(role)} ({collections.Counter(spots).most_common(1)[0][0]})" for role, spots in groups.items()]
    w, d = area[2] - area[0] + 1, area[3] - area[1] + 1
    storey = "ground floor" if room["floor"] == 0 else f"floor {room['floor']} above the ground"
    return {"city": {"culture": city["culture"], "brief": city["brief"]},
            "building": building["name"],
            "room": {"floor_size": f"{w} by {d} blocks ({w * d} floor cells)", "ceiling_height": f"{air} blocks", "storey": storey,
                     "doorways": len(room["doorways"]), "ladder": "a ladder in one corner" if "ladder" in room else "none"},
            "furnishings": things}


# ---- questions -----------------------------------------------------------------------------------------------------

FURNISHED = ["bare: nothing in it that serves the purpose",
             "sparse: one or two things for the purpose, the rest empty floor",
             "adequate: the essentials for the purpose and little else",
             "well furnished: the essentials plus the comforts and details a real room of this kind has",
             "lavish: everything such a room could hold, richly detailed"]
CULTURE = ["clashes: things this people would never keep in such a room",
           "off: mostly things that feel out of place for this people",
           "neutral: ordinary things that could belong to anyone",
           "fitting: clearly this people's room, in keeping with the brief",
           "unmistakable: nothing else could be this people's room"]


def questions(room: dict[str, Any], style: dict[str, Any], palette_roles: list[str], mistaken: str | None = None) -> dict[str, jev.Question]:
    purpose = style["rooms"][room["template"]]["purpose"]
    lacks = (f"This room is meant to be {purpose}, but it is being mistaken for {style['rooms'][mistaken]['purpose']}. "
             f"Which ONE addition would most make it read as the room it is meant to be, and not the other?") if mistaken else \
        f"This room is meant to be {purpose}. Which ONE addition would most make it read as that room and make it more complete?"
    present = sorted({f["role"] for f in room["fits"]})
    absent = [r for r in palette_roles if r not in present]
    return {
        "purpose": {"type": "choice",
                    "instructions": "Judging only by the room's `furnishings`, size and building, which kind of room is this?",
                    "criteria": {tid: t["purpose"] for tid, t in style["rooms"].items()}},
        "furnished": {"type": "score",
                      "instructions": f"This room is meant to be {purpose}. Given its `furnishings` and its floor size, how fully furnished is it for that purpose?",
                      "criteria": FURNISHED},
        "culture": {"type": "score",
                    "instructions": f"This room is meant to be {purpose}, built by the people described in `city.brief`. How well do its `furnishings` suit that people?",
                    "criteria": CULTURE},
        "crowded": {"type": "noul",
                    "instructions": "Counting only the furnishings that stand on the floor (not those hanging, high on a wall or standing on other furniture), "
                                    "is this room so crowded for its floor size that a person could not walk through it or use it?"},
        "missing": {"type": "choice",
                    "instructions": lacks,
                    "criteria": {**{r: f"add a {words(r)}" for r in absent}, NOTHING: "nothing: it already has what such a room needs"}},
        "extra": {"type": "choice",
                  "instructions": f"This room is meant to be {purpose}. Which ONE of its `furnishings` least belongs in such a room?",
                  "criteria": {**{r: f"the {words(r)}" for r in present}, NONE: "none: everything in it belongs"}},
    }


# ---- judging -------------------------------------------------------------------------------------------------------

def judge_all(cities: list[dict[str, Any]], styles: dict[str, dict[str, Any]], palettes: dict[str, list[str]],
              meter: jev.Meter, ledger: list[dict[str, Any]], tag: str, mistaken: dict[tuple[str, str], str]) -> list[dict[str, Any]]:
    jobs = []
    for city in cities:
        style = styles[city["style"]]
        for b in city["buildings"]:
            for r in b["rooms"]:
                jobs.append((city, b, r, style))

    def one(job: tuple) -> dict[str, Any]:
        city, b, r, style = job
        label = f"{tag}/{city['style']}/b{b['index']}r{r['index']}/{r['template']}"
        qs = questions(r, style, palettes[city["style"]], mistaken.get((city["style"], r["template"])))
        ans = jev.ask(describe(city, b, r), qs, meter, label)
        row = next(x for x in reversed(meter.log) if x["label"] == label)
        ledger.append({**row, "round": tag, "city": city["style"], "template": r["template"]})
        return {"city": city["style"], "template": r["template"], "building": b["kind"], "fits": len(r["fits"]),
                "purpose": ans["purpose"]["choice"], "purpose_p": ans["purpose"]["probabilities"].get(r["template"], 0.0),
                "furnished": ans["furnished"]["score"], "culture": ans["culture"]["score"], "crowded": ans["crowded"]["noul"],
                "missing": ans["missing"]["probabilities"], "extra": ans["extra"]["probabilities"]}

    with ThreadPoolExecutor(max_workers=8) as pool:
        return list(pool.map(one, jobs))


# ---- refining ------------------------------------------------------------------------------------------------------

class StyleFile:
    """Line-based editor for a capital style file, so its one-item-per-line layout survives edits."""

    def __init__(self, path: Path):
        self.path = path
        self.lines = path.read_text().split("\n")

    def _block(self, tid: str) -> tuple[int, int]:
        head = next(i for i, l in enumerate(self.lines) if l.lstrip().startswith(f'"{tid}": {{"purpose"'))
        end = head + 1
        while not self.lines[end].rstrip().endswith(("]},", "]}")):
            end += 1
        return head + 1, end

    def items(self, tid: str) -> list[dict[str, Any]]:
        a, b = self._block(tid)
        out = []
        for l in self.lines[a:b + 1]:
            s = l.strip()
            for tail in ("]},", "]}", ","):
                if s.endswith(tail):
                    s = s[: -len(tail)]
                    break
            out.append(json.loads(s))
        return out

    def _head(self, tid: str) -> int:
        return self._block(tid)[0] - 1

    def never(self, tid: str) -> list[str]:
        """Roles Jev took back from this room for making it read as another; never added again."""
        m = re.search(r'"jev_never": (\[[^\]]*\])', self.lines[self._head(tid)])
        return json.loads(m.group(1)) if m else []

    def ban(self, tid: str, role: str) -> None:
        i = self._head(tid)
        banned = sorted(set(self.never(tid)) | {role})
        line = re.sub(r'"jev_never": \[[^\]]*\], ', "", self.lines[i])
        self.lines[i] = line.replace('"items": [', f'"jev_never": {json.dumps(banned)}, "items": [')

    def set_items(self, tid: str, items: list[dict[str, Any]]) -> None:
        a, b = self._block(tid)
        closing = "]}," if self.lines[b].rstrip().endswith("]},") else "]}"
        body = [f"      {json.dumps(it)}," for it in items]
        body[-1] = body[-1][:-1] + closing
        self.lines[a:b + 1] = body

    def save(self) -> None:
        self.path.write_text("\n".join(self.lines))


def spot_for(role: str, items: list[dict[str, Any]]) -> dict[str, Any]:
    roles = [i["role"] for i in items]
    if role in SEATS:
        near = next((r for r in ("table", "long_table", "desk") if r in roles), None)
        return {"role": role, "at": "around", "near": near, "n": 2} if near else {"role": role, "at": "wall", "n": 2}
    if role in TOPS or role in ("candle", "lamp_table"):
        near = next((r for r in SURFACES if r in roles), None)
        if near:
            return {"role": role, "at": "on_table", "near": near, "n": 1}
    return {"role": role, "at": SPOT.get(role, "wall"), "n": 1}


def refine(verdicts: list[dict[str, Any]], files: dict[str, StyleFile], rnd: int,
           mistaken: dict[tuple[str, str], str]) -> list[str]:
    """One change set from a round's verdicts. Fills `mistaken` with the rooms read as another, for the next round."""
    mistaken.clear()
    by_t: dict[tuple[str, str], list[dict[str, Any]]] = collections.defaultdict(list)
    for v in verdicts:
        by_t[(v["city"], v["template"])].append(v)
    changes = []
    for (city, tid), vs in sorted(by_t.items()):
        sf = files[city]
        items = sf.items(tid)
        roles = [i["role"] for i in items]
        focal = next((i["role"] for i in items if i["at"] == "focal"), None)
        furnished = statistics.mean(v["furnished"] for v in vs)
        crowded = statistics.mean(v["crowded"] for v in vs)
        miss = mean_probs([v["missing"] for v in vs])
        extra = mean_probs([v["extra"] for v in vs])
        changed = False
        if crowded >= 0.6:
            big = max((i for i in items if i["at"] != "focal" and i.get("at") not in ("ceiling", "wall_high")),
                      key=lambda i: i.get("max", i.get("n", 1)), default=None)
            if big is not None:
                if "per" in big:
                    big["per"] = round(big["per"] * 1.5)
                big["n"] = max(1, round(big.get("n", 1) * 2 / 3))
                if "max" in big:
                    big["max"] = max(1, round(big["max"] * 2 / 3))
                big["by"] = f"{BY} r{rnd}"
                changes.append(f"{city}/{tid}: thinned {big['role']} (crowded {crowded:.2f})")
                changed = True
        # A room read as another kind because of something Jev added: take the latest such addition back.
        read = sum(v["purpose"] == tid for v in vs) / len(vs)
        other = collections.Counter(v["purpose"] for v in vs if v["purpose"] != tid).most_common(1)
        never = set(sf.never(tid))
        if read < 0.5 and other:
            theirs = {i["role"] for i in sf.items(other[0][0])}
            blamed = [i for i in items if str(i.get("by", "")).startswith("jev") and i["role"] in theirs]
            for i in blamed:
                items.remove(i)
                sf.ban(tid, i["role"])
                never.add(i["role"])
                changes.append(f"{city}/{tid}: took back {i['role']} for good (read as {other[0][0]} in {1 - read:.0%})")
                changed = True
            if not blamed:
                mistaken[(city, tid)] = other[0][0]
        cut, cut_p = top(extra, exclude={NONE, focal})
        own = [i for i in items if i["role"] == cut and i["at"] != "focal"]
        if cut and cut_p >= 0.6 and own and not any(str(i.get("by", "")).startswith("jev") for i in own):
            items = [i for i in items if i not in own]
            changes.append(f"{city}/{tid}: cut {cut} (p {cut_p:.2f})")
            changed = True
        # Up to two additions while the room is short of well furnished, each Jev's pick over "nothing".
        if furnished < ADD_BELOW or (read < 0.5 and not changed):
            picks = sorted(((r, p) for r, p in miss.items() if r != NOTHING and r not in roles and r not in never), key=lambda rp: -rp[1])
            for add, add_p in picks[:ADDS_PER_ROUND]:
                if add_p >= ADD_MIN_P and add_p > miss.get(NOTHING, 0):
                    items.append({**spot_for(add, items), "by": f"{BY} r{rnd}"})
                    roles.append(add)
                    changes.append(f"{city}/{tid}: added {add} (p {add_p:.2f}, furnished {furnished:.2f})")
                    changed = True
        if changed:
            sf.set_items(tid, items)
    for sf in files.values():
        sf.save()
    return changes


def mean_probs(dists: list[dict[str, float]]) -> dict[str, float]:
    acc: dict[str, float] = collections.defaultdict(float)
    for d in dists:
        for k, p in d.items():
            acc[k] += p / len(dists)
    return acc


def top(probs: dict[str, float], exclude: set) -> tuple[str | None, float]:
    best = max(((k, p) for k, p in probs.items() if k not in exclude), key=lambda kp: kp[1], default=(None, 0.0))
    return best


# ---- reporting -----------------------------------------------------------------------------------------------------

def summary(verdicts: list[dict[str, Any]]) -> dict[str, Any]:
    by_t = collections.defaultdict(list)
    for v in verdicts:
        by_t[(v["city"], v["template"])].append(v)
    rows = []
    for (city, tid), vs in sorted(by_t.items()):
        rows.append({"city": city, "template": tid, "rooms": len(vs),
                     "read_as_meant": sum(v["purpose"] == tid for v in vs) / len(vs),
                     "confused_with": collections.Counter(v["purpose"] for v in vs if v["purpose"] != tid).most_common(1),
                     "furnished": statistics.mean(v["furnished"] for v in vs), "culture": statistics.mean(v["culture"] for v in vs),
                     "crowded": statistics.mean(v["crowded"] for v in vs)})
    return {"rooms": len(verdicts), "read_as_meant": statistics.mean(v["purpose"] == v["template"] for v in verdicts),
            "furnished": statistics.mean(v["furnished"] for v in verdicts), "culture": statistics.mean(v["culture"] for v in verdicts),
            "crowded": statistics.mean(v["crowded"] > 0.5 for v in verdicts), "templates": rows}


def report(rounds: list[dict[str, Any]], meter: jev.Meter, prior_usd: float, name: str) -> str:
    out = [f"# Capitals: the Jev room pass ({name})", "",
           f"Generated by `tools/capitals/jev_rooms.py`; every call is in `jev-ledger-{name}.csv` with its tokens, cost and running cost.",
           f"Jev ({jev.MODEL}) is priced at ${jev.PRICE_PER_MTOK} per million input tokens; output tokens are free.", "",
           "| Round | Seed | Rooms | Read as meant | Furnished (0-4) | Culture (0-4) | Crowded | Calls | Input tokens | Round cost | Running cost | Changes |",
           "|---|---|---|---|---|---|---|---|---|---|---|---|"]
    for r in rounds:
        s = r["summary"]
        out.append(f"| {r['tag']} | {r['seed']} | {s['rooms']} | {s['read_as_meant']:.0%} | {s['furnished']:.2f} | {s['culture']:.2f} | "
                   f"{s['crowded']:.0%} | {r['calls']} | {r['tokens']:,} | {jev.usd(r['cost'])} | {jev.usd(r['running'] + prior_usd)} | {len(r['changes'])} |")
    out += ["", f"Total: {meter.calls} calls, {meter.input_tokens:,} input tokens, {jev.usd(meter.cost + prior_usd)} "
            f"(the running cost includes {jev.usd(prior_usd)} spent before this pass).", ""]
    for r in rounds:
        if r["changes"]:
            out += [f"## Changes after {r['tag']}", ""] + [f"- {c}" for c in r["changes"]] + [""]
    last = rounds[-1]["summary"]
    out += [f"## Every template, {rounds[-1]['tag']}", "",
            "| City | Room | Rooms | Read as meant | Most confused with | Furnished | Culture | Crowded |", "|---|---|---|---|---|---|---|---|"]
    for t in last["templates"]:
        conf = t["confused_with"][0][0] if t["confused_with"] else ""
        out.append(f"| {t['city']} | {t['template']} | {t['rooms']} | {t['read_as_meant']:.0%} | {conf} | {t['furnished']:.2f} | "
                   f"{t['culture']:.2f} | {t['crowded']:.2f} |")
    return "\n".join(out) + "\n"


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--rounds", type=int, default=4)
    ap.add_argument("--seed", type=int, default=2027)
    ap.add_argument("--holdout", type=int, default=4049)
    ap.add_argument("--prior-tokens", type=int, default=3464, help="tokens spent before this run (key spike, shape probe, earlier passes)")
    ap.add_argument("--name", default="pass1", help="names this pass's ledger and report files")
    ap.add_argument("--rich", action="store_true", help="the furnishing pass: two additions a round, while under 'well furnished'")
    a = ap.parse_args()
    global ADD_BELOW, ADDS_PER_ROUND, ADD_MIN_P, BY
    if a.rich:
        ADD_BELOW, ADDS_PER_ROUND, ADD_MIN_P, BY = 3.0, 2, 0.25, f"jev {a.name}"
    OUT.mkdir(parents=True, exist_ok=True)
    DOCS.mkdir(parents=True, exist_ok=True)
    scratch = OUT / "classes"
    scratch.mkdir(exist_ok=True)
    meter, ledger, rounds = jev.Meter(), [], []
    mistaken: dict[tuple[str, str], str] = {}
    prior_usd = a.prior_tokens * jev.PRICE_PER_TOKEN
    palettes = {p.stem.replace("capital_", ""): sorted(json.loads(p.read_text())["roles"]) for p in PALETTES.glob("capital_*.json")}

    def run(tag: str, seed: int) -> list[dict[str, Any]]:
        styles = {p.stem: json.loads(p.read_text()) for p in STYLES.glob("*.json")}
        calls, tokens, cost = meter.calls, meter.input_tokens, meter.cost
        verdicts = judge_all(plan(seed, scratch), styles, palettes, meter, ledger, tag, mistaken)
        r = {"tag": tag, "seed": seed, "summary": summary(verdicts), "calls": meter.calls - calls, "tokens": meter.input_tokens - tokens,
             "cost": meter.cost - cost, "running": meter.cost, "changes": []}
        rounds.append(r)
        s = r["summary"]
        print(f"{tag}: {s['rooms']} rooms, read as meant {s['read_as_meant']:.0%}, furnished {s['furnished']:.2f}, culture {s['culture']:.2f}, "
              f"crowded {s['crowded']:.0%}; {r['calls']} calls, {r['tokens']:,} tokens, {jev.usd(r['cost'])}, running {jev.usd(meter.cost + prior_usd)}",
              flush=True)
        (OUT / f"verdicts-{tag}.json").write_text(json.dumps(verdicts))
        return verdicts

    for n in range(1, a.rounds + 1):
        verdicts = run(f"{a.name}r{n}", a.seed)
        changes = refine(verdicts, {c: StyleFile(STYLES / f"{c}.json") for c in palettes}, n, mistaken)
        rounds[-1]["changes"] = changes
        print(f"  {len(changes)} changes", *[f"\n    {c}" for c in changes], flush=True)
        if not changes and not mistaken:
            break
    else:
        run(f"{a.name}r{a.rounds + 1}", a.seed)
    run(f"{a.name}-holdout", a.holdout)

    with open(OUT / f"ledger-{a.name}.jsonl", "w") as f:
        for row in ledger:
            f.write(json.dumps(row) + "\n")
    with open(DOCS / f"jev-ledger-{a.name}.csv", "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["call", "round", "city", "template", "input_tokens", "output_tokens", "cost_usd", "running_usd"])
        for row in sorted(ledger, key=lambda r: r["call"]):
            w.writerow([row["call"], row["round"], row["city"], row["template"], row["input_tokens"], row["output_tokens"],
                        f"{row['cost_usd']:.8f}", f"{row['running_usd'] + prior_usd:.8f}"])
    (DOCS / f"jev-report-{a.name}.md").write_text(report(rounds, meter, prior_usd, a.name))
    print(f"total {meter.calls} calls, {meter.input_tokens:,} input tokens, {jev.usd(meter.cost + prior_usd)}")


if __name__ == "__main__":
    main()
