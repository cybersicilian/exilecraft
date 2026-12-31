#!/usr/bin/env python3
"""Fill the family manifest (#90) from the pack's content index: every required member a variant doesn't list yet is
looked up by the family's naming rules, and the first item the pack has and shows is written in.

    python3 tools/pack-audit/family_fill.py [--index PACK_RUN/content-index] [--write]

Without --write it prints what it would add. It never overwrites a member that is already listed, cut or open, so
hand decisions stay. A rule is one of:

- `ns:pattern` or `*:pattern`: an item id; `{v}` is the variant's stem, `*` tries every namespace (sorted).
- `#ns:path`: the first item of an item tag (the content index's tags, resolved through nested tags), written with the
  tag so FamilyGameTest proves the membership at runtime.
- `ec:<module>/<piece>`: Every Compat's generated item for a modded wood (`everycomp:<module>/<wood ns>/<wood>_<piece>`).
  Those are made at runtime, so the content index can't show them; FamilyGameTest checks them in a full-pack run.
  Every Compat makes a wood type only from planks and a log, so a wood without planks gets none.
- `@pattern`: a data file the content index lists (`other_data`, e.g. a Tinkers material definition), written as
  `{"data": id}`; `%pattern`: a recipe id, written as `{"recipe": id}`. Neither is an item: check.py proves them
  against the index and FamilyGameTest skips them.

Items in `c:hidden_from_recipe_viewers` (the ledger's hidden and cut items) never fill a member: a player can't get
them, so they don't complete a family.
"""
from __future__ import annotations

import argparse
import fnmatch
import glob
import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MANIFEST = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile/families/pack.json'
HIDDEN = ROOT / 'datapacks/exile-progression/data/c/tags/item/hidden_from_recipe_viewers.json'
INDEX = Path(os.environ.get('EXILE_INDEX', Path.home() / 'Documents/Projects/exilecraft/pack-run/content-index'))

