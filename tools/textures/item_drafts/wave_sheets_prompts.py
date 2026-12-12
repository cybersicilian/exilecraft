"""Writes the staged wave 1 and wave 2 sheets' prompts, cells and bind lists (docs/art/queue.md, 2026-12-11).

    python3 tools/textures/item_drafts/wave_sheets_prompts.py    # rewrite them under tools/textures/{item,block}_drafts

Item sheets get <sheet>_prompt.txt and <sheet>_cells.json (for item_drafts_bind.py); block sheets get <sheet>_prompt.txt
and <sheet>_bind.txt (the arguments of `block_faces.py --bind`). Edit the lists here, rerun, and redraw only sheets
whose drawing is still missing.
"""
import json, math, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from room_emblems import EMBLEMS
OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1]
ITEMS, BLOCKS = OUT / "item_drafts", OUT / "block_drafts"
ITEMS.mkdir(parents=True, exist_ok=True); BLOCKS.mkdir(parents=True, exist_ok=True)

ITEM_BODY = """Draw a sprite sheet of Minecraft-style pixel-art ICONS, as if each were a 16x16 item drawn by Mojang and enlarged with hard square pixels, in the style of the attached style guide. Flat pure magenta #FF00FF background everywhere, no grid lines, no labels, no text, no letters or numbers, no drop shadows. 5 columns by 4 rows (20 cells; any remaining cells empty magenta), every icon centred in its own equal cell and filling about 85% of it, none touching a neighbour.
Each icon is ONE whole object by itself (no hand, body or background), face on; a long thin thing lies on the diagonal. A bold silhouette that tells it apart from its neighbours, a one-pixel dark outline in its own darkest shade, light from the top left, 4 to 6 clear shades per material in clean clusters, no gradients, dithering or noise. Openings are a flat dark. Details few and at least two sprite pixels wide, so each still reads at 16x16. No magenta, pink or purple near the background colour.
{extra}Icons, left to right, top to bottom: {items}.
"""
BLOCK_BODY = """Draw a sheet of Minecraft BLOCK TEXTURES, each a 16x16 pixel-art tile enlarged with hard square pixels (every texture pixel one solid square, no detail smaller than one pixel), original designs in Mojang's vanilla block style: light from the top left, 4 to 6 flat shades per material in clumpy clusters, 1-pixel joints in the darkest shades, no gradients, no dithering, no noise, no outline round the tile, each tile designed to tile seamlessly with itself unless it is a machine face. One square 1024x1024 image. 5 columns by {rows} rows of SQUARE tiles, each tile filling its own equal cell except for an even gap, with flat pure magenta #FF00FF in the gaps between tiles and round the edge. Every tile is a completely filled square (no magenta inside a tile unless a tile below says so). No text, labels, numbers or grid lines.
COLOUR RULE: no magenta, pink or purple anywhere in a tile (use deep indigo-blue for anything violet).
{extra}Tiles, left to right, top to bottom, exactly one per cell:
{items}
"""

def slug(t):
    head = t.split(':')[0] if ':' in t else ' '.join(t.split()[:3])
    return ''.join(c if c.isalnum() else '_' for c in head.lower()).strip('_')

def item_sheet(name, note, cells, extra=""):
    assert len(cells) <= 20, name
    items = "; ".join(f"{i + 1} {d}" for i, (_, d) in enumerate(cells))
    (ITEMS / f"{name}_prompt.txt").write_text(note + "\n\n" + ITEM_BODY.format(extra=extra, items=items))
    (ITEMS / f"{name}_cells.json").write_text(json.dumps([[t, ""] for t, _ in cells], indent=1) + "\n")

def block_sheet(name, note, tiles, extra="", cut=()):
    assert len(tiles) <= 20, name
    rows = math.ceil(len(tiles) / 5)
    items = "\n".join(f"{i + 1} {d}" for i, (_, d) in enumerate(tiles))
    (BLOCKS / f"{name}_prompt.txt").write_text(note + "\n\n" + BLOCK_BODY.format(rows=rows, extra=extra, items=items))
    args = [name, "5"] + [t for t, _ in tiles] + (["--cut", *cut] if cut else [])
    (BLOCKS / f"{name}_bind.txt").write_text(" ".join(args) + "\n")

