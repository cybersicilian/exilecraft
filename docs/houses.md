# Houses and homes

How the pack finds a player's home, scores it, names its rooms and shows it. Owner: Exile Core (`house/`), with
room kinds and the judge from Exile Commons (`room/`). Pure rules live in `libs/exile-rules`.

## The rules (libs/exile-rules)

- **A room** is what `RoomScan` flood-fills from an open position: enclosed when the fill stays under 4096 blocks.
  The one room rule is `HomeScore.problems` (not_enclosed, too_small under 24, too_big over 750, too_low under 2,
  no_door, no_light).
- **A house** (`HouseScan`) is the start room plus every enclosed room reached through a door, up to 12 rooms.
  Each door is tried from every side; a side that escapes is outdoors, which makes it a front door. Hallways and
  closets that fail the room rule still join the house and carry the walk on; they just score nothing.
- **A room's score** in a house is `HomeScore.houseRoomScore`: what its pieces come to with diminishing returns by
  category, x size x light, for any room that passes the room rule (a kitchen needs no seat). `RoomScore` splits it:
  - **Quality** is what the room is furnished with: beds, seats, tables, storage, stoves, lamps and the rest.
  - **Aesthetics** is how it looks, as the Realtor assessed it (below): the grade's points, 0 in a room of a player's
    home nobody has assessed. What its decoration *counts* for (`RoomScore.looks`) guides that, and is the whole of it in
    town rooms, which the Realtor doesn't see: plants, pictures, rugs, banners, carvings, trophies, mounted fish, fossils, photos,
    candles, windows (`window`: crude glass 0.5, clear 1, leaded 2, stained 3, crystal 4; `exile/furniture/windows.json`), ornaments (`decor`) and detail work (`decoration`), x the walls' finish. A wall block in
    `#exile_core:room_unworked` (earth and natural rock) with nothing on it counts as bare; all bare is x 0.6.
  - Litter comes off aesthetics first, then quality. Quality + aesthetics is always the room's score.
  - Each category also says what one more piece as good as its best would add (`Part.next`).
