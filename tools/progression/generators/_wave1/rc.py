import json,sys,re
d=json.load(open("/home/user/content-index/"+sys.argv[1]+".json"))
pat=sys.argv[2] if len(sys.argv)>2 else ""
full="-f" in sys.argv
for k,r in sorted(d.get("recipes",{}).items()):
    if pat and not re.search(pat,k): continue
    if full: print(k, json.dumps(r)); continue
    s=json.dumps(r)
    ings=sorted(set(re.findall(r'"(?:item|tag|id|fluid)": "([^"]+)"',s)))
    print(k,"|",r.get("type"),"|",", ".join(ings))
