#!/usr/bin/env python3
"""Checks that species, backgrounds (classes), origins (the sheet's Background page), boons and flaws agree with each other and with the code (docs/characters.md).

Run from anywhere: python3 tools/skills/check_traits.py. Prints what is wrong and exits 1, or says what it checked.
"""

import json
import re
import sys
from collections import Counter
from pathlib import Path

from check_pool import active_feats
from player_text import NOT_FOR_PLAYERS

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main"
DATA = CORE / "resources/data/exile_core/exile"
# Backgrounds whose boons are drawn when the character is made.
DRAWS = {"unremembered"}


def load(path):
    return json.loads((DATA / path).read_text(encoding="utf-8"))


def verbs(entry):
    return (entry.get("effects") or entry).get("verbs", [])


TAG = re.compile(r"[a-z0-9_]+")


def gate_tags(line):
    """The tags a TagGate line names ("mage|zealot !notorious"), or None when it is malformed (rules TagGate.parse)."""
    out = []
    for term in line.split():
        for t in (term[1:] if term.startswith("!") else term).split("|"):
            if not TAG.fullmatch(t):
                return None
            out.append(t)
    return out


def dialogue_tags(need, species, backgrounds, feats, flaws, origins):
    """Dialogue tags (docs/characters.md § Dialogue tags) and the townsfolk lines keyed off them."""
    tags = {}
    for t in load("characters/dialogue_tags.json")["tags"]:
        need(TAG.fullmatch(t["id"]) and t["id"] not in tags, f"dialogue tag {t['id']}: bad or repeated id")
        need(t.get("name"), f"dialogue tag {t['id']}: no name")
        tags[t["id"]] = t
    known = {"species": set(species), "group": {b["group"] for b in backgrounds.values()},
             "background": set(backgrounds), "origin": set(origins), "boon": set(feats), "flaw": set(flaws)}
    for tid, t in tags.items():
        need(any(t.get(k) for k in known), f"dialogue tag {tid}: nothing gives it")
        for k, ids in known.items():
            need(set(t.get(k, [])) <= ids, f"dialogue tag {tid}: unknown {k} {sorted(set(t.get(k, [])) - ids)}")
    for kind, table in (("species", species), ("background", backgrounds), ("origin", origins)):
        for eid in table:
            need(any(eid in t.get(kind, []) for t in tags.values()), f"{kind} {eid}: no dialogue tag")

    talk = json.loads((ROOT / "mods/exile-commons/src/main/resources/data/exile_commons/exile/talk/tagged.json").read_text("utf-8"))
    lang = json.loads((ROOT / "mods/exile-commons/src/main/resources/assets/exile_commons/lang/en_us.json").read_text("utf-8"))
    lines = (ROOT / "mods/exile-commons/src/main/java/com/cybersicilian/exile_commons/town/TopicLines.java").read_text("utf-8")
    trades = set(re.findall(r'"([a-z_]+)"', lines[lines.index("TRADES"):]))
    for kind in ("greet", "asks"):
        for e in talk.get(kind, []):
            what = f"tagged {kind} {e.get('id') or e['if']}"
            named = gate_tags(e.get("if", ""))
            need(named is not None and set(named) <= set(tags), f"{what}: unknown tag in {e.get('if')!r}")
            need(set(e.get("who", [])) <= trades, f"{what}: unknown trade {sorted(set(e.get('who', [])) - trades)}")
            for k in ("line", "label"):
                need(k not in e or e[k] in lang, f"{what}: no lang line {e.get(k)}")

    for tree in sorted(ROOT.glob("mods/*/src/main/resources/data/*/exile/dialogue/*.json")):
        facts = re.findall(r'"tag:([^"]*)"', tree.read_text("utf-8"))
        for f in facts:
            named = gate_tags(f)
            need(named is not None and set(named) <= set(tags), f"dialogue {tree.name}: unknown tag in 'tag:{f}'")
    return tags


def trait_groups(need, feats, flaws):
    """The Traits page's groups: every boon and every flaw that acts in exactly one, each group with a lang line."""
    lang = json.loads((CORE / "resources/assets/exile_core/lang/en_us.json").read_text(encoding="utf-8"))
    seen = Counter()
    for g in load("characters/trait_groups.json")["trait_groups"]:
        need(f"exile_core.creation.trait_group.{g['id']}" in lang, f"trait group {g['id']}: no lang line")
        need(set(g.get("boons", [])) <= set(feats), f"trait group {g['id']}: unknown boon {sorted(set(g.get('boons', [])) - set(feats))}")
        need(set(g.get("flaws", [])) <= set(flaws), f"trait group {g['id']}: unknown flaw {sorted(set(g.get('flaws', [])) - set(flaws))}")
        seen.update(g.get("boons", []) + g.get("flaws", []))
    shown = set(feats) | {fid for fid, f in flaws.items() if f.get("effects")}
    sprites = CORE / "resources/assets/exile_core/textures/gui/sprites"
    for fid in sorted(shown):
        kind = "perk" if fid in feats else "flaw"
        need((sprites / kind / f"{fid}.png").is_file(), f"{fid}: missing {kind} sprite")
    need(not shown - set(seen), f"in no trait group: {sorted(shown - set(seen))}")
    need(all(n == 1 for n in seen.values()), f"in two trait groups: {sorted(k for k, n in seen.items() if n > 1)}")


