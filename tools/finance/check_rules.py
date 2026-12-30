"""Run the finance rule probes on Java 21. Stdout is input to check_worker.py.

Requires only a local Gson jar. CheckWorks uses the game's market and room
classes, so it runs separately with a matching Commons classpath.
"""
from argparse import ArgumentParser
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
PACKAGE = "com.cybersicilian.exile_commons.finance"
RULES = ROOT / "mods/exile-commons/src/main/java" / PACKAGE.replace(".", "/")
EXPORTS = {
    "CheckAssociations": ("CIRCLE ", 3),
    "CheckBallot": ("BALLOT ", 1),
    "CheckCascade": ("CASCADE ", 1),
    "CheckChain": ("PAIRS ", 1),
    "CheckContagion": ("BRIDGE ", 1),
    "CheckControl": ("GROUP ", 1),
    "CheckCredit": ("CREDIT ", 1),
    "CheckCrown": ("CROWN ", 1),
    "CheckEstateMarket": ("ESTATE ", 1),
    "CheckFactoryFinance": ("FACTORY ", 1),
    "CheckFrontier": ("OUTFIT ", 1),
    "CheckGround": ("GROUND ", 1),
    "CheckHearing": ("COURT ", 1),
    "CheckHire": ("HIRE ", 1),
    "CheckHistory": ("HISTORY ", 1),
    "CheckHunt": ("HUNT ", 1),
    "CheckLabour": ("LABOUR ", 1),
    "CheckMarine": ("MARINE ", 1),
    "CheckPress": ("PRESS ", 1),
    "CheckProduction": ("YIELD ", 1),
    "CheckRecruitment": ("RECRUIT ", 1),
    "CheckRefinancing": ("RELAY ", 1),
    "CheckSalvage": ("ASSAY ", 1),
    "CheckSqueeze": ("SQUEEZE ", 1),
    "CheckStaff": ("STAFF ", 1),
    "CheckTrustees": ("PROBATE ", 1),
    "CheckWeek": ("WEEK ", 1),
}


def parse_gson():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--gson", type=Path, help="Local Gson jar (defaults to cached Gson 2.11.0)")
    args = parser.parse_args()
    if args.gson:
        if args.gson.is_file():
            return args.gson.resolve()
        parser.error("Gson jar missing")
    cache = Path(os.environ.get("GRADLE_USER_HOME", Path.home()/".gradle"))
    jars = list(cache.glob("caches/modules-2/files-2.1/com.google.code.gson/gson/2.11.0/*/gson-2.11.0.jar"))
    if len(jars) != 1:
        parser.error("Specify one local jar with --gson")
    return jars[0]


def records(name, lines):
    rows = [line for line in lines if not line.startswith("PASS ")]
    if name == "CheckFinance":
        tags = ["WORKS ", "CONTRACTS ", ""]
    elif name in EXPORTS:
        tag, count = EXPORTS[name]
        tags = [tag] * count
    else:
        tags = []
    if len(tags) != len(rows):
        raise ValueError(f"{name} emitted an unexpected number of filings")
    for tag, row in zip(tags, rows):
        if not row.startswith(tag):
            raise ValueError(f"{name} expected {tag} filing")
        items = json.loads(row[len(tag):])
        if not isinstance(items, list) or not items:
            raise ValueError(f"{name} emitted empty filings")
    return rows


def main():
    gson = parse_gson()
    sources = sorted(RULES.glob("*.java"))
    sources.extend([ROOT/"libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/Coins.java",
                    ROOT/"mods/exile-core/src/main/java/com/cybersicilian/exile_core/purse/BeadText.java"])
    tests = {p.stem: p for p in HERE.glob("Check*.java") if p.stem != "CheckWorks"}
    if not sources or not (set(EXPORTS) | {"CheckFinance"}) <= tests.keys():
        raise SystemExit("Missing finance sources or acceptance probes")
    rows = []
    total = 0
    with tempfile.TemporaryDirectory(prefix="finance-rules-") as temp:
        subprocess.run(["javac", "--release", "21", "-proc:none", "-implicit:none",
                        "-encoding", "UTF-8", "-cp", gson, "-d", temp,
                        *sources, *sorted(tests.values())], check=True)
        for name in sorted(tests, key=lambda n: (n == "CheckFinance", n)):
            command = ["java", "-ea", "-cp", temp + os.pathsep + str(gson), PACKAGE + "." + name]
            if name in EXPORTS:
                command.append("--export")
            result = subprocess.run(command, stdout=subprocess.PIPE, encoding="utf-8")
            lines = result.stdout.splitlines()
            passed = [line for line in lines if line.startswith("PASS ")]
            for message in passed:
                print(message, file=sys.stderr)
            result.check_returncode()
            if not passed:
                raise RuntimeError(f"No assertions reported by {name}")
            total += len(passed)
            rows.extend(records(name, lines))
    print(f"{total} groups in {len(tests)} rule probes. CheckWorks and live game checks excluded.", file=sys.stderr)
    print(*rows, sep="\n")


if __name__ == "__main__":
    main()
