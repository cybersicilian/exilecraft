"""Generate the pinned Wayworks custom-layout manifest from structure_model.py --list.

Only explicit IDs in the manifest may bypass a registered layout. Review changes
to placement and gameplay constraints before replacing the reviewed manifest.
"""
import json
from pathlib import Path
import sys

ROOT=Path(__file__).resolve().parents[2]
MANIFEST=ROOT/'mods/exile-wilderness/src/main/resources/wayworks/custom_layouts.json'
POOLS={
    'mowziesmobs:monastery':dict(start_pool='mowziesmobs:monastery/start_pool',size=12,
                                project_start_to_heightmap='WORLD_SURFACE_WG'),
    'the_sift:sculkers_lair':dict(start_pool='the_sift:sculkers_lair/start',size=12,start_height={'absolute':-40}),
}
TERRAIN={'ae2','aether','alexscaves','iceandfire','spawn','tconstruct'}
SITE={'abridged','aquamirae','betterdungeons','fishofthieves','fossilslegacy','goety',
      'goetydelight','minecraft','mowziesmobs','paraglider','species','vampirism'}
KEEP=set('''type start_height start_pool project_start_to_heightmap start_jigsaw_name size
    use_expansion_hack use_bounding_box_hack max_distance_from_center rotation_fixed liquid_settings
    min_surface max_surface max_slope surface_offset summit_y sample_radius max_lift max_cut
    y_offset min_y max_y require_sea_level y_allowance terrain_height_radius_check
    allowed_terrain_height_range valid_biome_radius_check cannot_spawn_in_liquid land_search_direction
    burying_type door level kind search_chunks exit_pool terminal classic_start_pool
    rangeY island_biome fruit_chance is_beached'''.split())


def profiles(records):
    result={}
    for row in records:
        if row['provider']!='external' or row['type']=='minecraft:jigsaw':
            continue
        key=row['id']
        if key in result:
            raise ValueError('duplicate '+key)
        data={k:v for k,v in row['definition'].items() if k in KEEP}
        data.update(POOLS.get(key,{}))
        owner=row['type'].split(':')[0]
        if 'start_pool' in data:
            layout='wing' if 'door' in data else 'pool'
        elif owner=='twilightforest':
            layout='forest'
        elif owner in TERRAIN:
            layout='terrain'
        elif key.split(':')[0] in SITE:
            layout='site'
        else:
            raise ValueError('unclassified '+key)
        result[key]=dict(layout=layout,**data)
    return result


def render(records):
    return '{\n'+',\n'.join('  '+json.dumps(k)+': '+json.dumps(v,sort_keys=True,separators=(',',':'))
                            for k,v in sorted(profiles(records).items()))+'\n}\n'


if __name__=='__main__':
    with open(sys.argv[1]) as stream:
        output=render(map(json.loads,stream))
    if '--check' in sys.argv:
        if output!=MANIFEST.read_text():
            raise SystemExit('Wayworks manifest differs from the staged pack')
    else:
        print(output,end='')
