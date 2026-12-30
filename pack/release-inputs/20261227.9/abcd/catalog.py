"""Generate typed native inputs from the pinned mod recipes, pack overrides and existing gun plans."""
from inventory import *
def generate():
    q=json.dumps
    cfg=json.loads((REF/'pack/config/burnt_basic.json').read_text())
    assert cfg['grass_recovery'] and cfg['forest_recovery'] and not cfg['lightning_ignites']
    dims=','.join(map(q,cfg['disabled_dimensions']))
    recipes=[];guns=[];plans={}
    with zipfile.ZipFile(locate('nuclear-science')) as jar:
        for name in sorted(jar.namelist()):
            if '/recipe/fluiditem2item/' not in name or not name.endswith('.json'):continue
            if Path(name).stem not in ('thorianite_dust','dirt_from_irradiated_soil','coal_from_petrified_wood','cell_deuterium','cell_heavywater'):continue
            r=json.loads(jar.read(name))
            item,=r['iteminputs'];fluid,=r['fluidinputs']
            assert item['count']==r['output']['count']==1
            key=item['ingredient']
            src=key.get('item') or '#'+key['tag']
            station=Path(name).parent.name.replace('_','')
            recipes.append('new Leach('+','.join(map(q,[station,src,'#'+fluid['tag'],fluid['amount'],r['ticks'],int(r['usagepertick']),r['output']['id']]))+')')
    inactive={'cgs:potion_tank','cgs:item_launcher','cgs:grappling_hook','cgs:rocket_container','cgs:launcher_hook'}
    with zipfile.ZipFile(locate('cgs')) as z:
        registry=z.read(next(n for n in z.namelist() if n.endswith('/CgsAttachments.class')))
        for path in z.namelist():
            if path.endswith('.class'):
                raw=z.read(path)
                assert not any(key[4:].encode() in raw for key in inactive)
    for id in ['nailgun' ,'gatling','blazegun','launcher']:
        data=json.load(open(REF/f'datapacks/exile-progression/data/cgs/weapons/{id}.json'))
        plan=json.load(open(next(REF.glob('mods/**/gun_plans/cgs_'+id+'.json'))))
        assert plan['output']=='cgs:'+id and plan['fittings']
        plans[id]=plan
        g=data['general']; ammo=[];seats=[]
        assert not data['modules']['attachmentScreen']
        for name,r in data['ammoData'].items():
            p=r['projectile']; blast=p.get('explosion',{})
            ammo.append('new Round('+','.join(map(q,[name,p['damage'],p['speed'],p['life'],blast.get('radius',0),blast.get('damage',0),p.get('pierceLevel',0),p.get('gravity',False),blast.get('destroyBlocks',False),blast.get('knockback',0)]))+')')
        for slot,items in data['modules']['attachments'].items():
            items=[i for i in items if i['item'] not in inactive]
            assert all(i['item'][4:].encode() in registry for i in items)
            seats.extend('Map.entry('+q(i['item'])+','+q(slot)+')' for i in items)
        guns.append(q(id)+', new Weapon('+','.join(map(q,[id,g['maxAmmo'],g.get('ammoPerShot',1),g['rate'],g['reloadTime'],g['spread'],g['recoilAngle']]))+',List.of('+','.join(ammo)+'),Map.ofEntries('+','.join(seats)+'))')
    progress=json.load(open(next(REF.glob('mods/**/progression/guns.json'))))['entries']
    parts={e['id'][4:] for e in progress if e['id'].startswith('cgs:') and e['change'] not in ('merge','hide','cut')}
    parts-={s[4:] for s in inactive}|set(plans)|{'guano_block'}
    parts=','.join(map(q,sorted(parts)))
    assert len(guns)==4 and len(recipes)==5
    code=f'''package trial;
import java.util.*;
import static trial.Mechanics.*;
final class Catalog {{
    static final Set<String> PARTS=Set.of({parts});
    static final FireRules FIRE=new FireRules(Set.of({dims}),{int(cfg['player_distance'])},{int(cfg['collapse_chance'])},{int(cfg['forest_replant_chance'])});
    static final List<Leach> RECIPES=List.of({', '.join(recipes)});
    static final Map<String,Weapon> GUNS=Map.of({', '.join(guns)});
}}
'''
    (HERE/'native/Catalog.java').write_text(code.replace(', ', ',').replace('new Weapon','\n        new Weapon').replace('new Leach','\n        new Leach'))
    (HERE/'evidence/assembly.json').write_text(json.dumps(plans,indent=2))
if __name__=='__main__':generate()
