import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,re,collections,sys
CI=_IDX + '/'
J={'handcrafted':'handcrafted-neoforge-1.21.1-4.0.3','mcwfurnitures':'mcw-furniture-3.4.1-mc1.21.1neoforge','chipped':'chipped-neoforge-1.21.1-4.0.2','chiselsandbits':'chisels-and-bits-neoforge-21.1.40','framedblocks':'FramedBlocks-10.6.3','copycats':'copycats-3.0.11+mc.1.21.1-neoforge','everycomp':'everycomp-1.21-2.11.62-neoforge','createdeco':'createdeco-2.1.3','dndecor':'Design-n-Decor-1.21.1-2.2b','dndesires':'DnDesires-1.21.1-2.3a-BETA','createframed':'createframed-1.21.1-1.8.2','interiors':'interiors-1.21.1-neoforge-0.6.1','create_wooden_sails':'Create_Wooden_Sails-1.21.1-1.0','createharmonics':'createharmonics-neoforge-1.21.1-1.1.8','bits_n_bobs':'bits_n_bobs-2.3.5'}
def load(m): return json.load(open(CI+J[m]+'.json'))
COL='white|orange|magenta|light_blue|yellow|lime|pink|gray|light_gray|cyan|purple|blue|brown|green|red|black'
WOOD='oak|spruce|birch|jungle|acacia|dark_oak|mangrove|cherry|bamboo|crimson|warped|pale_oak'
def ids(d,ns):
  s=set(d.get('items',[]))|set(d.get('blocks',[]))
  for k in d.get('lang',{}):
    p=k.split('.')
    if p[0] in('item','block') and len(p)==3 and p[1]==ns: s.add(ns+':'+p[2])
  for sub in d.get('jarjar',{}).values():
    s|=ids(sub,ns)
  return {i for i in s if i.startswith(ns+':')}
def pat(i):
  p=i.split(':')[1]
  p=re.sub(r'(^|_)(%s)(_|$)'%COL,r'\1C\3',p)
  p=re.sub(r'(^|_)(%s)(_|$)'%WOOD,r'\1W\3',p)
  return p
