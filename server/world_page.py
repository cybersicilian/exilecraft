"""Project public fields from completed saves and optional server tick frames. See server/README.md."""
import base64
import collections
import gzip
import json
import math
import os
import secrets
import tempfile
from pathlib import Path
import re
import socket
import struct
import sys
import time
import threading
from http.client import HTTPException
from urllib.error import HTTPError
from urllib.request import HTTPRedirectHandler, Request, build_opener

# Same reader as the structure tools. Installed beside this file on the host.
if not Path(__file__).with_name('templates.py').exists():
    sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools/structures'))
from templates import read_nbt
from world_economy import add_economy
from world_traffic import Traffic, publish_traffic
from world_atlas import ROOTS, Exploration, minimum_view, overlays, borders, label, add_walking

LIMIT = 32 * 1024 * 1024
# Only fixed descriptions. Never publish raw notes, personal names, coordinates or arbitrary arguments.
STORIES = {
    'the_wake': 'The pods of the Wake Hall opened. Strangers walked out with no memory of who they were.',
    'year_rung': 'Town bells rang in the new year.',
    'year_unrung': 'The new year arrived without a town bell to mark it.',
    'harvest_home': 'A town celebrated Harvest Home with food enough for all.',
    'festival': 'The town bell called the people to a feast.',
    'first_wake': 'A new exile woke for the first time in the Wake Hall.',
    'player_iteration': 'An exile returned to the Wake Hall for another life.',
    'town_founded': 'A new settlement was founded.',
    'town_tier': 'A settlement grew to its next tier.',
    'town_fell': 'A settlement fell. Its survivors took to the roads.',
    'boss_slain': 'A great foe fell in battle.',
    'book_found': 'An exile recovered a book.',
    'invasion_won': 'The defenders broke a siege.',
    'calling_relic': 'A craftsman answered the calling and completed a relic.',
    'record_starfall': 'The order watched the Starfall from the Foundry roof and began the survey that night.',
    'record_ring_fell': 'The Tolling Ring came down with the stars and went on ringing where it lay.',
    'record_post_raised': 'The order raised a survey post with a lamp facing the crater line.',
    'record_tower_raised': 'A new bell was tuned to the Foundry’s note.',
    'record_workshop_raised': 'A workshop lit its kiln for the first time.',
    'record_joined': 'A new apprentice took the order’s oath.',
    'record_married': 'Two members of the order were married.',
    'record_rivalry': 'A quarrel divided two members of the order.',
    'record_survivor_came': 'A lone survivor came out of the wilds looking for work.',
    'record_tower_fell': 'A bell tower came down in a storm.',
    'record_post_abandoned': 'A survey post was abandoned.',
    'record_village_founded': 'A group of wanderers put down roots and founded a village.',
    'record_left_for_foundry': 'A traveller left for the Foundry and never wrote again.',
    'record_died': 'The order recorded a death.',
    'record_foundry_sealed': 'The last of the order sealed the Foundry doors behind them.',
    'record_einhar_buried': 'Einhar, the last woodward, was buried under the first oak he planted.',
    'record_town_remembered': 'A town remembered its founder.',
}


def read(path, *, nbt=True):
    if path.is_symlink() or path.stat().st_size > LIMIT:
        raise ValueError('invalid save file')
    if not nbt:
        return json.loads(path.read_bytes())
    with gzip.open(path, 'rb') as f:
        raw = f.read(LIMIT + 1)
    if len(raw) > LIMIT or raw[:1] != b'\x0a':
        raise ValueError('invalid save compound')
    return read_nbt(raw)


def knowledge(body, known, places, atlas):
    atlas.learn(body)
    attachments = body.get('neoforge:attachments', {})
    known.update(attachments.get('exile_core:annals', {}).get('known', []))
    persistent = body.get('NeoForgeData', {})
    for key in ('exile_wilderness:places', 'exile_wilderness:landmarks'):
        for ident, record in persistent.get(key, {}).items():
            if record.get('charted') or ident.startswith('charted@'):
                continue
            name = label(record.get('name'))
            if name:
                places[ident] = name
                atlas.place(ident,record)


