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

FIXED holds the screens that charge Resonance by the level since #142 (Exile Tinkers' bridge/ResonanceCosts lends
1 level per R, so a level count on them is an R count): the enchanting table, the anvil, Apothic Enchanting's tooltips
and Apotheosis' augmenting (#738). Vanilla ships no en_us.json in a jar, so these are written as set here, not read.
The raw-XP lines show the XP points the screen thinks it takes, which are not what is charged, so they read empty.
Every string also gets tools/lang/power_words.py's rewording (signals and energy, #1352, #3427), so this pack and
that one never override the same key.
"""
import glob, json, os, re, sys, zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import power_words  # noqa: E402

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
FIXED = {
    "minecraft": {
        "container.enchant.level.one": "1 R",
        "container.enchant.level.many": "%s R",
        "container.enchant.level.requirement": "Resonance Required: %d R",
        "container.repair.cost": "Resonance Cost: %1$s R",
    },
    "apothic_enchanting": {
        "info.apothic_enchanting.xp_cost": "Resonance Cost: %2$s R",
        "info.apothic_enchanting.anvil_xp_cost": "",
        "info.apothic_enchanting.ench_at": "Enchanting at %s R",
        "info.apothic_enchanting.anvil_at": "Forging at %s R",
    },
    "apotheosis": {
        "button.apotheosis.augmenting.upgrade.exp_cost": "Resonance Cost: %s R",
    },
}
# Exact names the one magic gives a mod's item, after the rules: the Spellguard charm is Iron's Amulet of
# Concentration (#550).
NAMES = {
    "irons_spellbooks": {"item.irons_spellbooks.concentration_amulet": "Spellguard Charm",
                         "item.irons_spellbooks.concentration_amulet.desc": "Struck, your held spell and long casts hold"},
}
MCMETA = {"pack": {"description": "Exile: one Resonance (Source, mana and Essentia Vitae)", "pack_format": 34}}


def find_jars(args):
    jars = {}
    paths = args or [os.path.join(CACHE, p) for p in PINNED.values()]
    for p in paths:
        for j in ([p] if p.endswith(".jar") else glob.glob(os.path.join(p, "**", "*.jar"), recursive=True)):
            if os.path.basename(j).startswith("exile_"):  # partial overrides, never the source dictionary
                continue
            with zipfile.ZipFile(j) as z:
                for ns in RULES:
                    if f"assets/{ns}/lang/en_us.json" in z.namelist():
                        jars.setdefault(ns, []).append(j)
    missing = sorted(set(RULES) - set(jars))
    if missing:
        sys.exit("one_resonance: no jar for " + ", ".join(missing))
    return {ns: max(js, key=os.path.getmtime) for ns, js in jars.items()}


REFERENCE = re.compile(r"\$\([^)]*\)|\]\([^)\n]*\)")


def magic_name(ns, text):
    def replace(span):
        for pat, rep in RULES[ns]:
            span = re.sub(pat, rep, span)
        return span

    out, start = [], 0
    for match in REFERENCE.finditer(text):
        out.extend((replace(text[start:match.start()]), match[0]))
        start = match.end()
    return "".join(out) + replace(text[start:])


def renamed(ns, lang):
    out = {}
    for key, text in sorted(lang.items()):
        if not isinstance(text, str):
            continue
        new = magic_name(ns, text)
        new = power_words.HAND.get(ns, {}).get(key) or power_words.rewrite(new, key)  # shared wording
        new = NAMES.get(ns, {}).get(key, new)
        if new != text:
            out[key] = new
    return out


def main(argv):
    check = "--check" in argv
    stale, total = [], 0
    unresolved = []
    files = {os.path.join(PACK, "pack.mcmeta"): MCMETA}
    for ns, jar in sorted(find_jars([a for a in argv if a != "--check"]).items()):
        with zipfile.ZipFile(jar) as z:
            lang = json.loads(z.read(f"assets/{ns}/lang/en_us.json").decode("utf-8"))
        out = renamed(ns, lang)
        if check:
            for key, text in lang.items():
                label = out.get(key, text)
                if isinstance(label, str) and power_words.stale_label(label, key):
                    unresolved.append(f"{ns} {key}: {label}")
        total += len(out)
        files[os.path.join(PACK, f"assets/{ns}/lang/en_us.json")] = out
        print(f"{ns}: {len(out)} strings from {os.path.basename(jar)}")
    for ns, out in sorted(FIXED.items()):
        total += len(out)
        files[os.path.join(PACK, f"assets/{ns}/lang/en_us.json")] = dict(sorted(out.items()))
        print(f"{ns}: {len(out)} strings set (#738)")
    for path, data in files.items():
        text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
        if os.path.exists(path) and open(path, encoding="utf-8").read() == text:
            continue
        stale.append(os.path.relpath(path, ROOT))
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "w", encoding="utf-8").write(text)
    print(f"{total} strings renamed; {len(stale)} file(s) {'stale' if check else 'written'}")
    for line in unresolved:
        print("left:", line)
    if check and (stale or unresolved):
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
