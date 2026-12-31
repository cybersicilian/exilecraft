# Three Scales of Play

A smith is waiting for fuel. A traveler can make the delivery, a town can put hands to work
and protect its next shift, and a ruler can try to restore a road. All three should be able
to see the same shortage clear. A delivery has a price. A reserve has an opportunity cost.
A diplomatic decision can take a season.

This is the implementation guide for [#3828](https://github.com/cybersicilian/exilecraft/issues/3828)
and [#3833](https://github.com/cybersicilian/exilecraft/issues/3833). Run live checks with
matched post-cut mods, rules and simulation provider. The published Nightly .9 source
at `357e5c966f` predates this work. Keep the installed instance and its saves intact.

## First-Person Play

The Charter, Town Hall Ledger and Census Board give town information. A loaded town can
suggest a supply order. Use the tied scroll on an Export Post to read the market or use a
matching stack on it to fill the gap. A bulk sale still uses the tray. The dish holds the
proceeds, and an unsold stack can be taken back.

- `WorkshopDay` runs the roster and the room verbs against either real shelves or a private
  projection. Only real work grants skill progress. Each shift respects the available seats,
  workers, spoilage and input limits. A live station remains a physical job.
- `WorkshopOrders` plans the batches on those same shelves. A missing first piece can signal
  an ingredient without counting every competing bill as demand. A fully booked worker is
  different from an empty post. Keep this aligned with [manufacturing](../progression/manufacturing.md).
- `SupplyOrders` deducts queued units and limits a local order to its remaining bid. Prices
  apply to the next unit. The ordinary Export Post pays when stock moves. Its tray and payment
  dish are public, so never promise an exclusive sale or immediate payment.
- `ChainReadout` separates a household result from a shift estimate, reserve and stock on hand.
  A shipment in transit remains outside the warehouse. Only a recent report can describe it.

## From a Charter to a Working Street

You can lay out a neighborhood before inviting anyone. Leave later lots as drafts and
open just the work you want supplied. A resident follows the work from tree to yard
to building, then takes a permanent job when the town recognizes the room.

### Start With One Citizen

The **Settle** order is for an empty town. Begin with the placed Charter and plans.
The first worker brings no tools, food or bedding. Choose a site with grass, loose
stone or gravel, mature trees, dry rock and a walkable route back to stores. Keep
enough ground loaded for the residents to travel. Full-pack acceptance of this
route remains open on [#3833](https://github.com/cybersicilian/exilecraft/issues/3833).

1. **Place the Charter.** Leave more than 192 blocks from another town center and
   standing room around the block. Ordinary use opens the Town Book. Crouch and
   use it with an empty main hand to open **Camp**. The founder and eligible house
   officers can plan from the Charter. Reach follows the person standing there,
   up to 48 blocks. Raising the camera gives a wider view. The sight line stays
   at the player’s eyes.
2. **Draw districts.** In the ledger press **Z** for **Zones**. Choose an icon and
   drag to mark a Stockpile, Woodlot, Mine and Field. Allow a dry 6 × 6 for a yard,
   including a safe rim. Leave grass in the Woodlot, mark accessible stone near
   coal, and keep a way out of the pit. Multiple patches can serve the same trade.
   Start or end the drag in sight. The brush counts the blocks inside the allowed
   footprint. A diagonal hatch marks excluded ground. Each side stops at 64 blocks.
3. **Plan shelter and work.** Press **N** for **Build**. Give a Camp Lodge first
   claim on supplies. Leave walking space between its door, the yard, a Croft
   beside the Field and two Joiner’s Shops. **R** rotates the entrance. The
   timber icons or **[** and **]** select a species. **M** changes the wall type.
   **Home** returns to the recommendation. It takes local timber and stone into
   account. A saved site keeps the material you chose. A cross on a lot warns
   that the center is out of sight or the row is too long. Move the plan, shorten
   the row or stand elsewhere beside the Charter and reopen the view.
4. **Decide what starts.** Click to place or drag a row. Release with **Shift** to
   reserve drafts. In **Works**, **P** starts the selected draft and **I** marks
   Build First. Commission each lot that should proceed without another order.
5. **Bring the first resident.** In **Camp** choose **Settle** and confirm once.
   A blank Jobs list requests a Builder, Farmer, Woodcutter and Miner. Existing
   orders stay in force. A requested post can wait for a room, person or tools.
6. **Follow a load.** The pioneer looks for a usable public yard, clears light
   cover and can trim small rises. A pile of goods beside the Charter does not
   count as stored stock. Watch the deposit, the public balance and the bill in
   **Works**. A worker may travel through several pickup and assembly steps
   before the next building block appears. A worker on an active public supply
   trip can keep walking beyond the normal recall distance. An unreachable
   pickup waits while the hauler considers another one. If the way to a store
   is blocked, the worker can try another public stop with the same load.
7. **Grow the crew.** The first resident claims a bunk after the lodge survey.
   Each of the next three arrivals needs another free bunk and two public meals.
   Pause arrivals in **Camp** to conserve food. Compare the room survey in
   **Rooms**, the people in **Workers** and the actual appointments in **Jobs**.
   Use **Invite** for the separate bed-and-meals invitation.

### Compare the First Buildings

The table counts placed pieces for each plan in the same species. A door or bed
counts once. Each row includes a paid floor and fittings. The two wall options
trade the supply of mature timber against the cost of digging and hauling stone.

| Plan | Timber Walls | Masonry Walls | Fittings | Survey |
| --- | --- | --- | --- | --- |
| Camp Lodge · 7 × 7 | 59 logs, 86 planks, 29 cobblestone | 4 logs, 41 planks, 28 stairs, 81 cobblestone | 4 white beds, 1 door, 2 torches | Bunkroom |
| Croft · 5 × 7 | 49 logs, 45 planks, 30 cobblestone | 4 logs, 17 planks, 28 stairs, 63 cobblestone | 1 composter, 1 door, 2 torches | Farmhouse |
| Joiner’s Shop · 5 × 5 | 39 logs, 15 planks, 34 cobblestone | 15 planks, 20 stairs, 53 cobblestone | 1 workbench, 1 door, 1 torch | Joinery |

A lodge, a croft and two shops in timber use 186 logs, 161 planks and 127
cobblestone. In masonry they use 8 logs, 88 planks, 96 stairs and 250 cobblestone.
Both need four beds, four doors, six torches, two workbenches and one composter.
Keep wood for the fittings and tools. Under the four-plank cut and the six-plank
batch for four stairs, the structures alone use at least 227 or 66 matching raw
logs respectively when all the boards and stairs must be made from scratch.

### Direct the Work

- **Zones** sets the place. Hover a row to trace its ground. Point at a plot to
  highlight its row. The item shows the use and the geometric mark links the
  matching name and boundary. Adjacent plots each keep a colored edge against
  a dark divider. Dashed borders indicate paused work. Press **Z** in Zones for
  a north-up District Overview. **Z** again restores the previous view. In a
  narrow window use **Restore View** to bring back the table.
- **Keep two Woodlots separate** by drawing their edges side by side. Drag
  through both interiors to join them. Both outlines and table rows light up
  together before release. The first plot reached by the survey keeps its name
  and settings. **Esc** during the drag cancels. **Shift** at the start of a drag
  erases every district and road on the covered ground inside the allowed area.
- **Workers** sets a person’s priorities for hauling, construction, making supplies,
  felling, mining, farming and their trade. Arrows select a cell. Use **1** for
  first, **2** for normal, **3** for last or **0** for off. Hold **Shift** to compare
  levels. A resident can finish the task in hand before changing duties. Watch,
  paid shifts, explicit orders and the workday still matter.
- **Jobs** requests permanent posts. A pin reserves a trade even while the worker
  waits for a seat. A stale pin from another commander calls for a refreshed
  choice. A room survey and a filled job are separate steps.
- **Works** controls the order of projects. Follow an unpaid line to the appropriate
  district, then check which workers have that task enabled. **Camp → Gathering**
  lets the crew search eligible open ground within 80 blocks when a source runs
  out. **Limit** confines the search to the marked areas.
- A worker can borrow a cutter, use it on grass and return it with wear. Spare
  wheat seeds can restore grass on suitable bright turf after the food and sowing
  reserve. An alternative tool binding uses two bark strips. Peeling returns
  stripped wood. Replanting consumes a real seed or sapling. A new tree needs time
  to grow before it can pay another bill.

### When Work Stops

| What You See | What to Do |
| --- | --- |
| A draft is quiet | Select it in Works and press P. Clear new obstructions and try again if the survey fails. |
| No usable axe or pickaxe | Check the supply of cutting stone, handles and bindings. The crew can make replacements. A district toolbox must be accessible on site. |
| No matching trees | Check Search and look for reachable mature trees of the chosen species. Allow time for replanted trees to grow. |
| A load waits | Check both the approach and a public destination with space. A tagged bundle belongs to its town. Another shift can retrieve it while it remains in the world. |
| No usable cut | Check the exit, protected land and the Gathering policy. Search can find exposed rock. A new Mine can order another cut. |
| No public yard | Check the marked area for dry, accessible ground. Watch the pioneer prepare the footprint. A barrel alone cannot hold bulk building blocks. |
| A fitting is missing | Expand the bill. Give ingredients to the stores or select the shortage and choose Give, then Confirm. Escape cancels. |
| Hands are idle | Check time of day, task switches, jobs, alarms and explicit assignments. Start the Work Crew again if recalled. |
| A building stands empty | Check the room survey, posted count, available adults, equipment and district. Complete the roof, light and entrance. |
| The watch is short | Decide which posts matter first. While the founding crew is active, explicit posts can keep the fourth hand off automatic guard duty. |

Use **Recall** to end shared shifts while keeping the residents. **Delegate** lets the
town start future sites on its own. Current sites keep their orders. New player Charters
start with the player choosing sites. Existing towns keep their policy.

## City Planning

The Charter opens the civic tools. For full military orders and trade, use a Command
Post in its own enclosed room in town. Its configured minimum elevation
defaults to 12 blocks over the median on the 16-block ring. A rejected post shows its survey.
Inside the overhead view the following controls apply.

| Entry | Interaction | Result |
| --- | --- | --- |
| Crouch and use the Charter | Leave the main hand empty. Use Up, Down and Enter on the Camp page. | Open Camp directly. Press R to refresh or pick a district, a resident or the next plan. |
| O · Camp | Confirm Settle for an empty town. Pause arrivals, change Gathering, recall or restart the crew. | See arrivals, temporary duties, tools, remaining shortages and the town watch. |
| O · Zones | Use Z for the overview, F to locate, F2 to rename and P to pause. Use + or − for crop, species or depth. | Hover to trace a plot. Change its priority with 0–3. |
| O · Workers | Select tasks with arrows. Use 0–3, or click a cell. Hold Shift to compare levels. | See the resident’s current duty and how the same skill varies across people. |
| N · Build | Pick a building. R turns the entrance. Click for one or drag a row. | One to eight footprints separated by two blocks. Release to propose the whole street. Hold Shift on release to reserve drafts. The brush stays ready. |
| O · Works · Drafts | Press P or select ▶ to start one lot. X or × asks to erase a draft. Enter or ✔ confirms. Escape keeps it. | A draft reserves land only. Starting it surveys the site again. Once started, a project can be paused and resumed. |
| N · Site Markers | With the brush down, select a visible project. | Works opens at that site. Expand the bill or find it again with F. |
| N · Copy and Outline | C copies a town building. The outline tool offers a site to Wayworks. | A custom plan or a building chosen for the available space and local work. |
| K · Districts | Drag areas, Shift-drag to erase, or click a route and finish it with Enter. | Zone land and connect the street. A road requires its own order and work. |
| C · Walls | Use outside Build. | Draw wall and defense pieces. |
| O · Works | Up or Down selects, Enter opens a bill, brackets turn pages, I sets Build First, P holds or resumes, B opens Builder in Jobs. | Site urgency affects the next job a free hand seeks. A hold removes that claim from the next bill. |
| O · Works · Materials | Open the bill with Enter. Select a missing line. Enter reviews a gift and a second press confirms it. | The server recomputes what is missing, what you can give, and your authority. Escape cancels. |
| O · Jobs | Select a trade with the arrows. Use + or − for posts and X to close or reopen a trade. Follow ! or press Enter to plan a missing room or district. | A post makes a job available. A resident still needs the workplace, equipment and time to take it. |
| O · Goods | Select a row for Trade or Next for the constraint. Enter follows Next. | Follow a missing input, job, room or physical station. Escape returns to the good. |
| M · Trade | Use Cover or Enter to protect a shift. Use + or − for 16. Hold Shift for all or clear. | Apply the export floor to every road. Stock still has to arrive by ordinary means. Outside this view M opens the Atlas by default. |

Use Tab and Shift+Tab in Town to switch tabs. In Goods and Trade, press / or Ctrl+F or select
the first column heading to filter. Enter finishes typing. Escape or right-click on the
heading clears the filter. Use Enter again on a row for Next or Cover.

A chartered town takes civic orders from its founder and authorized house officers.
A living local player can still manage an unchartered settlement from the Command Post.

### Construction Rules

- `StreetPlan` computes the same row for preview and placement. `Stamps.street` checks town
  land, the loaded survey rim, the world border, sight to each center, the existing sites and
  the terrain before queuing any lot. The preview can show a site the server later refuses.
- Drafts have a square marker. They reserve no stock, workers or active construction slots.
  Commissioning rechecks the town, land, loaded survey area, sight, plan and foundation.
  A changed site stays a draft. Erasing an untouched draft removes just the reservation.
  The site identifier stays retired so a delayed reply cannot act on a replacement.
- The built-in plans advertise `room:<id>` tags for the kind a survey finds and its parent.
  The town offers only eligible plans. The next action prefers fewer missing materials and
  then the smaller footprint. A suggestion still requires an explicit ground click.
- The Workshop reads as Joinery and supplies workshop seats. The Smithy has an open front
  and a smeltery controller for growth. The Bunkroom has three beds, the Study a Survey Desk
  and the Exchange a real Export Post. Crates and barrels belong to the pack's storage families.
- `BuildQueue` stores the mode, resume mode and revision. Prior saves start at normal priority.
  Every order rechecks the town, site, stage and revision. Bills are estimates against one
  stock tally in queue order. A paused bill cannot reserve the same block twice.
- `BuilderDispatch` matches a plan by position and issue tick. A resident can hear an order
  beyond the local repair radius in their own town. A job at an unloaded destination waits.
  Paid material goes through the existing stores or the construction stock. A worker gives
  up a held step and returns carried stock through the ordinary worker cleanup path.
- Build First calls up to two eligible jobless adults on their work shift. This lets a small
  town raise a first Workshop. A founder, child, specialist, hired or assigned resident keeps
  their routine. Closing Builder disables that call. Danger and explicit unit orders take priority.
- Check loaded work, the local away budget and Annal catch-up separately. No player is
  needed at the desk after placing a plan. Visible walking and block placement require
  loaded ground. Distant progress is a simulation, reconciled when the town loads.

## The Council

Use the top of a Survey Desk while crouching. Sides remain available for map work. Old
Cartography Tables work in existing saves. The Ledger's Realm page explains the route.
Company shows succession. The Atlas shows the known world.

| Section | Reading and Action |
| --- | --- |
| Towns | Compare chartered towns, food, demand met, housing and growth. Review a reserve from the same stock rules as Trade. |
| Roads | Compare access, loss, duty, cash, credit and actual receipts. Inspect an estimate with the border open. Release surplus to all routes, send an eligible gift or request a trade pact. |
| Titles | Check the seat, title, succession, tithe and legal targets. Swear an oath, pursue a claim or press one. |
| Court | Weigh vassal demands, faction strength, a warning, a marriage or a season of peace. Look for the outcome after the turn. |
| Offices | Appoint a steward or chancellor to advise on decisions. Appointment alone grants no power to sign orders. |

Use arrows, Page Up and Page Down. Shift with the page keys scrolls details. R refreshes.
An action opens a review. Finish reading a long decision before signing. A stale decision
requires a fresh review. A signed letter can open only its matching reply. Authority belongs
to the current character and office. At a chartered town the founder and eligible house
officers may change construction or stock. Legacy unchartered towns retain local access.

The local town and road lists can be useful without political history. A live surveyed world,
a running provider and a seat are separate requirements for political orders. A chartered
Overworld town anchors the house on the map. Local Annal supports a standalone company
roster without replacing generated towns with an empty economy. A host may have a different
provider. Never enable or migrate a save to run these tests.

A reserve acts when accepted. A gift spends the reviewed resources. A house order queues for
a season, normally 42 game days. The register distinguishes recorded evidence, a turn without
a matching record and a missed result. Silence never signs or resends an order.

## Verification

Use `python3 -B tools/command/stamp_blueprints.py --check-rooms` to compare the generated
plans, acts, fittings, room types and beds with the written templates. The offline room
classifier is a fast check. In game, inspect the actual completed rooms after a survey.

Start with `CharterDeskGameTest` for the survival entrance, signed commands and a stale
invitation. `FoundingGameTest` covers field work, real crews, one person making the
first fittings, public storage and the four-site neighborhood. `FoundingCargoGameTest`
covers obstruction and recovery, including a serialized load. The calendar case
uses the ordinary town survey and holds the surrounding ground loaded. The other
cases hold working hours open to isolate the construction path.

Keep the distant carry separate from the original near-hall spill. In
`SupplyWalkGameTest` (batch `pioneer_walk`), a sealed parcel of two flints
stays in place. A worker goes 78 blocks to retrieve five marked flints and
returns them to public storage once. Three unmarked flints remain untouched.
Verify the far walk without a nearby observer, then check recall with the
crew stood down. The controlled test supplies the parcels and fixes working
hours. It cannot demonstrate founding from an empty town.

For the combined check, use the same matched Command 15, Rules, Commons, Legends, Core,
Tinkers and pack resources. On a fresh private normal Overworld at seed 35173, record
the eight Alderwick zones and four commissioned lots before Settle. Compare the
overview and the Northwest Woodlot highlight without moving the camera. Check both
the Central Woodlot seam and the North Pit seam. Keep the original captures. After
Settle, let the daylight cycle run with no grants, new orders or terrain corrections.
Check the paid yard and first deposit before crediting work. Follow actual felling,
mining, tool wear, replanting, loads, assembly, construction and four distinct beds,
residents and filled posts. Verify held goods across a reload in the authorized
recovery check. Preserve the original failed save.

The original setup writes district rectangles and sites directly. Repeat it to
compare worker behavior. Verify the player controls on fresh ground separately.
Use the actual Charter and count the accepted cells and signed lots before
Settle. From the original eye at (84.5, 65.62, 564.5), a 48-block radius alone
excludes 29 of the Northeast and 93 of the Northwest Woodlot cells. Sight and
terrain can exclude more. Try a second shop center at (77, 64, 569) if the
original center at (101, 67, 575) stays hidden. This is a surveyed alternative.
Only an accepted order proves placement. Check both touching Woodlots, the Pit
and the join preview. Cancel before release and compare both original plot IDs.
Release over a panel and verify the district book and site count stay unchanged.

In a separate local Commons world on those same binaries, follow one paid ingot
delivery and the factory bond through a later Council release, freight loss, a paid
Toolsmith shift and the original player’s purchase. Keep the same actors and save
through the reconnect. Compare observed balances, pay and stock with the actual
receipts. The price, wage and route can change with conditions.

For related checks see `StampGameTest`, `TradePostGameTest`, `ManufacturingGameTest`
and `RealmOrdersGameTest`. Follow a single street through the survival test in #3833,
then follow one shortage through #3828. Include two commanders, a reload with drafts and held work,
a history-free world and a season with a recorded ruling. Leave both acceptance issues
open until play evidence covers the visible controls, movement, payment and outcomes.
