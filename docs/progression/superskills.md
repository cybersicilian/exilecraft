# Superskills

Ian, 2 Dec 2026: "There should be 'superskills' that nest smaller skills together logically that also gain XP and have
perks. Things like Combat, Magic, Naturalist, Collector, Architect, Criminal, etc.", and "skills should logically be
grouped together as well underneath these superskills". So there are three layers: **superskill, group, skill**. Twelve
superskills hold all 149 skills, each skill under exactly one. Calls made with defaults are in
[DESIGN-CALLS.md § Superskills](DESIGN-CALLS.md#superskills-2026-12-02).

## The rules

| Rule | What it does | Where |
|---|---|---|
| A superskill is a skill | Level 1 to 99, unlocks, perks in the level-up draft; its levels feed the character level. No Legendary: nothing but its skills raises or resets it | `Skill.Area.SUPER`, a file in `exile/skills/` with `"groups"` |
| It is the average of its skills | Its XP is the average of theirs, each counted to 99's and no further, so it reaches 99 exactly when they all have (Ian, 2 Dec 2026). A Legendary skill counts as 99 | `SkillTree.xpOf`, `ExileXp.award` |
| It teaches | Up to +25% XP in every skill under it, at 99 | `<id>.learning`, read in `ExileXp.award` |
| It gives a head start | A skill you find under a superskill of level 20, 45, 70 or 99 starts at level 5, 10, 15 or 20 (the levels skipped never give character XP) | `SkillTree.headStart` |
| Seven perks each | One branch of three at 15, 40 and 90 (the capstone stays at 90), and four more at 5, 10, 25 and 65 once written (Ian, 2026-12-04, `tools/skills/ladder.py`). Each is a verb that reaches across the skills under it | `skills/superskill/` |
| Old saves | Every superskill is set to its skills' average on load, so one that had run ahead drops; perks taken stay | `SkillTree.seed` |
| Discovery first | A superskill shows once any skill under it is found; groups and skills you haven't found don't show | `LedgerView`, `SkillPages` |

The Ledger's Skills page replaces Settle, Make, Fight and Odd jobs: the superskills down the left, the chosen one's groups
and skills on the right, one search over all of them. The old areas stay inside (`isCombat`, the generators) and no player
sees them.

**A new skill** must be named in one superskill's `"groups"`; the server logs an error for one that isn't, and
`SuperskillsGameTest` fails. It lists under "Other skills" until it is. **A new superskill** is a file with `"area": "super"`,
`"groups"`, a `<id>.learning` bonus and its perks; its icons go in `tools/skills/icons/tables/supers.txt`.

## What nests where

| Superskill | Group | Skills |
|---|---|---|
| **Combat** | Weapons | Warrior, Archery, Gunnery, Throwing, Improvised Weapons, Snowball Fights |
|  | Defence | Sentinel, Dodging, Improvised Armour, Bravery |
|  | Warfare | Siegecraft, Watchkeeping, Bomb Squad, Bounty Hunting, Pest Control, Coaching, Commanding |
| **Magic** | Casting | Channeling, Warding, Summoning |
|  | Resonance | Arcana, Enchanting |
|  | Laboratory | Alchemy, Chemistry |
|  | Curses | Cursed, Vampire, Werewolf, Lich |
| **Naturalist** | Land | Farming, Foraging, Seed Spitting |
|  | Beasts | Husbandry, Hunting, Petting, Bird Feeding |
|  | Water | Fishing |
|  | Seasons | Storm Chasing, Allergies |
| **Wayfarer** | Roads | Exploration, Getting Lost, Navigation, Caravaneering, Spelunking |
|  | Footing | Agility, Swimming, Skating, Falling, Jumping, Sneaking, Sprinting |
|  | Passage | Riding, Helm, Gliding, Hitchhiking |
|  | Perils | Trapfinding, Getting Ambushed |
| **Survivor** | Camp | Bushcraft, Firemaking |
|  | Endurance | Resilience, Last Legs, Running Away, Fasting, Clumsiness, Self Awareness |
|  | Affinities | Emberskin, Shivering, Grounding, Antivenom, Corrosion, Rotproof, Spellshock, Deep Breaths, Afterglow, Under Pressure |
|  | Rest | Napping, Insomnia, Standing Still, Recovery |
|  | Stomach | Eating, Licking |
| **Artisan** | Forge | Smithing, Gunsmithing |
|  | Kitchen | Cooking, Fermentation, Preserving |
|  | Handicraft | Tailoring, Dyeing, Pottery, Gemcutting |
| **Architect** | Building | Construction, Masonry |
|  | Grounds | Gardening, Hydrology |
|  | Estate | Property, Tidying |
| **Industrialist** | Raw materials | Mining, Logging, Salvage |
|  | Machines | Engineering, Percussive Maintenance, Programming, Cybernetics |
|  | Works | Logistics, Waste Management |
| **Collector** | Finds | Rummaging, Looting, Digging |
|  | Keeping | Hoarding, Curating, Hats, Photography |
| **Scholar** | Letters | Reading, Linguistics, History |
|  | Study | Stargazing, Teaching, Precision |
| **Socialite** | Market | Trade, Bartering, Middle Management |
|  | Company | Hosting, Gossip, Carousing, Freeloading |
|  | Kindness | Gift Giving, Hugging, Undertaking |
|  | Stage | Performance, Musicianship, Pyrotechnics |
| **Criminal** | Theft | Pickpocketing, Burglary, Lockpicking, Grave Robbing, Rustling, Plundering |
|  | Violence | Highway Robbery, Arson, Vandalism, Intimidation |
|  | Deceit | Lying, Disguise, Forgery, Bribery |
|  | Racket | Fencing, Smuggling, Tax Evasion, Doing Time |

## The perks

Superskills hold seven perks too (Ian, 2026-12-04), on the perk ladder of 5, 10, 15, 25, 40, 65 and 90 (`tools/skills/ladder.py`, #2223). The three below sit at 15, 40 and 90; each superskill gets four more at 5, 10, 25 and 65, written into `tools/skills/ladder_perks.json` and listed under the table as they come. Until a superskill has its four, its three keep 15, 40 and 90.

| Superskill | 15 | 40 | 90 |
|---|---|---|---|
| **Combat** | **Change of Hands**: the first blow you land on a foe with a second kind of weapon staggers it | **Rout**: kill a foe you hit with two kinds of weapon and every hostile within 8 blocks loses you for 5 seconds, or until you strike | **Master at Arms**: a third kind of weapon on the same foe goes through its armour |
| **Magic** | **Backlash**: a spell that hurts you hurts its caster a quarter as much | **Unbind**: your spells strip one good effect from what they hit | **Steal Blessing**: the effect your spell strips becomes yours, for up to 30 seconds |
| **Naturalist** | **Soft Hooves**: an animal you ride or lead takes no harm from falls | **Mend Beast**: feed a hurt animal what it eats and it is whole again | **Rise Up**: when a foe hurts you, every wolf, bear, bee and other beast that fights within 16 blocks turns on it |
| **Wayfarer** | **Hit the Ground Running**: land from more than 4 blocks up and you are off at a run for 4 seconds | **Safe Passage**: while you ride, sail or glide, hostiles more than 16 blocks off take no notice of you | **Fellow Travellers**: Safe Passage covers everyone within 16 blocks of you, on foot or not |
| **Survivor** | **Camp Cure**: a meal eaten beside a lit campfire clears one harmful effect | **Too Stubborn**: under a quarter health, poison and wither can't take hold of you | **Left for Dead**: hurt under a quarter health while you sneak, and every hostile within 16 blocks loses you for 5 seconds, or until you strike, once a minute |
| **Artisan** | **Absorbed in the Work**: foes more than 4 blocks off take no notice of you while you have a station open | **In the Swing**: train Artisan skills five times without walking off and you have Haste for a minute | **Full Workshop**: In the Swing gives Haste to everyone within 8 blocks |
| **Architect** | **Builder's Reach**: reach 2 blocks farther with a block in your hand | **Taken Down Whole**: blocks you break in your own home come away whole, glass and all, ores aside | **Built to Last**: while you are within 64 blocks, no blast breaks your home |
| **Industrialist** | **Hard Hat**: falling blocks and moving machinery never hurt you | **Straight in the Bin**: stand on a container and what you break goes into it | **Controlled Blast**: blasts within 16 blocks of you never break machines or containers, or the goods lying about |
| **Collector** | **Eye for It**: a kind of thing you have never picked up glows when it falls within 16 blocks | **Clear the Shelves**: break a chest or barrel and what is in it comes to you first | **Handle with Care**: what you drop lies for an hour, and fire, lava and blasts can't touch it |
| **Scholar** | **Known Quantity**: sight a foe through a spyglass and its next blow at you misses, once per foe | **Weak Point**: your first blow on a foe you sighted goes through its armour | **Word of Warning**: what you learn through the spyglass serves everyone within 16 blocks of you |
| **Socialite** | **Catch!**: throw a thing to someone you are looking at within 16 blocks and they catch it | **Make Peace**: use an empty hand on an angry wolf, bear, golem or bee and it calms down | **Ceasefire**: Make Peace calms every one of its kind within 16 blocks |
| **Criminal** | **Soft Latch**: doors, gates and containers you open or shut make no vibration | **Cut and Run**: train a Criminal skill and you are off at a run for 6 seconds | **Nobody Saw a Thing**: train a Criminal skill while you sneak and every hostile within 16 blocks loses you for 5 seconds, or until you strike, once a minute |

The ladder's new four, highest-importance superskills first (the first four rows' verbs landed with #2233; Architect's, Naturalist's and the six below them are written but not in code yet, #2223):

| Superskill | 5 | 10 | 25 | 65 |
|---|---|---|---|---|
| **Artisan** | **Mend in Passing**: finish a piece at a station and the tool in your hand mends a little | **Off the Bench**: a townsperson who watches you finish a piece may offer to buy it on the spot | **Offcuts**: a piece you make leaves a scrap another Artisan skill can use: rind for the dye vat, slag for the potter's glaze | **Left to Set**: a piece you leave half-done at a station finishes itself while you're away |
| **Combat** | **Hot Swap**: switching weapons in a fight doesn't cost you your swing | **Shake It Off**: switch weapons and a stagger or daze on you ends at once | **Scrapper**: a fist, a tool or a thrown thing counts as a kind of weapon for Change of Hands, Rout and Master at Arms | **Reprisal**: block, dodge or parry a blow and your next blow with another kind of weapon can't be blocked or dodged |
| **Magic** | **Prickle**: your skin prickles when a spell is cast within 16 blocks, and you know which way | **Fine Print**: you see what a brew, scroll or enchantment does, and its catch, before you use it | **Shed**: sneak a moment on bare ground and one bad effect on you drains into it, once a minute | **Counterspell**: strike a caster while it readies a spell and the spell fizzles |
| **Industrialist** | **Grinding Gears**: you hear a machine within 32 blocks grind to a stop, and which way it is | **Lockout**: tag a machine and it stops for everyone but you until you take the tag off | **Spoil Heap**: stone and dirt you dig never fill your pack; they pile in a heap where you stand | **Tailings**: what you mine, fell or strip leaves a trace dust the Chemist's bench refines into its elements |
| **Architect** | **String Line**: crouch with a block in your hand and the row you are laying shows ahead of you as far as you can reach | **Free Hand**: standing on scaffolding, you can set a block in the open air where you look | **Swap Out**: use a block on one already set in your home and the two change places, the old one going to your pack | **Course by Course**: crouch and use a block on a finished row of the same block to lay the whole next row above it from your pack |
| **Naturalist** | **Open Hand**: hold out food it likes and a wild animal walks up and eats from your hand | **Weather Sign**: look at any animal and its manner tells you whether rain or storm comes within the hour | **Foster**: give an orphaned young to a grown animal of its kind and she raises it as her own | **Messenger Bird**: send a bird you have tamed to anyone in your group with one item tied to its leg |
| **Socialite** | **Wave**: wave at someone and they wave back, and know your face next time | **Introduce**: bring two people face to face and they know each other's names from then on | **Vouch**: stand beside a friend when they meet a stranger, and the stranger takes them as they take you | **Buy a Round**: buy a round and everyone in the tavern hears one piece of your news |
| **Wayfarer** | **Milestone**: scratch a mark on a stone you pass, and it tells the next traveller how far the last town lies | **Beaten Path**: cross a field or a wood and the way you took shows for those who follow you | **Road Song**: sing as you travel and beasts of burden keep pace with you | **Drop the Pack**: drop your pack to run, and it stays marked on your map until you come back for it |
| **Scholar** | **Margin Notes**: write down what you see through the spyglass and it is kept in the Ledger | **Cite**: show a book to a townsperson and they believe what it says | **Compare**: hold two things and see how they differ | **Footnote**: leave a note on a place that only readers of your Ledger see |
| **Survivor** | **Make Do**: use a stick, a bone or a stone in place of a missing tool, once | **Sleep Rough**: sleep on bare ground with no bed, and wake at dawn | **Signal Fire**: green wood on a fire sends up smoke your allies can see from afar | **Last Match**: your last piece of tinder always lights |
| **Criminal** | **Hood Up**: pull your hood up and no name shows over your head | **Whistle from the Corner**: an ally you post on a corner whistles when a guard comes near | **Loose Board**: hide an item under a loose floorboard that only you can find | **Alibi**: be seen in a tavern, and for the next hour witnesses elsewhere doubt it was you |
| **Collector** | **Tick It Off**: the first of any thing you pick up is ticked in your Ledger | **Swap Doubles**: offer a spare to another collector for one you lack | **Shelf Space**: set an item on any flat block as a display | **Missing Piece**: the Ledger shows which piece of a set you still lack, and where its kind is found |

"Loses you" is a truce (`superskill/Truce`): every mob within range but a boss drops you, and none takes you up again for
5 seconds or until you strike. Magic's and Survivor's perks lift only an effect that milk would, so never a curse or a
form's own. Everything hangs on events that already happen; nothing here ticks (Builder's Reach joins the one-second pass
in `SkillEffects`, and a raised spyglass looks twice a second).
