# The watch: guards, fines, the cell, breaking out

Ian, 2026-12-02: "Pickpocketing, lockpicking, and crime mechanics! ... add stores and more NPC interactions", then "we
also need the interaction flows for the player to do them!" This page is the watch lane of [README.md](README.md):
what a town's guards do about a player's heat, and how the player deals with them, step by step, naming the class that
does each step. Code: Exile Commons `law/watch/`; rules in `libs/exile-rules` `crime/WatchRules` (#1427; Doing Time
and Bribery #1501).

Everything the player sees is in the world: a guard's line over their head (`Cue.say`), the guard's talk box (Core
`cue/Talk`), the cell door's clock dial (`Cue.glance`). Nothing is said in chat or on the action bar. Heat, bands,
fines and sentences come from the law ([law.md](law.md)): `Law.standing(level, town, character)`. Players are
characters (`Characters.id`), towns are settlement ids. Nothing here acts on another player or their team: only a
town's guards act, and only on the player whose heat it is.

## The pieces

| Class | What it does |
| --- | --- |
| `law/watch/Watch` | Starts the rest (`init`, from `law/LawInit`). Keeps what a town's guards share: who they hunt (fight on sight), who the jailer called them to. Hints on a band reached; reports a guard's killing. |
| `law/watch/GuardWatch` | One per townsperson, active while they're a guard. About once a second it looks over the players in its town and shadows, stops or fights. Its goal walks and stands; its target goal fights the hunted. |
| `law/watch/Challenge` | A stop: the talk box a wanted player gets, its buttons and what each does. One per player at a time. |
| `law/watch/WatchTalk` | The watch's `TownTopics.Provider`: `holds` the box during a stop; a prisoner's "How long is left?" and "Buy bread". |
| `law/watch/Jail` | The cell: arrest, counting time served, release, breaking out, death and sleep in the cell. |
| `law/watch/Cells` | Finds a town's `CELL` room (else its guardhouse) by its doors, kept a few minutes per town. |
| `law/watch/WatchData` | Saved: sentences being served, bribes per guard (the payroll), towns whose watch stood down for someone. |
| `law/watch/WantedNotices` | The lines a town's board posts: each wanted player and outlaw in the world, with the bounty. |
| `room/RoomType.CELL`, `room/RoomTypeRules` | The cell room type and its rule. |
| `world/TownspersonEntity` | Makes each person's `GuardWatch` and hands it the goals, the AI step, a right-click and the talk box's buttons. |
| rules `crime/WatchRules` | The numbers: each band's response, distances and times, sentence length, escape heat, what each way out costs, the payroll. |

## Who does what, by band

`WatchRules.response(band, hunted, lookingAway)`:

| Band (heat) | A guard who sees you | |
| --- | --- | --- |
| Clean (0) | nothing | |
| Suspect (1+) | shadows you | flow 1 |
| Wanted (4+) | walks up and stops you | flow 2 |
| Outlaw (20+) | shouts, then attacks | flow 3 |
| Hunted (resisted, broke out and seen) | attacks | flows 2.9, 3 |
| Looking away (bribed onto the payroll, or the watch stood down) | nothing | flow 2.6-2.8 |

A guard sees you when you're within 24 blocks, in its town, and `ExileServices.sight().sees(guard, you)` (stealth's
rules). After the jailer calls the watch on an escape, its guards know where you are for a minute, seen or not.

## 1. Suspect: a guard keeps an eye on you

1. `GuardWatch.look` finds you in town with suspect heat and sees you.
2. The guard says one line over its head: "I've got my eye on you." (`Cue.say`, one of three).
3. The Diary writes a hint the first time (trigger `exile_commons:watch`, subject `suspect`).
4. For 30 seconds the guard follows about 7 blocks behind you (`GuardWatch.Follow`, mode SHADOW). It does nothing
   else. The same guard won't shadow you again for 3 minutes.
5. It ends when the time is up, you leave, or your heat changes.

## 2. Wanted: a guard stops you

