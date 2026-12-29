#!/usr/bin/env python3
"""Build and check Exile Lantern, the pack's shader pack.

    python3 shaders/build.py validate   # compile every program, every world, every quality tier (glslangValidator)
    python3 shaders/build.py build      # generate the world stubs and write pack/shaderpacks/ExileLantern.zip
    python3 shaders/build.py all        # both, then refresh the packwiz index
    (every command first lints the Iris rules glslangValidator can't see: #ifdef'd options, custom uniform syntax)

Source lives in shaders/exile-lantern/shaders/ (lib/ and program/). The per-world stub files (world0/, world-1/, ...)
are generated, so the programs exist once. glslangValidator comes from the glslang-tools package (apt or brew).
"""
import hashlib, os, re, shutil, subprocess, sys, tempfile, zipfile

ROOT = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(ROOT, "exile-lantern")
SHADERS = os.path.join(SRC, "shaders")
REPO = os.path.dirname(ROOT)
PACK = os.path.join(REPO, "pack")
ZIP_NAME = "ExileLantern.zip"

# folder -> (DIMENSION value, has a sun)
WORLDS = {
    "": (0, True),  # root fallback
    "world0": (0, True),
    "world-1": (1, False),
    "world1": (2, False),
    "gearward": (3, True),
    "kiln": (4, False),
    "stormwire": (5, True),
    "prism": (6, True),
    "dark_realm": (7, False),
    "aether": (8, True),
    "twilight": (9, True),
    "otherside": (10, False),
    "space": (11, True),
    "elsewhere": (12, True),
}

# stub name -> (program file, extra defines)
PROGRAMS = {
    "shadow": ("shadow", []),
    "gbuffers_basic": ("gbuffers_misc", ["PROGRAM_BASIC"]),
    "gbuffers_textured": ("gbuffers_misc", ["PROGRAM_TEXTURED"]),
    "gbuffers_textured_lit": ("gbuffers_misc", ["PROGRAM_TEXTURED"]),
    "gbuffers_clouds": ("gbuffers_misc", ["PROGRAM_CLOUDS"]),
    "gbuffers_weather": ("gbuffers_misc", ["PROGRAM_WEATHER"]),
    "gbuffers_spidereyes": ("gbuffers_misc", ["PROGRAM_EMISSIVE"]),
    "gbuffers_beaconbeam": ("gbuffers_misc", ["PROGRAM_EMISSIVE"]),
    "gbuffers_armor_glint": ("gbuffers_misc", ["PROGRAM_EMISSIVE"]),
    "gbuffers_lightning": ("gbuffers_misc", ["PROGRAM_LIGHTNING"]),
    "gbuffers_skybasic": ("gbuffers_sky", ["PROGRAM_SKYBASIC"]),
    "gbuffers_skytextured": ("gbuffers_sky", ["PROGRAM_SKYTEXTURED"]),
    "gbuffers_terrain": ("gbuffers_lit", ["PROGRAM_TERRAIN"]),
    "gbuffers_block": ("gbuffers_lit", ["PROGRAM_BLOCK"]),
    "gbuffers_entities": ("gbuffers_lit", ["PROGRAM_ENTITIES"]),
    "gbuffers_entities_glowing": ("gbuffers_lit", ["PROGRAM_ENTITIES"]),
    "gbuffers_hand": ("gbuffers_lit", ["PROGRAM_HAND"]),
    "gbuffers_water": ("gbuffers_water", []),
    "gbuffers_hand_water": ("gbuffers_water", ["PROGRAM_HAND"]),
    "dh_terrain": ("gbuffers_dh", ["PROGRAM_DH", "PROGRAM_DH_TERRAIN"]),
    "dh_water": ("gbuffers_dh", ["PROGRAM_DH", "PROGRAM_DH_WATER"]),
    "dh_generic": ("gbuffers_dh", ["PROGRAM_DH", "PROGRAM_DH_GENERIC"]),  # DH clouds, far beacons; Iris needs it
    "composite": ("composite", []),
    "final": ("final", []),
}

