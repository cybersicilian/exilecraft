"""Join saved road geometry and clock observations privately. Only visible road runs leave the host."""
import hashlib
import json
import math
import re
import secrets
import struct
import time
from uuid import UUID

from world_economy import visible


def town_id(values):
    return str(UUID(bytes=struct.pack('>4i', *values)))


def clear(start, end, ink):
    """Visit every cell touched between block centres, including both sides of a corner."""
    x, z = start
    dx, dz = end[0]-x, end[1]-z
    sx, sz = (1 if dx > 0 else -1), (1 if dz > 0 else -1)
    nx, nz = abs(dx), abs(dz)
    if nx+nz > 256 or not ink(x,z):
        return False
    i = j = 0
    while i < nx or j < nz:
        delta = (1+2*i)*nz - (1+2*j)*nx
        if not delta and not (ink(x+sx,z) and ink(x,z+sz)):
            return False
        if delta <= 0:
            x += sx
            i += 1
        if delta >= 0:
            z += sz
            j += 1
        if not ink(x,z):
            return False
    return True


class Traffic:
    def __init__(self, world):
        self.world = world
        self.ids = {}
        self.paths = {}
        self.key = secrets.token_bytes(16)
        self.survey = secrets.token_hex(12)
        self.ready = False

    def attach(self, report, links, previous=None):
        if 'economy' not in report or not self.ids:
            return
        economy = report['economy']
        tiles = dict(visible(report['atlas']))
        routes = {(r['a'],r['b']):i for i,r in enumerate(economy['routes']) if r['open']}
        runs = []
        remaining, steps = 12000, 160000
        for link in links:
            flat = link.get('route', [])
            if len(flat)<4 or len(flat)%2 or len(flat)>60000:
                continue
            a, b = (self.ids.get(town_id(link[k])) for k in ('a','b'))
            reverse = (a,b) not in routes
            if reverse:
                a,b = b,a
            if (a,b) not in routes or (a,b) in self.paths:
                continue
            layer = economy['markets'][a]['layer']
            def ink(x,z):
                tile = tiles.get((layer,x//16,z//16))
                return tile and tile[1][z%16*16+x%16]!='.'
            points = list(zip(flat[::2],flat[1::2]))
            if reverse:
                points.reverse()
            distance, pieces, line = 0, [], None
            for u,v in zip(points,points[1:]):
                length = math.dist(u,v)
                if not length:
                    continue
                steps -= min(257,abs(u[0]-v[0])+abs(u[1]-v[1]))
                if remaining < 2 or steps < 0 or len(runs)>=1024:
                    economy['limited'] = True
                    break
                if clear(u,v,ink):
                    if line is None:
                        line = list(u)
                        pieces.append([len(runs),distance,0])
                        runs.append([routes[a,b],line])
                        remaining -= 1
                    line.extend(v)
                    remaining -= 1
                    pieces[-1][2] = distance+length
                else:
                    line = None
                distance += length
            else:
                if pieces:
                    self.paths[a,b] = (distance,pieces)
                continue
            break
        if runs:
            # Page and exporter refresh independently. Reuse only for identical public run indices,
            # endpoints and layers in this generation. The private cart tags still rotate each upload.
            self.layout = (runs, [(r['a'],r['b']) for r in economy['routes']],
                           [m['layer'] for m in economy['markets']])
            if (previous and previous.ready and previous.world == self.world
                    and previous.ids == self.ids and previous.layout == self.layout):
                self.survey = previous.survey
            trade = dict(survey=self.survey,runs=runs)
            if len(json.dumps(report,separators=(',',':')).encode())+len(json.dumps(trade))<3570000:
                report['trade'] = trade
                self.ready = True
            else:
                economy['limited'] = True

    def project(self, frame, now):
        stamp = frame['observed']
        if type(stamp) is not int or not 0 <= now-stamp <= 7 or type(frame['linked']) is not bool:
            return None
        carts = []
        for cart in frame['carts'][:512] if frame['linked'] else ():
            a, b = self.ids.get(cart['from']), self.ids.get(cart['to'])
            forward = (a,b) in self.paths
            path = self.paths.get((a,b) if forward else (b,a))
            if not path:
                continue
            progress, cargo, good = cart['progress'],cart['cargo'],cart['good']
            if (type(progress) not in (int,float) or not 0<=progress<1 or type(cart['id']) is not int
                    or type(cargo) not in (int,float) or not 0<cargo<=10**12
                    or not re.fullmatch('[a-z][a-z0-9_]{0,47}',good)):
                continue
            length,pieces = path
            at = length*(progress if forward else 1-progress)
            for index,start,end in pieces:
                if start<=at<=end:
                    tag = hashlib.blake2s(str(cart['id']).encode(),key=self.key,digest_size=8).hexdigest()
                    carts.append([tag,index,(at-start)/(end-start),forward,good,cargo])
                    break
            if len(carts)==128:
                break
        return dict(survey=self.survey,observed=stamp,linked=frame['linked'],carts=carts)


def publish_traffic(ctx, root, url, credential, last, active_world, read, upload):
    if not ctx or not ctx.ready or not re.fullmatch(r'https://[a-z0-9.-]+/v1/world/snapshot',url):
        return last
    path = ctx.world.parent/'logs/exilecraft-caravans.json'
    if path.parent.is_symlink() or path.is_symlink() or not path.is_file():
        return last
    info = path.stat()
    signature = (ctx.survey,info.st_ino,info.st_mtime_ns)
    if last==signature or info.st_size>256*1024 or time.time()-info.st_mtime>8:
        return last
    frame = ctx.project(read(path,nbt=False),time.time())
    if ctx.world!=active_world(root):
        return last
    if frame:
        upload(url.removesuffix('snapshot')+'caravans',credential,frame,timeout=4)
    return signature
