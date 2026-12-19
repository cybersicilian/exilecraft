#!/usr/bin/env python3
"""Spreads the pack's sea creatures through every sea, coast and Fathom biome of ours (Ian, 2026-12-18: "I want lots
of seas creatures to be adedd plz"; docs/oceans.md, "Sea creatures").

    python3 mods/exile-wilderness/tools/gen_sea_creatures.py          # write files
    python3 mods/exile-wilderness/tools/gen_sea_creatures.py --check  # verify up to date

The pack carries well over a hundred sea creatures (Tide, Spawn, Alex's Mobs, Naturalist, Fish of Thieves, Critters
and Companions, Alex's Caves), but most of their mods pick waters by vanilla biome id, so our own seas (the Kelp
Forest, the Shoals, the reef, the Trench, the coasts, the Fathom) had only what `#minecraft:is_ocean` brings. This
table says which creature lives in which kind of water, and writes it two ways:

- TAGS: our biomes joined to the other mod's own spawn tag, where it has one. Nothing loads the tag without the mod.
- SPAWNS: a NeoForge add_spawns biome modifier per mod and biome, conditioned on the mod, where the mod lists biomes
  by id or spawns by its own config.

A creature already given to a biome elsewhere (gen_sea_biomes.py's `mods`, gen_fathom.py) is not repeated here.
Weights follow those files: schooling fish 6 to 10, single hunters 1 to 4, giants 1.
"""
import json
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

NS = "exile_wilderness"
DATA = pathlib.Path(__file__).resolve().parents[1] / "src/main/resources/data"

# The kinds of water, by biome.
COLD = ["kelp_forest", "ice_shelf"]
TEMPERATE = ["shoals", "boundary_sea"]
WARM = ["sargasso", "barrier_reef"]
DEEP = ["trench", "vent_field"]
COAST = ["salt_marsh", "tidal_flats", "black_sand_coast"]
MIDNIGHT, PLAIN, HADAL = ["fathom"], ["abyssal_plain"], ["hadal_trench"]
FATHOM = MIDNIGHT + PLAIN + HADAL

# Other mods' spawn tags: tag -> our biomes.
TAGS = {
    "spawn:mob_spawns/tuna_spawns": DEEP + TEMPERATE,
    "spawn:mob_spawns/herring_spawns": TEMPERATE + COLD,
    "spawn:mob_spawns/bluefish_spawns": COLD + TEMPERATE,
    "spawn:mob_spawns/sunfish_spawns": COLD + WARM,
    "spawn:mob_spawns/barracuda_spawns": WARM,
    "spawn:mob_spawns/seahorse_spawns": WARM,
    "spawn:mob_spawns/giant_clam_spawns": WARM,
    "spawn:mob_spawns/sea_cow_spawns": ["shoals", "sargasso"],
    "spawn:mob_spawns/coastal_crab_spawns": COAST + TEMPERATE,
    "spawn:mob_spawns/angler_fish_spawns": DEEP + FATHOM,
    "fishofthieves:spawns_ancientscales": WARM,
    "fishofthieves:spawns_plentifins": WARM,
    "naturalist:has_great_white_shark": WARM + TEMPERATE,
    # The Fathom is no `is_ocean` biome (the overworld's wrecks and monuments must not look for it), so the deep
    # creatures that go by that tag are named here.
    "naturalist:has_anglerfish": FATHOM,
    "naturalist:has_giant_isopod": PLAIN + HADAL,
    "naturalist:has_blobfish": PLAIN,
    "naturalist:has_jellyfish": MIDNIGHT,
    "hybrid_birds:puffin_spawn_biomes": ["black_sand_coast", "ice_shelf"],
    "hybrid_birds:seagull_spawn_biomes": COAST,
}

