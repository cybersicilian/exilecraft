# The thief's tools: pickpocketing and lockpicking, start to finish

Issues #1430 (pickpocketing), #1431 (lockpicking), #1449 (lock follow-ups). Code: Exile Core `pickpocket/`,
`lockpick/`, `compat/jade/ThiefJade`; rules in `libs/exile-rules` `pickpocket/` and `lockpick/`. Each step below
is what a new player sees and does, and the class that does it.

## Pickpocketing

1. **Find a mark.** A townsperson (`#exile_core:pickpocket/townsfolk`, which holds Commons' townsperson).
   `Pickpocket.mark` sorts who is who; `PickpocketRules.refusal` keeps a hostile's pockets shut until Pocket a Mob,
   a boss's until Master Thief (99), and a player's always.
2. **Get behind them.** Sneak with an empty main hand, within 3 blocks and within 60 degrees of straight behind
   (`Pickpocket.inReach`, `PickpocketRules.behind`). Bump lifts from the front.
   - The first time, the Diary writes `thief_lift` (`ThiefHints`, trigger `exile_core:behind_mark`).
   - With Jade, the pickpocketing icon and the chance nobody catches it ("82% unseen") show on the mark
     (`ThiefJade.Lift` → `Pickpocket.liftChance` → `Caught.clean` → `PickpocketRules.cleanChance`). The line is
     asked for only while you sneak with an empty hand, and shows only when the pocket would open.
3. **Use them.** `Pickpocket.interact` (priority HIGHEST) opens the pocket (`Pickpocket.open` → `PocketNet.View`
   → `client/PocketScreen`). Legends' talk box takes the same sneak-use at HIGH: from behind it is a lift, face on
   it is a talk, because the lift only takes the use when the pocket opens.
4. **Choose.** Click a pocket. A hostile's two hands hang below. Without Light Touch (20) a full pocket is only a
   bulge. With Plant (45), click an item on your hotbar strip to slip it in (`PocketNet.Act` → `Pickpocket.act`).
5. **Hold still.** A red thread crosses the hem for the lift's length: 2 s at level 0, 0.8 s at 99, halved with
   Bump (`PickpocketRules.liftTicks`). Keep sneaking, in reach and behind (`Pickpocket.tick`); once you are in, the
   mark may turn its shoulder as long as you stay out of its view (`PickpocketRules.stillBehind`), and half a second
   out of position is forgiven (`SLIP_TICKS`). Longer than that, stepping off or standing up shuts the view
   (`PocketNet.Close`). The game does not pause. Under the view you stay crouched while you hold the sneak key, or
   for the whole view with toggled sneaking (`PocketScreen.holdCrouch`, #3330). The stealth eye sits over the coat
   flap: shut, nobody notices you; half open, someone half does; wide and red, you are seen.
6. **The roll.** `Caught.judge`: the mark notices by `Sight.noticed` (not at all while Shadowed); each bystander
   `Sight.witnesses` lists rolls the same odds; players never count. Uncaught, the item moves with the owner's mark
   (`LiftedMark`, not with Clean Hands) and Pickpocketing trains. Caught, the law gets a `PICKPOCKET` report with
   the witnesses (`CrimeAccess.report`); caught by the mark itself, it shouts, holds a grudge (Commons sours the
   townsperson) and a hostile attacks. Innocent Face talks one such catch a day away.
7. **After.** The item's tooltip says whose mark it bears. Honest shops refuse it; a fence buys it
   ([stores.md](stores.md)). Pockets fill again each day (`Pockets`).

## Lockpicking

1. **Get a lockpick.** Two iron nuggets and a wooden rod, shapeless (`recipe/lockpick/lockpick.json`), Act 1 at the
   workbench (`exile/progression/lockpicking.json`). The Footpad background starts with four
   (`backgrounds/landfall.json`). The first time one is in your inventory, however it came, the Diary writes
   `thief_lockpick` (`ThiefHints`, trigger `exile_core:lockpick`).
2. **See the lock before you try it.**
   - A padlock hangs on every door, trapdoor, gate or container known to keep you out, within 12 blocks: at the
     handle on a door, on top of a flat trapdoor, at the latch elsewhere. It is the lock item of its make
     (`client/PadlockRenderer`).
   - With Jade: the lock item and what it is to you: locked, open till dusk, your key, picked, or a player's that
     no pick opens (`ThiefJade.Lock` → `LockSight.of`). A red hand and the owner's name on anything someone else
     owns (`ThiefJade.Owner` → `CrimeAccess.ownerOf`, `ownerName`); nothing when nobody owns it or you do.
   - How the client knows: `client/LockSightClient` asks about the door or container under the crosshair
     (`LockNet.Ask`); the server answers with a `LockSight` (`LockNet.Told`). The server also tells on every use,
     fit and pick. What changes with the clock (a town lock's night, a picked pass) travels as facts, so each side
     reads `LockSight.access` (`LockRules.access`) against its own clock and nothing is resent at dusk.
3. **Try it without a pick.** It rattles and won't open (`LockEvents.onUse`; lower pitch for a player's lock). The
   door doesn't swing open for a tick first: the client refuses a use on a lock it knows keeps you out
   (`LockSightClient.onUse`) and the server still decides. The first refusal writes `thief_locked` (a town lock)
   or `thief_locked_player` (`ThiefHints.locked`).
   - Which locks there are: a player's, fitted by sneak-using a lock item (`LockEvents.fit`), which only its owner,
     their team and their house open (`Locks.keyHolder`); a town lock the law fits on bedroom and front doors
     (`Locks.fitTownLock` from Commons `law/Ownership`); and any other door or container the law says is owned,
     read as an iron town lock (`Locks.at`). Town locks are shut from dusk (13000) to dawn (23000).
4. **Pick it.** A lockpick in either hand, use the lock (`LockEvents.onUse` → `LockPicking.start`), and the lock
   opens in cross-section (`client/LockPickScreen`). The client lets the use through so the server sees it.
5. **Lift the pins.** Click a pin, or the arrow keys and Space, or a pin's number. You feel which one binds: a
   spring's tick, a pin's grind, a set's click (`LockPickClient`). When tension runs out the pins drop and the pick
   wears (`LockRules.wear`); a worn-out pick breaks. Escape puts the pick away.
6. **It opens.** The plug turns and the block opens for you for a minute (`Locks.grantPass`, `PASS_TICKS`); your
   client is told and the padlock goes (`LockNet.tell`); Lockpicking trains. An owned lock is reported as
   `LOCKPICK` with whoever saw it; stepping inside through a picked door is `TRESPASS` (`LockEvents`).
7. **Never a player's lock.** No pick starts on one; only its team can break it, and they get the lock back.

## Dead ends found and fixed (2026-12-02)

| Dead end | Fix |
| --- | --- |
| Legends' talk box (HIGH) took the sneak-use, so no townsperson's pocket ever opened | `Pickpocket.interact` at HIGHEST, taking the use only when the pocket opens |
| Opening the pocket view let go of every key: the thief stood up and the lift ended at once | `PocketScreen.keepSneaking` held the key down, which did not help (next row) |
| Still stood up (#3330): NeoForge gives the sneak key the in-game context, so under any screen `keyShift.isDown()` is false whatever is set | `PocketScreen.holdCrouch` sets the crouch in the movement input (`MovementInputUpdateEvent`) while the key is physically held; `SLIP_TICKS` forgives a moment out of position |
| Nothing hinted that a lift exists | `thief_lift` Diary hint; Jade lift line |
| No sign a door was locked until tried; a locked door swung open for a tick on the client | Padlock overlay, Jade lock line, client refusal (#1449 items 2 and 4) |
| Nothing said where picks come from | `thief_locked` names the recipe; `thief_lockpick` says how to use one. Picks were already craftable and in the Footpad kit, so no new recipe or loot |

## Calls

- **#1449 item 3, hoppers and pipes:** they still reach a locked container. A lock keeps people out, not machines.
  The owner's own hoppers and pipes keep working with no key system for blocks; a lock check wrapped around every
  container's item capability would cost a wrapper and cache on every container for little gain; and reaching a
  town chest from outside usually means breaking a wall or floor, which is already `BREAK_IN` or `VANDALISM`
  (`BuildingBreaks`). The gap: a funnel or pipe set against an outdoor town chest, such as a market stall's, takes
  without a crime. That is a follow-up issue.
- **#1449 item 1** (the client look) is left as it is.
- **The owner line shows the law's owners only.** A player's own house is never the law's, so it shows no red hand;
  their lock says whose it is.

## Costs

- `ThiefHints`: twice a second, a 3-block entity query for each player who sneaks with an empty hand and still has
  the hint to see; every two seconds an inventory check for each player still owed the lockpick hint. Both stop
  once the hint is seen.
- `LockSightClient`: one small ask, at most every other tick, only while the crosshair rests on a lockable block it
  knows nothing fresh of (fresh for 10 s, asked again after 2 s). The server answers one ask per player per tick,
  within 10 blocks, in loaded chunks. At most 128 locks are kept; those past 48 blocks are forgotten.
- `PadlockRenderer`: each frame walks the known locks (at most 128) and draws those within 12 blocks that keep the
  player out. It never scans blocks in view.
- Jade: one owner lookup (a few hash reads) and one lock lookup per block looked at; one lift reckoning per mark
  looked at while sneaking empty-handed.

## Co-op

Pickpocketing never targets a player, and players never count as witnesses. A player's lock opens only to its
owner, their team and their house, and no pick starts on it.