def locations(firsts, places):
    rows = []
    for ident, record in firsts.items():
        group = ident.split('@',1)[0].split(':',1)[0]
        kind = group.title() if group in {'village','river','peak','region','lake','land','sea'} else 'Landmark'
        rows.append((ident,dict(name=places.get(ident,kind), kind=kind, day=record['day'])))
    return sorted(rows, key=lambda r: (-r[1]['day'], r[1]['name'],r[0]))


def timeline(entries, known):
    events = []
    for entry in entries:
        line = STORIES.get(entry['kind'])
        if entry['id'] in known and line:
            events.append(dict(day=entry.get('dated', entry['day']), text=line))
    return sorted(events, key=lambda r: -r['day'])


def finds(stats):
    types = {'minecraft:mined':'Blocks', 'minecraft:crafted':'Crafts', 'minecraft:killed':'Creatures'}
    counts = collections.Counter()
    distance = 0
    for data in stats:
        for key, kind in types.items():
            for rid, count in data.get(key, {}).items():
                if count < 1 or not re.fullmatch(r'[a-z0-9_.-]+:[a-z_]+', rid):
                    continue
                name = label(rid.split(':')[1].replace('_',' ').title())
                if name and rid not in ('minecraft:player','minecraft:air'):
                    counts[kind, name] += count
        travel = data.get('minecraft:custom', {})
        distance += sum(travel.get('minecraft:'+k+'_one_cm',0) for k in ('walk','sprint','crouch','swim','boat','horse'))
    return [dict(kind=k, name=n, count=c) for (k,n),c in counts.most_common()], distance // 100


# NeoForge latest.log. Require the actual server logger and event, never chat,
# display names, text from the client or the parameters of a failed login.
_AUTH = re.compile(r"\[[^\]]+\] \[User Authenticator #\d+/INFO\] "
                   r"\[net\.minecraft\.server\.network\.ServerLoginPacketListenerImpl/\]: "
                   r"UUID of player ([A-Za-z0-9_]{1,16}) is ([a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12})$")
_SERVER = r"\[[^\]]+\] \[Server thread/INFO\] \[net\.minecraft\.server\."
_JOIN = re.compile(_SERVER + r"players\.PlayerList/\]: ([A-Za-z0-9_]{1,16})\[[^\r\n]+\] logged in with entity id \d+ ")
_LEAVE = re.compile(_SERVER + r"network\.ServerGamePacketListenerImpl/\]: ([A-Za-z0-9_]{1,16}) lost connection:")


def roster(world, online):
    """Reconcile authenticated joins with the count even when the ping sample is hidden."""
    if not 0 < online <= 12:
        return {}
    path = world.parent/'logs/latest.log'
    verified, connected = {}, {}
    try:
        if path.is_symlink() or path.parent.is_symlink() or path.stat().st_size > LIMIT:
            return {}
        with path.open(encoding='utf-8', errors='replace') as lines:
            for line in lines:
                if match := _AUTH.match(line):
                    verified[match[1]] = match[2]
                elif match := _JOIN.match(line):
                    connected[match[1]] = verified.pop(match[1], None)
                elif match := _LEAVE.match(line):
                    connected.pop(match[1], None)
    except OSError:
        return {}
    if None in connected.values() or len(connected) != online or len(set(connected.values())) != online:
        return {}
    return {uid: name for name, uid in connected.items()}


def location(name, body, saved):
    dim, pos = body.get('Dimension'), body.get('Pos')
    if (not isinstance(dim, str) or dim not in ROOTS or body.get('playerGameType') not in (0, 1, 2)
            or not isinstance(pos, list) or len(pos) != 3
            or not all(type(n) in (int, float) and abs(n) <= 30000000 for n in pos)
            or not 0 <= time.time() - saved <= 600):
        return None
    return dict(name=name, layer=dim, x=math.floor(pos[0]), z=math.floor(pos[2]), saved=saved)


