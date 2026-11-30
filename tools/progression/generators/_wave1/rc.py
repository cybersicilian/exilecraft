import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,sys,re
d=json.load(open(_IDX + "/"+sys.argv[1]+".json"))
pat=sys.argv[2] if len(sys.argv)>2 else ""
full="-f" in sys.argv
for k,r in sorted(d.get("recipes",{}).items()):
    if pat and not re.search(pat,k): continue
    if full: print(k, json.dumps(r)); continue
    s=json.dumps(r)
    ings=sorted(set(re.findall(r'"(?:item|tag|id|fluid)": "([^"]+)"',s)))
    print(k,"|",r.get("type"),"|",", ".join(ings))
