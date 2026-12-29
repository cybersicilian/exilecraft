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


DIALS = {
    'hive': 'ffd253',
    'wind': 'ffde99',
    'frost': '90edff',
    'storm': 'dfabff',
    'bloom': '9edf74',
    'eclipse': 'ffac60',
    'orbit': '7febf4',
    'crown': 'ffde66',
    'bus': 'a4e6bc',
    'piston': 'fabe71',
    'shard': 'c890fc',
    'blood': 'ff5b65',
}


def meter(style):
    # A mechanical index, climbing liquid, firebed, sweep or breathing sigil. No per-block ticker.
    tint = bytes.fromhex(DIALS[style] if style in DIALS else STYLES[style][2])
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
                if style == 'hive':
                    for i,(cx,cy) in enumerate([(-3,2),(3,2),(0,-3)]):
                        dx,dy=abs(u-cx),abs(v-cy)
                        edge=max(dx,.5*dx+dy)
                        if 1.5 <= edge < 2.9:
                            value=.96
                        elif edge < 1.5:
                            value=.5+.4*math.sin(angle+i*2)
                elif style == 'wind':
                    if radius < 1.8:
                        value=1
                    elif radius < 7 and math.cos(4*phase + angle + radius*.35) > .1:
                        value=.63+.052*radius
                elif style == 'frost':
                    if radius < 6.9 and (abs(math.sin(3*phase))*radius < 1.55 or
                                         (3 < radius < 5 and math.cos(6*phase) > -.2)):
                        value=.68+.30*math.sin(angle-radius/2)
                elif style == 'storm':
                    if (abs(u-2+.65*v) < 1.6 and v>=0 or abs(u+2+.65*v) < 1.6 and v<=0 or
                            abs(v)<1 and abs(u)<4) and abs(v)<7:
                        value=.44+.56*max(0,math.cos(angle+v/3))
                elif style == 'bloom':
                    if radius < 1.7 or (2 <= radius < 4.5+1.7*math.cos(5*phase)+.55*math.sin(angle)):
                        value=.72+.23*math.sin(angle+radius)
                elif style == 'eclipse':
                    if 4 < radius < 5.6:
                        value=.6+.4*math.cos(angle+phase)
                    if abs(v-u/3)<.9 and abs(u)<7 and (radius>4 or u>0):
                        value=.97
                elif style == 'orbit':
                    if radius<2 or (abs(radius-5)<.6 and abs(u)<4):
                        value=.68
                    if (u-5*math.cos(angle))**2+(v-5*math.sin(angle))**2<3:
                        value=1
                elif style == 'crown':
                    if abs(u)<6 and (-5<v<-3 or -2<v<1 or
                            1<=v<5 and (abs(u)>4 or abs(u)<1)):
                        value=.71+.28*math.sin(angle+u*.45)
                elif style == 'bus':
                    if x%4 in (1,2) and y%4 in (1,2):
                        value=.2+.74*max(0,math.cos(angle+(x//4)*1.5+(y//4)*2))
                elif style == 'piston':
                    if abs(v)<6 and (abs(u)>5 or abs(v-2*math.sin(angle))<1.25
                                      or abs(u)<1 and v<2*math.sin(angle)):
                        value=.9
                elif style == 'shard':
                    if abs(u)+abs(v)*.65<4.4:
                        value=.4+.4*(u>0)+.17*math.sin(angle+v)
                elif style == 'blood':
                    if abs(u)<min(4.5-v*.65,4.1) and u*u+(min(0,v+1))**2<19:
                        value=.6+.36*math.sin(angle+v*.5)
                elif style in ('drive', 'timber'):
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
            faces[face] = {'texture':'#'+tile}
        if dial:
            # Give the instrument the same number of pixels vertically and horizontally.
            # A single broad face would stretch the window, especially on the six-high coils.
            low,high = 8-(h-y)/2,8+(h-y)/2
            for side in ('north','south','west','east'):
                a,b,c,e = low,z-.05,high,z
                if side=='south':
                    b,e=d,d+.05
                elif side=='west':
                    a,b,c,e=x-.05,low,x,high
                elif side=='east':
                    a,b,c,e=w,low,w+.05,high
                parts.append({'from':[a,y,b], 'to':[c,h,e],
                              'faces':{side:{'texture':'#meter','uv':[0,0,16,16]}}})
        parts.append({'from':[x,y,z], 'to':[w,h,d], 'faces':faces})

    box(0,0,0,16,2,16,'shell')
    parts[-1]['faces']['down'] = {'texture':'#plate'}
    box(0,14,0,16,16,16,'shell')
    parts[-1]['faces']['up'] = {'texture':'#plate'}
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
