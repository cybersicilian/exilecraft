# Niche skills: the first sixteen

**Kept (Ian, 2026-11-29):** all sixteen below. Building them is #836; the bench is #837.

Ian, 2026-11-29: skills are hidden until found, so asymmetry is fine and more skills are better, comedic ones
included, with Dungeon Crawler Carl as the touchstone: narrow skills you level by doing the thing, often absurd, each
announced when found. An action may train several distinct skills at once. The bar every skill clears, and the
defaults, are in [DESIGN-CALLS.md § skills: asymmetry is fine](DESIGN-CALLS.md#skills-asymmetry-is-fine-more-is-better-ian-2026-11-29).
Names, lines and verbs here are our own.

Each skill below has:

- **Line:** the Ledger's discovery toast (`"discovered"` in its JSON).
- **Trained by:** the action and the event it hangs on. Nothing adds work to a tick: XP rides events the game already
  fires, and the two distance skills read the vanilla stat once a second on the stamina tick that already runs.
- **Unlocks:** fixed, the same for everyone, at 20, 45, 70 and 99.
- **Branch:** one branch of five perks at 15, 30, 50, 70 and 90. Every node is a verb.
- **Bonus:** the flat bonus at 99, read by `skills/SkillPassives`.

They sit in no area (areas only ever grouped the visible list), and none needs a background. Node names are
placeholders, as everywhere else.

## Getting hurt

### Falling

- **Line:** "New skill: Falling. You've been training for this since you learned to climb."
- **Trained by:** living through fall damage, more for longer falls (`LivingFallEvent`). A roll still trains Agility
  too.
- **Unlocks:** 20 Splat Sense: the block you're falling toward glows red when the landing would down you. 45 Belly
  Flop: water of any depth breaks any fall, with a slap. 70 Superhero Landing: a fall of 12 blocks or more knocks back
  everything within 3 blocks of where you land. 99 Bounce Back: a fall can down you but never kill you.
- **Branch, Pratfall:** 15 Soft Target (land on a mob and it takes the fall) · 30 Spring Heels (beds, hay, wool and
  slime bounce you most of the way back up) · 50 Cannonball (landing in water throws it out, putting out fires and
  soaking foes within 3 blocks) · 70 Walk It Off (a limb hurt in a fall heals while you keep walking) · 90 Comet
  (from 30 blocks up with nothing in hand, you land in a crater and throw foes clear).
- **Bonus:** −50% fall damage; −30% limb injury from falls.

### Running Away

- **Line:** "New skill: Running Away! Bravery is a stat for other people."
- **Trained by:** a hostile losing track of you while you're under half health (`LivingChangeTargetEvent`, target
  dropped).
- **Unlocks:** 20 Hear Them Coming: whatever is chasing you sounds louder, from its direction. 45 Slam: a door or
  gate you sprint through shuts behind you. 70 Out of Sight: break line of sight for three seconds and your pursuers
  forget you. 99 Exit Stage Left: once a fight, under a quarter health, your sprint leaves a smoke cloud foes can't
  see through.
- **Branch, Coward:** 15 Distraction (throw any item and a mob chasing you stops to sniff it) · 30 Play Dead (lie
  still and animals and undead lose interest) · 50 Scream (a shriek that calls guards, golems and allies to you) ·
  70 Not the Fastest (pass an ally and whatever chases you picks them instead) · 90 Live to Run Again (once a day,
  the hit that would down you while you flee misses).
- **Bonus:** +20% sprint speed while hurt and hunted; −30% stamina spent fleeing.

### Last Legs

- **Line:** "New skill: Last Legs. By our count you should be dead. Noted."
- **Trained by:** surviving a hit that leaves you under a tenth of your health (`LivingDamageEvent.Post`).
- **Unlocks:** 20 Pulse: at low health your heartbeat points toward the nearest threat. 45 Adrenaline Dump: dropping
  under a tenth fills the adrenaline gauge. 70 Limp Along: a broken leg still walks, slowly, instead of crawling. 99
  Cornered: under a tenth of your health, every hit you land staggers.