def active_character(body, register):
    """Join both account and awake character IDs. Never borrow a different sleeper's details."""
    account = body.get('UUID')
    character = body.get('neoforge:attachments', {}).get('exile_core:character', {})
    awake = character.get('id')
    if not (account and awake and character.get('created')):
        return None
    for roster in register.get('rosters', []):
        if roster.get('account') != account or roster.get('awake') != awake:
            continue
        for line in roster.get('sleepers', []):
            if line.get('id') != awake or not line.get('created'):
                continue
            level = line.get('level')
            return dict(character=label(character.get('name')), species=label(line.get('species_name')),
                        role=label(line.get('background_name')),
                        level=level if type(level) is int and 0 <= level <= 100000 else None)
    return None


_skins = {}


def skin(uid):
    """Resolve the account skin with Mojang alone. Expose only its texture hash."""
    compact = uid.replace('-', '')
    if not re.fullmatch('[a-f0-9]{32}', compact):
        return None
    now = time.monotonic()
    if uid in _skins and _skins[uid][0] > now:
        return _skins[uid][1]
    result = None
    try:
        url = 'https://sessionserver.mojang.com/session/minecraft/profile/' + compact
        with build_opener(Direct).open(url, timeout=2) as reply:
            data = json.loads(reply.read(65536))
        if data.get('id') == compact:
            for prop in data.get('properties', []):
                if prop.get('name') == 'textures':
                    texture = json.loads(base64.b64decode(prop['value'], validate=True))
                    url = texture['textures']['SKIN']['url']
                    match = re.fullmatch(r'https?://textures[.]minecraft[.]net/texture/([0-9a-f]{32,64})', url)
                    if match:
                        result = match[1]
    except (OSError, HTTPException, ValueError, KeyError, TypeError, AttributeError):
        pass
    if len(_skins) >= 128:
        _skins.clear()
    _skins[uid] = (now + (3600 if result else 600), result)
    return result


