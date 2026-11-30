import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import sys,json
sys.path.insert(0,_REPO + '/tools/progression')
import build
idx=build.load_index(_IDX)
fam=build.families_from_readme()['create-core']
print(fam)
out={ns:sorted(idx['ids'].get(ns,())) for ns in fam}
json.dump(out,open('allids.json','w'),indent=0)
for ns in fam: print(ns,len(out[ns]))