- **The house's score** (`HomeScore.houseScore`): no bed anywhere, no home (0). Otherwise the best room of each kind
  counts in full, a second room of a kind adds a quarter, more add nothing; the best eight rooms at most
  (`HomeScore.houseShares` gives each room's share). Variety, not sprawl. The home multiplier is the existing saturating
  `HomeScore.homeMultiplier` (1.0 to 3.0).
- **A piece of two blocks counts once** (a bed's foot, a tall piece's top): `LevelBlockGrid.furniture`.
- **Room kinds**: the full list, with what each needs, what rules it out and what it opens for townsfolk, is
  [rooms.md](rooms.md) (88 kinds; 56 of them written as data in `room_types.json`, 2026-12-11).
- **Room kinds** come through `RoomTyper` (one interface). Exile Commons installs `CommonsRoomTyper` in
  `ExileServices.installRoomTyper`: its `RoomTypeRules` first, and on a close call one cached judge (Jev) call with up to
  three pictures of the room (#60). Without Commons, `RoomTyper.HINTS` uses the furniture table's room hints.

## In the game (Exile Core `house/`)

- **Claiming** is the vanilla act of setting your spawn at a bed (`PlayerSetSpawnEvent`). The house around that bed
  becomes your home; one home per player, shared houses are fine. Breaking the bed ends the claim. A Shallow Grave
  character (docs/characters.md) claims the same way, though the bed then takes no spawn: the claim is made first.
- **Whose house** (Ian, 2 Dec 2026: a townsperson's bed or a pre-placed one doesn't make a home, "even if the bed is
  broken and placed"). Places are judged, not beds (`OthersBeds`, rule in `BedRights`):
  - A building that held a bed when its chunk was made is never a home, whichever room yours stands in.
  - Nor is one in a structure of `#exile_core:lived_in` (villages, taverns, capitals, lodges), with a bed of its own or not;
    this also covers worlds older than the rule. Nor one the law says someone else owns (`CrimeAccess.ownerOf`).
  - A room a townsperson slept in during the last seven days can't be claimed; the other rooms of a house you built can.
    Townsfolk leave a claimed home's bed alone.
  - Sleeping there skips the night and sets your spawn as ever, with a knock on wood instead of the bell, and the home you
    have stays yours. A claim made before the rule ends at its next rescan.
- **Renting a room** (Ian, 2 Dec 2026: "I'd like to be able to rent rooms in inns"; #1793). `Leases` in Core, `Lettings` in
  Commons.
  - An inn is a building of the world's with a tavern (by `RoomTypeRules`) and a bed outside it. Talk to anyone of the
    town inside: *Rent a room, 7 days* lets you the free room nearest you, which is traced on its floor for you. Free
    means no townsperson slept there in the last seven days and nobody rents it. Pressed again it adds a week.
  - A week costs 3 copper for each point the inn's tavern scores (30 at least), by the price level, their mood and
    Freeloading's inn prices. It goes to the town's treasury.
  - Sleep there and it is your home, as any bed: the rented room and the shared rooms count, the other bedrooms don't.
    Breaking and moving the bed within the room changes nothing. When the lease ends the home does, at the next rescan.
  - One lease a character; townsfolk leave a rented bed alone.
- **Rescans** (`Houses`): 3 s after any block is placed or broken in or within 2 blocks of the house; again 65 s
  after the last change (the judge only looks at a room that has sat unchanged for a minute); every 15 s while a
  judge answer is pending (4 times at most); every 10 minutes while the owner is online; on login. Saved in the
  overworld's `exile_core_houses` data, whole (rooms, kinds, scores, lacks, floor plan).
- **Feedback is diegetic** (Ian, 29 Nov 2026: on-screen exposition is ugly). Only the owner sees or hears it:
  - a bell and a warm wax trace along the floor's edge when a house becomes your home;
  - a candle snuffed out and a puff of cloud when the bed's room isn't enclosed (a draught);
  - after you build: a chime and warm motes where you built when the score rose, a wisp of smoke and a snuffed
    candle when it fell. Changes under half a point pass quietly.
- **The Realtor** (Ian, 2 Dec 2026: "Aesthetics should be assessed by a Realtor NPC (which invokes Jev)"). A specialist
  of Exile Frontier's (`townsfolk/realtor.json`) who comes when someone in town holds a painting. Their button, Show my
  home (`exile_commons:appraise`, the fee in coins, 20 copper a room), has them follow you home like a pet (`Showing`).
  In each room you stand in with them they look about, then say the grade, what they praise and what they fault, and
  that is the room's assessment. It ends when every room has been seen, when you can't pay for the next, after ten
  minutes, or when you press the button again.
  - `RoomAppraiser` (Commons) asks the judge `room_aesthetics`: the room's summary, its factors and up to three pictures
    from a client standing in it, answered by choices. Grades are bare 0, plain 3, pleasant 6, handsome 10, beautiful 15,
    splendid 20 points. Pictures are client-made, so the judge may go at most three grades above what the decoration
    counts for (`Aesthetics.allowed`). With the judge off or over its daily cap, the grade is the count's and the fault
    the room's weakest side (`Aesthetics.byRule`).
  - The assessment (`house/Assessment`) is saved with the house and found again by the room's bounds. Take decoration
    away and it falls in proportion; add some and it stays, marked changed, until the Realtor sees the room again.
  - `/commons appraise` (operators) assesses the room of your home you stand in, free.
- **The Ledger's Home page** (key J). On the left, the house drawn from above as a surveyor would, a storey at a time
  with slabs at the edge for the others: walls, doors, windows, each room in its kind's wash, every piece of furniture as
  a symbol (`tools/textures/room_icons.py`), and what a room lacks sketched at its middle and struck through (torch:
  dark; door: no door; ladder: low ceiling; planks: cramped; bricks: too big). Under it the rooms in a table: kind,
  lacks, quality, aesthetics and up to five hearth marks (`HomeScore.tier`), over what the counted rooms come to and the
  home multiplier. Pointing at the quality or aesthetics heading shades the plan by it.
  Floors (`RoomFloors`, `Storeys` in exile-rules): the greatest floors three blocks apart are storeys, one sheet each. Any
  other floor is a part level of the storey it goes with, paler above and darker below, edged and marked with how far
  (+1, −½). A room joined by an open stair, or a hall two storeys high, is on every sheet it reaches, struck across where
  it is open to below. Stairs have treads and a point the way up, ladders rungs, trapdoors a crossed square. A ladder
  doesn't close a room off, and a trapdoor with a way through is a door, so lofts and cellars are part of the house. A
  room's floor area counts all its floors.
  On the right, the room pointed at (or clicked on the plan): a cutaway of it in pencil (`house/RoomCutaway`,
  `RoomSketch`, through the Bestiary's `SketchFrame`), its own blocks as last scanned, without the ceiling, the near walls
  or the storeys the plan doesn't show; a click turns it a quarter. Paintings and other hung things aren't in it.
  Quality: every kind of furnishing as an item, its count, what it adds and what one more would. Aesthetics: the Realtor's grade, what they praised (ticked) and faulted (struck
  through), "Changed since" when the room isn't as they saw it, and the decoration as items. Both have an empty place for
  each common kind the room is without. At the foot, what size and light multiply quality by, how much of the walls is
  worked and what litter takes off. A room nobody has assessed shows a dash; a stale figure is red. Words are on hover. The seal by the name
  (blue when the judge named the room) disputes its kind: one more judge call, said as a dispute so no cached answer is
  reused (#79), once per change.
  Mockups, from before the sketch and the part levels (`python3 tools/gui/home_mock.py`): [a bedroom](media/gui/home-bedroom-mock.png),
  [shaded by aesthetics](media/gui/home-aesthetics-mock.png), [a first shelter](media/gui/home-shelter-mock.png),
  [tooltips](media/gui/home-tooltips-mock.png).
- **Furniture tooltips** (`FurnitureTooltip`): an item that would score in a room shows the quality or aesthetics icon
  and its value (for decoration, what it counts for, the Realtor's guide); Alt gives the words. `ViewerTables` carries the furniture table to clients on a server.
- `/exile scanroom` stays as a debug readout of the room you stand in; it no longer records anything.

## What a building is

The location tag names the building you stand in and its owner (Exile Core `house/Buildings`, asked by Exile
Wilderness's `PlaceDiscovery`; Ian, 2026-12-02).

- **What**: the house `HouseScan` finds round you, if it has a door and most of its walls are worked (so a cave is not
  one). `BuildingRules.kind` picks its most telling room: a tavern with bedrooms is a tavern, a house with a storeroom a
  house. A home is "Home". A capital's buildings come from its plan (`CapitalBuildings`). Rooms are typed by the rules,
  never the judge.
- **Whose**, the first that answers: the character whose bed claims it as a home (not
  one who only lodges there); the holder of a lock on one of its
  doors; in a town (`exile_commons` `TownBuildings`) the town for civic buildings, then whoever sleeps there, then
  whoever's trade has its work site there, then the town; a capital for its own; else nobody. Townsfolk without a name
  are named by trade ("Farmer of Ashford").
- **Cost**: asked each second, but scanned only under a roof with something on all four sides within 48 blocks; a scan
  is shared and kept for a minute, an answer for five seconds. It never loads a chunk.
- **Limits**: a building with an open doorway isn't enclosed, so only the village, landmark or capital plan names it. A
  player's unlocked building with no claimed bed in a town's ground reads as the town's.

## Whose room (townsfolk's own rooms)

Ian, 2026-12-11: rooms belong to people, not only to the settlement. A bedroom, a smith's forge or a shop is the
townsperson's who sleeps or works there; the hall, the granary, the market hall, the bell tower and the other shared
rooms stay the town's. The law already reads it this way (`exile_commons` `law/Ownership`, docs/crime/law.md § Who owns
what): taking from someone's room is theft from them, bears their mark and sours them on the thief, and whoever they
name turns you away. What this adds is the room as part of their life:

- **Their bed makes it theirs.** Each townsperson's bed is kept on their town's record (`Townsperson.bed`, saved), so
  their room stays theirs while their body is unloaded. The room survey (`world/TownRooms`) gives each bedroom to
  whoever sleeps in it, the grown before children; `PlacedRoom.owner` names them (null for a free bedroom and every
  shared room). Whoever's bed is unknown takes a spare bedroom in order, as before.
- **A well-kept room lifts its owner.** A person's home need is what their own room is worth to them
  (`TownRooms.ownValue`): the house's score counting their bedroom and the rooms the house shares (kitchen, workshop,
  hall), not the other bedrooms. Furnishing someone's room helps them, not their neighbours. Ask them how they are
  (Happiness) and they say what they make of their room: none of their own, still in their parents' room, bare, well
  enough, or a comfort.
- **Every settler has a bed of their own** (Ian, 2026-12-11). A grown newcomer takes a bed only in a room nobody else
  holds (`FolkDay`) and never makes do in someone's room; one who grew up in their parents' room moves out when a room
  frees. A child sleeps in a free bed, as a rule in their parents' room. A settler who is about with no bed is
  unhoused (home need 0). The survey counts the beds in the town's bedrooms against its settlers
  (`Settlement.freeBeds`, keepers at a post not counted): a newcomer takes a bedroom and its bed, a child is born only
  when a bed is free (Exile Legends' `FamilyRules.cannotConceive` says "no_bed", one bed held for each child on the
  way), and a settler leaving or dying frees theirs.
- **A workroom is its worker's** (2026-12-11). Each workroom the survey finds with no bed in it (a workshop, smithy,
  kitchen, farmhouse, study, shrine or tavern) goes to one grown townsperson whose trade works there, one each, in a
  steady order (`TownRooms.ownWorkrooms`, `Town.workrooms`, not saved: redrawn every survey). It is their shop: their
  sales come off its shelves first and what they buy goes there (docs/economy.md § Shop stock),.
- **You can give them one.** Stand in a free bedroom of their town and talk to them: *This room could be yours*
  (`world/RoomOffers`). They weigh it against their own and turn it down if it is plainly worse (under 0.9 of it); a
  grown child still in their parents' room takes any. Taking it, their old room comes free and the owner map is redrawn
  at once (`Law.roomsChanged`). A bed a player calls home or rents, or a room the survey gave someone else, is never on
  offer.

## The room you stand in (room panel)

Ian, 2026-12-06: "that 'interior room' display that tells you what room you're in, what capabilities it has, who owns it".
Inside any room of a building a Dusk card stands top left: the room's type, whose it is, and one line per thing the room does
or lacks, each with an item icon. It opens in full when you walk in or the room changes, and after seven seconds folds
to the name and a row of icons with their figures (icon + figure first, words when it opens). Hidden with the HUD,
behind a screen and under F3.

- **Server**: `house/RoomCards` looks once a second per player, with the same guards as `Buildings` (a roof overhead,
  closed in, never loads a chunk, rules typing only), keeps the answer while you stay in the room, and sends
  `house/RoomCard` only when it changes.
- **Which room** (Ian, 2026-12-07: the card showed in sealed purpose rooms but "not every building that's placed"): the
  card and `Buildings` fill the room bounded by the sky as well as its walls (`RoomScan.scan` and `HouseScan.scan` with a
  bound, `Buildings.roofed`), so a doorway with no door, an arch or an empty window is an opening, listed with the doors,
  not a leak into the world. A room counts when it has a real door (a cellar cut in rock), else only when most of its
  walls were worked, sealed or not (`Buildings.built`; 2026-12-09, sealed cave pockets were getting cards), so a cave
  pocket, a cave mouth or a tree's shade has no card. A tree's own leaves (not persistent) count as unworked, like bare
  ground (`LevelBlockGrid.unworked`), so a forest canopy is no ceiling. Halls up to 8192
  cells (`Buildings.ROOM_VOLUME`). The judge and every other scan keep the sealed rule.
- **Types and traits** (2026-12-09, Ian's cards): `RoomSummary.traits` carries what the systems that already judge
  rooms found (`exile.rules.RoomTraits`): a workroom family's blocks (`workroom/<family>`, from the
  `exile_core:workroom/*` tags), `grow_lit`, `clean`, `cold_store` (`world/CoreRoomTraits`), `hive`
  (`#exile_core:room/hive`), `animal`, and the shape traits `rough` and `narrow` (percent). Commons' rules name rooms
  for them: Smithy, Joinery, Apothecary, Laboratory, Weaving room, Greenhouse, Clean room, Apiary, Cold store; and the
  home rooms Dining room, Library, Bathroom, Stable; and a Mine for a rough, narrow way. Each specialised type counts
  as its parent for a town (`RoomType.parent`: a smithy is a workshop). `room/RoomTypeNeeds` is each type's checklist,
  `RoomTyper.progress` what a room is near. Defaults in DESIGN-CALLS § Room detection.
- **The card** (`docs/mockups/room-card.html`): emblem, name and grade on the title line (`RoomGlyphs.emblem`: a drawn
  `textures/gui/room_emblem/<type>.png`, else a stand-in item); the facts as an icon table (icon, line, figure on the
  right); "also reads as" for a mixed room; for an untyped room, what it could become with its checklist (+ has,
  x lacks), kept open. `house/client/RoomCardLines` measures and draws each row. On entering a room a gilt line traces
  its floor's edge for a moment (`RoomOutline`; `outline` in the panel config). In a doorway the card stays.
- **Owner**: whoever rents the room (`HouseData` leases; yours says the days left), else the building's owner line from
  `Buildings` (home, lock holder, a `Landlord` such as a Commons town), else nobody.
- **Facts**: `house/RoomFacts` is the extension point; any mod registers a `Source` that reads the scanned
  `RoomSummary` and adds `RoomCard.Fact`s. Core's (`house/CoreRoomFacts`): your own home room's quality, the Realtor's
  grade and its lacks; the room's climate and how it keeps food (cellar, icebox, cold room); a grow room's lamps; a
  clean room's verdict when it has a filter; each workshop domain's table and appliances; beds. Every line is read
  from the system that already judges it; the card has no rules of its own. Commons' (`room/CommonsRoomFacts`, #2454):
  the trades a town room seats (two to a room), how many of the kind its town counts (or that it does not count it
  yet), and what the type itself does (the market hall's Trading Post, a guardhouse's guards, a command post, a cell).
- **Machines**: `house/PanelRoomFacts` gives each machine in the room that has a panel (a station's slate, the Cook's
  Table, a workshop table, the carpenter's table, the smithy's anvil, a formed or IE machine) one line: its name and
  its State band's why, green while it works, red when starved or blocked. At most four, found with
  `MachinePanels.host` on the blocks the room's air touches. The card reads and the plate on the machine controls.
- **Client**: `house/client/RoomPanel`. Each player's `config/exile_core-room_panel.toml` (`RoomPanelConfig`, #2454)
  sets `placement` (`TOP_LEFT`, or `UNDER_BANNER`: centred under the compass bar, the GPS line, boss bars and any
  place banner) and `folded` (`STAY` as name and icons, or `VANISH` until the room changes); both default to the card
  as it landed until Ian's call. **Glyphs**: `RoomGlyphs` draws
  `assets/exile_core/textures/gui/room_glyph/<namespace>/<path>.png` (16 px, docs/sprite-style.md) in place of the
  stand-in item a fact names, and the item while no glyph exists, so the sprite pass only adds PNGs. The stand-ins
  today: `minecraft/` oak_stairs (quality), painting (grade), barrier (lacks), packed_ice, snowball, light_blue_dye,
  orange_dye, blaze_powder (climate, cold to hot), barrel (food keeping, storehouse), wheat (grow lamps, too cold for
  crops), iron_door (sealed air), iron_trapdoor (clean-room filters), red_bed and white_bed (beds), iron_pickaxe (trades seated), bell (town count), emerald,
  iron_sword, spyglass, iron_bars, item_frame, honey_bottle, gold_nugget, golden_apple, lectern, skeleton_skull (town
  room uses). Machine lines keep their machine's own item.

## For other mods

A mod names who owns a building with `Buildings.landlord`, or whole buildings it knows with `Buildings.known`.

- `Houses.scan(ServerLevel, BlockPos, lastChangeMs)` returns the rooms, their summaries, scores and the house score
  from any start position. Commons can use it for town buildings and townsperson housing (#27).
- `ExileServices.roomTyper()` names any `RoomSummary`.
