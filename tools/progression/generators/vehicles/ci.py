import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,sys,glob,os
IDX=_IDX
def load(name):
    f=[x for x in glob.glob(IDX+"/*.json") if os.path.basename(x).startswith(name)][0]
    return json.load(open(f))
def flat(d):
    yield d
    for s in d.get("jarjar",{}).values(): yield from flat(s)
def names(d):
    L={}
    for s in flat(d): L.update(s.get("lang",{}))
    return L
if __name__=="__main__":
    d=load(sys.argv[1]); ns=sys.argv[2] if len(sys.argv)>2 else None
    L=names(d)
    for s in flat(d):
        ids=sorted(set(s.get("items",[]))|set(s.get("blocks",[])))
        for i in ids:
            if ns and not i.startswith(ns+":"): continue
            n,p=i.split(":")
            nm=L.get(f"item.{n}.{p}") or L.get(f"block.{n}.{p}") or ""
            print(i, "|", nm)
