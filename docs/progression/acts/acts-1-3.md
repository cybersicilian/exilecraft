# Private alpha · 27 December 2026

The original December 1 tables below predate the core route. Each route step accepts any listed way.
Run the generated advancement walk and opening tests after changing prerequisites or locks.

| Act | Objectives before → now | Added multi-part challenges | Route steps | Final credit |
| --- | --- | --- | --- | --- |
| Landfall | 48 → 96 | 8 | 25 | Wheel plus flour or windmill |
| The Tolling Ring | 44 → 88 | 22 | 24 | Ring kill |
| Shards and Steam | 40 → 80 | 10 | 26 | Matriarch kill |
| First Spark | 38 → 76 | 15 | 24 | Mossback kill |

Objectives count non-route Ledger entries once. All new objectives are optional. A check for holdings or placements
does not verify machine topology. Verify actual output in Survival. Use the [spine](../../../tools/stages/spine.json)
for choices and [needs](../../../tools/stages/needs.txt) for machine gates. Each player needs their own prior steps.

* Press before anvil, zinc or iron before the heated mixer. A crank does not require riding. Finish the fork with
  four copper, one brass and one amethyst shard. Strike under open sky at local night.
* Cupel before silver, boiler before steam. A meal or deed and a crossbow or firearm carry forward. Three natural
  Hearts across the world summon the Matriarch. Holding one or sharing her kill grants Heart credit.
* Find the Magnetic Caves before building the alternator. Use resonium dust for drawers and source gems.
  A source jar or novice book and either ocean encounter count toward Mossback. Fit two cogs, a shaft and
  bronze and hold the hand crank on the shrine for 60 ticks.

## Historical design

# Acts 0-3: every pillar moves in every act (2026-12-01)

Ian, 2026-12-01: "let's deepen Acts 0 - 3", then: "Acts shouldn't just be combat, but represent progression in most,
if not all, of the pillars." Each act tab now records a step in every pillar its ladder cells ([ladder.md](../ladder.md))
build, and most of those steps are required, so an act turns on a home, a kitchen, a trade, a brew and a journey as
well as a forge and a fight. Everything uses content already in the pack: no new items, mechanics or hint triggers.
Sources: `tools/advancements/tabs/{landfall,tolling_ring,shards_and_steam,first_spark}.json`; Act 0's own map is
[act-0-landfall.md](act-0-landfall.md).

| Tab | Required | Optional | Was (this morning) |
| --- | --- | --- | --- |
| Landfall (Act 0) | 22 | 19 | 16 / 18 |
| The Tolling Ring (Act 1) | 15 | 16 | 4 / 13 |
| Shards and Steam (Act 2) | 15 | 12 | 5 / 6 |
| First Spark (Act 3) | 15 | 10 | 6 / 5 |

