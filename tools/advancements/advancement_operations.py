"""Make every size of a machine share one localized first run, independent of credit."""
import json
from pathlib import Path

FIELDS = ("supply", "run", "result")
NAMES = {"minecraft:redstone": "Cinnabar Dust", "exile_core:timer_1s": "1 Second Timer",
         "minecraft:ender_eye": "Eye of Ender", "minecraft:quartz": "Nether Quartz"}


def label(item):
    return NAMES.get(item, item.split(":")[1].replace("_", " ").title())


def stroke(name, job, purpose):
    feed = f"{job['cost']} × {label(job['input'])}"
    if "effect" in job:
        seconds = job["seconds"]
        time = f"{seconds} s" if seconds % 60 else f"{seconds // 60} min"
        result = f"{label(job['effect'])} for {time}"
        delivery = "Stand on the patient plate if fitted. Wait for the effect to wear off before repeating."
    else:
        result = f"{job['count']} × {label(job['output'])}"
        delivery = "Check your inventory or the output chute. Wait for the gauge to refill."
    if name in ("exile_core:gravel_riddle", "exile_core:pulp_beater", "exile_core:rocker_box", "exile_core:arrastra"):
        drive = "Use the stack by hand. With a Hand Crank fitted, load the inlet and turn the crank empty-handed."
        delivery = "Empty the tray or chute between products. A shaft can automate later batches."
    else:
        drive = "Set Run and use the stack in your main hand. No motor needed. Keep the moving parts clear."
    return dict(supply=f"{feed} → {result}.", run=drive, result=f"{delivery} {purpose}")


def next_routes(folder):
    """One early route per station. The core's book checks the live pack and quotes the bill."""
    jobs = [job for path in sorted(folder.glob("*.json"))
            for job in json.loads(path.read_text()).values()]
    choices = {}
    for job in sorted(jobs, key=lambda j: (j["act"], j["kind"] != "PRODUCT", len(j["steps"]))):
        for alternatives in job["steps"]:
            for host in alternatives:
                choices.setdefault(host, job)
    return choices


def attach(root, tabs, routes, lang, problems):
    root = Path(root)
    data = json.loads((root / "tools/advancements/operations.json").read_text())
    native = json.loads((root / "tools/advancements/installation_operations.json").read_text())
    assets = root / "mods/exile-core/src/main/resources/assets/exile_core"
    for row in json.loads((assets / "installations.json").read_text()):
        # Recipes can list alternate finishes of one installation (e.g. the Dark Altar).
        variants = {row["host"]} if row.get("host") else set(row["recipes"].values())
        matches = variants.intersection(native)
        if len(matches) != 1:
            problems.append(f"Expected one operating guide for {row['name']}")
        else:
            native[matches.pop()]["supply"] = row["note"]
    data.update(native)
    hosts = {f"{tab['mod']}:{tab['tab']}/{key}": node["operates"]
             for tab in tabs for key, node in tab["nodes"].items() if "operates" in node}
    recipes = {}
    for path in root.glob("mods/*/src/main/resources/data/*/exile/multiblocks/**/*.json"):
        form = json.loads(path.read_text()).get("form", {})
        if job := form.get("process"):
            name = path.parents[2].name + ":" + form.get("group", path.stem)
            if recipes.setdefault(name, job) != job:
                problems.append(f"{name}: sizes disagree on the first batch")
    for name, job in recipes.items():
        if isinstance(data.get(name), str):
            data[name] = stroke(name, job, data[name])
    jobs = next_routes(assets.parents[1] / "data/exile_core/exile/production_routes")
    used = set()
    for step, route in routes.items():
        if step.endswith("/root"):
            continue
        name = route.get("plan", {}).get("family") or hosts.get(step)
        if not name and "/route_" in step:
            # Required route nodes come from the spine. Resolve their named controller first.
            name = route["icon"] if route["icon"] in native else None
            refs = route.get("links", {}).get("c0", [])
            if not name and len(refs) == 1:
                name = hosts.get(refs[0])
        if not name:
            continue
        words = data.get(name)
        if not isinstance(words, dict) or set(words) != set(FIELDS) or not all(words.values()):
            problems.append(f"{step}: incomplete first run for {name}")
            continue
        used.add(name)
        prefix = "exile_core.adv.operation." + name.replace(":", ".").replace("/", ".")
        route["operation"] = prefix
        for key in FIELDS:
            lang["exile_core"][prefix + "." + key] = words[key]
        if job := jobs.get(name):
            lang["exile_core"][prefix + ".next"] = (
                f"Act {job['act']} · {job['name']}. Use a book on the Machine Core to check the route. "
                "See Working the Line in Act 2.")
    for name in sorted(set(data) - used):
        problems.append(f"No advancement teaches {name}")