VERSION = "#version 410 compatibility"


def stub(world, prog, stage):
    dim, _ = WORLDS[world]
    file, defines = PROGRAMS[prog]
    lines = [VERSION, f"#define DIMENSION {dim}", f"#define {stage}"]
    lines += [f"#define {d}" for d in defines]
    lines.append(f'#include "/program/{file}.glsl"')
    return "\n".join(lines) + "\n"


def programs_for(world):
    has_sun = WORLDS[world][1]
    return [p for p in PROGRAMS if p != "shadow" or has_sun]


BLOCK_PROPS = re.compile(r"^block\.(\d+)\s*=\s*((?:.*\\\n)*.*)$", re.M)


def read_blocks(path):
    """{material id: [entries]} from a block.properties file (continuation lines joined)."""
    if not os.path.exists(path):
        return {}
    return {int(m.group(1)): m.group(2).replace("\\\n", " ").split() for m in BLOCK_PROPS.finditer(open(path).read())}


def merge_blocks(out_shaders):
    """Append block_ids.py's modded blocks (exile-lantern/block.mods.properties) to the hand-written ids. A block the
    hand file names, in any state, keeps its hand id."""
    path = os.path.join(out_shaders, "block.properties")
    hand = read_blocks(path)
    mods = read_blocks(os.path.join(SRC, "block.mods.properties"))
    taken = {e.split(":lit=")[0].split(":half=")[0] for es in hand.values() for e in es}
    text = open(path).read()
    for mat, entries in sorted(mods.items()):
        extra = [e for e in entries if e.split(":lit=")[0].split(":half=")[0] not in taken]
        if not extra:
            continue
        line = " \\\n  ".join(" ".join(extra[i:i + 8]) for i in range(0, len(extra), 8))
        if mat in hand:
            text = BLOCK_PROPS.sub(lambda m: m.group(0) + " \\\n  " + line if int(m.group(1)) == mat else m.group(0), text)
        else:
            text += f"\nblock.{mat} = {line}\n"
    open(path, "w").write(text)


def generate(out_shaders):
    merge_blocks(out_shaders)
    for world in WORLDS:
        d = os.path.join(out_shaders, world) if world else out_shaders
        os.makedirs(d, exist_ok=True)
        for prog in programs_for(world):
            for stage, ext in (("VSH", "vsh"), ("FSH", "fsh")):
                with open(os.path.join(d, f"{prog}.{ext}"), "w") as f:
                    f.write(stub(world, prog, stage))


# ---- Option handling (mirrors Iris: profiles toggle "#define X" lines and set values) ----------------------

def read_profiles():
    props = open(os.path.join(SHADERS, "shaders.properties")).read()
    out = {}
    for m in re.finditer(r"^profile\.(\w+)\s*=\s*(.+)$", props, re.M):
        out[m.group(1)] = m.group(2).split()
    return out


def apply_profile(settings, tokens):
    for t in tokens:
        if ":" in t:
            name, val = t.split(":", 1)
            settings, n = re.subn(rf"^(#define {name}) \S+", rf"\g<1> {val}", settings, flags=re.M)
            if n == 0:
                settings, n = re.subn(rf"^(const \w+ {name}) = [^;]+;", rf"\g<1> = {val};", settings, flags=re.M)
            if n == 0:
                raise SystemExit(f"profile option {name} not found in settings.glsl")
        else:
            off = t.startswith("!")
            name = t.lstrip("!")
            pat = rf"^(//)?#define {name}\b"
            if not re.search(pat, settings, re.M):
                raise SystemExit(f"profile toggle {name} not found in settings.glsl")
            settings = re.sub(pat, ("//" if off else "") + f"#define {name}", settings, flags=re.M)
    return settings


INCLUDE = re.compile(r'^\s*#include\s+"([^"]+)"', re.M)


