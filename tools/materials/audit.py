#!/usr/bin/env python3
"""Check the approved .11 matrices against each other and local source. No game or paid services."""
import argparse
from collections import Counter, defaultdict
import csv
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "docs/materials"
CORE = ROOT / "mods/exile-core/src/main"
TINKERS = ROOT / "mods/exile-tinkers/src/main"
RULES = ROOT / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules"
RESOURCES = CORE / "resources"
FAMILIES = {
    "silica": ("Si O", "glass quartz_block quartz_pillar sandstone"),
    "aluminosilicate": ("Al Si O", "clay bricks terracotta"),
    "metal": ("Cu", "copper_block weathered_copper oxidized_copper"),
}


def rows(name, width, ids):
    with (DOC / (name + ".tsv")).open(encoding="utf8") as stream:
        data = list(csv.reader(stream, delimiter="\t"))
    if any(len(row) != width or not all(row) for row in data):
        raise ValueError(f"{name} contains a missing field")
    content = {row[0]: row for row in data[1:]}
    if set(content) != set(ids) or len(content) != len(data) - 1:
        raise ValueError(f"Unexpected or duplicate {name} IDs")
    return content


def audit():
    properties = rows("properties", 8, [f"{k}{i:02}" for k, n in
        zip("CMTFEORAB", (8, 8, 6, 4, 5, 3, 8, 9, 12)) for i in range(1, n + 1)])
    cases = rows("interactions", 9, map(str, range(1, 65)))
    probes = rows("tinkers", 7, [f"T{i:02}" for i in range(1, 33)])
    refs = Counter()
    for data, column in ((cases, 4), (probes, 6)):
        for key, row in data.items():
            refs.update(row[column].split())
            missing = set(row[column].split()) - properties.keys()
            if missing:
                raise ValueError(f"{key} uses unknown properties {missing}")

    makeup = json.loads((RESOURCES / "assets/exile_core/makeup.json").read_text())["items"]
    source = (RULES / "matter/Material.java").read_text()
    profiles = set(re.findall(r'"(minecraft:[a-z_]+)"', source)) - {"minecraft:waxed_"}
    forms = json.loads((RESOURCES / "data/exile_core/exile/makeup/structures.json").read_text())["forms"]
    for block, form in forms.items():
        if not re.search(r"\b" + form + r"\(", source):
            raise ValueError(f"Unknown form {form} on {block}")
    profiles.update(forms)
    for family, (formula, members) in FAMILIES.items():
        for member in members.split():
            key = "minecraft:" + member
            if key not in profiles or makeup.get(key) != formula:
                raise ValueError(f"{family} control changed at {key}: {makeup.get(key)}")
    files = {p.stem for p in (TINKERS / "java").rglob("*.java")}
    leads = {k: sorted(files.intersection(re.findall(r"[A-Z][A-Za-z0-9]+", row[2])))
             for k, row in probes.items()}
    consumers = defaultdict(list)
    for path in (TINKERS / "java").rglob("*.java"):
        content = path.read_text()
        for token in ("getMaterials(", "getPersistentData(", "ToolStack.from(", "withMaterial(",
                      "ForgedTools.apply(", "ShardBath.", "MaterialRegistry.", "HeadFacings."):
            if token in content:
                consumers[token].append(str(path.relative_to(TINKERS)))
    patterns = defaultdict(set)
    for path in (RESOURCES / "data/exile_core/exile/multiblocks").rglob("*.json"):
        for spec in json.loads(path.read_text()).get("keys", {}).values():
            for member in spec if isinstance(spec, list) else [spec]:
                if not isinstance(member, str) or ":" not in member:
                    continue
                reason = ("tag requires live registry" if member.startswith("#") else
                          "profile candidate" if member in profiles and member in makeup else
                          "form unresolved" if member in makeup else "makeup unresolved")
                patterns[reason].add(member)
    return dict(properties=len(properties), interactions=len(cases), tinkers=len(probes),
                unreferenced=sorted(properties.keys()-refs.keys()), makeupRows=len(makeup),
                makeupByNamespace=dict(Counter(k.split(":")[0] for k in makeup)),
                controls=FAMILIES, profileWithoutBase=sorted(profiles-makeup.keys()),
                sourceLeads=leads, consumers={k: sorted(v) for k, v in consumers.items()},
                construction={k: sorted(v) for k, v in patterns.items()})


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    report = audit()
    if args.json:
        print(json.dumps(report, indent=2, sort_keys=True))
    else:
        for k, v in report.items():
            if k in ("consumers", "construction"):
                print(k, {key: len(values) for key, values in v.items()})
            elif k == "sourceLeads":
                print("No exact source class lead", [key for key, values in v.items() if not values])
            elif k not in ("controls", "makeupByNamespace"):
                print(k, v)
        print("Source inventory only. Live registry, loaded datapacks and gameplay require separate checks.")
