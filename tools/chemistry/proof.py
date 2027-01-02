"""Replay a reviewed runtime inventory. Invoked by the release tool before publication."""
from hashlib import sha256
import json
from pathlib import Path
import sys
from balance import vector
from check import check
from stock import ASSETS, compile_stock


def unique(pairs):
    out = {}
    for key, value in pairs:
        if key in out:
            raise ValueError("duplicate evidence key " + key)
        out[key] = value
    return out


def verify(raw, pin, assets=ASSETS):
    if sha256(raw).hexdigest() != pin["evidence"]:
        raise ValueError("stale evidence")
    report = json.loads(raw, object_pairs_hook=unique)
    for field in ("version", "archive", "manifest", "counts", "itemCount", "recipeCount"):
        if report[field] != pin[field]:
            raise ValueError("wrong candidate " + field)
    for key in ("itemCount", "recipeCount"):
        if type(report[key]) is not int or report[key] <= 0:
            raise ValueError("invalid inventory size")
    for key in ("generated", "components", "tooltips", "providers"):
        if report[key] is not True:
            raise ValueError("unverified " + key)
    data = (assets / "element_counts.json").read_bytes()
    if sha256(data).hexdigest() != pin["counts"]:
        raise ValueError("different shipped quantity table")
    rows = json.loads(data, object_pairs_hook=unique)
    if rows != compile_stock(assets):
        raise ValueError("stale element counts")
    symbols = set(json.loads((assets / "makeup.json").read_text())["elements"])
    bills = {k: vector(row, symbols) for k, row in rows.items()}
    if report["resolved"].keys() != report["items"].keys():
        raise ValueError("incomplete runtime quantities")
    for key, row in report["resolved"].items():
        if vector(row, symbols) != bills.get(key):
            raise ValueError("runtime quantity mismatch " + key)
    problem = next(check(report, bills), None)
    if problem:
        raise ValueError("chemistry failed " + str(problem)[:300])


if __name__ == "__main__":
    pin = json.loads(sys.argv[1])
    path = Path(__file__).with_name("evidence") / (pin["evidence"] + ".json")
    verify(path.read_bytes(), pin)
