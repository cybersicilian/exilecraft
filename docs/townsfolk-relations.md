# Townsfolk relations and the stories that grow from them

Ian, 2026-12-17: "I would also like NPCs to have relations, and facilitate emergent story telling", and "We also need to
improve dialogue, quests, NPC interactions and AI". Friends, rivals, couples, masters and apprentices, families,
weddings and funerals were already in Exile Legends (`folk/`, `family/`). What was missing: **why** two people are what
they are, ties that **change**, and anything **coming of it**. Code: Legends `tale/`; rules in `TaleRules`, pure.

## Rules

- **Nothing is scripted.** A tale opens only on something that happened: a quarrel, a fight, a day at the market without
  coin, a couple taking up together, a raid, a death.
- **It can come out more than one way**, by who the two are (traits' warmth) and by what is done about it.
- **Everything said is true.** Names, sums and causes come from the tale. Loans are real coin out of real purses.
- **One pass a town a day.** Nothing ticks; at most six tales go on in a town, and at most one a day opens from
  ties or the market. Written for towns of 50.

## Ties remember why

`Tie.why` (the same trade, the same roof, a quarrel, the raid, a debt paid...) shows on the parchment behind the talk
button "Who are your people?", which now opens for anyone with a tie, not only for those with family.

- A newcomer is a resident's brother or sister one time in four (`Kinships.arrive`): same species, same family name.
- A child left with no parent is taken in by kin, else by a friend of the dead (`Kinships.orphans`).
- Close kin no longer become couples.
- An easy friendship (from about town or work) may lapse after 40 days; one that a deed made does not.

## Tales

| Tale | Opens when | Comes out as |
| --- | --- | --- |
| Feud | two who never got on have words; a black-mood quarrel; a fistfight; a friend hoped for the one who took up with another; a loan gone sour; a death held against the watch; a master outdone by their apprentice | made up by themselves, by a raid lived through together, by a match between the families, or by a player; or it draws in a friend or kin a side, breaks out in the street, and goes cold after 48 days |
| Debt | someone turned away at the market has a friend or kin with coin to spare | paid back when they can; let off by kin or a kind lender after 12 days; else a feud |
| Blame | someone is slain while the town has a watch: the closest to them blames one of it | forgiven once the dead are laid to rest or have a stone, or after 8 days by a kind mourner; else a feud |
| Vow | a master dies before their apprentice is as good | kept on the day the apprentice reaches the master's level |

## Errands out of a tale

`TaleAsks` (pure) says what someone in a tale wants; `TaleErrands` is its `Asks.Source` (mark over the head, stars, quest
tracker). They are asked in talk: the same button hands the goods over, or says what is wanted and puts it on the tracker.

| Tale | Asked for | Comes of it |
| --- | --- | --- |
| Feud, hot (heat 7 and up) when the first side agreed | 3 of what the first side makes (40 copper a unit at most), else drink; asked only of the character making the peace | the feud ends |
| Blame | 4 drink for the wake | the watch is forgiven, so no feud comes of it |
| Vow | what the apprentice's trade works most of (4 to 16, by their level), or a tool for work of the land | they gain a level; asked again after 4 days until the vow is kept |

A wake and a vow pay from the asker's purse by the errand's stars. Takers are kept in the tale, so an errand leaves every
tracker when the tale ends. Marks are read once a second for each person near a player: someone in no tale costs one pass
over the open tales and nothing else.

## Where a player meets them

- **Talk box:** one button on either of the two, worded for what it does. Feud: ask them to make peace; both must be
  asked by the same character, and each must trust them (friendly regard once the feud is hot). Debt: pay it, with the sum on the
  button. Blame and vow: what would settle it.
- **Quest tracker:** peace half made, with whom to speak to next.
- **Notice board:** Bad Blood, Money Owed, Peace Made; two at most.
- **In the street:** two who stop to talk speak about what is between them; friends pass on the town's newest tale.
- **News:** every other townsperson, by the day, tells the town's newest tale.
- **Chronicle:** each turn (`tale_*`), so books, memorials and the storyteller can use it. A feud in the open also
  brings a player the quarrel letter, and mediating by that letter ends the feud.

It lives in the world's own save, so the realm history database being out of date does not affect it.