def class_prices(need, species, backgrounds, feats, flaws):
    """Classes pay for their own boons, including on bodies immune to their usual flaw."""
    data = load("characters/trait_groups.json")
    points = data.get("trait_points", {})
    replacements = data.get("class_substitutes", {})
    for key, price in points.items():
        need(key in feats or key in flaws, f"unknown priced trait {key}")
        need(type(price) is int and price in (1, 2), f"invalid price for {key}")
    need(not (set(feats) & set(flaws)), "shared boon and flaw id")
    for key, alt in replacements.items():
        need(key in flaws and alt in flaws and points.get(key, 1) == points.get(alt, 1),
             f"invalid substitute {key} -> {alt}")
    for bid, old in data.get("legacy_class_flaws", {}).items():
        need(bid in backgrounds and old in flaws, f"unknown legacy class or flaw {bid} -> {old}")
    for bid, b in backgrounds.items():
        cost = 2 if bid in DRAWS else points.get(b.get("boon"), 1)
        for sid in species:
            fid = b["flaw"]
            if sid in flaws.get(fid, {}).get("spares", []):
                fid = replacements.get(fid, fid)
            need(fid in flaws and sid not in flaws[fid].get("spares", []), f"{sid}/{bid} skips {fid}")
            need(points.get(fid, 1) == cost, f"{sid}/{bid} pays the wrong price for its boon")


def playtest_coverage(need, tables):
    """A named trial per selectable ID. Coverage does not establish that the trial passes."""
    sections = {}
    group = ""
    for line in (ROOT / "docs/creation-playtests.md").read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            group = line[3:]
        row = re.fullmatch(r"\| ([^|]+) \| `([a-z0-9_]+)` \| (.+) \|", line)
        if row:
            name, key, trial = row.groups()
            covered = sections.setdefault(group, {})
            need(key not in covered, f"{group}: duplicate trial for {key}")
            need(trial.strip(), f"{group}: empty trial for {key}")
            covered[key] = name
    need(set(sections) == set(tables), "creation playtests: check headings")
    for group, choices in tables.items():
        covered = sections.get(group, {})
        need(set(choices) == set(covered), f"{group}: update trials for {sorted(set(choices) ^ set(covered))}")
        for key, choice in choices.items():
            need(covered.get(key) == choice["name"], f"{group}: missing or outdated trial for {key}")


def trigger_rules(need, flaws, feats):
    """Validate references all the way from a loaded verb to a server action and cost."""
    base = CORE / "java/com/cybersicilian/exile_core/character"
    facts = (base / "FlawFacts.java").read_text()
    events = (base / "FlawEvents.java").read_text()
    terms = set(re.findall(r'"([a-z_]+)"', " ".join(re.findall(r"case ([^;]*?) ->", facts))))
    actions = set(re.findall(r"fire\(([A-Z]+),", events)) | {"READ"}
    costs = set(re.findall(r"case ([A-Z]+) ->", events))
    seen = set()
    for key, flaw in flaws.items():
        if "trigger" not in flaw:
            continue
        rule = flaw["trigger"]
        gate = rule["when"]
        action, cost = rule["on"].upper(), rule["cost"].upper()
        need(verbs(flaw) == [key], f"{key}: trigger needs its own verb")
        need(action in actions and cost in costs, f"{key}: no action or consequence")
        need((action == "READ") == (cost == "STUDY"), f"{key}: invalid lesson")
        tags = gate_tags(gate)
        need(tags and set(tags) <= terms, f"{key}: unknown condition {gate}")
        # Different penalties for the same decision still produce duplicate choices.
        clauses = {(term.startswith("!"), tuple(sorted(term.lstrip("!").split("|")))) for term in gate.split()}
        signature = (action, frozenset(clauses))
        need(signature not in seen, f"{key}: duplicate trigger")
        seen.add(signature)
    ids = set(feats) | set(flaws)
    pairs = set()
    for a, others in load("characters/trait_groups.json").get("exclusions", {}).items():
        for b in others:
            pair = frozenset((a, b))
            need(len(pair) == 2 and pair <= ids and pair not in pairs, f"bad exclusion {a}/{b}")
            pairs.add(pair)
    need({"silver_tongue", "notorious"} not in pairs, "Silver Tongue and Notorious must cancel")
    for f in flaws.values():
        if f.get("family"):
            for g in flaws.values():
                if f != g and g.get("family") == f["family"]:
                    need({f["id"], g["id"]} in pairs, f"missing family exclusion for {f['id']}/{g['id']}")


