# Three Scales of Play

A smith is waiting for fuel. A traveler can make the delivery, a town can put hands to work
and protect its next shift, and a ruler can try to restore a road. All three should be able
to see the same shortage clear. A delivery has a price. A reserve has an opportunity cost.
A diplomatic decision can take a season.

This is the implementation guide for [#3828](https://github.com/cybersicilian/exilecraft/issues/3828)
and [#3833](https://github.com/cybersicilian/exilecraft/issues/3833). Run live checks with
matched post-cut mods, rules and simulation provider. The pinned Nightly .9 source at
`79f66405c` predates this work. Keep the installed instance and its saves intact.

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

## City Planning

Use the Command Post in its own enclosed room in town. Its configured minimum elevation
defaults to 12 blocks over the median on the 16-block ring. A rejected post shows its survey.
Inside the overhead view the following controls apply.

| Entry | Interaction | Result |
| --- | --- | --- |
| N · Build | Pick a building. R turns the entrance. Click for one or drag a row. | One to eight footprints separated by two blocks. Release to propose the whole street. Hold Shift on release to reserve drafts. The brush stays ready. |
| O · Works · Drafts | Press P or select ▶ to start one lot. X or × asks to erase a draft. Enter or ✔ confirms. Escape keeps it. | A draft reserves land only. Starting it surveys the site again. Once started, a project can be paused and resumed. |
| N · Site Markers | With the brush down, select a visible project. | Works opens at that site. Expand the bill or find it again with F. |
| N · Copy and Outline | C copies a town building. The outline tool offers a site to Wayworks. | A custom plan or a building chosen for the available space and local work. |
| K · Districts | Drag areas, Shift-drag to erase, or click a route and finish it with Enter. | Zone land and connect the street. A road requires its own order and work. |
| C · Walls | Use outside Build. | Draw wall and defense pieces. |
| O · Works | Up or Down selects, Enter opens a bill, brackets turn pages, I sets Build First, P holds or resumes, B opens Builder in Jobs. | Site urgency affects the next job a free hand seeks. A hold removes that claim from the next bill. |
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

For the next combined run see `StampGameTest`, `TradePostGameTest`, `ManufacturingGameTest`
and `RealmOrdersGameTest`. Follow a single street through the survival test in #3833,
then follow one shortage through #3828. Include two commanders, a reload with drafts and held work,
a history-free world and a season with a recorded ruling. Leave both acceptance issues
open until play evidence covers the visible controls, movement, payment and outcomes.
