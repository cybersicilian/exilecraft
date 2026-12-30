"""Check or refresh the Explorer's static copies of the game's 16 px sprites.

No image conversion, runtime file access or public record fields are needed.
The tiny generated module belongs in the Worker bundle alongside the four beads.
"""
import argparse
from base64 import b64encode
from html import escape
import json
from pathlib import Path
import re
import struct

ROOT=Path(__file__).resolve().parents[2]
COMMONS=ROOT/'mods/exile-commons/src/main/java/com/cybersicilian/exile_commons'
SPRITES=Path('mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites')
TARGET=ROOT/'launcher/delivery/desk_art.mjs'


def names(src,pattern):
    pairs=re.findall(pattern,(COMMONS/'finance'/src).read_text())
    if not pairs or len(set(k for k,v in pairs))!=len(pairs):
        raise ValueError("Ambiguous register titles in "+src)
    return json.dumps({k:escape(v) for k,v in pairs},ensure_ascii=False,separators=(',',':'))


def render(root):
    titles=names("Exchange.java",r'(?m)^        ([A-Z]+)\("([^"]+)"\)[,;]$')
    affiliations=names("Associations.java",r'([A-Z]+)\(Trade\.[A-Z]+,"([^"]+)"\)')
    source=(COMMONS/'client/DeskIcon.java').read_text()
    icons=re.findall(r'(?m)^    ([A-Z_]+)\("([a-z_/]+)","([A-Z_ ]*)"\)[,;]$',source)
    expected=set(json.loads(titles))
    kinds=(COMMONS/'finance/Contracts.java').read_text().split('enum Kind {')[1].split(';')[0]
    expected.update(k.strip() for k in kinds.split(','))
    data={}
    keys={}
    for name,path,codes in icons:
        body=(root/SPRITES/(path+'.png')).read_bytes()
        if body[:8]!=b'\x89PNG\r\n\x1a\n' or struct.unpack('>II',body[16:24])!=(16,16) or len(body)>4096:
            raise ValueError("Expected a 16 px sprite at "+path)
        key=name.lower()
        data[key]=b64encode(body).decode("ascii")
        for alias in [name,*codes.split()]:
            if alias in keys:
                raise ValueError("Duplicate sign "+alias)
            keys[alias]=key
    if expected-set(keys):
        raise ValueError("Missing art for "+str(sorted(expected-set(keys))))
    entries=",\n".join(f'  ["/economy/desk/{key}.png","{image}"]' for key,image in data.items())
    index=",\n".join(f'  ["{alias}","{key}"]' for alias,key in keys.items())
    return ('// Generated from DeskIcon and the commercial register by tools/finance/desk_art.py --write.\n'
            '// No player, settlement or transaction records. Source artwork belongs to the Ledger.\n'
            f'export const names={titles};\nexport const affiliations={affiliations};\n'
            f'const images=new Map([\n{entries}\n]);\nconst icons=new Map([\n{index}\n]);\n'+
            '''export const deskPaths=[...images.keys()];
export function deskImage(path){
  const data=images.get(path);
  return data?Uint8Array.from(atob(data),c=>c.charCodeAt(0)):null;
}
// Every symbol travels with visible words or a labelled control. Never take
// an image path from a market report, even for a locally named commodity.
export function seal(code){
  const key=icons.get(String(code).toUpperCase());
  return key?'<img class="deskSign" width="16" height="16" aria-hidden="true" alt="" src="/economy/desk/'+key+'.png">':"";
}
''')


def verify_served(session,site):
    from base64 import b64decode
    paths=re.findall(r'\["(/economy/desk/[a-z_]+.png)","([a-zA-Z0-9+/=]+)"\]',TARGET.read_text())
    assert len(paths)>20
    for path,data in paths:
        response=session.get(site+path)
        assert response.status_code==200 and response.headers['Content-Type']=="image/png"
        assert response.content==b64decode(data)
    path=site+paths[0][0]
    assert session.head(path).status_code==200 and session.post(path).status_code in (404,405)
    assert session.get(site+"/economy/desk/unknown.png").status_code==404
    print("PASS only the bundled public desk sprites, byte exact on local HTTPS",flush=True)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--assets",type=Path,default=ROOT)
    parser.add_argument("--write",action="store_true")
    flags=parser.parse_args()
    module=render(flags.assets)
    if flags.write:
        TARGET.write_text(module)
    if not TARGET.exists() or TARGET.read_text()!=module:
        raise SystemExit("Refresh the desk symbols with tools/finance/desk_art.py --write")
    print("PASS",module.count('  ["/economy/desk/'),"native Ledger sprites, all charter and instrument codes, public name parity")


if __name__=="__main__":
    main()
