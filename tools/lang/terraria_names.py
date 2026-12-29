#!/usr/bin/env python3
"""No Terraria names in the pack (#2181). The Terraria track takes verbs and shapes, never names, characters or art
(docs/progression/terraria/README.md); Ian ruled on 2026-12-04 that every Terraria-named item is renamed: our own
accessory combinations, the Terra Curio items we keep, and the names Artifacts borrowed from Terraria.

    python3 tools/lang/terraria_names.py [--check] [MODS_DIR]

Writes:
  * Exile Core's combination names (combo.exile_core.combo.*) in Core's own lang file, in place;
  * every string of Terra Curio's and Artifacts' en_us.json that names a renamed item, with the new name, into
    Core's resources at assets/terra_curio/lang/en_us.json and assets/artifacts/lang/en_us.json. This tool owns
    those two files: edit RENAMES and EXPLICIT here, never the files. Core loads AFTER both mods
    (templates/META-INF/neoforge.mods.toml), so its strings win.
The mods' own lang is read from their jars in MODS_DIR (default: the first of $PACK_RUN/client/mods,
$PACK_RUN/worldmap-server/mods that holds them). Without the jars the generated files are only checked for banned names.

--check writes nothing and exits 1 when a generated string is out of date, or when any of this repository's lang
files (mods/*/src/main/resources/**/lang/en_us.json) has a BANNED name in a value.
Generic real-world names (lucky horseshoe, stopwatch, metal detector, ice skates, inner tube, honey comb, tally
counter, compass) are not Terraria's coinage and stay.
"""
import glob, json, os, re, sys, zipfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
from repo_paths import PACK_RUN  # noqa: E402

CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets")
CORE_LANG = os.path.join(CORE, "exile_core/lang/en_us.json")
JARS = {"terra_curio": "terra_curio-*.jar", "artifacts": "artifacts-neoforge-*.jar"}

