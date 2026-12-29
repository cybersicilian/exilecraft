"""A public atlas made only from player evidence. No sweep of generated regions."""
from collections import OrderedDict
from hashlib import blake2s
from itertools import repeat, zip_longest
import json
import math
import os
import tempfile
from pathlib import Path
import struct
import zlib

OVERWORLD = 'minecraft:overworld'
# Explicit public subset, checked against rings/dimensions.json. Never build
# paths from saved keys. Vanilla stores the Nether outside dimensions/.
ROOTS = {
    OVERWORLD: '',
    'aether:the_aether': 'dimensions/aether/the_aether',
    'exile_wilderness:welkin': 'dimensions/exile_wilderness/welkin',
    'deeperdarker:otherside': 'dimensions/deeperdarker/otherside',
    'minetorio:biter_dimension': 'dimensions/minetorio/biter_dimension',
    'undergarden:undergarden': 'dimensions/undergarden/undergarden',
    'minecraft:the_nether': 'DIM-1',
    'exile_wilderness:core': 'dimensions/exile_wilderness/core',
}
MAX_TILES = 4096
MAX_SHEETS = 48


def overworld(body):
    return body.get('Dimension') == OVERWORLD and body.get('playerGameType',3) in (0,1,2)


def point(entry):
    if (not isinstance(entry,dict) or entry.get('charted') or entry.get('dim',OVERWORLD) not in ROOTS
            or any(type(entry.get(k)) is not int or abs(entry[k])>30000000 for k in ('x','z'))):
        return None
    return entry['x'],entry['z']


def sheet_refs(obj):
    # Only actual sheets bound into a character's atlas. A map file alone might be a treasure map.
    if isinstance(obj,dict):
        component=obj.get('exile_wilderness:atlas')
        if isinstance(component,dict):
            for sheet in component.get('maps',[]):
                if (isinstance(sheet,dict) and sheet.get('dimension') in ROOTS
                        and type(sheet.get('scale')) is int
                        and type(sheet.get('id')) is int and sheet['id']>=0 and point(sheet)):
                    yield (sheet['id'],sheet['x'],sheet['z'],sheet.get('scale'),sheet['dimension'])
        for value in obj.values():
            if isinstance(value,(list,dict)):
                yield from sheet_refs(value)
    elif isinstance(obj,list):
        for value in obj:
            if isinstance(value,dict):
                yield from sheet_refs(value)


