"""Read the same parts list for every frame and generate the field directions in en_us.

Usage: python3 tools/multiblocks/frame_stock.py --check
Checks the default material for an empty inventory. Existing tag alternatives still work.
The full acquisition test is check_frame_sources.py, which also reads the pack index.
"""
from argparse import ArgumentParser
from collections import Counter
import json
import engineering
from pathlib import Path
import re

import working_parts as parts
import frame_components as internals
import installation_stock as installation

HERE = Path(__file__).resolve().parent
LANG = parts.ASSETS / "lang/en_us.json"
PREFIX = "exile_core.ledger.source."
FRAME = "exile_core.ledger.frames."
WATER = "minecraft:water"
SKIP = {"air", "minecraft:air", "any"}
TOOL = "exile_tinkers:loose_stone"


def checked_pairs(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"repeated key {key}")
        result[key] = value
    return result


def load(path):
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=checked_pairs)


def frames(root=parts.ROOT):
    out = {}
    tables = load(root / internals.DATA.relative_to(internals.ROOT) / 'exile/frame_components.json')
    for path in sorted((root / "mods").glob("*/src/main/resources/data/*/exile/multiblocks/*.json")):
        if path.stem in out:
            raise ValueError(f"ambiguous plan {path.stem}")
        frame = load(path)
        row = tables.get(path.parents[2].name + ':' + path.stem)
        if row:
            if row["controller"] != frame["controller"] or any(
                frame["keys"].get(k) != v["base"] for k, v in row["slots"].items()
            ):
                raise ValueError(f"Rebuild frame_components.json for {path.stem}")
            frame["keys"].update({k:v["choices"] for k,v in row["slots"].items()})
        out[path.stem] = frame
    return out


def family(name, frame):
    return frame.get("form", {}).get("group", name)


def act(frame):
    if "act" in frame:
        return frame["act"]
    if "upgrades" in frame and "act" in frame["upgrades"]:
        return frame["upgrades"]["act"]
    return frame["properties"]["plan"]["act"]


def materials(frame):
    """Return actual carried items. A door occupies two cells. Water is surveyed on site."""
    counts = Counter("".join(row for layer in frame["layers"] for row in layer))
    out = Counter()
    for key, choices in frame["keys"].items():
        count = counts[key]
        item = choices[0] if isinstance(choices, list) else choices
        if item in SKIP or not count or item == WATER:
            continue
        if item.startswith("#"):
            raise ValueError("missing default for " + item)
        if item.endswith("_door"):
            if count % 2:
                raise ValueError(f"unpaired door {item}")
            count //= 2
        out[item] += count
    plan = frame.get("properties", {}).get("plan", {})
    if "controller" in plan:
        out[plan["controller"]] += 1
    return out


# Representative player stock for a feed that accepts a whole family.
EXAMPLES = {"#c:ingots/steel": "alloyed:steel_ingot"}


def runs(frame):
    return frame.get("properties", {}).get("catalysis", {}).get("routes", [])


def inputs(name, frame):
    stock = set(materials(frame))
    if frame.get("form"):
        stock.add(TOOL)
    process = frame.get("form", {}).get("process")
    if process:
        stock.add(process["input"])
    for run in runs(frame):
        stock.add(run["sample"])
        stock.add(EXAMPLES.get(run["feed"], run["feed"]))
        if "catalyst" in run:
            stock.add(run["catalyst"])
    if name in ("storehouse", "factory_hall"):
        stock.update(v["blocks"] for v in frame["addons"].values())
    if any(opt == WATER or isinstance(opt, list) and WATER in opt for opt in frame["keys"].values()):
        stock.add(WATER)
    return stock


SERVICE_DATA = parts.DATA / "exile"
EYE = "create:content_observer"
FIRST_CORE = "exile_core:brass_machine_core"


def extensions(plans):
    """Optional equipment has its own build date. No cap delays the base machine.
    The first row of a yard stands beyond the core, the observer facing the host.
    """
    services = load(SERVICE_DATA / "machine_services/main.json")
    yards = load(SERVICE_DATA / "service_yards/structures.json")
    profiles = load(SERVICE_DATA / "fittings/works.json")
    needs = {"job:port": {EYE, FIRST_CORE}}
    if FIRST_CORE not in services["tiers"]:
        raise ValueError("missing entry grade for service cores")
    for item in [*services["tiers"], *services["bridges"], "minecraft:lever"]:
        needs["service:" + item] = {EYE, item, FIRST_CORE}
    for key, spec in services["assemblies"].items():
        needs["cap:" + key] = {"job:port", spec["cap"]}
    hosts = {}
    for name, frame in plans.items():
        model = frame.get("form", {}).get("model")
        ns = model.split(":")[0] if model else "exile_core"
        host = ns + ":" + family(name, frame)
        size = sum(materials(frame).values())
        hosts[host] = min(hosts.get(host, (size, name)), (size, name))
    for host, profile in profiles.items():
        base = "frame:" + hosts[host][1]
        for mount in profile.get("mounts", []):
            key = "mount:" + host + "/" + mount["role"]
            needs.setdefault(key, {base}).add(mount["block"])
    for host, yard in yards.items():
        base = "frame:" + hosts[host][1]
        name = yard["assembly"]
        if not any(host in services["groups"][g] for g in services["assemblies"][name]["groups"]):
            raise ValueError(f"unsupported yard {host} / {name}")
        needs["yard:" + host] = {base, "cap:" + name, *materials(yard)}
    for path in sorted((SERVICE_DATA / "bays").glob("*.json")):
        for role, module in load(path).items():
            if path.stem not in plans:
                raise ValueError("orphan expansion " + str(path))
            needs[f"bay:{path.stem}/{role}"] = {"frame:" + path.stem, *materials(module)}
    return needs