- **Branch, Hard to Kill:** 15 Grit Teeth (eat and drink in a fight without slowing, under half health) · 30 Bad
  Omen (a mob that saw you survive at low health backs off a moment before it comes again) · 50 Bite the Bullet
  (under a quarter health, wound slowness and fatigue don't apply) · 70 Death Grip (under half health you can't be
  disarmed or knocked off a mount) · 90 Not Today (once a day, when you'd be downed, you're thrown to the nearest safe
  block with 1 health instead).
- **Bonus:** +30% natural healing under half health; +20% damage resistance under a tenth.

### Bomb Squad

- **Line:** "New skill: Bomb Squad. Your eyebrows will grow back. Statistically."
- **Trained by:** living through an explosion, killing a creeper mid-hiss, snuffing a lit charge
  (`ExplosionEvent.Detonate`, `LivingDeathEvent`). Setting charges stays Siegecraft's Sapper.
- **Unlocks:** 20 Fuse Sight: a lit fuse shows a ring that closes as it burns. 45 Snip: shears cut a lit TNT's fuse
  and it drops whole. 70 There There: patting a hissing creeper (sneak-use, empty hand) resets its fuse, once each.
  99 Return to Sender: a thrown bomb, fireball or ghast shot can be caught in hand and thrown back.
- **Branch, Duck and Cover:** 15 Hit the Deck (crouching halves blast knockback and limb damage) · 30 Hot Potato (pick
  up a primed TNT and throw it) · 50 Smother (a wool block set on a lit charge muffles it to a puff) · 70 Chain Break
  (snuffing one charge stops the chain beside it) · 90 Shaped Charge (relight a snuffed TNT facing one way and it
  blasts only forward).
- **Bonus:** −40% explosion damage; +30% gunpowder from creepers and charges you snuff.

## Fighting dirty

### Improvised Weapons

- **Line:** "New skill: Improvised Weapons. That was a frying pan. We hope you know that."
- **Trained by:** hurting a foe with anything not tagged a weapon: pans, tools, fish, logs, a carried block
  (`LivingDamageEvent`, held item outside the weapon tags).
- **Unlocks:** 20 Bonk: pans and pots stagger, with the sound. 45 Chair Shot: a block carried with Carry On can be
  swung once, and breaks. 70 Fish Slap: a raw fish hits like a sword of your act and knocks foes far back. 99
  Anything Goes: any item in hand hits like a weapon of your act.
- **Branch, Bar Brawl:** 15 Broken Bottle (smash a glass bottle on a foe and it becomes a dagger that lasts a few
  hits) · 30 Pan Block (raise a pan or pot as a shield) · 50 Table Flip (flip a table
  beside you up as a wall that stops arrows for five seconds) · 70 Haymaker (a tool's charged swing knocks the foe's held item away) · 90 Tavern Legend (in a tavern brawl
  townsfolk cheer, and each hit you land heals you).
- **Bonus:** +50% damage with non-weapons; tools used as weapons wear 30% slower.

### Trapfinding

- **Line:** "New skill: Trapfinding. Most people learn this one exactly once."
- **Trained by:** setting off or disarming a trap in a structure: tripwire, pressure plate, dispenser trap, trapped
  chest (block events, with a structure lookup on the block). Exploration still trains from the dungeon.
- **Unlocks:** 20 Glint: tripwires and pressure plates in structures glint within 6 blocks. 45 Disarm: sneak-use a
  tripwire or plate to take it whole. 70 Trap Sight: dispensers, pistons and TNT wired to a trap show through walls
  nearby. 99 Turnabout: a disarmed trap can be re-armed to face where you choose.
- **Branch, Delver:** 15 Ten-Foot Pole (poke the floor ahead with a stick to set traps off from range) · 30 Stepping
  Stones (you know which blocks of a trapped floor are safe) · 50 Light Fingers (open a trapped chest without setting
  it off) · 70 Cut Loose (break out of webs, nets and snares in one swing) · 90 Dungeon Sense (stepping into a
  structure, you know how many traps it holds).
- **Bonus:** −50% trap damage; +30% loot from trapped chests.

### Rummaging

