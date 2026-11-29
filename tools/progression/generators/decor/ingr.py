from ix import *
def walk(o,out):
  if isinstance(o,dict):
    if 'item' in o and isinstance(o['item'],str): out.append(('i',o['item']))
    if 'tag' in o and isinstance(o['tag'],str): out.append(('t',o['tag']))
    for k,v in o.items():
      if k not in('result','results'): walk(v,out)
  elif isinstance(o,list):
    for v in o: walk(v,out)
