"""Browse by use and geometry. These groups never authorize recipe or inventory substitution."""
from pathlib import Path
from zipfile import ZipFile
import json
import hashlib
import re
import tomllib

from repo_paths import PACK_RUN

ROOT = Path(__file__).resolve().parents[2]


def models(slug, namespace):
    """Inspect the same pinned models on either installed side, ignoring block submodels."""
    pin = tomllib.loads((ROOT / 'pack/mods' / (slug + '.pw.toml')).read_text())
    expected = pin['download']
    for side in ('server', 'client'):
        jar = Path(PACK_RUN) / side / 'mods' / pin['filename']
        if not jar.is_file():
            continue
        with jar.open('rb') as f:
            if hashlib.file_digest(f, expected['hash-format']).hexdigest() != expected['hash']:
                continue
        prefix = f'assets/{namespace}/models/item/'
        with ZipFile(jar) as z:
            return {name[len(prefix):-5] for name in z.namelist()
                    if name.startswith(prefix) and name.endswith('.json') and '/' not in name[len(prefix):]}
    raise SystemExit(f'Need pinned {slug} in pack-run/server/mods or pack-run/client/mods')


def tag_items(path):
    for value in json.loads(path.read_text())['values']:
        item = value if isinstance(value, str) else value['id']
        if not item.startswith('#'):
            yield item if ':' in item else 'minecraft:' + item


def looks(folder):
    """Keep Chipped's material boundaries for large palettes. Do not fold loose raw materials."""
    for path in sorted(folder.parent.glob('*.json')):
        for item in tag_items(path):
            if path.stem.endswith(('_door', '_trapdoor')):
                yield item, 'opening/' + path.stem
            elif item.startswith(('chipped:', 'stoneworks:', 'mcwpaths:')):
                yield item, 'surface/' + path.stem
    for path in sorted(folder.glob('*.json')):
        name = path.stem
        for item in tag_items(path):
            if name.endswith('_window'):
                if item.endswith('_casing'):
                    yield item, 'opening/window_casing'
                elif 'four_window' in item:
                    yield item, 'opening/four_window'
                elif item.endswith('window2'):
                    yield item, 'opening/window2'
                else:
                    yield item, 'window'
            elif name.endswith(('_paving_stairs', '_paving_slab', '_path', '_paving')):
                yield item, 'surface/' + name
            elif name.endswith(('_fence', '_fence_gate', '_cabinet', '_shutter', '_railing')):
                yield item, 'building/' + name
            elif name in ('steel_catwalk', 'steel_sheet_metal', 'painted_sheet_metal', 'wallpaper', 'canvas_rug'):
                yield item, 'building/' + name


# Match a complete finish and a specific part. More specific shapes take precedence.
SHAPES = {
    ('macaws-roofs', 'mcwroofs'): (
        'upper_steep_roof', 'upper_lower_roof', 'lower_roof', 'steep_roof', 'attic_roof', 'top_roof',
        'roof_block', 'roof_slab', 'roof'),
    ('macaws-stairs', 'mcwstairs'): (
        'compact_stairs', 'loft_stairs', 'terrace_stairs', 'skyline_stairs', 'bulk_stairs', 'balcony', 'platform'),
    ('macaws-windows', 'mcwwindows'): (
        'blinds', 'curtain_rod', 'mosaic_glass_pane', 'mosaic_glass', 'pane_window', 'parapet', 'arrow_slit'),
    ('macaws-bridges', 'mcwbridges'): (
        'log_bridge_middle', 'rope_bridge_stair', 'log_bridge_stair', 'rail_bridge', 'bridge_pier', 'bridge_stair'),
    ('lets-do-hearth-timber', 'hearth_and_timber'): (
        'window_pane', 'beam', 'board', 'pillar', 'shingle_slab', 'shingle_stairs', 'shingles', 'support'),
    ('dusty-decorations', 'dustydecorations'): ('large_shelf', 'cushion_slab', 'cushion_stairs'),
    ('create-deco', 'createdeco'): (
        'catwalk_railing', 'catwalk_stairs', 'catwalk', 'mesh_fence', 'support_wedge', 'support', 'sheet_metal'),
    ('create-design-n-decor', 'dndecor'): (
        'catwalk', 'sheet_metal', 'floor', 'display_board', 'large_fan', 'boiler', 'frontlight',
        'large_metal_girder', 'dark_metal_block', 'dark_metal_plating', 'velvet_block'),
    ('bellsandwhistles', 'bellsandwhistles'): ('bogie_steps', 'door_step', 'grab_rails', 'pilot'),
    ('interiors', 'interiors'): ('floor_chair', 'chair', 'cushion'),
    ('create-train-parts', 'create_train_parts'): ('sliding_window',),
    ('create-framed', 'createframed'): (
        'stained_framed_glass_door', 'stained_framed_glass_trapdoor', 'stained_tiled_glass_pane',
        'stained_tiled_glass', 'cardboard_window_pane', 'cardboard_window'),
}


