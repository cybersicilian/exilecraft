"""Stage a new-world spacing trial or audit saved starts and walked routes (#3751).

    python3 -B tools/worldgen/roadside_trial.py stage NEW_PACK_DIRECTORY
    python3 -B tools/worldgen/roadside_trial.py survey WORLD [SECOND_WORLD]
    python3 -B tools/worldgen/roadside_trial.py walk BASE.json TRIAL.json

Stage creates only a datapack. Enable it above the wilderness data in the
second fresh world. Use matching seeds and routes. The exclusion tests placement
candidates, including ones vetoed by terrain. Saved pairs describe actual starts
and cannot predict exactly which other camps the game will omit.
Walk files contain seed, route, length (blocks) and stops. Each stop has id,
at (blocks along the walk) and kind (chest, route, lesson, other).
"""
import argparse
from collections import Counter
import json
import math
from pathlib import Path

from wayworks_audit import ROOT, read_nbt, saved_starts

CAMP = "exile_wilderness:wayworks_camp"
TOWER = "exile_wilderness:wayworks_tower"
RADIUS = 8
SETS = Path("data/exile_wilderness/worldgen/structure_set")
DATA = Path(ROOT) / "mods/exile-wilderness/src/main/resources"
MEDIUM = Path(ROOT) / "datapacks/exile-progression/data/trek/worldgen/structure_set/overworld/medium.json"


def stage(out):
    def single(name, expected):
        data = json.loads((DATA / SETS / (name + ".json")).read_text())
        if [v["structure"] for v in data["structures"]] != [expected] or "exclusion_zone" in data["placement"]:
            raise ValueError(f"Review changed set {name} before layering exclusions")
        return data

    camp = single("wayworks_camps", CAMP)
    single("wayworks_towers", TOWER)
    camp["placement"]["exclusion_zone"] = dict(other_set=TOWER + "s", chunk_count=RADIUS)
    meta = json.loads((Path(ROOT) / "datapacks/exile-world/pack.mcmeta").read_text())
    meta["pack"]["description"] = "Exilecraft field trial • Quiet stretches between Wayworks sites"
    out.mkdir()
    (out / SETS).mkdir(parents=True)
    for path, content in [(out / "pack.mcmeta", meta), (out / SETS / "wayworks_camps.json", camp)]:
        path.write_text(json.dumps(content, indent=2) + "\n")


def summarize(rows):
    rows = list(rows)
    towers = [(x, z) for key, x, z in rows if key == TOWER]
    camps = [(x, z) for key, x, z in rows if key == CAMP]
    close = [[x * 16 + 8, z * 16 + 8] for x, z in camps
             if any(max(abs(x - a), abs(z - b)) <= RADIUS for a, b in towers)]
    counts = Counter(key for key, _, _ in rows if any(
        part in key for part in ("camp", "tower", "lookout", "firewatch", "all_abandoned")))
    return dict(saved_starts=len(rows), camps=len(camps), towers=len(towers), near_tower=len(close),
                camp_centres_xz=close, names=dict(sorted(counts.items())))


def survey(world):
    data = read_nbt((world / "level.dat").read_bytes())["Data"]
    info = summarize((key, x, z) for key, x, z, pieces in saved_starts(world))
    return dict(seed=data["WorldGenSettings"]["seed"], **info)


def walk(data):
    length = data["length"]
    if not isinstance(length, (int, float)) or not math.isfinite(length) or length <= 0:
        raise ValueError("Invalid walk length")
    previous = 0
    stretches = []
    counts = Counter()
    for stop in data["stops"]:
        at, kind = stop["at"], stop["kind"]
        if not stop["id"] or kind not in ("chest", "route", "lesson", "other") or not previous <= at <= length:
            raise ValueError(f"Invalid or out of order stop {stop}")
        counts[kind] += 1
        stretches.append(at - previous)
        previous = at
    stretches.append(length - previous)
    return dict(seed=data["seed"], route=data["route"], length=length, kinds=dict(counts),
                longest_quiet=max(stretches), stretches=stretches, stops_per_km=round(len(data["stops"]) * 1000 / length, 2))


def paired(a, b):
    if (a["seed"], a.get("route")) != (b["seed"], b.get("route")):
        raise ValueError("Compare the same seed and route")
    return dict(baseline=a, trial=b)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    subs = parser.add_subparsers(dest="mode", required=True)
    subs.add_parser("stage").add_argument("out", type=Path)
    scan = subs.add_parser("survey")
    scan.add_argument("world", type=Path)
    scan.add_argument("other", type=Path, nargs="?")
    subs.add_parser("walk").add_argument("files", type=Path, nargs=2)
    args = parser.parse_args()
    if args.mode == "stage":
        stage(args.out)
        return
    if args.mode == "walk":
        result = paired(*(walk(json.loads(p.read_text())) for p in args.files))
    else:
        result = survey(args.world)
        if args.other:
            result = paired(result, survey(args.other))
        names = [e["structure"] for e in json.loads(MEDIUM.read_text())["structures"]]
        result["trek_medium_candidates"] = [k for k in names if "camp" in k or "tower" in k or "abandoned" in k]
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
