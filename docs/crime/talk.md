# Talk: witnesses, gifts, the law here, who trades

Ian, 2026-12-02: "add stores and more NPC interactions", then "we also need the interaction flows for the player to do
them!" This page is the talk lane of [README.md](README.md): every way a player deals with a townsperson about the law,
and the everyday asks that go with it, as the player meets them. Each flow is numbered steps naming the class that
does the step. Code: Exile Commons `law/talk/` (#1810, #1427, #1501 Bribery, Intimidation, Lying).

All of it happens in the townsperson's talk box (Core `cue/Talk`, Commons `world/TownTalk`): a plain use (right-click)
on a townsperson opens it. Buttons carry icons (beads for a price, the held item) and a figure (a chance in percent).
Nothing is said in chat or the action bar. Close is always the last button; number keys pick buttons.

## The pieces

| Class | What it does |
| --- | --- |
| `law/talk/LawTalk` | One `TownTopics.Provider` (button ids `talk.*`) and a `Marks` source; `init` registers both. |
| `law/talk/Ask` | One moment of talk: player, character id, townsperson, their town; regard, skill reads, bead icons. |
| `law/talk/Witness` | A witness's held box: the accusation, Bribe, Threaten, "You saw nothing", a favour, Give it back. |
| `law/talk/LawHere` | "The law here": the town's charter and your standing as a posted page (`Cue.read`). |
| `law/talk/Trades` | "Who trades in this?": names and marks who buys and sells what you hold; the fence for marked goods. |
| `law/talk/Amends` | "Give it back" (stolen goods to their owner) and "Make amends" (pay back regard you cost them). |
| `law/talk/TalkLines` | Every lang key the talk builds (`exile_commons.law_talk.*`), for `TalkLinesTest`. |
| `world/TownTopics` | `Provider.holds`: a provider may hold the box (open on its line, show only its buttons). `speaker` finds a townsperson's town and ledger entry. |
| `world/TownTalk` | Opens on the holder's line when one holds the box; drops buttons from before it was held. |
| rules `crime/Persuasion` | The numbers: chances, witness price, bribe discount, failure heat, threat regard, amends price. |
| `act_xp/talk.json` (Core data) | XP for a bribe, threat or lie that works: 4 + 4 a severity (lie 4 + 5). |

## 1. Stop the witness

A seen crime is a report (`Law.Pending`) a witness carries to the watch after a while (README step 3). Until it is due,
the player can talk them out of it.

1. **Find them.** The witness wears a red "!" and says they saw it (the law core, lane 1). "The law here" on any
   townsperson counts the witnesses still on their way to the watch (flow 3).
2. **Open the box.** Plain use on the witness. `TownTalk.greet` asks `TownTopics.held`; `LawTalk`'s provider holds
   the box while `Law.pending(witness, you)` is not empty (`Witness.Case.of`), so the box opens on their accusation
   (`Witness.holdLine`): one line per crime kind (`accuse.<kind>`), or "I think it was you" when they saw it dimly
   (certainty under 0.7). Only the witness buttons show (`Witness.options`); shop, chat and the rest come back once
   the report is gone. With several reports the case is the gravest crime, the clearest look and the goods' total.
3. **The buttons**, each once per case:
   - **Bribe 64%** with the price in beads. Below Bribery 20 (Read the Room) it shows one bead of the price's size
     (a garnet, a topaz...) instead of the full price. Price: `Persuasion.witnessPrice` (10 x severity squared + half
     the goods' worth) less `bribeCost`'s discount (level and `bribery.coin_bribe_needs`).
   - **Threaten 40%**.
   - **"You saw nothing" 22%**: a lie, worse the clearer they saw. From Lying 20 (Poker Face) the button also shows how
     sure they are.
   - **"Keep this between us"**: only when they trust you (regard 60 or more). Certain.
   - **Give it back** with the goods' icon: only while you hold goods marked as theirs or their town's (flow 5).
4. **Press one** (`Witness.press`). The chance is read again at the press (`Witness.chance`), then one roll:
   - **Bribe**: the beads are paid first (`Purse.pay`: purse, then loose beads). Can't pay: a knock (`Cue.no`) and
     "Not without the beads", nothing spent. Taken: `Law.silence(BRIBED)`, Bribery XP, a coin set-down sound. Refused:
     the beads come back, the bribe is spent, and +1 heat with the town (none with No Hard Feelings).
   - **Threaten**: costs 15 regard with them whether it works or not (less `intimidation.standing_lost_threats`).
     Works: `Law.silence(SCARED_OFF)`, Intimidation XP. Fails: spent, +1 heat.
   - **Lie**: works: `Law.silence(TALKED_ROUND)`, Lying XP. Fails: spent, + the crime's severity in heat (less
     `lying.mark_lie_fails`).
   - **Favour**: `Law.silence(BEFRIENDED)`, 10 regard spent.
   A silence that drops nothing (the report reached the watch a moment ago) says "Too late" and refunds a bribe.
5. **How it ends.** Worked: their line ("What crime? I saw nothing.") with their everyday buttons back. Failed: their
   line ("I know what I saw.") with the ways still open. When every way has failed (and no favour or goods are left):
   "I'm done talking. I'm off to the watch." with only Close; the report goes at its due time. A new crime they see
   starts a new case with every way open again.

The failed ways are remembered in memory (`Witness.TRIED`, by the case's gravest report), so a server restart opens
them again. Players are never witnesses or offenders' victims here: only townsfolk are talked round.

## 2. Gifts

Gifts are Exile Legends' (`folk/FolkHooks.onInteract`); the talk lane adds no second gift.

1. Hold something the townsperson likes (their liked food, or their liked material's tag) and use them.
2. Legends takes one, they thank you in a speech bubble with hearts, and their regard rises
   (`Relationship.Event.LIKED_GIFT`, +5). Once a day each (`FolkRules.gift`); a second that day is kept by you
   ("You've been more than kind today").
3. With anything they don't like in hand, the use opens the talk box as usual.

How it meets the law: regard is the witness's "Keep this between us" (60+), adds to bribe and lie chances, and a
friend (25+) is the one who points you at the fence and who vouches for you (Lying's Alibi).

## 3. The law here

1. Any townsperson's box has **The law here** (`LawHere.option`).
2. Press it: the box gives way to a posted page (`LawHere.read`, `Cue.read`):
   - the town's name and its temper ("Ashford: strict law");
   - each crime it counts, gravest first, with its icon and the heat one count adds ("✋ Theft  3 heat"), from
     `Law.charter` and `Heat.of`;
   - the crimes it doesn't count ("Not crimes here: ⌂ Trespass, ⚓ Smuggling");
   - what heat costs ("Each heat: 25g bounty, 8s in a cell");
   - your standing (`Law.standing`): the band's icon and name, heat, bounty and fine ("You: ⚑ Wanted, 6 heat.
     Bounty 150g, fine 75g"), or "You: ✔ Clean";
   - "Witnesses on their way to the watch: 2" while any report here is still pending.
3. Close the page to go back to play.

## 4. Who trades in this?

1. Hold an item and open anyone's box: **Who trades in this?** shows with the item's icon (`Trades.option`).
2. Press it (`Trades.ask`):
   - **Honest goods.** Everyone in their town who is in the world and keeps a shop is read (`TownShop.keeps`, then
     `TownShop.open` priced for you; read only). Up to three buyers and three sellers each wear a "?" for a minute
     (`Trades.mark`, a `Marks` source) and get a ghost of the item over their head (`Cue.show`). The line names the
     first of each: "Mara buys that, and Hale sells it." If only the speaker deals in it: "I deal in that myself."
     Nobody: "Nobody here deals in that."
   - **Marked goods** (`Law.stolen`). A guard: "Marked goods? Hand those in." No fence in town
     (`Fences.fenceIn`): "Nobody here buys marked goods." The speaker is the fence: "Let's see it, then." A friend
     (regard 25+) names the fence and marks them; anyone else: "Nobody honest will buy it." A fence not in the world
     now: "Not about just now."
3. Walk to the marked person and use them; their Shop is in their box (stores lane).

## 5. Give it back

1. Hold goods marked as taken from this townsperson or their town (`Law.stolenFrom`). **Give it back** shows with
   their icon (`Amends.returnOption`), in a witness's held box too.
2. Press it (`Amends.giveBack`): the stack leaves your hand, unmarked (`Law.launder`), into the town's stores
   (`TownStock.put`; what doesn't fit is theirs to keep); +10 regard.
3. If they hold a report against you about these goods (the case's victim is them or their town), they drop it
   (`Law.silence(TALKED_ROUND)`): "That's mine! We'll say no more about it." Otherwise: "That's mine. Thank you."

## 6. Make amends

1. When a townsperson thinks less of you than they did at first (a threat, a theft they saw), **Make amends** shows
   with its price in beads (`Amends.amendsOption`): 4 garnets a point of regard lost (`Persuasion.amendsCost`).
   It never shows for prejudice alone: only after something has passed between you.
2. Press it (`Amends.makeAmends`): the price goes to the town's treasury and their regard returns to their first
   impression. "All right. We're square." Can't pay: a knock and "Not without the beads".

## The skills

Wired here:

| Skill | Wired | How |
| --- | --- | --- |
| Bribery | bonuses `chance_bribe_taken`, `coin_bribe_needs`; Read the Room (20); No Hard Feelings (15); Hush Money (50) | price shown; a refused bribe adds no heat; a taken bribe also silences every other witness to the same crimes |
| Intimidation | bonuses `chance_threat_works`, `standing_lost_threats`; Knuckle Crack (15) | +0.10 chance at raw light 7 or less |
| Lying | bonuses `chance_lie_believed`, `mark_lie_fails`; Poker Face (20); Alibi (45, the townsperson half); Straight Face (99) | certainty shown; a friendly townsperson within 8 blocks halves it; once a day a lie is told as if unseen |

Not wired (each needs more than the talk box; open as issues):

- Bribery: IOU (30, debt tracking), Grease (45), On the Payroll (70), Wave Through (70), Bought (90), Friends in High
  Places (99): the watch, gates and courts.
- Intimidation: Loom (20) is unclear beside Threaten itself (a design call). Shakedown (45) and Protection (99) are
  buttons on anyone who keeps a shop, and Make an Example (70) acts at a kill (#1501, 2026-12-15: `law/CrimePerks`,
  `Leverage`); Good Cop, Leave Town and Bogeyman are wired there too, Warning Shot in Core.
- Lying: Alibi's groupmate half. Wrong Guy (70) is wired at report time (`LawPerks.wrongGuy`). Wasn't Me, Lost My Way, Seeds of
  Doubt, Tall Tale and Word of Honour are wired (#2629: `law/LawPerks`, `law/talk/WaysOut`, `Witnesses.report`).
- Gift Giving: a liked gift to a townsperson trains nothing yet, and Wish List (45) has no hook.

## Decisions (lean calls, 2026-12-02)

- **A witness holds the box.** While they hold a report, their box shows only the ways out. One focused box beats a
  fifth button among fifteen. `TownTopics.Provider.holds` lets the watch's guards do the same.
- **Failure is heat now, not a faster report.** The contract has no "hurry"; a failed attempt is told too, so it adds
  heat at once (`Law.addHeat`, no cause): 1 for a bribe or a threat, the crime's severity for a lie.
- **Each way once a case**, so the chance on the button is the chance; no re-rolling by closing and reopening.
- **A bribe is paid on the roll and returned on a no**: nothing is lost to a refusal but the heat.
- **Below Read the Room** the bribe shows one bead of the price's size, not nothing: the player can tell a few
  garnets from a sapphire, and the skill sharpens it to the figure.
- **The chance is a figure in the label.** The talk box draws only item icons, and no item reads as "odds".
- **Pointing uses the "?" mark** (`Marks.Mark.READY`, "they'll take what you hold") for a minute, since buyers already
  wear the shop coin.
- **Favours and amends** use regard, which gifts raise: the gift system stays Legends' and pays off here.
