#!/usr/bin/env python3
"""The bosses' Tinkers trophy parts (#2984; docs/progression/combat-classes.md § Trophy parts by boss), from one table.

    python3 tools/progression/trophies.py [--check]

For each boss in TROPHIES it writes into exile-tinkers: the trophy material (definition, craftable false; stats by its
act; its trait, the trophy's verb; a recolour), its name, its rung on the Tinker-Smith's swap ladder
(exile_tinkers/trophies/<boss>.json), a trophy loot table (loot_table/trophies/<boss>.json: one part for each fighter
within 48 blocks whose most-trained archetype it is, exile_frontier:trained_fighters) and the loot modifier that adds
that table to the boss's own, and a head part's material into its act's wield tag (tinkering/tags/materials/wield/
act_N, #241). A boss of ours sets its flag on its kill, so its first kill always drops and repeats 10%;
a boss of another mod sets none, so it drops every kill. A vanilla boss our fight is laid over (the Warden, the
Wither, the Ender Dragon; #3455) names the fight's own table and flag, so only the fight's kill pays: the shrieker's
Warden drops no Sculk Tine. Those three also drop a second trophy, for melee (Ian, 2026-12-13, #3485: the Tendril
Guard, the Tithe Jaw and the Seal Plumb are restored): a second Trophy for a boss names its own `key`, which its files
carry in place of the boss's name. Then the boss's trophy slot in ledger/bosses.csv is filled (with its first trophy).
The Tolling Ring's (hand-written, in its own loot table) and the Dead King's (made from his core, #3045) are not here.
"""
from __future__ import annotations

import csv
import io
import json
import sys
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-tinkers/src/main/resources"
DATA, ASSETS = RES / "data/exile_tinkers", RES / "assets/exile_tinkers"
GLM_LIST = RES / "data/neoforge/loot_modifiers/global_loot_modifiers.json"
LANG = ASSETS / "lang/en_us.json"
BOSSES = ROOT / "docs/progression/ledger/bosses.csv"
TODO = "trophy=todo #2984"
WIELD = DATA / "tinkering/tags/materials/wield"
ACTS = range(11)   # compat/TinkersWield reads #exile_tinkers:wield/act_0 to act_10

HEAD, LIMB, CRYSTAL = "tconstruct:head", "tconstruct:limb", "exile_tinkers:crystal"
PART_STAT = {"tconstruct:broad_blade": HEAD, "tconstruct:small_blade": HEAD, "tconstruct:large_plate": HEAD,
             "tconstruct:hammer_head": HEAD, "tconstruct:broad_axe_head": HEAD, "tconstruct:bow_limb": LIMB,
             "exile_tinkers:focus_crystal": CRYSTAL}


@dataclass(frozen=True)
class Trophy:
    boss: str        # the mob id
    act: int         # its rung on the swap ladder
    archetype: str   # melee, ranged, magic or summoning (FightArchetype)
    part: str
    material: str    # path in exile_tinkers
    name: str
    flavor: str
    trait: str       # the verb: a modifier id
    dark: str        # recolour: darkest, middle and lightest colour
    mid: str
    light: str
    schools: tuple[str, ...] = ()   # a focus crystal's schools
    table: str = ""  # the loot table the trophy rides on, when it is not the mob's own (a layer fight's)
    flag: str = ""   # the boss flag that table's first kill reads, for a boss that is not exile_frontier's entity
    key: str = ""    # a boss's second trophy: the name its ladder rung, loot table and loot modifier files carry


