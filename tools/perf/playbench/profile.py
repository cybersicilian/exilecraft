"""Verify an Exilecraft registration including per-feature pin placement. Read only."""
from __future__ import annotations
from dataclasses import dataclass
import hashlib
import json
from pathlib import Path
import re
import tomllib
from zipfile import ZipFile

from .telemetry import require

ROOT = Path(__file__).resolve().parents[3]
KEY = re.compile(r"[a-zA-Z][a-zA-Z0-9]{0,63}")
DIGEST = re.compile("[a-f0-9]{64}")


def unique(entries):
    data = dict(entries)
    require(len(entries) == len(data), "Duplicate JSON keys")
    return data


def load(path):
    require(path.is_file() and not path.is_symlink(), "Missing or linked input")
    return json.loads(path.read_bytes(), object_pairs_hook=unique)


def digest(path, algorithm="sha256"):
    require(path.is_file() and not path.is_symlink(), "Missing or linked file")
    with path.open("rb") as src:
        return hashlib.file_digest(src, algorithm).hexdigest()


def groups(root=ROOT):
    """Use launcher source groups, then resolve each slug using the pack's own SHA-512 pin."""
    result = {}
    for key, slugs in load(root / "launcher/feature-groups.json").items():
        require(KEY.fullmatch(key) and slugs, "Invalid feature key")
        for slug in slugs:
            require(re.fullmatch("[a-z0-9_-]+", slug), "Invalid feature slug")
            pin = tomllib.loads((root / "pack/mods" / (slug+".pw.toml")).read_text(encoding="utf-8"))
            name, download = pin["filename"], pin["download"]
            require(name not in result and re.fullmatch(r"[^/\\:]+\.jar", name) and pin["side"] == "client"
                    and download["hash-format"] == "sha512" and re.fullmatch("[a-f0-9]{128}", download["hash"]),
                    "Ambiguous client feature, side or hash")
            result[name] = (key, download["hash"])
    return result


