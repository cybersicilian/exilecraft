#!/usr/bin/env python3
"""Generate the Systema (every mob's and plant's scientific name) from three tables.

  genera.csv   genus,kingdom,class,order,family     (animals, plants and fungi share one tree)
  species.csv  entity,taxon,forms   (forms: suffixes of entities that share the taxon, e.g. a butterfly's
                                     "_caterpillar _chrysalis _egg")
  flora.csv    ids,name,taxon,found (the herbarium: every item or block of one plant, its common name and
                                     where it grows)

Writes Exile Core's data/exile_core/exile/taxonomy/genera.json, species/<namespace>.json and
flora/<namespace>.json, which libs/exile-rules' Systema reads (its tests check the shipped tree). Usage:

  python3 tools/bestiary/gen_systema.py              write the JSON
  python3 tools/bestiary/gen_systema.py --check      exit 1 if the JSON is stale
  python3 tools/bestiary/gen_systema.py --coverage pack-run/server/mods [more dirs or jars]
                                                     list mobs (entities with a spawn egg) in those jars
                                                     that have no name
"""
import csv
import json
import re
import sys
import zipfile
from collections import defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/taxonomy"
NAME = re.compile(r"[A-Z][a-z]+ [a-z]+(-[a-z]+)?( [a-z]+(-[a-z]+)?)?")
# Entities with a spawn egg that are not creatures, so the coverage check skips them.
NOT_MOBS = {
    "create_addon:sit": "a seat",
    "create_addon:potato_entity": "a seat",
}


def load():
    with open(HERE / "genera.csv", newline="") as f:
        genera = {r["genus"]: [r["kingdom"], r["class"], r["order"], r["family"]] for r in csv.DictReader(f)}
    species, problems = defaultdict(dict), []
    with open(HERE / "species.csv", newline="") as f:
        for r in csv.DictReader(f):
            ns, _, path = r["entity"].partition(":")
            taxon = r["taxon"].strip()
            if not NAME.fullmatch(taxon):
                problems.append(f"{r['entity']}: '{taxon}' is not 'Genus species [subspecies]'")
            elif taxon.split()[0] not in genera:
                problems.append(f"{r['entity']}: genus {taxon.split()[0]} is not in genera.csv")
            for p in [path] + [path + s for s in (r["forms"] or "").split()]:
                if p in species[ns]:
                    problems.append(f"{ns}:{p} is named twice")
                species[ns][p] = taxon
    return genera, species, problems


def load_flora(genera):
    """Item or block id -> taxon, by namespace, from flora.csv."""
    flora, problems = defaultdict(dict), []
    with open(HERE / "flora.csv", newline="") as f:
        for r in csv.DictReader(f):
            taxon = r["taxon"].strip()
            if not NAME.fullmatch(taxon):
                problems.append(f"{r['name']}: '{taxon}' is not 'Genus species [subspecies]'")
            elif taxon.split()[0] not in genera:
                problems.append(f"{r['name']}: genus {taxon.split()[0]} is not in genera.csv")
            for ident in r["ids"].split():
                ns, _, path = ident.partition(":")
                if path in flora[ns]:
                    problems.append(f"{ident} is named twice in flora.csv")
                flora[ns][path] = taxon
    return flora, problems


def render(genera, species, flora=None):
    files = {OUT / "genera.json": dict(sorted(genera.items()))}
    for ns, names in species.items():
        files[OUT / "species" / f"{ns}.json"] = dict(sorted(names.items()))
    for ns, names in (flora or {}).items():
        files[OUT / "flora" / f"{ns}.json"] = dict(sorted(names.items()))
    return {p: json.dumps(v, indent=2, ensure_ascii=False) + "\n" for p, v in files.items()}


def mobs_in(paths):
    """Entity ids that have a spawn egg in the jars' en_us lang files: the pack's definition of a mob."""
    found = set()
    jars = [j for p in map(Path, paths) for j in ([p] if p.suffix == ".jar" else sorted(p.glob("*.jar")))]
    for jar in jars:
        try:
            z = zipfile.ZipFile(jar)
        except zipfile.BadZipFile:
            continue
        for n in z.namelist():
            if not re.fullmatch(r"assets/[^/]+/lang/en_us\.json", n):
                continue
            try:
                lang = json.loads(z.read(n).decode("utf-8", "ignore"))
            except ValueError:
                continue
            ents = {k[len("entity."):].replace(".", ":", 1) for k in lang if k.startswith("entity.") and k.count(".") == 2}
            for k in lang:
                m = re.fullmatch(r"item\.([^.]+)\.(?:spawn_egg_(.+)|(.+?)(?:_spawn_egg|_se))", k)
                if m:
                    e = f"{m.group(1)}:{m.group(2) or m.group(3)}"
                    if e in ents:
                        found.add(e)
    return found, {j.name for j in jars}


def main(argv):
    genera, species, problems = load()
    flora, flora_problems = load_flora(genera)
    problems += flora_problems
    for p in problems:
        print("problem:", p)
    files = render(genera, species, flora)
    if "--coverage" in argv:
        mobs, _ = mobs_in(argv[argv.index("--coverage") + 1:])
        named = {f"{ns}:{p}" for ns, names in species.items() for p in names}
        unnamed = sorted(mobs - named - NOT_MOBS.keys())
        print(f"{len(mobs)} mobs with spawn eggs in the scanned jars; {len(unnamed)} without a name")
        for e in unnamed:
            print("  unnamed:", e)
        return 1 if unnamed or problems else 0
    if "--check" in argv:
        stale = [p for p, text in files.items() if not p.exists() or p.read_text() != text]
        extra = [p for d in ("species", "flora") if (OUT / d).exists() for p in (OUT / d).glob("*.json") if p not in files]
        for p in stale + extra:
            print("stale:", p.relative_to(ROOT))
        return 1 if stale or extra or problems else 0
    if problems:
        return 1
    for d in ("species", "flora"):
        (OUT / d).mkdir(parents=True, exist_ok=True)
        for p in (OUT / d).glob("*.json"):
            if p not in files:
                p.unlink()
    for p, text in files.items():
        p.write_text(text)
    print(f"wrote {len(genera)} genera, {sum(map(len, species.values()))} creature names in {len(species)} namespaces"
          f" and {sum(map(len, flora.values()))} plant ids in {len(flora)} namespaces")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
