#!/usr/bin/env python3
"""Check the approved .11 matrices against each other and local source. No game or paid services."""
import argparse
from collections import Counter, defaultdict
import csv
import json
from pathlib import Path
from catalog import compile_catalog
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


# Direct source anchors only. Each row retains its own unverified outcome and negative control.
# A shared anchor is evidence of wiring, never evidence of acceptance.
ANCHORS = {
    "1 46 T22": ("ToolPlans", "ShardBath.carry("),
    "7 44": ("VesselTraits", "Experiments.strike("),
    "14 16 T08": ("ToolCorrosion", "ComponentMaterials.of("),
    "18 41": ("Experiments", "facing.apply("),
    "19 T09": ("HeadFacings", "ComponentMaterials.at("),
    "25 61": ("MaterialBlocks", "FormedParts.originalState("),
    "29 58": ("MaterialBlocks", "m.fractureWork("),
    "28": ("Wildfires", ".dampFuel("),
    "42": ("Discovery", "model.forward("),
    "43": ("Experiments", "archive.note("),
    "47 48": ("MakeupData", "catalog.material("),
    "49 50 52": ("RoomClimates", "shell.coverage()"),
    "53 T18": ("BurrowingModifier", "MaterialBlocks.workHardness("),
    "54 56": ("WallResistanceMixin", "MaterialBlocks.blast("),
    "62": ("RoomClimates", "MaterialBlocks.surface("),
    "55": ("MaterialBlocks", "look.hasFacade("),
    "59": ("MaterialBlocks", ".canLine("),
    "60": ("FrameComponent", "materials.casingLoss("),
    "64 T32": ("Scan", "MaterialBlocks.exposed("),
    "T04": ("PartState", "Forged.CODEC.encodeStart("),
    "T05": ("ForgedTools", "PartState.surface("),
    "T06": ("StationWork", "PartState.replaceFromVise("),
    "T07": ("Salvage", "PartState.recover("),
    "T12": ("AnglingModifier", "limb.flex("),
    "T13": ("Conduction", "part.conductivity("),
    "T14": ("MaterialResists", ".thermalLoss("),
    "T20": ("GunWear", "build.barrel().materialId("),
    "T24": ("Experiments", "GoggleSight.sees("),
}

# These are existing owners, including gates an extension must not bypass.
# They are tracked separately from .11 integration and unimplemented proposals.
NATIVE = {
    "3": ("RuneMaterials", "int delay("),
    "5": ("VesselTraits", "if (nativeTrait || socket) leap("),
    "6": ("WandParts", "if (has(QUARTZ_SOCKET))"),
    "8": ("Backlash", "salted("),
    "9": ("SaltLineBlock", "level.isRainingAt("),
    "11": ("ResonanceFluidHandler", "unit.fillable("),
    "12": ("ResonanceCell", "Automata.setCharge("),
    "13": ("WorkpieceBlockEntity", "ForgeTable.Treatment.QUENCH"),
    "35": ("Evaporation", "Boil boil("),
    "10": ("ResonanceGrid", "route("),
    "15": ("Corrosion", "int wear("),
    "17": ("FittingEffects", "damage("),
    "21": ("Breaker", "trips("),
    "31": ("HydroactiveMetals", "react("),
    "32": ("Electrolysis", "powered("),
    "33": ("GasWashPlant", "acidYield("),
    "34": ("Catalysis", "mayInstall("),
    "38": ("PhotoFixing", "tick("),
    "T01": ("FieldTools", "plan.finish("),
    "T02": ("MoldPour", "fluidOf("),
    "T03": ("SmelteryUpgrades", "footprint("),
    "T10": ("TinkersWield", "HeadMaterials.anyHeadIn("),
    "T11": ("WeatheringTools", "handler, item, stack"),
    "T15": ("LeadLining", "lined("),
    "T16": ("BreathingTank", "TANK_HELPER.setFluid("),
    "T17": ("AnchorBoots", "worn("),
    "T19": ("BandolierThrow", "launch("),
    "T21": ("SunfedModifier", "getMeleeDamage("),
    "T23": ("GemStaffCasting", "imbued("),
    "T25": ("Passkey", "turn("),
    "T26": ("GemSetting", "gemStack().copy("),
    "T27": ("ApothBridge", "syncSockets("),
    "T28": ("TinkersBuilds", "dress("),
    "T29": ("TinkersWares", "make("),
    "T30": ("StarforgeTransfer", "transfer("),
    "T31": ("HeirloomPlans", "donor("),
}


