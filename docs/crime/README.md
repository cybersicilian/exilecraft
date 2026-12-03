# Crime and law: how a player does it

Ian, 2026-12-02: "Pickpocketing, lockpicking, and crime mechanics! ... add stores and more NPC interactions", then
"we also need the interaction flows for the player to do them!"

Stealth (#1429), pickpocketing (#1430) and lockpicking (#1431) are built in Exile Core and report crimes through
`api/CrimeAccess`. Until this wave nothing answered those reports. The law (#1427, docs/realms.md § R10) lives in
Exile Commons `law/`, and this folder describes each part as the **player** meets it: what they see, what they
press, what happens, and how it ends. Every step is a click, a key or an in-world cue (README rule 4, fewer clicks).
No step is text in chat or the action bar.

| Part | Doc | Code | Issue |
| --- | --- | --- | --- |
| The law: ownership, witnesses, heat, bounties, charters | [law.md](law.md) | Commons `law/` | #1427 |
| The watch: guards, fines, the cell, breaking out | [watch.md](watch.md) | Commons `law/watch/` | #1427, #1501 (Doing Time) |
| Stores and fences: stolen goods, the fence, the locksmith, finding things in a shop | [stores.md](stores.md) | Commons `law/fence/`, `world/TownShop`, Core `shop/` | #1447, #1752, #1801, #1501 (Fencing) |
| Talk: witnesses, gifts, asking about the law | [talk.md](talk.md) | Commons `law/talk/` | #1810, #1501 (Bribery, Intimidation, Lying) |
| The thief's tools: pickpocketing and lockpicking, start to finish | [thief.md](thief.md) | Core `pickpocket/`, `lockpick/` | #1430, #1431, #1449 |
| The law above a town: courts, warrants, stars, the dungeon, bounty hunters | [realm.md](realm.md) | rules `crime/RealmLaw`, Commons `law/Courts`, `law/watch/Dungeon`, Legends `realm/RealmCourts`, `realm/law/` | #1427 |

## The shared contract (2026-12-02)

Pure rules in `libs/exile-rules` `crime/`: `CrimeKind`, `Crime`, `Charter` (one holding's law and its `Temper`),
`Heat` (points, bands, fade, bounty, fine, sentence), `Standing`, `LawEnds` (`Silence`, `Clearance`), `Persuasion`
(bribe, threaten, lie). In Commons, `law/Law` is the one face the watch, fences and talk use; `law/LawInit` starts
each part. Players are named by character id (`Characters.id`), towns by settlement id.

## One crime, end to end

1. **See what is owned.** Looking at an owned door, chest or bed shows its owner's name with a red hand on the
   crosshair. An owned container's screen names its owner and marks the take as theft. Nothing asks for a
   confirmation: taking is one click, as it is anywhere else.
2. **Do it.** Take from an owned chest, lift from a pocket (sneak behind them, empty hand, use), or pick a lock
   (lockpick in hand, use the lock). See [thief.md](thief.md).
3. **Seen or not.** Anyone who saw it gets a red "!" over their head and says so. A witness carries the report to
   the law after a short while. Unseen, it is only a missing item: the owner holds a grudge against "a thief".
4. **Stop the witness.** Before they get there, talk to them: bribe (the price shows), threaten, or tell them they
   saw nothing. Each is one button with its chance shown as an icon and a figure. See [talk.md](talk.md).
5. **Heat.** A carried report becomes heat with that town, by the town's charter, and half of it reaches the town's
   lord, a quarter their liege, an eighth the crown: a big enough crime is a warrant in every town under that court.
   The location banner shows your wanted stars where you stand; the town's notice board carries your bounty. See
   [realm.md](realm.md).
6. **The watch.** Suspect: a guard keeps an eye on you. Wanted: a guard stops you and opens their box: pay the fine,
   hand back the goods, come along, or try your luck. Outlaw: they attack on sight. See [watch.md](watch.md).
7. **The cell, or the dungeon.** Come along, serve your time (Doing Time trains), and walk out clean, minus the stolen
   goods. Or pick the cell door and run, which is another crime. Outlaws and long sentences go to the court's dungeon
   under its seat town; on open land a court's outlaw has bounty hunters after them.
8. **Sell it.** Honest shops won't buy marked goods. A fence will, at a cut. See [stores.md](stores.md).
9. **It fades.** Heat drops each quiet day. Players are never the law's victims: none of this acts on another
   player or their team.
