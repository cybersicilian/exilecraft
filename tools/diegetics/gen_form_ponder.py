#!/usr/bin/env python3
"""Writes a Ponder scene for every formed frame (data/*/exile/multiblocks) into ponder/forms.json.

A frame is shown the way it is built: its courses go up one beat each, bottom first, with the course's main block in
the hand. A working part gets its own focus and a pointer to its bench. Strike to form. Frames that come in sizes
(the kiln, bloomery, greenhouse, silo, gantry, evaporation tower) show their smallest; the others form the same way.
Use the first exact block the pack still offers for each key. Retired vanilla matchers remain in the data for old
builds and GameTests; "any" and "air" cells stay empty. A frame drawn from a controller block of its own (the
factory hall, the storehouse) is no struck frame and has its own process scene.

Ponder hangs a scene on items: a frame's are its kept and controller blocks that are not common building stock, so
holding W on a kiln hatch, an encased fan or a cauldron shows the frames it belongs to. Both grades of each
specialist internal open its own frame as well.

    gen_form_ponder.py           write forms.json (then run gen_ponder.py for the schematics and lang)
    gen_form_ponder.py --check   exit non-zero if forms.json is stale

Stdlib only.
"""
from __future__ import annotations

import argparse
import fnmatch
import glob
import json
import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_ponder import all_lang, card_lines, dump_scenes  # noqa: E402
sys.path.insert(0, str(ROOT / "tools" / "advancements"))
from ids import Ids  # noqa: E402
MULTIBLOCKS = ROOT / "mods" / "*" / "src/main/resources/data" / "*" / "exile/multiblocks"
sys.path.insert(0, str(ROOT / "tools/multiblocks"))
import working_parts  # noqa: E402
import engineering  # noqa: E402
import frame_components as internals  # noqa: E402
import frame_stock  # noqa: E402
ASSETS = ROOT / "mods" / "exile-core" / "src" / "main" / "resources" / "assets" / "exile_core"
OUT = ASSETS / "ponder" / "forms.json"
LANG = ASSETS / "lang" / "en_us.json"

# Building stock: never what a frame's scene hangs on (W on a brick would list every brick frame).
COMMON = {"minecraft:bricks", "minecraft:stone_bricks", "minecraft:mud_bricks", "minecraft:nether_bricks",
          "minecraft:cobblestone", "minecraft:glass", "minecraft:iron_block", "minecraft:oak_log", "minecraft:oak_planks",
          "minecraft:oak_door", "minecraft:oak_trapdoor", "minecraft:campfire", "minecraft:iron_bars", "minecraft:chain",
          "minecraft:water", "minecraft:stone", "minecraft:smooth_stone", "create:shaft", "create:cogwheel",
          "create:andesite_casing", "create:brass_casing", "create:copper_casing"}
# Vanilla blocks that are work stations in their own right, worth a W on them.
STATIONS = {"minecraft:smoker", "minecraft:water_cauldron", "minecraft:cauldron", "minecraft:stonecutter",
            "minecraft:composter", "minecraft:lectern", "minecraft:beacon"}
# Blocks with no item of the same id: the hand holds this instead.
ITEM = {"minecraft:water_cauldron": "minecraft:cauldron", "minecraft:water": "minecraft:water_bucket",
        "minecraft:lava": "minecraft:lava_bucket"}
SIZED = re.compile(r"_(\d+|\d+x\d+)(_mirrored)?$")
DOC = ["Ponder scenes for the formed frames, WRITTEN by tools/diegetics/gen_form_ponder.py from",
       "data/*/exile/multiblocks: edit the multiblock or the generator, never this file. Same format as",
       "scenes.json, with a title and per-beat say lines in place of a process card (compat/ponder/ProcessScene)."]


def display_block(matchers: str | list[str], ledger: Ids) -> str | None:
    """Pick a buildable exact match, keeping air and unconstrained spaces empty."""
    for block in [matchers] if isinstance(matchers, str) else matchers:
        if block in ("any", "air"):
            return None
        if block.startswith("#"):
            continue
        row = ledger.look("item", ITEM.get(block, block))
        if row and row.change not in {"cut", "merge", "hide"}:
            return block
    raise ValueError(f"no available display block in {matchers}")


def group(name: str, data: dict) -> str:
    return data.get("form", {}).get("group") or SIZED.sub("", name)


def size_key(name: str, data: dict) -> tuple[int, int, str]:
    layers = data["layers"]
    volume = len(layers) * len(layers[0]) * max(len(r) for layer in layers for r in layer)
    return "_mirrored" in name, volume, name


def cells(data: dict) -> list[tuple[int, int, int, str]]:
    """(x, y, z, block) for each shown cell: layers bottom up, rows north to south, columns west to east."""
    out = []
    for y, layer in enumerate(data["layers"]):
        for z, row in enumerate(layer):
            for x, ch in enumerate(row):
                if ch == " " or ch not in data["keys"]:
                    continue
                block = data["keys"][ch]
                if block:
                    out.append((x, y, z, block))
    return out


