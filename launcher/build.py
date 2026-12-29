"""Build with JDK 21+, optionally test or prepare a private release channel."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import tomllib
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parent
GSON = "com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"
CHECK = "57928d6e5a6edeb2abd3770a8f95ba44dce45f3b23b7a9dc2b309c581552a78b"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def gson(temp):
    gradle = Path.home() / ".gradle/caches/modules-2/files-2.1/com.google.code.gson/gson/2.11.0"
    for path in [Path.home() / ".m2/repository" / GSON, *gradle.glob("*/gson-2.11.0.jar")]:
        if path.is_file() and digest(path) == CHECK:
            return path
    jar = temp / "gson.jar"
    urllib.request.urlretrieve("https://repo.maven.apache.org/maven2/" + GSON, jar)
    if digest(jar) != CHECK:
        raise ValueError("Gson checksum mismatch")
    return jar


def build(temp, out, tests, https, delivery, access=None):
    classes = temp / "classes"
    classes.mkdir()
    dh = tomllib.loads((ROOT.parent/"pack/mods/distanthorizons.pw.toml").read_text())
    if dh["side"] != "client" or not dh["option"]["optional"] or dh["download"]["hash-format"] != "sha512":
        raise ValueError("Check Compact exclusions before shipping a changed Distant Horizons dependency")
    (classes/"compact-mod.json").write_text(json.dumps(dict(name=dh["filename"], sha512=dh["download"]["hash"])))
    features = json.loads((ROOT/"feature-groups.json").read_text())
    pins = {}
    for key, slugs in features.items():
        for slug in slugs:
            mod = tomllib.loads((ROOT.parent/"pack/mods"/(slug + ".pw.toml")).read_text())
            if mod["side"] != "client" or mod["download"]["hash-format"] != "sha512":
                raise ValueError("Recheck client-only feature " + slug)
            name = mod["filename"]
            if name in pins:
                raise ValueError("Duplicate optional file " + name)
            pins[name] = {"option": key, "sha512": mod["download"]["hash"]}
    (classes/"client-features.json").write_text(json.dumps(pins))
    requirements = {
        "title": ["konkrete", "melody"],
        "iris": ["sodium", "enhanced-celestials-2-core", "data-anchor", "corgilib", "create"],
        "trains": ["create"], "animations": ["puzzles-lib"], "seamless": ["yacl"],
        "perception": ["shatterbyte-lib", "architectury-api"], "immersiveUi": ["shatterbyte-lib"],
    }
    required = {k: [tomllib.loads((ROOT.parent/"pack/mods"/(slug+".pw.toml")).read_text())["filename"]
                    for slug in names] for k, names in requirements.items()}
    (classes/"feature-dependencies.json").write_text(json.dumps(required))
    with zipfile.ZipFile(gson(temp)) as lib:
        lib.extractall(classes, [n for n in lib.namelist() if n.startswith("com/google/gson/")])
    shutil.copy(ROOT / "LICENSE-Gson.txt", classes)
    from delivery.release_notes import offline_history
    history = offline_history(json.loads((ROOT / "changes.json").read_text()))
    (classes / "changes.json").write_text(json.dumps(history, ensure_ascii=False), encoding="utf-8")
    shutil.copy(ROOT / "update.pub", classes)
    assets = ROOT.parent / "pack/config/fancymenu/assets"
    for name in ("exilecraft_title.jpg", "exilecraft_logo.png"):
        shutil.copy(assets / name, classes)
    for name in ("16.png", "32.png", "launcher.png", "favicon.ico", "apple-touch-icon.png"):
        shutil.copy(ROOT / "icons" / name, classes)
    sources = list((ROOT / "src").glob("*.java"))
    sources.append(ROOT.parent / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/client/perf/PlayRequest.java")
    sources.append(ROOT.parent / "mods/exile-earlywindow/src/main/java/com/cybersicilian/exile_earlywindow/GameStart.java")
    sources.append(ROOT.parent / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/ui/client/dusk/Dusk.java")
    if tests:
        sources.extend((ROOT / "test").glob("*.java"))
    subprocess.run(["javac", "--release", "21", "-encoding", "UTF-8", "-cp", classes,
                    "-d", classes, *sources], check=True)
    server = classes/"server-address.txt"
    if tests:
        server.write_text("192.0.2.5:25565", encoding="ascii")
        subprocess.run(["java", "-Djava.awt.headless=true", "-ea", "-cp", classes, "exile.Check", *tests[1:]], check=True)
    if https:
        import sys
        subprocess.run([sys.executable, ROOT / "test/https.py", classes], check=True)
    if delivery:
        import sys
        subprocess.run([sys.executable, "-B", ROOT / "delivery/test_delivery.py", classes, *tests[1:]], check=True)
    server.unlink(missing_ok=True)
    if access:
        address=access.with_name("server-address.txt")
        if address.exists():
            entries = address.read_text(encoding="ascii").splitlines()
            if not 1 <= len(entries) <= 16:
                raise ValueError("Expected a server address and optional aliases")
            for entry in entries:
                host, sep, port = entry.partition(":")
                if (len(host) > 253 or not all(re.fullmatch(r"[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?", label)
                                               for label in host.split("."))
                        or sep and (not port.isdigit() or not 1 <= int(port) <= 65535)):
                    raise ValueError("Invalid Minecraft server address")
            server.write_text("\n".join(entries), encoding="ascii")
        data=json.loads(access.read_text())
        if (set(data)!={"mode","endpoint","channel","read"} or data["mode"]!="launcher"
                or data["channel"] not in ("stable","beta","nightly")
                or not re.fullmatch(r"https://[a-z0-9.-]+",data["endpoint"])
                or not re.fullmatch("[a-zA-Z0-9_-]{64}",data["read"])):
            raise ValueError("Expected launcher-only configuration")
        (classes/"launcher-access.json").write_text(json.dumps(data))
    for test in (classes / "exile").glob("Check*.class"):
        test.unlink()
    subprocess.run(["jar", "--create", "--file", temp / "Exilecraft.jar",
                    "--main-class", "exile.Launcher", "-C", classes, "."], check=True)
    (temp / "Exilecraft.jar").replace(out / "Exilecraft.jar")
    for name in ("Exilecraft.command", "Exilecraft.bat"):
        shutil.copy2(ROOT / name, out / name)
    if access:
        archive=temp/"Exilecraft-Player.zip"
        with zipfile.ZipFile(archive,"w",compression=zipfile.ZIP_DEFLATED) as z:
            for name in ("Exilecraft.command","Exilecraft.bat","Exilecraft.jar"):
                z.write(out/name,"Exilecraft/"+name)
        archive.replace(out/archive.name)


def release(pack, label, out):
    with zipfile.ZipFile(pack) as archive:
        index = json.loads(archive.read("modrinth.index.json"))
        if index["name"] != "Exilecraft" or "overrides/mods/exile_core.jar" not in archive.namelist():
            raise ValueError("Expected a complete Exilecraft export")
        for item in index["files"]:
            if item.get("env", {}).get("client", "required") == "required":
                if not any(url.startswith("https://cdn.modrinth.com/") for url in item["downloads"]):
                    raise ValueError(f"Missing Modrinth source for {item['path']}")
        from delivery.pack_version import release_version
        version = release_version(index, archive)
    sha = digest(pack)
    filename = f"Exilecraft-{version}.mrpack"
    target = out / filename
    if not target.exists():
        shutil.copyfile(pack, target)
    if digest(target) != sha:
        raise ValueError(f"Conflicting or incomplete archive at {target}")
    meta = dict(versionId=version, release=label or version, file=filename, sha256=sha)
    with tempfile.NamedTemporaryFile(dir=out, mode="w", delete=False) as f:
        json.dump(meta, f, indent=2)
    Path(f.name).replace(out / "release.json")
    print(meta)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, default=ROOT.parent / "dist/launcher")
    parser.add_argument("--launcher-access",type=Path,help="Embed read-only launcher-access.json")
    parser.add_argument("--test", action="store_true")
    parser.add_argument("--https", action="store_true", help="Exercise private HTTPS uploads on loopback")
    parser.add_argument("--delivery", action="store_true", help="Use local Miniflare R2 over HTTPS")
    parser.add_argument("--smoke", type=Path, help="Test against this real mrpack in a disposable profile")
    parser.add_argument("--reuse", type=Path, help="Read verified dependencies from this game directory")
    parser.add_argument("--pack", type=Path)
    parser.add_argument("--label")
    args = parser.parse_args()
    args.out.mkdir(exist_ok=True, parents=True)
    tests = ["test"] if args.test or args.smoke or args.https or args.delivery else []
    if args.smoke:
        tests.extend([args.smoke.resolve(), args.reuse.resolve() if args.reuse else ""])
    with tempfile.TemporaryDirectory(dir=args.out) as folder:
        build(Path(folder), args.out, tests, args.https, args.delivery, args.launcher_access)
    if args.pack:
        release(args.pack, args.label, args.out)
