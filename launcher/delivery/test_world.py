from pathlib import Path
from tempfile import TemporaryDirectory
import requests
import secrets
from test_delivery import worker


def check(path):
    write=secrets.token_urlsafe(48)
    server=secrets.token_urlsafe(48)
    with worker(path,'launcher',server,world=write) as (publisher,player):
        site=player.endpoint.removesuffix('/v1/')
        put=site+'/v1/world/snapshot'
        auth={'Authorization':'Bearer '+write}
        anon=requests.Session()
        anon.verify=str(path/'cert.pem')
        snapshot=site+'/world/snapshot.json'
        assert anon.get(snapshot).json() is None
        assert 'Waiting for the first' in anon.get(site+'/world').text
        assert 'href="/world"' in anon.get(site+'/').text
        assert anon.post(site+'/world').status_code==405
        assert anon.get(put).status_code==405
        assert anon.get(site+'/world',headers={'Host':'unrelated.example'}).status_code==404
        assert anon.get(site+'/world/live.js').status_code==200
        report=dict(day=1,date=0,minute=800,distance=1250,online=[1,8],saved=1,weather='Clear',totals=[1,1,1],
            sites=[dict(name='Salt Bay',kind='Region',day=0)],events=[dict(day=-1,text='A bell rang.')],
            items=[dict(name='Granite',kind='Blocks',count=3)])
        for session in [publisher.session,player.session,anon]:
            assert session.put(put,json=report).status_code==403
        assert anon.put(put,json=report,headers={'Authorization':'Bearer '+server}).status_code==403
        assert anon.get(site+'/v1/host/release.json',headers=auth).status_code in (401,403)
        for unsafe in [dict(uuid='private'),dict(sites=[dict(x=123,name='Salt Bay',kind='Region',day=0)]),
                       dict(events=[dict(day=0,text='<script></script>')]),dict(weather='Fog')]:
            assert anon.put(put,json=report|unsafe,headers=auth).status_code==400
        assert anon.put(put,json=report,headers=auth).status_code==204
        assert anon.get(snapshot).json()['events']==report['events']
        html=anon.get(site+'/world/').text
        assert '1 Thaw' in html and 'Year 60' in html and 'Salt Bay' in html and 'Granite' in html and write not in html
        assert anon.head(site+'/world').status_code==200
        assert 'Waiting for the first map report' in html
        assert 'customElements.define' in anon.get(site+'/world/atlas.js').text
        pins=[[0,12,-5]]
        tiles=[[-16,0,1,'F'+'.'*255]]
        atlas=dict(pins=pins,tiles=tiles,limited=False)
        for bad in [dict(seed=123),dict(pins=[[1,2,3]]),dict(pins=pins*2),dict(pins=[[0,12,-5,'name']]),
                    dict(tiles=[[0,0,1,'<'*256]]),dict(tiles=[[0,0,1,'.'*256]]),
                    dict(tiles=[[0,0,2,'E'*256]]),dict(tiles=[[0,0,1,'E'*255]])]:
            assert anon.put(put,json=report|dict(atlas=atlas|bad),headers=auth).status_code==400
        assert anon.put(put,json=report|dict(atlas=atlas),headers=auth).status_code==204
        assert anon.get(snapshot).json()['atlas']==atlas
        html=anon.get(site+'/world').text
        assert '<explorer-map>' in html and 'data-jump="0"' in html and 'data-z="-5"' in html
        assert html.count('class="destination"')==1 and html.count('Salt Bay</b>')==1
        assert html.index('<explorer-map>')<html.index('id="finds"')<html.index('id="history"')
        assert 'aria-label="Places"' in html and 'aria-label="Search discoveries"' in html
        print('PASS world rendering, fallback, calendar boundaries, host and write isolation, private-field rejection')


if __name__=='__main__':
    with TemporaryDirectory() as d:
        check(Path(d))
