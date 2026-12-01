# Dyes

Ian, 2026-12-01: "Dyeing should overlap with plants and animal drops now, and of course, we'll want some of the cooler
dye systems from Terraria and dye slots as well as rare plants for dyes etc."

This page is the system. The roster, one row per source, mordant, effect dye and rare plant, is
[progression/dyes.json](progression/dyes.json), checked by `tools/progression/check_dyes.py` (it writes the readable
[progression/dyes.md](progression/dyes.md)) and turned into recipes, kinds, paints and biome tags by
`tools/progression/gen_dyes.py`. The work is umbrella [#1532](https://github.com/cybersicilian/exilecraft/issues/1532).

## Three layers of colour

1. **Plain colour stays the 16 vanilla dyes.** Blocks, wool, glass, banners, beds and everything else that has a colour
   still takes one of the 16 (`frameworks.csv` `mechanic:dye_framework`: by hand, in a cauldron of dyed water, or in
   bulk by fan). Colours beyond the 16 stay cut for blocks and items.
2. **Paint tints a placed block in place.** Any block of any mod, in one of the same 16 colours, plus two coats: Glow
   (drawn full bright) and Ghost (drawn only for someone holding a wrench or wearing goggles). This is Terraria's paint;
   see [Paint](#paint).
3. **Wearable dyes are a look on the body.** A wearable dye sits in a dye slot and changes how a worn piece is drawn:
   tinted, brightened, pearly, flowing, glowing, burning, starry. It colours no block or item and is never used up.
   This is Terraria's dye system, kept to what is worn.

## Every colour from plants and from animals

Each of the 16 dyes has a plant source and an animal source (the mixed colours, light grey, grey, light blue and
magenta, get theirs by mixing their parents, as in vanilla). Plants already gave every colour, from about 270 recipes
across vanilla, Farmer's Delight, Let's Do, Blooming Nature and the rest. Animals gave almost nothing: the ink sac,
bone meal and the booby's egg. New animal routes:

| Colour | Animal dyestuff | Note |
| --- | --- | --- |
| Red | cochineal (new), crimson mosquito blood sac, red starfish | cochineal is scale insects brushed off Blooming Nature's prickly pear cactus: the real carmine |
| Orange | orange starfish | |
| Yellow | bee pollen (Complicated Bees) | |
| Lime | slime ball | |
| Green | crocodile scute | its chestplate is cut, so the scute gains a job |
| Cyan | prismarine crystals, hemolymph sac | blue blood |
| Blue | blue starfish (and the booby's egg, already) | |
| Purple | sea urchin, purple starfish | urchin purple |
| Pink | coral fragments (Crabber's Delight) | |
| Brown | propolis, snail shell (millstone only) | bee glue was the old varnish brown |
| White | seashells (and bone meal, already) | crushed shell is chalk white |

Each new dyestuff works like a flower: one in the crafting grid makes one dye, and Create's millstone makes two. The
cutting board keeps the plant routes it already has. A source the grid already turns into something else (Spawn's snail
shell into bone meal) is millstone only, so no two recipes fight over one grid. Every generated recipe has a
`neoforge:item_exists` condition, so a mod leaving the pack drops its routes quietly.

The overlap runs both ways: the same things feed the dyes and their first job. Bee pollen and propolis come from the
apiary, starfish and urchins from rockpools and Naturalist's coasts, the blood sac from the mosquito you killed anyway,
cochineal from the prickly pear you farm for fruit.

## Dye slots

Five dye slots, one per worn row: head, chest, legs, feet and cape. The four body slots sit in a column between the
player preview and the vanity column (the preview narrows to make room), the cape's dye slot left of the cape. A dye in
a row colours whatever is drawn in that row: the vanity item if there is one, else the armour; the cape row colours
the cloak. A slot takes any of the 16 plain dyes (drawn as a tint) or a wearable dye. Dyes are not used up. Everyone
who can see the wearer sees the dyes (they travel with the vanity payload). Shift-clicking a dye from the bag puts it in
the first empty dye slot. Dye slots for other gear (the paraglider, Accessories slots, mounts and pets) come later
([#1538](https://github.com/cybersicilian/exilecraft/issues/1538)).

## Wearable dyes

One item, `exile_core:wearable_dye`, a small vial. Its kind is a data component (`exile_core:dye_kind`, an id in the
synced datapack registry `exile_core:dye_kind`), or for a blend, its colours. A kind is data: an English name, a
program (how it is drawn), a palette, an act, and for a status dye what it reads. Made in the crafting grid with a
glass bottle; any recipe made with a dye already trains Dyeing.

- **Mordanted dyes** (64): a plain dye, a mordant and a bottle. The mordants are chemistry's (#985): **alum** makes it
  Bright (fixed, lifted, saturated), **green vitriol** makes it Deep (saddened, heavier), **tannin** makes it Aged
  (warm, tea-stained), and ground **nacre** (a pearl, a nautilus shell, Alex's Caves pearl; tag `exile_core:nacre`)
  makes it Lustre (a pearly highlight that moves as you turn). Terraria's bright, black-and and silver-and dyes, with
  the pack's own mordants.
- **Blends**: two to four plain dyes and a bottle make a gradient up the body, feet to head, in grid order. Any
  combination, held as colours on the item. Terraria's flame and rainbow dyes, open-ended.
- **Effect dyes** (48): each made from one rare plant, one creature part or one boss's drop, with a bottle. Each has its
  own look, never repeated (the checker fails on two with the same program and palette). They span eighteen programs:

| Program | What it draws | Example |
| --- | --- | --- |
| glow | lit at full bright, breathing | Firefly Glow (firefly goop and wispbell), Echo (the Warden's catalyst) |
| flow | its palette flowing over the piece | Comb Jelly (rainbow jelly), Aurora (rimebloom) |
| ember | flame noise rising, lit | Cinderweave (cinderbloom), Soulflame (soulwick) |
| stars | drifting stars on dark | Star Shoal (cosmic cod), Voidmaw (the Void Worm's eye) |
| phase | see-through, flickering | Wraithveil (phantom membrane) |
| shade | near black with a rim of colour | Bogshade (nightsedge), Withered (a Nether Star makes four) |
| invert | the piece's colours inverted | Salt Mirage (mirage lily), Pigment Shift (Spawn's pigment shifter) |
| ooze | crawling blobs | Slug Trail (banana slug slime) |
| drift | grains streaming down | Dune Drift (dunebell) |
| frost | cold, with glinting rime | Rime (rimebloom), Floe (penguin feather) |
| sheen | metallic or iridescent shine | Dragonfly Wing, Gilt (gildleaf and gold), Shulker Sheen |
| status | its colour reads the wearer | Heartsblood (health), Fathom (depth), Four O'Clock (time of day), Shedskin (warmth), Roadrunner (speed) |

Plus the mordant programs (tint, bright, deep, aged, lustre) and blend. **Status dyes** are Terraria's hair dyes made
diegetic: in multiplayer you read a friend's health or warmth from their cloak across a field, with no HUD.

## Rare dye plants

Terraria's strange plants: eighteen rare flowers, one per biome, each one block (and its potted form), found in small
patches far apart, each the key to one or two effect dyes. They are lean: no crop, no growth stages, no seeds. Picked,
they are the dyestuff. They live in `exile_wilderness:dye_plant/<id>` biome tags. A plant whose pack biome is still
only designed (Fogwood, Blackmoss Fen, Heathmoor, Saltcrust Flats, Stormglass Erg, Sinkwater Karst, Banded Scarps,
Smokewater Hollows, Stonewood Barrens) grows in stand-in biomes of the same climate until its biome is built, then the
tag moves (rule 9: no hole).

| Ring | Plants |
| --- | --- |
| Wake (Act 0) | Pearlrush (Sedgemere), Gildleaf (Chalk Downs), Four O'Clock (Hazel Coppice) |
| Settling (Act 1) | Wispbell (Fogwood), Nightsedge (Blackmoss Fen), Prismheath (Heathmoor), Duskthorn (dark forest) |
| Frontier (Act 3) | Mirage Lily (Saltcrust Flats), Dunebell (Stormglass Erg), Weepwort (Sinkwater Karst), Ochrebloom (Banded Scarps) |
| Hardlands (Act 5) | Rimebloom (Smokewater Hollows), Brimstone Thistle (fumarole fields) |
| Outlands (Act 7) | Ghostbriar (Stonewood Barrens), Nightglory (the alpha islands) |
| Nether (Act 4) | Cinderbloom (basalt deltas), Soulwick (soul sand valley) |
| End (Act 8) | Starwort (End highlands) |

The Dyer (the townsfolk trade, #1525) buys rare dye plants and sells effect dyes from them, as Terraria's dye trader
does ([#1537](https://github.com/cybersicilian/exilecraft/issues/1537)). Every boss rung drops its own effect dye
([#1539](https://github.com/cybersicilian/exilecraft/issues/1539)); the Warden, Wither and Ender Dragon have theirs in
the roster.

## Paint

Ian, 2026-12-01: "Can we also extend this to paint as well?" Terraria's paint, with one rule from before: "if you're
going to support painting, it should be supported by every mod consistently" (frameworks.md). In-world painting was
cut because every system then covered only some blocks, so paint is built only if it reaches every way a block is
drawn ([#1554](https://github.com/cybersicilian/exilecraft/issues/1554), the spike, goes first). The build is
[#1555](https://github.com/cybersicilian/exilecraft/issues/1555); the roster's `paint` entry holds the numbers.

- **Made like the dyes.** A dye, a binder and a glass bottle make a pot of paint (32 blocks; its durability bar is the
  paint left). Binders come from both kingdoms again: an egg (tempera) or honeycomb (beeswax) from animals, the
  kitchen's plant oil from plants. In the crafting grid until the dye vat ([#1188](https://github.com/cybersicilian/exilecraft/issues/1188)).
- **Sixteen colours and two coats.** A paint is one of the 16 plain colours, drawn as a tint over the block's own
  texture, so it shows best on pale blocks (chalk, calcite, birch, white plaster). Wool, concrete and glass keep their
  crafted colours; paint is for everything that has no dyed form. The two coats:
  - **Glow Coat** (a glow ink sac or glow berries): the block is drawn at full brightness in the dark. It gives no
    light, so it marks a path or a sign without lighting a room.
  - **Ghost Coat** (a phantom membrane): the block is not drawn unless you hold a wrench or wear goggles, the same
    rule that shows wires behind facades. You still bump into it: hidden doors, unseen walls.
  A block holds one colour and either or both coats.
- **Few clicks.** Use a pot on a block to paint it. Sneak-use paints the block and its eight neighbours in the face
  you clicked (Terraria's roller). A pot in your off hand paints every block you place (Terraria's sprayer). Soap used
  on a painted block clears its paint and coats (the scraper). Breaking or replacing a block loses its paint; a state
  change such as a door opening keeps it.
- **Everyone sees it.** Paint is kept with the chunk and sent to every player who has it loaded.
- **How paint is drawn** (to be settled by #1554): a colour multiply where each painted block's quads are emitted, in
  both the vanilla mesher and Sodium's; block entity renderers (chests, signs, Create parts with Flywheel off) through
  a wrapped buffer, the same idea as the armour dyes; Create's Flywheel parts through their instance colour. Terrain
  takes no animated programs, so paint has no flowing or starry looks; those stay on what you wear.

The Dyer ([#1537](https://github.com/cybersicilian/exilecraft/issues/1537)) sells the sixteen paints too, as
Terraria's painter does.

## Drawing

A dyed piece is drawn by one core shader with a program switch. It reads the piece's own texture, takes its luminance,
and maps it through the dye's program and palette, so shading and detail survive. Palettes and the program come from
the kind; the time uniform animates flow, ember, stars, ooze, drift and frost; the view direction drives lustre,
sheen and frost glints; a status dye's colour is worked out on the client from the wearer's state each frame (health,
height, time of day, the climate's warmth, speed) and passed as the vertex colour. Render types are cached per
texture and kind. The armour layer and the cloak layer both route through it, and any armour model that draws through
the layer's buffer (Tinkers' included) is caught by wrapping the buffer for that piece. With an Iris shader pack in use,
custom core shaders are not safe, so a dyed piece falls back to a plain tint of the kind's first colour (animated and
glowing looks need shaders off). Build and checks: [#1535](https://github.com/cybersicilian/exilecraft/issues/1535).

## Where the work is

| Issue | What |
| --- | --- |
| [#1532](https://github.com/cybersicilian/exilecraft/issues/1532) | Umbrella |
| [#1533](https://github.com/cybersicilian/exilecraft/issues/1533) | Plant and animal dye routes (written) and cochineal |
| [#1534](https://github.com/cybersicilian/exilecraft/issues/1534) | Dye slots, the wearable dye item, its kinds and its recipes |
| [#1535](https://github.com/cybersicilian/exilecraft/issues/1535) | Drawing wearable dyes (shader, armour and cloak, Iris fallback, status dyes) |
| [#1536](https://github.com/cybersicilian/exilecraft/issues/1536) | The eighteen rare dye plants |
| [#1537](https://github.com/cybersicilian/exilecraft/issues/1537) | The Dyer buys rare plants and sells effect dyes |
| [#1538](https://github.com/cybersicilian/exilecraft/issues/1538) | Dye slots for the paraglider, Accessories, mounts and pets |
| [#1539](https://github.com/cybersicilian/exilecraft/issues/1539) | A signature dye from every boss |
| [#1554](https://github.com/cybersicilian/exilecraft/issues/1554) | Paint coverage spike: a tint on every way a block is drawn |
| [#1555](https://github.com/cybersicilian/exilecraft/issues/1555) | Paint: pot, roller, sprayer, soap, Glow and Ghost coats |
| [#985](https://github.com/cybersicilian/exilecraft/issues/985) | Mordants on cloth and blocks (the wearable side is here) |
| [#1188](https://github.com/cybersicilian/exilecraft/issues/1188) | The textile room's dye vat (wearable dyes move there when it is built) |
