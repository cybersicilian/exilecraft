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
- **A room's score** in a house is `HomeScore.houseRoomScore`: diminishing furniture value by category x size x light,
  for any room that passes the room rule (a kitchen needs no seat).
- **The house's score** (`HomeScore.houseScore`): no bed anywhere, no home (0). Otherwise the best room of each kind
  counts in full, a second room of a kind adds a quarter, more add nothing; the best eight rooms at most. Variety, not
  sprawl. The home multiplier is the existing saturating `HomeScore.homeMultiplier` (1.0 to 3.0).
- **Room kinds** come through `RoomTyper` (one interface). Exile Commons installs `CommonsRoomTyper` in
  `ExileServices.installRoomTyper`: its `RoomTypeRules` first, and on a close call one cached judge (Jev) call with up to
  three pictures of the room (#60). Without Commons, `RoomTyper.HINTS` uses the furniture table's room hints.

## In the game (Exile Core `house/`)

- **Claiming** is the vanilla act of setting your spawn at a bed (`PlayerSetSpawnEvent`). The house around that bed
  becomes your home; one home per player, shared houses are fine. Breaking the bed ends the claim.
- **Rescans** (`Houses`): 3 s after any block is placed or broken in or within 2 blocks of the house; again 65 s
  after the last change (the judge only looks at a room that has sat unchanged for a minute); every 15 s while a
  judge answer is pending (4 times at most); every 10 minutes while the owner is online; on login. Saved in the
  overworld's `exile_core_houses` data, whole (rooms, kinds, scores, lacks, floor plan).
- **Feedback is diegetic** (Ian, 29 Nov 2026: on-screen exposition is ugly). Only the owner sees or hears it:
  - a bell and a warm wax trace along the floor's edge when a house becomes your home;
  - a candle snuffed out and a puff of cloud when the bed's room isn't enclosed (a draught);
  - after you build: a chime and warm motes where you built when the score rose, a wisp of smoke and a snuffed
    candle when it fell. Changes under half a point pass quietly.
- **The Ledger's Home spread** (key J, ribbon "Home"): the left page is the house drawn top-down as a surveyor's
  sketch, each room washed in its kind's colour, outer walls in ink, inner walls faded, front doors in brass, the bed
  in red, and what a room lacks sketched at its middle and struck through (torch: dark; door: no door; ladder: low
  ceiling; planks: cramped; bricks: too big). The right page lists the rooms with up to five hearth marks each
  (`HomeScore.tier`), a blue seal on rooms the judge named, and the reckoning (home score and multiplier). Clicking a
  room disputes its kind: one more judge call, said as a dispute so no cached answer is reused (#79), once per change.
- `/exile scanroom` stays as a debug readout of the room you stand in; it no longer records anything.

## For other mods

- `Houses.scan(ServerLevel, BlockPos, lastChangeMs)` returns the rooms, their summaries, scores and the house score
  from any start position. Commons can use it for town buildings and townsperson housing (#27).
- `ExileServices.roomTyper()` names any `RoomSummary`.
