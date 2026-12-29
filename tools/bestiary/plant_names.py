"""Every tree in the pack carries its Systema name: the herbarium's coverage check for trees.

Mirrors libs/exile-rules `bestiary.PlantNames` (keep the two in step): a block or item id is named when the herbarium
(flora.csv) names it, or names the tree it is a part, pot or re-skin of, by its stem (`oak` in `stripped_oak_wood`,
`potted_oak_sapling`, `dynamictrees:oak_branch`), looked up in its own namespace (words dropped from the front, then the
back), then as the whole stem anywhere when only one plant has it, then among vanilla's trees.

    python3 tools/bestiary/plant_names.py pack-run/server/mods [more dirs or jars]

lists the tree parts in those jars (saplings, logs, leaves, Dynamic Trees branches and seeds) that would show no
Latin name, by namespace, and exits 1 when there are any.
"""
from __future__ import annotations

import csv
import fnmatch
import re
import sys
import zipfile
from collections import defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
PREFIXES = ("potted_", "stripped_")
PARTS = ("_leaves", "_log", "_wood", "_branch", "_sapling", "_seed", "_hyphae", "_stem")
VANILLA = "minecraft"
# Tree-part ids (globs) that are not a tree, or not one plant: the check skips them, each with its reason.
NOT_TREES = {
    "burnt:*": "burn stages shared across tree species",
    "burnt_dt:*": "burn stages of Dynamic Trees branches",
    "exile_core:cured_log": "treated timber, not a species",
    "pamhc2trees:acorn_sapling": "merged into the oak acorn",
    "pamhc2trees:orange_sapling": "merged into the orange tree",
    "pamhc2trees:pinenut_sapling": "merged into pewen nuts",
    "pamhc2trees:paperbark_sapling": "cut from the food ledger",
    "pamhc2trees:spiderweb_sapling": "cut from the food ledger",
    "dynamictrees:standard_seed": "Dynamic Trees' placeholder seed, no species",
    "dynamictrees:potted_sapling": "Dynamic Trees' pot block, holds any species",
    "decocraft:yule_log": "a Christmas cake",
    "immersive_weathering:charred_log": "burnt wood of any tree",
    "vinery:stackable_log": "a firewood stack",
    "mowziesmobs:clawed_log": "a scratching post",
    "spawn:fallen_leaves": "leaf litter of any tree",
    "twilightforest:fallen_leaves": "leaf litter of any tree",
    "spawn:rotten_log": "rotten wood of any tree",
    "wildernature:rotten_log": "rotten wood of any tree",
    "exile_wilderness:petrified_log": "stone, not wood",
    "bloomingnature:floating_leaves": "a lily-pad decoration",
    "ars_nouveau:stripped_archwood_log": "the stripped wood all four archwoods share; each names its own leaves and sapling",
    "dtterralith:moonlight_branch": "shared by the moonlight spruce and pine; Jade names it by the seed it picks",
    "dynamictreesplus:cactus_branch": "shared by three cacti; Jade names it by the seed it picks",
    "dynamictreesplus:mushroom_branch": "shared by two mushrooms; Jade names it by the seed it picks",
    "botania:*wood_log": "livingwood and dreamwood: logs a flower remade, not grown",
    "botania:world_seed": "a travel item",
    "extendedae:entro_seed": "a crystal seed",
    "goety:poison_quill_seed": "a spell focus item",
    "goety:quick_growing_seed": "a spell focus item",
    "goety:hardened_leaves": "a building block of ritual-hardened leaves",
    "hexalia:ancient_seed": "an artefact seed, not a tree",
    "seeddelight:dried_*": "a food",
    "seeddelight:fried_*": "a food",
    "seeddelight:roasted_*": "a food",
    "fishofthieves:*prismarized_log": "wood of any tree crusted with prismarine",
    "twilightforest:cinder_log": "burnt wood of any tree",
}


def bare(path: str) -> str:
    again = True
    while again:
        again = False
        for p in PREFIXES:
            if path.startswith(p):
                path, again = path[len(p):], True
    return path


def stem(path: str) -> str | None:
    p = bare(path)
    for part in PARTS:
        if p.endswith(part) and len(p) > len(part):
            return p[: -len(part)]
    return None


def candidates(s: str) -> list[str]:
    w = s.split("_")
    return [s] + ["_".join(w[i:]) for i in range(1, len(w))] + ["_".join(w[:j]) for j in range(len(w) - 1, 0, -1)]


class PlantNames:
    def __init__(self, ids: dict[str, str]):
        self.ids = ids
        by_ns, bare_, clash_ns, clash_bare = {}, {}, set(), set()
        for ident, taxon in ids.items():
            ns, _, path = ident.partition(":")
            s = stem(path)
            if s is None:
                continue
            for into, clash, key in ((by_ns, clash_ns, f"{ns}:{s}"), (bare_, clash_bare, s)):
                if into.setdefault(key, taxon) != taxon:
                    clash.add(key)
        self.stems = {k: v for k, v in by_ns.items() if k not in clash_ns}
        self.anywhere = {k: v for k, v in bare_.items() if k not in clash_bare}

    def _shortened(self, ns: str, s: str) -> str | None:
        return next((self.stems[f"{ns}:{c}"] for c in candidates(s) if f"{ns}:{c}" in self.stems), None)

    def taxon(self, ident: str) -> str | None:
        if ident in self.ids:
            return self.ids[ident]
        ns, _, path = ident.partition(":")
        path = bare(path)
        if f"{ns}:{path}" in self.ids:
            return self.ids[f"{ns}:{path}"]
        s = stem(path)
        if s is None:
            return None
        named = self._shortened(ns, s) or self.anywhere.get(s)
        if named is None and ns != VANILLA:
            named = self._shortened(VANILLA, s)
        return named


def herbarium() -> dict[str, str]:
    with open(HERE / "flora.csv", newline="") as f:
        return {i: row["taxon"] for row in csv.DictReader(f) for i in row["ids"].split()}


TREE_FILE = re.compile(r"assets/([a-z0-9_.-]+)/(?:blockstates|models/item)/([a-z0-9_]+)\.json")


def trees_in(paths) -> set[str]:
    """Tree-part ids in the jars: every block or item whose path ends in a tree part's ending."""
    found = set()
    jars = [j for p in map(Path, paths) for j in ([p] if p.suffix == ".jar" else sorted(p.glob("*.jar")))]
    for jar in jars:
        try:
            names = zipfile.ZipFile(jar).namelist()
        except zipfile.BadZipFile:
            continue
        for n in names:
            m = TREE_FILE.fullmatch(n)
            if m and stem(m.group(2)) and not m.group(2).endswith(("_stem", "_hyphae", "_wood")):
                found.add(f"{m.group(1)}:{m.group(2)}")
    return found


def main(argv: list[str]) -> int:
    names = PlantNames(herbarium())
    unnamed = defaultdict(list)
    for ident in sorted(trees_in(argv)):
        if names.taxon(ident) is None and not any(fnmatch.fnmatchcase(ident, k) for k in NOT_TREES):
            unnamed[ident.partition(":")[0]].append(ident.partition(":")[2])
    for ns, paths in sorted(unnamed.items()):
        print(f"{ns} ({len(paths)}): {' '.join(paths)}")
    print(f"{sum(map(len, unnamed.values()))} tree parts without a name")
    return 1 if unnamed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
