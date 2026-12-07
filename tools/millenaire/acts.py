"""The progression ledger's act for a block id (docs/progression/ledger/*.csv), so convert.py can say at which act each
stage of a converted plan can stand (#2508; Ian, 2026-12-07: a town's blocks should exist at its act).

The rule is the ledger's own (tools/progression/act_audit.py, build.py): a row naming the id exactly wins, at its
earliest act; otherwise the last glob row of its mod that matches. A winning exact row that cuts, hides or merges the
id marks it gone (the pack has replaced it), and so does a glob row that does. An id no row covers has no act.
Library for convert.py; no third-party packages.
"""
from __future__ import annotations

import csv
import fnmatch
from pathlib import Path

GONE = {"cut", "hide", "merge"}


class Acts:
    def __init__(self, ledger: Path):
        self.exact: dict[str, tuple[int | None, str]] = {}
        self.globs: dict[str, list[tuple[str, int | None, str]]] = {}
        for f in sorted(ledger.glob("*.csv")):
            with f.open(newline="", encoding="utf-8") as fh:
                for r in csv.DictReader(fh):
                    act = int(r["act"]) if (r.get("act") or "").isdigit() else None
                    change = r.get("change") or ""
                    for item in (r.get("item") or "").split(";"):
                        item = item.strip()
                        if ":" not in item:
                            continue
                        if "*" in item:
                            self.globs.setdefault(item.split(":")[0], []).append((item, act, change))
                        else:
                            old = self.exact.get(item)
                            if old is None or (act is not None and (old[0] is None or act < old[0])):
                                self.exact[item] = (act, change)
        self._memo: dict[str, tuple[int | None, str] | None] = {}

    def row(self, block: str) -> tuple[int | None, str] | None:
        """(act, change) of the row that places the block, or None when no row does."""
        if block not in self._memo:
            hit = self.exact.get(block)
            if hit is None:
                for pat, act, change in reversed(self.globs.get(block.split(":")[0], ())):
                    if fnmatch.fnmatchcase(block, pat):
                        hit = (act, change)
                        break
            self._memo[block] = hit
        return self._memo[block]

    def act(self, block: str) -> int | None:
        r = self.row(block)
        return None if r is None else r[0]

    def gone(self, block: str) -> bool:
        r = self.row(block)
        return r is not None and r[1] in GONE