Acts 2 and 3 were raised from 10 and 11 required to 15 the same day ([granular-plan.md](granular-plan.md), #1407), and
Act 1 counts 16 since its press and brass were split (#1406). Acts 4-7 are in [acts-4-7.md](acts-4-7.md), Acts 8-10 in
[acts-8-10.md](acts-8-10.md).

## Pillars by act

**Bold** is required, plain is optional, *(hidden)* shows only once found. The boss is always the last required node.

| Pillar | Act 0 Landfall | Act 1 Tolling Ring | Act 2 Shards and Steam | Act 3 First Spark |
| --- | --- | --- | --- | --- |
| Survive | **first_night, fire, table**, bandage | **stove** | **feast** | **machine_kitchen** |
| Settle | **roof, sown** | **market** | deed | mellarium |
| Build | **roof**, shingles, furnished | concrete, chisel | printer | **facade** |
| Make | **edge, hafted, inlay, clay, copper**, mortar | **press, brass, wire, smeltery, cast iron**, crushing | **grey_metals**, cupel | **computer, magnet** |
| Power | **charcoal, turning**, bellows, windmill | **heat (coal coke), blast**, fireclay, coke_oven, horse_crank | **precision, steam, battery** | **spark, wiring, overhead**, diesel |
| Store | **keep** | **pipes** (tanks) | **arm, ejector**, backpack | **drawers, drawer_controller, vault** |
| Move | **glide**, ride | **cart** | flight | **wheels** |
| Magic | **petals**, hum, chemist | **brew** | **quicksilver, tome, ward_ring** | **novice**, resonance |
| Fight | **edge, bound, hunt**, spear, first_kill | **ring_falls**, first_gun, socket | **crossbow, matriarch**, ancient_guardian, raid | **bronze, monument, mossback**, cannon, cumulonimbus, brood_mother |
| Explore | camp, lore, ruins *(hidden)* | **delve** (a mineshaft or dungeon), meteor, tavern *(hidden)* | **deep_map, heart_of_the_sea, discord_hearts**, cave_biomes, islands, mage_tower *(hidden)* | frozen_sea, jungle_temple, magnetic *(hidden)* |

Act 0's Explore and Act 2-3's Settle stay optional on purpose: the first hour's ranging is the whole act, and an
outpost deed or a mellarium is a long chain (a friendly village with a Scribe; bee genetics) that shouldn't hold an
act. Act 2's Move (subterranodon flight) and Build (the bit printer) are optional for the same reason.

## The rules this pass followed

- **Every pillar the act's ladder builds gets a node in the act tab**, even where a trade tab (Kitchen, Commons,
  Apiary, Spellcraft, Glyphcraft) records the same craft. The act node asks for the act's step (Act 1's stove and
  pot, Act 2's feast, Act 3's machine kitchen); the trade tab keeps the trade's own depth.
- **Required means every player can do it alone.** `market` is any stall trade, in your own town or a friend's;
  nothing required needs the one-per-town charter.
- **Act 0 is one road** (`sequence: true`): `sown` and `petals` sit in the Camp stage before Charcoal, `dry` and
  `glide` became required, and the capstone waits on the paraglider. **Acts 1-3 are free-order strands**: each strand's
  head hangs from the root, and the boss's `after` (or the fork's, in Act 1) lists every required node.
- **Structures are found by `location`** on ids read from the mod jars (2026-12-01): `#bettermineshafts:better_mineshafts`,
  YUNG's four overworld dungeons, the eleven `nova_structures:tavern_*`, fifteen `create_ltab` ruins, Spawn's islands,
  Iron's Spellbooks' towers and forts, `betterjungletemples:jungle_temple`.
- Every item id is a live ledger row at or before the tab's act (`check_ids.py`: 0 problems, 0 act warnings).

## Act 1: The Tolling Ring, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| Hot heat | **heat** (coal coke from a kiln) | blast (the iron), smeltery, cast iron (`coke`) | fireclay, coke_oven, retort, first_gun |
| Rotation | **press** (press, mixer, brass) | wire, pipes | crushing, fan, schematic, survey |
| The road | **cart** | | concrete, horse_crank, chisel, brush |
| Hearth | **stove** (after cast iron) | | |
| Town and cauldron | **market**, **brew** (from the root) | | |
| Below | **delve** | | |
| The boss | **night_bells** (after every strand), **ring_falls** | | |

## Act 2: Shards and Steam, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| Steam | **bellbronze** | precision, steam, arm, ejector, battery | backpack (the Tuned Core) |
| Grey metals | **bellbronze** | grey_metals, quicksilver, tome, ward_ring | cupel, printer |
| The caves | **deep_map** | | cave_biomes, flight |
| The table | **feast** | | deed |
| The sea | **heart_of_the_sea** | | islands |
| The boss | **crossbow**, **discord_hearts**, **matriarch** | | ancient_guardian, raid, graft, gravebell, mage_tower |

