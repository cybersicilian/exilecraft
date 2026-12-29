"""Public market boards from Commons' daily EconomyExport. Never publish the raw save."""
import json
import re

OVERWORLD = 'minecraft:overworld'
MAX_QUOTES = 2048
MAX_VALUE = 10**12


def price(n):
    return type(n) is int and 0 < n <= MAX_VALUE


def quantity(n):
    return type(n) in (float, int) and 0 <= n <= MAX_VALUE


def recent(path, day):
    """Only complete records from the bounded tail. A gap is never a zero price."""
    days = {}
    if not path.is_file() or path.is_symlink():
        return days
    with path.open('rb') as f:
        start = max(0, f.seek(0, 2) - 2*1024*1024)
        f.seek(start)
        lines = f.read(2*1024*1024).split(b'\n')
    for line in lines[int(start > 0):-1]:
        try:
            record = json.loads(line)
            stamp = record['day']
            if type(stamp) is int and day-6 <= stamp < day and isinstance(record['towns'], dict):
                days[stamp] = record['towns']
        except (ValueError, KeyError, TypeError, RecursionError):
            continue
    return days


def visible(atlas):
    for dim, layer in {OVERWORLD:atlas, **atlas.get('layers', {})}.items():
        for i, (x, z, step, ink) in enumerate(layer['tiles']):
            if step == 1 and len(ink) == 256:
                yield (dim, x//16, z//16), (i, ink)


KINDS = ('trail', 'road', 'river', 'train', 'barge')


def routes(raw, ids, markets):
    """Both endpoints must already have a public board. Do not include waypoints or accounts."""
    links = {}
    for link in raw.get('links', []):
        a, b = ids.get(link['a']), ids.get(link['b'])
        if a is None or b is None or a == b or markets[a]['layer'] != markets[b]['layer']:
            continue
        kind, length, capacity = link['kind'], link['length'], link['cargoPerDay']
        sea = link.get('sea', False)
        if (kind not in KINDS or type(length) is not int or not 0 < length <= 10**8
                or not quantity(capacity) or type(link['carries']) is not bool or type(sea) is not bool):
            continue
        key = tuple(sorted((a, b)))
        if key in links:
            continue
        if len(links) == 512:
            return list(links.values()), True
        links[key] = dict(a=a, b=b, kind=kind, length=length, capacity=capacity,
                          open=link['carries'], sea=sea, loads=[])
    budget = 1024
    for load in raw.get('shipments', []):
        a, b = ids.get(load['from']), ids.get(load['to'])
        if a is None or b is None:
            continue
        link = links.get(tuple(sorted((a, b))))
        if not link:
            continue
        good, sent, received = load['good'], load['units'], load['received']
        if not price(sent) or not quantity(received) or received > sent:
            continue
        if not re.fullmatch('[a-z][a-z0-9_]{0,47}', good):
            continue
        if not budget:
            return list(links.values()), True
        link['loads'].append([a, good, sent, received])
        budget -= 1
    return list(links.values()), False


def project(raw, report, history, ids=None):
    # A hall can differ from the village's discovery marker (e.g. an underground gate).
    # Use only the already public name of a nearby village on the same layer.
    atlas = report['atlas']
    tiles = dict(visible(atlas))
    markets, used = [], set()
    if ids is None:
        ids = {}
    remaining = MAX_QUOTES
    limited = False
    day = raw['day']
    for town in raw['towns']:
        x, z, dim = town['x'], town['z'], town['dimension']
        if type(x) is not int or type(z) is not int:
            continue
        key = dim, x//16, z//16
        if key not in tiles or key in used:
            continue
        index, ink = tiles[key]
        if ink[z%16*16+x%16] == '.':
            continue
        if not remaining or len(markets) >= 128:
            limited = True
            break
        layer = atlas if dim == OVERWORLD else atlas['layers'][dim]
        site = next((i for i, px, pz in layer['pins'] if report['sites'][i]['kind'] == 'Village'
                     and report['sites'][i]['name'] == town['name'] and (px-x)**2+(pz-z)**2 <= 96**2), None)
        quotes, goods = [], set()
        for item in town['market']:
            good = item['good']
            if not re.fullmatch('[a-z][a-z0-9_]{0,47}', good) or good in goods:
                continue
            stock, target, value = item['stock'], item['target'], item['price']
            if not (quantity(stock) and quantity(target) and price(value)):
                continue
            if not remaining:
                limited = True
                break
            series = []
            for d in range(day-6, day):
                prices = history.get(d, {}).get(town['id'])
                prior = prices.get(good) if isinstance(prices, dict) else None
                series.append(prior if price(prior) else None)
            quotes.append([good, stock, target, *series, value])
            goods.add(good)
            remaining -= 1
        if quotes:
            ids[town["id"]] = len(markets)
            markets.append(dict(layer=dim, tile=index, site=site, quotes=quotes))
            used.add(key)
    connections, truncated = routes(raw, ids, markets)
    return dict(day=day, markets=markets, routes=connections, limited=limited or truncated)


def add_economy(world, report, read, ids=None):
    folder = world/'exile'
    path = folder/'economy.json'
    try:
        if folder.is_symlink() or not path.is_file():
            return
        raw = read(path, nbt=False)
        if raw['version'] != 1 or raw.get('sample') or type(raw['day']) is not int or not 0 <= raw['day'] <= 10**7:
            return
        try:
            history = recent(folder/'economy-history.jsonl', raw['day'])
        except OSError:
            history = {}
        economy = project(raw, report, history, ids)
        # Leave room for the map under the Worker's existing 3.6 MB request limit.
        if len(json.dumps(report, separators=(',', ':')).encode()) + len(json.dumps(economy)) < 3570000:
            report['economy'] = economy
    except (OSError, ValueError, KeyError, TypeError, AttributeError, RecursionError):
        # A broken optional export must never interrupt map or player updates.
        return
