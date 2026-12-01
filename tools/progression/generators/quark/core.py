# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/quark is kept by hand now. A run on 30 Nov changed 3 files (122+/2- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/quark"), "generators/quark/core.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import json, os
REPO=_REPO
CORE=REPO+'/mods/exile-core/src/main/resources/data/exile_core/exile'
S=os.path.dirname(os.path.abspath(__file__))+'/'
q=[l.strip() for l in open(S+'quark_ids.txt')]
s=[l.strip() for l in open(S+'supplementaries_ids.txt')]
a=[l.strip() for l in open(S+'amendments_ids.txt')]
def dump(path,obj):
    with open(path,'w') as f: json.dump(obj,f,indent=2); f.write('\n')
NETHER=('crimson','warped')
def wood_act(i): return 4 if any(n in i for n in NETHER) else 0
fq={}
for i in q:
    n=i.split(':')[1]
    if n.endswith('_bookshelf'):
        fq[i]={"category":"shelf","value":4,"room":"study","act":wood_act(n)}
    elif n.endswith('_stool'):
        fq[i]={"category":"seat","value":2,"room":"any","act":0}
    elif n.endswith('_crystal_lamp'):
        fq[i]={"category":"lamp","value":3,"room":"any","act":4}
    elif n in('paper_lantern','paper_lantern_sakura'):
        fq[i]={"category":"lamp","value":2,"room":"any","act":0}
    elif n in('blaze_lantern',):
        fq[i]={"category":"lamp","value":3,"room":"any","act":4}
    elif n in('duskbound_lantern',):
        fq[i]={"category":"lamp","value":3,"room":"any","act":8}
    elif n=='tiny_potato':
        fq[i]={"category":"trophy","value":2,"room":"any","act":1}
    elif n in('glass_item_frame','glowing_glass_item_frame'):
        fq[i]={"category":"decor","value":1,"room":"any","act":0}
    elif n.startswith('potted_'):
        fq[i]={"category":"decor","value":1,"room":"any","act":0}
dump(CORE+'/furniture/quark.json', fq)
# supplementaries: extend the existing file
p=CORE+'/furniture/supplementaries.json'
fs=json.load(open(p))
fs.pop('supplementaries:candelabra_silver',None)   # not a block in 4.1.4
fs['supplementaries:clock_block']['act']=2        # needs a clock (gold, Act 2)
fs['supplementaries:hourglass']['act']=2          # gold
fs['supplementaries:notice_board']['act']=0       # paper and planks
fs['supplementaries:blackboard']['act']=0         # blackstone? see below
fs['supplementaries:blackboard']['act']=0  # recipe rewritten to deepslate (chalk on slate)
fs['supplementaries:statue']['act']=0             # clay and smooth stone
for i in s:
    n=i.split(':')[1]
    if n.startswith('flag_') or n=='flag':
        fs[i]={"category":"decor","value":1,"room":"any","act":0}
    elif n.startswith('bunting_') and not n.startswith('bunting_wall'):
        fs[i]={"category":"decor","value":1,"room":"any","act":0}
    elif n.startswith('awning_') :
        fs[i]={"category":"decor","value":1,"room":"any","act":0}
    elif n.startswith('candle_holder_'):
        fs[i]={"category":"lamp","value":2,"room":"any","act":1}
    elif n in('wind_vane',):
        fs[i]={"category":"decor","value":2,"room":"any","act":1}
    elif n in('hat_stand',):
        pass  # an entity, not a block
    elif n in('fire_pit',):
        fs[i]={"category":"stove","value":2,"room":"any","act":0}
    elif n in('present',) or (n.startswith('present_')):
        fs[i]={"category":"decor","value":1,"room":"any","act":0}
    elif n in('spider_head','enderman_head'):
        pass  # wave 3: spider head merged into tconstruct's; enderman head cut
    elif n in('urn',):
        fs[i]={"category":"decor","value":1,"room":"any","act":0}
    elif n in('copper_sconce','stone_lamp','deepslate_lamp','blackstone_lamp','end_stone_lamp','sconce_glow','sconce_green','sconce_ender','sconce_nether_brass'):
        act={'copper_sconce':0,'stone_lamp':0,'deepslate_lamp':1,'blackstone_lamp':4,'end_stone_lamp':8,'sconce_glow':1,'sconce_green':1,'sconce_ender':8,'sconce_nether_brass':4}[n]
        fs[i]={"category":"lamp","value":2,"room":"any","act":act}
    elif n in('rope_chandelier','rope_glow_chandelier','rope_soul_chandelier','rope_ender_chandelier'):
        pass
for gone in ('supplementaries:item_shelf','supplementaries:spider_head'):   # wave 3: cut / merged
    fs.pop(gone,None)
dump(p, fs)
fa={}
for i in a:
    n=i.split(':')[1]
    if '/' in n: continue
    if n in('skull_pile','skull_candle','skull_candle_soul'):
        fa[i]={"category":"trophy","value":2,"room":"any","act":0}
    elif n=='tool_hook':
        fa[i]={"category":"shelf","value":1,"room":"workshop","act":1}
    elif n in('hanging_flower_pot',):
        fa[i]={"category":"decor","value":1,"room":"any","act":0}
    elif n.startswith('ceiling_banner'):
        fa[i]={"category":"decor","value":1,"room":"any","act":0}
dump(CORE+'/furniture/amendments.json', fa)
# foods
dump(CORE+'/foods/quark.json', {
  "quark:crab_leg": {"calories": 160, "carbs": 0, "protein": 7, "fat": 1, "vitamins": 1, "tier": "raw", "group": "raw_fish", "poison": 0.1},
  "quark:cooked_crab_leg": {"calories": 260, "carbs": 0, "protein": 10, "fat": 2, "vitamins": 2, "tier": "campfire", "group": "cooked"},
  "quark:ancient_fruit": {"calories": 120, "carbs": 6, "protein": 0, "fat": 0, "vitamins": 8, "tier": "raw", "group": "fruit"}
})
dump(CORE+'/foods/supplementaries.json', {
  "supplementaries:candy": {"calories": 100, "carbs": 6, "protein": 0, "fat": 0, "vitamins": 0, "tier": "cooked", "group": "preserved"},
  "supplementaries:pancake": {"calories": 350, "carbs": 12, "protein": 3, "fat": 4, "vitamins": 1, "tier": "cooked", "group": "bread"},
  "supplementaries:sugar_cube": {"calories": 60, "carbs": 4, "protein": 0, "fat": 0, "vitamins": 0, "tier": "raw", "group": "preserved"}
})
print(len(fq), len(fs), len(fa))
