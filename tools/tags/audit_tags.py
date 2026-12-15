#!/usr/bin/env python3
"""Find items and blocks that belong in a shared tag but are not in it, and write the gap-fill data pack.

    python3 tools/tags/audit_tags.py --index DIR [--write] [--report FILE]

DIR is the content index (tools/progression/index_pack.sh DIR). The effective tags are every indexed jar's tags plus
every data pack under datapacks/ except the one this tool writes (datapacks/exile-tags), with `replace` and NeoForge's
`remove` applied. Items hidden from recipe viewers (cut) are skipped. Rules, in order of confidence:

  sibling   an item whose path equals the path of a member of a `c:` material or food subtag (c:ingots/tin, c:crops/
            rice, c:foods/tomato...) from another mod joins that subtag: two mods' `tomato` are one tomato.
  shape     a name that says its shape and a known material: tin_ingot -> c:ingots/tin, raw_tin -> c:raw_materials/tin,
            deepslate_tin_ore -> c:ores/tin (item and block), tin_block -> c:storage_blocks/tin, tin_dust, tin_plate,
            tin_gear, tin_rod, tin_wire, ruby_gem, tomato_seeds -> c:seeds/tomato.
  parent    every member of c:<family>/<x> is in c:<family> (NeoForge's convention; recipes ask for #c:ingots too).
  wood      *_log, *_wood and stripped ones -> minecraft:logs, *_planks -> minecraft:planks, *_sapling and *_leaves.
  edible    every item with a row in Exile Core's food rosters (data/*/exile/foods/*.json: every food the diet counts)
            -> c:foods (#697). The roster stands in for the food component, which is code and not in the jars'
            data. Its `group` is a shelf (spoilage) class, not a kind (milk spoils like raw meat), so it opens no
            c:foods subtag: those stay with the sibling rule and hand calls (#621, #667).

A material is "known" when some `c:` family subtag already names it (c:ingots/tin makes tin known), so the shape rule
never invents materials; unknown shaped names are listed in the report as `new-material` for a person to judge.
--write regenerates datapacks/exile-tags from scratch (it is generated: never edit it by hand).
"""
from __future__ import annotations

import argparse
import collections
import glob
import json
import os
import re
import shutil
from dataclasses import dataclass, field
from typing import Iterable

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT_PACK = os.path.join(ROOT, "datapacks", "exile-tags")
HIDDEN = "c:item/hidden_from_recipe_viewers"

# c: families whose subtags name a material (c:ingots/tin) and so make that material known.
MATERIAL_FAMILIES = ("ingots", "nuggets", "raw_materials", "ores", "storage_blocks", "dusts", "gems", "plates",
                     "gears", "rods", "wires")
# c: families whose subtag members share a job by name across mods (the sibling rule), and need a parent link.
SIBLING_FAMILIES = MATERIAL_FAMILIES + ("crops", "seeds", "foods", "fruits", "vegetables", "grain", "flours",
                                        "berries", "nuts", "mushrooms", "dyes", "salts", "fuels")
# Parents NeoForge itself fills from a fixed list (c:dyes holds the 16 colours); a subtag missing there is not a gap.
NO_PARENT_RULE = {"dyes"}
STONE_PREFIXES = ("deepslate", "nether", "netherrack", "end", "end_stone", "endstone", "stone", "blackstone",
                  "basalt", "granite", "diorite", "andesite", "tuff", "calcite", "dripstone", "sandstone", "red_sand",
                  "sand", "gravel", "moon", "mars", "venus", "mercury", "glacio", "raw", "dense", "poor", "rich",
                  "overworld", "aether", "holystone", "twilight", "ocean", "sea")
