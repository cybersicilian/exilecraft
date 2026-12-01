# Niche skills: wave 4 (more nonsense)

**Kept (Ian, 2026-11-29):** all twelve below. Building them is #905.

Ian, 2026-11-29: "I'd like 100+ skills please." This is the comedic half of wave 4; the serious half, which deepens
systems, is [skills-niche-4.md](skills-niche-4.md). The rules, format, bar and touchstone (Dungeon Crawler Carl) are
the same as [wave 1](skills-niche.md). Each skill has a discovery line, an action and the event that trains it,
unlocks at 20, 45, 70 and 99, one branch of five verbs at 15 to 90, and a flat bonus. Nothing adds work to a tick:
Standing Still and Allergies read once a second on the stamina tick that already runs, and Insomnia checks once at
dawn. Node names are placeholders.

Hooks it leans on that exist: Create's machine breaks (the pops on over-speed or a gear conflict that
Engineering's Field Repair wrenches back, #1274), the stockpile count from the room scan
(`exile/stockpiles`), Fruits Delight's fruit, Serene Seasons, Naturalist's songbirds, Simple Hats, the Curios and
armour slots, Create Cafe's coffee, vanilla phantoms. One effect is new and small: Allergies' sneeze.

## Mishaps

### Percussive Maintenance

- **Line:** "New skill: Percussive Maintenance. Have you tried hitting it?"
- **Trained by:** thumping a machine Create broke back into place: a fist or a blunt weapon on a block beside the
  spot a machine popped from (over-speed or a gear conflict) puts it back with a chance, picking up its dropped parts.
  Engineering's Field Repair wrench always works and trains Engineering.
- **Unlocks:** 20 Good Thump: one thump in three puts a broken machine back. 45 Sweet Spot: sparks mark the spot a
  machine broke from, so you know where to hit. 70 Kick Start: thump an overstressed machine and its network turns for
  a minute, once a day. 99 Fixed It: a machine you thump back into place can't pop from over-speed for a day.
