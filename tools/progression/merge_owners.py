#!/usr/bin/env python3
"""Merge owners with no ledger row (#1318): every `replaced_by` id that no row covers.

    python3 tools/progression/merge_owners.py [--index DIR]

A cut, merge or hide row's `replaced_by` names what does the job now (its owner). The tools that read an act from the
rows (Exile Core's progression tables, gen_loot.py, pacing, check_holes) treat an id no row covers as Act 0, so an
unrowed owner is a hole that looks like the start of the game. build.py --check prints each one as a NOTE, so the
list can't grow silently.

An owner counts as rowed when a row covers it: its own row, a glob or tag row that expands to it, or a row of the
same id under a kind prefix (`fluid:create:potion` rows the fluid `create:potion`; `mob:` for a creature). Also
rowed: a station (README § Skills and stations, `exile:forge`), a whole mod (`mod:dynamictrees`) or namespace
(`structure:betterdungeons`) some row starts with, and a prefix owner ending in `_` or `/` that some row starts with.
Only the leading token of `replaced_by` is read; a tag (`#c:ingots/steel`) or prose (`the accessory pool`) is skipped.
"""
import bisect, fnmatch, os, re, sys
from collections import defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build

TOKEN = re.compile(r"[a-z][a-z0-9_.-]*:[a-z0-9_./*:-]+")


def stations():
    text = open(build.README, encoding="utf-8").read()
    para = text.split("Stations (", 1)[-1].split("##", 1)[0]
    return set(re.findall(r"`(exile:[a-z_]+)`", para))


def owner_of(row):
    """The id a cut, merge or hide row names as its owner, or None (a tag, prose, or no owner)."""
    rb = row.get("replaced_by", "").strip()
    m = TOKEN.match(rb)
    return m.group(0).rstrip(":") if m and row.get("change") in ("cut", "merge", "hide") else None


class Covers:
    """Answers whether a row covers an id, from the rows and the ids their globs and tags expand to."""

    def __init__(self, rows, per_id):
        self.exact = {r["item"] for r in rows} | set(per_id)
        self.mods = {r["mod"] for r in rows}
        self.items = sorted(r["item"] for r in rows)
        self.globs = defaultdict(list)  # the part before the first wildcard's namespace -> compiled globs
        for r in rows:
            it = r["item"]
            if "*" in it or "?" in it:
                head = it.split("*")[0].split("?")[0]
                self.globs[head.split(":")[0] if ":" in head else ""].append(re.compile(fnmatch.translate(it)))
        self.stations = stations()

    def _glob(self, k):
        return any(g.match(k) for key in (k.split(":")[0], "") for g in self.globs.get(key, ()))

    def _starts(self, prefix):
        i = bisect.bisect_left(self.items, prefix)
        return i < len(self.items) and self.items[i].startswith(prefix)

    def rowed(self, owner):
        if owner in self.stations or (owner.startswith("mod:") and owner[4:] in self.mods):
            return True
        bare = next((owner[len(p):] for p in build.PREFIXES if owner.startswith(p)), owner)
        cands = {owner, bare} | {p + bare for p in build.PREFIXES}
        if any(k in self.exact or self._glob(k) for k in cands):
            return True
        if owner.endswith(("_", "/")) or "*" in owner:  # a prefix or glob owner: any row inside it
            return self._starts(owner.split("*")[0])
        return bare.count(":") == 0 and self._starts(owner + ":")  # a whole namespace of a kind


def unrowed(rows, per_id):
    """[(owner, [rows naming it])] for every owner no row covers, sorted by owner."""
    cov, by = Covers(rows, per_id), defaultdict(list)
    for r in rows:
        o = owner_of(r)
        if o:
            by[o].append(r)
    return sorted((o, rs) for o, rs in by.items() if not cov.rowed(o))


def main(argv):
    idx = build.load_index(argv[argv.index("--index") + 1] if "--index" in argv else build._IDX)
    rows, _ = build.read_rows()
    per_id = {i: r for r in rows for i in build.expand(r["item"], idx)}
    left = unrowed(rows, per_id)
    for o, rs in left:
        print(f"{o}  <- {len(rs)} row(s), first {rs[0]['_family']}.csv:{rs[0]['_line']} {rs[0]['item']}")
    print(f"{len(left)} merge owners have no row")


if __name__ == "__main__":
    main(sys.argv[1:])
