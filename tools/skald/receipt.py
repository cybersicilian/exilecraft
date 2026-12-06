#!/usr/bin/env python3
"""Is the checked-in Curve module still built from its sources?

    python3 tools/skald/receipt.py --check      # exit 1, listing each stale file, when a source or artifact
                                                # no longer matches tools/skald/curve/receipt.json
    python3 tools/skald/receipt.py --self-test  # prove the check fails on a changed source or module

`curve PROOF.curve --verdict -o skald.mjs -o skald.d.mts --export ... --receipt receipt.json` (see
tools/skald/README.md) writes the receipt: the sha256 of the entry, every source it imports and every artifact.
CI has no Curve or Bun, so this recomputes those hashes in Python (the `gen.py --check` pattern). It also fails
when a `.curve` file sits in the folder that the receipt does not list, since a new import changes the module.
`curve receipt verify` does the same and also checks the toolchain; run it where Curve is installed.
"""
import argparse
import hashlib
import json
import shutil
import sys
import tempfile
from pathlib import Path

CURVE = Path(__file__).resolve().parent / "curve"


def problems(folder: Path) -> list[str]:
    receipt_path = folder / "receipt.json"
    if not receipt_path.is_file():
        return [f"{receipt_path}: missing; rebuild the module with --receipt"]
    receipt = json.loads(receipt_path.read_text())
    out = []
    if receipt.get("result") != "verified":
        out.append(f"receipt.json: result is {receipt.get('result')!r}, not 'verified'")
    listed = [receipt["entry"], *receipt.get("sources", []), *receipt.get("artifacts", [])]
    for item in listed:
        path = folder / item["path"]
        if not path.is_file():
            out.append(f"{item['path']}: listed in the receipt but missing")
            continue
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        if digest != item["sha256"]:
            out.append(f"{item['path']}: changed since the module was built (sha256 {digest[:12]}, receipt {item['sha256'][:12]})")
    names = {item["path"] for item in listed}
    for extra in sorted(p.name for p in folder.glob("*.curve")):
        if extra not in names:
            out.append(f"{extra}: a Curve source the receipt does not list")
    return out


def self_test() -> list[str]:
    """Each mutation must make the check fail; the untouched copy must pass."""
    failures = []
    with tempfile.TemporaryDirectory() as tmp:
        base = Path(tmp) / "base"
        shutil.copytree(CURVE, base)
        if problems(base):
            failures.append(f"the untouched copy fails: {problems(base)}")
        cases = {
            "a source edited": lambda d: (d / "ir.curve").write_text((d / "ir.curve").read_text() + "\n# edit\n"),
            "the module edited": lambda d: (d / "skald.mjs").write_text((d / "skald.mjs").read_text() + "\n"),
            "the declarations removed": lambda d: (d / "skald.d.mts").unlink(),
            "a new source": lambda d: (d / "extra.curve").write_text("import Base\n"),
        }
        for name, mutate in cases.items():
            copy = Path(tmp) / name.replace(" ", "_")
            shutil.copytree(CURVE, copy)
            mutate(copy)
            if not problems(copy):
                failures.append(f"{name}: the check still passes")
    return failures


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="exit 1 when the module is stale")
    ap.add_argument("--self-test", action="store_true", help="check that mutations are caught")
    args = ap.parse_args()
    if args.self_test:
        failures = self_test()
        for f in failures:
            print(f"self-test: {f}", file=sys.stderr)
        print("self-test: " + ("FAIL" if failures else "ok (4 mutations caught)"))
        return 1 if failures else 0
    found = problems(CURVE)
    for p in found:
        print(f"tools/skald/curve/{p}", file=sys.stderr)
    if found:
        print("skald: the Curve module is stale; rebuild it (tools/skald/README.md)", file=sys.stderr)
        return 1
    print("skald: the Curve module matches its receipt")
    return 0


if __name__ == "__main__":
    sys.exit(main())
