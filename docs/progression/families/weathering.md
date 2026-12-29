# Weathering family

Immersive Weathering: Renewed (`immersive_weathering`, 1.0.4 beta, needs Moonlight) extends native ageing and room exposure. Ian (2026-11-29): weave it "through ALL the content". So moss, cracks and rust reach every block family that
has a weathered twin, and IW takes from the pack's own systems (bark strips, Garnished mulch, Core fire, body and
skills) instead of bringing its own.

Ledger: `ledger/weathering.csv`. Matrix: `matrix/weathering.json`. Config: `pack/config/immersive_weathering-common.toml`.
Data: `datapacks/exile-progression/data/immersive_weathering/`. Core files: `exile_core/exile/{skill_xp,fuel,exposure}/immersive_weathering.json`.

## How IW works (checked in the 1.0.4 jar)

- **Moss, cracks and rust are code.** The pairs live in Java maps (`Mossable`, `Crackable`, `Rustable`); a mixin swaps
  vanilla's blocks for IW's classes. The tags `mossable`, `crackable` and `rustable` do nothing for other mods'
  blocks. `#immersive_weathering:mossy` makes a block spread moss; `#cracked` and `#crack_source` spread cracks, and
  `#cracked` lets plants root in a block.
- **Block growths are data** (`data/<ns>/immersive_weathering/block_growths/`): a ticking block can turn into
  another. Fields: `tick_sources` (block_tick, rain, snow, clear_sky), `growth_chance`, `replacing_target`,
  `area_condition` (`neighbor_based_generation`, `generate_if_not_too_many`), `growth_for_face`, `owners`,
  `position_predicates` (`pos_random`, biome, day), `target_self`, `destroy_target`.
