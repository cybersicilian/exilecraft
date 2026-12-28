#!/usr/bin/env python3
"""Builds the Ponder scenes' schematics and text from assets/exile_core/ponder/scenes.json (#2544).

Each scene's .nbt goes beside scenes.json: the ground layers plus every block a beat shows, in its first state (later
states are set as the scene plays, compat/ponder/ProcessScene.java). A cell belongs to the first entry naming it, and
a ground cell a beat shows is left out of the ground, the same rule the Java applies. The text is the process card's:
exile_core.ponder.<scene>.header is the process name and the text lines its steps, in order, so a scene says what the
card says. A beat with a why-mark adds one line after its step's: the mark's two-word name and the scene's say line.

    gen_ponder.py                      write the schematics; print the lang lines
    gen_ponder.py --lang out.json      also write the lang lines to out.json
    gen_ponder.py --check              exit non-zero if a scene's beats don't match its card, a schematic is stale
                                       or exile_core en_us.json lacks or differs in a scene's lines

Two more scene files sit beside scenes.json, written from data: forms.json (gen_form_ponder.py, every formed frame)
and rooms.json (gen_room_ponder.py, every Commons room type). Their scenes have no card: a "title" and each beat's
"say" line are their words, and a beat with no say line is shown without any.

Stdlib only; run from anywhere.
"""
from __future__ import annotations

import argparse
import glob
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "structures"))
from nbt_write import dump, template, write_template  # noqa: E402
import gzip  # noqa: E402

ASSETS = ROOT / "mods" / "exile-core" / "src" / "main" / "resources" / "assets" / "exile_core"
SCENES = ASSETS / "ponder" / "scenes.json"
SCENE_FILES = [SCENES, *(ASSETS / "ponder" / f"{n}.json" for n in ("forms", "rooms", "skills"))]
LANG = ASSETS / "lang" / "en_us.json"
PROCESSES = ASSETS / "exile_processes"

Pos = tuple[int, int, int]
# The why-marks (cue/Why.java), whose two-word names (exile_core.why.<mark>) head a beat's why line.
WHY = {"missing", "wrong_tool", "heat", "wet", "full", "empty", "unskilled", "place", "time", "owned", "busy",
       "choose", "done", "turned"}
# Ponder index tags, one per process family, until their lines are in en_us.json.
TAGS = {
    "hand": ("By hand", "Work done with your hands, clay and a fire"),
    "metal": ("Metalwork", "Smelting ore and working metal"),
    "food": ("Cooking", "Cooking and brewing at the hearth"),
    "science": ("Science", "Chemistry, alchemy and the arcane at their benches"),
    "storage": ("Storage", "Keeping, counting and handing out stock"),
    "power": ("Power", "Wiring, pollution and defences"),
    "town": ("Town", "Trade, accounts and memorials"),
    "land": ("The land", "Crops, critters and woodland"),
    "looks": ("Cloth and paint", "Weaving, dyeing and painting"),
    "frames": ("Frames", "Structures built course by course and struck with a hammer"),
    "rooms": ("Rooms", "Rooms walled in and furnished for the town's work"),
    "skills": ("Skills", "Where each skill is worked"),
}


def parse_state(text: str) -> tuple[str, dict[str, str]]:
    """'ns:block[a=b,c=d]' as its id and properties."""
    if "[" not in text:
        return text, {}
    name, rest = text.split("[", 1)
    props = dict(kv.split("=", 1) for kv in rest.rstrip("]").split(",") if kv)
    return name, props


def all_lang() -> dict[str, str]:
    """Every mod's English, for the how-to cards a scene tells (they live in each mod's own lang)."""
    out: dict[str, str] = {}
    for path in sorted(glob.glob(str(ROOT / "mods" / "*" / "src" / "main" / "resources" / "assets" / "*" / "lang" / "en_us.json"))):
        out.update(json.load(open(path, encoding="utf-8")))
    return out


def card_lines(text: str) -> list[str]:
    """A how-to card's sentences, one a beat: the card's own words, in its order."""
    return [t for t in re.split(r"(?<=[.!?])\s+(?=[A-Z0-9])", text.strip()) if t]


def fill_cards(scenes: dict, lang: dict) -> list[str]:
    """Copies each card's sentences into the "say" of its scene's card beats (all beats, or those from "card_from",
    counted from 1); returns the scenes whose card and beats disagree in number."""
    bad = []
    for sid, scene in scenes.items():
        if "card" not in scene:
            continue
        lines = card_lines(lang.get(scene["card"], ""))
        beats = scene["beats"][scene.get("card_from", 1) - 1:]
        if len(lines) != len(beats):
            bad.append(f"{sid}: its card {scene['card']} has {len(lines)} sentences for {len(beats)} beats")
            continue
        for beat, line in zip(beats, lines):
            beat["say"] = line
    return bad


