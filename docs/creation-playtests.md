# Character creation playtests

Run these trials in a disposable world on matching client and server builds. Use a second character
on the same route with the same gear, health, time and difficulty. Change just the choice being tested.
For classes use the actual starting kit and keep the same species and origin. Include one class with a
substituted flaw. Repeat timed moves during cooldown and after it ends.

These are expected behaviors for [#3749](https://github.com/cybersicilian/exilecraft/issues/3749).
For deliberate feat actions, use Alt + Use with the indicated target and hands.
Record the build, the action the player changed and whether they could tell why. A working effect
that never influences the choice of route, gear, timing, target or supplies still needs attention.
See [creation rules](characters.md#boons-and-flaws) for costs, saves and slot limits.

On a fresh sheet count ten distinct options per side after every species and class change.
Try Roll All, reconnect and reopen. Verify that returning to the same combination restores its offer.
Complete creation and check the next sleeper has a fresh draw. For each vision trait, try F1,
window resize, resource reload, Iris on and off, switching characters and disconnecting.

## Combinations

Test an incompatible class grant, an optional pair in both orders, a random class, a turning and
a pending level-up. Check for a cross and a tooltip naming the other choice. Removing it restores the option.
On an old save keep existing holdings. Compare Silver Tongue plus Notorious with neither.
For study use a partially known tongue. Check missing supports preserve familiar words and leave the
first lesson available. Repeat with a phrasebook and interpreter. Plain directions, mastered text,
signs, dialogue, menus and the Ledger controls should not change. For Dyslexia test both reopening
the last passage and carrying a reference on the first attempt.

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

### Switching Characters

Use a disposable account with two sleepers. Log the character ID, remaining time, active effects and balances before and after each switch. Repeat after a reconnect and with a save from before .10.

| First Character | Control on Second Character | Return to First Character |
|---|---|---|
| Let a Last Stand expire with Never Alone and a party member with Rekindle in range. Repeat with Lifeline, a fresh Aegis, a held totem and Ashen drunk during the stand. Disconnect instead of waiting on another run. | One death event and one death statistic. No second hit, lost party rescue, ward payment, ally damage or delayed death after reconnect. | Check normal nonterminal rescues separately. Repeat with First Aid present and on a matched hearts-only control when available. |
| At a handover point, take a lethal fall with Last Stand and no recent attacker. Try Wake and Create during the six seconds. | Both attempts must be refused. After resolution, B has no protection or delayed death and keeps a separate daily use. | Compare killing a foe, a cancelled kill, timeout, logout and reconnect. Check the expiry tick and a second lethal hit that day. With the single rescue rule active, try after spending another rescue. |
| Trigger Switch Jitters on a crafting table and a longer recovery penalty. | Check full reach and normal recovery. Neither the short reach penalty nor the longer strain should transfer. | Resume only the time remaining. Reconnect during recovery and check the original expiry. |
| Mark a target, track it through cover and stand still. | Look for stale outlines or an immediate stillness bonus at the same spot. | Acquire a new mark and wait the usual time to count as still. |
| Hold paper, then pack parchment with Silver Tongue and Notorious. | Use neither on the same species. Compare standing with a stranger. | Check the same standing and the independent paper scouting action. |
| Pay one garnet for Garnet Patch and collect the first bead of the day. | Repeat on another eligible sleeper. Compare balances and one daily bonus apiece. | A second repair during cooldown and another pickup today cannot claim a new bonus. |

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

| Bat Ears | `bat_ears` | Compare both characters under the same conditions. In the dark, you hear where walls and drops are: tap a block and the cave's shape rings back. |
| Bloodhound | `bloodhound` | Smell the nearest kitchen or fire. Compare with the control character. Smell which way the nearest campfire, kitchen or cooking pot lies. |
| Hawk Eyes | `hawk_eyes` | Look at a distant name or sign. Compare with the control character. Names over heads and signs read from as far as you can see them. |
| Cold Nose | `cold_nose` | Compare a cold valley near a campfire before snow with a warm valley and an unlit campfire. |
| Sixth Toe | `sixth_toe` | Approach stairs, a slab and a full block at walking and sprint speed. |
| Owl Neck | `owl_neck` | Hold Alt + Pick Block while walking past a marker. Release it and compare heading and camera mode. |
| Whisker Sense | `whisker_sense` | Compare both characters under the same conditions. Feel a wall, a ledge or a drop one step before you reach it in the dark. |
| Lodestone Head | `lodestone_head` | Find north. Compare with the control character. You always know which way is north, with no compass and no sky. |
| Tide Blood | `tide_blood` | Read the flats at dawn, noon and dusk, then just either side of each turn. Repeat on a quarter moon. |
| Deep Sense | `deep_sense` | Gauge the depth. Compare with the control character. You know how far below the surface you stand. |
| Home Sick | `home_sick` | Feel for your bed. Compare with the control character. You feel how far you are from your bed, as a pull that grows with the distance. |
| Salt Tongue | `salt_tongue` | Sample water within reach. Compare with the control character. Taste water and know whether it is fresh, salt or foul before you drink. |
| Cave Shout | `cave_shout` | Call in a lit cave and a dark cave with visible and screened monsters. Compare with Bat Ears. |
| Rail Ear | `rail_ear` | Listen at a rail or pipe. Compare with the control character. Put your ear to a rail or a pipe and hear what moves along it, far off. |
| Snake Tongue | `snake_tongue` | Sample a passing scent. Compare with the control character. Taste the air and know whether a creature has passed this way in the last minute. |
| Thunder Knee | `thunder_knee` | Draw lightning during a storm. Move on the warning sound and check that the bolt hits the original spot one second later. |
| Fog Walker | `fog_walker` | Compare both characters under the same conditions. Fog and mist do not shorten how far you see. |
| Sand Eyes | `sand_eyes` | Compare both characters under the same conditions. Sandstorms and blown dust never blind you. |
| Snow Eyes | `snow_eyes` | Compare both characters under the same conditions. Snow glare and blizzards never dim your sight. |
| Smoke Eater | `smoke_eater` | Compare both characters under the same conditions. You can see and breathe in a burning room for as long as it takes to cross it. |
| Dark Adapted | `dark_adapted` | Compare both characters under the same conditions. Step from light into dark and your eyes are ready at once. |
| Undazzled | `undazzled` | Compare both characters under the same conditions. Looking into the sun or a bright flash never dazzles you. |
| Wide Eyed | `wide_eyed` | Compare a flanking mob with one behind a wall. |
| Night Ears | `night_ears` | Compare both characters under the same conditions. Asleep, you still hear what is said near you, and remember it on waking. |
| Dream Reader | `dream_reader` | Visit two chunks before learning the boon. Sleep and compare the dream with recorded terrain. |
| Early Riser | `early_riser` | Sleep through dawn with each effect and compare the control. |
| Heavy Sleeper | `heavy_sleeper` | Compare both characters under the same conditions. Thunder, raids and noise never wake you, and you wake fully rested. |
| Sleepwalker | `sleepwalker` | Leave bed before the vote completes. Check the sleep count, then repeat on the same night. |
| Standing Sleeper | `standing_sleeper` | Lean against a wall at night. Sneak to wake. Compare with the control character. You can sleep standing up, leaning on a wall, with no bed. |
| Tree Sleeper | `tree_sleeper` | Rest among branches at night. Sneak to wake. Compare with the control character. You can sleep in the fork of a tree as if it were a bed. |
| Saddle Sleeper | `saddle_sleeper` | Rest on a mount at night. Compare with the control character. You can sleep in the saddle, and your mount keeps to the road. |
| Boat Sleeper | `boat_sleeper` | Rest in your boat at night. Compare with the control character. You can sleep in a boat, and it drifts with the current, never onto rocks. |
| Cat Napper | `cat_napper` | Compare both characters under the same conditions. A bed lets you sleep at any hour, day or night. |
| Yawn | `yawn` | Yawn near animals or townsfolk. Compare with the control character. Yawn, and townsfolk and animals near you grow drowsy. |
| Lullaby Voice | `lullaby_voice` | Hum to a hurt baby animal and compare an adult. |
| Sweet Tooth | `sweet_tooth` | Compare both characters under the same conditions. Honey, sugar and sweet berries never rot your stomach, however much you eat. |
| Hot Mouth | `hot_mouth` | Finish hot food while alight. Compare a cold meal. |
| Raw Fish | `raw_fish` | Compare both characters under the same conditions. Fresh fish eaten raw sits as well with you as cooked. |
| Forager's Gut | `forager_s_gut` | Compare both characters under the same conditions. Mushrooms, unknown berries and wild roots never poison you. |
| Camel | `camel` | Drink water, sprint in heat and sleep. Compare water reserves just before and after 24,000 world ticks. |
| Dry Mouth | `dry_mouth` | Compare water reserves after salted food and a crouched empty-hand drink at the coast. Repeat inland. |
| Clean Bowl | `clean_bowl` | Eat stew upright and crouched with low stamina. Compare bowl return with a plain snack. |
| Grace | `grace` | Say grace over food. Compare with the control character. Say a word over a meal and those who eat with you eat as well as you do. |
| Shared Crust | `shared_crust` | Offer bread to someone. Compare with the control character. Break bread with a stranger and they will not raise a hand to you that day. |
| Taster | `taster` | Sample food or drink. Compare with the control character. Taste a drink or a dish and know if it has been poisoned or drugged. |
| Spit Take | `spit_take` | Prepare, eat with Poison and Hunger, then repeat after ten seconds. Check stack counts and calories. |
| Cud | `cud` | Chew over your last meal. Compare with the control character. Food you ate today can be chewed again to settle your stomach. |
| Stone Soup | `stone_soup` | Boil a stone over a fire with an off-hand water bottle. Compare with the control character. Boil a clean stone in water and it makes a thin soup that warms you. |
| Smoke Breath | `smoke_breath` | Compare pursuing, idle and screened enemies. Try again before 30 seconds. |
| Piercing Whistle | `piercing_whistle` | Whistle across the valley. Compare with the control character. You can whistle loud enough to be heard a hundred blocks away. |
| Mimic | `mimic` | Repeat an animal call. Compare with the control character. You can repeat the last animal call you heard, well enough to fool its kind. |
| Throw Voice | `throw_voice` | Throw your voice where you look. Compare with the control character. Your call can seem to come from a spot you look at. |
| Bell Voice | `bell_voice` | Check a bell, a wind chime, a protected bell and a bell outside ten blocks. |
| Glass Voice | `glass_voice` | Compare a bottle, a permitted pane and a protected pane. Check nearby attackers and the cooldown. |
| Rain Voice | `rain_voice` | Sing under open rain. Compare with the control character. Sing in the rain and it falls harder where you stand. |
| Stage Whisper | `stage_whisper` | Hold named paper and aim at a friend. Compare with the control character. A whisper of yours reaches one person you look at, however far, and no one else. |
| Horse Whisper | `horse_whisper` | Compare a deliberate dismount with a thrown rider. |
| Hive Ear | `hive_ear` | Listen at a tree. Compare with the control character. Put your ear to a tree and know if bees nest inside it. |
| Ant Track | `ant_track` | Drop food across a chunk boundary and watch the column. Test an accessible pantry, locked chest and blocked route. |
| Frog Friend | `frog_friend` | Compare both characters under the same conditions. Frogs gather where you sleep and keep the slimes off. |
| Fox Friend | `fox_friend` | Compare both characters under the same conditions. Foxes bring you what they have picked up instead of running off with it. |
| Crow Friend | `crow_friend` | Watch a crow reach the door and drop one shiny gift. Block its approach and check for duplicates. |
| Bat Friend | `bat_friend` | Compare both characters under the same conditions. Bats hang where you camp underground and wake you if anything comes. |
| Cat Friend | `cat_friend` | Compare both characters under the same conditions. A cat sleeps on your bed and no creeper comes near the house. |
| Dog Friend | `dog_friend` | Lure a pursuer past a calm wild wolf in a village. Compare with a pet and outside town. |
| Owl Friend | `owl_friend` | Bring a hostile to camp at night. Locate the owl and count two calls. Compare a quiet camp. |
| Rat Friend | `rat_friend` | Follow the rat around a cellar wall. Seal every passage and repeat. |
| Toad Friend | `toad_friend` | Watch a toad at the door before rain. Compare a dry forecast. |
| Turtle Friend | `turtle_friend` | Hold a swimming turtle with an empty hand. Compare with the control character. Turtles let you hold their shell and tow you through the water. |
| Squid Ink | `squid_ink` | Test both effects beside a squid and beyond ten blocks. Try an empty bottle. |
| Axolotl Friend | `axolotl_friend` | Wait underwater with and without a nearby axolotl. Test moving and a second attempt. |
| Parrot Tongue | `parrot_tongue` | Ask a parrot what it heard. Compare with the control character. Parrots repeat to you the last thing said near them. |
| Camel Friend | `camel_friend` | Ask a camel to kneel. Compare with the control character. Camels kneel for you without a saddle. |
| Sniffer Friend | `sniffer_friend` | Point a nearby sniffer at soil. Compare with the control character. A sniffer near you digs where you point. |
| Armadillo Friend | `armadillo_friend` | Approach a curled adult and a young armadillo. Hold a brush and check which comes. |
| Panda Friend | `panda_friend` | Ask a panda with and without bamboo. Check held stack and Haste duration. |
| Llama Friend | `llama_friend` | Ask a llama to follow or stay. Compare with the control character. Llamas carry for you without being led by a caravan. |
| Mule Sense | `mule_sense` | Compare both characters under the same conditions. A pack animal of yours stops dead at an edge it would have walked off. |
| Allay Friend | `allay_friend` | Compare both characters under the same conditions. An allay that sees you drop something brings it back. |
| Villager's Cat | `villager_s_cat` | Ask a stray cat to find a town. Compare with the control character. Stray cats lead you to the nearest town. |
| Scarecrow | `scarecrow` | Stretch your arms in a field. Compare with the control character. Stand still in a field with your arms out and birds and rabbits keep off the crops. |
| Shepherd's Eye | `shepherd_s_eye` | Count animals of the same kind. Compare with the control character. You can count a flock or a herd at a glance and know if one is missing. |
| Milk Hand | `milk_hand` | Call an adult, a calf and a tethered cow. Try milking the adult. |
| Shearer | `shearer` | Compare woolly, shorn, leashed and baby sheep. |
| Broody | `broody` | Compare both characters under the same conditions. An egg you carry in your coat for a day hatches. |
| Hoof Pick | `hoof_pick` | Tend a slowed horse and an injured horse twice. Check the warning on gravel. |
| Calm Seat | `calm_seat` | Ride a burning mount, repeat within 30 seconds and compare while dismounted. |
| Bareback | `bareback` | Mount a tamed horse with an empty slot, compare an untamed one and check steering. |
| Mounting Leap | `mounting_leap` | Compare a sprinting approach with a standing mount. |
| Ferryman | `ferryman` | Compare both characters under the same conditions. A boat you row never spins or sticks on a bank. |
| Bailer | `bailer` | Compare vertical motion in clear weather and rain, then dismount. |
| Portage | `portage` | Lift an empty boat or put it down. Compare with the control character. You carry a boat on your back over land at a walk. |
| Ice Legs | `ice_legs` | Cross ageing ice on your own ground and in a protected plot. |
| Reed Breather | `reed_breather` | Compare both characters under the same conditions. Lie under water breathing through a reed for as long as you hold still. |
| Bog Foot | `bog_foot` | Compare a moving start on mud with dry ground. |
| Scree Runner | `scree_runner` | Time an equal stretch of gravel and stone. |
| Dune Walker | `dune_walker` | Compare walking speed on sand, red sand and stone. |
| Snowshoe | `snowshoe` | Compare both characters under the same conditions. You walk on top of deep snow. |
| Thicket Slip | `thicket_slip` | Compare both characters under the same conditions. Hedges, vines and leaves part for you at a walk. |
| Cliff Sitter | `cliff_sitter` | Compare both characters under the same conditions. You can sit on a ledge with your legs over and never fall. |
| Rope Walker | `rope_walker` | Compare both characters under the same conditions. You walk a fence rail, a rope or a chain as if it were a path. |
| Roof Runner | `roof_runner` | Run across stairs and compare an ordinary stone edge. |
| Ladder Slide | `ladder_slide` | Compare both characters under the same conditions. You slide down a ladder or a rope without burning your hands. |
| Chimney Sweep | `chimney_sweep` | Try a narrow chimney while alight, then repeat in an open shaft. |
| Window Hop | `window_hop` | Vault through a clear opening at a run. Compare with the control character. You go through an open window at a run. |
| Doorstop | `doorstop` | Compare both characters under the same conditions. A door you stand in cannot be shut or locked against you. |
| Latchkey | `latchkey` | Open, close and knock. Fit a lock belonging to another character and repeat the knock. |
| Stair Counter | `stair_counter` | Compare a low crawlspace, a tall room and two floors. |
| Draught Finder | `draught_finder` | Compare both characters under the same conditions. You feel the draught from a hidden door or a hollow wall when you pass it. |
| Plumb Eye | `plumb_eye` | Sight along a tower or wall. Compare with the control character. You see at a glance whether a wall or a tower is out of true. |
| Beam Walker | `beam_walker` | Cross scaffolding and a beam. Test crouching. |
| Nail Finder | `nail_finder` | Place a nail, wire, ingot and dirt ten blocks away. Repeat behind a wall. |
| Gem Wink | `gem_wink` | Test a hidden vein, a visible vein, plain stone and an empty hand. |
| Clay Thumb | `clay_thumb` | Compare both characters under the same conditions. Clay you shape by hand never cracks as it dries. |
| Flint Eye | `flint_eye` | Compare the same rock with two picks and test unbreakable stone. |
| Splinter Proof | `splinter_proof` | Compare tool damage on wood and iron. Walk through berries. |
| Blister Proof | `blister_proof` | Mine continuously under Mining Fatigue, compare empty hands and repeat without Soft Hands. |
| Left Handed | `left_handed` | Use your off-hand item. Compare with the control character. Whatever you can do with one hand, you can do with the other, without swapping. |
| Juggler | `juggler` | Perform near two residents and one behind a wall. Wait a minute and check repeat favour. |
| Pocket Sense | `pocket_sense` | Use matching blocks, a named variant and a full stack. Check counts and the other hotbar slots. |
| Knot Master | `knot_master` | Tie two animals and another player’s pet to a fence. Test both release and transfer. |
| Whittler | `whittler` | Compare a ladder and a button. Check that each uses one stick with a knife. |
| Tinker's Luck | `tinker_s_luck` | Destroy a mining tool, check for one broken copy, then compare a consumed item. |
| Sharpening Song | `sharpening_song` | Hone a worn blade against a grindstone. Compare with the control character. Hum as you whet a blade and it takes its edge in half the strokes. |
| Oilskin | `oilskin` | Compare wetness after a storm and fire a flintlock while soaked. |
| Sealed Pockets | `sealed_pockets` | Compare a tossed item with someone else’s drop and a drop behind a wall. Check early pickup and Butterfingers. |
| Tumbler | `tumbler` | Compare two crouching landings within 15 seconds with an upright landing. |
| Egg Carrier | `egg_carrier` | Drop from a height with a lantern in hand, in the pack and absent. Test a short hop. |
| Balanced Load | `balanced_load` | Spend stamina running with and without the second bucket. |
| Head Carrier | `head_carrier` | Balance a jar or basket on your bare head. Compare with the control character. You carry a basket or a jar on your head and keep both hands free. |
| Deep Pockets | `deep_pockets` | Try to open the pocket from behind. Check that neither the offer nor a stale selection allows a lift. |
| Light Sleeper's Purse | `light_sleeper_s_purse` | Open a sleeping player’s pocket. Repeat with a hostile hit and an ordinary spectator. |
| Garnet Patch | `marked_coin` | Check a chipped pick, a broken pick, a full pick, an empty purse and a second attempt. Check one legacy refund. |
| Haggler's Ear | `haggler_s_ear` | Compare the two prices, then check a one-bead sale and an expired quote. |
| Honest Face | `honest_face` | Compare both characters under the same conditions. A guard who has not seen you do wrong never searches you. |
| Forgettable | `forgettable` | Compare both characters under the same conditions. Townsfolk who meet you once do not remember your face. |
| Unforgettable | `unforgettable` | Meet a resident twice, wait for another greeting and return after a week. Compare favour. |
| Name Keeper | `name_keeper` | Learn names in two places. Recall the list, then crouch to trace the second meeting. Check another dimension. |
| Peacemaker | `peacemaker` | Provoke a quarrel between residents, then repeat outside ten blocks and against a monster. |
| Fire Blanket | `wet_blanket` | Test a burning ally, pet, resident and enemy. Repeat behind a wall and during cooldown. |
| Good Listener | `good_listener` | Compare both characters under the same conditions. Townsfolk tell you their troubles without being asked. |
| Gossip Proof | `gossip_proof` | Approach a hostile resident at −1. Check neutrality, another attempt that day, and rumour expiry. |
| Rumour Mill | `rumour_mill` | Ask empty-handed, send a named paper and check the report against the nearest town in this dimension. Try an isolated town. |
| Old Friend | `old_friend` | Compare both characters under the same conditions. A town you have not seen for a season greets you as if you had never left. |
| Stranger's Welcome | `stranger_s_welcome` | Knock at your first door in town. Compare with the control character. The first house you knock at in a new town gives you a bed for the night. |
| Guest Right | `guest_right` | Compare both characters under the same conditions. Under a roof where you have eaten, no one may lay a hand on you. |
| Hearth Friend | `hearth_friend` | Rest at a lit hearth. Compare with the control character. Any lit hearth counts as your own for warming, drying and resting. |
| Borrower | `borrower` | Start without Tally Stick. Pick a quoted tool with an empty hand. Compare a refusal and a changed price. Leave, return with the loan in hand, then switch to an identical tool. Count purse, loose beads, stock and treasury on issue, payment and discharge. Check an older debt separately. |
| Free Sample | `free_sample` | Sample one item. Compare stock and gem beads, then request another sample that day. |
| Good Tipper | `good_tipper` | Compare stock and purse before and after one tip. Try an empty purse. |
| Regular | `regular` | Visit the same tavern three times. Follow the seat guide. Return wet by day and try sleeping there at night. |
| Card Sharp | `card_sharp` | Check one garnet bead at stake on dice and cards, a tie, and refusal without funds. |
| Breakaway | `coin_flip` | Try above and at half health with Slowness and drained stamina. Repeat before and after a minute. |
| Lucky Garnet | `lucky_penny` | Pick up a topaz bead, then two more. Check for exactly one extra garnet bead. Repeat after dawn. |
| Rabbit's Foot | `rabbit_s_foot` | Take two falls in one day, then try a stray arrow the next day. Compare actual health loss. |
| Four Leaf | `four_leaf` | Pick twice and check Luck while carrying and after storing it. |
| Wishbone | `wishbone` | Compare party and non-party targets. Check the cost and both players. |
| Black Cat | `black_cat` | Test with no neighbours, a creature and a protected ally. |
| Horseshoe | `horseshoe` | Hang a horseshoe or iron ingot over a door. Compare with the control character. A horseshoe over your door keeps the next raid's first blow from your house. |
| Evil Eye | `evil_eye` | Hold a townsperson’s gaze. Compare with the control character. Stare at a townsperson and they drop what they carry. |
| Third Time Lucky | `third_time_lucky` | Lose two wagers with high rolls and win one with a low roll. Check the next wager, ties, lock pins and streak separation. |
| Beginner's Luck | `beginner_s_luck` | Craft a tool, a meal and a block twice each. Check only the first of each kind. |
| Fool's Luck | `fool_s_luck` | Compare both characters under the same conditions. A fall that would kill you lands you in water, hay or a bush if any is near. |
| Drunkard's Luck | `drunkard_s_luck` | Compare both characters under the same conditions. Drunk, you never fall off an edge. Drink ale, mead or wine. |
| Sailor's Luck | `sailor_s_luck` | Dive in rain, board a boat and repeat in dry weather. Compare with Bailer. |
| Gambler's Eye | `gambler_s_eye` | Compare two nearby unlocked chests. Compare with the control character. You see which of two closed chests holds more. |
| Charmed Hat | `charmed_hat` | Drop the hat, stand behind a wall and try with another hat on. |
| Holey Pockets | `holey_pockets` | Die with an odd balance. Check the drops and open two chests to verify a single recovery. |
| Key Bender | `key_bender` | Test a town lock, a player lock and a protected plot. Check the item cost. |
| Skeleton Hand | `skeleton_hand` | Reach through bars to take a loose item. Compare with the control character. Your hand slips through bars and gratings to reach what lies beyond. |
| Double Jointed | `double_jointed` | Slip restraints or dismount. Compare with the control character. Ropes, cuffs and stocks cannot hold you. |
| Small Frame | `small_frame` | Walk crouched through a one-block opening. Release crouch inside and check dimensions again outside. |
| Contortionist | `contortionist` | Enter a closed barrel and chest. Check seat position and concealment from another client. Open, move, hit, lock and relog. Check inventory and exit. |
| Limp | `limp` | Feign a limp until you run. Compare with the control character. You can feign a limp that makes guards and raiders take you for no threat. |
| Scent of Home | `scent_of_home` | Compare your own pet, a sitting wolf, an occupied mount and a stranger’s pet. |
| Blank Face | `blank_face` | Compare both characters under the same conditions. No one can tell from your face whether you lie. |
| Crocodile Tears | `crocodile_tears` | Weep in front of a townsperson. Compare with the control character. You can weep at will, and townsfolk soften. |
| Belly Laugh | `belly_laugh` | Laugh with the crowd. Compare with the control character. Your laugh carries: townsfolk near you cheer up. |
| Stone Face | `stone_face` | Apply nausea twice within 30 seconds. Check its removal and time Resistance. |
| Brave Whistle | `brave_whistle` | Whistle in the dark. Compare with the control character. Whistling in the dark keeps your nerve: darkness alone never frightens you. |
| Ghost Sight | `ghost_sight` | Visit a death site with a second player after a restart. Check who sees the spirit, its gaze and expiry. |
| Grave Calm | `grave_calm` | Compare both characters under the same conditions. The dead in a graveyard do not rise while you walk quietly through. |
| Corpse Light | `corpse_light` | Compare a fresh site 40 blocks away with an older nearby site. Wait a day. |
| Bone Reader | `bone_reader` | Compare an ordinary bone near a death with a marked bone far from any site. |
| Omen Bird | `omen_bird` | Watch a bird cross your path before the first raid wave, an incoming storm and an eclipse. |
| Tea Leaves | `tea_leaves` | Read the dregs, then check the next dawn for coming of age, a feast or a scheduled market visit. |
| Palm Reader | `palm_reader` | Read a townsperson’s palm. Compare with the control character. Read a townsperson's palm and learn their trade and their trouble. |
| Star Born | `star_born` | Record a clear night, move away and compare when the star is up and below the horizon. |
| Comet Chaser | `comet_chaser` | Compare Starfall daytime streaks and loose star items in daylight, under cover and at night. |
| Eclipse Eye | `eclipse_eye` | Try an invisible mob indoors and outside, then an ordinary enemy during an eclipse. |
| Rainbow's End | `rainbow_s_end` | Follow a clearing shower to the endpoint. Revisit, wait out the trail, and try another shower that day. |
| Dew Reader | `dew_reader` | Trace a crossing before dawn, then compare daytime tracks, bare stone and an older print. |
| Frost Writer | `frost_writer` | Write on cold glass. Have another player read it while you are logged out. Warm or break the glass. |
| Sun Catcher | `sun_catcher` | Test a sunlit group, an obscured enemy, a second flash and shade. |
| Shadow Clock | `shadow_clock` | Compare morning and late afternoon with a sheltered spot. |
| Shadow Puppet | `shadow_puppet` | Compare a sheep shadow near a flock, a tethered sheep, an owned wolf and a blank hand. |
| Long Shadow | `long_shadow` | Compare both characters under the same conditions. At dawn and dusk your shadow reaches twice as far, and foes mistake where you stand. |
| No Shadow | `no_shadow` | Compare phantom targeting and visible shadows with the control. |
| Lantern Jaw | `lantern_jaw` | Put away one of two lanterns, save, return and take it back. Count both items and check old lights disappear. |
| Candle Saver | `candle_saver` | Walk forward, stop and back up with the same torch. |
| Firefly | `firefly` | Follow moving lights at night. Check that lights clear after sunrise, logout and chunk reload. |
| Glow Hands | `glow_hands` | Rub glow berries, ink or lichen onto your hands. Compare with the control character. Glow lichen, glow berries and glow ink stay on your hands and light what you touch. |
| Ember Keeper | `ember_keeper` | Take a live coal from a fire with a bare hand. Compare with the control character. You can carry a live coal in your bare hand. |
| Fire Reader | `fire_reader` | Compare offering an item with burning it in a fire. Ask another player to read the ashes after a restart. |
| Smoke Shaper | `smoke_shaper` | Compare both signals with a companion inside and outside range and a nearby stranger. |
| Ash Walker | `ash_walker` | Walk from snow onto stone. Use another character to read both stretches. |
| Soot Face | `soot_face` | Blacken your face with charcoal. Compare with the control character. Blackened with soot, your face cannot be told at night. |
| Kindling Eye | `kindling_eye` | Compare shelter, exposed wood in rain and an area with no dry wood. |
| Flue | `flue` | Test blindness and air on a party member by an indoor fire. Move outside or behind a wall. |
| Hot Stone | `hot_stone` | Compare both characters under the same conditions. A stone warmed in your fire keeps you warm in bed all night. |
| Ice Fisher | `ice_fisher` | Open ice with a tool, then stay beside the hole. Compare with the control character. You can cut a hole in ice with any tool and it stays open while you sit by it. |
| Icicle | `icicle` | Snap a dagger from hanging ice. Compare with the control character. You can snap off an icicle and use it once as a dagger. |
| Snow Cave | `snow_cave` | Compare both characters under the same conditions. A hole dug in a snow bank is as warm as a house. |
| Cold Hands | `cold_hands` | Compare an icicle in hand and in a pack away from frost. Check temperature. |
| Warm Hands | `warm_hands` | Test ice by a pipe and a lock without ice. Compare pick wear during and after two minutes. |
| Rain Catcher | `rain_catcher` | Catch rain in your hands. Compare with the control character. Your hat or your cupped hands fill with rain enough to drink. |
| Puddle Reader | `puddle_reader` | Look down into a puddle. Compare with the control character. A puddle shows you what stands behind you. |
| Mud Reader | `mud_reader` | Test a recorded wet site and an unrecorded dry site before the forecast changes. |
| Wind Reader | `wind_reader` | Feel the wind. Compare with the control character. You know which way the wind blows without wetting a finger. |
| Kite Flyer | `kite_flyer` | Fly wool with an off-hand string in a breeze. Compare with the control character. Cloth on a string flies for you in any breeze, and marks you to friends. |
| Leaf Boat | `leaf_boat` | Launch a leaf on water. Compare with the control character. A leaf you set on water floats where the current goes, and shows you the way downstream. |
| Stream Leaper | `stream_leaper` | Step across a narrow stream. Compare with the control character. You cross a narrow stream on stepping stones that are not there for others. |
| River Reader | `river_reader` | Look for shallow water. Compare with the control character. You see where a river is shallow enough to ford. |
| Well Wisher | `well_wisher` | Compare favour and balance with a local at a filled well, then away from town. |
| Rope Swing | `rope_swing` | Swing from a hanging rope or vine. Compare with the control character. Any hanging vine or rope will bear your swing. |
| Vine Sense | `vine_sense` | Test a firm vine, a loose support and a solid wall. Time the descent. |
| Burr Proof | `burr_proof` | Cross a berry bush, brush a cactus and strike Thorns armour. Check speed only in brush. |
| Nettle Hand | `nettle_hand` | Pick a berry bush, try a protected plot, then repeat holding a tool. |
| Thorn Reader | `thorn_reader` | Look for a gap in thorns. Compare with the control character. You see the gap in a bramble where a body can pass. |
| Moss Reader | `moss_reader` | Read a tree near water and one on dry land. Compare the north cue and water trail. |
| Ring Counter | `ring_counter` | Compare a planted trunk, stacked lumber and natural timber. Check the count against the harvest. |
| Sap Taster | `sap_taster` | Compare thirst at spruce and birch, then taste another sweet trunk before two minutes. |
| Acorn Pocket | `acorn_pocket` | Keep a seed for a week, plant it, then plant a fresh seed. Compare growth and count. |
| Green Thumbprint | `green_thumbprint` | Compare both characters under the same conditions. A seedling you plant by hand always takes. |
| Seed Memory | `seed_memory` | Hold wheat seeds near young wheat, ripe wheat and carrots. Harvest the ripe crop and try again. |
| Root Finder | `root_finder` | Look for roots in the soil. Compare with the control character. You see where roots and tubers lie under the soil. |
| Mushroom Ring | `mushroom_ring` | Compare both characters under the same conditions. You find a mushroom ring wherever you sleep in a wood. |
| Berry Stain | `berry_stain` | Stain your fingers with berries. Compare with the control character. Berry juice on your hands shows only to you, and marks what you touch. |
| Pollen Proof | `pollen_proof` | Take Poison, then compare a flower with a stick. Repeat without an allergy. |
| Web Reader | `web_reader` | Have a mob cross a web and move on. Inspect a second untouched web. |
| Worm Charmer | `worm_charmer` | Stamp the soil for bait. Compare with the control character. Stamp the ground and worms come up for bait. |
| Cricket Count | `cricket_count` | Count crickets on a clear night. Compare with the control character. You count the crickets and know how warm the night is. |
| Bird Clock | `bird_clock` | Test with and without a bird, then add hidden monsters and compare the count. |
| Feather Reader | `feather_reader` | Compare a marked feather near its species, a plain feather near chickens and an empty wood. |
| Track Reader | `track_reader` | Inspect the ground. Compare with the control character. You know an animal from one print. |
| Scat Reader | `scat_reader` | Feed an animal, let it walk and wait for droppings. Compare time since feeding to the age of its latest print. |
| Trail Blaze | `trail_blaze` | Cut a blaze. Compare the view for a party member and a bystander at the same distance. |
| Path Memory | `path_memory` | Compare both characters under the same conditions. A path you have walked twice you can walk in the dark. |
| Map Folder | `map_folder` | Run the same route with a filled map, then a blank map. Compare stamina and grip. |
| Thumb Map | `thumb_map` | Draw today's trail on paper. Compare with the control character. You can draw a rough map of where you walked today on any flat surface. |
| Landmark | `landmark` | Name a landmark with paper. Recall with an empty hand. Compare with the control character. You never forget a hill, a tower or a tree you have used to find your way. |
| Homing | `homing` | Follow your trail back. Compare with the control character. Blindfolded or turned about, you still know the way you came. |
| Shortcut Nose | `shortcut_nose` | Look along a passage to check your trail. Compare with the control character. You sense when a path through a building or a cave leads back to where you were. |
| Dead End Sense | `dead_end_sense` | Compare a blind end with a straight passage and a tight bend. |
| Bridge Sense | `bridge_sense` | Inspect a plank, gravel and an unsupported edge. |
| Ford Finder | `ford_finder` | Read an animal by a ford, then one on dry land. Compare with River Reader. |
| Pass Finder | `pass_finder` | Survey the hills ahead. Compare with the control character. From a height, you see the lowest way over the hills ahead. |
| Camp Nose | `camp_nose` | Sniff for a sheltered camp. Compare with the control character. You know a good camp site: dry, sheltered and out of sight. |
| Tent Peg | `tent_peg` | Peg one block beside an unmarked one and compare blast damage. |
| Dry Bed | `dry_bed` | Enter bed while soaked. Compare wetness through the night and on waking. |
| Pillow Stone | `pillow_stone` | Rest on stone after sunset. Compare with the control character. Any stone will do you for a pillow. |
| Fire Circle | `fire_circle` | Try fire spread beside wood before and after laying a ring. Break the fire and rebuild without stones. |
| Watch Fire | `watch_fire` | Tend a fire at night. Compare with the control character. A fire you tend through the night keeps wild animals at its edge. |
| Story Teller | `story_teller` | Tell a story beside the fire at night. Compare with the control character. A story told at your fire keeps those who hear it from tiring that night. |
| Night Watch | `night_watch` | Take the night watch. Compare with the control character. You can keep watch all night once a week and not feel it. |
| Dawn Chorus | `dawn_chorus` | Compare both characters under the same conditions. Birds wake you just before anything hostile reaches your camp at dawn. |
| Pack Mule | `pack_mule` | Lift a companion at low health and check the recovery limit. Compare with Fireman’s Lift. |
| Fireman's Lift | `fireman_s_lift` | Lift a crouching companion at low health. Compare with the control character. You can lift someone who is down and run with them. |
| Strong Swimmer | `strong_swimmer` | Tow a crouching companion through water. Compare with the control character. You can tow someone through water. |
| Human Ladder | `human_ladder` | Let a crouching friend stand on your shoulders. Compare with the control character. A friend may climb on your shoulders to reach a ledge. |
| Safe Hands | `safe_hands` | Drop a party member within reach and outside it. Compare fall damage with a bystander in the same place. |
| Shield Friend | `shield_friend` | Compare both characters under the same conditions. A friend who stands behind you is not seen by what you face. |
| Back to Back | `back_to_back` | Compare both characters under the same conditions. With a friend at your back, nothing takes either of you from behind. |
| Trusted Hand | `trusted_hand` | Offer twice, then reciprocate and take exactly one selected item. Change the held stack with the picker open. Revoke while looking away and check both packs. |
| Common Purse | `common_purse` | Start with two and five garnet beads. Offer once, try to pay four, reciprocate, try eight, then pay four. Expect zero and three. Revoke out of range and while a partner sleeps. A new offer needs fresh acceptance. |
| Blood Oath | `blood_oath` | Swear together. Take a hit in another dimension and verify only the partner receives the warning. |
| Twin Speech | `twin_speech` | Link two party members and send a sign near a third. Verify who sees the message. |
| Message Stick | `message_stick` | Pass the same notched stick to a bystander and its addressee. Compare what each learns. |
| Parting Gift | `parting_gift` | Cross a town boundary twice, then repeat on a new day. Count loaves. |
| Homecoming | `homecoming` | Return wet and tired after a day away, then revisit immediately. Repeat with a protected fire. |
| Old Soldier | `old_soldier` | Compare a witness and a guard who saw nothing with Honest Face. |
| Scar Teller | `scar_teller` | Compare a visible scar with invisibility and a fresh injury. Check weekly favour. |
| Veteran's Calm | `veteran_s_calm` | Compare raider pursuit with an idle raider, a zombie and a distant raider. |
| Field Dresser | `field_dresser` | Dress a wound, then repeat on a healthy companion. Compare the cloth cost and remaining injuries. |

## Flaws

For each choice, compare identical characters with and without the flaw. Repeat after the
eight-second gate and any longer effect have cleared, changing only the condition in the last
sentence. Check that the penalty stops. Use a second compatible flaw to check that its timer
is independent. On an old save, check the same ID before and after reconnecting.

- Try to draw mining fatigue or movement slowness as Formici, and food or drink costs as
  Ankhari. Verify exclusions before counting ten. Use a prior Formici save with Dull Bit to
  confirm strain when cutting logs without an axe. A proper axe should avoid it.
- Time two fully charged swings and measure the last reachable block before and after six seconds.
  Repeat the same penalty while it is active. Its strength must stay constant.
- Check a bow at two and three ticks of draw, then fire a loaded crossbow. A miss still counts.
  Check that the cooldown applies only to the weapon type used.
- Compare a refused harvest with a picked bush, a crop replanted in place and a placed seed.
  No payment for a refused harvest. Replanting must not also count as building.
- Check alarms in an empty area, beside a visible idle enemy and behind a wall. The stamina
  cost remains in all three. Only the visible enemy should acquire a new target.
- Compare a partial and a full reserve after eating the same meal. Check doubled burn and
  a needs-free form separately. Wake in a bed and by completing a travel sleep. Test a brief
  lie-down too. A six-second strain must never shorten one from a meal or a night's sleep.
- Cross a time-zone boundary. Compare the same route at local dawn, noon, dusk and midnight.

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
| Protanopia | `protanopia` | Compare red wool with green wool, check dark reds against stone and compare their inventory icons. |
| Deuteranopia | `deuteranopia` | Compare ripe berries with foliage, then check both items on the hotbar. |
| Tritanopia | `tritanopia` | Compare blue, green and yellow wool in daylight with their inventory icons. |
| Sun shy | `sun_shy` | Compare attack damage in daylight, under a roof and with a helmet. |
| Tender soles | `tender_soles` | Walk across stone and soil, then repeat in boots. |
| Poor swimmer | `poor_swimmer` | Time a crossing swimming and in a boat. |
| One hand short | `one_track` | Time the same block with a torch in the off hand and again with it empty. |
| Blast shock | `blast_shy` | Compare a blocked explosion with a damaging one. Check melee damage after eight seconds. |
| Pinned down | `pin_cushion` | Block an arrow, then take a hit. Time the retreat after each. |
| Waterlogged grip | `waterlogged_grip` | Mine a submerged block from shore and again underwater. |
| Storm nerves | `storm_nerves` | Run the same sprint in rain, snow and clear weather. Check half recovery only while exposed, then get under cover. |
| Thin air | `thin_air` | Compare stamina recovery at heights 128 and 129. |
| Bedroll Oath | `bedroll_oath` | Travelling after dark without a bed costs a roll of stamina and halves stamina recovery for 6s. Carry a bed on the same night route. |
| Dry Kit | `dry_kit` | Sprinting without a water bottle or water bucket slows you for 4s. Pack a water bottle before the second sprint. |
| Night Study | `night_study` | Open an unread foreign passage. Study unfamiliar scripts at night or carry a clock to pace sessions. Retry and verify one lesson, then reopen for no extra credit. |
| Bowl Ritual | `bowl_ritual` | Eating without a spare bowl costs a roll of stamina and halves stamina recovery for 30s. Carry an empty bowl and eat the same meal. |
| No Lifeline | `no_lifeline` | Climbing without string or a lead costs a roll of stamina and halves stamina recovery for 6s. Carry string on the same ladder. |
| Written Reminders | `written_reminders` | Open an unread foreign passage. Keep paper for notes when studying unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Loose Threads | `loose_threads` | Striking with an occupied off hand unless you carry shears causes 5s of weakness. Pack shears, then try an empty off hand. |
| Needle Drift | `needle_drift` | Night travel under open sky without a compass makes you glow and doubles detection range for 6s. Take a compass along the same open night route. |
| Low Contrast | `low_contrast` | Open an unread foreign passage. Hold a light or sit by a fire or furnace to study unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Reading Guide | `reading_guide` | Open an unread foreign passage. Carry a feather to track lines while studying unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Cold Tinder | `cold_tinder` | Travelling in rain or snow without flint or flint and steel costs a roll of stamina and halves stamina recovery for 6s. Pack flint before walking in rain. |
| Last Cup | `last_cup` | Drinking outside shelter costs a roll of stamina and halves stamina recovery for 30s. Drink the same bottle under a roof. |
| Shield Habit | `shield_habit` | Taking damage without a shield in hand costs a roll of stamina. Hold a shield without blocking the second hit. |
| Sound Sensitivity | `sound_sensitivity` | Jumping in a helmet costs a roll of stamina. Jump bareheaded with the same load. |
| Tight Laces | `tight_laces` | Sprinting in chest armour costs a roll of stamina. Sprint without chest armour. |
| Locked Knees | `locked_knees` | Jumping in leggings slows you for 4s. Jump without leggings. |
| Barefoot Vow | `barefoot_vow` | Crossing grass in boots costs a roll of stamina. Cross the grass barefoot, then try boots on stone. |
| Free Hand | `free_hand` | Breaking blocks with an occupied off hand while standing cuts your block reach by a third for 6s. Crouch to mine or empty the off hand. |
| Split Seams | `split_seams` | Jumping with 18 or more occupied slots costs a roll of stamina. Reduce the pack from 18 occupied slots to 17. |
| Belt Check | `belt_check` | Attacking with 18 or more occupied slots resets your swing and cuts attack speed by a third for 6s. Repeat the attack with 17 occupied slots. |
| Uncharted | `uncharted` | High travel above Y 100 without a map costs a roll of stamina and halves stamina recovery for 6s. Carry a map or descend to Y 100. |
| Lamplighter | `lamplighter` | Moving in dim light without a light in hand slows you for 4s. Hold a lantern at light level 6, then try level 7 without it. |
| Glare Sensitivity | `glare_sensitivity` | Open an unread foreign passage. Study unfamiliar scripts in shade or after dark. Retry and verify one lesson, then reopen for no extra credit. |
| Wrist Strain | `wrist_strain` | Digging soil without a shovel costs a roll of stamina. Dig the next patch with a shovel. |
| Dull Bit | `dull_bit` | Cutting logs without an axe slows mining for 5s. Use an axe on the same log type. |
| Bank Fisher | `bank_fisher` | Moving in or beside water without a fishing rod costs a roll of stamina and halves stamina recovery for 6s. Take a rod along the riverbank. |
| Repair Pledge | `repair_pledge` | Attacking with a tool below half durability costs a roll of stamina. Repair the weapon to just above half durability. |
| Distance Judgement | `distance_judgement` | Sprinting under open sky without a spyglass dims your vision for 6s. Sprint under cover or carry a spyglass. |
| Briar Snag | `briar_snag` | Cutting leaves or plants without shears in hand slows you for 4s. Switch to shears before clearing leaves. |
| Dusting Duty | `dusting_duty` | Mining stone without carrying a brush cuts your block reach by a third for 6s. Pack a brush, then mine a wall at full reach. |
| Bailer’s Oath | `bailers_oath` | Wet travel without an empty bucket costs a roll of stamina and halves stamina recovery for 6s. Bring an empty bucket into the rain. |
| Lock Anxiety | `lock_anxiety` | Placing storage without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch before placing a barrel. |
| Rattling Shafts | `rattling_shafts` | Sprinting with arrows in your pack costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Stow the arrows before sprinting past the same sentry. |
| Live Ember | `live_ember` | Attacking with a light in hand makes you glow and doubles detection range for 6s. Put the torch away before striking. |
| Emergency Ration | `emergency_ration` | Sprinting without food in reserve costs a roll of stamina and halves stamina recovery for 6s. Pack a meal before sprinting. |
| Grave Offering | `grave_offering` | Killing without carrying a flower dims your vision for 6s. Carry a flower before the next kill. |
| Leaky Eaves | `leaky_eaves` | Walking bareheaded in rain or snow slows mining for 5s. Wear a helmet on the wet route. |
| Chimney Draft | `chimney_draft` | Setting a fire or furnace under cover cuts your block reach by a third for 6s. Set the furnace in the open. |
| Shut In | `shut_in` | Travelling under cover by day without glass nearby cuts your block reach by a third for 6s. Fit a glass window within two blocks of the route. |
| Narrow Exit | `narrow_exit` | Passing a door without crouching slows you for 4s. Crouch before passing the door. |
| House Proud | `house_proud` | Building outdoors at night costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Build outdoors by day and indoors at night. |
| Tent Pegs | `tent_pegs` | Waking outdoors or wet burns 80 extra base calories. Wake dry beneath a roof. |
| Moon Through Branches | `moon_through_branches` | Night travel near leaves dims your vision for 6s. Take a path clear of leaves at night. |
| Moth to Flame | `moth_to_flame` | Travelling at night in bright light makes you glow and doubles detection range for 6s. Walk in light level 11 instead of 12 at night. |
| Duck Your Head | `duck_your_head` | Walking under a two-block ceiling without crouching costs a roll of stamina. Crouch under the ceiling or raise it one block. |
| Caged In | `caged_in` | Moving near iron bars or chains costs a roll of stamina and halves stamina recovery for 6s. Move the bars and chains away from the passage. |
| Fence Shy | `fence_shy` | Jumping near a fence or door reduces jump strength by 20% for 6s. Jump clear of fences and doors. |
| Glass Jaw | `glass_jaw` | Fighting near glass costs a roll of stamina. Fight away from glass. |
| Frostbite | `frostbite` | Travelling bareheaded in a freezing biome or on snow costs a roll of stamina and halves stamina recovery for 6s. Cover your head in the same snowfield. |
| Snow Glare | `snow_glare` | Breaking snow or ice dims your vision for 6s. Break stone beside the snow instead. |
| High Noon | `high_noon` | Walking outdoors at noon in a helmet burns 12 extra base calories. Remove the helmet or use a covered noon route. |
| Kiln Fever | `kiln_fever` | Moving near fire or a furnace without crouching cuts your block reach by a third for 6s. Crouch past the kiln, then work away from heat. |
| Frozen Hinges | `frozen_hinges` | Striking while cold or wet with an occupied off hand resets your swing and cuts attack speed by a third for 6s. Empty the off hand before the same wet or freezing fight. |
| Dew Chills | `dew_chills` | Travelling wet or under open sky at dawn costs a roll of stamina and halves stamina recovery for 6s. Stay dry and covered for the first 2,000 local ticks. |
| Storm Magnet | `storm_magnet` | Moving under open sky in rain, snow or thunder makes you glow and doubles detection range for 6s. Take the same path under a roof. |
| Inside Out | `inside_out` | Attacking while wet with a shield in hand costs a roll of stamina. Stow the shield before striking in water. |
| Rain Debt | `rain_debt` | Building in rain or snow burns 12 extra base calories. Roof the site before building in rain. |
| Soaked Sleeves | `soaked_sleeves` | Working in water or rain in chest armour cuts your block reach by a third for 6s. Remove chest armour before mining in water. |
| Gale Snaps | `gale_snaps` | Felling trees while wet or after dark costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Fell the next tree dry and by day. |
| Wind Shear | `wind_shear` | Jumping above Y 100 or beside a ten-block drop reduces jump strength by 20% for 6s. Jump below Y 101 away from a ten-block drop. |
| Crow at Dawn | `crow_at_dawn` | Moving at dawn without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch at dawn or wait until local tick 2,000. |
| Fading Light | `fading_light` | Working at dusk slows mining for 5s. Mine outside the dusk window. |
| Moon Debt | `moon_debt` | Attacking outdoors after dark causes 5s of weakness. Fight under cover on the same night. |
| Starless | `starless` | Walking under cover at night without a light in hand dims your vision for 6s. Hold a torch when going inside at night. |
| Sun Worship | `sun_worship` | Fighting under cover by day makes you glow and doubles detection range for 6s. Fight outside in daylight. |
| Witching Hour | `witching_hour` | Walking around midnight costs a roll of stamina and halves stamina recovery for 6s. Walk the route outside the midnight window. |
| Spore Cough | `spore_cough` | Digging soil, sand or gravel below Y 48 costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Dig the same soil at Y 48. |
| Falling Roof | `falling_roof` | Mining overhead without crouching cuts your block reach by a third for 6s. Crouch before mining overhead. |
| False Day | `false_day` | Brightly lit travel below Y 48 slows mining for 5s. Dim the tunnel below light level 12. |
| Tomb Silence | `tomb_silence` | Killing below Y 48 costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Kill at Y 48, then one block lower. |
| Pale Roots | `pale_roots` | Eating below Y 48 dims your vision for 6s. Bring the same meal up to Y 48. |
| Magma Dread | `magma_dread` | Moving near lava or magma costs a roll of stamina. Leave two blocks of clearance around magma and lava. |
| Loose Boards | `loose_boards` | Crossing planks without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch across the planks. |
| Knee Pain | `knee_pain` | Running on stairs slows you for 4s. Walk up the same stairs. |
| Rung Count | `rung_count` | Climbing with your off hand full costs a roll of stamina and halves stamina recovery for 6s. Empty the off hand before climbing. |
| Scaffold Sway | `scaffold_sway` | Climbing ladders, vines or scaffolding without crouching cuts your block reach by a third for 6s. Crouch on the scaffold instead of climbing upright. |
| Snared Ankles | `snared_ankles` | Walking through vines or near webs or leaves without crouching costs a roll of stamina and halves stamina recovery for 6s. Crouch through the same tangle. |
| Balancing Act | `balancing_act` | Jumping off a slab reduces jump strength by 20% for 6s. Jump from a full stone block. |
| Ice Balance | `ice_balance` | Crossing ice without crouching reduces jump strength by 20% for 6s. Crouch on the ice. |
| Clay Feet | `clay_feet` | Walking over mud or clay slows you for 4s. Pave a strip across the mud. |
| Sand in Boots | `sand_in_boots` | Crossing sand in boots burns 12 extra base calories. Remove boots before crossing sand. |
| Lost in White | `lost_in_white` | Crossing snow without a compass dims your vision for 6s. Pack a compass for the snow crossing. |
| Spring Shock | `spring_shock` | Jumping off logs, beds, slime or hay costs a roll of stamina and halves stamina recovery for 6s. Launch from solid stone instead of a log or a springy floor. |
| Desert Thorns | `desert_thorns` | Walking barefoot on sand slows you for 4s. Equip boots before the dune crossing. |
| Rail Sickness | `rail_sickness` | Travelling by minecart or near rails without crouching burns 12 extra base calories. Follow the route on foot clear of rails. |
| Seasick | `seasick` | Travelling by boat or in water without string or a lead costs a roll of stamina and halves stamina recovery for 6s. Pack a lead on the boat and swim. |
| Saddle Sores | `saddle_sores` | Riding an animal, boat or minecart in leggings burns 12 extra base calories. Stow leggings before mounting. Compare equal riding times. |
| Rabbit Heart | `rabbit_heart` | Jumping within six seconds of taking damage makes you glow and doubles detection range for 6s. Wait six seconds after injury before jumping. |
| Heavy Landing | `heavy_landing` | Taking fall damage costs a roll of stamina and halves stamina recovery for 6s. Land in water without taking damage. |
| Grounded | `grounded` | Gliding or moving by a drop of ten blocks without crouching costs a roll of stamina and halves stamina recovery for 6s. Stay grounded and crouch along the ledge. |
| Rock Slide | `rock_slide` | Sprinting over gravel reduces jump strength by 20% for 6s. Walk instead of sprinting across gravel. |
| Timber Echo | `timber_echo` | Jumping from timber costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Jump from stone to clear the same gap. |
| Slick Moss | `slick_moss` | Sprinting across grass or mossy ground reduces jump strength by 20% for 6s. Walk the same mossy stretch. |
| Canopy Rustle | `canopy_rustle` | Crossing the canopy on leaves makes you glow and doubles detection range for 6s. Walk a plank bridge through the canopy. |
| Gossamer | `gossamer` | Moving near webs or leaves without crouching cuts your block reach by a third for 6s. Crouch through the hedge. |
| Hedge Maze | `hedge_maze` | Sprinting near leaves slows you for 4s. Stop sprinting before reaching the leaves. |
| Last Breath | `last_breath` | Diving with an empty off hand costs a roll of stamina and halves stamina recovery for 6s. Dive with a torch in the off hand. |
| Tangled Kelp | `tangled_kelp` | Swimming underwater in boots slows mining for 5s. Take boots off before diving. |
| River Chill | `river_chill` | Moving in water at night slows you for 4s. Cross in a boat at night or swim by day. |
| Unsteady Ford | `unsteady_ford` | Jumping near water costs a roll of stamina. Jump from a dry bank clear of water. |
| Pond Skater | `pond_skater` | Running beside water makes you glow and doubles detection range for 6s. Walk the shore, then sprint away from it. |
| Shore Leave | `shore_leave` | Walking on sand beside water costs a roll of stamina and halves stamina recovery for 6s. Cross the same sand away from water. |
| Live Rails | `live_rails` | Travelling on rails or in a minecart costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Walk beside the rails instead of on them. |
| Cobble Ache | `cobble_ache` | Crossing cobblestone with 18 or more occupied slots burns 12 extra base calories. Cross cobblestone with 17 occupied slots. |
| Muddy Prints | `muddy_prints` | Walking near farmland or hay without crouching reduces jump strength by 20% for 6s. Crouch near hay or farmland. |
| Hard Edges | `hard_edges` | Walking on brickwork slows you for 4s. Replace the brick path with plain stone. |
| Off Course | `off_course` | Jumping while carrying a compass or map dims your vision for 6s. Pack away both the map and compass before jumping. |
| Sign Reader | `sign_reader` | Walking on dirt paths or gravel without crouching costs a roll of stamina and halves stamina recovery for 6s. Crouch or choose a stone path. |
| Bent Edge | `bent_edge` | Landing a sword blow with an empty off hand resets your swing and cuts attack speed by a third for 6s. Hold a torch in the off hand for the next sword blow. |
| Overcommit | `overcommit` | Landing an axe blow without crouching slows you for 4s. Crouch before striking with the axe. |
| Dead Weight | `dead_weight` | Dealing at least three hearts in one blow costs a roll of stamina. Compare hits just below and at three hearts after armour. |
| Inside Reach | `inside_reach` | Hitting from less than two blocks away causes 5s of weakness. Strike from at least two blocks away. |
| Hammer Echo | `hammer_echo` | Using a pick, shovel or hoe as a weapon costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Switch from a digging tool to a sword. |
| Split Knuckles | `split_knuckles` | Striking barehanded or with a block in hand costs a roll of stamina. Strike with a weapon instead of a fist or block. |
| Duelist’s Code | `duelists_code` | Hitting a foe left below half health without a sword drawn makes you glow and doubles detection range for 6s. Use a sword against a target below half health. |
| Crossed Guard | `crossed_guard` | Attacking with a full off hand and no shield in hand resets your swing and cuts attack speed by a third for 6s. Empty the off hand or carry a shield in it. |
| Tunnel Vision | `tunnel_vision` | Fighting in a helmet dims your vision for 6s. Fight bareheaded. |
| Blood Rush | `blood_rush` | Landing two hits within two seconds costs a roll of stamina. Space hits at least two seconds apart. |
| Sweaty Grip | `sweaty_grip` | Striking while wet resets your swing and cuts attack speed by a third for 6s. Dry off before the second attack. |
| Beast Blood | `beast_blood` | Attacking animals without crouching interrupts item use, stops sprinting and costs a roll of stamina. Crouch before hitting an animal. |
| Bad Draw | `bad_draw` | Shooting a target without crouching at impact makes you glow and doubles detection range for 6s. Remain crouched until the arrow lands. |
| Slow Reload | `slow_reload` | Firing a bow or crossbow with your off hand full puts that weapon on cooldown for 3s. Empty the off hand. Compare misses from bows and loaded crossbows. |
| Long Shot | `long_shot` | Hitting a foe more than ten blocks away dims your vision for 6s. Fire from ten blocks or closer. |
| Harpoon Cramp | `harpoon_cramp` | Landing a ranged hit while wet or near water costs a roll of stamina. Shoot dry from a bank clear of water. |
| Cold Snap | `cold_snap` | Landing a ranged hit in the cold or on snow or ice slows you for 4s. Shoot from a warm, snow-free patch. |
| Backdraft | `backdraft` | Striking a burning foe limits your sight for 2s. Hit a target after the flames die out. |
| Pack Panic | `pack_panic` | Striking within six blocks of multiple monsters causes 5s of weakness. Lure one monster away from the other. |
| Short Fuse | `short_fuse` | Hitting a creeper slows you for 4s. Compare a skeleton to a creeper. |
| Grave Dread | `grave_dread` | Fighting undead without a light in hand dims your vision for 6s. Hold a torch while fighting the same undead foe. |
| Silk Shock | `silk_shock` | Hitting spiders costs a roll of stamina. Compare a non-spider target with the spider. |
| Night Cry | `night_cry` | Attacking in dim light costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Light the arena above level 6. |
| Deep Fear | `deep_fear` | Attacking in water slows you for 4s. Strike from dry ground. |
| Mercy Stroke | `mercy_stroke` | Killing below half health causes 5s of weakness. Recover to half health before the kill. |
| No Quarter | `no_quarter` | Killing without crouching makes you glow and doubles detection range for 6s. Crouch for the finishing blow. |
| Whirlwind | `whirlwind` | Landing a hit while sprinting or within two seconds of a jump reduces jump strength by 20% for 6s. Walk and wait two seconds after jumping before striking. |
| Kneeling Strain | `kneeling_strain` | Fighting from a crouch slows you for 4s. Strike while standing. |
| Victory Cry | `victory_cry` | Killing at night costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Finish the fight in daylight. |
| Knight’s Oath | `knights_oath` | Fighting without chest armour costs a roll of stamina. Put on chest armour. |
| Target Fixation | `target_fixation` | Shooting a foe within five blocks costs a roll of stamina and halves stamina recovery for 6s. Hit from more than five blocks away. |
| Blood Mist | `blood_mist` | Killing within five blocks dims your vision for 6s. Finish the kill from more than five blocks away. |
| Hot Temper | `hot_temper` | Retaliating within six seconds of taking damage resets your swing and cuts attack speed by a third for 6s. Delay the counterattack by six seconds. |
| Lone Spear | `lone_spear` | Fighting with no shield in hand and no other player within eight blocks slows you for 4s. Bring an ally within eight blocks or hold a shield. |
| Hesitation | `hesitation` | Landing your first hit or pausing two seconds between hits resets your swing and cuts attack speed by a third for 6s. Keep landing blows less than two seconds apart through the recovery window. |
| Iron Echo | `iron_echo` | Attacking in four pieces of armour costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Remove one piece of armour. |
| Deep Barb | `deep_barb` | Taking a projectile hit in chest armour slows you for 4s. Take the shot without chest armour. |
| Snagged Guard | `snagged_guard` | Taking damage while holding a shield lowers your shield for 4s. Stow the shield, take damage, then equip and block. |
| Crown of Thorns | `crown_of_thorns` | Taking damage in a helmet causes 5s of weakness. Take the same hit bareheaded. |
| Open Palm | `open_palm` | Taking damage with an empty main hand costs a roll of stamina. Carry a main-hand item when struck. |
| Cold Sweat | `cold_sweat` | Taking damage while wet slows you for 4s. Step out of the water and stay dry. |
| Stinging Cuts | `stinging_cuts` | Taking less than three hearts in one hit resets your swing and cuts attack speed by a third for 6s. Compare a small hit against three hearts of actual damage. |
| Rubble Shock | `rubble_shock` | Taking explosion damage limits your sight for 2s. Block the blast completely. |
| Flash Fire | `flash_fire` | Taking fire damage interrupts item use, stops sprinting and costs a roll of stamina. Extinguish the fire before it deals damage. |
| Bitter Medicine | `bitter_medicine` | Taking magic or wither damage, or taking damage while poisoned costs a roll of stamina. Repeat with a physical hit after poison wears off. |
| Crushing Blow | `crushing_blow` | Taking at least three hearts in one hit costs a roll of stamina and halves stamina recovery for 6s. Reduce actual damage below three hearts. |
| Tender Ribs | `tender_ribs` | Taking damage without chest armour causes 5s of weakness. Wear chest armour before taking the hit. |
| Drop Fright | `drop_fright` | Taking fall damage without crouching dims your vision for 6s. Crouch before landing. |
| Death Knell | `death_knell` | Surviving damage below half health costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Stay at or above half health after the hit. |
| Chattering Teeth | `chattering_teeth` | Taking damage in a freezing biome makes you glow and doubles detection range for 6s. Repeat in a warmer biome. |
| Guard Recovery | `guard_recovery` | Taking damage with a shield in hand within two seconds of landing a hit costs a roll of stamina. Wait two seconds after striking before being hit. |
| Unbound Wound | `unbound_wound` | Taking damage without carrying wool slows you for 4s. Carry wool when struck. |
| Arrow Panic | `arrow_panic` | Taking damage from skeletons costs a roll of stamina. Compare an identical arrow from a dispenser. |
| Splintershock | `splintershock` | Taking a projectile hit bareheaded dims your vision for 6s. Wear headgear before taking a projectile hit. |
| Cornered | `cornered` | Taking damage near multiple monsters resets your swing and cuts attack speed by a third for 6s. Draw one of two monsters outside six blocks before taking damage. |
| Venom Dread | `venom_dread` | Taking a spider bite causes 5s of weakness. Keep the spider away and compare another attacker. |
| Bone Chill | `bone_chill` | Taking an undead hit without a sword drawn slows you for 4s. Hold a sword when the undead strike. |
| Grave Rot | `grave_rot` | Taking a zombie hit costs a roll of stamina and halves stamina recovery for 6s. Compare a skeleton attack with a zombie attack. |
| Unblinking | `unblinking` | Taking damage in dim light without a light in hand limits your sight for 2s. Hold a light in the dark arena. |
| Night Terrors | `night_terrors` | Taking damage outside at night costs a roll of stamina. Take the same night hit under a roof. |
| Sink or Swim | `sink_or_swim` | Taking damage underwater dims your vision for 6s. Surface before taking the hit. |
| Storm Shock | `storm_shock` | Taking damage with a shield in hand during thunder or while wet interrupts item use, stops sprinting and costs a roll of stamina. Stow the shield or fight dry outside the storm. |
| Ash Cough | `ash_cough` | Taking damage below Y 48 costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Take the same hit at Y 48. |
| Salt Wound | `salt_wound` | Taking damage in rain or snow causes 5s of weakness. Move under a roof before being hit. |
| Frozen Heart | `frozen_heart` | Taking damage on snow, on ice or in a freezing biome resets your swing and cuts attack speed by a third for 6s. Take the hit on warm, dry stone. |
| Flame Panic | `flame_panic` | Taking damage while alight causes 5s of weakness. Extinguish the flames before a second hit. |
| Shield Balance | `shield_balance` | Taking a projectile hit without crouching with a shield in hand interrupts item use, stops sprinting and costs a roll of stamina. Crouch with a shield in hand and take a damaging projectile. |
| Turned Ankle | `turned_ankle` | Taking damage barefoot slows you for 4s. Wear boots before taking the hit. |
| Head Sensitivity | `head_sensitivity` | Taking damage bareheaded makes you glow and doubles detection range for 6s. Wear headgear before the hit. |
| Dented Plate | `dented_plate` | Taking damage in four pieces of armour costs a roll of stamina. Remove one armour piece before being hit. |
| No Reserves | `no_reserves` | Taking damage without carrying food causes 5s of weakness. Carry food before the next hit. |
| Broken Rhythm | `broken_rhythm` | Taking two hits within six seconds interrupts item use, stops sprinting and costs a roll of stamina. Separate hits by at least six seconds. |
| Prospector’s Tax | `prospectors_tax` | Mining ore without a light in hand costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Hold a light in the off hand when mining ore. |
| Quarry Thirst | `quarry_thirst` | Mining coal or stone without a water bucket or bottle cuts your block reach by a third for 6s. Pack a water bottle for the same quarry. |
| Iron Shivers | `iron_shivers` | Mining iron or ore without crouching slows you for 4s. Crouch before mining iron or ore. |
| Gold Fever | `gold_fever` | Mining ore while carrying gold makes you glow and doubles detection range for 6s. Store the gold before mining more ore. |
| Copper Twitch | `copper_twitch` | Mining ore or metalwork while wet costs a roll of stamina and halves stamina recovery for 6s. Mine the same ore while dry. |
| Gem Daze | `gem_daze` | Mining ore below zero dims your vision for 6s. Compare ore at Y −1 with Y 0. |
| Red Dust | `red_dust` | Breaking wiring or powered blocks slows mining for 5s. Disconnect power and break a plain block. |
| Vein Chaser | `vein_chaser` | Mining ore within two seconds of breaking another block slows mining for 5s. Pause two seconds before the next ore. |
| Stone Ring | `stone_ring` | Mining stone under cover without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch in the covered quarry. |
| Slate Splinters | `slate_splinters` | Breaking deepslate bareheaded cuts your block reach by a third for 6s. Equip headgear before mining deepslate. |
| Loose Scree | `loose_scree` | Digging sand, gravel or soil overhead cuts your block reach by a third for 6s. Dig the loose block at foot level. |
| Clay Strain | `clay_strain` | Digging soil while wet slows you for 4s. Drain the trench and get dry first. |
| Tree Pact | `tree_pact` | Logging without a spare sapling burns 12 extra base calories. Carry a spare sapling while felling the tree. |
| Resin Grip | `resin_grip` | Cutting logs with your off hand full cuts your block reach by a third for 6s. Empty the off hand before chopping. |
| Faller’s Fright | `fallers_fright` | Cutting logs overhead costs a roll of stamina and halves stamina recovery for 6s. Cut logs below head height. |
| Nail Snag | `nail_snag` | Breaking planks without an axe slows you for 4s. Use an axe to remove the planks. |
| Sawdust | `sawdust` | Cutting a log within two seconds of breaking a block dims your vision for 6s. Wait two seconds between logs. |
| Brittle Handle | `brittle_handle` | Breaking blocks with a tool below half durability slows mining for 5s. Repair the tool above half durability. |
| Harvest Tithe | `harvest_tithe` | Harvesting without seeds in reserve burns 12 extra base calories. Reserve a stack of seeds before harvesting. |
| Root Bound | `root_bound` | Working crops or soil without a hoe costs a roll of stamina and halves stamina recovery for 6s. Use a hoe on the same crop. |
| Rot Fear | `rot_fear` | Harvesting crops at night costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Harvest the crop in daylight. |
| Cane Cuts | `cane_cuts` | Clearing plants near water slows you for 4s. Clear matching plants away from water. |
| Pod Pollen | `pod_pollen` | Cutting plants or crops while wet dims your vision for 6s. Take shelter and harvest dry. |
| Spore Fever | `spore_fever` | Clearing plants or leaves under cover or below Y 48 cuts your block reach by a third for 6s. Clear the same foliage outdoors above Y 47. |
| Wool Snags | `wool_snags` | Cutting wool, beds, leaves or plants without shears in hand cuts your block reach by a third for 6s. Cut the wool or foliage with shears. |
| Hay Fever | `hay_fever` | Clearing plants without crouching cuts your block reach by a third for 6s. Crouch before clearing the plant. |
| Garden Vow | `garden_vow` | Cutting plants without a spare flower burns 12 extra base calories. Carry a spare flower. |
| Seeds of Doubt | `seeds_of_doubt` | Harvesting crops, melons or pumpkins without crouching slows you for 4s. Crouch when harvesting the same crop. |
| Hollow Knock | `hollow_knock` | Cutting pumpkins, melons or logs at night costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Cut the log in daylight. |
| Bruised Petals | `bruised_petals` | Clearing plants within two seconds of breaking a block burns 12 extra base calories. Pause two seconds between plants. |
| Clanging Metal | `clanging_metal` | Dismantling metalwork or rails slows mining for 5s. Break plain stone away from metal and rails. |
| Flying Shards | `flying_shards` | Breaking glass, ice or blocks near glass limits your sight for 2s. Dismantle a partition away from glass or ice. |
| Library Curse | `library_curse` | Dismantling storage, bookshelves, workbenches or furnaces burns 12 extra base calories. Break a plain wooden block instead of a bookshelf. |
| Soot Throat | `soot_throat` | Working near fire or a furnace cuts your block reach by a third for 6s. Work away from heat sources. |
| Web Catch | `web_catch` | Cutting foliage or webs with a sword cuts your block reach by a third for 6s. Use shears instead of a sword. |
| Sidetrack | `sidetrack` | Working near rails or on powered blocks without crouching costs a roll of stamina. Crouch near the rails or powered block. |
| Shaky Mortar | `shaky_mortar` | Placing two blocks in two seconds without crouching cuts your block reach by a third for 6s. Crouch or pause two seconds between placements. |
| Hammer Thumb | `hammer_thumb` | Building with your off hand full without crouching burns 12 extra base calories. Free the off hand or crouch. |
| Measure Twice | `measure_twice` | Building without a spare stick cuts your block reach by a third for 6s. Carry a spare stick before building. |
| Crooked Line | `crooked_line` | Placing blocks overhead dims your vision for 6s. Place the next block below eye level. |
| Unmarked Ground | `unmarked_ground` | Building without spare torches cuts your block reach by a third for 6s. Pack spare torches before building. |
| Stone Chips | `stone_chips` | Placing stone bareheaded slows you for 4s. Put on a helmet before placing stone. |
| Dry Mortar | `dry_mortar` | Placing stone without a water bucket or bottle cuts your block reach by a third for 6s. Bring a water bucket to the site. |
| Brick Dust | `brick_dust` | Placing brickwork cuts your block reach by a third for 6s. Build with plain stone in place of bricks. |
| Crooked Wall | `crooked_wall` | Placing walls or fences without crouching slows you for 4s. Crouch before placing walls or fences. |
| Heavy Beams | `heavy_beams` | Placing logs burns 12 extra base calories. Replace the log course with planks. |
| Half Measures | `half_measures` | Placing slabs cuts your block reach by a third for 6s. Replace slabs with full blocks. |
| Soft Foundations | `soft_foundations` | Placing soil while wet burns 12 extra base calories. Drain the site before placing soil. |
| Light Beacon | `light_beacon` | Setting down lights without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch before placing lights. |
| Light Lag | `light_lag` | Placing lights below Y 48 dims your vision for 6s. Place a torch at Y 48. |
| Ladder Wobble | `ladder_wobble` | Placing climbable blocks or building below your feet cuts your block reach by a third for 6s. Place a solid block at eye level. |
| Hoarder’s Toll | `hoarders_toll` | Touching storage with 18 or more occupied slots costs a roll of stamina and halves stamina recovery for 6s. Open the same barrel with 17 occupied slots. |
| Bad Dreams | `bad_dreams` | Placing wool or beds burns 12 extra base calories. Use a wooden block in place of wool. |
| Bench Anxiety | `bench_anxiety` | Touching a workbench or furnace without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch with an empty hand before using the bench. |
| Tender Shoots | `tender_shoots` | Planting without a hoe in your pack slows you for 4s. Carry a hoe before planting. |
| Straw Dust | `straw_dust` | Placing plants or hay burns 12 extra base calories. Lay planks instead of hay. |
| Leaking Banks | `leaking_banks` | Building near water cuts your block reach by a third for 6s. Build beyond the waterline. |
| Hedge Cuts | `hedge_cuts` | Placing foliage without carrying shears burns 12 extra base calories. Carry shears when placing leaves. |
| Stair Strain | `stair_strain` | Building stairs slows you for 4s. Place a full block instead of a stair. |
| Carver’s Mark | `carvers_mark` | Placing pumpkins, melons or logs at night makes you glow and doubles detection range for 6s. Place the same log by day. |
| Switch Jitters | `switch_jitters` | Touching a switch, bell, workbench or furnace without crouching cuts your block reach by a third for 6s. Crouch before using the switch. |
| Tripwire Nerves | `tripwire_nerves` | Laying wiring or rails cuts your block reach by a third for 6s. Put down plain supporting blocks before laying rail. |
| Live Current | `live_current` | Placing switches, bells or blocks on a powered spot cuts your block reach by a third for 6s. Place a plain block with the circuit off. |
| Rail Fever | `rail_fever` | Building near rails or placing metalwork cuts your block reach by a third for 6s. Build away from rails with nonmetal blocks. |
| Dazzled | `dazzled` | Placing a light within two seconds of another block limits your sight for 2s. Wait two seconds after placing a block before adding light. |
| Creaky Hinges | `creaky_hinges` | Touching doors or gates without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch before opening the same gate. |
| Tower Sway | `tower_sway` | Building above Y 100 without crouching reduces jump strength by 20% for 6s. Crouch or build at Y 100. |
| Keystone | `keystone` | Building under a two-block ceiling burns 12 extra base calories. Raise the ceiling one block. |
| Cellar Dust | `cellar_dust` | Building below Y 48 without a light in hand cuts your block reach by a third for 6s. Hold a light while building below Y 48. |
| Bridge Shakes | `bridge_shakes` | Building below your feet without crouching reduces jump strength by 20% for 6s. Crouch before placing blocks below your feet. |
| Water Rot | `water_rot` | Placing planks while wet cuts your block reach by a third for 6s. Dry off before laying planks. |
| Plan Reliance | `plan_reliance` | Building within two seconds of demolition without paper cuts your block reach by a third for 6s. Carry paper or pause two seconds after demolition. |
| Orchard Oath | `orchard_oath` | Eating fruit or sweets burns 40 extra base calories. Substitute plain bread for fruit or sweets. |
| Cold Supper | `cold_supper` | Eating away from fire or a furnace costs a roll of stamina and halves stamina recovery for 30s. Eat beside a furnace. |
| Meat Sweats | `meat_sweats` | Eating meat costs a roll of stamina and halves stamina recovery for 30s. Substitute bread for meat. |
| Fish Breath | `fish_breath` | Eating fish or meat costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Eat bread instead of meat or fish. |
| Dry Crust | `dry_crust` | Eating without a water bucket or bottle burns 40 extra base calories. Carry a water bottle before eating. |
| Sugar Crash | `sugar_crash` | Eating sweets or fruit within 30s of a meal costs a roll of stamina and halves stamina recovery for 30s. Wait 30 seconds after a meal before eating fruit. |
| Berry Stains | `berry_stains` | Eating fruit without a water bottle or water bucket makes you glow and doubles detection range for 30s. Pack a water bottle before eating berries. |
| Mushroom Fear | `mushroom_fear` | Eating in dim light or eating mushrooms or truffles dims your vision for 6s. Eat a mushroom-free meal in light above level 6. |
| Raw Nerves | `raw_nerves` | Eating anything except cooked meat, cooked fish, baked potatoes or stew burns 40 extra base calories. Cook the meat before eating it. |
| Breakfast Habit | `breakfast_habit` | Eating after dark costs a roll of stamina and halves stamina recovery for 30s. Eat the same meal in daylight. |
| Hot Bite | `hot_bite` | Eating cooked meat, cooked fish, baked potatoes or stew burns 40 extra base calories. Eat bread in place of stew. |
| Juice Spill | `juice_spill` | Eating while wet costs a roll of stamina and halves stamina recovery for 30s. Eat after drying off. |
| Sour Milk | `sour_milk` | Drinking without crouching costs a roll of stamina and halves stamina recovery for 30s. Crouch before drinking. |
| Gulp | `gulp` | Drinking with your off hand occupied costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Free the off hand before drinking. |
| Tea Ceremony | `tea_ceremony` | Drinking away from fire or a furnace costs a roll of stamina and halves stamina recovery for 30s. Drink beside a furnace. |
| Bitter Draught | `bitter_draught` | Drinking within six seconds of taking damage dims your vision for 6s. Wait six seconds after damage before drinking. |
| Potion Glow | `potion_glow` | Drinking at night makes you glow and doubles detection range for 30s. Drink in daylight. |
| Travel Cup | `travel_cup` | Drinking without a spare bowl costs a roll of stamina and halves stamina recovery for 30s. Pack an empty bowl before drinking. |
| Table Manners | `table_manners` | Eating without crouching burns 40 extra base calories. Crouch before eating. |
| Bread Trail | `bread_trail` | Eating under open sky makes you glow and doubles detection range for 30s. Eat under cover. |
| Small Portions | `small_portions` | Eating twice within 30s slows you for 4s. Wait 30 seconds between portions. |
| Family Supper | `family_supper` | Eating without a player within eight blocks or a workbench nearby costs a roll of stamina and halves stamina recovery for 30s. Eat near a second player or beside a workbench alone. |
| Heartburn | `heartburn` | Eating within six seconds of taking damage limits your sight for 2s. Wait six seconds after a hit before eating. |
| Salt Thirst | `salt_thirst` | Eating away from water burns 40 extra base calories. Eat near water. |
| Stone Pillow | `stone_pillow` | Waking without spare wool burns 80 extra base calories. Pack spare wool before sleeping. |
| Fear of Dawn | `fear_of_dawn` | Waking outside or in bright light costs a roll of stamina and halves stamina recovery for 60s. Sleep in a dim roofed room. |
| Night Sweats | `night_sweats` | Waking in chest armour costs a roll of stamina and halves stamina recovery for 60s. Remove chest armour before sleep. |
| Crowded Bunks | `crowded_bunks` | Waking under a low ceiling or within eight blocks of another player makes you glow and doubles detection range for 60s. Raise the ceiling and move other sleepers beyond eight blocks. |
| Cold Sleeper | `cold_sleeper` | Waking away from fire or a furnace slows you for 20s. Sleep beside a furnace. |
| Early Alarm | `early_alarm` | Waking without a clock burns 80 extra base calories. Pack a clock before sleeping. |
| Smoke Dreams | `smoke_dreams` | Waking near fire or a furnace slows mining for 45s. Move the bed away from heat. |
| Morning Fog | `morning_fog` | Attacking at dawn dims your vision for 6s. Fight after local tick 2,000. |
| Cold Feet | `cold_feet` | Waking barefoot slows mining for 45s. Put boots on before sleeping. |
| Scalded | `scalded` | Drinking near fire or a furnace costs a roll of stamina and halves stamina recovery for 30s. Move away from the furnace before drinking. |
| Interrupted Focus | `interrupted_focus` | Open an unread foreign passage. After taking damage, wait six seconds before studying unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Picnic Habit | `picnic_habit` | Eating under cover costs a roll of stamina and halves stamina recovery for 30s. Eat in the open. |
| Cattle Nerves | `cattle_nerves` | Moving near livestock without wheat costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Carry wheat through the same pen. |
| Sheepish | `sheepish` | Attacking livestock resets your swing and cuts attack speed by a third for 6s. Attack a non-livestock target. |
| Pig Fright | `pig_fright` | Sprinting near livestock costs a roll of stamina and halves stamina recovery for 6s. Walk through the herd. |
| Henhouse | `henhouse` | Jumping near livestock costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Leave the pen before jumping. |
| Horn Shy | `horn_shy` | Taking damage from an animal or within six blocks of one interrupts item use, stops sprinting and costs a roll of stamina. Take a non-animal hit away from animals. |
| Hare’s Luck | `hares_luck` | Killing an animal without crouching burns 12 extra base calories. Crouch for the finishing blow on an animal. |
| Dog Whistle | `dog_whistle` | Moving near a tameable animal without crouching costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Crouch near the same tameable animal. |
| Claw Reflex | `claw_reflex` | Hitting a tameable creature or a spider dims your vision for 6s. Compare a zombie with a spider. |
| Loose Saddle | `loose_saddle` | Riding an animal, boat or minecart barefoot costs a roll of stamina and halves stamina recovery for 6s. Wear boots on the same ride. |
| Unruly Mount | `unruly_mount` | Attacking from an animal, boat or minecart resets your swing and cuts attack speed by a third for 6s. Dismount before attacking. |
| Hive Fright | `hive_fright` | Sprinting near flowers or leaves costs a roll of stamina and halves stamina recovery for 6s. Walk past flowers and leaves. |
| Angler’s Curse | `anglers_curse` | Travelling with a fishing rod in hand slows you for 4s. Stow the rod instead of holding it. |
| Pack Scent | `pack_scent` | Walking near a tameable animal at night makes you glow and doubles detection range for 6s. Walk with the same pet in daylight. |
| Open Pen | `open_pen` | Touching a gate or door near livestock or a fence burns 12 extra base calories. Use a door clear of livestock and fences. |
| Straw Itch | `straw_itch` | Moving near hay or farmland costs a roll of stamina and halves stamina recovery for 6s. Walk clear of hay and farmland. |
| Leash Burn | `leash_burn` | Running with string or a lead slows you for 4s. Stow string and leads before sprinting. |
| Seed Rattle | `seed_rattle` | Jumping with seeds or a sapling in your pack costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Store seeds and saplings before jumping. |
| Flighty | `flighty` | Jumping near animals costs a roll of stamina and halves stamina recovery for 6s. Leave the animals behind before jumping. |
| Green Envy | `green_envy` | Travelling with gold, diamonds, emeralds, amethyst shards or loose gem beads makes you glow and doubles detection range for 6s. Stow gold and gems. Compare loose beads with a purse deposit. |
| Heavy Purse | `heavy_purse` | Jumping with at least one topaz bead’s worth in your purse costs a roll of stamina. Jump with 99 garnet beads in the purse, then with one topaz bead. |
| Contraband | `contraband` | Touching storage at night costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Touch the same storage by day. |
| Haggler’s Nerves | `hagglers_nerves` | Moving near townsfolk without carrying paper costs a roll of stamina and halves stamina recovery for 6s. Carry paper into town. |
| Dyslexia | `dyslexia` | Open an unread foreign passage. For unfamiliar scripts, reopen the same passage or carry a plain book as a reference. Retry and verify one lesson, then reopen for no extra credit. |
| Water Soluble Notes | `water_soluble_notes` | Open an unread foreign passage. Dry off and shelter from rain to study unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| String Burn | `string_burn` | Firing a bow or crossbow without crouching costs a roll of stamina. Crouch before firing the same bow or crossbow. |
| Black Fletching | `black_fletching` | Firing a bow or crossbow in dim light makes you glow and doubles detection range for 6s. Light the firing position above level 6. |
| Bolt Clatter | `bolt_clatter` | Landing a ranged hit standing with an empty off hand costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Stay crouched at impact or fill the off hand. |
| Quiver Panic | `quiver_panic` | Landing a ranged hit with no arrows left slows you for 4s. Keep a spare arrow through impact. |
| Shield Heavy | `shield_heavy` | Sprinting with a shield in hand costs a roll of stamina. Stow the shield before sprinting. |
| White Flag | `white_flag` | Taking a hit without crouching or another player within eight blocks causes 5s of weakness. Crouch before taking the hit or stay within eight blocks of another player. |
| Night Crawler | `night_crawler` | Sneaking after dark slows you for 4s. Sneak along the same route by day. |
| Squeaking Leather | `squeaking_leather` | Sneaking in boots costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Remove boots before sneaking. |
| Watched | `watched` | Sneaking under open sky makes you glow and doubles detection range for 6s. Sneak beneath a roof. |
| Bell Toll | `bell_toll` | Sprinting near townsfolk costs a roll of stamina and alerts idle monsters in sight within 16 blocks. Walk past the same townsfolk. |
| Spark Trail | `spark_trail` | Sprinting with a light in hand makes you glow and doubles detection range for 6s. Stow the light before sprinting. |
| Black Omen | `black_omen` | Killing near a tameable animal or killing livestock costs a roll of stamina and halves stamina recovery for 6s. Hunt away from tameable animals and livestock. |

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
