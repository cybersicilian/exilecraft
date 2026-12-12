import sys,json
sys.path.insert(0,'tools/progression')
import trophies as t
W=str(__import__('pathlib').Path(__file__).resolve().parent)+'/'
SHAPE={"exile_tinkers:focus_crystal":"a focus crystal (a tall faceted crystal shard set upright in a small socket ring)",
"tconstruct:bow_limb":"a bow limb (one long curved arm of a bow lying on the diagonal, a notch at its tip)",
"tconstruct:large_plate":"a large plate (a broad, slightly curved square armour plate with riveted edges)",
"tconstruct:broad_axe_head":"a broad axe head (a wide crescent axe blade with its socket, no handle)",
"tconstruct:small_blade":"a small blade (a short dagger blade and its tang, no handle, on the diagonal)",
"tconstruct:hammer_head":"a hammer head (a heavy block hammer head with its socket, no handle)",
"tconstruct:broad_blade":"a broad blade (a long wide sword blade and its tang, no hilt, on the diagonal)"}
rows=[(x.part,x.material,x.name,x.flavor,x.dark,x.mid,x.light) for x in t.TROPHIES]
rows+= [("tconstruct:hammer_head","tolling_bell","Tolling Bell","The Tolling Ring's bell, cracked: a hammer head cast as a small bronze bell with one dark crack","3a2410","b0803a","f0d090"),
        ("tconstruct:broad_blade","dead_kings_bone","Dead King's Bone","The Dead King's thighbone, ground to an edge: old yellowed bone with a dark marrow line","2a2418","a89870","efe6c8")]
def sheet(name,rs,note):
    items="; ".join(f"{i+1} {n}: {SHAPE[p]}, made from {f[0].lower()+f[1:]}, in its own colours: dark #{d}, mid #{m}, light #{l}" for i,(p,mat,n,f,d,m,l) in enumerate(rs))
    txt=f"""{note}

Draw a sprite sheet of Minecraft-style pixel-art ITEM ICONS of Tinkers' Construct tool parts, as if each were a 16x16 item drawn by Mojang and enlarged with hard square pixels, in the style of the attached style guide. Flat pure magenta #FF00FF background everywhere, no grid lines, no labels, no text, no drop shadows. 5 columns by 4 rows (20 cells; any remaining cells empty magenta), every icon centred in its own equal cell and filling about 85% of it, none touching a neighbour.
Each icon is ONE loose tool part by itself, never a whole tool: the part's shape is named first and must read as that part. Each is a trophy taken from a boss, so its material looks like that boss (a stinger, a gimbal arm, a sculk tine), not like plain metal. A one-pixel dark outline in the part's darkest shade, light from the top left, 4 to 6 clear shades per material in clean clusters, no gradients, dithering or noise; one or two bright accents that are real parts (a glowing core, a crack, a rivet). Details few and at least two sprite pixels wide, so each still reads at 16x16. No magenta or pink near the background colour.
Icons, left to right, top to bottom: {items}.
"""
    open(W+name+'_prompt.txt','w').write(txt)
    json.dump([[f"{p.split(':')[0]}:item/tool/parts/{p.split(':')[1]}_exile_tinkers_{mat}",""] for p,mat,*_ in rs],open(W+name+'_cells.json','w'),indent=1)
sheet('trophies_01',rows[:20],"Trophy parts 1 (#3236, docs/art/queue.md): each boss trophy material's own part sprite, in place of the Tinkers recolour. Shapes and colours from tools/progression/trophies.py.")
sheet('trophies_02',rows[20:],"Trophy parts 2 (#3236, docs/art/queue.md): the rest of the boss trophy materials, including the Tolling bell and the Dead King's bone.")
print(len(rows))
