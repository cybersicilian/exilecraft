"""A public atlas made only from player evidence. No sweep of generated regions."""
from collections import OrderedDict
from hashlib import blake2s
import json
import math
import os
import tempfile
from pathlib import Path
import struct
import zlib

OVERWORLD = 'minecraft:overworld'
MAX_TILES = 4096
MAX_SHEETS = 48


def overworld(body):
    return body.get('Dimension') == OVERWORLD and body.get('playerGameType',3) in (0,1,2)


def point(entry):
    if (not isinstance(entry,dict) or entry.get('charted') or entry.get('dim',OVERWORLD)!=OVERWORLD
            or any(type(entry.get(k)) is not int or abs(entry[k])>30000000 for k in ('x','z'))):
        return None
    return entry['x'],entry['z']


def sheet_refs(obj):
    # Only actual sheets bound into a character's atlas. A map file alone might be a treasure map.
    if isinstance(obj,dict):
        component=obj.get('exile_wilderness:atlas')
        if isinstance(component,dict):
            for sheet in component.get('maps',[]):
                if (isinstance(sheet,dict) and sheet.get('dimension')==OVERWORLD
                        and type(sheet.get('scale')) is int
                        and type(sheet.get('id')) is int and sheet['id']>=0 and point(sheet)):
                    yield (sheet['id'],sheet['x'],sheet['z'],sheet.get('scale'))
        for value in obj.values():
            if isinstance(value,(list,dict)):
                yield from sheet_refs(value)
    elif isinstance(obj,list):
        for value in obj:
            if isinstance(value,dict):
                yield from sheet_refs(value)


def sheet_tile(reference, data):
    # Mirror PlaceMaps.explored. Never fill in holes, derive border pixels, or forward decorations.
    _,x,z,scale=reference
    if (type(scale) is not int or scale not in range(5) or data.get('dimension')!=OVERWORLD
            or data.get('locked') or data.get('unlimitedTracking')
            or (data.get('xCenter'),data.get('zCenter'),data.get('scale'))!=(x,z,scale)):
        return None
    colors=data.get('colors')
    if not isinstance(colors,bytes) or len(colors)!=16384:
        return None
    # Reduce the in-game inks to the same terrain palette as visited chunks.
    palette={1:1,2:3,5:2,6:6,7:2,8:7,9:5,10:4,11:5,12:8,13:2,18:2,25:4,27:9,28:7,29:7,
             32:3,33:2,34:8,35:8,36:3,37:3,48:4,49:2,50:4,59:3,60:5}
    pixels=''.join(chr(65+4*palette.get(c>>2,5)+(c&3)) if c>>2 else '.' for c in colors)
    if not pixels.strip('.'):
        return None
    step=1<<scale
    return [x-64*step,z-64*step,step,pixels]


# Keep only rendered pixels. Hash the sector payload, not a region's mtime, as
# neighboring chunks can change independently during a save.
_rendered=OrderedDict()


def read_chunk(world,cx,cz,decode):
    # Same Anvil format as tools/worldgen/world_blocks.py, but read only the selected sector range.
    path=world/'region'/f'r.{cx>>5}.{cz>>5}.mca'
    if path.is_symlink() or not path.is_file():
        return None
    with path.open('rb') as f:
        f.seek(4*((cx&31)+32*(cz&31)))
        loc=int.from_bytes(f.read(4),'big')
        if loc>>8 < 2 or not loc&255:
            return None
        f.seek((loc>>8)*4096)
        length,kind=struct.unpack('>IB',f.read(5))
        if not 1<length<=4096*(loc&255)-4 or kind not in (1,2,3):
            return None
        raw=f.read(length-1)
        if len(raw)!=length-1:
            return None
    key=cx,cz,kind,blake2s(raw).digest()
    if key in _rendered:
        _rendered.move_to_end(key)
        return _rendered[key]
    if kind!=3:
        stream=zlib.decompressobj(31 if kind==1 else 15)
        raw=stream.decompress(raw,8<<20)
        if not stream.eof:
            return None
    chunk=decode(raw)
    if ((chunk.get('xPos'),chunk.get('zPos'))!=(cx,cz)
            or chunk.get('Status') not in ('minecraft:full','full')):
        return None
    pixels=surface(chunk)
    _rendered[key]=pixels
    if len(_rendered)>MAX_TILES:
        _rendered.popitem(last=False)
    return pixels


def material(name):
    block=name.split(':')[-1]
    if block in ('air','cave_air','void_air','light','barrier','structure_void'): return 0
    if block in ('water','bubble_column','kelp','seagrass'): return 8
    if 'lava' in block or 'magma' in block: return 9
    if 'snow' in block or 'ice' in block: return 7
    if 'leaves' in block or 'vine' in block or 'moss' in block: return 2
    if 'grass' in block or 'fern' in block or 'flower' in block: return 1
    if 'sand' in block or 'clay' in block: return 3
    if 'dirt' in block or 'mud' in block or 'path' in block or 'podzol' in block: return 4
    if 'log' in block or 'wood' in block or 'plank' in block: return 6
    return 5


