# Better food systems: gap list and proposal

Ian, 2026-12-05: "Better food systems." This page checks the whole food loop (getting food, keeping it, cooking,
eating, food in the economy) against what is built, lists where it falls short, and proposes one lean piece for each
gap. Each piece has one verb and an act. The first slice, the **larder**, is built (§ The slice). The rest have
issues (§ Issues). Decisions are in [design-calls-food.md](progression/design-calls-food.md).

Sources read: [kitchen-by-hand.md](kitchen-by-hand.md), [seasons.md](seasons.md),
[irrigation-and-water.md](irrigation-and-water.md), [genomics.md](genomics.md), the survive ladder
(`docs/progression/ladder/survive.json`), the food ledger (`docs/progression/ledger/food.csv`, 2,540 rows), the food
rules (`libs/exile-rules/.../Cuisine.java`, `Stomach.java`, `Spoilage.java`, `FoodConfig.java`), Core's `food/`
package, the Cooking skill file and the open food issues.

## What is already strong

The core is deep, and most of it is built. This proposal does not rebuild any of it.

- **Calories and a stomach** (Eco-style): calories replace hunger; low calories slow you; the stomach's density,
  balance and variety set the XP multiplier (`Stomach.mealsMultiplier`). Variety hearts: half a heart per 8 dish points,
  up to 10 hearts.
- **Four tiers** (raw, campfire, cooked, complex), one food table for every mod's food (`exile/foods/*.json`).
- **Spoilage by batch day**, rooms as storage (hot, warm, cellar, icebox, cold room, sealed) read from the room's
  climate and the local season, crocks and jars, salting x3, rot that composts.
- **Kitchen by hand:** the Prep Table, handwork under the pestle, the pot used without its menu, the Cook's Table
  kitchen, the drying rack paying Cooking XP.
- **Grades and table effects:** the cook's Cooking level grades the dish; complex dishes carry a work verb (steady hands,
  green thumb, taut line, warm belly, sure foot, keen nose); placed feasts serve everyone at the table.
- **Machines:** Create's mixers, spouts and sequenced assembly cook at Act 3.
- **Seasons:** crops grow in their months; migrants and fish follow the local season; winter rooms keep food longer.

## Where it falls short

