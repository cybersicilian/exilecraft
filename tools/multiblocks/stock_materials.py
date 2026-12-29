"""Block materials. Each drawing uses indices into a seven-shade ramp, darkest first."""
import json
from pathlib import Path
import struct
import zlib


# Base, frame, grille, trim, joint, pipe, surface, inlay. Reserve saturated
# colour for the job. Broad steps stay legible at mip levels 1 and 2.
SHEETS = {
    'hearth': '514440 a46e44 564034 e3b877 78442d b17b54 c99763 563728',
    'mill': '32363f 875639 474b53 deb168 985432 b76b45 a2aca9 80beba',
    'foundry': '292e37 68747e 404753 e59b42 505864 99acb2 838f98 e87239',
    'star': '252539 e4dfcf 47475a d4ab65 867059 94a0ac b5b6ba 59bcba',
}


ART = json.loads(Path(__file__).with_name('material_patterns.json').read_text())


def ramp(colour):
    # Tint the shadow toward slate and the top-left glint toward warm ivory.
    # Leave headroom in the midtones for the working light and shader bloom.
    base = bytes.fromhex(colour)
    assert len(base) == 3
    steps = ((43, 0), (59, 0), (75, 0), (86, 0), (94, 3), (88, 15), (78, 30))
    return [bytes(min(255, (v*weight + glint*light)//100 + (dark*(100-weight))//100)
                  for v, dark, light in zip(base, (6, 10, 22), (255, 239, 203)))
            for weight, glint in steps]


def tile(pattern, shades):
    rows = ART['patterns'][pattern]
    assert len(rows) == 16 and all(len(row) == 16 for row in rows)
    assert len(shades) == 7 and all(len(rgb) == 3 for rgb in shades)
    pixels = bytearray()
    for row in rows:
        pixels.append(0)
        for index in row:
            pixels.extend(shades[int(index)])
    def chunk(kind, data):
        return struct.pack('>I',len(data)) + kind + data + struct.pack('>I',zlib.crc32(kind+data))
    return (bytes.fromhex('89504e470d0a1a0a') + chunk(b'IHDR',struct.pack('>IIBBBBB',16,16,8,2,0,0,0))
            + chunk(b'IDAT',zlib.compress(pixels,9)) + chunk(b'IEND',b''))



def enamel(colour, code, era):
    kind = ART['eras'].get(era, {}).get(code, ART['stock'][code])
    return tile(ART['overrides'].get(colour, kind), ramp(colour))


def facings(era):
    for name, spec in ART['facings'].get(era, {}).items():
        kind, colour = spec.split()
        yield name, tile(kind, ramp(colour))


def stock(era):
    return dict(zip('BFGTJPCA', SHEETS[era].split(), strict=True))


def swatch(code, colour):
    return 'stock_' + code.lower() + '_' + colour
