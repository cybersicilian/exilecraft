import tomllib,sys
mine=tomllib.load(open(sys.argv[1],'rb')); dflt=tomllib.load(open(sys.argv[2],'rb'))
bad=0
def walk(a,b,path):
    global bad
    for k,v in a.items():
        if k not in b: print('MISSING',path+[k]); bad+=1; continue
        if isinstance(v,dict): walk(v,b[k],path+[k])
        else:
            if type(v)!=type(b[k]) and not (isinstance(v,(int,float)) and isinstance(b[k],(int,float))): print('TYPE',path+[k],v,b[k])
            elif v==b[k]: print('SAME (no change)',path+[k],v)
walk(mine,dflt,[])
print('bad',bad)
