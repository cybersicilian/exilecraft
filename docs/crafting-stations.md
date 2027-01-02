# Crafting Stations, Tiers, Trays and Workrooms

[Production and Practice](progression/README.md#production-and-practice) applies to every station.
Build and equip the workshop to change what it can do. Practice improves the work. Every capable
station accepts the same recipes from a newcomer and an expert.

The tiered joinery benches of [#700](https://github.com/cybersicilian/exilecraft/issues/700)
and [#723](https://github.com/cybersicilian/exilecraft/issues/723) (4x4, 5x5, 6x6, cells bought with gem beads) stand on a ladder,
and the tier sets the ring each bench works to. The artisan processes (kitchen, Arcana, smithy, lab, apothecary, textile,
and real carpentry under the carpenter's shop, #1187) get no grid: a parts tray and their own hands-on steps.

## Workshop Progression

Make Wooden Frames from sticks and cordage. Use them for the first Workbench, Sawhorse and Spalling Stone.
Set the Sawhorse into a Carpenter’s Table or Crank Sawmill. Put a Spalling Stone in a Quern, Mason Table
or Crank Stamp Mill. A Sewing Table supplies the bed of a Loom Table. Fit the Bench Vise into a
Tinkering Table or Gunsmith’s Vise.

A pit-fired Clay Cauldron lines the first Alchemy Bench, Retort and iron Cauldron. Bind two fired Roof
Shingles with a tray of Unfired Bricks to make four Kiln Bricks. These line the Chemist’s Bench and
Roasting Hearth. Fire spare Kiln Bricks through a built Kiln Hatch for Firebricks. Keep them for the
Blast Furnace, Anvil, Glassblower, Electric Heater and hotter industrial linings.

For the frame sequence and batch sizes see [Structural Grades](multiblocks/machine-interfaces.md#structural-grades).
Keep the previous installation running while you craft its successor. Each recipe consumes loose parts.

## The rule

1. **Grids for general crafting, processes for the artisans.** The crafting stump stays the Act 0 grid (Ian's card,
   2026-12-03), and the general benches keep their grids, a ring wider per tier. Every artisan process works its own
   way: a **parts tray** worked with strokes, appliances for the workshops, hands-on tools for the smithy. A pattern's
   shape doesn't matter at a tray, but its size still sets the tier it needs.
2. **Every family has three to five tiers**, in a typed ladder. Each tier names its act, trade, practice rating and
   places (how many kinds of ingredient a tray holds) or its ring (the grid side a bench works to), the biggest pattern
   it takes, the best grade it turns
   out, how much one stroke works, and the parts and workroom it needs.
3. **A higher tier is the same station, upgraded in place** where it can be: the next tier's station is made on the one
   below and replaces it where it stands, keeping what lay on it.
4. **The top tiers are multiblocks**: parts that must touch the station, found by the workshop scan the Apothecary and
   the Cook's Table already use.
5. **Every process has its own dedicated workroom** (Ian). From tier 2 (Ian's card) a station must stand in an
   enclosed room that holds no other family's stations. Storage, light and furniture belong to no family.
6. **The station sets capacity.** A missing part or workroom drops the station to the best tier that stands.
   The crafter’s Act also limits the usable tier. A completed recipe that fits the resulting station always returns
   its base output. A higher trade level improves the grade and the chance of a spare piece.

## Placing stacks on a grid

Look down at a stump or grid bench to see each stack count. The larger readout below the crosshair shows the
pointed stack. A recipe card's faint ingredients show where to put things and have no count.

| Gesture on an open cell | What happens |
| --- | --- |
| Tap Use / sneak and tap Use | Lay one / lay the stack. An empty hand takes the stack back. |
| Hold Use and sweep across cells | Lay one per distinct cell. Cross a cell twice and it still gets one. |
| Start the sweep while sneaking | Divide the held stack evenly. Ten across three cells leaves one in hand. |
| Scroll during the sweep | Adjust the amount per cell. The underlined numbers preview the resulting totals. |
| Release Use on the grid / outside it | Place the items / cancel the sweep. |

Start on an empty cell or a matching stack with room. A sweep skips locked, full and mismatched cells.
A nearly full stack only takes what fits. The rest stays in hand. To buy a cell, start directly on the locked cell.

## How a tier is read

| Input | Where it comes from | What it does |
| --- | --- | --- |
| The block | `exile/station_ladders/<family>.json`, each tier's `station` | The highest tier the block can reach |
| Parts | `WorkshopScanner.room` over the ladder's `domain`; kinds from `exile_core:workshop/<domain>/<kind>` tags | A tier whose `parts` don't all touch the station doesn't stand |
| Workroom | `crafting/tier/Workrooms`: the house scanner's enclosed room, families from `exile_core:workroom/<family>` tags | A tier with `"workroom": true` needs it |
| The crafter's act | `progress/Acts.of` | Works no higher than the tier their act allows |
| The crafter's skill | `ExileXp` level in the tier's skill | Grade drops one step per ten levels short, rounded up. The recipe rating scales the chance of an extra item. |

What a tier buys:

- **Ring or places.** A grid bench works to its tier's ring: cells inlaid past it lie idle until the tier stands
  again, and a cell past it can't be inlaid yet. A tray holds one stack per place along the back edge; a recipe of more
  kinds needs more places.
- **Patterns.** A recipe's pattern size (its ring, as in #700) sets the lowest tier that takes it: ring 3 at tier 1,
  ring 4 at tier 2, ring 5 at tier 3, ring 6 at tier 4 for the joinery.
  Fit each cell with its listed gem beads, extending the surface from an adjacent fitted cell. The
  payment stays with the station. A new builder can fit it, and a visitor can use it without paying again.
- **Grade.** Plain, Fine, Superior, Masterwork (the forge's `ForgeQuality`). Finer work wastes less: a stackable
  result has a 10, 20 or 30% chance of one more. Items that carry a grade (Tinkers parts, dishes) are a follow-up.
- **Strokes (trays).** A set takes one stroke per `units_per_stroke` ingredient units, so a big bill is more work at a
  low tier and one blow at the top.

## The parts tray (for the artisan families)

Built for the artisan families (#2129-#2135); the prep table (#2129) and the Arcana bench (#2130) use it, a 4-wide tray
whose places fill from the back row (up to 16). The joinery benches went back to their grids (Ian, 2026-12-03). It is a station's top, with its places along the far edge and the work in front. As first
written for the benches:

- **Lay out:** use a place while holding an item to set one down; sneak-use sets the whole stack. An empty hand takes
  the stack back. The recipe-card rack still stands up from the bench's side; picking a card lays the bill out from
  your inventory, the bench's shelf and the storage in reach, alike ingredients sharing a place. The picked card wins
  when one bill could make two things (two planks: sticks or a pressure plate).
- **Read:** the tray matches a recipe as a bill of materials. Every unit must come from a place whose item it takes,
  and every laid place must be used, so nothing stray lies on the tray. The result floats over the work as before.
- **Work:** use the bench's side (its front edge) to strike. Chips fly with each stroke, and a gauge glance shows how
  far the set is. The last stroke makes it; sneaking on the last stroke works the whole batch.
- **Upgrade in place:** a recipe whose result is the next tier's station and which takes this station as an
  ingredient (the engineering bench takes a workbench) is made on it. The bench stands in for itself, and the craft
  turns it into the next tier where it stands, with its tray, shelf and facing kept.
- **Townsfolk** work the tray as they worked the grid (docs/station-work.md): they lay a unit at a time on its place,
  then stroke until the set is done. An upgrade in place is left to a player.

Code: `crafting/TrayWork` (tray only), `crafting/TierWork` (a tier’s grade and extra output, grid or tray),
`CraftingStumpBlockEntity` (`StationKind.tray`, `tierRing`), `RecipeRack.layout(recipe, stump)`, `StumpWork`; rules in
`libs/exile-rules` `rules/station/` (`StationTier`, `StationLadder`, `Bill`, `Workroom`), tested by `StationLadderTest`;
the joinery's grid tiers by `crafting/BenchTierGameTest`.

## The ladders

The Act column describes progression. Each trade number is a grade reference. A novice can work at every tier.

### Joinery: benches, tiered grids (built, [#2136](https://github.com/cybersicilian/exilecraft/issues/2136))

Skill: Construction, then Engineering. Workroom: the **joinery** (`exile_core:workroom/joinery`). Domain `joinery`.
General crafting, so a grid (Ian, 2026-12-03): the tier sets the ring the bench works to, and its cells are still
inlaid with gem beads (#723). The tray's art and the grand table striking its own
strokes fell away with the tray. The climb is taught by the `joinery` process (`exile_processes/hand.json`): the
bench's how-to card shows its four steps, and the Ledger's Processes page lists them; the slate panel names what the
next tier lacks. The ledger row is `mechanic:station_tiers` (gear.csv). Still to see in a client: a ring that goes idle
and wakes again, and the room scan (`BenchTierGameTest` written, not run).

| Tier | Station | Act | Practice Rating | Grid it works to | Grade | Parts | Interaction |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Workbench | 0 | Construction 0 | 3x3 | Plain | none, anywhere | The grid on its top, the card rack at its side |
| 2 | Workbench in its joinery | 2 | Construction 20 | 4x4 | Fine | a carpenter's table touching it, the workroom | The same block: build the room, set Chipped's carpenter's table at its side (the vanilla grindstone is cut, #2415) |
| 3 | Engineering bench | 5 | Engineering 45 | 5x5 | Superior | the workroom | Made by its recipe from the workbench |
| 4 | Grand assembly table (formed, [#2301](https://github.com/cybersicilian/exilecraft/issues/2301)) | 7 | Engineering 70 | 6x6 | Masterwork | Formed in the workroom | Place a Hydraulic Press on Alloyed steel and a Robotic Arm on the Heavy Engineering Block. Leave the space over the table clear. Form with any hammer. Supply FE to the press or the fitted frame’s receiver. The 100,000 FE buffer spends 500 FE per standard recipe or 2,000 FE per Tier 4 recipe, with no idle drain. Use either head empty-handed to run a batch. The unformed table works manually at Tier 3. |

Materials follow the station recipes that exist: wood and cordage (workbench), Create's sturdy sheet, brass and
andesite casings, precision mechanism and electric motor (engineering bench), steel and Oritech's machine core, motor
and processing unit (grand table). Each tier's verb: the saw and mallet, the carpenter's table's true cut, the engineering
bench's fixtures, the press and arm that strike a whole bill at once.

### Kitchen: prep table to the full kitchen ([#2129](https://github.com/cybersicilian/exilecraft/issues/2129))

Skill: Cooking. Workroom: the **kitchen**. Domain `kitchen`. The prep table is a parts tray (built: `exile/station_ladders/kitchen.json`;
`StationKind.PREP_TABLE`), every tier the same block, the room around it the machine. Parts are the tags
`exile_core:workshop/kitchen/<kind>` (`fire`, `cooks_table`, `oven`, `cold`, `smoker`), which point at the Cook's
Table's own `exile_core:kitchen/<kind>` tags. A dish made on it, by a set or by a hand tool, is stamped no finer than
the tier the cook works it at: grade 1 at tier 1, 2 at tier 2, 3 at tier 3, no cap in the full kitchen
(`StationTiers.Standing.gradeCap`). Tier 1 holds six places, not four, so every Act 0 grid dish (the stuffed cod has
six kinds) stays at tier 1. Tested by `crafting/PrepTableGameTest`.

| Tier | Station | Act | Practice Rating | Places | Grade | Parts | Interaction |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Prep table | 0 | Cooking 0 | 6 | Plain | none | Tray; the hand tools (rolling pin, mortar, knife) work a place as they work a cell now |
| 2 | Prep table in its kitchen | 1 | Cooking 15 | 9 | Fine | a fire or stove touching it, the workroom | The same block |
| 3 | Cook's Table kitchen | 2 | Cooking 35 | 12 | Superior | the Cook's Table and a fire, the workroom | The room is the machine (existing workshop rule) |
| 4 | The full kitchen | 4 | Cooking 60 | 16 | Masterwork | an oven, a cold store (#84) and a smoker (the smoking station, #2409), the workroom | The grade cap of a dish made on it lifts |

### Arcana: the bench to the observatory ([#2130](https://github.com/cybersicilian/exilecraft/issues/2130))

Skill: Arcana. Workroom: the **study**. Domain `arcana` (the study, #1185). The Arcana bench is a parts tray (built:
`exile/station_ladders/arcana.json`; `StationKind.ARCANA_BENCH`), every tier the same block: the scribe's desk is a
part by tag (`exile_core:workshop/arcana/desk`), not a new block, and the observatory's ritual circle is Ars' ritual
brazier (`exile_core:workshop/arcana/ritual`). Tier 4 also wants the open sky over the bench (#2904): the part kind
`open_sky` (`StationTiers.OPEN_SKY`) stands when the block above the bench has full sky light, so a glass roof or a
skylight counts and a stone or wooden one doesn't. The observatory's workings that need the night or a moon phase are
`exile/sky_workings/*.json` (`crafting/SkyWorkings`): by day, or under the wrong moon, the bench refuses them with the
time mark before a stroke is spent, and a worker waits. Marked so far (agent defaults): the archmage book upgrade at
night; the end crystal under a full or gibbous moon (phases 0, 1, 7). Tested by `crafting/ObservatoryGameTest`. The
observatory itself is formed (#2303, `exile/multiblocks/observatory.json`). At the Engineering Bench, flank
a Silver Gear with two Bronze Rods, then set Lead Glass above and an Arcane Core below. Place this Orrery Mount
between Resonance Stone on the left and an Arcane Pedestal on the right. Place a Daylight Detector over the
stone and a Scry Crystal over the mount. Strike the mount to form the observatory. The bench beside it
requires the formed structure for tier 4. An empty hand on the orrery reads the moon's phase; on the telescope it says whether the
night workings can come off now, a time mark by day and a missing mark under a shut sky (`crafting/Observatory`,
`crafting/ObservatoryFormGameTest`; written, not compiled; formed model from `tools/multiblocks/formed_models.py`, not seen in a client). Not read
yet: a wand's deck laid along the tray (#1518). Tested by `crafting/ArcanaStudyGameTest`. It is also where enchanting happens (#2416): use the bench with lapis and it opens Apothic Enchanting's screen, reading the bookshelves around the bench as a table would. The vanilla and Apothic enchanting tables are cut.

| Tier | Station | Act | Practice Rating | Places | Grade | Parts | Interaction |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Arcana bench | 1 | Arcana 0 | 4 | Plain | none | Tray; a wand laid along it takes cards in slot order (#1518) |
| 2 | Bench in its study | 3 | Arcana 15 | 6 | Fine | a lectern and candles, the workroom | The same block |
| 3 | Bench at a scribe's desk | 5 | Arcana 45 | 9 | Superior | an inscription table, scroll forge or scribe's table (by tag), the workroom | The same block |
| 4 | Observatory (multiblock) | 7 | Arcana 70 | 12 | Masterwork | the formed observatory against the bench (#2303), a ritual brazier (the ritual circle), the open sky over the bench (glass counts), the workroom | Workings at night or under a moon phase (`exile/sky_workings`) |

### Ritual Cairn (Act 1)

On the inlaid stump, set red dye between two copper ingots above an amethyst shard surrounded on the sides
and below by five stone bricks. The altar trains Arcana. Use its side to see recipe cards. Each of the six
copper wells holds a stack. Work the side again to draw a crimson ring around the result, three ingredients
per heartbeat. The last beat gives the item. An empty hand takes an offering back.

For the Tolling Ring, lay four copper ingots in one well, a brass ingot in another and an amethyst shard
in a third. Two beats make the Cracked Tuning Fork. Use iron in place of brass in packs without Create.
The altar also works boss trophies such as the Cold Crucible and Gearwork Heart. The Sounding Charge still
needs a five-wide engineering grid, and Create's pressed, mixed and mechanical summons keep their machinery.

<a id="heartblood-circle"></a>

#### Forming the cairn

Touch the front basin for a live plan. Build the cairn one block below the altar. The gilt diamonds mark
the blocks already in place. The center block sits directly beneath the altar.

| Left | Center | Right |
| --- | --- | --- |
| Copper grate | Stone bricks | Copper grate |
| Stone bricks | Chiseled stone bricks | Stone bricks |
| Copper grate | Stone bricks | Copper grate |

Put an **empty flower pot over each copper grate**, then strike a base block with a forming hammer.
The four pots become chalices when the cairn forms. An older nine-block cairn must be
dismantled and re-formed with the pots. Breaking a base block leaves the altar and its wells in place
but empties the chalices. The side still works boss recipes on the free-standing altar.

**Supercharging.** Fit one Nether Star to the front basin or a formed base stone. The unbound star casts
four gold strands from the horns that join into one beam under open sky. Indoors the rites work just as well. An old Beacon fits in place of
the star. Dismantle the base to reclaim the star.

Each completed course gains carved edging and a corner stone above each socket. Count the gilt strokes
on the middle seal to read the layer. Filled cups lift red sparks. As you channel, they spiral inward
toward the basin. A turning crown marks a fitted star even under a roof.

**Star rites.** Open the book at the basin and choose the Nether Star tab. Arrange the six wells, fill the
chalices, hold the sacrifice in your offhand and channel at the basin. A fitted star stays put. Each successful
rite spends its own blood, sacrifice and Resonance. The reusable well items stay in place.

| Layer | Aura | Far / near | Blood | Offhand sacrifice | Resonance |
| --- | --- | --- | --- | --- | --- |
| 1 | Haste | zFz / CAC | 1 | — | 18 over 3s |
| 1 | Speed | FsF / LCL | 1 | — | 18 over 3s |
| 2 | Jump Boost | FaF / FAF | 2 | 1 × arcane essence | 26 over 4s |
| 2 | Resistance | CFC / TdT | 2 | 1 × brass ingot | 30 over 4.5s |
| 3 | Strength | xFx / GAG | 3 | 2 × cinder flour | 40 over 5.5s |
| 4 | Regeneration | pFp / GjG | 4 | 3 × mana powder | 52 over 7s |

Forks of light jump from the horns to the casting seal or the beam. Each rite traces its own sign over the basin and in the open book during channeling.
The beam previews the rite as you channel. Cancel to restore the previous light. The moving sign
above the basin remains visible indoors. Haste turns an amber gear. Speed sends two cyan comets
around the star. Jump Boost raises lime arrows. Resistance forms a violet shield. Strength strikes
in red bursts. Regeneration beats in rose hearts, with a thinner rose beam circling any active primary.

A new primary rite replaces the previous primary on release. Regeneration binds separately and can run
alongside any primary. The aura refreshes every five seconds for players and allied units within 20, 30, 40, 50 or 60 blocks
at layers I through V. Layer V raises the primary to level II. Breaking a course pauses any rite that needs it.
Repairing the course restores it. Auras fade within nine seconds of leaving. Look at the base to see the effect and range.

For the Gaia Guardian, keep a flat, clear arena around the charged altar. Place a Gaia Pylon at each
of the four corners four blocks east or west and four north or south, one block above altar height.
Use a Terrasteel Ingot on the altar to summon the Guardian, or a Gaia Spirit Ingot for the harder fight.

**Blood.** Use rotten flesh or a spider eye on the central basin, or kill a hostile on the dais while
standing within reach. Each fills one empty chalice. The four chalices only store blood. Use a glass
bottle on a full chalice to draw a Blood Vessel. Use the vessel on an empty chalice to recover the
bottle. A channel locks withdrawals. Empty the chalices before dismantling the base.

**Rites.** Use the basin with an empty hand. Select a seal to inspect its pattern. Looking from
the basin, set one focus per well in the far row and then the near row. Gilt marks show matches.
C is copper ingot, A amethyst shard, F feather, S snowball, K kelp, D dandelion, B blaze powder,
I ink sac and G gold ingot, N bone, W wheat, T iron ingot and L lapis lazuli. The school must be open even when the layer is complete.

The additional letters refer to these reusable materials. Use the item pictured in the book.
The wells keep their contents. Channeling costs Resonance, and a completed rite spends blood and the listed offhand sacrifice.

| Mod | Well key and material |
| --- | --- |
| Ars Nouveau | `g` air essence, `j` water essence, `m` magebloom fiber, `n` source gem, `s` sourceberry, `x` fire essence |
| Botania | `o` mana pearl, `p` pink mystical petal, `u` blue mystical petal, `v` manasteel ingot, `w` white mystical petal, `y` yellow mystical petal |
| Iron’s Spells ’n Spellbooks | `a` arcane cloth, `d` divine pearl, `e` arcane essence, `f` frozen bone, `i` permafrost shard, `l` lightning bottle |
| Create | `U` brass nugget, `c` cinder flour, `q` rose quartz, `r` polished rose quartz, `t` brass ingot, `z` zinc ingot |
| Exile Core | `b` congealed blood, `h` raw hide, `k` rock salt |

| Tier | Rite | School | Far / near | Blood | Offhand sacrifice | Resonance |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Storm Sight | lightning | CAC / FAF | 1 | — | 16 over 3s |
| 1 | Featherfall | evocation | FAF / CAC | 1 | — | 12 over 2.5s |
| 1 | Windstep | evocation | FaF / ACA | 1 | — | 14 over 2.5s |
| 1 | Moon Hound | evocation | NFN / AhA | 1 | — | 20 over 4s |
| 1 | Sunbreak | lightning | yFy / CUC | 1 | — | 20 over 4s |
| 2 | Rime Bind | ice | fAf / FCF | 2 | 1 × permafrost shard | 24 over 4s |
| 2 | Tide Lung | nature | KFK / AkA | 2 | 1 × raw cod slice | 24 over 3.5s |
| 2 | Bloom | holy | pFp / ACA | 2 | 1 × sourceberry | 28 over 4.5s |
| 2 | Rain Song | nature | uFu / WCW | 2 | 1 × rock salt | 28 over 5s |
| 2 | Soul Stitch | holy | NeN / FIF | 2 | 1 × amethyst shard | 32 over 5s |
| 3 | Cinder Skin | fire | cFc / CAC | 3 | 2 × fire essence | 36 over 5s |
| 3 | Night Veil | evocation | IFI / mCm | 3 | 2 × common ink | 38 over 5s |
| 3 | Heart Ward | blood | GFG / CrC | 4 | 2 × congealed blood | 44 over 6s |
| 3 | Iron Oath | evocation | TFT / vNv | 4 | 2 × mana powder | 48 over 6s |
| 3 | Tempest | lightning | ClC / FAF | 4 | 2 × arcane essence | 46 over 6s |
| 3 | Battle | blood | TbT / BFB | 3 | 2 × cinder flour | 48 over 6s |
| 3 | Peace | holy | wFw / WAW | 3 | 2 × sourceberry | 48 over 6s |
| 4 | Frost Thorn | ice | iFi / TAT | 4 | 3 × frozen bone | 48 over 7s |
| 4 | Gale Nail | evocation | FgF / TAT | 4 | 3 × magebloom fiber | 48 over 7s |
| 4 | Bell Brand | lightning | GtG / FLF | 4 | 3 × brass ingot | 52 over 7s |
| 4 | Owl Eye | nature | IFI / NnN | 4 | 3 × sourceberry | 46 over 7s |
| 4 | Deep Pick | evocation | TqT / CFC | 4 | 3 × zinc ingot | 50 over 7s |
| 5 | Forked Sky | lightning | LtL / nFn | 4 | 4 × air essence | 64 over 8s |
| 5 | Red Briar | blood | NxN / GFG | 4 | 4 × congealed blood | 68 over 8s |
| 5 | Hollow Bell | eldritch | IoI / FTF | 4 | 4 × echo shard | 60 over 8s |
| 5 | Rally | holy | GTG / wFw | 4 | 4 × divine pearl | 64 over 8s |
| 5 | White Ash | holy | wcw / dFd | 4 | 4 × mana powder | 56 over 8s |

Touch the basin with an **amethyst shard** to sound the pattern without opening the book.
The shard stays in your hand. Touch again to cancel. Use the book for Soul Stitch so you can
hold the gear you want to bind. Stay nearby while channeling. You can close the panel to watch the release. A successful rite spends
the listed blood and offhand sacrifice and awards a school mark. No rite takes a focus. If you cancel,
lose the pattern, offering or tier, or find no new targets, the draw returns up to your normal cap.
Storm Sight reveals nearby foes and Rime Bind slows them. Windstep accelerates movement, Featherfall
slows descent, Tide Lung gives water breathing, Bloom regenerates health, Cinder Skin resists fire,
Night Veil grants invisibility and Heart Ward adds four temporary hearts. Owl Eye grants four
minutes of night vision and Deep Pick gives three minutes of Haste. Hollow Bell weakens hostiles
within 24 blocks for 45 seconds. Rally gives players and allies within 16 blocks 90 seconds of Resistance.
White Ash lifts poison, wither, weakness and blindness in that same circle.
Allies include enlisted and commandable units, bound servants, tamed companions, player-built iron
golems and mobs on a present player's team. Units attacking a player receive no aid.

**Summoning.** Moon Hound calls a wolf for 90/120/150/180/210 seconds. Iron Oath calls a golem for
120 seconds. Leave clear ground two to four blocks from the center. The companion follows and
fights alongside you, then dissipates without loot. One call per caster until its term expires.

**Soul Stitch.** Slay a hostile on the dais. The cairn remembers one soul for five minutes, even
with full chalices. Only the slayer can bind or replace it. Bosses and servants leave no soul.
Hold one unbound, damageable item in your main hand and an amethyst shard in your offhand.
Channel the rite without switching gear. Each subsequent kill of that species mends 12 durability
on one bound item held in either hand, main hand first. The binding remains on the item.

**Weather.** Outside under open Overworld sky in a biome with precipitation, use Sunbreak to
clear weather, Rain Song to bring rain or snow, or Tempest to call thunder. Weather cycling
must be enabled. The book shows whether the change is local or Overworld-wide. A shared one-minute
cooldown keeps competing rites from reversing each other. Unchanged weather costs nothing.

#### Battle and Peace

Channel either rite at layer III or higher to affect natural monster spawns within 48 blocks.
Without a star, each stack lasts ten minutes of world time. A fourth cast renews the oldest of that kind.

**With a Nether Star**, the Cairn sustains up to three stacks indefinitely alongside its primary aura
and Regeneration. Fit the star before casting or while the rites are active to bind their current balance.
Each cast costs the usual offerings once. Cast the opposite rite to remove one stack. At zero the field
ends. A damaged course pauses the field until repaired. Inspect the basin for the count and ✦ mark.

Battle sends crimson blades crashing together in a shower of sparks. Peace opens a jade lotus that
releases floating seeds. With another aura active, the field's beam orbits the central beam.
Overlapping Cairns add their stacks.
Battle and Peace cancel one for one at each position, with up to three remaining stacks taking effect.

| Stacks | Battle attempts per eligible chunk | Peace chance to pass |
|---|---|---|
| 1 | Up to 4 | 1 in 4 |
| 2 | Up to 8 | 1 in 8 |
| 3 | Up to 12 | 1 in 12 |

Battle retries misses until one pack succeeds. Population limits, darkness and player distance still apply.
Peace leaves existing monsters in place. Spawners, summons, eggs, animals and world generation are unaffected.

#### Blood pipes and the Confluence

Connect an input pipe to any formed chalice. All four share 1,000 mB. Each 250 mB completes one
cup. Partial measures stay in the Cairn and count toward the next cup. A glass bottle draws only a
complete cup. Pipes accept Essentia Vitae, blood in the common blood tag and Liquid Resonance,
the fluid the blood altar supplies to pipes. The jewel in the stem pulses as the bowl fills. Four red inlays light up when the chalice is full. Empty the cups before
dismantling the base, which also discards any partial measure.

**Confluence.** At the height of the basin, place a blood altar (Ara Vitae), Resonance pool
or Resonance jar 6–12 blocks directly north, south, east or west of the center. Fill every gap
from the edge of the 3 × 3 dais to that station with red stained glass, beginning two blocks
from the center. Motes along the glass mark a complete arm. Build other arms on different sides.
Each different kind of station cuts channel time by 10%, up to 30%. Each station remains usable
and keeps its contents. Connect a pipe separately for automatic filling. Removing an arm that
a rite depends on interrupts the channel.

**Power generation.** On a five-layer Cairn, fit a Nether Star and connect a blood altar as above.
At the middle of an exposed outer edge of layer V, build up from the ledge with a purpur pillar,
a Resonance Coil and an End rod. Connect a cable to the coil. With all four cups full and no
channel running, the coil takes one spare cup when it has room. The other three stay available.
One cup supplies 250 mB, worth 12,500 FE at the base rate of 100 FE/t. The coil retains its
builder's Arcana bonus. Lift the End rod to stop new transfers. The coil finishes its stored fuel.

#### Layers and ledges

Center each solid square one block beneath the last. Leave each rim exposed. The Layers page
counts every course. Each complete layer lights another pair of ivory marks along the channels. Touch a base stone with an **amethyst shard** to see the nearest four
missing stones and the fittings on that side. No further hammer strike is needed.

| Layer | Footprint | Fill | Four corners | New use |
| --- | --- | --- | --- | --- |
| I | 3×3 | Chiseled center and four stone bricks | Copper grates | Wells and chalices |
| II | 5×5 | 21 polished deepslate | Gold blocks | Storm rod |
| III | 7×7 | 45 blackstone | Obsidian | Blood tap |
| IV | 9×9 | 77 deepslate tiles | Amethyst blocks | Frost, wind and marking bolts |
| V | 11×11 | 117 polished blackstone bricks | Crying obsidian | Chain lightning, healing and group rites |

A missing stone leaves only the continuous layers above it in use. Restore it to wake deeper
layers. Look at a base stone for the blood dial. Crouch while looking for the shot count and
tap timer. Both fittings rest while someone channels.

#### Guarding a gate

Stand a **lightning rod** at the middle of any exposed edge of II, two blocks out from the
center. Leave the space above the basin clear. Sparks run from the tip to the basin, then to a
visible foe. The rod favors raiders, fires once a second and deals six magic damage. Its reach is
12 blocks at II, then 14, 16 and 18. A cup pays for four successful hits. Misses and quiet nights
cost nothing. Remove the rod to save blood for a rite. Extra rods give no extra shots.

A rod rite spends four cups up front for **16 enchanted hits**. Finish one before starting
another. Taking the rod down or losing the required layer pauses the remaining charges.

| Rite | What the strike does |
| --- | --- |
| Frost Thorn | Slows the target for five seconds. |
| Gale Nail | Throws the target away from the basin. |
| Bell Brand | Seeks fliers first and outlines the target for 12 seconds. |
| Forked Sky | Arcs to a second visible foe within six blocks for four magic damage. |
| Red Briar | Restores one heart to the nearest wounded player or ally within eight blocks. |

#### Drawing from a captive

At the middle of any exposed edge of III, three blocks out, set a **bone block** and
stand **iron bars** on top. Bring a hostile in a boat or ordinary minecart within five blocks
of the bars and keep a clear line to the top. A crimson trail follows the draw into a chalice.
Each draw trades one heart for one cup and leaves at least one heart. Both the tap and the
donor rest for 30 seconds. Full chalices stop the draw. Remove either fitting to stop it by hand.

The rod spares passengers and leashed mobs. The tap skips active raiders. Neither takes players,
livestock, tame companions, servants or bosses. A captive gives blood only. Soul Stitch still
requires a player kill on the dais.

Edit the pattern, power, costs, sacrifices and layer materials in
`exile/multiblocks/heartblood_circle.json`. The server resolves each well and sacrifice before sending the book.
An item ID is required as written. For an object with `item` and `fallback`, the fallback applies
only if the main item is missing from the registry. It cannot substitute for a missing stack.
Regenerate the book textures with `python3 tools/gui/cairn_folio.py`.
The server logic lives in `crafting/HeartbloodCircle`, `HeartbloodLayout`, `CairnWatch` and `RitualRules`.
Regenerate the hearth tiles with `python3 tools/multiblocks/heartblood.py` and the body with
`python3 tools/multiblocks/formed_models.py`.

### Smithy: anvil to trip hammer ([#2132](https://github.com/cybersicilian/exilecraft/issues/2132), with #1186)

The vanilla anvils and smithing table are retired (#2410, Ian's cards 2026-12-06): the forge's anvil is the **Anvil**, Tinkers' anvil named for its metal (Ian's card 2026-12-06, [#2558](https://github.com/cybersicilian/exilecraft/issues/2558)): three blocks of one forging metal over seared stone, from Act 1 (iron). It works any metal no harder than its own, so an iron or bronze Anvil is forging tier 1 and a steel or harder one tier 2 (`forge/AnvilMetal`, `anvils.json` `tier_from_metal`); it is also an assembly bench and keeps Tinkers' broad-tool menu. The pack's Iron and Steel Anvils and the Scorched Anvil are cut into it; repair and renaming are Tinkers' own at its tables, which cost no XP (a loot name tag is written on a sign instead: write the name, then sneak-use the tag on it, `world/NameTagWriting`, #2481); trims are Tinkers modifiers at the Tinker Station.

Skill: Smithing. Workroom: the **smithy**, a room of its own (Ian's card, #1186). No grid: the forge's anvil, grindstone, vise and assembly bench are worked
by hand already (Exile Tinkers). The ladder sets what each tier adds.

| Tier | Station | Act | Practice Rating | Places | Grade | Parts | Interaction |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Stone anvil at a fire, or an iron or bronze Anvil | 1 | Smithing 0 | n/a | Plain | a fire | Strike the workpiece (forge/) |
| 2 | A steel (or harder) Anvil in its smithy | 3 | Smithing 25 | n/a | Fine | bellows at the forge, the workroom | The same strikes, a finer cap |
| 3 | With a quench trough | 5 | Smithing 50 | n/a | Superior | a quench trough | Quench as a step; the grade cap rises |
| 4 | Trip-hammer forge (multiblock) | 7 | Smithing 75 | n/a | Masterwork | a Create trip hammer, a blast-furnace feed | Rotation strikes for you |

The ladder is `exile/station_ladders/smithy.json` (#2396): tiers 1-3 on the Anvil (`tconstruct:tinkers_anvil`, #2558), which reaches tier 2 and up only when its metal is steel-grade (the forge caps it by its metal; the forge's stone anvils are a tag of plain stone), tier 4 formed beside it, tier 3 with a quench trough beside it (`exile_core:workshop/smithy/quench`, a water cauldron for now), tier 4 with the trip-hammer forge formed beside it. A ladder tier written `"formed": "<multiblock>"` stands when that machine is formed touching the station (`StationTiers.formedBeside`, part kind `formed:<id>`); unformed, the station falls back a tier.

The forge reads the ladder (#2132, Exile Tinkers `forge/SmithyTier`): a part comes off the Anvil no finer than the grade
of the tier the smith works it at (Plain, Fine, Superior, Masterwork; no higher than their act allows) and the anvil's
own cap. An Anvil softer than steel stays at tier 1 in any room, and the smithy panel reads it so. The stone anvils and
the old Iron and Steel Anvil blocks are off the ladder and keep only their own cap. Not read yet: bellows at tier 2
(no bellows block is tagged). Tested by `forge/SmithyTierGameTest`.

### Lab: Chemist's bench ([#2133](https://github.com/cybersicilian/exilecraft/issues/2133))

Skill: Chemistry. Workroom: the **lab**. Already appliance-based (docs/workshops.md); the tiers give the room a grade
and the appliances an order of arrival.

| Tier | Station | Act | Practice Rating | Grade | Parts |
| --- | --- | --- | --- | --- | --- |
| 1 | Chemist's bench | 0 | Chemistry 0 | Plain | none (its first recipes ask for a leaching tub or roasting hearth) |
| 2 | Bench in its lab | 2 | Chemistry 20 | Fine | a retort and a cupel hearth, the workroom |
| 3 | Electric lab | 3 | Chemistry 45 | Superior | those and an electrolysis cell (the Act 3 cell, [#2294](https://github.com/cybersicilian/exilecraft/issues/2294)), the workroom |
| 4 | The full lab (multiblock) | 6 | Chemistry 70 | Masterwork | those and a fume hood or chimney (`workshop/vent`) to draw off the cell's chlorine and the retort's fumes, the workroom |

Built: `exile/station_ladders/lab.json` (#2133), every tier the same Chemist's bench, the room around it the machine.
A batch a player works is graded by the tier they work it at, one grade lower per 10 Chemistry levels short, and that
grade is its chance of one more product (`workshop/Batch.grade`): Fine 10%, Superior 20%, Masterwork 30%, on top of
Chemistry's recovery bonus. A townsperson's batch takes no share, as before. The cell arrives with the Act 3 wire, so
it is tier 3's part (#2294), and the vent, which tier 3 asked for before, is the full lab's: ChemLib has no glassware
block to stand in for it. Tested by `workshop/LabTierGameTest`.

### Apothecary: Alchemy bench ([#2134](https://github.com/cybersicilian/exilecraft/issues/2134))

Skill: Alchemy. Workroom: the **apothecary**. Already a room (#1184), hub the Alchemy bench. No still (#762, #1082).

| Tier | Station | Act | Practice Rating | Grade (potency cap) | Parts |
| --- | --- | --- | --- | --- | --- |
| 1 | Alchemy bench and a cauldron | 0 | Alchemy 0 | Plain (II) | none (a cauldron to brew in) |
| 2 | Bench in its apothecary | 1 | Alchemy 15 | Fine (III) | a drying rack and shelves, the workroom |
| 3 | With a brazier | 3 | Alchemy 40 | Superior (IV) | those and the iron Cauldron and a fire, the workroom |
| 4 | The great cauldron | 6 | Alchemy 65 | Masterwork (V) | a drying rack and shelves, and the formed great cauldron against the bench (#2302), the workroom |

Built: `exile/station_ladders/apothecary.json` (#2134), every tier the same Alchemy bench, the room around it the
machine. Parts are the tags `exile_core:workshop/apothecary/<kind>` (`rack`, `storage`, `metal_cauldron`, `fire`, the
last the cauldron's own heat sources). The great cauldron is formed (#2302, `exile/multiblocks/great_cauldron.json`): an
iron Cauldron walled in brick over a brick firebox round a campfire, under an iron-bar gantry with a chain ladle. The
vat and the hearth are kept, so the brew map and the heat are the cauldron's own; formed, the vat bottles three times
the vials (`alchemy/GreatCauldron`, `properties.great_cauldron.batch`), an item on the firebox goes to the hearth and an
empty hand on the ladle ladles the vat. Three loose iron Cauldrons no longer make tier 4. Its formed model (gantry, rocking ladle, firebox glow) is written by `tools/multiblocks/formed_models.py`, not seen in a client. Tested by
`alchemy/GreatCauldronGameTest` (written, not compiled). The tier caps the potency a cauldron bottles
(`alchemy/ApothecaryTier`): the grade the brewer works the bench at (one lower per 10 Alchemy levels short, no higher
than their act allows) is the highest grade, Plain II, Fine III, Superior IV, Masterwork V. A cauldron with no bench in
its room bottles as tier 1. The basin's machine brews (#1082) are not capped. Tested by `alchemy/ApothecaryTierGameTest`.

### Textile: loom room ([#2135](https://github.com/cybersicilian/exilecraft/issues/2135))

Skill: Tailoring. Workroom: the **textile room**. Vanilla blocks are subsumed into the modded stations wherever a
modded one does the job (Ian, 2026-12-03: "shit like the Loom from Vanilla should be subsumed into the modded stuff
where possible"). The vanilla loom is cut (#2413): Chipped's loom table is the room's hub, its sides weave banners in
the loom's own menu (rule 4, `world/TableSides`), and its picks send a courier to dry, dye and shelve hides
(`workshop/TextileHub`, #2676).

| Tier | Station | Act | Practice Rating | Grade | Parts |
| --- | --- | --- | --- | --- | --- |
| 1 | The loom table (Chipped's; weaves the banners) | 0 | Tailoring 0 | Plain | none |
| 2 | Loom table in its room | 2 | Tailoring 20 | Fine | a dye vat, the workroom |
| 3 | With a sewing kit and a drying rack | 4 | Tailoring 45 | Superior | those, the workroom |
| 4 | Power loom | 6 | Tailoring 70 | Masterwork | those and the formed power loom against the loom table (#2300), the workroom |

Built: `exile/station_ladders/textile.json` (#2135), every tier the same loom table, the room around it the machine.
A pick a player sends from the loom is graded by the tier they work it at (one grade lower per 10 Tailoring levels
short), and that grade is its chance of one more product on the shelf (`workshop/TextileRoom.spare`): Fine 10%,
Superior 20%, Masterwork 30%. The power loom (#2300) is a formed multiblock, `exile/multiblocks/power_loom.json`: a
warp beam and a cloth beam either side of a casing frame under fence heddles, on a kept Create shaft. Yarn loads on
the warp and is woven at 16 RPM or more (`properties.power_loom.weaves`: four string to a white wool, four straw to a
canvas, three plant fibres to a woven panel), landing on the cloth beam (`workshop/PowerLoom`). A loose shaft no longer counts. Not built: a spinning wheel
of its own (a new block, with art), and the loom's model (it is drawn as its own blocks). Tested by
`workshop/TextileTierGameTest` and `workshop/PowerLoomGameTest` (written, not compiled).

**The sewing table** (#1809, `exile_core:sewing_table`, `StationKind.SEWING_TABLE`) is the room's tray station, as
the prep table is the kitchen's: cloth, hide and thread lie a stack per place and a side use stitches them. It owns
every crafting recipe whose result is in `#exile_core:sewn`, the ledger rows made at `exile:loom` (cushions, curtains,
awnings, carpets, banners, backpacks, tents, the paraglider), written by `tools/progression/sewn_tag.py`; beds and
plain wool stay on the stump so the first night needs no textile room. It pays Tailoring by ingredient. Its ladder is
`exile/station_ladders/sewing.json`, by what joins it through the room's tags, with no workroom of its own (it counts
as the loom room's bench, beside Let's Do's sewing kit):

| Tier | Station | Act | Practice Rating | Places | Grade cap | Needs |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Sewing table | 0 | Tailoring 0 | 4 | Plain | none |
| 2 | With the loom table | 2 | Tailoring 20 | 6 | Fine | the loom table |
| 3 | With a vat and a wheel | 4 | Tailoring 45 | 9 | Superior | those, a dye vat, a spinning wheel |
| 4 | The full room | 6 | Tailoring 70 | 12 | Masterwork | those and a drying rack |

Tested by `crafting/SewingTableGameTest` (written, not compiled). Its faces are placeholders (wool top on spruce); its
own block art is owed.

### Not in a ladder

- **Kilns and furnaces.** The pit kiln, built kiln and blast furnace already climb by heat (`heat/Heat`) and are
  multiblocks; they are firing, not crafting, and keep their own ladder.
- **Menus kept by rule 4.** Tinkers' stations and Chipped's benches keep their menus (README rule 4; Ian's card,
  2026-12-03).
- **Vanilla blocks go into modded ones.** Where a modded station does a vanilla block's job, the vanilla block's work
  moves there and the block is hidden (Ian, 2026-12-03); the loom first (#2135), the rest swept by
  [#2153](https://github.com/cybersicilian/exilecraft/issues/2153). A vanilla block stays only where nothing modded
  does its job, as the carpenter's table at the joinery's tier 2 does today.

## Workrooms

Every process has its own room. A room is dedicated when it is enclosed (the house scanner's rule: walls, floor, roof,
doors) and none of its stations belong to another family. Tags under `exile_core:workroom/` name each family's blocks:

| Family | Room | Blocks (tag) |
| --- | --- | --- |
| joinery | Joinery | the three benches, Chipped's carpenter's table |
| kitchen | Kitchen | the prep table, the Cook's Table |
| lab | Lab | the Chemist's bench |
| apothecary | Apothecary | the Alchemy bench, cauldrons |
| arcana | Study | the Arcana bench |
| smithy | Smithy | the Anvil (any metal), the gunsmith's vise, the assembly bench |
| textile | Textile room | the loom, Chipped's loom table, the sewing table |

Every ladder reads its workroom, so a joinery shared with a kitchen counts as not dedicated.

## Steps a player or an NPC drives

Ian, 2026-12-03: an NPC working an artisanal process acts out its steps for a player watching, and watching pays XP by
the artisan's skill. Every station's process is therefore step data run by one code path, never input hard-wired to a
player. The format is Exile Core's `work/` contract: `Workable.Station` (`next`, `offer`, `stroke`, `take`, `skill()`,
`strokeTicks()`) yields a `Step` (Load, Stroke, Wait, Take, Blocked), and `StationWork.step` runs it from a supply into an
output. A player's clicks and a `Worker.mob` run the same steps, and each non-player stroke pays watchers
(`work/Watchers`, docs/station-work.md § Watching teaches).

The tray already fits it: a worker lays the bill place by place (`StumpWork`'s Load), and each of its strokes is one tray
stroke (`TrayWork.workerStroke`), with the tier's strokes per craft. The joinery's grid is worked the same way, a cell
at a time and one stroke a craft. Each family's process (#2129-#2135) adds
its own steps the same way: a step names its target part, its action (strike, pour, turn, stir, fire), its duration, its
tool and its cue. A tier upgrade may add a step or shorten one.

**Steps are plain data (Ian, 2026-12-03).** The NPC economy runs at full fidelity in SpacetimeDB whether anyone is near
or not: each NPC's task and step is simulated there in Rust, and a loaded chunk only shows that state
(docs/spacetime.md). So a family's process lives in a data file that both the Java game and the Rust simulation read,
and its meaning holds no Java-only logic. Each step gives:

| Field | Meaning |
| --- | --- |
| `action` | strike, pour, turn, stir, fire, ... (a closed list both sides know) |
| `part` | the station part or place it targets |
| `ticks` | its duration |
| `tool` | the item or tag held, or none |
| `inputs` / `outputs` | the items or tags, with counts, that the step consumes and makes |
| `cue` | the sound and particle the client plays (Java only draws it; the simulation ignores it) |

A tier may add a step, drop one or shorten its `ticks`, and the ladder JSON (`exile/station_ladders`) is already plain
data. The Java side runs the steps through the `work/` contract above. The npc-economy session reads the same files on
the Spacetime side and agrees the schema there (#2155). The joinery grid's craft is one stroke and needs no step file.

### The step file (agreed with npc-economy, #2155, 2026-12-04)

`data/<ns>/exile/station_steps/<family>/<process>.json`, one process per file. The game parses it, and pushes it with
each town to Spacetime (Maincloud can't read the jar), where the Rust rules crate (`econ::steps`) deserializes the same
schema. The npc-economy lane writes both readers: Rust `econ::steps`, and Java in Exile Core `work/`.

```json
{ "family": "smithy", "skill": "exile_core:smithing", "station": "#exile_core:workroom/smithy", "tier": 1,
  "product": { "item": "exile_commons:horseshoe", "count": 4 },
  "steps": [
    { "id": "heat", "action": "fire",   "part": "forge", "ticks": 100, "inputs": [ { "item": "minecraft:iron_ingot", "count": 1 } ] },
    { "id": "draw", "action": "strike", "part": "anvil", "ticks": 12, "repeat": 8, "tool": "#c:tools/hammer",
      "cue": { "sound": "minecraft:block.anvil.use", "particle": "minecraft:crit" } },
    { "id": "take", "action": "take",   "part": "anvil", "ticks": 20, "outputs": [ { "item": "exile_commons:horseshoe", "count": 4 } ] } ],
  "tiers": { "3": { "ticks": { "heat": 60 }, "drop": [], "add": [ { "id": "true", "action": "grind", "part": "grindstone", "ticks": 30, "after": "draw" } ] } } }
```

- **Top level:**
  - `family`.
  - `skill`: the simulation picks a process for a trade by it.
  - `station`: a block or tag.
  - `tier`: the lowest tier of the family's ladder that runs the process.
  - `product`: what the process makes.
- **`action`** is a closed list:
  - `load` becomes `Step.Load`.
  - `take` becomes `Step.Take`.
  - `fire` and `wait` become `Step.Wait`: the station works by itself, with fixed ticks.
  - The hand verbs become `Step.Stroke`, whose ticks are at skill level 1, paced by the worker's level (`StationPace`) and mood, the same on both sides. The hand verbs are `strike`, `pour`, `turn`, `stir`, `cut`, `knead`, `grind`, `quench`, `weave` and `inscribe`.
- **`repeat`** (default 1): one entry for "strike ×12".
- **Inventory changes happen only at steps:**
  - `inputs` and `outputs` are `[{"item" or "tag", "count"}]` on the step that consumes or makes them.
  - `tool` is an item, a tag or null.
  - Item ids become commodities through the game's `CommodityRegistry`.
- **Tier deltas** live in the step file, keyed by tier: changed `ticks` by step id, `drop`ped ids, and `add`ed steps placed `after` an id.
- **Grade and Spare Output** use the station ladder (`exile/station_ladders`). A shortfall reduces grade by one
  step for each ten levels or part thereof. When the recipe has a rating, training toward it improves the
  chance of an extra stackable item. The base yield stays intact.
- **No branching.** Several stations are `part`s of one workroom.

## Content rules held

- **Verbs, not numbers (rule 2).** Each tier adds a verb, a part or a room: the joinery, the grindstone, the engineering
  bench, the press and arm. A wider ring and grade alone would be a stat tier, so no tier is only those.
- **Production and Practice (Rule 12).** The room, fittings and act determine the working tier.
  The operator’s level affects grade and spare output. A new operator can use every fitted cell the station supports.
- **Consistency (rule 3).** One ladder per family, every wood's stump and every bench on the same grid rule, every
  artisan station on the same tray and step rule.
- **Material roles (rule 11).** Tiers use the materials the stations' recipes already name, each in its role.
- **Early game.** Tier 1 needs nothing new. The workbench is Act 0, made on the stump, and the stump is untouched (#2251).

## Ian's calls

On the card of 2026-12-03 (`docs/progression/DESIGN-CALLS.md` § "Crafting stations: tiers, trays and workrooms"): the
stump keeps its grid; the workroom counts from tier 2; Chipped's tables and Tinkers' stations keep their menus; the
smithy is a room of its own. Then: vanilla blocks such as the loom are subsumed into the modded stations where
possible. Then: "the crafting grid can still be used, it's just for these artisinal processes, I want something else",
so the joinery benches are tiered grids and the tray waits for the artisan families.
