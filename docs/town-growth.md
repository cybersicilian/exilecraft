# Town growth: away building, scaffolding, stores and notice boards

> **Buildings by outline (2026-12-18):** a trade needs its building; draw an outline from the Command Post and the town commissions one, with a bill of materials and craftsfolk who make its goods. See [commissions.md](commissions.md).

Ian, 2026-12-11: "we need more variety in villager structures, continuing to lean into Millenaire gameplay and
development of course (structures should develop over time, even if the player isn't around), and continue to add
variety and mechanisms." Then: "shouldn't settlements have physical stockpiles?" and "we probably will want
noticeboards of course too."

Code on main, **not compiled yet** (AGENTS.md: no Gradle by default). Compile, GameTest and look: #3336.
Base system: [docs/handoff/town-systems/lanes/settlements.md](handoff/town-systems/lanes/settlements.md) (Millénaire
layouts, `TownGrowth`, `BuildWork`, menders raise plans from the stores).

## Reading a Settlement

Look for glowing **Town Hall** signs beside the street. The arrow shows the direction as you face the sign.
↑ means straight ahead and ↓ means turn around. The compass bearing and distance in blocks are the same
on both sides. They point straight toward the entrance, so follow the street around buildings. A settlement
without a separate hall uses its central building or charter.

Use the Town Charter or the open book on the Town Hall Ledger. At the Census Board, crouch and use it with
empty hands. The same gesture on **bare cork** at the Notice Board opens the register. A pinned notice still
has its usual action. In the register, select **Residents ▶** to jump to everyone on the town's books, including
children, keepers away at their posts and people you have never met. Select **◀ Resident roll** to return.
The Census Board also shows vacancies on the bed and the boundary on the map.

Open places are admissions from the last room survey. A private bedroom offers one place, a bunkroom one per
available bunk. A spare bed in an occupied family room can serve a child. A town closed to arrivals offers zero.
A resident without housing is marked on the roll. Refresh the book after a survey or dawn to see the new counts.

For a first farmer, build an enclosed bedroom (try a 4 × 4 interior with three blocks of headroom, a door, a lamp
and a bed) and place a composter near the hall if the town has no farmer. Each dawn, eligible specialists have
priority, then missing core trades with a worksite. Other arrivals require average mood of at least 40 and two
days of food in the market. Keep a place free for each newcomer.

The boundary grows automatically at the daily count. A hamlet holds a radius of 96 blocks. Six residents make a
village (128). Fifteen plus a mill and smithy make a town (160). Thirty plus those facilities, a train station
and a powered workshop make a city (192). The register names missing facilities and a block that qualifies for
each. Keep new doors, facilities and worksites within 96 blocks of the hall, even when the boundary is wider.
The room survey needs the area around the hall loaded.

## Growth while nobody is near (`AwayGrowth`)

Kept cheap: nothing in an unloaded town is touched, and no chunk is loaded for it.

| When | What happens |
|---|---|
| Hall loaded | `seen` is now; once a minute the town's **tally** is what its stores hold (`TownGrowth.stores`) |
| Hall unloaded, each minute | With a work under way (or a building chosen away), the builders are **owed** 48 steps (capped at seven days' worth, Annal's fine window; the stores bound it long before) |
| Hall unloaded, every 5 minutes | With room for a work, `VillageGrowth.evaluate` picks the next building, paid from the tally (its cost comes off the tally). An upgrade starts at once; a new building is remembered (`awayPick`) |
| Hall loads again | The away pick is sited (`Sites.find`) as a loaded pick would be; then the owed steps are set in the world, 96 a pass (once a second): ground cut and filled, then each step in order, **each block taken from the stores**. A block the stores lack stops that work's catch-up; the menders carry on from there as always |

So a player who comes back finds the house standing, or half up in its scaffolding, and the yard lighter by what it
cost. Nothing is raised free, and owed steps nothing can use are kept, not lost.

## Construction you can see (`Scaffolds`)

A work stands in scaffolding: a pole at each outside corner of its footprint, from the ground to a block over the
highest course laid, at most 24 high. Poles are the style's wood (Norman and Inuit spruce, Japanese bamboo, Mayan
jungle, Indian acacia, Seljuk oak, Byzantine dark oak). They go only into air, and only the work's own poles are struck
when it stands.

