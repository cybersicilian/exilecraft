import json,sys
from collections import Counter
d=json.load(open("/home/user/content-index/"+sys.argv[1]+".json"))
print("=====",sys.argv[1], [m['id'] for m in d.get("mods")])
lang=d.get("lang",{})
for i in sorted(set(d.get("items",[]))|set(d.get("blocks",[]))):
    ns,p=i.split(":")
    n=lang.get(f"item.{ns}.{p}") or lang.get(f"block.{ns}.{p}")
    print(" ",i,"|",n, "| B" if i in d.get("blocks",[]) else "")
R=d.get("recipes",{})
print(" recipes:",len(R), Counter(r.get("type") for r in R.values()))
print(" loot:", [k for k in d.get("loot_tables",{}) if "blocks/" not in k])
wg=d.get("worldgen"); print(" worldgen:", list(wg) if wg else None)
print(" ents:", [k for k in lang if k.startswith("entity.")][:20])
print(" jarjar:", list(d.get("jarjar",{}).keys()))
