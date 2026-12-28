"""Write deterministic 16px Hold block art and its data; --check reports drift."""
import argparse
import io
import json
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / 'mods/exile-wilderness/src/main/resources'
ASSETS = RES / 'assets/exile_wilderness'
DATA = RES / 'data/exile_wilderness'
outputs = {}
def put(path, data):
    outputs[path] = (json.dumps(data, indent=2) + '\n').encode()
def texture(name, rows, palette):
    assert len(rows) == 16 and all(len(row) == 16 for row in rows)
    image = Image.new('RGBA', (16, 16))
    image.putdata([palette[c] for row in rows for c in row])
    out = io.BytesIO(); image.save(out, format='PNG'); outputs[ASSETS / 'textures/block' / (name + '.png')] = out.getvalue()

# Interlocking shell ridges, and the open woven frame: deliberately different silhouettes.
texture('hold_shell', [
 '2233333333223333','2344444443234444','3455555534345555','4554445435455444',
 '5543334545543334','5432223455432223','4323332344323332','3234443233234443',
 '2345554322345554','3455445433455445','4543334544543334','5432223455432223',
 '4323332344323332','3234443233234443','2345554322345554','2233333333223333'],
 {'2':(115,107,102,255),'3':(160,150,138,255),'4':(197,188,173,255),'5':(226,217,200,255)})
texture('hold_frame', [
 '11....11....11..','22....22....22..','..11....11....11','..22....22....22',
 '11....11....11..','22....22....22..','..11....11....11','..22....22....22',
 '11....11....11..','22....22....22..','..11....11....11','..22....22....22',
 '11....11....11..','22....22....22..','..11....11....11','..22....22....22'],
 {'.':(0,0,0,0),'1':(172,139,94,255),'2':(110,83,56,255)})
for age in range(4):
    palette={'0':(67,76,66,255),'1':(100,119,87,255),'2':(143,157,108,255),
             '3':[(153,160,116,255),(181,190,122,255),(208,216,140,255),(237,234,166,255)][age]}
    texture('lamp_polyp_'+str(age), [
      '0011001100110011','0122101201221012','1233212312332123','1233212312332123',
      '0122101201221012','0011001100110011','1100110011001100','2210122101221012',
      '3321233212332123','3321233212332123','2210122101221012','1100110011001100',
      '0011001100110011','0122101201221012','1233212312332123','1233212312332123'], palette)
for name in ('hold_shell','hold_frame','lamp_polyp','dead_lamp_polyp'):
    put(ASSETS / 'models/item' / (name+'.json'), {'parent':'exile_wilderness:block/'+name})
    put(DATA / 'loot_table/blocks' / (name+'.json'), {'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'exile_wilderness:'+name}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
texture('dead_lamp_polyp', [
 '0011001100110011','0122101201221012','1233212312332123','1233212312332123',
 '0122101201221012','0011001100110011','1100110011001100','2210122101221012',
 '3321233212332123','3321233212332123','2210122101221012','1100110011001100',
 '0011001100110011','0122101201221012','1233212312332123','1233212312332123'],
 {'0':(57,59,56,255),'1':(78,80,74,255),'2':(99,100,93,255),'3':(124,124,112,255)})
for name in ('hold_shell','hold_frame','dead_lamp_polyp'):
    model={'parent':'minecraft:block/cube_all','textures':{'all':'exile_wilderness:block/'+name}}
    if name=='hold_frame': model['render_type']='minecraft:cutout'
    put(ASSETS / 'models/block' / (name+'.json'), model)
    put(ASSETS / 'blockstates' / (name+'.json'), {'variants':{'':{'model':'exile_wilderness:block/'+name}}})
variants={}
for age in range(4):
    name='lamp_polyp_'+str(age)
    put(ASSETS / 'models/block' / (name+'.json'), {'parent':'minecraft:block/cube_all','textures':{'all':'exile_wilderness:block/'+name}})
    variants['age='+str(age)]={'model':'exile_wilderness:block/'+name}
put(ASSETS / 'models/block/lamp_polyp.json', {'parent':'exile_wilderness:block/lamp_polyp_3'})
put(ASSETS / 'blockstates/lamp_polyp.json', {'variants':variants})
put(DATA / 'recipe/hold_frame.json', {'type':'minecraft:crafting_shaped','pattern':['S S',' S ','S S'],'key':{'S':{'tag':'c:rods/wooden'}},'result':{'id':'exile_wilderness:hold_frame','count':4}})
put(DATA / 'tags/block/hold_growth_frames.json', {'replace':False,'values':['exile_wilderness:hold_frame']})

def main():
    parser=argparse.ArgumentParser(); parser.add_argument('--check',action='store_true'); args=parser.parse_args()
    bad=[]
    for path, content in outputs.items():
        if args.check:
            if not path.exists() or path.read_bytes()!=content: bad.append(str(path.relative_to(ROOT)))
        else:
            path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(content)
    if bad: raise SystemExit('stale or missing: '+', '.join(bad))
    print(('checked ' if args.check else 'wrote ')+str(len(outputs))+' files')
if __name__=='__main__': main()
