"""Generate the Surveyor's small, grid-fitted Bedrock rig and palette skin."""
import json
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[3] / 'mods/exile-frontier/src/main/resources/assets/exile_frontier'

def cube(origin, size, material, rotation=None, pivot=None):
    # Per-face UVs sample a palette swatch; each material occupies a separate texel.
    uv = {face: {'uv': [material, 0], 'uv_size': [1, 1]} for face in
          ('north', 'south', 'east', 'west', 'up', 'down')}
    result = {'origin': origin, 'size': size, 'uv': uv}
    if rotation is not None:
        result.update(rotation=rotation, pivot=pivot)
    return result

def bone(name, cubes, parent='root', pivot=(0, 0, 0)):
    return {'name': name, 'parent': parent, 'pivot': list(pivot), 'cubes': cubes}

bones = [{'name': 'root', 'pivot': [0, 0, 0]},
    bone('hull', [cube([-7, 4, -6], [14, 5, 12], 0), cube([-5, 2, -4], [10, 2, 8], 1),
                  cube([-9, 5, -4], [2, 2, 8], 1), cube([7, 5, -4], [2, 2, 8], 1),
                  cube([-6, 9, -5], [12, 1, 10], 2), cube([-2, 1, -2], [4, 1, 4], 3)]),
    bone('dish', [cube([-4, 10, 2], [8, 1, 7], 1, [-35, 0, 0], [0, 10, 2]),
                  cube([-3, 10.8, 2.5], [6, 0.5, 5], 3, [-35, 0, 0], [0, 10, 2])]),
    bone('mast', [cube([-0.5, 10, -3], [1, 10, 1], 2), cube([-2, 16, -3], [4, 0.5, 1], 2),
                  cube([-1, 20, -3.5], [2, 1, 2], 3)]),
    bone('mast_broken', [cube([-0.5, 10, -3], [1, 2, 1], 2),
                         cube([0, 11.5, -3], [1, 3, 1], 2, [0, 0, 55], [0, 11.5, -3])]),
    bone('lamp', [cube([-2, 9.5, -6], [4, 3, 2], 4)]),
    bone('rails', [cube([-7, 4, -6.5], [14, 1, 0.5], 2), cube([-7, 4, 6], [14, 1, 0.5], 2),
                   cube([-8, 5, -1], [1, 1, 2], 3), cube([7, 5, -1], [1, 1, 2], 3)])]
geo = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {
    'identifier': 'geometry.exile_frontier.surveyor', 'texture_width': 16, 'texture_height': 16,
    'visible_bounds_width': 3, 'visible_bounds_height': 3, 'visible_bounds_offset': [0, 0.8, 0]}, 'bones': bones}]}
anim = {'format_version': '1.8.0', 'animations': {'animation.surveyor.hover': {'loop': True,
    'animation_length': 2, 'bones': {'root': {'position': {'0': [0, 0, 0], '0.5': [0, 0.4, 0],
    '1': [0, 0, 0], '1.5': [0, -0.4, 0], '2': [0, 0, 0]}}}}}}
for path, data in [('geo/entity/surveyor.geo.json', geo), ('animations/entity/surveyor.animation.json', anim)]:
    dest = ROOT / path
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps(data, indent=2) + '\n')
texture = ROOT / 'textures/entity/surveyor.png'
texture.parent.mkdir(parents=True, exist_ok=True)
image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
for x, colour in enumerate([(75, 135, 121, 255), (42, 86, 82, 255), (155, 112, 59, 255),
                            (196, 174, 116, 255), (120, 72, 31, 255)]):
    image.putpixel((x, 0), colour)
image.save(texture)
glow = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
glow.putpixel((4, 0), (255, 184, 66, 255))
glow.save(texture.with_name('surveyor_glowmask.png'))