- **Branch, Wrench Monkey:** 15 Rattle Test (hit a machine to hear how near Create's speed limit it runs) · 30 Jiggle
  the Handle (a thump settles a machine whose speed keeps flicking, so Create won't pop it for that) · 50 Sympathetic
  Tap (a thump puts back every machine that broke around the spot you hit) · 70 Spite Fix (a machine that broke twice
  in a day always takes a thump) · 90 Hammer Time (a thump with a blunt weapon always works).
- **Bonus:** +30% chance a thump works; −50% hurt to your hand when a thump misses.

### Clumsiness

- **Line:** "New skill: Clumsiness. You did that to yourself. Again."
- **Trained by:** hurting yourself: caught in your own blast, trap or fire, or falling off a block you placed (damage
  events whose source is you or a block you placed).
- **Unlocks:** 20 Saw It Coming: your own charges and traps glow a warning at you. 45 Practised Fall: a fall off your
  own build always lands you on your feet. 70 Rubber Bones: damage you did to yourself can't break a limb. 99 Lucky
  Blunder: once a day, a mistake of yours (a stray blast, a dropped block) hits a foe instead of you.
- **Branch, Butterfingers:** 15 Trip (stumble into a foe and you both fall over, it worse than you) · 30 Fumble (a tool
  you fumble flies at whatever is in front of you) · 50 Stop, Drop and Roll (roll on the ground and the fire on you goes
  out at once) · 70 Chain of Events (a mishap of yours sets off your other traps and charges in a line) · 90 Disaster
  Magnet (foes near you share in every mishap you suffer).
- **Bonus:** −50% self-inflicted damage; +30% damage to foes caught in your mishaps.

### Getting Ambushed

- **Line:** "New skill: Getting Ambushed. Surprise! It was a skeleton."
- **Trained by:** taking a hit from a foe you couldn't see when it struck: behind you, or out of your line of sight (a
  facing check on the damage event).
- **Unlocks:** 20 Neck Hairs: the edge of your screen flickers when something sneaks up behind you. 45 Spin Round: hit
  from behind, you turn to face the attacker at once. 70 Not Again: the second ambush in a fight does half damage. 99
  Expecting You: nothing gets a surprise first strike on you; an ambusher staggers instead.
- **Branch, Paranoid:** 15 Check Corners (peek round a corner and see what's behind it for a moment) · 30 Back to the
  Wall (with your back to a wall, nothing can strike your back) · 50 Counter-Ambush (strike within a second of being
  ambushed and it's a critical) · 70 Jumpy (any hostile within 6 blocks that you can't see makes a sound you can hear)
  · 90 I Knew It (once a day, whatever ambushed you is marked for every ally).
- **Bonus:** −30% damage from attackers you can't see; +30% speed turning to face a threat.

## Habits

### Standing Still

- **Line:** "New skill: Standing Still. You did nothing, beautifully."
- **Trained by:** doing nothing at all for ten seconds or more: no move, no swing, no use, not seated (on the stamina
  tick). Sitting is Napping's.
- **Unlocks:** 20 Part of the Scenery: standing still, mobs that haven't noticed you go on not noticing. 45 Wait for
  It: standing still, you strike first at the next mob that walks into your reach. 70 Statue: stand still long enough
  and birds land on you, townsfolk walk round you, and hostiles walk past. 99 Eye of Calm: standing still, the sounds
  around you tell you where every mob within 24 blocks is.
- **Branch, Patience:** 15 Steady (standing still, sway and aim wobble stop) · 30 Moss (stand still for a minute and
  moss grows on you, hiding you in caves and forests) · 50 Waiting Game (a mob searching for you gives up sooner while
  you stand still) · 70 Coiled (after a minute standing still, your first hit staggers) · 90 Immovable Object (a
  charging mob that hits you while you stand still stops dead and falls over).
- **Bonus:** +50% mana regained while still; −30% detection range while still.

### Hoarding

- **Line:** "New skill: Hoarding. You're not hoarding. You're collecting. Says you."
- **Trained by:** a stockpile of one item in your home reaching a size you've never had before (the stockpile count,
  read when the room scan runs).
- **Unlocks:** 20 Count It: the Ledger shows your biggest pile of each item. 45 Mine, All Mine: nobody takes from a pile
  in your home, raider or friend, without your say. 70 Treasure Bed: a heap of coin or gold blocks counts as a bed. 99
  Hoard Sense: anywhere, you know how much of an item you have at home.
- **Branch, Dragon:** 15 Just in Case (once a day, pull one item you've stockpiled at home out of your bag, wherever you
  are) · 30 Bulk Lot (a pile of a thousand of one thing sells to a merchant as one lot) · 50 Guard Dog (a tamed animal
  that sleeps by your hoard bites whoever takes from it) · 70 Jealous (you know when anyone takes from your hoard, and
  who) · 90 Hoard Glare (hostiles that see your hoard go for it, so it works as bait).
- **Bonus:** +30% carry weight while heading home; +20% coin when you sell from a hoard.

### Insomnia

- **Line:** "New skill: Insomnia. Sleep is for people with fewer skills."
- **Trained by:** staying up through a night without sleeping, more for each night in a row (checked once at dawn).
- **Unlocks:** 20 Second Shift: after a sleepless night, morning doesn't make you tired. 45 Night Owl: phantoms and
  night mobs don't single you out for being sleepless. 70 Waking Dream: after three sleepless nights you see harmless
  visions, and some of them point at something real. 99 Never Tired: you can choose to need no sleep at all.
- **Branch, Graveyard Shift:** 15 Coffee Run (a coffee wipes out a night's tiredness at once) · 30 Phantom Bait
  (phantoms come for you on purpose, and drop more membrane) · 50 Zombie Walk (after two sleepless nights, zombies take
  you for one of their own) · 70 Witching Hour (at three in the morning, your hits are criticals for a minute) · 90 Up
  All Night (workers you've hired keep working through the night while you're awake).
- **Bonus:** −50% tiredness from lost sleep; +30% movement speed at night.

## Fashion and fowl

### Improvised Armour

- **Line:** "New skill: Improvised Armour. Is that a bucket? On your head? It is."
- **Trained by:** taking hits while wearing junk as armour: a bucket, a pot, a pan, a pumpkin, a barrel (damage events
  with a non-armour item in an armour slot). Improvised Weapons is the weapon side.
- **Unlocks:** 20 Bucket Head: a bucket on your head stops arrows to the face, and rings like a bell. 45 Barrel Body:
  wear a barrel, and arrows stick in it for you to pull out. 70 Pot Helm: a pot or pan on your head blocks one blow a
  fight outright. 99 Junk Knight: a full set of junk counts as armour of your act.
- **Branch, Scrap Clad:** 15 Clang (a hit on your junk armour stuns small foes with the noise) · 30 Just a Barrel
  (crouch in a worn barrel and you are, to everyone, a barrel) · 50 Full Bucket (a water bucket on your head puts you
  out when you catch fire) · 70 Spare Parts (junk armour that breaks drops something useful: iron, planks) · 90 Dented
  (junk armour never breaks; it just dents louder).
- **Bonus:** +30% protection from junk armour; −50% weight of junk armour.

### Hats

- **Line:** "New skill: Hats. Yes. Hats."
- **Trained by:** putting on a hat you've never worn before (Simple Hats; a head or Curios slot change).
- **Unlocks:** 20 Tip Your Hat: tip it to a townsfolk and they greet you warmly. 45 Hat Trick: a hat holds one small
  item, drawn out with a flourish. 70 Two Hats: wear one hat on top of another, and both count. 99 Wardrobe: every hat
  you've worn waits in the Ledger, and you can swap to any of them at home.
- **Branch, Milliner:** 15 Doff (take your hat off in front of a boss and it stops to look) · 30 Thinking Cap (in a hat
  you've never crafted in, your first craft of the day spares one ingredient) · 50 Boomerang Brim (throw your hat and it
  comes back) · 70 Hats Off (townsfolk wearing hats you gave them like you more) · 90 Mad Hatter (once a day, pull any
  hat you've worn out of thin air, and a small surprise with it).
- **Bonus:** +30% liking from townsfolk while you wear a hat; hats wear 50% slower.

### Bird Feeding

- **Line:** "New skill: Bird Feeding. They're not your friends. They're here for the seeds."
- **Trained by:** feeding wild birds: Naturalist's songbirds, parrots, chickens that aren't yours (entity interact with
  seeds in hand). Petting pets; Husbandry keeps livestock.
- **Unlocks:** 20 Birdseed: scattered seeds draw every bird within 16 blocks. 45 Early Warning: birds you've fed flutter
  up when a hostile comes near. 70 Messenger: a bird you've fed carries a small item to a friend. 99 Flock: a cloud of
  fed birds follows you and pecks at whatever attacks you.
- **Branch, Bird Brain:** 15 Birdsong (whistle a bird's call and it comes to you) · 30 Molt (fed birds drop feathers
  where you stand) · 50 Scout Bird (send a bird ahead and see what it sees for a few seconds) · 70 Trinket (a fed bird
  sometimes brings you a nugget or a seed you've never seen) · 90 Murmuration (the flock blots out the sky and blinds
  the foes beneath it).
- **Bonus:** +50% drops from birds; birds flee you 50% less.

### Allergies

- **Line:** "New skill: Allergies. Bless you. Bless you. Bless you."
- **Trained by:** sneezing: a small chance each second you stand in a flower field or near bees in spring (a pollen
  check on the stamina tick, with Serene Seasons' season). The sneeze is a short stagger and a sound.
- **Unlocks:** 20 Stifle: hold a sneeze in while you sneak. 45 Itchy Nose: your nose itches near hidden flowers and bee
  nests. 70 Big Sneeze: your sneeze knocks small foes back. 99 On Cue: you sneeze when you choose, or never.
- **Branch, Achoo:** 15 Clear the Air (a sneeze clears smoke, dust and spores in front of you) · 30 Pollen Cloud (shake a
  flower and everyone near it sneezes, foes too) · 50 Snot Rocket (a sneeze blinds the foe in front of you for a moment)
  · 70 Honey Cure (a honey bottle stops your sneezing for a day) · 90 Sneeze of Doom (once a day, a sneeze so big it
  knocks everything within 4 blocks flat).
- **Bonus:** −50% sneezes; +50% sneeze knockback.

### Seed Spitting

- **Line:** "New skill: Seed Spitting. Disgusting. Accurate, but disgusting."
- **Trained by:** spitting seeds and pits after eating fruit: Fruits Delight fruit, melons, berries (use after eating;
  more for hits and plantings).
- **Unlocks:** 20 Spit: after eating fruit, spit its seed as a little shot. 45 Planted: a spat seed that lands on
  farmland plants itself. 70 Cherry Sniper: a pit spat at full draw hits as hard as an arrow. 99 Machine Gun Melon: after
  a melon slice, spit seeds as fast as you can press.
- **Branch, Pit Stop:** 15 Trick Shot (a seed ricochets off one block) · 30 Peashooter (a reed or bamboo in hand doubles
  your spit's range) · 50 Seed Bomb (spit a mouthful on bare dirt and it all sprouts as grass and flowers) · 70 Sticky
  Pit (a pit that hits a foe slows it) · 90 Seedstorm (once a day, spit a storm of seeds that pelts every foe in front of
  you).
- **Bonus:** +50% spit range; +30% chance a spat seed takes root.

### Snowball Fights

- **Line:** "New skill: Snowball Fights. War is hell. This is just cold."
- **Trained by:** hitting another player with a snowball (a projectile hit with players on both ends). Throwing still
  trains combat throws.
- **Unlocks:** 20 Packed: crouch to pack a snowball harder, and it knocks a friend back. 45 Snow Fort: snow walls you
  build soak up snowballs. 70 Snow Volley: throw three at once. 99 Snow Champion: the last player unhit in a
  snowball fight warms everyone who played.
- **Branch, Snowball General:** 15 Ice Core (a snowball with ice in it slows the friend it hits) · 30 Down the Collar (a
  hit leaves a friend shivering for a moment) · 50 Snowman Decoy (a snowman you build draws snowballs and mobs) · 70
  Avalanche (a snowball at a snowy slope brings the snow down on whoever is below) · 90 Truce (call a truce and every
  snowball in the air drops harmless).
- **Bonus:** +30% snowball range; −50% chill from being hit.

## Collision check

Checked against the 30 core skills ([perk-trees-30.md](perk-trees-30.md), the skills tab, spellcraft), waves 1 to 3,
the skill JSONs and the feats, and against the sibling file's skills (Hydrology, Logistics, Caravaneering, Masonry,
Pottery, Fermentation, Preserving, Programming, Musicianship, Curating, Property, Watchkeeping, Bushcraft, Salvage,
Teaching, Gardening, Dyeing, Cybernetics):

- **Near, kept distinct:** Percussive Maintenance thumps a broken machine back by luck; Engineering's Field Repair
  wrenches it back every time. Clumsiness's Trip knocks you both down, where Running Away's Distraction
  throws an item. Getting Ambushed reacts to unseen hits; Dodging is near misses and Last Legs is low health. Standing
  Still's Eye of Calm is hearing, not Sentinel's Anchor (no knockback while still), and it never touches Napping's chair.
  Hoarding's Hoard Sense counts what you have at home, where Tidying's Where Did I Put It finds the chest; the Packrat
  feat is a belt pouch. Insomnia's Waking Dream is from lost sleep, not Resonance (the Unshaken feat), and Up All Night
  works only while you're awake, unlike Middle Management's weekly Overtime. Improvised Armour is junk worn, Improvised
  Weapons junk swung. Hats' Boomerang Brim is a hat, not Throwing's returning blades. Bird Feeding feeds wild birds;
  Petting and Husbandry don't. Seed Spitting never sprouts a fruit tree, because grafting stays the way to one
  (DESIGN-CALLS § fruit trees and grafting). Snowball Fights trains only on players; Throwing keeps combat throws.
- **Renamed for clashes:** Bird Feeding's Shiny became Trinket (Bartering has Shiny), and Snowball Fights' 99 is Snow
  Champion, not Last One Standing (Carousing's).
- **Unlocks that add a thing:** Allergies' sneeze is the one new effect, a stagger and a sound.
