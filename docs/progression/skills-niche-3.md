# Niche skills: wave 3

**Kept (Ian, 2026-11-29):** all fifteen below. Building them is #903.

The third wave, after Ian kept all fifteen of [wave 2](skills-niche-2.md) (2026-11-29). It has the same rules,
format, bar and touchstone (Dungeon Crawler Carl) as [wave 1](skills-niche.md). Each skill has a discovery line, an
action and the event that trains it, unlocks at 20, 45, 70 and 99, one branch of five verbs at 15 to 90, and a flat
bonus. Nothing adds work to a tick. Condition skills (Hitchhiking, Skating, Shivering, Fasting) read once a second on
the stamina tick that already runs. Node names are placeholders.

Hooks it leans on that exist: station hiring and the daily wage (#690), the inventory sort (`exile_core:sort_rows`),
the exposure chill (`exile/exposure`), calories, Scholar's books, GraveStone, Lootr, Goety's tomes, vanilla
fireworks, piglin bartering, ice, and an item's thrower (vanilla keeps one on every dropped item). Hosting uses
the home's bounds (#999). Undertaking relies on GraveStone letting a friend open a grave: its `only_owners_can_break`
is false by default and the pack keeps it.

## Friends and town

### Hosting

- **Line:** "New skill: Hosting. You made too much food. On purpose."
- **Trained by:** a friend eating or sleeping in your home while you're online (once per guest per five minutes). Freeloading is
  the guest's side of the same visit.
- **Unlocks:** 20 Keep It Warm: a dish set out in your home doesn't turn while guests are there. 45 House Rules:
  guests can't break blocks or open chests you've marked. 70 Carve the Bird: a whole roast cut at your table feeds
  everyone in the room. 99 Friendsgiving: once a week, a feast in your home with three or more guests lets everyone
  keep its best table effect until they next sleep.
- **Branch, Host:** 15 Welcome Mat (townsfolk who visit your home leave liking you more) · 30 Doorbell (you know when
  anyone walks into your home, wherever you are) · 50 Dinner Party (invite up to four townsfolk by name and they walk
  over at dusk) · 70 Next-Day Stew (food left after a meal at your table becomes a pot of stew by morning) · 90
  Regulars (a guest who has eaten at your table three times fights beside you once).
- **Bonus:** +30% calories for guests eating your food; food in your home turns 30% slower.

### Gift Giving

- **Line:** "New skill: Gift Giving. It's the thought that counts. We counted."
- **Trained by:** giving an item to a townsfolk, or dropping one that another player picks up (the thrower on the
  item).
- **Unlocks:** 20 Wrap It: wrap an item in paper, and whoever opens it gets a little burst of confetti. 45 Wish List:
  hold a gift up to a townsfolk to see how they'd take it. 70 Return Gift: townsfolk you've gifted sometimes leave
  something at your door. 99 Regift: a gift you were given can be passed on, and it counts as your own.
- **Branch, Generous:** 15 Gift Horse (a tamed animal given to a friend stays tame for them) · 30 Care Package (a
  wrapped bundle left on a friend's bed keeps its food from turning) · 50 Ribbon (a gift left in a friend's chest
  shows a ribbon on the chest until they find it) · 70 Token (while an ally carries a token you gave them, they know
  which way you are) · 90 Keepsake (a gift its receiver wears lends them one of your perks).
- **Bonus:** +50% liking from gifts; −50% wrapping paper used.

### Hitchhiking

- **Line:** "New skill: Hitchhiking. You've got places to be and no way to get there."
- **Trained by:** distance ridden as a passenger in a boat, cart, ship or train, or on a mount someone else steers
  (the vanilla stat while you aren't the driver, on the stamina tick).
- **Unlocks:** 20 Thumb: signal a passing vehicle and its driver sees you on their screen. 45 Hop On: board a moving
  boat, cart or train without it stopping. 70 Tuck and Roll: jump off a moving vehicle at any speed unhurt. 99
  Stowaway: board a townsfolk caravan or a train and it carries you to where it's going.
- **Branch, Free Rider:** 15 Backseat (as a passenger, nudge the steering once) · 30 Nap in Transit (a ride counts as
  rest) · 50 Lookout (from a passenger seat, see hostiles ahead on the route) · 70 Are We There Yet (ask and the
  vehicle's destination marks your map) · 90 Roof Rider (ride on top of a train or ship as if in a seat).
- **Bonus:** −50% passenger damage in crashes; +30% stamina regained as a passenger.

### Middle Management

- **Line:** "New skill: Middle Management. You don't make anything. You make other people make things."
- **Trained by:** paying a hired worker's daily wage, and each day a worker you hired keeps their station running
  (station hiring, #690). Work still trains the worker's own skill.
- **Unlocks:** 20 Org Chart: see every worker you've hired, their station, and whether they're working. 45
  Performance Review: talk to a worker to learn what's slowing them (no input, full output, tired). 70 Overtime: once
  a week, ask a worker to work through the night. 99 Promotion: a worker who has served you a season becomes a
  foreman and restocks their station from your crates.
- **Branch, Synergy:** 15 Pep Rally (a speech lifts every worker's mood in earshot) · 25 Team Building (sneak-use a villager for 20 seconds of Haste I) · 40 Casual Friday (once per week,
  sneak-use a villager for 20 seconds of Regeneration I) · 70 Restructuring (move a worker to another station without them quitting) · 90 Hostile Takeover (hire a worker
  away from another town without its grudge).
- **Bonus:** −20% wages; workers quit 50% less.
- **Verification** (#3775). Shared crate access and reduced wages are not established. Supply each station
  and budget the full wage until verified.

### Pickpocketing

- **Line:** "New skill: Pickpocketing. What's theirs is yours. Briefly."
- **Trained by:** lifting an item from a townsfolk unseen (sneak-use from behind with an empty hand; caught, they
  hold a grudge). Never from players.
- **Unlocks:** 20 Light Touch: see what a townsfolk carries before you try. 45 Plant: slip an item into someone's
  pocket instead. 70 Shadow: a townsfolk you follow at a distance doesn't notice for a minute. 99 Master Thief: lift
  one drop from a boss mid-fight.
- **Branch, Sticky Fingers:** 15 Bump (bump into a mark and lift while you apologise) · 30 Clean Hands (a lifted item
  loses its owner's mark, so nobody can tell it was theirs) · 50 Pocket a Mob (lift what a living hostile carries: a
  skeleton's arrows, a zombie's held item) · 70 Innocent Face (once a day, caught, you talk your way out with no
  grudge) · 90 Reverse Pickpocket (slip a lit bomb into a foe's pocket).
- **Bonus:** −50% grudge when caught; lifted items sell for 20% more.

## Odd jobs

### Cursed

- **Line:** "New skill: Cursed. On the bright side, you're very good at it."
- **Trained by:** taking hits and landing blows while you wear or wield cursed gear (binding, vanishing, Apotheosis
  and Goety curses), on the damage events.
- **Unlocks:** 20 Curse Sense: an item's curses show before you put it on. 45 Tolerance: pick one curse, and it stops
  affecting you. 70 Hex: hit a foe and pass it one of your curses for a minute. 99 Curse Breaker: lift a curse from any
  item, at the price of a night's sleep.
- **Branch, Jinx:** 15 Bad Luck Charm (a foe that hits you may drop its weapon) · 30 Pass It On (hand a cursed item to a
  friend and its binding lets go of you) · 50 Hexed Ground (stand still a moment and the block under you is cursed:
  foes that step on it stumble) · 70 Mirror Curse (a curse cast on you rebounds on its caster) · 90 Thirteen (every
  thirteenth hit you take, the misfortune lands on the attacker instead).
- **Bonus:** −50% curse effects on you; +30% duration of curses you pass on.

### Reading

How well you make out writing in the world: signs and books, never menus, tooltips or the Ledger (Ian, 2026-12-03).
The unlocks act now (`sense/Legibility`, `reading/`); the branch is drawn and waits for its verbs. See
[docs/reading.md](../reading.md).

- **Line:** "New skill: Reading. Look at you, all literate."
- **Trained by:** opening a book you've never read: Scholar books, lore books, written books from structures (book
  open); looking at a sign whose words you've never read, from within 8 blocks.
- **Unlocks:** 20 Plain Print: every word of a near, well-lit sign or original book reads. 45 Fair Copy: copies and
  drafts read like originals. 70 Lamplight: dim light no longer smudges writing. 99 Well Read: anything written that
  you can see reads, tattered books whole and signs at any distance.
- **Branch, Bookworm:** 15 Bookmark (mark a page and the book opens there) · 30 Read Aloud (players within 8 blocks
  read the sign or book you're reading as well as you do) · 50 Photographic Memory (a book you've read once can be
  looked up in the Ledger without carrying it) · 70 Squint (while sneaking, a sign reads as if you stood half as far) ·
  90 Fine Hand (a book you write and sign reads whole to everyone).
- **Bonus:** +18 blocks farther a sign reads from.

### Tidying

- **Line:** "New skill: Tidying. A place for everything, and you in your place."
- **Trained by:** sorting a container with the sort stud, and putting items into chests that already hold them.
- **Unlocks:** 20 Label: a chest shows its main item on its face. 45 Quick Stack: one press puts everything in your
  bags into nearby chests that already hold the same item. 70 Where Did I Put It: name an item and the chest in your
  home that holds it glows. 99 Tidy Mind: your own grid and bags sort themselves when you close them.
- **Branch, Neat Freak:** 15 Dust Off (an item you pick up in your home flies to the chest that holds its kind) · 30
  Stocktake (the Ledger lists everything in your home's chests) · 50 Matching Set (chests of a kind standing together
  sort as one) · 70 Found It (crafting in your home takes what it needs straight from nearby chests) · 90 Assigned
  Seating (name a chest for one item, and that item never goes anywhere else in your home).
- **Bonus:** +30% Quick Stack range; sorting is instant.

### Undertaking

- **Line:** "New skill: Undertaking. Someone has to tidy up after the dead. Today, that's you."
- **Trained by:** recovering a fallen friend's belongings from a GraveStone grave that isn't yours (breaking it open;
  GraveStone's `only_owners_can_break` stays false).
- **Unlocks:** 20 Corpse Run: feel the direction of a fallen friend's grave. 45 Pallbearer: carry a friend's whole
  grave as one item. 70 Last Rites: a friend who respawns while you stand at their grave comes back beside you. 99
  Grave Warden: a grave you tend can't be opened by anyone else, and nothing in it is lost.
- **Branch, Mortician:** 15 Headstone (carve a message on a friend's grave) · 30 Grave Robber (an old grave in a
  structure gives up its goods) · 50 Ghost Whisper (hear the last thing that hit the dead friend, and which way it
  went) · 70 Wake (a wake for a fallen friend at your home, with drink, gives everyone there a short buff) · 90 Rest in
  Peace (a friend whose grave you tended respawns with their table effects intact).
- **Bonus:** +50% speed opening graves; items recovered from graves lose 30% less durability.

### Pyrotechnics

- **Line:** "New skill: Pyrotechnics. Ooh. Aah."
- **Trained by:** launching fireworks, more for shapes you've never launched (firework use; crossbow shot).
- **Unlocks:** 20 Signal Flare: a firework you launch shows on your allies' maps. 45 Grand Finale: launch a whole
  stack at once. 70 Rocket Jump: a firework under your feet launches you skyward. 99 Sky Writing: your fireworks can
  spell a word.
- **Branch, Showman:** 15 Crowd Pleaser (townsfolk who watch your show like you more) · 30 Scatter (a firework into a
  crowd of mobs scatters them) · 50 Fuse Timing (choose exactly how high a rocket bursts) · 70 Homing Rocket (a
  crossbow firework curves after the foe you looked at) · 90 Finale (a show of thirty rockets at night calls every
  townsfolk outside, and hostiles flee the light).
- **Bonus:** +30% firework damage; −30% gunpowder per rocket.

## Body and nerve

### Dodging

- **Line:** "New skill: Dodging. Being missed. Professionally."
- **Trained by:** an arrow, bolt or bullet missing you by less than a block, or a melee swing that misses you in reach
  (projectile impact near you; a swing that hits nothing), or a hit your dodge roll evades.
- **Unlocks:** 20 Near Miss: arrows that miss you drop where they land, ready to pick up. 45 Duck: crouch as a shot
  comes and it flies over you. 70 Side Step: step aside after a foe's wind-up and its swing misses. 99 Untouchable:
  the first hit of every fight misses you.
- **Branch, Slippery:** 15 Taunt (a foe that misses you twice running staggers itself) · 30 Matador (step aside from a
  charging mob and it slams into whatever is behind you) · 50 Friendly Fire (a shot that misses you can hit the foe
  behind you) · 70 Dance Partner (dodge a swing and you end up behind the foe) · 90 Bullet Time (once a fight,
  everything slows for two seconds).
- **Bonus:** +20% longer untouchable roll; −40% hunger per roll (the roll is the one dodge, #1474).

### Skating

- **Line:** "New skill: Skating. Ice is just a floor that's trying too hard."
- **Trained by:** moving fast on ice (the block under you, on the stamina tick).
- **Unlocks:** 20 Coast: sprinting on ice costs no stamina. 45 Hockey Stop: stop dead on ice. 70 Slide Tackle: slide
  into a foe on ice and knock it down. 99 Triple Axel: jump on ice, spin three times, and land hitting everything
  around you.
- **Branch, Rink:** 15 Slapshot (hit a block or item on ice and it slides far) · 30 Sled (a boat on snow rides like one
  on ice) · 50 Packed Snow (snow you skate over packs into ice) · 70 Blade Kick (a kick while skating throws ice
  shards) · 90 Figure Eight (skate a full loop on ice, and foes inside it freeze in place for three seconds).
- **Bonus:** +30% speed on ice; −50% fall damage onto ice.

### Shivering

- **Line:** "New skill: Shivering. Your body's way of saying 'jacket'."
- **Trained by:** being cold (the exposure system's chill, on the stamina tick).
- **Unlocks:** 20 Goosebumps: feel a cold snap or blizzard coming an hour ahead. 45 Huddle: standing next to a friend
  or an animal warms you both. 70 Polar Plunge: a dip in icy water gives you a bracing buff instead of a chill. 99
  Thick-Blooded: cold can slow you but never hurts you.
- **Branch, Hardy:** 15 Snow Angel (lie in snow for ten seconds and whatever is hunting you loses you) · 30 Pity (a
  townsfolk who sees you cold gives you a hot drink) · 50 Frosted Breath (in a blizzard, foes lose sight of you sooner)
  · 70 Brain Freeze (a cold drink clears confusion and Drunk) · 90 Frostbite (while you're cold, your hits slow foes).
- **Bonus:** −50% chill gained; +30% warmth from fires.

### Fasting

- **Line:** "New skill: Fasting. Technically this is a skill. Technically."
- **Trained by:** going hungry (low calories, on the stamina tick), more the hungrier you are.
- **Unlocks:** 20 Hunger Pangs: when you're hungry, you smell the nearest cooked food. 45 Lean Times: while hungry,
  low calories don't drain your stamina. 70 Clear Head: while hungry, nothing can confuse you or make you Drunk. 99
  Monk: you can choose to go a day without eating, unharmed.
- **Branch, Ascetic:** 15 Grumbling (your stomach growls, and nearby townsfolk feed you) · 30 Break Fast (the first meal
  after a day's fast heals every limb) · 50 Light on Your Feet (when you're hungry you jump higher and land softer) ·
  70 Hollow (when you're hungry, mobs that track by smell lose you) · 90 Vision Quest (a three-day fast ends in a
  vision that points to a place you've never been).
- **Bonus:** −30% calorie drain while hungry; +30% healing from the first meal after hunger.

### Bartering

- **Line:** "New skill: Bartering. Pigs drive a hard bargain."
- **Trained by:** trading gold with piglins (the barter's loot roll).
- **Unlocks:** 20 Appraise: see the best a piglin could give for your gold before you hand it over. 45 Repeat
  Customer: a piglin you've traded with knows you, and won't turn on you while you trade. 70 Talk Pig: ask a piglin for
  one thing, and it looks for it among its trades. 99 Bastion Pass: piglins in a bastion let you walk its halls while
  you carry gold.
- **Branch, Gold Rush:** 15 Shiny (drop a gold nugget and piglins gather round it) · 30 Bulk Deal (trade a stack of gold
  at once) · 50 Hoglin Calm (piglins you've traded with keep their hoglins off you) · 70 Brute Respect (piglin brutes
  let you pass if you've traded with their bastion) · 90 Gold Standard (piglins take coins as well as gold).
- **Bonus:** +30% barter returns; gold armour wears 30% slower.

## Collision check

Checked against the 30 core skills ([perk-trees-30.md](perk-trees-30.md)), waves 1 and 2, the feats, and the dish and
flask effects:

- **Near, kept distinct:** Hosting is the host's side of a meal and Freeloading the guest's; Eating's Spread shares a
  table effect, while Hosting's 99 keeps it until sleep. Pickpocketing works only on townsfolk and hostiles, never
  players; Gossip's Spin Doctor undoes a town's grudge weekly, while Innocent Face avoids one grudge a day. Bartering's
  Repeat Customer is per piglin and by trade, where Distracting Trims calm every piglin through gold trims. Undertaking
  never raises a downed friend (Warding's Rekindle does), and its Last Rites and Rest in Peace act on respawn. Shivering's
  Goosebumps is cold an hour ahead; the Weatherwise feat is storms a day ahead. Huddle is passive, where Hugging's Warm
  Hug is a hug. Skating's Sled is boats on snow; Helm's Ice Run is a boat's turning on ice. Fasting's Hunger Pangs
  smells cooked food, where Keen Nose (a dish) smells forage. Tidying's Quick Stack and Found It are Terraria-style
  storage verbs no other skill has.
- **Renamed for a clash:** Heirloom (Construction's node) became Keepsake.
- **A wave 2 fix found here:** Hugging's Shoulder to Cry On cleared Resonance hallucinations, which is Warding's Soothe.
  It now quiets a friend's wound pain for a minute (in [skills-niche-2.md](skills-niche-2.md)).
- **Rule checks:** no node raises a cap or unlocks a recipe, and no bonus stat repeats another skill's.