# Spawns by modifier: mod -> [(entity, weight, min, max, biomes)].
SPAWNS = {
    "alexsmobs": [
        ("orca", 2, 1, 3, COLD),
        ("cachalot_whale", 1, 1, 1, DEEP + TEMPERATE + MIDNIGHT),
        ("hammerhead_shark", 4, 1, 2, WARM),
        ("hammerhead_shark", 2, 1, 1, TEMPERATE),
        ("mantis_shrimp", 6, 1, 2, ["barrier_reef", "tidal_flats"]),
        ("comb_jelly", 6, 2, 4, COLD + DEEP),
        ("comb_jelly", 10, 2, 5, MIDNIGHT),
        ("mimic_octopus", 3, 1, 1, WARM),
        ("lobster", 5, 1, 3, COLD + ["salt_marsh", "black_sand_coast"]),
        ("giant_squid", 1, 1, 1, ["vent_field"]),
        ("flying_fish", 8, 2, 5, ["barrier_reef"] + TEMPERATE),
        ("seagull", 5, 1, 3, COAST),
    ],
    "crittersandcompanions": [
        ("sea_bunny", 5, 1, 2, ["barrier_reef", "shoals", "kelp_forest"]),
        ("dumbo_octopus", 3, 1, 1, DEEP + MIDNIGHT + PLAIN),
    ],
    "spawn": [
        ("spider_crab", 15, 1, 2, COLD + ["trench"]),
        ("spider_crab", 6, 1, 2, PLAIN),
        ("seal", 8, 1, 3, ["ice_shelf"]),
    ],
    "tide": [
        ("abyss_angler", 6, 1, 1, MIDNIGHT + HADAL),
        ("abyss_angler", 4, 1, 1, PLAIN),
        ("anglerfish", 6, 1, 1, MIDNIGHT),
        ("luminescent_jellyfish", 8, 2, 4, MIDNIGHT),
        ("glowfish", 8, 2, 5, MIDNIGHT + PLAIN),
        ("deep_grouper", 6, 1, 2, PLAIN),
        ("shadow_snapper", 4, 1, 2, HADAL),
    ],
}


def files() -> dict[pathlib.Path, dict]:
    out: dict[pathlib.Path, dict] = {}
    for tag, biomes in TAGS.items():
        ns, name = tag.split(":")
        out[DATA / f"{ns}/tags/worldgen/biome/{name}.json"] = {
            "replace": False, "values": [f"{NS}:{b}" for b in biomes]}
    for mod, rows in SPAWNS.items():
        by_biome: dict[str, list[dict]] = {}
        for entity, weight, lo, hi, biomes in rows:
            for b in biomes:
                by_biome.setdefault(b, []).append({"type": f"{mod}:{entity}", "weight": weight, "minCount": lo, "maxCount": hi})
        for b, spawners in by_biome.items():
            out[DATA / f"{NS}/neoforge/biome_modifier/{b}_sea_{mod}.json"] = {
                "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": mod}],
                "type": "neoforge:add_spawns", "biomes": f"{NS}:{b}", "spawners": spawners}
    return out


# ---- Creatures of our own (#3624): sea_roster.py --------------------------------------------------------------------

WATERS = {"kelp_forest", "ice_shelf", "shoals", "boundary_sea", "sargasso", "barrier_reef", "trench", "vent_field",
          "salt_marsh", "tidal_flats", "black_sand_coast", "fathom", "abyssal_plain", "hadal_trench"}
REPO = DATA.parents[5]
#: Small enough for a Supplementaries jar on a shelf.
JAR = {"leafy_sea_dragon", "krill_swarm", "sargassum_frogfish", "cuttlefish", "cleaner_shrimp", "horseshoe_crab",
       "hermit_crab", "yeti_crab", "vampire_squid", "snailfish"}


