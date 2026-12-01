#!/usr/bin/env python3
"""Prints the java command line that launches a NeoForge client for a game directory, one argument per line.

It reads the version profile the Minecraft launcher installed (versions/neoforge-<v>/neoforge-<v>.json and the
vanilla profile it inherits), resolves libraries for this OS and CPU, and fills the launcher's placeholders. The
player is offline ("--userType legacy", a fixed name and UUID): fine for singleplayer, and no account token is
read or passed. Used by boot-client.sh (BOOT_CLIENT=1 in boot-test.sh), #179.

usage: client-launch.py GAME_DIR [--neoforge 21.1.267] [--mc-home ~/Library/Application Support/minecraft]
                        [--java java] [--xmx 8G] [--name Tester] [-- extra game args...]
"""
import argparse
import json
import os
import platform
import sys
import tempfile
import uuid

OS_NAME = {"Darwin": "osx", "Linux": "linux", "Windows": "windows"}[platform.system()]
ARCH = "arm64" if platform.machine() in ("arm64", "aarch64") else "x86_64"


def rule_ok(rules):
    """The launcher's library and argument rules: the last matching rule wins, no rules means allowed."""
    if not rules:
        return True
    allowed = False
    for r in rules:
        os_rule = r.get("os", {})
        if "features" in r:
            continue  # demo mode, custom resolution, quick play: never asked for here
        match = True
        if "name" in os_rule and os_rule["name"] != OS_NAME:
            match = False
        if "arch" in os_rule and os_rule["arch"] not in (ARCH, "x86" if ARCH == "x86_64" else ARCH):
            match = False
        if match:
            allowed = r["action"] == "allow"
    return allowed


def lib_path(lib, libdir):
    art = lib.get("downloads", {}).get("artifact")
    if art and art.get("path"):
        return os.path.join(libdir, art["path"])
    group, name, version, *rest = lib["name"].split(":")
    classifier = f"-{rest[0]}" if rest else ""
    return os.path.join(libdir, *group.split("."), name, version, f"{name}-{version}{classifier}.jar")


def load(versions, vid):
    with open(os.path.join(versions, vid, f"{vid}.json"), encoding="utf-8") as f:
        return json.load(f)


def flatten(args):
    out = []
    for a in args:
        if isinstance(a, str):
            out.append(a)
        elif rule_ok(a.get("rules")):
            v = a["value"]
            out.extend(v if isinstance(v, list) else [v])
    return out


# The pack's JVM flags beside -Xms/-Xmx; pack/README.md tells players to add the same ones in their launcher.
JVM_FLAGS = ["-XX:+UseG1GC", "-XX:MaxGCPauseMillis=50", "-XX:G1ReservePercent=15", "-XX:+AlwaysPreTouch",
             "-XX:+ExplicitGCInvokesConcurrent", "-XX:MetaspaceSize=1G", "-XX:ReservedCodeCacheSize=512m",
             "-XX:+UseStringDeduplication", "-XX:SoftRefLRUPolicyMSPerMB=100"]


def main():
    p = argparse.ArgumentParser()
    p.add_argument("game_dir")
    p.add_argument("--neoforge", default="21.1.267")
    p.add_argument("--mc-home", default=os.path.expanduser("~/Library/Application Support/minecraft"))
    p.add_argument("--java", default="java")
    p.add_argument("--xmx", default="8G")
    p.add_argument("--name", default="Tester")
    p.add_argument("extra", nargs=argparse.REMAINDER)
    a = p.parse_args()

    versions = os.path.join(a.mc_home, "versions")
    libdir = os.path.join(a.mc_home, "libraries")
    neo_id = f"neoforge-{a.neoforge}"
    neo = load(versions, neo_id)
    van = load(versions, neo["inheritsFrom"])

    seen, cp = set(), []
    for lib in neo["libraries"] + van["libraries"]:  # NeoForge's own versions win over vanilla's
        if not rule_ok(lib.get("rules")):
            continue
        key = ":".join(lib["name"].split(":")[:2] + lib["name"].split(":")[3:4])
        if key in seen:
            continue
        seen.add(key)
        path = lib_path(lib, libdir)
        if os.path.exists(path):
            cp.append(path)
        else:
            print(f"missing library {path}", file=sys.stderr)
    # The launcher puts the vanilla client jar on the class path under the NeoForge version's name, which the
    # profile's -DignoreList keeps out of the module layer; use that copy when it is there, else the vanilla one
    # (and ignore it by its own name too, below).
    client_jar = os.path.join(versions, neo_id, f"{neo_id}.jar")
    if not os.path.exists(client_jar):
        client_jar = os.path.join(versions, neo["inheritsFrom"], f"{neo['inheritsFrom']}.jar")
    cp.append(client_jar)

    natives = tempfile.mkdtemp(prefix="fg27-natives-")
    name_uuid = str(uuid.uuid3(uuid.NAMESPACE_OID, "OfflinePlayer:" + a.name)).replace("-", "")
    values = {
        "natives_directory": natives,
        "launcher_name": "fg27-boot-client",
        "launcher_version": "1",
        "classpath": os.pathsep.join(cp),
        "classpath_separator": os.pathsep,
        "library_directory": libdir,
        "version_name": neo_id,
        "auth_player_name": a.name,
        "game_directory": os.path.abspath(a.game_dir),
        "assets_root": os.path.join(a.mc_home, "assets"),
        "assets_index_name": van["assetIndex"]["id"],
        "auth_uuid": name_uuid,
        "auth_access_token": "0",
        "clientid": "0",
        "auth_xuid": "0",
        "user_type": "legacy",
        "version_type": "release",
    }

    def fill(s):
        for k, v in values.items():
            s = s.replace("${" + k + "}", v)
        return s

    jvm = [fill(x) for x in flatten(van["arguments"]["jvm"]) + flatten(neo["arguments"]["jvm"])]
    jar_name = os.path.basename(client_jar)
    jvm = [x + "," + jar_name if x.startswith("-DignoreList=") and jar_name not in x.split("=", 1)[1].split(",")
           else x for x in jvm]
    game = [fill(x) for x in flatten(van["arguments"]["game"]) + flatten(neo["arguments"]["game"])]
    extra = a.extra[1:] if a.extra[:1] == ["--"] else a.extra
    # 240 MB (the default) fills in this pack, and a full code cache forces a GC every few seconds and drops compiled
    # code (#1332). G1 shares the bytes of equal strings, and soft caches go after 100 ms per free MB unused instead of a
    # second, so a full heap lets go of what was not used for a few minutes (#1358, docs/memory-budget.md).
    # The live heap is 5-6 GB of the 8 (1 Dec JFRs): with G1's default 10% reserve, young collections ran out of
    # to-space and ended in 1.0-1.7 s full GCs about twice a session. A 15% reserve and a 50 ms goal stop that, a fixed
    # pre-touched heap stops load-time resizing, a 1 GB metaspace trigger skips seven load-time GCs, and System.gc()
    # runs concurrently (#1333, docs/memory-budget.md).
    cmd = [a.java, f"-Xms{a.xmx}", f"-Xmx{a.xmx}"] + JVM_FLAGS + jvm + [neo["mainClass"]] + game + extra
    print("\n".join(cmd))


if __name__ == "__main__":
    main()