def surface(chunk):
    """Topmost non-air material only. No block IDs, interiors, ores, entities or structure starts."""
    ink=[0]*256
    heights=[None]*256
    left=256
    for section in sorted(chunk['sections'],key=lambda s:s['Y'],reverse=True):
        states=section.get('block_states',{})
        palette=[material(p['Name']) for p in states.get('palette',[])]
        if not any(palette): continue
        words=states.get('data',[])
        bits=max(4,(len(palette)-1).bit_length())
        per,mask=64//bits,(1<<bits)-1
        for i in range(256):
            if ink[i]: continue
            for y in range(15,-1,-1):
                idx=y*256+i
                offset=(words[idx//per]>>(idx%per*bits))&mask if len(palette)>1 else 0
                if palette[offset]:
                    ink[i]=palette[offset]
                    heights[i]=16*section['Y']+y
                    left-=1
                    break
        if not left: break
    result=[]
    for i,m in enumerate(ink):
        if not m:
            result.append('.')
            continue
        north=heights[i-16] if i>=16 else None
        west=heights[i-1] if i%16 else None
        h=heights[i]
        slope=2*h-(north if north is not None else h)-(west if west is not None else h)
        shade=2 if slope>0 else 3 if slope<-2 else 0 if slope<0 else 1
        result.append(chr(65+m*4+shade))
    return ''.join(result)


def minimum_view(centres):
    # 1.21.1 ChunkMap.getPlayerViewDistance clamps requested distance to at
    # least two. Older saves lack the request. ChunkTrackingView's inner
    # footprint at two is exactly 5x5. The outside preload ring stays hidden.
    return {(x+dx,z+dz) for x,z in centres for dx in range(-2,3) for dz in range(-2,3)
            if -1875000<=x+dx<1875000 and -1875000<=z+dz<1875000}


class Exploration:
    def __init__(self):
        self.chunks=set()
        self.sheets=set()
        self.pins={}

    def learn(self,body):
        self.sheets.update(sheet_refs(body))
        # Keep centre cells separate until the save format is known. Never persist identity or exact position.
        pos=body.get('Pos',[])
        if (overworld(body) and len(pos)==3 and all(isinstance(n,(float,int)) and abs(n)<=30000000 for n in pos)):
            self.chunks.add((math.floor(pos[0]/16),math.floor(pos[2]/16)))

    def place(self,ident,entry):
        location=point(entry)
        if location and not ident.startswith('charted@'):
            self.pins.setdefault(ident,location)

    def visit_log(self,packed):
        for value in packed:
            cx,cz=struct.unpack('<ii',struct.pack('<q',value))
            if abs(cx)<1875000 and abs(cz)<1875000:
                self.chunks.add((cx,cz))

    def retain(self, world):
        # Older packs do not have the visit log. Retain anonymous occupied chunk
        # cells across samples of this generation, never across different worlds.
        directory=os.environ.get("STATE_DIRECTORY")
        if not directory: return
        folder=Path(directory)
        file=folder/'visits.json'
        identity=[world.parent.parent.name,world.stat().st_ino]
        if file.is_file() and not file.is_symlink() and file.stat().st_size<8000000:
            previous=json.loads(file.read_bytes())
            if previous.get('world')==identity:
                old={tuple(pair) for pair in previous['cells']}
                if self.chunks<=old:
                    self.chunks=old
                    return
                self.chunks.update(old)
        with tempfile.NamedTemporaryFile(dir=folder,mode='w',delete=False) as out:
            json.dump(dict(world=identity,cells=sorted(self.chunks)),out)
        os.replace(out.name,file)

    def render(self,world,listed,read,decode):
        markers=[[index,*self.pins[ident]] for index,ident in enumerate(listed) if ident in self.pins]
        tiles=[]
        limited=False
        errors=(OSError,ValueError,KeyError,IndexError,TypeError,EOFError,zlib.error,struct.error)
        for ref in sorted(self.sheets,reverse=True):
            if len(tiles)>=MAX_SHEETS:
                limited=True
                break
            try:
                tile=sheet_tile(ref,read(world/'data'/f'map_{ref[0]}.dat')['data'])
                if tile: tiles.append(tile)
            except errors:
                continue
        # View evidence determines all reads. Generated chunks, saved centres of regions and
        # discovery labels never authorize terrain. Never interpolate between two positions.
        for x,z in sorted(self.chunks)[:MAX_TILES]:
            try:
                pixels=read_chunk(world,x,z,decode)
                if pixels and pixels.strip('.'):
                    tiles.append([16*x,16*z,1,pixels])
            except errors:
                continue
        tiles.sort(key=lambda tile:-tile[2])
        return dict(tiles=tiles,pins=markers,limited=limited or len(self.chunks)>MAX_TILES)
