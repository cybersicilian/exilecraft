#!/usr/bin/env python3
"""Annal's layering rule, checked: a crate imports only tiers at or below its own, and only what its `may` list names.

    python3 libs/annal/tools/deps_check.py [--root libs/annal]

Each crate's Cargo.toml carries `[package.metadata.annal]` with `tier = N` and `may = [...]` (the workspace crates it
may depend on, from the paper's Table 2). The check fails when a crate lacks the table, depends on a workspace crate
of a higher tier or one outside `may`, or names SpacetimeDB anywhere in its dependencies. Exit 1 on any finding.
"""
import argparse
import pathlib
import sys
import tomllib

BANNED = ("spacetimedb", "spacetime-db", "spacetime_db")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(pathlib.Path(__file__).resolve().parents[1]))
    root = pathlib.Path(ap.parse_args().root)
    crates = {}
    for toml in sorted(root.glob("crates/*/Cargo.toml")) + sorted(root.glob("packs/*/Cargo.toml")):
        data = tomllib.loads(toml.read_text())
        crates[data["package"]["name"]] = (toml, data)
    bad = []
    for name, (toml, data) in crates.items():
        meta = data["package"].get("metadata", {}).get("annal")
        if meta is None or "tier" not in meta:
            bad.append(f"{name}: no [package.metadata.annal] tier")
            continue
        deps = {}
        for table in ("dependencies", "dev-dependencies", "build-dependencies"):
            deps.update(data.get(table, {}))
        for target in data.get("target", {}).values():
            deps.update(target.get("dependencies", {}))
        for dep in deps:
            if any(b in dep.lower() for b in BANNED):
                bad.append(f"{name}: depends on {dep}; Annal has no hosted database")
            if dep not in crates:
                continue
            other = crates[dep][1]["package"].get("metadata", {}).get("annal", {})
            if other.get("tier", 99) > meta["tier"]:
                bad.append(f"{name} (T{meta['tier']}) imports {dep} (T{other.get('tier')}): imports point down")
            if dep not in meta.get("may", []):
                bad.append(f"{name}: {dep} is not in its `may` list")
    for line in bad:
        print("deps-check:", line)
    print(f"deps-check: {len(crates)} crates, {len(bad)} findings")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
