# Niche skills: wave 5 (crime)

**Kept (Ian, 2026-12-01):** all sixteen below, and the two new crime kinds by default. Building them is [#1501](https://github.com/cybersicilian/exilecraft/issues/1501).

**Built (2026-12-01):** the five that need no law train from their acts: Looting, Plundering, Grave Robbing, Arson
and Bounty Hunting (Exile Core `event/CrimeActs`, `exile/act_xp/crime.json`; Legends credits Bounty Hunting and
names its raid leaders' camps). Their unlocks, perks and bonus stats followed the same day (`crime/`: Looting, Stores, Graves, Arson, Bounty), except the pieces that wait on something the pack doesn't have yet: the law's board, ownership and jail (#1427) for Bounty Hunting's posters, Bring Them In, Manacles, Retainer and bounty coin, Grave Robbing's Fill It In and Arson's Not Me; the still's ethanol and a tailored sack for Firebomb, Fuse Trail and Plunder Sack, with their bonuses ([#1552](https://github.com/cybersicilian/exilecraft/issues/1552)); and Legends' factions, sieges and artifacts for First Pick, Trophy, Dread Name, Heirloom, Barrow King, Trail, Stakeout and Description ([#1553](https://github.com/cybersicilian/exilecraft/issues/1553)). The other eleven skills wait on the law.

**Built (2026-12-13, #1501; not compiled):** the branch perks that had only a generic stand-in now act through the
law: Highway Robbery's five and its four unlocks (Legends `roads/RoadAgent`, `roads/HoldUp`); Burglary's Soft Landing,
Make Yourself at Home, Swap and Ghost, with Soft Soles and Clean Getaway, and Grave Robbing's Fill It In (Commons
`law/Burglar`); Rustling's Horse Thief and Long Rope, with Sweet Talk and Cattle Drive (`law/Rustling`); Bribery's IOU,
Wave Through and Bought and Intimidation's Good Cop, Leave Town and Bogeyman (`law/CrimePerks`, `law/talk/Leverage`);
Doing Time's Cellmate, File in a Cake and Connections (`law/watch/Jail`); Bounty Hunting's Manacles (Core
`crime/Bounty`). The bonuses for cargo handed over, speed leading animals and tolls are read. Still stand-ins, each
waiting on a system the pack lacks: Tax Evasion's Cash Only (no market fee) and Charitable Foundation (no chapterhouse
gifts), Doing Time's Yard Rules (no other prisoners), Bounty Hunting's Retainer and the bounty-coin bonus (towns post no
bounties). The defaults taken are in `DESIGN-CALLS.md` (crime niche perks, #1501).

Ian, 2026-12-01: "Let's imagine some more skills to add! Looting, Plundering, Arson, various crime related ones."
The rules, format, bar and touchstone (Dungeon Crawler Carl) are the same as [wave 1](skills-niche.md). Each skill
has a discovery line, an action and the event that trains it, unlocks at 20, 45, 70 and 99, one branch of five verbs
at 15 to 90, and a flat bonus. Nothing adds work to a tick: every check runs once, at the action (a take, a lighting,
a sale, a bribe), or on a tick that already runs (the stamina tick, the world turn). Node names are placeholders.

These sit on the crime system Ian set up the same day ([realms.md](../realms.md) § R10): `CrimeKind` and `Crime` in
`libs/exile-rules` `crime/`, `Sight` (built, #1429) and `CrimeAccess` in Exile Core, and the law in Commons (#1427:
ownership, witnesses, marks, bounties, guards, jail, fences). Each skill says what it reports.

**Already taken, so not here:** Pickpocketing (the living, #1430), Lockpicking (opening locks, #1431, on its
branch), the Rogue's Stealth meter (#1429), Vandalism (smashing structure pots and windows), Rummaging (first opening
of loot chests), Disguise (mob heads), Undertaking (a friend's grave), Trapfinding.

**Co-op holds** (the server is co-op, R10): none of these acts on a player. No robbing, burning, rustling or
bribing your way past another player; ownership by a player (or their team) means the skill doesn't train and
nothing is reported.

Hooks it leans on that exist: `Sight.noticed` and `witnesses`; Lootr's open event; Legends' named raider who escapes
and comes back (`raids/RaidManager`) and invasions; the Hollowed's camps and crypts, D&T's crypt; the Wreckers and
the Ice Maze's ships; Via Romana roads and Commons' caravans (Caravaneering); the still's ethanol (#1082); Carry
On; the stamina tick. Hooks it needs from the law (#1427): `ownerOf`, marks, guards and their search, the fence,
the jail and its sentence timer, the town board. From the realms: the war table and the sack (R5), bans and tolls
(R2, R3), pardons (R2), titles (R8), rumours (R6), artifacts (R9).

## Taking

### Looting

- **Line:** "New skill: Looting. Finders keepers."
- **Trained by:** searching a fallen foe: sneak-use the spot where a raider, illager, pirate or other armed humanoid
  you or your group killed fell, within 30 seconds (each player keeps its last few kill spots in a short list, checked
  on use and never ticked). Hold the search a moment (a second and a half); it rolls that family's pockets table, the
  one Pickpocketing fills its pockets from (ammunition, coin, a scrap), else its drops once more. Not containers
  (Rummaging), not the living (Pickpocketing), not graves (Grave Robbing). Searching a townsperson you killed reports
  THEFT on top of the MURDER.
- **Unlocks:** 20 Turn Out Their Pockets: a search also takes what its pockets still held, what no pickpocket lifted,
  coin and all. 45 Strip the Fallen: search a body once more and take its weapon or one worn piece whole, at its wear.
  70 Battlefield: after a raid or invasion, every raider that fell within 32 blocks of you can be searched for five
  minutes, whoever felled it. 99 Boss Pockets: a boss's body can be searched once, for one more roll of its drops.
- **Branch, Scavenger:** 15 Quick Hands (a search takes half the time) · 30 Keys and Notes (a fallen captain always
  carries a map to a hostile camp) · 50 Ammo Belt (ammunition you find tops up the quiver or pouch slot already
  holding it) · 70 Share the Spoils (a search rolls once more for each groupmate within 8 blocks, each roll to its own
  player) · 90 Vulture (the first body after each fight gives its best roll).
- **Bonus:** +30% pocket rolls; −50% search time.

### Plundering

- **Line:** "New skill: Plundering. Yo ho, et cetera."
- **Trained by:** carrying goods off from an enemy's stores: a Hollowed or faction camp's chests, a Wreckers or Ice
  Maze ship's hold, or the stores of a town your side sacked in a war you fought in (R5). Trained on the take from a
  container whose owner is a hostile faction or a holding at war with your house (`ownerOf` and the war table, read
  once at the take), more for its coin value. Lawful in war. The same take from a holding at peace is THEFT and
  trains Burglary instead. A Lootr chest in a camp trains Rummaging as well.
- **Unlocks:** 20 Weigh the Hoard: rap a camp's store and a dial over it shows its worth in coin before you open it.
  45 Plunder Sack: a sack (made at the tailor's) that holds a chest's worth and slows you while it's full. 70
  Strongbox: a camp's or ship's store lifts whole in your arms however heavy (Carry On's carry), to open at home; the
  lift is plunder. 99 First Pick: when a raid leader has fallen, the store in its camp holds one find more for you.
- **Branch, Raider:** 15 Grab and Go (open a camp's store with foes near and what fits tips straight into your pack) ·
  30 Load Up (plunder taken beside your chest boat, chest minecart or pack animal goes straight into it) · 50 Divide
  the Spoils (plunder you carry off splits evenly with groupmates within 16 blocks) · 70 Trophy (take a camp's
  banner; while it hangs in your town, that faction is drawn against it half as often) · 90 Dread Name (a faction you've
  plundered three times abandons a camp when you ride up, leaving its stores).
- **Bonus:** +30% plunder in a store; −30% slow from a full sack.

### Highway Robbery

- **Line:** "New skill: Highway Robbery. Stand and deliver. Please."
- **Trained by:** a traveller handing over goods at weapon-point on a road: hold a drawn weapon on a caravan, a
  travelling merchant or a pilgrim on a Via Romana road for three seconds (use-on-entity, one check of your gear and
  group against its escort). It hands over part of its cargo, or its escort fights. Reports THEFT, and ASSAULT if
  anyone is hurt. Standing drops with both realms on the link (R3: "banditry is a road").
- **Unlocks:** 20 Size Them Up: see what a caravan carries and how many ride as its escort. 45 Roadblock: a log or a
  cart across a Via Romana road halts the next caravan there. 70 Masked: with a bandana over your face, witnesses
  report "a highwayman" and the mark carries no name. 99 Gentleman Thief: a robbery with no blood gives up the best
  crate, and its people remember you fondly (no grudge).
- **Branch, Road Agent:** 15 Lie in Wait (crouched by a road, you hear caravans coming from 64 blocks) · 30 Spook
  the Horses (a shot over a caravan scatters its pack animals and their loads) · 50 Toll Collector (put up your own
  toll sign on a road; caravans pay a little rather than risk it) · 70 Over the Hedge (a pursuing escort loses your
  trail once you leave the road) · 90 Legend of the Road (your mask gets a name in the rumours; that region's
  caravans hand over without a fight, but ride with twice the escort).
- **Built (2026-12-15, not compiled):** the escort half. Where a masked Legend's hold-up was named, the roads within
  1,024 blocks are feared for seven days (`RoadRules`, `RoadAgent.named`): whoever is put on the road there walks
  with twice the company, and a lone peddler with one rider. Kept in memory; a restart forgets.
- **Bonus:** +30% cargo handed over; −30% grudge and standing lost for a robbery without blood.

### Burglary

- **Line:** "New skill: Burglary. Wipe your feet."
- **Trained by:** taking an owned item from an owned room or container with nobody seeing (one `Sight.witnesses`
  check at the take, more for value). Lockpicking gets you in; Burglary is the taking and the getting out. Seen, it
  reports THEFT.
- **Unlocks:** 20 Case the Joint: look at a house from outside and learn its owners' hours (when they sleep, work and
  go out). 45 Soft Soles: inside an owned room your steps make no sound and wake no sleeper. 70 Clean Getaway: leave
  by a window and the theft can't be pinned on you unless someone saw you inside. 99 Heist: once a season, a house's
  treasury strongbox in its hall can be cracked while its guards walk their rounds.
- **Branch, Cat Burglar:** 15 Soft Landing (a drop of four blocks makes no noise and does no harm) · 30 Make
  Yourself at Home (eat from a stranger's larder and nap in their bed, unnoticed) · 50 Swap (leave a worthless copy
  where the item was; the owner notices a day late) · 70 Window Work (lift a pane out and set it back without a
  trace) · 90 Ghost (a room you leave unseen shows nothing missing until the next dawn).
- **Not built, and what each lacks:** Case the Joint: townsfolk keep no hours of their own to read (their day is
  goal priorities off the town clock) and a house names no household. Heist: there is no strongbox block in a hall
  and no guard round to time; a town's treasury is a number on its market.
- **Bonus:** −30% detection range inside owned rooms; −30% noise from doors and containers you open.

### Rustling

- **Line:** "New skill: Rustling. The cow came willingly."
- **Trained by:** leading an owned animal (a town pen's livestock, a lord's horse, a stable's mount) off its owner's
  land on a lead (checked once, when you cross the settlement's bounds with it). Reports THEFT if seen.
- **Unlocks:** 20 Sweet Talk: an owned animal follows you with no lead while you hold its food. 45 Rebrand: shear,
  dye or re-collar a rustled animal and it loses its owner's mark. 70 Stampede: spook a pen and its animals scatter,
  the town busy rounding them up while you take one. 99 Cattle Drive: drive a herd of up to ten as one on a lead.
- **Branch, Drover:** 15 Quiet Gate (a pen gate you open and shut makes no sound) · 30 Hush (an animal on your lead
  makes no noise) · 50 Hide in the Herd (crouched among animals, you're unseen) · 70 Horse Thief (pull a raider off
  its horse and ride away on it) · 90 Long Rope (lead five animals at once).
- **Built (2026-12-15, not compiled):** Rebrand is done in the pen, before the animal leaves: shears or a dye on a
  town's animal mark it over and it is the rustler's; seen, that is the theft. Stampede: a shot landing within 5
  blocks of a town's animals scatters every animal within 10, and for a minute the first one that rustler leads off
  that town's ground is not missed (`law/Rustling`, `CrimeUnlocks`).
- **Bonus:** +30% speed leading animals; −30% noise from them.

### Grave Robbing

- **Line:** "New skill: Grave Robbing. Respect the dead. Rob them anyway."
- **Trained by:** taking grave goods from a crypt's, a tomb's or a graveyard's coffins and chests (D&T's crypts and
  graveyards, Trek's graveyard and pyramids, the desert pyramid, YUNG's zombie dungeon: `#exile_core:niche/crypts`;
  and every Exile Legends delve, whose graves and hoard hold the history's goods, #1553),
  the first take from each. A townsperson's grave in a town's graveyard joins it if Commons buries its dead. A
  friend's GraveStone grave stays Undertaking's. A town's grave reports VANDALISM, and the dead's kin hold a grudge. A
  cursed grave good trains Cursed too. One time in three, less the bonus, a robbed grave wakes its dead beside it: a
  husk in the desert, a stray in the cold, else a zombie or a skeleton.
- **Unlocks:** 20 Fresh Earth: opening a grave marks the others near that still hold goods (a puff of dust). 45
  Heirloom: opening a grave in a tomb shows where a lost heirloom lies in it (R9). 70 Hush Now: what a grave you rob
  wakes stays down. 99 Barrow King: a tomb lord's room opens without waking its dead.
- **Branch, Resurrection Man:** 15 Quiet Spade (digging or brushing in a crypt makes no vibration) · 30 Witching Hour
  (grave goods roll better after midnight) · 50 Fill It In (a grave you fill back in looks untouched: no grudge, no
  report) · 70 Restless Help (a grave you rob at night raises its occupant to fight beside you for a minute) · 90 Let
  Them Lie (a crypt's spawners raise nothing while you're near).
- **Bonus:** +30% grave goods; −50% chance a robbed grave wakes its dead.

## Fire

### Arson

- **Line:** "New skill: Arson. In fairness, it was very flammable."
- **Trained by:** setting fire to what someone else owns or a hostile built: flint and steel, a fire charge, a
  flaming arrow or a firebomb on a flammable block in an owned room or a hostile camp (use-on-block and projectile
  impact, with `ownerOf` or a structure lookup; the room's size read once at the lighting, more for bigger rooms).
  Your own builds don't count; that's just a fire. An owned room reports ARSON (a new kind, below); a hostile camp is
  no crime. Nothing here changes fire spread, which is vanilla's random tick and fires no event.
- **Unlocks:** 20 Slow Burn: light it sneaking and it smoulders (a wisp of smoke) for half a minute before it flames,
  time to walk off; it's judged at the flame, so a witness who arrives after can't name you. 45 Firebomb: a bottle of
  the still's ethanol with a rag, lit and thrown, sets a 3x3 alight where it breaks. 70 Smoke Them Out: anything
  inside a room you set alight runs for the nearest door. 99 Pyromaniac: standing by a fire you set heals you slowly
  (half a heart every two seconds).
- **Branch, Firebug:** 15 Strike Anywhere (flint in one hand and any tool in the other strikes a spark) · 30 Fuse
  Trail (pour ethanol in a line; light one end and the flame runs along it) · 50 Backdraft (open a door on a burning
  room and a gout of flame hits whatever stands before it, never a player) · 70 Not Me (only the room you lit counts
  against you, not what it spreads to) · 90 Burn It Down (a hostile camp you set alight breaks: its fighters flee and
  its banner drops).
- **Bonus:** −50% fire damage to you; +30% firebomb radius.

## The trade

### Smuggling

- **Line:** "New skill: Smuggling. Nothing to declare."
- **Trained by:** selling a good a holding bans, at its market or to its fence, after carrying it in past its guards
  (the sale, with a ban check at the till). A guard who searches you and finds it reports SMUGGLING.
- **Unlocks:** 20 Contraband: the atlas shows what each holding bans and what it pays for it. 45 Hidden Compartment:
  one slot of your pack, cart or boat that a guard's search never finds. 70 Night Market: a town's fence opens an
  after-dark stall for you with the banned goods it wants this week. 99 Smuggler's Road: a route you've run ten
  times with contraband is yours, and its guards never search you there.
- **Branch, Runner:** 15 Nothing to See (a guard's search of you is quick and looks less hard) · 30 Rum Run (by boat
  at night, no port guard stops you) · 50 Mule (a pack animal's load is never searched) · 70 Dead Drop (leave
  contraband at a marked spot and the fence's runner pays you by morning) · 90 Smuggler's Cove (a cellar or sea cave
  you build counts as a market for contraband).
- **Bonus:** −30% chance a guard searches you; +30% price for contraband.

### Fencing

- **Line:** "New skill: Fencing. Not the one with swords."
- **Trained by:** selling marked (stolen) goods to a fence (the fence's sale, more for value).
- **Unlocks:** 20 Regular: a fence's cut drops by half. He still robs you, just less. 45 Wash: a fence scrubs an
  item's owner mark for a fee, so honest shops take it. 70 Shopping List: name a good, and a fence has it (stolen)
  within a week. 99 Front: a shop you own (Property) works as a fence for your group.
- **Branch, Black Market:** 15 Know a Guy (in a town with no fence, the tavern keeper points you to the nearest) ·
  30 Far from Home (marked goods sell for more the farther from where they were taken) · 50 No Questions (fences buy
  stolen artifacts and boss trophies) · 70 Back Room (a fence hides you in its back room; guards hunting you walk
  past) · 90 Made (every fence in a realm gives you its best price and first look at its stock).
- **Not built, and what each lacks:** Shopping List: a fence only buys; it has no stock to sell from and no order
  book. Front: no shop a player owns takes customers (Property's holdings have no counter or keeper).
- **Bonus:** −30% fence's cut; +20% price for marked goods.

### Forgery

- **Line:** "New skill: Forgery. Signed, sealed, made up."
- **Trained by:** forging a paper at a writing desk: copying a real pass, toll writ, pardon, letter of introduction
  or deed you hold (ink, paper and the original). One new item, a forged paper, with a component naming what it
  copies. Never coins: the coin die stays cut (#1359). A guard who checks one and spots it reports FRAUD (a new kind,
  below). _Built (#1501, not compiled): `exile_commons:forged_paper`, made by sneak-using paper on a lectern or a
  study desk with ink in the other hand, for the town where your heat is hottest; shown at that town's guard stop.
  Taken, the watch looks away for a day, and from Forged Pardon (70) against light heat it clears the heat. Steady
  Hand, Forged Pardon, Masterwork and the bonus are live. The other papers are the same sheet with more on it
  (2026-12-13, not compiled): Seal Copy presses a wax seal with a honeycomb from the pack and Aged Ink ages it (each
  likelier to be taken); with Pin It on Them it is a confession, which clears heat however grave; a hand of 99 makes
  a writ of title, which clears any heat and turns that town's watch away for a season; with Trade Writ and no town
  after you the desk makes a toll writ, shown at a toll post in place of coin (seen through: FRAUD, weighed by the
  toll). A deed and a letter of introduction are cut: the pack has no letter, and an outpost deed's worth is the
  town's standing (DESIGN-CALLS, "Forgery's other papers")._
- **Unlocks:** 20 Steady Hand: forged papers pass a quick look. 45 Seal Copy: press a wax copy of a seal you've held
  and forge in that house's name. 70 Forged Pardon: a forged pardon (R2) clears a mark of severity 2 or less, unless
  the hall checks its archive. 99 Letters Patent: forge a title's writ (R8); one holding's townsfolk treat you as its
  holder for a season, until someone checks.
- **Branch, Scrivener:** 15 Aged Ink (a forged paper looks years old) · 30 Copyist (copy a map or book in one go;
  lawful) · 50 Trade Writ (a forged toll writ lets a caravan you ride with pass free) · 70 Pin It on Them (a forged
  confession moves a mark from you to "a stranger") · 90 Masterwork (your forgeries can't be told from the real
  thing).
- **Bonus:** +30% chance a forgery passes a check; −50% ink and paper per forgery.

### Tax Evasion

- **Line:** "New skill: Tax Evasion. The crown sends its regards."
- **Trained by:** carrying taxable cargo into a holding off its roads, round its toll post (checked once, as you
  cross its bounds off a toll link with cargo), and your city's tithe falling short of its stock (the world turn's
  tithe, once a season). A dodge someone sees reports FRAUD. _Built (#1501, 2026-12-13, not compiled): a crossing
  near a post is `TollDodge`'s; any other border crossed laden where the law tolls or shuts the way is
  `BorderDodge`'s, judged once after a post has had its chance. A seat a player's character holds whose tithe fell
  short of its income at the tithe's rate trains the skill on the season's turn (`RealmTithes`), and is FRAUD at
  the liege's seat unless the holder has Cooked Books._
- **Unlocks:** 20 Back Roads: the atlas shows a path round each toll post. 45 Creative Accounting: your city's tithe
  counts a third less of its stock. 70 Offshore: one hidden chest the tithe, the sack and the taxman never count. 99
  Loophole: once a season, one of your liege's laws doesn't apply to you.
- **Branch, Dodger:** 15 Small Change (a toll keeper lets you through at half if you look poor: no armour) · 30 Cash
  Only (a fence pays coin in hand and keeps no cut of the sale) · 50 Charitable Foundation (coin on a town's books
  is a gift toward its toll, and counts double) · 70 Cooked Books (the steward's books never show your shortfall) · 90
  Bankruptcy (once a year, wipe every fine and debt you owe one holding, at the price of a mark there).
- **Not built, and what each lacks:** Back Roads: the atlas draws the same roads for every reader
  (`AtlasRoads.inBounds` takes no player) and charts no toll posts. Creative Accounting: the world turn's tithe
  (`rules/realm/step/Tithe`) is a rate on a seat's income with no input from its holder's skills. Offshore: nothing
  counts a player's chests yet (no tithe, sack or taxman reads them), so there is nothing to hide one from. Loophole:
  a liege's laws on a player are tolls, closures and bans, each judged where it happens; no list of them to pick one
  from, and no season's allowance kept for a character.
- **Bonus:** −30% tolls and tithes you pay; −30% chance a toll dodge is seen.

## Getting away with it

### Bribery

- **Line:** "New skill: Bribery. This conversation never happened."
- **Trained by:** a bribe taken: coins handed to a witness before they report, to a guard instead of a fine, or to
  a toll keeper or official (give-to-entity with coins while a report or charge is pending; R10 already lets a
  bribed witness stay quiet). Coins change hands; none are made.
- **Unlocks:** 20 Read the Room: see what a witness or guard would take. 45 Grease: a guard settles your fine for
  half, into its own pocket. 70 On the Payroll: a guard you've bribed three times looks away from your crimes for a
  week. 99 Friends in High Places: a bribed steward or reeve carries your pardon petition through at the next court
  day (R2).
- **Branch, Palm Greaser:** 15 No Hard Feelings (a refused bribe doesn't make things worse) · 30 IOU (bribe on
  credit; pay within a week or the mark doubles) · 50 Hush Money (one bribe quiets every witness to the same crime)
  · 70 Wave Through (a gate guard you've paid waves your whole group through, cargo unsearched) · 90 Bought (a guard
  captain you own sends the patrols elsewhere when you ask).
- **Not built, and what it lacks:** Friends in High Places: there are no pardon petitions or court days; a court is a
  reach over towns' warrants (`law/Courts`), with nobody sitting to hear a case.
- **Bonus:** −30% coin a bribe needs; +30% chance a bribe is taken.

### Intimidation

- **Line:** "New skill: Intimidation. Nice shop. Shame if something happened to it."
- **Trained by:** someone backing down from your threat: crouch and face a witness, a merchant or a weak hostile
  with a weapon drawn (use-on-entity, one check of your gear and group against theirs). A witness backs off, a
  merchant drops a price with a grudge, a weak hostile flees. Standing with the town dips a little each time.
- **Unlocks:** 20 Loom: a witness you stare down doesn't report what it saw. 45 Shakedown: a merchant you threaten
  sells at a third off once a day, with a grudge. 70 Make an Example: down one foe of a group in front of the rest,
  and the rest flee. 99 Protection: a shop that pays you to be left alone pays you weekly.
- **Branch, Heavy:** 15 Knuckle Crack (threats in the dark work better) · 30 Good Cop (a groupmate who talks kindly
  after your threat gets twice the result) · 50 Warning Shot (a shot past a foe makes it back down instead of
  charging) · 70 Leave Town (a threatened witness leaves town for a week) · 90 Bogeyman (your name in a town's
  rumours keeps every witness there quiet).
- **Built (2026-12-15, not compiled):** Shakedown is a line said to anyone who keeps a shop, once a day: their
  counter sells to you at a third off until the day turns, at a threat's cost in regard. Make an Example: strike
  down one hostile and the others of its kind within 12 blocks drop their quarrel and run (no bosses). Protection:
  one keeper at a time pays 40 copper a week from the town's till, handed over when you come for it; the shop you
  protect cannot be shaken down (`law/CrimePerks`, `law/talk/Leverage`, `CrimeUnlocks`).
- **Bonus:** +30% chance a threat works; −30% standing lost to threats.

### Lying

- **Line:** "New skill: Lying. You were never here."
- **Trained by:** a lie believed: a guard who stops you over a mark, or an owner who accuses you, takes your denial
  (one check against how sure the witnesses were, the `Sight.noticed` value kept on the report), and a merchant
  takes your word that a marked good is yours.
- **Unlocks:** 20 Poker Face: see how sure a guard is it was you. 45 Alibi: a groupmate or a friendly townsperson
  vouches for you and halves a witness's certainty. 70 Wrong Guy: a witness who saw you from far off or in the dark
  names "a stranger" instead. 99 Straight Face: once a day, a lie works however sure they were.
- **Branch, Silver Tongue:** 15 Wasn't Me (blame a nearby mob for a broken window or a missing item) · 30 Tall Tale
  (a townsperson you spin a story to spreads it, and the guards go looking in the wrong place) · 50 Lost My Way (a
  guard who finds you trespassing walks you out instead of in) · 70 Seeds of Doubt (each witness's report counts for
  less) · 90 Word of Honour (before a hall's court, your word outweighs one witness).
- **Built (2026-12-15, not compiled):** Wrong Guy: a witness more than 16 blocks off, or with the liar standing in
  the dark (raw light 7 or less), says they could not tell who it was and carries no report (`LawPerks.wrongGuy`).
- **Bonus:** +30% chance a lie is believed; −30% mark when a lie fails.

### Doing Time

- **Line:** "New skill: Doing Time. You've learned a lot in here."
- **Trained by:** serving a sentence in a town's jail cell (each in-game hour served, read off the sentence timer
  the law keeps) and breaking out of one before it ends.
- **Unlocks:** 20 Model Prisoner: good behaviour cuts your sentence by a third. 45 Shiv: make a crude blade from a
  cell's spoon and bed frame (trains Improvised Weapons too). 70 Tunnel: a spoon digs through a cell's wall, slowly,
  a block a night. 99 Escape Artist: no cell holds you past one night.
- **Branch, Old Lag:** 15 Commissary (buy food and a pillow from the jailer) · 30 Cellmate (the other prisoner in
  your cell tells you a rumour) · 50 Yard Rules (the other prisoner in your cell goes for whoever strikes you) · 70 File in a Cake (a
  groupmate can bake you a way out) · 90 Connections (on release, the underworld has work for you: a fence's job on
  the board).
- **Built (2026-12-15, not compiled):** Shiv: crouch-using the cell's bed pulls a slat from its frame, Improvised
  Weapons' shiv, once a sentence (there is no spoon item). Escape Artist: at each dawn after the day they were put
  in, the lock gives and the door lets them through for a while; walking out is still a breakout (`watch/Jail`).
- **Bonus:** −30% sentence length; +30% dig speed with improvised tools.

## The other side

### Bounty Hunting

- **Line:** "New skill: Bounty Hunting. Dead or alive. Alive pays better."
- **Trained by:** hunting down a named raid leader (Legends' raider who escapes and comes back; the kill that drops
  its trophy), more for each time it escaped. When the law's board (#1427) carries wanted posters for raid leaders,
  faction captains and Wreckers captains, claiming one trains it too. Never players.
- **Unlocks:** 20 Wanted: take a poster and its target shows on your compass once you're within 128 blocks. 45 Bring
  Them In: bind a beaten named foe with rope and walk it to the guardhouse for double the bounty. 70 Trail: a named
  foe that escapes you leaves a trail toward its camp. 99 Most Wanted: a realm's most dangerous named foe gets a
  poster only you can take, and its bounty carries a title (R8).
- **Branch, Manhunter:** 15 Description (you know a named foe on sight in a crowd or warband) · 30 Manacles (smithed
  cuffs hold a bound foe; it can't slip away) · 50 Stakeout (wait crouched near a camp at dusk and its captain comes out
  to you alone) · 70 No Escape (a named foe you've hit can't flee the fight) · 90 Retainer (a town whose wanted poster
  you cleared pays you weekly while its roads stay kept).
- **Built (2026-12-15, Ian's call of 2026-12-14):** the poster is the reeve's board's card on a raid leader who got
  away (`reeve/LairAsks`); it names a bounty (`BountyRules.posted`: 150 copper, 75 more for each further escape, at
  most 600) that the town pays from its treasury to whoever ends the leader, shared with their party near
  (`reeve/Posters`). Wanted puts a taken poster's leader on the compass bar within 128 blocks. Retainer is 60 copper
  a week from the treasury of a town whose poster you cleared, while none of its leaders is at large. Wanted Poster
  hands the hunter a sheet of paper made out to the leader, Ask Around has a townsperson point the way to its camp,
  Bring Them In binds a beaten leader with a lead and pays double at the posting town's watch (`reeve/BringIn`), and
  Most Wanted puts the leader that has got away oftenest on every board for a hunter at 99. Most Wanted's title is
  not built: the pack has no titles a player carries for a deed.
- **Bonus:** +30% bounty coin; −30% damage from named foes.

## Two new crime kinds

`CrimeKind` has no kind for burning or for paper crimes. Default, unless Ian says otherwise:

- **ARSON (severity 4).** Burning a home is graver than breaking a window, so it leaves VANDALISM (3). VANDALISM's
  doc drops "or burning". A death in the fire is MURDER as well.
- **FRAUD (severity 2).** Forged papers and dodged tolls and tithes (Forgery, Tax Evasion).

Both are in `libs/exile-rules` `crime/CrimeKind.java` (added 2026-12-01 with the first five; Arson reports ARSON), and
each holding's charter weighs them like the rest (R10).

## What builds first

Without the law (#1427), five work on hostile and worldgen targets alone: Looting, Plundering (camps and ships),
Arson (hostile camps), Grave Robbing (crypts) and Bounty Hunting (posters for Legends' named raiders). The rest need
the law's ownership, guards, fences, jail and board, and the realms' war table, bans and tolls.

## Collision check

| New | Near | Split |
| --- | --- | --- |
| Looting | Rummaging, Pickpocketing, Salvage | Bodies of the fallen; containers, the living and wrecks stay theirs |
| Plundering | Rummaging, Burglary | Enemy stores in war or from hostile factions; peacetime theft is Burglary |
| Highway Robbery | Caravaneering | Robbing caravans on the road; travelling with them stays Caravaneering |
| Burglary | Lockpicking, Vandalism | Taking from owned rooms unseen; opening locks and smashing stay theirs |
| Rustling | Husbandry | Taking owned animals; keeping them stays Husbandry |
| Grave Robbing | Undertaking, Cursed | Strangers' and crypt graves; friends' graves stay Undertaking; curses train Cursed too |
| Arson | Firemaking, Pyrotechnics, Vandalism | Setting owned or hostile buildings alight; hearths, fireworks and smashing stay theirs |
| Smuggling | Fencing, Tax Evasion | Banned goods past guards |
| Fencing | Rummaging's Pawn, Pickpocketing's Clean Hands | Selling marked goods; Pawn is unmarked loot |
| Forgery | Reading | Making false papers |
| Tax Evasion | Smuggling | Lawful goods round tolls and tithes |
| Bribery | Gift Giving | Coin to silence a report or a charge; gifts raise opinion |
| Intimidation | Running Away's Scream | Threats that make others back down |
| Lying | Pickpocketing's Innocent Face | Any accusation, against witness certainty; Innocent Face is a once-a-day pickpocket escape |
| Doing Time | Improvised Weapons | Serving and breaking out of jail; the shiv trains both |
| Bounty Hunting | Hunting, Warrior | Named foes on posters, brought in |
