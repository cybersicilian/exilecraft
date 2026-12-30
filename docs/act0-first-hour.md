# Act 0: the first hour

The path from the cryopod to a bound tool, by hand, with nothing the starting area can't give. Every Tinkers tool and
weapon but the dagger needs a binding, so the first binding has to come from bare hands in any biome: grass fibre.
The first bench and the first handle need a knife, so the bare knapped blade is one (step 4).
Each step's first-steps hint (`exile_core/exile/hints/first_steps.json`, Frontier's `wake.json`) points to the next.
Ledger: `mechanic:exile_tinkers:act0_first_hour` and the binding rows in `docs/progression/ledger/gear.csv`.

| # | Step | Needs | Where it comes from |
|---|---|---|---|
| 1 | Wake, take the barrels | nothing | Wake Hall at (0, 0), Sunken Foundry (Frontier). Barrels by the south door: food, torches, bandages, **2 to 4 flint** |
| 2 | Pull grass, pick up stones and sticks | bare hands | Out the south door into the [Grove of Einhar](grove-of-einhar.md), an old coppice out to 64 blocks (a lore book in the woodward's lodge, two charcoal piles at the colliers' hearth). Past it the Wake ring (0 to 600 blocks) is plains, forests, birch, flower forest and meadow, all grassy. Short and tall grass and ferns drop **plant fibre** 1 in 3. Loose rocks lie everywhere (any one is a hammerstone); fallen sticks lie under forest, taiga and jungle trees |
| 3 | Strike a tree for logs | bare hands | Logs break by hand. Three logs cover everything below |
| 4 | Knap a flint knife | a flint (or hard loose rock: andesite, granite, basalt) and any stone to strike with | Sneak-use the flint on a block, sneak-use again until the knife blade turns above the stone (the part you're making always floats over the work, here, at the carving and on the anvil), strike the chips. **The bare blade is a knife on its own** (`#exile_tinkers:bare_blades`): it cuts the stump, cuts grass for fibre 3 in 4 and whittles. It lasts 96 cuts, then snaps |
| 5 | Strip the top of a log | a knife, a log set down | **There is no crafting grid to start with** (Ian, 2026-12-02; your own opens with Construction's Joinery). Use the knife on the top of any log, not sneaking: the top is stripped and the log becomes that wood's **crafting stump** where it stands, its grid facing you, shedding a **bark strip** (`exile_tinkers` `act0/StumpCut`, `exile_core` `crafting/LogStumps`). Broken, it drops the **crafting stump** with the cells it has. The stump has no recipe |
| 6 | Planks and sticks on the stump | logs | A log makes planks, two planks make four sticks (no fallen sticks in plains: this is where sticks come from) |
| 7 | Twist cordage | 3 plant fibre | Stump, shapeless. Cordage also ropes **stick posts** (use a stick on the ground to plant one, not sneaking) into a **stockpile**: four corners roped into a closed rectangle, one cordage per 4 blocks of rope. It also makes a **basket** for loose items and a **bow drill** for fire |
| 8 | Whittle a handle | the flint knife and a stick | Sneak-use the stick on top of a solid block to lay it (no knife needed yet), then hold use with the knife and sweep the blade over the wood outside the handle's outline, each fibre from its outer end inward. A bone carves the same way. A plain use (not sneaking) plants the stick as a stockpile post instead |
| 9 | Lay out the parts | crafting stump and loose rock | Sneak-use a part on the top of the stump and add the other parts. Cycle the preview with an empty hand. Strike with a loose rock to seat the joint. |
| 10 | First tool: a dagger | a knife blade + the whittled tool handle | Assemble on the stump. **A dagger needs no binding**, and the bare blade whittled its handle, so nothing loops. The dagger is the lasting knife and the first weapon; knap a second blade if you want to keep a bare one |
| 11 | First bound tool: a hand axe | knapped axe head + handle + cordage binding (two cordage) | Second flint from the barrels, or a hard loose rock |
| 12 | Bark strips | a knife on a log's top, bare hands, an axe or any bark-bound tool on a log | Every log stripped sheds one (the first at step 5; an empty hand peels one too, `BarkStrips`); two make a bark binding |
| 13 | Hunt | the dagger | Adult cows, pigs, sheep, goats, horses, llamas and camels drop one or two **rawhide strips**; two make a rawhide binding. Three hides and cordage make a **hide sack**. Animals that dropped leather drop a **raw hide** instead |
| 14 | Drying rack, tanning | a stick, a cordage, two planks; a raw hide and two bark strips | Stump, free 2x2: stick and cordage over two planks of a wood make that wood's **drying rack**. A raw hide with two bark strips is a **barked hide**; hung on the rack it dries to **leather** (about 8 minutes; sun, wind and a fire below speed it, rain on an open rack stops it). A raw hide hung bare dries to three rawhide strips. Meat dries to jerky, herbs for tea |
| 15 | Fire, clay, storage | bow drill (sticks and cordage); clay from riverbanks | Campfire, then clay forming and a pit kiln: **crocks and jars** for food |

## First shelter

A fresh 2×2 stump fits every step. For a door, a bed and a rack, gather 11 sticks (including the one to carve),
2 matching planks, 6 withies, 8 loose plant fibres and 7 cordage. Each cordage takes 3 more fibres or 2 rushes.

- **A Little Joinery.** Sneak-use a stick on solid ground. Sneak-use the untouched carving to cycle to pegs.
  Sweep the knife around the outline. One stick gives four pegs. Set one over cordage for each rope hinge.
- **Frame of Reference.** Lay two sticks above a stick and cordage. Make three wooden frames.
- **Over and Under.** Use grown coppice stools in the grove with an empty hand. Lay a pair of withies on one
  diagonal of the stump and two plant fibres on the other. Weave three panels.
- **Shut the World Out.** Put two rope hinges in the left column and a frame over a panel on the right.
  Hang the wattle door in a two-block opening.
- **Hanging Out.** Place a rack (stick and cordage over two planks). Dry plant fibre twice for straw stuffing.
- **Off the Ground.** Lay two panels over two lots of stuffing. Place the mattress and cordage over two frames.
  Set the straw bed inside, light the room and use the bed to claim **A Home**.

The Wake Lodge, trapper lodges and wayside camps use straw beds. Wattle doors hang at the lodge and rustic huts.
Steadings and hamlets use wattle doors and straw beds. Hubs have wooden doors and wool beds.
You can reuse furniture you carry away. Taking it from an occupied home can count as a crime.
Craft and place your own pieces for the two shelter advancements.

### Fitted joinery

Use a 3×3 stump for these independent recipes. Dry one raw hide on the rack for three rawhide strips,
enough for the latch and both mattress straps. You can leave the first-night furniture in place.

| Row | Plank door | Wool bed |
| --- | --- | --- |
| Top | Rope hinge · plank · wooden peg | Three matching wool |
| Middle | Wooden frame · plank · plank | Rawhide strip · woven panel · rawhide strip |
| Bottom | Rope hinge · plank · rawhide strip | Plank · wooden frame · plank |

Match all four door planks. Framed doors take framed cubes in the same places. A metal door takes
a lever between two copper ingots beside two columns of its metal. Each recipe makes one piece.

### Construction and Joinery

Saw a stick into two wooden pegs, or whittle it into four with a knife. The pegs serve as dowels.
Use two for the stairs and two for a batch of fence sections.
Lay these patterns on a 3×3 stump. A dash marks an empty space. Match the wood within a batch.

| Row | Stairs ×4 | Fence ×4 | Fence Gate ×1 | Trapdoor ×1 |
|---|---|---|---|---|
| Top | – · – · plank | stick · plank · stick | hinge · plank · peg | hinge · plank |
| Middle | – · plank · peg | peg · – · peg | hinge · frame · plank | frame · plank |
| Bottom | plank · peg · frame | stick · plank · stick | – | hinge · – |

Use a hand saw with two matching planks for four slabs. With power, filter the Mechanical Saw for
stairs or slabs. Each plank makes one stair or two slabs. The saw cuts the profile without loose fittings.

For Macaw’s Compact and Loft stairs, feed stripped logs to the saw. The other three
[log stair styles](progression/manufacturing.md#log-stairs-and-composite-fences) mix stripped and
bark-covered logs. Keep both kinds on the Mechanical Crafter and leave out the frame and pegs.

Cut slabs at the side of the Mason Table, or use a chisel on a block. For four stone stairs, put a chisel
with two blocks and two matching slabs. For six wall sections use four blocks, two matching slabs and the
chisel. Cobblestone, mossy cobblestone, cobbled deepslate and blackstone stack dry. For brickwork, add
a clay ball to bind the courses. To change the profile of a stone stair, cut the finished stair at the table.

### Furnishing your first home

Use a fresh 2×2 stump for the left column. Dry plant fibre for stuffing. A bowl from the pit kiln also fits the washstand.
Place each piece to mark its optional Landfall step. The Ledger shows both recipes. Keep your first pieces where they stand.

| At camp | In a fitted room |
| --- | --- |
| **Lashed Stool** · Lay a woven panel and cordage over two sticks. Use with an empty hand to sit. | **Upholstered Chair** · Fit canvas around wool and lash the back to a pegged seat with rawhide. Rest here to recover extra stamina. |
| **Wattle Shutter** · Lay a rope hinge and frame above a panel and peg. Open it for a breeze. Watch the feather on the room panel. | **Glazed Casement** · Pin two panes into a hinged frame and fit a copper latch. Close it to stop the draft while keeping daylight. |
| **Low Trestle Table** · Set two planks above a frame and peg. Put down a tool or meal and take it back with an empty hand. | **Refectory Table** · Brace a plank top with two frames and strap the lower shelf with rawhide. Point at any of four places on top or four below. |
| **Washstand** · Set a bowl and cordage over a frame and peg. Rain fills it. A water bottle gives one wash and a full bucket gives three. Use with an empty hand to remove grime. | **Plumbed Basin** · Fit a copper spout and drain to a raised bowl. It clears Soiled as well. When empty it draws 250 mB per wash from a touching cistern, well or dew cairn. |
| **Straw Mat** · Put a panel and cordage at opposite corners with stuffing between. Stand on it under cover to dry twice as fast. | **Bound Drying Mat** · Stitch canvas around wool and stuffing on the sewing table. Stepping onto it under cover dries you five times as fast as standing away from a fire. |
| **Hanging Fodder Net** · Set two cordage over a panel and peg. Hang it inside a pen and add one wheat. A hungry grazer eats without breeding. | **Feeding Trough** · Peg four slabs to a frame, set a Create chute between iron straps and fill the trough with breeding food. A herd can feed while you work. |
| **Hanging Pantry Basket** · Put a peg and cordage above two panels. Hang against a wall. Each side holds eight food items at most. | **Pantry Cupboard** · Fit hinged fronts to three shelves and bind the base with rawhide. Point at each place to store or take a stack. Nearby crafting can draw on its nine places. |

Look for simple furnishings in trapper lodges and fodder nets in sheepfolds. Settler capitals have fitted dining rooms,
kitchens, stables and glazed windows. You can use the tables and pantry storage where you find them.
Breaking a storage fixture spills its contents without giving you the furniture.

## A late arrival at the Hall

Ask the Caretaker about spares. An icon on the question shows what another player left. Open it with an
empty main hand to take one item in the selected slot. If nobody has left anything, use steps 2–4 above.
To leave something, hold a bare blade or plant fibre in your main hand and choose the matching offer.
The Caretaker keeps one of each. Three fibres make one cordage. Two cordage make a binding.
The Wake Log and personal stores stay yours. A receipt ends the exchange, so open the question again to
make another transfer. A changed offer takes nothing. See #3337 for the shared Survival test.

## The three bindings

All tier 0, no stats (bindings carry none in Tinkers 3.12), each with a trait that does something:

- **Cordage** (`exile_tinkers:cordage`), trait **Retwined**: the binding frays and is twisted back; the tool repairs
  at the Tinker Station with plant fibre (six to a material unit) or cordage. Tinkers' own `material_repair` module,
  as on string's Stringy.
- **Bark** (`exile_tinkers:bark`), traits Tinkers' **Stripping** and our **Kindling**: a bark-bound tool strips
  logs, scrapes copper and takes off wax, whatever its head, so bark brings more bark; once it breaks it burns as
  kindling in any fire (`modifier/Kindling`, #212).
- **Rawhide** (`exile_tinkers:rawhide`), trait **Shrink-tight** (#212): rawhide shrinks tight when wet, so a tool
  used standing in water or out in the rain wears half as fast.

## Unverified

Not yet played (#164). The Wake Hall sits at (0, 0) whatever the biome there; the ring layer makes it a grassy one,
but an ocean, river or beach can still pass through at the centre. The fibre and rawhide drops use Mantle's
`add_entry` loot modifier as Tinkers' own drops do, and the bark strip hook is uncompiled Java.
