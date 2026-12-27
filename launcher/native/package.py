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
ART = ROOT.parents[1]/"pack/config/fancymenu/assets/exile_emblem.png"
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


def icons(tmp):
    folder = tmp/"Exilecraft.iconset"
    folder.mkdir()
    for size in (16, 32, 128, 256, 512):
        for scale in (1, 2):
            name = f"icon_{size}x{size}" + ("@2x" if scale == 2 else "") + ".png"
            run("sips", "-z", str(size*scale), str(size*scale), ART, "--out", folder/name,
                stdout=subprocess.DEVNULL)
    chunks = b""
    for tag, size in zip((b"icp4", b"icp5", b"ic07", b"ic08", b"ic09", b"ic10"), (16,32,128,256,512,1024)):
        png = (folder/(f"icon_{size}x{size}.png" if size<1024 else "icon_512x512@2x.png")).read_bytes()
        chunks += struct.pack(">4sI", tag, 8+len(png))+png
    (tmp/"Exilecraft.icns").write_bytes(struct.pack(">4sI", b"icns", 8+len(chunks))+chunks)
    sizes = (16, 32, 128, 256)
    index = struct.pack("<HHH", 0, 1, len(sizes))
    images = b""
    for n in sizes:
        png = (folder/f"icon_{n}x{n}.png").read_bytes()
        index += struct.pack("<BBBBHHII", n%256, n%256, 0, 0, 1, 32, len(png), 6+16*len(sizes)+len(images))
        images += png
    (tmp/"Exilecraft.ico").write_bytes(index+images)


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


def windows(tmp, source, jar, dest):
    payload = tmp/"payload.zip"
    hashes = {}
    with ZipFile(source) as jre, ZipFile(payload, "w", ZIP_DEFLATED, compresslevel=5) as z:
        def add(name, contents):
            z.writestr(name, contents)
            hashes[name] = sha256(contents).hexdigest()
        for entry in jre.infolist():
            if not entry.is_dir():
                add("runtime/"+entry.filename.split("/", 1)[1], jre.read(entry))
        add("Exilecraft.jar", jar.read_bytes())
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
    args = parser.parse_args()
    with ZipFile(args.jar) as z:
        version = json.loads(z.read("changes.json"))["version"]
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
                windows(tmp, source, args.jar, dest)
            else:
                mac(tmp, source, args.jar, version, dest, "arm64" if key=="mac-aarch64" else "x86_64")
            print(sha256(dest.read_bytes()).hexdigest(), dest.name, flush=True)
            dest.replace(args.out/dest.name)


if __name__ == "__main__":
    main()