# Room emblems: textures/gui/room_emblem/<type>.png (RoomGlyphs.emblem), drawn 12 px on the card.
for i in range(0, len(EMBLEMS), 20):
    part = EMBLEMS[i:i + 20]
    item_sheet(f"room_emblems_{i // 20 + 1:02d}",
               f"Room emblems {i // 20 + 1} (docs/art/queue.md): each room type's emblem on the room card, drawn 12 px, in place of the stand-in item RoomGlyphs.EMBLEM_ITEMS names. Room types: {', '.join(k for k, _ in part)}.",
               [(f"exile_core:gui/room_emblem/{k}", f"{k.replace('_', ' ').title()}: {d}") for k, d in part],
               "These are emblems for kinds of room, read at 12 px: one simple, bold object each, very few details.\n")

PROFILE = "exile_tinkers:item/tool/parts/profile/"
GREY = "pure neutral grey metal (no hue at all), light to mid grey"
item_sheet("wave1_misc_01",
  "Wave 1 odds (docs/art/queue.md): the forging profiles (#2912, texture names provisional until its code lands; drawn grey, Tinkers tints them), rough citrine (#3260), the four signal wires (#3387), and the bud and seed-head stages of two dye flowers (#1781, after bloom_01).",
  [(PROFILE + "blade_straight", f"a straight double-edged blade with its tang, no hilt, on the diagonal, {GREY}"),
   (PROFILE + "blade_curved", f"a curved single-edged sabre blade with its tang, no hilt, on the diagonal, {GREY}"),
   (PROFILE + "blade_leaf", f"a leaf-shaped blade, widest past the middle, with its tang, no hilt, on the diagonal, {GREY}"),
   (PROFILE + "blade_broad", f"a short very broad cleaver-like blade with its tang, no hilt, on the diagonal, {GREY}"),
   (PROFILE + "plate_straight", f"a flat square armour plate with straight edges and two rivets, {GREY}"),
   (PROFILE + "plate_curved", f"a curved armour plate bowed outward like a shoulder guard, two rivets, {GREY}"),
   (PROFILE + "plate_leaf", f"a leaf-shaped armour plate with a raised midrib, {GREY}"),
   (PROFILE + "plate_broad", f"a wide rectangular armour plate with a rolled top edge, {GREY}"),
   ("exile_core:item/rough_citrine", "rough citrine: an uncut lump of golden-yellow quartz crystal with two clear pointed tips and a pale base"),
   ("exile_core:item/red_signal_wire", "a thin coil of fine red-insulated signal wire with a bright redstone fleck at its end (thinner than a power cable)"),
   ("exile_core:item/blue_signal_wire", "a thin coil of fine blue-insulated signal wire with a bright redstone fleck at its end"),
   ("exile_core:item/green_signal_wire", "a thin coil of fine green-insulated signal wire with a bright redstone fleck at its end"),
   ("exile_core:item/yellow_signal_wire", "a thin coil of fine yellow-insulated signal wire with a bright redstone fleck at its end"),
   ("exile_core:block/bloom/cornflower_bud", "a cornflower plant in bud: a thin green stem with narrow leaves and two closed blue-green buds (drawn as a Minecraft flower plant)"),
   ("exile_core:block/bloom/cornflower_seed", "a cornflower plant gone to seed: a thin stem with dry brown seed heads and pale tufts"),
   ("exile_core:block/bloom/lily_of_the_valley_bud", "a lily of the valley plant in bud: two broad green leaves and a stem of small closed green buds"),
   ("exile_core:block/bloom/lily_of_the_valley_seed", "a lily of the valley plant gone to seed: two yellowing leaves and a stem of small round orange-red berries"),
  ])