WOOD = {
    'log': ['{ns}:{v}_log', '{ns}:{v}_stem'], 'stripped_log': ['{ns}:stripped_{v}_log', '{ns}:stripped_{v}_stem'],
    'wood': ['{ns}:{v}_wood', '{ns}:{v}_hyphae'], 'stripped_wood': ['{ns}:stripped_{v}_wood', '{ns}:stripped_{v}_hyphae'],
    'planks': ['{ns}:{v}_planks'], 'stairs': ['{ns}:{v}_stairs'], 'slab': ['{ns}:{v}_slab'], 'fence': ['{ns}:{v}_fence'],
    'gate': ['{ns}:{v}_fence_gate'], 'door': ['{ns}:{v}_door'], 'trapdoor': ['{ns}:{v}_trapdoor'],
    'sign': ['{ns}:{v}_sign'], 'hanging_sign': ['{ns}:{v}_hanging_sign'], 'button': ['{ns}:{v}_button'],
    'pressure_plate': ['{ns}:{v}_pressure_plate'], 'boat': ['{ns}:{v}_boat', '{ns}:{v}_raft'],
    'chest_boat': ['{ns}:{v}_chest_boat', '{ns}:{v}_chest_raft'], 'leaves': ['{ns}:{v}_leaves', '{ns}:{v}_wart_block'],
    'sapling': ['{ns}:{v}_sapling', '{ns}:{v}_fungus', '{ns}:{v}_propagule'],
    'handcrafted': ['handcrafted:{v}_chair', 'ec:hc/chair'],
    'macaw_furniture': ['mcwfurnitures:{v}_wardrobe', 'ec:mcfur/wardrobe'],
    'roof': ['mcwroofs:{v}_roof', 'mcwroofs:{v}_planks_roof', 'ec:mcr/roof'],
    'cabinet': ['farmersdelight:{v}_cabinet', 'ec:fd/cabinet'], 'create_window': ['create:{v}_window', 'ec:c/window'],
    'chisel_variants': ['chipped:{v}_planks_panel', 'chipped:vertical_{v}_planks', 'ec:ch/planks_panel'],
    'tinkers_handle': ['#tconstruct:wood_variants/logs', '#tconstruct:wood_variants/planks'],
    'dynamic_tree': ['dynamictrees:{v}_seed', 'exile_core:{v}_seed'],
    'crafting_stump': ['exile_core:{v}_crafting_stump'], 'crate': ['exile_core:{v}_crate'],
    'drying_rack': ['twilightforest:{v}_drying_rack', 'ec:tf/drying_rack'],
}
STONE = {
    'raw': ['{ns}:{v}', 'create:{v}'], 'cobbled': ['{ns}:cobbled_{v}', '{ns}:{v}_cobblestone', '*:cobbled_{v}'],
    'polished': ['{ns}:polished_{v}', 'create:polished_cut_{v}'], 'bricks': ['{ns}:{v}_bricks', '{ns}:polished_{v}_bricks', 'create:cut_{v}_bricks'],
    'cracked_bricks': ['{ns}:cracked_{v}_bricks', '{ns}:cracked_polished_{v}_bricks', '*:cracked_{v}_bricks'],
    'mossy_bricks': ['{ns}:mossy_{v}_bricks', '*:mossy_{v}_bricks'], 'tiles': ['{ns}:{v}_tiles', '*:{v}_tiles'],
    'pillar': ['{ns}:{v}_pillar', 'create:{v}_pillar', '*:{v}_pillar'], 'shingles': ['{ns}:{v}_shingles', '*:{v}_shingles'],
    'chiseled': ['{ns}:chiseled_{v}', '{ns}:chiseled_polished_{v}', '*:chiseled_{v}'],
    'stairs': ['{ns}:{v}_stairs', '{ns}:polished_{v}_stairs', '{ns}:cut_{v}_stairs'],
    'slab': ['{ns}:{v}_slab', '{ns}:polished_{v}_slab', '{ns}:cut_{v}_slab'],
    'wall': ['{ns}:{v}_wall', '{ns}:polished_{v}_wall', '{ns}:cut_{v}_wall'], 'chisel_variants': ['#chipped:{v}', 'chipped:*_{v}'],
    'create_cut': ['create:cut_{v}', '*:cut_{v}'],
}
FITTINGS = {
    'foil': ['#c:foils/{v}', '*:{v}_foil'], 'spring': ['#c:springs/{v}', '*:{v}_spring'],
    'wire': ['#c:wires/{v}', '*:{v}_wire'],
}
METAL = {
    **FITTINGS,
    'ore': ['#c:ores/{v}', '*:{v}_ore'], 'deepslate_ore': ['*:deepslate_{v}_ore', '*:deepslate_ore_{v}'],
    'raw': ['#c:raw_materials/{v}', '*:raw_{v}'], 'raw_block': ['#c:storage_blocks/raw_{v}', '*:raw_{v}_block'],
    'crushed_ore': ['create:crushed_raw_{v}', '*:crushed_raw_{v}'], 'dust': ['#c:dusts/{v}', '*:{v}_dust'],
    'nugget': ['#c:nuggets/{v}', '*:{v}_nugget'], 'ingot': ['#c:ingots/{v}', '*:{v}_ingot'],
    'block': ['#c:storage_blocks/{v}', '*:{v}_block'], 'sheet': ['#c:plates/{v}', '*:{v}_sheet', '*:{v}_plate'],
    'rod': ['#c:rods/{v}', '*:{v}_rod'], 'gear': ['#c:gears/{v}', '*:{v}_gear'],
    'molten': ['tconstruct:molten_{v}_bucket', '*:molten_{v}_bucket'], 'tinkers_material': ['@tinkering/*:materials/definition/{v}'],
    'casts': ['%tconstruct:smeltery/casting/metal/{v}/ingot_*_cast'], 'cut': ['*:cut_{v}', '*:{v}_cut'], 'bricks': ['*:{v}_bricks'],
    'tiles': ['*:{v}_tiles', '*:{v}_tile'], 'pillar': ['*:{v}_pillar'], 'grate': ['*:{v}_grate'],
    'bars': ['*:{v}_bars'], 'chain': ['*:{v}_chain'], 'door': ['*:{v}_door'], 'trapdoor': ['*:{v}_trapdoor'],
    'lantern': ['*:{v}_lantern'],
}
GEM = {
    'ore': ['#c:ores/{v}', '*:{v}_ore', '*:nether_{v}_ore'], 'raw_gem': ['#c:gems/{v}', '*:{v}', '*:{v}_shard'],
    'cut_gem': ['apotheosis:gems/{v}', 'apotheosis:gems/*/{v}'], 'shard': ['*:{v}_shard', '*:{v}_fragment'],
    'block': ['#c:storage_blocks/{v}', '*:{v}_block'], 'growth': ['*:budding_{v}', '*:{v}_cluster', '*:{v}_bud'],
    'decor': ['*:{v}_bricks', '*:{v}_pillar', '*:chiseled_{v}_block', '*:smooth_{v}'],
}
GLASS = {
    'glass': ['minecraft:{v}_stained_glass'], 'pane': ['minecraft:{v}_stained_glass_pane'],
    'leaded_glass': ['*:{v}_leaded_glass', '*:leaded_{v}_glass'],
    'framed_glass': ['createframed:{v}_stained_framed_glass', '*:{v}_framed_glass'],
    'wool': ['minecraft:{v}_wool'], 'carpet': ['minecraft:{v}_carpet'], 'concrete': ['minecraft:{v}_concrete'],
    'terracotta': ['minecraft:{v}_terracotta'], 'candle': ['minecraft:{v}_candle'], 'bed': ['minecraft:{v}_bed'],
    'banner': ['minecraft:{v}_banner'], 'cloth': ['create:{v}_table_cloth', '*:{v}_cloth'],
}
FRUIT = {
    'raw': ['#c:foods/fruit/{v}', '#c:fruits/{v}', '*:{v}'], 'dried': ['*:dried_{v}', '*:{v}_dried'],
    'jam': ['*:{v}_jam'], 'juice': ['*:{v}_juice'], 'pie_filling': ['*:{v}_pie_filling', '*:{v}_filling'],
    'tart': ['*:{v}_tart', '*:{v}_pie'], 'plant': ['*:{v}_sapling', '*:{v}_bush', '*:{v}_seed'],
    'gene_line': ['exile_genomics:{v}_*', 'exile_core:wild_{v}_seed'],
}
GRAIN = {
    'grain': ['#c:crops/{v}', '#c:grains/{v}', '*:{v}'], 'flour': ['#c:flours/{v}', '*:{v}_flour'],
    'dough': ['#c:doughs/{v}', '*:{v}_dough'], 'bread': ['*:{v}_bread'], 'porridge': ['*:{v}_porridge'],
    'straw': ['*:{v}_straw'],
}
MILK = {'milk': ['*:{v}_milk_bucket', '*:wooden_{v}_milk_bucket'], 'butter': ['*:{v}_butter'],
        'cream': ['*:{v}_cream'], 'cheese': ['*:{v}_cheese', '*:{v}_cheese_wheel']}
