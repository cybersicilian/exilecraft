#!/usr/bin/env python3
"""Download the Minecraft 1.21.1 client jar, every mod jar in pack/mods/*.pw.toml and Mojang's Bedrock mob
geometry (bedrock-samples), for the wiki's sprites and 3D icons.

    python3 tools/wiki/fetch_jars.py [DEST]     # default tools/wiki/.jars (gitignored)
    python3 tools/wiki/fetch_jars.py --bedrock [DEST]   # only the Bedrock samples (a local build reading pack-run's jars)

Modrinth files come from their download url; CurseForge files from the forgecdn edge path built from the file id.
Files already present with the right hash are kept, so a cached folder only fetches what changed."""
import hashlib, json, sys, tomllib, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from jardata import JAR_LIST

ROOT = Path(__file__).resolve().parents[2]
ARGS = [x for x in sys.argv[1:] if x != "--bedrock"]
DEST = Path(ARGS[0]) if ARGS else Path(__file__).resolve().parent / ".jars"
MC = "1.21.1"


def get(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "starfall-wiki-build"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def fetch(name: str, url: str, algo: str | None, want: str | None) -> str:
    out = DEST / name
    out.parent.mkdir(exist_ok=True, parents=True)
    if out.is_file() and (not want or hashlib.new(algo, out.read_bytes()).hexdigest() == want):
        return "cached"
    try:
        data = get(url)
    except Exception as e:  # noqa: BLE001 - report and carry on; a missing jar only costs sprites
        return f"failed: {e}"
    if want and hashlib.new(algo, data).hexdigest() != want:
        return "hash mismatch"
    out.write_bytes(data)
    return "ok"


def jobs():
    man = json.loads(get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
    ver = json.loads(get(next(v["url"] for v in man["versions"] if v["id"] == MC)))
    c = ver["downloads"]["client"]
    yield f"minecraft-{MC}-client.jar", c["url"], "sha1", c["sha1"]
    from recipe_inputs import dependencies
    yield from dependencies()
    for f in sorted((ROOT / "pack" / "mods").glob("*.pw.toml")):
        t = tomllib.loads(f.read_text())
        d = t.get("download", {})
        url = d.get("url")
        if not url and d.get("mode") == "metadata:curseforge":
            fid = t.get("update", {}).get("curseforge", {}).get("file-id")
            if fid:
                url = f"https://edge.forgecdn.net/files/{fid // 1000}/{fid % 1000}/{t['filename']}"
        if url and t.get("filename", "").endswith(".jar"):
            yield t["filename"], url, d.get("hash-format"), d.get("hash")


BEDROCK = "https://raw.githubusercontent.com/Mojang/bedrock-samples/main/resource_pack/models/entity/"
# Vanilla mob geometry (Java draws mobs from code; Mojang publishes the same models for Bedrock), for 3D portraits
BEDROCK_FILES = """allay armadillo axolotl bat bee blaze bogged breeze camel cat chicken cod cow creeper dolphin drowned ender_dragon
enderman endermite evoker fox frog ghast glow_squid goat guardian hoglin horse_v2 husk iron_golem llama magma_cube
mooshroom ocelot panda parrot phantom pig piglin pillager polar_bear pufferfish rabbit ravager salmon sheep shulker silverfish skeleton slime
sniffer snow_golem spider squid stray strider tadpole turtle vex villager villager_v2 vindicator warden witch
wither_boss wither_skeleton wolf zombie zombie_villager zombie_villager_v2""".split()


def bedrock_jobs():
    for n in BEDROCK_FILES:
        yield f"bedrock/{n}.geo.json", BEDROCK + f"{n}.geo.json", None, None


def main():
    DEST.mkdir(parents=True, exist_ok=True)
    (DEST / "bedrock").mkdir(exist_ok=True)
    js = ([] if "--bedrock" in sys.argv else list(jobs())) + list(bedrock_jobs())
    with ThreadPoolExecutor(8) as ex:
        res = list(ex.map(lambda j: (j[0], fetch(*j)), js))
    if "--bedrock" not in sys.argv:
        names = [n for n, r in res if r in ("ok", "cached") and "/" not in n and n.endswith((".jar", ".zip"))]
        (DEST / JAR_LIST).write_text("\n".join(names) + "\n", encoding="utf-8")
    bad = [(n, r) for n, r in res if r not in ("ok", "cached")]
    print(f"{len(js) - len(bad)}/{len(js)} jars in {DEST}")
    for n, r in bad:
        print(f"  {n}: {r}")
    if any(n.startswith("wiki/") for n, _ in bad):
        raise SystemExit("Cannot verify the wiki recipe inputs")


if __name__ == "__main__":
    main()