FLOWERS = [("dandelion", "dandelion"), ("poppy", "red poppy"), ("blue_orchid", "blue orchid"), ("allium", "allium"),
           ("azure_bluet", "azure bluet"), ("red_tulip", "red tulip"), ("orange_tulip", "orange tulip"),
           ("white_tulip", "white tulip"), ("pink_tulip", "pink tulip"), ("oxeye_daisy", "oxeye daisy")]
SEED = {"dandelion": "a round white dandelion clock of seeds", "poppy": "a round green-grey poppy seed capsule with a flat crown",
        "allium": "a round head of dry brown seed capsules", "oxeye_daisy": "a dry brown seed head with a few curled grey petals"}
cells = []
for k, n in FLOWERS:
    cells.append((f"exile_core:block/bloom/{k}_bud", f"a {n} plant in bud, drawn as the vanilla {n} flower plant but with its flower still a closed green bud tinged with its colour"))
    cells.append((f"exile_core:block/bloom/{k}_seed", f"a {n} plant gone to seed, drawn as the vanilla {n} flower plant but {SEED.get(k, 'with a dry brown seed pod where the flower was and drooping leaves')}"))
item_sheet("bloom_01",
  "Seasonal bloom 1 (#1781, docs/art/queue.md): bud and seed-head stages of the ten small vanilla dye flowers; bloom is vanilla's own texture. Drawn as flower plants on the cross model; texture names provisional until #1781's model override lands.",
  cells, "Each icon is a whole small flower plant as Minecraft draws flowers (stem, leaves, head), standing upright, no pot, no ground.\n")

# Wave 2: block faces.
ERAS = {
 "hearth": ("Hearth era, Acts 0-2: timber, wattle and daub, fired brick, rope and rawhide; lashings, pegged joints and soot",
   ["timber frame: dark oak beams in a square frame with pegged corner joints", "wattle and daub panel: pale clay daub with woven wattle showing at a crack",
    "fired brick wall: small orange-red bricks with dark mortar", "rope lashing: tan rope wound tightly round a wooden post",
    "rawhide panel: a stretched brown hide laced to a wooden frame", "sooty brick: fired brick blackened by smoke near the top",
    "plank deck: rough-sawn oak planks with iron nails", "clay hatch: a small arched clay door with a wooden latch",
    "thatch: golden straw thatch in sloping bundles", "pegged corner: two crossing beams with a round wooden peg",
    "stone footing: rough grey fieldstones in clay mortar", "ember grate: a dark iron grate over glowing orange coals"]),
 "mill": ("Mill era, Acts 3-5: oak frames, iron straps, brass fittings, riveted copper; rivets, banded hoops, painted lettering (shapes only, no letters)",
   ["oak frame with iron strap: an oak beam bound by a riveted iron strap", "riveted copper panel: warm copper sheet with a ring of rivets",
    "brass fitting: a polished brass flange with four bolts on dark iron", "banded hoop: oak staves bound with two iron hoops",
    "painted plank: oak planks with a broad red painted band (no letters)", "iron strap grid: iron straps crossing over oak",
    "copper pipe: a horizontal riveted copper pipe with a brass collar", "gear window: a round glass window showing a brass gear",
    "brass gauge: a round brass dial with a black needle", "iron hatch: a small riveted iron door with a brass handle",
    "oak floor: wide oak boards with iron nail heads", "copper corner: a riveted copper corner cap over oak"]),
 "foundry": ("Foundry era, Acts 6-7: steel plate, cast iron, glass gauges, pipe runs; bolted flanges, hazard paint, pressure dials",
   ["steel plate: grey steel plate with bolts at the corners", "cast iron panel: dark ribbed cast iron", "hazard stripe: yellow and black diagonal hazard paint on steel",
    "bolted flange: a thick steel pipe flange with six bolts", "glass gauge: a vertical glass sight tube in a steel frame showing orange liquid",
    "pressure dial: a round steel pressure dial with a red zone", "pipe run: two parallel steel pipes on brackets",
    "steel grille: a steel vent grille with dark slots", "steel hatch: a heavy steel access door with a wheel lock",
    "chequer plate: steel floor plate with raised diamond tread", "rust weld: steel plates joined by a dark weld seam", "furnace port: a cast iron port glowing orange inside"]),
 "star": ("Star era, Acts 8-10: ceramic, gilt conduit, crystal and light; inlay, glowing seams, no visible fasteners",
   ["white ceramic panel with a thin gilt inlay border", "gilt conduit: a gold conduit running across white ceramic", "crystal inlay: a pale cyan crystal set flush in ceramic",
    "glowing seam: two ceramic panels meeting at a cold cyan glowing seam", "ceramic tile: smooth ivory ceramic tiles with fine joints",
    "light panel: a frosted crystal panel glowing soft white", "gilt corner: a gold corner piece inlaid in ceramic",
    "star port: a round crystal port ringed in gold", "dark ceramic: deep navy ceramic with a gold hairline",
    "crystal lattice: a lattice of pale crystal rods", "ceramic vent: ceramic with a row of glowing slots", "gold filigree: fine gold scrollwork inlaid in navy ceramic"]),
}
for era, (desc, tiles) in ERAS.items():
    block_sheet(f"era_{era}",
      f"Formed-model texture sheet, {era} era (#2546, docs/multiblock-look-and-panels.md § eras): the faces formed multiblock models of this era draw from, never minecraft:block/* or a recolour. {desc}.",
      [(f"exile_core:formed/{era}/{slug(t)}", t) for t in tiles])