def snapshot(world, online, names=None, traffic=None, previous=None):
    settlements = None
    def saved(name):
        nonlocal settlements
        if name=='exile_commons_settlements' and settlements is not None:
            return settlements
        path = world / 'data' / (name+'.dat')
        data = read(path)['data'] if path.exists() else {}
        if name=='exile_commons_settlements':
            settlements=data
        return data

    level = read(world/'level.dat')['Data']
    known, places = set(), {}
    atlas=Exploration()
    players=[]
    names=names or {}
    register=saved("exile_core_sleepers") if names else {}
    for pattern in ('playerdata/*.dat','exile_sleepers/*/*.dat'):
        for path in world.glob(pattern):
            mtime = int(path.stat().st_mtime) if path.stem in names and path.parent == world/'playerdata' else None
            body = read(path)
            knowledge(body, known, places, atlas)
            if mtime:
                player = location(names[path.stem], body, mtime)
                if player:
                    profile = active_character(body, register)
                    if profile:
                        player['profile'] = profile
                    players.append(player)
    discoveries=saved('exile_wilderness_discoveries')
    sites=locations(discoveries.get('firsts', {}), places)
    if 'visited' not in discoveries:
        # The prior vanilla player save also witnesses an actual visit on older packs.
        for old in world.glob('playerdata/*.dat_old'):
            try:
                atlas.learn(read(old))
            except (OSError,ValueError,IndexError,EOFError,struct.error):
                continue
        # Persist centres first. Storing expanded cells would grow fog clearance on every refresh.
        atlas.retain(world)
        atlas.chunks=minimum_view(atlas.chunks)
    else:
        # The game's union is already masked per player. Never expand it a second time.
        atlas.visit_log(discoveries['visited'])
        atlas.visit_layers(discoveries.get('visitedLayers',{}))
    surveys={}
    geography=atlas.render(world,[ident for ident,_ in sites[:250]],read,read_nbt,surveys)
    overlays(geography,saved)
    discovered={key:places[key] for key,_ in sites if key in places}
    borders(geography,saved('exile_legends_atlas_borders'),discovered)
    for ident,site in sites[:250]:
        if ident in atlas.levels: site['levels']=atlas.levels[ident]
    events = timeline(saved('exile_legends_chronicle').get('entries', []), known)
    items, distance = finds(read(p, nbt=False)['stats'] for p in sorted(world.glob('stats/*.json')))
    ticks = level['DayTime']
    report = dict(online=online, players=sorted(players, key=lambda p: p['name'].lower()),
                day=ticks//24000, date=saved('exile_core_calendar').get('day'),
                minute=(ticks%24000*60//1000 + 360)%1440, distance=distance,
                weather='Thunder' if level.get('thundering') else 'Rain' if level.get('raining') else 'Clear',
                sites=[row for _,row in sites[:250]], atlas=geography, events=events[:250], items=items[:500],
                totals=[len(sites),len(events),len(items)], saved=level['LastPlayed']//1000)
    add_economy(world, report, read, traffic.ids if traffic else None)
    if traffic:
        try:
            traffic.attach(report, saved('exile_commons_settlements').get('links', []),previous)
        except (KeyError,TypeError,ValueError,AttributeError,struct.error):
            print('Trade overlay skipped: invalid road data',flush=True)
    add_walking(report,surveys)
    return report


def status():
    # Query the loopback JVM, never the public gate. Pinging the gate delays Nightly promotions.
    def number(f):
        value=0
        for i in range(5):
            b=f.read(1)
            if not b:
                raise EOFError()
            value |= (b[0]&127) << (7*i)
            if b[0]<128:
                return value
        raise ValueError('bad VarInt')

    with socket.create_connection(('127.0.0.1',25566),timeout=4) as s:
        s.sendall(b'\x10\x00\xff\x05\x09localhost\x63\xde\x01\x01\x00')
        with s.makefile('rb') as f:
            if number(f)>2097152 or number(f)!=0:
                raise ValueError('bad status packet')
            size=number(f)
            if not 0<size<=2097152:
                raise ValueError('bad status size')
            players=json.loads(f.read(size))['players']
            return [players['online'],players['max']]


class Direct(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def map_series(root,world):
    """Private continuity token for this save. A normal promotion copies the prior world."""
    directory=os.environ.get('STATE_DIRECTORY')
    if not directory: return None
    file=Path(directory)/'atlas-series.json'
    state=read(root/'state.json',nbt=False)
    active=state['active']
    if active['folder']!=world.parent.parent.name: return None
    current=[active['folder'],world.stat().st_ino]
    old={}
    if file.is_file() and not file.is_symlink() and file.stat().st_size<1024:
        try:
            old=json.loads(file.read_bytes())
            if not isinstance(old,dict): old={}
        except ValueError:
            pass
    prior=old.get('world')
    token=old.get('token')
    valid=isinstance(token,str) and re.fullmatch('[0-9a-f]{32}',token)
    if valid and current==prior: return token
    previous=state.get('previous') or {}
    promoted=(active.get('sha') and state.get('history',[])[-1:]==[active['sha']]
              and previous.get('folder') and isinstance(prior,list) and len(prior)==2
              and previous['folder']==prior[0] and current[0]!=prior[0])
    if not (valid and promoted): token=secrets.token_hex(16)
    with tempfile.NamedTemporaryFile(dir=directory,mode='w',delete=False) as out:
        json.dump(dict(world=current,token=token),out)
    os.replace(out.name,file)
    return token


def active_world(root):
    folder=read(root/'state.json',nbt=False)['active']['folder']
    if not re.fullmatch(r'generation-[a-z0-9_]+',folder):
        raise ValueError('invalid generation')
    return root/folder/'game/world'


current_traffic = None


def publish(root, url, credential):
    global current_traffic
    if not re.fullmatch(r'https://[a-z0-9.-]+/v1/world/snapshot',url):
        raise ValueError('expected HTTPS world endpoint')
    world=active_world(root)
    online = status()
    names = roster(world, online[0])
    traffic=Traffic(world)
    report=snapshot(world,online,names,traffic,current_traffic)
    if world!=active_world(root):
        return
    by_name = {name: uid for uid, name in names.items()}
    for player in report.get('players', []):
        texture = skin(by_name[player['name']])
        if texture:
            player['skin'] = texture
    series=map_series(root,world) if 'atlas' in report else None
    if world == active_world(root):
        upload(url,credential,report,series)
        current_traffic=traffic
        print('World refreshed. Places, events, finds:', *report['totals'],flush=True)


def upload(url, credential, report, series=None, timeout=15):
    token=credential.read_text().strip()
    req=Request(url, data=json.dumps(report,ensure_ascii=False,separators=(',',':')).encode(),method='PUT',
                headers={'Content-Type':'application/json','User-Agent':'Exilecraft-World/1',
                         'Authorization':'Bearer '+token})
    if series:
        req.add_header('X-Atlas-Series',series)
    with build_opener(Direct).open(req,timeout=timeout) as reply:
        if reply.status!=204:
            raise ValueError('world upload failed')


def position_frame(frame, now):
    """Explicit public fields only. An invalid frame cannot extend an old marker's lifetime."""
    stamp, online, rows = frame['observed'], frame['online'], frame['players']
    if (type(stamp) is not int or not 0 <= now-stamp <= 8 or not isinstance(online,list)
            or len(online)!=2 or not all(type(n) is int and 0<=n<=10000 for n in online)
            or not online[1] or not isinstance(rows,list) or len(rows)>min(online[0],12)):
        raise ValueError('invalid position frame')
    players = []
    names = set()
    for row in rows:
        name, dim, x, z = (row[k] for k in ('name','layer','x','z'))
        if (not isinstance(name,str) or not re.fullmatch(r'[A-Za-z0-9_]{1,16}',name) or name in names
                or not all(type(n) is int and abs(n)<=30000000 for n in (x,z))):
            raise ValueError('invalid position')
        names.add(name)
        if dim not in ROOTS:
            continue
        player = dict(name=name,layer=dim,x=x,z=z)
        profile = row.get('profile')
        if isinstance(profile,dict):
            level = profile.get('level')
            player['profile'] = dict(character=label(profile.get('character')),species=label(profile.get('species')),
                                     role=label(profile.get('role')),
                                     level=level if type(level) is int and 0<=level<=100000 else None)
        texture = row.get('skin')
        if isinstance(texture,str) and re.fullmatch('[0-9a-f]{32,64}',texture):
            player['skin'] = texture
        players.append(player)
    return dict(observed=stamp,online=online,players=players)


def publish_positions(root, url, credential, last):
    if not re.fullmatch(r'https://[a-z0-9.-]+/v1/world/snapshot',url):
        raise ValueError('expected HTTPS world endpoint')
    world=active_world(root)
    path=world.parent/'logs/exilecraft-players.json'
    if path.parent.is_symlink() or not path.is_file() or path.is_symlink():
        return last
    info=path.stat()
    signature=(path,info.st_ino,info.st_mtime_ns)
    if last==signature or info.st_size>16384 or time.time()-info.st_mtime>8:
        return last
    frame=position_frame(read(path,nbt=False),time.time())
    if world!=active_world(root):
        return last
    upload(url.removesuffix('snapshot')+'players',credential,frame,timeout=4)
    return signature


def watch_positions(root, url, credential, caravans=False):
    # Independent of slow chunk rendering. At most one request in flight, no backlog on failure.
    last = None
    warn_after = 0
    while True:
        try:
            if caravans:
                last=publish_traffic(current_traffic,root,url,credential,last,active_world,read,upload)
            else:
                last=publish_positions(root,url,credential,last)
        except Exception as error:
            if time.monotonic()>=warn_after:
                print('Caravan update skipped:' if caravans else 'Player update skipped:',type(error).__name__,flush=True)
                warn_after=time.monotonic()+60
            time.sleep(1)
        time.sleep(0.25)


if __name__=='__main__':
    root,url,key=sys.argv[1:]
    for caravans in (True,False):
        threading.Thread(target=watch_positions,args=(Path(root),url,Path(key),caravans),daemon=True).start()
    while True:
        try:
            publish(Path(root),url,Path(key))
        except HTTPError as error:
            print('World refresh skipped: HTTP',error.code,flush=True)
        except Exception as error:
            print('World refresh skipped:',type(error).__name__,flush=True)
        time.sleep(120)