## Every town's yard and boards (`TownFixtures`)

Laid once, on the first growth pass the hall is loaded with room for them, and kept off by `Sites.cut` so no building
lands on them:

- **A stockpile yard**: 4 by 4 ground, 2 high, 8 to 28 blocks from the hall on flat, dry ground, roped by the town's
  folk with stick posts and rope like a player's (Core `Ropes.ropeYard`; the ropes cost nothing, so cutting them gives
  nothing back). An ordinary stockpile: anyone sees it fill and anyone can take from it.
- **A notice board** (`exile_legends:notice_board`) 3 to 9 blocks from the hall, when Legends is installed: three wide
  and three high on a clear 3 by 3 spot, or one block where there is no such spot.
- **Town Hall signs** on up to four clear approaches, starting near the entrance and spreading out along
  the streets. Towns without roads use open ground around the hall. Old towns gain signs on the same loaded
  growth pass. If space is blocked, the town checks again in a minute.
- **A Census Board** (`exile_legends:census_board`) beside the Town Hall Ledger where possible. A separate
  Town Hall room takes precedence over the settlement centre. In a chartered settlement without a desk, look near
  the charter. Crouch and use the board empty-handed, then select **Residents ▶** to read the full roll.

Existing towns get the same check as new towns when the hall and the nearby chunks load. The check runs every
ten seconds until the town records its board. It adopts an existing board within nine blocks along either axis
and three blocks vertically, or looks for a supported, empty spot with room to stand. If there is no safe spot,
clear some floor near the ledger. A blocked town retries after a minute. No new world or command is needed.
A fixture a player takes away is not put back.

## Books and stores in step (`StoreKeeping`, Commons)

The books (the market's stock, or the economy database while linked) stay the truth of what a town has. Once a minute
in a loaded town:

1. **Goods carried out**: of each good the books hold beyond what the stores show, up to 16 (64 in all) are set down
   in the stores, as the good's first tagged item. A town's wealth stands where a player can see, buy or steal it.
2. **Goods gone struck off**: what left the stores since the last look, beyond what the town's own trade moved
   (`TownStock` notes every take and put), is struck from the books: builders used it, or someone took it.

Last looks are kept in memory, so a restart starts fresh rather than counting a loss. Taking from the yard is not
yet a crime: #3338.

## Building asks on the notice board (`BuildAsks`, Commons; read by Legends' `NoticeBoard`)

What the town's works under way and its next project lack from its stores (`TownGrowth.wanted`, installed by
`CommonsTowns.installBuildAsks`) is pinned on the board, up to four slips of different goods, at most 64 of each at a time.
Blocks builders won't place (dirt paths, farmland, leaves) cost nothing and are never asked for, and patterned blocks
are asked for as the plain block (`PlainGoods`). Using a slip hands over what you carry of it: into the stores, up to what is wanted and what
fits, paid at the market's price out of the town's treasury (never more than it holds).

## More variety

- **Borrowed buildings** (`Blueprints.borrow`): every layout also offers, as EXTRA slots, the buildings its style's
  other layouts raise and it doesn't (never another hall, never one its `never` list refuses), plus plans that came
  over in the conversion and no layout named: the Mayan bakery and ballcourt, the Indian guesthouse and army forge.
  Done in code, so regenerating the converted layouts keeps it.
- **Specialties** (`Specialty`): read once from the ground round the hall: water a quarter or more is a fishing town,
  bare rock or steep ground a quarry town, sand a glass and brick town, woods a timber town, flat grass a farming town,
  else a market town. Growth weighs the specialty's trades as trades the town is short of, so two towns of one layout
  grow apart. Pure rule `Specialty.choose`, unit-tested in `SpecialtyTest`.

## In the simulation layer (Annal, #3353)

Ian (2026-12-11): "make sure the offscreen development happens in the simulation layer". The rules of away growth
live in Annal as a setting-free standard pack, [`annal-std-building`](../libs/annal/crates/annal-std-building/src/lib.rs)
(T4; events `building.planned`, `laid`, `stalled`, `raised`, `stocked`, kinds 2600-2604):

