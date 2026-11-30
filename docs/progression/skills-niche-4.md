# Niche skills: wave 4 (deepening systems)

**Kept (Ian, 2026-11-29):** all eighteen below. Building them is #904.

Ian, 2026-11-29: he wants 100+ skills, and "some more serious ones out to deepen systems". These eighteen each plug
into a system the pack already has: irrigation, Create's packages and trains, the living world's caravans, the
kitchen's keg, smoker and drying rack, clay and kilns, CC: Tweaked, Immersive Melodies, the room scan and home score,
townsfolk moving in, the town watch, Let's Do Camping, CelesTech implants. The rules, format and bar are those of
[wave 1](skills-niche.md); the comedic half of this wave is [skills-niche-5.md](skills-niche-5.md). Each skill has a
discovery line, an action and the event that trains it, unlocks at 20, 45, 70 and 99, one branch of five verbs at 15
to 90, and a flat bonus. Nothing adds work to a tick: Watchkeeping reads once a second on the stamina tick that
already runs, and Cybernetics' daily credit rides the dawn check. Node names are placeholders.

## Land and water

### Hydrology

- **Line:** "New skill: Hydrology. Water goes downhill. You have been informed."
- **Trained by:** a field drawing water from a channel, well or cistern you dug or built (the irrigation draw in
  `world/FieldWater`, credited to whoever made the source, once per field per day). Farming still trains on the crops.
- **Unlocks:** 20 Water Table: see how deep the water table lies under you. 45 Spring Line: see where springs rise on a
  hillside, so a well dug there fills itself. 70 Clay Lining: a channel you line with clay loses nothing to dry ground on the way. 99
  Watershed: read a whole valley at once, and the Ledger maps where rain gathers and where wells will run.
- **Branch, Water Rights:** 15 Cut a Ditch (a hoe pulls a one-block channel behind you as you walk) · 30 Sluice
  (open and shut a channel by hand at a gate you set) · 50 Both Banks (one channel waters the fields on either side of
  it) · 70 Dew Trap (a cauldron in the open gathers dew overnight, even in a dry place) · 90 Oasis (a well you dig in a
  dry biome dampens the ground around it, so the band there reads moderate).
- **Bonus:** −30% water drawn by fields on your channels; +50% well yield.

### Gardening

- **Line:** "New skill: Gardening. Not farming. Gardening. The difference is mostly attitude."
- **Trained by:** planting flowers, shrubs and hedges within a home's bounds, and clipping hedges and leaves with
  shears there. Farming still trains on crops.
- **Unlocks:** 20 Bloom Calendar: see when each flower blooms and for how long. 45 Topiary: shears clip a leaf block
  into its Chipped shapes in place. 70 Pollinator Patch: bees from wild hives within 32 blocks come to your garden.
  99 Show Garden: a garden judged in full bloom counts as a room in the home score.
- **Branch, Green Fingers:** 15 Deadhead (clip a spent flower and it blooms again sooner) · 30 Trellis
  (climbing flowers you plant grow up walls and fences) · 50 Cutting (take a cutting from any flower or bush and plant it
  elsewhere) · 70 Hedge Maze (mobs that wander into a maze you planted lose their way) · 90 Evergreen (a garden you
  keep stays in bloom through winter).
- **Bonus:** +30% flowers from shears and harvest; bees visit your garden 30% more often.

### Bushcraft

- **Line:** "New skill: Bushcraft. You slept outside on purpose. Again."
- **Trained by:** making camp in the wild: setting down a tent or bedroll more than 64 blocks from any home or town and
  using it for the night (tent placed, then the wake-up).
- **Unlocks:** 20 Good Spot: see where the ground is flat, dry and sheltered enough to pitch. 45 Strike Camp: pack a
  whole camp (tent, bedroll, grill) into one bundle in one go. 70 Lean-To: raise a shelter of branches and leaves where
  you stand, without a tent. 99 Base Camp: a camp you've used three nights counts as a home for the XP multiplier.