# Kept items, by namespace: id -> (new name, old names as the mod writes them, aliases first-longest).
RENAMES = {
    "terra_curio": {
        "bone_glove": ("Knucklebone Glove", ["Bone Glove"]),
        "brain_of_confusion": ("Glamour Gland", ["Brain Of Confusion", "Brain of Confusion"]),
        "dps_meter": ("Strike Tally", ["DPS Meter"]),
        "flesh_knuckles": ("Taunting Knuckles", ["Flesh Knuckles"]),
        "flower_boots": ("Bloomtread Boots", ["Flower Boots"]),
        "frozen_turtle_shell": ("Rimeshell", ["Frozen Turtle Shell"]),
        "gravity_globe": ("Upturn Globe", ["Gravity Globe"]),
        "jellyfish_necklace": ("Glowbell Pendant", ["Jellyfish Necklace"]),
        "life_form_analyzer": ("Naturalist's Lens", ["Life Form Analyzer", "Lifeform Analyzer"]),
        "moon_charm": ("Wolf-Night Charm", ["Moon Charm"]),
        "neptunes_shell": ("Tideborn Shell", ["Neptune's Shell", "Neptunes Shell"]),
        "paladins_shield": ("Crownguard Shield", ["Paladin's Shield", "Paladins Shield"]),
        "putrid_scent": ("Carrion Musk", ["Putrid Scent"]),
        "royal_gel": ("Regent Jelly", ["Royal Gel"]),
        "shiny_stone": ("Stillstone", ["Shiny Stone"]),
        "star_cloak": ("Starfall Mantle", ["Star Cloak"]),
    },
    "artifacts": {
        "cloud_in_a_bottle": ("Bottled Gust", ["Cloud in a Bottle", "Cloud In A Bottle"]),
        "feral_claws": ("Beastclaw Wraps", ["Feral Claws"]),
        "obsidian_skull": ("Cinder Skull", ["Obsidian Skull"]),
        "panic_necklace": ("Startle Pendant", ["Panic Necklace"]),
        "cross_necklace": ("Ward Pendant", ["Cross Necklace"]),
        "power_glove": ("Heavyhand Glove", ["Power Glove"]),
        "fire_gauntlet": ("Kindling Gauntlet", ["Fire Gauntlet"]),
    },
}
# Exile Core's own combinations (data/exile_core/recipe/combo/*.json, #1298): id -> new name.
COMBOS = {
    "amphibian_boots": "Leaping Striders",        # running shoes + bunny hoppers
    "bee_cloak": "Swarmfall Mantle",              # starfall mantle + honey comb
    "frozen_shield": "Rime Bulwark",              # crownguard shield + rimeshell
    "goblin_tech": "Gadgeteer's Fob",             # stopwatch + metal detector + strike tally
    "gps": "Dead-Reckoning Fob",                  # pocket watch + depth meter
    "pda": "Artificer's Codex",                   # every readout in one slot
    "rek_3000": "Naturalist's Tally",             # naturalist's lens + tally counter
    "hero_shield": "Champion's Bulwark",          # crownguard shield + taunting knuckles
    "moon_shell": "Changeling Shell",             # wolf-night charm + tideborn shell
    "obsidian_horseshoe": "Cinder Horseshoe",     # lucky horseshoe + cinder skull
    "obsidian_shield": "Cinder Bulwark",          # steadfast spikes + cinder skull
    "star_veil": "Starfall Veil",                 # starfall mantle + ward pendant
    "sweetheart_necklace": "Hivebound Pendant",   # startle pendant + honey comb
}
# Strings written by hand, beating the substitution (namespace -> key -> text).
EXPLICIT = {
    "terra_curio": {
        "info.terra_curio.dps_meter": "Harm per second: %s",
        "entity.terra_curio.star_cloak": "Falling Star",
        # Terraria's own flavour line; plain words instead (docs/feedback.md § Plain words).
        "tooltip.item.terra_curio.lucky_horseshoe.0": "A horseshoe worn at the heel",
        "tooltip.item.terra_curio.ice_skates.0": "Move 20 percent faster on ice",
        "tooltip.item.terra_curio.moon_charm.0": "Take on a wolf’s appearance and gain bonuses at night",
    },
}
# Names that must not appear in any value of this repository's lang files: every old name above, Terraria's coined
# combination names, and Terra Curio's cut items with names of Terraria's own coinage.
BANNED = sorted({o for ns in RENAMES.values() for _, olds in ns.values() for o in olds} | {
    "GPS", "PDA", "R.E.K", "Goblin Tech", "Hero Shield", "Frozen Shield", "Obsidian Shield", "Obsidian Horseshoe",
    "Moon Shell", "Star Veil", "Bee Cloak", "Sweetheart Necklace", "Amphibian Boots", "Ambhipian Boots",
    "Hermes Boots", "Shield of Cthulhu", "Shield Of Cthulhu", "Terraspark", "Frostspark", "Ankh Shield", "Ankh Charm",
    "Celestial Shell", "Celestial Stone", "Cell Phone", "Master Ninja Gear", "Lava Waders", "Sharkron",
    "Magiluminescence", "Worm Scarf", "Avenger Emblem", "Destroyer Emblem", "Sorcerer Emblem", "Ranger Emblem",
    "Warrior Emblem", "Soaring Insignia", "Eye of the Golem", "Eye Of The Golem", "Architect Gizmo Pack",
    "Portable Cement Mixer", "Treasure Magnet", "Celestial Starboard", "Molten Skull Rose", "Obsidian Skull Rose",
    "Fisherman's Pocket Guide", "Spectre Boots", "Lightning Boots", "Tiger Climbing Gear",
}, key=len, reverse=True)
COMBO_KEY = "combo.exile_core.combo.%s"


def _jar(ns, mods_dir):
    dirs = [mods_dir] if mods_dir else [os.path.join(PACK_RUN, d, "mods") for d in ("client", "worldmap-server")]
    for d in dirs:
        hits = sorted(glob.glob(os.path.join(d, JARS[ns])))
        if hits:
            return hits[-1]
    return None


def _jar_lang(jar, ns):
    with zipfile.ZipFile(jar) as z:
        return json.loads(z.read(f"assets/{ns}/lang/en_us.json").decode("utf-8"))


