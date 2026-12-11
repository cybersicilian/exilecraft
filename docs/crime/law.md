# The law: ownership, witnesses, heat, charters

Issue #1427 (docs/realms.md § R10). Code: Exile Commons `law/` (`Law`, `Ownership`, `Witnesses`, `Theft`,
`Arrivals`, `LawData`), pure rules in `libs/exile-rules` `crime/` (`Heat`, `Charter`, `Standing`, `LawEnds`,
`LawRules`). The watch, fences and talk read and change a player's standing only through `Law`; see
[README.md](README.md) for the whole crime, end to end.

Players are never the law's victims. The law hears only crimes against a town or one of its people; nothing here
acts on a player or their team, and a player's home or rented room is never the law's to guard.

## Who owns what

`Ownership` answers Core's `CrimeAccess.ownerOf` for every mod (locks, lockpicking, arson, others' beds, the look-at
panel). It reads what Commons already knows and never loads a chunk.

| Place | Owner | Rank |
| --- | --- | --- |
| A room with a resident's bed (their bedroom), its doors, walls and containers | That resident | 3 |
| The rest of a lived-in house | Its first sleeper by id (the head of the house) | 2 |
| A building with a trade's work site and nobody sleeping there (a shop, a smithy, an inn) | The townsperson of that trade | 2 |
| A civic building (hall, market hall, guardhouse, command post, shrine, museum, tomb), or any other whose rooms tell a kind (storehouse, tavern) and has no keeper | The settlement | 1 |
| A stockpile in town | The settlement | 1 |
| A room with a bed a player calls home or rents (Core `Houses.isHomeBed`, Lettings), a player's home (`HouseData`) | Nobody | 4 |
| An empty house, a shed that tells nothing, anything outside a town | Nobody | - |

A stronger rank wins where two rooms share a door or a wall. The doors of an inn (`tavern`), the market hall, a
shrine and a clinic are nobody's, so they never lock at night; an innkeeper's own bedroom door still does.

How the map is made (`Ownership.build`): every lower door half in the town's loaded chunks seeds a room and house
scan (`RoomScan`, `HouseScan`, as the room ledger does); room types come from `RoomTypeRules`, the building's kind
from `BuildingRules`, beds from each resident's body (`TownspersonEntity.bed()`), else their town's record
(`Townsperson.bed`, docs/houses.md § Whose room), else `LawData`'s memory. A room changing hands (`Law.roomsChanged`)
drops the town's map at once. A town's map stands five minutes and is rebuilt sooner, at most every 30 seconds, when more of the
town has loaded. A lookup is a few hash reads.

**Town locks.** Building the map fits the town's lock (`Locks.fitTownLock`) on each bedroom door (its sleeper's) and
each house's front door (the head's): iron below 15 people, brass from 15, steel from 30 (`LawRules.lockTier`). They
shut only at night. A door whose room is now a player's, an inn's, or empty loses the town's lock; a player's own
lock is never touched. Any other owned door or container gets Core's derived nightly iron lock (`Locks.at`).

## Flow 1: learning what is owned

1. The player looks at a door, chest or bed in town. Core's look-at panel (`compat/jade/ThiefJade`) asks
   `CrimeAccess.ownerName`, which `Ownership.name` answers: the resident's name, else "the farmer of Ashby", or the
   town's name.
2. The player opens an owned container (one click, no confirmation). `Theft.onOpen` notes what it holds and who
   sees them, and the first time fires the Diary hint `law_owned`: "What is in a townsperson's room or a town
   building is theirs. Whatever you take from it is theft and bears the owner's mark."
3. Opening their own container, a player's, or one nobody owns is nothing: no note, no hint.

## Flow 2: taking from an owned container

1. The player takes items and closes the screen. `Theft.onClose` compares the container with what it held at the
   opening (`Stores.gained`); whatever left it was taken.
2. `Theft.taken` prices the goods (`ShopValues.appraise`) and puts the owner's mark (`LiftedMark`, the owner's name
   on the tooltip) on exactly that many of them in the pack. Part of a merged stack is split off and marked; when
   the pack is full the marked part drops at the player's feet.