def main():
    wrong = []

    def need(ok, what):
        if not ok:
            wrong.append(what)

    # Only the original class boons pair off with backgrounds. Every active non-knack is eligible for the draw.
    class_boons = {f["id"] for f in load("feats/feats.json")["feats"]}
    feats = {}
    for feat in active_feats(DATA):
        if not feat.get("knack"):
            fid = feat["id"]
            need(fid not in feats, f"duplicate boon: {fid}")
            feats[fid] = feat
    levers = load("characters/feats.json")["feats"]
    flaws = {f["id"]: f for f in load("characters/flaws.json")["flaws"]}
    species = {s["id"]: s for s in load("characters/species.json")["species"]}
    backgrounds = {b["id"]: b for b in load("backgrounds/landfall.json")["backgrounds"]}
    origins = {o["id"]: o for o in load("characters/origins.json")["origins"]}
    skills = {p.stem for p in (DATA / "skills").glob("*.json")}
    java = "\n".join(p.read_text(encoding="utf-8") for p in (CORE / "java").rglob("*.java"))

    for fid, f in feats.items():
        need(fid in levers or f'"{fid}"' in java, f"boon {fid}: nothing carries it out")
    need(set(levers) <= set(feats), f"levers for no feat in play: {sorted(set(levers) - set(feats))}")

    trigger_rules(need, flaws, feats)
    for fid, f in flaws.items():
        need(f.get("effects"), f"flaw {fid}: does nothing")
        need(set(f.get("spares", [])) <= set(species), f"flaw {fid}: spares an unknown species")
    for kind, table in (("boon", levers), ("flaw", flaws), ("species", species)):
        for eid, e in table.items():
            if kind == "flaw" and "trigger" in e:
                continue
            for v in verbs(e):
                need(f'"{v}"' in java, f"{kind} {eid}: verb {v} has no code")

    for sid, s in species.items():
        need(set(s["recommended"]) <= set(backgrounds), f"species {sid}: recommends an unknown background")
    for bid, b in backgrounds.items():
        need(set(b.get("head_start", [])) <= skills, f"background {bid}: unknown skill")
        need((bid in DRAWS) == (not b.get("boon")), f"background {bid}: boon")
        need(not b.get("boon") or b["boon"] in class_boons and b["boon"] in feats, f"background {bid}: unknown boon {b.get('boon')}")
        f = flaws.get(b["flaw"])
        need(f, f"background {bid}: unknown flaw {b['flaw']}")
        need(f and b["flaw_text"] == f"{f['name']}. {f['text']}", f"background {bid}: flaw_text isn't the flaw's")
    class_skills = {s for b in backgrounds.values() for s in b.get("head_start", [])}
    for oid, o in origins.items():
        need(len(o["head_start"]) == 2 and set(o["head_start"]) <= skills, f"origin {oid}: two known skills")
        need(not set(o["head_start"]) & class_skills, f"origin {oid}: a class already starts {sorted(set(o['head_start']) & class_skills)}")
        need(o.get("keepsake") and o.get("keepsake_text"), f"origin {oid}: no keepsake")
    owners = Counter(b["boon"] for b in backgrounds.values() if b.get("boon"))
    need(set(owners) == class_boons and max(owners.values()) == 1, f"boons and backgrounds don't pair off: "
         f"{sorted(class_boons - set(owners))} unowned, {sorted(k for k, n in owners.items() if n > 1)} shared")

    for kind, table, keys in (("boon", feats, ("text",)), ("flaw", flaws, ("text",)), ("background", backgrounds, ("kit_text",)),
                              ("species", species, ("text", "verb_text", "price_text")), ("origin", origins, ("text", "keepsake_text"))):
        for eid, e in table.items():
            for k in keys:
                need(not NOT_FOR_PLAYERS.search(e.get(k, "")), f"{kind} {eid}: a design note in {k}: {e.get(k)!r}")

    playtest_coverage(need, {"Boons": feats, "Flaws": flaws, "Species": species, "Classes": backgrounds})
    class_prices(need, species, backgrounds, feats, flaws)
    trait_groups(need, feats, flaws)
    tags = dialogue_tags(need, species, backgrounds, feats, flaws, origins)

    for w in wrong:
        print(w)
    if not wrong:
        print(f"{len(feats)} boons, {len(flaws)} flaws, {len(species)} species, {len(backgrounds)} backgrounds, "
              f"{len(origins)} origins and {len(tags)} dialogue tags agree.")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
