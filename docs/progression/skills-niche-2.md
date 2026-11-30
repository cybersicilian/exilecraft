# Niche skills: wave 2

**Kept (Ian, 2026-11-29):** all fifteen below. Building them is #894.

The second wave, after Ian kept all sixteen of [wave 1](skills-niche.md) (2026-11-29). It covers the three benched
skills, Helm, Pest Control and Stargazing, plus twelve new ones. The rules, the format and the bar are the same as
wave 1, and so is the touchstone (Dungeon Crawler Carl). Each skill has a discovery line, an action and the event
that trains it, unlocks at 20, 45, 70 and 99, one branch of five verbs at 15 to 90, and a flat bonus. Nothing adds
work to a tick. Distance and condition skills read once a second on the stamina tick that already runs; Disguise
checks a small box around you every five seconds. Node names are placeholders.

Hooks it leans on that exist: Exposure's cameras, Create: Ornithopter Glider and the back-worn elytra, Create
Aeronautics ships, the garbage landfills (`exile/garbage`), First Aid's downed state, Ribbits' frogs, WilderNature's
bounties, vanilla treasure maps, brushing and pointed dripstone. One hook is new: Freeloading needs a "made by" mark
on dishes and beds, which nothing carries yet.

## Underground and weather

### Digging

- **Line:** "New skill: Digging. You found the floor. Then you kept going."
- **Trained by:** digging dirt, sand, gravel, clay and snow with a shovel, and brushing suspicious blocks (block break
  with a shovel; brush finish). Mining keeps ore and stone.
- **Unlocks:** 20 Buried Sense: suspicious sand and gravel within 8 blocks glint. 45 Burrow: crouch-dig straight down
  two blocks and pull the dirt in over you. 70 X Marks the Spot: a treasure map's mark glints in the ground within 16
  blocks. 99 Archaeologist: a block you brush rolls twice.
- **Branch, Dig Site:** 15 Steady Brush (a brush never breaks a find) · 30 Clay Nose (clay beds and Species' dig sites
  glint within 16 blocks) · 50 Backfill (one swing refills a hole you dug) · 70 Mole (dig through dirt and sand at a
  sprint without stopping) · 90 Sinkhole (stamp three times and the ground under a foe gives way, dropping it two
  blocks down).
- **Bonus:** +50% shovel speed; +30% finds from brushing.

### Spelunking

- **Line:** "New skill: Spelunking. It's dark down here, and frankly that's on you."
- **Trained by:** moving through caves in total darkness (light 0, under the surface), read on the stamina tick.
- **Unlocks:** 20 Click: a click shows the walls around you as outlines for a second. 45 Draft: feel the air, a nudge
  toward the nearest way up. 70 Squeeze: crawl through one-block gaps at walking speed. 99 Soft Steps: sculk and the
  warden don't hear you crawl.
- **Branch, Caver:** 15 Glow Smear (rub glow lichen on a wall as a lasting trail mark) · 30 Cave Ears (hear water and
  lava moving behind the walls, and where) · 50 Stalactite Drop (strike pointed dripstone and it falls where you look)
  · 70 Cave-In (strike a gravel or sand ceiling and all of it comes down on whatever is below) · 90 Deep Dweller (in
  total darkness, hostiles can't see you beyond 4 blocks).
- **Bonus:** +30% movement speed in the dark; −30% stamina spent crawling.

### Pest Control

- **Line:** "New skill: Pest Control. Somebody has to. Apparently it's you."
- **Trained by:** killing vermin: silverfish, endermites, Spawn's ants, cave spiders (`LivingDeathEvent` on a vermin
  tag).
- **Unlocks:** 20 Stomp: walking over vermin kills them. 45 Infestation Sense: infested stone glints within 8 blocks.
  70 Bait: a pile of rotten flesh draws vermin out of their nests to it. 99 Nothing Crawls Out: an infested block you break
  releases nothing.
- **Branch, Exterminator:** 15 Swatter (a book or paper in hand kills vermin in one swat) · 30 Smoke Out (a campfire
  at a tunnel mouth drives vermin out of it) · 50 Fumigate (a splash brew thrown into a nest clears it) · 70 Squeaky
  Clean (a house you've cleared spawns no vermin) · 90 Pied Piper (play any instrument and vermin follow wherever you
  lead).
- **Bonus:** +50% damage to vermin; −50% poison and bite damage from them.

### Storm Chasing