M, R, G, S = "melee", "ranged", "magic", "summoning"
CRYS, LIMBP, PLATE = "exile_tinkers:focus_crystal", "tconstruct:bow_limb", "tconstruct:large_plate"
T = Trophy
TROPHIES = [
    T("exile_frontier:ooze_regent", 1, G, CRYS, "regents_gel", "Regent's Gel", "The Ooze Regent's nucleus, set hard",
      "exile_tinkers:breakwater", "1c3a24", "4e9a4a", "b6f0a0", ("nature", "ice")),
    T("exile_frontier:thrummother", 2, R, LIMBP, "royal_stinger", "Royal Stinger", "The Thrummother's sting, bent to a bow",
      "exile_tinkers:thornshot", "3a2410", "b07a26", "f4d27a"),
    T("exile_frontier:splinter_matriarch", 2, S, CRYS, "brood_glass", "Brood Glass", "The Splinter Matriarch's brood core",
      "exile_tinkers:marking", "241a3a", "6a5aa6", "d2c8f4", ("eldritch",)),
    T("exile_frontier:mossback_engine", 3, M, PLATE, "mossback_plate", "Mossback Plate", "A plate of the Engine's mossy hull",
      "exile_tinkers:immovable", "1e2a1a", "5e7a3c", "b8c88a"),
    T("exile_frontier:foundry_keeper", 4, R, LIMBP, "keepers_mould", "Keeper's Mould", "A casting mould from the Keeper's bench",
      "exile_tinkers:burrowing", "2a1c14", "8a5a3a", "e0b48a"),
    # Terramity's optional side bosses (#3264, #668 S8): off the main ladder, a material with one trait each (BRIEF rule 9)
    T("terramity:gob", 3, M, "tconstruct:broad_blade", "gnome_kings_gold", "Gnome King's Gold",
      "Gob's hoard-gold, hammered to an edge", "tconstruct:magnetic", "3a2a08", "c8961e", "ffe27a"),
    T("terramity:trial_guardian", 5, G, CRYS, "guardians_eye", "Guardian's Eye", "The Trial Guardian's eye, shut for good",
      "exile_tinkers:unstable", "140a1e", "6a2a6e", "e08adf", ("blood",)),
    T("terramity:super_sniffer", 5, R, LIMBP, "sniffer_bloom", "Sniffer Bloom", "A charged bloom from the Super Sniffer", "exile_tinkers:displace", "244321", "659447", "c8e68b"),
    T("terramity:ultra_sniffer", 7, M, PLATE, "ultra_sniffer_fur", "Ultra Sniffer Fur", "The Ultra Sniffer's storm-charged fur", "exile_tinkers:immovable", "32204b", "8252a1", "e4b5ef"),
    T("exile_frontier:slag_regent", 5, M, "tconstruct:broad_axe_head", "slag_maw", "Slag Maw", "The Regent's jaw, still glowing",
      "tconstruct:scorching", "2a1008", "a8401a", "ffb050"),
    T("exile_frontier:gale_orrery", 5, R, LIMBP, "gale_brass", "Gale Brass", "A gimbal arm of the Gale Orrery",
      "exile_tinkers:displace", "3a2a10", "b8923e", "f2e2a8"),
    T("aether:slider", 5, M, PLATE, "slider_stone", "Slider Stone", "A face of the Slider, still sliding",
      "exile_tinkers:denting", "2e3238", "7a8490", "d8e0e8"),
    T("minecraft:warden", 6, S, CRYS, "sculk_tine", "Sculk Tine", "A tine of the Warden's horn, still listening",
      "exile_tinkers:echolocation", "061a20", "1e6a74", "7ae8e0", ("eldritch",),
      table="exile_frontier:entities/warden", flag="boss/warden"),
    T("minecraft:warden", 6, M, PLATE, "tendril_guard", "Tendril Guard", "A guard grown from the Warden's tendrils",
      "exile_tinkers:afterring", "04141a", "1a5560", "6ad0c8",
      table="exile_frontier:entities/warden", flag="boss/warden", key="warden_tendril_guard"),
    T("aether:valkyrie_queen", 6, M, "tconstruct:small_blade", "valkyrie_silver", "Valkyrie Silver", "The Queen's blade, light as a wing",
      "exile_tinkers:unmoored", "4a4a5a", "a8a8c0", "f4f4ff"),
    T("minecraft:wither", 7, G, CRYS, "starheart", "Starheart", "The Wither's star, cut to a focus",
      "exile_tinkers:hallowed", "2a2a30", "a8b0c8", "fffff0", ("holy", "blood"),
      table="exile_frontier:entities/the_wither", flag="boss/wither"),
    T("minecraft:wither", 7, M, "tconstruct:broad_axe_head", "tithe_jaw", "Tithe Jaw", "The Wither's centre jaw, still hinged",
      "exile_tinkers:withering", "141416", "4a4a54", "b8b8c4",
      table="exile_frontier:entities/the_wither", flag="boss/wither", key="wither_tithe_jaw"),
    T("aether:sun_spirit", 7, G, CRYS, "sunfire_glass", "Sunfire Glass", "A shard of the Sun Spirit's heart",
      "exile_tinkers:heatsink", "5a1a08", "e87a1a", "fff0a0", ("fire",)),
    T("minecraft:ender_dragon", 8, S, CRYS, "perch_crystal", "Perch Crystal", "An end crystal from the Dragon's perch",
      "exile_tinkers:marking", "1a0a2a", "7a3ab0", "f0c8ff", ("ender",),
      table="exile_frontier:entities/ender_dragon", flag="boss/ender_dragon"),
    T("minecraft:ender_dragon", 8, M, "tconstruct:hammer_head", "seal_plumb", "Seal Plumb", "The plumb that hung from the Dragon's tail",
      "exile_tinkers:smash", "1c1830", "6a62a0", "e4dcff",
      table="exile_frontier:entities/ender_dragon", flag="boss/ender_dragon", key="ender_dragon_seal_plumb"),
    T("exile_frontier:sapper_leviathan", 9, M, PLATE, "sappers_jaw", "Sapper's Jaw", "A tooth-plate of the Leviathan's jaw",
      "exile_tinkers:hardbite", "201a14", "6e5a44", "c8b090"),
    T("exile_frontier:crane_foreman", 9, M, "tconstruct:hammer_head", "wrecking_iron", "Wrecking Iron", "The Foreman's wrecking ball",
      "exile_tinkers:wrecking", "1a1a1e", "5a5a66", "b0b0c0"),
    T("exile_frontier:iron_harrier", 9, R, LIMBP, "harriers_talon", "Harrier's Talon", "A talon of the Iron Harrier",
      "exile_tinkers:serrated", "1a1414", "6a5050", "d0b0a8"),
    T("exile_frontier:gleam_consort", 9, S, CRYS, "gleam_gel", "Gleam Gel", "A bead of the Gleam Consort's glow",
      "exile_tinkers:marking", "14102a", "5a6ad0", "e0f0ff", ("ender", "lightning")),
    T("exile_frontier:vohr_ym_terat", 9, M, "tconstruct:small_blade", "charons_edge", "Charon's Edge", "The Harlequin's last trick",
      "exile_tinkers:withering", "140a14", "5a2a4a", "d8a0c0"),
    T("exile_frontier:concord_engine", 9, M, "tconstruct:hammer_head", "concord_bronze", "Concord Bronze", "A boss of the Concord Engine's drum",
      "exile_tinkers:smash", "2a1a0a", "9a6a2a", "f0c87a"),
    T("exile_frontier:escapement", 10, M, PLATE, "escapement_plate", "Escapement Plate", "The pallet that let the Great Dial tick",
      "exile_tinkers:unpinning", "1a1810", "8a8050", "f0e8b0"),
    T("exile_frontier:crucible_wyrm", 10, S, CRYS, "wyrm_core", "Wyrm Core", "The Crucible Wyrm's banked heart",
      "exile_tinkers:marking", "2a0a04", "c0501a", "ffd890", ("fire",)),
    T("exile_frontier:arc_tyrant", 10, R, LIMBP, "tyrants_coil", "Tyrant's Coil", "A coil of the Arc Tyrant's winding",
      "exile_tinkers:thunderstrike", "101830", "3a6ad8", "d0f0ff"),
    T("exile_frontier:prism_choir", 10, G, CRYS, "choir_prism", "Choir Prism", "A prism that still sings its note",
      "exile_tinkers:bright", "2a2a3a", "a0c0e0", "ffffff", ("holy", "lightning")),
    T("exile_frontier:hollow_star", 10, M, "tconstruct:broad_blade", "hollow_star", "Hollow Star", "A splinter of the Hollow Star's shell",
      "exile_tinkers:resonant", "0a0a14", "3a3a6a", "c8c8ff"),
    T("exile_frontier:kaplan", 10, R, LIMBP, "kaplans_horn", "Kaplan's Horn", "A beast-horn bow from Kaplan's Keep",
      "exile_tinkers:broadhead", "2a1a10", "8a6a4a", "e8d0a8"),
    T("exile_frontier:echo_fall", 10, G, CRYS, "echo_of_the_fall", "Echo of the Fall", "What the falling star remembered",
      "exile_tinkers:hallowed", "1a1408", "a08040", "fff0c0", ("fire", "holy")),
    T("exile_frontier:echo_chord", 10, G, CRYS, "echo_of_the_chord", "Echo of the Chord", "The broken chord, held in glass",
      "exile_tinkers:unstable", "0a1420", "3a80b0", "c0f0ff", ("lightning", "evocation")),
    T("exile_frontier:echo_voice", 10, G, CRYS, "echo_of_the_voice", "Echo of the Voice", "The first voice, still speaking",
      "exile_tinkers:conductive", "140a1a", "7a4a8a", "f0d8ff", ("eldritch", "ender")),
    T("exile_frontier:archon", 10, M, "tconstruct:small_blade", "archons_edge", "Archon's Edge", "The Archon's blade, from under the Wake Hall",
      "exile_tinkers:uplift", "1a1a1a", "8a8a8a", "fafafa"),
]


