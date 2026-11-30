"""Block ids and their state properties from every jar in a mods folder (assets/*/blockstates), as JSON.
Usage: python3 -I tools/decor/block_ids.py pack-run/client/mods OUT_DIR/blocks.json (#602)."""
import zipfile,sys,re,json,glob,os
out={}
for jar in glob.glob(sys.argv[1]+'/*.jar'):
    try: z=zipfile.ZipFile(jar)
    except Exception: continue
    for n in z.namelist():
        m=re.match(r'assets/([a-z0-9_]+)/blockstates/([a-z0-9_/]+)\.json$',n)
        if m:
            try: d=json.loads(z.read(n))
            except Exception: d={}
            props=set()
            for k in (d.get('variants') or {}):
                for kv in k.split(','):
                    if '=' in kv: props.add(kv.split('=')[0])
            for part in d.get('multipart') or []:
                w=part.get('when') or {}
                for k in (w.get('OR') or [w]):
                    props.update(k.keys())
            out[f'{m.group(1)}:{m.group(2)}']=sorted(props)
json.dump(out,open(sys.argv[2],'w'),indent=0)
print(len(out))
