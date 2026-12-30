# Townsfolk jobs: job sheets and the town's job book

> **Buildings by outline (2026-12-18):** a trade needs its building; draw an outline from the Command Post and the town commissions one, with a bill of materials and craftsfolk who make its goods. See [commissions.md](commissions.md).

Ian, 2026-12-18: "In addition to the specialists, let's flesh out the NPC jobs, which should also be manageable from
the town center, but informs what resources they gather, what jobs they do, etc."

This covers the ordinary trades (farmer, fisher, smith and the rest). Specialists (Wayfinder, Peddler and so on) are
their own system: [townsfolk-roster.md](townsfolk-roster.md). "Town center" is read as the Command Post's town page
(key O), where the town's goods, rooms and stations are already managed.

**State: compiled and GameTested 2026-12-18.** `StaffingTest` (8 tests) passes under Gradle; `JobsGameTest` passes in
`:exile-command:runGameTestServer`: a fisher by open water lands a catch, a gardener picks a ripe bush and leaves it, a
hunter takes game past a pair and leaves the pair. Not looked at in a client: the Jobs tab
([#3613](https://github.com/cybersicilian/exilecraft/issues/3613)).

## Choosing a Worker

In **Jobs**, select the number of workers on a trade or press **V** to compare its candidates. The trade’s
skill comes first. Select a column or press **1** through **6** to sort everyone before paging. Use **[** and
**]** for more skills and **,** and **.** for more residents. Arrow keys inspect the levels. Press **Enter** on
a person to reserve or release that post. You can reserve a future workplace while its owner is helping build it.
A hire or absence keeps priority. A town commitment rules out a second paid shift at the hiring hall.

A worker starts with three strengths. A single mark means double practice and a pair means triple. Earned
experience stays with the person through reassignment, birthdays and a change of town. A saved lesson takes
precedence over a starting value. Practice comes from completed work. Walking toward a site or finding an empty
barrel earns nothing. Agility affects speed under load. A work stroke uses the skill of the task in hand,
gaining 2% in rate for each level after the first. Travel, waiting for materials and a full yard still take time.

## From Camp to Permanent Work

[Found a working street](plans/three-scales.md#from-a-charter-to-a-working-street) from a Charter. Before it has a
Workshop, a new town can house up to four founding residents in temporary camp beds. The active crew draws from
available adults during work hours. It rotates between hauling, construction, making goods, timber and stone.
A painted district grants the crew a small reserve target. An active bill can ask for more. A draft cannot.

Use **O → Jobs** to order permanent posts before the rooms exist. A survey can seat a Builder in a completed
Builder’s Shed. A Field and a Farmhouse give a Farmer a place to work. A shift in the crew does not itself confer
a profession. Specialists, hires, children and explicit unit orders keep their own routines. The first four
residents can fill four requested posts while the crew is active. Camp shows the resulting gap in the automatic
watch. Recall the crew to return to ordinary labor and guard assignment. Further arrivals need real housing.

## 1. A job is a sheet of tasks

A trade is no longer one daily figure with a name. It is a short list of **tasks**, each a work goal in data
(`mods/exile-command/src/main/resources/data/exile_command/work_goals/<task>.json`), and each task says what it gives
(`"yields": ["fish"]`, commodity ids). One worker loop (`role/work/Hand`) picks among a person's tasks by priority, so
a new task is a JSON file and a lang line (`work_goal.exile_command.<task>`), not code.

| Trade | Task | Gives | Where | Tool | Real work |
|---|---|---|---|---|---|
| farmer | Tending the field | grain | Field district | hoe | yes |
| woodcutter | Felling the woodlot | timber | Woodlot district | axe | yes |
| miner | Digging the pit | ore, stone | Pit district | pickaxe | yes |
| shepherd | Tending the pasture | wool | Pasture district | shears | yes |
| **fisher** | Fishing from the bank | fish | **Fishery district** | fishing rod | yes, new |
| **gardener** | Picking the garden | produce | **Garden district** | shears or a knife | yes, new |
| **mason** | Paving the road; **Quarrying the pit** | stone | Road, Pit districts | shovel, pickaxe | quarrying is new |
| cook | Cooking | meals | kitchen station | | station |
| brewer | Brewing | drink | fermentation station | | station |
| smith, toolsmith, armorer, weaponsmith | Tending the furnace | ingots, tools, armor parts, blade parts | smithing station | | station |
| butcher | Dressing meat | meat | its trade's station | | station (hauler by default) |
| tailor | Weaving cloth | cloth | its trade's station | | station |
| dyer | Mixing dyes | dyes | its trade's station | | station |
| glassblower | Blowing glass | glass | its trade's station | | station |
| salter | Panning salt | salt | its trade's station | | station |
| preserver | Laying down stores | stores | its trade's station | | station |
| collier | Burning charcoal | fuel | its trade's station | | station |
| fletcher | Cutting shafts | arrow parts | its trade's station | | station |
| scribe | Making paper | paper | its trade's station | | station (medic by default) |
| bookbinder | Binding books | books | its trade's station | | station |
| cartographer | Drawing deeds | deeds | its trade's station | | station |
| cleric | Filling flasks | flasks | its trade's station | | station |
| mechanic | Fitting parts | create parts | its trade's station | | station (mender by default) |
| builder | Joining furniture | furniture | its trade's station | | station (mender by default) |
| **hunter** | Hunting game | hides, meat | **Hunting Ground district** | bow or crossbow | yes, new (#3614) |

The fourteen named station tasks do what the general `craft` goal did (work a station of the trade's skill), but under
the trade's own name, so the sheet can show them and the town can stop them. Their goods come from the station's
recipes; a station task with no `yields` shows the trade's product.

A trade is *real* while the town works one of its districts or stations; its daily figure then stops and its goods
reach the stores as items (`role/work/RealWork`, [plans/districts.md](plans/districts.md) § 9). A town with no fishery
keeps the fisher's figure, so nothing starves on the day this lands.

## 2. The new real work

**Fishery** (`DistrictKind.FISHERY`, verb *fish*, trade fisher; `role/work/Fishing`). Paint it over a bank. A fisher
walks to the nearest dry, standable cell beside open water (at least four water cells), waits out a cast (30 s at
level 0, shorter with the trade's level, never under 8 s, plus up to 12 s of chance), and lands one roll of the
fishing loot table's fish into the out crate. Up to three fishers a fishery. It renews, so it is never worked out.
The town stops fishing at 512 fish in store.

**Garden** (`DistrictKind.GARDEN`, verb *pick*, trade gardener; `role/work/Gardening`). The player plants the garden;
the gardener keeps it. A round picks whatever is ripe: a bed crop at full age (resown from its own drop, in season), a
berry bush (set back two ages), a gourd (melon, pumpkin), a stalk (cane, cactus, bamboo, cut above its lowest block).
What counts is in the block tags `exile_command:garden/{bushes,gourds,stalks}`; mod plants join by tag
([#3615](https://github.com/cybersicilian/exilecraft/issues/3615)). Berries, melon slices, pumpkins and apples now
count as the `produce` commodity.

**Hunting ground** (`DistrictKind.HUNTING_GROUND`, verb *hunt*, trade hunter; `role/work/Hunting`, #3614). Paint it
over wild land; it is never fenced. A hunter with a bow or crossbow (`district_tools/hunting_ground`) stalks to within
bowshot of a grown wild animal, draws and looses. A new hunter hits half the time and each level adds a point; a miss
startles the animal. A hit kills it, and the hunter carries what it drops to the ground's out crate. Of each kind of
animal two grown head are always left, and young, tamed, named or leashed animals are never shot. Two hunters a
ground. The hunter's daily figure stops while a ground is worked.

**Quarrying** (`quarry_pit`, mason). A mason with no road to pave digs the town's pit with a pickaxe for stone, at a
lower priority than a miner's digging, so miners get the face first.

Tools are the item tags `exile_command:district_tools/fishery` (fishing rods) and `/garden` (shears, knives). No tool
in the stores shows as the district's lack, like every other kind.

## 3. The town's job book

Each town keeps a **job book** (`libs/exile-rules` `work/job/JobBook`, saved with the town by Commons `town/TownJobs`):

- **Posts**: a number per trade the town keeps filled (0 to 64). 0 leaves the trade to the daily job market.
- **Closed trades**: nobody takes the trade, and its unpinned people go back to the market. Closing clears its posts.
- **Pins**: a named person kept in a trade. The market never moves them.
- **Stopped tasks**: a task nobody in town does until it is resumed. Stopping a trade's station task also stops the
  general `craft` fallback for that trade, so the stop holds.

`Staffing.plan` applies it before the daily market (`Settlement.chooseJobs`), and at once when the book changes
(`Settlement.restaff`):

1. Pinned people take their trade if its work room has a free place.
2. A closed trade lets its unpinned, movable people go.
3. A trade under its posts drafts the jobless first, then the most skilled hand from a trade that has more people than
   its own posts. It never raids a trade at or under its posts, and it needs a free place in the work room.

After that the market runs as before, but people held by a pin or a post stay put and nobody chooses a closed trade.
The rules are pure and tested (`StaffingTest`). The database twin of the job market does not read the book yet
([#3616](https://github.com/cybersicilian/exilecraft/issues/3616)).

## 4. The Jobs tab (Command Post, key O)

The town page has a fourth tab, **Jobs**: one row a trade, most hands first (`client/JobsTab`, `net/JobNetwork`,
`compat/CommonsJobs`).

| Column | Shows | Click |
|---|---|---|
| Trade | name; dim when empty or closed | with townsfolk selected: keep them in this trade (shift-click frees them) |
| Hands | people in the trade, `+n` kept by you | |
| Posts | posts kept filled; amber while unfilled | click one more, right-click one fewer, shift-right-click none |
| Open | green open, red closed | click to close or open |
| Tasks | one icon a task; hover for what it gives | click to stop or resume |
| `!` | why the trade cannot work: no district of its kind, or no work room with a free place | |

The header shows how many people have no work. Every change is one click, applies at once and can be clicked back.
Duties (guard, lamplighter) are listed but the town fills them itself.

## 5. Adding a trade's task

1. A work goal JSON with `trades`, a `handler` the loop knows (`station`, `fell`, `sow`, `dig`, `raise`, `pave`,
   `fish`, `pick`, `cart`, `visit`, `lamps`), a `priority`, and `yields`.
2. `work_goal.exile_command.<id>` in the lang file.
3. For a new kind of district: a `DistrictKind`, a planner in `DistrictHand.CRAFTS`, its tool tag, and its lines in
   `DistrictYields.RENEWS`, `TownFixtures.WORKED` and `ShopFronts.WORKED`.
