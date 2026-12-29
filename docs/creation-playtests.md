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
| Cold Nose | `cold_nose` | Compare both characters under the same conditions. Smell snow coming before it falls. |
| Sixth Toe | `sixth_toe` | Compare both characters under the same conditions. You never stumble on stairs, slabs or carpet edges at a sprint. |
| Owl Neck | `owl_neck` | Hold Alt + Pick Block while walking past a marker. Release it and compare heading and camera mode. |
| Whisker Sense | `whisker_sense` | Compare both characters under the same conditions. Feel a wall, a ledge or a drop one step before you reach it in the dark. |
| Lodestone Head | `lodestone_head` | Find north. Compare with the control character. You always know which way is north, with no compass and no sky. |
| Tide Blood | `tide_blood` | Read the flats at dawn, noon and dusk, then just either side of each turn. Repeat on a quarter moon. |
| Deep Sense | `deep_sense` | Gauge the depth. Compare with the control character. You know how far below the surface you stand. |
| Home Sick | `home_sick` | Feel for your bed. Compare with the control character. You feel how far you are from your bed, as a pull that grows with the distance. |
| Salt Tongue | `salt_tongue` | Sample water within reach. Compare with the control character. Taste water and know whether it is fresh, salt or foul before you drink. |
| Cave Shout | `cave_shout` | Call out underground. Compare with the control character. Shout in a cave and hear how big it is. |
| Rail Ear | `rail_ear` | Listen at a rail or pipe. Compare with the control character. Put your ear to a rail or a pipe and hear what moves along it, far off. |
| Snake Tongue | `snake_tongue` | Sample a passing scent. Compare with the control character. Taste the air and know whether a creature has passed this way in the last minute. |
| Thunder Knee | `thunder_knee` | Draw lightning during a storm. Move on the warning sound and check that the bolt hits the original spot one second later. |
| Fog Walker | `fog_walker` | Compare both characters under the same conditions. Fog and mist do not shorten how far you see. |
| Sand Eyes | `sand_eyes` | Compare both characters under the same conditions. Sandstorms and blown dust never blind you. |
| Snow Eyes | `snow_eyes` | Compare both characters under the same conditions. Snow glare and blizzards never dim your sight. |
| Smoke Eater | `smoke_eater` | Compare both characters under the same conditions. You can see and breathe in a burning room for as long as it takes to cross it. |
| Dark Adapted | `dark_adapted` | Compare both characters under the same conditions. Step from light into dark and your eyes are ready at once. |
| Undazzled | `undazzled` | Compare both characters under the same conditions. Looking into the sun or a bright flash never dazzles you. |
| Wide Eyed | `wide_eyed` | Compare both characters under the same conditions. Things at the edge of your sight show as clearly as those ahead. |
| Night Ears | `night_ears` | Compare both characters under the same conditions. Asleep, you still hear what is said near you, and remember it on waking. |
| Dream Reader | `dream_reader` | Compare both characters under the same conditions. You remember your dreams: each morning one shows a place you have not been. |
| Early Riser | `early_riser` | Compare both characters under the same conditions. You wake at first light whatever the bed, and nothing follows you out of sleep. |
| Heavy Sleeper | `heavy_sleeper` | Compare both characters under the same conditions. Thunder, raids and noise never wake you, and you wake fully rested. |
| Sleepwalker | `sleepwalker` | Leave bed before the vote completes. Check the sleep count, then repeat on the same night. |
| Standing Sleeper | `standing_sleeper` | Lean against a wall at night. Sneak to wake. Compare with the control character. You can sleep standing up, leaning on a wall, with no bed. |
| Tree Sleeper | `tree_sleeper` | Rest among branches at night. Sneak to wake. Compare with the control character. You can sleep in the fork of a tree as if it were a bed. |
| Saddle Sleeper | `saddle_sleeper` | Rest on a mount at night. Compare with the control character. You can sleep in the saddle, and your mount keeps to the road. |
| Boat Sleeper | `boat_sleeper` | Rest in your boat at night. Compare with the control character. You can sleep in a boat, and it drifts with the current, never onto rocks. |
| Cat Napper | `cat_napper` | Compare both characters under the same conditions. A bed lets you sleep at any hour, day or night. |
| Yawn | `yawn` | Yawn near animals or townsfolk. Compare with the control character. Yawn, and townsfolk and animals near you grow drowsy. |
| Lullaby Voice | `lullaby_voice` | Hum to a frightened youngster. Compare with the control character. Hum to a crying baby animal or a frightened child and it settles. |
| Sweet Tooth | `sweet_tooth` | Compare both characters under the same conditions. Honey, sugar and sweet berries never rot your stomach, however much you eat. |
| Hot Mouth | `hot_mouth` | Compare both characters under the same conditions. Peppers, hot drinks and scalding food never burn you. |
| Raw Fish | `raw_fish` | Compare both characters under the same conditions. Fresh fish eaten raw sits as well with you as cooked. |
| Forager's Gut | `forager_s_gut` | Compare both characters under the same conditions. Mushrooms, unknown berries and wild roots never poison you. |
| Camel | `camel` | Drink water, sprint in heat and sleep. Compare water reserves just before and after 24,000 world ticks. |
| Dry Mouth | `dry_mouth` | Compare water reserves after salted food and a crouched empty-hand drink at the coast. Repeat inland. |
| Clean Bowl | `clean_bowl` | Compare both characters under the same conditions. A meal you eat leaves no scraps, bones or bowl to carry. |
| Grace | `grace` | Say grace over food. Compare with the control character. Say a word over a meal and those who eat with you eat as well as you do. |
| Shared Crust | `shared_crust` | Offer bread to someone. Compare with the control character. Break bread with a stranger and they will not raise a hand to you that day. |
| Taster | `taster` | Sample food or drink. Compare with the control character. Taste a drink or a dish and know if it has been poisoned or drugged. |
| Spit Take | `spit_take` | Prepare to spit out your next bite. Compare with the control character. Something you have just swallowed can be spat back out whole. |
| Cud | `cud` | Chew over your last meal. Compare with the control character. Food you ate today can be chewed again to settle your stomach. |
| Stone Soup | `stone_soup` | Boil a stone over a fire with an off-hand water bottle. Compare with the control character. Boil a clean stone in water and it makes a thin soup that warms you. |
| Smoke Breath | `smoke_breath` | Blow a smoke ring. Compare with the control character. You can blow a smoke ring that hangs where you leave it for a minute. |
| Piercing Whistle | `piercing_whistle` | Whistle across the valley. Compare with the control character. You can whistle loud enough to be heard a hundred blocks away. |
| Mimic | `mimic` | Repeat an animal call. Compare with the control character. You can repeat the last animal call you heard, well enough to fool its kind. |
| Throw Voice | `throw_voice` | Throw your voice where you look. Compare with the control character. Your call can seem to come from a spot you look at. |
| Bell Voice | `bell_voice` | Ring nearby bells. Compare with the control character. Your shout rings bells and wind chimes near you. |
| Glass Voice | `glass_voice` | Crack a pane or an empty bottle. Compare with the control character. A held note cracks a glass pane or a bottle you look at. |
| Rain Voice | `rain_voice` | Sing under open rain. Compare with the control character. Sing in the rain and it falls harder where you stand. |
| Stage Whisper | `stage_whisper` | Hold named paper and aim at a friend. Compare with the control character. A whisper of yours reaches one person you look at, however far, and no one else. |
| Horse Whisper | `horse_whisper` | Get thrown by an untamed horse, then try the same horse and another one. |
| Hive Ear | `hive_ear` | Listen at a tree. Compare with the control character. Put your ear to a tree and know if bees nest inside it. |
| Ant Track | `ant_track` | Drop food across a chunk boundary and watch the column. Test an accessible pantry, locked chest and blocked route. |
| Frog Friend | `frog_friend` | Compare both characters under the same conditions. Frogs gather where you sleep and keep the slimes off. |
| Fox Friend | `fox_friend` | Compare both characters under the same conditions. Foxes bring you what they have picked up instead of running off with it. |
| Crow Friend | `crow_friend` | Watch a crow reach the door and drop one shiny gift. Block its approach and check for duplicates. |
| Bat Friend | `bat_friend` | Compare both characters under the same conditions. Bats hang where you camp underground and wake you if anything comes. |
| Cat Friend | `cat_friend` | Compare both characters under the same conditions. A cat sleeps on your bed and no creeper comes near the house. |
| Dog Friend | `dog_friend` | Compare both characters under the same conditions. Any town's dogs know you and walk you through the streets. |
| Owl Friend | `owl_friend` | Bring a hostile to camp at night. Locate the owl and count two calls. Compare a quiet camp. |
| Rat Friend | `rat_friend` | Follow the rat around a cellar wall. Seal every passage and repeat. |
| Toad Friend | `toad_friend` | Watch a toad at the door before rain. Compare a dry forecast. |
| Turtle Friend | `turtle_friend` | Hold a swimming turtle with an empty hand. Compare with the control character. Turtles let you hold their shell and tow you through the water. |
| Squid Ink | `squid_ink` | Catch ink from a startled squid in a bottle. Compare with the control character. Squid ink you are sprayed with never blinds you, and you may carry it off in a bottle. |
| Axolotl Friend | `axolotl_friend` | Compare both characters under the same conditions. Axolotls come to you in the water and play dead beside you when you do. Crouch and stay still in water. |
| Parrot Tongue | `parrot_tongue` | Ask a parrot what it heard. Compare with the control character. Parrots repeat to you the last thing said near them. |
| Camel Friend | `camel_friend` | Ask a camel to kneel. Compare with the control character. Camels kneel for you without a saddle. |
| Sniffer Friend | `sniffer_friend` | Point a nearby sniffer at soil. Compare with the control character. A sniffer near you digs where you point. |
| Armadillo Friend | `armadillo_friend` | Compare both characters under the same conditions. Armadillos never roll up from you. |
| Panda Friend | `panda_friend` | Ask a panda for some bamboo. Compare with the control character. A panda shares its bamboo with you. |
| Llama Friend | `llama_friend` | Ask a llama to follow or stay. Compare with the control character. Llamas carry for you without being led by a caravan. |
| Mule Sense | `mule_sense` | Compare both characters under the same conditions. A pack animal of yours stops dead at an edge it would have walked off. |
| Allay Friend | `allay_friend` | Compare both characters under the same conditions. An allay that sees you drop something brings it back. |
| Villager's Cat | `villager_s_cat` | Ask a stray cat to find a town. Compare with the control character. Stray cats lead you to the nearest town. |
| Scarecrow | `scarecrow` | Stretch your arms in a field. Compare with the control character. Stand still in a field with your arms out and birds and rabbits keep off the crops. |
| Shepherd's Eye | `shepherd_s_eye` | Count animals of the same kind. Compare with the control character. You can count a flock or a herd at a glance and know if one is missing. |
| Milk Hand | `milk_hand` | Compare both characters under the same conditions. Any animal that gives milk stands still for you. |
| Shearer | `shearer` | Compare both characters under the same conditions. A sheep you shear is never nicked and never bolts. |
| Broody | `broody` | Compare both characters under the same conditions. An egg you carry in your coat for a day hatches. |
| Hoof Pick | `hoof_pick` | Inspect a mount’s hooves. Compare with the control character. You see a stone in a mount's hoof before it goes lame. |
| Calm Seat | `calm_seat` | Compare both characters under the same conditions. A mount under you never rears at fire, snakes or thunder. |
| Bareback | `bareback` | Ride a tame horse without a saddle and verify steering. Dismount and check the saddle slot. |
| Mounting Leap | `mounting_leap` | Compare both characters under the same conditions. You mount at a run without stopping. |
| Ferryman | `ferryman` | Compare both characters under the same conditions. A boat you row never spins or sticks on a bank. |
| Bailer | `bailer` | Compare both characters under the same conditions. A boat you are in never founders in rain or rough water. |
| Portage | `portage` | Lift an empty boat or put it down. Compare with the control character. You carry a boat on your back over land at a walk. |
| Ice Legs | `ice_legs` | Compare both characters under the same conditions. You walk on thin ice without breaking it. |
| Reed Breather | `reed_breather` | Compare both characters under the same conditions. Lie under water breathing through a reed for as long as you hold still. |
| Bog Foot | `bog_foot` | Compare both characters under the same conditions. Mud, bog and quicksand hold your weight if you keep moving. |
| Scree Runner | `scree_runner` | Compare both characters under the same conditions. Loose gravel and scree never slide under you. |
| Dune Walker | `dune_walker` | Compare both characters under the same conditions. Sand never slows your walking. |
| Snowshoe | `snowshoe` | Compare both characters under the same conditions. You walk on top of deep snow. |
| Thicket Slip | `thicket_slip` | Compare both characters under the same conditions. Hedges, vines and leaves part for you at a walk. |
| Cliff Sitter | `cliff_sitter` | Compare both characters under the same conditions. You can sit on a ledge with your legs over and never fall. |
| Rope Walker | `rope_walker` | Compare both characters under the same conditions. You walk a fence rail, a rope or a chain as if it were a path. |
| Roof Runner | `roof_runner` | Compare both characters under the same conditions. Roof tiles and thatch never slip or break under you. |
| Ladder Slide | `ladder_slide` | Compare both characters under the same conditions. You slide down a ladder or a rope without burning your hands. |
| Chimney Sweep | `chimney_sweep` | Compare both characters under the same conditions. You climb up and down chimneys, lit or not, and come out clean. |
| Window Hop | `window_hop` | Vault through a clear opening at a run. Compare with the control character. You go through an open window at a run. |
| Doorstop | `doorstop` | Compare both characters under the same conditions. A door you stand in cannot be shut or locked against you. |
| Latchkey | `latchkey` | Open, close and knock. Fit a lock belonging to another character and repeat the knock. |
| Stair Counter | `stair_counter` | Count floors at a building. Compare with the control character. You know how many floors a building has above and below you. |
| Draught Finder | `draught_finder` | Compare both characters under the same conditions. You feel the draught from a hidden door or a hollow wall when you pass it. |
| Plumb Eye | `plumb_eye` | Sight along a tower or wall. Compare with the control character. You see at a glance whether a wall or a tower is out of true. |
| Beam Walker | `beam_walker` | Compare both characters under the same conditions. Scaffolding and bare beams never sway under you. |
| Nail Finder | `nail_finder` | Compare both characters under the same conditions. Nails, pins and small metal bits on the ground come to your hand as you pass. |
| Gem Wink | `gem_wink` | Compare both characters under the same conditions. Gems in rock wink at you when your light crosses them. |
| Clay Thumb | `clay_thumb` | Compare both characters under the same conditions. Clay you shape by hand never cracks as it dries. |
| Flint Eye | `flint_eye` | Read the fracture in stone. Compare with the control character. You see where a stone will break before you strike it. |
| Splinter Proof | `splinter_proof` | Compare both characters under the same conditions. Wood, bamboo and bone never splinter into your hands. |
| Blister Proof | `blister_proof` | Mine continuously with Soft Hands. Compare break time before and after the blister threshold. |
| Left Handed | `left_handed` | Use your off-hand item. Compare with the control character. Whatever you can do with one hand, you can do with the other, without swapping. |
| Juggler | `juggler` | Juggle three small items in adjacent hotbar slots. Compare with the control character. You can keep three small things in the air and still walk. |
| Pocket Sense | `pocket_sense` | Feel the contents of your pockets in the dark. Compare with the control character. You know by feel what is in your pockets and where, in the dark. |
| Knot Master | `knot_master` | Untie a lead from a knot. Compare with the control character. A knot you tie never slips, and you can undo any knot. |
| Whittler | `whittler` | Carve an off-hand stick with a knife. Compare with the control character. With a knife and a stick you carve a small figure while you wait. |
| Tinker's Luck | `tinker_s_luck` | Compare both characters under the same conditions. A tool of yours that breaks leaves its head whole. |
| Sharpening Song | `sharpening_song` | Hone a worn blade against a grindstone. Compare with the control character. Hum as you whet a blade and it takes its edge in half the strokes. |
| Oilskin | `oilskin` | Compare both characters under the same conditions. What you carry stays dry when you swim. |
| Sealed Pockets | `sealed_pockets` | Compare both characters under the same conditions. Nothing falls from your pockets when you are thrown, flipped or knocked down. |
| Tumbler | `tumbler` | Compare both characters under the same conditions. What you carry never breaks when you fall. |
| Egg Carrier | `egg_carrier` | Compare both characters under the same conditions. Eggs, bottles and lanterns in your pack survive any knock. |
| Balanced Load | `balanced_load` | Compare both characters under the same conditions. A yoke or pole lets you carry two full buckets at a run without a spill. |
| Head Carrier | `head_carrier` | Balance a jar or basket on your bare head. Compare with the control character. You carry a basket or a jar on your head and keep both hands free. |
| Deep Pockets | `deep_pockets` | Try to open the pocket from behind. Check that neither the offer nor a stale selection allows a lift. |
| Light Sleeper's Purse | `light_sleeper_s_purse` | Open a sleeping player’s pocket. Repeat with a hostile hit and an ordinary spectator. |
| Marked Coin | `marked_coin` | Mark a copper, log out and return a week later. Check the balance twice. |
| Haggler's Ear | `haggler_s_ear` | Listen to a merchant’s first quote. Compare with the control character. You hear when a merchant names a price above what they would take. |
| Honest Face | `honest_face` | Compare both characters under the same conditions. A guard who has not seen you do wrong never searches you. |
| Forgettable | `forgettable` | Compare both characters under the same conditions. Townsfolk who meet you once do not remember your face. |
| Unforgettable | `unforgettable` | Compare both characters under the same conditions. Townsfolk who meet you once know you by name ever after. |
| Name Keeper | `name_keeper` | Learn a name, or recall names with an empty hand. Compare with the control character. You never forget the name of anyone who has told it to you. |
| Peacemaker | `peacemaker` | Compare both characters under the same conditions. Two townsfolk who quarrel near you make it up. |
| Wet Blanket | `wet_blanket` | Compare both characters under the same conditions. A brawl that starts near you fizzles out. |
| Good Listener | `good_listener` | Compare both characters under the same conditions. Townsfolk tell you their troubles without being asked. |
| Gossip Proof | `gossip_proof` | Compare both characters under the same conditions. Rumours about you die in a day. |
| Rumour Mill | `rumour_mill` | Tell a townsperson news from a named paper. Compare with the control character. A rumour you start reaches the next town before you do. |
| Old Friend | `old_friend` | Compare both characters under the same conditions. A town you have not seen for a season greets you as if you had never left. |
| Stranger's Welcome | `stranger_s_welcome` | Knock at your first door in town. Compare with the control character. The first house you knock at in a new town gives you a bed for the night. |
| Guest Right | `guest_right` | Compare both characters under the same conditions. Under a roof where you have eaten, no one may lay a hand on you. |
| Hearth Friend | `hearth_friend` | Rest at a lit hearth. Compare with the control character. Any lit hearth counts as your own for warming, drying and resting. |
| Borrower | `borrower` | Compare both characters under the same conditions. Tools lent to you by a townsperson are never asked back while you use them. |
| Free Sample | `free_sample` | Sample one item. Compare stock and coin, then request another sample that day. |
| Good Tipper | `good_tipper` | Tip a keeper one copper to reserve the best. Compare with the control character. A keeper you have tipped saves the best for you. |
| Regular | `regular` | Return to your usual seat after three visits. Compare with the control character. In a tavern you have visited three times, your seat is kept for you. |
| Card Sharp | `card_sharp` | Play dice for a copper. Compare with the control character. Dice and cards fall your way when townsfolk play you. |
| Coin Flip | `coin_flip` | Call heads, or crouch to call tails. Compare with the control character. A coin you toss lands the way you call it. |
| Lucky Penny | `lucky_penny` | Collect three single coins, sleep and collect another. Check the bonus on the first pickup of each day. |
| Rabbit's Foot | `rabbit_s_foot` | Take two falls in one day, then try a stray arrow the next day. Compare actual health loss. |
| Four Leaf | `four_leaf` | Pick a clover or a tuft of grass. Compare with the control character. The first clover you pick each week has four leaves, and is worth keeping. |
| Wishbone | `wishbone` | Break a bone with a companion. Compare with the control character. Snap a wishbone with a friend and the one with the long end rolls better for a day. |
| Black Cat | `black_cat` | Compare both characters under the same conditions. Bad luck meant for you crosses to whoever stands nearest. |
| Horseshoe | `horseshoe` | Hang a horseshoe or iron ingot over a door. Compare with the control character. A horseshoe over your door keeps the next raid's first blow from your house. |
| Evil Eye | `evil_eye` | Hold a townsperson’s gaze. Compare with the control character. Stare at a townsperson and they drop what they carry. |
| Third Time Lucky | `third_time_lucky` | Lose two wagers with high rolls and win one with a low roll. Check the next wager, ties, lock pins and streak separation. |
| Beginner's Luck | `beginner_s_luck` | Compare both characters under the same conditions. The first time you try any craft, it comes out well. |
| Fool's Luck | `fool_s_luck` | Compare both characters under the same conditions. A fall that would kill you lands you in water, hay or a bush if any is near. |
| Drunkard's Luck | `drunkard_s_luck` | Compare both characters under the same conditions. Drunk, you never fall off an edge. Drink ale, mead or wine. |
| Sailor's Luck | `sailor_s_luck` | Compare both characters under the same conditions. A storm at sea never sinks the boat you are in. |
| Gambler's Eye | `gambler_s_eye` | Compare two nearby unlocked chests. Compare with the control character. You see which of two closed chests holds more. |
| Charmed Hat | `charmed_hat` | Compare both characters under the same conditions. A hat blown or knocked off your head comes back to you. |
| Holey Pockets | `holey_pockets` | Die with an odd balance, then open two chests. Reconcile drops, balance and recovered coins. |
| Key Bender | `key_bender` | Bend a spare key for one town lock. Compare with the control character. A key that fits no lock you carry can be bent to fit one, once. |
| Skeleton Hand | `skeleton_hand` | Reach through bars to take a loose item. Compare with the control character. Your hand slips through bars and gratings to reach what lies beyond. |
| Double Jointed | `double_jointed` | Slip restraints or dismount. Compare with the control character. Ropes, cuffs and stocks cannot hold you. |
| Small Frame | `small_frame` | Walk crouched through a one-block opening. Release crouch inside and check dimensions again outside. |
| Contortionist | `contortionist` | Enter a closed barrel and chest. Check seat position and concealment from another client. Open, move, hit, lock and relog. Check inventory and exit. |
| Limp | `limp` | Feign a limp until you run. Compare with the control character. You can feign a limp that makes guards and raiders take you for no threat. |
| Scent of Home | `scent_of_home` | Compare both characters under the same conditions. Your own animals know you in any disguise, and never give you away. |
| Blank Face | `blank_face` | Compare both characters under the same conditions. No one can tell from your face whether you lie. |
| Crocodile Tears | `crocodile_tears` | Weep in front of a townsperson. Compare with the control character. You can weep at will, and townsfolk soften. |
| Belly Laugh | `belly_laugh` | Laugh with the crowd. Compare with the control character. Your laugh carries: townsfolk near you cheer up. |
| Stone Face | `stone_face` | Compare both characters under the same conditions. Jesters, pranks and startling noises never make you flinch or drop what you hold. |
| Brave Whistle | `brave_whistle` | Whistle in the dark. Compare with the control character. Whistling in the dark keeps your nerve: darkness alone never frightens you. |
| Ghost Sight | `ghost_sight` | Visit a death site with a second player after a restart. Check who sees the spirit, its gaze and expiry. |
| Grave Calm | `grave_calm` | Compare both characters under the same conditions. The dead in a graveyard do not rise while you walk quietly through. |
| Corpse Light | `corpse_light` | Compare both characters under the same conditions. A pale light hangs where someone died in the last day. |
| Bone Reader | `bone_reader` | Read bones at a death site. Compare with the control character. Old bones tell you what kind of creature they were and how it died. |
| Omen Bird | `omen_bird` | Watch a bird cross your path before the first raid wave, an incoming storm and an eclipse. |
| Tea Leaves | `tea_leaves` | Read the dregs, then check the next dawn for coming of age, a feast or a scheduled market visit. |
| Palm Reader | `palm_reader` | Read a townsperson’s palm. Compare with the control character. Read a townsperson's palm and learn their trade and their trouble. |
| Star Born | `star_born` | Compare the birth star from two longitudes at night. Check cloud cover, horizon and the route home. |
| Comet Chaser | `comet_chaser` | Watch open sky and shelter in daylight on a Starfall date. Check for streaks without extra daytime loot. |
| Eclipse Eye | `eclipse_eye` | Compare both players looking at overlapping discs above the horizon and at a separated moon. Check sky darkening, glare and revealed enemies. |
| Rainbow's End | `rainbow_s_end` | Watch a shower clear with a low sun behind you. Follow a band to terrain. Repeat at noon. |
| Dew Reader | `dew_reader` | Read dawn tracks in the grass. Compare with the control character. Dew on the grass tells you who walked there before dawn. |
| Frost Writer | `frost_writer` | Write on cold glass. Have another player read it while you are logged out. Warm or break the glass. |
| Sun Catcher | `sun_catcher` | Reflect sunlight with glass or a blade. Compare with the control character. A glass or a blade in your hand can throw a spot of sunlight where you look. |
| Shadow Clock | `shadow_clock` | Read your shadow in sunlight. Compare with the control character. Your own shadow tells you the hour. |
| Shadow Puppet | `shadow_puppet` | Cast a beast’s shadow on a wall. Name it on paper. Compare with the control character. Your shadow on a wall can be made to look like any beast. |
| Long Shadow | `long_shadow` | Compare both characters under the same conditions. At dawn and dusk your shadow reaches twice as far, and foes mistake where you stand. |
| No Shadow | `no_shadow` | Compare both characters under the same conditions. You cast no shadow, and sundials and light-wary things do not mark you. |
| Lantern Jaw | `lantern_jaw` | Put away one of two lanterns, save, return and take it back. Count both items and check old lights disappear. |
| Candle Saver | `candle_saver` | Compare both characters under the same conditions. A candle or a torch you carry burns only while you look where you are going. |
| Firefly | `firefly` | Follow moving lights at night. Check that lights clear after sunrise, logout and chunk reload. |
| Glow Hands | `glow_hands` | Rub glow berries, ink or lichen onto your hands. Compare with the control character. Glow lichen, glow berries and glow ink stay on your hands and light what you touch. |
| Ember Keeper | `ember_keeper` | Take a live coal from a fire with a bare hand. Compare with the control character. You can carry a live coal in your bare hand. |
| Fire Reader | `fire_reader` | Compare offering an item with burning it in a fire. Ask another player to read the ashes after a restart. |
| Smoke Shaper | `smoke_shaper` | Send a smoke ring from a fire. Crouch for puffs. Compare with the control character. You can send smoke from your fire up in rings or puffs as a signal. |
| Ash Walker | `ash_walker` | Walk from snow onto stone. Use another character to read both stretches. |
| Soot Face | `soot_face` | Blacken your face with charcoal. Compare with the control character. Blackened with soot, your face cannot be told at night. |
| Kindling Eye | `kindling_eye` | Inspect wood for moisture. Compare with the control character. You see which wood is dry enough to burn. |
| Flue | `flue` | Compare both characters under the same conditions. A fire you light indoors never smokes the room. |
| Hot Stone | `hot_stone` | Compare both characters under the same conditions. A stone warmed in your fire keeps you warm in bed all night. |
| Ice Fisher | `ice_fisher` | Open ice with a tool, then stay beside the hole. Compare with the control character. You can cut a hole in ice with any tool and it stays open while you sit by it. |
| Icicle | `icicle` | Snap a dagger from hanging ice. Compare with the control character. You can snap off an icicle and use it once as a dagger. |
| Snow Cave | `snow_cave` | Compare both characters under the same conditions. A hole dug in a snow bank is as warm as a house. |
| Cold Hands | `cold_hands` | Compare both characters under the same conditions. What you hold never melts. |
| Warm Hands | `warm_hands` | Thaw the edge of ice, a frozen pipe or a lock. Compare with the control character. Your hands thaw a frozen lock, pipe or pond edge. |
| Rain Catcher | `rain_catcher` | Catch rain in your hands. Compare with the control character. Your hat or your cupped hands fill with rain enough to drink. |
| Puddle Reader | `puddle_reader` | Look down into a puddle. Compare with the control character. A puddle shows you what stands behind you. |
| Mud Reader | `mud_reader` | Read mud at two sites after local rain, then reload. A site with no observation should give no invented date. |
| Wind Reader | `wind_reader` | Feel the wind. Compare with the control character. You know which way the wind blows without wetting a finger. |
| Kite Flyer | `kite_flyer` | Fly wool with an off-hand string in a breeze. Compare with the control character. Cloth on a string flies for you in any breeze, and marks you to friends. |
| Leaf Boat | `leaf_boat` | Launch a leaf on water. Compare with the control character. A leaf you set on water floats where the current goes, and shows you the way downstream. |
| Stream Leaper | `stream_leaper` | Step across a narrow stream. Compare with the control character. You cross a narrow stream on stepping stones that are not there for others. |
| River Reader | `river_reader` | Look for shallow water. Compare with the control character. You see where a river is shallow enough to ford. |
| Well Wisher | `well_wisher` | Drop a copper into a town well. Compare with the control character. A coin dropped in a well buys you one small favour from the town that drinks from it. |
| Rope Swing | `rope_swing` | Swing from a hanging rope or vine. Compare with the control character. Any hanging vine or rope will bear your swing. |
| Vine Sense | `vine_sense` | Test a vine’s support. Compare with the control character. You know which vines will hold you. |
| Burr Proof | `burr_proof` | Compare both characters under the same conditions. Burrs, seeds and stickers never cling to you. |
| Nettle Hand | `nettle_hand` | Pick nettles with a bare hand. Compare with the control character. Nettles never sting you, and you may pick them bare-handed. |
| Thorn Reader | `thorn_reader` | Look for a gap in thorns. Compare with the control character. You see the gap in a bramble where a body can pass. |
| Moss Reader | `moss_reader` | Read north on a tree trunk. Compare with the control character. Moss on a trunk shows you north. |
| Ring Counter | `ring_counter` | Plant two saplings on different days, grow and cut them. Count after a year and a restart. Try placed logs and an old unrecorded stump. |
| Sap Taster | `sap_taster` | Taste a tree’s sap. Compare with the control character. You taste sap and know which trees will give syrup. |
| Acorn Pocket | `acorn_pocket` | Keep a seed for a week, plant it, then plant a fresh seed. Compare growth and count. |
| Green Thumbprint | `green_thumbprint` | Compare both characters under the same conditions. A seedling you plant by hand always takes. |
| Seed Memory | `seed_memory` | Identify a seed. Compare with the control character. You know a plant from its seed. |
| Root Finder | `root_finder` | Look for roots in the soil. Compare with the control character. You see where roots and tubers lie under the soil. |
| Mushroom Ring | `mushroom_ring` | Compare both characters under the same conditions. You find a mushroom ring wherever you sleep in a wood. |
| Berry Stain | `berry_stain` | Stain your fingers with berries. Compare with the control character. Berry juice on your hands shows only to you, and marks what you touch. |
| Pollen Proof | `pollen_proof` | Compare both characters under the same conditions. Flowers, spores and blossom never make you sneeze. |
| Web Reader | `web_reader` | Inspect a web. Compare with the control character. A spider's web tells you what passed through it. |
| Worm Charmer | `worm_charmer` | Stamp the soil for bait. Compare with the control character. Stamp the ground and worms come up for bait. |
| Cricket Count | `cricket_count` | Count crickets on a clear night. Compare with the control character. You count the crickets and know how warm the night is. |
| Bird Clock | `bird_clock` | Listen to birdsong. Compare with the control character. You know the hour from which birds sing. |
| Feather Reader | `feather_reader` | Read a feather. Compare with the control character. You know a bird from one feather. |
| Track Reader | `track_reader` | Inspect the ground. Compare with the control character. You know an animal from one print. |
| Scat Reader | `scat_reader` | Feed an animal, let it walk and wait for droppings. Compare time since feeding to the age of its latest print. |
| Trail Blaze | `trail_blaze` | Cut a blaze. Compare the view for a party member and a bystander at the same distance. |
| Path Memory | `path_memory` | Compare both characters under the same conditions. A path you have walked twice you can walk in the dark. |
| Map Folder | `map_folder` | Compare both characters under the same conditions. A map in your hands never tears, blows away or gets wet. |
| Thumb Map | `thumb_map` | Draw today's trail on paper. Compare with the control character. You can draw a rough map of where you walked today on any flat surface. |
| Landmark | `landmark` | Name a landmark with paper. Recall with an empty hand. Compare with the control character. You never forget a hill, a tower or a tree you have used to find your way. |
| Homing | `homing` | Follow your trail back. Compare with the control character. Blindfolded or turned about, you still know the way you came. |
| Shortcut Nose | `shortcut_nose` | Look along a passage to check your trail. Compare with the control character. You sense when a path through a building or a cave leads back to where you were. |
| Dead End Sense | `dead_end_sense` | Look down a tunnel. Compare with the control character. You know a tunnel is blind before you reach its end. |
| Bridge Sense | `bridge_sense` | Inspect a bridge or branch. Compare with the control character. You know whether a bridge, a plank or a branch will bear you. |
| Ford Finder | `ford_finder` | Watch an animal beside water. Compare with the control character. Animals show you where to cross. |
| Pass Finder | `pass_finder` | Survey the hills ahead. Compare with the control character. From a height, you see the lowest way over the hills ahead. |
| Camp Nose | `camp_nose` | Sniff for a sheltered camp. Compare with the control character. You know a good camp site: dry, sheltered and out of sight. |
| Tent Peg | `tent_peg` | Peg down a shelter with a stick. Compare with the control character. A tent or shelter you pitch never blows down. |
| Dry Bed | `dry_bed` | Enter bed while soaked. Compare wetness through the night and on waking. |
| Pillow Stone | `pillow_stone` | Rest on stone after sunset. Compare with the control character. Any stone will do you for a pillow. |
| Fire Circle | `fire_circle` | Try fire spread beside wood before and after laying a ring. Break the fire and rebuild without stones. |
| Watch Fire | `watch_fire` | Tend a fire at night. Compare with the control character. A fire you tend through the night keeps wild animals at its edge. |
| Story Teller | `story_teller` | Tell a story beside the fire at night. Compare with the control character. A story told at your fire keeps those who hear it from tiring that night. |
| Night Watch | `night_watch` | Take the night watch. Compare with the control character. You can keep watch all night once a week and not feel it. |
| Dawn Chorus | `dawn_chorus` | Compare both characters under the same conditions. Birds wake you just before anything hostile reaches your camp at dawn. |
| Pack Mule | `pack_mule` | Try lifting a wounded party member standing, then crouched. Test sprint and dismount. |
| Fireman's Lift | `fireman_s_lift` | Lift a crouching companion at low health. Compare with the control character. You can lift someone who is down and run with them. |
| Strong Swimmer | `strong_swimmer` | Tow a crouching companion through water. Compare with the control character. You can tow someone through water. |
| Human Ladder | `human_ladder` | Let a crouching friend stand on your shoulders. Compare with the control character. A friend may climb on your shoulders to reach a ledge. |
| Safe Hands | `safe_hands` | Drop a party member within reach and outside it. Compare fall damage with a bystander in the same place. |
| Shield Friend | `shield_friend` | Compare both characters under the same conditions. A friend who stands behind you is not seen by what you face. |
| Back to Back | `back_to_back` | Compare both characters under the same conditions. With a friend at your back, nothing takes either of you from behind. |
| Trusted Hand | `trusted_hand` | Offer once and try to take an item. Reciprocate, transfer one, revoke and try again. Reconcile both packs. |
| Common Purse | `common_purse` | Offer once, then reciprocate. Pay across two purses and check both balances. Repeat after revocation, with too little and beyond 16 blocks. |
| Blood Oath | `blood_oath` | Swear together. Take a hit in another dimension and verify only the partner receives the warning. |
| Twin Speech | `twin_speech` | Link two party members and send a sign near a third. Verify who sees the message. |
| Message Stick | `message_stick` | Pass the same notched stick to a bystander and its addressee. Compare what each learns. |
| Parting Gift | `parting_gift` | Compare both characters under the same conditions. When you leave a town, someone gives you bread for the road. |
| Homecoming | `homecoming` | Compare both characters under the same conditions. When you come home after a week away, the fire is lit. |
| Old Soldier | `old_soldier` | Compare both characters under the same conditions. Guards and soldiers nod you through as one of their own. |
| Scar Teller | `scar_teller` | Compare both characters under the same conditions. Your scars tell their own stories: townsfolk who see them do not doubt your tales. |
| Veteran's Calm | `veteran_s_calm` | Compare both characters under the same conditions. Horns, drums and war cries never unsettle you. |
| Field Dresser | `field_dresser` | Dress a wound, then repeat on a healthy companion. Compare the cloth cost and remaining injuries. |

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
| Storm nerves | `storm_nerves` | Compare recovery under a roof, outside during thunder and in ordinary rain. |
| Thin air | `thin_air` | Compare stamina recovery at heights 128 and 129. |
| Bedroll Oath | `bedroll_oath` | Travelling after dark without a bed costs a roll of stamina. Repeat outside the trigger after 8s. |
| Dry Kit | `dry_kit` | Sprinting without a water bucket or bottle slows you for 4s. Repeat outside the trigger after 8s. |
| Night Study | `night_study` | Open an unread foreign passage. Study unfamiliar scripts at night or carry a clock to pace sessions. Retry and verify one lesson, then reopen for no extra credit. |
| Bowl Ritual | `bowl_ritual` | Eating without a spare bowl causes 5s of weakness. Repeat outside the trigger after 8s. |
| No Lifeline | `no_lifeline` | Climbing without string or a lead costs a roll of stamina. Repeat outside the trigger after 8s. |
| Written Reminders | `written_reminders` | Open an unread foreign passage. Keep paper for notes when studying unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Loose Threads | `loose_threads` | Striking with an occupied off hand unless you carry shears causes 5s of weakness. Repeat outside the trigger after 8s. |
| Needle Drift | `needle_drift` | Night travel under open sky without a compass makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Low Contrast | `low_contrast` | Open an unread foreign passage. Hold a light or sit by a fire or furnace to study unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Reading Guide | `reading_guide` | Open an unread foreign passage. Carry a feather to track lines while studying unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Cold Tinder | `cold_tinder` | Travelling in rain without flint or a fire striker causes 5s of weakness. Repeat outside the trigger after 8s. |
| Last Cup | `last_cup` | Drinking outside shelter slows you for 4s. Repeat outside the trigger after 8s. |
| Shield Habit | `shield_habit` | Taking damage without a shield in hand costs a roll of stamina. Repeat outside the trigger after 8s. |
| Sound Sensitivity | `sound_sensitivity` | Jumping in a helmet costs a roll of stamina. Repeat outside the trigger after 8s. |
| Tight Laces | `tight_laces` | Sprinting in chest armour costs a roll of stamina. Repeat outside the trigger after 8s. |
| Locked Knees | `locked_knees` | Jumping in leggings slows you for 4s. Repeat outside the trigger after 8s. |
| Barefoot Vow | `barefoot_vow` | Crossing grass in boots makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Free Hand | `free_hand` | Breaking blocks with your off hand full slows mining for 5s. Repeat outside the trigger after 8s. |
| Split Seams | `split_seams` | Jumping with 18 or more occupied slots costs a roll of stamina. Repeat outside the trigger after 8s. |
| Belt Check | `belt_check` | Attacking with 18 or more occupied slots resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Uncharted | `uncharted` | High travel above Y 100 without a map causes 5s of weakness. Repeat outside the trigger after 8s. |
| Lamplighter | `lamplighter` | Moving in dim light without a light in hand slows you for 4s. Repeat outside the trigger after 8s. |
| Glare Sensitivity | `glare_sensitivity` | Open an unread foreign passage. Study unfamiliar scripts in shade or after dark. Retry and verify one lesson, then reopen for no extra credit. |
| Wrist Strain | `wrist_strain` | Digging soil without a shovel costs a roll of stamina. Repeat outside the trigger after 8s. |
| Dull Bit | `dull_bit` | Cutting logs without an axe slows mining for 5s. Repeat outside the trigger after 8s. |
| Bank Fisher | `bank_fisher` | Moving in water or rain without a fishing rod causes 5s of weakness. Repeat outside the trigger after 8s. |
| Repair Pledge | `repair_pledge` | Attacking with a tool below half durability costs a roll of stamina. Repeat outside the trigger after 8s. |
| Distance Judgement | `distance_judgement` | Sprinting under open sky without a spyglass dims your vision for 6s. Repeat outside the trigger after 8s. |
| Briar Snag | `briar_snag` | Cutting leaves or plants without shears in hand slows you for 4s. Repeat outside the trigger after 8s. |
| Dusting Duty | `dusting_duty` | Mining stone without carrying a brush makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Bailer’s Oath | `bailers_oath` | Wet travel without an empty bucket costs a roll of stamina. Repeat outside the trigger after 8s. |
| Lock Anxiety | `lock_anxiety` | Placing storage without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Rattling Shafts | `rattling_shafts` | Sprinting with arrows in your pack rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Live Ember | `live_ember` | Attacking with a light in hand makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Emergency Ration | `emergency_ration` | Sprinting without bread in reserve causes 5s of weakness. Repeat outside the trigger after 8s. |
| Grave Offering | `grave_offering` | Killing without carrying a flower dims your vision for 6s. Repeat outside the trigger after 8s. |
| Leaky Eaves | `leaky_eaves` | Walking bareheaded in rain slows mining for 5s. Repeat outside the trigger after 8s. |
| Chimney Draft | `chimney_draft` | Setting a fire or furnace under cover dims your vision for 6s. Repeat outside the trigger after 8s. |
| Shut In | `shut_in` | Day travel under cover without glass nearby causes 5s of weakness. Repeat outside the trigger after 8s. |
| Narrow Exit | `narrow_exit` | Passing a door without crouching slows you for 4s. Repeat outside the trigger after 8s. |
| House Proud | `house_proud` | Building outdoors at night rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Tent Pegs | `tent_pegs` | Waking without a roof slows mining for 5s. Repeat outside the trigger after 8s. |
| Moon Through Branches | `moon_through_branches` | Night travel near leaves dims your vision for 6s. Repeat outside the trigger after 8s. |
| Moth to Flame | `moth_to_flame` | Travelling at night in bright light makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Duck Your Head | `duck_your_head` | Walking under a two-block ceiling without crouching costs a roll of stamina. Repeat outside the trigger after 8s. |
| Caged In | `caged_in` | Moving near iron bars or chains causes 5s of weakness. Repeat outside the trigger after 8s. |
| Fence Shy | `fence_shy` | Jumping beside a fence slows you for 4s. Repeat outside the trigger after 8s. |
| Glass Jaw | `glass_jaw` | Fighting near glass costs a roll of stamina. Repeat outside the trigger after 8s. |
| Frostbite | `frostbite` | Travelling bareheaded in freezing biomes causes 5s of weakness. Repeat outside the trigger after 8s. |
| Snow Glare | `snow_glare` | Breaking snow or ice dims your vision for 6s. Repeat outside the trigger after 8s. |
| High Noon | `high_noon` | Walking outdoors at noon in a helmet costs a roll of stamina. Repeat outside the trigger after 8s. |
| Kiln Fever | `kiln_fever` | Moving near fire or a furnace without crouching causes 5s of weakness. Repeat outside the trigger after 8s. |
| Frozen Hinges | `frozen_hinges` | Attacking with both hands occupied in freezing country resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Dew Chills | `dew_chills` | Wet travel at dawn slows mining for 5s. Repeat outside the trigger after 8s. |
| Storm Magnet | `storm_magnet` | Walking outside during thunder makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Inside Out | `inside_out` | Attacking with a shield in the rain costs a roll of stamina. Repeat outside the trigger after 8s. |
| Rain Debt | `rain_debt` | Building in rain slows mining for 5s. Repeat outside the trigger after 8s. |
| Soaked Sleeves | `soaked_sleeves` | Working in water or rain in chest armour causes 5s of weakness. Repeat outside the trigger after 8s. |
| Gale Snaps | `gale_snaps` | Felling trees in rain rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Wind Shear | `wind_shear` | Jumping above Y 100 lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Crow at Dawn | `crow_at_dawn` | Moving at dawn without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Fading Light | `fading_light` | Working at dusk slows mining for 5s. Repeat outside the trigger after 8s. |
| Moon Debt | `moon_debt` | Attacking outdoors after dark causes 5s of weakness. Repeat outside the trigger after 8s. |
| Starless | `starless` | Walking under cover at night without a light in hand dims your vision for 6s. Repeat outside the trigger after 8s. |
| Sun Worship | `sun_worship` | Fighting under cover by day makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Witching Hour | `witching_hour` | Walking around midnight costs a roll of stamina. Repeat outside the trigger after 8s. |
| Spore Cough | `spore_cough` | Digging soil below Y 48 rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Falling Roof | `falling_roof` | Mining overhead without crouching slows you for 4s. Repeat outside the trigger after 8s. |
| False Day | `false_day` | Brightly lit travel below Y 48 slows mining for 5s. Repeat outside the trigger after 8s. |
| Tomb Silence | `tomb_silence` | Killing below Y 48 rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Pale Roots | `pale_roots` | Eating below Y 48 dims your vision for 6s. Repeat outside the trigger after 8s. |
| Magma Dread | `magma_dread` | Moving near lava or magma costs a roll of stamina. Repeat outside the trigger after 8s. |
| Loose Boards | `loose_boards` | Crossing planks without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Knee Pain | `knee_pain` | Running on stairs slows you for 4s. Repeat outside the trigger after 8s. |
| Rung Count | `rung_count` | Climbing with your off hand full slows mining for 5s. Repeat outside the trigger after 8s. |
| Scaffold Sway | `scaffold_sway` | Climbing scaffolding without crouching dims your vision for 6s. Repeat outside the trigger after 8s. |
| Snared Ankles | `snared_ankles` | Moving through vines costs a roll of stamina. Repeat outside the trigger after 8s. |
| Balancing Act | `balancing_act` | Jumping off a slab lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Ice Balance | `ice_balance` | Crossing ice without crouching lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Clay Feet | `clay_feet` | Walking over mud or clay slows you for 4s. Repeat outside the trigger after 8s. |
| Sand in Boots | `sand_in_boots` | Crossing sand in boots costs a roll of stamina. Repeat outside the trigger after 8s. |
| Lost in White | `lost_in_white` | Crossing snow without a compass dims your vision for 6s. Repeat outside the trigger after 8s. |
| Spring Shock | `spring_shock` | Jumping off beds, slime or hay causes 5s of weakness. Repeat outside the trigger after 8s. |
| Desert Thorns | `desert_thorns` | Walking barefoot on sand slows you for 4s. Repeat outside the trigger after 8s. |
| Rail Sickness | `rail_sickness` | Moving by minecart causes 5s of weakness. Repeat outside the trigger after 8s. |
| Seasick | `seasick` | Sailing without string or a lead costs a roll of stamina. Repeat outside the trigger after 8s. |
| Saddle Sores | `saddle_sores` | Travelling mounted in leggings slows you for 4s. Repeat outside the trigger after 8s. |
| Rabbit Heart | `rabbit_heart` | Jumping within six seconds of taking damage makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Heavy Landing | `heavy_landing` | Taking fall damage costs a roll of stamina. Repeat outside the trigger after 8s. |
| Grounded | `grounded` | Gliding with wings makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Rock Slide | `rock_slide` | Sprinting over gravel lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Timber Echo | `timber_echo` | Jumping from a log rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Slick Moss | `slick_moss` | Crossing moss or mossy stone lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Canopy Rustle | `canopy_rustle` | Crossing the canopy on leaves makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Gossamer | `gossamer` | Walking near cobwebs or leaves without crouching slows mining for 5s. Repeat outside the trigger after 8s. |
| Hedge Maze | `hedge_maze` | Sprinting near leaves slows you for 4s. Repeat outside the trigger after 8s. |
| Last Breath | `last_breath` | Diving with an empty off hand causes 5s of weakness. Repeat outside the trigger after 8s. |
| Tangled Kelp | `tangled_kelp` | Swimming underwater in boots slows mining for 5s. Repeat outside the trigger after 8s. |
| River Chill | `river_chill` | Moving through water at night slows you for 4s. Repeat outside the trigger after 8s. |
| Unsteady Ford | `unsteady_ford` | Jumping near water costs a roll of stamina. Repeat outside the trigger after 8s. |
| Pond Skater | `pond_skater` | Running beside water makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Shore Leave | `shore_leave` | Walking on sand beside water causes 5s of weakness. Repeat outside the trigger after 8s. |
| Live Rails | `live_rails` | Walking on rails rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Cobble Ache | `cobble_ache` | Crossing cobblestone with 18 or more occupied slots costs a roll of stamina. Repeat outside the trigger after 8s. |
| Muddy Prints | `muddy_prints` | Crossing tilled soil makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Hard Edges | `hard_edges` | Walking on brickwork slows you for 4s. Repeat outside the trigger after 8s. |
| Off Course | `off_course` | Jumping while carrying a compass dims your vision for 6s. Repeat outside the trigger after 8s. |
| Sign Reader | `sign_reader` | Walking on dirt paths without crouching causes 5s of weakness. Repeat outside the trigger after 8s. |
| Bent Edge | `bent_edge` | Landing a sword blow with an empty off hand resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Overcommit | `overcommit` | Landing an axe blow without crouching slows you for 4s. Repeat outside the trigger after 8s. |
| Dead Weight | `dead_weight` | Dealing at least three hearts in one blow costs a roll of stamina. Repeat outside the trigger after 8s. |
| Inside Reach | `inside_reach` | Hitting from less than two blocks away causes 5s of weakness. Repeat outside the trigger after 8s. |
| Hammer Echo | `hammer_echo` | Using a pick or shovel as a weapon rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Split Knuckles | `split_knuckles` | Punching barehanded costs a roll of stamina. Repeat outside the trigger after 8s. |
| Duelist’s Code | `duelists_code` | Hitting a foe left below half health without a sword drawn makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Crossed Guard | `crossed_guard` | Attacking with a full off hand and no shield in hand resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Tunnel Vision | `tunnel_vision` | Fighting in a helmet dims your vision for 6s. Repeat outside the trigger after 8s. |
| Blood Rush | `blood_rush` | Landing two hits within two seconds costs a roll of stamina. Repeat outside the trigger after 8s. |
| Sweaty Grip | `sweaty_grip` | Striking while wet resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Beast Blood | `beast_blood` | Hitting an animal rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Bad Draw | `bad_draw` | Shooting a target without crouching at impact makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Slow Reload | `slow_reload` | Scoring a ranged hit with your off hand full resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Long Shot | `long_shot` | Hitting a foe more than ten blocks away dims your vision for 6s. Repeat outside the trigger after 8s. |
| Harpoon Cramp | `harpoon_cramp` | Scoring a ranged hit while wet costs a roll of stamina. Repeat outside the trigger after 8s. |
| Cold Snap | `cold_snap` | Scoring a ranged hit in a freezing biome slows you for 4s. Repeat outside the trigger after 8s. |
| Backdraft | `backdraft` | Striking a burning foe limits your sight for 2s. Repeat outside the trigger after 8s. |
| Pack Panic | `pack_panic` | Striking within six blocks of multiple monsters causes 5s of weakness. Repeat outside the trigger after 8s. |
| Short Fuse | `short_fuse` | Hitting a creeper slows you for 4s. Repeat outside the trigger after 8s. |
| Grave Dread | `grave_dread` | Fighting undead without a light in hand dims your vision for 6s. Repeat outside the trigger after 8s. |
| Silk Shock | `silk_shock` | Hitting spiders costs a roll of stamina. Repeat outside the trigger after 8s. |
| Night Cry | `night_cry` | Attacking in dim light rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Deep Fear | `deep_fear` | Attacking in water slows you for 4s. Repeat outside the trigger after 8s. |
| Mercy Stroke | `mercy_stroke` | Killing below half health causes 5s of weakness. Repeat outside the trigger after 8s. |
| No Quarter | `no_quarter` | Killing without crouching makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Whirlwind | `whirlwind` | Landing a sprinting attack lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Kneeling Strain | `kneeling_strain` | Fighting from a crouch slows you for 4s. Repeat outside the trigger after 8s. |
| Victory Cry | `victory_cry` | Killing at night rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Knight’s Oath | `knights_oath` | Fighting without chest armour costs a roll of stamina. Repeat outside the trigger after 8s. |
| Target Fixation | `target_fixation` | Shooting a foe within five blocks causes 5s of weakness. Repeat outside the trigger after 8s. |
| Blood Mist | `blood_mist` | Killing within five blocks dims your vision for 6s. Repeat outside the trigger after 8s. |
| Hot Temper | `hot_temper` | Retaliating within six seconds of taking damage resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Lone Spear | `lone_spear` | Fighting without a shield or another player within eight blocks slows you for 4s. Repeat outside the trigger after 8s. |
| Hesitation | `hesitation` | Opening a fight or pausing over two seconds between hits slows mining for 5s. Repeat outside the trigger after 8s. |
| Iron Echo | `iron_echo` | Attacking in four pieces of armour rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Deep Barb | `deep_barb` | Taking a projectile hit in chest armour slows you for 4s. Repeat outside the trigger after 8s. |
| Snagged Guard | `snagged_guard` | Taking damage while holding a shield lowers your shield for 4s. Repeat outside the trigger after 8s. |
| Crown of Thorns | `crown_of_thorns` | Taking damage in a helmet causes 5s of weakness. Repeat outside the trigger after 8s. |
| Open Palm | `open_palm` | Taking damage with an empty main hand costs a roll of stamina. Repeat outside the trigger after 8s. |
| Cold Sweat | `cold_sweat` | Taking damage while wet slows you for 4s. Repeat outside the trigger after 8s. |
| Stinging Cuts | `stinging_cuts` | Taking less than three hearts in one hit resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Rubble Shock | `rubble_shock` | Taking explosion damage limits your sight for 2s. Repeat outside the trigger after 8s. |
| Flash Fire | `flash_fire` | Taking fire damage rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Bitter Medicine | `bitter_medicine` | Taking magic, poison or wither damage costs a roll of stamina. Repeat outside the trigger after 8s. |
| Crushing Blow | `crushing_blow` | Taking at least three hearts in one hit slows mining for 5s. Repeat outside the trigger after 8s. |
| Tender Ribs | `tender_ribs` | Taking damage without chest armour causes 5s of weakness. Repeat outside the trigger after 8s. |
| Drop Fright | `drop_fright` | Taking fall damage without crouching dims your vision for 6s. Repeat outside the trigger after 8s. |
| Death Knell | `death_knell` | Surviving damage below half health rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Chattering Teeth | `chattering_teeth` | Taking damage in a freezing biome makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Guard Recovery | `guard_recovery` | Taking damage within two seconds of attacking with a shield in hand costs a roll of stamina. Repeat outside the trigger after 8s. |
| Unbound Wound | `unbound_wound` | Taking damage without carrying wool slows you for 4s. Repeat outside the trigger after 8s. |
| Arrow Panic | `arrow_panic` | Taking damage from skeletons costs a roll of stamina. Repeat outside the trigger after 8s. |
| Splintershock | `splintershock` | Taking a projectile hit bareheaded dims your vision for 6s. Repeat outside the trigger after 8s. |
| Cornered | `cornered` | Taking damage near multiple monsters makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Venom Dread | `venom_dread` | Taking a spider bite causes 5s of weakness. Repeat outside the trigger after 8s. |
| Bone Chill | `bone_chill` | Taking an undead hit without a sword drawn slows you for 4s. Repeat outside the trigger after 8s. |
| Grave Rot | `grave_rot` | Taking a zombie hit slows mining for 5s. Repeat outside the trigger after 8s. |
| Unblinking | `unblinking` | Taking damage in dim light without a light in hand limits your sight for 2s. Repeat outside the trigger after 8s. |
| Night Terrors | `night_terrors` | Taking damage outside at night costs a roll of stamina. Repeat outside the trigger after 8s. |
| Sink or Swim | `sink_or_swim` | Taking damage underwater dims your vision for 6s. Repeat outside the trigger after 8s. |
| Storm Shock | `storm_shock` | Taking damage in storms or rain with a shield in hand resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Ash Cough | `ash_cough` | Taking damage below Y 48 rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Salt Wound | `salt_wound` | Taking damage in the rain causes 5s of weakness. Repeat outside the trigger after 8s. |
| Frozen Heart | `frozen_heart` | Taking damage on snow or ice resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Flame Panic | `flame_panic` | Taking damage while alight causes 5s of weakness. Repeat outside the trigger after 8s. |
| Shield Balance | `shield_balance` | Taking a projectile hit without crouching with a shield in hand interrupts item use and costs a roll of stamina. Repeat outside the trigger after 8s. |
| Turned Ankle | `turned_ankle` | Taking damage barefoot slows you for 4s. Repeat outside the trigger after 8s. |
| Head Sensitivity | `head_sensitivity` | Taking damage bareheaded makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Dented Plate | `dented_plate` | Taking damage in four pieces of armour costs a roll of stamina. Repeat outside the trigger after 8s. |
| No Reserves | `no_reserves` | Taking damage without carrying food causes 5s of weakness. Repeat outside the trigger after 8s. |
| Broken Rhythm | `broken_rhythm` | Taking two hits within six seconds interrupts item use and costs a roll of stamina. Repeat outside the trigger after 8s. |
| Prospector’s Tax | `prospectors_tax` | Mining ore without a light in hand rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Quarry Thirst | `quarry_thirst` | Mining coal or stone without a water bucket or bottle causes 5s of weakness. Repeat outside the trigger after 8s. |
| Iron Shivers | `iron_shivers` | Mining iron or ore without crouching slows you for 4s. Repeat outside the trigger after 8s. |
| Gold Fever | `gold_fever` | Mining ore while carrying gold makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Copper Twitch | `copper_twitch` | Mining ore while wet costs a roll of stamina. Repeat outside the trigger after 8s. |
| Gem Daze | `gem_daze` | Mining ore below zero dims your vision for 6s. Repeat outside the trigger after 8s. |
| Red Dust | `red_dust` | Breaking wiring or powered blocks resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Vein Chaser | `vein_chaser` | Mining ore within two seconds of breaking another block slows mining for 5s. Repeat outside the trigger after 8s. |
| Stone Ring | `stone_ring` | Mining stone under cover without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Slate Splinters | `slate_splinters` | Breaking deepslate bareheaded causes 5s of weakness. Repeat outside the trigger after 8s. |
| Loose Scree | `loose_scree` | Digging gravel or sand overhead dims your vision for 6s. Repeat outside the trigger after 8s. |
| Clay Strain | `clay_strain` | Digging soil while wet slows you for 4s. Repeat outside the trigger after 8s. |
| Tree Pact | `tree_pact` | Logging without a spare sapling makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Resin Grip | `resin_grip` | Cutting logs with your off hand full resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Faller’s Fright | `fallers_fright` | Cutting logs overhead costs a roll of stamina. Repeat outside the trigger after 8s. |
| Nail Snag | `nail_snag` | Breaking planks without an axe slows you for 4s. Repeat outside the trigger after 8s. |
| Sawdust | `sawdust` | Cutting a log within two seconds of breaking a block dims your vision for 6s. Repeat outside the trigger after 8s. |
| Brittle Handle | `brittle_handle` | Breaking blocks with a tool below half durability slows mining for 5s. Repeat outside the trigger after 8s. |
| Harvest Tithe | `harvest_tithe` | Harvesting without seeds in reserve causes 5s of weakness. Repeat outside the trigger after 8s. |
| Root Bound | `root_bound` | Working crops or soil without a hoe costs a roll of stamina. Repeat outside the trigger after 8s. |
| Rot Fear | `rot_fear` | Harvesting crops at night rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Cane Cuts | `cane_cuts` | Clearing plants near water slows you for 4s. Repeat outside the trigger after 8s. |
| Pod Pollen | `pod_pollen` | Cutting plants or crops in rain dims your vision for 6s. Repeat outside the trigger after 8s. |
| Spore Fever | `spore_fever` | Clearing plants below Y 48 causes 5s of weakness. Repeat outside the trigger after 8s. |
| Wool Snags | `wool_snags` | Breaking wool or beds without shears drawn slows mining for 5s. Repeat outside the trigger after 8s. |
| Hay Fever | `hay_fever` | Clearing plants without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Garden Vow | `garden_vow` | Cutting plants without a spare flower makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Seeds of Doubt | `seeds_of_doubt` | Harvesting crops, melons or pumpkins without crouching slows you for 4s. Repeat outside the trigger after 8s. |
| Hollow Knock | `hollow_knock` | Cutting pumpkins, melons or logs at night rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Bruised Petals | `bruised_petals` | Clearing plants within two seconds of breaking a block costs a roll of stamina. Repeat outside the trigger after 8s. |
| Clanging Metal | `clanging_metal` | Dismantling metalwork or rails rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Flying Shards | `flying_shards` | Breaking glass or ice limits your sight for 2s. Repeat outside the trigger after 8s. |
| Library Curse | `library_curse` | Dismantling storage or bookshelves makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Soot Throat | `soot_throat` | Working near fire or a furnace causes 5s of weakness. Repeat outside the trigger after 8s. |
| Web Catch | `web_catch` | Cutting foliage or webs with a sword resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Sidetrack | `sidetrack` | Working near rails without crouching costs a roll of stamina. Repeat outside the trigger after 8s. |
| Shaky Mortar | `shaky_mortar` | Placing two blocks in two seconds without crouching slows mining for 5s. Repeat outside the trigger after 8s. |
| Hammer Thumb | `hammer_thumb` | Building with your off hand full without crouching costs a roll of stamina. Repeat outside the trigger after 8s. |
| Measure Twice | `measure_twice` | Building without a spare stick causes 5s of weakness. Repeat outside the trigger after 8s. |
| Crooked Line | `crooked_line` | Placing blocks overhead dims your vision for 6s. Repeat outside the trigger after 8s. |
| Unmarked Ground | `unmarked_ground` | Building without spare torches makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Stone Chips | `stone_chips` | Placing stone bareheaded slows you for 4s. Repeat outside the trigger after 8s. |
| Dry Mortar | `dry_mortar` | Placing stone without a water bucket or bottle slows mining for 5s. Repeat outside the trigger after 8s. |
| Brick Dust | `brick_dust` | Placing brickwork rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Crooked Wall | `crooked_wall` | Placing walls or fences without crouching slows you for 4s. Repeat outside the trigger after 8s. |
| Heavy Beams | `heavy_beams` | Placing logs costs a roll of stamina. Repeat outside the trigger after 8s. |
| Half Measures | `half_measures` | Placing slabs causes 5s of weakness. Repeat outside the trigger after 8s. |
| Soft Foundations | `soft_foundations` | Placing soil while wet makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Light Beacon | `light_beacon` | Setting down lights without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Light Lag | `light_lag` | Placing lights below Y 48 dims your vision for 6s. Repeat outside the trigger after 8s. |
| Ladder Wobble | `ladder_wobble` | Placing ladders, vines or scaffolding lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Hoarder’s Toll | `hoarders_toll` | Touching storage with at least 18 occupied slots costs a roll of stamina. Repeat outside the trigger after 8s. |
| Bad Dreams | `bad_dreams` | Placing wool or beds makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Bench Anxiety | `bench_anxiety` | Touching a workbench or furnace without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Tender Shoots | `tender_shoots` | Planting without a hoe in your pack slows you for 4s. Repeat outside the trigger after 8s. |
| Straw Dust | `straw_dust` | Placing plants or hay causes 5s of weakness. Repeat outside the trigger after 8s. |
| Leaking Banks | `leaking_banks` | Building near water slows mining for 5s. Repeat outside the trigger after 8s. |
| Hedge Cuts | `hedge_cuts` | Placing foliage without carrying shears costs a roll of stamina. Repeat outside the trigger after 8s. |
| Stair Strain | `stair_strain` | Building stairs slows you for 4s. Repeat outside the trigger after 8s. |
| Carver’s Mark | `carvers_mark` | Placing pumpkins, melons or logs at night makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Switch Jitters | `switch_jitters` | Touching levers, buttons or bells makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Tripwire Nerves | `tripwire_nerves` | Laying wiring or rails rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Live Current | `live_current` | Building on a powered spot costs a roll of stamina. Repeat outside the trigger after 8s. |
| Rail Fever | `rail_fever` | Building beside rails causes 5s of weakness. Repeat outside the trigger after 8s. |
| Dazzled | `dazzled` | Placing a light within two seconds of another block limits your sight for 2s. Repeat outside the trigger after 8s. |
| Creaky Hinges | `creaky_hinges` | Touching doors or gates without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Tower Sway | `tower_sway` | Building above Y 100 without crouching lifts you off the ground for 1¼s. Repeat outside the trigger after 8s. |
| Keystone | `keystone` | Building under a two-block ceiling costs a roll of stamina. Repeat outside the trigger after 8s. |
| Cellar Dust | `cellar_dust` | Building below Y 48 without a light in hand causes 5s of weakness. Repeat outside the trigger after 8s. |
| Bridge Shakes | `bridge_shakes` | Placing blocks below your feet without crouching slows you for 4s. Repeat outside the trigger after 8s. |
| Water Rot | `water_rot` | Placing planks while wet slows mining for 5s. Repeat outside the trigger after 8s. |
| Plan Reliance | `plan_reliance` | Building within two seconds of demolition without paper makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Orchard Oath | `orchard_oath` | Eating fruit or sweets makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Cold Supper | `cold_supper` | Eating away from fire or a furnace slows you for 4s. Repeat outside the trigger after 8s. |
| Meat Sweats | `meat_sweats` | Eating meat costs a roll of stamina. Repeat outside the trigger after 8s. |
| Fish Breath | `fish_breath` | Eating fish or meat rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Dry Crust | `dry_crust` | Eating without a water bucket or bottle causes 5s of weakness. Repeat outside the trigger after 8s. |
| Sugar Crash | `sugar_crash` | Eating sweets or fruit within 30 seconds of a meal slows mining for 5s. Repeat outside the trigger after 8s. |
| Berry Stains | `berry_stains` | Eating outside by day makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Mushroom Fear | `mushroom_fear` | Eating in dim light dims your vision for 6s. Repeat outside the trigger after 8s. |
| Raw Nerves | `raw_nerves` | Eating anything but cooked meat, cooked fish, baked potatoes or stew causes 5s of weakness. Repeat outside the trigger after 8s. |
| Breakfast Habit | `breakfast_habit` | Eating after dark costs a roll of stamina. Repeat outside the trigger after 8s. |
| Hot Bite | `hot_bite` | Eating cooked meat, cooked fish, baked potatoes or stew resets your swing and slows mining for 3s. Repeat outside the trigger after 8s. |
| Juice Spill | `juice_spill` | Eating while wet slows you for 4s. Repeat outside the trigger after 8s. |
| Sour Milk | `sour_milk` | Drinking without crouching causes 5s of weakness. Repeat outside the trigger after 8s. |
| Gulp | `gulp` | Drinking with your off hand occupied rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Tea Ceremony | `tea_ceremony` | Drinking away from fire or a furnace slows mining for 5s. Repeat outside the trigger after 8s. |
| Bitter Draught | `bitter_draught` | Drinking within six seconds of taking damage dims your vision for 6s. Repeat outside the trigger after 8s. |
| Potion Glow | `potion_glow` | Drinking at night makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Travel Cup | `travel_cup` | Drinking without a spare bowl costs a roll of stamina. Repeat outside the trigger after 8s. |
| Table Manners | `table_manners` | Eating without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Bread Trail | `bread_trail` | Eating under open sky makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Small Portions | `small_portions` | Eating twice within 30 seconds slows you for 4s. Repeat outside the trigger after 8s. |
| Family Supper | `family_supper` | Eating with no other player within eight blocks causes 5s of weakness. Repeat outside the trigger after 8s. |
| Heartburn | `heartburn` | Eating within six seconds of taking damage limits your sight for 2s. Repeat outside the trigger after 8s. |
| Salt Thirst | `salt_thirst` | Eating away from water costs a roll of stamina. Repeat outside the trigger after 8s. |
| Stone Pillow | `stone_pillow` | Waking without spare wool causes 5s of weakness. Repeat outside the trigger after 8s. |
| Fear of Dawn | `fear_of_dawn` | Waking in bright light dims your vision for 6s. Repeat outside the trigger after 8s. |
| Night Sweats | `night_sweats` | Waking in chest armour costs a roll of stamina. Repeat outside the trigger after 8s. |
| Crowded Bunks | `crowded_bunks` | Waking under a low ceiling or within eight blocks of another player makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Cold Sleeper | `cold_sleeper` | Waking away from fire or a furnace slows you for 4s. Repeat outside the trigger after 8s. |
| Early Alarm | `early_alarm` | Waking without a clock rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Smoke Dreams | `smoke_dreams` | Waking near fire or a furnace slows mining for 5s. Repeat outside the trigger after 8s. |
| Morning Fog | `morning_fog` | Attacking at dawn dims your vision for 6s. Repeat outside the trigger after 8s. |
| Cold Feet | `cold_feet` | Waking barefoot slows mining for 5s. Repeat outside the trigger after 8s. |
| Scalded | `scalded` | Drinking near fire or a furnace slows you for 4s. Repeat outside the trigger after 8s. |
| Interrupted Focus | `interrupted_focus` | Open an unread foreign passage. After taking damage, wait six seconds before studying unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| Picnic Habit | `picnic_habit` | Eating under cover slows mining for 5s. Repeat outside the trigger after 8s. |
| Cattle Nerves | `cattle_nerves` | Moving near livestock without wheat rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Sheepish | `sheepish` | Attacking livestock causes 5s of weakness. Repeat outside the trigger after 8s. |
| Pig Fright | `pig_fright` | Sprinting near livestock costs a roll of stamina. Repeat outside the trigger after 8s. |
| Henhouse | `henhouse` | Jumping near livestock rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Horn Shy | `horn_shy` | Taking damage from animals slows you for 4s. Repeat outside the trigger after 8s. |
| Hare’s Luck | `hares_luck` | Killing animals makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Dog Whistle | `dog_whistle` | Moving near a tameable animal without crouching rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Claw Reflex | `claw_reflex` | Hitting a tameable creature or a spider dims your vision for 6s. Repeat outside the trigger after 8s. |
| Loose Saddle | `loose_saddle` | Riding an animal barefoot costs a roll of stamina. Repeat outside the trigger after 8s. |
| Unruly Mount | `unruly_mount` | Attacking from a mount causes 5s of weakness. Repeat outside the trigger after 8s. |
| Hive Fright | `hive_fright` | Sprinting near flowers makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Angler’s Curse | `anglers_curse` | Travelling with a fishing rod in hand slows you for 4s. Repeat outside the trigger after 8s. |
| Pack Scent | `pack_scent` | Walking near a tameable animal at night makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Open Pen | `open_pen` | Touching gates or doors near livestock costs a roll of stamina. Repeat outside the trigger after 8s. |
| Straw Itch | `straw_itch` | Moving near hay or farmland causes 5s of weakness. Repeat outside the trigger after 8s. |
| Leash Burn | `leash_burn` | Running with string or a lead slows you for 4s. Repeat outside the trigger after 8s. |
| Seed Rattle | `seed_rattle` | Jumping with seeds in your pack rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Flighty | `flighty` | Jumping near animals makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Green Envy | `green_envy` | Travelling with gold or gems makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Heavy Purse | `heavy_purse` | Jumping with gold in your pack costs a roll of stamina. Repeat outside the trigger after 8s. |
| Contraband | `contraband` | Touching storage at night rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Haggler’s Nerves | `hagglers_nerves` | Moving near townsfolk without paper causes 5s of weakness. Repeat outside the trigger after 8s. |
| Dyslexia | `dyslexia` | Open an unread foreign passage. For unfamiliar scripts, reopen the same passage or carry a plain book as a reference. Retry and verify one lesson, then reopen for no extra credit. |
| Water Soluble Notes | `water_soluble_notes` | Open an unread foreign passage. Dry off and shelter from rain to study unfamiliar scripts. Retry and verify one lesson, then reopen for no extra credit. |
| String Burn | `string_burn` | Firing a bow without crouching costs a roll of stamina. Repeat outside the trigger after 8s. |
| Black Fletching | `black_fletching` | Firing a bow in dim light makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Bolt Clatter | `bolt_clatter` | Landing a ranged hit standing with an empty off hand rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Quiver Panic | `quiver_panic` | Landing a ranged hit with no arrows left slows you for 4s. Repeat outside the trigger after 8s. |
| Shield Heavy | `shield_heavy` | Sprinting with a shield in hand costs a roll of stamina. Repeat outside the trigger after 8s. |
| White Flag | `white_flag` | Taking damage without another player within eight blocks causes 5s of weakness. Repeat outside the trigger after 8s. |
| Night Crawler | `night_crawler` | Sneaking after dark slows you for 4s. Repeat outside the trigger after 8s. |
| Squeaking Leather | `squeaking_leather` | Sneaking in boots rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Watched | `watched` | Sneaking under open sky makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Bell Toll | `bell_toll` | Sprinting near townsfolk rings out and alerts idle monsters in sight within 16 blocks. Repeat outside the trigger after 8s. |
| Spark Trail | `spark_trail` | Sprinting with a light in hand makes you glow and doubles detection range for 6s. Repeat outside the trigger after 8s. |
| Black Omen | `black_omen` | Killing near a tameable animal causes 5s of weakness. Repeat outside the trigger after 8s. |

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