#: Each creature's spawn egg: the shell's colour (its hide) and the spots' (the mark it is told by).
EGGS = {
    "narwhal": (0x6F7B86, 0xEFE8D2), "beluga": (0xF4F5F2, 0xB9C4C8), "walrus": (0x8F6248, 0xF1E9D3),
    "leafy_sea_dragon": (0xC2A23A, 0x6B8A2C), "wolf_eel": (0x5F6468, 0x2D3035), "basking_shark": (0x4F5559, 0xC9CBC5),
    "humpback_whale": (0x2B323C, 0xDFE2DE), "krill_swarm": (0xE8887A, 0xF6C8B8), "man_o_war": (0x7397E0, 0xE6A6D8),
    "sargassum_frogfish": (0xB8922F, 0xF1E6C0), "lionfish": (0xF0E3CD, 0x8E2F22), "moray": (0xC9A544, 0x3A2A18),
    "cuttlefish": (0xEFECE4, 0xA8A294), "cleaner_shrimp": (0xC8322A, 0xF8F4EC), "whale_shark": (0x31475C, 0xEEF2EE),
    "horseshoe_crab": (0x6F5B36, 0x3F321D), "hermit_crab": (0xE2D2AE, 0xC0542F), "yeti_crab": (0xF1EFE6, 0xD9C98A),
    "siphonophore": (0x8FD0E6, 0xF0A6C8), "vampire_squid": (0x6D1F2B, 0x8FD0F2), "oarfish": (0xDBE1E5, 0xCF2F3A),
    "sea_cucumber": (0xE39AA5, 0xF2B84A), "pack_crab": (0xC8582E, 0x9A7A4A), "gulper_eel": (0x17181D, 0xFF8AB0),
    "snailfish": (0xF6DCDF, 0xB8505A),
}
ASSETS = DATA.parent / f"assets/{NS}"
EGG_JAVA = DATA.parents[1] / "java/com/cybersicilian/exile_wilderness/entity/sea/SeaEggs.java"


def egg_java() -> str:
    """entity/sea/SeaEggs.java: the two colours of each kind's spawn egg."""
    from sea_roster import ROSTER
    rows = "\n".join(f"            case {cid.upper()} -> new Colours(0x{EGGS[cid][0]:06X}, 0x{EGGS[cid][1]:06X});" for cid, *_ in ROSTER)
    return f'''package com.cybersicilian.exile_wilderness.entity.sea;

/**
 * GENERATED by mods/exile-wilderness/tools/gen_sea_creatures.py (EGGS): do not edit. The colours of each sea
 * creature's spawn egg: the shell (its hide) and the spots (the mark it is told by).
 */
public final class SeaEggs {{
    /** A spawn egg's shell and spots, as 0xRRGGBB. */
    public record Colours(int shell, int spots) {{
    }}

    private SeaEggs() {{
    }}

    public static Colours of(SeaCreature.Kind kind) {{
        return switch (kind) {{
{rows}
        }};
    }}
}}
'''


def own_files() -> dict[pathlib.Path, dict]:
    from sea_roster import ROSTER
    out: dict[pathlib.Path, dict] = {}
    assert set(EGGS) == {row[0] for row in ROSTER}, "EGGS and the roster differ"
    for cid in EGGS:
        out[ASSETS / f"models/item/{cid}_spawn_egg.json"] = {"parent": "minecraft:item/template_spawn_egg"}
    by_biome: dict[str, list[dict]] = {}
    for cid, _name, _latin, _tax, kind, act, level, spawns, _behaviour, _account in ROSTER:
        for biome, weight, lo, hi in spawns:
            assert biome in WATERS, biome
            by_biome.setdefault(biome, []).append({"type": f"{NS}:{cid}", "weight": weight, "minCount": lo, "maxCount": hi})
        out[DATA / f"{NS}/exile/bestiary/{cid}.json"] = {
            "entity": f"{NS}:{cid}", "kind": kind, "act": act, "level": level,
            "habitat": [f"{NS}:{b}" for b, *_ in spawns],
            "lore": f"exile_bestiary.account.{NS}.{cid}",
            "behaviour": f"exile_core.bestiary.{NS}.{cid}.behaviour"}
    for b, spawners in by_biome.items():
        out[DATA / f"{NS}/neoforge/biome_modifier/{b}_sea_own.json"] = {
            "type": "neoforge:add_spawns", "biomes": f"{NS}:{b}", "spawners": spawners}
    return out


