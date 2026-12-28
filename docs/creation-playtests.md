# Character creation playtests

Run these trials in a disposable world on matching client and server builds. Use a second character
on the same route with the same gear, health, time and difficulty. Change just the choice being tested.
For classes use the actual starting kit and keep the same species and origin. Include one class with a
substituted flaw. Repeat timed moves during cooldown and after it ends.

These are expected behaviors for [#3749](https://github.com/cybersicilian/exilecraft/issues/3749).
Record the build, the action the player changed and whether they could tell why. A working effect
that never influences the choice of route, gear, timing, target or supplies still needs attention.
See [creation rules](characters.md#boons-and-flaws) for costs, saves and slot limits.

## Combinations

Use the same world and repeat each test with just one effect removed. Measure damage before armour
or other gear modifiers. Recreate the combination with the class grant and the optional pick
where both routes exist. Include a save and reload halfway through the recovery trials.

| Pairing | What to compare |
|---|---|
| Kobold or Deep One, Silver Tongue, Notorious | Before Fair Speech, compare −20 base, −10 with speech alone, −40 with the flaw alone and −20 together. With both, crouch holding paper to check that townsfolk still appear. |
| Pipkin, Iron Stomach | Compare a spoiled plant meal, cooked fish and meat. Only the latter two cause half-duration sickness. |
| Revenari Layabout | At zero reserve, try rest, a dance and an allied heal. Kill a 20 HP mob and rest while wounded. Expect 4 HP now and at most 2 HP later. A cancelled death earns nothing. |
| Grendeli Layabout with two Umvuthana | Stagger the dances. Count at most 1 HP per two seconds and one dance per six seconds. Repeat alone and hungry. |
| Opossari, Stock Still, Quick Draw | At half health, hide and shoot or strike. Normal mobs can target you for six seconds after each hit. Bosses ignore Play Dead. |
| Kobold, Heavy-footed, Stock Still | Compare sight range moving and crouched still with a neutral control. Check the Caprini version too. |
| Piglin Pit fighter with Quick Draw | Gore an unaware mob empty-handed. Expect 4 damage and no stagger. A fresh 1-damage ambush punch deals 5, then 4. Repeat on an Illager and watch for execution chains. |
| Threadwalker, Dismount Roll, Barehanded | Land on a foe inside and outside the roll window. Blocked falls deal zero. A long fall caps the attack at 12 HP and still halves the jumper's damage. |
| Ignari, Fire-Blooded, Old wound | Hit two targets while burning. Only one ignites in six seconds. Compare speed in rain with and without the limp. Repeat the limp test as a Draconi in snow. |
| Kristari or Ifriti Penitent | An 8 HP magic hit costs a Kristari 3 HP before gear. The Ifriti still pays 2 HP to refill Resonance. |
| Sickly, Iron Stomach or Weak lungs, Stingproof | Treat an open wound or time stamina recovery. Infection and the doubled recovery delay still matter. |
| Formici, Threadwalker | Riding a moving boat still weakens you. Compare a Pit fighter's substitute for Old wound and verify it cannot be bought twice. |

## Boons

| Choice | ID | Trial |
|---|---|---|
| Iron Stomach | `iron_stomach` | Take raw beef on a long trip. Compare food poisoning and Hunger against a cooked ration. |
| Night Eyes | `night_eyes` | Travel by moonlight without lamps. Cross into a roofed tunnel and check the change in visibility. |
| Diver | `diver` | Survey submerged ruins. Read the far wall and time how long you can work before surfacing. |
| Light Sleeper | `light_sleeper` | Sleep near an idle monster. Give it a path to your bed and check that pursuit wakes you. |
| Polyglot | `polyglot` | Learn the same unfamiliar language from speech and a book. Count encounters to comprehension. |
| Weatherwise | `weatherwise` | Start a crossing before a storm. Check the advance warning, then crouch through sand and blizzard exposure. |
| Sure-Footed | `sure_footed` | Take a running turn on slick terrain. Compare the stopping point with the same turn on dry ground. |
| Thick Skin | `thick_skin` | Cut through berry bushes and webs during a chase. Check both damage and movement. |
| Unshaken | `unshaken` | Fight through blindness, Darkness and nausea. Verify ordinary poison still hurts. |
| Overreach | `overreach` | Sprint past exhaustion to escape pursuit. Check that leg damage makes a second sprint risky. |
| Packrat | `packrat` | Fill normal storage, then pick up nine more stacks. Check the extra row after relogging and the single slot charged. |
| Wayfinder | `wayfinder` | Leave a claimed bed, stop and crouch at a fork. Follow the home bearing without a compass. |
| Rally | `rally` | Save a finishing blow for when the party is winded. Check a second kill inside a minute. |
| Resonant Body | `resonant_body` | Take shelter, then step into open thunder. Compare Resonance before deciding whether to risk lightning. |
| Barehanded | `barehanded` | Put the weapon away to stagger a pursuer. Check the next punch and a boss separately. |
| Hardy Traveller | `hardy_traveller` | Spend the night in a distant bed and compare the morning rest bonus with a night at home. |
| Last Stand | `last_stand` | Leave one weak foe nearby before taking a fatal hit. Compare a finishing kill with letting six seconds expire. |
| Hard Landing | `hard_landing` | Drop directly onto a foe, then beside it. Compare both health bars and the cost of missing. |
| Stock Still | `stock_still` | Stop in a patrol route and crouch. Move again at the same distance and watch for recognition. |
| Beast Friend | `beast_friend` | Walk past a protective wild animal and return after striking it. Check that aggression changes. |
| Loyal Beasts | `loyal_beasts` | Establish a bed before taking a tame companion into danger. Check the first lethal hit and the daily limit. |
| Flint Fingers | `flint_fingers` | Relight camp with an empty hand. Try a crouched punch on a dry monster, then a wet one. |
| Grudge | `grudge` | Let a mob wound you and break sight. After a death, look for its entire kind instead of one pursuer. |
| Sapper | `sapper` | Set a charge, then brace against a hostile explosion. Check the second hostile blast inside 20 seconds. |
| Death Grip | `death_grip` | Brace with an item on a narrow bridge. Check item recovery after a normal death with inventory drops on. |
| Magpie | `magpie` | Walk past drops across a gap. Compare loose loot with something you deliberately throw away. |
| Fire-Blooded | `fire_blooded` | Fight while burning to spread fire. Compare injury and ignition after dousing yourself. |
| Arrow Catcher | `arrow_catcher` | Face a shooter with an empty main hand. Try again facing away, then with a weapon drawn. |
| Light Step | `light_step` | Cross a wired doorway, pressure plate and tilled row. Verify no trap or trampling event. |
| Cat's Feet | `cats_feet` | Plan a ten-block shortcut down a shaft. Compare the landing one block farther down. |
| Wader | `wader` | Ford a current on foot. Time the crossing and repeat on dry land. |
| Silver Tongue | `silver_tongue` | Hold paper and crouch to locate townsfolk. Compare their first reception before doing any favors. |
| Quick Draw | `quick_draw` | Flank a mob pursuing a friend. Compare the opening hit, its immediate follow-up and a boss. |
| Hard-headed | `hard_headed` | Drop onto a mob and strike on the way down. Check the shove, then walk beneath falling gravel. |
| Always Room | `always_room` | Save a dish with a useful effect for combat and eat it at full calories. |
| Idle Mending | `idle_mending` | Break off a fight and stand still. Move or take a hit at nine seconds and compare the time to healing. |
| Terrier | `terrier` | Crouch outside a vermin nest to count threats through stone, then test a single melee hit. |
| Marked | `marked` | Hit a target from range and let it turn a corner. Hit a different mob and verify the trail switches. |
| Ward of Faith | `ward_of_faith` | Hold a candle and crouch still while poisoned. Try another curse before the ward recovers. |
| Road-hardened | `road_hardened` | Escape along a strip of soul sand or honey. Compare the same route with ordinary ground. |
| Stingproof | `stingproof` | Harvest beside bees and a smoky fire. Check sting injury and lung exposure independently. |
| Shallow Grave | `shallow_grave` | Crouch on grass to scout undead, then on stone. Test a normal death away from the last bed. |
| Moon Calf | `moon_calf` | Let a mob hunt you behind cover at night. Repeat at 12 blocks under a new and full moon. |
| Sun Dial | `sun_dial` | Enter a cave, crouch and look up. Turn to follow the sparks and stand to dismiss them. |
| Water Witch | `water_witch` | Cross a hidden spring. Hold an empty bucket and crouch to locate a nearby water source off the path. |
| Weather Hair | `weather_hair` | Wait near a priming creeper and sprint clear. Check a second fuse inside 15 seconds. |
| Dreamless | `dreamless` | Work through several nights and compare phantom attacks with a sleepless companion. |
| Second Stomach | `second_stomach` | Carry leaves for emergencies. Check that 30 calories survive the next hunger gauge refresh. |
| Bone Cracker | `bone_cracker` | Use skeleton drops as rations. Check 120 calories, then try eating another bone with Picky Eater. |
| Chewer | `chewer` | Eat a hide for 180 calories. Compare equipping boots normally with deliberately eating them while crouched. |
| Tongue Click | `tongue_click` | Crouch near a bat to locate monsters behind rock. Repeat outside its eight-block echo range. |
| Purr | `purr` | Lead wild cats down a creeper-infested lane. Compare the lane without a cat escort. |
| Hiss | `hiss` | Face a swelling creeper while crouched. Watch its fuse and retreat before looking away. |
| Growl | `growl` | Crouch facing an attacking wolf, your own dog and a stranger’s dog. Only yours should obey a sit command. |
| Cluck | `cluck` | Lead a chicken across a pen without seeds. Check the behavior of a leashed bird. |
| Bleat | `bleat` | Crouch to gather sheep and goats without wheat. Stand up to stop calling. |
| Pig Caller | `pig_caller` | Collect pigs from beyond normal lure range. Verify a mounted pig ignores the call. |
| Dolphin Friend | `dolphin_friend` | Swim below the surface to call a dolphin. Compare air and swim speed close to it and behind a wall. |
| Strider Friend | `strider_friend` | Wait on shore without crossing lava. Check whether an unmounted strider comes within boarding distance. |
| Egg Finder | `egg_finder` | Follow the cue to a loose egg. Crouch to find the flock after collecting the last egg. |
| Dismount Roll | `dismount_roll` | Drop from a mount and land within two seconds. Repeat on foot with no ride or after the window. |
| Mason's Ear | `mason_s_ear` | Knock bare-handed on a thin wall before mining it. Distinguish water, air, lava and solid rock. |
| Rust Nose | `rust_nose` | Survey an abandoned room for a hidden chest. Check the cue again by iron bars. |
| Gold Itch | `gold_itch` | Move a tunnel toward a hidden gold seam. Verify the warning quiets at the same spot. |
| Coal Finger | `coal_finger` | Carry two pebbles and use one in each hand to choose a branch toward coal. |
| Finder's Eye | `finder_s_eye` | Drop each purse denomination and a key. Crouch to follow the nearest and compare an ordinary stick. |
| Death Watch | `death_watch` | Find a wounded ally through a wall. Compare a healthy ally and a wounded opponent. |
| Frost Beard | `frost_beard` | Travel in powder snow without insulating gear. Check frost buildup, movement and freezing injury. |
| Bee Beard | `bee_beard` | Hold a flower to lead bees to a new apiary. Check that angry bees cannot select you as a target. |
| Honey Hand | `honey_hand` | Empty a full hive bare-handed without smoke. Check the comb, honey level and colony aggression. |
| Silk Hand | `silk_hand` | Clear a web bare-handed and bring it home intact. Compare time and drops with a plain hand. |
| Nest Finder | `nest_finder` | Scout natural nests, then crouch to pick a hive ready for harvesting over an empty one. |

## Flaws

| Choice | ID | Trial |
|---|---|---|
| Burn-scarred | `burn_scarred` | Cross fire with a water route planned. On dry ground time the crouch needed to put it out. |
| Weak lungs | `weak_lungs` | Leave a longer pause between sprints. Compare recovery delay and smoke exposure separately. |
| Thin-blooded | `thin_blooded` | Retreat before half health. Compare stamina recovery above and below the threshold. |
| Glass bones | `glass_bones` | Carry a landing aid. Compare walking speed after a damaging fall and a safe landing. |
| Sickly | `sickly` | Dress one wound and leave another untreated. Compare infection time, then time food poisoning. |
| Nearsighted | `nearsighted` | Spot a landmark beyond 48 blocks. Use a spyglass to plan the approach. |
| Picky eater | `picky_eater` | Pack alternating foods. Try consecutive identical meals and repeat with improvised rations. |
| Notorious | `notorious` | Earn a stranger’s trust before asking for service. Compare initial regard on the same species. |
| Heavy-footed | `heavy_footed` | Give patrols a wider berth. Measure the first detection distance along an identical approach. |
| Rootless | `rootless` | Pause under cover to catch your breath. Compare moving outdoors and two deaths without sleeping again. |
| Powder-deaf | `powder_deaf` | Watch the flanks. Have a hostile approach unseen and compare its sound outside and inside eight blocks. |
| Soft hands | `soft_hands` | Rotate jobs after sustained digging. Compare break time before and after a twenty-second rest. |
| Claustrophobic | `claustrophobic` | Widen the tunnel or crouch still. Compare recovery against moving through a narrow bore. |
| Old wound | `old_wound` | Choose an awning route through rain. Compare movement under open sky. |
| Butterfingers | `butterfingers` | Stow a prized tool before a heavy hit. Check the empty-hand stamina loss and ten-second grace period. |
| Afraid of the dark | `afraid_of_the_dark` | Light a retreat path before a fight. Compare movement and attack strength in darkness. |
| Squeamish | `squeamish` | Hunt from range. Compare the aftermath of close and distant animal kills. |
| Jumpy | `jumpy` | Brace for an incoming strike. Compare stamina with a standing hit and a quick follow-up. |
| Queasy | `queasy` | Dismount before reaching a fight. Compare strength en route and speed during the first ten seconds on foot. |
| Vertigo | `vertigo` | Keep a setback from shafts. Compare a deep ledge with a shallow step. |

## Species

| Choice | ID | Trial |
|---|---|---|
| Adami | `human` | Spend the free point to start with Packrat and one ordinary flaw. Try that budget on another species. |
| Pipkin | `smallfolk` | Escape through a one-block opening and pack a meat-free ration for the route. |
| Automari | `wrought` | Take a smoky route, then crouch on a powered block to recover stamina. Time a swim back. |
| Sylvani | `mosskin` | Recover calories in a sunny clearing. Keep water handy in case a fire catches. |
| Merrow | `tidekin` | Work from a submerged base. Check the dry-land limit and recovery in rain. |
| Astrali | `starborn` | Crouch during descent to trade stamina for a slow fall. Test a second jump before the gust returns. |
| Umbrani | `duskfolk` | Explore roofed ruins without torches. Fight again in open daylight. |
| Ignari | `cinderborn` | Walk through flames to reach a dry shelter. Test rain and lava separately. |
| Lithari | `graven` | Use automatic steps instead of jumping. Hold a ledge against knockback and check poison resistance. |
| Kristari | `shardborn` | Stand in the path of a spell to recharge. Check who notices the glow past half Resonance. |
| Deep One | `deep_one` | Dig a submerged passage and visit a Deep One envoy with a gift. Compare surface digging and reception in town. |
| Kobold | `kobold` | Slip past a patrol, then make a gift in the warrens. Compare the detection distance and kin response. |
| Umvuthana | `umvuthana` | Set a daylight rally point, crouch still and wait for injured allies to go five seconds without damage. |
| Piglin | `piglin` | Charge a hostile through an opening. Try again before eight seconds and approach a Cinder Host group peacefully. |
| Endling | `endling` | Meet an Enderman’s gaze and blink across a gap. Check the next blink against an obstructed destination. |
| Illager | `illager` | Walk through a raid and finish a weakened raider. Compare a boss and the reception in town. |
| Bastari | `grimalkin` | Try torso armour and survive a lethal hit. Check that spent lives persist across login. |
| Aviari | `aerieborn` | Launch from a ridge without an elytra. Check the tradeoff when equipping a chest piece. |
| Ranari | `marshling` | Jump a two-block obstacle instead of walking around it. Compare the cost on a long flat route. |
| Taurani | `aurochs` | Draw a melee attacker to a ledge and let horns retaliate. Test a second strike during recovery. |
| Ssarith | `coilkin` | Strike a fleeing target to hold it while allies catch up. Try the same against a boss. |
| Draconi | `drakekin` | Aim a cone of flame with an empty hand. Compare fighting outside and under cover in snow country. |
| Krakeni | `mantlefolk` | Fill accessory slots early. Test which armour can still be equipped. |
| Carcini | `crustfolk` | Hold a submerged choke point. Punch a drowned bare-handed, then compare on land and against a boss. |
| Formici | `myrmid` | Mine without carrying a pick. Test material thresholds at levels 15 and 35 and try a teleport. |
| Ankhari | `barrowkin` | Cross a food desert without rations. Test drinking a brew and recovering stamina from emergency food with the relevant boon. |
| Revenari | `gravewoken` | Keep a weak foe alive as a recovery option. Compare healing from its death with ordinary medicine. |
| Ifriti | `smokeborn` | Spend Resonance below a quarter. Watch health pay for casting and check the half-health floor. |
| Infernari | `fellborn` | Transfer fire to a dry monster. At levels 10, 25 and 45 adapt to each new trait and verify the paired flaws. |
| Grendeli | `fenhulk` | Travel with spare food. Compare natural wound recovery while fed and empty. |
| Jotnar | `torfolk` | Work across a gap from outside normal reach. Crouch through a doorway and try mounting an animal. |
| Canidi | `scentfolk` | Stop and crouch to scout through a wall. Take cover before thunder breaks. |
| Brokkar | `runehand` | Plan enchantments without storing Resonance. Try a tome afterward. |
| Testudi | `shellback` | Time a crouch just before an arrow lands. Compare a held crouch and the next arrow during cooldown. |
| Myconi | `sporeling` | Use the spore cloud to break pursuit. Compare the next hit inside eight seconds and plan water stops. |
| Pingari | `floekin` | Swim a cold route without frost damage. Seek shade in the desert. |
| Caprini | `capran` | Walk up block steps and take a six-block drop. Check the cost of passing a patrol. |
| Medvedi | `ursan` | Spend a full night healing wounds. Leave a bed early as a control and measure food use. |
| Skritchi | `gnawling` | Crouch-strike a monster near wild vermin. Check for three helpers at most and keep wound dressings ready. |
| Opossari | `possumkin` | Below half health, stop and crouch to lose pursuit. Move to break concealment and protect held valuables. |
| Bandari | `ringtail` | Sneak through a long passage at walking speed and plan the exit to avoid daylight. |

## Classes

| Choice | ID | Trial |
|---|---|---|
| Sellsword | `sellsword` | Reserve the sword for a finishing kill during Last Stand. Recover it after a heavy disarming blow. |
| Woodsman | `woodsman` | Work the forest edge with an axe, freeze as patrols pass and avoid narrow tunnels when winded. |
| Gunhand | `gunhand` | Throw the knife while assembling a firearm. Fight through blindness and watch for distant threats you cannot hear. |
| Pit fighter | `pit_fighter` | Open with a knife, then close with an empty fist for stagger. Move the bout out of the rain. |
| Footpad | `footpad` | Cross a tripwire to reach a lock, pick it and crouch before taking a hit. |
| Cloistered | `cloistered` | Approach an archer with an empty hand and face incoming shots. Hunt animals from a distance. |
| Bounty hunter | `bounty_hunter` | Throw the starter knife to mark a runner. Track through cover and close with the sword before rain slows you. |
| Chorister | `chorister` | Time a finishing blow to refresh an exhausted party. Use the bandages while others take over digging. |
| Ember acolyte | `ember_acolyte` | Start a camp with the drill. Use a burning strike before crouching to put yourself out. |
| Blood-oathed | `blood_oathed` | Spend stamina closing with daggers and decide when further pursuit costs too much leg health. |
| Vigilkeeper | `vigilkeeper` | Light a campsite close to danger. Sleep while monsters idle and wake if one starts hunting. |
| Penitent | `penitent` | Keep one candle in hand to clear poison and light another with the drill before entering darkness. |
| Garrison artificer | `garrison_artificer` | Deploy clay soldiers and crouch through an incoming blast. Save powder for demolition. |
| Spellsword | `spellsword` | Track the attacker behind a wall, then choose between a missile scroll and closing with the sword. |
| Hexshot | `hexshot` | Take a moonlit vantage point to aim the sling or a firebolt. Protect the return route against falls. |
| Threadwalker | `threadwalker` | Use a teleport scroll for a height advantage and land on a target. Compare travel by mount. |
| Hedge mage | `hedge_mage` | Learn local speech from conversations between scroll fights. Withdraw before low health slows recovery. |
| Hedge chemist | `hedge_chemist` | Test raw provisions for the trip while saving herbs for the mortar. Space out long sprints. |
| Sexton | `sexton` | Raise help with a scroll. Brace with the mattock against knockback and dress wounds quickly. |
| Stormcaller | `stormcaller` | Choose an exposed storm site to charge spellcasting. Brace before returning fire with a scroll. |
| Cartographer | `cartographer` | Mark forks with torches and check the bearing home before sketching a safe route around a drop. |
| Drifter | `drifter` | Rest away from home in travelling gear. Stop under cover to regain stamina, then renew the bed after death. |
| Fisher | `fisher` | Read the storm before casting. Crouch to wait out blowing sand instead of retreating into a tight cave. |
| Stockman | `stockman` | Tame a wolf with starter bones. Set a bed before leading animals into danger. |
| Potholer | `potholer` | Descend with a pick and lights. Choose a slick shortcut and allow extra time between stamina bursts. |
| Relic hunter | `relic_hunter` | Survey a flooded ruin with the spyglass, dive to brush a find and plan for a wary buyer. |
| Skin-changer | `skin_changer` | Cross wild territory in disguise without provoking animals. Test the boundary by striking one. |
| Unremembered | `unremembered` | Inspect the random kit, skills and two one-point boons before choosing a first route. Check for duplicate boons. |
| Caravan guard | `caravan_guard` | Lead the convoy over dragging ground and stop under shelter to recover before moving on. |
| Smith's apprentice | `smith_s_apprentice` | Relight a campfire without a tool. Use the spare hand for an ignition punch before returning to the forge. |
| Field engineer | `field_engineer` | Carry a full extra row of parts and survey the build site in short sections until you find a spyglass. |
| Homesteader | `homesteader` | Plant a plot and cross thorny brush to harvest it. Rotate meals to avoid repeating food. |
| Jeweller | `jeweller` | Gather scattered drops without stepping off a ledge. Save the chisel and amethysts for cutting. |
| Beekeeper | `beekeeper` | Set a smoky worksite under the hive and collect bottles. Compare stings and smoke against a normal gatherer. |
| Burglar | `burglar` | Pick the lock and escape over a rooftop drop. Check the cost of seeking help from a stranger. |
| Smuggler | `smuggler` | Beach the boat and ford shallows on foot. Stop to breathe in the tunnel beyond. |
| Con artist | `con_artist` | Survey a town with the book and quill in hand. Compare first greetings and avoid close animal kills. |
| Highwayman | `highwayman` | Approach a distracted target despite noisy steps and land the opening sword blow before it turns. |
| Stuntman | `stuntman` | Leap into a hit to shove a foe away. Land on hay or in water to avoid a lingering limp. |
| Gourmand | `gourmand` | Eat at full calories and alternate the starter apples and bread. Test a repeated loaf. |
| Layabout | `layabout` | Find a quiet spot near camp to mend without supplies. Check the effect of moving and the limited sightline. |
| Ratcatcher | `ratcatcher` | Scout a dark nest before entering, light the approach and dispatch vermin with the dagger. Dress bites early. |
| Gravecheat | `gravecheat` | Search for undead from a patch of earth, then compare the landing after death with a bound bed. |
