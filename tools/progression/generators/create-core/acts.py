exec(open('rx.py').read())
import re
RULES=[ # (regex on id or tag, act) first match wins; highest specificity first
 (r'nether_star|starsteel',7),(r'echo|sculk|diamond',6),(r'netherite|cobalt|manyullyn|hepatizon',5),
 (r'ender_pearl|ender_eye|chorus|shulker|end_stone|purpur',5),
 (r'obsidian|netherrack|nether_brick|blaze|soul_|crimson|warped|ghast|magma|glowstone|quartz_ore|blackstone|basalt|steel|shroomlight|nether_wart|wither',4),
 (r'lapis|bronze|resonium|amethyst|verdigris|prismarine',3),
 (r'gold|golden|clock|lead\b|ingots/lead|nuggets/lead|plates/lead|silver|electrum|rose_gold|light_weighted',2),
 (r'iron|zinc|brass|redstone|comparator|observer|repeater|dispenser|dropper|piston|compass|hopper|minecart|rail|chain\b|minecraft:chain$|lantern|bucket|shears|tin\b|ingots/tin|lava|quartz|tripwire|lightning_rod|cast_iron|crossbow|daylight|target|note_block',1),
]
def base_act(x):
    for rx,a in RULES:
        if re.search(rx,x): return a
    return 0
MY=set(NS)
recipes={}
for j in JARS:
    d=load(j)
    for p,s in flat(d):
        for k,r in s.get('recipes',{}).items():
            if '/compat/' in k: continue
            conds=json.dumps(r.get('neoforge:conditions',[]))
            if 'neoforge:false' in conds: continue
            recipes[k]=r
def outs(r):
    res=r.get('results') or ([r['result']] if 'result' in r else [])
    return [x for x in refs(res,set()) if not x.startswith('#')]
def ins(r):
    I=refs({k:v for k,v in r.items() if k not in('results','result','type','neoforge:conditions','transitional_item','transitionalItem')},set())
    t=refs(r.get('transitional_item',r.get('transitionalItem',{})),set())
    return I-t
INF=99
act={}
def a(x):
    ns=x.lstrip('#').split(':')[0]
    if x.startswith('#') or ns not in MY: 
        if x in act: return act[x]
        return base_act(x)
    return act.get(x,INF)
changed=True
by={}
while changed:
    changed=False
    for k,r in recipes.items():
        I=ins(r); 
        for o in outs(r):
            if o.split(':')[0] not in MY: continue
            if o in I: continue
            v=max([a(i) for i in I if i!=o] or [0])
            if v<act.get(o,INF): act[o]=v; by[o]=k; changed=True
