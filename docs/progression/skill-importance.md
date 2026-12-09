# Skill importance: how much each skill weighs on the character level

**Ian, 2026-12-03:** "Not every skill should weight equally towards player progression. Some are more important than
others. In general, they should be ranking from 1 - 5 in terms of importance (1 being the highest and most impactful
on the player level)."

Every levelled skill's table (`data/exile_core/exile/skills/<skill>.json`) has an `"importance"` of 1 to 5. A
skill's character XP (the sum of the levels it has reached, [characters.md](../characters.md)) is multiplied by its
rank's weight. What level 999 takes is weighted the same way, so 999 is still every skill at 99. Rank decides how much
of the road there a skill covers. Bonus skills (Social, Overachiever, `"character_level": false`) have no rank and
weigh nothing.

| Rank | Means | Weight |
|---|---|---|
| 1 | **Pillar.** The spine of the acts: every player trains it, and the progression gates on it | 4 |
| 2 | **Major.** A whole trade or fighting style most players take up | 2 |
| 3 | **Specialty.** A real trade or style a player may well skip | 1 |
| 4 | **Minor.** A niche skill with real use: a crime, a resistance, a pastime | 1/2 |
| 5 | **Flavour.** A comic or incidental skill trained by just living (Licking, Hugging, Standing still) | 1/4 |

Each rank up doubles the weight, so a rank 1 skill counts sixteen times a rank 5 one. Rank 3 weighs 1, what every skill
weighed before. `CharacterLevel.weight` holds the table; change it there and nowhere else.

## The ranks (superskills in bold)

| Rank | Skills | Which |
|---|---|---|
| 1 | 13 | Arcana, **Artisan**, Channeling, **Combat**, Construction, Engineering, **Industrialist**, Logging, **Magic**, Mining, Sentinel, Smithing, Warrior |
| 2 | 19 | Alchemy, Archery, **Architect**, Chemistry, Cooking, Enchanting, Exploration, Farming, Foraging, Gunnery, Gunsmithing, Hunting, Husbandry, **Naturalist**, Siegecraft, Summoning, Tailoring, Trade, Warding |
| 3 | 30 | Agility, Bounty hunting, Commanding, Cybernetics, Dodging, Fermentation, Fishing, Gemcutting, Helm, History, Hydrology, Lich, Linguistics, Lockpicking, Logistics, Masonry, Performance, Pottery, Preserving, Programming, Property, Resilience, Riding, Salvage, Sneaking, **Socialite**, Throwing, Vampire, **Wayfarer**, Werewolf |
| 4 | 57 | Afterglow, Antivenom, Arson, Bartering, Bomb squad, Bravery, Bribery, Burglary, Bushcraft, Caravaneering, Coaching, Corrosion, **Criminal**, Curating, Cursed, Deep breaths, Digging, Disguise, Dyeing, Eating, Emberskin, Fencing, Firemaking, Forgery, Gardening, Gift giving, Gliding, Grave robbing, Grounding, Highway robbery, Hosting, Intimidation, Last legs, Looting, Lying, Middle management, Musicianship, Observation, Photography, Pickpocketing, Plundering, Reading, Recovery, Rotproof, Rummaging, **Scholar**, Smuggling, Spellshock, Spelunking, Sprinting, **Survivor**, Swimming, Teaching, Trapfinding, Under pressure, Waste management, Watchkeeping |
| 5 | 39 | Allergies, Bird feeding, Carousing, Clumsiness, **Collector**, Doing time, Falling, Fasting, Freeloading, Getting ambushed, Getting lost, Gossip, Hats, Hitchhiking, Hoarding, Hugging, Improvised armour, Improvised weapons, Insomnia, Jumping, Licking, Napping, Percussive maintenance, Pest control, Petting, Pyrotechnics, Running away, Rustling, Seed spitting, Shivering, Skating, Snowball fights, Standing still, Stargazing, Storm chasing, Tax evasion, Tidying, Undertaking, Vandalism |

Share of the road to 999, with the skills as they stand (155 levelled skills, 157.75 weighted units): rank 1 is 33%,
rank 2 24%, rank 3 19%, rank 4 18% and rank 5 6%. A superskill is ranked for the skills under it: Combat, Magic,
Artisan and Industrialist hold the pillars; Collector holds only pastimes.

## Adding a skill

Give it a rank in `tools/skills/importance.json`; `gen_skills_niche.py` writes it into the file (`importance.py`), and
its `--check` fails on a levelled skill with none. A hand-kept file (a superskill's, and since #2803 the 30 core
skills', `gen_skills_30.py` being retired) takes an `"importance"` directly. A file without one counts as rank 3, and a rank outside 1 to 5 is a bad skill file
(logged; the skill doesn't load). Rank by what the skill does for the character's progression, not by how much fun it
is: a comic skill can be a delight and still be rank 5.

## Foundations: skills built on other skills

**Ian, 2026-12-03:** "we should also make it so some skills, perhaps, are improved faster based on other skills or
require other skills to be effective". By card: one link that works both ways, up to +25%, with a soft brake.

A skill may name one `"foundation"`, the skill it is built on (`tools/skills/importance.json` → `foundations`). The link
changes only how fast the skill trains (`Foundation.java`, applied in `ExileXp.award` beside the meals × home
multiplier):

| Where the skill stands | XP factor |
|---|---|
| Its foundation is ahead | 1 + 0.25 × lead / 50: +25% at a lead of 50 levels or more |
| Level with it, or up to 20 levels past it | 1 |
| More than 20 levels past it | −2.5% a level: half speed 40 levels past, never below a quarter (from 50 past) |

The brake slows the skill's training. It never stops the skill or takes away what the skill does. A Legendary
foundation counts as 99. Pillars are the usual foundations, so a rank 1 skill also speeds the specialties built on it.

| Skill | Foundation |
|---|---|
| Gunsmithing | Smithing |
| Enchanting, Channeling, Summoning | Arcana |
| Siegecraft, Programming, Cybernetics | Engineering |
| Gemcutting | Mining |
| Alchemy | Chemistry |
| Masonry | Construction |
| Cooking, Fermentation | Farming |
| Tailoring | Husbandry |

Ian kept all thirteen pairs by card (2026-12-03). A new pair goes in `tools/skills/importance.json`.
