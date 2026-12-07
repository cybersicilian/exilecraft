#!/usr/bin/env python3
"""Fails when new worldgen ships without a world update (#1568).

    python3 datapacks/tools/check_world_updates.py                  # check
    python3 datapacks/tools/check_world_updates.py --warn-only      # report, exit 0 (before the baseline is cut)
    python3 datapacks/tools/check_world_updates.py --write-baseline # record today's features as the baseline

A world update (#1563, docs/worldgen.md § World updates) carries a release's new placed features into land generated
before it. This lists every placed feature that our biome modifiers add (`neoforge:add_features` under
`mods/*/src/main/resources/data/*/neoforge/biome_modifier` and `datapacks/*/data/*/neoforge/biome_modifier`, the
inputs feature_order.py reads), subtracts the baseline (`world_update_baseline.json`: the features the first shared
world was generated with) and every feature a `data/*/exile/world_updates/*.json` replays, and fails on what is left.

It also warns when two updates share an epoch, an epoch skips a number, or a replay id names a feature that no
biome modifier adds and no placed_feature file defines. A `#tag` in a modifier is read through the repo's
`tags/worldgen/placed_feature` files; a tag it cannot read counts as the tag itself.

The baseline is provisional until Ian cuts it at the first world the group keeps (`"cut": false`); until then it is
today's features, so the check passes and any new feature must come with an update. Pure Python, reads files only.
"""
import argparse, json, pathlib, sys

REPO = pathlib.Path(__file__).resolve().parents[2]
BASELINE = pathlib.Path(__file__).resolve().parent / "world_update_baseline.json"
ROOTS = [REPO / "mods", REPO / "datapacks"]


def files(pattern):
    for root in ROOTS:
        for p in sorted(root.glob(pattern)):
            if "/build/" not in p.as_posix() and "/run/" not in p.as_posix():
                yield p


def load(p):
    try:
        return json.loads(p.read_text())
    except ValueError as e:
        sys.exit(f"{p.relative_to(REPO)}: does not parse: {e}")


def tag_values():
    tags = {}
    for p in files("*/src/main/resources/data/*/tags/worldgen/placed_feature/**/*.json"):
        i = p.parts.index("data")
        tag = f"{p.parts[i + 1]}:{'/'.join(p.parts[i + 4:])[:-5]}"
        tags.setdefault(tag, []).extend(v if isinstance(v, str) else v.get("id", "") for v in load(p).get("values", []))
    for p in files("*/data/*/tags/worldgen/placed_feature/**/*.json"):
        i = p.parts.index("data")
        tag = f"{p.parts[i + 1]}:{'/'.join(p.parts[i + 4:])[:-5]}"
        tags.setdefault(tag, []).extend(v if isinstance(v, str) else v.get("id", "") for v in load(p).get("values", []))
    return tags


def expand(ref, tags, seen=()):
    if isinstance(ref, list):
        return set().union(set(), *[expand(r, tags, seen) for r in ref])
    if not isinstance(ref, str):
        return set()
    if ref.startswith("#"):
        t = ref[1:]
        if t not in tags or t in seen:
            return {ref}
        return set().union(set(), *[expand(v, tags, seen + (t,)) for v in tags[t] if v])
    return {ref}


def added_features():
    """placed feature id -> the biome modifier files that add it."""
    tags, out = tag_values(), {}
    for p in list(files("*/src/main/resources/data/*/neoforge/biome_modifier/**/*.json")) + \
            list(files("*/data/*/neoforge/biome_modifier/**/*.json")):
        d = load(p)
        if not isinstance(d, dict) or d.get("type") != "neoforge:add_features":
            continue
        for f in expand(d.get("features", []), tags):
            out.setdefault(f, []).append(p.relative_to(REPO).as_posix())
    return out


def updates():
    """(file, epoch, replayed feature ids) per world update."""
    found = []
    for p in list(files("*/src/main/resources/data/*/exile/world_updates/*.json")) + \
            list(files("*/data/*/exile/world_updates/*.json")):
        d = load(p)
        replay = {r if isinstance(r, str) else r.get("feature", "") for r in d.get("replay", [])}
        found.append((p.relative_to(REPO).as_posix(), d.get("epoch"), replay))
    return found


def defined_features():
    out = set()
    for pat in ("*/src/main/resources/data/*/worldgen/placed_feature/**/*.json", "*/data/*/worldgen/placed_feature/**/*.json"):
        for p in files(pat):
            i = p.parts.index("data")
            out.add(f"{p.parts[i + 1]}:{'/'.join(p.parts[i + 3 + 1:])[:-5]}")
    return out


def check():
    added, ups = added_features(), updates()
    base = set(json.loads(BASELINE.read_text()).get("features", [])) if BASELINE.exists() else set()
    replayed = set().union(set(), *[r for _, _, r in ups])
    errors, warnings = [], []
    for f in sorted(set(added) - base - replayed):
        errors.append(f"{f} is added by {added[f][0]} but is in no world update's replay and not in the baseline: "
                      f"add data/<ns>/exile/world_updates/<name>.json (docs/worldgen.md) or, for a feature the first "
                      f"world already has, add it to the baseline (--write-baseline)")
    epochs = sorted(e for _, e, _ in ups if isinstance(e, int))
    for e in sorted(set(epochs)):
        if epochs.count(e) > 1:
            warnings.append(f"epoch {e} is used by more than one world update: epochs only grow")
    for a, b in zip(sorted(set(epochs)), sorted(set(epochs))[1:]):
        if b != a + 1:
            warnings.append(f"epochs jump from {a} to {b}: one higher than the newest each time")
    for name, e, _ in ups:
        if not isinstance(e, int) or e < 1:
            errors.append(f"{name}: epoch must be a whole number from 1")
    known = set(added) | defined_features()
    for name, _, replay in ups:
        for f in sorted(replay):
            if f and f not in known:
                warnings.append(f"{name}: replays {f}, which no biome modifier adds and no placed_feature file defines")
    return errors, warnings, added, ups


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--warn-only", action="store_true")
    ap.add_argument("--write-baseline", action="store_true")
    a = ap.parse_args()
    errors, warnings, added, ups = check()
    if a.write_baseline:
        BASELINE.write_text(json.dumps({"cut": False, "note": "Provisional: the features our biome modifiers added when "
                                        "this check was written (2026-12-06). Cut it at the first world the group keeps "
                                        "(#1568).", "features": sorted(added)}, indent=2) + "\n")
        print(f"wrote {BASELINE.relative_to(REPO)}: {len(added)} features")
        return 0
    for w in warnings:
        print("warning:", w)
    for e in errors:
        print(("warning:" if a.warn_only else "error:"), e)
    if errors and not a.warn_only:
        return 1
    print(f"OK: {len(added)} added features, {len(ups)} world updates, {len(errors)} unreported" if not errors else
          f"{len(errors)} unreported (warn-only)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