- **Line:** "New skill: Rummaging. Loot isn't a hobby. It's a lifestyle."
- **Trained by:** opening a loot container for the first time: Lootr chests, barrels, pots (Lootr's open event).
- **Unlocks:** 20 Rattle: rattle a container to hear whether it's worth opening. 45 False Bottom: one container in ten
  has a hidden compartment with one more roll. 70 Second Look: search a looted container for the one thing everyone
  missed. 99 Loot Goblin: the first container you open in each structure rolls twice.
- **Branch, Magpie:** 15 Nose for It (a nudge toward the nearest unopened loot within 16 blocks) · 30 Grab Bag
  (shift-click takes everything worth having and leaves the junk) · 50 Junk Sense (junk in a container shows grey) ·
  70 Pawn (any tavern keeper buys loot, no questions asked) · 90 Jackpot (once a day, a container gives its best
  roll).
- **Bonus:** +20% loot rolls in structure containers; +30% coin found in them.

### Vandalism

- **Line:** "New skill: Vandalism. The dungeon's cleaning staff hate you specifically."
- **Trained by:** smashing pots, barrels, crates, windows and furniture in structures you didn't build (block break and
  projectile impact, with a structure lookup).
- **Unlocks:** 20 Pot Luck: smashed pots in structures can drop coin or a key. 45 Shoulder Barge: sprint into a door,
  pane or fence gate to burst through. 70 Wrecking: a charged swing knocks a structure's walls down a block at a time
  (never its protected parts). 99 Clean Sweep: a room with every pot smashed gives up a hidden cache.
- **Branch, Hooligan:** 15 Brick Through the Window (a thrown rock or egg shatters glass loudly and draws mobs there)
  · 30 Tip Over (shove a bookshelf, barrel or crate onto a foe to pin it) · 50 Tag (paint a mark on any wall that
  only your group sees, as a waypoint) · 70 Demolition Derby (a mount or cart you drive smashes crates and fences) ·
  90 Bull in a China Shop (sprint through a room and every pot and pane you touch breaks, each one healing you a
  little).
- **Bonus:** +30% loot from smashed pots and crates; tools wear 30% slower on structure blocks.

## Town life

### Gossip