- **Line:** "New skill: Storm Chasing. Standing in a thunderstorm on purpose. Bold."
- **Trained by:** being out under open sky in a thunderstorm (stamina tick), more for a lightning strike near you.
- **Unlocks:** 20 Strike Sense: where lightning is about to land glows a second ahead. 45 Grounded: standing on copper,
  lightning can't hurt you. 70 Lightning Rod: hold one and the next strike within 32 blocks comes to you, harmlessly.
  99 Struck Twice: a strike on you charges your weapon for a minute, and its hits arc to a second foe.
- **Branch, Stormrider:** 15 Rain Dance (crouch-jump in the rain and it keeps raining over you a while longer) · 30
  Charged Up (a creeper near a strike you called turns charged) · 50 Static (in a storm, your touch staggers a foe) ·
  70 Eye of the Storm (lightning never lands within 8 blocks of you unless you call it) · 90 Thunderclap (once a
  storm, call a strike down on the block you look at).
- **Bonus:** −50% lightning damage; +30% movement speed in storms.

## Sky and travel

### Gliding

- **Line:** "New skill: Gliding. Like falling, but you meant it."
- **Trained by:** distance glided on an elytra or an ornithopter glider (the vanilla stat, on the stamina tick).
- **Unlocks:** 20 Thermals: rising air over fires, campfires and lava lifts you. 45 Pull Up: pull up hard to land at
  any speed unhurt. 70 Ridge Lift: the wind off a cliff face holds you up while you ride along it. 99 Soaring: on a
  thermal you climb as high as you like.
- **Branch, Aerialist:** 15 Barrel Roll (roll mid-glide to dodge projectiles) · 30 Strafe (shoot or throw while gliding,
  at full aim) · 50 Dive Bomb (in a steep dive, what you let go of lands where you aim) · 70 Slipstream (glide behind an
  ally and spend nothing) · 90 Flying V (allies gliding behind you match your speed).
- **Bonus:** +30% glide distance; −30% elytra wear.

### Helm

- **Line:** "New skill: Helm. A ship is a boat that got ideas."
- **Trained by:** distance steered in boats and rafts and at the helm of Create Aeronautics ships and airships.
- **Unlocks:** 20 Read the Wind: see the wind's direction and strength at the helm. 45 Dock: bring a ship alongside a
  pier and it stops dead, no bump. 70 Ram: steer into a mob or another ship and it takes your speed as damage. 99 All
  Hands: allies aboard your ship can't fall overboard.
