# Design calls: the 30 Nov issue sweep

Calls Ian made on question cards during the 30 Nov issue sweep, kept apart from `DESIGN-CALLS.md` while that file was
being edited elsewhere. Each names its issue.

## Goggles are an accessory (#918)
Create's Engineer's Goggles stay in the pack and are worn in the accessory pool, beside any Tinkers helmet. Create tags
them `curios:head`, which the pool takes, and Create's own Curios hook already counts goggles in any Curios slot as worn,
so the kinetic readouts and the wiring lens (#408) need no code. There is no Tinkers helmet modifier: the #6 "goggles
modifier" is dropped. Create Goggles' helmets and module stay cut.

## Netter on the fishing net: Cast Net and Fish Traps (#1062)

Ian set the split (30 Nov): Cast Net gates placing Create: Integrated Farming's net, Fish Traps is the net fishing
unattended on a stationary contraption. Defaults taken for the rest:

1. **Cast Net gates placing only** (`exile/perk_uses/create_integrated_farming.json`, `on: block`). The net is never
   used by hand (it fishes on a contraption), so placing it is the one use to gate.
2. **A trap is a net set by an angler with Fish Traps.** The setter is remembered per chunk when the net is placed and
   moves into the contraption's data at its first tick, so a net set before taking the node is no trap until set again.
3. **A trap fishes at rest, at CIF's own pace:** once per the net's catch delay (5 to 30 seconds times CIF's cooldown
   multiplier), in water a hook would fish. CIF's sweep chance (more water swept, more catches) is skipped at rest; the
   stock below is the limit instead.
4. **Traps thin the local stock** (rule 5, finite early): each chunk holds 8 fish for traps (`FishingRules.TRAP_STOCK`),
   one comes back every quarter day (`TRAP_REFILL_TICKS`, 6000). A moving net and rods take nothing from it. Fish
   ponds at Act 7 stay the endless source.
5. **A trap trains no one**, as the moving net and other machines.
6. **Fleetmaster (Netter 90) is dropped** (Ian, #1154): a deeded outpost already keeps its chunks loaded for
   everyone, so traps there already work. The Netter's level 90 gets another perk later.

## Enderite, the outer-End ore (#1073)
Enderite is Exile Wilderness's outer-End ore (Ian, 30 Nov). `exile_wilderness:enderite_ore` (end stone, diamond tool)
breaks into raw enderite, smelted or blasted to `exile_wilderness:enderite_ingot` (`#c:ingots/enderite`). The ore pack
places it in the outer End only: size 4, 16 tries a chunk, half the air-exposed blocks discarded (platinum is size 5,
40 tries), so it is dug for. `exile_tinkers:enderite` is a tool-only material (head, handle, binding, grip, limb; no
armour, since Displace is a blow): netherite mining tier, 1300 durability, 3.5 attack, 8.0 speed, trait Displace,
forged hot at 1500 °C on the steel anvil like cobalt. It is also the Act 8 head that mines the tier-8 ores (#929). The
numbers are starting values. This replaces `DESIGN-CALLS.md` "Fight verbs built" item 4 ("Enderite waits for its
ore"), and the `gear.csv` row `mechanic:exile_tinkers:displace` should become keep/fork, station
`exile_tinkers:steel_anvil`, built in #1073; both files were held by another session at landing.

## The Act 8 mining tier (#929, #860)
Enderite is the tier-8 head (`exile_tinkers:tier_8_heads`, Ian, 30 Nov). Blocks in `exile_tinkers:needs_tier_8_tool`
drop and mine at speed only for a tool with an Enderite head (`compat/TierEight`, a harvest check;
`TierEightGameTest`). Defaults for the tag: platinum, ilmenite, spodumene and Alex's Caves radrock uranium (Ian's
list), plus titanium, deepslate uranium and the uranium crystal, which sit at the same act. Every entry is optional, so
a missing mod is skipped. The `gear.csv` row `mechanic:tconstruct:mining_tier_8` should become keep/fork with this
description; the file was held by another session at landing.

## Alloying needs the Keeper's Crucible (#930)
Ian (30 Nov): no unlock flag. "It shouldn't be a hard unlock, but just require the crucible. Skills and bosses are the
only hard lock for content." The Keeper's Crucible (the Foundry Keeper's drop) is now a block. A smeltery alloys only
while one sits in its shell (wall, floor, or a block touching the structure); the alloyer only with one on a side
(`exile_tinkers/alloy/AlloyCrucible`, `AlloyingModuleMixin`, `AlloyCrucibleGameTest`). Melting and casting need no
crucible. Default: the crucible comes back from a crafting grid like a bucket (`KeepersCrucibleItem`), so kindling it
for the Slag Regent or fitting it to an iron backpack never costs the player alloying; the Regent's summon then costs
magma cream only. Create's mixer keeps its own brass and bronze. This settles `DESIGN-CALLS.md` gear call 5 ("Smeltery
alloying at Act 1"), and the `gear.csv` row `tconstruct:smeltery_controller` (with Core's `progression/gear.json`)
should go from hook to keep/fork; both were held by another session at landing.

## Lithium from brine (#946)
Ian (30 Nov): brine comes earlier as a slower lithium source; spodumene stays the later bulk source. Default: Create
superheated mixing at Act 5 (the Slag Regent's blaze tier). A bucket of water and 4 salt give back 2 salt and a 1 in 4
chance of a lithium dust (`chemlib/recipe/mixing/lithium_from_brine`). Spodumene stays Act 8 and gives lithium by the
ore. The numbers are the ones to tune.

## Mixed food fluids average grade and cook level; cold tanks spoil slower (#1051)
Ian (30 Nov): when two batches of a food fluid mix, grade and cook level average by volume, as the day does (they
used to take the lower). Defaults: the batch keeps them as fractions so trickles count; a bowl or bottle filled from
it takes the nearest whole level (`Spoilage.pouredLevel`; the day still rounds down). A fluid with no batch (a
machine's soup) counts as grade 0 by cook 0, as before.

Ian (30 Nov): a tank of food fluid in a cold room ages slower. Defaults: a Create fluid tank settles its batch once a
day for its room, read from Core's room climate at a day's average sun exactly as crocks read it, and ages at that
room's storage rate (`Spoilage.kept`): cellar 0.5, icebox 0.25, cold room 0.1, warm 1.0, hot room 1.5. No new
numbers: a tank is an open container (factor 1.0), so it never beats a crock in the same room. Only Create's fluid
tanks keep (basins, drains, spouts and pipes hold fluid briefly and age it as a warm room); a batch moving between
tanks keeps the later settle day, so at most a day of cold credit is lost on a transfer.

## Second card on metals and fishing (Ian, 30 Nov)
- **Slag Regent (#930):** repeatable is fine. The Keeper's Crucible comes back from crafting, so the summon costs only
  magma cream.
- **Alloy routes (#930):** only the Tinkers smeltery needs the crucible. Create's mixer stays a separate road to bronze
  and brass.
- **Brine lithium (#946):** Act 5 on the superheated mixer, a 25% chance, as built.
- **Enderite (#1073):** Enderite heads also break Foundry stone (`exile_tinkers:foundry_breakers`), beside Displace.
- **Legend Seeker (#1153):** map marks for the two biome legendaries. The other five show as ripples and a glint on the
  water at their hour and depth, seen only by a player who has the node.
- **Lures (#1151):** wear out after about 64 casts and are mended at the bench. **Night lines (#1152):** a baited rod
  set in a rod-holder block.

## Alchemy base fills (#1082)

Ian (30 Nov): tincture comes in at Act 3 from Create-tier ethanol; the still stays cut (#762). Each base fills from the
obvious pack fluid, a Create-made one where there is one. Defaults taken for the rest:

1. **Fills** (`exile_core:alchemy_bases/*` item tags): tincture Diesel Generators' ethanol bucket (the pack's one
   ethanol, fermented in a basin); oil Diesel's plant oil bucket (the one plant oil, pressed seeds), so oil keeps Act 2;
   milk any plain milk bucket (vanilla, Expanded Delight's goat, Let's Do Meadow's wooden ones); gravewater Tinkers'
   liquid soul bucket (soul sand melted in the foundry, Act 4), standing in for "water from the Dissonance's edge",
   which has no fluid; resonant Liquid Resonance (CEI's bucket). Every modded entry is optional.
2. **Liquid Resonance is an Act 3 fluid on an Act 7 map.** Left so: the resonant map's inner ring repeats the water and
   tincture brews, and its six far regions need the Act 7+ element reagents, so the reagents are the soft gate.
3. **Brine stays empty.** No brine or seawater fluid exists in the pack, and a water bucket already fills the water
   map. Needs a Core "bucket of brine" (water bucket and salt, by hand at Act 1) or another source; open on #1082.
4. **The container comes back.** Filling returns an iron bucket for a bucket item, else the item's crafting remainder
   (milk and wooden buckets), and the client predicts the click from the umbrella tag `exile_core:alchemy_bases`.

## Ingredient moves: mercury, books, flux gate (#1083)

Ian (30 Nov): crushing redstone ore gives cinnabar and roasting cinnabar gives mercury; enchanting books map to silver,
the magic metal, not Luck; uranium holds Oritech's flux gate at Act 8 in place of platinum. Defaults taken:

1. **Cinnabar is ChemLib's mercury sulfide dust**, now kept. Create crushing of redstone ore (and deepslate) gives one,
   plus a quarter chance of a second, beside the redstone. The Chemist's retort roasts one into one quicksilver
   (`lab/quicksilver`, which took four redstone dust before). Redstone ore needs silk touch to reach the wheels, which
   Tinkers' Silky (silky cloth, Act 2) gives, so mercury stays at Act 2.
2. **Books become the Luck modifier, made with silver** (Ian, second card: "silver as a material", not Smite).
   Fortune, Looting, Luck of the Sea, Scavenger, Boon of the Earth and anything tagged luck-like become Tinkers' Luck
   (`tconstruct:luck`, the one modifier that does fortune and looting in Tinkers 3.12) when a book goes on a tool
   (`datapacks/exile-progression/data/tconstruct/tinkering/enchantments_to_modifiers.json`). The three Luck modifier
   recipes come back (no longer removed by `material_roles.json`) as overrides in
   `datapacks/exile-progression/data/tconstruct/recipe/tools/modifiers/ability/luck_level_{1,2,3}.json`. Default
   taken: every metal and gem slot becomes silver, the luck charm keeps its slot. Level 1: two silver ingots, two
   silver blocks and a cornflower or blue orchid. Level 2: two silver ingots, a golden carrot and two ender pearls.
   Level 3: two silver ingots, a silver block, a rabbit's foot and a name tag. Rose gold keeps Luck as its material
   trait, so a rose-gold head is the early road and silver the upgrade road.
3. **The flux gate takes a uranium ingot** (`#c:ingots/uranium`, ChemLib's canonical ingot) where it took platinum.

## Crates for the pack's woods (#1025)

Ian's call (30 Nov): land the generated crate textures without a review; he flags any that look wrong in game.
Defaults taken (`mods/exile-core/tools/gen_crates.py`):

1. **39 woods, not 41.** `pack_woods()` less redwood, and less the woods whose planks the ledger cuts or merges:
   Crabber's Delight palm (merged into Beach Party's) and Vinery dark cherry (cut).
2. **A name two mods share goes in the id and the name**: `aether_skyroot_crate` "Skyroot Crate (The Aether)" and
   `tconstruct_skyroot_crate`, likewise Goety's and Meadow's pine, Goety's and Spawn's rotten. Every other crate is
   `<wood>_crate`, named after the mod's own planks ("Ashen Crate" for Quark's ancient wood).
3. **Each crate's act is its planks' act** in the ledger (gear.csv rows), recipe as the vanilla crates' behind
   `neoforge:item_exists` on the planks.
4. **One design for all**, our own (framed boards with a hand-hole; a lid of boards under a batten), drawn in seven
   shades taken from each wood's planks texture. The vanilla twelve keep their hand art.

## Fractions of skill XP carry over (#1119)

Default taken (sensible, reversible): every skill award keeps the part below one whole point and adds it to that
skill's next award (`exile-rules` `XpCarry`, used by Exile Core's `ExileXp.award`). Before, awards floored, so a 1 XP
act at a multiplier under 1x paid nothing at all: stone broken by a player who hasn't eaten a dish yet (0.5x) never
trained Mining. Now two such stones pay one point, and every award pays what the multiplier says over time. The
fraction isn't saved, so a relog loses under one point a skill. No table values changed; actions of 1 or 2 XP pay a
little more on average than before at non-whole multipliers, which is the multiplier as designed.

## Survey tools get recipes (#1191)
Defaults taken (no card): each of Exile Core's five survey tools is made at the workbench, beside the spyglass and
brush, except the theodolite, a Resonance instrument, at the engineering bench (station files, recipes
`exile_core:survey/*`). Skeuomorphic, from each act's materials: the brass compass is brass round an iron needle under
glass (Act 1); the survey chain is iron-nugget links round a brass tally (Act 1); the sextant is a spyglass, a
silvered mirror (silver) and a bronze arc (bronze faces water) on brass (Act 3); the resonance theodolite is a
diamond lens (diamond's precise cuts) and a resonance cell with electrum contacts on a brass mount and wooden tripod
(Act 6); the star chart is paper inked with legendary ink, glow ink for the stars and dragon's breath (Act 8, after
the dragon). The ledger levels are the act's usual Exploration level; the layer each tool opens still needs its own
level (15, 30, 50, 70).

## Kitchen dishes at their ingredients' act; the Cook's Table at Act 0 (#1162)
Defaults taken (no card): the cake and the cookie move to Act 1, the act of their milk and cocoa, rather than gaining
an earlier road; the grilled tuna moves to Act 5, since Tide's `#tide:cookable/grilled_tuna` holds only the tuna. The
Cook's Table is Act 0, not Act 1: the kitchen's first dishes (bread, stews, roasts) are Act 0, so a later table would
make every one of them late. Its recipe is two wooden slabs and a bowl on two logs at the crafting stump, beside the
Prep Table (slabs on logs) and the Chemist's Bench (bricks and a slab on logs). The workshop baseline is unchanged.

## Unobtainable kept items, settled (#1135, group 5)

Defaults taken while checking how a player gets each item the purpose audit called an orphan:

1. **A lang key with nothing registered is a hide row, not a recipe.** Most of the list were names a jar ships with
   no item behind them: Oritech's fine wire and machine plating (the plating is the block), Create Gunsmithing's
   barrel, sturdy barrel and iron sight, Crabber's Delight's arid and soggy flesh, Naturalist's cattail, cattail
   fluff and duckweed, Aquamirae's Niveis tear, Iron's ice spider pheromones, Apotheosis' vial of unnaming (cut, as
   its other vials), Goety's pure unholy blood (a display name) and soul energy (a HUD model), Tinkers' tool forge
   (the Tinkers' Anvil under that name). Stale keys from mods outside the pack (create_addon, voidvanguards,
   spiritcompanions, dnt arrows) need no row: the audit no longer reads them as items.
2. **The old Tinkers shurikens are hidden.** Nothing makes the flint or quartz shuriken in this Tinkers; the
   modular Shuriken built at the tinker station is the throwing star.
3. **Items whose only maker or use was cut go with it.** Goety's resilience lotion (only the witch's cauldron made
   it) and end mud bottle (only fills the end mud cauldron) are hidden with Goety's witch brewing. Twilight's cube
   talisman (WIP) and four-leaf clover, Tinkers' gold blank cast and Integrated Aether's keeper's seal have no source
   and no job, and are hidden.
4. **Code-given items keep a `verb:` row:** Tinkers' modifier crystal (worktable extracting and enchantment
   converting), Goety's howling soul and hurricane core (your servant drops it and it revives them), Quark's
   bottled cloud (a bottle at cloud height).
5. **The housing ledger's leftovers are deleted.** The item left Frontier with the townsfolk move to Commons; its
   model, texture, lang key and art entry stayed behind. Housing is a page of the Ledger.

Naturalist's cattail row had claimed the design's reed (thatch, paper, bedding) and duckweed duck feed; neither
exists in Naturalist 2.0.7 and nothing in the pack used them, so no hole opens.

## Brine is a real fluid (#1246)

Ian (30 Nov): a real brine fluid, made in a Create mixer from water and salt, pumped like any fluid, and the lithium
road's feed. Defaults taken:

1. **One fluid in Core, `exile_core:brine`**, with its bucket (`exile_core:brine_bucket`) and the block a poured bucket
   leaves. No mod in the content index registers brine or salt water. It draws as water tinted sea-grey green, and a
   source never multiplies (no infinite brine, like the pack's finite water).
2. **Made by a Create mixer, unheated:** a bucket of water and one salt (`#c:dusts/salt`) give a bucket of brine
   (`data/exile_core/recipe/mixing/brine.json`, loaded only with Create). The mechanical mixer is Act 1 in the ledger
   (Engineering 5), so the brine map keeps Act 1.
3. **The brine base tag holds the brine bucket**, so the cauldron fills the brine map from it and hands the bucket back.
4. **Lithium from brine** (#946) now takes a bucket of brine and one more salt on the superheated mixer (25% lithium
   dust). It took a water bucket and four salt and gave two back, so the salt per try is the same (two).

## Quark's crab shell and soul bead key their own verbs (#972)

Ian (30 Nov): the crab shell keys **Sidestep** (faster sideways movement and strafing) and the soul bead keys
**Soulsight** (nearby hostile mobs glow through walls for a short while), each on a map other than the full water map.
Defaults taken:

1. **Sidestep draught** (Act 1, brine map, crab shell and kelp): for five minutes the drinker strafes about half again
   as fast on the ground (`MotionClient` pushes them sideways while a strafe key is held). The crab shell no longer
   stands in for armadillo scute.
2. **Soulsight is the existing Soulsight draught, re-keyed** (Act 5, gravewater map, soul bead and sculk bloom), not a
   second brew of the same name. Its verb becomes Ian's: for a minute, hostile creatures within 32 blocks glow
   through walls (vanilla Glowing, as Tinkers' Echolocation lights what it hears, so others see the glow too); the
   place you last died still smokes. The undead's soul-fire trails go, since the glow covers them. The soul bead no
   longer stands in for gravebell, and sculk bloom with starmoss no longer brews anything.
3. **No new effect type was needed:** both are custom verbs in the existing alchemy code (`MotionVerbs`,
   `SenseVerbs`).

## A crafting stump per pack wood (#1024)

The stump now comes from a crafting mat laid on a log, but it is still one block per wood, and a mat on a log with no
stump did nothing: a hole in every biome whose trees are a mod's. So each pack wood gets its stump
(`mods/exile-core/tools/gen_crafting_stumps.py`, which now writes all fifty):

1. **38 woods**: the crates' 39 less Blooming Nature's cactus, whose "log" is an item with no block to lay a mat on.
   Same ids as the crates (`aether_skyroot_crafting_stump`, "Skyroot Crafting Stump (The Aether)").
2. **The source is the mat, gated by data, not a recipe.** Which logs make which stump is the block tag
   `exile_core:stump_logs/<wood>`: vanilla woods name their log tag, a pack wood names its log, wood and stripped
   blocks as optional entries, so with its mod absent the tag is empty and nothing makes the stump. `CraftingMatItem`
   reads these tags (its hard-coded map is gone); pack woods are asked first, so a mod log also in a vanilla tag keeps
   its own stump.
3. **Art: the wood's own log textures**, as the vanilla stumps wear vanilla's (the stump is a log section, not our
   design like the crate), read from each log's model in its jar. Redwood's stump now wears redwood's log, not mangrove's.
4. **Ledger**: a row per stump at its log's act; the twelve core stumps' gates now say "a crafting mat laid on a log".
   Since 2026-12-02 a knife on the log's top makes it instead (DESIGN-CALLS "No crafting grid to start with"); the tags stay, read by `LogStumps`.

## Redwood's crate and the pack woods in the wood family (#1253)

1. **Redwood's crate is drawn by `gen_crates.py`** from redwood's planks in our source, as the 39 pack crates are
   from theirs; its recipe and loot stay hand-written.
2. **A family variant may carry its own `required` list**, which replaces the family's (`tools/pack-audit/check.py`;
   it may name only the family's members). `mods/exile-core/tools/gen_wood_family.py` writes one variant per pack wood
   listing what it has: its mod's members found in the content index by the usual names, the crate, and (with a log
   block) the stump and Every Compat's drying rack. So a pack wood without a boat is not a gap, and one that lists a
   member the game lacks still is. Spawn's date fills the manifest's empty `date_palm` placeholder. The member tags
   (logs_that_burn and so on) are left off the pack woods: their mods' tags are not ours to promise.

## The place-based exposure trigger and ash air (#1169)

1. **`area` is one trigger with a flat predicate**: biome tag, dimension, `min_y`/`max_y`, `min_light`/`max_light`
   (the head's light, sky darkening counted), `min_pollution` (the chunk's pressure, 0 to 1), `storm` (open sky with a
   thunderstorm overhead) and `shelter`. Each is optional; the pure test is `exile-rules` `body.Area`, the reads are
   Core's `body.AreaExposure`, and only what a rule asks is read.
2. **A roof is a solid block within `shelter` blocks above the head**, not a scanned room and not `canSeeSky`: the
   Nether has no sky to see, so a sky test would roof every delta. A natural overhang counts too; that is "anything
   that changes the place answers the dose".
3. **Ash air**: lung sickness (the respirator's sickness; it costs stamina, as the hazard table asks), 0.002 a second
   (about 8 minutes bare-faced), shelter 6, respirators stop it whole (`protection` 1.0, not the 0.9 of smoke and
   dust, since the issue asks that the mask stops it). The biome tag `exile_core:exposure/ash_air` holds basalt deltas
   and soul sand valleys, as the hazard table names both.

## Skill-level passives read by their systems (#744)

Defaults taken while wiring the flat bonuses that had no reader:

1. **Brew strength is a verb, not a duration number** (Ian later asked for duration too; see "Brew strength also
   lengthens brews" below). `alchemy.brew_strength` (0.4 at 99) grades each landing as if
   it fell that share nearer the node's centre (`AlchemySkill.Brewer.gradeAccuracy`); the landing's own accuracy is
   kept. A grade raises magnitude and amplifier; duration stays the finishes' and the masterwork's. The skill line
   now reads "stronger brews" instead of "brew strength and duration".
2. **Catch radius adds to the unlocks.** `alchemy.catch_radius` (0.5 at 99) adds to the level-30 and Wide Nodes
   multipliers. Both bonuses are read when the brewer locks in and saved on the cauldron (`catch`, `strength`; an old
   save reads 0).
3. **Spell damage by damage type.** `channeling.spell_damage` scales every hit in `#exile_core:spells` (Iron's
   schools and residues, Ars Nouveau's five types). A spell counts as no weapon class, so an Iron's bolt no longer
   earns Archery's damage. `channeling.cast_speed` is Iron's `cast_time_reduction`; Ars casts instantly, so it has
   nothing to speed.
4. **Constructs are `#exile_core:minions`.** `summoning.construct_damage` scales a minion's hits for its owner (and
   Iron's `summon_damage` for its summons); `summoning.construct_hold` is less damage taken by your minions (capped
   at 90%), the reading of "hold together longer" that needs no lifetime system.
5. **Seven stats re-homed to #1266** (arcana.resonance_output, arcana.crystal_growth, engineering.machine_speed,
   engineering.breakdowns, exploration.survey_radius, tailoring.quality, trade.relationships): their systems don't
   exist yet. `arcana.enchant_cost` named in #744 is no longer a stat (the 30-skill table has `arcana.crystal_growth`).

## Land absorbs air; raids grow with cumulative pollution (#1115)

Sensible defaults (rows 9-10 of `design-calls-factory-games.md`), all data in
`exile_core/exile/pollution/pollution.json` and math in exile-rules (`LandAbsorption`, `AirEvolution`, `AirModel.step`).

1. **Absorption is a flat amount per chunk per minute, read from the surface, not a faster half-life.** Factorio's
   form: a forest soaks a set amount, so a small fire in the woods leaves no smog and a factory outruns any land. Each
   step samples 16 columns (4 by 4) of every polluted loaded chunk, top block by the motion-blocking heightmap (so
   leaves and water count, short grass doesn't hide the soil), and the chunk absorbs their mean. No block ticks. An
   unloaded chunk keeps its last sample, or the default if never sampled.
2. **Rates (air per minute, whole chunk of that surface):** leaves 1.5 (`#minecraft:leaves`, which holds Dynamic
   Trees' leaves), grass block and moss 0.6, mud 0.5, farmland, other dirt and water 0.4, sand, stone and anything
   unlisted (built ground, snow, gravel) 0.02. A lit furnace makes 2 a minute: a forest soaks most of one, ten furnaces
   outrun any land and need scrubbers. In the model, a forest holds ten furnaces' regional cloud near a quarter of what
   bare stone does.
3. **The cumulative total counts what was emitted, never what was cleaned.** Per level, in `PollutionData`: each
   step's positive net emission per chunk (a scrubber in the same chunk nets it out first) plus positive `addAir`
   (Manifold and Oritech lines, a factory's vented air). It never falls.
4. **Evolution = 1 - 0.5^(total / 20000)** (`evolution_half`): half after about eight hours of a twenty-furnace base, a
   few percent for a campfire camp. Saturates at 1.
5. **Evolution feeds the raid band's pressure, not a new tier ladder.** `ThreatPressure.EVOLUTION` adds up to 30 (beside
   the air over the town's 40), so full evolution adds two or three raiders to every band and raises the nightly chance;
   one threat system. Invasions keep their own sizes for now; scaling their group counts by evolution is a one-line
   follow-up if wanted. `/exile pollution` shows the level total and evolution.

Next in the build order: drive shards and echo cores, #1116.

## The four code-built structures (#1226)

The purpose audit can't see inside structures built in code; each was read in its mod (data and classes) and its row
marked `verb:`. Defaults taken:

1. **Aquamirae's shipwreck is a vanilla shipwreck** (`minecraft:shipwreck` type in the Ice Maze), so its chests are the
   vanilla shipwreck tables the pack already grades. Kept.
2. **Goety's wrecked mansion stays beside the woodland mansion, at Act 2.** It shares the vanilla mansion's biome tag
   (dark forests), its chests roll `minecraft:chests/woodland_mansion`, and its Necromancer, Wraiths and Zombie
   Vindicators play the evokers' part. The #569 ring move ("Goety's structures by ring") never covered it because it
   has no `goety:has_structure` tag; moving it to the Hardlands would need its structure json overridden. Left as is:
   the mansion's loot and danger already sit at Act 2. New `structure:` row in goety.csv.
3. **The Nether fossil is terrain:** bone blocks to mine in soul sand valleys, scenery otherwise (#1193).
4. **Both hollow trees** (Twilight Forest's and its swamp copy) hold a `twilightforest:tree_cache` chest in a leaf
   dungeon with a Swarm Spider spawner, and bugs on the trunk. Kept.

## Mob jobs only code shows (#1238)

Each § 3 mob of [mob-uses-and-factions.md](../mob-uses-and-factions.md) was checked in its jar (or our source) before its
`mob:` row got a `verb:`. Where the claim didn't hold, defaults taken:

1. **Three mobs move to #1237 (give them a drop):** `goety:haunted_armor` is a hostile crypt guard, not a summon;
   `aether:aerwhale` lets only one hard-coded developer ride it; `legendary_monsters:fractured` has no boss bar and no
   loot table.
2. **No `#c:bosses` for the keepers or the ambusher.** Integrated Aether's four keepers aren't entity types at all
   (named Bogged, Breeze, Blaze and Valkyrie from the Meridian Observatory's trial spawners, paid in victory medals),
   and the ambusher has no boss bar; it drops lead through a tag, which the audit can't read.
3. **The ladybug is a healing companion,** not an aphid eater (C&C's healing-aura behaviour). The **wanderer** is a hunt
   (one named monster of the deep per lair, written in the Chronicle), not a road role.
4. **The fracture stays out of `#exile_core:gildable`:** gilding takes natural spawns only, and it appears where blocks
   break or things die. Its job is turning a music disc into the Fractured disc. Birt, flaminco, limpet and the stick
   bug are gildable now (critters.json `gild`), the jerboa already was.
5. **The rat joins `#exile_core:vermin`**, so killing one trains Pest Control, as the doc said it did.
6. **Not mobs:** Superb Warfare's DPS generator (a damage dummy), and `create_addon:potato_entity` and
   `enhancedcelestials:space_moss_bug` (lang keys with no registered entity) go into `purpose_passes.NOT_MOB`.
7. **Goety's summons get their own rows** (Act 5, keep), split from the `mob:goety:*` "in their structures only" row.

## Ian's evening card: Soulsight, reeds, ash air (#972, #1135, #1169)

1. **Soulsight is one merged brew** (Ian): the soul bead keys it, and hostile creatures within 32 blocks glow; the
   undead soul-fire trails are gone and the last-death smoke stays.
2. **The glow is the drinker's alone** (Ian: "Drinker only"). `exile_core.net.PrivateGlow` sends the drinker alone a copy
   of each lit mob's shared flags with the glowing bit set, so no client code is needed. Each second it re-sends, and
   it gives back the true flags of whatever leaves the set, when the draught ends, or at logout. Vanilla Glowing is
   no longer applied. The bit flickers off for up to a second when the mob's own flags change (it catches fire, it
   crouches).
3. **Reeds share a role** (Ian: "different items can serve the same crafting purpose. Reeds and Sugar Cane is fine").
   New item tag `#c:reeds` holds sugar cane, Blooming Nature's reed and its cattail. Vanilla paper now takes any three
   reeds (the `minecraft:paper` recipe is overridden), and four reeds make four Quark thatch beside its wheat recipe.
   Naturalist's cattail stays hidden: it isn't registered.
4. **Ash air needs a built room** (Ian: "Built roof only"). The `area` trigger takes `"room": true`. Then only standing
   in an enclosed room keeps the dose off: `RoomClimates.inRoom`, Core's room scanner, cached per spot for a minute.
   An overhang, a ledge or a cave mouth no longer counts. A respirator still stops it. The roof test (`shelter`)
   stays for any other area source that wants it.

## Join notices: none (#1259)
Defaults taken (Ian may overrule):

1. **Enhanced Celestials' announcement is gone with the mod.** The EC2 advert (`EC2AnnouncementScreen`) was in Enhanced
   Celestials 6.0.2.6, which Enhanced Celestials 2 replaced (#1254). EC2 Core opens screens only from its client
   commands, so nothing opens on join and no patch is needed.
2. **First Aid's knockdown notice never opens (Ian, 2 Dec 2026).** The first default kept it once per player per world,
   as the only place the pack's knockdown odds (CHANCE, 0.35) are shown; Ian: "We don't need the knockdown rules popup."
   Exile Core cancels `KnockdownNoticeScreen` in `ScreenEvent.Opening` (`body/compat/client/FirstAidStatus`), at opening
   and not at close, since First Aid re-queues a notice that closes unconfirmed. First Aid has no config key for it, and
   nothing waits on its confirm button. The odds themselves are unchanged.
3. **Unattended Exile Lens runs keep other mods' screens shut until the tour's first stop** (`LensClient
   .onScreenOpening`), so a join notice can't stall a boot test again. Vanilla screens (loading, pause) are left alone.

## The depth drops' ladder cells (#1242)

Defaults taken to give #347's seven depth drops their ladder jobs:

1. **All seven sit in the Fight pillar, as `also` tracks** beside each act's headline: heavyweight (Wrecking) at Act 3,
   abyssal amethyst (Abyssal Sight) at Act 4, and shadow silk, sculk bone, resonarium, corrodent teeth and the soul
   crystal at Act 6 as one "fit out for the dark below" kit. Each is a Tinkers modifier, which is the Fight pillar's
   `exile_tinkers:modifiers` slot; the headlines (the broadhead, tempering, Hushed) stay unchanged.
2. **The soul crystal goes to Fight, not Magic.** Its role row is `gear`: it feeds Tinkers' Soulbound in the echo shard's
   place, so its verb (keep a tool through death) is gear, and Magic 6's forbidden school doesn't use it.

## Macaw's classic trapdoor stays vanilla-wood only (#1232)

The issue read the Every Compat blacklist entry `mcwtrpdoors:classic_trapdoor` as a hand list contradicting the ledger.
It doesn't: the ledger hides all ten of Macaw's classic trapdoors for Chipped's same-named ones (#570), and
`tools/progression/unload.py` derives the same entry from the ledger (take the hand line out and `--check` reports the
section stale until it writes it back). Default taken: keep it off, and say why in the ledger
(`mechanic:everycomp_wood_sets`). The classic trapdoor is oak's trapdoor pattern in another wood, so neither Macaw's nor
Chipped has an oak one; every vanilla wood's is Chipped's; and Chipped's looks are vanilla-wood only since the 8 GB call
(#1047, no Every Compat Chipped modules). Modded woods therefore have the classic look as Chipped's other looks do:
not at all. The state cost (about 50 modded woods at 64 states, some 3,200) is not the reason. Undo with the Chipped
modules, not with Macaw's.

## Brew strength also lengthens brews (#744)

Ian (30 Nov evening): `alchemy.brew_strength` should make brews stronger **and** longer.

1. **One bonus, both verbs.** The same skill bonus (0.4 at 99) still grades each landing nearer the centre, and now
   also lengthens every timed effect by that share: `AlchemySkill.Brewer.lasting()` is `1 + strength`, so a level-99
   brewer's draughts run 40% longer. It multiplies after finishes and the masterwork's doubling
   (`AlchemyPotency.durationTicks(..., lasting, ...)`).
2. **Carried on the vial, fixed at the cauldron.** `AlchemyBrew.lasting` comes from the brewer who locked the brew in;
   the bottled `exile_core:brew` component saves it as `lasting` (an old vial, a shop ware or an EMI page reads 1).
   Whoever drinks it gets the brewer's length, so a skilled alchemist's vials are worth trading. Finishing keeps it.
3. **Coatings are not lengthened.** A coating's length is its hits, which already grow with grade; the bonus's grading
   half reaches them that way.
4. The skill line reads "stronger and longer brews" again.

## Engineering's second passive is spare parts; Trade warms townsfolk (#1266)

Ian (30 Nov evening): rewrite `engineering.breakdowns` as a verb that reads a system we already have; no breakdown
system gets built.

1. **`engineering.breakdowns` is now `engineering.spare_parts`** (0.3 at 99): a craft at an Engineering station (the
   engineering bench and the grand assembly table, both `"skill": "engineering"` in `exile/stations`) may hand back
   one of its parts unused. It is the stations' existing "less material" verb (`SkillPassives.spareOne`, already
   Construction's, Tailoring's and Cooking's), read through `SkillPassives.MATERIAL`, so it needed one map entry and
   no new system. Chosen over faster wrench work (Create's wrench already dismantles at once, so there is nothing to
   speed) and cheaper gear repair (that is Smithing's, via `GearRepair`). Recipes that craft back into their inputs
   are never spared, as for the other stations.
2. **`trade.relationships` is read now** (0.5 at 99): every good feeling a townsperson takes toward the player
   (a trade, a liked gift, a finished work order, courting, relief, defending the town) grows by that share, its
   fraction kept as a chance of one more (`Relationship.apply(value, event, warmth, roll)`). Bad events and the daily
   fade are never scaled. `Townsperson.feel` reads `Relationship.warmth`, which Exile Commons sets to the online
   player's Trade bonus; an offline player warms at the base rate.
3. **Still waiting on their systems** (left on #1266): `arcana.resonance_output` and `arcana.crystal_growth` (no
   Resonance machine or focus crystal exists; Liquid Resonance is a Create mixer recipe), `engineering.machine_speed`
   (each machine mod ticks its own way; a hook per mod is more than a small change), `exploration.survey_radius` (the
   map item that draws survey layers isn't built, #520), `tailoring.quality` (no tailoring quality grades exist).

## Defaults taken without a card (30 Nov, late)

Ian declined the question card, so the recommended defaults stand. Each is reversible; change it on its issue.

1. **#1267, Engineering's breakdown lines become wrench and build verbs:** Field Repair fixes a broken contraption
   block on the spot, diagnose reads a machine's stress or throughput, Engineering XP comes from building and
   wrenching machines, and Overclock costs fuel or stress instead of wear. As built:
   - **"Broken" is Create's own break:** Create pops a kinetic block when over-speed or a gear conflict hits it
     (`RotationPropagator`). Field Repair (30) wrenches such a machine back onto its spot with no new part; Overclock
     (50) lets one wrenched machine run past Create's speed limit without breaking, for twice its stress (stress, not
     fuel: every Create machine has stress, few burn fuel). Neither is read by code yet: #1274.
   - **Diagnose (60) is wired:** from Engineering 60 a wrench in hand counts as Create's goggles
     (`compat/Diagnose`, added to `GogglesItem`'s predicates), so Create's overlay reads a machine's speed and stress
     without goggles on. Belt Sense (Architect 30) keeps throughput on belts and pipes.
   - **`trained_by`** drops "repairing breakdowns" and names what pays today: building machines and multiblocks, a
     machine's first run of each recipe, wiring, and driving machines (#956). Wrenching a broken machine back pays
     once Field Repair is wired (#1274).
   - Percussive Maintenance, a niche skill, still rests on a breakdown state: #1275.
2. **#1266, spare parts stays Engineering's passive:** it is the same "spare one" verb that Construction, Tailoring and
   Cooking use at their stations.
3. **#1259, First Aid's knockdown notice is off (Ian, 2 Dec 2026):** see "Join notices" above.
4. **#1232, classic trapdoors stay vanilla-wood only:** Every Compat's Chipped module stays off, which keeps the 8 GB
   budget (#1047).

## Lane skills26: skill generator inputs, Field Repair, Overclock, Percussive Maintenance (30 Nov, late)

1. **#1276, the generator follows what shipped:** `gen_skills_30.py`'s inputs now carry the hand edits, so a rerun
   keeps them: Farming's yield tooltip "crop and animal yield" (#744, in `STATS` and the draft), Summoning's clay
   warband in `trained_by` and its level-1 unlock (#1050, through `TRAINED` and `UNLOCK_EDITS`, which now applies to
   Summoning too), and Engineering's Dual Patterns icon, Create's mechanical crafter (#959, in `legacy21/_icons.json`).
   The Fleetmaster drop (#1154) was already in the inputs.
2. **#1274, Field Repair and Overclock read Create's pops:** a mixin on `RotationPropagator.propagateNewSource` records
   every `destroyBlock` pop (over-speed, flicker, opposing directions, two speeds in one network) per level for three
   days (`compat/CreateBreaks`). Defaults taken:
   - **Field Repair (30)** is a main-hand wrench click on the face next to the empty spot. It puts the block back with
     the same state and takes back the parts it dropped, from the ground within four blocks or from your pack. If the
     parts are gone it refuses, so nothing is duplicated. If the network still overspeeds, Create pops it again. The
     first repair at each spot pays the machine's `machine_xp` build XP, or 2 for a shaft or cog
     (`EngineeringLedger.repair`).
   - **Overclock (50)** is a wrench in the off hand with the main hand empty, so Create's rotate and dismantle clicks
     stay as they are. One mark per player in any dimension: a new mark moves it, and the same block again clears it.
     Over-speed is skipped for any pair of blocks that includes the marked one, so the speed-up has to go straight
     into that machine. Anything it drives past the limit still pops. Flicker and conflicts still pop it. Its stress
     impact doubles for every machine that uses `KineticBlockEntity`'s own stress lookup.
   - `trained_by` adds "and wrenching broken machines back". The Overclock text now says "off-handed".
3. **#1275, Percussive Maintenance rebuilt on Create's breaks (option 1, the default):** a thump is a fist or a blunt
   weapon (`#exile_core:weapons/blunt`) hitting a block beside a popped machine's spot. It puts the machine back with
   a chance, taking back its dropped parts as Field Repair does: one in ten, one in three from Good Thump (20), plus
   the "+30% chance a thump works" bonus. A thump that works pays `exile_core:thump` (5 XP, at most once per 30
   seconds, so a still-overspeeding machine can't be farmed). The second bonus, "harm to the machine", becomes "less
   hurt to your hand when a thump misses", because a missed bare-fist thump deals one point of damage. No line names
   a breakdown state now. Sweet Spot, Kick Start, Fixed It, Rattle Test, Sympathetic Tap, Spite Fix and Hammer Time
   are rewritten on Create's pops and stress. They are still text only: #1280.

## Mob drops into existing systems (#1237)

Each mob left in § 2 of [mob-uses-and-factions.md](../mob-uses-and-factions.md) (19 still listed by `check_purpose.py`)
was checked in its jar first. No new item was needed: every drop is one the pack already uses. Defaults taken:

1. **The mod's code already gives it a job, so no second drop** (`verb:` only): the hammerhead sheds shark teeth as it
   bites (Serrated); the cachalot drops ambergris and its tooth in code (the echolocator); the alligator snapping
   turtle is sheared for spiked scutes (Tinkers Thorns); the hangers drop a coil when killed (Tinkers Grapple); the
   endergrade is a mount (saddle, chorus on a stick); and **the basilisk is a mount** too (a chested horse in Mobs of
   Mythology's code), so the planned basilisk eye isn't made. The snapper scute and hanger silk weren't needed either.
2. **New loot tables in `datapacks/exile-progression`**, each one existing item with its use: spectre, phantom
   membrane (slow fall, levity); droul, mosquito blood (`alexsmobs:blood_sac`, the leech flask's lifesteal, standing in
   for "droul ichor"); catacombs zombie, Goety's grave dust (the planned grave dust already exists); adherent, ink sacs;
   tortured soul, a soul bead (Soulsight; Aquamirae has no soul fragment); haunted armor and the fractured, Goety's
   ectoplasm; aerwhale, ambergris (a whale, like the cachalot).
3. **The warped enderman drops ender pearls,** and the warped ender pearl is merged into the pearl (as the purpose map
   said), so the item has no second, use-less copy.
4. **The Dead King soul isn't a mob:** it is a plain Entity the Dead King leaves as he dies, so it can't drop. Its
   row says so; the Dead King's tables pay.
5. **The audit follows tables that roll other tables** (`purpose_passes.Ctx.table_items`): Twilight's rising zombie
   rolls the zombie's table, so its rotten flesh counts.

## The pylon arm takes IE's MV connector (#1113)

Default call (sweep lane, not Ian's): the less destructive fix. Light Bulb Addon's (Create Advanced Electricity's)
pylon arm takes `immersiveengineering:connector_mv` where it took Crafts & Additions' connector, cut by #1044. MV is
the tier that fits: the pylons open at Act 4 behind Engineering 22, as IE's MV wire does, while IE's HV connector is
aluminum at Act 9. The recipe override in `datapacks/exile-progression` now loads only with both mods, and the
`high_voltage` matrix link takes its part from `immersiveengineering:wires`. Neither the ledger nor the create-power
family doc says to merge the pylon line into IE's wire, so it stays.

Left open for Ian (#1278): the pylon arm is a Crafts & Additions wire node in its own code, so the
pylons still string CA spool wire 128 blocks between their arms. That keeps a second overhead wire beside IE's MV line
at Act 4; the IE connector is only a crafting part, not what the pylon connects to.

## A townsperson's dish is graded at their Cooking level (#1233)

Default call (sweep lane, not Ian's): the Cook's Table is a `Workable.Station` like the workshop tables. A
townsperson's dish has no player grade, so it is rolled at the worker's Cooking level alone (`Cooking.gradeAt`:
`Cuisine.rollGrade` with the level's own grades and its share of the flat bonus, no perks), and stamped with that level
as the cook level. That is the roll a player of the same level gets before skill-file perks, so a townsperson cooks no
better than the player who trained to that level. A townsperson spends no calories and trains no Cooking XP from the
dish (their trade levels through the station turn, as at every station). Their finished dish waits on the table for
the worker to take into the *out* crate; a player's still pops out on top, and a player who clicks the table while a
townsperson's dish waits takes it. The player's own ingredients now also come from *in* crates touching the table, as
at the workshop tables.

## Remembered brews and bookmarks (#1220)

Default calls (sweep lane, not Ian's), for Ian's "once you discover one, you shouldn't have to redo it":

1. **A brew is remembered when its first vial is bottled,** for the player who bottles it (a brew from a card counts,
   so a card handed over is learned by using it). Remembering trains nothing; the brew's XP was paid as before.
2. **Keyed by the base's map and the set of effects,** so a compound that shares an effect with a pure brew is its
   own recipe and never overwrites it. **Better** is a higher mean landing accuracy (closer to dead centre); an equal
   or worse brew changes nothing, and the better one keeps the old one's bookmark.
3. **Choosing a bookmark at a cauldron is by what you carry:** an empty hand on a fresh, heated pot follows the first
   bookmark of its base (in the order remembered) whose makings are in your pack, exactly as a recipe card would
   (ingredients taken, no steering, the card's small XP). With bookmarks but no makings it knocks; with no bookmark
   for that base the pot is only looked into, as before. The scheme shows up to four bookmarks on a strip above the
   sheet on a fresh pot, and ticks the nodes you have brewed before.
4. **The list lives in the Ledger, not on the scheme** (the scheme is a HUD that never takes the mouse, so nothing on
   it can be clicked). **The Ledger has a Brews spread** (a new ribbon): every remembered brew by base, with its
   makings and accuracy; the ribbon toggles the bookmark; "Brew it here" repeats at the cauldron you look at, else the
   nearest fresh pot of its base within 4 blocks; "Write a card" costs one paper from the pack (free in creative).
5. **Memory lives on the player's alchemy attachment** (`AlchemyData`, copied on death), so it survives relog and
   death; it is per player, and a card is how a recipe is shared.

## One recipe-viewer index: JEI's GUI off beside EMI (#1263)

Default call (sweep lane mem30, not Ian's): JEI stays in the pack as EMI's plugin source (#338) but starts no GUI of
its own. Exile Compat's `jei/EmiOnlyJei` calls JEI's `IJeiFeatures.disableJeiGui()` when EMI is loaded, the switch JEI
offers for exactly this, so no JEI ingredient list, search index, overlay or bookmarks are built. EMI's JEMI still reads
recipes, categories and ingredients from JEI's library half, which keeps one small registered-ingredient index of its
own. Not taken: dropping JEI (about 30 JEI-only mods' recipes would leave EMI) or a mixin into JEI's startup (the API
switch does the same). Undo: drop the `JEI_GUI_OFF` entry. Measuring the saving is left to Ian (docs/memory-budget.md).

## Advanced Electricity's camera samples textures lazily (#1265)

Default call (sweep lane mem30, not Ian's): the camera's texture colours come back, sampled only for blocks a camera
actually looks up, instead of the whole registry after every join. The server asks one connected player at a time for
up to 128 missing blocks; that client samples 16 a tick with the mod's own per-face sampler and uploads through the
mod's own packet. Bound: 4,096 blocks per server run (about 8 MB at most, against roughly 90 MB for the old full
table on the server). Until a block's colours arrive, the camera draws it in its map colour, as before. Not taken:
sampling on the client from what the player's own chunks hold (a camera can watch land the viewer hasn't loaded).
Undo: drop `ELECTRICITY_LAZY_TEXTURES` (the camera then has no textures at all, and the whole-registry sampler runs
again only if the `BlockTextureSamplerMixin` cancel goes too).

## Percussive Maintenance's unlocks and branch, wired (#1280)

Default calls (sweep lane, not Ian's). Each line is one check in `compat/Thump` or `CreateBreaks`; the math is
`ThumpRules` in exile-rules (unit tested).

1. **A kick is a thump.** Kick Start (70) is a fist or blunt-weapon left click on an overstressed machine: for 1200
   ticks its network's members hear a capacity at least equal to their stress (`KineticStressMixin` on
   `updateFromNetwork`), so it turns, and the client agrees because that capacity is what the block saves. Added load
   during the kick can still stop it. A kick lapses on restart. A network can be kicked again once a kick wears off;
   no cooldown beyond that. Text now: "thump an overstressed machine and its network turns for a minute".
2. **Fixed It (99) covers over-speed only.** It reuses Overclock's pair exemption with a one-day expiry
   (`CreateBreaks.speedExempt`) and doubles no stress. Flicker and gear conflicts still pop the machine (a conflict is a
   wiring mistake, and skipping that pop would leave Create's propagation half done). Text: "can't pop from over-speed
   for a day".
3. **Jiggle the Handle (30) is rewritten.** The pack has no jammed doors, hoppers or chutes, and building a jam state is
   a new system. The nearest Create failure that a jiggle fits is flicker: Create pops a machine whose speed changes
   too often (tally past 128). A thump clears the tally (`FlickerSettle`). Text: "a thump settles a machine whose speed
   keeps flicking, so Create won't pop it for that".
4. **Hammer Time (90) means any blunt weapon** (`#exile_core:weapons/blunt`: maces, Tinkers' sledge hammer, war pick,
   battlesign). The pack has no separate hammer tag, and the thump already accepts exactly that tag. A fist never
   counts.
5. **Sympathetic Tap (50) rolls once.** One roll per thump; with the node it applies to every broken spot beside the
   block hit (each still needs its parts); without it, only the first (in `Direction` order). Spite Fix (70) is per
   spot: a spot whose pop came within a day of its previous pop goes back whatever the roll. Pop times survive a
   repair (`CreateBreaks.lastPop`, saved). XP is paid once per thump, still rationed to once per 30 s. A missed fist
   hurts only when the roll failed and nothing went back.
6. **Sweet Spot (45)** sends electric-spark particles to the skilled player only, at every broken spot within 16
   blocks on each axis, on `Diagnose`'s existing once-a-second player tick (which also lets worn-off kicks stop).
7. **Rattle Test (15)** plays a chain rattle to the player alone, its pitch rising linearly from 0.5 (still) to 2.0 at
   Create's `maxRotationSpeed` (`ThumpRules.rattlePitch`, theoretical speed so a stalled machine still reads). No
   number is shown: you hear it.

## Faction standing per town (#1239)

Ian's calls (DESIGN-CALLS.md § Mob uses and factions): reputation by trade and gifts, not a truce; −100..100;
hostile below −25, wary, friendly from 25, allied from 60; the Hush, the Gleaning and the Cinder Host locked. Defaults
taken (exile-rules `FactionStanding.Tuning.DEFAULTS`, Legends `factions/`):

1. **Amounts:** a gift +5, a trade +2, a member killed −10, a resident or recruit −30. A wary town reaches friendly in
   five gifts and allied in twelve; three kills undo a friendship.
2. **Three gifts a day** per town and faction; a fourth is refused (Cue "no") and kept. Standing is earned over visits,
   not bought with one stack.
3. **A gift goes to the nearest town in the dimension**, however far: there is no "home town" per player, and towns
   are shared on the co-op server. With no town in the dimension the gift is refused.
4. **Only a player's kill counts** (directly or by their projectile), on the town's ground or within 32 blocks of it.
   Raiders and invaders are exempt: their deaths are war, so beating a band never sours a wary town.
5. **Wary members ignore any non-monster** near the town (players, townsfolk, golems) unless it struck them; they still
   fight monsters. Raiders and invaders never stand down.
6. **The Hollowed and the biters are locked** too: neither is one of Ian's four friendly sides (the Hollowed's way in is
   the defector, #557; biters answer smoke).
7. **Umvuthana start at −50**; Umvuthi's fall lifts every town to at least 0 (wary), never lowers.
8. **The Chronicle notes tier steps** (major), and the herald a kill once a day per town and faction (minor), not every
   point of change.
9. **Iron's magehunter vindicator** joins the Hollowed Muster's third (one) and fourth (two) waves as a breacher.
10. **A returning raid leader** whose force a town is now friendly with doesn't come (`/legends raid` says it is spared).

## Iron-gall ink (#1124)
Defaults taken from the early-chemistry calls (docs/progression/chemistry-early.md §3.2):

1. **Iron-gall ink is mixed at the leaching tub, cold** (#1124). One tannin, one green vitriol, one redstone (the
   vermilion) and a glass bottle make one bottle of Iron's common ink, matching the mixer's 250 mB. The tub's own
   water stands in for the mixer's. No heat: iron-gall ink is a cold steep.
2. **Common ink keeps its Arcana 5 gate** in the ledger; making it at the bench trains Chemistry, as every lab batch does.
## Kick Start cools down (#1280)

**One kick per network per day** (24,000 ticks), a default. Without a cooldown, kicking a network every minute kept an
overstressed setup turning forever, which undoes Create's stress budget. The cooldown is kept per network id and isn't
saved, the same as the kicks themselves. Rebuilding a network gives it a new id, which is the price of not saving it.

## Pelts and pelt rugs (#1236)

Default calls (sweep lane, not Ian's), building Ian's pelt call (DESIGN-CALLS § "Mob uses and factions", item 4):

1. **A pelt drops only to a player's kill, on a coin flip; every kill from Hunting 99.** The doc says the tag drops
   a pelt and that the 99 unlock "now means a pelt from every kill", so below 99 it is one kill in two
   (`PeltRules.BASE_CHANCE`). A mob killed by anything but a player (wolves, a turret, fall damage) drops none; nor
   does shearing or brushing one. The 99 unlock now reads "every kill of a pelted beast gives its pelt".
2. **Salting is its own step on the stump:** one pelt and one salt (`#c:dusts/salt`) make a salted pelt
   (`exile_core:pelt_salting`, a two-cell recipe that keeps the species). Only a salted pelt dries into a rug (12000
   ticks, a little longer than leather); a bare pelt on the rack stays a pelt. The rack's fixed result takes the
   pelt's species through `mixin/DryingRackKeepsMixin`. A pelt (salted or not) is still a raw hide and tans.
3. **A rug is a hunt trophy in every way but the ward.** It carries `exile_core:trophy`, so it scores on the
   furniture table's hunt row, is a museum donation when laid in a museum, and its first laying per species pays
   Hunting's mount XP. It does not ward its species from town (`#exile_core:hunt/no_ward`): the ward stays the 50th
   kill's verb, and a one-kill rug would otherwise make the banner pointless for 22 species.
4. **Naturalist's tiger joins the tag and shares the tiger rug.** Alex's tiger no longer spawns (cut as Naturalist's
   duplicate), so without it the tiger rug, one of Ian's big five, could not be had. The tag is otherwise the doc's
   21.
5. **The rug is one block with a `pattern` state** (the tinted rug and the big five's five), laid flat like a carpet,
   head away from whoever lays it. Art: `tools/textures/pelts.py` (the tinted rug and pelt in spawn-egg layers; the
   big five drawn on their own: the tiger's stripes, the snow leopard's rosettes, the gorilla's silver saddle, the
   elephant's ears, trunk and tusks, the rhino's horn and folds). Three fur ramps added to `palette.json`.

## The salt line (#1126)
Defaults taken from the early-chemistry calls (docs/progression/chemistry-early.md §3.4):

1. **The salt is the item.** Using sea salt (the salt pan's, Act 0) or any `#c:dusts/salt`
   (`#exile_core:salt_line_salts`) on the ground sprinkles a line, after the clicked block's own use, so a chest or
   the salt pan still opens. No salt line item and no recipe (rule 7). Rock salt is left out: it is a lump to grind.
2. **Warded = `#minecraft:undead` + `#c:spirit`.** That covers zombies, skeletons, phantoms, the Twilight, Quark and
   Goety wraiths and Goety's spirits. Iron's Spells registers no ghost mob (its summoned zombie and skeleton are
   undead). Flyers path through the air and are not stopped: a salt line is a ground ward.
3. **Pathing, not a wall.** Warded mobs won't plan a path onto the line or the blocks touching it (vanilla caches path
   types without the mob, so the line uses the wither rose's `DAMAGE_CAUTIOUS` type, which no vanilla mob minds, and
   warded mobs get malus -1 for it). A mob knocked onto it is not pushed back.
4. **Upkeep.** Rain on the line clears it at a random tick (about a minute of rain per block); flowing water washes it
   away; breaking it gives nothing back. One Warding XP per line sprinkled.

## Kobold bands and snares (#1284)
Defaults for the kobold warrens' nightly band (`legends/raid_forces/kobolds.json`):

1. **Swamps and caves draw them**: `#c:is_swamp` or `#c:is_cave` within 48 blocks of the town's centre, on the
   surface or up to 48 blocks under it (cave biomes lie under the surface). Wary towns draw them too; only friendly
   and allied towns are spared, the same line as every faction's bands.
2. **Smoke wins over swamp**: a town that clears the biters' line (0.1 air) still draws the biters. The higher line is
   the more particular force, as before.
3. **Kobolds from Act 1, warriors from 2** (their ledger acts), all melee: the other roles send melee kobolds.
4. **One snare per kobold**, laid at its feet once it is within 32 blocks of the town's centre and not fighting. The
   snare is a new world-only block, `exile_legends:snare` (no trap block in the pack fit: the rat trap catches rats,
   and Structure traps, #1197, are turrets). It reuses vanilla's tripwire and stripped spruce textures, so it has no
   new art.
5. **A snare holds, it doesn't hurt**: the first player (not creative) or townsperson to walk in gets Slowness VII for
   3 seconds (no walking), and the snare is spent. Monsters step over it. It drops nothing, breaks with one hit and
   rots after a day, so a night's snares don't pile up round the town.

## Angler nodes on Tide (#1150-#1153)

Ian (30 Nov, question cards): lures wear out slowly and are mended at the bench; night lines are a baited rod in a
rod holder; Legend Seeker marks the two biome legendaries on maps and shows the other five as signs on the water.
Defaults taken:

1. **Lure (#1151).** `exile_core:lure`, a tied fly, goes in the rod's bait slot (the Tinkers rod by hand) and wears by
   one per fish instead of being eaten (Tide fork change 8): 64 fish to a lure, read as Ian's "about 64 casts" since
   bait is spent per fish. Bait speed +1 (Tide's plain bait is +2), no luck. Tied from an iron nugget, a feather and
   string; mended with a feather (a fresh lure back); both at the workbench and both train Fishing
   (`exile/recipe_skills/fishing.json`, Fishing 30, soft). Only an angler with Lure Making can put one on a rod.
2. **Fly Casting (#1150).** No call on the cards, so the lean one: with the node, a cast lands on the water (or block)
   the angler looks at, up to 24 blocks off, whatever the charge (looking at nothing in reach casts as Tide does). The
   fish to target is the species held in the other hand (one caught before): it bites four times as often, still
   only where its water's gates let it bite. Both are Tide fork hooks (change 9) fed by Core.
3. **Night lines (#1152).** The rod holder (`exile_core:rod_holder`, two sticks and string, placed only with Night
   Lines) takes any rod (vanilla-style or `#tide:casts_tide_hook`, so the Tinkers rod) when there is water in front of
   it, level or one down. Once a night, in the hour before sunrise (22000 to 23000, so night fish still bite at "dawn"),
   a baited line rolls one Tide fish for its setter: their catch gates and luck, the rod's bait used, the rod worn by
   one, one fish taken from the chunk's trap stock (shared with Fish Traps; an empty stock catches nothing). The catch
   waits on the line; use the holder empty-handed to take it, again to take the rod. The setter must be on the server
   at that hour (an offline setter's gates can't be read), and the chunk loaded. A line is a machine like a trap: it
   trains no one. The holder reuses vanilla's stripped spruce and dark oak textures, so it has no new art.
4. **Legend Seeker (#1153).** One mark (`exile_core:legend`, a gold fish icon) for the nearest deep ocean, which both
   biome legendaries share, put on every filled map the angler carries (off hand included) whenever they land a catch
   in the Overworld; a map is marked once. The atlas shows it for maps it holds after they are marked. The other five's
   signs (a splash and a glint, sent to that angler alone, every two seconds near them) mirror Tide's data: devil's
   hole pupfish on water with its surface at 20 to 30, midas fish below 41 (its luck 5 isn't shown), alpha fish over
   the Overworld void, voidseeker and dragon fish over the End's void (Tide's default void heights). None of the five
   keeps an hour in Tide's data, so "at their hour" is any hour.

## The Drowned Muster (#1240)
Defaults for the 14th invasion (`legends/invasions/drowned_muster.json`):

1. **Act 4 is the Foundry Keeper's fall** (`boss/foundry_keeper`), the Deep Ones' ledger act and the Gleaning's
   unlock too. Two invasions may share an unlock; they never share a night (one a night across the world).
2. **Seaside is an ocean or a beach** (`#minecraft:is_ocean`, `#minecraft:is_beach`) within 48 blocks of the centre,
   sampled like a raid force's biomes. Rivers and lakes don't count.
3. **New moon: heralded the night before** (day % 8 = 3), so it comes on the new moon. With one night in eight
   eligible, the chance is 0.5 and the cooldown 7 days, so it can come every new moon and comes about every other.
4. **From the water**: the herald and each wave take the nearest of the eight sides with open water 48 blocks out,
   so later waves still come round the shore; a town whose water isn't loaded gets a land muster as usual.
5. **No harbour chain in the pack** (Macaw's has none), so the water gate's answer is Macaw's iron portcullis
   (forge, Smithing 5), already gated. Knights are the breachers, which break the wooden one.
6. **The drop is abyssmarine, two per invader killed** (rule 4: the mod's own item, the Deep Ones' ruin stone), cut
   into the sea wall at the masonry table. A new optional `drop` on any invasion file; the Deep Ones' own loot tables
   stay empty.
7. **Four waves**: five deep ones; then deep ones and two knights; then knights and a mage; then three knights and two
   mages among the deep ones. Group sizes scale with players watching as every invasion's do.

## Verdigris is a pigment (#1288)
Verdigris dust (`chemlib:copper_carbonate_dust`, crushed from patina copper, #427) had no reader until verdigris alloy
lands (#934). Default taken: it is the blue-green pigment it was historically, so one dust makes one cyan dye on the
crafting table (`minecraft:recipe/cyan_dye_from_verdigris`), the way lapis makes blue. It plugs into the one colour
framework (the 16 vanilla dyes), and through cyan dye into glazes (glazed terracotta, Lili's Pottery) and the Alchemy
tab's dyes ingredient. Not a fungicide (the pack has no crop disease) nor a patina step (a placed-copper verb would be
new code for a builder's shortcut). The alloy stays its gear role (Sunfed) with #934.

## Boss levers test a condition (#1130)

Defaults taken while coding the three built bosses' levers as conditions; Ian to confirm.

1. **What counts as cold for the Keeper is data.** The `exile_frontier:quenching` tags: fluids `#minecraft:water`;
   blocks `#minecraft:ice` and `#minecraft:snow`; damage types `#minecraft:is_freezing` (with Ars's frost) and Iron's
   `ice_magic`. Rain, freezing ticks (powder snow, frost spells) and a snowball hit count too. Every cold contact is
   equal: timing (white heat or not) is the lesson, not how much water. Rime oil isn't wired; it would count if its hits
   freeze.
2. **Cold boils off and counts once a second.** The Keeper turns the water, ice or snow it touches to steam, so a
   bucket is one douse; a running pipe steams it every 20 ticks and keeps it from glowing white, which also costs the
   group the brittle window. The plan's "placed water hisses away, the sluices are the only quench" is dropped.
3. **The Keeper's glow is particles until the renderer tints it.** Flames from 80 heat (quenchable), white sparks and a
   flute "kettle" whistle at white heat, a spark ring at 6 blocks while it plants. Heat is synced (`heatLevel()`) for
   the art branch's tint. Blowout: 14 damage and 3 s burning inside 6 blocks, heat to 40.
4. **The Regent's stacks are a stand-in.** Until the Regent's Forge court is built, the summon (and a Recurrence
   re-fight) stamps four 3-tall forge-pillar stacks at (±7, ±7), each topped with a crimson trapdoor as its damper:
   flipped by hand, by redstone or by a machine, and the top is in reach from the ground. Corners with no floor get no
   stack; fewer stacks read the plan's table by share. Stacks crumble when the Regent dies and are reused if a fight
   ends without a death. A flue is choked when its vent or the cell above is spanned by a collision shape across both
   horizontal axes (a block, slab, shut trapdoor or flat sail).
5. **Stoke without the walk.** The stand-in Regent stokes from where it stands: a 20-tick tell (a bellow and a line of
   flame to the flue), then the flue blows open (a damper flips up, a cap drops as an item). Backdraft: 18 damage
   within 8 blocks, 8 within 3 of each stack's foot, after a 40-tick draw with a flame ring at 8 blocks. The plan's
   held crank (120 ticks) waits for the damper wheel block.
6. **Lee counts bodies, and weight helps.** The lee ray (3 blocks upwind from the chest) is blocked by any solid block
   or any entity at least half a block wide except items, orbs and projectiles, so a golem, servant, friend or
   contraption is shelter. Knockback resistance takes off its share of a shove, capped at 80%. Hollow's aimed gust now
   respects lee (the plan's intent); the lift of a gust falls with its shove.
7. **The Warden's wool.** The plan ignored vibration occlusion in its arena; under rule 13 wool and soundproof glass
   halve the noise that passes through them and wool underfoot halves step noise, while placing them stays loud and
   temporary (docs only; the Warden fight isn't built).

## Invasion leaders as barred minibosses (#1166)
Defaults for thin spot 5 of `terraria/bosses.md` (the invasion file's `leader`, `raids/invasion/InvasionLeader`):

1. **Reuse, don't add.** The bar is a plain `ServerBossEvent` over the leader's health beside the invasion's points
   bar; grace is Frontier's `AttackDirector` (a big hit, a fifth of the player's health, gives that player two
   seconds in which the leader's hits don't land, since a foreign mob's tells can't be held back); scaling is Core's
   `PartyScaling`; the leash is Frontier's `BossArena`, 80 blocks round the town's centre (a wave musters 48 out).
2. **The leader is an invader too**: it comes with the last wave unless the file says otherwise, is worth 10 points
   by default, and the invasion isn't won while it stands. Its drop comes on top of the invasion's, and its fall is a
   Chronicle line with the defenders present.
3. **Smog Night's leader is a behemoth biter, the Stackfed**, at three times its health, not a new soot-wraith mob
   (lean: the roster is MineTorio's). It is fed while the air of the chunk round its stack is at or over the
   invasion's own line (0.25), and fed it takes half of every hit; the tell is a smoke trail from the stack and "fed by
   the stack" on its bar. It drops eight Immersive Weathering soot, the invasion's canon stuff.
4. **The Cinder Host is built so its Wildfire can lead it** (row 5 of the roster; its data was #557's). Blazes and
   piglin brutes only, as the design says; blazes' fire charges are its fire until the Arsonist role lands (#555),
   brutes breach, and piglins sent by an invasion don't zombify. The Wildfire keeps its own health and shields (it is
   already a mid-boss); cinder pitch waits on #556. It needs Friends&Foes, and the Slag Regent's fall unlocks it.
5. **The Gleaning's elder and the Eclipse's last elite wait for their invasions**: the elder's verb needs the Thief
   role and the stores target (#555), the elite's the Starborn and the Starwake. Each becomes a `verb` of its own then.
   **Done 2026-12-09:** `blink` makes the elder a thief of the biggest stack (the thief's rule: no blinking while it
   holds it); no leash while it carries, portal motes from 60% of the way out, and at the thief's edge (48 blocks) it
   blinks away with the stack. `crater` reads the Starfall crater structure under the leader: each crater (its start
   chunk) always gives the same one of its variant's tricks; out of a crater it keeps the trick it has. Until the
   Starwake (#2288) puts craters near towns, the Eclipse leader mostly fights with the one trick it rolled.

## Reach gates test a quantity from any source (#1131)
Each Reach gate (#461 to #464) tests a quantity delivered into it, read through one of Exile Core's shared measures,
and never checks which machine delivered it. The plans are in `reach-gates.md`, and `problems.json` lists the roads
(`reach-gates`). These defaults are balance numbers to tune in play, kept in one data file per gate
(`data/exile_frontier/exile/reach_gates/<gate>.json`):

1. **Great Flywheel: a 1.57 GJ store**, which is 65,536 su for two in-game days. Bearing friction takes the first
   4,096 su, so a trickle never fills it. Slower sources fill it slower, so a paddock of horse cranks is a real road,
   taking days.
2. **Mega Foundry: every hearth position at Blazing or above for one in-game day**, read through `Heat`. Create's
   blaze-burner level counts as a rung (Kindled is Hot, Seething is Blazing), so blaze burners and Sorcerer Blaze
   Burners both count. #462 first said the Kiln opens on Starfire. #1131 lowers the gate to Blazing so that more
   than star matter can open it. Starfire stays the foundry's lasting job.
3. **Discharge Tower: one pulse of at least 16,384,000 FE (1.64 GJ)**, four layers of 4,096,000 FE. That is close to
   the Flywheel's store, so neither grid's gate is cheaper. Each storm strike on the rod crown gives 1,024,000 FE,
   and Resonance enters only through Resonance Coils at `ResonancePower`'s rate.
4. **Prism Array: hold 1,024 FE/t-equivalent of light (one fully fed Enderic Laser) for a quarter day.** Each mirror
   under open sky gives 32 FE/t-equivalent in clear sun from tick 3,000 to 9,000, half in rain and none in a storm or
   at night, so 32 mirrors hold a focus through a clear midday.
5. **The storm road's lens is knowledge** (reading the forecast and catching the lightning), and the sun road's lens
   is build. `check_problems.py` has no weather lens, so none was added.

## Hand-made reagents and element salts in the cauldron (#1127)
Defaults taken for `chemistry-early.md` section 4 (items 1 and 2); Ian to confirm.

1. **Old ingredients keep their paths; only their items change.** Brew nodes sit where their key ingredients' paths
   land, so moving bone ash, quicklime, mercury or magnetite would move every brew keyed on them. Bone ash is
   `chemlib:hydroxylapatite`, quicklime `chemlib:calcium_oxide_dust` (spawn's shell fragments dropped: shell is
   quicklime's input, not quicklime), mercury `chemlib:mercury`.
2. **Magnetite dust is ChemLib's iron oxide** (`chemlib:iron_oxide_dust`, the pyrite roast's byproduct, Act 0).
   ChemLib has no magnetite and vanilla lodestone is Act 5 (netherite), so "crushed lodestone" can't be the source
   while the Magnet draught is Act 1. The name stays Magnetite dust (black iron oxide).
3. **The Quick finish is quicksilver.** It was a ghast tear (Act 4) on an Act 2 finish; now `chemlib:mercury` (Act 2,
   the retort), which closes that hole.
4. **One salt per element, heading toward its property** (restorative north, stimulant east, toxic south, volatile
   west). New rows: charcoal (carbon, west), sulfur (west), potash (potassium, east), green vitriol (iron, north: the
   iron tonic), litharge (lead, south; the cupel's byproduct, Act 2), phosphorus (west then east: volatile, then
   stimulant) and verdigris (copper, Act 3). Existing rows stand for the rest: bone ash for calcium (calcium phosphate,
   north), silver dust, mercury and gold dust. Sodium and nitrogen are already on the map as the sea salt and saltpeter
   turns, so they get no second row. Tin's property is none, so it has no row.
5. **Catalytic doubles back.** Copper's property has no compass point, so verdigris's path runs out north-east and
   back (net half a unit east): it moves the marker past nodes without carrying the brew far.
6. **Arsenic keeps its poisonous potato** until its Act 5 ore lands, as the issue says. Herb and critter stand-ins
   stay for #58.

## The Wixie and the locate ritual come back as roads (#1155)

Defaults taken (no card), under README rule 1's many-roads exception; reasons in [rule1-review.md](rule1-review.md):
1. **The Wixie, Act 4, brewing off.** Ars 5.13.5 has no config key for the Wixie cauldron's potion mode, so Exile
   Core's `WixieNoBrewMixin` (compat, applied only with Ars) returns no recipe for a potion; the Wixie still crafts.
   Its source is Ars' own: dispel a witch below half health (Dispel glyph) for shards, the charm at the apparatus with
   a sapling, gold and a crafting stump (Ars' emerald and brewing stand dropped). The hat and thread stay cut. The
   Wixie's Enchanting Apparatus (Ars Additions) keeps its Act 4 row and now has a source. GameTest written, not run:
   `exile_core:wixiegametest.wixiecraftsbutneverbrews`.
2. **Ars Additions' Ritual of Locate Structure, Act 5.** The tablet takes an amethyst shard and the brass compass in
   place of the cut wayfinder and the vanilla compass; the pillager outpost's offering is a dark oak log, not an
   emerald (rule 8); the arcane library's (a cut structure) stays off. The wayfinder it hands back is kept, with its
   own recipe off. The item shares its name with the Wayfinder townsperson; left as Ars names it.

## Roads to the Moon (#1132)
The Moon has three roads (`moon-roads.md`, `problems.json` problem `moon`). The first landing stays the rocket's set
piece, and the other two need something placed on the Moon first. These are the defaults:

1. **The rocket's lens is move, not tech.** A rocket is a vehicle, its matrix pillar is `move`, and the End void's
   airship road is filed under move. Spatial IO is the tech road.
2. **The portal's anchor is a vanilla lodestone, bound with a lodestone compass** onto an Iron's portal frame. The
   binding works for any lodestone in another dimension, so the portal tests a condition (a lodestone at the bound
   spot), not the Moon. Build: #1291.
3. **A crossing costs 100 R from the traveller's own Resonance pool** (the Iron's mana bar), not from piped Liquid
   Resonance. The cost belongs to whoever crosses, and the rhythm is to wait for the bar to refill. Only players cross,
   with their inventory and what they wear. With no lodestone the frame stays dark and nothing is spent. 100 R is a
   balance number to tune in play.
4. **The third road is AE2 spatial IO** (ship yourself in a cell over a quantum ring). It is stock AE2 at Act 9, so
   nothing new is needed. It is the bulk road: a whole sealed room, at spatial IO's power cost. The Moon base stays
   loaded with an Outpost Deed, because AE2's spatial anchor is cut. Nobody has checked it on the Moon in play yet.
5. **The quantum ring is the Moon base's supply line, not a player road.** It is listed in the register's notes.
6. **Declined:** a Starfall wreck's relaunchable pod (new content, and the rocket's verb again) and a climb on
   Cosmonautics' jetpack (one lava bucket of fuel, and it would take the first landing from the rocket). Cosmonautics
   moves any entity past Y 20,000 (`allowed_transfer: all`), so a later piece that can make the climb counts without
   a special case.
7. **The portal build's defaults (#1291).** The lodestone must be in another dimension: in its own, Iron's Portal spell
   already links frames, so a same-world binding is refused. The frame opens onto the first free two-high spot beside
   the lodestone (its four sides, then its top). The frame notices a missing lodestone when someone tries to cross, as
   vanilla's compass does when it ticks; it then goes dark and must be bound again. Anyone may bind or rebind a frame
   (Iron's locks only dyeing to the owner). A player carrying another entity is refused like a passenger, and
   creative players pay too.

## Broken chains, settled (#1134)
Group 3 of the purpose audit. Each item got a consumer back, a `verb:` row for a use only code shows, or a cut row.
Defaults taken without a card:

1. **Already settled elsewhere:** crushed raw silver and aluminum wash to nuggets and smelt to the ingot by Create's own
   compat recipes (no new step needed); latex has its rubber recipe (#54, #1258); the warped ender pearl is merged (#1237).
2. **Grottol to diamond at Act 6:** a captured grottol mixed with sculk in a heated basin makes a diamond
   (`mowziesmobs:grottol_in_sculk`). Furnaces can't take a skill gate, so the gate is the ingredient: sculk is the Deep
   Dark's (Act 6). Mowzie's own smelt and blast stay off.
3. **Obsidian from fragments at Act 7:** Tide's four-fragment recipe is back behind a hard Fishing 46 lock
   (`exile_core/exile/recipe_skills/tide.json`). Hard, not soft, because lava fishing is renewable and rule 5 keeps
   infinite sources out before Act 7; a botch chance would still leak obsidian early.
4. **Mystical Agriculture:** its seed infusions are built in code, so the audit couldn't see the agglomeratios and the
   seed blank feeding them; they are marked `verb:`. The nether compound's recipe had been cut by accident (the
   generator's `soul` pattern caught soul sand), which left nether seeds with no way in; it is restored and the
   generator's pattern now spares soul sand and soul soil. No infusion is cut: every seed they feed is kept.
5. **Goety's Delight:** its `ritual/soul_*` rule had also caught the soul convergence room's two feast rituals; the rule
   now names the three enchant rituals, and the feast is back. Its soul embryos come from the Warden (Act 6). The
   parasitized warden lights the stuffed roasted warden feast (a ritual's activation item, which the checkers now count
   as an input). The box of the dead is cut with the pithos shortcut it only fed (#680), and its crypt loot modifier is
   off. Ian may want the two feasts' rows moved to Act 6 by a pacing move: their embryos and warden come from the Warden.
6. **Goety:** the spent totem and the transfer gem go with the Totem of Souls and the Arca (the altar reads the caster's
   Resonance, #645); unholy fabric is cut with the unholy hat and robe, and its apparatus recipe is gone. The blast
   fungus is a thrown grenade (`verb:`).
7. **Code-only uses, marked `verb:`:** nitropowder fills big cartridges (Create Big Cannons' filling recipe reads its
   tag), the Neo Vitae disc plays its song, and Superb Warfare's rifle, heavy and smoke ammo load the kept vehicles.
8. **Garnished:** boarded pulp and the icy mastic chunk are foods in their own right, not dish parts; each has a food row
   (filler with no nutrients; a fast snack that heals and slows).
9. **Cut:** petrolsparts' high-friction compound, which only fed the cut friction heater.

## The Wreckers, the Backlash's field, sour rain (#1172)

Defaults taken for `terraria/world-and-events.md` thin spots 5 to 8; Ian to confirm.

1. **The Wreckers are kept apart from the Drowned Muster by where and when they land.** The Muster rises at one spot
   on the water on a new moon (the water gate); the Wreckers come any night and every invader is a `lander`, landing
   at one of up to sixteen points along the shore (the first dry ground in from open water on each bearing, no nearer
   the centre than 16 blocks). Both are Act 4 (`boss/foundry_keeper`) and seaside only.
2. **The Wreckers' crews are vanilla drowned and Aquamirae's tortured souls** (the Ice Maze's pirate dead, Act 4).
   Aquamirae's scuttlers and shellbacks are animals, so they stay out. The file waits on Aquamirae (`requires`).
3. **The Wreckers drop one gunpowder each**, the coast guns' powder (rule 4: Create Big Cannons on the shore is the
   tech answer; the sea wall already has the Muster's abyssmarine). No leader; chance 0.15, cooldown 10 days.
4. **`target: block` is invasion-only and is lost with its machine.** The block (id or `#tag`) must have a block
   entity, so it is found without a block scan; 20 blows by default, one per invader within 2.5 blocks every 2 s,
   shown as cracks. Winning is still the waves cut down; the "run uninterrupted for a time" half of the Backlash is
   the Harmonizer's own running state, left to #13. Raid bands refuse it.
5. **Sour rain at Act 7 is lung sickness**, 0.003 a second (about 5.5 minutes) under the open sky while a
   thunderstorm is over a chunk at or past Smog Night's line (0.25). Any roof stops it (the storm test wants open
   sky); a respirator stops nine tenths, as for smoke; clearbreath wards it. Crops and copper under it, and the Act 2
   rain over the Dissonance, wait (#13).
6. **The Sour Moon waits on the Dissonance** rather than retiring the blood moon early: with no Dissonance mobs it
   would only be a recoloured blood moon, and the blood moon stays until the boot test (`pack/ROSTER.md`).

## The Long Toll, a summoned climbing night (#1171)

Defaults taken for `terraria/world-and-events.md` thin spot 3 (call 3 left at its recommended (a)); Ian to confirm.

1. **The summon is a sound level, not one bell.** A summoned invasion (`"when": "summoned"`) is never heralded or
   rolled; it comes when the `summon` sounds heard at one town at night (or within 48 blocks of its centre) add up
   to its `volume` within five seconds, counting the loudest from each place, so one bell rung again is still one
   bell. The Long Toll listens for the bell sound (`minecraft:block.bell.use`, also played by Eternal Nether's
   netherite bell at 4.5) and Alloyed's bronze bell (5), at 4.5: the netherite bell alone, a bronze
   bell, or three village bells rung together call it; one alarm bell (2) never does. No new great-bell block.
2. **It ends where the players say.** Rung loud again while it climbs, the wave on the field is the last; first light
   does the same. It is won as any invasion is (half the points sent killed, the field cleared); the second dawn
   still loses it.
3. **The climb.** Past the file's fifth wave the fifth comes again 15% bigger each time (rounded, never smaller),
   up to the fifteenth (two and a half times the fifth); players watching still scale every group as for any
   invasion.
4. **Who comes:** the Hollowed and their casters (pillagers, vindicators as breachers, illificers, a witch, Iron's
   archevoker, cultists, an evoker, a ravager and a necromancer at the fifth). No leader yet.
5. **It pays in coin by wave**, since its answer is the whole defence, not one piece: a silver coin per invader,
   four more from the sixth wave, a gold coin from the eleventh (coins come from mob drops, README). After the
   Warden (`killed/minecraft:warden`, Act 6); after one ends it can't be rung again for three days.

## The boss catch (#1165)
Thin spot 3 (`terraria/bosses.md`), Ian's (a). Tide's fork gains a catch that spawns a creature at the bobber (FORK.md
change 11) and two conditions, `tide:bait` (the lure) and `tide:fluid_volume` (the water body). Core ships the three
files (`data/tide/fishing/creatures/`) and their lures' bait files. Defaults taken without a card:

1. **One read each, plus a lure and a place.** The Maze Mother (Act 4) takes an **esca**, an anglerfish's own lure, in
   Ice Maze water; her read is **depth** (300 water blocks in the 11 x 11 box 8 deep under the bobber). Captain
   Cornelia (Act 5) takes a **Ship Graveyard Echo** in Ice Maze water; her read is the **moon**: night, full or nearly
   full (phases 7, 0, 1). The Hullbreaker (Act 5) takes a **lanternfish**, the chasm's own fish, in the Abyssal Chasm;
   its read is **size** (800 blocks in 13 x 13 x 10). The chasm is under the sea, so its road is an air pocket built
   there over open chasm water (the `the-deep` problem's build road, used as a fishing hut).
2. **Beside, not in place of, the Shell Horn.** The horn still calls Cornelia; the line is a second road.
3. **Fair by default.** Any creature catch bites only where its body fits in water at the bobber, and in at least 200
   water blocks (9 x 9 x 6) unless its file names its own volume, so never in a tiny pond. The bite is a heavy splash;
   letting the line go slack lets it go and keeps the lure. Reeled in, the bobber is dragged under and the water boils
   for 3 s (the Hullbreaker 4 s) before it comes up at the bobber facing the angler; the lure is spent only then.
4. **Likely once set up.** Weight 300 against Tide's fish (85) and loot, so with the lure on in the right water most
   bites are the boss; a fish that bites first still eats the lure, as bait is eaten.
5. **No Fishing-level gate.** The lure, the place and the condition are the gate (soft gates). Boss catches give no
   Fishing XP and post no catch event; the fight pays.
6. **No moon condition from the blood moon yet.** Enhanced Celestials' blood moon is not the Dissonance surge yet;
   when it is, its moon is the natural condition for a later catch (thin spot 7's Old Grouper).
7. **Ledger and problems.** No ledger row changes (bait files are data, the bosses keep their rows); `problems.json`
   has no reach-the-boss problem for these three, so no road was added.

## The Wreckers' shore lights and harbour boom (#1295)

Defaults taken for the two Wreckers pieces #1172 left; Ian to confirm.

1. **The herald points at the shore with lights, not a Lighthouse.** The Lighthouse landmark (`docs/worldgen.md`,
   Frontier, coasts) isn't built, so an invasion with landers lights its landing points instead: every check (2 s)
   from the herald till it begins, at night, END_ROD and flame particles over each landing point, sent long-distance
   to the players watching the town. No light blocks are placed. When the Lighthouse is built its lamp can light too.
2. **The boom is existing blocks in a tag, no new block.** `#exile_legends:harbour_booms`: the vanilla chain (a
   harbour chain, waterlogged at the surface) and Dusty Decorations' giant chain, wooden buoys and glass buoys
   (optional entries). A boom block at the top of the water on a bearing between the muster ring (48) and the shore
   closes that bearing's landing; a chain on dry land past the beach doesn't count.
3. **A boom moves landers, it doesn't drown them.** Behind a boom nobody lands; with every bearing boomed the
   landers come in at the wave's muster on the water (one spot), the Drowned Muster's fight. Drowned swimming in
   aren't stopped by the boom itself. The buoys and the chain take "harbour boom" as their verb in the ledger.

## Faction envoys (#1281)

Defaults taken for docs/mob-uses-and-factions.md § 4's friendly resident; Ian to confirm.

1. **An envoy is a Commons specialist in its faction member's body.** The faction file names it
   (`"envoy": {"entity", "resident", "role"}`); `resident` is an ordinary townsfolk file
   (`data/exile_legends/exile/townsfolk/`) holding its name and its shop. It arrives as any specialist does (a free
   bedroom, the next dawn) once the town is friendly or allied (arrival kind `faction`, shown on the Census Board),
   and its body is the real Deep One or crane, held to the town's ground. Using it opens its shop at once: no talk
   box, verbs or beds for a body.
2. **Its shop is wares priced in coin**, as other specialists' wares are, restocked each day; no emeralds. The Deep
   One envoy sells the Chasm's goods (abyssmarine, mussels, sea glass, marine snow, tube worms, one gazing pearl a
   day); the Umvuthana crane the groves' (clawed logs, painted acacia, one foliaath seed a day). Prices are first
   guesses (20 to 150 copper), like the Angler's.
3. **A sale there is one `TRADE` (+2)**, the customer named in the Chronicle when it crosses a tier.
4. **At hostile the envoy stays and its shop shuts** (it offers nothing, to a window or a Trading Post); it reopens
   at wary, not only at friendly again: "until standing climbs back" read as climbs out of hostile. A housed envoy
   never turns on the town's people unprovoked, even at hostile. Killed, it costs `RESIDENT_KILLED` and comes back
   three days later if the town is still friendly, as a slain specialist does.
5. **The crane's medic work is Exile Command's medic role**, given by a persistent-data hint (`exile_command.role`)
   rather than the commandable tag, so no post can order it and wild cranes stay wild.
6. **The kobold warrens send no envoy here**: their resident is the delver (#1283), which can now be an envoy with a
   node job once that job exists.

## The Deep: breath, pressure and light by depth (#1170)

Call 2 of `terraria/world-and-events.md` § 3 took its recommended option (a), a depth hazard at Act 5 with a
sealed-room diving bell (Ian also kept the issue on the Terraria audit cards, #1183). Defaults taken; Ian to confirm.

1. **Two data rows on the `area` trigger, no hazard code.** `exile/exposure/core.json`: the Deep, and the dark Deep
   (light 7 or less at the head). Both stack, so the dark doubles both the squeeze and the dose. The trigger grew a
   depth band (`min_depth` below sea level, `band` blocks per further band), `underwater` (water over the head),
   `breath` (air ticks squeezed a band each second) and `sealed_vehicles` (an entity-type tag whose riders it never
   reaches), all in `Area`/`AreaExposure`.
2. **The numbers.** First band at 24 blocks below sea level (the Drowned Resonator's floor), one more every 10, so the
   Abyssal Chasm's floor is about ten bands. Each band squeezes 2 air ticks a second (300 air lasts 13.6 s in the
   first band, 7.5 s at the chasm floor, 5 s there in the dark) and doses 0.0005 a second (about 33 minutes to onset
   in the first band, 3.3 minutes at the chasm floor, 1.7 in the dark).
3. **Pressure sickness is a sixth sickness.** It slows and drains stamina; it comes from DEPTH and is cured by
   sleeping in any sealed room (a new cure, `SEALED_ROOM_BED`, homes): recompression in the diving bell, or at home.
   Every sickness keeps its own cure. No brew cures or wards it.
4. **Water over the head is the test, so air holds it off.** A sealed room, a diving bell's pocket or any air at the
   head stops both rows; `room` isn't needed, and a flooded room is no shelter.
5. **Breath roads.** Respiration (any oxygen bonus, so the Tinkers helmet modifier) cuts the squeeze as vanilla cuts
   drowning; water breathing (the kelp and diver's draughts) makes it moot, since the squeeze never pushes the bar
   below empty and drowning stays vanilla's. Neither stops the pressure dose.
6. **The submarine seals.** `#exile_core:sealed_vehicles` holds `alexscaves:submarine` (optional); its riders are out
   of reach of both rows.
7. **Depth is the gate, not the ring.** Core can't see Wilderness's rings, so a deep ocean in the Wake doses too, but
   its floor reaches only the first band. A ring floor would need a ring test in Core.
8. **Left for #1299.** The tank-of-air gear road and the sounding chart (knowledge) stay designed.

## Elements by flame (#1122)
The flame test, element firsts, the Chart and fog by element (chemistry-early.md §2, §4.3). Defaults taken without a
card:

1. **Firsts live in the player's skill firsts.** Isolating is the `element:<symbol>` first, a glimpse `glimpse:<symbol>`
   and a first flame `flame:<symbol>` (rules `chemistry/ElementChart`), so "once" survives death and saves like the
   Fishing page's catches. No new attachment.
2. **Obtaining is holding.** The inventory is read every 2 s for each element's canonical form, so a first counts
   however it came (made at the bench, picked up, traded, from a chest), not only from the bench.
3. **The flame reads a list, not the makeup.** `exile/element_chart/chart.json` names each element's canonical forms
   and its dusts and crystals (ids or tags; canonical forms burn too). When the server-side makeup lands (#974) the
   flame can read an item's main element from it instead; the list stays for the canonical forms.
4. **Holding it to the flame is a use on an idle roasting hearth** (`#exile_core:workshop/lab/hearth`) with a lit fire
   touching it, the lab's own heat rule. Nothing is used up. A hearth working a batch takes the use as a stroke, as
   before; a cold one says so.
5. **XP.** Isolating pays 50 to the element's skills once (Chemistry; the Starfall six Arcana and Chemistry); the first
   flame of each element pays 8 once, a glimpse included. Repeat tests pay nothing.
6. **Flames with no colour still show and name their element**: carbon glows, silver's bead flashes, mercury fumes,
   phosphorus glows, gold burns plain. Nitrogen (saltpeter) burns potassium's lilac. Tin and lead share pale blue.
7. **Fog by element.** Each isolated element clears a patch of radius 2.5 map units (one ring of the water base) around
   where its salt lands fully ground from the centre, on every base map, beside the Alchemy rings. Sodium and nitrogen's
   salts turn the map rather than land, and tin, silver and gold have no salt row, so those five clear no patch.
8. **The Chart is a Ledger spread.** It draws every element of the makeup table (the wiki's Chart set): the real ones by
   atomic number in rows of six, the Starfall six on the row after (row 8, Resonium first). Filled squares take the
   element's chart colour; a glimpse shows "?". Only the fourteen hand elements and the Starfall six can fill today;
   the rest fill when their isolation is built (Act 3 on).
9. **Starglass waits for #948.** The glimpse item is `exile_core:starglass_shard`, which doesn't exist yet, so the glimpse
   fires as soon as it is registered under that id. The other five Starfall elements' Reach first drops are not named
   yet; each is one `glimpse` entry when they are.

## Terra Curio into the accessories family (#1296)

Defaults taken (no card) for Terra Curio's 181 ids (`ledger/accessories.csv`): 24 keep, 14 hook, 45 merge, 94 cut,
4 hide.

1. **Keep only what has its own verb.** Kept: bone glove, brain of confusion, DPS meter, flesh knuckles (draw aggro),
   putrid scent (shed aggro), flower boots, frozen turtle shell, gravity globe, honey comb, ice skates, inner tube,
   jellyfish necklace, life form analyzer, lucky horseshoe, metal detector, moon charm, Neptune's shell, paladin's
   shield, radar, royal gel, shiny stone, star cloak, stopwatch, tally counter. Each sits at its source's act (mob or
   structure act from the vanilla and bosses ledgers).
2. **Duplicates merge into the pack's owner.** Artifacts' items where Terra Curio has the same one or the same verb
   (cloud in a bottle and its recoloured bottles, feral claws, obsidian skull with the lava charm and obsidian rose,
   cross and panic necklaces, flippers, snorkel, running shoes for the four speed boots, aqua dashers, steadfast
   spikes, universal attractor, digging claws, pocket piston, fire gauntlet, bunny hoppers); every single-debuff
   immunity (bezoar, blindfold, flashlight, holy water, vitamins, energy bar, fast clock, trifold map, hand drill,
   shot put) into the antidote vessel; the info gadgets into Tide's gauges (six watches into the pocket watch, depth
   meter, weather radio, fisherman's guide into the fish finder, sextant into the lunar calendar) and the compass into
   the survey chain's brass compass. Items only a recipe made (power glove, fire gauntlet, blizzard in a bottle, hand
   warmer) are cut to the same owner instead, so no loop recipe is left.
3. **Stat-only accessories are cut** (rule 2, as `terraria/player-power.md` already skipped them): the five class
   emblems, eye of the golem, aglet, anklet of the wind, magiluminescence, shackle, worm scarf, shark tooth necklace,
   angler earring, band of regeneration (the shiny stone keeps the one regen with a verb), sun, moon and celestial
   stones, black belt, hive pack, the quivers and the scopes.
4. **Movement the pack gives elsewhere is cut**: wall cling and dash are ParCool's (climbing claws, shoe spikes, tiger
   climbing gear, frog webbing and gear, tabi, master ninja gear, shield of Cthulhu); flight waits for the jetpack and
   the elytra (rocket boots and its five boot combinations, soaring insignia, celestial starboard); the flying carpet
   is the paraglider's glide; the magic mirror and cell phone recall home, which the travel rule (#29) cuts; the demon
   heart's slot is the pool's milestones; the builder accessories (reach and placement speed, step stool) are
   Effortless Building's and Construction's.
5. **The Tinkerer's Workshop is cut; the crafting stump's combinations are the pack's.** Its recipe needs the cut
   crafting table anyway. Combinations already in the pack replace Terra Curio's (balloons by skyhopper boots, diving
   gear by the diving kit, skull roses and charms by the molten skull, water and lava walkers by the wavestrider and
   wayfarer's combos, gloves by the brawler's gauntlet). The 14 combinations of kept verbs (bee cloak, star veil,
   sweetheart necklace, obsidian horseshoe, obsidian shield, hero and frozen shields, moon shell, Ambhipian boots, GPS,
   R.E.K. 3000, Goblin Tech, fish finder, PDA) are `hook` rows for stump combination recipes (#1298); each part works
   alone meanwhile.

## Trail&Tales Delight into the food family (#1296)

1. **Its verb is cooking the 1.20 finds** (cherry blossom, pitcher pods and taro, torchflower seeds, sniffer eggs, the
   crystal crabapple and lantern fruit) at Act 1 on Farmer's Delight's pot, board and fire, Cooking 5. The golden fruit
   (golden crystal crabapple, golden lantern fruit) are Act 2, Cooking 10, beside the golden apple. Nutrition is in
   `exile/foods/trailandtales_delight.json`, read from the recipes by `dish_stats.Kitchen` with produce rows set by
   hand. Eat effects are stripped (`exile/food_effect_strip/trailandtales_delight.json`).
2. **One cheese.** Expanded Delight's cask is the cheese verb, so Trail&Tales' cheese wheel and slice merge into it.
   Its second road, a curd block aged in the dark, is cut (`curd_block`, `cherry_curd_block`), and the cherry cheese
   wheel and slice merge into the plain ones. Merging rather than cutting them leaves no recipe that makes or needs a
   cut item.
3. **One stove, one pot, one knife.** The mud stove and the pottery cooking pot are cut in favour of Farmer's Delight's
   stove and cooking pot. The four knives and the two fruit "crystal ingots" that make two of them are cut: the
   Tinkers' dagger is the pack's knife, and fruit is not a metal (rule 7). The enchanted golden crystal crabapple is cut
   (the enchanted golden apple is the one notch-apple). The pottery bowl merges into the bowl.
4. **The ice bucket stays** as the pack's churned ice cream: a mix poured in, the bucket kept cold, scooped with the big
   wooden spoon. The spoon's recipe takes a plank for the wooden shovel the gear family cuts
   (`datapacks/exile-progression/data/trailandtales_delight/recipe/big_wooden_spoon.json`).
5. **The crystal-wood tree** keeps its wood set (Logging 1, carpentry bench) and its cabinet (Construction 5) as one
   more wood. The sniffer eggshell knife is cut with the knives. The eggshell slice, the cherry-blossom block and the
   spoon's and basket's model states are hidden.

## Twilight Delight into the food family (#1296)

1. **It cooks the Twilight Forest's larder, and each dish sits in the act of its zone.** The fallback is Act 4 (the
   portal opens after the Foundry Keeper), kitchen, Cooking 22. The dishes of the Labyrinth, the Hydra and the Knight
   Phantoms (meef, minoshroom tomahawk, hydra, maze wafers, phantom bones) are Act 5, Cooking 30. The dishes of the
   Ur-Ghast, the yetis and the Snow Queen (ghast, experiments 110 and 113, yeti, glacier, aurora, fragile snowflake)
   are Act 6, Cooking 38. Nutrition is in `exile/foods/twilightdelight.json`, read from the recipes by
   `dish_stats.Kitchen`. The drops are set by hand, and the lily-chicken and ghastling-mousse feasts are held to a
   feast's size. Eat effects are stripped.
2. **The ironwood tree is cut (rule 5).** Its log drops raw ironwood and its leaves drop steeleaf ingots, which makes
   it an infinite metal farm at Act 4. The log and sapling point at raw ironwood and the leaves at the steeleaf ingot.
   Its sapling's source is switched off by data (#1298, below).
3. **Dishes that need what the pack cuts are cut, each with a kept sibling.**
   - The oreberry jellies and the raw-metal ice cream need oreberries; the raspberry jelly stands in.
   - Glacier ice tea needs arctic fur; the glacier popsicle stands in.
   - The chaos ink drinks need a scepter; the Lich's chaos stew stays.
   - Delicious in Maze is served in a phantom helmet; the Tomb of the Phantom stands in.
   - Naga chips need the diamond minotaur axe; the raw naga piece stands in.
   - The Twilight Spring (iced water with ironwood) has no use.

   The trophy recipes lose their cut results. The alpha yeti's trophy (fur, ice bombs) and the phantom-armour salvage
   are removed. The knight phantom's trophy now gives only phantom bones, and the Snow Queen's trophy no longer gives a
   glass sword (`recipe_rules/twilightdelight.json`, `data/twilightdelight/recipe/cutting`).
4. **Thirteen ice creams and milkshakes are hidden, not cut.** Their recipes need Neapolitan, which the pack lacks.
   Re-routing them onto Trail&Tales' ice bucket is Ian's call (#1302).
5. **One stove, one pot, one knife, no extra gear.** The maze stove and the fiery cooking pot are cut for Farmer's
   Delight's. The five knives are cut for the Tinkers dagger. The antler bow is cut for the Tinkers longbow, and the
   teardrop and wrought-iron swords for the Tinkers sword (the gear family may make prefabs of them). The guide book
   is hidden. The Twilight rich soil is a `hook` for Exile Core's soil nitrogen, as Farmer's Delight's is.

## Faction recruits (#1282)

Defaults taken for docs/mob-uses-and-factions.md § 4's allied tier; Ian to confirm.

1. **Recruits are Exile Command units, not squad members yet.** Squads (#1049) aren't built, so an enlisted fighter
   is a unit the town's posts order like a townsperson (a persistent-data flag, `exile_command.enlisted`, rather than
   the commandable tag, so wild knights stay wild). It guards until a commander gives it another role. When squads
   land it joins one like any unit.
2. **Enlisting is a sneaking hand-over.** At a town allied with the faction, a player sneaks and uses one of the
   faction's wants on a fighter standing on or near the town's land; that want is its first day's upkeep. An ordinary
   use stays a gift. No post or menu step.
3. **The fighters are the doc's:** Deep One knights and Umvuthana raptors (`"recruits": {"entities", "max"}` in the
   faction file). The kobolds send none (they dig, not fight). Goety's summons aren't included: they join squads as
   tamed mobs do, with #1049.
4. **Four per town per faction** (`max`, default 4).
5. **Upkeep is one want a day from the town's stores** (within 24 blocks of the recruit, else of the hall; a medic's
   reach), standing in for the squad's supply crate until #1049. Days a recruit spends unloaded aren't charged.
6. **It goes home after three dry days in a row** (it says so each dry day), and at once when the town falls below
   allied. Its death at a player's hand costs `RECRUIT_KILLED` (−30), as #1239 set.
7. **A recruit or envoy is nobody's foe by kind.** The town's golems, guards and units don't target a placed member
   though it is a monster, and it never turns on the town's people unprovoked.

## The apothecary (#1184)
Alchemy's room around the cauldron (docs/workshops.md § Workshops today). Defaults taken without a card:

**Changed by Ian, 2026-12-03 (card "How should alchemy's multiblock station come together?": "Bench is the hub").**
The Alchemy bench is the apothecary's hub, like the Cook's Table: its recipe rack lists the remembered brews the room's
fresh cauldrons can follow and a pick brews one there; a held brew picks its finish off the shelves; every help of the
room (shelves, rack XP) needs the bench in it; with nothing to list it shows the parts it has or still wants. Calls 1
and 3 below are replaced by this (docs/workshops.md § The apothecary); the rest stand. The finishing-slot bonus the
card named as an example was not taken: each part adds a verb, not a number (README rule 2).

1. **(Replaced 2026-12-03, above.) The cauldron is the hub; there is no apothecary table.** The workshop scan runs from any block (`Apothecary.room`),
   so the room needs no new block. A table would add a block, a ledger row and recipes to claim, and the guard forbids
   folding the cauldron (a hands-on station) into one. The domain file `exile/workshops/apothecary.json` holds only the
   skill (Alchemy) and the 48-block cap; there are no workshop recipes and no `heat` kind (the cauldron keeps its own fire).
2. **Who joins, by tag** (`exile_core:workshop/apothecary/*`): `cauldron` (iron and clay), `rack` (Twilight Forest's
   drying racks, the pack's one rack), `bench` (the Alchemy bench, so the finishing rack stands in the room and links
   it), `storage` (the shared `workshop/storage` list: chests, barrels, crates, cabinets, baskets). No new shelf block:
   the "reagent shelves" are the storage the pack already has.
3. **What the shelves do.** A recipe card or remembered brew (#1220) repeated at the cauldron takes its makings from the
   pack first, then off the room's shelves. Hand brewing is unchanged: ingredients still go in one at a time by hand.
4. **What the rack does.** Herbs it dried itself (item tag `workshop/apothecary/dried`: dried herbs), taken by hand in a
   room with a cauldron, pay Alchemy XP equal to one finish at the bench (2). Hung up already dry, or taken by a hopper,
   or dried before a server restart: nothing. Cooking's pay for dried food is unchanged.
5. **Drying time stays as it is** (dried herbs: 2 minutes on the rack). "Herbs dry over days" would slow the Act 0 camp
   tea, which the workshop guard forbids; the rack already shows the herb hanging while it dries. Lengthening it is Ian's.
6. **No still.** Ian kept the still cut (#762; #1082, 30 Nov): tincture fills from Create's ethanol at Act 3. The
   apothecary has no distilling appliance; the lab's retort distils for Chemistry.
7. **No ledger row.** The room adds no item or block; the progression check and baseline are untouched.
8. **Tests** (`ApothecaryGameTest`, not run: agent test runs are on hold): the room joins by tag; a repeat takes its
   makings off a shelf in the room, not one outside it, and the bottled repeat pays Alchemy XP; herbs dried in the room
   pay Alchemy XP. The rack case needs Twilight Forest: run with `-PwithTwilight` (new flag, CurseForge 227639/7797302).

## The Deep: a tank of air and a sounding chart (#1299)
Defaults taken for the Deep's last two designed roads (gear and knowledge); neither needs a card:

1. **The gas is ChemLib's oxygen, no new fluid.** The pack already has one: `#c:oxygen` (canonical `chemlib:oxygen`,
   from electrolysis at Act 3, frameworks ledger). The tank reads `#exile_tinkers:breathable`, which holds `#c:oxygen`,
   so a compressed-air fluid can join later by tag. Create's backtank, CelesTech's lung implant and the cut oxygen
   tanks are not this road.
2. **Tinkers' own tank modifier, no new modifier.** Any worn armour piece with `tconstruct:tank` holding a breathable
   gas counts; pieces are drawn in slot order. The hook is Exile Tinkers' `modifier/BreathingTank`, once a second with
   the eyes under water.
3. **It tops up, it doesn't cancel.** Each second the tank gives back what the water took (drowning and the Deep's
   squeeze alike) at 5 air ticks a millibucket (`AirTank.TICKS_PER_MB`), whole millibuckets, never past a full bar.
   A 1,000 mB tank is about four minutes of plain diving and about a minute and a half at the Abyssal Chasm's floor in
   the dark. The pressure dose still builds: the tank holds breath, not pressure.
4. **The sounding chart is Tide's depth meter, no new item.** It already reads the depth below sea level on Tide's info
   overlay while held (either hand, Curios' informational slot, or placed nearby); Tide's fork (change 12, the
   `"depth_band"` gate) adds the Deep's band beside it, "-57 m, Deep band 4". Core sends `AreaExposure.depthBand`.
5. **The band is by depth alone.** It is the highest band of any depth-banded `area` source whose biome and dimension
   match, whatever the light or water at the head, so it reads the same from a diving bell or the submarine as in the
   open water, and above the Deep's floor it reads nothing. The dark doubling isn't shown; the player sees the light.
6. **Air pockets are not charted.** The issue's "and air pockets nearby" would mean a scan for enclosed air every read;
   left out (lean). A diving bell you built is where you left it.

## Tonight's HUD text becomes cues (#1300)

`tools/pack-audit/action_bar.py` failed on 21 calls (docs/feedback.md). Defaults taken; Ian can overrule any:

1. **The flame test is read against the Chart.** The flame's colour is the whole cue; no name appears. Each Chart square's
   tooltip carries its element's flame line (a Starfall element's once isolated), so a chemist matches the colour to the
   Chart as a real flame chart is used. A first isolation keeps its page-turn sound; the square fills.
2. **A cold hearth knocks and marks the spot under it**, as the cold cauldron does.
3. **Field Repair with the parts gone shows a ghost of each part** over the spot (`Cue.want`).
4. **Overclock is heard and seen at the block**: marking it hisses electric sparks (a piston's rise), clearing it sighs
   smoke (its fall). The mark itself is still not drawn on the block between uses.
5. **A wire side's mode is a comparator click and sparks**: high for insert, low for extract, between for both, dull for
   off; sparks drawn into the block, thrown off it, both, or smoke. The socket plate does not yet show the mode at rest
   (#1301).
6. **Lodestone portal refusals knock at the frame** (a short pool adds a FUEL dial of the toll held); binding rings the
   lodestone compass's lock with reverse-portal motes. The why goes to the Ledger's Notes once per case
   (`exile/hints/lodestone_portal.json`).
7. **An unpainted facade just knocks**: its tooltip already says it wants paint.
8. **The audit skips test sources** (`src/test`, `*GameTest.java`): they put nothing in front of a player, and a GameTest
   driving a wrapper counted as its caller.

## Terra Curio, Trail&Tales Delight and Twilight Delight fitted to the data pack (#1298)

1. **Fourteen Terra Curio combinations are crafting-stump recipes** (`data/exile_core/recipe/combo/`, 27 now), costed
   by the act of their latest part: Act 1 a copper coin and a brass plate (Sweetheart Necklace, GPS, R.E.K. 3000),
   Act 2 a silver coin and electrum (Bee Cloak, Star Veil, Amphibian Boots), Act 3 silver and bronze (Moon Shell,
   Angler's Almanac), Act 4 silver and Scorchsteel (Obsidian Horseshoe, Obsidian Shield), Act 6 a gold coin and an
   echo shard (Goblin Tech, PDA), Act 8 a diamond chip and platinum (Hero Shield, Frozen Shield). The PDA chains the
   Angler's Almanac, Goblin Tech, R.E.K. 3000 and GPS combinations. Acts 6 and 8 had no tier part yet: the echo shard
   is the Warden's act's own find and platinum is the Void Age's metal. Terra Curio's 14 items are cut, each
   `replaced_by` its combination, and its `terra_curio:workshop` recipe type is removed
   (`recipe_rules/terra_curio.json`).
   - **The GPS is the pocket watch and depth meter only.** The ledger had the survey chain's brass compass as a third
     part, but it is a survey tool, not a worn readout: fused, it would do nothing and be lost to the survey chain.
   - **Terraria's Fish Finder is the Angler's Almanac**, since its host is Tide's own Fish Finder (the same name would
     read as the plain gauge). The others keep Terraria's names; the Ambhipian Boots are spelled Amphibian.
2. **Merged items drop their owner; cut ones drop nothing.** The structure loot rules (`gen_loot.py`, which
   `structure_loot.py` uses) now read the ledger's merges for the mods in `LOOT_MERGE_MODS` (Terra Curio only) and roll
   the owner, which then meets the act rules like any item. Other mods' merges are left out until checked as loot: a
   gold backpack merged into the diamond one would make a chest richer. Terra Curio's 22 chest tables, its archaeology
   table and the desert well (Trail&Tales' mud stove and pottery pot) were rebuilt. Its mob and villager-gift tables
   are kept by hand (`data/terra_curio/loot_table/with/entities`, `.../gameplay`): a cut item becomes an empty entry
   with the same odds, a merged one its owner when the owner's act is no later than the mob's, else empty (bat's
   compass and depth meter, cave spider's bezoar, frog's leg, witch's vitamins). Twilight Delight's eight tower loot
   modifiers that added the cut wrought iron sword are switched off.
3. **Kept recipes on pack materials (rule 7).** Stopwatch, DPS meter and ice skates (Artifacts' running shoes for the
   merged Hermes boots), the ice bucket (any planks and wooden trapdoor round blue ice), the big wooden spoon and the
   bamboo basket (any wool) take tags; the ledger puts them at the workbench (the basket at the carpentry bench). Terra
   Curio's six metal watches and obsidian skull recipes are removed: they made the merged duplicates.
4. **The ironwood tree can't grow.** Twilight rich soil turns a darkwood sapling into an ironwood sapling in code
   (`RichSoilUtil.convertIronwood`, no config). Data closes it: the `twilightdelight:tree/ironwood_tree` feature is
   Twilight Forest's homegrown darkwood tree, and the ironwood sapling breaks into a darkwood sapling, so no ironwood
   log or leaves ever exist. Twilight Delight's grid recipe for raw ironwood (liveroot, iron ingot, gold nugget) is
   removed: it skipped Twilight Forest's own at the forge.
5. **Twilight Delight's ice creams stay hidden** for now: re-routing them onto the ice bucket is Ian's call (#1302).

## Squads with upkeep (#1049)

Defaults taken building docs/invasions-and-command.md § "From Villager Recruits" (DESIGN-CALLS § "command post: from
Villager Recruits", calls 3 and 4); Ian to confirm.

1. **Refill keeps the unseen.** Ctrl+N on an existing squad makes the members the commander can see exactly the
   selection; members out of sight (away, unloaded) stay, since nobody could have left them out. A unit is in one
   squad at a time: joining one leaves any other, in any town.
2. **An emptied squad stays.** A squad whose last member died or left keeps its number, name and crate until it is
   disbanded or refilled. Disband takes two clicks (it loses the name and crate); split, merge and rename take one.
3. **Split and merge.** Split sends the 2nd, 4th, … members to the first free number, named "<old name> <n>", drawing
   on the same crate; it needs two members and a free number. Merge keeps the target's name and crate, or takes the
   other's crate when the target had none.
4. **The soldier's rate is a share of the station wage.** A soldier draws `Wages.soldier(station wage, soldierRate)`,
   the wage its trade would earn it at a station times `soldierRate` (server config, default 1.0), at least a copper,
   into the town's treasury as a station worker's does.
5. **With no crate, both food and wage come from the stores.** The design names the stores near home for food; the
   wage follows it (good coins from the stores within 24 blocks of home, change put back), so a squad without a crate
   isn't unpaid by default. With a crate set, only the crate is used; a crate that is gone or no longer chalked "in"
   counts as no crate.
6. **Who owes upkeep.** Only Commons townspeople. Golems, tamed mobs and units another mod enlisted
   (`exile_command.enlisted`: Legends' faction recruits, which are fed their faction's wants by Legends) cost nothing
   here. Days a soldier spends unloaded aren't charged, as with recruits.
7. **Leaving.** A soldier says so on each dry day ("N more like this"), and on the third unfed or unpaid day in a row
   says why and leaves the squad; its standing order ends, so it goes back to its role. A member that dies or is
   discarded leaves its squad; one that unloads stays.
8. **Recruits switch to the crate (#1282).** A recruit in a squad with a supply crate eats its faction's want from that
   crate (only); out of a squad, or with no crate, from the stores as before. This replaces call 5 of "Faction
   recruits (#1282)" above once squads exist.
9. **Without Commons** each dimension is one town for squads, as posts then act everywhere.

## State on the block: wire sockets and Overclock marks (#1301, #1303)
Sensible defaults, open to Ian on review:

1. **A socket's plates point the energy's way.** Each is two or three 1 px plates stepped like an arrowhead: insert is
   narrow at the block and wide behind (pointing in), extract wide at the block and narrow behind (pointing out), both a
   bead (narrow, wide, narrow). Shown only while the wrench or goggles reveal wires, as before.
2. **The plate's metal names the mode too**: brass both ways (as before), copper giving energy in, steel taking it out.
   Same riveted design, drawn from `palette.json`'s copper and steel ramps.
3. **An overclocked machine shows only while it turns.** A spark every other second or so under the limit; a shower of
   sparks and a wisp of smoke past it; nothing while it stands still. Sent once a second to players within 24 blocks
   (Diagnose's tick), from the marks the server already keeps; the gesture and the one-mark rule (#1274) are unchanged.

## Depth in the cauldron: reagents move the brew up or down (#1219)

Ian settled the shape (30 Nov): spheres may intersect when their reagents differ, a node catching only a brew that
holds all of its reagents; curdles are spheres too and may be keyed to reagents; the cauldron itself shows depth. The
issue's defaults are taken for the rest:

1. **Reagents walk only vertically.** A reagent's path is one vertical leg (roster path `[0, 0, up]`), by the issue's
   table: Resonium +7, Fulgurium +6, Pyrrhium +5, Prismium +4, shardglass +3, quicklime +2.5, bone ash +1.5; magnetite
   -2.5, arsenic -3, silver -3.5, mercury -4.5, gold -5, Tensium -5, Nullium -7. Consequence worth Ian's eye: the six
   fantasy reagents used to carry the marker 18 units out to their far regions; now herbs steer it there (the solver
   reaches every far node at Alchemy 1 in 7 to 10 additions). The alternative (keep their horizontal legs, add the
   vertical one) is a roster-only change in `gen_alchemy.py` (`roster_path`).
2. **Every shipped node keeps its x, y; only z is added** (and `reagents`). The generator still places nodes by the
   ingredients' old plan legs, so the regenerated maps differ from the shipped ones only by `z` and `reagents`. A node's
   recipe keys may now stop short of it on the plan; the EMI page pencils the rest in as herb steering.
3. **Catch is a sphere** of the node's catch radius, gated by its reagents: its recipe keys that rise or sink, plus its
   far element's reagent. Its depth is what those add up to, fully ground (Round-trip draught: Nullium + Resonium, on the
   surface).
4. **Ladle** pulls toward the centre in 3D; **salt** turns about the vertical axis and leaves depth alone.
5. **Overlap precedence:** the nearest qualifying centre catches; a curdle that spoils this brew beats any node (entering
   it spoils); a keyed curdle spoils only brews holding all its keys, and dropping the key into a brew already inside the
   patch curdles it there. Fog clears by x, y.
6. **Depth clamps to half the inner radius** per base (water 5, oil 6, brine and milk 5, gravewater 7, tincture and
   resonant 8; a map may set `depth`); the clay cauldron is narrower, not shallower. The marker rides the ceiling or
   floor; reagents queued together still cancel, but one stirred out past the rim loses the excess. The generator
   asserts every node fits its maps' range.
7. **Old cards and remembered recipes are re-solved.** `AlchemySolver` (exile-rules) keeps a card that still makes its
   effects and otherwise finds new steps: the node's reagents first, then the plain ingredient and grind that bring the
   marker nearest, the card's own ingredients tried first. A remembered recipe is re-solved once on login (keeping its
   key and bookmark); a card is re-solved when repeated at the pot.
8. **Element salts rise or sink too** (the issue: "take a leg by the same density rule when they land"). They keep their
   heading toward their property (#1127) and gain a vertical leg: charcoal +2, phosphorus +3, potash +1, sulfur +1, green
   vitriol -1.5, verdigris -2, litharge -4. Bone ash, quicklime, magnetite and mercury, being in the reagent table, walk
   only vertically, so the Chemist's fog patches for calcium, iron and mercury now clear the centre.
9. **No content curdles added.** The generator takes `(x, y, r, z, [reagents])` for deep and keyed curdles; the shipped
   ones stay on the surface, unkeyed (z 0). New brews placed after depth (`alchemy_more.DEEP`, empty) are placed in 3D:
   they keep room only from nodes keyed to the same reagents and from curdles as spheres.
10. **In game the cauldron shows depth, no gauge:** a lifted marker is a bright mote in a column of steam over the liquid
    (`CauldronMapRenderer`), a sunk one a glint in the liquid, dimmer the deeper; the scheme gains a cutaway of the vessel
    in section beside the plan (`SchemeCutaway`): steam, liquid line, stippled sediment, the marker and nearby nodes at
    their depths, curdles as dark knots (faint when keyed to a reagent this brew lacks).

## Alchemy in 3D: position alone decides, fields blend, the core ten (#1219, Ian 1 Dec 2026)

Ian's goals for the 3D map: a brew's ideal recipe (its reagent and ingredients) is one road among several, and creative
or less efficient combinations reach it too; two different reagents can make the same brew given enough ingredients.
Nodes are like electron fields: a brew pumped where two fields overlap takes weaker versions of both, so the denser
regions give the more varied potions. Ten core ingredients with simple moves get a brewer into the neighbourhood. These
calls supersede #1219's calls 1, 2, 3, 5, 7 and 9 above.

1. **No reagent keys.** A node no longer names the reagents a brew must hold, and curdles are no longer keyed: position
   alone decides what brews (`AlchemyMap.Node` and `Curdle` lost `reagents`). The far regions lost their element gate
   too: a brew that reaches the Resonium region by any road brews there. Any reagents that add up to a node's depth reach
   it (`AlchemyDepthTest.anyReagentsThatAddUpReachARaisedNode`).
2. **Nodes are fields.** Strength is `1 - d / (r * catch multiplier)`. At the pump the strongest field is the brew, and
   every other field at or above `AlchemyConfig.blendFloor` (0.25) lands too, each at its own (weaker) accuracy, up to
   the brewer's effect cap. The cauldron says "%s brews into the liquid, with weaker %s from the fields it overlaps".
   Field radius 1.5 (far nodes 1.8); centres stay at least 2.1 apart in 3D, so each node keeps a core where it brews
   alone. Two brews blend where their centres are within 0.75 of their summed radii: 148 pairs on the resonant map, 69
   on water, more as the brewer's catch multiplier grows.
3. **The core ten** (`gen_alchemy.py` `CORE`), each one even leg of two units: grain north (wheat), apple north-east,
   sugar east, red cap south-east (red mushroom), rotten flesh south, wood ash south-west (`#c:dusts/ash`), coal west, egg
   north-west, bone ash up, magnetite down. Bone ash rises 2.0 (was 1.5) and magnetite sinks 2.0 (was 2.5) to match.
4. **Placement in 3D** (`tools/alchemy_place.py`). Each brew's ideal point is where its herb keys take the marker; its
   depth is its keys' reagents, or for a brew without one a single reagent from the palette (deeper the further its act
   runs past its base's, rising on the north half and sinking on the south; Act 0 brews stay on the surface). A crowded
   spot tries the other depths before moving sideways, so the volume fills instead of the surface. The chosen reagent
   joins the brew's recipe. A brew nudged out of its keys' reach takes the core ingredient (or two) that carries it the
   rest of the way. Every brew now sits above or below the surface except the five Act 0 brews, Ruddle (placed by hand)
   and the Round-trip draught (Nullium and Resonium cancel).
5. **Three roads to every node, checked at generation.** The generator fails unless each brew is reached by its ideal
   recipe; by a creative recipe without its herb keys; and, for a raised or sunk brew, by other reagents than its own
   (`alchemy_place.check`, mirroring `AlchemySolver`). The GameTest `aRaisedOrSunkNodeTakesOtherReagentsToo` checks the
   same in game.
6. **The element reagents walk out again.** Each carries the marker 18 units toward its far region as well as up or down
   (reversing call 1's consequence above); without it no recipe of eight additions reached the far ring.
7. **Rehomed by act.** A base opens by its act, so Act 0 to 2 draughts and flasks now live on water (61 nodes, was 33)
   and tincture carries Acts 3 to 6. The sea's brews (striders, sounding, wreckers) move to brine.
8. **Element names are real chemistry** (Ian: "whenever you blatantly use an element name you need to support it in the
   chemistry"). Iodine (`chemlib:iodine_dust`, Act 2) comes from the retort: four dried kelp with green vitriol. White
   arsenic (`chemlib:arsenic_dust`, Act 2, was hidden waiting on an Act 5 ore) is roasted from three pyrite cubes, with
   iron oxide left over. The iodine draught's keys are kelp and iodine (was bone ash); the iron flask's are armadillo
   scute and magnetite (was quicklime); arsenic is the ChemLib dust, not a poisonous potato. Both join the element chart
   and the ledger. Silver, mercury, gold, sulfur and phosphorus already had routes.
9. **The solver tries every ingredient** (no reagent-first step); a card's own ingredients are tried first.

## Structure loot rebuilt against the ledger (#1304)

1. **Loot rolls a merge's owner for three more mods** (`gen_loot.py` `LOOT_MERGE_MODS`). Kaleidoscope Cookery's and
   Wok and Bowl's crops become the same-act (Act 0) Farmer's Delight, Expanded Delight and Farm and Charm crops.
   Eternal Nether's warped ender pearl becomes the ender pearl (Act 1) in the Act 4 citadel. Left off:
   Sophisticated Backpacks, whose owners are a grade up (copper to iron, Act 4; gold to diamond, Act 7). Also off:
   vanilla's cauldron, whose owner `exile_core:cauldron` has no ledger row and would read as Act 0, and which
   converts in game anyway. Also off: Immersive Engineering, Neo Vitae and Superb Warfare, whose owners are `c:`
   tags that Almost Unified's loot unification already applies.
2. **The Chthonian Breach's chest rolls the Nether's act** (Act 4), because the structure generates in
   `#minecraft:is_nether`. Terramity's four hand-scrubbed overworld chests are kept as saved bases and graded by ring.

## Turnabout and coax, the last wave-2 instants (#1029)
1. **Turnabout readies a resting breeder (default; Ian may override).** The pack has no animal sexes, and none are
   planned: #316's livestock genome carries yield, temper, hardiness, fertility and coat. So "flips the animal's sex"
   would never have a target. The tonic keeps its stated job, "a breeding line never stalls", by a verb that exists:
   splashed on an adult animal resting after breeding (vanilla's breeding cooldown), it is ready to breed again now.
   Drunk, it does this for every resting adult within reach. It doesn't grow the young (that is the growing tonic's
   verb) and doesn't put an animal in love (feed still does). `AlchemyInstants`, GameTest
   `turnaboutReadiesARestingBreeder`.
2. **Coax stays refused.** Its target is a keystone herb's bloom, and the seven keystone herbs are still vanilla
   placeholder items (`gen_alchemy.py` `ING`: dandelion, blue orchid, fern and so on) with no bloom condition. Rewriting
   it to grow plants would duplicate bone meal and the hive draught's bees, so it waits for herb blocks that bloom,
   tracked in #1310; brewed meanwhile, it cues a refusal.

## Volley and shield wall orders (#1048)

Defaults applied for the two drill orders taken from Villager Recruits (Ian's call: `DESIGN-CALLS.md` § "command post:
from Villager Recruits"). Numbers are in `exile-rules` `command/Volley` and `command/ShieldWall`.

1. **Archers loose together on one beat.** Every volleying unit looses on the same tick, every 30 ticks (a skeleton's
   pace and the shot cooldown ordered archers already have), so a line fires as one. No draw-up delay.
2. **A high arc, no lower than 45 degrees, up to 88.** The arc is solved by flying an arrow as Minecraft does (speed
   1.6, drag 0.99, gravity 0.05) and taking the steep solution, so arrows drop over a wall; a spot under 3 blocks off
   gets the 88-degree arc and lands a little past it. Scatter is inaccuracy 6, a few blocks of rain.
3. **Reach 24 blocks; further out the archer walks nearer first**, then stands. Any projectile weapon counts (bow,
   crossbow, modded bows). Units with none hold where they stand; a volley with no archer selected is refused
   (knock at the spot).
4. **Arrows are the mob's own, as `Combat`'s shots are** (call 5 of the Recruits section): free and unpickable.
5. **The wall snaps to the nearest compass direction** of the camera's facing, so the line sits on the block grid and
   shields face a block face. Bearers stand shoulder to shoulder (1 block apart); the rest hold in ranks 1 block
   behind, each as wide as the wall, centred. They hold with their own stance, so archers behind a wall shoot over it.
6. **Wall bearers only block; they don't strike or chase.** A blocking mob already knocks a melee attacker back.
7. **A wall shield wears as a player's does** (1 plus the blow, for blows of 3 or more), since a mob's shield
   otherwise never wears; a broken shield breaks that unit out of the wall into a hold.
8. **A wall needs a shield.** With no shield bearer selected it is refused.
9. **No on-screen text.** F and B arm as A and P do (the existing armed line names the order); a refused volley or
   wall knocks at the spot; the order's spot or facing is drawn as a line from the unit like a path. The key help
   line is unchanged; the keys are in the README table.

## Chemist's lab block art (#1189)

1. **The four lab appliances face whoever places them** (`ApplianceBlock.FACING`, new): the tub's tap, the roasting
   hearth's ash-pit mouth, the cupel hearth's tuyere and the retort's beak and receiver are on the front. The bench is
   symmetric and has no facing. Existing placed appliances load facing north.
2. **No lit or done block states.** The appliances show work and done through #1156's renderer and #1161's particles;
   the models are drawn cold (ash, charcoal, no glow) and keep the centre and the space over it clear for those.
3. **Lye gets its own ramp** (`palette.json` `lye`): tea-brown with an olive cast, darker than wood.
4. **The retort's shape grows to cover its receiver** (box 1-15 by 0-12, any facing), since the receiver sits beside
   the bulb.

## Max health ceiling raised to a million (#1020)
Vanilla clamps `generic.max_health` at 1024, and nothing in the pack lifted it: Apothic Attributes 2.11.0 has no
attribute-range mixin or config, and AttributeFix is not in the pack. So the Slag Regent fought at 1024 instead of 1400,
and party scaling flattened every boss past 1024 (the Gale Orrery for four, 1560; invasion leaders at x3). Exile Core now
raises the ceiling at mod construction to `Scaling.MAX_HEALTH_CEILING`, 1,000,000 (AttributeFix's value, which
third-party bosses are tuned against), through a `RangedAttribute` accessor (`HealthCeiling`); it only ever raises it.
Bosses keep their designed health rather than being rebalanced under 1024. Everything in our mods that reads max health
takes a ratio or scales with it; Commons' coin drops (about a copper per two health) now follow a boss's real
health past 1024 too.

## Exile Core's merge owners get ledger rows; vanilla's cauldron merge rolls in loot (#1309)

1. **Five Exile Core owners had no row** and read as Act 0: the cauldron (Act 1, seven iron at the Forge, Alchemy 5,
   as vanilla's row says), the alchemy bench (Act 0: bottles, glass and planks), the flask (Act 1: a flask body
   dipped at the iron cauldron, since the clay cauldron makes only draughts), the bandage (Act 0: paper and string)
   and the melon juice fluid (Act 1, as Farmer's Delight's melon juice). The `exile_core:combo/*` and
   `exile_core:crafting_stump` owners are an accessory-combo id and a station kind, not items, so they get no row.
2. **`minecraft` joins `LOOT_MERGE_MODS`.** Its one item merge is the cauldron, and the owner is the same act (1), so
   the toxic archaeology site and Trek's tower roll the Exile Core cauldron in rings 1 and up; ring 0 still swaps it
   for the act's materials.

## Keystone herb blocks, first slice (#1310, #1029; lane herbs71)

1. **Moments (defaults, `libs/exile-rules` `alchemy/KeystoneBloom`).** Sunwort: 10:30-13:30, no rain, open sky. Nightlace:
   19:00-05:00. Flickerroot: open three minutes, closed three, each plant on its own rhythm. Rainleaf: while the world's
   weather is rain, so it opens in deserts and savanna where no drop falls. Frostspine: 05:00-09:00 where the open air
   reads 4 °C or less (taiga and snow; temperate winters with Serene Seasons). Gravebell: night at full moon. Cinderbloom:
   Overworld day (the Nether keeps that clock) with lava within 2 blocks.
2. **Picking.** Use on an open flower drops its bloom (`exile_core:<herb>_bloom`, the ingredient) and leaves the plant
   spent until its moment passes and comes again: one bloom per plant per moment. Breaking gives the plant back (and the
   bloom if open). Bone meal sets a new plant beside it. Soils are block tags `exile_core:keystone_soil/<herb>`.
3. **Coax.** Drunk, it opens every keystone herb within the instant radius; thrown, those where it lands. A coaxed flower
   stays open until picked.
4. **Placeholder art** (vanilla flower and bush textures, as the rockhounding specimens did) until the herbs are drawn.
   The alchemy roster still takes the vanilla placeholder items, because the herbs have no worldgen yet.

## In-world vessels: stir or take back (#1097)

An empty hand on a pot both took back the last ingredient (#704) and, by the vessel rule, stirs. Default: on the fire
(Farmer's Delight's own heat reading) with nothing finished to take, it stirs (a sound and splashes, nothing moves);
off the fire it takes the last ingredient back. No recipe asks for stirs yet ("some recipes may ask for stirs" stays
open).

## Keystone herbs in the world (#1310; lane herbs75)

1. **Where they grow (defaults; biome tags `exile_core:keystone_herb/<herb>`, so a pack can widen one without code).**
   Sunwort: plains and floral biomes (`#c:is_plains`, `#c:is_floral`), a patch in one chunk of three, since the life
   flask needs it at Act 0. Nightlace: swamps and jungles, one in four. Rainleaf: deserts and savanna, one in five.
   Frostspine: snowy biomes and taiga, one in four. Gravebell: `#c:is_spooky` (dark forest) one in six, a stand-in until
   the Dissonance exists (Ian's call). Flickerroot: lush caves, small clusters on moss found by scanning down from the
   cave air. Cinderbloom: the Nether, single plants placed only where lava is within 2 blocks (one up or down), as its
   moment needs.
2. **The cauldron takes the blooms.** `gen_alchemy.py` `ING` now lists `exile_core:<herb>_bloom` for the seven
   keystone herbs (paths unchanged), so the vanilla stand-ins (dandelion, blue orchid, glow lichen, fern, azure bluet,
   wither rose, crimson fungus) are plain flowers again. Yarrow and meadowsweet keep their vanilla items: they are
   secondaries, not keystones.
3. **Systema names** (`tools/bestiary/flora.csv`): sunwort *Hypericum meridianum*, nightlace *Nyctanthes reticulata*,
   flickerroot *Lucirhiza intermittens* (the glowing plants' Lucifloraceae), rainleaf *Pluviophylla deserti*, frostspine
   *Cryacantha matutina*, gravebell *Campanula sepulcralis*, cinderbloom *Cinerianthus lavicola* (the Nether's
   Pyrophytaceae). Ledger rows in `nature.csv`, farming 1, at the design doc's acts (sunwort 0; nightlace, flickerroot,
   rainleaf, frostspine 1; gravebell 2; cinderbloom 4).
4. **Drawn, not placeholders** (`tools/textures/keystone_herbs.py`): each herb in bud and in bloom on vanilla's cross
   model, told apart by habit (sunwort's golden stars over paired leaves, nightlace's lace umbels, flickerroot's low
   rosette of glowing orbs with pale roots, rainleaf's cupped leaves, frostspine's frost-tipped spines and thistle head,
   gravebell's arched stem of hanging bells, cinderbloom's charred stem and flame petals), plus the picked bloom as a
   cut sprig. A spent plant shows its bud; the plant's item shows the bud, as vanilla's flowers show their block.
   Petal ramps are new palette.json materials; stems are the shared foliage ramp (cinderbloom's the Nether's cinderite).

## The carpenter's shop (#1187; lane rooms77)
Construction's room around Chipped's carpenter's table (docs/workshops.md § Workshops today). Defaults taken without a card:

1. **Chipped's carpenter's table is the hub; there is no carpenter's table of Core's.** As the apothecary: the room is
   scanned from any block (`CarpenterShop.room`), so it needs no new block, ledger row or claimed recipes. The domain
   file `exile/workshops/carpenter.json` holds only the skill (Construction) and the 48-block cap.
2. **Who joins, by tag** (`exile_core:workshop/carpenter/*`): `bench` (`chipped:carpenters_table`), `grid` (every
   crafting stump and the workbench, where furniture is made today), `storage` (the shared `workshop/storage` list).
   Let's Do Meadow's woodcutter stays cut (a wood stonecutter: Chipped's benches do it). No sawhorse, lathe or glue pot:
   each would be a new block and a new requirement, which the guard forbids; they are Ian's to add later.
3. **The one verb: the shop's shelves feed the grid.** At a stump or workbench whose room has a carpenter's table, the
   recipe rack also reads every shelf of the room, however far along the wall, besides the storage in the station's
   reach (`RecipeRack.sources`; each container once). The Cooking for Blockheads rule, for the furniture maker who
   needs planks, slabs, wool and dye from a wall of chests.
4. **No recipes move.** Furniture stays assigned where it is (the stump by default, the workbench by ring); the stump
   keeps `minecraft:planks` (the Act 0 guard). The rack and the stations are unchanged outside a shop.
5. **Construction is paid as before:** the stump and workbench pay Construction per ingredient (`exile/stations`). The
   shop adds no XP of its own (lean: one verb per room).
6. **No ledger row; baseline untouched.** `check_workshops.py` counts workshop recipes only, and the shop has none.
7. **Tests** (`CarpenterShopGameTest`, not run: agent test runs are on hold): the room joins by tag around the table;
   in a shop, the stump lays sticks out from a barrel past its reach, and without the table it can't. The table cases
   need Chipped: run with `-PwithChipped` (new flag: Chipped, Resourceful Lib, Athena).

## The textile room (#1188; lane rooms77)
Tailoring's room around the vanilla loom (docs/workshops.md § Workshops today). Defaults taken without a card:

1. **The vanilla loom is the hub; there is no textile table.** As the apothecary and the carpenter's shop: the room is
   scanned from any block (`TextileRoom.room`); `exile/workshops/textile.json` holds only the skill (Tailoring) and the
   48-block cap. The loom already pays Tailoring per pattern woven (#829); that is unchanged.
2. **Who joins, by tag** (`exile_core:workshop/textile/*`): `loom` (`minecraft:loom`), `vat` (Amendments'
   `dye_cauldron`, the dye vat: it already shows its colour), `bench` (Chipped's loom table, Let's Do's sewing kit),
   `storage` (the shared list). No spinning wheel (none in the pack), no mordants, no drying line: each would be a new
   block or requirement, which the guard forbids; they are Ian's to add later.
3. **The one verb: dyeing in the room trains Tailoring.** An item dyed by hand at a dye vat (Amendments' cauldron hand
   crafting that crafted something) in a room with a loom pays the act `exile_core:dye_vat`, Tailoring 2 (the loom's
   pattern pays 3). One payment per dip, whatever the stack, so a stack of wool is not 64 payments; each dip uses up dyed
   water, so it can't be farmed for free. Mixing dye into water pays nothing. A vat outside a textile room pays
   nothing. Amendments isn't a compile dependency: `mixin/DyeVatMixin` is a pseudo mixin on its
   `CommonCauldronCode.attemptPlayerCrafting`, `require = 0`.
4. **No recipes move; no ledger row; baseline untouched.** Cloth, carpets and banners stay where they are.
5. **Tests** (`TextileRoomGameTest`, not run: agent test runs are on hold): the room joins by tag around the loom;
   dyeing at a vat in the room pays Tailoring, a vat with no loom or a water cauldron pays nothing. The vat case needs
   Amendments: run with `-PwithAmendments` (new flag: Amendments, Moonlight). The mixin itself is seen only in the pack.

## Merge owners rowed; alchemy tools and the draught row (#1318; lane ledger78)

1. **A glob row is an owner's row.** Of the 751 `replaced_by` ids with no row of their own, 697 are covered by another
   row, mostly a mod or family glob (`chipped:*`, `minecraft:cherry_*`, `tconstruct:*`) that gives the act, station and skill Exile Core's
   tables carry, so they stay on their fallback rather than gaining copies of it. `tools/progression/merge_owners.py`
   counts an owner as rowed when any row covers it (its own, a glob or tag, the same id under a kind prefix such as
   `fluid:` or `recipe:`, a README station, or a namespace or prefix owner some row starts with); build.py --check
   prints a NOTE for each one left, now none.
2. **Wrong owner ids fixed to the real ones**: Create's funnel, press, sandpaper and smart (content) observer, Botania's
   flügel tiara, the water wheel for "Create kinetics", the biomass mush, End platinum ore, the accessory-pool
   mechanic rows, the crafting stumps' tag, the outpost deed for "keeping", the raw hide, Quark's tiny potato.
3. **Coins by the act table's coin column**: copper Act 0, silver Act 2, gold Act 5, the diamond chip Act 8 (the table
   still names it platinum); piles share their coin's act. The coin die is Act 1 (iron), its strikes gated by Smithing
   30/50/70 from `money.json`.
4. **Draughts start at Act 0**: the clay cauldron bottles the water map's middle draughts; the bench only finishes. The
   coating row names the iron cauldron (only the oil map holds coatings).
5. **The keystone herbs and blooms** are #1310's rows (lane herbs75), not this lane's.

## The kobold delver (#1283; lane delver80)

*Superseded in part (2026-11-30): Resource Nodes was cut, so the delver digs up to 4 blocks of real ore a day from
the town's ground, leaving host rock (DESIGN-CALLS, "Resource Nodes' late dependents"). Calls 2-3 below are history.*

Defaults taken for the kobolds' friendly resident (docs/mob-uses-and-factions.md § 4); Ian to confirm.

1. **The delver is the kobolds' envoy with a job instead of a shop.** `legends/factions/kobolds.json` names
   `"envoy": {"entity": "mobs_of_mythology:kobold", "resident": "exile_legends:kobold_delver", "work": "delve"}`; it
   arrives as the other envoys do (friendly or allied, a free bedroom, the next dawn) in its own kobold body. Its
   townsfolk file has no wares: digging is its one verb. Using it makes it say which node it digs and how far off.
2. **Once a day it digs the town's nearest Resource Node**: the nearest loaded, unspent node within the town's ground
   (96 blocks of its centre, the node index of #1271), 4 harvests at the node's purity (impure 4, normal 8, pure 16
   raw ore a day), straight into the town's storage (Commons `TownStock`, the same stores shops and upkeep use). A
   day's hand digging, well under a Satiscraftory miner.
3. **The node carries the strain**, as after 4 hand harvests (`NodeStrainAccess.addStrain`), and only for what fit in
   the stores; so a delver wears a normal node out in 40 days and the pressurizer (Act 7) keeps it alive, as for any
   other harvester. No node near, a spent node or full stores: no ore that day (full stores: it says so).
4. **It stops while the town is hostile** with the warrens, as an envoy's shop shuts; it stays housed.
5. **No upkeep.** A resident is housed and fed as a townsperson; recruits' wants-as-upkeep (#1282) are for fighters.
6. **It digs while its body is loaded** (the town is), as recruits are served; no catch-up for days unloaded.

## Market stall recipe (#1324; lane ledger83)

1. **The stall is made like the other Commons town blocks**: shaped on the stump at Act 0, from a wool awning, two
   sticks, planks and one copper coin. The coin ties the first stall to the first coin (copper drops from the first
   hostile mobs), keeps the pattern clear of other mods' wool-and-planks recipes, and spends a coin, never makes one.
   It drops itself when broken (it had no loot table).

## Drive shards and echo cores (#1116; lane shards82)

Satisfactory's power shards and somersloops as one Exile Core upgrade slot (`docs/progression/design-calls-factory-games.md`
rows 6-7). Code: `exile_core.boost.MachineBoosts`; numbers in exile-rules `factory.MachineBoost` (unit-tested).

1. **One slot, one kind.** A machine's slot holds up to three drive shards or one echo core, never both: rush or
   amplify, one verb at a time. Right-click a machine with the item to seat it, sneak-click with an empty hand to take
   the slot back; breaking the machine drops it. The slot is an attachment on the block entity (an explosion loses it).
2. **The numbers.** A shard adds half the machine's speed (three: 2.5x); power is speed^1.32 (Satisfactory's clock
   curve), so three shards draw 3.36x and each item costs more energy. An echo core doubles output at 4x power, no
   speed change. Pollution follows power: the machine's pollution-table row times the power multiple, plus the
   table's new `boost_per_minute` (1) for each multiple over 1, so a rowless machine smokes too.
3. **Create.** Any kinetic block that draws stress takes the slot. Speed comes from extra ticks (Create has no speed
   multiplier), stress impact is Create's times the power multiple (Overclock's mixin, multiplied on top of its 2x), and
   an echo core doubles every Create processing roll made during that machine's tick. Su stays the power unit (10 W).
4. **Oritech.** Every machine on `UpgradableMachineBlockEntity` takes the slot through Oritech's own speed and
   efficiency multipliers, after its addons: per-tick FE draw is the power multiple. A boosted generator burns faster
   and gives more, at a worse fuel ratio. An echo core doubles `getCraftingResults` and needs room for the doubled
   stack. Soft `@Pseudo` mixins, so they work on the pinned Modrinth Oritech and on our fork alike.
5. **Where they come from (defaults).** Shards: a quarter of ancient city (Act 6) and end city (Act 8) treasure chests.
   Echo cores: one per player kill of each Act 6+ boss (the same 18 as the Act 6-8 boss word tables). "Coins can't be
   made" already holds: no recipe outputs coins, so no machine needs an echo refusal.
6. *(Superseded 2026-11-30: Resource Nodes was cut; Act 3 shards now come from real ore mined in the Frontier ring or
   beyond, one block in 50, DESIGN-CALLS "Resource Nodes' late dependents".)* **Act 3 shards came from Resource Nodes (default, Ian 30 Nov: "pick a default").** Starfall crater digs were cut
   and AE2 meteorites have no chest, so a harvest of a node in the Act 3 ring or further out turns up a drive shard
   one time in 50, by hand or by machine. Mining is where Satisfactory hides its slugs too, and it needs no new place.
   Built as a bonus loot table the Resource Nodes fork rolls on every harvest (`jd_resource_nodes:harvest_bonus`,
   empty by default) that Exile Core fills, gated on the node's act ring. IE and Crafts & Additions machines get no
   adapter yet; both are in the issue comment.
   Built (lane nodeshard89, FORK.md change 11): Exile Core adds to the table with the global loot modifier
   `exile_core:node_drive_shards` (table `exile_core:boosts/node_drive_shard`, chance 0.02), keyed on the table id so
   no load order matters, and gated by Exile Wilderness's existing `exile_wilderness:ring` condition (frontier,
   hardlands, outlands; past the border counts as outlands). A dimension without the ring layout (the Nether is Act
   4, the End Act 8) permits it (`default: true`). The ledger row's act moves from 6 to 3, its earliest source.
7. **Tests** (not run: agent test runs are on hold): `MachineBoostTest` (exile-rules, passes); GameTests
   `MachineBoostGameTest` (slot cap, take-out, a rushed furnace out-smelting a plain one, pollution arithmetic) and
   `CreateBoostGameTest` (stress scaling, an echo roll doubling; needs `-PwithIntegratedFarming`).

## The last waiting skill passives: wired or rewritten as verbs (#1266; lane passives85)

Every passive gives a real, felt bonus and costs nothing per tick: each is read when something happens (a placement,
a menu opened, a block broken, a loot roll, a loom craft), never on a timer.

1. **`engineering.machine_speed` is wired to Manifold's machines** (0.2 at 99). A factory machine runs at the best
   pace of whoever built or has opened it: each craft takes the recipe's time over `1 + bonus`
   (`manifold/MachinePace`, installed by exile-compat's `manifold.ManifoldPace`, patch `MANIFOLD_PACE`). The pace is
   saved with the machine in the factory network, so an unloaded factory keeps it; opening a machine only ever raises
   it, so a weaker player never slows another's line. Create, Oritech and AE2 machines are not covered: each ticks its
   own way and would need its own mixin, which is more than a passive is worth. The tooltip says "factory machines".
2. **`arcana.resonance_output` is wired to the Resonance Coil** (0.3 at 99), the one Resonance machine built so far: a
   coil makes 65 FE from each mB instead of 50 when its builder is Arcana 99 (`ResonancePower.fePerMb`). It burns no
   faster and its buffer still never wastes Resonance. The coil takes its builder's bonus when placed.
3. **`arcana.crystal_growth` is now `arcana.crystal_yield`** (0.3 at 99): a crystal cluster you break (`#c:clusters`:
   amethyst and any mod's cluster) may drop one more shard, never under silk touch. No grown focus crystal exists, and
   amethyst is the crystal the stand-in Liquid Resonance is made from, so the verb is gathering, not growing. When
   Resonance machines grow crystals, this can move to their growth step.
4. **`exploration.survey_radius` is now `exploration.finds`** (0.5 at 99): a chest whose loot you open first (any
   `chests/` table) may hold one more of one of its stackable finds (`skills/ChestFinds`, a global loot modifier).
   Only loot already rolled grows, and gear, maps and books are never copied. Rejected: widening the atlas's map
   reveal (vanilla's map update loads chunks past 128 blocks, a real server cost), the Resource Scanner's range (1,000
   blocks already, so +50% is never felt) and sparing the atlas's paper (it holds 256 sheets, so never felt).
5. **`tailoring.quality` is now `tailoring.dye`** (0.5 at 99): a pattern woven at the loom may leave its dye, handed
   back as you take the banner (`mixin/LoomResultMixin`). No tailoring quality grades exist, and the loom is the hub of
   the textile room (#1188). The dye vat isn't used for it: Amendments keeps its dyed water in a block entity Core
   doesn't compile against.

Tests: unit `MachinePaceTest` (manifold) and `ResonancePowerTest.anArcanaBuildersCoilDrawsMoreFromEachMb`
(exile-rules) pass. GameTests written, not run (agent runs on hold): `ResonanceCoilGameTest.anAttunedCoilMakesMoreFromEachMb`,
`PassiveVerbsGameTest.aCrystalClusterIsArcanasYield`, `PassiveVerbsGameTest.aChestsExtraFindGrowsOnlyAStackableStack`.
## Ghost icons for other mods' slots (#277; lane ghosts84)

1. **Other mods' slots get their ghosts as data**, `assets/<ns>/exile_ghosts/*.json` (Exile Core `GhostTable`): menu id,
   slot index, and items, tags, the pack fuel picture or a sprite. A slot needs a line, not compat code; each file also
   records the slots audited and left alone (`_audit`).
2. **A slot whose items have no one picture shows a drawn silhouette** in vanilla's empty-slot style (1 px grey
   outline, `tools/textures/ghost_slot_icons.py`). First one: `chargeable`, a cell with a bolt, for Oritech's charger
   and energy storages, rather than cycling whatever happens to hold energy (Oritech's energy tools are hidden).
3. **Left without ghosts:** slots that take anything, ghost-item filters, the Arcane Anvil (many unrelated input
   pairs) and the Lunch Basket (food-only storage: a ghost in every slot would be noise).

## The Exile mods' own ids rowed (#1325; lane ledger83)

138 rows, one per id, in their topic's family: Frontier in bosses, Wilderness in nature, Core and Tinkers in gear
(the storehouse in storage), SCP in fauna, the ramp in decor, the command post in warfare, `exile_compat:snuffed` in
aether beside its twins. coverage.md lists every `exile_*` namespace as an `(exile)` line, so a new id shows as missing.

1. **Foundry stone is Act 5**: every block of `#exile_frontier:foundry_stone` is mined only with a cobalt-headed
   Tinkers tool (`#exile_tinkers:foundry_breakers`), so the stone and its cut variants share that act.
2. **Cast keys are Act 1, cast locks Act 4**: keys come from the upper halls' chests, which carry bellbronze (Act 1);
   the locks bar the labyrinth's vaults, past the Keeper's Seal.
3. **Summoning items take their boss's act** (as the Cracked Tuning Fork does): the Storm Lens and the Kindled
   Crucible are Act 5, though the lens's glass and copper are older.
4. **Fixtures placed by the world are `hide`** (not offered, kept for their structure): the cryopod, the Resonance
   panel, the gates, the Keeper's Seal, the cast lock and the breach. So are spawn eggs, Core's three example implants
   (stat-only placeholders; CelesTech's are the real ones, #240), the test wand, and ids that are only models or
   in-world states (the hunt banner, the charged cell, clay forming, Tinkers' assembly, carving and workpiece, tool
   model variants).
5. **Holes found are rowed with their issue in the gate**: the Ember, Gimbal and Cinderite have no reader (#1337), no
   breach leads into the Quiet (#1338), the storehouse has no recipe (#1339), tailings have no source (#1340), and the
   engineering bench is an Act 5 build named on Act 1-3 rows (#1341).

## Breakers on the FE network (#1117; lane breakers87)

Satisfactory's fuses (`docs/progression/design-calls-factory-games.md` row 11, Act 7). Code: `exile_core.wiring.BreakerBlock`
and `BreakerBlockEntity`; numbers in exile-rules `power.Breaker` (unit-tested).

1. **A block in the line, not a property of the network.** FE carriers (Exile wires, Oritech cables) have no network
   object to watch, so the breaker is an in-line block: the line comes in on top, the load goes out underneath (as a
   panel breaker is wired), the handle faces whoever placed it. Any FE carrier works on either side; a line without a
   breaker behaves as before, so nothing existing changes.
2. **What trips it.** A tick is short when current flowed, the load took all of it and still wanted more. Strain rises
   one a short tick and eases one a fed tick; 200 (ten seconds of steady overload) trips it, so a machine filling its
   buffer at start-up or a load short half the time rides through. It passes at most 10,000 FE a tick (one wire
   connection), so a load above that trips it too. A dead line (no current at all) never trips it: nothing to overload,
   and solar at night doesn't need a walk to the panel every morning.
3. **Storage.** A battery above the breaker discharges through it, so it counts as supply ("more than it supplies plus
   storage"). Storage directly below doesn't count as load (it would always want more): batteries go on the line side.
4. **Reset.** Right-click the handle: a tripped breaker closes with its strain cleared; a closed one opens by hand (an
   isolator). Feedback is diegetic only: sparks past half strain, a loud clack with sparks and smoke when it trips, the
   handle and a red or green sight window on the block. No redstone output (lean; the wires already stop on a signal).
5. **Recipe.** 3x3 at the engineering bench, Engineering 46 (Act 7, the resonance coil's level): two steel plates,
   two copper wires, a plastic plate, a lever and two more steel plates.
6. **Tests** (not run: agent test runs are on hold): `BreakerTest` (exile-rules, passes); GameTests in
   `BreakerGameTest`: `anOverloadTripsItAndThrowingTheHandleResetsIt`, `aLineThatKeepsUpOrIsDeadNeverTripsIt`.

## The engineering bench's early rows move to the workbench (#1341; lane bench91)

The engineering bench is an Act 5 build (sturdy sheets, a precision mechanism and an electric motor around a
workbench), and it is the 5x5 station of ring 5 (Acts 5-7, #700). 840 rows of Acts 0-4 named it as their station:
the generators had used it as "the Engineering station", whatever the act. Those rows (Create's kinetics and casings,
computers, vehicles, guns, wiring, Immersive Engineering's wire and connectors, and the rest) now name
`exile:workbench`, the Act 0 4x4 station that ring-4 recipes already use, and a gate that said "at the engineering
bench" says "at the workbench". Their skill and level stay (Engineering N gates the recipe, not the station). The bench
keeps its recipe and act; its rows are Acts 5-9, among them the engine buildings at Acts 6-7 (#1141). No station file
changes: Core's `engineering_bench.json` names only the resonance theodolite, and the moved recipes are made where they
were. Lowering the bench was rejected: a 5x5 grid at Act 1 would undo the ring pacing.
`tools/progression/station_acts.py` (run by `build.py --check`) fails on any row made at one of Exile's stations that its
act can't build yet; another mod's station prints as a NOTE (57 rows remain, #1348).

## The storehouse is built from the stump (#1339; lane holes93)

1. **Stump recipes, Act 0, timber only.** Both blocks are shaped on the crafting stump like the other storage racks
   (weapon, armour, brew): the controller from four logs, four planks and a paper (the storekeeper's tally sheet: it
   is the block that counts the building), the rack from four logs, two sticks and two cordage (lashed shelving set
   into the wall). One of each per craft; a storehouse takes one controller and up to eight racks.
2. **Drops.** Both already had self-drop loot tables; nothing changed there.

## The container tank's numbers under a Create mixer (#1279)

The fluid edge keeps 250 mB/t each way and 16,000 mB (`ContainerTank`) until the run says otherwise. A mixer making
mud takes 250 mB a craft, a craft every few seconds at a creative motor's 16 RPM, so the cap is two orders above what
one mixer draws and a Create pump at full speed (the edge's only real stress) is still the limit to watch. 16,000 mB is
64 crafts, about five minutes of one mixer unattended. `AdapterGameTests.aCreateMixerLineDrawsTheWaterItCountedUntilTheTankRunsDry`
logs the mB drawn loaded and replayed; if a pump stalls on the 250 mB/t cap, raise it there.

## Tailings come from crushing ore (#1340; lane holes93)

1. **One verb: crushing ore leaves tailings.** Every ore and raw-ore recipe of the pack's Create crushing overrides
   (`datapacks/exile-progression/data/create/recipe/crushing/*_ore.json` and `raw_*.json`, 53 files) gains a tailings
   output: a 1 in 4 chance for an ore block or a raw ore, two for a raw ore block (a little under nine raw ores' worth).
   Tailings are a placeable heap, so a crushing line fills a lined landfill (512) at about one heap per four ores, and
   any it drops on the ground lands as a heap when it would despawn (`GarbageEvents`).
2. **A recipe output, not a garbage-table trigger.** The issue asked for a trigger row in `GarbageTable`; Create's
   crushing fires no event to hook, so a row would need a mixin into Create's processing. A recipe output does the
   same job with data only and shows in the recipe viewer. `GarbageTable`'s javadoc and `garbage.json` say so.
3. **Washing is left alone.** Create's ore washing recipes are spread over a dozen compat folders the pack doesn't
   own; one step leaving tailings is enough. Ore crushing in the other compat folders (Silent Gems, Elementary Ores,
   Thermal) and Oritech's pulverizer don't leave tailings yet; they take the same output if wanted.
4. **Act 1, Engineering 5 at the crushing wheels**, as the crushed ores' rows.

## Acts 2-9 end on their bosses (#1326; lane acttabs90)

Ian: "The boss fight should be the culmination of the act, not the start of the next act." Acts 0-1 already followed
it; every act tab from 2 to 9 now has the same shape: the act's work, then the boss's summoner where one is made, then
the kill as the last required node (challenge frame); the boss's drop heads the next tab. The act table's "Opens with"
column in [README.md](README.md) now reads as the previous act's boss drop.

1. **Bosses come from the ladder** (`docs/bosses/README.md`, `boss_ladder/frontier.json`): 2 Splinter Matriarch,
   3 Mossback Engine, 4 Foundry Keeper, 5 Slag Regent and Gale Orrery, 6 Warden, 7 Wither, 8 Ender Dragon, 9 the
   Siege Loom, Cannon Walker and Drill Abbot. Act 10's tab followed in #1349 (below).
2. **An unbuilt boss's node loads once its core exists.** New tab field `exists` (`tools/advancements/gen.py`) writes
   `neoforge:item_exists` conditions; a dropped node counts as met (`EarnedTrigger`), so an unbuilt boss never blocks
   the act chain. The cores are keyed by the ids their plans name: `exile_frontier:splinter_core`, `gearwork_heart`,
   `loom_core`, `walker_core`, `abbot_core`; build them under those ids or edit the tabs. Ledger rows (`hook`) record
   the five unbuilt bosses and the two cores that head tabs.
3. **What moved.** Act 4 builds steel and the Foundry before the Keeper; the Nether, the Tinkers foundry, fortresses
   and the Naga follow the Keeper (the Descent opens on its fall), so they head Act 5 with Scorchsteel and the Keeper's
   Crucible. The Aether follows the Orrery (its portal opens on the kill), so it moved to Act 6 with the Valkyrie
   Queen. The Otherside follows the Warden (its heart lights it): Act 7. The beacon and the AE2 controller need the
   Nether Star: Act 8; certus and fluix (no star) stay Act 7 work. The outer End follows the Dragon (gateways): Act 9.
4. **More required act work before a boss** (defaults): Act 3 bronze (the Mossback's summon needs it), Act 4 steel,
   Act 5 the Kindled Crucible and the Storm Lens, Act 7 certus and fluix, Act 8 the beacon, the network and the rocket
   shipyard. The Elder Guardian stays Act 3's required mini-boss (the ledger has it there), before the Mossback.
5. **Summoners take their act's materials.** The Kindled Crucible adds a cobalt ingot and the Storm Lens's copper is
   now cobalt (`#c:ingots/cobalt`, Act 5): both were Act 0-4 materials, so either fight could open Act 5. The
   Mossback plan's brass hand is a bronze ingot (Act 3). Checked and left: the Tuning Fork (brass, Act 1), the
   Discord Hearts (found in the Act 2 Dissonance), the Sculk Tuning Bell plan (echo shards, Act 6), the war engines'
   summons (Resonant motes, Act 8-9). Found, not made, so a place or act lock is the gate: the Keeper (the Archivist,
   the Foundry), the Wither (vanilla skulls, Act 4, on the Tithe Court the plan adds; its Q1 is Ian's), the Dragon
   (the End, locked until Act 8).
6. **Heads for vanilla bosses** are what they drop today: Deeper and Darker's Heart of the Deep (Warden), the Nether
   Star (Wither), dragon's breath (the Dragon; its egg is one per world, and the planned Seal Shard isn't built).
7. **Stale plan lines, left for their bosses' work:** the Gearwork Heart "opens first electricity" and the three war
   engines' cores "open the CelesTech space tier", but electricity and space are now their acts' work before the
   fights. What each core opens in the next act is for the boss plans (#13).

## Stations that arrived after their rows (#1348; lane stations95)

1. **Chipped benches are one menu.** In Chipped 4.0.2 every bench opens the same `chipped:workbench` recipe type and
   JEI shows one category with all seven benches as catalysts, so any bench converts any group. A Chipped variant row
   names the first bench of its act that fits the trade: the 49 Act 0 lamp looks (Macaw's lamps, Furniture lamps,
   Dusty Decorations paper lanterns) move from the tinkering table (Act 1) to the carpenter's table (Act 0), so a look
   opens with its paper-lamp base as `looks.json` says (its two lamp groups now name the carpenter's table too); glass,
   waxed copper and iron block variants move to the mason table (Act 0). If Core ever binds a group to one bench,
   these rows go back to the themed benches at those benches' acts.
2. **Glass is fired in the pit kiln at Act 0.** The pit kiln takes any smelting recipe the kiln rules don't refuse
   (`KilnRecipes.firing(level, stack, false)`), sand among them; the built kiln (Act 1) fires bigger batches. The row's
   station is `exile_core:pit_kiln`.
3. **Ethanol waits for the basin lid (Act 2).** Ethanol, basin fermenting and biodiesel (which needs ethanol) move to
   Act 2; nothing earlier uses them (the tincture base is Act 3, the diesel engine Act 7).
4. **Zultanite extruding waits for the extruder (Act 7)**, with the other infinite stone.
5. **Neo Vitae's resonant recipes are one row per station** (`vitae_ledger.py`): infusion at the mana pool (Act 3),
   apparatus at the enchanting apparatus (Act 4), the blood vial at the altar (Act 5).
6. **The check is strict.** `station_acts.py` now fails `build.py --check` on every station later than its row, any mod's.
7. **Big-grid recipe check.** `create_new_age.json` is deleted (Create: New Age left the pack, #1106); that was the
   stale mechanical file and the missing ledger act. The "unknown" Manifold, Satiscraftory and Oritech laser items were
   an index built before those in-repo mods were indexed: `world.load` now reads every in-repo mod's item models,
   block states and names (forks' nested `common/` and `neoforge/` too), and the checker reads our forks' own recipes.
   What's left is MineTorio, whose jar the sweep index lacks: a namespace a partial index has no ids for prints one
   NOTE. Without an index the checker runs its index-free half, now a CI step.

## Geothermal vents (#1118; lane vents96)

Satisfactory's geothermal generator on a geyser (`design-calls-factory-games.md` row 5, Act 7). Code: Exile Core
`power.GeothermalVents`, `GeothermalVentBlock`, `VentCapBlock`; the boiler hook in `compat.CreateCompat`.

1. **One verb: cap a vent.** A vent cap on a geothermal vent is a Create boiler heater as hot as a seething blaze
   burner (heat 2) that never needs feeding; anywhere else it is a cold lid. No new generator: Create's boiler and
   steam engine stay the one steam road (the ledger cut Oritech's steam engine and New Age's stirling engine for it),
   so a vent gives rotation, and FE through the alternator, like any boiler. A 1x1 tank four high runs one engine at
   level 1; a 2x2 two high (eight blocks) takes the cap's full heat.
2. **Placement: a small vanilla feature, not a scan of real heat.** The leaner of the two roads (the coordinator's
   course correction after Resource Nodes was cut): one `simple_block` feature scanning down onto Nether stone or deep
   dark deepslate and sculk, about one site per 16 Nether chunks and four tries per deep-dark chunk in four. Reading
   lava under the cap (as the miner reads ore) would need no worldgen, but lava is placeable, so the source would not
   be site-bound, and it would compete with Create's passive lava heat. Vents are unbreakable and unmovable with no
   drop, so each stays where the world put it: finite per region, endless per site.
3. **Where the act gate sits.** The Nether (Act 4) has no rings, so its vents are found early; the cap (nickel, Act 7,
   engineering bench, Engineering 46) is the gate (rule 5). Deep-dark vents also wait for the Outlands ring (Act 7).
4. **No purity, no fluctuation.** Ian cut node purity (row 4), so every vent is the same. Satisfactory's geothermal
   output swings; here a swing would stall a Create network that is built to the boiler's level, so heat stays steady.
5. **Feedback** (Cues, no text): a cap set on a vent settles with a hiss and a gout of steam and then leaks steam from
   its skirt; set anywhere else, the knock and a ghost of the vent it wants. An open vent breathes steam, hisses and
   spits embers, and scalds a player standing on it without sneaking, as magma does.
6. **Art** from the generators: the vent's top and side in `tools/textures/designs_wild.py` (family `geothermal`), the
   cap in `fe_machines.py` (which also gets back its `housing` helper, lost when the node pressurizer was cut).
7. **Tests** (not run: agent test runs are on hold): GameTests in `compat.VentCapGameTest` (batch
   `exile_geothermal_vent`, needs Create: `-PwithIntegratedFarming`): `aCappedVentRunsASteamEngineWithNoFuel` (a
   four-high tank on a capped vent, an engine and its shaft, water poured in each tick; the shaft turns) and
   `aCapOffAVentIsCold` (the same on stone: heat -1, the shaft still after 300 ticks).

## Act 10's tab: the war engines' cores open it, the Hollow Star ends it (#1349; lane act10tab102)

The #1326 shape, applied to the last act: `tools/advancements/tabs/hollow_star.json` (`exile_frontier:hollow_star`).

1. **Heads: the three war engines' cores** (`loom_core`, `walker_core`, `abbot_core`), each a goal node gated by
   `exists` on its own id, so an unbuilt core never blocks the four Reach fights.
2. **The four Reach bosses in any order** (Escapement, Crucible Wyrm, Arc Tyrant, Prism Choir): required challenge
   kills after the three cores. Each is keyed on its first-kill drop, its Stellar Cannon key, since none of them has a
   core: `exile_frontier:key_of_motion`, `key_of_heat`, `key_of_current`, `key_of_light`. Build them under those ids
   or edit the tab.
3. **The Hollow Star is the last required node**, after the four kills and a required `stellar_cannon` node (placing
   CelesTech's Stellar Cannon, its summoner: the four keys go in its chargers). It has no core, and Nullium may be
   registered before the boss (it is already a reagent), so its node is keyed on `exile_frontier:hollow_star_spawn_egg`
   (every built boss registers one with its entity).
4. **Not added:** the Reach gates, the Reaches and the Dark Realm (unbuilt, and no mechanics here). Their nodes join the
   tab when they are built.
5. **Ground:** hue 300 (void violet), new in `grounds.py`, whose noise seeds are now fixed per tab so adding a tab no
   longer redraws every tile after it alphabetically.

## Uses for the Act 5 boss rewards, and a way into the Quiet (#1337, #1338; lane uses100)

1. **Cinderite is an Exile Tinkers material** (`exile_tinkers:cinderite`: tier 3, head, handle and binding, no
   armour; forged at a seething blaze on the steel anvil like cobalt). It joins `#exile_tinkers:foundry_breakers`, and
   its head trait **Slagcutter** (data, Homeground's way) mines Foundry stone faster. Its one verb is the boss plan's:
   it is the metal that cuts the Foundry. The breaker line is not narrowed: cobalt and its alloys stay in the tag, so
   the Act 5 stone rule (above, #1325) holds, but they only pass it; Slagcutter is what no other head has.
2. **The Regent's Ember fires cobalt into Cinderite**: the Ember and four `#c:ingots/cobalt` on the stump make four
   Cinderite ingots (`exile_frontier:cinderite_ingot_from_ember`). Rule 9's "opens Cinderite" without a new block: the
   Regent's drop is the first stack and each Ember is four more. The ledger's "and Create's superheated tier" is
   dropped: superheat is the blaze cake's at Act 4 (create-core.csv), so gating it on an Act 5 core would move a
   dozen Act 4 rows. Ian may still want an Ember-only heat; that would be its own issue.
3. **The Orrery Gimbal opens wings**: Tinkers' wings modifier takes the Gimbal in place of its two cobalt ingots
   (wing membrane, Gimbal, two phantom membranes). The modifier stays Act 8 (the membrane is the End ship's); the
   Gimbal, kept from Act 5, is the boss gate on armoured flight. Slime wings stay the membrane-only road.
4. **The Tuned Core** keeps the backpack as its use; the brass tier and Starfall craters it was meant to open stay
   unread (the issue's done-criteria name only the three Act 5 items).

**The Quiet's way in and the porcelain shard (#1338).**

5. **Breaches stand in the open, from the Frontier ring out.** The smallest sound way in, with the code that exists:
   `exile_scp:overworld_breach` places a two-high column of the existing breach block (the one `BreachBlock` and
   `Quiet.travel` already run) on sturdy, dry Overworld ground, about one in 192 chunks, held to the Frontier ring
   and beyond by Exile Wilderness's ring filter, so the Quiet opens at Act 3-4 as the Composer's bestiary says. Walk
   in, arrive at the plaza; the plaza's breach takes you back two steps from where you came in. No structure, no new
   block, no item. Not taken: a containment-site structure around each breach (Ian may want one, as its own issue),
   or a breach opened by a rite or a boss.
6. **The porcelain shard is an alchemy ingredient**, as its family's other drops are: the shell of a thing that hunts
   by sight walks a brew south (two legs, 3 map units) toward the veil draught, which hides you from sight.

## Palm fronds (#1313)

1. **Each palm has its own frond sprite**, drawn for Dynamic Trees' palm UV (rows 0-3 one frond from trunk to tip,
   rows 4-15 the crown's tuft; `tools/textures/designs_palms.py`, family `palm_fronds`): Beachparty's palm lush and
   drooping with a pale midrib; Fish of Thieves' coconut palm lower and heavier, straw rachis, old leaflets
   yellowing; Spawn's date palm stiff, upright and spined, in greys because Spawn tints date leaves with the grass
   colour and Dynamic Trees passes that tint to the fronds; Blooming Nature's fan palm a petiole and a pleated fan.
   The coconut palm no longer borrows Fish of Thieves' top-down frond sprite, whose layout doesn't fit the UV.
2. **Ramps from the palette**: foliage (beach and coconut), rope (coconut rachis), biomass (fan), the grey leaves
   ramp (date). The sapling and the leaves block keep each mod's own leaves texture.

## Electric Heater (#1343; lane heater105)

Call 1 of [design-calls-power-tiers.md](design-calls-power-tiers.md): re-feed one part of a heat line. Code: Exile Core
`power.ElectricHeater` and `ElectricHeaterBlockEntity` (registered from `compat.CreateCompat`, since the block carries
Create's own heat property); rates in exile-rules `units.ElectricHeat`.

1. **One verb: heats from a wire.** FE on any side fills a one-second buffer (500 FE). While a basin stands on it or a
   turning fan's air passes through it, it draws 25 FE/t (a burner's 50 kW) and is Heated (Create's KINDLED). With no
   user it draws nothing and goes cold, so an idle line costs no power. It looks for a user once a second.
2. **Create reads it with no mixin.** It carries `BlazeBurnerBlock.HEAT_LEVEL`, which the basin reads below itself.
   For the fan it is in `create:fan_processing_catalysts/blasting` (Create wants FADING or more, so a cold heater is no
   catalyst) and `create:fan_transparent` (it is a full cube, and the air must pass on to the items beyond it). A fan
   counts as a user when its air current's bounds hold the heater and it turns; the scan runs 20 blocks along each
   axis, Create's own fan reach.
3. **Never a boiler heater.** It is in neither Create's `BoilerHeater` registry nor `create:passive_boiler_heaters`, so a
   boiler over it reads no heat (rule 5; the motor stays the one way from FE to rotation).
4. **The beam face is kept free.** Its FE face answers every side but the null one, which is how Oritech's laser asks;
   a beam therefore never fills the wire buffer, and #1344 can give the beam its own road to Superheated.
5. **Recipe:** ring 4 (4x3) at the workbench, Act 3, Engineering 15: four copper plates over two copper spools (the
   coil) set in six fireproof bricks (the lining). Build XP 8, the electric pump's.
6. **Feedback** (Cues, no text): coming on, a fire-charge puff and a few flames; going off, a wisp of smoke. While hot,
   flames flicker over the grille and the coil ticks. Textures show the coil dull, ember (Heated) or blue-white
   (Superheated, for #1344).
7. **Art** from `tools/textures/fe_machines.py`: fireproof brick courses between copper bands with a barred grille over
   the coil; a copper top round a square-wound coil; a plain copper underside.
8. **Tests** (not run: agent test runs are on hold): exile-rules `ElectricHeatTest` (passes); GameTests in
   `compat.ElectricHeaterGameTest` (batch `exile_electric_heater`, needs Create: `-PwithIntegratedFarming`):
   `aWiredHeaterUnderABasinMixesBrass`, `anUnwiredHeaterMixesNothing`, `aFanThroughAWiredHeaterBlasts`,
   `itNeverHeatsABoiler`.
9. **create-core hook 1** (the coal burner's look) is not touched: the heater is its own block, not a burner reskin.

## Power, not redstone signals, in every mod's text (#1352; lane smalls104)

Ian chose the word **power** (30 Nov). Defaults taken for the pack-wide sweep:

1. **A generator, not hand edits:** `tools/lang/power_words.py` reads every installed jar's `en_us.json` and guide-book
   files (IE's manual, AE2's guide, Patchouli books) and writes only what changes into Exile Core's built-in top pack
   `resourcepacks/power_words`. `--check` fails on a stale file or on any string still saying redstone
   signal/pulse/control/power or signal strength.
2. **Wording:** "a redstone signal" becomes "power" ("emits power", "with power", "Power: Inverted"); "a redstone
   pulse" "a pulse of power"; "redstone control" "power control"; "powered by redstone" "powered"; "signal strength"
   "power level". Block and item names (Redstone Link, Redstone Relay, Redstone Comparator, Redstone Root) stay.
3. **One owner per key:** the one_resonance namespaces (Botania, Ars Nouveau, Neo Vitae, Iron's Spells, Apotheosis)
   get the same rules inside `one_resonance.py`, plus the hand-written strings from 67b3a001
   (`tools/lang/power_words_hand.json`), so the two top packs never override the same key. Ars Nouveau's Redstone
   Signal glyph reads **Power Source**.

## Wild maple sap taps (#1311)

1. **Wild maples tap like the rubber tree.** A Dynamic Trees pod (`exile_core:maple_sap_tap`) grows on maple trunks
   of radius 3 and up, on all four maple species. It fills over three ages and shows a sap patch when full. A glass
   bottle at a full tap gives Autumnity's sap bottle and empties the tap. Anything else does nothing, and bone meal
   doesn't hurry it. `RubberTapping` became a small table of taps (pod tag, held item, yield), so latex and sap share
   one handler. Sap keeps its role: it boils into the pack's one maple syrup. Sappy maple logs stay as Autumnity's
   placed-log route.

## A beam on the Electric Heater (#1344; lane heater105)

Call 2 of [design-calls-power-tiers.md](design-calls-power-tiers.md): the beam's heat-at-a-point verb on the heater
from #1343. Code: `power.ElectricHeaterBlockEntity`; rates in exile-rules `units.ElectricHeat`, beside `LaserPower`.

1. **The beam's own road, not the wire's.** The heater joins `#oritech:laser_powered`. Its FE face answers no null
   side, so the laser finds no energy store and hands the beam to Oritech's `BeamSinks`, which fills the heater's
   `BeamCharge` (the quantum link's charge, reused). While the charge covers 100 FE a tick and something uses the
   heat, it is Superheated (Create's SEETHING) and draws 100 FE/t from the charge; the wire rests meanwhile.
2. **100 FE/t (200 kW):** inside one stock Enderic Laser (128 FE/t, 256 kW), so one emitter does it, and a laser slowed
   by addons or shared by mirrors may not. The charge holds 20 ticks (2,000 FE), so Superheated ends within a second of
   the beam (the quantum link's 100-tick charge would have held it five).
3. **Act 7 by its parts.** The heater stays an Act 3 block; the beam is the gate (the laser is Act 7). A mechanic row
   (`mechanic:electric_heater_beam`) records it in the ledger. Blaze cakes stay the Act 4 road.
4. **Still never a boiler heater**, at SEETHING too (`itNeverHeatsABoiler` covers every heat).
5. **Feedback** (Cues, no text): going Superheated, a higher fire-charge puff and soul flames; while it lasts,
   soul-blue flames over the grille and the blue-white coil texture.
6. **Tests:** exile-rules `ElectricHeatTest` (passes); GameTests in `compat.ElectricHeaterGameTest` (not run: agent test
   runs are on hold), with a stand-in beam of 128 FE a tick into the charge, as Oritech's sink gives it:
   `aBeamOnAHeaterUnderABasinMeltsCobblestone`, `aWiredHeaterNeverMeltsCobblestone`,
   `itIsSuperheatedOnlyWhileABeamFeedsIt`. A run with a real laser needs Oritech in the dev run.
