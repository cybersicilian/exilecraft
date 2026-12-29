"""Feed the actual Java probe's final JSON line through the public exporter and local HTTPS Worker."""
import json
import os
from pathlib import Path
import secrets
import sys
import tempfile
import requests

root = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(root/'launcher/delivery'), str(root/'server')]
from test_delivery import worker
from world_economy import project


def check(path, filings, contracts, inspect=False):
    world = secrets.token_urlsafe(48)
    report = dict(day=2, date=0, minute=800, distance=1250, online=[1,8], saved=1, weather='Clear', totals=[1,1,1],
                  sites=[dict(name='Salt Bay', kind='Village', day=1)], events=[], items=[],
                  atlas=dict(tiles=[[-16,0,1,'E'+'.'*255]], pins=[[0,-15,0]], limited=False))
    town = dict(id='private', name='Salt Bay', dimension='minecraft:overworld', x=-16, z=0, filings=filings,
                market=[dict(good='ore', stock=3.75, target=7, price=10)])
    raw = dict(day=2, towns=[town, dict(town, x=32, id='hidden')])
    e = report['economy'] = project(raw, report, {})
    assert len(e['finance']) == len(filings) and 'private' not in json.dumps(e)
    with worker(path, 'launcher', secrets.token_urlsafe(48), world=world) as (publisher, player):
        if inspect:
            import hashlib
            logo=(root/'pack/config/fancymenu/assets/exilecraft_logo.png').read_bytes()
            publisher.call("PUT", "native/exilecraft_logo.png", logo,
                           headers={"X-Content-SHA256": hashlib.sha256(logo).hexdigest()})
        site = player.endpoint.removesuffix('/v1/')
        session = requests.Session()
        session.verify = str(path/'cert.pem')

        def put(items):
            return session.put(site+'/v1/world/snapshot', json=report | dict(economy=e | dict(finance=items)),
                               headers={'Authorization':'Bearer '+world}).status_code

        rows = e['finance']
        for bad in [dict(market=1), dict(kind='constructor'), dict(desk=[1, 25, "name"]), dict(basket=[[3,1,0]]), dict(owner='private'), dict(terms=[['CALL','secret',1,1,1,3,False]])]:
            assert put([rows[0] | bad]) == 400
        assert put(rows*2)==400 and put(rows)==204
        html = session.get(site+'/economy?view=finance').text
        assert 'Filing Desk №1' in html and 'The Eternal Hoard' in html and "Formerly Lehman Brother's" in html and 'Widows’ Walk' in html
        assert session.get(site+'/world/snapshot.json').json()['economy']['finance']==rows
        print('PASS real Java filings → exporter → HTTPS Worker. Private fields and hidden markets rejected.', flush=True)
        extra = project(dict(day=2, towns=[dict(town, filings=contracts)]), report, {})['finance']
        assert len(extra)==len(rows) and put(extra)==204
        html = session.get(site+'/economy?view=finance&book=Options').text
        assert html.count('data-group="Options"')==2 and '10.00% promised for term' in html
        assert 'data-group="Commodities"' in html and 'Equity Basket' in html
        assert put([extra[-1] | dict(basket=[[1,2,0,"private"]])])==400
        print('PASS option chain, bond terms, commodity, index constituents and privacy', flush=True)
        if inspect:
            import subprocess
            subprocess.run(['node', inspect, site], check=True, env=dict(os.environ, CHAIN='1'))
            assert put(rows)==204
            subprocess.run(['node', inspect, site], check=True, env=dict(os.environ, CHAIN=''))


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as folder:
        lines = Path(sys.argv[1]).read_text().splitlines()
        check(Path(folder), json.loads(lines[-1]), json.loads(lines[-2].removeprefix('CONTRACTS ')),
              sys.argv[2] if len(sys.argv)>2 else None)