def finish_group(mod, part):
    if part.startswith(('base_', 'creative_')):
        return None
    if mod == 'createframed':
        match = re.fullmatch(r'(horizontal_|vertical_)?\w+_stained_framed_glass(_pane)?', part)
        if match:
            return 'glazing/' + (match[1] or '') + 'framed_glass' + (match[2] or '')
    if mod == 'mcwroofs' and part.startswith(('gutter_middle_', 'gutter_base_')):
        return 'mcwroofs/' + '_'.join(part.split('_')[:2])
    if mod == 'mcwbridges' and part.endswith('_bridge'):
        if part.startswith('rope_'):
            return 'mcwbridges/rope'
        if part.startswith('balustrade_'):
            return 'mcwbridges/balustrade'
        if not part.endswith('_rail_bridge'):
            return 'mcwbridges/deck'
    if mod == 'create_train_parts' and part.startswith(('train_step_', 'train_slide_')):
        return 'carriage/' + part.rsplit('_', 1)[0]
    if mod == 'dndecor':
        if part.endswith('_container'):
            return 'kinetics/item_vault'
        for job in ('large_industrial_cogwheel', 'industrial_cogwheel', 'large_cogwheel', 'cogwheel', 'flywheel'):
            if part.endswith('_' + job):
                return 'kinetics/' + job.replace('industrial_', '')
    return None


def gear_finishes():
    """Only pair finishes that share both a footprint and a shaft connection."""
    for slug, namespace, pairs in (
        ("gears-n-kinetics", "gnkinetics", (
            ("tiny_cogwheel", "tiny_brass_gear"),
            ("shaftless_tiny_cogwheel", "shaftless_tiny_brass_gear"),
            ("shaftless_cogwheel", "shaftless_brass_gear"),
            ("shaftless_large_cogwheel", "shaftless_large_brass_gear"),
            ("hollow_cogwheel", "hollow_brass_gear"),
            ("hollow_large_cogwheel", "hollow_large_brass_gear"),
            ("cogstone", "industrial_gear"),
            ("shaftless_cogstone", "shaftless_industrial_gear"),
        )),
        ("create-bits-n-bobs", "bits_n_bobs", (
            ("andesite_encased_flanged_cogwheel", "brass_encased_flanged_cogwheel"),
            ("andesite_encased_large_flanged_cogwheel", "brass_encased_large_flanged_cogwheel"),
        )),
    ):
        available = models(slug, namespace)
        for base, finish in pairs:
            for part in (base, finish):
                if part not in available:
                    raise ValueError(f"Missing gear model {namespace}:{part}")
                yield f"{namespace}:{part}", "kinetics/" + base


def parts():
    yield from gear_finishes()
    for (slug, mod), shapes in SHAPES.items():
        for part in sorted(models(slug, mod)):
            if part.startswith(('base_', 'creative_')):
                continue
            job = finish_group(mod, part)
            if not job:
                shape = next((s for s in shapes if part.endswith('_' + s)), None)
                if shape:
                    job = mod + '/' + shape
            if job:
                yield mod + ':' + part, job
    for part in sorted(models('create', 'create')):
        if part.endswith('_seat'):
            yield 'create:' + part, 'carriage/seat'
        elif part.endswith('_valve_handle'):
            yield 'create:' + part, 'kinetics/valve_handle'
        elif part in ('framed_glass', 'horizontal_framed_glass', 'vertical_framed_glass',
                      'framed_glass_pane', 'horizontal_framed_glass_pane', 'vertical_framed_glass_pane'):
            yield 'create:' + part, 'glazing/' + part
    yield 'create_connected:fluid_vessel', 'kinetics/fluid_tank'