MAGIC = {'wand': ['*:{v}_wand'], 'staff': ['*:{v}_staff'], 'construct': ['*:{v}_construct'],
         'sentry': ['*:{v}_sentry'], 'pages': ['irons_spellbooks:scroll_{v}', '*:{v}_pages']}
FLUID = {'bucket': ['minecraft:{v}_bucket']}
# A meat's stem is its cut (beef, venison, buffalo); vanilla's odd names (porkchop for pork) are listed by hand, and
# `bestiary_drop` is the creature's page with its `drops` table (a `source`), also by hand. Brews (`brew`) have no
# rules: a finish is a component on Exile Core's one brew item, so each kind's members are proved by the finish rule
# (`source`, libs/exile-rules AlchemyFinish), not an item.
MEAT = {'raw': ['{ns}:{v}', '*:raw_{v}', '*:raw_{v}_meat', '*:{v}_meat', '*:{v}'],
        'cooked': ['{ns}:cooked_{v}', '*:cooked_{v}', '*:cooked_{v}_meat'], 'cured': ['*:cured_{v}'],
        'smoked': ['*:smoked_{v}'], 'jerky_or_salted': ['twilightforest:{v}_jerky', '*:{v}_jerky', '*:salted_{v}'],
        'stock': ['*:{v}_stock', '*:{v}_broth']}
RULES = {'wood': WOOD, 'stone': STONE, 'metal': METAL, 'metal_fittings': FITTINGS,
         'gem_crystal': GEM, 'glass_dye': GLASS, 'fruit': FRUIT,
         'grain': GRAIN, 'milk': MILK, 'magic_school': MAGIC, 'fluid': FLUID, 'meat_fish': MEAT}
# Each variant's id stem and home namespace, where they aren't the variant's key and `minecraft`.
STEM = {'wood': {'redwood': 'exile_wilderness', 'rubber': 'exile_wilderness', 'mango': 'exile_wilderness',
                 'date_palm': 'exile_wilderness'},
        'stone': {'foundry': 'exile_frontier', 'forge': 'exile_frontier', 'asurine': 'create', 'crimsite': 'create',
                  'limestone': 'create', 'ochrum': 'create', 'scorchia': 'create', 'scoria': 'create',
                  'veridium': 'create'}}
# Namespaces tried first for `*:` rules, so a member lands on the pack's own or the job's mod, not a stray copy.
PREFER = ['minecraft', 'exile_core', 'exile_wilderness', 'exile_frontier', 'exile_commons', 'create', 'chemlib',
          'alloyed', 'farmersdelight', 'fruitsdelight', 'irons_spellbooks']


