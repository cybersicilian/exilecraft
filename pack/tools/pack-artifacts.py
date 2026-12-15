#!/usr/bin/env python3
"""Build and stage the pack's own JARs. Packwiz still owns its pinned dependencies."""
from __future__ import annotations

import argparse
import fcntl
import os
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from collections.abc import Iterable
from zipfile import is_zipfile

ROOT = Path(__file__).resolve().parents[2]
TIDE_TARGET = "1.21.1-neoforge"
TIDE_DEFAULT = "1.21.1-fabric"
OWNED = ".exile-ours"
JAR_NAME = re.compile(r"[a-zA-Z0-9][a-zA-Z0-9_.+-]*\.jar")
# Jars only the machine that runs the world needs (a dedicated server, or the player who hosts over e4mc). Exile
# Writer installs the writer's Claude adapter, which only the machine that runs the world may call (#3465).
HOST_ONLY = frozenset({"exile-writer"})
JAR_SETS = ("all", "shared", "host")


def one_value(path: Path, pattern: str) -> str:
    matches = re.findall(pattern, path.read_text(), re.MULTILINE)
    if len(matches) != 1:
        raise ValueError(f"expected one match for {pattern!r} in {path}")
    return matches[0]


def packaged_jars(root: Path, jars: str = "all") -> list[Path]:
    """Our jars: "all", "shared" (every install) or "host" (HOST_ONLY: only the world's host)."""
    projects = re.findall(r"^mod\('([a-z0-9-]+)'\)", (root / "settings.gradle").read_text(), re.MULTILINE)
    if not projects:
        raise ValueError("no mod projects found in settings.gradle")
    paths = []
    for project in projects:
        if project == "exile-lens":
            continue
        if (jars == "shared" and project in HOST_ONLY) or (jars == "host" and project not in HOST_ONLY):
            continue
        mod = root / "mods" / project
        mod_id = one_value(mod / "gradle.properties", r"^mod_id\s*=\s*([a-z0-9_]+)\s*$")
        paths.append(mod / "dist" / f"{mod_id}.jar")
    if jars == "host":
        return sorted(paths, key=lambda jar: jar.name)
    tide = root / "mods/tide"
    version = one_value(tide / "build.gradle.kts", r'^\s*modVersion = "([a-zA-Z0-9_.+-]+)"\s*$')
    paths.append(tide / "versions" / TIDE_TARGET / "build/libs" / f"tide-neoforge-1.21.1-{version}.jar")
    if len({jar.name for jar in paths}) != len(paths):
        raise ValueError("multiple projects provide the same packaged JAR name")
    return sorted(paths, key=lambda jar: jar.name)


def usable_jar(path: Path) -> bool:
    minimum = 100_000 if path.name.startswith("tide-neoforge-") else 1_000
    return path.is_file() and path.stat().st_size > minimum and is_zipfile(path)


def stage(root: Path, destination: Path, profile: str, track: bool, jars: str = "all") -> list[str]:
    """Copy all sources before changing installed files. Track only our own basenames."""
    selected = jars
    jars = [] if profile == "none" else packaged_jars(root, selected)
    missing = [jar for jar in jars if not usable_jar(jar)]
    if missing:
        message = "missing or invalid pack JARs:\n  " + "\n  ".join(str(jar.relative_to(root)) for jar in missing)
        if profile == "full":
            raise ValueError(message + "\nBuild the pack JARs first or select an explicit diagnostic boot profile.")
        print(f"pack-artifacts: warning: {message}", file=sys.stderr)
        jars = [jar for jar in jars if jar not in missing]
    names = [jar.name for jar in jars]
    destination.mkdir(parents=True, exist_ok=True)
    receipt = destination / OWNED
    previous = set(receipt.read_text().splitlines()) if track and receipt.exists() else set()
    if any(not JAR_NAME.fullmatch(name) for name in previous):
        raise ValueError(f"invalid JAR name in {receipt}")
    with tempfile.TemporaryDirectory(prefix=".exile-stage-", dir=destination) as tmp:
        incoming = Path(tmp)
        for jar in jars:
            copy = incoming / jar.name
            shutil.copy2(jar, copy)
            if not usable_jar(copy):
                raise ValueError(f"invalid JAR copied from {jar}")
        if track:
            # Record old and incoming names first so a retry can clean up after a partial install.
            write_receipt(incoming, receipt, previous.union(names))
        for name in names:
            (incoming / name).replace(destination / name)
        for name in previous.difference(names):
            (destination / name).unlink(missing_ok=True)
        if track:
            write_receipt(incoming, receipt, names)
    return names


