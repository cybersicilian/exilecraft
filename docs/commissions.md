# Buildings by outline: commissions, bills and craftsfolk

For the Command Post, citizen construction, priority, supply and holds shared with street plans, see [City Planning](plans/three-scales.md#city-planning).

**Ian, 2026-12-18:** "professions require specific buildings to do; and you can build it yourself OR you can go into a
birds eye view from the command post; place where you want the building and draw a minimally sized outline, Wayworks
will generate what the building is based on what materials are commonly in stock, what skills workers have, etc., and
then give you a bill of materials to supply. Craftsfolk are the ones who can turn raw materials into intermediary
goods or furniture, etc."

This sits on [townsfolk jobs](townsfolk-jobs.md) (who works what) and [town growth](town-growth.md) (how builders
raise a site from the stores). **Nothing here has been compiled or run in the game** beyond the pure rule and the
planner helper (see Checked).

## A trade needs its building

A trade is worked only where the town has its work room with a free place (Commons, `Profession.work_room`, two
workers a room). The Jobs tab already marks a trade that has none; the mark now names the building and how to get it.
There are two ways:

1. **Build it yourself.** Any room that scans as the trade's work room counts, as before.
2. **Outline it from the Command Post.** Below.

| Building | Trades it houses |
| --- | --- |
| Farmhouse | farmer, shepherd, gardener, fisher, hunter |
| Smithy | smith, toolsmith, armorer, weaponsmith |
| Workshop | builder, mason, tailor, fletcher, dyer, glassblower, mechanic, woodcutter, miner, collier |
| Bakehouse | cook, butcher, salter, preserver |
| Schoolhouse | scribe, cartographer, bookbinder |
| Shrine | cleric |
| Inn | brewer |
| Cottage | beds |
| Storehouse | stores |

The table is `Commissions.KINDS` (Exile Command); the ids are Wayworks' own trade ids.

## Outlining

In the post's view open the template tray (**N**). Its last cell (the map) is the outline. Click one ground corner,
then the far corner; the outline never shrinks under 9 by 9 and is refused past 24 a side. **R** moves the door side;
the mode stays on, so the next building is two more clicks. Right-click or Esc stops.

The server (`Commissions.order`) then decides, and nobody picks from a list:

1. **What it is** (`Commission.choose`, pure rule). Each kind that fits the outline is scored: 100 for every person who
   wants a place in one of its trades (a post nobody fills, a worker whose trade has no work room, a jobless adult
   counted toward the trade they are best at), plus the best skill level anyone has in that trade; a home scores 60 a
   bed the town is short; a storehouse 80 when the keepers found the stores full. The top score wins; a town that
   wants nothing gets a cottage.
2. **What it is made of** (`Commission.dress` over `Dressing.families`). The stores' blocks are grouped into material
   families: every wood the game has (planks, logs counted as four, stairs, slabs) and a short list of masonry. The
   commonest family of at least 64 walls it, the commonest wood frames and roofs it, the second wood floors it. With
   nothing in stock the tradition's own dress stands.
3. **Its plan.** Wayworks plans, raises and furnishes one building of that kind at the largest plan size inside the
   outline (9, 11 or 13 wide; 9 or 11 deep), in the town's tradition, with those materials. The pack ships the helper
   (`exile-wilderness/.../resources/wayworks/building_worker.py`) and runs it inside the Wayworks checkout through
   `LiveTowns.building`; planning takes a few seconds beside the game, so the order waits (`Commissions.tick`, two
   minutes at most) and a toast says what was chosen and for whom.
4. **Its site.** The plan is kept as a one-stage blueprint of the town's (`TownTemplates.commission`, saved with the
   world) and stamped centred on the outline. From there it is an ordinary site: builders, scaffolds, the stores pay
   each block, and the trade's station and Work Crates are fitted at a work spot found in the plan (`Fittings`).

On a host without Wayworks' planner the outline falls back to the pack's own template of that kind when one fits
(cottage, smithy, storehouse; the mill for a bakehouse), and is refused with a why-mark and a line otherwise.