SHAPES: tuple[tuple[str, str], ...] = (  # (name suffix, c: family) for items made of one material
    ("_ingot", "ingots"), ("_nugget", "nuggets"), ("_dust", "dusts"), ("_plate", "plates"), ("_sheet", "plates"),
    ("_gear", "gears"), ("_rod", "rods"), ("_wire", "wires"), ("_gem", "gems"),
)
# Families the shape rule may open a new subtag in, for a known metal or gem: an ore of tin is c:ores/tin even when
# no mod has filed one yet. Other shapes join only a subtag that exists, so Oritech's ore-processing "copper_gem"
# never starts a c:gems/copper.
OPENS_SUBTAG = {"ores", "raw_materials", "storage_blocks"}
# Not what the name says (each checked by hand, 2026-11-29): 4:1 blocks are not 9:1 storage blocks (an unpacking
# recipe would dupe), sky stone is a stone, weathered iron is decor, Tinkers' bacon is cooked, Oritech files its
# plastic sheet as a plate, raw nickel is not an ore, AE2's quartz block is certus, Simple Hats' apple is a hat,
# Alex's Caves' candy cane and sulfur are blocks, a nut is not a vegetable, coffee beans are a crop not a seed.
DENY: tuple[tuple[str, str], ...] = (  # (tag regex, entry regex)
    (r"storage_blocks/.*quartz|storage_blocks/(amethyst|sky_stone|weathered_iron|nether_wart)$", r".*"),
    (r".*", r"tconstruct:bacon|simplehats:.*|candlelight:glass|alexscaves:(candy_cane|sulfur)"),
    (r"ingots/plastic$", r"oritech:plastic_sheet"), (r"ores/", r".*:raw_.*"),
    (r"storage_blocks/certus_quartz$", r"minecraft:quartz_block"),
    (r"vegetables/.*nut$", r".*"), (r"seeds/coffee", r".*:coffee_beans"),
    (r"gems/", r"modulargolems:.*"),   # golem upgrades named for a gem: Almost Unified then hid the Diamond Upgrade (#1403)
    (r".*", r"decocraft:.*"),          # ornaments named for the thing they picture (a wall flag turkey is no food)
    (r"dusts/saltpeter$", r"exile_core:saltpeter"),  # merged into ChemLib's potassium nitrate, the one saltpeter (#1651)
    (r"dusts/pixie$", r"iceandfire:pixie_dust"),     # Ice & Fire fairy drop, not Botania's Alfheim pixie dust (#3345)
    (r"dusts/ash$", r"iceandfire:ash"),              # Ice & Fire ash block, not wood ash dust (#3345)
)
# New materials a person judged real (from the report's new-material lines): each opens its own c: subtag.
ADOPT: tuple[tuple[str, str], ...] = (("ingots", "exile_frontier:cinderite_ingot"), ("ingots", "extendedae:entro_ingot"))
# Wood: a tree's parts by name, but only in a mod that also has that tree's logs (Chipped's carved logs, Quark's hollow
# logs and Tinkers' slime trees are looks or their own tag family, not lumber).
NOT_LUMBER = ("chipped:", "tconstruct:", "aether:", "twilightforest:cinder_")  # Aether keeps skyroot apart
LOOK_WORDS = re.compile(r"(hollow|carved|cut|damaged|chiseled|stackable|rotten|clawed|giant|fallen|floating|mixed|snowy)_")


def food_roster(root: str) -> set[str]:
    """Every item with a row in a food roster in the repository's mods and data packs."""
    out: set[str] = set()
    for f in sorted(glob.glob(os.path.join(root, "mods", "*", "src", "main", "resources", "data", "*", "exile", "foods",
                                           "*.json")) +
                    glob.glob(os.path.join(root, "datapacks", "*", "data", "*", "exile", "foods", "*.json"))):
        with open(f, encoding="utf-8") as fh:
            for item, row in json.load(fh).items():
                if isinstance(row, dict) and ":" in item:
                    out.add(item)
    return out


@dataclass
class Index:
    items: set[str] = field(default_factory=set)
    blocks: set[str] = field(default_factory=set)
    tags: dict[str, set[str]] = field(default_factory=lambda: collections.defaultdict(set))


@dataclass(frozen=True)
class Gap:
    rule: str
    tag: str     # "c:item/ingots/tin"
    entry: str   # "mod:item" or "#c:ingots/tin"
    why: str


def entry_id(e: object) -> str:
    return e["id"] if isinstance(e, dict) else str(e)