def write_receipt(incoming: Path, destination: Path, names: Iterable[str]) -> None:
    staged = incoming / OWNED
    staged.write_text("".join(f"{name}\n" for name in sorted(names)))
    staged.replace(destination)


def build_tide(tide: Path) -> int:
    state = tide / "stonecutter.gradle.kts"
    pattern = r'^\s*stonecutter active "([a-z0-9.-]+)"\s*$'

    def gradle(*args: str) -> int:
        return subprocess.run(["./gradlew", *args], cwd=tide, check=False).returncode

    cache = tide / ".gradle"
    cache.mkdir(exist_ok=True)
    with (cache / "exilecraft-stonecutter.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        previous = one_value(state, pattern)
        switching = previous != TIDE_TARGET
        build_status = restore_status = 0
        try:
            if switching:
                build_status = gradle(f"Set active project to {TIDE_TARGET}")
            if build_status == 0:
                build_status = gradle(f":{TIDE_TARGET}:build", "-x", "test")
        finally:
            if switching:
                task = "Reset active project" if previous == TIDE_DEFAULT else f"Set active project to {previous}"
                try:
                    restore_status = gradle(task)
                    if restore_status == 0 and one_value(state, pattern) != previous:
                        raise ValueError(f"Stonecutter did not restore Tide target {previous}")
                except (OSError, ValueError) as exc:
                    print(f"pack-artifacts: {exc}", file=sys.stderr)
                    restore_status = 1
                if restore_status:
                    print(f"pack-artifacts: could not restore Tide target {previous} (exit {restore_status})",
                          file=sys.stderr)
        return build_status or restore_status


def boot_profile() -> str:
    if os.environ.get("BOOT_OURS", "1") != "1":
        return "none"
    return "partial" if os.environ.get("BOOT_ALLOW_PARTIAL") == "1" else "full"


def sync_datapacks(root: Path, destination: Path) -> None:
    for metadata in sorted((root / "datapacks").glob("*/pack.mcmeta")):
        source = metadata.parent
        target = destination / source.name
        target.mkdir(parents=True, exist_ok=True)
        subprocess.run(["rsync", "-a", "--delete", f"{source}/", f"{target}/"], check=True)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("build", help="build the root pack mods and standalone Tide")
    staging = commands.add_parser("stage", help="stage the selected set of built JARs")
    staging.add_argument("destination", type=Path)
    staging.add_argument("--profile", choices=("full", "partial", "none", "boot"), default="full")
    staging.add_argument("--datapacks", type=Path, help="sync tracked datapacks to this installation path")
    staging.add_argument("--track", action="store_true", help="persist ownership for an existing instance")
    staging.add_argument("--jars", choices=JAR_SETS, default="all",
                         help="all our jars (servers, boots), shared (every player) or host (host-only, e.g. Exile Writer)")
    args = parser.parse_args()
    try:
        if args.command == "build":
            queue = ROOT / "tools/game-slot/build.py"
            result = subprocess.run([sys.executable, queue, "buildMods"], cwd=ROOT, check=False)
            return result.returncode or build_tide(ROOT / "mods/tide")
        profile = boot_profile() if args.profile == "boot" else args.profile
        names = stage(ROOT, args.destination, profile, args.track, args.jars)
        if args.datapacks is not None:
            sync_datapacks(ROOT, args.datapacks)
        print(f"Pack JARs ({profile}): {' '.join(names) if names else '(none)'}")
        return 0
    except (OSError, ValueError, subprocess.CalledProcessError) as exc:
        print(f"pack-artifacts: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