- **Branch, Wild Camp:** 15 Bear Bag (food hung from a tree at camp can't be raided by animals) · 30 Trench the Tent
  (rain doesn't soak a tent you pitched) · 50 Camp Kitchen (cook any campfire dish at camp without a pan) · 70 Leave No
  Trace (strike camp and nothing can track you from it) · 90 Old Haunt (wild animals near a camp you use often grow
  used to you and stay close).
- **Bonus:** +30% rest from nights at camp; camp gear weighs 50% less.

## Trade and transport

### Logistics

- **Line:** "New skill: Logistics. Things arrive. You get the credit."
- **Trained by:** a Create train you assembled reaching a stop on its schedule (the schedule's stop; Create keeps no
  schedule author or package sender, so the train's owner stands in). Engineering still trains on building.
- **Unlocks:** 20 Manifest: hold a package to read where it's going and what's inside. 45 Dispatch Board: see every
  train you scheduled and where it is now. 70 Rush Order: mark a package urgent and it jumps the queue at every depot.
  99 Supply Chain: the Ledger warns you which of your stations will run short before they do.
- **Branch, Freight:** 15 Sealed (a package you seal opens for its addressee only) · 30 Consolidate (merge two
  half-full packages bound for one place) · 50 Milk Run (a schedule you write stops only at stations with something
  waiting) · 70 Cross-Dock (a package passing a station you mark is readdressed by what it holds) · 90 Just in Time (a
  station you supply holds only what it needs, and the rest waits at the depot).
- **Bonus:** +20% speed for trains on schedules you wrote; −30% package handling time.

### Caravaneering

- **Line:** "New skill: Caravaneering. You walked beside a cart for nine miles. Heroic, in its way."
- **Trained by:** a townsfolk caravan reaching its destination while you travelled with it (the caravan's arrival,
  with you within 16 blocks for at least a minute of the road).
- **Unlocks:** 20 Road Sense: see a caravan's route and its next stop on your map. 45 Circle the Wagons: when the
  caravan is attacked, its carts pull into a ring and the drivers take cover inside. 70 Outrider: ride ahead and mark
  trouble, and the caravan waits until you wave it on. 99 Caravan Master: once a season, a caravan you've escorted sets
  out on a route you choose.
- **Branch, Wagon Road:** 15 Load Check (see what a caravan carries and which town wants it) · 30 Spare Wheel (a cart
  broken down on the road rolls again when you reach it) · 50 Fair Share (the town a caravan of yours arrives at sells
  to you at the caravan's prices) · 70 Ambush Sense (you know a raider camp lies ahead on the road a minute before you
  reach it) · 90 Partner (a caravan you've escorted three times takes you on, and a share of its trade comes to you
  each season).
- **Bonus:** −30% damage to carts you guard; +20% caravan speed while you travel with it.

### Salvage

- **Line:** "New skill: Salvage. One person's wreck is another person's parts bin."
- **Trained by:** breaking down a worn-out tool or armour piece, a broken-down machine, or a wreck in the world
  (shipwrecks, ruined machines). The Ledger's teardown is research, which teaches; salvage only gives parts.
- **Unlocks:** 20 Scrap Value: see what parts a broken thing would give. 45 Strip Down: a worn-out tool or armour
  piece gives back part of its head or plates. 70 Cannibalise: take a working part from one broken machine to fix
  another. 99 Nothing Wasted: salvaged parts come back in their best grade.
- **Branch, Scrapyard:** 15 Pick Clean (stripping a shipwreck or ruin gives up its nails, hinges and fittings) · 30
  Sort the Scrap (salvage sorts itself by metal as it comes off) · 50 Jury Rig (a broken tool works one more time when
  you need it) · 70 Parts Catalogue (the Ledger lists every part you've salvaged and what it fits) · 90 Rebuilt (a
  machine you salvaged can be rebuilt from its own parts, nothing new needed).
- **Bonus:** +30% parts from salvage; −30% time to strip a wreck.

## Craft

### Masonry

- **Line:** "New skill: Masonry. Rock, but more so."
- **Trained by:** shaping stone at the stonecutter and with Stoneworks' cuts (taking a cut). Construction still trains
  on placing it.
- **Unlocks:** 20 Mason's Mark: stone you cut carries your mark, and the Ledger counts how much of a building came
  from your hand. 45 Fireplace: a stone fireplace you build warms its room as a stove does. 70 Arrow Slit: cut a slit in a
  stone wall that you can shoot out of and nothing can shoot into. 99 Cornerstone: lay a named cornerstone, and the
  first course of the building raised on it can't be broken by raids or Breachers.
- **Branch, Stoneyard:** 15 Slab Split (strike a stone block along its grain and it splits into two slabs) · 30 Seam Read
  (see the size of a stone seam before you quarry it) · 50 Mortar (pistons can't push a wall you've mortared) · 70
  Hollow Knock (knock on a stone wall and hear the hidden rooms and passages behind it) · 90 Living Rock (a wall you
  built mends one block a night from its own rubble).
- **Bonus:** +30% stonecutter output; stone walls you cut take Breachers 30% longer.

### Pottery

- **Line:** "New skill: Pottery. Mud, but with ambition."
- **Trained by:** forming clay by hand, firing it in a kiln, and glazing with Lili's Pottery (`exile/clay_forming`,
  `exile/kiln_firing`, the glaze step).
- **Unlocks:** 20 Kiln Eye: read a kiln's heat from the colour of its fire. 45 Crock: a lidded crock you fired keeps
  the food inside from turning. 70 Amphora: a jar you fired carries a bucket of any liquid and stacks. 99 Signature
  Glaze: mix a glaze of your own; pieces in it are yours alone, and townsfolk buy them as art.
- **Branch, Wheel:** 15 One Pull (form a pot on the wheel in a single pass) · 30 Kintsugi (mend a broken decorated pot
  with gold, and it's worth more mended) · 50 Cool Pot (a clay pot of water cools the room it stands in a little) · 70
  Sherd Reader (read a pottery sherd to learn where the rest of its pot lies buried) · 90 Terracotta Guard (a
  life-size figure you fire stands watch and draws a raid's first blow).
- **Bonus:** +30% kiln speed; fired pieces sell for 30% more.

### Fermentation

- **Line:** "New skill: Fermentation. You've taught yeast to work for you. It does not know."
- **Trained by:** a batch you set finishing in the Brewin' and Chewin' keg or Vinery's barrel (the batch's end).
  Cooking also trains on fermenting. Carousing trains on drinking it.
- **Unlocks:** 20 Sniff the Barrel: know how far along a batch is without opening it. 45 Mother Culture: keep a starter
  from a batch, and the next batch of that kind starts a day ahead. 70 Wild Yeast: a keg left open in a biome catches
  that biome's yeast, and the batch takes its name and a table effect of its own. 99 Vintage: a batch aged a season
  past ready gains a second table effect.
- **Branch, Cellar:** 15 Skim (lift a spoiling batch out before it sours the keg) · 30 Cellar Sense (see which room
  in your home suits each kind of ferment) · 50 Blend (mix two finished batches of one kind into one that carries both
  effects) · 70 Bottle Conditioning (bottles you fill keep improving on the shelf for a week) · 90 House Style (a
  tavern you sell to asks for your batches by name, as a standing order).
- **Bonus:** +30% keg speed; −30% batches spoiled.

### Preserving

- **Line:** "New skill: Preserving. Food goes bad. You've decided to fight time itself."
- **Trained by:** smoking and drying food so it keeps (taking it from a smoker or Let's Do Smoker's station, or from
  Twilight Forest's drying rack). Cooking also trains on smoking and drying.
- **Unlocks:** 20 Shelf Life: see how long any food has before it turns. 45 Root Cellar: a cool, dark room you stock
  counts as a larder. 70 Travel Rations: food you pack in a cloth bundle doesn't turn until it's opened. 99 Sealed in
  Wax: food you seal in wax never turns.
- **Branch, Larder:** 15 Brine (a pail of salt water cures fish as they sit in it) · 30 Jerky (meat you smoke weighs
  almost nothing in your pack) · 50 Waxed Rind (cheese and sausage you've waxed keep hung in any room) · 70 Cut Away
  (trim the turned part off spoiling food and keep the rest) · 90 Siege Stores (a full larder you stocked feeds the
  town through a siege, and no townsfolk go hungry while it lasts).
- **Bonus:** −30% spoilage on food you preserved; +30% smoker and drying-rack speed.

### Dyeing

- **Line:** "New skill: Dyeing. Your hands are blue. They will be blue for some time."
- **Trained by:** dyeing cloth, wool, leather, glass and banners (any recipe made with a dye, or the loom). Tailoring still trains on
  making the cloth.
- **Unlocks:** 20 Colour Match: see the exact dye mix behind any colour you look at. 45 Over-dye: dye something
  already dyed a new colour without bleaching it first. 70 Mordant: cloth set with a mordant takes a second colour as
  a pattern. 99 Signature Colour: name a colour of your own mixing, and the Ledger keeps it for everyone in the world.
- **Branch, Dye Works:** 15 Wash Out (wash anything dyed back to its base colour in a cauldron) · 30 Dip (dye a whole
  stack at once) · 50 Banner Mark (a banner you design flies as your group's mark, and allies see it on their maps) · 70
  Camouflage (cloth dyed to a biome's colours hides you a little there) · 90 Colourfast (gear you dye keeps its colour
  through every repair and reforge).
- **Bonus:** −30% dye used; dyed cloth sells for 30% more.

### Programming

- **Line:** "New skill: Programming. It works on your machine."
- **Trained by:** a CC: Tweaked program you wrote running on a computer, turtle or pocket computer, once per program
  per day (the file's open; a file written while you're at that terminal is yours, and a move or copy keeps it so).
- **Unlocks:** 20 Plain Error: when your program fails, the computer tells you the line and what went wrong, in plain
  words. 45 Field Debug: stand by a turtle and see what it's about to do next. 70 Shared Library: friends' computers
  can load a program you wrote by its name. 99 Crew: turtles running one program of yours split a job between them.
- **Branch, Hacker:** 15 Rubber Duck (talk a program through to an Animatronic and it points at the wrong line) · 30
  Watchdog (a program of yours that crashes restarts itself once) · 50 Turtle Recall (call your turtles home from
  wherever they are, with what they carry) · 70 Puppet Show (an Animatronic running your program performs, and
  townsfolk gather to watch and like you for it) · 90 Remote Hands (once a day, take a turtle's view and drive it
  yourself for a minute).
- **Bonus:** +30% fuel per item for your turtles; computers you built boot 50% faster.

## Home and town

### Property

- **Line:** "New skill: Property. You own a house you don't live in. Congratulations on joining the problem."
- **Trained by:** a townsfolk moving into a bedroom in a house you built (the dawn move-in), and each week they stay.
- **Unlocks:** 20 For Let: hang a sign on a free bedroom, and the next newcomer heads there first. 45 Rent Day: once a
  week, tenants leave rent in a chest you mark. 70 Street: three homes of yours side by side become a named street,
  and their tenants share a mood. 99 Estate: the Ledger lists every home you own, its tenants, their moods and their
  rent.
- **Branch, Lettings:** 15 Show Round (walk a newcomer through a house and they know whether it suits them) · 30 Fix It
  (mend a tenant's broken bed, door or light and their mood lifts) · 50 Rent Holiday (waive a week's rent and the
  tenant's liking jumps) · 70 Notice (ask a tenant to leave without the town holding a grudge) · 90 Boarding House (a
  big house you built takes four tenants as easily as one, and they become friends).
- **Bonus:** +30% rent; tenants' moods rise 30% faster in homes you built.

### Curating

- **Line:** "New skill: Curating. A shelf of rocks, but organised. Extremely organised."
- **Trained by:** putting a new kind of thing on display in your home: in an item frame, on a pedestal, in a jar or a
  critter terrarium (the room scan notes each new kind on display).
- **Unlocks:** 20 Label Card: a thing on display shows its name and where it was found. 45 Full Set: a complete set on
  display (every fish of a biome, every bug of a season) gets a gold frame and counts in the home score. 70 Open Day:
  townsfolk visit your home to see the collection, and leave a coin. 99 Collector's Eye: anything you've never
  displayed glints when you see it in the world.
- **Branch, Gallery:** 15 Pinned (a bug or butterfly set in a frame keeps forever) · 30 Diorama (a terrarium dressed with
  its critter's own blocks shows it moving and calling in its habitat) · 50 Loan (lend a piece to a friend's
  collection and it counts for you both) · 70 Provenance (a piece remembers who found it, where and when) · 90 Museum
  (a room full of displays counts as a museum, a room type the judge names).
- **Bonus:** +30% home score from displays; things on display never decay or despawn.

### Watchkeeping

- **Line:** "New skill: Watchkeeping. You stared at the horizon all night. It stared back."
- **Trained by:** standing watch at night on a wall, tower or roof in or near a town (in the town's bounds and above
  the ground, read on the stamina tick), more for being first to spot a raid or invasion.
- **Unlocks:** 20 Silhouettes: from a height at night, hostiles show as shapes out to twice your sight. 45 Turn Out:
  ring the alarm from wherever you stand watch, and the town's watch turns out. 70 Count Them: look at a raid on the
  move and know its size and kinds. 99 Watch Rota: set a rota, and townsfolk guards stand the watch in your place as
  well as you would.
- **Branch, Lookout:** 15 Night Shift (a night on watch counts as rest at dawn) · 30 Alarm Line (string a line at the
  town's edge that rings a bell when crossed) · 50 Wake the Town (when you spot a raid first, every townsfolk gets
  indoors before it arrives) · 70 Tracks at Dawn (after a night on watch, you see where each hostile came from, back
  to its source) · 90 Never Surprised (a town you watch can't be raided by surprise: every raid shows itself a minute
  out).
- **Bonus:** +30% night sight from high ground; guards on your rota tire 30% slower.

### Musicianship

- **Line:** "New skill: Musicianship. You've learned three chords. The neighbours have learned to leave."
- **Trained by:** striking up a song on an Immersive Melodies instrument outside a fight, more for a song you've
  never played (the song's start; the mod tracks its end only on the client). Performance trains in a fight.
- **Unlocks:** 20 By Ear: hear a song once and you can play it. 45 Busking: play in a town square, and townsfolk drop
  coin in your open case. 70 Shanty: hired townsfolk in earshot keep their pace all day without tiring. 99 Composer: write
  a song of your own on Scholar paper, and anyone who plays it hears your name.
- **Branch, Repertoire:** 15 Campfire Song (play by a lit campfire with others around, and everyone warms and cheers
  up) · 30 Serenade (play under a townsfolk's window and they like you more) · 50 Encore (a crowd that heard you once
  comes back, bringing friends) · 70 Perfect Pitch (hear which note a note block plays, and tune one by ear) · 90
  Town Song (a song you compose and play before a whole town becomes its anthem, sung at work and on the walls).
- **Bonus:** +30% coin from busking; −30% instrument wear.

## Body and mind

### Teaching

- **Line:** "New skill: Teaching. Those who can, do. Those who can also explain, get a skill."
- **Trained by:** a friend within 8 blocks gaining XP in a skill you're at least ten levels higher in (their XP event).
  It never gives the friend levels or XP; it trains you.
- **Unlocks:** 20 Show Me: do an action slowly while a friend watches, and its steps go into their Ledger. 45 Correct
  the Grip: point out a friend's mistake as they make it (a misfire, a wasted ingredient), and they don't make it
  again that hour. 70 Apprentice: name a friend your apprentice, and in skills you share they see the unlocks you've
  reached before they get there. 99 Guest Lecture: teach a room of townsfolk your trade, and for a day they work it at
  your level.
- **Branch, Mentor:** 15 Patience (a friend who fails near you keeps the ingredients) · 30 Pop Quiz (quiz a friend on
  a skill, and you each glimpse one of its perk cards) · 50 Hands-On (guide a friend's hand, and for one action your
  level sets the result instead of theirs) · 70 Field Trip (lead friends to a place tied to a skill, a forge or a reef,
  and each learns what it's good for) · 90 Legacy (when you make a skill Legendary, your apprentice is dealt its
  capstone as a card).
- **Bonus:** +30% teaching range; friends near you waste 30% less when they fail.

### Cybernetics

- **Line:** "New skill: Cybernetics. Parts of you are under warranty now."
- **Trained by:** living with implants: each dawn with an implant working (one credit per implant), and each time one
  is put to use.
- **Unlocks:** 20 Diagnostics: see each implant's strength, and the part health holding it back. 45 Recalibrate: move
  an implant between parts it allows without surgery. 70 Redline: once a fight, run an implant at full strength
  whatever its part's damage, at the cost of a wound to that limb. 99 Integration: one implant counts as part of your
  body, and limb wounds no longer weaken it.
- **Branch, Chrome:** 15 Phantom Feel (feel when an implant is about to fail) · 30 Interface (work a CelesTech terminal
  or a computer by touch, without a keyboard) · 50 Hardened (lightning and electric shocks can't knock your implants
  out) · 70 Signal Boost (an optic implant picks out hostiles through walls within 8 blocks) · 90 Uplink (allies with
  implants within 16 blocks see what your optic implant sees).
- **Bonus:** +20% implant strength at the floor; −30% part wear from implants.

## Collision check

Checked against the 30 core skills ([perk-trees-30.md](perk-trees-30.md) and the skills tab), the skill and feat data,
spellcraft, and waves 1 to 3:

- **Renamed or reworked for clashes:**
  - Mining's Dowsing: Hydrology's well-finder became Spring Line. Water Table already gave depth, and Mining's
    Dowsing finds fluid pockets.
  - Farming's Companion Planting already keeps pests off crops, so Gardening's 30 is now Trellis.
  - Cooking's Hearth branch: Masonry's 45 became Fireplace.
  - The perk trees' Split (cuts and dressing): Masonry's 15 became Slab Split.
  - Performance's Herald branch: Dyeing's 50 became Banner Mark.
  - Polearm's Pin: Curating's 15 became Pinned.
  - Archery's Tripline (a sentry on a tripwire): Watchkeeping's 30 became Alarm Line, a bell, not a weapon.
  - Performance's Work Song (your group mines and fells faster): Musicianship's 70 became Shanty, for hired
    townsfolk's stamina, not your group's speed.
  - Performance's Anthem (a song holds a whole boss fight): Musicianship's 90 became Town Song.
  - Engineering's Overclock (machines): Cybernetics' 70 became Redline (implants).
- **Near, kept distinct:**
  - Pottery's Crock and Preserving both keep food. The crock is a vessel you fire; Preserving is a cure or treatment
    of the food itself.
  - Curating's Open Day, Gardening's show garden and Musicianship's Busking all bring townsfolk round. They come for
    different things (a collection, a garden, a tune), and only Open Day and Busking pay.
  - Watchkeeping's Tripline is an alarm at a town's edge; Trapfinding works traps inside structures. Its Silhouettes
    and Count Them are about raids on the move, where Coaching's Callout marks one foe in a fight. Spotting for
    cannons is left to the spotter's glass at the Command Post.
  - Musicianship plays outside a fight; Performance plays in one, and Pest Control's Pied Piper is a single perk.
    Duets stay Performance's Chorus.
  - Bushcraft's camps are in the wild. The Hardy Traveller feat is resting in a tent; Napping owns sleep; Firemaking
    owns fires; Freeloading's Couch Surf counts a friend's home, where Base Camp counts your own camp.
  - Salvage gives parts and never teaches: the Ledger's teardown teaches. Salvage's Parts Catalogue lists parts,
    where Tidying's Stocktake lists chests.
  - Teaching never adds XP or levels to anyone, so "nothing boosts a skill level" holds. Hands-On sets one action's
    result, and Legacy deals a card the apprentice still has to keep.
  - Cybernetics' Signal Boost sees hostiles; Warding's Triage sees allies' limbs.
  - Masonry's Hollow Knock finds rooms behind stone; Spelunking's Cave Ears hears water and lava.
  - Property's Estate lists homes and tenants; Middle Management's Org Chart lists hired workers.
- **Rule checks:** no node raises a cap or unlocks a recipe. Masonry's Cornerstone and Living Rock protect and mend
  walls; they don't make blocks. Pottery's Amphora is a jar you fire, not a new item. No bonus stat repeats another
  skill's.
