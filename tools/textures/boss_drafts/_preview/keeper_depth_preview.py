"""Painted review with per-pixel depth (the stock face-sort hides distant eyes).

Uses geo_preview's camera, box UV, light and nearest-neighbour face sampling.
The only rendering change is replacing average-face order by a depth test.
Neither preview renderer nor poses modify source geometry.
"""
import inspect
import json
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
P = Path(__file__).resolve().parent
sys.path.insert(0, str(P.parent.parent))
import geo_preview as gp
src = inspect.getsource(gp.render).replace('def render(', 'def render_depth(')
src = src.replace('    for _, o, s, t, (tx, ty, tw, th) in quads:', '''    depth = np.full((img.height, img.width), -np.inf)
    pixels = np.array(img)
    for _, o, s, t, (tx, ty, tw, th) in quads:''')
src = src.replace('        img.alpha_composite(warped, (bx0, by0))', '''        rows, cols = np.indices((by1 - by0, bx1 - bx0))
        positions = np.stack((cols + bx0 + 0.5 - p0[0],
                              rows + by0 + 0.5 - p0[1]), axis=-1)
        uv = positions @ inv.T
        face_depth = o[2] + uv[..., 0] * s[2] + uv[..., 1] * t[2]
        rgba = np.array(warped)
        zregion = depth[by0:by1, bx0:bx1]
        visible = (rgba[..., 3] > 0) & (face_depth > zregion)
        pixels[by0:by1, bx0:bx1][visible] = rgba[visible]
        zregion[visible] = face_depth[visible]''')
src = src.replace('    return img.convert("RGB")', '    return Image.fromarray(pixels).convert("RGB")')
ns = dict(vars(gp))
exec(src, ns)
render_depth = ns['render_depth']

def crop(im):
    yy, xx = np.nonzero(np.any(np.array(im) != (28,26,34), axis=2))
    return im.crop((int(xx.min()), int(yy.min()), int(xx.max())+1, int(yy.max())+1))

if __name__ == '__main__':
    name = sys.argv[1]
    geo = json.loads((P / f'{name}.geo.json').read_text())['minecraft:geometry'][0]
    geo['bones'] = [b for b in geo['bones'] if b['name'] != 'crucible_seam']
    tex = np.array(Image.open(P / f'{name}_skin.png').convert('RGBA'))
    glow = np.array(Image.open(P / f'{name}_skin_glowmask.png').convert('RGBA'))
    views = [render_depth(geo, tex, glow, yaw, 12, {}) for yaw in (135,180,225)]
    out = Image.new('RGB', (sum(i.width for i in views), max(i.height for i in views)), (28,26,34))
    x = 0
    for im in views:
        out.paste(im, (x,0)); x += im.width
    out.save(P / f'{name}_depth_angles.png')
    front = crop(render_depth(geo, tex, glow, 180, 12, {'root': {'rotation': [-22,0,0]}}))
    ref = Image.open(P.parent / 'foundry_keeper_raw.png').convert('RGB').crop((930,0,1250,650))
    pix = np.array(ref)
    yy, xx = np.nonzero(~((pix[:,:,0]>200)&(pix[:,:,1]<60)&(pix[:,:,2]>200)))
    ref = ref.crop((int(xx.min()),int(yy.min()),int(xx.max())+1,int(yy.max())+1))
    ref = ref.resize((round(ref.width*front.height/ref.height),front.height),Image.Resampling.LANCZOS)
    out = Image.new('RGB',(ref.width+front.width+64,front.height+76),(28,26,34))
    out.paste(ref,(16,60)); out.paste(front,(ref.width+48,60))
    d=ImageDraw.Draw(out)
    d.text((20,18),'APPROVED FRONT',fill='white')
    d.text((ref.width+54,18),'PAINTED GEOMETRY - DEPTH TESTED',fill='white')
    out.save(P / f'{name}_depth_front_comparison.png')
