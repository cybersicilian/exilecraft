"""Low relief casings in sixteenths. One animated instrument per style, shared across all instances."""
import math
import struct
import zlib

# casing, edge, instrument hue, finishing materials at increasing tech levels
STYLES = {
    'timber': ('hearth/plank_deck', 'hearth/pegged_corner', 'f2c877'),
    'drive': ('foundry/cast_iron_panel', 'foundry/bolted_flange', 'f6b656'),
    'coil': ('foundry/steel_plate', 'foundry/contact_comb', '5fdded'),
    'pipe': ('foundry/steel_plate', 'mill/copper_pipe', '75baf5'),
    'heat': ('foundry/cast_iron_panel', 'foundry/steel_grille', 'ff803c'),
    'lens': ('star/dark_ceramic', 'star/gilt_corner', '74e7ce'),
    'ritual': ('star/dark_ceramic', 'star/gilt_conduit', 'd88bf8'),
}


def meter(style):
    # A mechanical index, climbing liquid, firebed, sweep or breathing sigil. No per-block ticker.
    tint = bytes.fromhex(STYLES[style][2])
    data = bytearray()
    for step in range(16):
        angle = math.tau * step / 16
        for y in range(16):
            data.append(0)
            for x in range(16):
                u, v = x - 7.5, 7.5 - y
                radius = math.hypot(u, v)
                phase = math.atan2(v, u)
                value = 0
                if style in ('drive', 'timber'):
                    if 3 <= radius < 5.5 or radius < 2:
                        value = .85
                    if 5 <= radius < 7 and math.cos(6*phase + angle) > .15:
                        value = .75
                elif style == 'pipe':
                    if abs(u) < 4 and -6 < v < 1 + 3*math.sin(angle):
                        value = .55 if (x+y) % 7 else .9
                    if u == 5.5 and y % 3 == 1:
                        value = .9
                elif style == 'heat':
                    if x % 3 and -5 < v < 4 + 1.8*math.sin(angle + x):
                        value = .82 - v/20
                elif style == 'coil':
                    if y % 4 in (1, 2) and abs(u) < 6:
                        value = .6 + .36*math.cos(angle - x/3 - y/4)
                elif style == 'lens':
                    if 5 < radius < 6.5 or radius < 2.5:
                        value = .84
                    elif radius < 5:
                        value = .22 + .65*max(0, math.cos(angle + phase))**5
                elif abs(abs(u)+abs(v)-5) < 1 or min(abs(u),abs(v)) == .5 and radius < 3:
                    value = .75 + .25*math.cos(angle)
                data.extend(bytes(min(255, round(c*value)) for c in tint) if value else b'\x20\x21\x2a')

    def chunk(kind, body):
        return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', zlib.crc32(kind+body))
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>2I5B',16,256,8,2,0,0,0))
            + chunk(b'IDAT', zlib.compress(data,9)) + chunk(b'IEND', b''))


def model(style):
    parts = []

    def box(x,y,z,w,h,d,tile, dial=False):
        faces = {}
        for face in ('up','down','north','south','east','west'):
            display = dial and face in ('north','south','east','west')
            faces[face] = {'texture':'#meter' if display else '#'+tile}
            if display:
                faces[face]['uv'] = [0,0,16,16]
        parts.append({'from':[x,y,z], 'to':[w,h,d], 'faces':faces})

    box(0,0,0,16,2,16,'shell')
    box(0,14,0,16,16,16,'shell')
    box(2,2,2,14,14,14,'shell')
    if style in ('coil','heat'):
        for y in (2, 4, 11, 13):
            box(0,y,0,16,y+1,16,'rim')
        box(1,5,1,15,11,15,'rim',True)
    elif style in ('lens','ritual'):
        for y in (2,12):
            box(1,y,1,15,y+2,15,'rim')
        box(1.5,4,1.5,14.5,12,14.5,'rim',True)
        if style == 'ritual':
            for x in (0,14):
                for z in (0,14):
                    box(x,2,z,x+2,14,z+2,'rim')
    else:
        width = 3 if style == 'timber' else 2
        for x in (0,16-width):
            for z in (0,16-width):
                box(x,2,z,x+width,14,z+width,'rim')
        if style == 'pipe':
            for y in (2,12):
                box(1.5,y,1.5,14.5,y+2,14.5,'rim')
        box(1,4,1,15,12,15,'rim',True)
    return {'parent':'minecraft:block/block','elements':parts}