def receipts(cases, probes):
    rows = {}
    for ref, row in {**cases, **probes}.items():
        tool = ref.startswith("T")
        rows[ref] = dict(surface=row[1], properties=row[6 if tool else 4].split(),
                         startingPoint=row[2 if tool else 3], check=row[4 if tool else 6],
                         control=row[5 if tool else 7], gameplay="unverified", anchor=None, evidence="open",
                         pureRules="unverified", serverWiring="unverified")
    sources = defaultdict(list)
    for root in (TINKERS/"java", CORE/"java", RULES):
        for path in root.rglob("*.java"):
            sources[path.stem].append(path)
    for refs, (owner, token) in list(ANCHORS.items()) + list(NATIVE.items()):
        hits = [str(path.relative_to(ROOT)) + ":" + str(n)
                for path in sources[owner] for n, line in enumerate(path.read_text().splitlines(), 1)
                if token in line and not line.lstrip().startswith(("//","*"))]
        if not hits:
            raise ValueError(f"Missing source anchor {owner} {token} for {refs}")
        for ref in refs.split():
            if rows[ref]["anchor"] is not None:
                raise ValueError(f"Duplicate source anchor for {ref}")
            rows[ref]["anchor"] = hits
            rows[ref]["evidence"] = "integration" if refs in ANCHORS else "existing owner"
    return rows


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
    catalog = json.loads((RESOURCES / "data/exile_core/exile/makeup/structures.json").read_text())
    if catalog != compile_catalog():
        raise ValueError("Run python3 tools/materials/catalog.py --write")
    forms, stock, bills = (catalog[k] for k in ("forms","stock","assemblies"))
    for part, parent in stock.items():
        if part in makeup or parent not in makeup or part not in forms:
            raise ValueError(f"Check stock fallback {part} from {parent}")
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
    known = profiles.intersection(makeup.keys() | stock.keys())
    coverage = {}
    for product, bill in bills.items():
        fixed, slots = bill["fixed"], bill["slots"]
        if not 0 < slots <= 36 or sum(fixed.values())>slots or any(n<=0 for n in fixed.values()):
            raise ValueError(f"Invalid recipe count for {product}")
        count = sum(n for part,n in fixed.items() if part in known)
        coverage[product] = {"candidates":count, "slots":slots,
                             "status":"full" if count==slots else "partial" if count else "unknown"}
    specs = CORE / "java/com/cybersicilian/exile_core/multiblock/form/FrameParts.java"
    tuned = {"exile_core:"+name for name in re.findall(r'new Spec\("([a-z0-9_]+)"', specs.read_text())}
    if not tuned or tuned-coverage.keys():
        raise ValueError(f"Missing tuned component bills {tuned-coverage.keys()}")
    patterns = defaultdict(set)
    for path in (RESOURCES / "data/exile_core/exile/multiblocks").rglob("*.json"):
        for spec in json.loads(path.read_text()).get("keys", {}).values():
            for member in spec if isinstance(spec, list) else [spec]:
                if not isinstance(member, str) or ":" not in member:
                    continue
                reason = ("tag requires live registry" if member.startswith("#") else
                          "profile candidate" if member in known else
                          "bill "+coverage[member]["status"] if member in coverage else
                          "form unresolved" if member in makeup else "makeup unresolved")
                patterns[reason].add(member)
    case_receipts = receipts(cases, probes)
    property_receipts = {
        key: {"name": row[2], "cases": [ref for ref, receipt in case_receipts.items()
                                            if key in receipt["properties"]],
              "pureRules": "unverified", "serverWiring": "unverified", "gameplay": "unverified"}
        for key, row in properties.items()
    }
    return dict(properties=len(properties), interactions=len(cases), tinkers=len(probes),
                unreferenced=sorted(properties.keys()-refs.keys()), makeupRows=len(makeup),
                makeupByNamespace=dict(Counter(k.split(":")[0] for k in makeup)),
                controls=FAMILIES, profileWithoutBase=sorted(profiles-makeup.keys()-stock.keys()),
                stockFallbacks=len(stock), bills=coverage, receipts=case_receipts,
                propertyReceipts=property_receipts,
                sourceLeads=leads, consumers={k: sorted(v) for k, v in consumers.items()},
                tunedFrames=dict(Counter(coverage[part]["status"] for part in sorted(tuned))),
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
            elif k == "receipts":
                print("Evidence",dict(Counter(row["evidence"] for row in v.values())))
                print("Needs direct evidence", " ".join(key for key,row in v.items() if not row["anchor"]))
            elif k == "propertyReceipts":
                print("Property receipts", len(v), "(rule, wiring and gameplay evidence unverified)")
            elif k == "bills":
                print("Bill candidates",dict(Counter(b["status"] for b in v.values())))
            elif k == "sourceLeads":
                print("No exact source class lead", [key for key, values in v.items() if not values])
            elif k not in ("controls", "makeupByNamespace"):
                print(k, v)
        print("Source inventory only. Live registry, loaded datapacks and gameplay require separate checks.")
