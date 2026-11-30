import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import sys,json,pickle
sys.path.insert(0,_REPO + '/tools/progression')
import build
idx=build.load_index(_IDX)
pickle.dump(idx,open('idx.pkl','wb'))
for ns in ['tconstruct','mantle','apotheosis','apothic_enchanting','apothic_attributes','apothic_spawners','create_sa','creategoggles','bettercombat','firstaid','parcool','gravestone','ftbultimine']:
    s=sorted(idx['ids'].get(ns,()))
    print(ns,len(s))
    open(f'ids_{ns}.txt','w').write('\n'.join(s))