def part_rows():
    labels = {"crafting_stump": "crafting stump", "workbench": "Workbench",
              "engineering_bench": "Engineering Bench", "grand_assembly_table": "Grand Assembly Table"}
    for machine, row, age in parts.records():
        part = row["id"]
        brief = row["role"]
        station = parts.station(age)
        if engineering.station(part, station) == "grand_assembly_table":
            station = "grand_assembly_table"
        target = row.get("machine_name", machine.replace("_", " ").title())
        yield parts.identifier(part), {
            "recipe": parts.identifier(parts.recipe_path(age, part)),
            "hint": f"Make this at the {labels[station]} for the {target}. {brief}"
        }

    for machine, age, part, spec, _, _ in internals.recipes(internals.catalog()[1]):
        station = parts.station(age)
        station = engineering.station(part, station)
        benefit = internals.EFFECT[spec["effect"]]
        target = internals.title(machine)
        hint = (f"Each tuned part adds a share of the 25% {benefit} bonus." if part.startswith("tuned_")
                else f"Fit here or tune it first for more {benefit}.")
        yield parts.identifier(part), {
            "recipe": parts.identifier(parts.recipe_path(age, part)),
            "hint": f"Make this at the {labels[station]} for the {target}. {hint}"
        }

    yield from installation.part_rows()


def sources():
    routes = load(HERE / "frame_sources.json")
    for key, record in part_rows():
        if key in routes:
            raise ValueError("working part already has a source: " + key)
        routes[key] = record
    return routes


def supplies():
    """Additional process materials. Keep explicit plan sources independent of test kit contents."""
    return load(HERE.parent / "diegetics" / "supplies.json")


def all_directions(routes):
    other = supplies()
    if overlap := routes.keys() & other.keys():
        raise ValueError(f"More than one source of truth for {sorted(overlap)}")
    return {**routes, **other}


def dictionary(routes):
    messages = {FRAME + "current": "Keep the current in place. Build around the marked water spaces.",
                FRAME + "hand_tip": "* Finish these spaces by hand. The Fish Weir needs running water. Check openings and supports."}
    for m, row, age in parts.records():
        messages["block.exile_core." + row["id"]] = row["name"]
        messages["item_text.exile_core." + row["id"] + ".does"] = row["role"]
    for _, _, name, _, _, _ in internals.recipes(internals.catalog()[1]):
        messages["block.exile_core." + name] = internals.title(name)
    for item, route in sorted(all_directions(routes).items()):
        if not re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", item):
            raise ValueError(item)
        hint = route["hint"]
        if not hint.endswith(".") or "\n" in hint or len(hint) > 180:
            raise ValueError(f"{item} needs a short sentence, got {hint!r}")
        messages[PREFIX + item.replace(":", ".")] = hint
    return messages


def translated(existing, messages):
    """Keep the hand-edited language file stable, even while other pages change."""
    anchor = '  "' + FRAME + 'search":'
    if existing.count(anchor) != 1:
        raise ValueError("expected a single frame search label")
    lines = []
    for line in existing.splitlines(keepends=True):
        found = re.match(r'  "([^"]+)":', line)
        if found and (found[1] in messages or found[1].startswith(PREFIX)):
            continue
        if line.startswith(anchor):
            for key, value in messages.items():
                lines.append(f'  "{key}": {json.dumps(value, ensure_ascii=False)},' + "\n")
        lines.append(line)
    result = "".join(lines)
    data = json.loads(result)
    if not all(data.get(key) == text for key, text in messages.items()):
        raise ValueError("a later translation would hide a field direction")
    return result


def check_routes(routes, plans):
    for name, plan in plans.items():
        missing = inputs(name, plan) - set(routes)
        if missing:
            raise ValueError(f"{name} has no field directions for {sorted(missing)}")
    for key, terms in extensions(plans).items():
        missing = {v for v in terms if not v.startswith(("frame:", "job:", "cap:")) and v not in routes}
        if missing:
            raise ValueError(f"{key} missing service stock {sorted(missing)}")
    for item, row in routes.items():
        if ("recipe" in row) == ("action" in row):
            raise ValueError(f"{item} needs one route")
        for key in row.get("requires", []) + row.get("choose", []):
            if not key.startswith(("frame:", "job:")) and key not in routes:
                raise ValueError(f"{item} needs a route for {key}")


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    options = parser.parse_args()
    routes = sources()
    plans = frames()
    check_routes(routes, plans)
    old = LANG.read_text(encoding="utf-8")
    new = translated(old, dictionary(routes))
    if new != old:
        if options.check:
            raise SystemExit("Run tools/multiblocks/frame_stock.py to refresh the Ledger")
        LANG.write_text(new, encoding="utf-8")
    print(f"{len(plans)} layouts, {len(all_directions(routes))} field directions, {len(parts.FIT)} working parts")


if __name__ == "__main__":
    main()
