#!/usr/bin/env python3
"""Stations that arrive after their rows (#1341): a row whose station can't be built by that row's act.

    python3 tools/progression/station_acts.py [--index DIR]

A row's `station` names where it is made. When the station's own row sits at a later act than the row, the item
can't be made when the ledger says: an enforced station would be a wall (rule: never leave a hole). The engineering
bench (Act 5) once stood on 840 rows of Acts 0-4. A station's act is its own row's: an `exile:<name>` station is
Exile Core's block `exile_core:<name>`, any other is its block id. A station with no row (one Core doesn't build yet,
such as `exile:carpentry_bench`) has no act and is skipped; cut and merge rows are skipped.

build.py --check fails on a hole at one of Exile's own stations (`exile:*`, the grid stations Core enforces through
`exile/stations/*.json`) and prints the rest (another mod's block named as a station) as a NOTE.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build


def station_id(station):
    """The block id whose row gives a station's act."""
    return "exile_core:" + station[len("exile:"):] if station.startswith("exile:") else station


def acts(rows, per_id=None):
    """id -> act for every row with a numeric act: exact rows, then the index's expansion over them (later wins)."""
    out = {r["item"]: int(r["act"]) for r in rows if r["act"].isdigit()}
    for i, r in (per_id or {}).items():
        if r["act"].isdigit():
            out[i] = int(r["act"])
    return out


def holes(rows, per_id=None):
    """[(row, station act)] for every live row whose station's act is later than its own."""
    act_of, out = acts(rows, per_id), []
    for r in rows:
        st = r.get("station", "")
        if not st or r["change"] in ("cut", "merge") or not r["act"].isdigit():
            continue
        a = act_of.get(station_id(st))
        if a is not None and a > int(r["act"]):
            out.append((r, a))
    return out


def report(rows, per_id=None):
    """Print each hole at Exile's stations as an ERROR, and the rest as one NOTE per family and station; return the
    ERROR count."""
    errors, notes = 0, {}
    for r, a in holes(rows, per_id):
        if r["station"].startswith("exile:"):
            errors += 1
            print(f"ERROR {r['_family']}.csv:{r['_line']} {r['item']} (Act {r['act']}) is made at {r['station']}, "
                  f"which is Act {a}: move the row to a station of its act, or the station earlier (#1341)")
        else:
            notes.setdefault((r["_family"], r["station"], a), []).append(r)
    for (fam, st, a), rs in sorted(notes.items()):
        print(f"NOTE station {st} is Act {a}, after {len(rs)} {fam} row(s) of Act {min(int(r['act']) for r in rs)}, "
              f"first {fam}.csv:{rs[0]['_line']} {rs[0]['item']}")
    return errors


if __name__ == "__main__":
    argv = sys.argv[1:]
    rows, _ = build.read_rows()
    idx = build.load_index(argv[argv.index("--index") + 1] if "--index" in argv else build._IDX)
    per_id = {i: r for r in rows for i in build.expand(r["item"], idx)} if idx else None
    n = report(rows, per_id)
    print(f"{len(holes(rows, per_id))} station holes; {n} at Exile's own stations")
    sys.exit(1 if n else 0)
