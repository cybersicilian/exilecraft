from pathlib import Path
from tempfile import TemporaryDirectory
import json
import subprocess
import requests
import secrets
import time
from test_delivery import worker


def check(path):
    root=Path(__file__).resolve().parents[2]
    rules=json.loads((root/'mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/dimensions.json').read_text())['dimensions']
    expected={key:rule['scale'] for key,rule in rules.items()
              if not rule.get('exempt') and rule.get('centre')!='origin' and rule.get('shape')!='square'}
    script="import {globe} from './atlas.mjs';console.log(JSON.stringify(globe))"
    layers=json.loads(subprocess.check_output(['node','--input-type=module','-e',script],cwd=Path(__file__).parent))
    assert {key:v['scale'] for key,v in layers.items()}==expected|{'minecraft:overworld':1}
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
        dim='minecraft:the_nether'
        layer=dict(tiles=tiles,pins=pins)
        layered=dict(tiles=tiles,pins=[],limited=False,layers={dim:layer})
        def send(a):
            return anon.put(put,json=report|dict(atlas=a),headers=auth).status_code
        for bad in [dict(layers={'minecraft:the_end':layer}),dict(layers={'minecraft:overworld':layer}),
                    dict(layers={dim:layer|dict(uuid='private')}),dict(pins=pins),
                    dict(layers={dim:layer|dict(tiles=[[0,0,1,'<'*256]])}),
                    dict(layers={dim:layer|dict(tiles=tiles*4096)}),dict(layers=[])]:
            assert send(layered|bad)==400
        assert send(layered)==204
        assert anon.get(snapshot).json()['atlas']==layered
        html=anon.get(site+'/world').text
        assert 'data-layer="minecraft:the_nether"' in html and 'Region · Nether' in html
        assert 'aria-label="Map Layers"' in html and 'value="exile_wilderness:core"' in html
        profile=dict(character='Salt Wind',species='Human',role='Cook',level=8)
        traveller=dict(name='Avery_7',layer=dim,x=-29,z=12,saved=int(time.time()),profile=profile,skin='c'*64)
        def locate(players):
            return anon.put(put,json=report|dict(atlas=layered,players=players),headers=auth).status_code
        for bad in [dict(uuid='private'),dict(name='<b>'),dict(x=2.5),dict(z=30000001),dict(layer='secret:cave'),
                    dict(saved=traveller['saved']+300),dict(y=15),dict(skin='http://bad'),dict(profile=profile|dict(level=-1)),
                    dict(profile=profile|dict(character='<script>')),dict(profile=profile|dict(uuid='private'))]:
            assert locate([traveller|bad])==400
        assert locate([traveller,traveller])==400
        assert locate([traveller])==204
        assert anon.get(snapshot).json()['players']==[traveller]
        html=anon.get(site+'/world').text
        assert 'data-filter="Players"' in html and 'Avery_7' in html and 'Nether · X -29 · Z 12' in html
        assert 'Salt Wind' in html and 'Human · Cook · Level 8' in html and 'textures.minecraft.net/texture/'+'c'*64 in html
        assert locate([traveller|dict(saved=1)])==204
        assert anon.get(snapshot).json()['players']==[] and 'Avery_7' not in anon.get(site+'/world').text
        assert locate([])==204
        for marks in [[['Invasion',-7,8]],[['Toll',-15,0]],[['Seat',-16,0,256]],
                      [['Private',-16,0]],[['Capital',-16,0,'secret']],[['Boundary',16,0]]]:
            assert send(layered|dict(marks=marks))==400
        assert send(layered|dict(marks=[['Seat',-16,0,52],['Invasion',-8,8]]))==204
        html=anon.get(site+'/world').text
        assert 'Seat banner' in html and 'data-filter="Marked"' in html and 'data-filter="Invasions"' in html
        both=atlas|dict(tiles=[[-16,0,1,'F'*256],[0,0,1,'F'*256]])
        for invalid in [[[0,[0]]],[[1,[256]]],[[1,[1024]]],[[1,[1,513]]],[[2,[0]]],
                        [[1,[1]],[1,[2]]],[[0,[1],'name']],[[1,[-1]]],[[1,['secret']]]]:
            assert send(both|dict(borders=invalid))==400
        assert send(atlas|dict(borders=[[0,[1]]]))==400
        assert send(layered|dict(layers={dim:layer|dict(borders=[])}))==400
        areas=[['Salt Bay','Kingdom of Salt','House Flint',14]]
        territory=dict(areas=areas,tiles=[[0,256]])
        assert send(both|dict(territory=territory))==204
        assert anon.get(snapshot).json()['atlas']['territory']==territory
        assert send(atlas|dict(territory=territory))==400  # spans fog
        assert send(atlas|dict(territory=territory|dict(tiles=[[0,256,1]])))==204
        assert send(layered|dict(layers={dim:layer|dict(territory=territory)}))==400
        for invalid in [dict(seed=1),dict(areas=areas*2),dict(areas=[['A','B','<script>',14]]),
                        dict(areas=[['A','B','C',0]]),dict(areas=[['A','B','C',1536]]),
                        dict(tiles=[[0,257]]),dict(tiles=[[0,512]]),dict(tiles=[[0,256,3,258]]),
                        dict(tiles=[[0,256],[0,256]]),dict(tiles=[[2,256]])]:
            assert send(both|dict(territory=territory|invalid))==400
        vassal=dict(title='Steading of Salt',ruler='Tarn',house='House Birch')
        war=dict(attacker='House Birch',defender='House Reed',role='Attack ally',cause='CLAIM',
                 goal='Steading of Fen',score=-30,seasons=4)
        profile=dict(ruler='Rana II',age=42,regions=3,legitimacy=95,members=4,founded=-5,
                     vassals=[vassal],wars=[war])
        details=territory|dict(areas=[areas[0]+[0]],profiles=[profile])
        assert send(both|dict(territory=details))==204
        assert anon.get(snapshot).json()['atlas']['territory']==details
        assert 'Close realm details' in anon.get(site+'/world').text
        for invalid in [dict(profiles=[]),dict(profiles=[profile,profile]),dict(areas=[areas[0]+[1]]),
                        dict(areas=[['Fen','Unclaimed',None,None,0]])]:
            assert send(both|dict(territory=details|invalid))==400
        for bad in [dict(uuid='private'),dict(ruler='<script>'),dict(legitimacy=101),dict(age=-1),
                    dict(vassals=[vassal|dict(x=12)]),dict(wars=[war|dict(score=-101)]),
                    dict(wars=[war|dict(role='Secret')]),dict(wars=[war|dict(goal='<html>')])]:
            assert send(both|dict(territory=details|dict(profiles=[profile|bad])))==400
        linked=profile|dict(governed=[0],personal=[0],family=[0],titles=2,houseTitles=3,realms=1,titledMembers=2,
            vassals=[vassal|dict(lands=[],age=26,regions=1,subtitles=0,legitimacy=90)],
            wars=[war|dict(attack=[0],defence=[],objective=[],alliesA=['House Salt'],alliesD=[])])
        assert send(both|dict(territory=details|dict(profiles=[linked])))==204
        for bad in [dict(governed=[]),dict(personal=[0,0]),dict(family=[1]),dict(titles='private'),
                    dict(vassals=[linked['vassals'][0]|dict(lands=[-1])]),
                    dict(wars=[linked['wars'][0]|dict(alliesA=['<html>'])]),
                    dict(wars=[linked['wars'][0]|dict(defence=[0])]),
                    dict(wars=[linked['wars'][0]|dict(objective=[1])])]:
            assert send(both|dict(territory=details|dict(profiles=[linked|bad])))==400
        lines=[[1,[512,1,272]]]
        assert send(both|dict(borders=lines))==204
        assert anon.get(snapshot).json()['atlas']['borders']==lines
        assert 'class="line-key"' in anon.get(site+'/world').text
        series='a'*32
        def survey(day,record,key=series):
            body=report|dict(atlas=record,saved=day+1,day=day,date=day,players=[traveller])
            assert anon.put(put,json=body,headers=auth|{'X-Atlas-Series':key}).status_code==204
            response=anon.get(snapshot)
            assert key not in response.text
            return response.json()['timeline']
        first=both|dict(territory=details|dict(profiles=[linked]),borders=lines)
        past=survey(1,first)
        assert len(past)==1 and survey(2,first)==past
        calm=linked|dict(wars=[],ruler='Ana')
        later=both|dict(territory=details|dict(profiles=[calm],areas=[['Salt Bay','Kingdom of Salt','House New',11,0]]))
        history=survey(4,later)
        assert len(history)==2 and history[0]==past[0]
        assert [event['kind'] for event in history[1]['events']]==['land','ruler']
        assert 'House Flint → House New' in history[1]['events'][0]['lines'][0]
        assert 'Rana II → Ana' in history[1]['events'][1]['lines'][0]
        assert len(survey(43,later))==3
        url=site+'/world/map.json?id='+past[0]['id']
        frame=anon.get(url).json()
        assert set(frame)=={'tiles','territory','borders'} and frame['borders']==lines
        assert frame['territory']['profiles']==[linked]
        assert anon.get(site+'/world/map.json?id=../current.json').status_code==404
        html=anon.get(site+'/world').text
        assert 'Territorial History' in html and 'aria-label="Play history"' in html
        assert 'aria-label="Playback speed"' in html
        assert 'Major events by survey' in html and 'House Flint → House New' in html
        subprocess.run(['node','test_map_events.mjs'],cwd=Path(__file__).parent,check=True)
        subprocess.run(['node','test_map_playback.mjs'],cwd=Path(__file__).parent,check=True)
        assert anon.get(url).headers['Cache-Control']=='no-store'
        assert len(survey(1,later,'b'*32))==1 and anon.get(url).status_code==404
        assert send(first)==204 and 'timeline' not in anon.get(snapshot).json()
        live=site+'/v1/world/players'
        strip=site+'/world/players'
        assert anon.get(strip).status_code==204
        marker={k:v for k,v in traveller.items() if k!='saved'}
        def feed(rows,online=1,**extra):
            frame=dict(observed=int(time.time()),online=[online,8],players=rows)|extra
            return anon.put(live,json=frame,headers=auth).status_code
        assert anon.put(live,json={}).status_code==403
        assert feed([marker],observed=1)==400 and feed([marker],seed=17)==400
        for bad in [dict(uuid='private'),dict(y=72),dict(saved=123),dict(layer='other'),dict(x=0.5),
                    dict(name='<b>'),dict(profile=profile|dict(level=-1))]:
            assert feed([marker|bad])==400
        assert feed([marker],0)==400 and feed([marker,marker],2)==400
        assert feed([marker])==204
        response=anon.get(strip)
        assert response.headers['Cache-Control']=='no-store' and 'Nether · X -29 · Z 12' in response.text
        assert 'Live · ' in response.text and 'Salt Wind' in response.text
        assert feed([marker|dict(x=-38,layer='minecraft:overworld')])==204
        assert 'Overworld · X -38 · Z 12' in anon.get(site+'/world').text
        assert anon.get(snapshot).json()['players'][0]['x']==-38
        assert feed([],0)==204 and anon.get(snapshot).json()['players']==[]
        assert 'Avery_7' not in anon.get(strip).text
        print('PASS native feed authentication, privacy, movement, layers and logout without a terrain upload')
        print('PASS map history, seasonal stops, privacy and world isolation')
        print('PASS world rendering, fallback, calendar boundaries, host and write isolation, private-field rejection')


if __name__=='__main__':
    with TemporaryDirectory() as d:
        check(Path(d))
