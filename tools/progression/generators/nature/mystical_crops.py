"""The pack's own Mystical Agriculture resource crops: one per pack material MA doesn't grow.

Imported by mystical_agriculture.py, which runs it with the rest of the family. This table is the single source: it
writes Exile Core's crop table (compat/mysticalagriculture reads it when MA registers crops), each crop's grist recipe,
MA's crop, seed and grist tags, the year-round season tags, names, Farming XP and ledger rows.

Which materials get a crop (docs/progression/families/nature.md, "The pack's own crops"): every material of the role
table (docs/progression/material-roles.md) that is mined, grown, smelted or alloyed and has an item in the pack. Not:
mob and boss drops (hunting supplies them, as for MA's own mob crops), the war engines' loot-only metals (C8), coins,
processed forms whose base already has a crop (coke, plates, verdigris from copper), and materials with no item yet
(resonium, the Reach metals; #1010; verdigris alloy got its crop with its ingot, #3141). Grades follow MA's own peers: a material sits on the grade of the
MA crops most like it, and never opens before its own act.
"""
from __future__ import annotations

import json
import os
from dataclasses import dataclass

NS = "mysticalagriculture"
OWNER = "exile_core"


@dataclass(frozen=True)
class Grade:
    name: str     # pack name of the grade's grist
    act: int
    level: int    # Farming level
    xp: int       # Farming XP for a ripe crop
    out: int      # material per grist recipe
    pattern: tuple[str, ...]


# MA's five grades (mystical_agriculture.TIERS) and Mystical Agradditions' insanium (Act 9, its essence recipe in
# datapacks/exile-progression/data/mysticalagradditions). Richer grades give less material per recipe, as MA's do.
RING = ("EEE", "E E", "EEE")
GRADES = {
    1: Grade("coarse grist", 7, 46, 3, 8, RING), 2: Grade("sifted grist", 7, 50, 4, 8, ("EEE",)),
    3: Grade("fine grist", 7, 54, 5, 6, RING), 4: Grade("bolted grist", 8, 55, 7, 4, RING),
    5: Grade("pure grist", 8, 60, 9, 2, RING), 6: Grade("insanium grist", 9, 65, 11, 1, RING),
}


@dataclass(frozen=True)
class PackCrop:
    name: str        # crop name: mysticalagriculture:<name>_seeds, _essence, _crop
    display: str     # sentence case; "%s grist", "%s seeds"
    grade: int
    look: str        # ingot, rock, dust or gem (MA's texture presets)
    color: str
    material: str    # "#tag" or item id: the infusion ingredient and the grist recipe's result
    requires: str    # mod id that must be loaded
    act: int         # the material's own act (material-roles.md, the ledgers)
    role: str        # the material's signature verb, for the ledger note

    @property
    def crop_act(self) -> int:
        return max(GRADES[self.grade].act, self.act)


