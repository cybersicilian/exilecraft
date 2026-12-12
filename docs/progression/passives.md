# Skill passives: the flat bonuses

Every skill's raw level gives a flat bonus to its own work: nothing at level 1, the figure below at 99, evenly between
(`FlatBonus`). It is the one number a skill raises; perks add verbs (docs/handoff/design-doc/04-skills-and-perks.md).
This page is the design of those bonuses after the rework of 3 Dec 2026; the rows live in `tools/skills/passives.json`,
and `tools/skills/passives.py` writes them into every skill file and the table at the end of this page.

## Why they were reworked

Ian, 3 Dec 2026: "each skills passive bonuses needs reworked and rebalanced to be better". The audit found:

- **Most did nothing.** 177 of 282 bonuses were text only: no code read them (158 of the 182 odd-job ones, and 19 in the
  core skills, among them Foraging, Hunting, Husbandry, Gunnery, Throwing, Warding and Enchanting).
- **They overlapped by accident.** Farming's yield covered animals as a side effect; Exploration's chest find was
  Rummaging's whole verb; fire and lightning harm each had two skills (Arson and Emberskin, Storm Chasing and
  Grounding). Overlap itself is fine (rule 3), but a narrow skill's bonus should be its own, not a copy.
- **Figures had no common scale.** One more log on 20% of breaks at Mining 99 beside 50% elsewhere; Resilience at 10%;
  a flag ("sorting is instant") treated as a number that grows from level 1.

## The rules

1. **Read where the skill is trained.** A passive acts on the action that trains its skill, so doing the thing makes
   you better at the thing.
2. **Felt, not bookkeeping.** Speed, yield, harm, damage, stamina, wear, range: something a player notices in a minute
   of play.
3. **Rank sets reach and figure.** Ian, 3 Dec 2026: "there may be overlap between skills, and higher priority skills
   get more general passive bonuses, while lower priority skills get more specific (but often times, more specialized
   and higher value) bonuses". A pillar or major skill (importance rank 1 or 2, docs/progression/skill-importance.md)
   reaches its whole field: every block its tool breaks, every beast, always on. A minor or flavour skill (rank 4 or 5)
   reaches one source or one situation and earns more there: 1.5 times the standard figure at rank 4, about twice at
   rank 5 (the ladder below). Overlap is allowed: a narrow skill may raise the same number as a broad one in its case,
   and the two add (Mining's pick speed and Doing Time's bare-handed digging; Hunting's game and Husbandry's
   livestock).
4. **Few per skill.** One or two, a second only when it is on the verb, felt and read; never a filler stat. The
   vanilla attributes Ian picked for #1485 go where his card put them: Mining (underwater), Construction (reach),
   Swimming (breath, swim speed) and Agility (safe fall and step height, its third and fourth). Falling also raises
   safe fall, twice as far (rule 3).
5. **Numbers, not flags.** A switch is a fixed unlock at a level, not a bonus.
6. **No per-tick cost.** Bonuses are read at the event; attributes are set in the once-a-second pass that already ran.
7. **Plain words.** The Ledger shows the icon and the figure, and the words on hover: what it does, nothing else.

## Figures follow the rank

Every bonus of a known family takes its figure at 99 from this ladder, by its skill's importance rank. Ranks 1 to 3
take the standard figure; what sets a pillar apart is how far it reaches, not a bigger number per case.
`passives.py --check` fails on a row off its ladder (`LADDER` there).