- **Line:** "New skill: Gossip. Did you hear? You have a skill now. Don't tell anyone."
- **Trained by:** talking with townsfolk without trading (each person's first chat of the day) and overhearing two
  townsfolk talk (entity interact). Trade still trains on buying and selling.
- **Unlocks:** 20 Rumour: once a day each townsfolk can point you at a place the town has heard of. 45 Busybody: see
  who in a town likes whom, and what each wants. 70 Introductions: a townsfolk who likes you sends word ahead, so you
  arrive at the next town known, not as a stranger. 99 Everyone's Business: the Ledger lists the mood and news of
  every town you've visited.
- **Branch, Grapevine:** 15 Eavesdrop (stand near two townsfolk talking and hear their news) · 30 Name Drop (mention a
  townsfolk who likes you and the listener warms to you) · 50 Tall Tales (tell a quest-giver about a boss you beat
  and they offer more) · 70 Snitch (report a raider camp to a town guard and the guards march on it) · 90 Spin
  Doctor (once a week, talk a town out of a grudge against you).
- **Bonus:** +50% rumour range; +30% chance a townsfolk has news.

### Carousing

- **Line:** "New skill: Carousing. Your liver has filed a formal complaint."
- **Trained by:** drinking ale, mead, beer and wine, more in a tavern with company (use-item finish on the alcohol
  tag).
- **Unlocks:** 20 Hold Your Drink: one more drink before Tipsy turns to Drunk. 45 Liquid Courage: fear effects can't
  take you while Tipsy. 70 Drunken Sway: while Drunk, some melee hits sway past you. 99 Bottomless: you're Drunk only
  when you choose (raise a mug to let it in).
- **Branch, Tavern:** 15 Toast (raise a mug and everyone drinking within 8 blocks gets your drink's effect too) ·
  30 On the House (each tavern pours you one free drink a day) · 50 Belch (clears your nausea and sends chickens
  running) · 70 Drinking Contest (challenge a townsfolk: win their purse or a rumour; lose and wake up somewhere odd) ·
  90 Last One Standing (the morning after, your hangover goes to whoever drank with you).
- **Bonus:** +40% drink effect duration; −40% hangover length.

### Eating

- **Line:** "New skill: Eating. You've been in training for this your whole life."
- **Trained by:** finishing a dish, more for one you've never eaten and for big ones (use-item finish on food). Meals
  keep feeding the XP multiplier as they do now.
- **Unlocks:** 20 Eat on the Move: eat at full walking speed. 45 Wolf It Down: once a fight, eat a dish in one bite.
  70 Second Helping: hold one more table effect at a time. 99 Bottomless Pit: eat past full, and the extra calories
  wait as a reserve.
- **Branch, Gourmand:** 15 Sniff (smell whether food has turned before you eat it) · 30 Leftovers (a dish you stop
  halfway goes back in its bowl as a half portion) · 50 Spread (set a dish on a table and everyone who eats from it
  gets its table effect) · 70 Eating Contest (beat a townsfolk at an eating contest and they cook for you once a day) · 90
  Pie Face (throw any pie to blind and slow).
- **Bonus:** +30% calories from food; +20% table effect duration.

### Napping

- **Line:** "New skill: Napping. Finally, something you're naturally gifted at."
- **Trained by:** sleeping through a night, and sitting on furniture for a minute (wake-up event; seat dismount).
- **Unlocks:** 20 Power Nap: a minute in a chair refills stamina. 45 Dreams: some nights you wake with a Ledger hint
  you didn't have. 70 Snore: nothing spawns within 16 blocks of you while you sleep. 99 Lucid: name a kind of place
  before you sleep and wake knowing its direction, once a night.
- **Branch, Lie-In:** 15 Catnap (a daytime lie-down in any bed heals limbs) · 30 Sleep Talk (wake knowing what a
  townsfolk under the same roof dreamed: a want or a rumour) · 50 Well Rested (waking at home gives a morning buff for
  work) · 70 Early Bird (you wake on your own just before a raid or invasion) · 90 Dream Walk (once a night, look out
  from your bed as a ghost and see 32 blocks around it).
- **Bonus:** +30% limb healing while asleep; −20% calories burned overnight.

## Outdoors

### Firemaking

- **Line:** "New skill: Firemaking. Welcome to the cutting edge of 400,000 BC."
- **Trained by:** lighting fires, campfires and torches by hand, and relighting snuffed ones (use-on-block with a
  fire starter).
- **Unlocks:** 20 Rain Fire: light a campfire in the rain. 45 Relight: walk past a snuffed torch with a lit one in
  hand and it lights. 70 Smoke Signal: throw a blanket over a campfire to send a puff your allies see on their maps.
  99 Bonfire: a 3x3 of campfires burns as one bonfire that stops hostiles spawning within 24 blocks.
- **Branch, Hearth:** 15 Bank the Fire (a banked campfire keeps its embers overnight and relights at a touch) · 30
  Fire Walk (cross fire and campfires without burning) · 50 Firebreak (a fire you put out spreads no further, and its
  burnt blocks drop charcoal) · 70 Ember Eyes (fires, furnaces and lava glow through walls within 16 blocks) · 90
  Tame the Blaze (point at a spreading fire and it stops spreading).
- **Bonus:** −30% fuel burned by fires you lit; +50% Healing Campfire radius around them.

### Petting

- **Line:** "New skill: Petting. This is the most important skill in the game. We are not joking."
- **Trained by:** petting an animal (sneak-use, empty hand), once per animal per day (entity interact). Husbandry
  still trains on breeding and keeping.
- **Unlocks:** 20 Friendly: wild animals you've petted don't flee you. 45 Good Boy: a petted wolf, cat or fox follows
  you for a day. 70 Calm: petting an angry neutral (wolf, llama, panda, golem) calms it. 99 Pet Anything: once a day,
  pet a hostile mob and it stops fighting for ten seconds, confused.
- **Branch, Animal Friend:** 15 Scritches (a petted animal heals a little, and purrs or wags) · 30 Trick (a pet you
  pet often learns sit, fetch or heel) · 50 Pack Leader (wolves you've petted join your fights) · 70 Emotional
  Support (a petted animal beside you clears fear and tiredness) · 90 Beast Talk (hear one line of what an animal is
  thinking; sometimes useful, usually about food).
- **Bonus:** +30% taming chance; tamed animals you pet take 30% less damage.

### Swimming

- **Line:** "New skill: Swimming. Like walking, but wet, and with more drowning."
- **Trained by:** distance swum (the vanilla stat, read on the stamina tick).
- **Unlocks:** 20 Tread Water: use items and eat while swimming. 45 Dive: sneak to sink fast and swim along the
  bottom. 70 Salmon Leap: swim up waterfalls and leap from water onto a ledge two blocks up. 99 Lifeguard: tow a
  downed ally through water at full speed, and they can't drown.
- **Branch, Strokes:** 15 Breaststroke (fish and drowned don't notice you swimming) · 30 Undertow (pull a foe under
  and it can't surface for 3 seconds) · 50 Water Fight (swing any weapon at full speed in water) · 70 Lungful (one
  breath at the surface refills all your air) · 90 Gills (after drinking water, breathe underwater for a minute).
- **Bonus:** +30% swim speed; +50% breath.

### Riding

- **Line:** "New skill: Riding. The horse did most of the work, but sure."
- **Trained by:** distance ridden on a living mount (the vanilla stat, read on the stamina tick). Husbandry still
  trains on breeding.
- **Unlocks:** 20 Bareback: ride a tamed horse without a saddle, a little slower. 45 Come Here: call your mount from
  within 64 blocks. 70 Leap Across: jump from your mount to another mount or a ledge. 99 Trick Rider: stand in the
  saddle at a gallop and shoot as steady as on foot.
- **Branch, Horsemanship:** 15 Read the Horse (see a horse's speed, jump and temper before taming it) · 30 String
  (lead three mounts in a line) · 50 Gallop (double-tap forward for a burst that tires your mount) · 70 Ride Down (a
  galloping mount tramples small foes) · 90 Bond (your mount is downed instead of killed while you ride it, and limps
  home).
- **Bonus:** +20% mount speed; mounts tire 30% slower.

## Bench (one line each, for a later wave)

- **Helm:** steering Create Aeronautics ships and airships. Read the wind, dock without a bump, ram.
- **Pest Control:** stomping silverfish, endermites and Spawn's ants. Stomp-kills, bait, nest finding.
- **Stargazing:** looking at the night sky through a spyglass. Tell the time, read the moon's effect on mobs, spot
  falling stars.

## Collision check

Checked against the 30 skills' nodes ([perk-trees-30.md](perk-trees-30.md)), the feats, and the dish and flask effects
in the skills tab:

- **Near, kept distinct:** Falling's Bounce Back, Last Legs' Not Today and Running Away's Live to Run Again all save
  you once, but each from its own cause (a fall, any blow, a blow while fleeing). Second Wind (feat) gets you up
  *after* you're downed; these stop the downing. Napping's Snore keeps spawns away; Light Sleeper (feat) only wakes
  you. Swimming's Gills is breath; Diver (feat) is sight. Eating's Sniff is spoiled food; Keen Nose (dish) is
  forage. Riding's Trick Rider is shooting from the saddle; Warrior's Mounted is melee.
- **Plugs in, no new system:** adrenaline (Last Legs), Tipsy and Drunk (Carousing), table effects and calories
  (Eating), the Ledger's hints (Napping), Carry On (Improvised Weapons), Lootr (Rummaging), townsfolk moods and wants
  (Gossip), Healing Campfire (Firemaking), First Aid's limbs (Falling, Last Legs).
- **Renamed for clashes:** Whistle (Summoning's Conductor), Hobble (Throwing's Skirmisher), Catch (Throwing's Quick
  Catch, Gunsmithing's Safety Catch), Shake (Farming's Shake the Tree). Sand in the Eyes became Table Flip, since
  Throwing's Dirty Fighting already blinds with sand. Bees left Petting's Calm, since Husbandry's Smoker calms hives.
  Running Away's Out of Sight works only while you flee; Throwing's Vanish is stealth.
- **Rule checks:** no node raises a cap or unlocks a recipe (Eating Contest gets you a meal, not a recipe), and no
  bonus stat repeats another skill's (Trade keeps relationship speed; Gossip's is rumour range).