C = PackCrop
CROPS = [
    C("andesite_alloy", "Andesite alloy", 2, "ingot", "#A9AFA0", "#c:ingots/andesite_alloy", "create", 0, "Create's first kinetic tier"),
    C("salt", "Salt", 2, "dust", "#E8E4DC", "#c:dusts/salt", "exile_core", 0, "brine, curing and preserving"),
    C("mercury", "Mercury", 2, "dust", "#C0C4CC", "chemlib:mercury", "chemlib", 2, "Quickens: the Alchemy bench's quick finish"),
    C("arsenic", "White arsenic", 2, "dust", "#D8D8C8", "chemlib:arsenic_dust", "chemlib", 5, "poison reagent"),
    C("cast_iron", "Cast iron", 3, "ingot", "#4F4B49", "#c:ingots/cast_iron", "tfmg", 1, "heavy, brittle, cheap armor"),
    C("verdigris_alloy", "Verdigris alloy", 3, "ingot", "#57937F", "#c:ingots/verdigris_alloy", "exile_core", 3, "Sunfed"),
    C("bellbronze", "Bellbronze", 3, "ingot", "#C9A24A", "#c:ingots/bellbronze", "exile_frontier", 1, "Tolling"),
    C("scarlet_neodymium", "Scarlet neodymium", 3, "ingot", "#C8323C", "alexscaves:scarlet_neodymium_ingot", "alexscaves", 3, "polarity: pull"),
    C("azure_neodymium", "Azure neodymium", 3, "ingot", "#3A6FD0", "alexscaves:azure_neodymium_ingot", "alexscaves", 3, "polarity: push"),
    C("cloggrum", "Cloggrum", 3, "ingot", "#8A7A5C", "undergarden:cloggrum_ingot", "undergarden", 4, "the way home: the Crumbling Catalyst"),
    C("froststeel", "Froststeel", 4, "ingot", "#9FD6E8", "undergarden:froststeel_ingot", "undergarden", 4, "Shatter"),
    C("utherium", "Utherium", 4, "gem", "#D23A4A", "undergarden:utherium_crystal", "undergarden", 4, "Rotbane; the corrupting catalyst"),
    C("regalium", "Regalium", 4, "gem", "#E8C84A", "undergarden:regalium_crystal", "undergarden", 4, "the Stoneborn's barter crystal"),
    C("rogdorium", "Rogdorium", 4, "gem", "#7FBF5A", "undergarden:rogdorium", "undergarden", 4, "the purifying catalyst"),
    C("scorchsteel", "Scorchsteel", 4, "ingot", "#B8542A", "#c:ingots/scorchsteel", "exile_frontier", 4, "Scorching"),
    C("forgotten_metal", "Forgotten metal", 4, "ingot", "#6FC9B0", "undergarden:forgotten_ingot", "undergarden", 5, "Homeground"),
    C("cinderite", "Cinderite", 4, "ingot", "#D8662A", "#c:ingots/cinderite", "exile_frontier", 5, "cuts Foundry stone"),
    C("zanite", "Zanite", 4, "gem", "#8A5AD8", "aether:zanite_gemstone", "aether", 5, "Cling"),
    C("ambrosium", "Ambrosium", 4, "dust", "#F2E66A", "aether:ambrosium_shard", "aether", 5, "the light that burns in the Aether"),
    C("golden_amber", "Golden amber", 4, "gem", "#E8A83A", "aether:golden_amber", "aether", 5, "seals"),
    C("icestone", "Icestone", 4, "rock", "#B8E0F0", "aether:icestone", "aether", 5, "freezes the fluids beside it"),
    C("jade", "Jade", 4, "gem", "#3AA86A", "#c:gems/jade", "goety", 5, "the soul gem"),
    C("cursed_metal", "Cursed metal", 4, "ingot", "#5A4A6A", "goety:cursed_ingot", "goety", 5, "binds a servant"),
    # pyrium: no crop, the Echo of Tyros' loot-only trophy metal (rule 11; content pass 2026-11-30)
    C("nethersteel", "Nethersteel", 4, "ingot", "#4A3A3A", "#c:ingots/nethersteel", "createbigcannons", 5, "cannon barrels"),
    C("lithium", "Lithium", 4, "ingot", "#D8D8E0", "#c:ingots/lithium", "chemlib", 8, "batteries (from brine)"),
    C("cinderslime", "Cinderslime", 5, "ingot", "#E05A3A", "#c:ingots/cinderslime", "tconstruct", 5, "overslime that burns"),
    C("gravitite", "Gravitite", 5, "rock", "#D87AD8", "aether:enchanted_gravitite", "aether", 6, "Uplift"),
    C("echo_shard", "Echo shard", 5, "gem", "#0F5F6A", "minecraft:echo_shard", "minecraft", 6, "Hushed"),
    C("adamant", "Adamant", 5, "ingot", "#6AD89A", "#c:ingots/adamant", "oritech", 7, "very hard heads; machine parts"),
    C("energite", "Energite", 5, "ingot", "#5AE0E8", "#c:ingots/energite", "oritech", 7, "power parts"),
    C("chromatic_compound", "Chromatic compound", 5, "gem", "#A070C0", "create:chromatic_compound", "create", 7, "the step into radiance and shadow"),
    C("refined_radiance", "Refined radiance", 5, "ingot", "#F8F4E0", "#c:ingots/refined_radiance", "create", 7, "Create's light casing"),
    C("starsteel", "Starsteel", 5, "ingot", "#C8D4F0", "#c:ingots/starsteel", "exile_tinkers", 7, "spends Resonance"),
    C("shadow_steel", "Shadow steel", 5, "ingot", "#3A3048", "#c:ingots/shadow_steel", "create", 8, "Create's dark casing"),
    C("duratium", "Duratium", 5, "ingot", "#7A5AD0", "#c:ingots/duratium", "oritech", 8, "late machine frames"),
    C("enderite", "Enderite", 5, "ingot", "#2F6A5E", "#c:ingots/enderite", "exile_wilderness", 8, "Displace"),
    C("titanium", "Titanium", 6, "ingot", "#C0C8D0", "#c:ingots/titanium", "chemlib", 9, "light airframes"),
    C("tungsten", "Tungsten", 6, "ingot", "#5A5A62", "#c:ingots/tungsten", "chemlib", 9, "carbide drill bits"),
    C("prometheum", "Prometheum", 6, "ingot", "#4AC8F0", "#c:ingots/prometheum", "oritech", 9, "Oritech's top material"),
]
# Mystical Agradditions' kept insanium crops: Farming XP and season tags like the pack's own.
AGRADDITIONS_CROPS = ("nether_star", "dragon_egg", "gaia_spirit")


def _write(path: str, obj) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(obj, indent=2) + "\n")


def _check() -> None:
    names = [c.name for c in CROPS]
    dupes = {n for n in names if names.count(n) > 1}
    assert not dupes, f"duplicate crops {dupes}"
    for c in CROPS:
        assert c.look in ("ingot", "rock", "dust", "gem"), c
        assert c.grade in GRADES, c