def load_index(index_dir: str) -> Index:
    idx = Index()
    for f in sorted(glob.glob(os.path.join(index_dir, "*.json"))):
        with open(f) as fh:
            d = json.load(fh)
        idx.items.update(d.get("items", []))
        idx.blocks.update(d.get("blocks", []))
        for k, vals in d.get("tags", {}).items():
            idx.tags[k].update(entry_id(v) for v in vals)
    return idx


def apply_datapacks(idx: Index, root: str, skip: str) -> None:
    for f in sorted(glob.glob(os.path.join(root, "datapacks", "*", "data", "*", "tags", "**", "*.json"),
                              recursive=True)):
        if f.startswith(skip + os.sep):
            continue
        rel = os.path.relpath(f, os.path.join(root, "datapacks"))
        parts = rel.split(os.sep)  # pack, data, ns, tags, kind..., name.json
        ns, path = parts[2], "/".join(parts[4:])[:-5]
        key = f"{ns}:{path}"
        try:
            with open(f) as fh:
                d = json.load(fh)
        except (ValueError, OSError) as e:  # another session mid-write; check_datapacks.py is the JSON gate
            print(f"warning: skipped {rel}: {e}")
            continue
        if d.get("replace"):
            idx.tags[key] = set()
        idx.tags[key].update(entry_id(v) for v in d.get("values", []))
        idx.tags[key].difference_update(entry_id(v) for v in d.get("remove", []))


class Resolver:
    def __init__(self, idx: Index):
        self.idx, self.memo = idx, {}

    def __call__(self, key: str, seen: frozenset = frozenset()) -> set[str]:
        if key in self.memo:
            return self.memo[key]
        kind = key.split(":", 1)[1].split("/", 1)[0]
        out: set[str] = set()
        for e in self.idx.tags.get(key, ()):
            if e.startswith("#"):
                ns, p = e[1:].split(":", 1)
                sub = f"{ns}:{kind}/{p}"
                if sub not in seen:
                    out |= self(sub, seen | {key})
            else:
                out.add(e)
        self.memo[key] = out
        return out


def c_subtags(idx: Index, kind: str, families: Iterable[str]) -> dict[tuple[str, str], str]:
    """(family, material) -> tag key, for every c:<kind>/<family>/<material> tag."""
    fams = set(families)
    out = {}
    for k in idx.tags:
        if not k.startswith(f"c:{kind}/"):
            continue
        rest = k[len(f"c:{kind}/"):].split("/")
        if len(rest) == 2 and rest[0] in fams:
            out[(rest[0], rest[1])] = k
    return out


def material_of_ore(name: str, known: set[str]) -> str | None:
    """deepslate_tin_ore -> tin; tin_ore_nether -> tin. The longest known material in the name wins."""
    m = re.fullmatch(r"(.+?)_ore(?:_.+)?", name)
    if not m:
        return None
    toks = m.group(1).split("_")
    for i in range(len(toks)):  # strip leading stone words one at a time, prefer the longest known remainder
        cand = "_".join(toks[i:])
        if cand in known:
            return cand
        if toks[i] not in STONE_PREFIXES:
            break
    return None


