# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 64 files (3+/20- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/quark/datapack.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, os, copy
REPO=_REPO
DP=REPO+'/datapacks/exile-progression/data'
Q=json.load(open(_IDX + '/Quark-4.1-489.json'))
S=json.load(open(_IDX + '/supplementaries-1.21.1-4.1.4-neoforge.json'))
def w(rel, obj):
    p=os.path.join(DP, rel); os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(obj, open(p,'w'), indent=2); open(p,'a').write('\n'); print('wrote', rel)
COIN='exile_commons:garnet_bead'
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
# --- wave 2 ---
OFF={"neoforge:conditions": [{"type": "neoforge:false"}]}
for rid in ['quark/recipe/tweaks/crafting/utility/misc/dispenser_bow.json',      # uses a vanilla bow (gear rule)
            'quark/recipe/oddities/crafting/tiny_potato_no_heart.json',          # diamond or emerald
            'supplementaries/recipe/speaker_block.json',                         # emerald; the block is cut (redstone)
            'supplementaries/recipe/blast_armor_trim_smithing_template.json',     # trim template cut (gear rule)
            'supplementaries/recipe/blast_armor_trim_smithing_template_smithing_trim.json']:
    w(rid, OFF)
# Lye from wood ash (materials' request): leach ash with water. One way: nothing makes ash from lye.
w('supplementaries/recipe/lye_from_ash.json', {
  "type": "minecraft:crafting_shapeless", "category": "misc",
  "ingredients": [{"tag": "c:buckets/water"}, {"tag": "c:dusts/ash"}, {"tag": "c:dusts/ash"}, {"tag": "c:dusts/ash"}, {"tag": "c:dusts/ash"}],
  "result": {"id": "chemlib:potassium_hydroxide_dust", "count": 2}})
# Blackboard (first pass): cobbled deepslate for blackstone, so the chalk-on-slate surface is Act 0.
bb=copy.deepcopy(S['recipes']['supplementaries:blackboard']); bb.pop('fabric:load_conditions',None)
bb['key']['2']={"tag":"c:cobblestones/deepslate"}
w('supplementaries/recipe/blackboard.json', bb)
# Quark's potato, carrot and beetroot crates are off by config (FD's are the ones); disable their recipes outright too.
for c in ('potato','carrot','beetroot'):
    for sfx in ('', 'uncompress'):
        w(f'quark/recipe/building/crafting/compressed/{c}_crate{sfx}.json', OFF)
# --- wave 3: consolidation ---
# Pillars merged into Create's palette, mud pieces into Chipped, vertical planks (vanilla woods) into Chipped.
W3=[f'quark/recipe/building/crafting/stonevariants/{s}_pillar.json' for s in ('andesite','calcite','diorite','granite','dripstone')]
W3+=[f'quark/recipe/building/stonecutting/stonevariants/{s}_pillar_stonecutter.json' for s in ('andesite','calcite','diorite','granite','dripstone')]
W3+=['quark/recipe/building/crafting/mud_pillar.json','quark/recipe/building/stonecutting/mud_pillar_stonecutter.json',
     'quark/recipe/building/crafting/carved_mud_bricks.json','quark/recipe/building/stonecutting/carved_mud_bricks_stonecutter.json']
for wd in ('oak','spruce','birch','jungle','acacia','dark_oak','mangrove','cherry','bamboo','crimson','warped'):
    W3+=[f'quark/recipe/building/crafting/vertplanks/vertical_{wd}_planks.json', f'quark/recipe/building/crafting/vertplanks/vertical_{wd}_planks_revert.json']
for rid in W3: w(rid, OFF)
# Quark's tuff duplicates merge into vanilla's: the two vertical-slab stonecutting recipes take vanilla polished tuff.
QR=json.load(open(_IDX + '/Quark-4.1-489.json'))['recipes']
for rid in ('quark:building/stonecutting/vertslabs/polished_tuff_vertical_slab_stonecutter',
            'quark:building/stonecutting/stonevariants/tuff_brick_vertical_slab_polished_stonecutting'):
    r=copy.deepcopy(QR[rid]); r['ingredient']={"item":"minecraft:polished_tuff"}
    w('quark/recipe/'+rid.split(':',1)[1]+'.json', r)
# --- wave 3b: colour framework (frameworks.md, quark item 3) ---
# Bulk dyeing: Garnished's fan through dye fluid, input any colour of the set; Create's fan splashing back to the base.
COLS=['white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black']
SETS={  # set: (flag, dye-blow input, id pattern, splash result)
  'awning':        ('awning',        {"tag":"supplementaries:awnings"},  'supplementaries:awning_{}',        'supplementaries:awning'),
  'bunting':       ('bunting',       {"tag":"supplementaries:buntings"}, 'supplementaries:bunting_{}',       'supplementaries:bunting_white'),
  'flag':          ('flag',          {"tag":"supplementaries:flags"},    'supplementaries:flag_{}',          'supplementaries:flag_white'),
  'present':       ('present',       {"tag":"supplementaries:presents"}, 'supplementaries:present_{}',       'supplementaries:present'),
  # the candle-holder tag also holds soul, ender and cupric holders, which are not dye colours: list the dyed set
  'candle_holder': ('candle_holder', [{"item":"supplementaries:candle_holder"}]+[{"item":f"supplementaries:candle_holder_{c}"} for c in COLS],
                    'supplementaries:candle_holder_{}', 'supplementaries:candle_holder'),
}
for st,(flag,inp,pat,base) in SETS.items():
    cond=[{"type":"supplementaries:flag","flag":flag}]
    for c in COLS:
        w(f'supplementaries/recipe/dye_blowing/{c}/{st}.json', {"type":f"garnished:{c}_dye_blowing","neoforge:conditions":cond,
          "ingredients":[inp],"results":[{"count":1,"item":{"id":pat.format(c)}}]})
    src=[{"item":pat.format(c)} for c in COLS if pat.format(c)!=base]
    w(f'supplementaries/recipe/splashing/{st}.json', {"type":"create:splashing","neoforge:conditions":cond,
      "ingredients":[src],"results":[{"id":base}]})
