#!/usr/bin/env python3
"""Draw the lapidary wheel's wooden bench and cast-iron working parts."""
import argparse
import io
import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'mods/exile-tinkers/src/main/resources/assets/exile_tinkers/textures/block'
RAMPS = json.loads((ROOT / 'tools/textures/palette.json').read_text())['ramps']

def ramp(name):
    return ['#' + c for c in RAMPS[name]]

def textures():
    wood, iron = ramp('wood'), ramp('iron')
    bench = Image.new('RGB', (16, 16), wood[3]); d = ImageDraw.Draw(bench)
    for y in (0, 5, 10, 15):
        d.line((0, y, 15, y), fill=wood[1]);
        if y < 15: d.line((0, y + 1, 15, y + 1), fill=wood[5])
    for x, y, length in ((2,2,5),(10,3,4),(5,7,7),(0,8,3),(9,12,6),(2,13,5)):
        d.line((x,y,x+length,y), fill=wood[4])
    for x,y in ((7,0),(12,5),(4,10)):
        d.line((x,y+1,x,y+4), fill=wood[2])
    leg = Image.new('RGB', (16,16), wood[3]); d = ImageDraw.Draw(leg)
    for x in (0, 8):
        d.line((x,0,x,15), fill=wood[1]); d.line((x+1,0,x+1,15), fill=wood[5])
    for x,y,n in ((3,1,6),(5,8,6),(11,3,7),(14,0,5),(12,12,3)):
        d.line((x,y,x,y+n), fill=wood[4])
    lap = Image.new('RGB', (16,16), iron[1]); d = ImageDraw.Draw(lap)
    d.ellipse((1,1,14,14), fill=iron[2], outline=iron[0])
    d.arc((2,2,13,13), 190, 320, fill=iron[4]); d.arc((2,2,13,13), 10, 165, fill=iron[1])
    d.arc((4,4,11,11), 185, 315, fill=iron[3]); d.arc((4,4,11,11), 5, 165, fill=iron[1])
    d.rectangle((7,7,8,8), fill=iron[0]); d.point((7,7), fill=iron[4])
    frame = Image.new('RGB', (16,16), iron[2]); d = ImageDraw.Draw(frame)
    d.line((0,0,15,0), fill=iron[4]); d.line((0,0,0,15), fill=iron[3]); d.line((0,15,15,15), fill=iron[0])
    for x,y in ((3,3),(11,5),(6,10),(13,13)):
        d.line((x,y,x+1,y), fill=iron[3])
    return {'bench': bench, 'leg': leg, 'lap': lap, 'frame': frame}

def main():
    parser = argparse.ArgumentParser(); parser.add_argument('--check', action='store_true'); args = parser.parse_args()
    stale = []
    for name, image in textures().items():
        path = OUT / f'lapidary_wheel_{name}.png'
        data = io.BytesIO(); image.save(data, format='PNG'); content = data.getvalue()
        if args.check:
            if not path.exists() or path.read_bytes() != content: stale.append(str(path))
        else: path.write_bytes(content)
    if stale: raise SystemExit('Stale textures: ' + ', '.join(stale))
    print('Lapidary textures checked' if args.check else 'Lapidary textures written')

if __name__ == '__main__': main()
