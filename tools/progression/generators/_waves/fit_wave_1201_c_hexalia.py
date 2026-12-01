#!/usr/bin/env python3
"""Fit Hexalia in as the pack's herbcraft and extend it into the Alchemy map and the chemistry (Ian, 1 Dec 2026).

    python3 -I tools/progression/generators/_waves/fit_wave_1201_c_hexalia.py

Safe to re-run; it needs no index (Hexalia 1.3.8.3's ids are listed here, from its lang file and recipes). Writes:
  - recipe rules: the small cauldron, its brews, ladle and bottle, the two salves, the silk moth line and the gear
    (weapons, tools and armour: the athame is the Exile Tinkers athame prefab, the rest are cut to free Tinkers builds, #1497) are removed;
  - rewritten Hexalia recipes: the four element nodes each take the Chemist's lab salt of their element, and silk
    recipes take Butterflies' silk;
  - two Hexalia biome modifiers off (lavender: Herbal Brews owns it; silk moths: Butterflies owns them);
  - Exile Core food rows (foods/hexalia.json), magic.csv and food.csv rows (upserted), the magic matrix entry, and
    fit_wave_1201_c_hexalia.json beside this file.
The brews themselves are Exile Core's: mods/exile-core/tools/alchemy_hexalia.py (run gen_alchemy.py).
Calls: docs/progression/design-calls-mod-wave-1201-c.md, "Hexalia".
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.normpath(os.path.join(HERE, "../..")))
import fit_wave_1129d as w  # noqa: E402
from ledger_rows import upsert  # noqa: E402

NS = "hexalia"
REPORT = os.path.join(HERE, "fit_wave_1201_c_hexalia.json")
SILK = "butterflies:silk"
BREWS = ["arachnid_grace", "bloodlust", "daybloom", "gravebloom", "hollow_silence", "homestead", "siphon",
         "slimewalker", "spikeskin"]
# Hexalia's gear under rule 6 (Ian, 1 Dec 2026, #1497: "Tinkers prefabs"). A piece stays as a prefab only for a verb
# no free Tinkers build has (DESIGN-CALLS gear call 10); the rest are cut to the free build that already does it.
# id -> (name, replaced_by, why)
PREFAB = "exile_tinkers:athame"
_ARMOUR = {"bloomwrap": ("tconstruct:plate_armor (Thorns, Knockback Resistance)",
                         "Bloomwrap: reflects 15% of a blow and takes 20% off knockback. Numbers Tinkers' Thorns and "
                         "Knockback Resistance already give any armour"),
           "silkweave": ("immersive_armors robe prefab: Spellward (#1007); tconstruct Magic Protection",
                         "Silkweave: magic resistance only, the robe prefab's Spellward and Tinkers' Magic Protection"),
           "moonweave": ("immersive_armors robe prefab: Spellward (#1007); the brewer's alchemy.brew_strength (#744)",
                         "Moonweave: magic resistance and a full-set 1.5x brew length. Both numbers: Spellward wards "
                         "magic, and a skilled brewer's lasting already lengthens brews (#744)")}
_PIECES = {"bloomwrap": ("hat", "robes", "leggings", "boots"),
           "silkweave": ("hood", "mantle", "bindings", "footwraps"), "moonweave": ("hood", "mantle", "bindings", "footwraps")}
GEAR = {
    "athame": ("Athame", PREFAB, "Merged into the athame prefab: a Tinkers dagger born with Ritual Edge (bleed resin, "
               "cut lotus, carve the brazier), modifiable and graded"),
    "briar_sickle": ("Briar Sickle", "tconstruct:kama", "Shears and clears plants in an area: Tinkers' kama"),
    "kelpweave_blade": ("Kelpweave Blade", "tconstruct:javelin (Riptide)", "A riptide lunge in water or rain and "
                        "mending when wet: the javelin's Riptide owns the lunge; mending is a number"),
    "cinderhew": ("Cinderhew", "tconstruct:throwing_axe (Fiery)", "A throwable axe that burns: Tinkers' throwing axe "
                  "with Fiery"),
    "rootshaper": ("Rootshaper Pickaxe", "tconstruct:pickadze (Expanded)", "Pick and shovel in one with a 3x3 mode: "
                   "Tinkers' pickadze, Expanded and FTB Ultimine"),
    "thornbow": ("Thornbow", "tconstruct:longbow (Serrated, Crystalshot)", "Arrowless shots that bleed: any bow with "
                 "Crystalshot (amethyst) and Serrated (shark tooth) does both"),
    "bogshade_boots": ("Bogshade Boots", "tconstruct:plate_boots (Depth Strider, Soul Speed)",
                       "Wades shallow water and soul sand at full stride: Depth Strider and Soul Speed"),
    "ghostveil": ("Ghostveil", "exile_core stealth (Sight, the Rogue's Stealth meter)", "Mobs lose you at range: "
                  "going unseen is Exile Core's Sight and the Rogue's Stealth, as the gleaner's cowl was cut for"),
}
for _set, _parts in _PIECES.items():
    for _p in _parts:
        GEAR[f"{_set}_{_p}"] = (f"{_set.title()} {_p.title()}", *_ARMOUR[_set])
# element node -> (the lab salt of its element, the element, why)
NODES = {"fire": ("chemlib:sulfur_dust", "sulfur", "brimstone, roasted from pyrite on the hearth"),
         "water": ("exile_core:sea_salt", "sodium", "the sea's salt, from the salt pan"),
         "air": ("exile_core:saltpeter", "nitrogen", "air is four-fifths nitrogen; saltpeter is leached from manure"),
         "earth": ("chemlib:calcium_oxide_dust", "calcium", "quicklime, burnt from limestone on the hearth")}
NODE_OFFERINGS = {"fire": ["minecraft:coal", "minecraft:sunflower"], "water": ["minecraft:lily_pad", "minecraft:ink_sac"],
                  "air": ["minecraft:feather", "minecraft:dandelion"], "earth": ["minecraft:clay_ball", "minecraft:brown_mushroom"]}
FOODS = {"chillberries": 60, "galeberries": 60, "sunfire_tomato": 70, "rabbage": 50, "chillberry_pie": 480,
         "galeberries_cookie": 160, "mandrake_stew": 420, "spicy_sandwich": 520}
HERBS = {"mandrake": 0, "sunfire_tomato": 0, "chillberries": 0, "witchweed": 0, "spirit_bloom": 0, "ghost_fern": 0,
         "dreamshroom": 0, "siren_kelp": 0, "lotus_flower": 0, "celestial_bloom": 0, "saltsprout": 0, "rabbage": 1,
         "galeberries": 4}


def write_recipes():
    out = [f"{NS}:{i}" for i in ["small_cauldron", "ladle", "rustic_bottle", "menders_salve", "brambleguard_salve",
                                 "silk_fiber", "nesting_block", "silkworm"] + [f"brew_of_{b}" for b in BREWS] + list(GEAR)]
    ids = [f"{NS}:brew_of_*", f"{NS}:summon_silk_moth", f"{NS}:bloomwrap_*", f"{NS}:moonweave_*", f"{NS}:silkweave_*",
           f"{NS}:cinderhew_from_ritual_table", f"{NS}:kelpweave_blade_from_ritual_table",
           f"{NS}:rootshaper_from_ritual_table"]
    w.write_rules(NS, remove=ids, outputs_=out, types=[f"{NS}:small_cauldron"])
    for node, (salt, _, _) in NODES.items():
        w.write(os.path.join(w.DP, NS, "recipe", f"{node}_node_from_ritual_table.json"), {
            "type": "hexalia:natures_ritual", "center": {"item": "minecraft:amethyst_shard"}, "energy_cost": 3,
            "offerings": [{"item": i} for i in NODE_OFFERINGS[node] + [salt]], "output": f"{NS}:{node}_node",
            "ritual_kind": "nature"})
    w.write(os.path.join(w.DP, NS, "recipe/cobweb_from_fiber.json"), {
        "type": "minecraft:crafting_shaped", "category": "misc", "key": {"P": {"item": SILK}, "S": {"item": "minecraft:string"}},
        "pattern": [" S ", "SPS", " S "], "result": {"count": 1, "id": "minecraft:cobweb"}})
    w.write(os.path.join(w.DP, NS, "recipe/silk_idol.json"), {
        "type": "minecraft:crafting_shaped", "category": "equipment",
        "key": {"P": {"tag": "hexalia:crushed_herbs"}, "S": {"item": SILK}}, "pattern": [" S ", "SPS", " S "],
        "result": {"count": 1, "id": f"{NS}:silk_idol"}})
    for bm in ("add_lavender", "spawn_silk_moth"):
        w.write(os.path.join(w.DP, NS, "neoforge/biome_modifier", bm + ".json"), {"type": "neoforge:none"})


def write_foods():
    foods = {}
    for f, kc in FOODS.items():
        dish = f in ("chillberry_pie", "galeberries_cookie", "mandrake_stew", "spicy_sandwich")
        foods[f"{NS}:{f}"] = dict(calories=kc, carbs=kc // (6 if dish else 5), protein=kc // (40 if dish else 80),
                                  fat=kc // (40 if dish else 200), vitamins=1 if not dish else 2,
                                  tier="cooked" if dish else "raw", group="cooked" if dish else "fruit")
    w.write(os.path.join(w.FOODS, NS + ".json"), foods)


def rows():
    R, C = w.row, w.cut_row
    m = [R(NS, f"{NS}:*", "", "item", 1, "Herbcraft: Hexalia's own recipes (mortar and pestle, ritual table, censer)",
           notes="Catch-all; rows below override. Verb: herbcraft (grind, burn in pairs, offer)")]
    for h, act in HERBS.items():
        m.append(R(NS, f"{NS}:{h}", "", "block" if h in ("witchweed", "spirit_bloom", "ghost_fern", "dreamshroom",
                   "siren_kelp", "lotus_flower", "celestial_bloom", "saltsprout") else "item", act,
                   "Ritual table: rabbage seeds" if h == "rabbage" else "Celestial infusion: glow berries, glowstone, a feather"
                   if h == "galeberries" else "Found wild (Hexalia's worldgen)", skill="foraging", level=1,
                   notes="Keep: an Alchemy ingredient with its own path (alchemy_hexalia.py)"))
    m += [R(NS, f"{NS}:mortar_and_pestle", "Mortar and Pestle", "block", 0, "A bowl and stone", skill="alchemy", level=1,
            notes="Keep. Verb: grind herbs into powders and pastes (and saltsprout into salt, which Almost Unified "
                  "makes ChemLib's)"),
          R(NS, f"{NS}:censer", "Censer", "block", 1, "Bricks, coal and logs", skill="foraging", level=5,
            notes="Keep. Verb: burn two herbs for an area effect where it stands (ten pairs)"),
          R(NS, f"{NS}:ritual_table", "Ritual Table", "block", 1, "Deepslate and moss", skill="arcana", level=5,
            notes="Keep. Verb: offer at the table for enchanted plants, the four element nodes and the celestial "
                  "infusions (Act 4: glowstone and quartz)"),
          R(NS, f"{NS}:mutavis", "Mutavis", "item", 1, "Mortar: resin, slime and a crushed herb",
            notes="Keep. Verb: turn one block into its kin (stone, dirt, ice and plant mutations)")]
    for node, (salt, el, why) in NODES.items():
        m.append(R(NS, f"{NS}:{node}_node", f"{node.title()} Node", "item", 1,
                   f"Ritual table: its two offerings and {salt}", station="hexalia:ritual_table", skill="arcana",
                   level=5, change="recipe", mech="datapack",
                   notes=f"Keep: the {node} element. Takes the Chemist's lab {el} salt ({why}): chemistry feeds magic"))
    m += [C(NS, f"{NS}:small_cauldron", "Small Cauldron", "block", "exile:alchemy_bench",
            "One brewing job: the Alchemy bench. Its brews' effects are Alchemy brews (alchemy_hexalia.py)"),
          C(NS, f"{NS}:ladle", "Ladle", "item", "exile:alchemy_bench", "The small cauldron's tool"),
          C(NS, f"{NS}:rustic_bottle", "Rustic Bottle", "item", "exile_core:draught", "The small cauldron's bottle")]
    to = {"arachnid_grace": "arachnid_draught", "daybloom": "daybloom_draught", "gravebloom": "gravebloom_draught",
          "hollow_silence": "hollow_silence_draught", "slimewalker": "slimewalker_draught", "bloodlust": "brawn, leech",
          "siphon": "quarry_draught, magnet_draught", "spikeskin": "bramble, iron", "homestead": "homing_draught"}
    for b in BREWS:
        m.append(C(NS, f"{NS}:brew_of_{b}", f"Brew of {b.replace('_', ' ').title()}", "item",
                   "exile_core alchemy: " + to[b], "Merged into the Alchemy roster (one brewing job)"))
    m += [C(NS, f"{NS}:menders_salve", "Mender's Salve", "item", "exile_core alchemy: mending, life_flask_1",
            "Healing is the flasks' job"),
          C(NS, f"{NS}:brambleguard_salve", "Brambleguard Salve", "item", "exile_core alchemy: briarward",
            "Its effect is the Briarward flask"),
          C(NS, f"{NS}:silk_fiber", "Silk Fiber", "item", SILK, "Butterflies owns the silk moth (one mod per animal)"),
          C(NS, f"{NS}:silkworm", "Silkworm", "item", SILK, "Butterflies owns the silk moth"),
          C(NS, f"{NS}:nesting_block", "Nesting Block", "block", "butterflies (its own breeding)", "Silk moth husbandry"),
          C(NS, f"{NS}:bottled_moth", "Bottled Silk Moth", "item", "butterflies bottled moths", "Silk moth"),
          C(NS, f"{NS}:silkworm_cocoon", "Silkworm Cocoon", "block", "butterflies cocoons", "Silk moth"),
          C(NS, f"{NS}:silk_moth_spawn_egg", "Silk Moth Spawn Egg", "item", "butterflies", "Silk moth"),
          C(NS, "mob:hexalia:silk_moth", "Silk Moth (Hexalia)", "mob", "butterflies silk moth",
            "Spawn modifier off; its summoning ritual removed"),
          C(NS, f"{NS}:lavender", "Lavender (Hexalia)", "block", "herbalbrews:lavender",
            "Herbal Brews owns lavender; worldgen modifier off"),
          C(NS, f"{NS}:potted_lavender", "Potted Lavender (Hexalia)", "block", "herbalbrews:potted_lavender", "With it")]
    for g, (name, rb, why) in GEAR.items():
        m.append(R(NS, f"{NS}:{g}", name, "item", "-", "Not offered: see replaced_by", change="merge" if rb == PREFAB
                   else "cut", mech="datapack", rb=rb, notes=f"Rule 6, #1497: {why}"))
    m += [R(NS, "mob:hexalia:cacofey", "Cacofey", "mob", 3, "Jungle spirit; tamed with galeberries", notes="Keep: "
            "a jungle familiar summoned at the ritual table"),
          R(NS, "structure:hexalia:herbalist_hut", "Herbalist Hut", "structure", 1, "Swamps",
            notes="Keep: where Hexalia's herbs and the Verdant Grimoire are first found")]
    food = [R(NS, f"{NS}:{f}", "", "item", 4 if f.startswith("galeberr") else 1 if f in ("rabbage", "mandrake_stew")
              else 0, "Hexalia crop or dish", station="" if kc < 100 else "exile:kitchen", skill="cooking",
              level=1 if kc < 100 else 5, notes=f"Food row: {kc} kcal") for f, kc in FOODS.items()]
    gear = [R("exile_tinkers", PREFAB, "Athame", "item", 0, "Prefab (#1497): a small blade, a tool handle and a wild "
              "herb (#hexalia:herbs) on the assembly bench", station="exile_tinkers:assembly", skill="smithing", level=1,
              notes="verb: herbcraft's cutting (Ritual Edge): bleeds tree resin from dark oak, cottonwood and willow, "
                    "cuts lotus blossoms, carves planks into the ritual brazier; a Tinkers dagger, modifiable and graded "
                    "like any Tinkers piece; replaces Hexalia's athame (hidden, merged here)")]
    upsert(os.path.join(w.LEDGER, "magic.csv"), m)
    upsert(os.path.join(w.LEDGER, "food.csv"), food)
    upsert(os.path.join(w.LEDGER, "gear.csv"), gear)
    w.WRITTEN += ["docs/progression/ledger/magic.csv", "docs/progression/ledger/food.csv",
                  "docs/progression/ledger/gear.csv"]
    return len(m) + len(food) + len(gear)


def write_matrix():
    w.write_matrix("magic", NS, {"name": "Hexalia (herbcraft)", "subsystems": {"herbcraft": w.sub(
        "Herbcraft", "make", 0,
        "Folk magic from wild herbs: ground at the mortar, burnt in pairs at the censer, offered at the ritual "
        "table. Its herbs are Alchemy ingredients; its brews are Alchemy brews.",
        [w.take("exile_core:alchemy", "part", "herbs walk the map; Hexalia's effects are brews"),
         w.take("exile_core:chemists_bench", "part", "element nodes take the lab's sulfur, sea salt, saltpeter, "
                "quicklime"),
         w.take("butterflies:silk", "part", "silk for the cobweb and the silk idol"),
         w.take(PREFAB, "part", "the athame prefab bleeds resin, cuts lotus and carves the ritual brazier")],
        leaf="Ends in the Alchemy bench and the ritual table's plants")}})


def main(argv):
    w.WRITTEN.clear()
    write_recipes()
    write_foods()
    n = rows()
    write_matrix()
    json.dump({"written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"rows": n}), "report", os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
