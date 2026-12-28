"""Package one production JAR with complete, checksum-pinned Temurin JREs."""
import argparse
from hashlib import sha256
import json
import os
from pathlib import Path
import plistlib
import shutil
import struct
import subprocess
import tempfile
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parent
ART = ROOT.parent/"icons"
LOCK = json.loads((ROOT/"runtimes.json").read_text())


def run(*cmd, **kwargs):
    subprocess.run(cmd, check=True, **kwargs)


def runtime(cache, key):
    spec = LOCK[key]
    path = cache/spec["link"].split("/")[-1]
    if not path.exists():
        run("curl", "--fail", "-L", "--proto", "=https", "--retry", "2", "-o", path, spec["link"])
    if sha256(path.read_bytes()).hexdigest() != spec["checksum"]:
        raise ValueError(f"Runtime checksum mismatch for {path}")
    return path


def ico(images):
    index = struct.pack("<HHH", 0, 1, len(images))
    body = b""
    for n, png in images.items():
        index += struct.pack("<BBBBHHII", n%256, n%256, 0, 0, 1, 32, len(png), 6+16*len(images)+len(body))
        body += png
    return index+body


def pngs(tmp):
    images = {16: (ART/"16.png").read_bytes(), 1024: (ART/"launcher.png").read_bytes()}
    for size in (32, 48, 64, 128, 180, 256, 512):
        out = tmp/f"{size}.png"
        run("sips", "-z", str(size), str(size), ART/"launcher.png", "--out", out, stdout=subprocess.DEVNULL)
        images[size] = out.read_bytes()
    return images


def refresh_icons():
    """Regenerate portable assets on macOS after changing launcher.png or the hand-pixelled 16.png."""
    with tempfile.TemporaryDirectory() as folder:
        images = pngs(Path(folder))
    (ART/"32.png").write_bytes(images[32])
    (ART/"apple-touch-icon.png").write_bytes(images[180])
    (ART/"favicon.ico").write_bytes(ico({n: images[n] for n in (16, 32, 48)}))


def icons(tmp):
    images = pngs(tmp)
    chunks = b""
    for tag, size in ((b"icp4",16), (b"icp5",32), (b"ic11",32), (b"ic12",64),
                      (b"ic07",128), (b"ic08",256), (b"ic13",256), (b"ic09",512),
                      (b"ic14",512), (b"ic10",1024)):
        png = images[size]
        chunks += struct.pack(">4sI", tag, 8+len(png))+png
    (tmp/"Exilecraft.icns").write_bytes(struct.pack(">4sI", b"icns", 8+len(chunks))+chunks)
    (tmp/"Exilecraft.ico").write_bytes(ico({n: images[n] for n in (16, 32, 48, 64, 128, 256)}))


def mac(tmp, source, jar, version, dest, arch):
    app = tmp/arch/"Exilecraft.app"
    root = app/"Contents"
    res = root/"Resources"
    (root/"MacOS").mkdir(parents=True)
    (res/"runtime").mkdir(parents=True)
    run("tar", "-xzf", source, "-C", res/"runtime", "--strip-components=1")
    java = res/"runtime/Contents/Home/bin/java"
    run("lipo", java, "-verify_arch", arch)
    run("codesign", "--verify", "--strict", java)
    shutil.copyfile(jar, res/"Exilecraft.jar")
    shutil.copyfile(tmp/"Exilecraft.icns", res/"Exilecraft.icns")
    info = dict(CFBundleIdentifier="dev.exilecraft.launcher", CFBundleExecutable="Exilecraft",
                CFBundleName="Exilecraft", CFBundleDisplayName="Exilecraft", CFBundlePackageType="APPL",
                CFBundleVersion=version, CFBundleShortVersionString=version,
                CFBundleIconFile="Exilecraft.icns", LSMinimumSystemVersion="11.0",
                NSHighResolutionCapable=True, LSApplicationCategoryType="public.app-category.games")
    (root/"Info.plist").write_bytes(plistlib.dumps(info))
    run("xcrun", "clang", "-Os", "-arch", arch, "-mmacosx-version-min=11.0", "-framework", "Cocoa",
        ROOT/"mac.m", "-o", root/"MacOS/Exilecraft")
    run("codesign", "--force", "--sign", "-", app)
    run("codesign", "--verify", "--deep", "--strict", app)
    run("ditto", "-c", "-k", "--norsrc", "--keepParent", app, dest)


