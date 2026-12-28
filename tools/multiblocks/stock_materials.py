"""Original low contrast stock for structural members. Keep instruments and working faces separate."""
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


def enamel(colour, code):
    """Generate a continuous swatch. No fake bevels at block boundaries."""
    rgb = bytes.fromhex(colour)
    assert len(rgb) == 3
    pixels = bytearray()
    for y in range(16):
        pixels.append(0)
        for x in range(16):
            if code == 'L':
                # Incandescent facets, with one long highlight.
                tone = (0, 6, 2, 0)[((x // 4) + y // 3) % 4]
            elif code in 'TPJ':
                tone = (0, 2, 8, 4, 1, -3, -5, -2)[y // 2]
            elif code == 'F':
                tone = (0, 0, 3, 4, 1, 0, -3, -2)[x // 2]
            else:
                tone = (0, 1, 2, 1, 0, -2, -3, -1)[y // 2]
                if (x, y) in ((3, 5), (4, 5), (5, 5), (12, 11), (13, 11)):
                    tone += 3
            pixels.extend(max(0, min(255, c + tone)) for c in rgb)
    def chunk(kind, data):
        return struct.pack('>I',len(data)) + kind + data + struct.pack('>I',zlib.crc32(kind+data))
    return (bytes.fromhex('89504e470d0a1a0a') + chunk(b'IHDR',struct.pack('>IIBBBBB',16,16,8,2,0,0,0))
            + chunk(b'IDAT',zlib.compress(pixels,9)) + chunk(b'IEND',b''))



def stock(era):
    return dict(zip('BFGTJPCA', SHEETS[era].split(), strict=True))


def swatch(code, colour):
    return 'stock_' + code.lower() + '_' + colour
