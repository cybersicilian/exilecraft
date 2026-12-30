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


CHARTERS = set('HOARD VENTURE SHOP WORKSHOP FACTORY TRADER BANK COOP BROKER INSURER FUND INDEX EXCHANGE CORPORATION'.split())
NOTICES = set('CHARTER WAGES RETURN EATEN SALVAGE DISPUTE RUN DEFAULT LIQUIDATED DIVIDEND ELECTION EXPANSION EVENING MERGER RECOVERY AUDIT MARGIN WRIT LAPSED'.split())
DEEDS = set('CALL PUT FORWARD FUTURE BOND SOVEREIGN CONVERTIBLE MORTGAGE LOAN SHORT POLICY SWAP CREDIT SAVINGS CALAMITY WRIT'.split())
COUNTERS = set('fishmonger chandler smelter gem_dealer sawyer mason corn_factor greengrocer draper tanner collier victualler ironmonger glazier joiner stationer apothecary armourer importer'.split())
FIGURES = 'cash reserve income wages inputs fees debt dividends'.split()


def filings(town, day, goods):
    """Accept only typed issuer disclosures. Never copy extra fields or private parties."""
    def count(n, cap=MAX_VALUE):
        return type(n) is int and 0 <= n <= cap

    rates = {'BANK':25, 'COOP':40, 'HOARD':20, 'BROKER':40, 'EXCHANGE':50}

    def depth(q, size):
        if 'desks' not in q:
            return True
        levels = q['desks']
        if not isinstance(levels,list) or not 1 <= len(levels) <= 6:
            return False
        seen, prior, counts = set(), [None,None], [0,0]
        for level in levels:
            if not isinstance(level,list) or len(level)!=5:
                return False
            desk, bid, limit, units, rate = level
            if not (price(desk) and desk<=999999999 and count(bid,1) and price(limit)
                    and price(units) and units<=(512000000 if bid else size)
                    and price(rate) and rate in rates.values()):
                return False
            key = desk,bid,limit
            if key in seen or counts[bid]>=3:
                return False
            if prior[bid] is None:
                if limit != q['bid' if bid else 'ask']:
                    return False
            elif (limit>prior[bid] if bid else limit<prior[bid]):
                return False
            counts[bid]+=1
            prior[bid]=limit
            seen.add(key)
        return bool(counts[0])==bool(q['ask']) and bool(counts[1])==bool(q['bid'])

    def history(q, size):
        for field, limit, columns in (("daily",28,4),("premiums",8,6)):
            if field not in q:
                continue
            rows = q[field]
            if not isinstance(rows,list) or not 1 <= len(rows) <= limit:
                return False
            latest = day
            for r in rows:
                if not isinstance(r,list) or len(r)!=columns or not count(r[0],latest):
                    return False
                if field=="daily":
                    if not (price(r[1]) and price(r[2]) and count(r[3],min(size,r[2]))):
                        return False
                    latest = r[0]-1
                else:
                    if not (count(r[1],r[0]+120) and r[1]>r[0] and count(r[2],1)
                            and all(price(n) and n<=1_000_000 for n in r[3:]) and (r[2] or r[4]<=size)):
                        return False
                    latest = r[0]
        return ("daily" not in q or not q["tape"] or q["daily"][0][:2]==q["tape"][0][:2])

    def week(f):
        total = 0
        for q in (f['common'], f['preferred']):
            if 'weekCash' not in q:
                continue
            closes = q.get('daily', [])
            if (f['failed'] or not q['issued'] or not count(q['weekCash']) or not closes
                    or closes[0][0] != day or not any(row[0] == day-7 for row in closes)):
                return False
            total += q['weekCash']
        return total <= f['dividends']

    def quote(q, size):
        if not isinstance(q, dict) or set(q)-{'desks','daily','premiums','weekCash'} != {'bid', 'ask', 'issued', 'depth', 'tape'}:
            return False
        tape = q['tape']
        return (count(q['issued'], size) and count(q['depth'], size) and count(q['bid']) and count(q['ask'])
                and depth(q,size) and isinstance(tape, list) and len(tape) <= 7 and all(
                    isinstance(p, list) and len(p) == 4 and count(p[0], day) and price(p[1])
                    and price(p[2]) and p[2] <= size and count(p[3], 1) for p in tape) and history(q,size))

    def term(t):
        if not isinstance(t, list) or len(t) not in (7,8,9,10):
            return False
        kind, asset, units, strike, fee, end, signed = t[:7]
        if kind in ('CALL','PUT'):
            if (not isinstance(asset,str) or not re.fullmatch('[cp][1-9][0-9]{0,8}',asset) or asset=='p1'
                    or kind=='CALL' and not count(units,4 if asset.startswith('p') else 10)):
                return False
        if asset=='ground' and (kind!='MORTGAGE' or units!=1):
            return False
        if len(t)==8 and not (kind in ('LOAN','MORTGAGE') and signed is True and price(units)
                              and price(strike) and price(t[7]) and t[7]<units*strike):
            return False
        if len(t)==9:
            prepaid, opened=t[7:]
            if not (kind in ('LOAN','MORTGAGE') and isinstance(asset,str)
                    and (asset=='ground' or re.fullmatch('[cp][1-9][0-9]{0,8}',asset))
                    and price(units) and price(strike) and units*strike>=2 and count(prepaid,units*strike-1)
                    and count(opened,day) and count(end,opened+120) and end>day
                    and (prepaid >= units*strike*(day-opened)//(end-opened) if signed else not prepaid)):
                return False
        if len(t)==10:
            ask, paid, when = t[7:]
            if not (kind in ('BOND','SOVEREIGN','CONVERTIBLE') and signed is True
                    and count(ask,10**6) and count(paid,10**6) and count(when,day)
                    and (ask or paid) and (paid or not when)):
                return False
        return (isinstance(kind, str) and kind in DEEDS and isinstance(asset, str)
                and (kind != 'WRIT' or (asset in ('beads','ore','hunt') and units == 1 and price(fee) and price(strike)
                                        and strike >= 8 and fee*4 <= strike))
                and (kind != 'CALAMITY' or (asset in ('beads','cargo') and units == 1 and price(fee) and price(strike) and fee*4 <= strike))
                and (asset != 'hunt' or kind == 'WRIT')
                and (asset in ('beads','ground','hunt') or (kind=='CALAMITY' and asset=='cargo') or asset in goods or re.fullmatch('[cp][1-9][0-9]{0,8}', asset))
                and all(price(n) and n <= 10**6 for n in (units, strike, fee))
                and count(end, day + 120) and end > day and type(signed) is bool)

    def activity(f):
        if 'steward' in f and (f['kind'] != 'HOARD' or f['steward'] not in ('VELLUM','TITHE')):
            return False
        rows=f.get('events',[])
        if not isinstance(rows,list) or len(rows)>5:
            return False
        kinds={
            'SIGNED': DEEDS, 'EXERCISED': ('CALL','PUT','CONVERTIBLE','CREDIT'),
            'DELIVERED': ('FUTURE','FORWARD','WRIT'), 'RETURNED': ('SHORT','SAVINGS'),
            'DEFAULT': ('BOND','SOVEREIGN','SAVINGS','CONVERTIBLE','LOAN','MORTGAGE','FUTURE','SHORT'),
            'REPAID': ('BOND','SOVEREIGN','SAVINGS','CONVERTIBLE','LOAN','MORTGAGE'),
            'CLAIM': ('POLICY','CALAMITY'), 'DENIED': ('POLICY',), 'FIXED': ('SWAP',),
            'LAPSED': ('CALL','PUT','CREDIT','POLICY','CALAMITY','WRIT')
        }
        prior=day
        for item in rows:
            if not (isinstance(item,dict) and set(item)=={'day','kind','writer','result'} and
                    type(item['writer']) is bool and count(item['day'],prior) and
                    isinstance(item['result'],str) and isinstance(item['kind'],str) and
                    item['kind'] in kinds.get(item['result'],())):
                return False
            prior=item['day']
        return True

    def voyage(f):
        if 'voyage' not in f:
            return True
        a=f['voyage']
        if not (f['kind']=='VENTURE' and isinstance(a,dict) and
                set(a)-{'cover'}=={'result','day','award','wages','restitution','fee'} and count(a['day'],day)):
            return False
        result, award, fee = a['result'],a['award'],a['fee']
        if not (price(fee) and fee<=250000 and count(award,10**6) and count(a['wages']) and count(a['restitution'])):
            return False
        if 'cover' in a:
            c=a['cover']
            if not (result in ('CLEAR','PEST','RIVAL') and isinstance(c,dict)
                    and set(c)=={'bounty','limit','premium','paid','day'}
                    and count(c['day'],day) and c['day']>=a['day']
                    and price(c['bounty']) and 8<=c['bounty']<=10**6 and c['bounty']//2==award
                    and price(c['limit']) and price(c['premium']) and c['premium']<=10**6 and count(c['paid'])):
                return False
            lost=c['bounty']-c['bounty']//4-(award-a['wages'])
            covered=result!='PEST' and 4*c['premium']>=c['limit']
            if c['paid']!=(min(c['limit'],lost) if covered else 0):
                return False
        if result in ('LAPSED','LOST'):
            return award==a['wages']==a['restitution']==0
        return (result in ('REST','CLEAR','PRIZE','KIN','HEARING','ASSAY','QUARRY','PEST','RIVAL')
                and (max(4,2*fee)<=award<=500000 if result in ('CLEAR','PEST','RIVAL') else max(8,4*fee)<=award)
                and a['wages']==award//4 and a['restitution']==(award//3 if result=='KIN' else award//6 if result=='HEARING' else 0))

    def ownership(f):
        if 'meeting' in f:
            m=f['meeting']
            if (f['failed'] or not isinstance(m,list) or len(m)!=2 or not count(m[0],f['common']['issued'])
                    or not count(m[1],1) or not (m[0] or m[1])):
                return False
        if 'corporate' not in f:
            return True
        c=f['corporate']
        return (isinstance(c,list) and len(c)==2 and count(c[0],f['common']['issued'])
                and count(c[1],f['preferred']['issued']))

    def concession(f):
        if 'counter' not in f:
            return True
        a=f['counter']
        return (f['kind'] in ('SHOP','WORKSHOP','FACTORY','TRADER','CORPORATION') and isinstance(a,dict)
                and set(a)=={'shop','end','gross','earned'} and isinstance(a['shop'],str) and a['shop'] in COUNTERS
                and count(a['end'],day+7) and a['end']>=7 and count(a['gross']) and count(a['earned'])
                and a['earned']==a['gross']//20 and a['earned']<=f['income'])

    def harvest(a):
        sample=a['harvest']
        if (a['cause'] not in ('CROP','GRAIN') or not isinstance(sample,dict)
                or set(sample)!={'source','observed','before','after'}):
            return False
        source=sample['source']
        lag={'TOWN':0,'FIELD':1,'ANNAL':2}
        return (isinstance(source,str) and source in lag and count(sample['observed'],day)
                and sample['observed']==a['day']-lag[source] and sample['observed']>=1
                and quantity(sample['before']) and 2<=sample['before']<=1_000_000_000
                and quantity(sample['after']) and sample['after']<=sample['before']/2
                and (source!='FIELD' or (sample['after']>=1 and sample['before']%1==sample['after']%1==0)))

    def incident(a):
        if not isinstance(a,dict) or set(a)-{'harvest'} != {'cause','day','lost','paid'}:
            return False
        cause, lost, paid = a['cause'], a['lost'], a['paid']
        if not (count(a['day'],day) and count(lost) and count(paid,min(10**6,lost))):
            return False
        if 'harvest' in a and not harvest(a):
            return False
        if cause in ('FLOOD','TORNADO','WILDFIRE','WRECK'):
            return True
        if cause == 'LABOUR':
            return paid == 0 and 1 <= lost <= 63
        if cause == 'FREIGHT':
            return paid == 0 and lost > 0
        return paid == 0 and (cause == 'SACK' or (cause in ('CONTEST','WAR','PLAGUE','REVOLT','PARTITION','BEAST','LEAN','MILL','CROP','GRAIN','BASKET') and lost == 0))

    def shift(f):
        if 'shift' not in f:
            return True
        s=f['shift']
        desks={
            'BANKER':('BANK','HOARD','COOP'),
            'BROKER':('BANK','HOARD','BROKER','EXCHANGE'),
            'UNDERWRITER':('BANK','HOARD','BROKER','FUND'),
            'EDITOR':('BANK','HOARD','BROKER','EXCHANGE'),
            'ANALYST':('BANK','HOARD','BROKER','FUND')
        }
        return (isinstance(s,dict) and set(s)=={'role','day'} and count(s['day'],day)
                and isinstance(s['role'],str) and f['kind'] in desks.get(s['role'],())
                and ('charter' not in f or s['role']=='BANKER') and f['wages']>0
                and (s['role']!='EDITOR' or f['fees']>0))

    def ground(f):
        if 'ground' not in f:
            return True
        g=f['ground']
        if not (f['kind']=='HOARD' and isinstance(g,dict) and set(g)=={'active','end','turnover','gross','rent','ask'}
                and type(g['active']) is bool and count(g['end'],day+28) and count(g['turnover'])
                and count(g['gross']) and count(g['rent'],g['gross']//10) and count(g['ask'],10**6)):
            return False
        if g['end']==0:
            return g['active'] and not g['gross'] and not g['rent'] and g['ask']==8
        return day<g['end'] and g['gross']-10*g['rent']<=64*9

    def incidents(f):
        if 'incidents' not in f:
            return True
        log=f['incidents']
        return f['kind']=='HOARD' and isinstance(log,list) and len(log)<=4 and all(map(incident,log))

    def project_notice(f):
        if 'project' not in f:
            return True
        a = f['project']
        if f['kind'] != 'HOARD' or not isinstance(a, dict) or set(a)-{'trial'} != {
                'need','good','units','received','day','principal','interest','end','lender','status','repaid'}:
            return False
        allowed = {'FOOD': ('grain','produce','meals','fish','meat'), 'REPAIR': ('stone','timber'),
                   'ROAD': ('ingots','stone','create_parts'), 'TOOLS': ('tools',)}
        allowed.update(QUARANTINE=allowed['FOOD'], OUTFIT=allowed['TOOLS'])
        def trial():
            if 'trial' not in a:
                return True
            result=a['trial']
            return (a['need']=='OUTFIT' and a['received']>=1000 and isinstance(result,dict)
                    and set(result)=={'day','ore'} and count(result['day'],day)
                    and a['day']<result['day']<a['end'] and count(result['ore'],2) and result['ore'] in (0,2))
        return (isinstance(a['need'], str) and a['good'] in allowed.get(a['need'], ())
                and count(a['units'],12) and count(a['received'],a['units']*1000) and a['received'] > 0
                and count(a['day'],day) and count(a['end'],day+7) and a['end']==a['day']+7 and trial()
                and count(a['principal'],10**6) and count(a['interest'],a['principal']) and a['interest'] > 0
                and count(a['lender'],999999999) and count(a['repaid'],a['principal']+a['interest'])
                and ((a['status']=='FUNDED' and a['repaid']==0 and a['end']>day)
                     or (a['end']<=day and a['status']==('REPAID' if a['repaid']==a['principal']+a['interest'] else 'DEFAULT'))))

    def plant(f):
        if 'plant' not in f:
            return True
        a=f['plant']
        if not (isinstance(a,list) and len(a)==3 and f['kind'] in ('SHOP','WORKSHOP','FACTORY','VENTURE','TRADER')):
            return False
        scale,held,end=a
        return (count(scale,10) and scale>0 and count(held,1000005) and count(end,day+7)
                and ((held==0 and end==0) or (held>=6 and end>day and scale<10 and not f['failed'])))

    def transfer(f):
        if 'transfer' not in f:
            return True
        r=f['transfer']
        return (f['failed'] and f['id']!=1 and isinstance(r,dict)
                and set(r)=={'day','kind','principal','price','promised'}
                and count(r['day'],day) and r['kind'] in ('BOND','SOVEREIGN','CONVERTIBLE')
                and price(r['principal']) and price(r['price']) and price(r['promised'])
                and r['price']==(r['principal']*3+3)//4 and r['price']<=10**6
                and 0<r['promised']-r['principal']<=10**6)

    def batch(f):
        """The last ordinary shift is included in the cumulative accounts."""
        if 'batch' not in f:
            return True
        r=f['batch']
        if not (isinstance(r,dict) and set(r)=={'day','lots','bought','inputs','wages','sold','gross','rent'}
                and f['kind'] in ('SHOP','TRADER','FACTORY','WORKSHOP') and all(count(n) for n in r.values())):
            return False
        lots=r['lots']
        return (r['day']<=day and 1<=lots<=11 and r['bought']<=lots
                and r['bought']<=r['inputs']<=f['inputs'] and (r['bought']>0 or r['inputs']==0)
                and lots<=r['wages']<=min(14*lots,f['wages']) and r['sold']<=100
                and r['sold']<=r['gross']<=f['income'] and (r['sold']>0 or r['gross']==0)
                and r['rent']<=min((r['gross']+9)//10,f['fees']-lots))

    def recruitment(f):
        if 'recruitment' not in f:
            return True
        r=f['recruitment']
        return (f['kind'] in ('SHOP','WORKSHOP','TRADER','FACTORY','VENTURE') and f['fees']>0
                and isinstance(r,dict) and set(r)=={'posted','bonus','hired','wages'}
                and count(r['posted'],day) and count(r['bonus'],2) and r['bonus']>0
                and count(r['hired'],day) and count(r['wages'],f['wages'])
                and (r['wages']==r['hired']==0 or r['wages']>r['bonus'] and r['posted']<r['hired']<=r['posted']+7))

    def bridge(f):
        if 'bridge' not in f:
            return True
        link=f['bridge']
        a=f.get('advance')
        return (a and not f['failed'] and isinstance(link,list) and len(link)==2
                and count(link[0],10) and 2<=link[0]<a['promised'] and count(link[1],1)
                and a['promised']-a['principal']>1
                and any(term[:7]==['BOND','beads',1,link[0],1,a['due']+2,bool(link[1])]
                        for term in f['terms']))

    def advance(f):
        if 'advance' not in f:
            return True
        a = f['advance']
        return (f['kind'] in ('BANK','COOP','HOARD') and isinstance(a,dict)
                and set(a)=={'principal','promised','collected','due','impaired'}
                and count(a['principal'],1_000_000) and a['principal']>=2
                and count(a['promised'],a['principal']*3//2) and a['promised']>a['principal']
                and count(a['collected'],a['promised']-1) and price(a['due']) and a['due']<=day+14
                and type(a['impaired']) is bool and (a['impaired'] or not a['collected']))

    def probate(f):
        if "probate" not in f:
            return True
        fees = sum(f.get("desk", [])[4:])
        return f["kind"] in ("BANK","COOP","HOARD") and price(f["probate"]) and f["probate"] <= f["income"]-fees

    def desk(f):
        if 'desk' not in f:
            return True
        d = f['desk']
        return (f['kind'] in ('BANK', 'COOP', 'HOARD', 'BROKER', 'EXCHANGE') and isinstance(d, list)
                and len(d) in (3,5,6) and count(d[0]) and count(d[1], 100) and count(d[2], f['cash'])
                and (len(d)==3 or (price(d[3]) and d[3]==rates[f['kind']] and count(d[4],f['income'])
                and (len(d)==5 or count(d[5],f['income']-d[4]) and (not d[5] or f['kind'] in ('HOARD','BANK','COOP'))))))

    def basket(f):
        if 'basket' not in f:
            return True
        items = f['basket']
        if f['kind'] not in ('FUND', 'INDEX') or not isinstance(items, list) or len(items) > 63:
            return False
        ids = set()
        for lot in items:
            if not isinstance(lot, list) or len(lot) != 3:
                return False
            issuer, common, preferred = lot
            if not (count(issuer, 999999999) and issuer and issuer != f['id'] and issuer not in ids
                    and count(common, 10) and count(preferred, 4) and common + preferred):
                return False
            ids.add(issuer)
        return True

    rows = town.get('filings')
    if not isinstance(rows, list):
        return
    seen = set()
    accepted=[]
    for f in rows[:64]:
        if not isinstance(f, dict) or set(f) - {'basket','desk','project','incidents','corporate','counter','voyage','events','steward','plant','charter','proceeds','parent','advance','probate','ground','shift','meeting','transfer','bridge','recruitment','batch'} != set(FIGURES) | {
                'id', 'kind', 'news', 'newsDay', 'failed', 'common', 'preferred', 'terms'}:
            continue
        if (price(f['id']) and f['id'] <= 999999999 and f['id'] not in seen
                and isinstance(f['kind'], str) and f['kind'] in CHARTERS and (f['id'] == 1) == (f['kind'] == 'HOARD')
                and isinstance(f['news'], str) and f['news'] in NOTICES and count(f['newsDay'], day)
                and type(f['failed']) is bool and all(count(f[k]) for k in FIGURES)
                and ('parent' not in f or (price(f['parent']) and f['parent']<=999999999
                     and f['parent']!=f['id'] and f['kind'] not in ('HOARD','CORPORATION') and not f['failed']))
                and ('proceeds' not in f or (f['failed'] and f['id']!=1 and price(f['proceeds']) and f['proceeds']<=f['income']))
                and ('charter' not in f or (f['kind']=='BANK' and f['charter'] in ('FAMILY','CROWN'))
                     or (f['kind']=='COOP' and f['charter'] in ('GUILD','ORDER')))
                and (f["news"] != "EVENING" or (f["kind"] in ("FACTORY","WORKSHOP") and not f["failed"]
                     and f["wages"] >= 2 and f["fees"] >= 2 and f["inputs"] >= 1 and f["income"] >= 4))
                and batch(f) and recruitment(f) and transfer(f) and shift(f) and ground(f) and plant(f) and incidents(f) and project_notice(f) and advance(f) and desk(f) and probate(f) and basket(f) and quote(f['common'], 10) and quote(f['preferred'], 4) and week(f)
                and ownership(f) and concession(f) and voyage(f) and activity(f)
                and isinstance(f['terms'], list) and len(f['terms']) <= 12 and all(map(term, f['terms'])) and bridge(f)):
            seen.add(f['id'])
            accepted.append(f)
    # A single market can have one lease and at most one outstanding lien.
    record=next((f['ground'] for f in accepted if 'ground' in f),{})
    liens=[t for f in accepted for t in f['terms'] if t[1]=='ground']
    for f in accepted:
        if any(t[1]=='ground' for t in f['terms']) and (len(liens)!=1 or record.get('ask')!=0 or
                record.get('end',0)<=liens[0][5]):
            continue
        yield f


def project(raw, report, history, ids=None):
    # A hall can differ from the village's discovery marker (e.g. an underground gate).
    # Use only the already public name of a nearby village on the same layer.
    atlas = report['atlas']
    tiles = dict(visible(atlas))
    markets, used, finance = [], set(), []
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
            for filing in filings(town, day, goods):
                if len(finance) >= 96:
                    limited = True
                    break
                finance.append(dict(filing, market=len(markets)))
            markets.append(dict(layer=dim, tile=index, site=site, quotes=quotes))
            used.add(key)
    connections, truncated = routes(raw, ids, markets)
    result = dict(day=day, markets=markets, routes=connections, limited=limited or truncated)
    if finance:
        # Resolve directors only among the same town's accepted, visible
        # filings after applying the global cap. Never guess a missing charter.
        boards = {(f["market"], f["id"]) for f in finance if f["kind"] == "CORPORATION" and not f["failed"]}
        securities={(f["market"],f["id"]) for f in finance if not f["failed"]}
        for f in finance:
            # A nearby class with the same number is never a substitute for
            # an omitted underlying. Resolve only after the visibility cap.
            f["terms"]=[t for t in f["terms"] if t[0] not in ("CALL","PUT")
                        or (f["market"],int(t[1][1:])) in securities]
            if "parent" in f and (f["market"], f["parent"]) not in boards:
                del f["parent"]
        result["finance"] = finance
    return result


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
        budget = 3570000 - len(json.dumps(report, separators=(',', ':')).encode())
        if len(json.dumps(economy)) >= budget and "finance" in economy:
            # Drop optional time series first. Keep the latest observations
            # whenever they are still on the original transaction tape.
            for filing in economy["finance"]:
                for field in ("common","preferred"):
                    q = dict(filing[field])
                    q.pop("premiums",None)
                    q.pop("weekCash",None)
                    if "daily" in q:
                        q["daily"] = q["daily"][:1]
                    filing[field] = q
            economy["limited"] = True
        if len(json.dumps(economy)) >= budget and "finance" in economy:
            economy.pop("finance")
            economy["limited"] = True
        if len(json.dumps(economy)) < budget:
            report['economy'] = economy
    except (OSError, ValueError, KeyError, TypeError, AttributeError, RecursionError):
        # A broken optional export must never interrupt map or player updates.
        return
