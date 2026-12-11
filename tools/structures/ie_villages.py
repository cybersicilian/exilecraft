"""Immersive Engineering's village houses made Act 0 (#3311): the swaps act_leaks.py applies to each IE house template.

IE adds an engineer's house to every vanilla village (village/houses/<biome>_<trade>) and to the other village mods
(villages/houses/<biome>_engineer, villages/workstations(_ocean)/<bench>). They place blocks the ledger cuts with no one
replacement (crate, lantern, the five trade benches, the shader banner), Act 3 treated wood and Act 1 IE concrete.
Ian (2026-12-11, "let's fix the ie village houses"): keep the houses, swap those blocks:

- crate -> barrel, keeping the crate's loot table (its block entity, re-labelled a barrel's);
- lantern -> torch standing, wall torch on a wall, Macaw's white paper lamp hanging (a torch cannot hang; the paper lamp
  is the pack's Act 0 ceiling light);
- treated wood, its stairs and slabs -> the house's own plank, stairs and slab; IE concrete -> the house's own stone;
- the benches -> kept Act 0 job blocks: IE's crafting table a crafting stump of the house's wood; the
  gunsmith's workbench a stump with a barrel beside it; the electrician's circuit table a lectern with a stump beside
  it; the turntable a stump; the outfitter's shader banner a plain white banner. A sawhorse or an arrow rack would turn
  the room-fitted ground floor (room_fits/world/overworld.json) into a sawmill or a fletchery, not the Workshop.

A desert or badlands house has no plank of its own (its wood is a few jungle doors), so its treated wood becomes its own
smooth sandstone (DESIGN-CALLS.md, #3311).
"""
from __future__ import annotations

from dataclasses import dataclass, field

from nbt_patch import Props

IE = "immersiveengineering:"


@dataclass(frozen=True)
class Swap:
    """Every palette state ``old`` whose properties include ``when`` becomes ``new``: its ``keep`` properties copied,
    ``fixed`` ones set. ``nbt_id`` keeps the block entity (a crate's loot table) under that id; otherwise it is dropped."""
    old: str
    new: str
    when: Props = field(default_factory=dict)
    keep: tuple[str, ...] = ()
    fixed: Props = field(default_factory=dict)
    nbt_id: str | None = None


@dataclass(frozen=True)
class House:
    """A house's own materials: plank, stairs, slab (minecraft: ids without the namespace), stone, stump wood."""
    plank: str
    stairs: str
    slab: str
    stone: str
    stump: str


def wooden(wood: str, stone: str = "cobblestone") -> House:
    return House(f"{wood}_planks", f"{wood}_stairs", f"{wood}_slab", stone, wood)


def sandstone(kind: str, stump: str) -> House:
    return House(kind, f"{kind}_stairs", f"{kind}_slab", kind.replace("smooth_", "cut_"), stump)


# template path under data/immersiveengineering/structure/ (no .nbt) -> the house's materials
HOUSES: dict[str, House] = {}
for trade in ("electrician", "engineer", "gunsmith", "machinist", "outfitter"):
    HOUSES[f"village/houses/desert_{trade}"] = sandstone("smooth_sandstone", "jungle")
    HOUSES[f"village/houses/plains_{trade}"] = wooden("oak")
    HOUSES[f"village/houses/savanna_{trade}"] = wooden("acacia", "terracotta")
    HOUSES[f"village/houses/snowy_{trade}"] = wooden("spruce")
    HOUSES[f"village/houses/taiga_{trade}"] = wooden("spruce")
HOUSES.update({
    "villages/houses/badlands_engineer": sandstone("smooth_red_sandstone", "oak"),
    "villages/houses/bamboo_engineer": House("bamboo_planks", "bamboo_stairs", "bamboo_slab", "mud_bricks", "bamboo"),
    "villages/houses/birch_engineer": wooden("birch"),
    "villages/houses/cherry_engineer": wooden("cherry"),
    "villages/houses/dark_forest_engineer": wooden("dark_oak"),
    "villages/houses/giant_taiga_engineer": wooden("spruce"),
    "villages/houses/jungle_engineer": wooden("jungle", "terracotta"),
    "villages/houses/mountains_engineer": wooden("spruce", "stone_bricks"),
    "villages/houses/mushroom_engineer": wooden("oak"),
    "villages/houses/oak_engineer": wooden("oak"),
    "villages/houses/ocean_engineer": wooden("oak"),
    "villages/houses/swamp_engineer": wooden("mangrove", "mud_bricks"),
})
for folder in ("workstations", "workstations_ocean"):
    for bench in ("banner", "circuit", "crafting", "turntable", "workbench"):
        HOUSES[f"villages/{folder}/{bench}"] = wooden("oak")

WATER = ("waterlogged",)


def swaps(h: House) -> list[Swap]:
    mc = "minecraft:"
    stump = f"exile_core:{h.stump}_crafting_stump"
    return [
        Swap(IE + "crate", mc + "barrel", fixed={"facing": "up", "open": "false"}, nbt_id=mc + "barrel"),
        Swap(IE + "lantern", mc + "torch", when={"facing": "up"}),
        Swap(IE + "lantern", "mcwlights:white_paper_lamp", when={"facing": "down"}),
        *(Swap(IE + "lantern", mc + "wall_torch", when={"facing": d}, keep=("facing",))
          for d in ("north", "south", "east", "west")),
        Swap(IE + "treated_wood_horizontal", mc + h.plank),
        Swap(IE + "treated_wood_vertical", mc + h.plank),
        Swap(IE + "stairs_treated_wood_horizontal", mc + h.stairs, keep=("facing", "half", "shape") + WATER),
        Swap(IE + "slab_treated_wood_horizontal", mc + h.slab, keep=("type",) + WATER),
        Swap(IE + "concrete", mc + h.stone),
        Swap(IE + "craftingtable", stump, keep=("facing",)),
        Swap(IE + "workbench", stump, when={"multiblockslave": "false"}, keep=("facing",)),
        Swap(IE + "workbench", mc + "barrel", when={"multiblockslave": "true"}, fixed={"facing": "up", "open": "false"}),
        Swap(IE + "circuit_table", mc + "lectern", when={"multiblockslave": "false"}, keep=("facing",),
             fixed={"has_book": "false", "powered": "false"}),
        Swap(IE + "circuit_table", stump, when={"multiblockslave": "true"}, keep=("facing",)),
        Swap(IE + "turntable", stump, fixed={"facing": "north"}),
        Swap(IE + "shader_banner", mc + "white_banner", keep=("rotation",)),
    ]
