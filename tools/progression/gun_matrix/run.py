"""Run the gun matrix after building core, tinkers and compat. Pass a fresh output directory and optionally a directory of built Exile jars."""
from pathlib import Path
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
CACHE = Path.home() / ".gradle/caches/modules-2/files-2.1"
MD = ROOT / "mods/exile-core/build/moddev"


def one(folder, pattern):
    path, = folder.glob(pattern)
    return path


def sha(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def stage(path, folder):
    if path.name.startswith(("exile_tinkers-", "exile_compat-")):
        with zipfile.ZipFile(path) as src, zipfile.ZipFile(folder / path.name, "w") as dst:
            for entry in src.infolist():
                data = src.read(entry)
                if entry.filename.endswith(".class") and b"net/neoforged/neoforge/gametest/GameTestHolder;" in data:
                    continue
                dst.writestr(entry, data)
    else:
        shutil.copy(path, folder)


def built(name, directory):
    return one(directory or ROOT / f"mods/exile-{name}/build/libs", f"exile_{name}-0.1.0.jar")


def main(output, directory):
    output.mkdir(parents=True, exist_ok=False)
    mods, qa, core = (output / name for name in ("mods", "qa", "core"))
    mods.mkdir()
    (output / "config").mkdir()
    (output / "config/fml.toml").write_text("versionCheck = false\nmaxThreads = 1\n")
    (output / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nenable-rcon=false\nenable-query=false\n"
        "view-distance=4\nsimulation-distance=4\n")
    java = Path(subprocess.check_output(["/usr/libexec/java_home", "-v", "21"], text=True).strip()) / "bin"
    libs = [one(CACHE, dep + "/*/*.jar") for dep in (
        "net.neoforged/DevLaunch/1.0.2", "maven.modrinth/gedNE4y2/HJZB6bmA",
        "io.github.llamalad7/mixinextras-neoforge/0.5.5")]
    libs.append(MD / "artifacts/neoforge-21.1.267.jar")
    libs.extend(Path(line) for line in (MD / "gameTestServerLegacyClasspath.txt").read_text().splitlines() if line)
    prefixes = ("irons_artifice irons_lib geckolib ntgl create-1. create-gunsmithing NeoTinkers NeoMantle "
                "curios architectury Apotheosis- ApothicAttributes Placebo").split()
    dependencies = [one(ROOT / "pack-run/client/mods", prefix + "*.jar") for prefix in prefixes]
    dependencies.extend(built(name, directory)
                        for name in ("tinkers", "compat"))
    for path in dependencies:
        stage(path, mods)
    jar = built("core", directory)
    with zipfile.ZipFile(jar) as archive:
        for name in archive.namelist():
            # NeoForge reflects over unrelated optional mods' test signatures before filtering namespaces.
            if "/exile_core/compat/" in name and name.endswith(".class") and (
                    b"net/neoforged/neoforge/gametest/GameTestHolder;" in archive.read(name)):
                continue
            archive.extract(name, core)
    structure = qa / "data/exile_guntest/structure"
    structure.mkdir(parents=True)
    shutil.copy(core / "data/exile_core/structure/empty.nbt", structure)
    sources = sorted(HERE.glob("*.java"))
    runtime = sorted(mods.glob("*.jar"))
    (output / "inputs.json").write_text(json.dumps(
        {path.name: sha(path) for path in [*sources, jar, *dependencies, *libs]}, indent=2))
    subprocess.run([java / "javac", "-proc:none", "-d", qa, "-cp",
                    os.pathsep.join(map(str, [core, *runtime, *libs])), *sources], check=True)
    vm = [arg for arg in (MD / "gameTestServerRunVmArgs.txt").read_text().splitlines()
          if not arg.startswith(("-Dneoforge.enabledGameTestNamespaces", "-Dfml.modFolders="))]
    subprocess.run(["bash", ROOT / "tools/game-slot/game-slot.sh", "GameTest Gun Perks"], cwd=output, check=True)
    with (output / "console.log").open("wb") as log:
        result = subprocess.run([java / "java", *vm, "-Dneoforge.enabledGameTestNamespaces=exile_guntest",
                                 f"-Dfml.modFolders=exile_core%%{qa}:exile_core%%{core}", "-Xms512m", "-Xmx5G",
                                 "-XX:ActiveProcessorCount=4", "-Djava.awt.headless=true", "-cp",
                                 os.pathsep.join(map(str, libs)), "net.neoforged.devlaunch.Main",
                                 "@" + str(MD / "gameTestServerRunProgramArgs.txt")],
                                cwd=output, stdout=log, stderr=subprocess.STDOUT)
    text = (output / "console.log").read_text(errors="replace")
    rows = re.findall(r"CASE (\S+) (\w+) (PASS|FAIL)", text)
    (output / "results.tsv").write_text("gun\tperk\tstatus\n" + "".join("\t".join(row) + "\n" for row in rows))
    header, *lines = (HERE / "coverage.tsv").read_text().splitlines()
    expected = set()
    for line in lines:
        gun, *cells = line.split("\t")
        for perk, applicable in zip(header.split("\t")[1:], cells, strict=True):
            if applicable == "x":
                expected.add((gun, perk))
    actual = {(gun, perk) for gun, perk, status in rows}
    if actual != expected or len(rows) != len(actual):
        raise SystemExit(f"Unexpected coverage. Missing {expected - actual}, extra {actual - expected}")
    failures = [row for row in rows if row[-1] != "PASS"]
    print(len(rows), "checks,", len(failures), "failures in", output)
    if failures or result.returncode or "RESULT " not in text:
        raise SystemExit(1)


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve() if len(sys.argv) > 2 else None)
