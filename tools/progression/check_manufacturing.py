#!/usr/bin/env python3
"""Replay the checked-in recipe transforms and trace components from the bench to the market.

Python 3.11+, JDK 21 and the local NeoForge development classpath. No Gradle tasks or game launches.
See docs/progression/manufacturing.md for the supported serializers and the separate loaded-world checks.
"""
from __future__ import annotations

import argparse
from pathlib import Path
from tempfile import TemporaryDirectory

import check_variant_supplies
import field_finds
import field_goods
import trade_stock
from manufacturing.checks import access, availability, bypasses, sample_routes
from manufacturing.commerce import Economy
from manufacturing.conflicts import collisions
from manufacturing.conservation import examine
from manufacturing.generated import add_generated
from manufacturing.inventory import Inventory
from manufacturing.pack_materials import audit as pack_materials, write_grids
from manufacturing.providers import index, read_index
from manufacturing.sources import market_sources, supplement
from manufacturing.stock import joinery_routes, stock_routes, work_finishes


def report(label, issues):
    issues = sorted(set(map(str, issues)))
    print(f"{label} — {len(issues)} findings", flush=True)
    for problem in issues:
        print("  " + problem)
    return len(issues)


def matrix(inv):
    print("| Family | Products | Mods | Fitted | Hand | Bench | Power | Assembly | Heat | Other | Conditional |")
    print("|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|")
    for values in inv.counts():
        print("| " + " | ".join(map(str, values)) + " |")


def review(inv, economy, prior, routes=None):
    print(f"{len(inv.pack.recipes):,} surviving recipes, {sum(inv.modes.values()):,} possible, "
          f"{len(inv.modes)} serializers, {len(inv.pack.items):,} item and block IDs", flush=True)
    sources, stats = supplement(inv, economy)
    print(", ".join(f"{n:,} {name}" for name, n in stats.items()))
    if routes:
        inv.write(routes)
    matrix(inv)
    count = report("Additional stations and acquisition", sources)
    count += report("Commodity and trade chains", economy.check(inv))
    count += report("Retail and gift dates", trade_stock.check(inv.pack))
    count += report("Chest suppliers", field_goods.check(inv.pack))
    count += report("Hunting supplies", field_finds.check(inv.pack))
    for name, checker in [
        ("Hand and machine pairs", sample_routes),
        ("Output and ingredient availability", availability),
        ("Cheap alternate routes", bypasses),
        ("Tool Station and early hand production", access),
    ]:
        count += report(name, checker(inv))
    problems, totals = pack_materials(inv)
    print("Pack materials", ", ".join(f"{n:,} {name}" for name, n in sorted(totals.items())))
    count += report("Pack material sources and act gates", problems)
    count += report("Unified workshop stock", stock_routes(inv))
    problems, finishes = work_finishes(inv)
    print("Finishes", ", ".join(f"{n:,} {name}" for name, n in sorted(finishes.items())))
    count += report("Wood profiles, upholstery and insulation", problems)
    problems, profiles = joinery_routes(inv)
    print("Joinery profiles", ", ".join(f"{n} {name}" for name, n in sorted(profiles.items())))
    count += report("Hand and powered joinery", problems)
    problems, stats = examine(inv, economy)
    print(", ".join(f"{n:,} {name}" for name, n in stats.items()))
    count += report("Recovery and conversions", problems)
    count += report("New station conflicts", collisions(inv, prior))
    return int(count > 0)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--economy-only", action="store_true", help="Check the market data without jars or a JDK.")
    parser.add_argument("--mods", action="append", type=Path, default=[], help="Additional local mod directory. Repeatable.")
    parser.add_argument("--cache", type=Path, help="Optional dedicated cache of verified external provider indexes.")
    parser.add_argument("--generated", type=Path, help="Also replay an explicit dynamic-data-pack-cache capture.")
    parser.add_argument("--routes", type=Path, help="Write matching output, station, materials and final JSON to CSV.")
    parser.add_argument("--pack-materials", type=Path, help="Write every enabled Exile grid, its act and material choices to CSV.")
    parser.add_argument("--supply-survey", type=Path, help="Write possible drops and fitted recipe counts to CSV.")
    parser.add_argument("--mixed", action="store_true", help="Check joint material flows with SciPy and exact arithmetic.")
    args = parser.parse_args(argv)
    if args.pack_materials:
        if args.economy_only:
            parser.error("--pack-materials requires a pack replay")
        if args.routes and args.routes.resolve() == args.pack_materials.resolve():
            parser.error("--routes and --pack-materials need separate files")
    if args.supply_survey:
        if args.economy_only:
            parser.error("--supply-survey requires a pack replay")
        if args.supply_survey.resolve() in {p.resolve() for p in (args.routes, args.pack_materials) if p}:
            parser.error("--supply-survey needs its own file")
    if args.mixed and args.economy_only:
        parser.error("--mixed requires a pack replay")
    economy = Economy.read()
    print(f"{len(economy.goods)} goods, {len(economy.orders)} lines, {len(economy.jobs)} trades", flush=True)
    issues, stats = market_sources(economy)
    print(", ".join(f"{n:,} {name}" for name, n in stats.items()))
    count = report("Room work, secondary merchants and uncrafting", issues)
    if args.economy_only:
        return int(bool(count + report("Commodity and trade chains", economy.check())))
    with TemporaryDirectory(prefix="exile-manufacturing-") as temp:
        root = Path(temp)
        index(root / "providers", args.mods, args.cache)
        captured = add_generated(root / "providers", args.generated) if args.generated else set()
        print("Applying Core recipe rules and ingredient substitutions.", flush=True)
        pack, prior = read_index(root / "providers", root)
        inv = Inventory(pack, prior)
        if captured:
            print(f"{len(captured & pack.recipes.keys()):,} capture IDs survive, "
                  f"{len(captured & inv.changed):,} fitted in place.")
        if args.pack_materials:
            write_grids(inv, args.pack_materials)
        regional = check_variant_supplies.audit(pack, root / "providers", args.supply_survey, fitted=True)
        count += report("Regional supplies after fitting", regional)
        count += review(inv, economy, prior, args.routes)
        if args.mixed:
            from manufacturing.mixed import check
            count += check(inv)
        return int(bool(count))


if __name__ == "__main__":
    raise SystemExit(main())