def dump_scenes(doc: dict) -> str:
    """A scene file in the house layout: a scene's header fields on one line, one line per beat."""
    one = lambda v: json.dumps(v, ensure_ascii=False)  # noqa: E731
    out = ['{', '  "_doc": [', ",\n".join(f"    {one(line)}" for line in doc["_doc"]), '  ],', '  "scenes": {']
    items = list(doc["scenes"].items())
    for i, (sid, scene) in enumerate(items):
        head = ", ".join(f"{one(k)}: {one(v)}" for k, v in scene.items() if k != "beats")
        beats = ",\n".join(f"        {one(b)}" for b in scene["beats"])
        out += [f"    {one(sid)}: {{", f"      {head},", '      "beats": [', beats, "      ]",
                "    }" + ("," if i < len(items) - 1 else "")]
    return "\n".join([*out, "  }", "}"]) + "\n"


def cells(entry: dict) -> list[Pos]:
    """The cells an entry names: one "at", or the box "from".."to"."""
    if "at" in entry:
        return [tuple(entry["at"])]  # type: ignore[list-item]
    (x0, y0, z0), (x1, y1, z1) = entry["from"], entry["to"]
    return [(x, y, z) for y in range(min(y0, y1), max(y0, y1) + 1)
            for x in range(min(x0, x1), max(x0, x1) + 1) for z in range(min(z0, z1), max(z0, z1) + 1)]


def claims(scene: dict) -> dict[Pos, tuple[int, str]]:
    """Each shown cell's beat (from 1) and state: the first entry naming a cell keeps it."""
    out: dict[Pos, tuple[int, str]] = {}
    for n, beat in enumerate(scene["beats"], 1):
        for entry in beat.get("show", []):
            for c in cells(entry):
                out.setdefault(c, (n, entry["id"]))
    return out


def blocks(scene: dict) -> list[tuple[Pos, str, dict[str, str]]]:
    shown = claims(scene)
    plate = scene["plate"]
    out = []
    for y, ground in enumerate(scene["ground"]):
        name, props = parse_state(ground)
        out += [((x, y, z), name, props) for x in range(plate) for z in range(plate) if (x, y, z) not in shown]
    for c, (_, state) in sorted(shown.items()):
        name, props = parse_state(state)
        if name != "minecraft:air":
            out.append((c, name, props))
    return out


def size(scene: dict) -> Pos:
    top = len(scene["ground"])
    for beat in scene["beats"]:
        for key in ("show", "set"):
            for entry in beat.get(key, []):
                top = max(top, *(c[1] + 1 for c in cells(entry)))
        top = max(top, beat["focus"][1] + 1)
    return scene["plate"], top + 1, scene["plate"]


def card_steps() -> dict[str, int]:
    out = {}
    for path in glob.glob(str(PROCESSES / "*.json")):
        for k, v in json.load(open(path))["processes"].items():
            out[k] = v.get("steps", 0)
    return out


def problems(scenes: dict, lang: dict) -> list[str]:
    steps, bad = card_steps(), []
    for sid, scene in scenes.items():
        proc = scene.get("process", sid)
        if "title" in scene:   # a frame or a room: no card to match
            if not any(b.get("say") for b in scene["beats"]):
                bad.append(f"{sid}: a scene with no card says nothing")
        elif proc not in steps:
            bad.append(f"{sid}: no process {proc}")
        elif len(scene["beats"]) != steps[proc]:
            bad.append(f"{sid}: {len(scene['beats'])} beats, its card has {steps[proc]} steps")
        for n in range(1, len(scene["beats"]) + 1):
            if "title" not in scene and f"exile_core.process.{proc}.step.{n}" not in lang:
                bad.append(f"{sid}: no card line for step {n}")
        plate, shown, ground = scene["plate"], claims(scene), len(scene["ground"])
        for state in [*scene["ground"], *(e["id"] for b in scene["beats"] for k in ("show", "set") for e in b.get(k, []))]:
            name = parse_state(state)[0]
            ns, path = name.split(":", 1)
            if ns.startswith("exile_") and not glob.glob(str(ROOT / "mods" / "*" / "src" / "main" / "resources" / "assets"
                                                               / ns / "blockstates" / f"{path}.json")):
                bad.append(f"{sid}: no block {name}")
        for n, beat in enumerate(scene["beats"], 1):
            # A numbered list in a hint can leave a whole caption showing only "2.".
            if re.fullmatch(r"\d+[.)]", beat.get("say", "").strip()):
                bad.append(f"{sid} beat {n}: step number without instructions")
            for entry in beat.get("set", []):
                for c in cells(entry):
                    if c[1] >= ground and (c not in shown or shown[c][0] > n) and entry["id"] != "minecraft:air":
                        bad.append(f"{sid} beat {n}: sets {c}, which no beat so far shows, so it would not be seen")
            why = beat.get("why")
            if why and (why.get("mark") not in WHY or not why.get("say")):
                bad.append(f"{sid} beat {n}: a why needs a mark ({', '.join(sorted(WHY))}) and a say line")
            for key in ("show", "set", "dig"):
                for entry in beat.get(key, []):
                    for c in (cells(entry) if isinstance(entry, dict) else [tuple(entry)]):
                        if not (0 <= c[0] < plate and 0 <= c[2] < plate) or c[1] < (1 if key == "show" else 0):
                            bad.append(f"{sid} beat {n}: {key} cell {c} off the plate")
            for key in ("entity", "drop"):   # a creature or a dropped item stands on a cell (#2636)
                for entry in beat.get(key, []):
                    c = tuple(entry.get("at", (-1, -1, -1)))
                    if not entry.get("id") or not (0 <= c[0] < plate and 0 <= c[2] < plate) or c[1] < 1:
                        bad.append(f"{sid} beat {n}: {key} {entry} needs an id and a cell on the plate")
            for h in beat.get("hide", []):
                if not 1 <= h < n:
                    bad.append(f"{sid} beat {n}: hides beat {h}, which is not an earlier one")
        nbt = SCENES.parent / f"{sid}.nbt"
        want = dump(template(size(scene), blocks(scene)))
        if not nbt.exists() or gzip.decompress(nbt.read_bytes()) != want:
            bad.append(f"{sid}: {nbt.name} is stale; run gen_ponder.py")
    return bad


