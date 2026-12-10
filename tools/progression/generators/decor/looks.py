"""Looks: one job, one recipe; every other look of a piece is a Chipped group made from its base.

The rule (Ian, 2026-11-29: "make sure they have the logical consistency I want ... and remove things that they are
making redundant or put behind Chipped"; and earlier, "variants should be rooted in the chiseled / cosmetic block
system"): when several mods make the same job in the same material (an oak door, an oak chair, a white curtain, an
andesite paving), one piece is crafted (the base: vanilla's first, then the mod with the fullest family) and the rest
are its looks, converted 1:1 from it at any Chipped bench. Their own crafting recipes go off. A piece that does the
same job with the same look as one the pack offers is a duplicate and is hidden.

The groups are data (`looks.json`). This module only resolves them against a set of ids, so every decor generator
reads the same answer: gen_looks.py writes the Chipped tags, the bench recipe and the rows for the mods no other
generator owns; gen_macaws.py turns its own members into looks.

A look holds what its base holds (#2855): the table's "storage" lines say what each placed piece keeps (a 27-slot
chest, a 36-slot cabinet, a worn set of armour, items on show), and

    python3 tools/progression/generators/decor/looks.py --check [--index DIR]

fails on any offered look whose storage differs from its base's, over a content index (index_pack.sh).
"""
import json
import os
import re
import sys
from dataclasses import dataclass, field

TABLE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "looks.json")
PREFIX = "exile/"  # new groups' tags live at chipped:exile/<key>


@dataclass(frozen=True)
class Group:
    key: str
    base: str
    members: tuple
    bench: str
    chipped: str = ""  # Chipped's own group tag path, when it has one
    speed: str = ""  # Block Runner speed tag (blockrunner:<speed>_blocks) for the whole group

    @property
    def tag(self):
        return self.chipped or PREFIX + self.key


@dataclass
class Looks:
    groups: list = field(default_factory=list)
    duplicates: dict = field(default_factory=dict)  # id -> (replacement, why)
    speeds: dict = field(default_factory=dict)  # Block Runner speed -> ids outside groups

    def member_of(self):
        """member id -> its Group (bases are not members)."""
        return {m: g for g in self.groups for m in g.members}


def load_table(path=TABLE):
    return json.load(open(path, encoding="utf-8"))


def _subs(group, table):
    over = group.get("over")
    if not over:
        return [{}]
    letter = {"woods": "w", "colours": "c", "stones": "s"}[over]
    return [{letter: v} for v in table[over]]


def resolve(present, live, table=None):
    """Groups whose base is offered and that have a member, over the ids `present` (offered or not).

    present: every id the jars register. live: the ids the pack offers (not hidden, cut or merged). Members that are
    themselves hidden stay out; a member already claimed by an earlier group stays with that group.
    """
    table = table or load_table()
    ids = sorted(present)
    by_ns = {}
    for i in ids:
        by_ns.setdefault(i.split(":")[0], []).append(i)
    dupes = {k: tuple(v) for k, v in table.get("duplicates", {}).items() if not k.startswith("_") and k in present}
    out, claimed = [], set()
    for g in table["groups"]:
        for sub in _subs(g, table):
            fmt = lambda s: s.format(**sub)
            base = next((b for b in map(fmt, g["base"]) if b in live), None)
            if not base:
                continue
            members = set()
            for rx in map(fmt, g["members"]):
                ns = rx.lstrip("^").split(":")[0]
                pat = re.compile(rx)
                members |= {i for i in by_ns.get(ns, ()) if pat.match(i)}
            members = sorted(m for m in members if m != base and m in live and m not in claimed and m not in dupes)
            if not members:
                continue
            claimed |= set(members)
            out.append(Group(fmt(g["key"]), base, tuple(members), g["bench"], fmt(g.get("chipped", "")),
                             g.get("speed", "")))
    speeds = {}
    for sp, rxs in table.get("speeds", {}).items():
        if not sp.startswith("_"):
            pats = [re.compile(rx) for rx in rxs]
            speeds[sp] = sorted(i for i in ids if i in live and any(p.match(i) for p in pats))
    return Looks(out, dupes, speeds)


def holds(i, table=None):
    """What placed piece `i` keeps, by the table's "storage" lines (first match wins); "" when it keeps nothing."""
    table = table or load_table()
    return next((ln["holds"] for ln in table.get("storage", ()) if "ids" in ln and re.match(ln["ids"], i)), "")


def storage_mismatches(lk, table=None):
    """(group key, base, look, what the base holds, what the look holds) for each look that holds other than its base."""
    table = table or load_table()
    return [(g.key, g.base, m, holds(g.base, table), holds(m, table))
            for g in lk.groups for m in g.members if holds(m, table) != holds(g.base, table)]


def main(argv):
    if "--check" not in argv:
        sys.exit(__doc__)
    sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
    import build  # noqa: E402  (tools/progression)
    idx = build.load_index(argv[argv.index("--index") + 1] if "--index" in argv else build._IDX)
    if idx is None:
        sys.exit("no content index: pass --index DIR (tools/progression/index_pack.sh)")
    present = {i for ids in idx["ids"].values() for i in ids}
    rows, _ = build.read_rows()
    per = {i: r for r in rows for i in build.expand(r["item"], idx)}
    live = {i for i in present if i not in per or per[i]["change"] not in build.HIDDEN}
    table = load_table()
    bad = storage_mismatches(resolve(present, live, table), table)
    for key, base, look, b, m in bad:
        print(f"{key}: {look} holds {m or 'nothing'}, its base {base} holds {b or 'nothing'}")
    print(f"{len(bad)} looks whose storage differs from their base's")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main(sys.argv[1:])
