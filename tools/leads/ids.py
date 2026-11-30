"""What the pack knows an id to be: its act and change from the progression ledger, or that one of our mods
registers it (its en_us.json names it). Used by check_leads.py; any other checker that names ids can use it.

    known = Ids.load()
    known.look("item", "minecraft:echo_shard")   # -> Row(act=6, change="keep", where="vanilla.csv:...") or None
    known.look("mob", "minecraft:warden")
"""
import fnmatch
import glob
import json
import os
import sys
from dataclasses import dataclass

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
from build import read_rows  # noqa: E402  (the ledger's one reader)

# Ledger item-column prefixes per kind of id; a bare id is an item or block.
PREFIX = {"item": "", "mob": "mob:", "dimension": "dimension:", "structure": "structure:"}
LANG = {"item": ("item", "block"), "mob": ("entity",)}
VANILLA_DIMENSIONS = {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"}


@dataclass(frozen=True)
class Row:
    act: int | None   # None: our mod registers it but no ledger row places it
    change: str
    where: str


class Ids:
    def __init__(self, rows, ours):
        self.exact, self.globs = {}, []
        for r in rows:
            row = Row(int(r["act"]) if r["act"].isdigit() else None, r["change"], f'{r["_family"]}.csv:{r["_line"]}')
            (self.globs.append((r["item"], row)) if "*" in r["item"] else self.exact.setdefault(r["item"], row))
        self.globs.sort(key=lambda g: -len(g[0].replace("*", "")))  # most specific pattern first
        self.ours = ours

    @classmethod
    def load(cls):
        rows, _ = read_rows()
        ours = {k: set() for k in LANG}
        for p in glob.glob(f"{ROOT}/mods/*/src/main/resources/assets/*/lang/en_us.json"):
            for key in json.load(open(p)):
                parts = key.split(".")
                for kind, heads in LANG.items():
                    if len(parts) == 3 and parts[0] in heads:
                        ours[kind].add(f"{parts[1]}:{parts[2]}")
        return cls(rows, ours)

    def look(self, kind, ident):
        """The ledger row for an id (exact, then the most specific glob), a bare Row if only our lang names it."""
        key = PREFIX.get(kind, "") + ident
        if key in self.exact:
            return self.exact[key]
        for pattern, row in self.globs:
            if fnmatch.fnmatchcase(key, pattern):
                return row
        if ident in self.ours.get(kind, ()) or (kind == "dimension" and ident in VANILLA_DIMENSIONS):
            return Row(None, "keep", "lang")
        return None

    def any_match(self, kind, pattern):
        """For a glob in a step: does a known exact id fit it, or does a ledger glob cover it?"""
        prefix = PREFIX.get(kind, "")
        pool = [k[len(prefix):] for k in self.exact if k.startswith(prefix)] + sorted(self.ours.get(kind, ()))
        if any(fnmatch.fnmatchcase(i, pattern) for i in pool):
            return True
        sample = prefix + pattern.replace("*", "x")  # one id the step's glob would accept
        return any(fnmatch.fnmatchcase(sample, g) for g, _ in self.globs)