def merge_tables(check: bool) -> list[str]:
    """Lang lines, the jar tag and the bestiary's and ledger's tables: merged in place, other rows untouched."""
    import csv
    import io
    from sea_roster import ROSTER
    stale: list[str] = []

    def put(path: pathlib.Path, text: str) -> None:
        if path.read_text() != text:
            stale.append(str(path))
            if not check:
                path.write_text(text)

    lang_path = DATA.parent / f"assets/{NS}/lang/en_us.json"
    lang = json.loads(lang_path.read_text())
    for cid, name, *_mid, behaviour, _account in ROSTER:
        lang[f"entity.{NS}.{cid}"] = name
        lang[f"item.{NS}.{cid}_spawn_egg"] = f"{name} Spawn Egg"
        lang[f"exile_core.bestiary.{NS}.{cid}.behaviour"] = behaviour
    put(lang_path, json.dumps(lang, indent=2, ensure_ascii=False) + "\n")
    if not EGG_JAVA.exists() or EGG_JAVA.read_text() != egg_java():
        stale.append(str(EGG_JAVA))
        if not check:
            EGG_JAVA.write_text(egg_java())

    jar_path = DATA / "supplementaries/tags/entity_type/jar_catchable.json"
    jar = json.loads(jar_path.read_text())
    for cid in sorted(JAR):
        if f"{NS}:{cid}" not in jar["values"]:
            jar["values"].append(f"{NS}:{cid}")
    put(jar_path, json.dumps(jar, indent=2) + "\n")

    def append(path: pathlib.Path, rows: list[list[str]], key: int = 0) -> None:
        text = path.read_text()
        have = {r[key] for r in csv.reader(io.StringIO(text)) if r}
        buf = io.StringIO()
        w = csv.writer(buf, lineterminator="\n")
        for r in rows:
            if r[key] not in have:
                have.add(r[key])
                w.writerow(r)
        put(path, text + ("" if text.endswith("\n") else "\n") + buf.getvalue() if buf.getvalue() else text)

    best = REPO / "tools/bestiary"
    append(best / "genera.csv", [[t[0], "Animalia", t[1], t[2], t[3]] for _i, _n, _l, t, *_ in ROSTER])
    append(best / "species.csv", [[f"{NS}:{cid}", latin, ""] for cid, _n, latin, *_ in ROSTER])
    append(best / "accounts.csv", [[latin, r[-1]] for r in ROSTER for latin in [r[2]]])
    append(REPO / "docs/progression/ledger/fauna.csv",
           [[NS, f"mob:{NS}:{cid}", name, "mob", str(act), "Spawns: " + ", ".join(b for b, *_ in spawns), "", "", "", "keep",
             "none", "", f"Verb: {behaviour} Scientific name {latin} (#3624)"]
            for cid, name, latin, _t, _k, act, _lv, spawns, behaviour, _a in ROSTER], key=1)
    return stale


def roster() -> str:
    """The table for docs/oceans.md: each biome and what this script gives it."""
    by: dict[str, list[str]] = {}
    for tag, biomes in TAGS.items():
        name = tag.split("/")[-1].split(":")[-1]
        for k in ("_spawns", "_spawn_biomes", "spawns_", "has_"):
            name = name.replace(k, "")
        for b in biomes:
            by.setdefault(b, []).append(name.replace("_", " "))
    for rows in SPAWNS.values():
        for entity, *_rest, biomes in rows:
            for b in biomes:
                by.setdefault(b, []).append(entity.replace("_", " "))
    from sea_roster import ROSTER
    for row in ROSTER:
        for b, *_ in row[7]:
            by.setdefault(b, []).append(f"**{row[1].lower()}**")
    lines = ["| Water | Creatures added (ours in bold) |", "|---|---|"]
    for b in COLD + TEMPERATE + WARM + DEEP + COAST + FATHOM:
        lines.append(f"| `{b}` | {', '.join(sorted(set(by.get(b, []))))} |")
    return "\n".join(lines)


def main() -> int:
    if "--roster" in sys.argv:
        print(roster())
        return 0
    check = "--check" in sys.argv
    texts = {p: json.dumps(v, indent=2) + "\n" for p, v in {**files(), **own_files()}.items()}
    tables = merge_tables(check)
    if "--check" in sys.argv:
        stale = [p for p, t in sorted(texts.items()) if not p.exists() or p.read_text() != t]
        stale += tables
        print(f"OUT OF DATE ({len(stale)}): {stale[:5]}" if stale else f"OK: {len(texts)} sea creature files up to date.")
        return 1 if stale else 0
    for p, t in sorted(texts.items()):
        if p.exists() and "tags" in p.parts and json.loads(p.read_text()) != json.loads(t):
            raise SystemExit(f"{p} exists with other values; merge by hand")
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(t)
    print(f"Wrote {len(texts)} sea creature files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