def sheet_tile(reference, data):
    # Mirror PlaceMaps.explored. Never fill in holes, derive border pixels, or forward decorations.
    _,x,z,scale,dimension=reference
    if (type(scale) is not int or scale not in range(5) or data.get('dimension')!=dimension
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


# Keep rendered survey columns only. Hash the sector payload, not a region's mtime, as
# neighboring chunks can change independently during a save.
_rendered=OrderedDict()


def read_chunk(world,cx,cz,decode,ceiling=False,columns=None):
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
    key=ceiling,cx,cz,kind,blake2s(raw).digest()
    if key in _rendered:
        _rendered.move_to_end(key)
        pixels,ground=_rendered[key]
        if columns is not None: columns[cx,cz]=ground
        return pixels
    if kind!=3:
        stream=zlib.decompressobj(31 if kind==1 else 15)
        raw=stream.decompress(raw,8<<20)
        if not stream.eof:
            return None
    chunk=decode(raw)
    if ((chunk.get('xPos'),chunk.get('zPos'))!=(cx,cz)
            or chunk.get('Status') not in ('minecraft:full','full')):
        return None
    ground=[]
    pixels=surface(chunk,ceiling,ground)
    if columns is not None: columns[cx,cz]=ground
    _rendered[key]=pixels,ground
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


def path_block(name):
    # The stock RoadSurfaces families. Plain stone and gravel are not roads.
    return (name=='minecraft:dirt_path' or
            name.startswith('mcwpaths:') and name.endswith(('_path_block','_paving','_flagstone')) or
            name.startswith('stoneworks:') and name.endswith('_pavers'))


def surface(chunk,ceiling=False,ground=None):
    """Top material, or the first floor below a roof as in CaveFloor. No block IDs, interiors, ores, entities or structure starts."""
    ink=[0]*256
    heights=[None]*256
    flags=bytearray(256)
    clearance=[0]*256
    left=256
    roof=[False]*256
    opened=[not ceiling]*256
    previous=None
    for section in sorted(chunk['sections'],key=lambda s:s['Y'],reverse=True):
        states=section.get('block_states',{})
        names=[p['Name'] for p in states.get('palette',[])]
        palette=[material(name) for name in names]
        paths=[path_block(name) for name in names]
        if ceiling:
            # Empty or omitted air sections count only after we passed a roof.
            if previous is not None and previous-section['Y']>1:
                opened=roof.copy()
                clearance=[16]*256
            previous=section['Y']
        if not any(palette):
            if ceiling:
                opened=roof.copy()
                clearance=[16]*256
            continue
        words=states.get('data',[])
        bits=max(4,(len(palette)-1).bit_length())
        per,mask=64//bits,(1<<bits)-1
        for i in range(256):
            if ink[i]: continue
            for y in range(15,-1,-1):
                idx=y*256+i
                offset=(words[idx//per]>>(idx%per*bits))&mask if len(palette)>1 else 0
                if not palette[offset]:
                    if ceiling and roof[i]:
                        opened[i]=True
                        clearance[i]+=1
                elif not opened[i]:
                    roof[i]=True
                else:
                    ink[i]=palette[offset]
                    heights[i]=16*section['Y']+y
                    if paths[offset]: flags[i]|=16
                    if ceiling and clearance[i]<2: flags[i]|=32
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
    if ground is not None: ground.extend((heights,flags))
    return ''.join(result)


# Bits 0–1 and 2–3 compare this surface to its west and north neighbours.
# 0 level, 1 up, 2 down, 3 too steep. Never compare across unreported columns.
WALK='ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_'

def walking_cells(columns,cx,cz):
    heights,flags=columns[cx,cz]
    west=columns.get((cx-1,cz))
    north=columns.get((cx,cz-1))
    def edge(h,other):
        if other is None or h==other: return 0
        return 1 if h==other+1 else 2 if h==other-1 else 3
    out=[]
    for i,h in enumerate(heights):
        if h is None:
            out.append('A')
            continue
        w=heights[i-1] if i%16 else west[0][i+15] if west else None
        n=heights[i-16] if i>=16 else north[0][i+240] if north else None
        out.append(WALK[flags[i]|edge(h,w)|(edge(h,n)<<2)])
    return ''.join(out)


def add_walking(report,surveys):
    # Reserve space for skins and the final upload. Terrain and trade take priority.
    left=3500000-len(json.dumps(report,separators=(',',':')).encode())
    atlas=report['atlas']
    for dim,layer in [(OVERWORLD,atlas),*atlas.get('layers',{}).items()]:
        columns=surveys.get(dim,{})
        rows=[]
        left-=12
        for i,(x,z,_,ink) in enumerate(layer['tiles']):
            if len(ink)!=256 or (x//16,z//16) not in columns: continue
            if left<270: break
            cells=walking_cells(columns,x//16,z//16)
            if cells=='A'*256: cells='A'
            rows.append([i,cells])
            left-=len(cells)+12
        if rows: layer['walk']=rows


def minimum_view(centres):
    # 1.21.1 ChunkMap.getPlayerViewDistance clamps requested distance to at
    # least two. Older saves lack the request. ChunkTrackingView's inner
    # footprint at two is exactly 5x5. The outside preload ring stays hidden.
    return {(x+dx,z+dz) for x,z in centres for dx in range(-2,3) for dz in range(-2,3)
            if -1875000<=x+dx<1875000 and -1875000<=z+dz<1875000}


def interleave(groups):
    # A long surface expedition must not crowd every smaller layer out of the report.
    for batch in zip_longest(*(zip(repeat(dim), sorted(rows)) for dim,rows in groups.items())):
        yield from (item for item in batch if item is not None)


class Exploration:
    def __init__(self):
        self.chunks=set()
        self.layers={}
        self.ceilings=set()
        self.sheets={}
        self.pins={}
        self.levels={}

    def learn(self,body):
        for ref in sheet_refs(body):
            self.sheets.setdefault(ref[-1],set()).add(ref)
        # Keep centre cells separate until the save format is known. Never persist identity or exact position.
        pos=body.get('Pos',[])
        if (overworld(body) and len(pos)==3 and all(isinstance(n,(float,int)) and abs(n)<=30000000 for n in pos)):
            self.chunks.add((math.floor(pos[0]/16),math.floor(pos[2]/16)))

    def place(self,ident,entry):
        location=point(entry)
        if location and not ident.startswith('charted@'):
            lo,hi=entry.get('lo'),entry.get('hi')
            if ident.startswith('region:') and type(lo) is int and type(hi) is int and 0<=lo<=hi<=100000:
                self.levels[ident]=[lo,hi]
            self.pins.setdefault(ident,(entry.get('dim',OVERWORLD),location))

    def visit_layers(self,records):
        for dim,record in records.items():
            if dim==OVERWORLD or dim not in ROOTS or not isinstance(record,dict): continue
            if record.get('ceiling') not in (0,1): continue
            if record['ceiling']: self.ceilings.add(dim)
            self.visit_log(record.get('chunks',()),dim)

    def visit_log(self,packed,dimension=OVERWORLD):
        cells=self.chunks if dimension==OVERWORLD else self.layers.setdefault(dimension,set())
        for value in packed:
            cx,cz=struct.unpack('<ii',struct.pack('<q',value))
            if abs(cx)<1875000 and abs(cz)<1875000:
                cells.add((cx,cz))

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

    def render(self,world,listed,read,decode,surveys=None):
        maps={dim:dict(tiles=[],pins=[]) for dim in ROOTS}
        for index,ident in enumerate(listed):
            if ident in self.pins:
                dim,location=self.pins[ident]
                maps[dim]['pins'].append([index,*location])
        limited=False
        errors=(OSError,ValueError,KeyError,IndexError,TypeError,EOFError,zlib.error,struct.error)
        count=0
        for dim,ref in interleave(self.sheets):
            if count>=MAX_SHEETS:
                limited=True
                break
            try:
                tile=sheet_tile(ref,read(world/'data'/f'map_{ref[0]}.dat')['data'])
                if tile:
                    maps[dim]['tiles'].append(tile)
                    count+=1
            except errors:
                continue
        # Read only witnessed cells. A discovery or a generated neighbour grants no terrain.
        roots={}
        for dim in (OVERWORLD,*self.layers):
            root=world
            for part in (*Path(ROOTS[dim]).parts,'region'):
                root=root/part
                if root.is_symlink(): break
            else:
                roots[dim]=root.parent
        for i,(dim,(x,z)) in enumerate(interleave({OVERWORLD:self.chunks,**self.layers})):
            if i>=MAX_TILES:
                limited=True
                break
            if dim not in roots: continue
            try:
                columns=None if surveys is None else surveys.setdefault(dim,{})
                pixels=read_chunk(roots[dim],x,z,decode,dim in self.ceilings,columns)
                if pixels and pixels.strip('.'):
                    maps[dim]['tiles'].append([16*x,16*z,1,pixels])
            except errors:
                continue
        for layer in maps.values():
            layer['tiles'].sort(key=lambda tile:-tile[2])
        result=maps.pop(OVERWORLD)
        result['limited']=limited
        layers={k:v for k,v in maps.items() if v['tiles'] or v['pins']}
        if layers: result['layers']=layers
        return result


def column(value):
    """Unpack X and Z from Minecraft BlockPos, discarding the low twelve Y bits."""
    if type(value) is int and -(1<<63)<=value<1<<63:
        return value>>38, ((value>>12)+(1<<25))%(1<<26)-(1<<25)
    return None


def overlays(report,saved):
    """Only fixed public symbols in already rendered chunks. No new terrain reads."""
    maps={OVERWORLD:report,**report.get('layers',{})}
    visible={dim:{(x,z):ink for x,z,step,ink in m['tiles'] if step==1 and len(ink)==256}
             for dim,m in maps.items()}
    marks={}
    def add(kind,dim,pos,arms=None):
        if not pos or dim not in visible: return
        x,z=pos
        if any(type(n) is not int or abs(n)>30000000 for n in (x,z)): return
        ink=visible[dim].get((x//16*16,z//16*16))
        if not ink or ink[z%16*16+x%16]=='.': return
        if kind in ('Invasion','Herald','Siege'):
            # Use a chunk warning, never the target machine, players or waves.
            x,z=x//16*16+8,z//16*16+8
        marks.setdefault((dim,kind,x,z),arms)

    raids=saved('exile_legends_invasions')
    active=raids.get('active',{})
    center=active.get('center',[])
    if len(center)==3:
        add('Siege' if active.get('siegeWar',-1)>=0 and active.get('siegeTown',-1)>=0 else 'Invasion',
            active.get('dim'),(center[0],center[2]))
    herald=raids.get('herald',{})
    for town in saved('exile_commons_settlements').get('towns',[]):
        dim=town.get('dim')
        pos=column(town.get('center'))
        if herald.get('town') and town.get('id')==herald['town']:
            add('Herald',dim,pos)
        if town.get('capital'): add('Capital',dim,pos)
    realm=saved('exile_legends_realm_marks')
    for banner in realm.get('banners',{}).values():
        arms=banner.get('arms')
        if type(arms) is int: add('Seat',OVERWORLD,column(banner.get('pos')),arms&255)
    for stone in realm.get('stones',{}).values():
        add('Boundary',OVERWORLD,column(stone.get('pos')))
    for post in saved('exile_legends_toll_posts').get('posts',{}).values():
        add('Toll',OVERWORLD,column(post.get('pos')))
    for i,((dim,kind,x,z),arms) in enumerate(marks.items()):
        if i>=256:
            report['limited']=True
            break
        mark=[kind,x,z]
        if arms is not None: mark.append(arms)
        maps[dim].setdefault('marks',[]).append(mark)


def label(text):
    if (isinstance(text, str) and 0 < len(text) <= 72 and text[0].isalpha()
            and all(c.isalpha() or c in " .’'–-" for c in text)):
        return text.strip()
    return None


def area_label(record, places):
    """Only simulation titles, heraldic dyes and previously discovered names can leave the save."""
    if not isinstance(record,dict): return None
    region=label(record.get('region'))
    if not region:
        key=record.get('discovery')
        if isinstance(key,str) and key.startswith('region:') and key in places:
            name=label(places[key])
            if name: return (name,None,None,None)
        return None
    if 'realm' not in record: return (region,'Unclaimed',None,None)
    realm,house,arms=label(record['realm']),label(record.get('house')),record.get('arms')
    if not realm or not house or type(arms) is not int or not 0<=arms<1536: return (region,None,None,None)
    field,charge=arms&15,(arms>>4)&15
    if (field in (0,4))==(charge in (0,4)): return (region,None,None,None)
    return (region,realm,house,arms)


def realm_profile(raw,visible=None):
    """Allowlist public facts. Scores are signed from the attacking side."""
    def number(record,key,low=0,high=10000000):
        n=record[key]
        if type(n) is not int or not low<=n<=high: raise ValueError(key)
        return n

    def names(record,*keys):
        fields={key:label(record.get(key)) for key in keys}
        if not all(fields.values()): raise ValueError('missing title')
        return fields

    def lands(record,key):
        values=record[key]
        if not isinstance(values,list) or any(type(n) is not int for n in values): raise ValueError(key)
        return sorted({visible[n] for n in values if n in visible})

    def allies(record,key):
        values=record[key]
        if not isinstance(values,list) or len(values)>256 or not all(map(label,values)): raise ValueError(key)
        return values

    try:
        profile=names(raw,'ruler')
        if 'age' in raw and profile['ruler']!='Player ruler':
            profile['age']=number(raw,'age')
        profile.update(regions=number(raw,'regions',1),legitimacy=number(raw,'legitimacy',0,100),
                       members=number(raw,'members'),founded=number(raw,'founded',-10000000))
        if any(not isinstance(raw[k],list) or len(raw[k])>256 for k in ('vassals','wars')): return None
        profile['vassals']=[names(v,'title','ruler','house') for v in raw['vassals']]
        linked=visible is not None and 'governed' in raw
        if linked:
            for key in ('personal','governed','family'): profile[key]=lands(raw,key)
            for key in ('titles','houseTitles','realms','titledMembers'): profile[key]=number(raw,key)
            for v,item in zip(raw['vassals'],profile['vassals']):
                item.update(lands=lands(v,'lands'),regions=number(v,'regions'),
                            legitimacy=number(v,'legitimacy',0,100),subtitles=number(v,'subtitles'))
                if 'age' in v and item['ruler']!='Player ruler': item['age']=number(v,'age')
        profile['wars']=[]
        for w in raw['wars']:
            if w['cause'] not in ('CLAIM','CONTEST','REVOLT','CONQUEST','HOSTILITY'): return None
            if w['role'] not in ('Attack','Defence','Attack ally','Defence ally'): return None
            war=names(w,'attacker','defender','cause','role')
            war.update(score=number(w,'score',-100,100),seasons=number(w,'seasons'))
            if 'goal' in w: war.update(names(w,'goal'))
            if linked:
                for key in ('attack','defence','objective'): war[key]=lands(w,key)
                for key in ('alliesA','alliesD'): war[key]=allies(w,key)
            profile['wars'].append(war)
        return profile
    except (KeyError,TypeError,AttributeError,ValueError):
        return None


def public_territory(ids,rows,survey,report):
    # Only profiles referenced by inked columns are eligible, even if a larger survey is saved.
    profiles=survey.get('profiles',[])
    result=dict(areas=[],tiles=rows)
    published,refs=[],{}
    budget=350000
    visible={source:position-1 for (source,_),position in ids.items()}
    for _,area in ids:
        row=list(area[:4])
        if len(area)==5:
            ref=area[4]
            if ref not in refs:
                profile=realm_profile(profiles[ref],visible)
                size=len(json.dumps(profile,ensure_ascii=False,separators=(',',':')).encode())+1
                if profile and size<=budget:
                    refs[ref]=len(published)
                    published.append(profile)
                    budget-=size
                else:
                    refs[ref]=None
                    report['limited']=True
            if refs[ref] is not None: row.append(refs[ref])
        result['areas'].append(row)
    if published: result['profiles']=published
    return result


def territories(report, survey, visible, places):
    # Reindex only visible areas. Zero in the upper bits breaks a run at a hole in the ink.
    source=survey.get('areas')
    if not isinstance(source,list) or not source: return
    profiles=survey.get('profiles')
    count=len(profiles) if isinstance(profiles,list) else 0
    ids,rows={},[]
    remaining=32768
    for tile in survey.get('tiles',[]):
        pos=tile.get('x'),tile.get('z')
        runs=tile.get('runs')
        if pos not in visible or not isinstance(runs,list) or not 0<len(runs)<=256: continue
        offsets=[v&255 for v in runs if type(v) is int and 0<=v<len(source)*256]
        if len(offsets)!=len(runs) or offsets[0]!=0 or offsets!=sorted(set(offsets)): continue
        index,ink=visible[pos]
        parts=[]
        previous=None
        for code,start,end in zip(runs,offsets,offsets[1:]+[256]):
            record=source[code>>8]
            area=area_label(record,places)
            if area and area[3] is not None:
                ref=record.get('profile')
                if type(ref) is int and 0<=ref<count: area+= (ref,)
            # Same-named regions must remain separate when linked to different holdings.
            if area: area=(code>>8,area)
            for i in range(start,end):
                here=area if ink[i]!='.' else None
                if i==0 or here!=previous: parts.append((i,here))
                previous=here
        if not any(a for _,a in parts): continue
        new={a for _,a in parts if a and a not in ids}
        if len(parts)>remaining or len(ids)+len(new)>1024:
            report['limited']=True
            break
        row=[index]
        for i,area in parts:
            ident=ids.setdefault(area,len(ids)+1) if area else 0
            row.append((ident<<8)|i)
        rows.append(row)
        remaining-=len(parts)
    if rows: report['territory']=public_territory(ids,rows,survey,report)


def borders(report, survey, places=None):
    """Publish each west/north edge once and only across two visible Overworld columns.
    Bits 0..7 are the row-major offset, bit 8 means north, bit 9 adds a realm border.
    The browser gets tile indices and strokes, never land, seed or house identifiers.
    """
    visible={(x,z):(i,ink) for i,(x,z,step,ink) in enumerate(report['tiles'])
             if step==1 and len(ink)==256}
    territories(report,survey,visible,places or {})
    lines=[]
    remaining=32768
    for tile in survey.get('tiles',[]):
        x,z=tile.get('x'),tile.get('z')
        if (x,z) not in visible: continue
        index,ink=visible[x,z]
        codes=[]
        for code in tile.get('edges',[]):
            if type(code) is not int or not 0<=code<1024: continue
            i=code&255
            if ink[i]=='.': continue
            u,v=i%16,i//16
            if code&256: v-=1
            else: u-=1
            other=visible.get((x+16*(u//16),z+16*(v//16)))
            if not other or other[1][v%16*16+u%16]=='.': continue
            if not remaining:
                report['limited']=True
                break
            codes.append(code)
            remaining-=1
        if codes: lines.append([index,codes])
        if report['limited'] and not remaining: break
    if lines: report['borders']=lines
