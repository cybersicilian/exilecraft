"""Cross-check the shipped instrument bindings against controller plans, fittings and the drawing kit.

InstrumentBookTest runs the parser and negative cases. This check follows definitions across mods.
"""
import json
import re
import struct
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = Path("mods/exile-core/src/main")
KIT = CORE / "resources/assets/exile_core"
JAVA = CORE / "java/com/cybersicilian/exile_core/ui/client/machine"


def read(path):
    def unique(entries):
        result = {}
        for key, value in entries:
            if key in result:
                raise ValueError(f"Duplicate {key} in {path}")
            result[key] = value
        return result
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def dimensions(path):
    with path.open("rb") as stream:
        header = stream.read(24)
    require(header[:8] == b"\x89PNG\r\n\x1a\n" and header[12:16] == b"IHDR", f"Not a PNG {path}")
    return struct.unpack(">II", header[16:24])


def bank(spec, assembly, name):
    """Expand instrument references, retaining the explicit fields from this assembly."""
    templates = {d.get("id", d["shape"]): d for d in spec[name]}
    require(len(templates) == len(spec[name]), f"Duplicate default {name}")
    rows, seen = [], set()
    remainder = None
    for entry in assembly.get(name, ["*"]):
        if entry == "*":
            require(remainder is None, f"Repeated * in {name}")
            remainder = len(rows)
            continue
        if isinstance(entry, str):
            entry = {"ref": entry}
        row = templates[entry["ref"]] | entry if "ref" in entry else entry
        key = row.get("id", row["shape"])
        require(key not in seen, f"Duplicate {key}")
        seen.add(key)
        rows.append(row)
    if remainder is not None:
        rows[remainder:remainder] = [t for k,t in templates.items() if k not in seen]
    return rows


def shapes(java, filename, enum):
    text = (java / filename).read_text().split(f"enum {enum} {{", 1)[1].split(";", 1)[0]
    return {s.strip().lower() for s in text.split(",")}