| # | Part of the loop | Gap | Why it matters |
| --- | --- | --- | --- |
| 1 | Keeping | **No place to cure meat.** Salting is a grid recipe (x3); the larder the kitchen table promised (#706) was never built, and the Cooking skill's Curing Chamber perk had no verb. | Autumn's work in the calendar is Salting. Without a cure, a winter larder is salt and luck, and cured meat (ham, fish) has no skeuomorphic home. |
| 2 | Keeping | **Pickling is a number with no act** (built, #980: the pickling crock stamps `Preservation.PICKLED`, x6). | Vegetables and fruit have no long keep apart from cold. |
| 3 | Getting | **Husbandry gives produce without care** (#316 is designed, not built; the trough-first cut is built, #2357). Livestock milk, lay and shear whether fed or not. | Ian wants husbandry; animals are scenery with drops. |
| 4 | Getting | **Wild food does not follow the season** (built, #2361). Crops do, migrants do, fish do; berry bushes, nut trees and wild greens fruit all year. | Foraging is the Act 0 road to food and should be seasonal like everything else. |
| 5 | Cooking | **Most vessels still open menus:** the pot is by hand (#704), the keg, kettle and barrels are not (#498, #1097). | Rule 4, skeuomorphic first. |
| 6 | Cooking | **Signature Dish and Master Chef** (built, #1822): a written book on the Cook's Table's shelf names the dish, the kitchen panel picks its effect (and a Master Chef's second); `food/kitchen/Signature`, `food/SignatureDish`. | The cook's late perks; the main reason to keep levelling Cooking past 60. |
| 7 | Eating | **Six table effects serve hundreds of dishes** (#2191). | Dishes differ by calories, not by what they let you do. |
| 8 | Eating | **No tastes or cravings** (tastes by species built, #1791); the Seasoning perk has nothing to suit. | Ian: tastes by species (#1791). |
| 9 | Eating | **A lopsided diet is only a smaller XP multiplier.** Nothing on the body shows it. | Ian: keep it so; no body tell. |
| 10 | Late acts | **Food asks nothing new after Act 4.** The survive ladder's Acts 5-10 are cold, hearing, radiation and vacuum; food's only late rows are dishes from new places. | Ian: add a late food problem (#2359). |
| 11 | Economy | **Towns don't keep stores** (#2238), go hungry (#2239) or spoil goods (#2207). | Seam with the towns session; see § Seams. |

Not gaps (checked): hunting (Drop the Meat's carcasses and butchery, seasonal migrants), fishing (Tide, the Angler
issues), cold storage (#84 closed; Act 5 icestone), the Act 9 space ration (#926).

## The proposal

One verb per piece, each in its act. Small additions that plug into systems already built.

| Piece | Verb | Act | Plugs into | Issue |
| --- | --- | --- | --- | --- |
| **Larder** | **cure** | 0 | Salting (`SaltRecipe`), rooms (`RoomClimates`), `Cooking.dishCooked`, the Curing Chamber perk | #706 (built, § The slice) |
| Pickling crock | **pickle** | 1 | Crocks (`PotteryStorageBlock`), vinegar from fermenting, `Preservation.PICKLED` | #980 (built) |
| Feeding trough and produce | **tend** | 0-1 | Animal Feeding Trough (in the pack), #316's genome | #2357 (Ian: trough first), #316 |
| Wild food in season | **forage** | 0 | Serene Seasons' crop tags on wild plants, the local season | #2361 |
| Vessels by hand: keg, kettle, barrel | **stir and serve** | 1-2 | `HandFed`, `Vessels`, `VesselRenderer` | #498, #1097 |
| Signature Dish, Master Chef (built) | **name a dish** | 3+ | `kitchen/Signature`, `SignatureDish`, the kitchen panel | #1822 |
| Twelve table effects by cuisine | (each its own work verb) | 1-4 | `TableEffects`, `refine_foods.py` | #2191 |
| Aged cheese on the larder | **age** | 1 | The larder; Expanded Delight's cheese wheels (built) | #2362 |
| Tastes by species | **savour** | 0 | `FoodState`, `Cuisine`, the species table | #1791 (Ian: by species) |
| ~~Diet tell~~ | | | | Ian: no; the XP multiplier stays the only effect |

### Getting food

- **Tend (husbandry).** A cow gives milk, a hen lays and a sheep grows wool only when it ate at a trough that day.
  Animal Feeding Trough is already in the pack. Shelter and space come later with #316's genome. This is the lean first
  cut of #316: produce follows care.
- **Forage in season.** Wild bushes, nut trees and wild greens carry Serene Seasons' fertility tags, so they fruit in
  their months like crops: greens in spring, berries in summer, nuts and fruit in autumn, almost nothing in winter. Only
  tags and a check script; no new block. A static wild patch (the `wild_*` patches, which never grow) broken out of its
  local season gives its seed or plant, not its food (#2390, `exile_core:wild_in_season`, Core's `WildHarvest`). Every
  farmed crop of the food ledgers carries a season tag too, or sits on the check's explicit seasonless list
  (`tools/progression/check_forage.py`, #2390). Out of season a farmed crop stops (Ian's card, design call 24); a lit grow room or a glass greenhouse
  still grows it.
- Hunting and fishing stay as they are.

### Keeping it

- **Cure (the larder, built).** See § The slice.
- **Pickle (the pickling crock, built, not yet booted).** Vinegar poured into an empty crock makes brine (a bottle
  covers 4 pieces, a crock holds 16 of one kind); produce goes in, the lid goes on when the brine is used up or by
  hand, and 3 sealed days later an empty hand takes the batch out, keeping x6, safe raw (`Pickling`, `food/pickle/`).
  Any room will do: the vinegar keeps it, where the larder needs the cold. Cucumbers come out pickles, eggs pickled
  eggs; onions, cabbage and raw fish stay themselves, marked pickled (`#exile_core:picklable`). Saltpeter's pink cure
  is proposed and lye has no food job (design-calls-food 21-23).
- **Age cheese (built, #2362).** A cheese wheel hangs on a larder hook in a net and gains grades with the Curing
  Chamber perk, as cured cuts do (§ The slice).

### Cooking

- Vessels by hand (#498): the keg, kettle and barrels follow the pot's in-world rule.
- Signature Dish and Master Chef (#1822), built 2026-12-10: a book and quill on the Cook's Table's shelf names the dish (first line, or a signed book's title) and binds to the first recipe its cook makes there; the kitchen panel's Signature effect and Second effect settings choose what it carries. A signature dish is no grade better (the old +1 grade is gone). A Master Chef's other dishes carry their own effect and the signature effect.
- The rest of the kitchen follow-ups are in #1792.

### Eating

- Table effects grow to about twelve, one work verb per cuisine (#2191).
- Tastes come **by species** (Ian's card): each species relishes some foods and can't stomach others, DCSS-style, with
  no random rolls (#1791). The Seasoning perk suits a dish to the diner's species.
- **No diet tell** (Ian's card): a lopsided diet stays a smaller XP multiplier and nothing on the body.

### Late acts

Ian's card: **add a late food problem.** Where there is no sun or clean air, food must be grown under control, one
verb per act, reusing the room scanner (#2359, design pass first):

- Act 6 (the Deep, the Otherside): no sun, so crops grow only in a lit grow room.
- Act 7 (smog, #981): a sealed greenhouse with clean air grows food without mercury and arsenic.
- Acts 8-9: hydroponics on the electric grid; on the Moon a sealed room is a greenhouse (#1075).

Feeding towns and garrisons in bulk and late table effects stay as well.

The grow room's rule and its LIT test are built (#2382); SEALED and FILTERED follow (#2385). The full design and Ian's answers are in [food-late.md](food-late.md): one grow-room rule (LIT, SEALED, FILTERED).
Ian widened LIT to every place or time the sky fails a crop: sunless dimensions, underground, low sun and off seasons.

## Order (strategy ruling, 2026-12-05)

The orchestration session's rulings (docs/plans/strategy.md): build food for **Acts 4-9 first**, since food rows thin
out after Act 3 (Act 6: 34, Act 7: 1, Act 8: 58, Act 9: 1); nothing moves out of Acts 0-3. So late food (#2359) leads.
The larder's formed upper tier is a curing chamber on the multiblocks form step (#2374, after #2298). Foreign cuisines
come with far towns through shops by place (#2281, the towns session): Ribbits' swamp stalls and Fish of Thieves' rare
variants are installed; Youkai's Feasts is a candidate. The multiblocks session's formed food machines (fish weir, grain
silo, milking parlour, abattoir, field gantry, hydroponic bay) read the same rules: the silo keeps food by the storage
rule, the parlour by #2357's fed-today rule, and the hydroponic bay answers #2359's Acts 8-9.

## The slice: the larder (built)

`exile_core:larder`, a wooden curing frame with four bone hooks. Verb: **cure**.

- **Hang.** Use a salted raw cut (meat or fish, salted at the stump as before) on the larder: it hangs on the next
  free hook. An unsalted cut won't hang; the larder's process card says to salt it first.
- **Cure.** Each whole day it hangs in a **cool room** (cellar rate or colder: an earth cellar, a winter shed, an
  icehouse) counts toward the cure. Three cool days cure it. Days in a warm or hot room don't count, and the cut ages
  at that room's rate as in any container. So the season matters: a shed cures in Salting and not in Highsun, and a
  cellar dug into earth cures all year.
- **Take down.** Use the larder with an empty hand to take the most-cured cut. A cured cut is stamped with today's batch
  day and the cook's grade, trains Cooking (as the drying rack does) and carries **Cured**:
  - it keeps **8x** as long as the raw cut (salt alone is 3x), enough to carry Salting's meat through winter in a cellar;
  - it is **safe to eat raw** (no food poisoning: cured ham needs no fire);
  - it counts as a **campfire-tier dish** for variety and the stomach.
- **Curing Chamber (Cooking 5 perk).** A cured cut left hanging keeps curing: each further 7 cool days adds a grade,
  up to two. Ham hung through a winter comes down better than it went up.
- **Aged cheese (#2362).** A cheese wheel (`#exile_core:ageable_cheese`: Expanded Delight's cow and goat wheels,
  Brewin' and Chewin's scarlet wheel) hangs on a hook in a net, a little lower than a cut and still. It is not salted
  and needs no cure, so it is never marked Cured and pays no XP; it only ages. With the perk each 7 cool days from the
  first add a grade to its own, up to two; without it, it comes down as it went up (its batch day settled for the
  rooms it hung in).
- **How far (#2363).** Looking at a larder shows one mark per filled hook on the look-at panel: the cut's icon, then
  its cool days over its next step's (`2/3d` to the cure; with the perk `5/10d` to the next aged grade). With no step
  left it shows the days alone; a cured cut is green. The figures are the server's, so they fit the looker's perk.
  A full larder knocks.
- **Recipe:** a log and wooden frame over two bones (the hooks), at the stump. Placeholder art (spruce posts, chain hooks)
  until the block-art pass.
- It joins the kitchen as `storage`, and the kitchen workroom.

Code: `libs/exile-rules/.../Curing.java` (the rules, unit-tested), `food/larder/` (block, block entity, and
`CuringRack`, the hooks both the larder and the chamber use), `food/client/LarderRenderer`, `FoodStacks` (the cured
shelf and the safe raw food), `FoodClient` (the tooltip line), `compat/jade/CuringJade` (the marks).

### The curing chamber (#2374, written)

The larder's formed upper tier, **Act 2** (the form step's hammer is any hammer, Act 0-1; the chains' iron is Act 2's).
Verb: **cure, at scale.** `exile/multiblocks/curing_chamber.json`: a walled room 5x5 and 4 high (mud or stone bricks,
bricks, cobblestone, packed mud, planks or logs). Set nine chains over the 3×3 floor and leave a doorway
at the front or fit one door. Cover the room with planks or wooden slabs. At the Workbench, place a Larder
between two Cordage with a log below the Larder. Put the resulting **Drying Beam** in the centre of the roof
and strike it with a forming hammer. The working room has a turning cowl and a plate left of the doorway.

- **Point at a chain:** a salted cut or a wheel hangs on it (four to a chain, 36 in all, draft); an empty hand takes
  down its most-cured cut; a full chain knocks. The cuts hang round the chain, drawn as the larder's.
- **Same rule:** every chain is a `CuringRack`, brought up to today about every ten seconds in the room read under the
  first chain, once a day. Cool days cure, the room and season decide, the perk ages.
- **Unformed** (any block broken), every hook's cut drops under its chain, cured or settled as a larder's would.
- The look-at marks show the chain you look at.

Code: `food/larder/CuringChamber` (behaviour, registers itself), `ChamberRacks` (the chains in the machine's data),
`food/client/CuringChamberRenderer` (a `FormedDressings` entry: what a formed machine holds, drawn over its frame),
`CuringChamberGameTest` (forms, cures, unforms). Not yet compiled or GameTested.

## Seams

- **Towns (towns session).** Merchant food, town stores and famine are the towns session's. Seam: a cured cut should
  count as the `stores` good (#2238) when a town buys or makes it, and the `preserver` trade should work at a larder as
  well as the smoker and the drying rack. Noted on #2238; no towns files edited here.
- **Defence and RTS.** If soldiers eat, they eat from stores: the same `stores` good.
- **Processing tiers.** Pickling's vinegar and saltpeter's cure read the chemistry makeup (#974, #980).

## Issues

- #706 (larder, closed by the slice; the smoking station's XP moved to #1792), #980 (pickling and preservatives), #316 (husbandry; the trough first),
  #498 and #1097 (vessels), #1822 (Signature Dish), #2191 (table effects), #1791 (tastes), #1792 (kitchen follow-ups).
- New: #2374 (formed curing chamber), #2357 (trough first), #2359 (late food), #2361 (forage in season), #2390 (its harvest and farmed crops), #2362 (aged cheese), #2363 (larder
  follow-ups).