def lang_lines(scenes: dict, lang: dict) -> dict[str, str]:
    out = {}
    for sid, scene in scenes.items():
        proc = scene.get("process", sid)
        own = "title" in scene
        out[f"exile_core.ponder.{sid}.header"] = scene["title"] if own else lang.get(f"exile_core.process.{proc}", sid)
        text = 0
        for n, beat in enumerate(scene["beats"], 1):
            line = beat.get("say") if own else lang.get(f"exile_core.process.{proc}.step.{n}", "")
            if own and not line:   # a wordless beat shows no text, so it takes no line number (ProcessScene.play)
                continue
            text += 1
            out[f"exile_core.ponder.{sid}.text_{text}"] = line
            if beat.get("why"):  # the why-mark's line follows its step's, in the order ProcessScene shows them
                text += 1
                mark = lang.get(f"exile_core.why.{beat['why']['mark']}", beat["why"]["mark"])
                out[f"exile_core.ponder.{sid}.text_{text}"] = f"{mark}: {beat['why']['say']}"
    for family in sorted({s["family"] for s in scenes.values()}):
        title, about = TAGS.get(family, (family.title(), ""))
        out[f"exile_core.ponder.tag.{family}"] = lang.get(f"exile_core.ponder.tag.{family}", title)
        out[f"exile_core.ponder.tag.{family}.description"] = lang.get(f"exile_core.ponder.tag.{family}.description", about)
    return out


def lang_problems(want: dict[str, str], have: dict[str, str]) -> list[str]:
    """Scene text missing from, differing in or left over in exile_core's en_us.json: Ponder shows a raw key for any."""
    missing = [k for k in want if k not in have]
    differ = [k for k in want if k in have and have[k] != want[k]]
    stale = [k for k in have if k.startswith("exile_core.ponder.") and k not in want]
    bad = []
    for what, keys in (("missing from", missing), ("differ in", differ), ("left over in", stale)):
        if keys:
            bad.append(f"{len(keys)} ponder lang lines {what} en_us.json (first: {keys[0]}); run gen_ponder.py"
                       " --lang OUT and land OUT's lines with land.py --compose")
    return bad


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--lang", type=Path)
    args = ap.parse_args()
    scenes: dict = {}
    for path in SCENE_FILES:
        if path.exists():
            scenes.update(json.load(open(path))["scenes"])
    lang = {**all_lang(), **json.load(open(LANG, encoding="utf-8"))}
    before = json.dumps(scenes, sort_keys=True)
    card_bad = fill_cards(scenes, lang)
    if args.check:
        bad = card_bad + problems(scenes, lang)
        if json.dumps(scenes, sort_keys=True) != before:
            bad.append("a card's words changed: run gen_ponder.py to copy them into the scenes")
        bad += lang_problems(lang_lines(scenes, lang), json.load(open(LANG, encoding="utf-8")))
        print("\n".join(bad) if bad else f"{len(scenes)} ponder scenes match their cards")
        return 1 if bad else 0
    if card_bad:
        print("\n".join(card_bad))
        return 1
    hand = json.load(open(SCENES))
    for sid in hand["scenes"]:
        hand["scenes"][sid] = scenes[sid]
    SCENES.write_text(dump_scenes(hand), encoding="utf-8")
    for sid, scene in scenes.items():
        nbt = SCENES.parent / f"{sid}.nbt"
        want = dump(template(size(scene), blocks(scene)))
        if not nbt.exists() or gzip.decompress(nbt.read_bytes()) != want:   # unchanged ones keep their bytes
            write_template(nbt, size(scene), blocks(scene))
    lines = lang_lines(scenes, lang)
    if args.lang:
        args.lang.write_text(json.dumps(lines, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    else:
        print(json.dumps(lines, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
