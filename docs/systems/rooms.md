# System: houses and rooms

What it is: the pack reads any enclosed space as a room and names it from what stands in it (32 kinds weighed in code,
56 written as data in `room_types.json`), scores homes by quality and the Realtor's aesthetics, gives each room an owner
(a player's home or lease, a townsperson's bedroom or workroom, or the town), shows the room you stand in on the room
card, and lets towns gain verbs from the rooms they hold. Docs: [houses.md](../houses.md), [rooms.md](../rooms.md).
Code: Exile Core `house/`, Exile Commons `room/`, `town/RoomVerbs`, `world/TownRooms`, `world/RoomOffers`; rules in
`libs/exile-rules` (`RoomScan`, `HouseScan`, `HomeScore`, `RoomScore`); tools `tools/structures/room_census.py`,
`room_fit.py`.

Status 2026-12-11: about 80% (everything below written and landed; nothing compiled or seen in game since the
12-09 to 12-11 batches). The last 20% is Ian's build and play check.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Room kinds cover the themes the pack's structures and town blueprints show (`room_fit.py check STYLE` all 0 off) | Done: #3216 misreads (closed), #3217 themes (closed, f880019c), #3311 out-of-act blocks (closed, 120606f2) |
| 2 | Every room verb wired from the data through one reader | Done in code (#3198, b2a31378); the economy database's side waits on Antigravity, #3305 |
| 3 | Rooms belong to people: bedrooms to sleepers, workrooms to workers, shared rooms to the town; offers in talk | Code landed (#3249); unit test for the room's worth and the offer's verdict landed 2026-12-11 (`RoomOffersTest`); the in-world GameTest landed 2026-12-13, unrun (`RoomOffersGameTest`: offer taken, worse room refused, the survey gives a bedroom to its sleeper); the play check is on the play-check list (#3249 closed) |
| 4 | The Town Hall is a room with the Town Ledger grounded on its floor | Code and blueprints landed; verify in generated villages, Ian's build, #3284 |
| 5 | The room card: the room you stand in, its owner and what it does | Built in code; defaults recorded (top left, folded card stays, glyphs with the next sprite batch; DESIGN-CALLS § The room card's defaults); Ian may overrule, then build and look, #2454 |
| 6 | Quality, aesthetics, the Realtor's verdict and the Home page | Built and checked in a client 2 Dec; Ian's verdict on the page, the grade values and the 20-copper fee, #1751 |
| 7 | Every room's fixture comes to hand by the room's act | Done: the Tackle Room's rod holder is an Act 0 fixture and fishing lures (Act 0 recipe) serve too (Ian, 2026-12-11, #3314); `room_fit.py check japanese` 0 off |
| 8 | Compiled and tested: Core and Commons build, `RoomCatalogTest`, `RoomVerbsTest`, `RoomOffersTest`, exile-rules tests; client: card, outline, Ledger Rooms table | Ian's build, #3091 |
| 9 | Ponder scenes for the 12-11 rooms | Antigravity (rerun `gen_room_ponder`); boot-check #3230 |
| 10 | Room and house rescans profiled in a generated hub, cached by dirty chunk | Antigravity row in plan-100 (no issue yet) |

## Waiting on

- **Ian's calls:** #1751 (Home page,
  grade values, fee), #2454 (overrule the card defaults if wanted).
- **Ian's build:** #3091, #3249, #3284, #3230.
- **Antigravity:** #3305, the rescan profile, the Ponder rerun.
- **Other lanes:** body temperature from room climate (#3304) belongs to the temperature lane.
