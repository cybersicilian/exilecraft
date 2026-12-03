# The law above a town: courts, warrants, the dungeon, bounty hunters

Ian, 2026-12-03: "do we have a GTA style crime system for settlements and parent settlements? also I suppose that
there needs to be a jail / dungeon as well".

A town stands on a barony's land; the barony is sworn to a duchy, the duchy to a kingdom (Legends' realms, docs/realms.md).
Each of those is a **court**. Heat a town takes reaches its courts by halves, so a crime big enough follows you to towns
you never touched. Players are still never the law's victims: none of this acts on another player.

| Piece | Code |
| --- | --- |
| Rules: reach by halves, warrants, stars, who goes to the dungeon, hunter bands | `libs/exile-rules` `crime/RealmLaw` (JUnit `RealmLawTest`) |
| Which courts stand over a town or a place | Commons `law/Courts` (the hook); Legends `realm/RealmCourts` (the answer, from the realms' records) |
| Warrants kept, standing with warrants counted, stars | Commons `law/Law`, `law/LawData` |
| The court's dungeon | Commons `law/watch/Dungeon`, `Jail`, `WatchData` |
| Warrants on notice boards | Commons `law/watch/WantedNotices`, Legends `reeve/ReeveHooks.read` |
| Stars on the location banner | Core `api/WantedStars`, Commons `law/Arrivals`, Wilderness `client/CompassBar` |
| Bounty hunters | Legends `realm/law/` (`BountyHunterEntity`, `Hunters`, `HunterInit`, `HunterClient`) |

## Heat reaches the courts

- When a town takes heat (a witness's report carried, a guard's sight, resisting, breaking out), each court over it
  takes `heat >> depth`: half to the town's own lord (depth 1), a quarter to the liege above (2), an eighth to the
  crown (3). A petty crime (1 heat) stays in its town. `RealmLaw.reach`.
- A court's heat is a **warrant**. It fades a point a day, as town heat does.
- In any town, the watch acts on the hotter of the town's own heat and the warrants of the courts over it
  (`Law.standing`, `RealmLaw.effective`). A strict town's murder (8 heat) is a 4-heat warrant with its barony: wanted in
  every town of that barony.
- Settling with the watch in any town clears that town's heat and the warrants of every court over it
  (`Law.clear`): the fine, goods returned, time served, a bribe. A court's warrant reaches every town under it, and so
  does the settling.

## The stars

GTA style, on the location banner, a row of five: red for how wanted you are where you stand, hollow for the rest.

| Stars | Meaning |
| --- | --- |
| 1 | suspect here |
| 2 | wanted here (this town's own heat) |
| 3 | wanted on a court's warrant |
| 4 | an outlaw here |
| 5 | a court's outlaw: its bounty hunters ride for you |

On open land the stars come from the warrants of the courts over that land. `Arrivals` works them out every two
seconds and tells the client when they change (`WantedStars`); a change shows the banner again for a few seconds.

## Notice boards

The reeve's board lists the town's wanted players with their bounty, posted with or without a reeve. A player wanted
on a court's warrant rather than the town's own heat reads "Name, wanted by the Barony of X. Bounty: " and the bounty in coin.

## The dungeon

- **Who goes.** A watch's "Come along" leads to a court's dungeon instead of the town cell for an outlaw, or for a
  sentence of four minutes or more (`RealmLaw.toDungeon`). The stop's button names it: "Come along: 360 seconds in the
  Barony of X's dungeon". The court is the hottest warrant's that keeps a seat, else the town's own lord's.
- **Where.** Under the court's seat town (the most peopled town on the holding's seat land), 16 blocks down: a cell of
  deepslate brick, three wide and four long, a cot and a soul lantern, an iron door with bars either side, then a short
  passage and a ladder shaft to an iron hatch in the seat's ground. Dug the first time the court takes someone, kept
  after (`Dungeon.of`); dug afresh if its door is gone.
- **Being taken.** The marked goods of the town are taken, the captor says whose dungeon it is, a moment's dark, and
  you wake in the cell with the door locked (a steel lock the seat owns). The process card stands by the door.
- **Serving.** Half again the town's sentence, three to fifteen minutes, in real seconds, online and inside, as in a
  town cell. Doing Time trains as there. Served, the door opens, and the town's heat and the court's warrant are clear.
- **Breaking out.** Pick the iron door and climb the shaft. The town's heat rises as for any break-out, and the court's
  warrant takes the whole of it too: the court remembers its dungeon broken.
- **No seat, no dungeon.** A court with no town on its seat land, or a seat with no ground to dig under, keeps no
  dungeon; the stop falls back to the town cell.

## Bounty hunters

- **Who is hunted.** A court's outlaw (a warrant of 20 or more) on open land the court holds. Inside a town the watch
  has you, and hunters hold back. `RealmLaw.hunted`.
- **The band.** One hunter, and one more for every 10 heat past outlaw, at most four, set down 28 to 40 blocks away on
  open ground. The first band comes a minute after you are first seen out; the next comes ten minutes after a band,
  falling to five as the warrant reaches 40 (`RealmLaw.hunters`, `huntGap`). One band at a time.
- **Meeting them.** Within 16 blocks the first hunter calls out whose court sent them, and the band fights. The process
  card stands by the first hunter the first time.
- **Ways out.** Use a hunter to give yourself up: the court's dungeon. A blow that would kill you takes you alive
  instead: the court's dungeon, at 4 health. Beat them: killing a hunter adds 5 to the court's warrant. Outrun them or
  stay in a town: after five minutes out of reach the band says so and turns back. A served or cleared warrant sends
  them home.
- **Look.** Drawn like the road's travellers, in a traveller's cloak with the guards' kettle helm
  (`exile_looks/travellers.json`, role `bounty_hunter`).

## Decisions

- **Courts come from the realms' records, not a new map.** Commons knows towns; Legends knows realms. Commons asks
  through one hook (`Courts.Provider`) and Legends answers from the same `Index` the toll posts and trade law read. With
  no history or simulation every town stands alone, as before.
- **Halves, three levels.** The reach falls off fast enough that only serious crime crosses a barony and only the worst
  reaches the crown. No separate realm charter: a court weighs what its towns report.
- **The dungeon is dug, not placed.** No structure file and no new block: a cell of vanilla blocks dug under the seat
  when first needed, as the town cell is a room people build.
- **Hunters are transient.** A band that loses its court (a server restart) goes home; the next band comes from the
  warrant, which is saved.
- **Creative and spectating players aren't hunted.**

## Tests

- `RealmLawTest` (JUnit): reach by halves, a strict murder makes you wanted across the barony, effective heat and
  warrants, stars, who goes to the dungeon and for how long, hunter counts, gaps.
- `DungeonGameTest` (Commons GameTest, written, not run yet): a made-up barony over two towns; heat in one is a warrant
  in the other and settling there clears it; an outlaw taken serves in the dungeon and walks out clean; breaking out
  raises the warrant.
- `HunterGameTest` (Legends GameTest, written, not run yet): a hunter of an unknown court goes home; killing a hunter
  raises its court's warrant.

## Open

- Client looks: a proper bounty hunter outfit, the dungeon's look from outside, the stars' art.
- Smuggling past a toll post as a crime in the entered realm (#1939).