def audit(idx: Index) -> tuple[list[Gap], list[tuple[str, str]]]:
    res = Resolver(idx)
    hidden = res(HIDDEN)
    live = {i for i in idx.items if i not in hidden}
    live_blocks = {b for b in idx.blocks if b not in hidden}
    subs = c_subtags(idx, "item", SIBLING_FAMILIES)
    known = {m for (fam, m) in subs if fam in MATERIAL_FAMILIES}
    metals = {m for (fam, m) in subs if fam in ("ingots", "gems")}
    gaps: list[Gap] = []
    novel: list[tuple[str, str]] = []

    def need(rule: str, tag: str, item: str, why: str) -> None:
        bare = tag.split("/", 1)[1]
        if any(re.search(t, bare) and re.fullmatch(e, item) for t, e in DENY):
            return
        kind = tag.split(":", 1)[1].split("/", 1)[0]
        have = res(f"{item[1:].split(':')[0]}:{kind}/{item.split(':', 1)[1]}") if item.startswith("#") else {item}
        if not have or not have <= res(tag):
            gaps.append(Gap(rule, tag, item, why))

    # sibling: same path, same job
    by_path: dict[str, list[str]] = collections.defaultdict(list)
    for i in live:
        by_path[i.split(":", 1)[1]].append(i)
    for (fam, mat), key in sorted(subs.items()):
        members = res(key)
        for p in {m.split(":", 1)[1] for m in members}:
            for other in by_path.get(p, ()):
                if other in live_blocks and fam not in ("storage_blocks", "ores") and not members & idx.blocks:
                    continue
                if other not in members:
                    need("sibling", key, other, f"{p} is already {key[len('c:item/'):]} in another mod")

    # shape: the name says what it is
    for i in sorted(live):
        name = i.split(":", 1)[1]
        for suffix, fam in SHAPES:
            if not name.endswith(suffix) or i in live_blocks:  # Quark's iron_plate is a block
                continue
            mat = name[: -len(suffix)]
            if (fam, mat) in subs:
                need("shape", f"c:item/{fam}/{mat}", i, f"named {suffix[1:]} of {mat}")
            elif fam in ("ingots", "nuggets", "gems") and "_" not in mat and (fam, i) not in ADOPT:
                novel.append((i, f"{fam}/{mat}"))
        m = re.fullmatch(r"raw_(.+)_block", name)
        if m and m.group(1) in known:
            need("shape", f"c:item/storage_blocks/raw_{m.group(1)}", i, "raw storage block")
            if i in live_blocks:
                need("shape", f"c:block/storage_blocks/raw_{m.group(1)}", i, "raw storage block")
        elif (m := re.fullmatch(r"raw_(.+)", name)) and m.group(1) in metals and i not in live_blocks:
            need("shape", f"c:item/raw_materials/{m.group(1)}", i, "raw ore of a metal")
        elif (m := re.fullmatch(r"(.+)_block", name)) and (m.group(1) in metals or ("storage_blocks", m.group(1)) in subs):
            need("shape", f"c:item/storage_blocks/{m.group(1)}", i, "storage block of a material")
            if i in live_blocks:
                need("shape", f"c:block/storage_blocks/{m.group(1)}", i, "storage block of a material")
        if (mat := material_of_ore(name, known)) is not None:
            need("shape", f"c:item/ores/{mat}", i, "ore")
            if i in live_blocks:
                need("shape", f"c:block/ores/{mat}", i, "ore")
        if (m := re.fullmatch(r"(.+)_seeds", name)) and (("crops", m.group(1)) in subs or ("seeds", m.group(1)) in subs):
            need("shape", f"c:item/seeds/{m.group(1)}", i, "seeds of a known crop")

    for fam, item in ADOPT:
        if item in live:
            mat = item.split(":", 1)[1].rsplit("_", 1)[0]
            need("adopt", f"c:item/{fam}/{mat}", item, f"new {fam[:-1]} material")
            need("adopt", f"c:item/{fam}", f"#c:{fam}/{mat}", f"{fam}/{mat} under {fam}")

    # wood: only blocks, only in a mod with that tree's logs
    for b in sorted(live_blocks & live):
        ns, name = b.split(":", 1)
        if b.startswith(NOT_LUMBER) or LOOK_WORDS.search(name):
            continue
        m = re.fullmatch(r"(?:stripped_)?(.+)_(log|wood|planks|sapling|leaves)", name)
        if not m or f"{ns}:{m.group(1)}_log" not in idx.blocks:
            continue
        tag = {"log": "logs", "wood": "logs", "planks": "planks", "sapling": "saplings", "leaves": "leaves"}[m.group(2)]
        need("wood", f"minecraft:item/{tag}", b, f"{m.group(2)} of {m.group(1)}")
        need("wood", f"minecraft:block/{tag}", b, f"{m.group(2)} of {m.group(1)}")

    # edible: the diet's roster names every food
    for item in sorted(food_roster(ROOT) & live):
        need("edible", "c:item/foods", item, "a food in Exile Core's roster")

    # parent: c:<family>/<x> is inside c:<family>, item and block alike
    for kind in ("item", "block"):
        for (fam, mat), key in sorted(c_subtags(idx, kind, SIBLING_FAMILIES).items()):
            if fam in NO_PARENT_RULE or not (res(key) - hidden):
                continue
            parent = f"c:{kind}/{fam}"
            if not res(key) <= res(parent):
                gaps.append(Gap("parent", parent, f"#c:{fam}/{mat}", f"{fam}/{mat} not under {fam}"))
    return dedupe(gaps), novel


