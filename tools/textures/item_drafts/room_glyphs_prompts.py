import json
W=str(__import__('pathlib').Path(__file__).resolve().parent)+'/'
G=[("oak_stairs","Quality: a sturdy wooden chair seen from the front-left, warm oak"),
("painting","Beauty: a small landscape picture in a gilt gold frame"),
("red_bed","Beds: a single red-blanketed bed with a white pillow, seen from the side"),
("barrel","Keeps: an oak barrel with iron hoops"),
("barrier","Lacks: a red circle crossed by a red diagonal bar"),
("packed_ice","Freezing: a pale blue block of ice with a white frost crack"),
("snowball","Cold: a single white snowflake with six arms"),
("light_blue_dye","Cool: a light blue thermometer with its bulb low"),
("orange_dye","Warm: an orange thermometer with its bulb half full"),
("blaze_powder","Hot: a bright orange-red flame"),
("iron_door","Air: a round iron vent grille with three slats"),
("iron_trapdoor","Clean: a square cloth air filter in an iron frame"),
("wheat","Crops: a sheaf of golden wheat ears"),
("bell","Town: a small brass town bell with a dark clapper"),
("iron_pickaxe","Workers: an iron pickaxe on the diagonal"),
("emerald","Market: a pair of brass merchant's scales holding a coin (no gem)"),
("iron_sword","Guard: an iron sword on the diagonal"),
("spyglass","Command: a brass spyglass, extended, on the diagonal"),
("iron_bars","Cell: a square of dark iron bars"),
("item_frame","Museum: an empty wooden display frame with a small brass label plate"),
("honey_bottle","Tavern: a wooden tankard with white foam"),
("white_bed","Bedroom: a white-blanketed bed with a wooden headboard"),
("gold_nugget","Shop: a small leather coin purse with a gold coin"),
("golden_apple","Clinic: a white cloth bandage roll with a red cross"),
("lectern","Town hall: a wooden lectern with an open book"),
("skeleton_skull","Grave: a small grey headstone with a rounded top"),
("bowl","Dining: a wooden bowl of steaming stew with a spoon"),
("book","Library: a closed brown leather book with a gold clasp"),
("water_bucket","Bath: a wooden washtub of blue water"),
("wheat_seeds","Greenhouse: a green seedling in a clay pot"),
("honeycomb","Apiary: a straw bee skep"),
]
def sheet(name,rs,note):
    items="; ".join(f"{i+1} {d.split(': ',1)[1]}" for i,(it,d) in enumerate(rs))
    txt=f"""{note}

Draw a sprite sheet of Minecraft-style pixel-art ICONS, as if each were a 16x16 item drawn by Mojang and enlarged with hard square pixels, in the style of the attached style guide. They are drawn small (10 to 12 px) on a room card, so each must read at a glance: one simple, bold object, few details, every detail at least two sprite pixels wide. Flat pure magenta #FF00FF background everywhere, no grid lines, no labels, no text, no letters or numbers, no drop shadows. 5 columns by 4 rows (20 cells; any remaining cells empty magenta), every icon centred in its own equal cell and filling about 85% of it, none touching a neighbour.
Each icon is ONE whole object by itself, face on; a long thin thing lies on the diagonal. A one-pixel dark outline in its own darkest shade, light from the top left, 4 or 5 clear shades per material in clean clusters, no gradients, dithering or noise. No magenta or pink near the background colour.
Icons, left to right, top to bottom: {items}.
"""
    open(W+name+'_prompt.txt','w').write(txt)
    json.dump([[f"exile_core:gui/room_glyph/minecraft/{it}",""] for it,_ in rs],open(W+name+'_cells.json','w'),indent=1)
note="Room card glyphs {n} (docs/systems/hud.md row 8, DESIGN-CALLS 'The room card's defaults' 3, docs/art/queue.md): RoomGlyphs draws textures/gui/room_glyph/<item ns>/<item path>.png in place of the stand-in item each fact names (CoreRoomFacts, CommonsRoomFacts). The meaning of each: {m}."
sheet('room_glyphs_01',G[:20],note.format(n=1,m="; ".join(d.split(':')[0] for _,d in G[:20])))
sheet('room_glyphs_02',G[20:],note.format(n=2,m="; ".join(d.split(':')[0] for _,d in G[20:])))
print(len(G))