| Family | Ranks 1 to 3 | Rank 4 | Rank 5 | Examples |
| --- | --- | --- | --- | --- |
| `work`: digging speed with the skill's tool | 50% | 75% | 100% | pickaxe, axe; shovel (Digging); bare hands (Doing Time) |
| `yield`: chance of one more drop | 50% | 75% | 100% | ore, logs, harvests, game; finds, flowers; smashed pots |
| `damage`: a class, or against one kind of foe | 50% | 75% | 100% | melee, bows, spells; fire (Arson); vermin, fireworks |
| `edge`: damage under a condition | 30% | 45% | 60% | hostiles at night, a bigger foe, cursed, improvised |
| `guard`: harm off everything | 15% | 20% | 30% | Resilience |
| `ward`: harm off one source or under a condition | 30% | 45% | 60% | the affinities, explosions, traps; falls, vermin, pets |
| `aura`: for allies within 8 blocks | 20% | 30% | 40% | Warding's ward; Coaching's rally and second wind |
| `stamina` | 40% | 60% | 80% | Agility; sprinting, crawling; fasting, fleeing |
| `move`: movement speed (strong, so it steps least) | 20% | 25% | 30% | Agility, riding; dark caves; night, ice, storms |
| `unseen`: noticed later | 40% | 50% | 60% | Hunting, Sneaking; piglins, disguise; standing still |
| `wear`: chance a use costs no durability | 50% | 60% | 75% | igniters, gold gear, wings; hats |
| `effect`: effect time | 40% | 50% | 60% | curses; hangovers |
| `use`: eating and drinking time | 40% | 50% | 60% | eating; strong drink |
| `save`: a craft's ingredient back | 30% | 40% | 50% | dyes; rockets |
| `heal` | 30% | 40% | 50% | Recovery, Last Legs |
| `launch`: shot speed | 30% | 40% | 50% | guns, throws; snowballs |

A row's family comes from its kind and fields (`passives.py`, `family`); a `custom` row names its own `family` when its
system's number is one of these, and keeps its own figure when it isn't (quality grades, prices, fishing power, a
superskill's 25% learning). A figure of 2 or more is a count (quality grades, fishing power, blocks, Respiration
levels); under 2 it is a share.

## How a row is read

Each row names a `kind`. `custom` is a system's own reader (Fishing's power, Trade's prices, the affinity ladder);
`pending` names the issue when no reader exists yet. Every other kind is read by Exile Core's `skills/passive/` from the
row's own fields, so a new passive of a known kind is data only:

| Kind | Acts on | Fields |
| --- | --- | --- |
| `attribute` | an attribute modifier, set once a second | `attribute` (any registry id, absent mods skipped), `op` (`multiply` or `add`), `per` (sign and scale), `when`, `on` (`self` or `mount`) |
| `harm` | damage you (or allies, or your pets) take | `damage` (type or `#tag`), `from` (`#entity tag`), `to` (`allies`, `pets`), `when` |
| `damage` | damage you (or allies) deal | `damage`, `to` (`#entity tag`), `by` (`allies`), `when` |
| `drops` | one more of the first drop | `blocks` (`#tag`, or `trains`: any block that trains the skill), `mobs`, `except`, `ripe`, `no_silk` (nothing when the block drops itself) |
| `break_speed` | digging speed, as an attribute while the tool is in hand | `tool` (item `#tag`), `when` |
| `use_speed` | eating and drinking time | `items` (`#tag`, or `food`) |
| `heal` | healing you get | `when` |
| `unseen` | how far mobs notice you from | `by` (`#entity tag`), `when` |
| `launch` | speed of what you shoot or throw | `shots` (`#entity tag` or id) |
| `stamina` | stamina spent (or, with `regen`, regained) | `when`, `regen`, `by` (`allies`) |
| `wear` | chance a use costs no durability | `items` |
| `effect_time` | how long effects on you last | `effects` (`#tag` or `harmful`), `per`, `when` |
| `save` | chance a crafting-grid craft hands one ingredient back | `outputs` |

`when` names conditions, all of which must hold: `night`, `dark`, `underground`, `storm`, `hurt` (under half health),
`dying` (under a tenth), `hungry`, `still`, `sprinting`, `crawling`, `gliding`, `on_ice`, `offroad`, `passenger`,
`building` (a block in hand), `toolless` (no pickaxe, axe, shovel or hoe in hand), `hunted` (a hostile within 16 blocks is after you), `cursed` (cursed gear worn or held),
`head` (a mob's head worn), `improvised` (holding something that isn't a weapon), `wearing:#tag`; and, on a hit, `own`
(your own blast or fire), `unseen` (from behind), `trap` (no one's hand behind it), `unaware` (the foe wasn't after
you), `bigger` (the foe has twice your health or more), `hostile`.

