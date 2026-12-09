#!/usr/bin/env python3
"""Bestiary pages for Ice and Fire's creatures: rows in bestiary.json next to this file, acts from the dragons ledger
(the Dread undead by its mob:iceandfire:dread_* row) and the Dread Lich's and Queen's from the bosses ledger.

    python3 tools/progression/generators/dragons/bestiary.py [--check]
"""
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.abspath(os.path.join(HERE, "../..")))
from bestiary_pages import ROOT, cli, json_table  # noqa: E402

LEDGER = os.path.join(ROOT, "docs/progression/ledger")


def table():
    return json_table(os.path.join(HERE, "bestiary.json"),
                      [os.path.join(LEDGER, "dragons.csv"), os.path.join(LEDGER, "bosses.csv")],
                      {"iceandfire"}, "iceandfire bestiary")


if __name__ == "__main__":
    cli(table)