def expand(path, base, seen=None):
    text = open(path).read()
    def rep(m):
        inc = m.group(1)
        p = os.path.join(base, inc.lstrip("/")) if inc.startswith("/") else os.path.join(os.path.dirname(path), inc)
        return expand(p, base)
    return INCLUDE.sub(rep, text)


def lint():
    """Iris rules glslangValidator can't see. A boolean option is listed in the menu only if some file tests it on a
    bare "#ifdef NAME" or "#ifndef NAME" line: Iris 1.8 (OptionAnnotatedSource.parseIfdef) trims the line, then wants
    the directive, whitespace, the name and the end of the line, so "#if defined", "# ifdef" and a trailing comment
    all go unseen (#1101). A custom uniform must read uniform.<type>.<name> = <expression>."""
    problems = []
    settings = open(os.path.join(SHADERS, "lib", "settings.glsl")).read()
    bools = re.findall(r"^\s*(?://)?#define\s+([A-Z_][A-Z0-9_]*)\s*(?://.*)?$", settings, re.M)
    srcs = ""
    for dp, _, fns in os.walk(SHADERS):
        for fn in fns:
            if fn.endswith(".glsl"):
                srcs += open(os.path.join(dp, fn)).read() + "\n"
    for name in bools:
        if name == "SHADOW_DISTORT":
            continue
        if not re.search(rf"^[ \t]*#ifn?def[ \t]+{name}[ \t]*$", srcs, re.M):
            problems.append(f"option {name}: no bare #ifdef/#ifndef {name} line anywhere (no trailing comment), "
                            "so Iris won't list it")
    for line in open(os.path.join(SHADERS, "shaders.properties")):
        if line.startswith("uniform.") and not re.match(r"uniform\.(float|int|bool|vec2|vec3|vec4)\.\w+\s*=", line):
            problems.append(f"custom uniform ignored by Iris (want uniform.<type>.<name> = ...): {line.strip()[:70]}")
    for p in problems:
        print("lint:", p)
    return not problems


def validate():
    glslang = shutil.which("glslangValidator")
    if not glslang:
        raise SystemExit("glslangValidator not found (apt install glslang-tools, or brew install glslang)")
    profiles = read_profiles()
    # Corners no tier reaches, so every #if branch compiles somewhere.
    profiles["ALL_OFF"] = ["!SHADOWS", "PBR_MODE:0", "!SPECULAR", "!POM", "WATER_STYLE:0", "!BLOOM", "!STARFIELD", "!HOLLOW_STAR",
                           "!RING_GRADING", "!RESONANCE_PULSE", "!FOUNDRY_HEAT", "!LAMP_FLICKER", "!HEAT_HAZE", "!WAVING_PLANTS"]
    profiles["MAPS_ONLY_POM"] = ["PBR_MODE:1", "POM", "COLORED_SHADOWS", "SHADOW_FILTER:0"]
    base_settings = open(os.path.join(SHADERS, "lib", "settings.glsl")).read()
    failures = 0
    runs = 0
    with tempfile.TemporaryDirectory() as tmp:
        tree = os.path.join(tmp, "shaders")
        shutil.copytree(SHADERS, tree)
        generate(tree)
        for pname, tokens in profiles.items():
            with open(os.path.join(tree, "lib", "settings.glsl"), "w") as f:
                f.write(apply_profile(base_settings, tokens))
            for world in WORLDS:
                d = os.path.join(tree, world) if world else tree
                for prog in programs_for(world):
                    outs = []
                    for ext, stage in (("vsh", "vert"), ("fsh", "frag")):
                        src = expand(os.path.join(d, f"{prog}.{ext}"), tree)
                        out = os.path.join(tmp, f"check.{stage}")
                        open(out, "w").write(src)
                        outs.append(out)
                    # Compile both stages and link them, so a varying that one side lacks is caught too.
                    # The composite reads a second pair of depth buffers when Iris enables distant terrain.
                    variants = [[], ["-DDISTANT_HORIZONS=1"]] if prog == "composite" else [[]]
                    for flags in variants:
                        r = subprocess.run([glslang, "-l"] + flags + outs, capture_output=True, text=True)
                        runs += 1
                        if r.returncode != 0:
                            failures += 1
                            msg = "\n".join(l for l in r.stdout.splitlines() if "ERROR" in l)[:2000]
                            print(f"FAIL {pname} {world or '(root)'}/{prog} {flags}\n{msg}\n")
    print(f"{runs} linked programs, {failures} failed, {len(profiles)} tiers x {len(WORLDS)} worlds")
    return failures == 0


