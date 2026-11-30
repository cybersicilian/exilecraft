import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, os, copy
REPO=_REPO
DP=REPO+'/datapacks/exile-progression/data'
Q=json.load(open(_IDX + '/Quark-4.1-489.json'))
S=json.load(open(_IDX + '/supplementaries-1.21.1-4.1.4-neoforge.json'))
def w(rel, obj):
    p=os.path.join(DP, rel); os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(obj, open(p,'w'), indent=2); open(p,'a').write('\n'); print('wrote', rel)
COIN='exile_commons:copper_coin'
# --- recipes ---
w('supplementaries/recipe/soap.json', {
  "neoforge:conditions": [{"type": "supplementaries:flag", "flag": "soap"}],
  "type": "minecraft:crafting_shapeless", "category": "misc",
  "ingredients": [{"tag": "c:buckets/water"}, {"tag": "c:dusts/potassium_hydroxide"}, {"tag": "c:dusts/potassium_hydroxide"}, {"tag": "c:foods/raw_pork"}],
  "result": {"id": "supplementaries:soap", "count": 4}})
pl=copy.deepcopy(Q['recipes']['quark:building/crafting/paper_lantern'])
pl['key']['G']={"item": "minecraft:torch"}
w('quark/recipe/building/crafting/paper_lantern.json', pl)
# --- loot ---
lt=Q['loot_tables']
f=copy.deepcopy(lt['quark:entities/forgotten']); f['pools']=f['pools'][:2]
w('quark/loot_table/entities/forgotten.json', f)
s=copy.deepcopy(lt['quark:entities/stoneling']); s['pools']=s['pools'][:1]
w('quark/loot_table/entities/stoneling.json', s)
GEAR=('_pickaxe','_sword','_axe','_shovel','_hoe','_helmet','_chestplate','_leggings','_boots','horse_armor')
def strip(table, drop=(), coin=None):
    t=copy.deepcopy(table)
    for p in t['pools']:
        out=[]
        for e in p['entries']:
            n=e.get('name','')
            if n.endswith(GEAR) or n in drop: continue
            if n=='minecraft:emerald' and coin:
                e=dict(e); e['name']=coin
            out.append(e)
        p['entries']=out
    return t
w('quark/loot_table/misc/monster_box.json', strip(lt['quark:misc/monster_box'], drop={'minecraft:diamond','minecraft:golden_apple','minecraft:book','minecraft:raw_gold'}))
w('quark/loot_table/misc/stoneling_carry.json', strip(lt['quark:misc/stoneling_carry'], drop={'minecraft:diamond','minecraft:golden_apple','minecraft:lapis_lazuli','minecraft:gold_ingot'}, coin=COIN))
sl=S['loot_tables']
w('supplementaries/loot_table/loot/urn_loot/uncommon.json', strip(sl['supplementaries:loot/urn_loot/uncommon'], coin=COIN))
w('supplementaries/loot_table/loot/urn_loot/rare.json', strip(sl['supplementaries:loot/urn_loot/rare'], drop={'minecraft:diamond','minecraft:lapis_lazuli','minecraft:raw_gold','minecraft:bundle','supplementaries:bomb'}, coin=COIN))
w('supplementaries/loot_table/loot/urn_loot/epic.json', strip(sl['supplementaries:loot/urn_loot/epic'], drop={'minecraft:diamond','supplementaries:bomb_blue'}, coin=COIN))