def windows(tmp, source, jar, dest, playtest=False, startup=None):
    payload = tmp/"payload.zip"
    hashes = {}
    with ZipFile(source) as jre, ZipFile(payload, "w", ZIP_DEFLATED, compresslevel=5) as z:
        if playtest:
            if not startup:
                raise ValueError("The Windows invitation requires private startup reporting")
            z.comment = b"Exilecraft Windows playtest v2"
        def add(name, contents):
            z.writestr(name, contents)
            hashes[name] = sha256(contents).hexdigest()
        for entry in jre.infolist():
            if not entry.is_dir():
                add("runtime/"+entry.filename.split("/", 1)[1], jre.read(entry))
        add("Exilecraft.jar", jar.read_bytes())
        if playtest:
            add("trial.json",json.dumps(startup).encode())
        z.writestr("hashes.json", json.dumps(hashes, sort_keys=True))
    for name in ("bin/java.exe", "bin/javaw.exe", "lib/security/cacerts", "legal/java.base/LICENSE"):
        if "runtime/"+name not in hashes:
            raise ValueError(f"Missing runtime file {name}")
    src = tmp/"windows"
    shutil.copytree(ROOT/"windows", src)
    run("rsrc", "-arch", "amd64", "-manifest", "launcher.manifest", "-ico", tmp/"Exilecraft.ico",
        "-o", "app_windows_amd64.syso", cwd=src)
    digest = sha256(payload.read_bytes()).hexdigest()
    flags = f"-H=windowsgui -s -w -X main.bundleSize={payload.stat().st_size} -X main.bundleSHA={digest}"
    run("go", "build", "-trimpath", "-buildvcs=false", "-ldflags", flags, "-o", dest, ".", cwd=src,
        env=dict(os.environ, GOOS="windows", GOARCH="amd64", CGO_ENABLED="0"))
    with dest.open("ab") as out, payload.open("rb") as body:
        shutil.copyfileobj(body, out)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("cache", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("--target", choices=LOCK)
    parser.add_argument("--playtest", action="store_true", help="Build only the separate Windows performance invitation")
    parser.add_argument("--owner",type=Path,help="Operator owner.json location for the playtest write key")
    args = parser.parse_args()
    startup = None
    if args.playtest:
        if args.target and args.target != "windows-x64":
            parser.error("Playtest requires Windows x64")
        args.target = "windows-x64"
        if not args.owner:
            parser.error("Pass --owner for the playtest write key")
        home=args.owner.resolve().parent
        import re
        key=home/"trial-write.key"
        if key.is_symlink() or key.stat().st_mode & 0o077:
            raise PermissionError("Use a private playtest write key")
        token=key.read_text().strip()
        if not re.fullmatch("[a-zA-Z0-9_-]{64}",token) or token in json.loads((home/"operator-secrets.json").read_text()).values():
            raise ValueError("Invalid trial-write.key")
        for name in ("server-read.key","world-write.key","launcher-read.key"):
            if (home/name).exists() and token==(home/name).read_text().strip():
                raise ValueError("Expected a separate playtest key")
        access=json.loads((home/"launcher-access.json").read_text())
        if not re.fullmatch(r"https://exilecraft-friends[.][a-z0-9-]+[.]workers[.]dev",access["endpoint"]):
            raise ValueError("Unexpected launcher endpoint")
        startup=dict(endpoint=access["endpoint"],token=token)
    with ZipFile(args.jar) as z:
        version = json.loads(z.read("changes.json"))["version"]
        if startup and (json.loads(z.read("launcher-access.json"))!=access or
                        b"EXILECRAFT_OBSERVER" not in z.read("exile/PlayReports.class")):
            raise ValueError("Check the matching trial launcher and owner")
        if json.loads(z.read("launcher-access.json"))["mode"] != "launcher" or not z.read("update.pub"):
            raise ValueError("Expected the self-updating player build")
    args.cache.mkdir(exist_ok=True, parents=True)
    args.out.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory(dir=args.out.resolve()) as folder:
        tmp = Path(folder)
        icons(tmp)
        for key, name in (("mac-aarch64", "Mac-Apple-Silicon.zip"), ("mac-x64", "Mac-Intel.zip"),
                          ("windows-x64", "Windows.exe")):
            if args.target and args.target != key:
                continue
            source = runtime(args.cache, key)
            dest = tmp/("Exilecraft-"+name)
            if key == "windows-x64":
                if args.playtest:
                    dest = tmp/"Exilecraft-Windows-Playtest.exe"
                windows(tmp, source, args.jar, dest, args.playtest, startup)
            else:
                mac(tmp, source, args.jar, version, dest, "arm64" if key=="mac-aarch64" else "x86_64")
            print(sha256(dest.read_bytes()).hexdigest(), dest.name, flush=True)
            dest.replace(args.out/dest.name)


if __name__ == "__main__":
    main()
