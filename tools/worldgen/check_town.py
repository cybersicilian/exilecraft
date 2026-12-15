"""Audit a saved structure at its start chunk. Pass WORLD X Z, where X and Z are
block coordinates from Lens's @structure log. The region must be saved first.
Print actual paired doors and beds, furniture, framed materials, storage and finds.
A missing chunk makes results provisional. This cannot detect every missing doorway.
"""
import argparse
from collections import Counter
import json
from pathlib import Path
import sys
import struct
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'structures'))
from templates import read_nbt

DIRECTIONS = dict(north=(0,-1), south=(0,1), east=(1,0), west=(-1,0))


def region(world, x, z):
    return world / 'region' / f'r.{x >> 5}.{z >> 5}.mca'


def read_chunks(world, wanted, *, starts_only=False):
    for x,z in sorted(wanted):
        path = region(world,x,z)
        if not path.is_file():
            continue
        with path.open('rb') as f:
            f.seek(4*((x & 31) + (z & 31)*32))
            offset = int.from_bytes(f.read(3), 'big')
            if not offset:
                continue
            f.seek(offset*4096)
            size,method = struct.unpack('>IB', f.read(5))
            body = f.read(size-1)
            if method in (1,2):
                body = zlib.decompress(body, 16+zlib.MAX_WBITS if method==1 else zlib.MAX_WBITS)
            elif method != 3:
                raise ValueError(f'Unsupported compression {method} in {path}')
            if starts_only and b'Children' not in body:
                continue
            c = read_nbt(body)
            if (c['xPos'],c['zPos']) != (x,z):
                raise ValueError(f'Invalid chunk index in {path}')
            yield (x,z),c


def at(section, x, y, z):
    states = section.get('block_states') or {}
    palette = states.get('palette', [])
    if not palette:
        return {}
    if len(palette) == 1:
        return palette[0]
    bits = max(4, (len(palette)-1).bit_length())
    word, index = divmod((x & 15) + ((z & 15)<<4) + ((y & 15)<<8), 64//bits)
    return palette[(states['data'][word] >> (bits*index)) & ((1<<bits)-1)]


def inspect(world, start):
    pieces = start['Children']
    boxes = [p['BB'] for p in pieces]
    shifts = [h for p in pieces for h in p.get('Terraces', [])] or [0]
    wanted = {(x,z) for a,b,c,d,e,f in boxes for x in range(a>>4,(d>>4)+1)
              for z in range(c>>4,(f>>4)+1)}
    blocks, materials = Counter(), Counter()
    halves = {}
    seen = set()

    def inside(x,y,z):
        return any(a<=x<=d and c<=z<=f and b+min(shifts)<=y<=e+max(shifts)
                   for a,b,c,d,e,f in boxes)

    for key, chunk in read_chunks(world,wanted):
        if chunk['Status'] != 'minecraft:full':
            continue
        seen.add(key)
        for be in chunk.get('block_entities', []):
            if not inside(be['x'],be['y'],be['z']):
                continue
            if be.get('id','').startswith('framedblocks:'):
                materials[be.get('camo',{}).get('state',{}).get('Name','uncamouflaged')]+=1
        for s in chunk.get('sections', []):
            def relevant(name):
                return name.endswith(('_door','_bed',':chest',':barrel','_chest')) or name.startswith(
                    ('framedblocks:','handcrafted:','mcwfurnitures:','furniture:','another_furniture:','exile_core:find'))
            if not any(relevant(p['Name']) for p in s.get('block_states',{}).get('palette',[])):
                continue
            for i in range(4096):
                x,y,z = key[0]*16+(i&15), s['Y']*16+(i>>8), key[1]*16+((i>>4)&15)
                p = at(s,x,y,z)
                name = p['Name']
                if not relevant(name) or not inside(x,y,z):
                    continue
                blocks[name]+=1
                if name.endswith(('_door','_bed')):
                    props = p.get('Properties',{})
                    part = props.get('half',props.get('part'))
                    if part in ('lower','upper','head','foot'):
                        halves[x,y,z] = (name,part,props.get('facing'))

    pairs = Counter()
    broken = []
    for (x,y,z),(name,part,facing) in halves.items():
        dx,dz = DIRECTIONS[facing]
        partner = {'lower':(x,y+1,z),'upper':(x,y-1,z),'foot':(x+dx,y,z+dz),'head':(x-dx,y,z-dz)}[part]
        other = {'lower':'upper','upper':'lower','foot':'head','head':'foot'}[part]
        if halves.get(partner) != (name,other,facing):
            broken.append([x,y,z,name,part])
        elif part in ('lower','foot'):
            pairs['doors' if part=='lower' else 'beds']+=1
    return dict(id=start['id'], chunks=len(seen), missing=sorted(wanted-seen),
                shifts=shifts, pairs=pairs, broken=broken, blocks=blocks, materials=materials)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('world',type=Path)
    parser.add_argument('x',type=int)
    parser.add_argument('z',type=int)
    args = parser.parse_args()
    found = False
    for _,chunk in read_chunks(args.world,{(args.x>>4,args.z>>4)}):
        for v in chunk.get('structures',{}).get('starts',{}).values():
            if v.get('Children'):
                print(json.dumps(inspect(args.world,v),sort_keys=True))
                found = True
    if not found:
        parser.error('No saved start at these coordinates')
