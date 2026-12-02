# Weathering family

Immersive Weathering: Renewed (`immersive_weathering`, 1.0.4 beta, needs Moonlight) is the pack's one weathering
system. Ian (2026-11-29): weave it "through ALL the content". So moss, cracks and rust reach every block family that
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

- **Moss, cracks and rust on modded blocks.** `tools/progression/generators/weathering/gen_weave.py` finds every
  modded block with a `mossy_`, `cracked_`, `rusty_`/`rusted_` (or thatch `weathered_`/`aged_`) twin and writes one
  growth per pair under `block_growths/weave/`. 499 pairs: 296 moss, 181 crack, 16 rust, 6 thatch. Stoneworks 137,
  Chipped 97, Blooming Nature 60, Create Deco 56, Macaw's Paths 23, Twilight Forest 19, Macaw's Stairs 16, Goety 11,
  Quark 11, Dusty Decorations 10, Hearth and Timber 10, Meadow 9, Botania 7, Alpine Whispers 6, Exile Frontier 6,
  Macaw's Bridges 5, Aether 4, Eternal Nether 4, Terramity 4, Alex's Caves 2, Ascended Quark 1, Spawn 1. Rates sit near IW's own
  (moss 0.02 beside a moss source, cracks 0.02 beside a crack source, rust 0.03 beside water). The weathered twins
  join `#mossy` and `#cracked`, so they spread in turn. Rerun the script after adding a mod.
- **Shaped blocks keep their shape** (#648). IW's `target_self` growth places the target's default state; Exile Core's
  `mixin/compat/weathering/GrowthShapeMixin` copies every property the two blocks share (half, facing, stair shape,
  wall sides, waterlogging). So the generator pairs any two blocks whose blockstate files name the same properties;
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
- **Iron decor.** Plate iron (4 `#c:storage_blocks/iron` make 8, Act 1) is the one rusting iron decor block. Steel wool
  had no recipe: four `#c:nuggets/steel` make one (Act 4). Until then, rust stays unless waxed.
- **Brick fragments.** IW cut one stone block into sixteen fragments, and four fragments make a brick block: four
  brick blocks from one. Now one block cuts into four.

## Cuts (rule 1, 5, 6)

| Cut | Replaced by | Why |
| --- | --- | --- |
| Mulch and nulch blocks | `garnished:mulch_block` | Garnished owns mulch |
| Golden and enchanted golden moss clumps (recipe, loot) | golden apples | a second golden food |
| Candle from tallow | `minecraft:candle` | one candle recipe |
| Ice sickle | `tconstruct:kama` | rule 6 |
| Charred log from charcoal | fire chars wood | charred wood comes from fire |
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

## Gotchas

- An unknown block id in a growth file makes IW skip the whole file (logged). The generator only uses ids from the
  index.
- IW's growth parser adds each growth twice, so the real chance is about double the file's number (IW's own
  files have the same doubling, so the woven rates match theirs).
- `block_tick` fires for every randomly ticked block, even ones that never tick themselves, so woven blocks weather
  without a `randomTicks` flag.
- Tool verbs check vanilla classes (`AxeItem`, `ShearsItem`, `PickaxeItem`). Tinkers tools are not those, so shearing
  moss, cracking with a pickaxe and scraping rust with an axe do nothing until the hook; steel wool still scrapes.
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
