import sys,json
sys.path.insert(0,'/home/user/friendsgiving-mc-27/tools/progression')
import build
idx=build.load_index('/home/user/content-index')
fam=build.families_from_readme()['create-core']
print(fam)
out={ns:sorted(idx['ids'].get(ns,())) for ns in fam}
json.dump(out,open('allids.json','w'),indent=0)
for ns in fam: print(ns,len(out[ns]))
