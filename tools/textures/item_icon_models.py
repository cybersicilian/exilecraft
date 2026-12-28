#!/usr/bin/env python3
"""Resolve item model lookups and override the four elemental crop pairs on 1.21.1.

python3 tools/textures/item_icon_models.py [--check] [--jar mods/exile-core/dist/exile_core.jar]
The pack's crop registry drives the custom models. The remaining mappings bridge
specific missing names in the pinned mods. Recheck these on dependency upgrades.
"""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / 'mods/exile-core/src/main/resources'
CROPS = 'data/exile_core/exile/mystical_crops.json'


ELEMENTS = ('air', 'earth', 'water', 'fire')


def models(crops):
    ma = 'mysticalagriculture'
    for name in [c['name'] for c in crops] + list(ELEMENTS):
        for kind in ('seeds', 'essence'):
            item = f'{name}_{kind}'
            yield f'{ma}/models/item/{item}.json', {
                'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{ma}:item/{kind}/{item}'}}
    for crop in crops:
        name, look = crop['name'], crop['look']
        # CropTextures.GEM_CROP_TEXTURES uses the rock flower, not a gem flower.
        flower = 'rock' if look == 'gem' else look
        stages = [f'mystical_resource_crop_{i}' for i in range(7)] + [f'flower_{flower}_resource']
        yield f'{ma}/blockstates/{name}_crop.json', {
            'variants': {f'age={i}': {'model': f'{ma}:block/{stage}'} for i, stage in enumerate(stages)}}

    # Vertical and post brackets have their own block models but no inventory models.
    wires = 'pantographsandwires'
    for kind, target in [('vertical', 'cantilever_bracket_vertical/'),
                         ('at_post', 'cantilever_bracket/base_at_post_')]:
        for finish in ('normal', 'exposed', 'weathered', 'oxidized', 'galvanized'):
            for prefix in ('', 'waxed_') if finish != 'galvanized' else ('',):
                suffix = '' if finish == 'normal' else '_' + finish
                item = f'{prefix}cantilever_bracket_{kind}{suffix}'
                yield f'{wires}/models/item/{item}.json', {'parent': f'{wires}:block/{target}{finish}'}

    # These item parents request a second serving that Display Delight omits.
    # Its first-serving models are empty geometry intended for a block renderer.
    dishes = {
        'md_plated_improvised_barbecue_stick': 'minersdelight:item/improvised_barbecue_stick',
        'md_plated_insect_wrap': 'minersdelight:item/insect_wrap',
        'md_plated_tentacles_on_a_stick': 'minersdelight:item/tentacles_on_a_stick',
        # Nether's Delight isn't in the pack. Its optional plates still bake.
        'mnd_plated_burnt_roll': 'minecraft:item/bread',
        'mnd_plated_deviled_egg': 'minecraft:item/egg',
    }
    for dish, food in dishes.items():
        yield f'displaydelight/models/block/{dish}_2.json', {
            'parent': 'minecraft:item/generated',
            'textures': {'layer0': 'displaydelight:item/food_plate', 'layer1': food}}

    yield 'irons_spellbooks/models/item/template_open_spell_book_model.json', {
        'parent': 'irons_spellbooks:item/template_spell_book_model_open',
        'textures': {'book': 'irons_spellbooks:item/spell_book_models/chronicle', 'particle': '#book'}}

    # Extra model lookups use the root, whereas the vanilla dial frames live under item/.
    for frame in range(32):
        key = 'compass' if frame == 16 else f'compass_{frame:02}'
        yield f'minecraft/models/{key}.json', {'parent': f'minecraft:item/{key}'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--jar', type=Path, help='also verify a packaged Core without writing')
    args = parser.parse_args()
    crops = json.loads((RES / CROPS).read_bytes())['crops']
    # MA already supplies the four elemental models. Override them above the mod jars.
    overrides = {f'mysticalagriculture/models/item/{n}_{kind}.json'
                 for n in ELEMENTS for kind in ('seeds', 'essence')}
    expected = {('resourcepacks/mod_look/' if path in overrides else '') + 'assets/' + path: obj
                for path, obj in models(crops)}
    if len(expected) != 3 * len(crops) + 56 + 2 * len(ELEMENTS):
        raise SystemExit('Duplicate crop or incomplete icon mapping')
    if args.jar:
        with ZipFile(args.jar) as z:
            for path, obj in {**expected, CROPS: json.loads((RES / CROPS).read_bytes())}.items():
                if path not in z.NameToInfo or json.loads(z.read(path)) != obj:
                    raise SystemExit(f'{args.jar}: missing or stale {path}')
    for path, obj in expected.items():
        target = RES / path
        data = json.dumps(obj, indent=2) + '\n'
        if args.check or args.jar:
            if not target.is_file() or target.read_text() != data:
                raise SystemExit(f'{path}: missing or stale')
        elif not target.exists() or target.read_text() != data:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(data)
    print(f'{len(expected)} resources, including {len(crops) + len(ELEMENTS)} crop families')


if __name__ == '__main__':
    main()