- **Branch, Seamanship:** 15 Steady Deck (no sway or nausea aboard, in any weather) · 30 Ice Run (a boat on ice turns as
  sharp as on water) · 50 Man Overboard (throw a lead to an ally in the water and haul them aboard) · 70 Hard About
  (turn a ship on the spot) · 90 Dark Running (at night with no lights lit, your ship can't be seen beyond 32 blocks).
- **Bonus:** +20% boat and ship speed; −30% fuel burned at your helm.

### Stargazing

- **Line:** "New skill: Stargazing. The sky is enormous and has no idea who you are."
- **Trained by:** looking at the night sky through a spyglass, once per direction per night (spyglass use, aimed
  above the horizon).
- **Unlocks:** 20 Tell the Time: one look at the sky gives you the exact hour. 45 Moon Lore: see how tonight's moon
  changes the mobs. 70 Falling Star: spot one and see where it lands; it leaves a rock holding a raw gem of your act.
  99 Navigator: by the stars, mark where you stand on any map at night, even unmapped land.
- **Branch, Night Sky:** 15 North Star (one star always points north) · 30 Make a Wish (wish on a falling star and your
  next catch, harvest or chest gives its best) · 50 Meteor Watch (a night of watching can bring one more falling star)
  · 70 Lunar Calendar (see the moon's phase for the next seven nights) · 90 Star-Crossed (two players stargazing
  together each get a wish).
- **Bonus:** +30% spyglass zoom; +50% falling star chance.

### Getting Lost

- **Line:** "New skill: Getting Lost. You have no idea where you are. Neither do we."
- **Trained by:** travelling where none of your maps reach (the survey map's revealed set, on the stamina tick).
- **Unlocks:** 20 Breadcrumbs: for an hour you leave footprints only you can see. 45 Happy Accident: while lost,
  you're nudged toward a structure you've never seen. 70 Local Knowledge: the first townsfolk you meet while lost draws
  you a map of the land around their town. 99 Lost and Found: you can feel the direction of anything you dropped and
  lost.
- **Branch, Wanderer:** 15 Bushwhack (while lost, brush, shallow water and snow don't slow you) · 30 Asking for
  Directions (any townsfolk points you to your nearest town) · 50 Lucky Find (a chest you find while lost is never
  empty) · 70 Feral (after a day lost, wild animals treat you as one of their own) · 90 Trail Gone Cold (whatever hunts
  you loses your trail at every river you cross).
- **Bonus:** +20% walking speed off roads; −30% calories spent travelling wild.

## Sneaky and strange

### Disguise

- **Line:** "New skill: Disguise. Nobody has noticed. Somehow."
- **Trained by:** walking among hostiles while wearing a mob's head without being noticed (a small box check around
  you every five seconds, on the stamina tick).
- **Unlocks:** 20 Family Resemblance: a head fools its whole family (a zombie head fools husks and drowned). 45 Walk
  Among Them: in its head, its mobs ignore you until you strike. 70 Undercover: with an illager banner on your back,
  patrols and outposts let you pass. 99 Master of Disguise: any head fools every mob of its dimension.
- **Branch, Method Actor:** 15 In Character (crouch and the head makes its mob's sound) · 30 Siren Call (call the head's
  mobs to a spot you look at) · 50 Turncoat (your first strike from disguise is blamed on the nearest mob, and they turn
  on each other) · 70 Costume Change (swap heads mid-fight) · 90 Identity Crisis (a mob that sees through you stands
  confused for five seconds).
- **Bonus:** −50% detection range while wearing a head; +30% damage on your first strike from disguise.

### Photography

- **Line:** "New skill: Photography. Pics, or it didn't happen."
- **Trained by:** the first photo of each mob kind, biome, structure and boss (Exposure's capture).
- **Unlocks:** 20 Viewfinder: the camera names what's in frame. 45 Flash: a flash in the dark blinds what it hits for
  a moment. 70 Wanted Poster: give a town board a photo of a mob kind and WilderNature posts a bounty on it. 99
  Portrait: hang a framed photo of a townsfolk in their home and they like you for it.
- **Branch, Paparazzi:** 15 Candid (a photo doesn't alert what you shoot) · 30 Long Lens (read a far structure's name
  through the lens) · 50 Spirit Photography (a photo shows ghosts and invisible things nearby) · 70 Postcard (send a
  photo to an ally and its place marks their map) · 90 Photo Finish (a print of a boss you beat sells to any town for a
  fortune in its act's coin).
- **Bonus:** +30% shots per film roll; +50% flash range.

### Licking

- **Line:** "New skill: Licking. Please stop."
- **Trained by:** licking things: sneak-use with an empty hand on a block, or on a held brew or drop (a contextual key
  rule beside Petting on animals and Hugging on players).
- **Unlocks:** 20 Taste Test: lick an unknown brew to learn its effect without drinking it. 45 Salt Lick: lick a
  mineral block to refill your stamina, once an hour. 70 Battery Test: lick a powered block to read its charge, and
  wake right up. 99 Know It by Taste: lick any block to learn what it is and where it's found.
- **Branch, Connoisseur:** 15 Frozen Pole (lick ice and stick fast: nothing can move you either) · 30 Toad Lick (lick a
  Ribbits frog for a short vision in which hostiles glow) · 50 Lick Your Wounds (stop a cut bleeding) · 70 Acquired
  Taste (lick a mob's drop to learn what dropped it and where they live) · 90 Tastes Like Victory (lick your weapon
  after a kill and the next hit lands a critical).
- **Bonus:** −50% harm from licking something bad; +30% from salt licks.

### Waste Management

- **Line:** "New skill: Waste Management. Glamorous? No. Essential? Also no. Yet here we are."
- **Trained by:** sinking garbage into a landfill (the garbage sinks).
- **Unlocks:** 20 Sort: shift-click a landfill to empty every garbage item from your bags into it. 45 Dumpster Diving:
  once a day, search a landfill and pull out one thing worth having. 70 Burn Pile: garbage on a campfire burns away
  with a stink that keeps mobs off for a minute. 99 Treasure in Trash: garbage you sink sometimes comes back as a
  nugget of its act's metal.
- **Branch, Sanitation:** 15 Litter Pick (walk over dropped garbage and it goes straight into your bag) · 30 Garbage Day
  (once a week, townsfolk bring their garbage to your landfill and leave a coin) · 50 Stink Bomb (throw a stack of
  garbage and mobs flee from where it lands) · 70 Hold Your Nose (stink and foul gases don't sicken you) · 90 Landlord
  (every town keeps a standing request for you to haul its garbage).
- **Bonus:** +50% coin from garbage requests; garbage weighs 50% less.

## Friends

### Hugging

- **Line:** "New skill: Hugging. Consent confirmed. Carry on."
- **Trained by:** hugging another player (sneak-use, empty hand), once per pair per hour.
- **Unlocks:** 20 Warm Hug: a hug clears chill. 45 Pat on the Back: a pat clears nausea, and Drunk drops to Tipsy. 70
  Pick Me Up: lift a downed friend and carry them. 99 Group Hug: everyone in one hug shares the best table effect
  among them.
- **Branch, Embrace:** 15 Bear Hug (hug a foe and hold it for two seconds) · 30 Long Embrace (a long hug heals a
  limb) · 50 Pep Talk (a hug refills a friend's stamina) · 70 Shoulder to Cry On (a hug clears fear and quiets a
  friend's wound pain for a minute) · 90 Don't Let Go (hold a friend's hand: if one of you falls, the other catches them).
- **Bonus:** +50% healing from hugs; a hugged friend regains stamina 30% faster for a minute.

### Freeloading

- **Line:** "New skill: Freeloading. Your friends have noticed. They're talking about it."
- **Trained by:** eating or sleeping in another player's home (the home's bounds; once per host per five minutes). A "made by" mark
  on dishes was the first draft; it would split dish stacks by cook, so the home stands in for it (#999).
- **Unlocks:** 20 Smell Dinner: you know when a friend finishes a dish within 64 blocks. 45 Couch Surf: a friend's home
  counts as yours for the XP multiplier. 70 Borrowed: tools you take from a friend's chest wear only once you give them
  back. 99 Houseguest: townsfolk let you sleep in their homes, and those count as yours too.
- **Branch, Mooch:** 15 Seconds (eat twice from a friend's spread) · 30 Doggy Bag (take a portion of a friend's dish to
  go) · 50 Dine and Dash (once a day, walk out on a tavern tab) · 70 Sob Story (a townsfolk who likes you lends you coin
  you never repay) · 90 Guilt Trip (a friend who cooks while you're near makes one more portion, for you).
- **Bonus:** −50% inn and tavern prices; borrowed tools wear 30% slower.

### Coaching

- **Line:** "New skill: Coaching. You didn't fight. But you had opinions."
- **Trained by:** an ally killing a foe within 8 blocks of you while you've dealt no damage for ten seconds
  (`LivingDeathEvent`, checking players near the kill).
- **Unlocks:** 20 Callout: point at a foe and it glows for your allies. 45 Watch Out: an ally about to be hit from
  behind hears your warning. 70 Game Plan: mark a spot, and allies who reach it get a short burst of speed. 99
  Halftime: once a fight, call a timeout and every ally near you gets a quarter of their stamina back.
- **Branch, Sideline:** 15 Told You So (when a foe you called out hits an ally, you both gain adrenaline) · 30 Hype
  (cheer and allies within 8 blocks gain adrenaline) · 50 Scouting Report (watch a foe for three seconds and everyone
  sees its weak limb) · 70 Read the Play (you and your allies see where a foe is about to strike) · 90 Championship
  Season (while you coach, allies within 16 blocks never lose a charge or combo to a hit).
- **Bonus:** +30% callout range; allies near you gain adrenaline 20% faster.

## Collision check

Checked against the 30 core skills ([perk-trees-30.md](perk-trees-30.md)), wave 1 ([skills-niche.md](skills-niche.md)),
the feats, and the dish and flask effects:

- **Near, kept distinct:** Spelunking's Deep Dweller works in total darkness, and Throwing's Rogue stealth works
  anywhere. Getting Lost's Breadcrumbs and Lost and Found aren't the way home, which is the Wayfinder feat. Storm
  Chasing's Rain Dance keeps the rain going; the Weatherwise feat only foretells it. Coaching's Hype and Read the Play
  are callouts, not songs, so they stay apart from Performance's Herald and Chorus. Hugging heals by touch, not
  medicine or wards (Warding). Licking's Taste Test names a brew without drinking it, where Alchemy steers the brew.
  Freeloading's Couch Surf and Houseguest change which home counts, not the multiplier itself. Pest Control's Pied
  Piper uses any instrument outside a fight, so it trains nothing in Performance.
- **Unlocks that add a thing:** Stargazing's Falling Star leaves a raw gem the act already has; Waste Management's
  Treasure in Trash gives a nugget the act already has. Neither is a new item.
- **Renamed for clashes:** Clean Break (Mining), Echo (Channeling's Evoker), Formation (Summoning's Conductor), Lure
  (Fishing's Lure Making), Flare (a spellcraft word), Sea Legs (Fishing's Deepwater).
- **Rule checks:** no node raises a cap or unlocks a recipe, and no bonus stat repeats one from wave 1 or the core.
