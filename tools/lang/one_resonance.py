#!/usr/bin/env python3
"""One name for Resonance (#385): Ars Nouveau's Source, Botania's and Iron's Spells' mana and Neo Vitae's Essentia
Vitae all read as Resonance, counted in one unit, R (1 R = 1 Source = 1 Iron's mana = 1 EV; Botania's numbers are
100 mana to 1 R and are drawn by code, see docs/progression/magic-roots.md).

    python3 tools/lang/one_resonance.py [--check] [JAR_OR_DIR ...]

Reads each mod's own en_us.json from its jar (default: the pinned jars in the Gradle cache that Exile Core compiles
against; or the jars or mods folders given) and writes only the strings that change into Exile Core's built-in
resource pack, which loads above every mod (ExileCore registers it, always on):
    mods/exile-core/src/main/resources/resourcepacks/one_resonance/assets/<mod>/lang/en_us.json
Material names that only contain the word (Manasteel, Manaweave) stay. --check writes nothing, exits 1 on a change.
"""
import glob, json, os, re, sys, zipfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
PACK = os.path.join(ROOT, "mods/exile-core/src/main/resources/resourcepacks/one_resonance")
CACHE = os.path.expanduser("~/.gradle/caches/modules-2/files-2.1")
# Where Exile Core's build.gradle pins each jar (Modrinth project ids; Botania from BlameJared's maven).
PINNED = {"ars_nouveau": "maven.modrinth/TKB6INcv", "botania": "vazkii.botania", "irons_spellbooks": "maven.modrinth/s4OWxYQQ",
          "neovitae": "maven.modrinth/rvaW4C93"}
R = "Resonance"
NUM = r"(%(?:\d+\$)?[sd])"
# Per mod, in order: (pattern, replacement). Counts become R; the substance's own name becomes Resonance.
RULES = {
    "ars_nouveau": [(r"(?i)\bsource(link|stone|berry|berries)", lambda m: f"{R} {m.group(1).capitalize()}"),
                    (NUM + r" Source\b", r"\1 R"), (r"\b[Ss]ource\b", R)],
    "botania": [(r"\b[Mm]ana\b", R)],
    "irons_spellbooks": [(NUM + r" Mana\b", r"\1 R"), (r"\b[Mm]ana\b", R)],
    "neovitae": [(NUM + r" EV\b", r"\1 R"), (r"\bEssentia Vitae\b", R), (r"\bEV\b", "R")],
}
MCMETA = {"pack": {"description": "Exile: one Resonance (Source, mana and Essentia Vitae)", "pack_format": 34}}


def find_jars(args):
    jars = {}
    paths = args or [os.path.join(CACHE, p) for p in PINNED.values()]
    for p in paths:
        for j in ([p] if p.endswith(".jar") else glob.glob(os.path.join(p, "**", "*.jar"), recursive=True)):
            with zipfile.ZipFile(j) as z:
                for ns in RULES:
                    if f"assets/{ns}/lang/en_us.json" in z.namelist():
                        jars.setdefault(ns, []).append(j)
    missing = sorted(set(RULES) - set(jars))
    if missing:
        sys.exit("one_resonance: no jar for " + ", ".join(missing))
    return {ns: max(js, key=os.path.getmtime) for ns, js in jars.items()}


def renamed(ns, lang):
    out = {}
    for key, text in sorted(lang.items()):
        if not isinstance(text, str):
            continue
        new = text
        for pat, rep in RULES[ns]:
            new = re.sub(pat, rep, new)
        if new != text:
            out[key] = new
    return out


def main(argv):
    check = "--check" in argv
    stale, total = [], 0
    files = {os.path.join(PACK, "pack.mcmeta"): MCMETA}
    for ns, jar in sorted(find_jars([a for a in argv if a != "--check"]).items()):
        with zipfile.ZipFile(jar) as z:
            lang = json.loads(z.read(f"assets/{ns}/lang/en_us.json").decode("utf-8"))
        out = renamed(ns, lang)
        total += len(out)
        files[os.path.join(PACK, f"assets/{ns}/lang/en_us.json")] = out
        print(f"{ns}: {len(out)} strings from {os.path.basename(jar)}")
    for path, data in files.items():
        text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
        if os.path.exists(path) and open(path, encoding="utf-8").read() == text:
            continue
        stale.append(os.path.relpath(path, ROOT))
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "w", encoding="utf-8").write(text)
    print(f"{total} strings renamed; {len(stale)} file(s) {'stale' if check else 'written'}")
    if check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