class Index:
    def __init__(self, folder: Path, hidden: Path = HIDDEN):
        self.items: set[str] = set()
        self.data: set[str] = set()
        self.recipes: set[str] = set()
        self.tags: dict[str, list[str]] = {}
        for path in sorted(glob.glob(str(folder / '*.json'))):
            try:
                data = json.loads(Path(path).read_text())
            except ValueError:
                continue
            self.items.update(data.get('items', []))
            self.data.update(data.get('other_data', []))
            self.recipes.update(data.get('recipes', {}))
            for tag, values in data.get('tags', {}).items():
                if tag.split(':', 1)[1].startswith('item/'):
                    ns, rest = tag.split(':', 1)
                    self.tags.setdefault(f'{ns}:{rest[5:]}', []).extend(
                        v if isinstance(v, str) else v.get('id', '') for v in values)
        values = json.loads(hidden.read_text())['values'] if hidden.exists() else []
        self.hidden = {v if isinstance(v, str) else v['id'] for v in values}
        self.visible = sorted(self.items - self.hidden)

    def tag(self, tag: str, seen: frozenset = frozenset()) -> list[str]:
        out: list[str] = []
        for v in self.tags.get(tag, []):
            if v.startswith('#') and v[1:] not in seen:
                out += self.tag(v[1:], seen | {tag})
            elif v in self.items and v not in self.hidden:
                out.append(v)
        return out

    def shown(self, item: str) -> bool:
        return item in self.items and item not in self.hidden


def rank(item: str) -> int:
    ns = item.split(':', 1)[0]
    return PREFER.index(ns) if ns in PREFER else len(PREFER)


def pick(item: str) -> tuple:
    """The preferred namespace first, then the plainest name (oak_log before dark_oak_log, zinc_ore before
    deepslate_zinc_ore)."""
    return rank(item), len(item.split(':', 1)[1]), item


def resolve(index: Index, rule: str, v: str, ns: str, wood_ns: str | None, has_planks: bool = False) -> dict | None:
    rule = rule.replace('{v}', v).replace('{ns}', ns)
    if rule.startswith('#'):
        found = [i for i in index.tag(rule[1:]) if re.search(rf'(^|_){v}(_|$)', i.split(':', 1)[1])]
        return {'item': min(found, key=pick), 'tags': [rule[1:]]} if found else None
    if rule.startswith('ec:'):
        module, piece = rule[3:].split('/', 1)
        if wood_ns in (None, 'minecraft') or not has_planks:
            return None  # Every Compat makes pieces for modded woods only; vanilla's are the mods' own
        return {'item': f'everycomp:{module}/{wood_ns}/{v}_{piece}'}
    for mark, key, pool in (('@', 'data', index.data), ('%', 'recipe', index.recipes)):
        if rule.startswith(mark):
            found = sorted(i for i in pool if fnmatch.fnmatchcase(i, rule[1:]))
            return {key: found[0]} if found else None
    if '*' in rule:
        found = [i for i in index.visible if fnmatch.fnmatchcase(i, rule)]
        return {'item': min(found, key=pick)} if found else None
    return {'item': rule} if index.shown(rule) else None


def fill(data: dict, index: Index) -> list[str]:
    added = []
    for family, spec in data['families'].items():
        rules = RULES.get(family, {})
        for v, value in spec.get('variants', {}).items():
            members = value.setdefault('members', {})
            ns = STEM.get(family, {}).get(v, 'minecraft')
            planks = members.get('planks', {}).get('item', '') if family == 'wood' else ''
            wood_ns = planks.split(':', 1)[0] if planks else (ns if family == 'wood' else None)
            for member in value.get('required', spec['required']):
                if member in members:
                    continue
                for rule in rules.get(member, []):
                    hit = resolve(index, rule, v, ns, wood_ns, 'planks' in members)
                    if hit:
                        members[member] = hit
                        added.append(f'{family}/{v}/{member}: {next(iter(hit.values()))}')
                        if family == 'wood' and member == 'planks':
                            wood_ns = hit['item'].split(':', 1)[0]
                        break
            order = value.get('required', spec['required'])
            value['members'] = {m: members[m] for m in order if m in members} | {
                m: members[m] for m in members if m not in order}
    return added


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--index', type=Path, default=INDEX)
    parser.add_argument('--manifest', type=Path, default=MANIFEST)
    parser.add_argument('--write', action='store_true')
    args = parser.parse_args()
    index = Index(args.index)
    if not index.items:
        print(f'no content index at {args.index} (tools/progression/index_pack.sh makes one)', file=sys.stderr)
        return 2
    data = json.loads(args.manifest.read_text())
    added = fill(data, index)
    print('\n'.join(added))
    print(f'{len(added)} members found')
    if args.write:
        args.manifest.write_text(json.dumps(data, indent=2) + '\n')
    return 0


if __name__ == '__main__':
    sys.exit(main())
