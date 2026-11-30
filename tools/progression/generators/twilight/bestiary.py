#!/usr/bin/env python3
"""Bestiary pages for the Twilight Forest's fauna (#362): rows in bestiary.json next to this file, acts from the twilight ledger.

    python3 tools/progression/generators/twilight/bestiary.py [--check]
"""
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.abspath(os.path.join(HERE, "../..")))
from bestiary_pages import ROOT, cli, json_table  # noqa: E402


def table():
    return json_table(os.path.join(HERE, "bestiary.json"), os.path.join(ROOT, "docs/progression/ledger/twilight.csv"),
                      {"twilightforest"}, "twilight bestiary")


if __name__ == "__main__":
    cli(table)
