"""True front painted geometry alongside the sheet's front figure."""
import json
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
P = Path(__file__).resolve().parent
sys.path.insert(0, str(P.parent.parent))
from geo_preview import render
name = sys.argv[1]
geo = json.loads((P / f'{name}.geo.json').read_text())['minecraft:geometry'][0]
geo['bones'] = [b for b in geo['bones'] if b['name'] != 'crucible_seam']
tex = np.array(Image.open(P / f'{name}_skin.png').convert('RGBA'))
glow = np.array(Image.open(P / f'{name}_skin_glowmask.png').convert('RGBA'))
# Cancel the standard preview camera's 22-degree pitch via a preview-only pose.
front = render(geo, tex, glow, 180, 12, {'root': {'rotation': [-22, 0, 0]}})
front.save(P / f'{name}_front.png')
ref = Image.open(P.parent / 'foundry_keeper_raw.png').convert('RGB').crop((930, 0, 1250, 650))
def crop_figure(im, mask):
    ys, xs = np.nonzero(mask)
    return im.crop((int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1))
pixels = np.array(ref)
ref = crop_figure(ref, ~((pixels[:,:,0] > 200) & (pixels[:,:,1] < 60) & (pixels[:,:,2] > 200)))
front = crop_figure(front, np.any(np.array(front) != (28,26,34), axis=2))
ref = ref.resize((round(ref.width * front.height / ref.height), front.height), Image.Resampling.LANCZOS)
out = Image.new('RGB', (ref.width + front.width + 64, max(ref.height, front.height) + 76), (28,26,34))
out.paste(ref, (16, 60))
out.paste(front, (ref.width + 48, 60))
d = ImageDraw.Draw(out)
d.text((20, 18), 'APPROVED FRONT', fill='white')
d.text((ref.width + 54, 18), 'PAINTED GEOMETRY - TRUE FRONT', fill='white')
out.save(P / f'{name}_front_comparison.png')
