"""Replay the pinned pack, without merging old and new mod versions or running Gradle."""
from __future__ import annotations

import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tomllib

import recipe_rules
import world
from repo_paths import PACK_RUN, REPO

ROOT = Path(REPO)
CORE = ROOT / "mods/exile-core"
SOURCE = CORE / "src/main/java/com/cybersicilian/exile_core"
RULES = SOURCE / "crafting/rules"
HERE = Path(__file__).resolve().parent


def pinned(extra):
    """Filenames select candidates only. The pack's digest selects the actual provider."""
    folders = [Path(p) for p in extra] + [Path(PACK_RUN) / s / "mods" for s in ("client", "server")]
    missing, jars = [], []
    for meta in sorted((ROOT / "pack/mods").glob("*.pw.toml")):
        row = tomllib.loads(meta.read_text())
        name, digest = row["filename"], row["download"]
        algorithm = digest["hash-format"].replace("-", "")
        for folder in folders:
            jar = folder / name
            if not jar.is_file():
                continue
            with jar.open("rb") as f:
                if hashlib.file_digest(f, algorithm).hexdigest() == digest["hash"].lower():
                    jars.append(jar)
                    break
        else:
            missing.append(name)
    if missing:
        raise SystemExit(f"{len(missing)} absent or changed pinned files. Pass --mods for another local copy.\n"
                         + "\n".join(missing))
    if not jars:
        raise SystemExit("No pack pins found")
    return [*jars, oritech_fork()]


def oritech_fork():
    """Select the fork by its build properties, using the same artifact as the exporter."""
    import runpy
    artifacts = runpy.run_path(str(ROOT / "pack/tools/pack-artifacts.py"))
    jar = next(p for p in artifacts["packaged_jars"](ROOT, "shared") if p.name.startswith("oritech-neoforge-"))
    if not artifacts["usable_jar"](jar):
        raise SystemExit("Build the private Oritech fork before checking the pack.")
    return jar


def version():
    """Changing a pin, the indexer or the vanilla version invalidates the external cache."""
    digest = hashlib.sha256()
    for path in [ROOT / "tools/progression/index_jars.py", ROOT / "pack/pack.toml",
                 *sorted((ROOT / "pack/mods").glob("*.pw.toml"))]:
        digest.update(path.name.encode())
        digest.update(path.read_bytes())
    digest.update(oritech_fork().read_bytes())
    return digest.hexdigest()


def index(output, extra, cache=None):
    """Cache only immutable providers. Always read source and datapacks again."""
    script = str(ROOT / "tools/progression/index_jars.py")
    output.mkdir(exist_ok=True, parents=True)
    if any(output.iterdir()):
        raise SystemExit("Use an empty directory for the pinned index")
    external = cache or output
    stamp = external / "external.lock"
    if stamp.is_file():
        record = json.loads(stamp.read_text())
        if record.get("version") != version():
            raise SystemExit("Pack or indexer changed. Choose a fresh --cache or omit it.")
        print(f"Checking {len(record['files'])} cached external providers.", flush=True)
        expected = set(record["files"])
        if expected != {p.name for p in external.glob("*.json")} or not expected:
            raise SystemExit("Incomplete or mixed cache. Use a fresh --cache.")
        for name, digest in record["files"].items():
            path = external / name
            if digest != hashlib.sha256(path.read_bytes()).hexdigest():
                raise SystemExit(f"Changed index {name}. Use a fresh --cache.")
    else:
        if external.exists() and any(external.iterdir()):
            raise SystemExit("Use an empty directory for --cache")
        jars = pinned(extra)
        print(f"Verified {len(jars)} pins. Indexing them with vanilla and NeoForge.", flush=True)
        subprocess.run([sys.executable, "-B", script, str(external), "--vanilla", *jars], check=True)
        names, files = set(), {}
        for path in external.glob("*.json"):
            raw = path.read_bytes()
            data = json.loads(raw)
            if data.get("errors"):
                raise SystemExit(f"{path.name}: {data['errors']}")
            names.add(data["jar"])
            files[path.name] = hashlib.sha256(raw).hexdigest()
        missing = {p.name for p in jars} - names
        if missing or len(names) != len(jars) + 2:
            raise SystemExit(f"Index filename collision: {sorted(missing)}")
        if cache:
            stamp.write_text(json.dumps({"version": version(), "files": files}, sort_keys=True))
    local = output / "local"
    subprocess.run([sys.executable, "-B", script, str(local), *world.our_resources()], check=True)
    if external != output:
        for path in external.glob("*.json"):
            (output / path.name).symlink_to(path.resolve())
    for path in local.glob("*.json"):
        data = json.loads(path.read_text())
        if data.get("errors"):
            raise SystemExit(f"{path.name}: {data['errors']}")
        if (output / path.name).exists():
            raise SystemExit(f"Provider collision for {path.name}")
        path.rename(output / path.name)


def java_replay(folder, source=SOURCE):
    """Use the cached development classpath for ResourceLocation. No live registry or server."""
    dev = CORE / "build/moddev"
    legacy = dev / "gameTestServerLegacyClasspath.txt"
    if not legacy.exists():
        raise SystemExit("Supply a populated local NeoForge development classpath for Exile Core")
    cp = [str(folder), str(CORE / "src/main/resources")]
    cp.extend(str(p) for p in sorted((dev / "artifacts").glob("*-merged.jar")))
    cp.extend(legacy.read_text().splitlines())
    cp = os.pathsep.join(cp)
    names = (HERE / "replay-rules.txt").read_text(encoding="utf-8").split()
    sources = [source / "crafting/rules" / (name + ".java") for name in names]
    subprocess.run(["javac", "-J-Xmx640m", "-J-XX:ActiveProcessorCount=2", "-proc:none", "-implicit:none", "-sourcepath", "",
                    "-encoding", "UTF-8", "-classpath", cp, "-d", folder, HERE / "Replay.java",
                    source / "multiblock/installation/Installation.java", *sources], check=True, cwd=folder)
    subprocess.run(["java", "-Xmx1100m", "-XX:ActiveProcessorCount=2", "-cp", cp,
                    "com.cybersicilian.exile_core.crafting.rules.Replay", folder], check=True, cwd=folder)


def read_index(path, folder):
    """ID cuts -> shelter/joinery/installations/fabrication -> result cuts -> ingredient rewrites."""
    prior = {}

    def fit(recipes, items):
        prior.update(recipes)
        with (folder / "input").open("w") as f:
            for key, row in sorted(recipes.items()):
                f.write(key + " " + json.dumps(row, separators=(",", ":")) + "\n")
        (folder / "items").write_text("\n".join(sorted(items)))
        java_replay(folder)
        recipes.clear()
        with (folder / "fitted").open() as f:
            for line in f:
                key, row = line.split(" ", 1)
                recipes[key] = json.loads(row)

    pack = world.load(str(path), fit_recipes=fit)
    recipe_rules.load().drop(prior)  # baseline without the fittings, with the same parsed-result cuts
    return pack, prior