## Act 3: First Spark, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| The spark | **spark** | bronze, facade, computer, wiring, overhead (the act's signature challenge, after magnet) | diesel |
| Storage | **drawers** | drawer_controller, vault | |
| Afield | **wheels** | magnet | cannon, magnetic, frozen_sea |
| Kitchen | **machine_kitchen** | | mellarium |
| Glyphs | **novice** | | resonance |
| The sea | **monument** | | jungle_temple |
| The boss | **mossback** | | cumulonimbus, brood_mother |

What the raise to 15 added (2026-12-01, #1407). Act 2: the kinetic battery and the Field tome became required, and
three steps are new: the weighted ejector (Store's second verb), a ward ring (Magic's wards; frost or poison, since the
fire ward moved to Act 4) and the crossbow (Fight's first step that isn't the boss). Act 3: coloured wires, overhead
wire and the item vault became required. The resonance cell's node moved from Act 2 to Act 3 with its ledger row
(`automata.csv`: electrum, a mana pool).

## Not done here

- **Acts 4-10** have their own maps: [acts-4-7.md](acts-4-7.md), [acts-8-10.md](acts-8-10.md).
- **Fight 3's amethyst broadhead** and **Magic 1-2's Starglass and Shardglass foci** (ladder ○/◐) are owed code or
  art; they get nodes once they exist.
- **Act 2's Dissonance** biome and its heart hollows are unbuilt (#3003). The Discord Heart is registered (#3004), so
  the required `discord_hearts` node (hold one heart; the third broken in the world still calls her) stands before
  `matriarch`; until the hollows grow hearts it can't be earned in survival, as `matriarch` couldn't be without her
  egg. It asked for three until 2026-12-16: hearts are finite, so a party's later players could run short (one each
  now, the smaller change than letting her kill count, which would need a node of its own).