def top_level_ids(jar):
    # Embedded libraries like Flywheel can stay loaded through another mod. Only test the root's mod IDs.
    with ZipFile(jar) as z:
        entry = next((n for n in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml") if n in z.namelist()), None)
        require(entry and z.getinfo(entry).file_size < 1_000_000, "Missing or oversized mod metadata")
        mods = tomllib.loads(z.read(entry).decode("utf-8-sig"))["mods"]
    ids = sorted(mod["modId"] for mod in mods)
    require(ids and all(re.fullmatch("[a-z][a-z0-9_]{1,63}", key) for key in ids), "Invalid mod ID")
    return ids


def validate(manifest, expected, keys):
    require(DIGEST.fullmatch(expected) and manifest["schema"] == 1 and manifest["managed"] is True
            and manifest["buildSha256"] == expected, "Unmanaged or incorrect build")
    require(manifest["profile"] in ("COMPACT","STANDARD") and
            all(type(manifest[k]) is int and manifest[k] > 0 for k in ("heapMiB","physicalMiB","threads"))
            and manifest["gpuTier"] in {"UNKNOWN","LOW","MEDIUM","HIGH","ULTRA"}, "Unknown profile or hardware")
    require("dedicatedGpu" not in manifest or type(manifest["dedicatedGpu"]) is bool, "Invalid dedicated GPU hint")
    require(manifest.get("nativeMemoryTracking", "off") in ("off","summary"), "Unknown native tracking mode")
    options = manifest["options"]
    features = set()
    for key, option in options.items():
        require(KEY.fullmatch(key) and option["choice"] in ("ON","OFF","AUTO")
                and type(option["enabled"]) is bool and option["kind"] in ("feature","optimization"), "Bad option")
        if option["kind"] == "feature":
            features.add(key)
        parent, seen = option.get("requires"), {key}
        while parent is not None:
            require(parent in options and parent not in seen, "Unknown or cyclic launcher dependency")
            seen.add(parent)
            parent = options[parent].get("requires")
        blocked = any(not options[k]["enabled"] for k in seen - {key})
        if blocked or (key == "lightEffects" and manifest["profile"] == "STANDARD"):
            require(not option["enabled"], "Enabled switch with unavailable parent")
        elif option["choice"] != "AUTO":
            require(option["enabled"] == (option["choice"] == "ON"), "Unresolved explicit choice")
    require(features == keys - {"creativecore"}, "Launcher and pin catalog disagree")
    return {k: options[k]["enabled"] for k in features} | {
        "creativecore": options["ambience"]["enabled"] or options["items"]["enabled"]}


@dataclass(frozen=True)
class Registration:
    manifest: dict
    present: dict
    ids: dict
    version: str

    def verify_runtime(self, state, nmt):
        m = self.manifest
        require(state.heap_limit == m["heapMiB"] * (1 << 20) and state.compact == (m["profile"] == "COMPACT"),
                "Runtime heap or profile differs from registration")
        require(nmt == (m.get("nativeMemoryTracking","off") == "summary"), "NMT differs from registration")
        loaded = set(state.mods.split(","))
        require({"minecraft","neoforge","exile_core"} <= loaded, "Missing core mod IDs")
        for group, ids in self.ids.items():
            require(all((name in loaded) == self.present[group] for name in ids), "Feature did not load as registered: "+group)
        return {key: self.present[key] for key in self.ids}


def verify(game, expected, catalog):
    """Before Play, check the active build and the file contents. Never start a process or move mods."""
    base, folder = game.parent, game / "mods"
    pointer = base.parent / ".exilecraft-active"
    require(DIGEST.fullmatch(expected) and game.name == ".minecraft" and base.name == "Exilecraft-"+expected[:12]
            and all(not p.is_symlink() for p in [game, base, folder, pointer]) and pointer.read_text().strip() == expected,
            "Not the expected active instance")
    info = load(base / ".exilecraft-release.json")
    require(info["sha256"] == expected, "Unexpected installed release")
    raw = base / ".content.json"
    require(digest(raw) == expected, "Index hash differs from release")
    index = load(raw)
    version = index["versionId"]
    require(version in info["title"].split() and re.fullmatch(r"[A-Za-z0-9.+_-]+",version)
            and index["dependencies"].get("minecraft") == "1.21.1"
            and index["dependencies"].get("neoforge") == "21.1.267", "Unverified client or loader version")
    receipt = base / ".exilecraft-optimizations.json"
    manifest = load(receipt)
    present = validate(manifest, expected, {key for key,_ in catalog.values()})
    downloads = [(f["path"], "sha512", f.get("hashes", {}).get("sha512")) for f in index["files"]]
    bundled = [(path, "sha256", sha) for path, sha, _ in index["overrides"]]
    jars = {}
    for path, algorithm, sha in downloads + bundled:
        if not path.lower().startswith("mods/") or not path.lower().endswith(".jar"):
            continue
        require(re.fullmatch(r"mods/[^/\\:]+\.jar",path,re.I) and path[5:] not in jars and sha,
                "Unknown, nested or duplicate JAR")
        jars[path[5:]] = (algorithm, sha)
    require(catalog.keys() <= jars.keys() and "exile_core.jar" in jars, "Incomplete build inventory")
    active = set()
    ids = {}
    for name, (algorithm, sha) in jars.items():
        file = folder / name
        if name in catalog:
            key, pin = catalog[name]
            require(algorithm == "sha512" and sha == pin, "Feature pin changed since packaging")
            parked = base / (".exilecraft-compact-"+name+".disabled")
            require(not parked.is_symlink() and not file.is_symlink(), "Linked feature")
            if present[key]:
                require(not parked.exists(), "Duplicate active and parked feature")
            else:
                require(not file.exists(), "Disabled feature still present")
                file = parked
                if not parked.exists() and key == "horizons" and manifest["options"][key]["choice"] == "AUTO":
                    ids[key] = ["distanthorizons"]
                    continue
        if file.parent == folder:
            active.add(name)
        require(digest(file,algorithm) == sha, "Mod checksum mismatch")
        if name in catalog:
            ids.setdefault(catalog[name][0], []).extend(top_level_ids(file))
    require(active == {f.name for f in folder.iterdir() if f.suffix.lower() == ".jar"}, "Extra or missing active mods")
    with ZipFile(folder / "exile_core.jar") as z:
        require("META-INF/exilecraft/client-features-v1" in z.namelist(), "Build has no feature support")
    require(load(receipt) == manifest and pointer.read_text().strip() == expected, "Registration changed during check")
    return Registration(manifest, present, ids, version)