3. It reports one `THEFT` (offender: `Characters.id`, victim: the owner, value: the goods' worth) with everyone who
   saw the opening or the closing (`Sight.witnesses`, 16 blocks; players never count) to `Witnesses.report`.
4. A container opened by picking its lock is found by what the player looks at, so picked chests count the same.
5. A town's yard carts and barrows are the town's (#1860, `law/YardTheft`): drawing one about town is helping;
   drawing it off the town's ground (checked once a second, on foot or from a ridden animal) or breaking it after a
   blow is one `THEFT` from the town at the vehicle item's worth, seen as above. A cart drawn off is taken off the
   yard's books (`TownVehicles.unyard`), so it is stolen once. A player's own cart carries no town.

## Flow 3: a crime seen

1. `Witnesses.report` finds the town: the victim's settlement, or the town of the victim townsperson; with no
   victim, the town it happened in. A victim the law doesn't know (a mob, a player) ends it here.
2. If the town's charter doesn't count the kind (a lax town and trespass), it ends here.
3. The town's safety drops by half the crime's severity (`LawRules.safetyDip`).
4. Each townsperson among the witnesses notices: the first time, they say a line over their head ("Thief!") with a
   burst of angry motes (`Witnesses.notice`, `Cue.say`). From then on, they show the "!" mark (`Witnesses.mark`)
   until their report is carried or dropped.
5. Each witness thinks less of the offender: the victim by a theft's worth (25), a bystander by three a step of
   severity (`Witnesses.feel`). A pickpocket's victim was already grudged by Core's catch.
6. Each witness carries one `Law.Pending`, due a minute later (1,200 ticks; a guard's is due at once). The player
   gets the Diary hint `law_seen`: "Someone saw that. In a minute they report it to the law, unless you talk them
   out of it first."
7. Before it is due, the player can talk the witness round (the talk lane, [talk.md](talk.md)), which calls
   `Law.silence`; that witness's copies drop. A witness who dies (`Witnesses.onDeath`) never carries either.
8. Every second `Witnesses.carry` takes the reports that are due. The first copy of a report to arrive becomes heat
   with that town (`Heat.of` by its charter, through `Law.addHeat`); the other witnesses' copies of it drop. The
   player gets `law_heat`: "A witness reported you, so you have heat with that town. It fades a point each day."

## Flow 4: a crime unseen

1. No townsperson saw it. The victim holds a grudge against "a thief" (`LawRules.A_THIEF`, -25), nobody they can
   name. No report, no heat. The town's safety still drops.
2. The player gets `law_unseen`: "Nobody saw you. The owner will miss it, but can't say who took it."
3. The goods still carry the owner's mark: a guard or an honest shop can tell them for stolen.

## Flow 5: heat, arriving, fading, clearing

1. Heat lives in `LawData`, per town and character. `Law.standing` gives the band (suspect from 1, wanted from 4,
   outlaw from 20), the bounty, the fine and the sentence by the town's charter.
2. Walking into a town where they have heat (`Arrivals`, checked every two seconds): the nearest townsperson who
   sees them, a guard first, says how they stand ("You're wanted here. 120 beads on your head."); when wanted or
   worse, the bounty's coins show over that speaker's head (`Cue.show`). If nobody sees them, the town bell tolls
   once for them alone. First time: `law_town_heat`, "You have heat here. Guards watch a suspect, stop the wanted
   and attack outlaws on sight."
3. Heat fades a point each in-game day with no new crime there, worked out when read; nothing ticks.
4. A fine paid, goods returned, time served, a pardon or a bribed guard (the watch and talk lanes) calls `Law.clear`:
   the heat goes and reports still on their way to that town drop. Every change is told to `Law.listen`ers.

## Flow 6: burglary

1. Taking from a container inside an owned room with no townsperson seeing it is a burglary: `Theft.taken` credits
   the act `exile_commons:burgle` (`act_xp/law.json`: Burglary, 4 XP plus 2 a level), one level for each 100 copper
   taken, at most 8.
2. Burglary's `detection_range_inside` bonus shrinks how far a witness sees a theft inside a room (16 blocks times
   one less the bonus).

## Charters

Each town's temper is rolled once from its id and kept (`Law.charter`, `LawRules.temper`). Bigger towns lean stricter;
only a town whose biomes touch the sea may be a free port. A town with nobody in it has no law.

| Population | Strict | Fair | Lax | Free port (coast only) |
| --- | --- | --- | --- | --- |
| under 6 | 1 | 3 | 4 | 2 |
| 6 to 14 | 2 | 4 | 3 | 2 |
| 15 to 29 | 3 | 4 | 2 | 3 |
| 30 and up | 4 | 3 | 1 | 4 |

| Temper | Crime weights | Copper per heat | Fine share | Cell seconds per heat |
| --- | --- | --- | --- | --- |
| Strict | all 1.5 | 40 | 0.6 | 12 |
| Fair | all 1 | 25 | 0.5 | 8 |
| Lax | trespass 0, smuggling and fraud 0.5 | 15 | 0.4 | 5 |
| Free port | trespass, smuggling, fraud 0 | 20 | 0.5 | 6 |
| Lawless | all 0 | 0 | 0 | 0 |

Heat for one carried report: severity times the charter's weight, rounded, plus a point for every 500 copper taken
(at most 5), at least 1 when the kind counts. A fair town's theft of 600 copper: 2 + 1 = 3.

## Known gaps

- The location banner shows wanted stars (GTA style, [realm.md](realm.md)); the arrival cue is still a townsperson's
  line or the bell.
- The "!" uses Core's plain `OFFER` mark until Core adds a red `ALARM` mark; `Witnesses` picks it up by name.
- Only towns with nobody in them are lawless; Hollowed or bandit holdings need a hook.
- A player's own building in a town that isn't their home counts as the town's when its rooms tell a kind.
- Market stalls in the open are nobody's unless they stand in a shop room.
