#!/usr/bin/env python3
"""Capture Every Compat's generated output once and stage it for the exact pack."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import shutil
import tempfile
import time
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

PROVIDER = "everycomp-dynamic_resources"
CACHE = {"client": "dynamic-resource-pack-cache", "server": "dynamic-data-pack-cache"}
TREE = {"client": "assets", "server": "data"}
MANIFEST = "exile-everycompat-snapshot.json"
MOD_INPUTS = ("config", "defaultconfigs", "moonlight-global-datapacks")


def digest(path, algorithm):
    value = hashlib.new(algorithm)
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(block)
    return value.hexdigest()


def game_jars(game):
    return {
        "mods/" + path.name: digest(path, "sha512")
        for path in sorted((game / "mods").glob("*.jar"))
    }


def pack_files(root):
    return {path.relative_to(root).as_posix(): path for folder in MOD_INPUTS
            for path in (root / folder).rglob("*") if path.is_file()}


def read_snapshot(archive):
    manifest = json.loads(archive.read(MANIFEST))
    if manifest.get("format") != 1 or manifest.get("side") not in ("client", "server", "integrated"):
        raise ValueError("unsupported Every Compat snapshot")
    names = archive.namelist()
    if len(names) != len(set(names)) or set(names) != {MANIFEST, *manifest["files"]}:
        raise ValueError("snapshot entries differ from the manifest")
    allowed = ("client", "server") if manifest["side"] == "integrated" else (manifest["side"],)
    for name in manifest["files"]:
        p = PurePosixPath(name)
        if name != p.as_posix() or p.is_absolute() or ".." in p.parts:
            raise ValueError(f"invalid snapshot path: {name}")
        if not any(name == f"{CACHE[side]}/hash.txt"
                   or name.startswith(f"{CACHE[side]}/{PROVIDER}/{TREE[side]}/") for side in allowed):
            raise ValueError(f"unexpected snapshot entry: {name}")
    for side in allowed:
        if f"{CACHE[side]}/hash.txt" not in names or not any(
            name.startswith(f"{CACHE[side]}/{PROVIDER}/{TREE[side]}/") for name in names
        ):
            raise ValueError(f"missing {side} cache")
    return manifest


def add_entry(archive, name, payload):
    info = ZipInfo(name)
    info.compress_type = ZIP_DEFLATED
    info.external_attr = 0o100644 << 16
    archive.writestr(info, payload)


def release_inputs(args):
    source = pack_files(args.inputs)
    if args.overrides:
        source.update(pack_files(args.overrides))
    if not any(name.startswith("config/everycomp-") for name in source):
        raise ValueError("release inputs must include the Every Compat configuration")
    return {name: digest(path, "sha256") for name, path in source.items()}


def verify_inputs(game, inputs, *, after_launch):
    files = pack_files(game)
    for name, expected in inputs.items():
        installed = files.get(name)
        mutable = name.startswith(("config/", "defaultconfigs/"))
        if installed is None or ((not after_launch or not mutable) and digest(installed, "sha256") != expected):
            raise ValueError(f"capture does not have the exact release input {name}")


def capture_inputs(args):
    game = args.instance
    jars = game_jars(game)
    if not any(Path(name).name.startswith("everycomp-") for name in jars):
        raise ValueError("Every Compat is absent from the capture instance")
    return {"instance": str(game.resolve()), "side": args.side, "jars": jars, "inputs": release_inputs(args)}


def capture_sides(side):
    return ("client", "server") if side == "integrated" else (side,)


def prepare(args):
    receipt = capture_inputs(args)
    verify_inputs(args.instance, receipt["inputs"], after_launch=False)
    for side in capture_sides(args.side):
        root = args.instance / CACHE[side]
        if (root / "hash.txt").exists() or (root / PROVIDER).exists():
            raise ValueError(f"{side} cache already exists in the capture instance")
    receipt["prepared_ns"] = time.time_ns()
    with args.receipt.open("x", encoding="utf-8") as stream:
        json.dump(receipt, stream, sort_keys=True)
    print(f"Verified cold capture inputs ({args.side})")


def capture(args):
    game = args.instance
    actual = capture_inputs(args)
    prepared_ns = 0
    if args.receipt:
        receipt = json.loads(args.receipt.read_text(encoding="utf-8"))
        prepared_ns = receipt.pop("prepared_ns")
        if receipt != actual or type(prepared_ns) is not int or prepared_ns <= 0:
            raise ValueError("cold capture receipt does not match this instance, side, jars or release inputs")
    verify_inputs(game, actual["inputs"], after_launch=bool(args.receipt))

    log_path = game / "logs/latest.log"
    log_time = log_path.stat().st_mtime_ns
    if log_time <= prepared_ns:
        raise ValueError("capture log predates the cold capture receipt")
    log = log_path.read_text(encoding="utf-8", errors="replace")
    files = {}
    sides = capture_sides(args.side)
    for side in sides:
        root = game / CACHE[side]
        regenerated = "CLIENT_RESOURCES" if side == "client" else "SERVER_DATA"
        completed = f"Generated runtime {regenerated} for pack everycomp:dynamic_resources"
        fingerprint = root / "hash.txt"
        if completed not in log or not re.fullmatch(r"[0-9a-f]{64}", fingerprint.read_text().strip()):
            raise ValueError(f"no completed cold Every Compat {side} generation in latest.log")
        if not prepared_ns < fingerprint.stat().st_mtime_ns <= log_time:
            raise ValueError(f"{side} cache timestamp is outside the capture run")
        resources = sorted((root / PROVIDER / TREE[side]).rglob("*"))
        payload = [p for p in resources if p.is_file()]
        if not payload:
            raise ValueError(f"empty Every Compat {side} output")
        for path in [fingerprint, *payload]:
            if path.is_symlink():
                raise ValueError(f"symlink in cache: {path}")
            files[path.relative_to(game).as_posix()] = path
    generation_failure = (r"\[Every Compat/\].*(?:failed to generate|failed to get the \w*mask texture|"
                          r"resource generation failures|failures across)")
    if re.search(generation_failure, log, re.I):
        raise ValueError("Every Compat reported generation failures in latest.log")
    if re.search(r"crash report (?:has been saved|saved to)", log, re.I):
        raise ValueError("capture instance crashed")
    manifest = {"format": 1, "side": args.side, "jars": actual["jars"], "inputs": actual["inputs"],
                "files": {name: digest(path, "sha256") for name, path in sorted(files.items())}}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=args.output.parent, delete=False) as work:
        temp = Path(work.name)
    try:
        with ZipFile(temp, "w") as archive:
            add_entry(archive, MANIFEST, json.dumps(manifest, sort_keys=True).encode())
            for name, path in sorted(files.items()):
                payload = path.read_bytes()
                if hashlib.sha256(payload).hexdigest() != manifest["files"][name]:
                    raise ValueError(f"capture changed while archiving {name}")
                add_entry(archive, name, payload)
        temp.replace(args.output)
    finally:
        temp.unlink(missing_ok=True)
    print(f"Captured {len(files) - len(sides)} generated entries ({args.side})")


def release_jars(archive, overrides, side):
    index = json.loads(archive.read("modrinth.index.json"))
    jars = {}
    for entry in index["files"]:
        name = entry["path"]
        if name.startswith("mods/") and name.endswith(".jar") and entry.get("env", {}).get(side) != "unsupported":
            jars[name] = entry["hashes"]["sha512"]
    jars.update(game_jars(overrides))
    return jars


def seed(args):
    with ZipFile(args.snapshot) as archive:
        manifest = read_snapshot(archive)
        dest = args.destination
        if args.side != ("server" if manifest["side"] == "server" else "client"):
            raise ValueError("wrong release side for this snapshot")
        if args.mrpack:
            with ZipFile(args.mrpack) as release:
                jars = release_jars(release, args.overrides, args.side)
            inputs = pack_files(args.inputs) | pack_files(args.overrides)
            if set(inputs) != set(manifest["inputs"]):
                raise ValueError("snapshot does not cover this release’s input set")
        else:
            jars = game_jars(dest)
            inputs = pack_files(dest)
        if jars != manifest["jars"]:
            raise ValueError("snapshot was generated with different mod jars")
        if any(name not in inputs or digest(inputs[name], "sha256") != key
               for name, key in manifest["inputs"].items()):
            raise ValueError("snapshot was generated with different pack inputs")
        dest.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=dest) as tmp:
            working = Path(tmp)
            for name, key in manifest["files"].items():
                payload = archive.read(name)
                if hashlib.sha256(payload).hexdigest() != key:
                    raise ValueError(f"damaged snapshot entry: {name}")
                out = working / name
                out.parent.mkdir(parents=True, exist_ok=True)
                out.write_bytes(payload)
            for src in sorted(working.iterdir()):
                root = dest / src.name
                if not root.exists():
                    src.rename(root)
                    continue
                # A partial seed must never mark a different set of providers as current.
                same = root / "hash.txt"
                if (root / PROVIDER).exists() or not same.is_file() or same.read_bytes() != (src / "hash.txt").read_bytes():
                    print(f"Leaving existing {src.name} to Moonlight")
                    continue
                (src / PROVIDER).rename(root / PROVIDER)
    print(f"Checked Every Compat offline snapshot ({manifest['side']})")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    verify = sub.add_parser("prepare", help="verify shipped inputs before the game can expand its configs")
    capt = sub.add_parser("capture")
    verify.add_argument("instance", type=Path)
    verify.add_argument("receipt", type=Path)
    capt.add_argument("instance", type=Path)
    capt.add_argument("output", type=Path)
    capt.add_argument("--receipt", type=Path, help="pre-launch receipt from prepare")
    for command in (verify, capt):
        command.add_argument("--side", choices=("client", "integrated", "server"), required=True)
        command.add_argument("--inputs", type=Path, required=True,
                             help="release assembly containing the config, defaultconfigs and global datapacks")
        command.add_argument("--overrides", type=Path, help="release overrides, including global datapacks")
    stage = sub.add_parser("seed")
    stage.add_argument("snapshot", type=Path)
    stage.add_argument("destination", type=Path)
    stage.add_argument("--side", choices=("client", "server"), required=True)
    stage.add_argument("--mrpack", type=Path)
    stage.add_argument("--overrides", type=Path)
    stage.add_argument("--inputs", type=Path)
    args = parser.parse_args()
    if args.command == "seed" and args.mrpack and (not args.inputs or not args.overrides):
        parser.error("--mrpack requires --inputs and --overrides")
    try:
        {"prepare": prepare, "capture": capture, "seed": seed}[args.command](args)
    except (OSError, ValueError, KeyError) as error:
        parser.exit(1, f"Every Compat cache: {error}\n")


if __name__ == "__main__":
    main()