def check(root=ROOT, art_root=ROOT):
    assets = art_root / KIT
    drawings = assets / "textures/instruments"
    directory = assets / "exile_instruments"
    spec = read(directory / "cabinet.json")
    java = art_root / JAVA
    enum = (java / "InstrumentSprite.java").read_text()
    dies = {n.lower() for n in re.findall(r"\b([A-Z_]+)\(\d+,\s*\d+\)", enum)}
    detail, size = map(int, re.search(r"DETAIL = (\d+), SIZE = (\d+)", enum).groups())
    require(dimensions(drawings / "cabinet.png") == (528 * detail,330 * detail), "Chassis size")
    require(dimensions(drawings / "hardware.png") == (size,size), "Hardware sheet size")

    cuts = (java / "RackSprite.java").read_text()
    height = int(re.search(r"\bHEIGHT\s*=\s*(\d+)", cuts).group(1))
    eras = {"hearth", "mill", "foundry", "star"}
    require(set(spec["workmanship"]) == eras, "Missing era patterns")
    sheets = set()
    for era, profile in spec["workmanship"].items():
        require(era in spec["world"], f"Missing surface on {era}")
        require(profile["material"] in spec["materials"], f"Missing material on {era}")
        name = profile["sheet"]
        require(name.startswith("exile_core:textures/instruments/") and ".." not in name,
                f"Unknown shipped sheet on {era}")
        require(dimensions(assets / name.split(":",1)[1]) == (size,height), f"Wrong {era} sheet size")
        sheets.add(name)
    require(len(sheets) == len(eras), "Reuse of a physical sheet across shipped eras")
    banks = {"instruments": (shapes(java,"InstrumentRack.java","Face"), "dial"),
             "controls": (shapes(java,"ControlRack.java","Shape"), "switch")}
    available = {name: set() for name in banks}
    lang = read(assets / "lang/en_us.json")
    fittings = read(root / CORE / "resources/data/exile_core/exile/fittings/works.json")
    material = spec["materials"]
    event_names = {"press","click","release","start","snap","warning","seat","cycle"}
    for key, definition in material.items():
        require(set(definition["sounds"]) == event_names, f"Missing or unrecognized sound event on {key}")
    rigs, planned, stroke, roles, defaults, movement = {}, set(), set(), {}, set(), Counter()
    assemblies = sorted((directory / "assemblies").glob("*.json"))
    for path in assemblies:
        a = read(path)
        require(a.get("layout","standard") in spec["layouts"], f"No layout for {path}")
        require(a.get("material","era") in {"era", *material}, f"No material for {path}")
        for name, (expected, prefix) in banks.items():
            for row in bank(spec,a,name):
                shape = row["shape"]
                require(shape in expected, f"Bad {name} shape {shape} in {path}")
                title = row.get("title", f"exile_core.machine.{prefix}.{shape}")
                require(title in lang, f"Untranslated {title} in {path}")
                require(row.get("event","click") in event_names, f"Unknown sound in {path}")
                require(row.get("material","body") in {"body", *material}, f"Missing material in {path}")
                available[name].add(shape)
        for machine in a["machines"]:
            require(machine not in rigs, f"Repeated controller {machine}")
            rigs[machine] = a
        for role in a.get("hosts",[]):
            require(role not in roles, f"Repeated host {role}")
            if role.startswith("title/"):
                require(role.removeprefix("title/") in lang, f"Untranslated station role {role}")
            roles[role] = a
        for signature in a.get("signatures",[]):
            require(signature not in defaults, f"Repeated signature {signature}")
            defaults.add(signature)
        pins = [layer for layer in a["layers"] if "pin" in layer]
        linked = a.get("linkage", "none") != "none"
        require(len(pins) == int(linked), f"Expected one pin per linkage in {path}")
        moving = False
        for layer in a["layers"]:
            art = layer["art"]
            if ":" in art:
                namespace, name = art.split(":", 1)
                require(".." not in name and not name.startswith("/") and name.endswith(".png"), f"Unsafe art {art}")
                require(any(root.glob(f"mods/*/src/main/resources/assets/{namespace}/{name}")), f"Missing art {art}")
            else:
                require(art in dies, f"Unknown die {art} in {path}")
            kind = layer.get("motion", "fixed")
            movement[kind] += 1
            moving |= kind != "fixed"
        require(moving, f"No moving parts in {path}")

    for name,(expected,_) in banks.items():
        require(available[name] == expected, f"Unused {name} {sorted(expected - available[name])}")
    for path in root.glob("mods/*/src/main/resources/data/*/exile/multiblocks/*.json"):
        plan = read(path)
        form = plan.get("form")
        if form is None:
            key = plan["properties"]["plan"]["controller"]
        else:
            namespace = path.parents[2].name
            key = namespace + ":" + path.stem
            family = namespace + ":" + form.get("group",path.stem)
            require("control" in form, f"No plate on {key}")
            if "process" in form:
                require(fittings.get(key, fittings.get(family,{})).get("stroke"), f"No stroke track on {key}")
                stroke.add(key)
            if "signature" in form:
                require(form["signature"]["part"] in defaults, f"Missing signature fallback for {key}")
        require(key in rigs, f"No instruments for {key}")
        require(key not in planned, f"Repeated plan {key}")
        planned.add(key)
    require(not set(rigs) - planned, f"Stale instruments {sorted(set(rigs)-planned)}")
    linked = {key for key, rig in rigs.items() if rig.get("linkage", "none") != "none"}
    require(linked == stroke, f"Unmatched crank linkages {sorted(linked ^ stroke)}")
    for key in stroke:
        a = rigs[key]
        require(a["clock"]=="batch" and a["linkage"] in ("sieve","rod"), f"Disconnected crank {key}")
        drive = [e for e in bank(spec,a,"controls") if e["bind"] == "action.stroke"]
        require(len(drive)==1 and drive[0]["shape"] in ("crank","winder","plunger"), f"Missing handle {key}")
    require(rigs["exile_core:gravel_riddle"]["linkage"]=="sieve", "Riddle linkage")
    require(rigs["exile_core:sintering_furnace"]["firebox"], "Sintering viewport")
    require({"block/tconstruct:tinkers_anvil","block/tconstruct:scorched_anvil"} <= roles.keys(), "Missing smithy")
    posts = root / CORE / "resources/data/exile_core/exile/multiblocks/fortifications"
    expected = {f"title/exile_core.machine.post.{p.stem}" for p in posts.glob("*.json")}
    require(expected and expected == {r for r in roles if r.startswith("title/exile_core.machine.post.")},
            "Unmatched defense post monitors")
    require(all(k.split("/",1)[1] in lang for k in expected), "Missing post titles")
    require(all(not bank(spec, roles[k], "controls") for k in expected), "Command Post owns orders")
    print(f"Verified {len(planned)} plans, {len(stroke)} hand drives, {len(roles)} station bindings, "
          f"{len(defaults)} signature defaults and {len(assemblies)} assemblies.")
    count = len(re.findall(r"\b[A-Z_]+\(\d+,\s*\d+\)",cuts))
    print(f"{len(available['instruments'])} instrument and {len(available['controls'])} control shapes, "
          f"{count} moving cuts and housings.")
    print(f"{len(eras)} eras, {sum(map(len,available.values()))*len(eras)} physical variants, "
          f"{len(expected)} read-only defense posts.")
    print(f"{len(dies)} dies, {len(movement)} motion types, {len(material)} materials, "
          f"{len(material)*len(event_names)} sound bindings.")


if __name__ == "__main__":
    check()
