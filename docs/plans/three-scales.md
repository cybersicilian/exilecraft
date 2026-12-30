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

1. **Set the Charter.** Use five paper around a book with three planks across the
   bottom. Place the Charter more than 192 blocks from another town center. Leave standing room around it.
   Use it normally for the Town Book. Crouch and use it with an empty main hand to
   open **Camp**. The founder and authorized house officers can plan locally, within
   sight and at most 48 blocks from the Charter.
2. **Choose ground.** Leave a flat, clear, dry 6 × 6 for a public Stockpile. Keep the
   two blocks above its floor clear, including the rope border. In Camp select
   **Woodlot** and mark mature trees and grass. Select **Open Pit** on stone near coal. Keep the
   southeast approach clear. The test settlement used an 11 × 11 first cut.
   Leave walking space between the beds, the tool chest, the yard and the sites.
3. **Place the first order.** Pick **Builder’s Shed** in Camp or press **N** for
   Build. Use **[** and **]** to choose local timber, **R** to turn the door and a
   ground click to place. Drag to repeat a plan up to eight times per row. Hold
   **Shift** on release to draft. A rejected row reserves nothing. In **O → Works**,
   select the first draft and press **P** to start it. **I** sets Build First.
4. **Equip the camp.** Put a working axe and pickaxe in an accessible public chest
   or barrel within eight blocks of the Charter, or in a toolbox on the appropriate
   district. With the pack’s fibre drops, grass in the Woodlot supplies cordage.
   The worker makes sticks from planks and can dig coal from the marked pit for
   lighting. If the site lacks those resources, supply string and coal in the barrel.
   Leave extra trees for fittings and carry replacement tools if yours are worn.
5. **Invite a hand.** Place a spare bed within 12 blocks. Keep your own respawn bed.
   Carry two plain meals together, such as bread. In Camp select **Invite**, check the
   terms and confirm. Each invitation reserves one bed and spends two meals. The first
   opens a Builder post if that trade is open and lacks a post. There are at most four
   founding invitations, limited by existing population. Recalling the crew does not
   refund invitations.
6. **Follow the worker.** Pick a visible resident in Camp to find them. Compare
   people in **Jobs → Skills** and reserve their future trade. On shift the
   hand hauls, fills paid gaps, crafts and gathers. A chalked Out crate lets one worker
   leave goods for another. Without one the cutter or miner can walk the load home.
   Stay near enough to keep the work and town survey loaded. Workers sleep and resume.
7. **Open the workplace.** A complete, enclosed and lit shed surveys as a Joinery
   with Workshop seats. The open Builder post can then fill. Check **O → Rooms** and
   **O → Jobs**. A trade may also need a district, equipment or a working station.
   Invite more hands to share the load. Build a Crew Lodge for permanent housing.

### What the First Buildings Cost

| Plan | Footprint | Structural bill | Other pieces | Result |
| --- | --- | --- | --- | --- |
| Builder’s Shed | 5 × 5 | 49 matching logs, 47 cobblestone | One door, one Workbench, one torch | A Workshop for the first Builder |
| Crew Lodge | 7 × 6 | 72 matching logs, 76 cobblestone | One door, four white beds, one torch | A Bunkroom with four indoor beds |

These are placed pieces. Turning logs into boards, doors and workbenches uses more wood.
Oak and birch start at Act 0. Six more timbers unlock at Act 1. A saved site keeps its
timber. Review a shortage before opening the next street.

### Run a Four-Person Neighborhood

Start with four free camp beds, eight bread, a working pickaxe, two axes, two string,
a stick, coal and a hoe for the field. Plan two oak sheds, a Crew Lodge and a Farmhouse. The Farmhouse
requires its own unlocked plan. Open one post each for Builder, Woodcutter, Miner
and Farmer. Count the Builder post from the first invitation. In the tested street,
supply **four white beds, four glass panes, two hay bales and one oak crate** against
the bills. The four new beds go inside the lodge. Existing outdoor beds stay in use
until residents move indoors.

The four sites together call for 195 logs and 205 cobblestone in their structures.
Plan a larger forest for boards and joinery. In the test the first pit ran out with
40 cobblestone still due. Widening the mark to fresh stone restarted supply. The
crew made the planks, slabs, stairs, doors, torches, workbenches and composter.
All four jobs filled and the residents released the outdoor beds. A Farmer also
needs working ground to produce food. Mark a Field, put seed in season on the
plot and provide a working hoe.

### When Work Stops

| What You See | What to Do |
| --- | --- |
| A draft is quiet | Select it in Works and press P. Clear new obstructions and try again if the survey fails. |
| Supply an axe or pickaxe | Replace worn tools in public storage. A district toolbox must be accessible on site. |
| No matching trees | Mark mature trees of the exact requested species. A different wood cannot pay that line. |
| No usable cut | Extend the pit onto fresh stone or start a second one. Check access and protected land. |
| No public yard | Mark clear ground, clear the obstruction or repair a yard. A barrel alone cannot hold bulk building blocks. |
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
| O · Camp | Select Invite to check the cost, then Confirm to pay. Recall or restart the crew. | See arrivals, temporary duties, tools, remaining shortages and the town watch. |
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

Use Left and Right in Town to switch tabs. In Goods and Trade, press / or Ctrl+F or select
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

For the next combined run see `StampGameTest`, `TradePostGameTest`, `ManufacturingGameTest`
and `RealmOrdersGameTest`. Follow a single street through the survival test in #3833,
then follow one shortage through #3828. Include two commanders, a reload with drafts and held work,
a history-free world and a season with a recorded ruling. Leave both acceptance issues
open until play evidence covers the visible controls, movement, payment and outcomes.