block_sheet("oritech_ports",
  "Oritech machine core port marks (#2971): one face mark for each port role, original, in the pack's brass and iron look. Texture names provisional (oritech:block/port_mark_<role>) until the core's model picks them up.",
  [("oritech:block/port_mark_item_in", "item input: a dark iron plate with a square brass hatch and an arrow-shaped notch pointing in (no letters)"),
   ("oritech:block/port_mark_item_out", "item output: the same iron plate with the hatch and notch pointing out"),
   ("oritech:block/port_mark_fluid_in", "fluid input: a dark iron plate with a round copper pipe mouth and a blue ring"),
   ("oritech:block/port_mark_fluid_out", "fluid output: the same plate with the copper pipe mouth and an orange ring"),
   ("oritech:block/port_mark_energy_in", "energy input: a dark iron plate with a brass terminal post and a red insulator"),
   ("oritech:block/port_mark_energy_out", "energy output: the same plate with the brass terminal post and a black insulator")])
block_sheet("electrolysis_cell",
  "Act 3 electrolysis cell (#2294): the cell's body is bronze (Ian, by card), with two electrodes in water or brine. Replaces the placeholder faces.",
  [("exile_core:block/electrolysis_cell_side", "side: a riveted bronze tank with a small glass window showing bubbling water"),
   ("exile_core:block/electrolysis_cell_top", "top: a bronze lid with two round electrode collars and a small vent"),
   ("exile_core:block/electrolysis_cell_rod", "electrode rod: a dark carbon rod with a copper clamp, seen from the side")])
block_sheet("coal_burner",
  "The coal burner (#917): Create's blaze burner shown as our coal burner through the resource pack. Texture names to confirm against Create's jar before binding (create:block/blaze_burner/*).",
  [("create:block/blaze_burner/block", "the burner basket's side: a squat cast iron coal brazier with vertical bars and glowing coals between them"),
   ("create:block/blaze_burner/block_top", "the basket's top: an iron grate over a bed of red-hot coal"),
   ("create:block/blaze_burner/coal_glow", "a close bed of coal, black lumps with orange glowing cracks"),
   ("create:block/blaze_burner/coal_hot", "the same coal bed blazing yellow-white, superheated")])
block_sheet("cannon_frame",
  "The Stellar Cannon frame (#3298): the three war engines' cores caged in tungsten. Texture names provisional (exile_frontier:block/cannon_frame_*), replacing oxidized chiseled copper, lodestone and sea lantern.",
  [("exile_frontier:block/cannon_frame_side", "side: a dark grey tungsten cage of thick bars with three small glowing cores behind it (amber, blue, red)"),
   ("exile_frontier:block/cannon_frame_top", "top: a tungsten ring mount with an empty round lens seat"),
   ("exile_frontier:block/cannon_frame_top_lens", "top with lens: the same ring mount holding a bright white-gold lens")])