- Everything here is compile-checked only; #1372 confirms the new criteria fire at #1251's boot.
- **Mineshafts and LTAB ruins** need no new node (2026-12-08): Act 1's required `delve` keys on
  `#bettermineshafts:better_mineshafts` and Landfall's hidden `ruins` on the fifteen `create_ltab` ruins, every id
  checked against the jars (YUNG's Better Mineshafts 5.1.1 ships the tag; create_ltab 4.1.1 the fifteen structures).
- **Act 1's crushing and concrete** are optional guide nodes. The core route's required `crush` step is Act 2's
  (Ian, 2026-12-16, by card), after `crafter`: crushing wheels take a mechanical crafter (brass casing, an electron
  tube of glass pane, copper wire and iron sheet, #1896; Engineering 10, Act 2's band). Until that day `crush` was an
  Act 1 step ahead of brass, and its step lock held brass's blaze burner and mixer, a loop the guided path could not
  leave ("Fix the brass lock"). Act 1 now has 24 core steps, Act 2 26.

## Made guiding (2026-12-02)

Ian: "Make advancements for Acts 0 - 3 please, and make sure they feel useful and guiding." Every node of the four tabs
says plainly what to do and how, every criterion has a checklist line, and the Wayfinder names required steps before
optional ones ([advancements.md](../advancements.md)). Checking each step against the recipes moved Act 1 into the
order the pack really makes things in:

- **Iron first.** The coke oven is 4 cast iron round industrial iron, so it can't open the strand. `heat` is now coal
  coke roasted in a kiln; the **blast furnace** (bricks round a copper ingot, the only planned way to smelt iron,
  [vanilla-rework.md](../vanilla-rework.md)) is required and gives the first iron ingot; the smeltery, cast iron
  (now required: the stove and the coke oven need it) and the coke oven follow.
- **Fireclay** is optional: nothing in Act 1 uses it. **Crushing** and **concrete** are optional (above).
- **The backpack** moved to Act 2 (its recipe takes the Tuned Core); **treasure_map** is cut (no LTAB map item
  exists: their maps are renamed vanilla explorer maps). **market** and **brew** hang from the root, not the stove.
- **The Tolling Ring dropped no Bellbronze**: a blank `exile_frontier:entities/tolling_ring` table in
  `datapacks/exile-progression` (written for the spellcraft words' modifier) overrode the mod's, so Act 2's first
  required node could not be earned. The blanks for the Ring, the Foundry Keeper, the Slag Regent and the Gale Orrery
  are gone; each boss has its own table, and the modifier hooks it.
- Act 2 and Act 3's bosses (the Splinter Matriarch, the Mossback Engine) and the Splinter Core are not built, so their
  `exists`-keyed nodes drop at load and count as met (#260).

**Read as a player (2026-12-03).** Walking the Wayfinder's path in order (`walk.py`) and reading each step's text
against the pack's recipes found steps that named something without saying where it comes from, or before the path
taught it:

- **Order:** Act 2's Steam Engine (and with it the Arm, Ejector and Kinetic Battery) needs lead, and the Heart of the
  Sea's conduit silver; both now wait on Lead and Silver, so the Wayfinder names that first.
- **How-tos added:** the pickaxe and clay mould for Copper, wool by Kama for the bed, Botania's Mystical Flowers for the
  petals; coal loaded beside a clay piece in the pit kiln for coke, fired bricks to Bricks blocks for the hearth, the
  Blaze Burner (4 iron sheets round a campfire, then a coal block) for brass; the Retort, Arcane Cloth and Arcana Bench
  for Act 2's chemistry and magic; tin's depth, the treated-wood posts, the mana pool's Endoflame and where the Verdigris
  Wilds lie in Act 3. Market Day asks for one trade, not "a lot".
- **The electron tube** took polished rose quartz (Act 4, Engineering 22), which put Act 2's Precision Mechanism
  (deployers), Mechanical Arm and Act 3's Computer out of reach in their act. It now has an Act 2 road, glass pane over
  copper wire over an iron sheet (DESIGN-CALLS § The electron tube has an Act 2 road, #1896).

## Signature challenges (2026-12-05)

Ian: "Each act should have a signature technological challenge", and "Each act in the pacing should require a new
type of challenge as well, not just 'get more resources'." Each act tab names one required node as its signature,
framed as a challenge, and each poses a kind of problem no earlier act posed: Act 0 siting (`turning`), Act 1
combining (`brass`: heat and rotation in one machine), Act 2 balancing (`steam`: two engines on one boiler), Act 3
transmission (`overhead`, now "Power Across the Yard": an alternator's current carried on posts to another building).
The full list, all eleven acts, is [signatures.md](../signatures.md); the calls are in
[design-calls-signatures.md](../design-calls-signatures.md). Two changes here followed:

- **The alternator was held at Act 5** by an `act_audit.py` glob-order bug (graphite read as Act 5), which left First
  Spark with no generator. It is Act 3 again, Engineering 15.
- **Magnets are required.** The alternator's poles are scarlet and azure neodymium from the Magnetic Caves, so
  `magnet` is a required step of the Afield strand and the signature waits on it.

## Research capstones (Space Elevator batches, #3258)

Each act's research tree (`tools/progression/generators/research/research.json`) ends on a large-batch capstone requiring every technology of that act; it unlocks world-wide automation patterns (never skipping a boss, #22 rule 4):

| Act | Capstone | Batch | Kits per unit | Unlocks (world-wide patterns) |
| --- | --- | --- | --- | --- |
| 1 | `exile:act1/brass_works` (Brass Works) | 200 | Brass Kit | `create:schematicannon`, `create:cart_assembler`, `create:crushing_wheel` |
| 2 | `exile:act2/steam_survey` (Steam Survey) | 350 | Shardglass Kit + Brass Kit | `create:steam_engine`, `create:mechanical_crafter`, `create:mechanical_arm`, `create:rotation_speed_controller` |
| 3 | `exile:act3/grid_standard` (Grid Standard) | 500 | Gearwork Kit + Shardglass Kit | `computercraft:computer_normal`, `computercraft:wired_modem`, `immersiveengineering:breaker_switch`, `create:item_vault` |
