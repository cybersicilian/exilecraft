#!/usr/bin/env python3
"""Writes a Ponder scene for every skill that something in the world trains, into ponder/skills.json.

A skill is shown by the places it is worked: each process card that trains it (exile_processes, "skill") and each
how-to card scene that names one (scenes.json, "skill") sets its station down on the plate in turn, the hand holding
what goes in, and says the process's name and goal (a card scene says its title). The last beat says the skill's own
line of what trains it (data/*/exile/skills, "trained_by"). A skill that nothing placeable trains (most of the odd and
fight skills: radiation, allergies, bravery) has no scene, and is listed.

The station shown is the one the process's own scene shows first, in the state it shows it, so a skill scene and the
process scenes look alike. Scenes hang on those stations, so holding W on a kiln hatch also offers Pottery.

    gen_skill_ponder.py           write skills.json (then run gen_ponder.py for the schematics and lang)
    gen_skill_ponder.py --check   exit non-zero if skills.json is stale

Stdlib only.
"""
from __future__ import annotations

import argparse
import glob
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_ponder import all_lang, dump_scenes  # noqa: E402

ASSETS = ROOT / "mods" / "exile-core" / "src" / "main" / "resources" / "assets" / "exile_core"
SCENES = ASSETS / "ponder" / "scenes.json"
OUT = ASSETS / "ponder" / "skills.json"
DOC = ["Ponder scenes for the skills, WRITTEN by tools/diegetics/gen_skill_ponder.py from the process cards, the card",
       "scenes in scenes.json and the skill files: edit those or the generator, never this file. Same format as",
       "scenes.json, with a title and per-beat say lines in place of a process card."]


def station(scene: dict) -> tuple[str, str] | None:
    """The first block a scene shows on its own cell (not a box, not air), and its item (no properties)."""
    for beat in scene["beats"]:
        for entry in beat.get("show", []):
            if "at" in entry and not entry["id"].startswith("minecraft:air") and "water" not in entry["id"]:
                return entry["id"], entry["id"].split("[")[0]
    return None


def processes() -> dict[str, dict]:
    out = {}
    for path in glob.glob(str(ROOT / "mods" / "*" / "src" / "main" / "resources" / "assets" / "*" / "exile_processes" / "*.json")):
        out.update(json.load(open(path))["processes"])
    return out


def trainers(lang: dict) -> dict[str, list[tuple[str, str, str, str | None]]]:
    """Per skill: (block state, item, line, hand item) for each place it is worked, in card order."""
    scenes = json.load(open(SCENES))["scenes"]
    procs = processes()
    out: dict[str, list] = {}
    for sid, scene in scenes.items():
        pid = scene.get("process", sid)
        skill = scene.get("skill") or procs.get(pid, {}).get("skill")
        at = station(scene)
        if not skill or not at:
            continue
        if "title" in scene:
            line = scene["title"]
        else:
            name, goal = lang.get(f"exile_core.process.{pid}", pid), lang.get(f"exile_core.process.{pid}.goal", "")
            line = f"{name} · {goal}" if goal else name
        hand = next((i for i in procs.get(pid, {}).get("in", []) if not i.startswith("#")), None)
        hand = hand or next((b.get("item") for b in scene["beats"] if b.get("item")), None)
        out.setdefault(skill, []).append((at[0], at[1], line, hand))
    return out


def training_line(name: str, trained: str) -> str:
    if trained == "training any skill under it":
        return f"Train any skill in this group to earn {name} XP."
    return _clean_sentence(f"Earn {name} XP for {trained}" if trained else name)