def write_core_table(core: str) -> str:
    _check()
    path = os.path.join(core, "data", OWNER, "exile", "mystical_crops.json")
    _write(path, {"_note": "Generated by tools/progression/generators/nature/mystical_crops.py. Read by Exile Core's "
                           "compat/mysticalagriculture when MA registers crops (in the jar: a data pack can't change it).",
                  "crops": [{"name": c.name, "tier": c.grade, "look": c.look, "color": c.color, "material": c.material,
                             "requires": c.requires} for c in CROPS]})
    return path


def grist_recipe(c: PackCrop) -> dict:
    g = GRADES[c.grade]
    result = ({"tag": c.material[1:], "count": g.out} if c.material.startswith("#")
              else {"id": c.material, "count": g.out})
    return {"type": "cucumber:shaped_tag" if "tag" in result else "minecraft:crafting_shaped",
            "neoforge:conditions": [{"type": f"{NS}:crop_enabled", "crop": f"{OWNER}:{c.name}"}],
            "pattern": list(g.pattern), "key": {"E": {"item": f"{NS}:{c.name}_essence"}}, "result": result}


def write_data(dp_root: str) -> int:
    """Grist recipes and tags under datapacks/exile-progression/data. Returns the number of files written."""
    n = 0
    for c in CROPS:
        _write(os.path.join(dp_root, NS, "recipe", "essence", OWNER, c.name + ".json"), grist_recipe(c))
        n += 1
    def opt(ids):
        return {"replace": False, "values": [{"id": i, "required": False} for i in ids]}
    tags = {
        (NS, "block", "crops"): [f"{NS}:{c.name}_crop" for c in CROPS],
        (NS, "item", "seeds"): [f"{NS}:{c.name}_seeds" for c in CROPS],
        (NS, "item", "essences"): [f"{NS}:{c.name}_essence" for c in CROPS],
    }
    for (ns, kind, path), ids in tags.items():
        _write(os.path.join(dp_root, ns, "tags", kind, path + ".json"), opt(ids))
        n += 1
    return n


def lang() -> dict[str, str]:
    out = {}
    for c in CROPS:
        out[f"crop.{OWNER}.{c.name}"] = c.display
        out[f"item_text.{NS}.{c.name}_essence.does"] = (f"Makes {GRADES[c.grade].out} {c.display.lower()} at a crafting "
                                                         f"grid. Grown from {c.display.lower()} seeds.")
    return out


def farming_xp() -> dict[str, dict]:
    out = {f"{NS}:{c.name}_crop": {"xp": GRADES[c.grade].xp, "calories": 1 + (c.grade - 1) // 2} for c in CROPS}
    six = GRADES[6]
    out.update({f"{NS}:{n}_crop": {"xp": six.xp, "calories": 3} for n in AGRADDITIONS_CROPS})
    return out


def ledger_rows(row) -> list[dict]:
    """`row` is mystical_agriculture.row (keeps one row format)."""
    rows = [row("mechanic:exile_core:mystical_crops", "The pack's own resource crops", "mechanic", 7,
                f"{len(CROPS)} crops for pack materials MA doesn't grow; Exile Core compat/mysticalagriculture", "hook",
                "core-hook", "farming", GRADES[1].level, rb="", notes="Table: tools/progression/generators/nature/"
                "mystical_crops.py. A crop never opens before its material's act")]
    for c in CROPS:
        g = GRADES[c.grade]
        mat = c.material.lstrip("#")
        note = f"Grade {c.grade} ({g.name}); material {mat} (Act {c.act}: {c.role})"
        how = {"seeds": f"Infusion: four {c.display.lower()} and four {g.name} around a seed blank",
               "essence": f"Grows from {c.display.lower()} seeds; {len(''.join(g.pattern).replace(' ', ''))} make "
                          f"{g.out} {c.display.lower()}",
               "crop": f"Plant {c.display.lower()} seeds on farmland"}
        for part, kind in (("seeds", "item"), ("essence", "item"), ("crop", "block")):
            label = f"{c.display} {'grist' if part == 'essence' else part}"
            rows.append(row(f"{c.name}_{part}", label, kind, c.crop_act, how[part], "keep", skill="farming",
                            level=g.level, notes=note))
    return rows


def season_tags(dp_root: str) -> None:
    """Resource crops grow in every season: they are magic, and the Act 7 promise is an infinite source."""
    for kind, ref in (("block", f"#{NS}:crops"), ("item", f"#{NS}:seeds")):
        path = os.path.join(dp_root, "sereneseasons", "tags", kind, "year_round_crops.json")
        with open(path, encoding="utf-8") as f:
            doc = json.load(f)
        vals = doc.setdefault("values", [])
        if not any((v if isinstance(v, str) else v.get("id")) == ref for v in vals):
            vals.append({"id": ref, "required": False})
            _write(path, doc)