def stateful(cs: list[tuple[int, int, int, str]]) -> list[tuple[int, int, int, str]]:
    """Doors as their two halves; every other block in its default state."""
    at = {(x, y, z): b for x, y, z, b in cs}
    out = []
    for x, y, z, b in cs:
        if b.endswith("_door"):
            b += "[half=upper]" if at.get((x, y - 1, z)) == b else "[half=lower]"
        out.append((x, y, z, b))
    return out


def scene(name: str, data: dict, lang: dict, sizes: int, card: str | None = None) -> dict | None:
    cs = stateful(cells(data))
    if not cs:
        return None
    width = max(max(len(r) for r in layer) for layer in data["layers"])
    depth = len(data["layers"][0])
    plate = max(width, depth) + 2
    ox, oz = (plate - width) // 2, (plate - depth) // 2
    ctl = data["controller"]
    keep = set(data.get("form", {}).get("keep") or [])
    beats, ctl_at = [], None
    part = working_parts.FIT.get(group(name, data))
    for y in range(len(data["layers"])):
        course = [(x + ox, y + 1, z + oz, b) for x, yy, z, b in cs if yy == y]
        if not course:
            continue
        main = Counter(b.split("[")[0] for *_, b in course).most_common(1)[0][0]
        mid = sorted(course)[len(course) // 2]
        beat = {"show": [{"id": b, "at": [x, y, z]} for x, y, z, b in course],
                "item": ITEM.get(main, main), "focus": list(mid[:3])}
        if part:
            item = working_parts.identifier(part["id"])
            for x, y1, z, b in course:
                if b == item:
                    age = data["act"] if "act" in data else data["upgrades"]["act"]
                    where = engineering.station(part["id"], working_parts.station(age)).replace("_", " ")
                    label = part["name"]
                    beat.update(item=item, focus=[x, y1, z], say=f"Make the {label} at the {where}. Fit it here.")
        beats.append(beat)
    for y, layer in enumerate(data["layers"]):
        for z, row in enumerate(layer):
            if ctl in row:
                ctl_at = [row.index(ctl) + ox, y + 1, z + oz]
    act = data.get("act", data.get("upgrades", {}).get("act", 0))
    strike = {"item": "tconstruct:sledge_hammer" if act >= 5 else "minecraft:flint", "smoke": True,
              "focus": ctl_at or beats[-1]["focus"], "say": "Use a hammer to finish the frame."}
    if name == "gravel_riddle":
        strike.update(item="exile_tinkers:loose_stone", say="Strike the mesh with a loose stone. Sift 3 gravel for 1 flint or 1 block of tailings for 1 sand.")
    if sizes > 1:
        strike["say"] = "Use a hammer to finish the frame. The same step works for larger sizes."
    # Highlight one example per distinct internal. Count its repetitions across this whole size.
    socket_items = []
    for symbol, spec in internals.PARTS.get(group(name, data), {}).items():
        block = working_parts.identifier(spec["id"])
        places = [(x + ox, y + 1, z + oz) for x, y, z, b in cs if b == block]
        if data["keys"].get(symbol) != block or not places:
            raise ValueError(f"{name}: missing {block} in {symbol}")
        socket_items.extend((block, working_parts.identifier("tuned_" + spec["id"])))
        bench = engineering.station(spec["id"], working_parts.station(act)).replace("_", " ")
        skill = working_parts.skill(act).title()
        level = internals.PRICES[str(act)]["rating"]
        label = internals.title(spec["id"])
        benefit = internals.EFFECT[spec["effect"]]
        beats.append({"item": block, "focus": list(places[0]),
                      "say": f"{label} × {len(places)}. Make at the {bench} with {skill} {level}. "
                             f"Tune for more {benefit}."})
    if name in ("arrastra", "rocker_box"):
        strike.update(item="exile_tinkers:loose_stone", say="Strike the empty centre with a Loose Stone to form the machine.")
        card = None
    beats.append(strike)
    if name == "arrastra":
        beats[0]["say"] = "Lay a flat bed of stone or cobblestone."
        beats[1]["say"] = "Set the Spalling Stone in the centre. Leave eight spaces clear for the sweep."
        beats[-2]["say"] = "Fit a wooden fence as the pivot."
        beats.extend([{"item": "minecraft:raw_copper", "focus": ctl_at, "say": "Feed raw copper at the plate. Each turn grinds one piece."},
                      {"item": "create:crushed_raw_copper", "focus": [3, 1, 2], "say": "A chute takes the crushed ore. Extract the gravel from the bed."}])
    if name == "rocker_box":
        beats[0]["say"] = "Lay three stones in a row."
        beats[1]["say"] = "Brace the box between two logs."
        beats.extend([{"show": [{"at": [2, 2, 1], "id": "minecraft:water[level=1]"}], "focus": [2, 2, 1],
                       "item": "minecraft:water_bucket", "say": "Run water past an open side. Still water stalls the formed box."},
                      {"item": "create:crushed_raw_copper", "focus": ctl_at, "say": "Feed crushed copper. Take nine nuggets from each charge."}])
    if name == "gravel_riddle":
        beats.extend([{"item": "exile_core:" + grade + "_sifter_mesh", "focus": ctl_at,
                       "set": [{"at": ctl_at, "id": "exile_core:" + grade + "_sifter_mesh"}],
                       "say": words} for grade, words in (("copper", "Rebuild with copper for a stroke every 1.5 seconds."),
                                                          ("iron", "Iron screens once a second. Each stroke still costs the same feed."))])
    for line in card_lines(lang.get(card, "")) if card else []:   # then how it is worked: its how-to card, a sentence a beat
        beats.append({"focus": strike["focus"], "say": line})
    hang = [data["keys"][k] for k in [*sorted(keep), ctl] if k in data["keys"]]
    shown = list(dict.fromkeys(b.split("[")[0] for *_, b in cs))
    components = [b for b in dict.fromkeys([*hang, *shown]) if b and not b.startswith("minecraft:") and b not in COMMON]
    components += [ITEM.get(b, b) for b in dict.fromkeys([*hang, *shown]) if b in STATIONS]
    if not components:   # all vanilla stock: hang it on its controller block alone
        components = [ITEM.get(b, b) for b in hang[-1:] if b]
    if part:
        components.insert(0, working_parts.identifier(part["id"]))
    components = list(dict.fromkeys(components))[:3]
    if name == "gravel_riddle":
        components.extend(working_parts.identifier(v["id"]) for v in part["variants"])
    components.extend(block for block in socket_items if block not in components)
    if not components:
        return None
    foreign = sorted({b.split(":")[0] for *_, b in cs} - {"minecraft"} - {n for n in (b.split(":")[0] for *_, b in cs) if n.startswith("exile_")})
    out = {"family": "frames", "title": lang.get(f"exile_core.multiblock.{name}", name.replace("_", " ").title()),
           "components": components, "plate": plate, "ground": ["minecraft:stone_bricks"], "beats": beats}
    if foreign:
        out["requires"] = foreign[0]
    return out


def cards() -> dict[str, str]:
    """The how-to cards of formed frames: their match ("formed:exile_core:kiln_*") and text key."""
    out = {}
    for path in glob.glob(str(ROOT / "mods" / "*" / "src" / "main" / "resources" / "data" / "*" / "exile" / "hints" / "*.json")):
        for v in json.load(open(path)).values():
            if isinstance(v, dict) and v.get("tooltip") and str(v.get("match", "")).startswith("formed:"):
                out[v["match"].split(":", 1)[1]] = v["text"]
    return out


def card_for(name: str, known: dict[str, str], namespace: str = "exile_core") -> str | None:
    return next((t for pat, t in known.items() if fnmatch.fnmatch(f"{namespace}:{name}", pat)), None)


def build() -> dict:
    lang = {**all_lang(), **json.load(open(LANG, encoding="utf-8"))}
    known = cards()
    ledger = Ids.load()
    frames: dict[str, list[tuple[str, dict]]] = {}
    owners = {}
    # Resolve the same mandatory internals and optional finishes as the placement guide.
    effective = frame_stock.frames()
    for path in sorted(glob.glob(str(MULTIBLOCKS / "*.json"))):
        data = effective[Path(path).stem]
        if "form" not in data:   # a controller-block structure (factory hall, storehouse): its own process scene
            continue
        name = Path(path).stem
        family = group(name, data)
        namespace = Path(path).parents[2].name
        if owners.setdefault(family, namespace) != namespace:
            raise ValueError(f"ambiguous Ponder frame {family}")
        frames.setdefault(family, []).append((name, data))
    scenes = {}
    for key, members in sorted(frames.items()):
        name, data = min(members, key=lambda m: size_key(*m))
        # Resolve once so the controller, item anchors and schematic all use the same allowed alternative.
        try:
            data["keys"] = {k: display_block(v, ledger) for k, v in data["keys"].items()}
        except ValueError as err:
            raise ValueError(f"{name}: {err}") from err
        s = scene(name, data, lang, len({n for n, _ in members if "_mirrored" not in n}), card_for(name, known, owners[key]))
        if not s:
            raise ValueError(f"{name}: no frame or item anchor")
        owner = owners[key]
        if owner != "exile_core":
            s["title"] = lang.get(f"{owner}.multiblock.{name}", s["title"])
            s["requires"] = owner
        for anchor in s["components"]:
            if ledger.no_item(anchor):
                raise ValueError(f"{name}: missing item model for {anchor}")
        scenes[f"frame_{key}"] = s
    return {"_doc": DOC, "scenes": scenes}


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    text = dump_scenes(build())
    if args.check:
        stale = not OUT.exists() or OUT.read_text(encoding="utf-8") != text
        print(f"{OUT.name} is stale; run gen_form_ponder.py" if stale else f"{OUT.name} is up to date")
        return 1 if stale else 0
    OUT.write_text(text, encoding="utf-8")
    print(f"{len(json.loads(text)['scenes'])} frame scenes -> {OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