def scene(skill: str, data: dict, places: list[tuple[str, str, str, str | None]]) -> dict:
    cols = math.ceil(math.sqrt(len(places)))
    plate = max(5, 2 * cols + 1)
    beats = []
    for i, (state, _, line, hand) in enumerate(places):
        at = [1 + 2 * (i % cols), 1, 1 + 2 * (i // cols)]
        beat = {"show": [{"id": state, "at": at}], "focus": at, "say": line}
        if hand:
            beat["item"] = hand
        beats.append(beat)
    name = data.get("root", {}).get("name", skill.replace("_", " ").title())
    trained = data.get("trained_by", "")
    beats.append({"focus": [plate // 2, 1, plate // 2], "say": training_line(name, trained)})
    return {"family": "skills", "title": name, "components": list(dict.fromkeys(i for _, i, _, _ in places))[:3],
            "plate": plate, "ground": ["minecraft:grass_block"], "beats": beats}


def _clean_sentence(text: str) -> str:
    text = text.strip()
    if not text:
        return ""
    return text if text[-1] in ".!?" else text + "."


def ponder_scene(skill: str, data: dict) -> dict:
    """Build a Ponder scene for a skill trained by acts (not a station) from its skill file's `ponder` block (#3238)."""
    p = data["ponder"]
    plate = p.get("plate", 5)
    mid = [plate // 2, 1, plate // 2]
    ground = p.get("ground", ["minecraft:grass_block"])
    if isinstance(ground, str):
        ground = [ground]
    name = data.get("root", {}).get("name", skill.replace("_", " ").title())
    trained = data.get("trained_by", "").strip()
    comps = list(dict.fromkeys(p.get("components") or []))
    assert comps, f"skill {skill}: ponder block needs at least one item in components so Ponder registers it"

    b1: dict = {}
    for k in ("show", "set", "dig", "entity", "drop", "item", "smoke"):
        if k in p:
            b1[k] = p[k]
    b1["focus"] = p.get("focus", mid)
    b1["say"] = training_line(name, trained)
    beats = [b1]

    unlocks = data.get("unlocks") or []
    bonuses = data.get("bonuses") or []
    b2_say = ""
    if unlocks:
        u = unlocks[0]
        b2_say = _clean_sentence(f"At level {u['level']}: {u['text']}")
    elif bonuses:
        bn = bonuses[0]
        b2_say = _clean_sentence(f"Grows {bn['text']}")
    if b2_say:
        b2: dict = {}
        for src, dst in (("show2", "show"), ("set2", "set"), ("entity2", "entity"), ("drop2", "drop"), ("item2", "item")):
            if src in p:
                b2[dst] = p[src]
        b2["focus"] = p.get("focus2", mid)
        b2["say"] = b2_say
        beats.append(b2)

    return {"family": "skills", "title": name, "components": comps[:3],
            "plate": plate, "ground": ground, "beats": beats}


def build() -> tuple[dict, list[str]]:
    lang = all_lang()
    places = trainers(lang)
    skills = {Path(p).stem: json.load(open(p))
              for p in sorted(glob.glob(str(ROOT / "mods" / "*" / "src" / "main" / "resources" / "data" / "*" / "exile" / "skills" / "*.json")))}
    scenes = {}
    untold = []
    for s, data in skills.items():
        if s in places:
            scenes[f"skill_{s}"] = scene(s, data, places[s])
        elif "ponder" in data:
            scenes[f"skill_{s}"] = ponder_scene(s, data)
        else:
            untold.append(s)
    return {"_doc": DOC, "scenes": scenes}, sorted(untold)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--untold", action="store_true", help="list the skills nothing placeable trains")
    args = ap.parse_args()
    data, untold = build()
    text = dump_scenes(data)
    if args.untold:
        print(f"{len(untold)} skills with no scene: {', '.join(untold)}")
    if args.check:
        stale = not OUT.exists() or OUT.read_text(encoding="utf-8") != text
        print(f"{OUT.name} is stale; run gen_skill_ponder.py" if stale else f"{OUT.name} is up to date")
        return 1 if stale else 0
    OUT.write_text(text, encoding="utf-8")
    print(f"{len(data['scenes'])} skill scenes -> {OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
