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

## Dye flowers by season

Written 2026-12-13, not compiled ([#1781](https://github.com/cybersicilian/exilecraft/issues/1781)). Twelve small
wildflowers show where they are in their year: bud, bloom, seed head. The stage is the flower's own local month
(`sky/LocalSeasons`, so the two hemispheres bloom half a year apart), read by one rule, exile-rules
`growth/BloomStage`: a flower blooms for its window, stands in seed for three months after, and is in bud the rest.

| Flower | Blooms (months) |
| --- | --- |
| Dandelion | Sowing to Haying |
| Tulips (red, orange, white, pink) | Sowing, Blossom |
| Allium, azure bluet | Blossom to Highsun |
| Lily of the valley | Blossom, Haying |
| Poppy, oxeye daisy, cornflower | Haying to Reaping |
| Blue orchid | Highsun to Cider |

- **Dye comes from blooms.** Picked in bloom a flower drops itself, as ever. Picked by hand in bud it drops nothing.
- **Seed comes from seed heads.** A seed head picked by hand drops nothing and sows up to two new plants on free
  ground within 2 blocks.
- **Shears lift a plant whole** at any stage, for moving a garden.
- No block state changes. The client swaps the model per place (Core `client/bloom/SeasonalFlowers`, the same shape
  as the swinging doors' wrapper, with the ModernFix on-demand hook); the server reads the same stage when the flower
  breaks (Core `world/bloom/Blooms`). Potted and tall flowers are untouched. Art: `textures/block/bloom/`.
- Owed: the look in a client with Sodium, and the measured chunk rebuild at a month's end against
  `docs/performance.md`. The other 91 Herbarium flowers have no bud or seed-head art yet.

## Dye slots

Nine dye slots, one per worn row: head, chest, legs, feet, cape, and since 3 Dec 2026 face, neck, waist and hands,
each beside its vanity place in every inventory (#1564). The four newer rows stand in a second pair of columns of the
strip, beside the armour rows (face by the head, neck by the chest, waist by the legs, hands by the feet); vanilla's
screen has no room for them and leaves them out. In the survival inventory they stand in a two-column strip right of the panel, each vanity place beside its
armour row with its dye on its right, the cape's pair last. With a backpack worn the same strip holds the four body
rows beside the body band, and the cape's pair sits in the band's free row under the crafting arrow and result. On
vanilla's inventory screen (rarely shown now) the four body slots sit in a column between the player preview and the
vanity column (the preview narrows to make room), the cape's dye slot left of the cape, and the recipe-book button
that stood over it is gone (the Ledger shows recipes). A dye in a row colours whatever is drawn in that row: the
vanity item if there is one, else the armour; the cape row colours the cloak. A slot takes any of the 16 plain dyes
(drawn as a tint) or a wearable dye. Dyes are not used up. Everyone who can see the wearer sees the dyes (they travel
with the vanity payload). Shift-clicking a dye from the bag puts one in the first empty dye slot. The dyes are kept in
the vanity attachment after the nine places (saves from before either change load into today's layout), and their slots follow the vanity
slots in each inventory menu, after the menu's own, so none of its indices move.

### Dyes on gear, companions and mounts

Since 10 Dec 2026 ([#1538](https://github.com/cybersicilian/exilecraft/issues/1538)) the dye goes on the thing itself
rather than a slot of its own, as Terraria dyes the pet and the mount:

- **Paraglider and Accessories pieces** (item tag `exile_core:takes_dye`: the paraglider, the Deku leaf, our own
  accessories and the visible Accessories and Curios slot tags). Right-click a dye (plain or a vial) onto the piece in
  the inventory to put it on; right-click the piece with an empty cursor to take it back, as a bundle gives up its
  items. One dye a piece, a new one swaps the old out, and the tooltip names it. The dye is the
  `exile_core:carried_dye` component (`vanity/dye/CarriedDye`), and the item renderer draws the piece in it wherever it
  shows (`mixin/vanity/ItemDyeMixin`): held, open overhead while gliding, dropped, in slots, and on the body when an
  accessory renderer draws the item. Accessories drawn with a model of their own are not dyed yet.
- **Companions and mounts**: use a vial on your own tamed animal or on a saddled mount and the whole creature is drawn
  in it, collar, saddle and armour too. A plain dye goes on the same way while sneaking, so a plain dye used normally
  still colours a collar or a sheep. Sneak-use with an empty hand takes it back; the dye drops when the creature dies.
  Kept in the `exile_core:companion_dye` attachment and sent to everyone who sees the creature
  (`vanity/dye/CompanionDye`, drawn by `mixin/vanity/CompanionDyeMixin`); a status dye reads the creature itself.

### Outfits

Three outfits, each a whole look: the nine places, their dyes and which rows are hidden (#2152). Three small tabs in
the strip's top cap, over the head row, show them by pips (one to three); the lit one is worn, and a click on another
swaps in one click. The worn outfit goes away whole and the other comes out; nothing passes through the bag, and
anything the body can't wear goes back to it as for any barred place. The unworn outfits stay in the vanity attachment
(`VanityItems`, keys `Outfits` and `Outfit`; old saves load as outfit one), so they survive death, relogs and sleeper
swaps, and the worn one travels with the vanity payload. An armour stand's kit swap (`gear/KitSwap`) trades the worn
outfit only.

## Mordants on blocks

The same salts work on placed blocks ([#985](https://github.com/cybersicilian/exilecraft/issues/985),
`vanity/dye/Mordanting`). Use a mordant on a placed block of one of the 16 colours (wool, carpet, concrete, concrete
powder, terracotta, glazed terracotta, stained glass and panes, candles) and it shifts the colour within the 16, one
mordant per block; the block keeps its state, and Dyeing trains (act `exile_core:mordant`). A colour the mordant does
not move is left alone and the mordant is kept.

| Mordant | Does | Shifts |
| --- | --- | --- |
| Alum | lifts | black to grey, grey to light grey, light grey to white, brown to orange, red to pink, purple to magenta, magenta to pink, blue and cyan to light blue, green to lime |
| Green vitriol | saddens | white to light grey, light grey to grey, grey to black, pink to red, magenta to purple, light blue and cyan to blue, lime and yellow to green (weld and iron make olive), orange and red to brown, brown to black (tannin and iron make ink) |
| Tannin | browns | yellow to orange, orange to brown, red to brown, pink to orange, lime to green |

So tannin then green vitriol takes a red wall to black, as the ink-makers did. Nacre has no block shift: its sheen is
drawn, and blocks take no drawn looks. Beds, banners and shulker boxes are left out (two halves or a block entity).
Paint on a block is lost when a mordant shifts it, as with any change of block. Unmordanted cloth does not fade (see
design-calls-dyes.md): builds stay as built. The loom and the dye vat have no mordant step: mordant the cloth once
it is placed (design-calls-dyes.md call 20).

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
- **Effect dyes** (81): each made from one rare plant, one creature part or one boss's drop, with a bottle, or
  dropped by a boss as the vial itself. Each has its
  own look, never repeated (the checker fails on two with the same program and palette). They span eighteen programs:

| Program | What it draws | Example |
| --- | --- | --- |
| glow | lit at full bright, breathing | Firefly Glow (firefly goop and wispbell), Echo (the Warden's catalyst) |
| flow | its palette flowing over the piece | Comb Jelly (rainbow jelly), Aurora (rimebloom) |
| ember | flame noise rising, lit | Cinderweave (ashpetal), Soulflame (soulwick) |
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
only designed grows in stand-in biomes of the same climate until its biome is built, then the tag moves (rule 9: no
hole). The nine that waited (Fogwood, Blackmoss Fen, Heathmoor, Saltcrust Flats, Stormglass Erg, Sinkwater Karst,
Banded Scarps, Smokewater Hollows, Stonewood Barrens) moved on 2026-12-01 (#1659); they keep their stand-ins as
second homes, as the Wake's plants keep theirs, since a palette-only biome shows only where its ground is shared.

| Ring | Plants |
| --- | --- |
| Wake (Act 0) | Pearlrush (Sedgemere), Gildleaf (Chalk Downs), Four O'Clock (Hazel Coppice) |
| Settling (Act 1) | Wispbell (Fogwood), Nightsedge (Blackmoss Fen), Prismheath (Heathmoor), Duskthorn (dark forest) |
| Frontier (Act 3) | Mirage Lily (Saltcrust Flats), Dunebell (Stormglass Erg), Weepwort (Sinkwater Karst), Ochrebloom (Banded Scarps) |
| Hardlands (Act 5) | Rimebloom (Smokewater Hollows), Brimstone Thistle (fumarole fields) |
| Outlands (Act 7) | Ghostbriar (Stonewood Barrens), Nightglory (the alpha islands) |
| Nether (Act 4) | Ashpetal (basalt deltas), Soulwick (soul sand valley) |
| End (Act 8) | Starwort (End highlands) |

Each plant is also an Alchemy ingredient ([#1585](https://github.com/cybersicilian/exilecraft/issues/1585)): one more
road into a brew its look or lore suggests, so none is dye-only. They key no new brews, since those brews already
exist (lean; README rule 13 gives later problems more roads), so each plant's verb is that brew's. Pearlrush leads to
Kelp, Gildleaf to Gilt oil, Four O'Clock (jalap, a purge) to Purging, Wispbell to Lantern, Nightsedge to Wary,
Prismheath (heather tea) to Hush, Duskthorn to Bramble, Mirage Lily to Mirage, Dunebell to Cool, Weepwort to Mending,
Ochrebloom (an ore-indicator plant) to Prospector's, Rimebloom to Frostward, Brimstone Thistle to Ember-hide,
Ghostbriar to Veil, Nightglory to Moonstep, Ashpetal to Smolder, Soulwick to Soulsight and Starwort to Mana flask IV (restores mana). The paths
are in `exile_wilderness/exile/alchemy_ingredients/dye_plants.json`, written by
`mods/exile-wilderness/tools/gen_dye_plant_alchemy.py`, which checks each road against the maps as written (a few of
the plant, ground, with the brew's own depth reagents). Run it with `--check` to verify every catalogue plant,
item and saved road against its assigned effect; rerun it without that flag when gen_alchemy.py moves a target node.

The Dyer (the townsfolk trade, #1525) buys rare dye plants and sells effect dyes from them, as Terraria's dye trader
does ([#1537](https://github.com/cybersicilian/exilecraft/issues/1537)). A Dyer sells the effect dyes of the plants
whose land holds the town (its centre in the plant's biome tag), each from its act, at 60 copper times one more than
the act; it buys every rare plant the town's act has opened, eight of each a day, at a third of that, paid from the
town's treasury. Its stock is `exile_commons/exile/profession_wares/dyer.json`, written by
`tools/progression/gen_dyes.py`. Every boss drops its own signature effect dye
([#1539](https://github.com/cybersicilian/exilecraft/issues/1539)). The Warden, Wither and Ender Dragon's are made from
their drops (sculk catalyst, Nether Star, dragon's breath); every other boss in the ledger drops 1-2 vials of its own
kind straight from its kill: a roster row with no source names the boss and the loot table its kill rolls (`drop`), and
the generator writes a vial table (`exile_core:boss_dyes/<dye>`) and a global loot modifier adding it there. A boss not
built yet rolls no table, so its vial waits for its fight. The boss's manifest slot reads `dye=exile_core:wearable_dye`
(`tools/textures/boss_drops.py`).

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
  you clicked (Terraria's roller), one use each, stopping when the pot runs dry; a dry pot leaves its glass bottle. A
  pot in your off hand paints every block you place (Terraria's sprayer). Soap (`#exile_core:soaps`, Supplementaries'
  soap in the pack) used on a painted block clears its paint and coats and is used up (the scraper). A colour replaces
  the colour; a coat adds to what is there. Each stroke is a splash of the colour and a soft sound; nothing goes to
  chat. Breaking or replacing a block loses its paint; a state change such as a door opening keeps it.
- **Everyone sees it.** Paint is kept with the chunk and sent to every player who has it loaded.
- **It moves with its block.** A piston's push or pull, a falling block (drawn painted while it falls), a Create
  contraption (carried through its save and put back where it assembles) and a Sable or Aeronautics ship (moved into
  its sub-level and back out) all keep the paint.
- **Drawn on every path** (see below). Terrain takes no animated programs, so paint has no flowing or starry looks;
  those stay on what you wear.

The Dyer ([#1537](https://github.com/cybersicilian/exilecraft/issues/1537)) sells the sixteen paints too (24 copper a
pot, four of each a day) and the two coats (60 copper, two a day), as Terraria's painter does.

### How paint is drawn

Settled by the spike ([#1554](https://github.com/cybersicilian/exilecraft/issues/1554)) and built in
[#1555](https://github.com/cybersicilian/exilecraft/issues/1555): `exile_core/paint`, with its mixins in `mixin/paint`
and `mixin/compat/{sodium,flywheel,create}`. Every path puts the tint on where a block's own quads or instances are
written, never by wrapping its baked model, so connected textures, FramedBlocks, Copycats and Chisels & Bits keep their
model classes. The tint itself is one class shared with the wearable dyes, `render/client/TintingConsumer` (a colour
multiply or a per-vertex recolour, with an optional light override, on single vertices, `putBulkData` and Sodium's
`VertexBufferWriter`).

**Kept and sent.** Paint is a chunk data attachment, `exile_core:paint`: a sparse map from a block's place in the chunk
to a packed int (colour, Glow, Ghost), saved with the chunk only when something in it is painted. NeoForge's attachment
sync sends the whole map when a player starts watching the chunk and each change after that (only the changed places);
the client's `PaintView` is fed from it and re-meshes what changed. The paint is cleared when a block becomes a
different block (`LevelChunk.setBlockState`), and kept through state changes and through a piston's moving block.

| Path | Where | Colour | Glow | Ghost |
| --- | --- | --- | --- | --- |
| Vanilla mesher | `ModelBlockRenderer.putQuadData` (each quad, with its position) writes through a tinting consumer; terrain only | yes | yes | yes: `SectionCompiler` skips the model and its cave-culling opacity; `Block.shouldRenderFace` draws the faces it uncovers |
| Sodium 0.8.13 | `BlockRenderer.renderModel` looks the block up; the quad `processQuad` hands to `bufferQuad` is recoloured and relit | yes | yes | yes: `ChunkBuilderMeshingTask` skips it; `BlockOcclusionCache.shouldDrawSide` |
| Block entity renderers | `BlockEntityRenderDispatcher.setupAndRender` gets a tinting buffer source and full light (vanilla and Sodium both draw world block entities there) | yes | yes | yes (not drawn) |
| Flywheel (Create's parts) | `ColoredLitInstance`, which every instance type a block's visual uses in the pack extends, holds the tint over its visual's own colour; reached through `collectCrumblingInstances` when Flywheel adds, updates or remakes a visual | yes | yes | yes (hidden) |
| Iris, Exile Lantern | the Sodium hooks stay in force (Iris writes its per-vertex data inside `bufferQuad`); Lantern multiplies by the vertex colour | yes | terrain emission implemented, awaiting a client check; other paths use lamplight | yes |
| Falling blocks | `FallingBlockRenderer.render` gets a tinting buffer source from the paint the entity carries (`exile_core:falling_paint`, synced) | yes | yes | yes (not drawn) |
| Create contraptions | the contraption's `VirtualRenderWorld` holds the carried paint; the vanilla mesher's `putQuadData` hook reads it there, and Flywheel's `BlockModelBuilder` reaches it through the wrapped getter Create meshes with | yes | yes | yes: its quads are dropped; when the reveal flips, each contraption carrying a Ghost re-meshes (`PaintContraptions`, #1597) |
| Block entities on a contraption | Create draws them through `BlockEntityRenderHelper.renderBlockEntities`, not the dispatcher; `compat/create/ContraptionBlockEntityPaintMixin` gives the same tinting buffer source and light, reading the paint from the contraption's render copy. With Flywheel on, the contraption makes their visuals itself, and `ContraptionVisualPaintMixin` paints each as it is made (#1597) | yes | yes | yes (not drawn) |
| Sable / Aeronautics sub-levels | a ship's blocks are real chunks of the level (its plot), meshed like any other, so the rows above draw them once the paint is there (#1597, below) | yes | yes | yes |

Seen in the full pack (Sodium 0.8.13, Iris with Exile Lantern, Create 6.0.10) with the `paint` tour of Exile Lens: a
painted calcite, a Create casing, a chest, a shaft and a cogwheel each show their colour, the Glow blocks stay lit at
night under Lantern, and the Ghost block is not drawn. Apple's OpenGL 4.1 has no Flywheel backend (`flywheel:instancing`
is "not available"), so on a Mac Create's parts take the block entity row; the Flywheel row is checked by compiling
and reading the code, and still wants a look on a machine with OpenGL 4.3 or later.

- **Re-meshing:** a paint change marks the block and its neighbours dirty (`LevelRenderer.setBlocksDirty`, which
  Sodium routes to its own rebuild), so only that section re-meshes (and the next one when the block is on its edge,
  for a Ghost's uncovered faces), and its Flywheel visual is queued for an update. The Ghost reveal is the wires'
  rule (`WireReveal.reveals`: a wrench in hand or goggles on); when it flips, only Ghost positions redraw.
- **Cost:** with nothing painted every hook stops at one read. With paint in the level, Sodium checks each section
  once (a set lookup) and looks a block up only in a painted section; unpainted sections cost nothing more. The vanilla
  mesher (unused with Sodium) looks up per quad.
- **Moving blocks:** a piston picks up the paint of every block it moves before any of them moves and sets it on each
  moving piston at its new place (the extending head takes none); the moving piston is a block entity, so it is drawn
  painted, and the paint stays when it settles. A falling block's entity takes the paint and puts it back where it
  lands. A Create contraption picks the paint up as it gathers its blocks, keeps it in its save under its own local
  positions, and puts it back on each block that assembles as the same block. Sable moves every block into or out of a
  sub-level through `SubLevelAssemblyHelper.moveBlocks` (Sable's own assembly and splits, Aeronautics' and Simulated's
  assembly and disassembly); Exile Compat's `sable.SablePaintMoveMixin` picks the paint up before any block moves and
  puts it on each block where it arrived. Sable sends a sub-level's chunks to a player itself, past the vanilla sender,
  so no chunk attachment went with them; `sable.SubLevelAttachmentSyncMixin` sends them right after (paint, and every
  other mod's chunk and block entity attachments). Plot chunks save their attachments, so the paint stays on a reload.
- **Left out:** no placed block stays unpaintable. The Create drawing paths and the Sable move and sync (#1597) are
  written and read, not yet seen in game. A block set over a piston's moving block in the middle of its move keeps the
  moved block's paint.
  Parts a block entity renderer draws outside its buffer source (its own GL calls, the end portal's shader) take no
  colour, though Ghost still hides them. Overlays stay as they are: the cracks, and the aim outline, which shows a
  Ghost's shape. Immersive Engineering's and Pantographs' wire spans are not blocks.
- **Glow under shaders (#1596):** with Iris, `compat/iris/BlockRendererGlowMixin` hands each quad of a Glow block to
  Iris's per-vertex block id (`VertexEncoderInterface.overrideBlock`) as the block's own id plus 20000, and clears it
  when the block is done. Exile Lantern's terrain programs split that back (`MAT_PAINT_GLOW`, `terrainMat` in
  `lib/common.glsl`): the block keeps its own material (gloss, sway, metal) and requests glowstone-strength emission;
  painted glass and ice use the same emission in `gbuffers_water`. This implementation has not been compiled or seen
  in a client: the earlier paint tour checked full lamplight, not this later emission change. A night screenshot of
  painted stone and glass under Iris and Lantern is still needed to confirm the emissive look and bloom. Another shader
  pack sees an id it does not know and draws the block plain, at full lamplight as before. Block entities
  (`gbuffers_block`, Iris's own block entity id) and Create's Flywheel parts stay at full lamplight under shaders:
  those drawing paths do not carry the terrain vertex id used by this flag, so Lantern cannot distinguish their Glow
  Coat from ordinary full lighting.

## Drawing

A dyed piece is drawn by one core shader, `exile_core:rendertype_dyed_armor`, with a program switch. It reads the
piece's own texture, takes its luminance, and maps it through the dye's program and palette (up to eight colours), so
shading and detail survive; patterns (flow, ember, stars, ooze, drift, frost glints) are worked in the texture's own
pixels, so they stay pixel art. The time uniform animates flow, ember, stars, phase, ooze, drift and frost; the view
direction drives lustre, sheen, shade's rim, phase's edges and frost glints; glow, ember and stars ignore the light.
Looks whose colour is per vertex share one shader path: a plain dye's colour, a blend's colour by height (each vertex
taken back to the wearer's model space: feet to head on the body, top to hem on the cloak), and a status dye's colour,
worked out on the client from the wearer's state each frame (health, height between the world floor, sea level and
build height, time of day, warmth, speed) and passed as the vertex colour. Warmth is Exile's outdoor reading from the
biome and altitude (the client has no climate of its own). Render types are cached per original render type and look,
so the same texture and look batch together.

The armour layer and the cloak layer draw a dyed row through a buffer source that hands out the dyed copy of any
textured entity render type it is asked for (same texture, blending, depth and layering), so vanilla armour, its trims
and any armour model drawn through the layer's buffer are dyed; the enchantment glint is left alone. Tinkers'
Construct draws its armour through a buffer it captured from the render event, not the layer's, so that captured buffer
is pointed at the dyed one while the row draws; that covers Tinkers' slimesuit too (the slimeskull's head and the
slimelytra's wings are drawn by its armour model through that buffer), so it needs nothing of its own. A head, carved
pumpkin or block worn as a hat (the head layer, from the vanity head place or the helmet slot) draws through the head
row's dye the same way, and the elytra, worn on the back, through the chest row's
([#1567](https://github.com/cybersicilian/exilecraft/issues/1567)). With an Iris shader pack in use (or if the dye shader fails to load),
custom core shaders are not safe, so a dyed piece falls back to the vanilla render type tinted with the kind's first
colour (a blend and a status dye keep their colours; animated and glowing looks need shaders off). Build and checks:
[#1535](https://github.com/cybersicilian/exilecraft/issues/1535).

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
| [#985](https://github.com/cybersicilian/exilecraft/issues/985) | Mordants on placed blocks: alum lifts, green vitriol saddens, tannin browns, within the 16 |
| [#1188](https://github.com/cybersicilian/exilecraft/issues/1188) | The textile room's dye vat (wearable dyes move there when it is built) |