## Perk effects

A perk node may carry `"effects"`: rows of the kinds above (all but `save`), each with a flat `"value"` in place of a
stat, held while the node is. `{"kind": "harm", "damage": "#minecraft:is_fall", "value": 0.3}` on a node is 30% less fall
damage once it is taken. Such a node counts as live for `tools/skills/check_perks.py`, so a perk whose words are one of
these effects needs no Java: write the row, and its tooltip's `needs` and `how` in `tools/skills/perk_guides.json`.

## The table

<!-- Generated by tools/skills/passives.py from tools/skills/passives.json; edit the JSON, not this table. -->

### Settle

| Skill | Rank | At 99 | Bonus | Family | Read by |
| --- | --- | --- | --- | --- | --- |
| Agility | 3 | 20% | movement speed | move | attribute |
| Agility | 3 | 40% | less stamina per move | stamina | its system |
| Agility | 3 | +2 | blocks you can fall without harm | own | attribute |
| Agility | 3 | 70% | step height: a full block at 99 | own | attribute |
| Exploration | 2 | 50% | bestiary fill speed | own | its system |
| Exploration | 2 | 50% | chance a boss you fell drops one more of its spoils | yield | one more drop |
| Farming | 2 | 50% | chance of one more of a ripe harvest | yield | one more drop |
| Farming | 2 | 50% | chance a ripe crop you harvest replants itself | own | its system |
| Fishing | 3 | +30 | fishing power | own | its system |
| Fishing | 3 | 30% | faster bites | own | its system |
| Foraging | 2 | 50% | chance of one more of what you forage | yield | one more drop |
| Foraging | 2 | 30% | net catch chance | own | its system (waiting, #2421) |
| Hunting | 2 | 50% | chance of one more hide or cut from a beast you kill | yield | one more drop |
| Hunting | 2 | 40% | less distance wild beasts notice you from | unseen | noticed later |
| Husbandry | 2 | 50% | chance of one more drop from livestock | yield | one more drop |
| Husbandry | 2 | 30% | chance a breeding brings twins | own | its system |
| Logging | 1 | 50% | digging speed with an axe | work | dig speed |
| Logging | 1 | 50% | chance of one more log | yield | one more drop |
| Mining | 1 | 50% | digging speed with a pickaxe | work | dig speed |
| Mining | 1 | 50% | chance of one more ore from a block you break | yield | one more drop |
| Mining | 1 | 100% | digging speed underwater | own | attribute |
| Trade | 2 | 25% | better prices | own | its system |
| Trade | 2 | 50% | faster relationships with townsfolk | own | its system |

### Make

| Skill | Rank | At 99 | Bonus | Family | Read by |
| --- | --- | --- | --- | --- | --- |
| Alchemy | 2 | 40% | brew strength and duration | own | its system |
| Alchemy | 2 | 50% | node catch distance | own | its system |
| Arcana | 1 | 30% | output of Resonance Coils you build | own | its system |
| Arcana | 1 | 50% | chance of one more shard from a crystal cluster | yield | one more drop |
| Chemistry | 2 | 40% | chance of one more of a batch's first product | own | its system |
| Construction | 1 | 25% | furniture value | own | its system |
| Construction | 1 | 30% | less material per piece | own | its system |
| Construction | 1 | +2 | blocks more reach | own | attribute |
| Cooking | 2 | +2 | quality grades on dishes | own | its system |
| Cooking | 2 | 30% | less waste | own | its system |
| Enchanting | 2 | 30% | less Resonance per enchantment | own | its system |
| Enchanting | 2 | 30% | shelf power | own | its system (waiting, #2421) |
| Engineering | 1 | 20% | speed of factory machines you build or open | own | its system |
| Engineering | 1 | 30% | chance a craft at an engineering station returns one part | own | its system |
| Gemcutting | 3 | +2 | quality grades on cut gems | own | its system (waiting, #2421) |
| Gemcutting | 3 | 30% | less gem dust lost | own | its system (waiting, #2421) |
| Gunsmithing | 2 | +2 | quality grades on gun parts | own | its system (waiting, #2421) |
| Smithing | 1 | +2 | quality grades on forged parts | own | its system |
| Smithing | 1 | 30% | forge heat retention | own | its system |
| Tailoring | 2 | 50% | chance a pattern woven at the loom leaves its dye | own | its system |
| Tailoring | 2 | 30% | less thread and hide | own | its system |

### Fight

| Skill | Rank | At 99 | Bonus | Family | Read by |
| --- | --- | --- | --- | --- | --- |
| Archery | 2 | 50% | bow damage | damage | its system |
| Archery | 2 | 30% | draw speed | own | its system |
| Channeling | 1 | 50% | spell damage | damage | its system |
| Channeling | 1 | 30% | cast speed | own | its system |
| Gunnery | 2 | 50% | gun damage | damage | its system |
| Gunnery | 2 | 30% | muzzle speed: your rounds drop less and reach farther | launch | shot speed |
| Performance | 3 | 50% | song duration | own | its system (waiting, #2421) |
| Performance | 3 | 30% | Inspiration gain | own | its system (waiting, #2421) |
| Sentinel | 1 | 30% | less harm through your armour | own | its system |
| Sentinel | 1 | 30% | block strength | own | its system |
| Siegecraft | 2 | 30% | crewed-weapon reload | own | its system (waiting, #2421) |
| Siegecraft | 2 | 30% | charge strength | own | its system |
| Summoning | 2 | 50% | construct damage | damage | its system |
| Summoning | 2 | 30% | constructs hold together longer | own | its system |
| Throwing | 3 | 50% | thrown damage | damage | its system |
| Throwing | 3 | 30% | throw speed and range | launch | shot speed |
| Warding | 2 | 50% | power of healing and holy spells | own | attribute |
| Warding | 2 | 20% | less harm to allies within 8 blocks of you | aura | less harm |
| Warrior | 1 | 50% | melee damage | damage | its system |
| Warrior | 1 | 20% | attack speed | own | its system |

### Odd jobs

| Skill | Rank | At 99 | Bonus | Family | Read by |
| --- | --- | --- | --- | --- | --- |
| Afterglow | 4 | 45% | less radiation harm | ward | its system |
| Allergies | 5 | 50% | fewer sneezes | own | its system |
| Allergies | 5 | 100% | shove your sneezes give anything in front of you | own | its system |
| Antivenom | 4 | 45% | less poison harm | ward | its system |
| Arson | 4 | 75% | less fire damage to you | damage | its system |
| Arson | 4 | 30% | firebomb radius | own | its system |
| Bartering | 4 | 50% | less distance piglins notice you from | unseen | noticed later |
| Bartering | 4 | 60% | chance gold gear takes no wear | wear | no wear |
| Bird feeding | 5 | 50% | chance a bird you feed drops a feather | own | its system |
| Bomb squad | 4 | 45% | less harm from explosions | ward | less harm |
| Bomb squad | 4 | 30% | gunpowder from creepers and charges you snuff | own | its system |
| Bounty hunting | 3 | 50% | less damage from named foes | damage | its system |
| Bounty hunting | 3 | 30% | bounty coin | own | its system (waiting, #2421) |
| Bravery | 4 | 70% | less shake, blur and muffle in a fight | own | its system |
| Bravery | 4 | 45% | damage to foes with twice your health or more | edge | more damage |
| Bribery | 4 | 30% | less coin a bribe needs | own | its system |
| Bribery | 4 | 30% | chance a bribe is taken | own | its system |
| Burglary | 4 | 50% | less detection range inside owned rooms | unseen | its system |
| Bushcraft | 4 | 60% | stamina back faster off the roads | stamina | stamina |
| Caravaneering | 4 | 20% | caravan speed while you travel with it | own | its system (waiting, #2421) |
| Carousing | 5 | 60% | drinking speed for strong drink | use | use speed |
| Carousing | 5 | 60% | less time drunk and hung over | effect | effect time |
| Clumsiness | 5 | 60% | less harm from your own blasts, fires and traps | ward | less harm |
| Clumsiness | 5 | 100% | harm your explosions do to foes caught in them | damage | more damage |
| Coaching | 4 | 30% | damage dealt by allies within 8 blocks of you | aura | more damage |
| Coaching | 4 | 30% | less stamina spent by allies within 8 blocks of you | aura | stamina |
| Commanding | 3 | 30% | harm dealt by units under your orders | own | its system |
| Commanding | 3 | 20% | less harm taken by units under your orders | own | its system |
| Corrosion | 4 | 45% | less acid harm | ward | its system |
| Curating | 4 | 30% | home score from displays | own | its system (waiting, #2421) |
| Cursed | 4 | 50% | less time under harmful effects while you wear or wield cursed gear | effect | effect time |
| Cursed | 4 | 45% | damage while you wear or wield cursed gear | edge | more damage |
| Cybernetics | 3 | 20% | implant strength at the floor | own | its system (waiting, #2421) |
| Deep breaths | 4 | 45% | less foul air harm | ward | its system |
| Digging | 4 | 75% | digging speed with a shovel | work | dig speed |
| Digging | 4 | 75% | chance of one more find from gravel and clay | yield | one more drop |
| Disguise | 4 | 50% | less distance hostiles notice you from while you wear a mob's head | unseen | noticed later |
| Disguise | 4 | 45% | damage to a foe that isn't after you, while you wear a mob's head | edge | more damage |
| Dodging | 3 | 20% | longer untouchable roll | own | its system |
| Dodging | 3 | 40% | less stamina per roll | stamina | its system |
| Doing time | 5 | 30% | less sentence length | own | its system |
| Doing time | 5 | 100% | digging speed without a proper tool | work | dig speed |
| Dyeing | 4 | 40% | chance a dyeing craft hands back one ingredient | save | ingredient back |
| Eating | 4 | 50% | eating speed | use | use speed |
| Emberskin | 4 | 45% | less fire harm | ward | its system |
| Falling | 5 | 60% | less fall damage | ward | attribute |
| Falling | 5 | +4 | blocks you can fall without harm | own | attribute |
| Fasting | 5 | 80% | less stamina spent while you're hungry | stamina | stamina |
| Fencing | 4 | 30% | less fence's cut | own | its system |
| Fencing | 4 | 20% | price for marked goods | own | its system |
| Fermentation | 3 | 30% | keg speed | own | its system (waiting, #2421) |
| Firemaking | 4 | 60% | chance a fire starter takes no wear | wear | no wear |
| Forgery | 4 | 30% | chance a forgery passes a check | own | its system (waiting, #2421) |
| Freeloading | 5 | 50% | lower inn and tavern prices | own | its system |
| Gardening | 4 | 75% | chance of one more flower you pick | yield | one more drop |
| Getting ambushed | 5 | 60% | less harm from attackers behind you | ward | less harm |
| Getting lost | 5 | 30% | movement speed off the roads in the dark | move | attribute |
| Gift giving | 4 | 50% | liking from gifts | own | its system (waiting, #2421) |
| Gliding | 4 | 30% | slower drop while gliding | own | attribute |
| Gliding | 4 | 60% | chance gliding wings take no wear | wear | no wear |
| Gossip | 5 | 50% | rumour range | own | its system (waiting, #2421) |
| Grave robbing | 4 | 30% | grave goods | own | its system |
| Grave robbing | 4 | 50% | less chance a robbed grave wakes its dead | own | its system |
| Grounding | 4 | 45% | less lightning harm | ward | its system |
| Hats | 5 | 75% | chance a hat takes no wear | wear | no wear |
| Helm | 3 | 20% | boat and ship speed | own | its system (waiting, #2421) |
| Highway robbery | 4 | 30% | cargo handed over | own | its system (waiting, #2421) |
| History | 3 | 100% | distance you learn a place's past from | own | its system |
| Hitchhiking | 5 | 60% | less harm while you ride as a passenger | ward | less harm |
| Hitchhiking | 5 | 80% | stamina back faster while you ride as a passenger | stamina | stamina |
| Hoarding | 5 | 20% | coin when you sell from a hoard | own | its system (waiting, #2421) |
| Hosting | 4 | 30% | calories for guests eating your food | own | its system (waiting, #2421) |
| Hugging | 5 | 50% | of their missing health back to the one you hug | own | its system |
| Hydrology | 3 | 50% | well yield | own | its system (waiting, #2421) |
| Improvised armour | 5 | 60% | less harm while you wear junk as armour | ward | less harm |
| Improvised weapons | 5 | 60% | damage with things that aren't weapons | edge | more damage |
| Insomnia | 5 | 30% | movement speed at night | move | attribute |
| Intimidation | 4 | 30% | chance a threat works | own | its system |
| Intimidation | 4 | 30% | less standing lost to threats | own | its system |
| Jumping | 5 | 15% | jump height | own | its system |
| Last legs | 4 | 40% | healing while you're under half health | heal | healing |
| Last legs | 4 | 45% | less harm while you're under a tenth of your health | ward | less harm |
| Lich | 3 | 50% | spell damage | damage | its system |
| Licking | 5 | 50% | of your stamina back from a lick of salt | own | its system |
| Linguistics | 3 | 50% | of any tongue understood without study | own | its system |
| Linguistics | 3 | 100% | more learned from each line | own | its system |
| Lockpicking | 3 | 60% | more lifts before the tension wrench slips | own | its system |
| Lockpicking | 3 | 80% | pins overset less often | own | its system |
| Logistics | 3 | 20% | speed for trains on schedules you wrote | own | its system (waiting, #2421) |
| Looting | 4 | 30% | pocket rolls | own | its system |
| Looting | 4 | 50% | less search time | own | its system |
| Lying | 4 | 30% | chance a lie is believed | own | its system |
| Lying | 4 | 30% | less mark when a lie fails | own | its system |
| Masonry | 3 | 30% | stonecutter output | own | its system (waiting, #2421) |
| Middle management | 4 | 20% | lower wages | own | its system (waiting, #2421) |
| Musicianship | 4 | 30% | coin from busking | own | its system (waiting, #2421) |
| Napping | 5 | 50% | of your missing health back after a night's sleep | own | its system |
| Overachiever | 3 | 10% | more XP in Legendary skills | own | its system |
| Percussive maintenance | 5 | 30% | chance a thump works | own | its system |
| Percussive maintenance | 5 | 50% | less hurt to your hand when a thump misses | own | its system |
| Pest control | 5 | 100% | damage to vermin | damage | more damage |
| Pest control | 5 | 60% | less harm from vermin | ward | less harm |
| Petting | 5 | 60% | less harm to your tamed animals | ward | less harm |
| Photography | 4 | 30% | shots per film roll | own | its system (waiting, #2421) |
| Pickpocketing | 4 | 50% | less grudge when caught | own | its system |
| Pickpocketing | 4 | 20% | lifted items sell for more | own | its system |
| Plundering | 4 | 30% | plunder in a store | own | its system |
| Plundering | 4 | 30% | less slow from a full plunder sack | own | its system |
| Pottery | 3 | 30% | kiln speed | own | its system (waiting, #2421) |
| Preserving | 3 | 30% | less spoilage on food you preserved | own | its system (waiting, #2421) |
| Programming | 3 | 30% | fuel per item for your turtles | own | its system (waiting, #2421) |
| Property | 3 | 30% | rent | own | its system (waiting, #2421) |
| Pyrotechnics | 5 | 100% | firework damage | damage | more damage |
| Pyrotechnics | 5 | 50% | chance a rocket craft hands back one ingredient | save | ingredient back |
| Reading | 4 | +18 | blocks farther a sign reads from | own | its system |
| Recovery | 4 | 40% | healing | heal | its system |
| Resilience | 3 | 15% | less harm | guard | its system |
| Riding | 3 | 20% | speed of the mount you ride | move | attribute |
| Rotproof | 4 | 45% | less decay harm | ward | its system |
| Rummaging | 4 | 75% | chance a chest you open first holds one more of a find | yield | its system |
| Running away | 5 | 30% | sprint speed while you're hurt and hunted | move | attribute |
| Running away | 5 | 80% | less stamina spent while you're hurt and hunted | stamina | stamina |
| Rustling | 5 | 30% | speed leading animals | own | its system (waiting, #2421) |
| Salvage | 3 | 30% | parts from salvage | own | its system (waiting, #2421) |
| Seed spitting | 5 | 50% | spit range | own | its system |
| Shivering | 5 | 60% | less chill gained | ward | its system |
| Skating | 5 | 30% | speed on ice | move | attribute |
| Smuggling | 4 | 30% | less chance a toll post searches you | own | its system |
| Sneaking | 3 | 40% | watchers notice you less while sneaking (hostiles see you from less far) | unseen | its system |
| Snowball fights | 5 | 50% | snowball speed and range | launch | shot speed |
| Social | 3 | 10% | more skill XP for party members near you | own | its system |
| Spellshock | 4 | 45% | less arcane harm | ward | its system |
| Spelunking | 4 | 25% | movement speed in dark places underground | move | attribute |
| Spelunking | 4 | 60% | less stamina spent while you crawl | stamina | stamina |
| Sprinting | 4 | 60% | less stamina spent sprinting | stamina | its system |
| Standing still | 5 | 50% | mana regained while you stand still | own | attribute |
| Standing still | 5 | 60% | less distance hostiles notice you from while you stand still | unseen | noticed later |
| Stargazing | 5 | 50% | falling star chance | own | its system (waiting, #2421) |
| Storm chasing | 5 | 30% | movement speed in rain and storms | move | attribute |
| Swimming | 4 | 30% | swim speed | own | attribute |
| Swimming | 4 | +2 | breath: each point is a level of Respiration | own | attribute |
| Tax evasion | 5 | 30% | less tolls and tithes you pay | own | its system (waiting, #2421) |
| Teaching | 4 | 30% | teaching range | own | its system (waiting, #2421) |
| Tidying | 5 | 50% | Quick Stack range | own | its system (waiting, #2421) |
| Trapfinding | 4 | 45% | less harm from traps | ward | less harm |
| Under pressure | 4 | 45% | less pressure harm | ward | its system |
| Undertaking | 5 | 50% | speed opening graves | own | its system (waiting, #2421) |
| Vampire | 3 | 100% | health from each feed | own | its system |
| Vandalism | 5 | 100% | chance of one more drop from pots, crates and windows you smash | yield | one more drop |
| Waste management | 4 | 50% | coin from garbage requests | own | its system (waiting, #2421) |
| Watchkeeping | 4 | 45% | damage to hostiles at night | edge | more damage |
| Werewolf | 3 | 50% | damage in beast shape | damage | its system |

### Superskills

| Skill | Rank | At 99 | Bonus | Family | Read by |
| --- | --- | --- | --- | --- | --- |
| Architect | 2 | 25% | Architect skills train faster | own | its system |
| Artisan | 1 | 25% | Artisan skills train faster | own | its system |
| Collector | 5 | 25% | Collector skills train faster | own | its system |
| Combat | 1 | 25% | Combat skills train faster | own | its system |
| Criminal | 4 | 25% | Criminal skills train faster | own | its system |
| Industrialist | 1 | 25% | Industrialist skills train faster | own | its system |
| Magic | 1 | 25% | Magic skills train faster | own | its system |
| Naturalist | 2 | 25% | Naturalist skills train faster | own | its system |
| Scholar | 4 | 25% | Scholar skills train faster | own | its system |
| Socialite | 3 | 25% | Socialite skills train faster | own | its system |
| Survivor | 4 | 25% | Survivor skills train faster | own | its system |
| Wayfarer | 3 | 25% | Wayfarer skills train faster | own | its system |