- **Bark and leaf piles cover every wood** through Moonlight's dynamic sets: `immersive_weathering:<ns>/<wood>_bark`
  (or `_scales` for woods that don't burn) and `immersive_weathering:<ns>/<wood>_leaf_pile`. These ids exist only at
  runtime, not in the content index.
- **Fluid generators** are data: lava beside water and a given block makes andesite, tuff, basalt, crying obsidian...

## The weave

- **Moss, cracks and rust on modded blocks.** The hand-maintained rules under `block_growths/weave/` cover
  296 moss pairs, 180 crack pairs, six rust pairs and six thatch pairs. The standalone generator is historical.
  Each of the four Quark plate shapes and two Alex's Caves scrap shapes has a water rule and a local rain rule.
  Dusty Decorations supplies eleven corrugated oxidation pairs through NeoForge. Keep both stages waxable.
  The room pass uses those same native stages. Adding a second water or rain rule would give these blocks extra rolls.
  Use the weathering check in `tools/progression/regen.sh --check` after a jar change.
- **Shaped blocks keep their shape** (#648). IW's `target_self` growth places the target's default state; Exile Core's
  `mixin/compat/weathering/GrowthShapeMixin` copies every property the two blocks share (half, facing, stair shape,
  wall sides, waterlogging). The original generator paired any two blocks whose blockstate files name the same properties;
  doors, beds and tall plants are left out (only one half would turn), and vanilla shaped sources (no blockstate file
  in the mods folder) still wait.
- **Mortar mends woven cracks** (#648). IW's mortar knows only its own `Crackable` blocks; Core's
  `compat/weathering/WovenMends` mends any other `cracked_X` in `#immersive_weathering:cracked` back into its twin
  (found by the generator's naming rule), keeping its shape, for one mortar.
- **Bark.** Exile Tinkers already drops a bark strip whenever any axe strips any log. IW's bark drop is off
  (`axe_stripping = false`); `generic_bark = exile_tinkers:bark_strip` and the strip joins `#immersive_weathering:bark`,
  so right-clicking a stripped log with a bark strip puts its bark back, for every wood. IW's bark and scales items
  (vanilla and the 43 dynamic ones) are hidden; the grid un-strip and wood-from-bark recipes are cut.
- **Leaf piles** are the one fallen-leaves block, for every leaves type. They should be kindling (request below).
- **Soot** stays: black dye, and breaking it adds lung-sickness exposure (0.02 a block, a respirator stops 90%).
- **Weeds** stay as a farm pest; pulling a grown one pays 1 Farming XP.
- **Iron decor.** Plate iron (4 `#c:storage_blocks/iron` make 8, Act 1) takes several stages to rust. Steel wool
  had no recipe: four `#c:nuggets/steel` make one (Act 4). Until then, rust stays unless waxed.
- **Brick fragments.** IW cut one stone block into sixteen fragments, and four fragments make a brick block: four
  brick blocks from one. Now one block cuts into four.

## Copper patina (#1490)

Verb: **age copper, or wax and scrape it** (design call 14, `design-calls-vanilla-systems.md`, Ian's card 2026-12-01).
Copper decor is the weathering family's ageing verb for copper, as moss and cracks are for stone and rust for iron.
Every piece below runs on vanilla's `WeatheringCopper`, so the four acts work the same on all of them (checked in the
jars, 2026-12-09):

- **Age.** Vanilla random ticks still age a placed piece. A [damp room](../../rooms.md#damp-cellars) also advances
  unwaxed copper one stage per 15–30 damp minutes. Room exposure reads IW’s own moss and rust maps and the
  generated moss, rust and thatch pairs under `block_growths/weave`. It ignores cracking and preserves shape.
- **Wax.** Honeycomb or IW's tallow (`#immersive_weathering:wax`; IW's waxing falls back to vanilla's waxables) holds a
  piece at its stage.
- **Scrape.** An axe takes one stage or the wax off. Tinkers' `stripping` modifier carries `axe_scrape` and
  `axe_wax_off`, which NeoForge answers for any `WeatheringCopper` block, so the hand axe, broad axe and Exile Tinkers'
  felling axe and hews scrape copper (IW's rust verbs still need the hook in Open issues 2). Steel wool (Act 4) scrapes a
  stage too, and from Act 3 a tesla coil's charging takes the patina off in bulk (Create Crafts & Additions'
  `charging/deoxidize_*`, kept in `create-power.csv`).
- **Clear by lightning.** A bolt on a lightning rod walks the copper around it back to bright. Vanilla's bolt does it,
  and so does Weather, Storms and Tornadoes' own bolt (`LightningBoltWeatherNew.clearCopperOnLightningStrike`, a copy of
  vanilla's), and WS&T's storms aim at rods (`ServerLevel.findLightningRod`), so storms clear copper under the pack's
  sky. Friends and Foes' rods age and wax like the rest; a struck aged rod turns bright itself and the walk starts from
  it.

**Ages and waxes** (the verb is whole):

| Family | Pieces |
| --- | --- |
| Vanilla copper | block, cut copper with slabs and stairs, chiseled, grate, door, trapdoor (the bulb is cut) |
| Friends and Foes | lightning rod stages, copper buttons |
| Create | copper shingles and tiles, with slabs and stairs (`CopperBlockSet`) |
| Create: Design n' Decor | copper floor (Create's `CopperBlockSet`) |
| Quark | cut copper vertical slabs |
| Supplementaries | copper sconces, floor and wall |
| Tinkers' Construct | copper platforms |
| Dusty Decorations | copper light (two stages, bright and shoddy, each waxable) |

Dusty Decorations' corrugated metal is iron but rusts through the same `WeatheringCopper` code, so a struck rod clears
its rust too, and an axe scrapes it.

**Not copper decor** (settled by default, 2026-12-09): raw copper looks (Chipped's raw copper set, Quark's raw copper
bricks), which are ore, not worked copper, as vanilla's raw copper block; Chipped's waxed copper looks, cut from waxed
copper and kept at their stage; machines and their housings (Create's copper casing and valve handle, Create Encased,
the casing trapdoor, Tinkers' gauge, kettles, stills and silos); and copper in name only (Dusty's copper wallpaper,
Ice and Fire's copper dragonscales, the framed lightning rod, which wears its camouflage).

**Copper fittings stay bright** (default applied 2026-12-10, `DESIGN-CALLS.md` § weathering; Ian may overrule): the
pieces below have no weathered twin. The options were to draw stages for all of them (about 45 pieces, three stages
each, plus code to register them), to cut them (Create Deco loses its copper column and its per-metal set breaks), or
to treat them as fittings. The default is fittings: only copper *surfaces* patina (block, cut, tile, shingle, floor,
slab, sconce, platform, rod, button, light), while trim, lamps, chains, bars, frames, furniture and rolling stock read as
lacquered fittings and stay bright, as machines and housings already do. They count as not copper decor for the
consistency rule, so the rule holds. Their ledger rows say so. Drawing stages for the flat sheet surfaces alone (Create
Deco sheet metal and hull, Immersive Engineering sheetmetal) is the open alternative, [#3232](https://github.com/cybersicilian/exilecraft/issues/3232).

| Family | Pieces |
| --- | --- |
| Create Deco | bars overlay, catwalk with railing and stairs, hull, mesh fence, sheet metal, support and wedge, window and pane, locked door, four cage lamps |
| Create: Design n' Decor | boiler, four bolts, frontlight, lamp, large chain |
| Macaw's Lights | five candle holders, two chandeliers, chain (and Exile Compat's snuffed copies) |
| Create | copper bars, ladder, scaffolding, door, table cloth |
| Immersive Engineering | copper sheetmetal and its slab |
| TFMG | copper frame and truss |
| Let's Do Furniture | copper chimney, copper fish tank |
| Decocraft | copper ingot and coin piles |
| Rolling stock | Steam 'n' Rails copper-wrapped locometal and boilers (17 each), Bells and Whistles' copper bogie steps, grab rails and pilot, Create Train Parts' copper window, slide and step |

## Cuts (rule 1, 5, 6)

| Cut | Replaced by | Why |
| --- | --- | --- |
| Mulch and nulch blocks | `garnished:mulch_block` | Garnished owns mulch |
| Golden and enchanted golden moss clumps (recipe, loot) | golden apples | a second golden food |
| Candle from tallow | `minecraft:candle` | one candle recipe |
| Ice sickle | `tconstruct:kama` | rule 6 |
| Charred log from charcoal | kiln firing of a burnt log | the finish uses a salvaged piece |
| 13 lava-water stone generators | mining; Create's cobblestone generator | rule 5 |
| Magma from lava, lightning lava, lightning crying obsidian (config blacklist) | finite Nether mining | rule 5 |
| Un-strip, wood-from-bark, paper-from-bark recipes | bark strip repair; vanilla paper | one bark |
| Buried treasure, shipwreck, weaponsmith and toolsmith injects | the pack's loot, townsfolk | golden moss, vanilla tools, early steel wool |

Kept by default: tallow waxing (beside honeycomb), green dye from moss clumps, black dye from soot, the flower crown
(zero armour, cosmetic), vitrified sand to glass, the farmer gift (now loam and silt only), the mason gift.

## Weather and climate

IW reads `level.isRaining()` for its rain and snow ticks, rust, frost, icicles, thin ice and sandstorms. Under
Weather, Storms and Tornadoes that is always false, so every rain or snow growth was dead. Exile Core's
`mixin/compat/weathering/*RainMixin` (#650) redirects each of those checks to `Sky.rainingNear` (and
`Sky.thunderingNear`) at the block, or over the chunk's middle for the sky tick; IW's `isRainingAt` calls already ask
the Sky (#481). Water rust, moss, cracks,
leaf piles and frost by cold still work. IW's frost and icicles use the biome's snow temperature, which Serene Seasons
moves in winter (not checked in game). IW's Serene Seasons compat is an empty stub. Icicles freeze with vanilla freeze
ticks, which Core's warmth already reads.

## Requests to other families (shared files)

- README Families table: add `| \`weathering\` | immersive_weathering |`.
- `#exile_core:pottery/kiln_kindling`: add `#immersive_weathering:leaf_piles` (then `fuel/immersive_weathering.json`
  counts).
- Quark: leaf carpets cut (done: `quark.csv`, `Leaf Carpet = false`). Iron plates: kept for now, since their rust pair
  is woven; cut `quark:iron_plate` and `quark:rusty_iron_plate` for `immersive_weathering:plate_iron` if they turn out
  to be a second iron-plate block.
- Autumnity's four coloured maple leaf piles stay (declined 2026-11-29: they are drawn art, and IW has no maple pile of
  its own). Every Compat and Woodworks (dropped) leaf piles and Dusty Decorations' snowy cobblestone and stone bricks: settled in
  #608 and the decor family.
- Nature: Weather2's cut sand layer names `immersive_weathering:sand_layer_block` (done).
- Food and bark: Farmer's Delight `tree_bark` and the Exile Tinkers bark strip are two bark items (#652).

## Twins settled (#1403, phase 2, 2026-12-01)

IW's blocks are the pack's one of each where another mod had the same block:

- **Snowy cobblestone and snowy stone bricks** (with slabs, stairs and walls): Dusty Decorations' eight merge into
  IW's. Dusty's recipes now make IW's, one block and one snowball each, and placed ones drop IW's.
- **Cracked end stone bricks, cracked prismarine bricks and the prismarine brick wall**: Stoneworks' are hidden for
  IW's, which sit in Chipped's end stone and prismarine groups in their place. The woven growth from the hidden
  `stoneworks:prismarine_bricks` is removed, and Stoneworks' mossy prismarine brick wall grows on IW's wall too.
- Chipped's smooth stone bricks gave way to Dusty Decorations', so the woven crack into
  `chipped:cracked_smooth_stone_bricks` now starts from Dusty's block as well.

`gen_weave.py` was not rerun: the three growth files were edited by hand.

## Fire, salvage and the kiln

Burnt owns what survives a fire. Burnt Dynamic Trees scales the drops with the branch. Broken logs yield charcoal. Ordinary salvaged logs cut into four planks. Bamboo keeps its own mosaic and starts with two burnt bamboo slabs stacked vertically.

Immersive Weathering leaves soot and supplies a relightable finish. The pit or built kiln fires each salvaged log, plank, slab, stair, fence or gate into the matching charred piece. The six explicit firings leave fresh logs for the charcoal pit. Harvest returns the piece, including both halves of a double slab. This keeps fire charges behind the Act 4 recipe and prevents charcoal farming by splitting planks into slabs.

## Gotchas

- A cut fluid generator must still parse: IW refuses one whose `adjacent_blocks` has no test ("Adjacent Blocks must
  contain at least one predicate", 13 lines a load, #3317), so each cut file names the empty fluid over a barrier.
- An unknown block id in a growth file makes IW skip the whole file (logged). The generator only uses ids from the
  index.
- IW's growth parser adds each growth twice, so the real chance is about double the file's number (IW's own
  files have the same doubling, so the woven rates match theirs).
- `block_tick` fires for every randomly ticked block, even ones that never tick themselves, so woven blocks weather
  without a `randomTicks` flag.
- Tool verbs check vanilla classes (`AxeItem`, `ShearsItem`, `PickaxeItem`). Tinkers tools are not those, so shearing
  moss, cracking with a pickaxe and scraping rust with an axe do nothing until the hook; steel wool still scrapes.
  Copper is the exception: Tinkers' `stripping` carries the axe scrape and wax-off actions (Copper patina above).
- Moonlight skips Dynamic Trees' namespaces, so DT leaves borrow their primitive leaves' pile through Core's
  `LeafPileTwinMixin` (#651; pairs in `exile/leaf_piles/dynamictrees.json`, from `gen_dt_leaf_piles.py`: rerun it after
  adding a Dynamic Trees addon).
- Foundry and forge bricks (Exile Frontier) now crack and moss. Builders may notice, and the Descent drop GameTest
  should be run once.

## Open issues (drafts in the weave report)

1. ~~Copy block properties in `target_self` growths; mortar mends woven blocks~~ (#648, done).
2. Tinkers tools do IW's axe, shears and pickaxe verbs.
3. ~~IW's rain and snow ticks read Exile Core's Sky~~ (#650, done; frosty windows of heated rooms stay optional, item 6).
4. ~~Dynamic Trees leaves shed IW leaf piles~~ (#651, done; Woodworks left the pack, so IW's piles are the one fallen-leaf block, #608).
5. IW soils in Core's soil model (#21).
6. Frost on the windows of heated rooms (optional).
7. Hide IW's runtime bark and leaf ids from EMI once the index sees them.
8. One bark item: Farmer's Delight tree bark or the bark strip.
9. ~~Copper decor with no weathered twin~~ (#1490: fittings stay bright by default; sheet surfaces or an overrule, #3232).

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

- **The flower crown calls bees** (`FollowFlowerCrownGoal`, a tempt goal on bees): its row has the verb. It shares a
  name with Candlelight's dress-set crown and Simple Hats' cosmetic; a rename went to the pass coordinator.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

Nothing merged; all eight shared names are different things. Frost is a block layer (Garnished's is a sugar
ingredient); the icicle grows under eaves and falls (Macaw's are ornaments); mortar mends cracked bricks (Superb
Warfare's is a gun); permafrost is a frozen soil that falls like gravel (Quark's is a stone family); the stone brick
is one brick (MineTorio's is a paving block); the stone wall is a wall of plain stone (MineTorio's is the wall biters
chew); the sand layer is named "Sand Pile" like Beachparty's sandcastle mound. Renames are proposed in the pass's
report.
