import sys,json,pickle
sys.path.insert(0,'/home/user/friendsgiving-mc-27/tools/progression')
import build
idx=build.load_index('/home/user/content-index')
pickle.dump(idx,open('idx.pkl','wb'))
for ns in ['tconstruct','mantle','apotheosis','apothic_enchanting','apothic_attributes','apothic_spawners','create_sa','creategoggles','bettercombat','firstaid','parcool','gravestone','ftbultimine']:
    s=sorted(idx['ids'].get(ns,()))
    print(ns,len(s))
    open(f'ids_{ns}.txt','w').write('\n'.join(s))
