#!/usr/bin/env python3
"""Prepare and review Exilecraft feature comparisons. Never launches a game or modifies its settings."""
from __future__ import annotations
import argparse
from dataclasses import asdict
import json
from pathlib import Path
import sys

from playbench.compact import compact_trials
from playbench.phases import evidence, phases
from playbench.physical import Physical
from playbench.profile import Registration, groups, load, verify
from playbench.study import compare, diagnostic, run_plan, summarize
from playbench.telemetry import Recording, require


def run(args):
    if args.action == "plan":
        keys = dict.fromkeys(key for key, _ in groups().values())
        return list(run_plan(args.only or keys, args.blocks))
    if args.action == "verify":
        return asdict(verify(args.game, args.build, groups()))
    if args.action == "phases":
        return phases(*evidence(args.folder,args.java),load(args.windows))
    if args.action == "report":
        folder = args.folder
        receipt = Registration(**load(folder / "registration.json"))
        physical = Physical.read(folder / "os.csv", receipt.manifest["buildSha256"])
        recording = Recording.read(folder / "play.jfr", args.java)
        return summarize(receipt, recording, physical, load(folder / "exercise.json"), folder)
    if args.action == "compact":
        return compact_trials([load(path) for path in args.reports])
    if args.action == "diagnostic":
        return diagnostic(load(args.normal),load(args.tracked))
    return compare([load(path) for path in args.reports])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    actions = parser.add_subparsers(dest="action", required=True)
    plan = actions.add_parser("plan", help="list the fresh processes and single-option choices")
    plan.add_argument("--only", nargs="+", help="one or more launcher keys")
    plan.add_argument("--blocks", type=int, default=1)
    check = actions.add_parser("verify", help="check the managed registration before Play")
    check.add_argument("game", type=Path, help="managed .minecraft directory")
    check.add_argument("build", help="expected full client SHA-256")
    inspect = actions.add_parser("phases", help="legacy or QA memory and timing by window, no Auto qualification")
    inspect.add_argument("folder",type=Path)
    inspect.add_argument("windows",type=Path)
    inspect.add_argument("--java",default="java",help="JDK 21 java executable")
    report = actions.add_parser("report", help="analyze one directory of saved measurements")
    report.add_argument("folder", type=Path)
    report.add_argument("--java", default="java", help="JDK 21 java executable")
    pairs = actions.add_parser("compare", help="compare four or more saved reports, OFF minus ON")
    pairs.add_argument("reports", nargs="+", type=Path)
    compact = actions.add_parser("compact", help="stock, Light, ambience, combined and repeat stock")
    compact.add_argument("reports", nargs=5, type=Path)
    diag = actions.add_parser("diagnostic", help="separate comparison of matched runs without and with NMT")
    diag.add_argument("normal", type=Path)
    diag.add_argument("tracked", type=Path)
    for cmd in (plan,check,report,pairs,compact,diag,inspect):
        cmd.add_argument("--out", type=Path, help="new JSON path, defaults to standard output")
    args = parser.parse_args()
    try:
        data = run(args)
        output = json.dumps(data, allow_nan=False, indent=2) + "\n"
        if args.out:
            require(not args.out.exists(), "Output exists, keep it separate")
            with args.out.open("x", encoding="utf-8") as f:
                f.write(output)
        else:
            sys.stdout.write(output)
        if isinstance(data,dict) and data.get("problems"):
            return 2
        return 0
    except (ValueError, KeyError, TypeError, OSError) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    sys.exit(main())