## The bill of materials

The town page (**O**) has a fifth tab, **Works**. It opens by itself when an outlined building goes on the ground.
Every work under way is a row with its progress; under it, one line an item: how many the work still needs, how many
the stores hold, and a mark. Green: covered. Gold: short, and the craftsfolk make it. Red: bring it. The bill is paid
by filling the town's stores; the notice board still posts the same lacks as asks.

## Craftsfolk

Mason, smith, toolsmith, armorer, weaponsmith, glassblower, tailor, fletcher, dyer and bookbinder are craftsfolk
(`BuildCrafts.CRAFTSFOLK`; the work goal `make_building_goods`, which the Jobs tab can stop). When a work lacks
something the game's crafting or stonecutting recipes can make from the stores, a craftsperson takes the batch
(`BuildCrafts.claim`, up to eight recipes’ worth, with two intermediate steps for planks, sticks and finally torches), and acts it
out (`role/work/BenchCraft`): they take the stock from the stores, carry it to a station of their own trade, work it
there stroke by stroke, and carry the goods back to the stores. With no free station they work beside the stores at
half the pace. So the keeper supplies logs, stone and sand, and the planks, stairs, doors, panes and chairs are made in
town. These are distinct jobs. In an active [founding camp](plans/three-scales.md#from-a-charter-to-a-working-street),
available hands can rotate through them before the first Workshop opens. An invited Builder can still help supply
a site. The first safe recipe payable from actual stock wins. Both routes use `Commission.craft` and consume real ingredients. A batch of intermediate planks goes back
to physical stock. A completed fitting can cover a construction bill, with paid surplus kept for the next site.
A founder can also give ordinary pieces directly against a shortage in Works. A preview changes no inventory.

## A commissioned building is its trade's work room

Wayworks furnishes a building as a home of its tradition: one great room, read by the pack's room rules as whatever
its commonest furniture says (a smithy as an apothecary, a bakehouse and a workshop as libraries, a farmhouse as a
bedroom). So the town goes by what it commissioned: every room inside a commissioned site counts as the work room of
the trades its kind houses, and a storehouse's as a storehouse, beside whatever its furniture reads as
(`compat/CommonsDeeds`, read by Commons' `TownRooms.deeds` when the town's ground is surveyed). A building raised by
hand is still read by its furniture alone.

The helper also stands what a room rule asks for and the planner leaves out (`FITTINGS` in `building_worker.py`): a
composter and hay in a farmhouse, a roasting hearth in a bakehouse, a shrine altar in a shrine, a bar counter in an
inn, three oak barrels in a storehouse; against a wall of the largest room, off the doors. The composter and the hay
bale are furniture now (`furniture/vanilla.json`), and a farmhouse may keep hay in place of crops (`RoomTypeNeeds`).

## Checked

- Compiled 2026-12-18: the rules, Exile Core, Commons, Wilderness and Command. `CommissionTest` 9 tests and
  `StaffingTest` 8 tests pass under Gradle.
- GameTests (`:exile-command:runGameTestServer`, 2026-12-18): `CommissionGameTest` (the stores dress the building;
  stairs and planks resolve to recipes from the stock; a commissioned plan is kept, saved and loaded; one building a
  trade) and `CommissionRoomsGameTest` (eight planned buildings, fixtures in `structure/commission_test/`, each give
  the town its trades' work room; the inn only where its bar's mod is loaded).
- The helper, run against the Wayworks checkout: the nine kinds in the crown tradition at 11 by 9, a fen inn at 13 by
  11 in brick; an unknown trade and an 8 by 9 outline are refused.
- Not looked at in a client: the outline tool, the Works tab, a craftsperson at the bench.

## Open

- A look in the client: [#3618](https://github.com/cybersicilian/exilecraft/issues/3618).
- A compiled library of buildings for hosts without the planner: [#3620](https://github.com/cybersicilian/exilecraft/issues/3620).
- Planned buildings use plain glass panes; they should use period glass: [#3622](https://github.com/cybersicilian/exilecraft/issues/3622).