1. `GuardWatch.look` sees you with wanted heat, and the guard claims the stop (`Challenge.claim`: one guard per player).
2. The guard walks up to you (mode APPROACH). Close (3 blocks) it says "Stop right there!" and the talk box opens on
   "You're wanted here. Settle it now." (`Challenge.open`). The Diary hints the first time (`wanted`). Walking up to a
   guard and right-clicking it does the same at once (`GuardWatch.interact`).
3. The box holds only the stop's buttons (`WatchTalk.holds`), with Close last. Each carries its price in bead icons or
   its chance in percent:
   - **Pay the fine** (bead icons for the fine). `Purse.pay`; the beads go to the town's treasury;
     `Law.clear(FINE_PAID)`. The guard says "Paid in full. You're clear." Short of beads: a "no" cue and "Not without
     the beads."
   - **Hand back the goods, pay half** (shown instead of Pay when you carry goods with this town's mark: the first
     stack's icon, then beads for half the fine). Every stack marked by the town or one of its people is cleaned and
     put in the town's storage (`Jail.confiscate`, `TownStock.put`); `Law.clear(GOODS_RETURNED)`.
   - **Come along: N s in the cell** (only when the town has a cell or guardhouse). Flow 4.
   - **Grease: half the fine** (Bribery 45). Sure; the beads go into the guard's pocket; `Law.clear(BRIBED_GUARD)`;
     counts toward the payroll.
   - **Bribe N%** (bead icons for `Persuasion.bribeCost` of 60% of the fine, less Bribery's discount). Paid first, and
     handed back if refused. Taken: `Law.clear(BRIBED_GUARD)`, counts toward the payroll, trains Bribery. Refused:
     "Keep your beads.", one heat (none with No Hard Feelings), and the button goes.
   - **Threaten N%**. Costs regard with that guard either way (`Persuasion.threatRegard`). Works: that town's watch
     leaves you be for a day (`WatchData.standDown`), trains Intimidation; your heat stays and fades as usual. Fails:
     one heat, the button goes.
   - **"You've got the wrong person" N%**. Works: as a threat that works, trains Lying. Fails: heat equal to the
     severity (`Persuasion.failHeat`, less Lying's `mark_lie_fails`), the button goes.
   - **Walk away.** Flow 2.9.
   Chances are `Persuasion.chance(approach, skill, bonus, 0.5, regard, severity, guard = true)`; severity is
   `WatchRules.severity(heat)`, 1 to 5 (a guard knows the heat, not the crime).
4. Settled any way: the box shows the guard's last line with only Close, and any hunt for you ends.
5. Any heat change that leaves you clean (a witness talked round, a pardon) ends a stop at once (`Watch.changed`).
6. **On the Payroll** (Bribery 70): three bribes or greases to one guard, the last within 7 days, and that guard looks
   away from you (no shadowing, stops or attacks) until 7 days after the last.
7. A threat or lie that works: the town's guards look away from you for one in-game day.
8. Looking away never clears heat; witnesses still carry their reports, and other towns are unaffected.
9. **Walking away.** Pressing Walk away, closing the box, or walking 10 blocks off: the first time the guard warns
   ("Walk away again and the watch will take you by force."), and the box reopens on the warning if you're within
   reach. If you walked off, the guard follows and stops you again when it reaches you. The second time, or if you
   strike the guard, or keep away for 20 seconds after the warning: you resist. Two heat; the guard shouts "Resisting
   the watch! Take them!"; two seconds later every guard of the town who sees you fights you (hunted) for three minutes
   from when a guard last saw you.
10. Walking up to a guard and right-clicking it while hunted gives you up: the fight stops and the stop opens again.

## 3. Outlaw: attacked on sight

1. `GuardWatch.look` sees you with outlaw heat: the guard shouts "Outlaw! Take them!" (once per town per hunt).
2. Two seconds later it attacks, and every guard of the town who sees you attacks too, for as long as they keep seeing
   you and three minutes after (`Watch.hunt`, `GuardWatch.hunt`).
3. Giving yourself up: walk to a guard and right-click it. The stop opens (flow 2) with the outlaw's fine and sentence.
4. Killing a guard is murder: `Watch.onDeath` reports `CrimeKind.MURDER` against the guard with whoever saw you.
5. The Diary hints the first time (`outlaw`).

## 4. The cell

**What a cell is** (`RoomType.CELL`, `RoomTypeRules.cell`): an enclosed room of at most 40 open blocks with a bed, behind
at least three iron bars, or an iron door and one bar. Build one in a town and the watch uses it. A town without one
uses its guardhouse; a town with neither has no "Come along". An outlaw, or a sentence of four minutes or more, goes
to the court's dungeon under its seat town instead, when the realms give the town a court with a seat
([realm.md](realm.md) § The dungeon).

1. **Come along** (`Jail.arrest`): the guard says "Come along, then."; this town's marked goods are taken (as in Hand
   back the goods); a two-second blindness; you're set down inside the cell; its doors shut and get an always-shut
   iron lock owned by the town (`Locks.fit`, not nightly, so the town's own lock rules leave it alone); the sentence
   starts. The Diary hints the first time (`cell`).
2. **The sentence** is `WatchRules.sentenceSeconds`: the charter's seconds for your heat, less Doing Time's
   `doing_time.sentence_length` bonus, a third off with Model Prisoner (Doing Time 20), never under 20 seconds.
3. **Time left**: right-click the cell door (no pick in hand) for a clock dial filling as the sentence is served
   (`Cue.glance`, Gauge TIME). Or ask a guard of the town through the bars: "How long is left?" ("N seconds left.").
4. **Time counts** only while you're online and inside (`Jail.step`, every second). Logging out pauses it. The sentence
   is in real seconds, so sleeping through the night doesn't shorten it.
5. **Sleeping**: the cell's bed passes the night but sets no spawn (`PlayerSetSpawnEvent` cancelled inside the cell).
6. **Dying** in the cell (or anywhere while serving): you wake in the cell again; the sentence goes on.
7. **Commissary** (Doing Time's Old Lag branch): "Buy bread" from a guard of the town, a loaf for 4 beads.
8. You can't break the cell's blocks (a "no" cue), except with **Tunnel** (Doing Time 70): one wall, floor or ceiling
   block a night.
9. **Served**: `Law.clear(SERVED)`; the lock comes off and the door swings open; the jailer (the town's nearest guard
   within 32 blocks) says "Time's up. Out you go."; you get a short pass through the town's night lock on that door;
   Doing Time trains (`exile_commons:serve_time`, 4 XP + 3 an in-game hour served). If someone else is still serving
   in that cell, the door stays locked and you're set down outside it.
10. If your heat is cleared some other way while you serve (a pardon), you go free the same way, without the XP.
11. **The other prisoner** (`law/watch/Inmates`, rules in `InmateRules`; Ian, 2026-12-14: "spawn an NPC prisoner in
    occupied cells"). While a player serves in a cell, online and inside it, the cell holds one more prisoner: a
    townsperson of the keeping town's kind, on no town's books (the town's head count, beds, shops and day never see
    them), keeping within two blocks of the cell's floor spot. Two players held together share the one.
    - **Talk**: use them and they say one of four lines, the next each time. A cellmate with **Cellmate** who hasn't
      had this sentence's rumour gets it then, in the prisoner's voice; unasked, it comes half a minute in.
    - **Yard Rules** (Doing Time's Old Lag branch): when a player with the perk is struck while serving in the cell,
      the prisoner goes for whoever struck them, with fists (2 damage). They let go once the foe is dead or more than
      8 blocks from the cell, never open a door, and stay out of it when the striker is another player serving in
      the same cell who has the perk too.
    - **They go** when the cell empties: the sentence is served, cleared or broken, or the player logs out. They take
      no harm (the town's, like a coach stop's carter). They are never kept: a prisoner that loads from disk (a
      restart, a crash) is dropped as it loads, and one stands up again only while its cell is occupied.

## 5. Breaking out

1. Any way out of the cell before the time is up is breaking out: a picked lock, a pearl, Tunnel, a friend's pickaxe.
2. **Picking the lock** is Core's lockpicking minigame on the town's iron lock. It reports its own crime (`LOCKPICK`
   against the town, with whoever sees you). An iron door doesn't open by hand, so once the lock is picked the cell
   door swings open by itself (`Jail.step`).
3. **Stepping out** of the cell (`Jail.step` finds you outside it, or in another dimension): the sentence ends; heat
   rises by `WatchRules.escapeHeat` (half the heat you were serving, at least 3); the jailer shouts "The prisoner's
   out! Guards!"; for a minute the town's guards know where you are, seen or not (`Watch.call`), and stop or fight you
   by your new band; Doing Time trains (`exile_commons:break_out`, 10 XP). The cell's lock comes off unless someone
   else is still in it.

## 6. Wanted notices

`WantedNotices.lines(level, town)` gives a heading and one line per player in the world who is wanted or an outlaw
there, hottest first: "Name, wanted. Bounty: " and the bounty in coin (`Coins.format`). A player wanted on a court's
warrant rather than the town's own heat reads "Name, wanted by the Barony of X" ([realm.md](realm.md)). The reeve
board in Exile Legends posts them under its relief asks, with or without a reeve (`ReeveHooks.read`). Players who are
offline aren't listed: the law keeps heat by player, not by town.

## Decisions

- **A cell, else the guardhouse, else no cell.** Lean: no new block. A cell is a room players and towns already build
  (bars, a door, a bed). Without either, the stop settles by beads, goods or talk.
- **Real seconds, online and inside.** Sentences are short (a minute or two for wanted heat), so they're served, not
  slept off; logging out pauses rather than serving offline, so the cell is never skipped.
- **Dying doesn't end a sentence; the cell bed sets no spawn.** Otherwise death would be the free way out.
- **Two warnings' worth of fair play.** A stop always warns before the guards turn, and resisting has a two-second
  shout before the first blow. Outlaws hear the shout too.
- **The stop holds the box.** `WatchTalk.holds` makes any talk box with that guard show only the stop's buttons, as
  lane 4's witnesses do. The stop's own box opens and refreshes through `Challenge` with `Talk.open`, and
  `TownspersonEntity` hands the guard's right-click and button presses to `GuardWatch` first: `TownTalk.choose` never
  passes Close to providers and refuses players a townsperson won't talk to, and a stop must hear Close (walking away)
  and must open even for a guard who dislikes you.
- **Persuasion trains as with witnesses.** A guard bribed, threatened or lied to credits lane 4's acts
  (`exile_commons:talk_bribe`, `talk_threaten`, `talk_lie`, level = severity).
- **Guard deaths are reported here.** Nothing else reports a townsperson's killing; if the law comes to report every
  townsperson's death, `Watch.onDeath` goes.

## Unlocks

Wired: Doing Time's `sentence_length` bonus, Model Prisoner (20), Tunnel (70), Commissary; Bribery's Grease (45) and On
the Payroll (70); No Hard Feelings, `coin_bribe_needs`, `chance_bribe_taken`; Intimidation's `chance_threat_works`,
`standing_lost_threats`; Lying's `chance_lie_believed`, `mark_lie_fails`.

Also wired (#1501): Cellmate, Yard Rules, File in a Cake and Connections (`Jail`, `Inmates`); Bribery's IOU, Wave
Through and Bought (`law/CrimePerks`).

Also wired (#1501, 2026-12-15): Shiv (45: crouch-use the cell's bed, one blade a sentence) and Escape Artist (99: the
lock gives at each dawn after the first night; walking out is still a breakout), both in `Jail`.

Not yet: `dig_speed_improvised`; Bribery's Friends in High Places (no pardon petitions or court days). Read the Room is moot: every chance is on its button.

## Tests

- `WatchRulesTest` (JUnit): each band's response, sentences and their floor, escape heat, what each way out costs,
  severity, the payroll, the countdown.
- `CellRoomTest` (JUnit): a barred room with a bed is a cell; without bars, or too big, it's a bedroom; no bed, no cell.
- `WatchGameTest` (GameTest): a guard stops a wanted player; paying the fine at the stop clears the heat; coming along
  and serving the sentence clears it and opens the door; a forged paper at the stop; an occupied cell holds one other
  prisoner, who sides with a struck cellmate only with Yard Rules and is gone when the sentence is served.
- `InmateRulesTest` (JUnit): when a cell has its prisoner, whom Yard Rules turns them on, how far they follow, their lines.
- `DungeonGameTest` (GameTest, written, not run yet): a court's warrant, its dungeon served and broken out of
  ([realm.md](realm.md)).
