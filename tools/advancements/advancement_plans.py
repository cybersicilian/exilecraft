"""Link the Ledger to a server-supplied family without shipping layouts in the planner."""
from fnmatch import fnmatchcase
import json
from pathlib import Path

FORMED = "exile_core:formed"
WORKED = "exile_core:worked_frame"


def catalog(root: Path) -> dict[str, tuple[str, int]]:
    layouts = {}
    for path in root.glob("mods/*/src/main/resources/data/*/exile/multiblocks/**/*.json"):
        folder = next(p for p in path.parents if p.name == "multiblocks")
        name = path.relative_to(folder).with_suffix("").as_posix()
        data = json.loads(path.read_text(encoding="utf-8"))
        namespace = folder.parents[1].name
        family = data.get("form", {}).get("group") or name
        act = data.get("act", data.get("upgrades", {}).get("act", 1))
        layouts[f"{namespace}:{name}"] = (f"{namespace}:{family}", act)
    return layouts


def attach(root: str, tabs: list[dict], routes: dict, problems: list[str]) -> None:
    """Resolve size globs and mirrored variants. Never choose between unrelated builds."""
    layouts = catalog(Path(root))
    for tab in tabs:
        for key, node in tab["nodes"].items():
            step = f"{tab['mod']}:{tab['tab']}/{key}"
            if step not in routes:
                continue
            targets = set()
            if "plan" in node:
                if node["plan"] not in layouts:
                    problems.append(f"{step}: unknown plan {node['plan']}")
                    continue
                targets.add(layouts[node["plan"]])
            for c in node.get("criteria", []):
                event = c.get("trigger")
                if c["kind"] != "hint" or event not in (FORMED, WORKED, "exile_core:commissioned"):
                    continue
                for pattern in c.get("match", "").split("|"):
                    pattern = pattern.strip()
                    if pattern in ("", "*"):
                        continue
                    matches = {pair for layout, pair in layouts.items()
                               if fnmatchcase(layout, pattern) or event == WORKED and fnmatchcase(pair[0], pattern)}
                    if not matches:
                        problems.append(f"{step}: no plan matches {pattern}")
                    targets.update(matches)
            if len(targets) == 1:
                family, act = targets.pop()
                routes[step]["plan"] = {"family": family, "act": act}
        if "plan_step" in tab:
            prefix = f"{tab['mod']}:{tab['tab']}/"
            example = routes.get(prefix + tab["plan_step"], {})
            plan = example.get("plan")
            if not plan or plan["act"] != tab.get("act"):
                problems.append(f"{prefix}root: expected a build from this act at {tab['plan_step']}")
            else:
                routes[prefix + "root"]["plan"] = {**plan, "title": example["title"]}
    # A route pointing to exactly one objective can offer the same shortcut.
    for step, route in routes.items():
        if "/route_" not in step or "plan" in route:
            continue
        refs = route.get("links", {}).get("c0", [])
        if len(refs) == 1 and (plan := routes.get(refs[0], {}).get("plan")):
            route["plan"] = plan