- A place has stores and works. A crew lays `rate` steps a day, each step one good from the stores, or none for a
  cut. A step whose good is short **stalls only its own work**; the crew goes on with the next. A work whose last
  step is laid is **raised**.
- The place chooses its next work from candidates the game gives it: the **most wanted** one whose goods the free
  stores cover (the stores less what open works still owe). The pack knows no buildings or styles; the game's plans
  are numbers to it.
- **Catch-up is exact:** n days at once lay what n single days lay (tested over 200 seeds), so the seven-day switch
  changes how often the record is written, never what gets built.

The pack's vectors are in `annal-std-wasm` (pack 12) and `jvm/Packs.java`, so the in-JVM fallback is held to the
same digest as the native build (#3353 step 1, 2026-12-13; the JVM run itself was not made that day).

**Annal decides, on a server that runs it (2026-12-15, #3353 steps 2-4).** With the save-local adapter
(`-Dexile.annal`, [annal-exile](../libs/annal/crates/annal-exile/README.md)), `AnnalGrowth` sends each dimension's
towns to the adapter's `building` round once a game minute:

- A town **in sight** sends its store tally and its works (key: the site; plan: blueprint, variant and stage; how far
  each has gone; each work's step goods once a session). The book takes them as they are: goods that came in are
  recorded as `stocked`, works the town began are adopted (`planned` with no want).
- A town **out of sight** sends, every five minutes, what it may build next (`VillageGrowth.options`, weighed as the
  live choice weighs them, each with its stage's step goods). Annal lays the steps the time since the last round pays
  for (960 a game day, the old 48 a minute), **server-off time included** from the wall clock on the first round of a
  session, and plans the most wanted candidate the free stores cover. Over a long stretch it plans again each time a
  work is raised; a key (a site, or `+` for a new building) is taken once while the town is away.
- The answer gives each away town's works and the steps laid for each since it was last seen. They become each work's
  `due` (an upgrade Annal began starts its work; a new building becomes the town's pick, sited when its ground loads),
  and `AwayGrowth.catchUp` sets them in the world when the hall loads, paid from the real stores. Ground work (cuts and
  fills) is the site's making ready: it counts against the catch-up pass, not against `due`, as Annal counts a
  stage's blueprint steps.
- The book is a checkpointed document in the save's log beside the economy's; the checkpoint is kept in the
  dimension's `TownBuilds`, so a save restored to an older checkpoint resumes from it.

Without the adapter (hosted or no simulation) the Java books (`owed`, `tally`, `away()`, `choose()`) still run.
Retiring them (#3353 step 5) waits for Annal to be every server's simulation: the in-JVM fallback (decision 11) and
the cutover (#3168).

## Open

- #3336 compile, GameTest and look.
- #3338 taking from a town's yard is theft.
- #3339 peoples and styles: written (below); compile with #3336.
- #3353 away growth runs in Annal on adapter servers (uncompiled Java, not booted); retiring the Java books waits
  for the cutover (#3168).
- #3340 storehouses (a town whose stores are full raises one) and the new rooms as buildings towns raise.

## Peoples and styles (#3339)

`PeopleStyles` pairs each Settler species with the Millénaire styles it builds in (Adami: Norman, then Byzantine and
Seljuk; Ignari: Seljuk, then Indian; Sylvani: Japanese; Merrow: Byzantine; and so on for all 24). Both ways:

- A town that draws its layout in play (a converted village, a hand-founded town) keeps, among the layouts its biome
  suits, to its leading species' first style that has one (`Blueprints.choose(..., styles)`).
- A settlement laid at generation already has its style, so on founding its folk are drawn from the species who build
  in it (3 for a first choice, 1 for a later one; `SettlementFounding` → `CommonsTowns.people`).

The biome still rules: a preference only picks among the styles that suit the ground. Mayan layouts stay Starwatch.
Tested in `PeopleStylesTest`.

## When the stores fill (#3340, first half)

`StoreKeeping` remembers a town whose last look had book goods to carry out and no room for them
(`StoreKeeping.full`), including when only part of a load fit. Then:

- its folk rope up to two more yards, farther out (`TownFixtures.MORE_YARDS`);
- its growth weighs its style's storehouses (`Blueprint.STOREHOUSES`: the Norman guild house, the markets, the Indian
  bazaar, the pack's storehouse stamp) as a trade it is short of (`TownGrowth.needs`), so storage itself drives what
  a town builds next.

Every style has a storehouse in that list, so none needs a new plan for it.

## Mess halls and baths (#3340, second half)

Checked with the room tools (`tools/structures/room_census.py`, `room_fit.py`; Python twins of the game's room
judging, so a look in game is still owed):

| Building | Reads as | How |
|---|---|---|
| Japanese `bath` | Bathhouse | as it was (#3217 fit) |
| Seljuk `hamambath` | Bathhouse, both chambers | as it was (#3217 fit) |
| Norman `largefort` | Mess Hall in a corner tower's base | fitted: roasting hearth, pot, two tables, four benches, two chairs (`room_fits/norman.json`) |
| Seljuk `hamlettownhall` | Mess Hall in the long hall | fitted: hearth, pot, two tables, six chairs (`room_fits/seljuk.json`) |
| Seljuk `hamlettownhall_a_inn` | Mess Hall (north) and the innkeeper's Bedroom (south) | a door and wall in the arch split the hall when the inn comes, so its bed doesn't spoil the mess |

Both mess halls stand in centre buildings, so a town that has one has it from its founding. Baths are grown: a town
of eight buildings or more with no bathhouse weighs its style's bathhouse (`Blueprint.BATHHOUSES`, trade
`bathhouse`) as a trade it is short of (`TownGrowth.wantsBaths`), in town and away alike.

Not done: **fisher's huts**. Every fishery's one room is its fisher's bunk (Seljuk `fishery`, Byzantine `fishfarm`,
Inuit `lake_a_fisherman`), and a Fisher's Hut refuses a bed, so a hut needs a new room authored and looked at, not a
fit; the Japanese fishery reads as a Tackle Room already. Kept on #3340.

## Looks and ground (Ian, 2026-12-12)

Ian, of a Norman town: "This house is ugly", "The notice board doesn't look like a notice board", "Why is it in the middle of the river".

- **Half-timber walls.** The converted plans' timber frames (Hearth & Timber's `timber_frame` and kin, 71 structure files) are see-through cages in that mod, so a house's far wall showed through its near one as stacked bare planks. Exile Compat ships the frame textures filled with Hearth & Timber's white plaster (`tools/textures/filled_timber.py`), the daub-and-timber wall the plans meant.
- **No torches in the eaves.** `tools/command/eave_torches.py` takes off every wall torch outside a house, three or more blocks up, beside or under a roof's stair or slab (460 torches in 107 stages). Towers, wells, forts and gates keep their lights. Re-running `tools/millenaire/convert.py` brings them back: run `eave_torches.py` after it (`--check` fails while any are left).
- **The Notice Board** is a cork board three wide and three high between two spruce posts under a little roof (`NoticeBoardBlock`, nine `BoardPart` cells, the foot keeps the block entity). Set down without room it is one block, and grows on a random tick once it has room, as boards of older worlds do. The town's sheets are drawn on the cork (`NoticeBoardRenderer`, places from `BoardLayout`): wanted posters with a portrait or a face, need posters, and slips for townsfolk's notes, the builders and the town's news (`TownNotices`). Point at one to read it, use it to take it on, use it again with the goods to hand them in; the wheel turns pages. Each player sees their own marks. Papers and cork: `tools/gui/notice_sheets.py`; the item keeps its pinned face from `designs_town.py`.
- **Off the water.** A footprint must be dry on every column and on a ring `TownPlan.SHORE` (2) blocks out from it: generation (`TownPlan.dry`, every other column over the footprint, since each sample is a noise read) and growth and fixtures (`Sites.level`, `TownFixtures.flat`, every column). Three by three samples had let a house straddle a river whose banks they landed on. Caverns skip the ring (`Ground.shore()` 0), since their walls read as wet.
