#!/usr/bin/env python3
"""Fit Underground Bunkers in as the Artificer vaults below the Frontier. Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave_1201_a.py

Writes the thinned structure set, the processor list (black concrete out of the old order's palette), the ring hold
(rings/structures.json), the adopted-landmark names (landmarks/adopted.json), the bosses ledger row, and
fit_wave_1201_a.json beside this file (every file written, for staging by path). Loot is structure_loot.py's
(tiers in structure_loot.json: `underground_bunkers:*` Act 3, the treasure table Act 4); rerun it with
`--only 'underground_bunkers:*'` after this.

The calls are in docs/progression/design-calls-mod-wave-1201-a.md. In short:
  - Verb: a buried vault to break into. One jigsaw structure (size 6) at y -20: corridors, catwalks, rooms, spawner
    rooms, TNT traps (its processor turns a marker block into TNT), redstone lamps and iron doors on levers.
  - The Frontier ring (Act 3) and out: it sits under the surface biomes, which the ring filter cannot hold, so
    RingStructures holds it (#618). Chests roll Act 3 (the treasure room Act 4) by structure_loot.py.
  - Sparse: random spread 25/20 chunks thinned to 48/24 (finite early; rule 3 of worldgen.md, sparse structures).
  - Its bunker palette (stone bricks, andesite, polished deepslate, waxed oxidised copper) is the Artificer ruin look,
    except the 5% black concrete its processor scatters; that becomes cracked deepslate tiles.
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as w  # noqa: E402

NS = "underground_bunkers"
SID = f"{NS}:underground_bunker"
REPORT = os.path.join(HERE, "fit_wave_1201_a.json")
WILD = os.path.join(w.ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness")
WHY = "Wave 1201-a fit (tools/progression/generators/_waves/fit_wave_1201_a.py; design-calls-mod-wave-1201-a.md)"
IF = [{"type": "neoforge:mod_loaded", "modid": NS}]


def rule(block, p, out):
    return {"location_predicate": {"predicate_type": "minecraft:always_true"},
            "input_predicate": {"predicate_type": "minecraft:random_block_match", "block": block, "probability": p},
            "output_state": {"Name": out}}


def write_worldgen():
    w.write(os.path.join(w.DP, NS, "worldgen/structure_set/minor_structures.json"), {
        "_comment": WHY + ": thinned from 25/20 to 48/24 chunks (finite early, sparse structures).",
        "structures": [{"structure": SID, "weight": 1}],
        "placement": {"salt": 734441625, "spacing": 48, "separation": 24, "type": "minecraft:random_spread"}})
    # The mod's own list, one output changed: black concrete (modern) becomes cracked deepslate tiles.
    deepslate = {"processor_type": "minecraft:rule", "rules": [
        rule("minecraft:polished_deepslate", 0.3, "minecraft:deepslate"),
        rule("minecraft:polished_deepslate", 0.05, "minecraft:cracked_deepslate_tiles"),
        rule("minecraft:polished_deepslate", 0.1, "minecraft:diorite")]}
    slab = {"processor_type": "minecraft:rule", "rules": [
        {"location_predicate": {"predicate_type": "minecraft:random_block_match",
                                "block": "minecraft:red_nether_brick_slab", "probability": 0.5},
         "input_predicate": {"predicate_type": "minecraft:always_true"},
         "output_state": {"Name": "minecraft:stone_brick_slab"}},
        {"location_predicate": {"predicate_type": "minecraft:block_match", "block": "minecraft:red_nether_brick_slab"},
         "input_predicate": {"predicate_type": "minecraft:always_true"}, "output_state": {"Name": "minecraft:air"}}]}
    tnt = {"processor_type": "minecraft:rule", "rules": [
        {"location_predicate": {"predicate_type": "minecraft:always_true"},
         "input_predicate": {"predicate_type": "minecraft:block_match", "block": "minecraft:magenta_glazed_terracotta"},
         "output_state": {"Name": "minecraft:tnt"}}]}
    w.write(os.path.join(w.DP, NS, "worldgen/processor_list/underground_bunker_processor.json"), {
        "_comment": WHY + ": the mod's weathering, with black concrete swapped for cracked deepslate tiles.",
        "processors": [
            {"processor_type": "minecraft:rule", "rules": [rule("minecraft:stone_bricks", 0.1, "minecraft:mossy_cobblestone")]},
            {"processor_type": "minecraft:rule", "rules": [rule("minecraft:stone_bricks", 0.2, "minecraft:andesite")]},
            {"processor_type": "minecraft:rule", "rules": [
                rule("minecraft:polished_andesite", 0.1, "minecraft:tuff"),
                rule("minecraft:polished_andesite", 0.1, "minecraft:andesite")]},
            deepslate, slab, tnt]})


def insert_entry(path, key, value_text):
    """Add `"key": value` as the last entry of the file's one top-level map (every other byte kept). No-op if present."""
    text = open(path, encoding="utf-8").read()
    if f'"{key}"' not in text:
        outer = text.rstrip().rfind("}")  # the file's own close
        inner = text.rfind("}", 0, outer)  # the map's close, just before it
        text = text[:inner].rstrip() + f',\n    "{key}": {value_text}\n  ' + text[inner:]
        json.loads(text)
        open(path, "w", encoding="utf-8").write(text)
    w.WRITTEN.append(os.path.relpath(path, w.ROOT))


def write_landmark():
    insert_entry(os.path.join(WILD, "rings/structures.json"), SID, '"frontier"')
    adopted = {"culture": "artificer", "titles": ["The Sealed Vault of %s", "%s Vault"], "label": "Buried Vault"}
    txt = json.dumps(adopted, indent=2).replace("\n", "\n    ")
    insert_entry(os.path.join(WILD, "landmarks/adopted.json"), SID, txt)


def write_rows():
    rows = [w.row(NS, f"structure:{SID}", "Underground bunker (Buried Vault)", "structure", 3,
                  "from frontier, levels 20-28", change="worldgen", mech="datapack",
                  notes="Keep. Verb: a buried vault to break into, at y -20 under the Frontier and out (held by "
                        "RingStructures, #618): corridors, catwalks, spawner rooms, TNT traps and lever doors. Thinned "
                        "to 48/24 chunks; black concrete out of its palette; chests by structure_loot.py at Act 3, the "
                        "treasure room Act 4. Adopted as an Artificer vault. In-world checks #1466")]
    w.write_ledger("bosses", rows, {NS})
    return rows


def main(argv):
    w.WRITTEN.clear()
    write_worldgen()
    write_landmark()
    rows = write_rows()
    json.dump({"written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"rows": len(rows)}), "report", os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