def dedupe(gaps: list[Gap]) -> list[Gap]:
    seen, out = set(), []
    for g in gaps:
        if (g.tag, g.entry) not in seen:
            seen.add((g.tag, g.entry))
            out.append(g)
    return out


def close(idx: Index) -> tuple[list[Gap], list[tuple[str, str]]]:
    """Audit until nothing is missing: a subtag this pass opens needs its own parent link on the next."""
    gaps, novel = audit(idx)
    found, round_gaps = list(gaps), gaps
    for _ in range(5):
        if not round_gaps:
            break
        for g in round_gaps:
            idx.tags[g.tag].add(g.entry)
        round_gaps, _ = audit(idx)
        found += round_gaps
    return dedupe(found), novel


MCMETA = {"pack": {"pack_format": 48,
                   "description": "Exile: shared tags every mod's items belong in (generated by tools/tags/audit_tags.py)"}}


def render_pack(gaps: list[Gap]) -> dict[str, str]:
    """Relative path under the pack -> file text."""
    by_tag: dict[str, set[str]] = collections.defaultdict(set)
    for g in gaps:
        by_tag[g.tag].add(g.entry)
    out = {"pack.mcmeta": json.dumps(MCMETA, indent=2) + "\n"}
    for tag, entries in by_tag.items():
        ns, path = tag.split(":", 1)
        vals = [{"id": e, "required": False} for e in sorted(entries)]
        out[f"data/{ns}/tags/{path}.json"] = json.dumps({"replace": False, "values": vals}, indent=2) + "\n"
    return out


def on_disk(out: str) -> dict[str, str]:
    files = {}
    for f in glob.glob(os.path.join(out, "**", "*"), recursive=True):
        if os.path.isfile(f) and not f.endswith("README.md"):
            with open(f) as fh:
                files[os.path.relpath(f, out)] = fh.read()
    return files


def write_pack(files: dict[str, str], out: str) -> None:
    if os.path.isdir(os.path.join(out, "data")):
        shutil.rmtree(os.path.join(out, "data"))
    for rel, text in files.items():
        f = os.path.join(out, rel)
        os.makedirs(os.path.dirname(f), exist_ok=True)
        with open(f, "w") as fh:
            fh.write(text)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--index", required=True)
    ap.add_argument("--write", action="store_true", help="regenerate datapacks/exile-tags")
    ap.add_argument("--report", help="write the gaps as TSV here")
    ap.add_argument("--check", action="store_true", help="exit 1 if datapacks/exile-tags is out of date")
    a = ap.parse_args()
    idx = load_index(a.index)
    apply_datapacks(idx, ROOT, OUT_PACK)
    gaps, novel = close(idx)
    counts = collections.Counter(g.rule for g in gaps)
    print(f"{len(gaps)} gaps: " + ", ".join(f"{r} {n}" for r, n in sorted(counts.items())) +
          f"; {len(novel)} shaped names with no known material")
    if a.report:
        with open(a.report, "w") as fh:
            fh.write("rule\ttag\tentry\twhy\n")
            for g in sorted(gaps, key=lambda g: (g.rule, g.tag, g.entry)):
                fh.write(f"{g.rule}\t{g.tag}\t{g.entry}\t{g.why}\n")
            for i, t in sorted(novel):
                fh.write(f"new-material\tc:item/{t}\t{i}\tno c: tag names this material yet\n")
    files = render_pack(gaps)
    if a.write:
        write_pack(files, OUT_PACK)
        print(f"wrote {len(files) - 1} tag files to {os.path.relpath(OUT_PACK, ROOT)}")
    if a.check and files != on_disk(OUT_PACK):
        raise SystemExit("datapacks/exile-tags is out of date: run tools/tags/audit_tags.py --index DIR --write")


if __name__ == "__main__":
    main()