def stats(t: Trophy) -> dict:
    a = t.act
    kind = PART_STAT[t.part]
    if kind == HEAD:
        tier = "minecraft:iron" if a <= 2 else "minecraft:diamond" if a <= 5 else "minecraft:netherite"
        return {HEAD: {"durability": 300 + 110 * a, "melee_attack": round(1.5 + 0.45 * a, 2),
                       "mining_speed": round(4.5 + 0.4 * a, 2), "mining_tier": tier}}
    if kind == LIMB:
        return {LIMB: {"accuracy": round(0.01 * a, 2), "draw_speed": 0.0, "durability": 300 + 110 * a,
                       "velocity": round(0.03 * a, 2)}}
    return {CRYSTAL: {"capacity": 2 + a // 3, "draw": 1 + a // 5, "schools": list(t.schools)}}


def mix(a: str, b: str, f: float) -> str:
    ca, cb = (int(a[i:i + 2], 16) for i in (0, 2, 4)), (int(b[i:i + 2], 16) for i in (0, 2, 4))
    return "".join(f"{round(x + (y - x) * f):02X}" for x, y in zip(ca, cb))


def recolour(t: Trophy) -> dict:
    greys = ("000", "063", "102", "140", "178", "216", "255")
    ramp = ["0A0808", t.dark, mix(t.dark, t.mid, 0.5), t.mid, mix(t.mid, t.light, 0.5), mix(t.mid, t.light, 0.8), t.light]
    return {"color": "FF" + t.mid.upper(), "fallbacks": ["metal"],
            "generator": {"transformer": {"type": "tconstruct:recolor_sprite", "color_mapping": {
                "type": "tconstruct:grey_to_color", "palette": {g: "FF" + c.upper() for g, c in zip(greys, ramp)}}}}}


def mods(t: Trophy) -> list[str]:
    ns = t.boss.split(":")[0]
    return ["exile_frontier"] + ([ns] if ns not in ("minecraft", "exile_frontier") else [])


def loaded(t: Trophy) -> list[dict]:
    return [{"type": "neoforge:mod_loaded", "modid": m} for m in mods(t)]


def boss_path(t: Trophy) -> str:
    return t.key or t.boss.split(":")[1]


def drop(t: Trophy, extra: list[dict] | None = None, chance: float | None = None) -> dict:
    entry = {"type": "minecraft:item", "name": t.part,
             "functions": [{"function": "exile_tinkers:random_part", "materials": [f"exile_tinkers:{t.material}"]}]}
    if chance is not None:
        entry["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
    pool = {"rolls": {"type": "exile_frontier:trained_fighters", "archetype": t.archetype}, "entries": [entry]}
    if extra:
        pool["conditions"] = extra
    return pool


def loot(t: Trophy) -> dict:
    if not t.boss.startswith("exile_frontier:") and not t.flag:
        return {"neoforge:conditions": loaded(t), "type": "minecraft:entity", "pools": [drop(t)]}
    first = {"condition": "exile_frontier:first_kill", "flag": t.flag or f"boss/{boss_path(t)}"}
    return {"neoforge:conditions": loaded(t), "type": "minecraft:entity",
            "pools": [drop(t, [first]), drop(t, [{"condition": "minecraft:inverted", "term": first}], 0.1)]}


def modifier(t: Trophy) -> dict:
    ns, path = t.boss.split(":")
    return {"neoforge:conditions": loaded(t), "type": "neoforge:add_table",
            "conditions": [{"condition": "neoforge:loot_table_id", "loot_table_id": t.table or f"{ns}:entities/{path}"}],
            "table": f"exile_tinkers:trophies/{boss_path(t)}"}


def files() -> dict[Path, dict]:
    out: dict[Path, dict] = {}
    mat = DATA / "tinkering/materials"
    for t in TROPHIES:
        cond = {"type": "neoforge:mod_loaded", "modid": "exile_frontier"}
        out[mat / f"definition/{t.material}.json"] = {"condition": cond, "craftable": False, "hidden": False,
                                                      "sortOrder": 8, "tier": 2 if t.act <= 2 else 3 if t.act <= 5 else 4}
        out[mat / f"stats/{t.material}.json"] = {"stats": stats(t)}
        out[mat / f"traits/{t.material}.json"] = {"default": [{"level": 1, "name": t.trait}]}
        out[ASSETS / f"tinkering/materials/{t.material}.json"] = recolour(t)
        out[DATA / f"exile_tinkers/trophies/{boss_path(t)}.json"] = {
            "neoforge:conditions": loaded(t), "boss": t.boss, "part": t.part,
            "material": f"exile_tinkers:{t.material}", "trait": t.trait, "archetype": t.archetype, "rung": t.act}
        out[DATA / f"loot_table/trophies/{boss_path(t)}.json"] = loot(t)
        out[DATA / f"loot_modifiers/trophy_{boss_path(t)}.json"] = modifier(t)
    # Trophy modifier tags per archetype (#2987), including the two hand-written trophies (Tolling Ring, Dead King).
    by_arch: dict[str, set[str]] = {M: {"exile_tinkers:tolling", "tconstruct:necrotic"}, R: set(), G: set(), S: set()}
    for t in TROPHIES:
        by_arch[t.archetype].add(t.trait)
    for arch, traits in by_arch.items():
        out[DATA / f"tinkering/tags/modifiers/trophy/{arch}.json"] = {
            "values": [{"id": trait, "required": False} for trait in sorted(traits)]}
    return out


def text(data: dict) -> str:
    return json.dumps(data, indent=2) + "\n"


def lang_text(current: str) -> str:
    d = json.loads(current)
    add = {}
    for t in TROPHIES:
        add[f"material.exile_tinkers.{t.material}"] = t.name
        add[f"material.exile_tinkers.{t.material}.flavor"] = t.flavor
    missing = {k: v for k, v in add.items() if d.get(k) != v}
    if not missing:
        return current
    body = current.rstrip()[:-1].rstrip()
    for k, v in missing.items():
        if k in d:
            raise SystemExit(f"lang: {k} differs; fix by hand")
        body += f",\n  {json.dumps(k)}: {json.dumps(v)}"
    return body + "\n}\n"


def glm_text(current: str) -> str:
    d = json.loads(current)
    want = [f"exile_tinkers:trophy_{boss_path(t)}" for t in TROPHIES]
    new = [w for w in want if w not in d["entries"]]
    if not new:
        return current
    d["entries"] += new
    return text(d)


def bosses_text(current: str) -> str:
    rows = list(csv.reader(io.StringIO(current)))
    head = rows[0]
    item, slot = head.index("item"), head.index("slot")
    by = {f"mob:{t.boss}": f"trophy={t.part}@exile_tinkers:{t.material}" for t in TROPHIES if not t.key}
    lines = current.split("\n")
    out = []
    for line in lines:
        r = next(csv.reader([line])) if line else []
        if len(r) > slot and r[item] in by and TODO in r[slot]:
            line = line.replace(TODO, by[r[item]], 1)
        out.append(line)
    return "\n".join(out)


def wield_texts() -> dict[Path, str]:
    """Each trophy head material in its act's wield tag (#241) and no other; a material outside TROPHIES stays put."""
    ours = {f"exile_tinkers:{t.material}": t.act for t in TROPHIES if PART_STAT[t.part] == HEAD}
    out = {}
    for act in ACTS:
        path = WIELD / f"act_{act}.json"
        values = json.loads(path.read_text())["values"] if path.exists() else []
        kept = [v for v in values if v["id"] not in ours]
        add = [{"id": m, "required": False} for m, a in ours.items() if a == act]
        if kept or add:
            out[path] = text({"values": kept + add})
    return out


def main() -> None:
    check = "--check" in sys.argv
    want = {p: text(d) for p, d in files().items()}
    want[LANG] = lang_text(LANG.read_text())
    want[GLM_LIST] = glm_text(GLM_LIST.read_text())
    want[BOSSES] = bosses_text(BOSSES.read_text())
    want.update(wield_texts())
    stale = [p for p, s in want.items() if not p.exists() or p.read_text() != s]
    if check:
        for p in stale:
            print(f"stale: {p.relative_to(ROOT)}")
        sys.exit(1 if stale else 0)
    for p in stale:
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(want[p])
    print(f"{len(TROPHIES)} trophies, {len(stale)} files written")


if __name__ == "__main__":
    main()