def build():
    out_dir = os.path.join(PACK, "shaderpacks")
    os.makedirs(out_dir, exist_ok=True)
    zpath = os.path.join(out_dir, ZIP_NAME)
    with tempfile.TemporaryDirectory() as tmp:
        tree = os.path.join(tmp, "shaders")
        shutil.copytree(SHADERS, tree)
        generate(tree)
        files = []
        for dp, _, fns in os.walk(tmp):
            for fn in fns:
                full = os.path.join(dp, fn)
                files.append((os.path.relpath(full, tmp), full))
        files.sort()
        # Fixed timestamps so the zip (and its packwiz hash) only changes when the shaders do.
        with zipfile.ZipFile(zpath, "w", zipfile.ZIP_DEFLATED) as z:
            for rel, full in files:
                info = zipfile.ZipInfo(rel.replace(os.sep, "/"), date_time=(2026, 1, 1, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o644 << 16
                z.writestr(info, open(full, "rb").read())
        for extra in ("LICENSE.txt", "README.md"):
            pass
    print(f"wrote {os.path.relpath(zpath, REPO)} ({os.path.getsize(zpath)} bytes, {len(files)} files)")
    return zpath


def sha256(path):
    return hashlib.sha256(open(path, "rb").read()).hexdigest()


def refresh_index(paths):
    """Add or update plain files in pack/index.toml and the index hash in pack/pack.toml (what packwiz refresh does)."""
    idx_path = os.path.join(PACK, "index.toml")
    text = open(idx_path).read()
    head, _, body = text.partition("[[files]]")
    blocks = ["[[files]]" + b for b in ("[[files]]" + body).split("[[files]]") if b.strip()]
    entries = {}
    for b in blocks:
        m = re.search(r'file = "([^"]+)"', b)
        entries[m.group(1)] = b.strip() + "\n"
    for rel in paths:
        full = os.path.join(PACK, rel)
        meta = "metafile = true\n" if rel.endswith(".pw.toml") else ""
        entries[rel] = f'[[files]]\nfile = "{rel}"\nhash = "{sha256(full)}"\n{meta}'
    new = head.rstrip("\n") + "\n\n" + "\n".join(entries[k] for k in sorted(entries))
    open(idx_path, "w").write(new)
    pack_path = os.path.join(PACK, "pack.toml")
    p = open(pack_path).read()
    p = re.sub(r'(\[index\][^\[]*?hash = ")[0-9a-f]+(")', rf"\g<1>{sha256(idx_path)}\g<2>", p, flags=re.S)
    open(pack_path, "w").write(p)
    print(f"index refreshed ({len(paths)} files)")


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "all"
    ok = lint()
    if cmd in ("validate", "all") and ok:
        ok = validate()
    if cmd in ("build", "all") and ok:
        build()
        if cmd == "all":
            extra = [os.path.relpath(os.path.join(dp, f), PACK) for d in ("shaderpacks",) for dp, _, fs in os.walk(os.path.join(PACK, d)) for f in fs]
            extra += [p for p in ("config/defaultoptions/keybindings.txt", "config/defaultoptions/extra/config/iris.properties",
                                  "mods/default-options.pw.toml", "mods/balm.pw.toml") if os.path.exists(os.path.join(PACK, p))]
            refresh_index(sorted(extra))
    sys.exit(0 if ok else 1)
