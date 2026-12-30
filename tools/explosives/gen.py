#!/usr/bin/env python3
"""The thrown charges' data, from the table below (docs/explosives.md): their recipes (each charge, then its sticky and
bouncy casings), item models (one per casing, picked by the exile_core:casing property), the lang file
(assets/exile_explosives/lang/en_us.json: names and plain "does" lines), the tunables the game reads
(exile/explosives/charges.json, which ChargeKind's defaults mirror) and the bomb fish's Tide catch.

    python3 tools/explosives/gen.py           write them
    python3 tools/explosives/gen.py --check   exit 1 if any is stale

The ledger rows (docs/progression/ledger/explosives.csv) and the sprites (tools/textures/item_drafts.py) are kept by hand
and by the sprite fitter.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
DATA, ASSETS = RES / "data", RES / "assets"

GUNPOWDER = {"tag": "c:gunpowders"}
SHELL = {"item": "tconstruct:seared_brick"}
SHEET = {"tag": "exile_core:writing_surfaces"}
WATER = {"type": "neoforge:components", "items": "minecraft:potion",
         "components": {"minecraft:potion_contents": {"potion": "minecraft:water"}}}

# id: (name, fuse ticks, size, speed, ingredients or None (found, not made), count, does)
CHARGES: dict[str, tuple] = {
    "clay_grenade": ("Clay Grenade", 60, 2.5, 1.0, [GUNPOWDER, {"item": "minecraft:flint"}, SHELL], 2,
                     "Thrown. Goes off after {fuse} s: hurts and knocks back what is near; breaks no blocks."),
    "powder_bomb": ("Powder Bomb", 60, 3.0, 0.8, [GUNPOWDER, GUNPOWDER, SHELL, {"tag": "c:strings"}], 1,
                    "Thrown. Goes off after {fuse} s: breaks soft rock, as hard as stone, and drops every block it breaks. "
                    "Use it on a grown rabbit to strap it on."),
    "dynamite": ("Dynamite", 100, 4.5, 0.75, [{"item": "chemlib:nitric_acid"}, {"item": "naturalist:fat"},
                                              {"item": "minecraft:clay_ball"}, SHEET], 2,
                 "Thrown. Goes off after {fuse} s: a big blast that breaks hard rock and ore too, as hard as deepslate; "
                 "some blocks shatter to nothing."),
    "bore_charge": ("Bore Charge", 60, 12, 0.8, [GUNPOWDER, GUNPOWDER, {"tag": "c:plates/iron"}, {"tag": "c:plates/iron"},
                                                 {"item": "minecraft:clay_ball"}], 2,
                    "Thrown. After {fuse} s cuts a tunnel two high and {size} long into the face it sticks to, or on the "
                    "way it flew; a shaft when it points up or down."),
    "fill_bomb": ("Fill Bomb", 60, 2.5, 0.8, [GUNPOWDER, SHELL] + [{"item": "minecraft:dirt"}] * 4, 1,
                  "Thrown. After {fuse} s fills every open cell within {size} blocks with dirt, except where a head is."),
    "wet_bomb": ("Wet Bomb", 40, 4, 0.9, [GUNPOWDER, SHELL, WATER], 1,
                 "Thrown. After {fuse} s splashes water {size} blocks round: puts out fire and burning things, turns lava "
                 "to obsidian or cobblestone, wets farmland."),
    "honey_bomb": ("Honey Bomb", 40, 4, 0.9, [GUNPOWDER, {"item": "complicated_bees:beeswax"}, {"item": "minecraft:honey_bottle"}], 1,
                   "Thrown. After {fuse} s splashes honey {size} blocks round: hostiles are slowed for 6 s, everyone else "
                   "heals for 5 s."),
    "magma_bomb": ("Magma Bomb", 40, 1.5, 0.9, [GUNPOWDER, {"item": "tfmg:fireproof_brick"}, {"item": "minecraft:magma_cream"},
                                                {"item": "minecraft:magma_cream"}], 1,
                   "Thrown. After {fuse} s sets everything near alight for 8 s and splashes lava that cools to stone "
                   "in 10 s."),
    "dry_bomb": ("Dry Bomb", 60, 4, 0.8, [GUNPOWDER, SHELL, {"item": "chemlib:calcium_oxide_dust"},
                                          {"item": "chemlib:calcium_oxide_dust"}], 1,
                 "Thrown. After {fuse} s its quicklime drinks every liquid within {size} blocks."),
    "beenade": ("Beenade", 40, 4, 0.9, [GUNPOWDER, {"item": "minecraft:glass_bottle"}, {"item": "minecraft:honeycomb"},
                                        {"item": "minecraft:honeycomb"}], 1,
                "Thrown. After {fuse} s lets out {size} angry bees that go for the nearest hostiles; they leave after 20 s."),
    "smoke_bomb": ("Smoke Bomb", 30, 4, 1.0, [{"tag": "c:dusts/saltpeter"}, {"item": "minecraft:sugar"},
                                              SHEET], 2,
                   "Thrown. After {fuse} s fills {size} blocks round with smoke for 10 s; nothing sees through it."),
    "confetti_popper": ("Confetti Popper", 30, 0, 1.0, [GUNPOWDER, SHEET, {"tag": "c:dyes"},
                                                        {"tag": "c:dyes"}], 4,
                        "Thrown. Pops after {fuse} s with a bang and a burst of colour. Harmless."),
    "bomb_fish": ("Bomb Fish", 60, 3.0, 0.8, None, 1,
                  "Caught, not made. Thrown, it goes off after {fuse} s like a powder bomb: breaks soft rock and drops "
                  "what it breaks."),
}
CASINGS = {
    "sticky": ({"tag": "exile_core:binders"}, "Sticky %s", "Sticks to the first block or creature it touches"),
    "bouncy": ({"tag": "exile_core:explosives/rubber"}, "Bouncy %s", "Bounces off walls and floors"),
}
OVERLAY = {"sticky": 0.5, "bouncy": 1.0}


def fmt(n: float) -> str:
    return f"{n:g}"


def outputs() -> dict[Path, str]:
    out: dict[Path, str] = {}

    def put(path: Path, obj) -> None:
        out[path] = json.dumps(obj, indent=2, ensure_ascii=False) + "\n"

    lang = {
        "entity.exile_core.thrown_charge": "Lit Charge",
        "entity.exile_core.bomb_rabbit": "Bomb Rabbit",
        "exile_core.explosive.fuse": "Fuse: %s s",
    }
    tunes = {}
    for cid, (name, fuse, size, speed, ingredients, count, does) in CHARGES.items():
        tunes[cid] = {"fuse": fuse, "size": size, "speed": speed}
        lang[f"item.exile_core.{cid}"] = name
        lang[f"item_text.exile_core.{cid}.does"] = does.format(fuse=fmt(fuse / 20), size=fmt(size))
        model = ASSETS / "exile_core/models/item"
        put(model / f"{cid}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"exile_core:item/explosive/{cid}"},
            "overrides": [{"predicate": {"exile_core:casing": v}, "model": f"exile_core:item/{cid}_{c}"} for c, v in OVERLAY.items()],
        })
        for c in CASINGS:
            put(model / f"{cid}_{c}.json", {"parent": "minecraft:item/generated", "textures": {
                "layer0": f"exile_core:item/explosive/{cid}", "layer1": f"exile_core:item/explosive/casing_{c}"}})
        recipes = DATA / "exile_core/recipe/explosive"
        if ingredients is not None:
            put(recipes / f"{cid}.json", {
                "_comment": "Thrown charges (docs/explosives.md); made at the Workbench (docs/progression/ledger/explosives.csv). "
                            "Generated by tools/explosives/gen.py.",
                "type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ingredients,
                "result": {"id": f"exile_core:{cid}", "count": count}})
        for c, (binder, _, _) in CASINGS.items():
            put(recipes / f"{cid}_{c}.json", {
                "_comment": f"A {c} casing on any {name.lower()}. Generated by tools/explosives/gen.py.",
                "type": "minecraft:crafting_shapeless", "category": "misc",
                "ingredients": [{"item": f"exile_core:{cid}"}, binder],
                "result": {"id": f"exile_core:{cid}", "count": 1, "components": {"exile_core:casing": c}}})
    for c, (_, named, line) in CASINGS.items():
        lang[f"exile_core.explosive.cased.{c}"] = named
        lang[f"exile_core.explosive.casing.{c}"] = line
    put(ASSETS / "exile_explosives/lang/en_us.json", dict(sorted(lang.items())))
    put(DATA / "exile_core/exile/explosives/charges.json", {
        "_comment": "The thrown charges' numbers (docs/explosives.md): fuse in ticks; size is the blast's power, the "
                    "bore's length, a ball's radius or how many bees; speed is the throw in blocks a tick. "
                    "Generated by tools/explosives/gen.py; ChargeKind's defaults are the same.",
        "charges": tunes})
    put(DATA / "exile_core/tags/item/explosives/rubber.json", {
        "_comment": "What makes a charge's bouncy casing: vulcanised rubber (material roles: rubber is seals, belts, tyres).",
        "replace": False,
        "values": [{"id": "tfmg:rubber_sheet", "required": False}, {"id": "#c:rubbers", "required": False}]})
    put(DATA / "tide/fishing/loot/bomb_fish.json", {
        "conditions": [{"type": "tide:dimension", "dimensions": ["minecraft:overworld"]}, {"type": "tide:fluid", "fluid": "water"}],
        "loot_table": "exile_core:gameplay/fishing/bomb_fish", "quality": 1.0, "weight": 2.0})
    put(DATA / "exile_core/loot_table/gameplay/fishing/bomb_fish.json", {
        "type": "minecraft:fishing",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "exile_core:bomb_fish"}]}]})
    return out


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for path, text in outputs().items():
        if path.exists() and path.read_text(encoding="utf-8") == text:
            continue
        stale.append(path)
        if not check:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
    for p in stale:
        print(("stale: " if check else "wrote: ") + str(p.relative_to(ROOT)))
    return 1 if check and stale else 0


if __name__ == "__main__":
    sys.exit(main())
