#!/usr/bin/env python3
"""Writes one test kit per diegetic process, `/function diegetics:process/<key>`, from processes.json.

A diegetic process is a hint with `"tooltip": true` (its how-to card) in `mods/*/.../exile/hints/*.json`. Each one
gets an entry in processes.json, or a line under `_situations` saying why it has no setup (a moment such as being
seen stealing, not a thing to work). check.py fails a card with neither, and a kit that is out of date.

An entry, coordinates from the block two ahead of the player at their feet (x right, y up, z forward):

    "exile_core:crucible": {
      "blocks":   [{"at": [0, 0, 0], "block": "exile_core:crucible[facing=toward]"},
                   {"at": [-1, -1, 0], "to": [1, -1, 2], "block": "minecraft:stone", "mode": "hollow"}],
      "entities": [{"at": [0, 0, 2], "type": "minecraft:villager", "nbt": "{NoAI:1b}"}],
      "items":    ["minecraft:charcoal 8", "exile_core:bellows"],
      "commands": ["commons found Demo Town", "exile beads add 1000 garnet"],
      "note":     "what to do first",
      "gap":      "what a datapack can't set up yet (the tester does it by hand); each gap is an open issue"
    }

`commands` run as the player where they stand, after the build. A `gap` is shown to the tester in yellow.

A facing written toward/away/left/right is turned to match the way the player looks (the build snaps to the nearest
of the four). `"$(rot)"` in an entity's nbt is the player's snapped yaw, so a creature can be stood facing away.
Run from anywhere: `python3 tools/diegetics/gen_processes.py` (writes) or `--check` (exits 1 when a kit is stale).
"""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
SOURCE = os.path.join(HERE, "processes.json")
FUNCTIONS = os.path.join(HERE, "pack", "data", "diegetics", "function")
OUT = os.path.join(FUNCTIONS, "process")

# The player's snapped heading: selector range, yaw, then the compass word for each relative facing.
HEADINGS = [
    ("-45..45", 0, {"toward": "north", "away": "south", "left": "east", "right": "west"}),
    ("45..135", 90, {"toward": "east", "away": "west", "left": "south", "right": "north"}),
    ("135..-135", 180, {"toward": "south", "away": "north", "left": "west", "right": "east"}),
    ("-135..-45", -90, {"toward": "west", "away": "east", "left": "north", "right": "south"}),
]
RELATIVE = re.compile(r"=(toward|away|left|right)\b")


def load():
    with open(SOURCE) as f:
        return json.load(f)


def key(hint_id):
    return hint_id.split(":", 1)[1]


def local(at):
    """A setup position as local (^left ^up ^forward) coordinates."""
    x, y, z = at
    return f"^{-x} ^{y} ^{z + 2}"


def macro(line):
    """Turns relative facings into macro arguments; a line that needs one is marked with `$`."""
    out = RELATIVE.sub(lambda m: "=$(" + m.group(1) + ")", line)
    return "$" + out if "$(" in out else out


def build_lines(entry):
    lines = []
    for b in entry.get("blocks", []):
        if "to" in b:
            mode = " " + b["mode"] if b.get("mode") else ""
            lines.append(macro(f"fill {local(b['at'])} {local(b['to'])} {b['block']}{mode}"))
        else:
            lines.append(macro(f"setblock {local(b['at'])} {b['block']}"))
    for e in entry.get("entities", []):
        nbt = " " + e["nbt"] if e.get("nbt") else ""
        lines.append(macro(f"summon {e['type']} {local(e['at'])}{nbt}"))
    return lines


def kit(hint_id, entry):
    """The kit's own function and, when it builds, its build function (run turned to the player's heading)."""
    k = key(hint_id)
    head = [f"# {hint_id}: {entry.get('note', '')}".rstrip(), "# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.",
            "gamemode creative @s"]
    build = build_lines(entry)
    files = {}
    if build:
        uses_args = any(line.startswith("$") for line in build)
        for selector, yaw, words in HEADINGS:
            snbt = ",".join(f'{w}:"{c}"' for w, c in words.items())
            args = f" {{{snbt},rot:{yaw}}}" if uses_args else ""
            # Rotation selectors include both ends. Let the next heading own the shared diagonal.
            stop = selector.split("..")[1]
            head.append(f"execute if entity @s[y_rotation={selector}] unless entity @s[y_rotation={stop}] "
                        f"rotated {yaw} 0 "
                        f"run function diegetics:process/setup/{k}{args}")
        files[os.path.join("setup", k + ".mcfunction")] = "\n".join(
            [f"# Builds {hint_id} before the player; called by process/{k} turned to their heading."] + build) + "\n"
    for item in entry.get("items", []):
        ident, _, count = item.partition(" ")
        head.append(f"give @s {ident} {count}".rstrip())
    head += entry.get("commands", [])
    if entry.get("note"):
        head.append("tellraw @s " + json.dumps([{"text": k + ": ", "color": "aqua"},
                                                {"text": entry["note"], "color": "gray"}]))
    if entry.get("gap"):
        head.append("tellraw @s " + json.dumps([{"text": "not set up: ", "color": "yellow"},
                                                {"text": entry["gap"], "color": "gray"}]))
    files[k + ".mcfunction"] = "\n".join(head) + "\n"
    return files


def listing(data):
    """process/list: every process kit, each line clickable."""
    lines = ["# Lists every process kit, each line clickable. Written by tools/diegetics/gen_processes.py.",
             'tellraw @s {"text":"Process kits (click one):","color":"gold"}']
    for hint_id in sorted(processes(data), key=key):
        k = key(hint_id)
        lines.append("tellraw @s " + json.dumps([
            {"text": " " + k, "color": "aqua", "clickEvent": {"action": "run_command",
                                                               "value": f"/function diegetics:process/{k}"}},
            {"text": "  " + data[hint_id].get("note", ""), "color": "gray"}], separators=(",", ":")))
    return "\n".join(lines) + "\n"


def processes(data):
    return {k: v for k, v in data.items() if not k.startswith("_")}


def everything(data):
    files = {"list.mcfunction": listing(data)}
    for hint_id, entry in processes(data).items():
        files.update(kit(hint_id, entry))
    return files


def on_disk():
    found = {}
    for root, _, names in os.walk(OUT):
        for n in names:
            path = os.path.join(root, n)
            with open(path) as f:
                found[os.path.relpath(path, OUT)] = f.read()
    return found


def stale(data):
    """Kit files that differ from what processes.json makes (missing, changed or left over)."""
    want, have = everything(data), on_disk()
    return sorted(p for p in set(want) | set(have) if want.get(p) != have.get(p))


def write(data):
    want = everything(data)
    for path in set(on_disk()) - set(want):
        os.remove(os.path.join(OUT, path))
    for path, text in want.items():
        full = os.path.join(OUT, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w") as f:
            f.write(text)
    return len(want)


def main(argv):
    data = load()
    if "--check" in argv:
        bad = stale(data)
        print("\n".join(f"stale: process/{p}" for p in bad) or "process kits: up to date")
        return 1 if bad else 0
    print(f"wrote {write(data)} files under {os.path.relpath(OUT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