def _subs():
    """(compiled pattern, new name) pairs over both namespaces, longest old name first."""
    pairs = [(o, new) for ns in RENAMES.values() for new, olds in ns.values() for o in olds]
    pairs.sort(key=lambda p: len(p[0]), reverse=True)
    return [(re.compile(r"(?<![\w'])" + re.escape(o) + r"(?![\w'])"), new) for o, new in pairs]


def overrides(ns, lang):
    """The strings of one mod's lang that change: every value naming a renamed item, plus EXPLICIT."""
    subs, out = _subs(), {}
    items = {k.split(".", 2)[2] for k in lang if k.startswith(f"item.{ns}.") and k.count(".") == 2}
    for key, value in lang.items():
        if not isinstance(value, str):
            continue
        # A string of an item we don't keep is never seen (cut or merged, docs/progression/ledger/accessories.csv).
        parts = key.split(".")
        owner = next((parts[i + 1] for i in range(len(parts) - 1) if parts[i] == ns), None)
        if owner in items and owner not in RENAMES[ns]:
            continue
        new = value
        for pat, name in subs:
            new = pat.sub(name, new)
        if new != value:
            out[key] = new
    for item, (name, _) in RENAMES[ns].items():
        out[f"item.{ns}.{item}"] = name
    out.update(EXPLICIT.get(ns, {}))
    return dict(sorted(out.items()))


def _banned_hits(path):
    with open(path, encoding="utf-8") as f:
        lang = json.load(f)
    pats = [(b, re.compile(r"(?<![\w.])" + re.escape(b) + r"(?![\w])")) for b in BANNED]
    hits = []
    for key, value in lang.items():
        if isinstance(value, str):
            hits += [(key, b) for b, p in pats if p.search(value)]
    return hits


def _write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def main(argv):
    check = "--check" in argv
    args = [a for a in argv if not a.startswith("--")]
    mods_dir = args[0] if args else None
    bad = []

    # 1. Core's combination names, in place (only these keys change).
    with open(CORE_LANG, encoding="utf-8") as f:
        text = f.read()
    new_text = text
    for cid, name in COMBOS.items():
        key = COMBO_KEY % cid
        pat = re.compile(r'("' + re.escape(key) + r'"\s*:\s*)"(?:[^"\\]|\\.)*"')
        if not pat.search(new_text):
            bad.append(f"{CORE_LANG}: no key {key}")
            continue
        new_text = pat.sub(lambda m: m.group(1) + json.dumps(name, ensure_ascii=False), new_text)
    if new_text != text:
        if check:
            bad.append(f"{os.path.relpath(CORE_LANG, ROOT)}: combination names out of date")
        else:
            with open(CORE_LANG, "w", encoding="utf-8") as f:
                f.write(new_text)

    # 2. The two mods' overrides, from their jars.
    for ns in RENAMES:
        path = os.path.join(CORE, ns, "lang/en_us.json")
        jar = _jar(ns, mods_dir)
        if not jar:
            print(f"{ns}: jar not found; checking {os.path.relpath(path, ROOT)} for banned names only")
            continue
        want = overrides(ns, _jar_lang(jar, ns))
        have = json.load(open(path, encoding="utf-8")) if os.path.exists(path) else None
        if have != want:
            if check:
                bad.append(f"{os.path.relpath(path, ROOT)}: out of date with {os.path.basename(jar)}")
            else:
                _write_json(path, want)
                print(f"wrote {os.path.relpath(path, ROOT)} ({len(want)} strings)")

    # 3. No banned name in any value of this repository's lang files.
    for path in sorted(glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/**/lang/en_us.json"), recursive=True)):
        for key, name in _banned_hits(path):
            bad.append(f"{os.path.relpath(path, ROOT)}: {key} says '{name}'")

    for line in bad:
        print(line)
    if bad:
        print(f"{len(bad)} problem(s)" + ("; run without --check to write" if check else ""))
        return 1
    print("no Terraria names" + (" (checked)" if check else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