block_sheet("sea_blocks",
  "Sea and coast blocks (#3348-#3351): black sand, manganese nodule, sargassum, giant kelp, glasswort. Texture names provisional (exile_wilderness:block/*) until the blocks are registered; the plants and the weed mat keep magenta as clear texels.",
  [("exile_wilderness:block/black_sand", "black sand: fine glittering black volcanic sand with a few dark grey grains"),
   ("exile_wilderness:block/manganese_nodule", "manganese nodule: a round lumpy black-brown nodule with concentric dull bands, on magenta"),
   ("exile_wilderness:block/sargassum", "sargassum: a floating mat of golden-brown branching weed with small round air bladders, gaps magenta"),
   ("exile_wilderness:block/giant_kelp", "giant kelp: one tall olive-brown kelp stalk with broad wavy blades and a round float, on magenta"),
   ("exile_wilderness:block/glasswort", "glasswort: short jointed succulent green stems turning red at the tips, on magenta")],
  cut=["exile_wilderness:block/manganese_nodule", "exile_wilderness:block/sargassum", "exile_wilderness:block/giant_kelp", "exile_wilderness:block/glasswort"])
block_sheet("end_eldritch",
  "The End restyled at Act 8 (#2380, docs/progression/eldritch-end.md): the outside palette, bruised violet (drawn deep indigo-blue per the colour rule), bone white, oil-slick iridescence and a cold glowing cyan; never a recolour of End stone. Texture names provisional (exile_frontier:block/eldritch/*).",
  [("exile_frontier:block/eldritch/bone_stone", "bone stone: chalky bone-white stone with faint ribbed growth lines"),
   ("exile_frontier:block/eldritch/bruised_stone", "bruised stone: deep indigo stone with darker blotches like bruises"),
   ("exile_frontier:block/eldritch/slick_stone", "slick stone: black glassy stone with oil-slick sheens of teal, gold and indigo"),
   ("exile_frontier:block/eldritch/cyan_vein", "veined stone: indigo stone cut by thin cold glowing cyan veins"),
   ("exile_frontier:block/eldritch/bone_bricks", "bone bricks: bone-white bricks set slightly out of line"),
   ("exile_frontier:block/eldritch/hanging_root", "hanging growth: pale bone tendrils hanging downward over indigo"),
   ("exile_frontier:block/eldritch/eye_stone", "eye stone: indigo stone with one round cold cyan pupil-like glow"),
   ("exile_frontier:block/eldritch/repeat_tile", "repeat tile: the same small bone-white spiral repeated in a grid on indigo, too many times")])
block_sheet("vehicle_parts",
  "Vehicle parts in pack woods and metals (#958): Steam 'n' Rails track ties for four pack woods, and Bells & Whistles door steps in four pack metals. Texture names provisional until #958's variants are registered.",
  [("railways:block/track/redwood_ties", "rail ties: three deep red-brown redwood sleepers under two steel rails"),
   ("railways:block/track/rubber_ties", "rail ties: three pale tan rubberwood sleepers under two steel rails"),
   ("railways:block/track/date_palm_ties", "rail ties: three fibrous light brown date palm sleepers under two steel rails"),
   ("railways:block/track/mango_ties", "rail ties: three golden-brown mango wood sleepers under two steel rails"),
   ("bellsandwhistles:block/tin_door_step", "door step: a pale silvery tin tread plate with a ribbed grip"),
   ("bellsandwhistles:block/zinc_door_step", "door step: a blue-grey zinc tread plate with a ribbed grip"),
   ("bellsandwhistles:block/bronze_door_step", "door step: a warm bronze tread plate with a ribbed grip"),
   ("bellsandwhistles:block/steel_door_step", "door step: a dark steel tread plate with a ribbed grip")])
print("ok")
